package dev.navalcode.pqlab

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.navalcode.pqlab.core.Family
import dev.navalcode.pqlab.core.KeyLevel
import java.text.DateFormat

@Composable
fun Connections(state: LabState, model: LabModel) = LabPage {
    var origin by rememberSaveable { mutableStateOf("https://example.com") }
    var host by rememberSaveable { mutableStateOf(LabHost.EMULATOR) }
    var pqLeaf by rememberSaveable { mutableStateOf(false) }
    var provider by rememberSaveable {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) LabTlsProvider.PLATFORM
            else LabTlsProvider.BCJSSE,
        )
    }
    val chooseAuthority =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) model.importAuthority(uri)
        }
    Intro(R.string.tls_title, R.string.tls_intro)
    Panel {
        Section(R.string.public_tls)
        OutlinedTextField(
            value = origin,
            onValueChange = { origin = it.take(512) },
            label = { Text(stringResource(R.string.https_origin)) },
            enabled = !state.tlsBusy,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { model.inspectPublic(origin) },
            enabled = !state.tlsBusy && origin.isNotBlank(),
            modifier = Modifier.testTag("inspect_https"),
        ) {
            Text(stringResource(R.string.inspect_https))
        }
    }
    if (BuildConfig.DEBUG) {
        Panel {
            Section(R.string.local_lab)
            Text(stringResource(R.string.local_intro))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabHost.entries.forEach { option ->
                    FilterChip(
                        selected = host == option,
                        onClick = { host = option },
                        label = { Text(option.address) },
                        enabled = !state.tlsBusy,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabTlsProvider.entries.forEach { option ->
                    FilterChip(
                        selected = provider == option,
                        onClick = { provider = option },
                        label = {
                            Text(
                                stringResource(
                                    if (option == LabTlsProvider.PLATFORM) R.string.tls_platform
                                    else R.string.tls_software,
                                ),
                            )
                        },
                        enabled = !state.tlsBusy,
                    )
                }
            }
            FilterChip(
                selected = pqLeaf,
                onClick = { pqLeaf = !pqLeaf },
                label = { Text(stringResource(R.string.include_pq_leaf)) },
                enabled = !state.tlsBusy,
            )
            DataRow(
                stringResource(R.string.local_ca),
                stringResource(if (state.caLoaded) R.string.ca_loaded else R.string.ca_missing),
            )
            OutlinedButton(
                onClick = { chooseAuthority.launch(arrayOf("*/*")) },
                enabled = !state.tlsBusy,
            ) {
                Text(stringResource(R.string.import_ca))
            }
            Button(
                onClick = { model.compareLocal(host, pqLeaf, provider) },
                enabled = !state.tlsBusy && state.caLoaded,
                modifier = Modifier.testTag("compare_tls"),
            ) {
                Text(stringResource(R.string.compare_tls))
            }
        }
    }
    if (state.tlsBusy) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        StatusText(R.string.working)
    }
    for (attempt in state.tlsAttempts) {
        Panel {
            Section(
                if (attempt.error == TlsError.INVALID_CA) R.string.local_lab
                else attempt.endpoint.resultTitle(),
            )
            val error = attempt.error
            if (error != null) {
                StatusText(error.label(), error = true)
            } else {
                TlsDetails(checkNotNull(attempt.observation), model)
            }
        }
    }
    if (!state.tlsBusy && state.tlsAttempts.isEmpty()) {
        Panel { Text(stringResource(R.string.tls_empty)) }
    }
}

@Composable
private fun TlsDetails(result: TlsObservation, model: LabModel) {
    val json =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) {
            it?.let { uri -> model.exportTransport(uri, result, ExportFormat.JSON) }
        }
    val csv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
            it?.let { uri -> model.exportTransport(uri, result, ExportFormat.CSV) }
        }
    val absent = stringResource(R.string.not_available)
    DataRow(stringResource(R.string.https_origin), result.authority)
    DataRow(stringResource(R.string.tls_version), result.version)
    DataRow(stringResource(R.string.cipher_suite), result.cipher)
    DataRow(stringResource(R.string.tls_provider), result.provider)
    DataRow(stringResource(R.string.http_protocol), "${result.protocol} · ${result.status}")
    DataRow(
        stringResource(R.string.connection_time),
        result.connectionMs?.let { stringResource(R.string.duration_ms, it.toString()) } ?: absent,
    )
    DataRow(
        stringResource(R.string.handshake_time),
        result.handshakeMs?.let { stringResource(R.string.duration_ms, it.toString()) } ?: absent,
    )
    DataRow(stringResource(R.string.negotiated_group), result.serverGroup ?: absent)
    DataRow(
        stringResource(R.string.hybrid_exchange),
        stringResource(
            when (result.serverGroup) {
                "X25519MLKEM768" -> R.string.server_observed_hybrid
                "X25519" -> R.string.server_observed_classical
                else -> R.string.not_available
            },
        ),
    )
    result.serverImplementation?.let { DataRow(stringResource(R.string.diagnostic_source), it) }
    if (result.connectionMs != null || result.handshakeMs != null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { json.launch("pqlab-tls.json") }) {
                Text(stringResource(R.string.export_json))
            }
            OutlinedButton(onClick = { csv.launch("pqlab-tls.csv") }) {
                Text(stringResource(R.string.export_csv))
            }
        }
    }

    for ((index, cert) in result.certificates.withIndex()) {
        Text(
            stringResource(R.string.certificate_number, index + 1),
            style = MaterialTheme.typography.titleMedium,
        )
        DataRow(stringResource(R.string.certificate_subject), cert.subject)
        DataRow(stringResource(R.string.certificate_issuer), cert.issuer)
        DataRow(stringResource(R.string.certificate_public), cert.publicKey)
        DataRow(stringResource(R.string.certificate_signature), cert.signature)
        DataRow(
            stringResource(R.string.certificate_expiry),
            DateFormat.getDateInstance(DateFormat.LONG).format(cert.expiry),
        )
    }
}

@Composable
fun DeviceScreen(state: LabState, model: LabModel, back: () -> Unit) = LabPage {
    OutlinedButton(onClick = back) { Text(stringResource(R.string.back_overview)) }
    Intro(R.string.device_title, R.string.device_intro)
    val device = state.device
    if (device == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        Panel {
            DataRow(stringResource(R.string.device_model), device.device)
            DataRow("Android", stringResource(R.string.android_api, device.android, device.api))
            DataRow(
                stringResource(R.string.patch_level),
                device.patch.ifBlank { stringResource(R.string.not_available) },
            )
            DataRow(stringResource(R.string.providers), device.providers.joinToString(", "))
            DataRow(
                "StrongBox",
                stringResource(
                    if (device.strongBoxFeature) R.string.feature_advertised
                    else R.string.feature_absent,
                ),
            )
        }
        Panel {
            Section(R.string.keystore_title)
            DataRow(
                "AndroidKeyStore",
                stringResource(
                    if (device.keystore) R.string.keystore_available else R.string.not_available,
                ),
            )
            Text(stringResource(R.string.keystore_intro))
            Button(
                onClick = model::inspectKey,
                enabled = device.keystore && state.keyState != RunState.RUNNING,
                modifier = Modifier.testTag("run_key_probe"),
            ) {
                Text(stringResource(R.string.run_key_probe))
            }
            when (state.keyState) {
                RunState.READY -> Unit
                RunState.RUNNING -> StatusText(R.string.working)
                RunState.FAILED -> StatusText(R.string.experiment_failure, error = true)
            }
            state.keyEvidence?.let {
                StatusText(
                    if (it.verified) R.string.keystore_verified else R.string.experiment_failure,
                    error = !it.verified,
                )
                DataRow(
                    stringResource(R.string.key_security_level),
                    stringResource(it.securityLevel.label()),
                )
            }
        }
        Panel {
            Section(R.string.native_pq_title)
            Text(stringResource(R.string.native_pq_intro))
            device.nativeProbes.forEach { (algorithm, provider) ->
                DataRow(algorithm, provider ?: stringResource(R.string.service_missing))
            }
        }
        Panel {
            Section(R.string.software_title)
            device.capabilities.forEach { (algorithm, capability) ->
                val location =
                    when {
                        !capability.available -> stringResource(R.string.unsupported)
                        algorithm.family == Family.POST_QUANTUM ->
                            stringResource(R.string.external_library)
                        else -> stringResource(R.string.platform_software)
                    }
                DataRow(algorithm.label, "$location · ${capability.provider}")
            }
        }
    }
}

private fun LabEndpoint?.resultTitle(): Int =
    when (this) {
        null -> R.string.public_tls
        LabEndpoint.CLASSICAL -> R.string.classical_endpoint
        LabEndpoint.HYBRID -> R.string.hybrid_endpoint
        LabEndpoint.PQ_LEAF -> R.string.pq_leaf_endpoint
    }

private fun TlsError.label(): Int =
    when (this) {
        TlsError.INVALID_URL -> R.string.error_origin
        TlsError.INVALID_CA -> R.string.error_ca
        TlsError.HANDSHAKE -> R.string.error_handshake
        TlsError.NETWORK -> R.string.error_connection
        TlsError.DIAGNOSTICS -> R.string.error_diagnostics
    }

private fun KeyLevel.label(): Int =
    when (this) {
        KeyLevel.SOFTWARE -> R.string.key_software
        KeyLevel.HARDWARE_UNSPECIFIED -> R.string.key_hardware
        KeyLevel.TEE -> R.string.key_tee
        KeyLevel.STRONGBOX -> R.string.key_strongbox
        KeyLevel.UNKNOWN -> R.string.not_available
    }
