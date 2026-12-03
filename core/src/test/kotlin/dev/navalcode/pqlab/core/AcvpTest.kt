package dev.navalcode.pqlab.core

import java.util.HexFormat
import java.util.Properties
import org.bouncycastle.crypto.kems.MLKEMExtractor
import org.bouncycastle.crypto.kems.MLKEMGenerator
import org.bouncycastle.crypto.params.MLDSAParameters
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters
import org.bouncycastle.crypto.params.MLKEMParameters
import org.bouncycastle.crypto.params.MLKEMPrivateKeyParameters
import org.bouncycastle.crypto.params.MLKEMPublicKeyParameters
import org.bouncycastle.crypto.params.ParametersWithContext
import org.bouncycastle.crypto.params.SLHDSAParameters
import org.bouncycastle.crypto.params.SLHDSAPublicKeyParameters
import org.bouncycastle.crypto.signers.MLDSASigner
import org.bouncycastle.crypto.signers.SLHDSASigner
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class AcvpTest {
    @Test
    fun mlKem768EncapsulationMatchesAcvp() {
        val vector = vector("mlkem768-encap")
        val key = MLKEMPublicKeyParameters(MLKEMParameters.ml_kem_768, vector.bytes("ek"))
        val result = MLKEMGenerator.internalGenerateEncapsulated(key, vector.bytes("m"))
        try {
            assertArrayEquals(vector.bytes("c"), result.encapsulation)
            assertArrayEquals(vector.bytes("k"), result.secret)
        } finally {
            result.destroy()
        }
    }

    @Test
    fun mlKem768DecapsulationMatchesAcvp() {
        val vector = vector("mlkem768-decap")
        val key = MLKEMPrivateKeyParameters(MLKEMParameters.ml_kem_768, vector.bytes("dk"))
        try {
            assertArrayEquals(
                vector.bytes("k"),
                MLKEMExtractor(key).extractSecret(vector.bytes("c")),
            )
        } finally {
            key.destroy()
        }
    }

    @Test
    fun mlDsa65AcceptsAndRejectsAcvpSignatures() {
        for (verdict in listOf("valid", "invalid")) {
            val vector = vector("mldsa65-$verdict")
            val key = MLDSAPublicKeyParameters(MLDSAParameters.ml_dsa_65, vector.bytes("pk"))
            val message = vector.bytes("message")
            val signer =
                MLDSASigner().apply {
                    init(false, ParametersWithContext(key, vector.bytes("context")))
                    update(message, 0, message.size)
                }
            assertEquals(
                vector.getProperty("testPassed").toBooleanStrict(),
                signer.verifySignature(vector.bytes("signature")),
            )
        }
    }

    @Test
    fun slhDsa128fAcceptsAndRejectsAcvpSignatures() {
        for (verdict in listOf("valid", "invalid")) {
            val vector = vector("slhdsa128f-$verdict")
            val key = SLHDSAPublicKeyParameters(SLHDSAParameters.sha2_128f, vector.bytes("pk"))
            val signer =
                SLHDSASigner().apply {
                    init(false, ParametersWithContext(key, vector.bytes("context")))
                }
            assertEquals(
                vector.getProperty("testPassed").toBooleanStrict(),
                signer.verifySignature(vector.bytes("message"), vector.bytes("signature")),
            )
        }
    }

    private fun vector(name: String): Properties =
        Properties().apply {
            checkNotNull(AcvpTest::class.java.getResourceAsStream("/acvp/$name.properties")).use {
                load(it)
            }
        }

    private fun Properties.bytes(key: String): ByteArray =
        HexFormat.of().parseHex(checkNotNull(getProperty(key)))
}
