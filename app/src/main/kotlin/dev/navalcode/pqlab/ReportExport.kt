package dev.navalcode.pqlab

import android.os.Build
import dev.navalcode.pqlab.core.Phase
import dev.navalcode.pqlab.core.Report
import org.json.JSONArray
import org.json.JSONObject

private data class Measurement(
    val phase: String,
    val median: Long,
    val p95: Long,
    val min: Long,
    val max: Long,
)

private data class MeasurementSize(val item: String, val bytes: Int, val encoding: String)

private class SharedReport(
    val algorithm: String,
    val provider: String,
    val api: Int,
    val datasetBytes: Int,
    val warmups: Int,
    val samples: Int,
    val checks: List<String>,
    val timings: List<Measurement>,
    val sizes: List<MeasurementSize>,
) {
    private val environment =
        linkedMapOf(
            "platform" to "android",
            "osVersion" to Build.VERSION.RELEASE,
            "model" to Build.MODEL,
            "processor" to
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL
                else Build.SUPPORTED_ABIS.firstOrNull().orEmpty()),
            "execution" to
                (if (Build.HARDWARE in setOf("ranchu", "goldfish")) "emulator"
                else "physical_or_unknown"),
            "conditions" to "interactive; monotonic clock; affinity and thermals uncontrolled",
        )

    fun encode(format: ExportFormat): String =
        when (format) {
            ExportFormat.JSON -> json()
            ExportFormat.CSV -> csv()
        }

    private fun json(): String =
        JSONObject()
            .apply {
                put("schema", 2)
                put("algorithm", algorithm)
                put("provider", provider)
                put("androidApi", api)
                put("environment", JSONObject(environment))
                put("datasetBytes", datasetBytes)
                put("warmups", warmups)
                put("samples", samples)
                put("checks", JSONArray(checks))
                put(
                    "timings",
                    JSONArray(
                        timings.map {
                            JSONObject().apply {
                                put("phase", it.phase)
                                put("medianNs", it.median)
                                put("p95Ns", it.p95)
                                put("minNs", it.min)
                                put("maxNs", it.max)
                            }
                        },
                    ),
                )
                put(
                    "sizes",
                    JSONArray(
                        sizes.map {
                            JSONObject().apply {
                                put("item", it.item)
                                put("bytes", it.bytes)
                                put("encoding", it.encoding)
                            }
                        },
                    ),
                )
            }
            .toString(2) + "\n"

    private fun csv(): String = buildString {
        val context =
            listOf("2", algorithm, provider) +
                environment.values +
                listOf(datasetBytes.toString(), warmups.toString(), samples.toString())
        fun row(vararg fields: String) {
            appendLine(
                (context + fields).joinToString(",") { value ->
                    val safe =
                        if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r', '\n'))
                            "'$value"
                        else value
                    "\"${safe.replace("\"", "\"\"")}\""
                },
            )
        }
        appendLine(
            "schema,algorithm,provider,platform,os_version,model,processor,execution,conditions,dataset_bytes,warmups,samples,kind,item,encoding,bytes,median_ns,p95_ns,min_ns,max_ns",
        )
        timings.forEach {
            row(
                "timing",
                it.phase,
                "",
                "",
                it.median.toString(),
                it.p95.toString(),
                it.min.toString(),
                it.max.toString(),
            )
        }
        sizes.forEach { row("size", it.item, it.encoding, it.bytes.toString(), "", "", "", "") }
        checks.forEach { row("check", it, "", "", "", "", "", "") }
    }
}

internal fun serializeReport(report: Report, api: Int, format: ExportFormat): String =
    SharedReport(
            report.algorithm.label,
            report.provider,
            api,
            if (
                report.timings.any {
                    it.phase == Phase.ENCAPSULATION || it.phase == Phase.AGREEMENT
                }
            )
                0
            else report.datasetBytes,
            report.warmups,
            report.samples,
            report.outcome.checks.map { it.name },
            report.timings.map {
                Measurement(it.phase.name, it.medianNs, it.p95Ns, it.minNs, it.maxNs)
            },
            report.outcome.sizes.map { MeasurementSize(it.item.name, it.count, it.encoding.name) },
        )
        .encode(format)

internal fun serializeTransport(observation: TlsObservation, format: ExportFormat): String =
    SharedReport(
            "TLS observation",
            "OkHttp / ${observation.provider}",
            Build.VERSION.SDK_INT,
            0,
            0,
            1,
            listOf(observation.serverGroup ?: "GROUP_NOT_EXPOSED"),
            listOf(
                    "TLS_HANDSHAKE" to observation.handshakeMs,
                    "TLS_CONNECTION" to observation.connectionMs,
                )
                .mapNotNull { (phase, value) ->
                    value?.let {
                        val ns = it * 1_000_000
                        Measurement(phase, ns, ns, ns, ns)
                    }
                },
            emptyList(),
        )
        .encode(format)
