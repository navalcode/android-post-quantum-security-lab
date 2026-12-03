package dev.navalcode.pqlab

import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.navalcode.pqlab.core.ExchangeKind
import dev.navalcode.pqlab.core.ExchangePacket
import dev.navalcode.pqlab.core.ExchangeSession
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ExchangeState(
    val packet: ExchangePacket? = null,
    val pending: Boolean = false,
    val busy: Boolean = false,
    @param:StringRes val notice: Int? = null,
)

internal class ExchangeModel(private val app: Application) : AndroidViewModel(app) {
    private val session = ExchangeSession()
    private val mutable = MutableStateFlow(ExchangeState())
    val state = mutable.asStateFlow()

    fun createOffer() = operate { current ->
        current.copy(
            packet = session.createOffer(),
            pending = true,
            notice = R.string.exchange_offer_ready,
        )
    }

    fun sign() = operate { current ->
        current.copy(packet = session.sign(), notice = R.string.exchange_signed)
    }

    fun clear() = operate {
        session.close()
        ExchangeState()
    }

    fun importFile(uri: Uri) = operate { current ->
        val data =
            checkNotNull(app.contentResolver.openInputStream(uri)).use { input ->
                val output = ByteArrayOutputStream()
                val block = ByteArray(4096)
                while (true) {
                    val read = input.read(block)
                    if (read < 0) break
                    require(output.size() + read <= ExchangePacket.MAX_BYTES)
                    output.write(block, 0, read)
                }
                output.toByteArray()
            }
        val packet = ExchangeCodec.read(data)
        when (packet.kind) {
            ExchangeKind.OFFER ->
                current.copy(
                    packet = session.encapsulate(packet),
                    notice = R.string.exchange_response_ready,
                )
            ExchangeKind.CONFIRMATION -> {
                session.confirm(packet)
                current.copy(packet = null, pending = false, notice = R.string.exchange_confirmed)
            }
            ExchangeKind.SIGNED -> {
                val valid = session.verify(packet)
                if (valid) {
                    val modified = checkNotNull(packet.payload).copyOf()
                    modified[0] = (modified[0].toInt() xor 1).toByte()
                    check(!session.verify(packet.replacingPayload(modified)))
                }
                current.copy(
                    notice = if (valid) R.string.exchange_verified else R.string.exchange_rejected,
                )
            }
        }
    }

    fun export(uri: Uri) = operate { current ->
        val packet = checkNotNull(current.packet)
        checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use {
            it.write(ExchangeCodec.write(packet))
        }
        current.copy(notice = R.string.saved)
    }

    override fun onCleared() {
        synchronized(session) { session.close() }
        super.onCleared()
    }

    private fun operate(action: (ExchangeState) -> ExchangeState) {
        val current = mutable.value
        if (current.busy) return
        mutable.value = current.copy(busy = true, notice = null)
        viewModelScope.launch {
            try {
                mutable.value =
                    withContext(Dispatchers.IO) { synchronized(session) { action(current) } }
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(busy = false) }
                throw cancelled
            } catch (_: Exception) {
                mutable.value = current.copy(notice = R.string.exchange_failed)
            }
        }
    }
}

@Composable
internal fun ExchangeScreen(model: ExchangeModel, back: () -> Unit) = LabPage {
    val state by model.state.collectAsStateWithLifecycle()
    val open =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
            it?.let(model::importFile)
        }
    val save =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) {
            it?.let(model::export)
        }

    OutlinedButton(onClick = back) { Text(stringResource(R.string.back_overview)) }
    Intro(R.string.exchange_title, R.string.exchange_intro)
    Panel {
        Text(stringResource(R.string.exchange_kem))
        Button(onClick = model::createOffer, enabled = !state.pending && !state.busy) {
            Text(stringResource(R.string.exchange_create_offer))
        }
        if (state.pending) {
            Text(stringResource(R.string.exchange_pending))
            OutlinedButton(onClick = model::clear, enabled = !state.busy) {
                Text(stringResource(R.string.exchange_clear))
            }
        }
    }
    Panel {
        Text(stringResource(R.string.exchange_signature))
        Button(onClick = model::sign, enabled = !state.busy) {
            Text(stringResource(R.string.exchange_sign))
        }
    }
    Panel {
        OutlinedButton(
            onClick = { open.launch(arrayOf("application/json", "application/octet-stream")) },
            enabled = !state.busy,
        ) {
            Text(stringResource(R.string.exchange_import))
        }
        val packet = state.packet
        if (packet != null) {
            DataRow(stringResource(R.string.exchange_ready), packet.kind.algorithm)
            Button(
                onClick = { save.launch("pqlab-${packet.kind.label}.json") },
                enabled = !state.busy,
            ) {
                Text(stringResource(R.string.exchange_export))
            }
        }
        if (state.busy) StatusText(R.string.working)
        state.notice?.let {
            StatusText(
                it,
                error = it == R.string.exchange_failed || it == R.string.exchange_rejected,
            )
        }
    }
}
