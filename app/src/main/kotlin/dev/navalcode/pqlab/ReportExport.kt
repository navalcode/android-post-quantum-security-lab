package dev.navalcode.pqlab

import dev.navalcode.pqlab.core.Report
import org.json.JSONArray
import org.json.JSONObject

internal fun serializeReport(report: Report, api: Int, format: ExportFormat): String =
    when (format) {
        ExportFormat.JSON -> reportJson(report, api)
        ExportFormat.CSV -> reportCsv(report, api)
    }

private fun reportJson(report: Report, api: Int): String =
    JSONObject()
        .apply {
            put("schema", 1)
            put("algorithm", report.algorithm.label)
            put("provider", report.provider)
            put("androidApi", api)
            put("datasetBytes", report.datasetBytes)
            put("warmups", report.warmups)
            put("samples", report.samples)
            put("checks", JSONArray(report.outcome.checks.map { it.name }))
            put(
                "timings",
                JSONArray(
                    report.timings.map { timing ->
                        JSONObject().apply {
                            put("phase", timing.phase.name)
                            put("medianNs", timing.medianNs)
                            put("p95Ns", timing.p95Ns)
                            put("minNs", timing.minNs)
                            put("maxNs", timing.maxNs)
                        }
                    },
                ),
            )
            put(
                "sizes",
                JSONArray(
                    report.outcome.sizes.map { size ->
                        JSONObject().apply {
                            put("item", size.item.name)
                            put("bytes", size.count)
                            put("encoding", size.encoding.name)
                        }
                    },
                ),
            )
        }
        .toString(2) + "\n"

private fun reportCsv(report: Report, api: Int): String = buildString {
    val context =
        listOf(
            "1",
            report.algorithm.label,
            report.provider,
            api.toString(),
            report.datasetBytes.toString(),
            report.warmups.toString(),
            report.samples.toString(),
        )
    fun row(vararg fields: String) {
        appendLine(
            (context + fields).joinToString(",") { value ->
                val safe =
                    if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$value"
                    else value
                "\"${safe.replace("\"", "\"\"")}\""
            },
        )
    }
    appendLine(
        "schema,algorithm,provider,android_api,dataset_bytes,warmups,samples,kind,item,encoding,bytes,median_ns,p95_ns,min_ns,max_ns",
    )
    report.timings.forEach {
        row(
            "timing",
            it.phase.name,
            "",
            "",
            it.medianNs.toString(),
            it.p95Ns.toString(),
            it.minNs.toString(),
            it.maxNs.toString(),
        )
    }
    report.outcome.sizes.forEach {
        row("size", it.item.name, it.encoding.name, it.count.toString(), "", "", "", "")
    }
    report.outcome.checks.forEach { row("check", it.name, "", "", "", "", "", "") }
}
