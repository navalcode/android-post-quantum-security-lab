package dev.navalcode.pqlab

import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.navalcode.pqlab.core.Algorithm
import dev.navalcode.pqlab.core.ExchangeSession
import dev.navalcode.pqlab.core.ExperimentRunner
import dev.navalcode.pqlab.core.Policy
import dev.navalcode.pqlab.core.createRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExchangeBridgeTest {
    @Test
    fun verifiesPublicIosFixtureAndRejectsChangedBytes() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val packet = assets.open("ios-signed.json").use { ExchangeCodec.read(it.readBytes()) }
        ExchangeSession().use { exchange ->
            assertTrue(exchange.verify(packet))
            assertFalse(exchange.verify(packet.replacingPayload("altered".encodeToByteArray())))
        }
    }

    @Test
    fun nativeFileExchangeWithIos() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("pqlabBridge") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.filesDir, "pqlab-bridge").apply { mkdirs() }
        ExchangeSession().use { exchange ->
            File(directory, "android-offer.json")
                .writeBytes(ExchangeCodec.write(exchange.createOffer()))
            File(directory, "android-signed.json").writeBytes(ExchangeCodec.write(exchange.sign()))
            val deadline = SystemClock.elapsedRealtime() + 180_000
            val completed = File(directory, "ios-ready")
            while (!completed.exists() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(
                100,
            )
            assertTrue("The iOS simulator must finish the exchange first", completed.exists())
            val reply = ExchangeCodec.read(File(directory, "ios-proof.json").readBytes())
            exchange.confirm(reply)
            val signed = ExchangeCodec.read(File(directory, "ios-signed.json").readBytes())
            assertTrue(exchange.verify(signed))
            assertFalse(
                exchange.verify(
                    signed.replacingPayload("Altered synthetic message".encodeToByteArray()),
                ),
            )
        }
        val report =
            ExperimentRunner(createRegistry())
                .run(
                    Algorithm.MLKEM768,
                    Policy.POST_QUANTUM_ONLY,
                    samples = 20,
                    warmups = 3,
                )
        File(directory, "android-benchmark.json")
            .writeText(serializeReport(report, Build.VERSION.SDK_INT, ExportFormat.JSON))
        File(directory, "android-benchmark.csv")
            .writeText(serializeReport(report, Build.VERSION.SDK_INT, ExportFormat.CSV))
        val tls = TlsLab()
        val authority = tls.parseAuthority(File(directory, "ca.pem").readBytes())
        val classical = tls.inspectLocal(LabHost.EMULATOR, LabEndpoint.CLASSICAL, authority)
        val hybrid =
            tls.inspectLocal(LabHost.EMULATOR, LabEndpoint.HYBRID, authority, LabTlsProvider.BCJSSE)
        assertEquals("X25519", classical.serverGroup)
        assertEquals("X25519MLKEM768", hybrid.serverGroup)
        File(directory, "android-tls-classical.json")
            .writeText(serializeTransport(classical, ExportFormat.JSON))
        File(directory, "android-tls-hybrid.json")
            .writeText(serializeTransport(hybrid, ExportFormat.JSON))
        File(directory, "android-result.txt")
            .writeText(
                "KEM proof authenticated; iOS signature verified; altered message rejected; both TLS groups observed.",
            )
    }
}
