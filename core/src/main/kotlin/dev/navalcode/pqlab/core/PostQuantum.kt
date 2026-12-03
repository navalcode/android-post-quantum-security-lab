package dev.navalcode.pqlab.core

import java.security.MessageDigest
import java.security.SecureRandom
import org.bouncycastle.crypto.AsymmetricCipherKeyPair
import org.bouncycastle.crypto.generators.MLDSAKeyPairGenerator
import org.bouncycastle.crypto.generators.MLKEMKeyPairGenerator
import org.bouncycastle.crypto.generators.SLHDSAKeyPairGenerator
import org.bouncycastle.crypto.kems.MLKEMExtractor
import org.bouncycastle.crypto.kems.MLKEMGenerator
import org.bouncycastle.crypto.params.MLDSAKeyGenerationParameters
import org.bouncycastle.crypto.params.MLDSAParameters
import org.bouncycastle.crypto.params.MLDSAPrivateKeyParameters
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters
import org.bouncycastle.crypto.params.MLKEMKeyGenerationParameters
import org.bouncycastle.crypto.params.MLKEMParameters
import org.bouncycastle.crypto.params.MLKEMPrivateKeyParameters
import org.bouncycastle.crypto.params.MLKEMPublicKeyParameters
import org.bouncycastle.crypto.params.ParametersWithRandom
import org.bouncycastle.crypto.params.SLHDSAKeyGenerationParameters
import org.bouncycastle.crypto.params.SLHDSAParameters
import org.bouncycastle.crypto.params.SLHDSAPrivateKeyParameters
import org.bouncycastle.crypto.params.SLHDSAPublicKeyParameters
import org.bouncycastle.crypto.signers.MLDSASigner
import org.bouncycastle.crypto.signers.SLHDSASigner

fun createRegistry(random: SecureRandom = SecureRandom()): CryptoRegistry =
    CryptoRegistry(
        classical(random) +
            mapOf(
                Algorithm.MLKEM512 to MlKem(MLKEMParameters.ml_kem_512, random),
                Algorithm.MLKEM768 to MlKem(MLKEMParameters.ml_kem_768, random),
                Algorithm.MLKEM1024 to MlKem(MLKEMParameters.ml_kem_1024, random),
                Algorithm.MLDSA44 to MlDsa(MLDSAParameters.ml_dsa_44, random),
                Algorithm.MLDSA65 to MlDsa(MLDSAParameters.ml_dsa_65, random),
                Algorithm.MLDSA87 to MlDsa(MLDSAParameters.ml_dsa_87, random),
                Algorithm.SLHDSA to SlhDsa(random),
            ),
    )

private const val PROVIDER = "Bouncy Castle"

private class MlKem(
    private val parameters: MLKEMParameters,
    private val random: SecureRandom,
) : KeyEncapsulation, CryptoExperiment {
    override fun capability() = Capability(true, PROVIDER)

    override fun run(record: OperationTimer, message: ByteArray): Outcome = encapsulation(record)

    override fun encapsulation(record: OperationTimer): Outcome {
        val pair =
            record.measure(Phase.KEY_GENERATION) {
                MLKEMKeyPairGenerator().run {
                    init(MLKEMKeyGenerationParameters(random, parameters))
                    generateKeyPair()
                }
            }
        val privateKey = pair.private as MLKEMPrivateKeyParameters
        val publicKey = pair.public as MLKEMPublicKeyParameters
        try {
            val encapsulated =
                record.measure(Phase.ENCAPSULATION) {
                    MLKEMGenerator(random).generateEncapsulated(publicKey)
                }
            try {
                val sent = encapsulated.secret
                val ciphertext = encapsulated.encapsulation
                try {
                    val extractor = MLKEMExtractor(privateKey)
                    val received =
                        record.measure(Phase.DECAPSULATION) { extractor.extractSecret(ciphertext) }
                    try {
                        check(MessageDigest.isEqual(sent, received))
                    } finally {
                        received.fill(0)
                    }
                    val rejected = extractor.extractSecret(altered(ciphertext))
                    try {
                        check(!MessageDigest.isEqual(sent, rejected))
                    } finally {
                        rejected.fill(0)
                    }
                    return Outcome(
                        setOf(Check.SECRETS_MATCH, Check.IMPLICIT_REJECTION),
                        listOf(
                            ByteSize(Item.PUBLIC_KEY, publicKey.encoded.size, Encoding.RAW),
                            privateSize(privateKey.encoded, Encoding.FIPS_EXPANDED),
                            ByteSize(Item.CIPHERTEXT, ciphertext.size, Encoding.RAW),
                            ByteSize(Item.SHARED_SECRET, sent.size, Encoding.RAW),
                        ),
                    )
                } finally {
                    sent.fill(0)
                }
            } finally {
                encapsulated.destroy()
            }
        } finally {
            privateKey.destroy()
        }
    }
}

private class MlDsa(
    private val parameters: MLDSAParameters,
    private val random: SecureRandom,
) : DigitalSignatures<AsymmetricCipherKeyPair>, CryptoExperiment {
    override fun capability() = Capability(true, PROVIDER)

    override fun generate(): AsymmetricCipherKeyPair =
        MLDSAKeyPairGenerator().run {
            init(MLDSAKeyGenerationParameters(random, parameters))
            generateKeyPair()
        }

    override fun sign(keys: AsymmetricCipherKeyPair, message: ByteArray): ByteArray =
        MLDSASigner().run {
            init(true, ParametersWithRandom(keys.private, random))
            update(message, 0, message.size)
            generateSignature()
        }

    override fun verify(
        keys: AsymmetricCipherKeyPair,
        message: ByteArray,
        signature: ByteArray,
    ): Boolean =
        MLDSASigner().run {
            init(false, keys.public)
            update(message, 0, message.size)
            verifySignature(signature)
        }

    override fun run(record: OperationTimer, message: ByteArray): Outcome =
        signatureOutcome(
            this,
            record,
            message,
            { keys ->
                listOf(
                    ByteSize(
                        Item.PUBLIC_KEY,
                        (keys.public as MLDSAPublicKeyParameters).encoded.size,
                        Encoding.RAW,
                    ),
                    privateSize(
                        (keys.private as MLDSAPrivateKeyParameters).encoded,
                        Encoding.FIPS_EXPANDED,
                    ),
                )
            },
            Encoding.RAW,
            { (it.private as MLDSAPrivateKeyParameters).destroy() },
        )
}

private class SlhDsa(
    private val random: SecureRandom,
) : DigitalSignatures<AsymmetricCipherKeyPair>, CryptoExperiment {
    override fun capability() = Capability(true, PROVIDER)

    override fun generate(): AsymmetricCipherKeyPair =
        SLHDSAKeyPairGenerator().run {
            init(SLHDSAKeyGenerationParameters(random, SLHDSAParameters.sha2_128f))
            generateKeyPair()
        }

    override fun sign(keys: AsymmetricCipherKeyPair, message: ByteArray): ByteArray =
        SLHDSASigner().run {
            init(true, ParametersWithRandom(keys.private, random))
            generateSignature(message)
        }

    override fun verify(
        keys: AsymmetricCipherKeyPair,
        message: ByteArray,
        signature: ByteArray,
    ): Boolean =
        SLHDSASigner().run {
            init(false, keys.public)
            verifySignature(message, signature)
        }

    override fun run(record: OperationTimer, message: ByteArray): Outcome =
        signatureOutcome(
            this,
            record,
            message,
            { keys ->
                listOf(
                    ByteSize(
                        Item.PUBLIC_KEY,
                        (keys.public as SLHDSAPublicKeyParameters).encoded.size,
                        Encoding.RAW,
                    ),
                    privateSize((keys.private as SLHDSAPrivateKeyParameters).encoded, Encoding.RAW),
                )
            },
            Encoding.RAW,
            { (it.private as SLHDSAPrivateKeyParameters).destroy() },
        )
}
