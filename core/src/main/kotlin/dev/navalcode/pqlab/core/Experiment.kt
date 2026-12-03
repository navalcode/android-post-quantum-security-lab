package dev.navalcode.pqlab.core

import java.security.KeyPair
import kotlin.math.ceil

enum class Family {
    CLASSICAL,
    POST_QUANTUM,
}

enum class Algorithm(
    val label: String,
    val family: Family,
) {
    RSA("RSA-2048 / SHA-256", Family.CLASSICAL),
    ECDSA("ECDSA P-256 / SHA-256", Family.CLASSICAL),
    ECDH("ECDH P-256", Family.CLASSICAL),
    X25519("X25519", Family.CLASSICAL),
    AES128("AES-128-GCM", Family.CLASSICAL),
    AES256("AES-256-GCM", Family.CLASSICAL),
    SHA256("SHA-256", Family.CLASSICAL),
    SHA512("SHA-512", Family.CLASSICAL),
    HMAC("HMAC-SHA-256", Family.CLASSICAL),
    MLKEM512("ML-KEM-512", Family.POST_QUANTUM),
    MLKEM768("ML-KEM-768", Family.POST_QUANTUM),
    MLKEM1024("ML-KEM-1024", Family.POST_QUANTUM),
    MLDSA44("ML-DSA-44", Family.POST_QUANTUM),
    MLDSA65("ML-DSA-65", Family.POST_QUANTUM),
    MLDSA87("ML-DSA-87", Family.POST_QUANTUM),
    SLHDSA("SLH-DSA-SHA2-128f", Family.POST_QUANTUM),
}

enum class Check {
    AUTHENTIC_MESSAGE,
    ALTERED_MESSAGE_REJECTED,
    SECRETS_MATCH,
    ALTERED_CIPHERTEXT_REJECTED,
    IMPLICIT_REJECTION,
    PLAINTEXT_MATCH,
    DIGEST_CHANGES,
}

enum class Phase {
    KEY_GENERATION,
    ENCAPSULATION,
    DECAPSULATION,
    SIGN,
    VERIFY,
    AGREEMENT,
    ENCRYPT,
    DECRYPT,
    DIGEST,
    AUTHENTICATE,
}

enum class Item {
    PUBLIC_KEY,
    PRIVATE_KEY,
    SECRET_KEY,
    SIGNATURE,
    CIPHERTEXT,
    SHARED_SECRET,
    NONCE,
    DIGEST,
    MAC,
}

enum class Encoding {
    RAW,
    FIPS_EXPANDED,
    X509,
    PKCS8,
    DER,
    GCM_WITH_TAG,
}

data class ByteSize(val item: Item, val count: Int, val encoding: Encoding)

data class Capability(val available: Boolean, val provider: String)

data class Outcome(val checks: Set<Check>, val sizes: List<ByteSize>)

interface KeyEncapsulation {
    fun encapsulation(record: OperationTimer): Outcome
}

interface DigitalSignatures<K> {
    fun generate(): K

    fun sign(keys: K, message: ByteArray): ByteArray

    fun verify(keys: K, message: ByteArray, signature: ByteArray): Boolean
}

interface SymmetricEncryption {
    fun encryption(record: OperationTimer, message: ByteArray): Outcome
}

fun interface Hashing {
    fun digest(message: ByteArray): ByteArray
}

fun interface SecureKeyManagement {
    fun testKey(): KeyEvidence
}

enum class KeyLevel {
    SOFTWARE,
    HARDWARE_UNSPECIFIED,
    TEE,
    STRONGBOX,
    UNKNOWN,
}

data class KeyEvidence(val verified: Boolean, val securityLevel: KeyLevel)

fun interface CapabilityDiscovery {
    fun capability(algorithm: Algorithm): Capability
}

interface CryptoExperiment {
    fun capability(): Capability

    fun run(record: OperationTimer, message: ByteArray): Outcome
}

class CryptoRegistry(private val experiments: Map<Algorithm, CryptoExperiment>) :
    CapabilityDiscovery {
    override fun capability(algorithm: Algorithm): Capability =
        experiments[algorithm]?.capability() ?: Capability(false, "—")

    fun select(algorithm: Algorithm, policy: Policy): CryptoExperiment {
        require(policy == Policy.ANY_EXPLICIT_ALGORITHM || algorithm.family == Family.POST_QUANTUM)
        val experiment = requireNotNull(experiments[algorithm])
        check(experiment.capability().available)
        return experiment
    }
}

enum class Policy {
    ANY_EXPLICIT_ALGORITHM,
    POST_QUANTUM_ONLY,
}

class OperationTimer(private val clock: () -> Long = System::nanoTime) {
    internal val durations = linkedMapOf<Phase, Long>()

    fun <T> measure(phase: Phase, block: () -> T): T {
        val started = clock()
        val value = block()
        check(durations.put(phase, (clock() - started).coerceAtLeast(0)) == null)
        return value
    }
}

data class Timing(
    val phase: Phase,
    val medianNs: Long,
    val p95Ns: Long,
    val minNs: Long,
    val maxNs: Long,
)

data class Report(
    val algorithm: Algorithm,
    val provider: String,
    val datasetBytes: Int,
    val warmups: Int,
    val samples: Int,
    val timings: List<Timing>,
    val outcome: Outcome,
)

class ExperimentRunner(private val registry: CryptoRegistry) {
    fun run(
        algorithm: Algorithm,
        policy: Policy,
        samples: Int,
        warmups: Int,
        checkpoint: () -> Unit = {},
    ): Report {
        require(samples in 1..100 && warmups in 0..20)
        val experiment = registry.select(algorithm, policy)
        val message = "PQLab | fixed synthetic message | 2026".encodeToByteArray()
        val timings = linkedMapOf<Phase, MutableList<Long>>()
        var outcome: Outcome? = null
        repeat(warmups + samples) { index ->
            checkpoint()
            val timer = OperationTimer()
            val result = experiment.run(timer, message)
            if (index >= warmups) {
                outcome = result
                timer.durations.forEach { (phase, duration) ->
                    timings.getOrPut(phase) { mutableListOf() }.add(duration)
                }
            }
        }
        return Report(
            algorithm,
            experiment.capability().provider,
            message.size,
            warmups,
            samples,
            timings.map { (phase, values) -> summarize(phase, values) },
            checkNotNull(outcome),
        )
    }

    private fun summarize(phase: Phase, samples: List<Long>): Timing {
        val sorted = samples.sorted()
        val high = sorted.size / 2
        val low = (sorted.size - 1) / 2
        val median = sorted[low] + (sorted[high] - sorted[low]) / 2
        val p95 = sorted[ceil(sorted.size * 0.95).toInt() - 1]
        return Timing(phase, median, p95, sorted.first(), sorted.last())
    }
}

internal fun altered(bytes: ByteArray): ByteArray =
    bytes.copyOf().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }

internal fun privateSize(encoded: ByteArray, format: Encoding): ByteSize =
    ByteSize(Item.PRIVATE_KEY, encoded.size, format).also { encoded.fill(0) }

internal fun jcaSizes(pair: KeyPair): List<ByteSize> =
    listOf(
        ByteSize(Item.PUBLIC_KEY, pair.public.encoded.size, Encoding.X509),
        privateSize(pair.private.encoded, Encoding.PKCS8),
    )

internal fun <K> signatureOutcome(
    engine: DigitalSignatures<K>,
    timer: OperationTimer,
    message: ByteArray,
    sizes: (K) -> List<ByteSize>,
    encoding: Encoding,
    discard: (K) -> Unit = {},
): Outcome {
    val keys = timer.measure(Phase.KEY_GENERATION, engine::generate)
    try {
        val signature = timer.measure(Phase.SIGN) { engine.sign(keys, message) }
        check(timer.measure(Phase.VERIFY) { engine.verify(keys, message, signature) })
        check(!engine.verify(keys, altered(message), signature))
        return Outcome(
            setOf(Check.AUTHENTIC_MESSAGE, Check.ALTERED_MESSAGE_REJECTED),
            sizes(keys) + ByteSize(Item.SIGNATURE, signature.size, encoding),
        )
    } finally {
        discard(keys)
    }
}
