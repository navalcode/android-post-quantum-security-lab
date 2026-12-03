package dev.navalcode.pqlab

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.navalcode.pqlab.core.Algorithm
import dev.navalcode.pqlab.core.Check
import dev.navalcode.pqlab.core.Encoding
import dev.navalcode.pqlab.core.Family
import dev.navalcode.pqlab.core.Item
import dev.navalcode.pqlab.core.Phase
import dev.navalcode.pqlab.core.Report
import java.text.NumberFormat

@Composable
fun Experiments(state: LabState, model: LabModel) = LabPage {
    var algorithm by rememberSaveable { mutableStateOf(Algorithm.MLKEM768) }
    var benchmark by rememberSaveable { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var exporting by rememberSaveable { mutableStateOf<Algorithm?>(null) }
    val json =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            exporting
                ?.let { state.reports[it] }
                ?.let { report ->
                    if (uri != null) model.export(uri, report, ExportFormat.JSON)
                }
            exporting = null
        }
    val csv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri
            ->
            exporting
                ?.let { state.reports[it] }
                ?.let { report ->
                    if (uri != null) model.export(uri, report, ExportFormat.CSV)
                }
            exporting = null
        }
    val family = algorithm.family
    val isBusy = state.cryptoState == RunState.RUNNING
    val capabilities = state.device?.capabilities
    val selected = capabilities?.get(algorithm)
    Intro(R.string.experiments_title, R.string.experiments_intro)
    Panel {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = family == Family.POST_QUANTUM,
                onClick = { algorithm = Algorithm.MLKEM768 },
                label = { Text(stringResource(R.string.pq)) },
                enabled = !isBusy,
            )
            FilterChip(
                selected = family == Family.CLASSICAL,
                onClick = { algorithm = Algorithm.AES256 },
                label = { Text(stringResource(R.string.classical)) },
                enabled = !isBusy,
            )
        }
        Box {
            OutlinedButton(
                onClick = { open = true },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().testTag("choose_algorithm"),
            ) {
                Text("${algorithm.label}  ▾")
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                Algorithm.entries
                    .filter { it.family == family }
                    .forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                algorithm = option
                                open = false
                            },
                        )
                    }
            }
        }
        Text(
            stringResource(algorithm.description()),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DataRow(stringResource(R.string.provider), selected?.provider ?: "—")
        if (selected?.available == false) {
            StatusText(R.string.unsupported, error = true)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !benchmark,
                onClick = { benchmark = false },
                label = { Text(stringResource(R.string.single_run)) },
                enabled = !isBusy,
            )
            FilterChip(
                selected = benchmark,
                onClick = { benchmark = true },
                label = { Text(stringResource(R.string.benchmark)) },
                enabled = !isBusy,
            )
        }
        if (benchmark) Text(stringResource(R.string.benchmark_conditions))
        if (isBusy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            StatusText(R.string.working)
            OutlinedButton(onClick = model::cancelExperiment) {
                Text(stringResource(R.string.cancel_run))
            }
        } else {
            Button(
                onClick = { model.runExperiment(algorithm, benchmark) },
                enabled = selected?.available == true,
                modifier = Modifier.fillMaxWidth().testTag("run_experiment"),
            ) {
                Text(stringResource(R.string.run_experiment))
            }
        }
        if (state.cryptoState == RunState.FAILED && state.activeAlgorithm == algorithm) {
            StatusText(R.string.experiment_failure, error = true)
        }
    }
    val report = state.reports[algorithm]
    if (report != null) {
        ReportView(report)
        CompareBenchmarks(report, state.reports.values)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    exporting = algorithm
                    json.launch("pqlab-${algorithm.name.lowercase()}.json")
                },
            ) {
                Text(stringResource(R.string.export_json))
            }
            OutlinedButton(
                onClick = {
                    exporting = algorithm
                    csv.launch("pqlab-${algorithm.name.lowercase()}.csv")
                },
            ) {
                Text(stringResource(R.string.export_csv))
            }
        }
    } else if (!isBusy) {
        Panel { Text(stringResource(R.string.experiment_empty)) }
    }
}

@Composable
private fun ReportView(report: Report) {
    var p95 by rememberSaveable { mutableStateOf(false) }
    val display =
        NumberFormat.getNumberInstance().apply {
            maximumFractionDigits = 3
            minimumFractionDigits = 3
        }
    fun ms(nanos: Long): String = display.format(nanos / 1_000_000.0)
    Section(R.string.result_title)
    Panel(Modifier.testTag("experiment_result")) {
        report.outcome.checks.forEach { check ->
            Text("✓  ${stringResource(check.label())}", color = MaterialTheme.colorScheme.primary)
        }
        report.outcome.sizes.forEach { size ->
            DataRow(
                stringResource(size.item.label()),
                stringResource(
                    R.string.byte_format,
                    size.count,
                    stringResource(size.encoding.label()),
                ),
            )
        }
    }
    Section(R.string.timings)
    Panel {
        Text(
            stringResource(
                R.string.measured_conditions,
                report.samples,
                report.warmups,
                report.datasetBytes,
            ),
        )
        if (report.samples > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!p95, { p95 = false }, label = { Text(stringResource(R.string.median)) })
                FilterChip(p95, { p95 = true }, label = { Text(stringResource(R.string.p95)) })
            }
        }
        val longest = report.timings.maxOf { if (p95) it.p95Ns else it.medianNs }.coerceAtLeast(1)
        report.timings.forEach { timing ->
            val current = if (p95) timing.p95Ns else timing.medianNs
            DataRow(
                stringResource(timing.phase.label()),
                stringResource(R.string.duration_ms, ms(current)),
            )
            Box(
                Modifier.fillMaxWidth((current.toFloat() / longest).coerceIn(.02f, 1f))
                    .height(5.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            if (report.samples > 1) {
                Text(
                    stringResource(R.string.timing_range, ms(timing.minNs), ms(timing.maxNs)),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun CompareBenchmarks(report: Report, previous: Collection<Report>) {
    if (report.samples <= 1) return
    val phases = report.timings.map { it.phase }
    val comparable = previous.filter {
        it.samples == report.samples &&
            it.warmups == report.warmups &&
            it.algorithm.family == report.algorithm.family &&
            it.timings.map { timing -> timing.phase } == phases
    }
    if (comparable.size < 2) return
    val display =
        NumberFormat.getNumberInstance().apply {
            maximumFractionDigits = 3
            minimumFractionDigits = 3
        }
    Section(R.string.benchmark_compare)
    Panel {
        Text(stringResource(R.string.compare_conditions))
        for (result in comparable.sortedBy { it.algorithm.name }) {
            Text(result.algorithm.label, style = MaterialTheme.typography.titleMedium)
            result.timings.forEach { timing ->
                DataRow(
                    stringResource(timing.phase.label()),
                    stringResource(
                        R.string.duration_ms,
                        display.format(timing.medianNs / 1_000_000.0),
                    ),
                )
            }
        }
    }
}

@Composable
internal fun StatusText(label: Int, error: Boolean = false) {
    Text(
        stringResource(label),
        color =
            if (error) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private fun Algorithm.description(): Int =
    when (this) {
        Algorithm.MLKEM512,
        Algorithm.MLKEM768,
        Algorithm.MLKEM1024 -> R.string.info_kem
        Algorithm.MLDSA44,
        Algorithm.MLDSA65,
        Algorithm.MLDSA87 -> R.string.info_mldsa
        Algorithm.SLHDSA -> R.string.info_slhdsa
        Algorithm.RSA,
        Algorithm.ECDSA -> R.string.info_classic_sign
        Algorithm.ECDH,
        Algorithm.X25519 -> R.string.info_agreement
        Algorithm.AES128,
        Algorithm.AES256 -> R.string.info_aes
        Algorithm.SHA256,
        Algorithm.SHA512 -> R.string.info_hash
        Algorithm.HMAC -> R.string.info_hmac
    }

private fun Check.label(): Int =
    when (this) {
        Check.AUTHENTIC_MESSAGE -> R.string.check_authentic
        Check.ALTERED_MESSAGE_REJECTED -> R.string.check_altered_message
        Check.SECRETS_MATCH -> R.string.check_shared
        Check.ALTERED_CIPHERTEXT_REJECTED -> R.string.check_altered_cipher
        Check.IMPLICIT_REJECTION -> R.string.check_implicit
        Check.PLAINTEXT_MATCH -> R.string.check_plain
        Check.DIGEST_CHANGES -> R.string.check_digest
    }

private fun Item.label(): Int =
    when (this) {
        Item.PUBLIC_KEY -> R.string.item_public
        Item.PRIVATE_KEY -> R.string.item_private
        Item.SECRET_KEY -> R.string.item_secret
        Item.SIGNATURE -> R.string.item_signature
        Item.CIPHERTEXT -> R.string.item_cipher
        Item.SHARED_SECRET -> R.string.item_shared
        Item.NONCE -> R.string.item_nonce
        Item.DIGEST -> R.string.item_digest
        Item.MAC -> R.string.item_mac
    }

private fun Encoding.label(): Int =
    when (this) {
        Encoding.RAW -> R.string.encoding_raw
        Encoding.FIPS_EXPANDED -> R.string.encoding_fips
        Encoding.X509 -> R.string.encoding_x509
        Encoding.PKCS8 -> R.string.encoding_pkcs8
        Encoding.DER -> R.string.encoding_der
        Encoding.GCM_WITH_TAG -> R.string.encoding_gcm
    }

private fun Phase.label(): Int =
    when (this) {
        Phase.KEY_GENERATION -> R.string.phase_generate
        Phase.ENCAPSULATION -> R.string.phase_encapsulate
        Phase.DECAPSULATION -> R.string.phase_decapsulate
        Phase.SIGN -> R.string.phase_sign
        Phase.VERIFY -> R.string.phase_verify
        Phase.AGREEMENT -> R.string.phase_agreement
        Phase.ENCRYPT -> R.string.phase_encrypt
        Phase.DECRYPT -> R.string.phase_decrypt
        Phase.DIGEST -> R.string.phase_digest
        Phase.AUTHENTICATE -> R.string.phase_authenticate
    }
