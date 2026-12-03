package dev.navalcode.pqlab.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.generators.MLDSAKeyPairGenerator
import org.bouncycastle.crypto.generators.MLKEMKeyPairGenerator
import org.bouncycastle.crypto.kems.MLKEMExtractor
import org.bouncycastle.crypto.kems.MLKEMGenerator
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.crypto.params.MLDSAKeyGenerationParameters
import org.bouncycastle.crypto.params.MLDSAParameters
import org.bouncycastle.crypto.params.MLDSAPrivateKeyParameters
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters
import org.bouncycastle.crypto.params.MLKEMKeyGenerationParameters
import org.bouncycastle.crypto.params.MLKEMParameters
import org.bouncycastle.crypto.params.MLKEMPrivateKeyParameters
import org.bouncycastle.crypto.params.MLKEMPublicKeyParameters
import org.bouncycastle.crypto.params.ParametersWithRandom
import org.bouncycastle.crypto.signers.MLDSASigner

enum class ExchangeKind(val label: String, val algorithm: String) {
    OFFER("kem-offer", "ML-KEM-768"),
    CONFIRMATION("kem-proof", "ML-KEM-768"),
    SIGNED("signed", "ML-DSA-65"),
}

class ExchangePacket(
    val kind: ExchangeKind,
    publicKey: ByteArray,
    payload: ByteArray? = null,
    proof: ByteArray? = null,
) {
    val publicKey: ByteArray = publicKey.copyOf()
    val payload: ByteArray? = payload?.copyOf()
    val proof: ByteArray? = proof?.copyOf()

    init {
        when (kind) {
            ExchangeKind.OFFER ->
                require(publicKey.size == 1184 && payload == null && proof == null)
            ExchangeKind.CONFIRMATION ->
                require(
                    publicKey.size == 1184 &&
                        payload?.size == 1088 &&
                        proof?.size == 12 + syntheticMessage().size + 16,
                )
            ExchangeKind.SIGNED ->
                require(
                    publicKey.size == 1952 &&
                        payload != null &&
                        payload.size in 1..1024 &&
                        proof?.size == 3309,
                )
        }
    }

    fun replacingPayload(changed: ByteArray): ExchangePacket =
        ExchangePacket(kind, publicKey, changed, proof)

    companion object {
        const val MAX_BYTES = 16_384

        fun syntheticMessage(): ByteArray =
            "PQLab | fixed synthetic message | 2026".encodeToByteArray()
    }
}

class ExchangeSession(private val random: SecureRandom = SecureRandom()) : AutoCloseable {
    private var offer: MLKEMPrivateKeyParameters? = null

    fun createOffer(): ExchangePacket {
        check(offer == null)
        val pair =
            MLKEMKeyPairGenerator()
                .apply {
                    init(MLKEMKeyGenerationParameters(random, MLKEMParameters.ml_kem_768))
                }
                .generateKeyPair()
        offer = pair.private as MLKEMPrivateKeyParameters
        return ExchangePacket(ExchangeKind.OFFER, (pair.public as MLKEMPublicKeyParameters).encoded)
    }

    fun encapsulate(packet: ExchangePacket): ExchangePacket {
        require(packet.kind == ExchangeKind.OFFER)
        val key = MLKEMPublicKeyParameters(MLKEMParameters.ml_kem_768, packet.publicKey)
        val result = MLKEMGenerator(random).generateEncapsulated(key)
        try {
            val ciphertext = result.encapsulation
            val secret = result.secret
            try {
                val nonce = ByteArray(12).also(random::nextBytes)
                val transcript = packet.publicKey + ciphertext
                val proof =
                    seal(
                        secret,
                        transcript,
                        nonce,
                        ExchangePacket.syntheticMessage(),
                        Cipher.ENCRYPT_MODE,
                    )
                return ExchangePacket(
                    ExchangeKind.CONFIRMATION,
                    packet.publicKey,
                    ciphertext,
                    nonce + proof,
                )
            } finally {
                secret.fill(0)
            }
        } finally {
            result.destroy()
        }
    }

    fun confirm(packet: ExchangePacket) {
        val key = checkNotNull(offer)
        require(
            packet.kind == ExchangeKind.CONFIRMATION &&
                MessageDigest.isEqual(packet.publicKey, key.publicKey),
        )
        val ciphertext = checkNotNull(packet.payload)
        val proof = checkNotNull(packet.proof)
        val secret = MLKEMExtractor(key).extractSecret(ciphertext)
        try {
            val plaintext =
                seal(
                    secret,
                    packet.publicKey + ciphertext,
                    proof.copyOfRange(0, 12),
                    proof.copyOfRange(12, proof.size),
                    Cipher.DECRYPT_MODE,
                )
            check(MessageDigest.isEqual(ExchangePacket.syntheticMessage(), plaintext))
        } finally {
            secret.fill(0)
        }
        close()
    }

    fun sign(message: ByteArray = ExchangePacket.syntheticMessage()): ExchangePacket {
        require(message.size in 1..1024)
        val pair =
            MLDSAKeyPairGenerator()
                .apply {
                    init(MLDSAKeyGenerationParameters(random, MLDSAParameters.ml_dsa_65))
                }
                .generateKeyPair()
        val key = pair.private as MLDSAPrivateKeyParameters
        try {
            val signature =
                MLDSASigner().run {
                    init(true, ParametersWithRandom(key, random))
                    update(message, 0, message.size)
                    generateSignature()
                }
            return ExchangePacket(
                ExchangeKind.SIGNED,
                (pair.public as MLDSAPublicKeyParameters).encoded,
                message,
                signature,
            )
        } finally {
            key.destroy()
        }
    }

    fun verify(packet: ExchangePacket): Boolean {
        require(packet.kind == ExchangeKind.SIGNED)
        val key = MLDSAPublicKeyParameters(MLDSAParameters.ml_dsa_65, packet.publicKey)
        val message = checkNotNull(packet.payload)
        return MLDSASigner().run {
            init(false, key)
            update(message, 0, message.size)
            verifySignature(checkNotNull(packet.proof))
        }
    }

    override fun close() {
        offer?.destroy()
        offer = null
    }

    private fun seal(
        secret: ByteArray,
        transcript: ByteArray,
        nonce: ByteArray,
        input: ByteArray,
        mode: Int,
    ): ByteArray {
        val salt = MessageDigest.getInstance("SHA-256").digest(transcript)
        val bytes = ByteArray(32)
        val hkdf = HKDFBytesGenerator(SHA256Digest())
        hkdf.init(
            HKDFParameters(
                secret,
                salt,
                "PQLab ML-KEM-768 AES-256-GCM proof v1".encodeToByteArray(),
            ),
        )
        hkdf.generateBytes(bytes, 0, bytes.size)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode, SecretKeySpec(bytes, "AES"), GCMParameterSpec(128, nonce))
            cipher.updateAAD(transcript)
            return cipher.doFinal(input)
        } finally {
            bytes.fill(0)
        }
    }
}
