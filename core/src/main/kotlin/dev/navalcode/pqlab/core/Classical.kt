package dev.navalcode.pqlab.core

import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec

internal fun classical(random: SecureRandom): Map<Algorithm, CryptoExperiment> =
    mapOf(
        Algorithm.RSA to JcaSignature("RSA", "SHA256withRSA", random),
        Algorithm.ECDSA to JcaSignature("EC", "SHA256withECDSA", random),
        Algorithm.ECDH to Agreement("EC", "ECDH", random),
        Algorithm.X25519 to Agreement("X25519", "X25519", random),
        Algorithm.AES128 to AesGcm(128, random),
        Algorithm.AES256 to AesGcm(256, random),
        Algorithm.SHA256 to Digest("SHA-256"),
        Algorithm.SHA512 to Digest("SHA-512"),
        Algorithm.HMAC to Hmac(random),
    )

private fun jcaCapability(vararg providers: () -> String): Capability =
    try {
        Capability(true, providers.map { it() }.distinct().joinToString(" / "))
    } catch (_: GeneralSecurityException) {
        Capability(false, "JCA")
    }

private fun asymmetricKeys(name: String, random: SecureRandom): KeyPair {
    val generator = KeyPairGenerator.getInstance(name)
    when (name) {
        "RSA" -> generator.initialize(2048, random)
        "EC" -> generator.initialize(ECGenParameterSpec("secp256r1"), random)
    // The X25519 service is already fixed to the named curve.
    }
    return generator.generateKeyPair()
}

private class JcaSignature(
    private val key: String,
    private val scheme: String,
    private val random: SecureRandom,
) : DigitalSignatures<KeyPair>, CryptoExperiment {
    override fun capability() =
        jcaCapability(
            { KeyPairGenerator.getInstance(key).provider.name },
            { Signature.getInstance(scheme).provider.name },
        )

    override fun generate(): KeyPair = asymmetricKeys(key, random)

    override fun sign(keys: KeyPair, message: ByteArray): ByteArray =
        Signature.getInstance(scheme).run {
            initSign(keys.private, random)
            update(message)
            sign()
        }

    override fun verify(keys: KeyPair, message: ByteArray, signature: ByteArray): Boolean =
        Signature.getInstance(scheme).run {
            initVerify(keys.public)
            update(message)
            verify(signature)
        }

    override fun run(record: OperationTimer, message: ByteArray): Outcome =
        signatureOutcome(
            this,
            record,
            message,
            ::jcaSizes,
            if (key == "EC") Encoding.DER else Encoding.RAW,
        )
}

private class Agreement(
    private val key: String,
    private val scheme: String,
    private val random: SecureRandom,
) : CryptoExperiment {
    override fun capability() =
        jcaCapability(
            { KeyPairGenerator.getInstance(key).provider.name },
            { KeyAgreement.getInstance(scheme).provider.name },
        )

    override fun run(record: OperationTimer, message: ByteArray): Outcome {
        val alice = record.measure(Phase.KEY_GENERATION) { asymmetricKeys(key, random) }
        val bob = asymmetricKeys(key, random)
        val sent = record.measure(Phase.AGREEMENT) { agree(alice, bob) }
        try {
            val received = agree(bob, alice)
            try {
                check(MessageDigest.isEqual(sent, received))
                return Outcome(
                    setOf(Check.SECRETS_MATCH),
                    jcaSizes(alice) + ByteSize(Item.SHARED_SECRET, sent.size, Encoding.RAW),
                )
            } finally {
                received.fill(0)
            }
        } finally {
            sent.fill(0)
        }
    }

    private fun agree(own: KeyPair, peer: KeyPair): ByteArray =
        KeyAgreement.getInstance(scheme).run {
            init(own.private)
            doPhase(peer.public, true)
            generateSecret()
        }
}

private class AesGcm(
    private val bits: Int,
    private val random: SecureRandom,
) : SymmetricEncryption, CryptoExperiment {
    override fun capability() =
        jcaCapability(
            { Cipher.getInstance("AES/GCM/NoPadding").provider.name },
            { KeyGenerator.getInstance("AES").provider.name },
        )

    override fun run(record: OperationTimer, message: ByteArray): Outcome =
        encryption(record, message)

    override fun encryption(record: OperationTimer, message: ByteArray): Outcome {
        val key =
            record.measure(Phase.KEY_GENERATION) {
                KeyGenerator.getInstance("AES").run {
                    init(bits, random)
                    generateKey()
                }
            }
        val nonce = ByteArray(12).also(random::nextBytes)
        val spec = GCMParameterSpec(128, nonce)
        val sealed =
            record.measure(Phase.ENCRYPT) {
                Cipher.getInstance("AES/GCM/NoPadding").run {
                    init(Cipher.ENCRYPT_MODE, key, spec)
                    doFinal(message)
                }
            }
        val open: (ByteArray) -> ByteArray = {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, key, spec)
                doFinal(it)
            }
        }
        check(record.measure(Phase.DECRYPT) { open(sealed) }.contentEquals(message))
        try {
            open(altered(sealed))
            error("Modified AES-GCM ciphertext was accepted")
        } catch (_: AEADBadTagException) {
            return Outcome(
                setOf(Check.PLAINTEXT_MATCH, Check.ALTERED_CIPHERTEXT_REJECTED),
                listOf(
                    ByteSize(Item.SECRET_KEY, bits / 8, Encoding.RAW),
                    ByteSize(Item.CIPHERTEXT, sealed.size, Encoding.GCM_WITH_TAG),
                    ByteSize(Item.NONCE, nonce.size, Encoding.RAW),
                ),
            )
        }
    }
}

private class Digest(private val algorithm: String) : Hashing, CryptoExperiment {
    override fun capability() =
        jcaCapability({ MessageDigest.getInstance(algorithm).provider.name })

    override fun digest(message: ByteArray): ByteArray =
        MessageDigest.getInstance(algorithm).digest(message)

    override fun run(record: OperationTimer, message: ByteArray): Outcome {
        val result = record.measure(Phase.DIGEST) { digest(message) }
        check(!MessageDigest.isEqual(result, digest(altered(message))))
        return Outcome(
            setOf(Check.DIGEST_CHANGES),
            listOf(ByteSize(Item.DIGEST, result.size, Encoding.RAW)),
        )
    }
}

private class Hmac(private val random: SecureRandom) : CryptoExperiment {
    private val scheme = "HmacSHA256"

    override fun capability() =
        jcaCapability(
            { Mac.getInstance(scheme).provider.name },
            { KeyGenerator.getInstance(scheme).provider.name },
        )

    override fun run(record: OperationTimer, message: ByteArray): Outcome {
        val key =
            record.measure(Phase.KEY_GENERATION) {
                KeyGenerator.getInstance(scheme).run {
                    init(256, random)
                    generateKey()
                }
            }
        val authenticate: (ByteArray) -> ByteArray = {
            Mac.getInstance(scheme).run {
                init(key)
                doFinal(it)
            }
        }
        val tag = record.measure(Phase.AUTHENTICATE) { authenticate(message) }
        check(record.measure(Phase.VERIFY) { MessageDigest.isEqual(tag, authenticate(message)) })
        check(!MessageDigest.isEqual(tag, authenticate(altered(message))))
        return Outcome(
            setOf(Check.AUTHENTIC_MESSAGE, Check.ALTERED_MESSAGE_REJECTED),
            listOf(
                ByteSize(Item.SECRET_KEY, 32, Encoding.RAW),
                ByteSize(Item.MAC, tag.size, Encoding.RAW),
            ),
        )
    }
}
