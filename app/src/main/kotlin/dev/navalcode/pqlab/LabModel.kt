package dev.navalcode.pqlab

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.navalcode.pqlab.core.Algorithm
import dev.navalcode.pqlab.core.ExperimentRunner
import dev.navalcode.pqlab.core.Family
import dev.navalcode.pqlab.core.KeyEvidence
import dev.navalcode.pqlab.core.Policy
import dev.navalcode.pqlab.core.Report
import dev.navalcode.pqlab.core.createRegistry
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.cert.X509Certificate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Application.checklistStore by preferencesDataStore(name = "security_checklist")
private val completedItems = stringSetPreferencesKey("completed")

private const val BENCHMARK_SAMPLES = 20
private const val BENCHMARK_WARMUPS = 3

enum class RunState {
    READY,
    RUNNING,
    FAILED,
}

enum class FileState {
    SAVED,
    ERROR,
    CHECKLIST_ERROR,
}

enum class ExportFormat(val extension: String, val mediaType: String) {
    JSON("json", "application/json"),
    CSV("csv", "text/csv"),
}

data class TlsAttempt(
    val endpoint: LabEndpoint?,
    val observation: TlsObservation? = null,
    val error: TlsError? = null,
)

data class LabState(
    val device: DeviceSnapshot? = null,
    val reports: Map<Algorithm, Report> = emptyMap(),
    val activeAlgorithm: Algorithm? = null,
    val cryptoState: RunState = RunState.READY,
    val keyState: RunState = RunState.READY,
    val keyEvidence: KeyEvidence? = null,
    val tlsBusy: Boolean = false,
    val caLoaded: Boolean = false,
    val tlsAttempts: List<TlsAttempt> = emptyList(),
    val fileState: FileState? = null,
)

class LabModel(private val app: Application) : AndroidViewModel(app) {
    private val registry = createRegistry()
    private val runner = ExperimentRunner(registry)
    private val tls = TlsLab()
    private val keyProbe = AndroidKeyProbe()
    private val mutableState = MutableStateFlow(LabState())
    val state = mutableState.asStateFlow()

    private var localAuthority: X509Certificate? = null
    private var runningExperiment: Job? = null
    private var runningTls: Job? = null

    val checklist =
        app.checklistStore.data
            .catch { failure ->
                if (failure !is IOException) throw failure
                markFileState(FileState.CHECKLIST_ERROR)
            }
            .map { it[completedItems].orEmpty() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        viewModelScope.launch {
            val device =
                withContext(Dispatchers.IO) {
                    readDevice(app, Algorithm.entries.associateWith(registry::capability))
                }
            mutableState.update { it.copy(device = device) }
        }
    }

    fun runExperiment(algorithm: Algorithm, benchmark: Boolean) {
        if (runningExperiment?.isActive == true) return
        mutableState.update {
            it.copy(
                activeAlgorithm = algorithm,
                cryptoState = RunState.RUNNING,
                reports = it.reports - algorithm,
            )
        }
        runningExperiment = viewModelScope.launch {
            try {
                val report =
                    withContext(Dispatchers.Default) {
                        val context = currentCoroutineContext()
                        runner.run(
                            algorithm,
                            if (algorithm.family == Family.POST_QUANTUM) {
                                Policy.POST_QUANTUM_ONLY
                            } else {
                                Policy.ANY_EXPLICIT_ALGORITHM
                            },
                            samples = if (benchmark) BENCHMARK_SAMPLES else 1,
                            warmups = if (benchmark) BENCHMARK_WARMUPS else 0,
                            checkpoint = { context.ensureActive() },
                        )
                    }
                mutableState.update {
                    it.copy(
                        cryptoState = RunState.READY,
                        reports = it.reports + (algorithm to report),
                    )
                }
            } catch (cancelled: CancellationException) {
                mutableState.update { it.copy(cryptoState = RunState.READY) }
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(cryptoState = RunState.FAILED) }
            }
        }
    }

    fun cancelExperiment() {
        runningExperiment?.cancel()
    }

    fun inspectKey() {
        if (state.value.keyState == RunState.RUNNING) return
        mutableState.update { it.copy(keyState = RunState.RUNNING, keyEvidence = null) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { keyProbe.testKey() }
                mutableState.update { it.copy(keyState = RunState.READY, keyEvidence = result) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(keyState = RunState.FAILED) }
            }
        }
    }

    fun importAuthority(uri: Uri) {
        if (runningTls?.isActive == true || !BuildConfig.DEBUG) return
        localAuthority = null
        startTls {
            try {
                localAuthority =
                    withContext(Dispatchers.IO) { tls.parseAuthority(readSmallFile(uri)) }
                mutableState.update { it.copy(caLoaded = true) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                addAttempt(TlsAttempt(null, error = TlsError.INVALID_CA))
            }
        }
    }

    fun inspectPublic(origin: String) = startTls {
        addAttempt(attempt(null) { tls.inspectPublic(origin) })
    }

    fun compareLocal(host: LabHost, includePqLeaf: Boolean, provider: LabTlsProvider) {
        val authority = localAuthority ?: return
        startTls {
            val endpoints =
                if (includePqLeaf) LabEndpoint.entries
                else
                    listOf(
                        LabEndpoint.CLASSICAL,
                        LabEndpoint.HYBRID,
                    )
            for (endpoint in endpoints) {
                addAttempt(
                    attempt(endpoint) { tls.inspectLocal(host, endpoint, authority, provider) },
                )
            }
        }
    }

    private fun startTls(task: suspend () -> Unit) {
        if (runningTls?.isActive == true) return
        mutableState.update {
            it.copy(tlsBusy = true, tlsAttempts = emptyList(), caLoaded = localAuthority != null)
        }
        runningTls = viewModelScope.launch {
            try {
                task()
            } finally {
                mutableState.update { it.copy(tlsBusy = false) }
            }
        }
    }

    private suspend fun attempt(
        endpoint: LabEndpoint?,
        observe: suspend () -> TlsObservation,
    ): TlsAttempt =
        try {
            TlsAttempt(endpoint, observation = withContext(Dispatchers.IO) { observe() })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: TlsLabException) {
            TlsAttempt(endpoint, error = failure.reason)
        } catch (_: Exception) {
            TlsAttempt(endpoint, error = TlsError.NETWORK)
        }

    private fun addAttempt(attempt: TlsAttempt) {
        mutableState.update { it.copy(tlsAttempts = it.tlsAttempts + attempt) }
    }

    private fun readSmallFile(uri: Uri): ByteArray =
        requireNotNull(app.contentResolver.openInputStream(uri)).use { input ->
            val data = ByteArrayOutputStream()
            val block = ByteArray(4096)
            while (true) {
                val count = input.read(block)
                if (count < 0) break
                require(data.size() + count <= 16_384)
                data.write(block, 0, count)
            }
            data.toByteArray()
        }

    fun setChecklistItem(id: String, checked: Boolean) {
        viewModelScope.launch {
            try {
                app.checklistStore.edit { storage ->
                    val current = storage[completedItems].orEmpty()
                    storage[completedItems] = if (checked) current + id else current - id
                }
            } catch (_: IOException) {
                markFileState(FileState.CHECKLIST_ERROR)
            }
        }
    }

    fun export(uri: Uri, report: Report, format: ExportFormat) =
        writeResult(uri) { serializeReport(report, Build.VERSION.SDK_INT, format) }

    fun exportTransport(uri: Uri, observation: TlsObservation, format: ExportFormat) =
        writeResult(uri) { serializeTransport(observation, format) }

    private fun writeResult(uri: Uri, encode: () -> String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val data = encode()
                    requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).use {
                        it.write(data.encodeToByteArray())
                    }
                }
                markFileState(FileState.SAVED)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                markFileState(FileState.ERROR)
            }
        }
    }

    fun markFileState(fileState: FileState?) {
        mutableState.update { it.copy(fileState = fileState) }
    }
}
