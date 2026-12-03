package dev.navalcode.pqlab

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import dev.navalcode.pqlab.core.Algorithm
import dev.navalcode.pqlab.core.Capability
import dev.navalcode.pqlab.core.KeyEvidence
import dev.navalcode.pqlab.core.KeyLevel
import dev.navalcode.pqlab.core.SecureKeyManagement
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Security
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID

data class DeviceSnapshot(
    val device: String,
    val android: String,
    val api: Int,
    val patch: String,
    val providers: List<String>,
    val strongBoxFeature: Boolean,
    val keystore: Boolean,
    val nativeProbes: Map<String, String?>,
    val capabilities: Map<Algorithm, Capability>,
)

fun readDevice(
    context: Context,
    capabilities: Map<Algorithm, Capability>,
): DeviceSnapshot =
    DeviceSnapshot(
        device = "${Build.MANUFACTURER} ${Build.MODEL}",
        android = Build.VERSION.RELEASE,
        api = Build.VERSION.SDK_INT,
        patch = Build.VERSION.SECURITY_PATCH,
        providers = Security.getProviders().map { it.name },
        strongBoxFeature =
            context.packageManager.hasSystemFeature("android.hardware.strongbox_keystore"),
        keystore = runCatching { KeyStore.getInstance("AndroidKeyStore").load(null) }.isSuccess,
        nativeProbes =
            listOf("ML-KEM", "ML-DSA", "SLH-DSA").associateWith { name ->
                runCatching { KeyPairGenerator.getInstance(name).provider.name }.getOrNull()
            },
        capabilities = capabilities,
    )

class AndroidKeyProbe : SecureKeyManagement {
    override fun testKey(): KeyEvidence {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "pqlab.evidence.${UUID.randomUUID()}"
        try {
            val generator = KeyPairGenerator.getInstance("EC", "AndroidKeyStore")
            generator.initialize(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build(),
            )
            val pair = generator.generateKeyPair()
            val info =
                KeyFactory.getInstance("EC", "AndroidKeyStore")
                    .getKeySpec(pair.private, KeyInfo::class.java)
            val message = "PQLab Android Keystore probe".encodeToByteArray()
            val signed =
                Signature.getInstance("SHA256withECDSA").run {
                    initSign(pair.private)
                    update(message)
                    sign()
                }
            val verified =
                Signature.getInstance("SHA256withECDSA").run {
                    initVerify(pair.public)
                    update(message)
                    verify(signed)
                }
            return KeyEvidence(verified, keyLevel(info))
        } finally {
            store.deleteEntry(alias)
        }
    }

    @Suppress("DEPRECATION")
    private fun keyLevel(info: KeyInfo): KeyLevel =
        if (Build.VERSION.SDK_INT >= 31) {
            when (info.securityLevel) {
                KeyProperties.SECURITY_LEVEL_SOFTWARE -> KeyLevel.SOFTWARE
                KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> KeyLevel.TEE
                KeyProperties.SECURITY_LEVEL_STRONGBOX -> KeyLevel.STRONGBOX
                else -> KeyLevel.UNKNOWN
            }
        } else {
            if (info.isInsideSecureHardware) KeyLevel.HARDWARE_UNSPECIFIED else KeyLevel.SOFTWARE
        }
}
