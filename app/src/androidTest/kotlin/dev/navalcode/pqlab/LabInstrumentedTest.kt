package dev.navalcode.pqlab

import android.os.Build
import android.util.Base64
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.navalcode.pqlab.core.Algorithm
import dev.navalcode.pqlab.core.Check
import dev.navalcode.pqlab.core.ExperimentRunner
import dev.navalcode.pqlab.core.Family
import dev.navalcode.pqlab.core.Policy
import dev.navalcode.pqlab.core.createRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LabUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun runKemFromDashboard() {
        compose.onNodeWithTag("tab_experiments").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("run_experiment").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("run_experiment").performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("experiment_result").fetchSemanticsNodes().isNotEmpty()
        }
        val text = compose.activity.getString(R.string.check_shared)
        compose.onNodeWithText("✓  $text").assertExists()
    }

    @Test
    fun checklistUsesLocalProgressAndRetainsItOnRecreation() {
        compose.onNodeWithTag("tab_learn").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.hygiene_tab)).performClick()
        val progress = compose.activity.getString(R.string.hygiene_progress, 1, 9)
        val habit = compose.onNodeWithTag("habit_recovery")
        habit.performClick()
        compose.waitUntil(8_000) {
            runCatching { habit.assertIsOn() }.isSuccess
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(progress).assertExists()
        habit.assertIsOn().performClick()
    }
}

@RunWith(AndroidJUnit4::class)
class DeviceCryptoTest {
    @Test
    fun runsAllSevenPqcExperimentsOnAndroid() {
        val registry = createRegistry()
        val runner = ExperimentRunner(registry)
        for (algorithm in Algorithm.entries) {
            val available = registry.capability(algorithm).available
            if (algorithm.family == Family.POST_QUANTUM) assertTrue(available)
            if (available) {
                val report = runner.run(algorithm, Policy.ANY_EXPLICIT_ALGORITHM, 1, 0)
                assertFalse(report.outcome.checks.isEmpty())
            }
        }
    }

    @Test
    fun keystoreSignsWithGeneratedKey() {
        assertTrue(AndroidKeyProbe().testKey().verified)
    }

    @Test
    fun exportsOnlyAggregateObservations() {
        val report =
            ExperimentRunner(createRegistry())
                .run(Algorithm.MLKEM768, Policy.POST_QUANTUM_ONLY, 3, 1)
        val json = JSONObject(serializeReport(report, 37, ExportFormat.JSON))
        assertEquals(3, json.getInt("samples"))
        assertTrue(json.getJSONArray("checks").toString().contains(Check.IMPLICIT_REJECTION.name))
        assertEquals(4, json.getJSONArray("sizes").length())
        val csv = serializeReport(report, 37, ExportFormat.CSV)
        assertTrue(csv.contains("\"ENCAPSULATION\""))
        assertFalse(csv.contains("fixed synthetic message"))
        assertFalse(json.has("privateKey"))
    }

    @Test
    fun rejectsNonCertificateCaInput() {
        val error =
            assertThrows(TlsLabException::class.java) {
                TlsLab().parseAuthority("not a certificate".encodeToByteArray())
            }
        assertEquals(TlsError.INVALID_CA, error.reason)
    }
}

@RunWith(AndroidJUnit4::class)
class LocalTransportTest {
    @Test
    fun authenticatedLocalDiagnostics() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val encoded = arguments.getString("pqlabCa")
        assumeTrue("Requires the optional running TLS lab", encoded != null)
        val tls = TlsLab()
        val ca = tls.parseAuthority(Base64.decode(checkNotNull(encoded), Base64.DEFAULT))
        val host = LabHost.valueOf(arguments.getString("pqlabHost") ?: "EMULATOR")
        val androidTls13 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val provider = if (androidTls13) LabTlsProvider.PLATFORM else LabTlsProvider.BCJSSE
        val classical = tls.inspectLocal(host, LabEndpoint.CLASSICAL, ca, provider)
        assertEquals("TLSv1.3", classical.version)
        assertEquals("X25519", classical.serverGroup)
        assertTrue(classical.certificates.isNotEmpty())
        val hybrid =
            if (!androidTls13) null
            else
                try {
                    tls.inspectLocal(host, LabEndpoint.HYBRID, ca)
                } catch (failure: TlsLabException) {
                    if (arguments.getString("requireHybrid") == "true") throw failure
                    assertEquals(TlsError.HANDSHAKE, failure.reason)
                    android.util.Log.i("PQLabTest", "HYBRID=HANDSHAKE_FAILED")
                    null
                }
        if (hybrid != null) {
            assertEquals("X25519MLKEM768", hybrid.serverGroup)
            android.util.Log.i("PQLabTest", "HYBRID=${hybrid.serverGroup}")
        }
        val software = tls.inspectLocal(host, LabEndpoint.HYBRID, ca, LabTlsProvider.BCJSSE)
        assertEquals("X25519MLKEM768", software.serverGroup)
        assertEquals("BCJSSE", software.provider)
        android.util.Log.i("PQLabTest", "HYBRID_BCJSSE=${software.serverGroup}")
        val unknownAuthority =
            try {
                tls.inspectLocal(host, LabEndpoint.CLASSICAL, null, provider)
                null
            } catch (failure: TlsLabException) {
                failure.reason
            }
        assertEquals(TlsError.HANDSHAKE, unknownAuthority)
        if (arguments.getString("pqlabPqCert") == "true") {
            try {
                val pqLeaf = tls.inspectLocal(host, LabEndpoint.PQ_LEAF, ca, LabTlsProvider.BCJSSE)
                assertEquals("X25519MLKEM768", pqLeaf.serverGroup)
                android.util.Log.i("PQLabTest", "PQ_LEAF=${pqLeaf.certificates.first().publicKey}")
            } catch (failure: TlsLabException) {
                android.util.Log.i("PQLabTest", "PQ_LEAF=${failure.reason}")
            }
        }
    }
}
