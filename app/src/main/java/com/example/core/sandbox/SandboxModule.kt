package com.example.core.sandbox

import android.util.Log
import com.example.core.diagnostics.DiagnosticErrorEntry
import com.example.core.diagnostics.DiagnosticsErrorStore
import com.example.core.diagnostics.ErrorAuthorizationPolicy
import com.example.core.diagnostics.ErrorSeverity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Isolated execution boundary for every Grafeno subsystem.
 * Guarantees that an unhandled failure in one module (e.g. thumbnail decoding,
 * subtitle parsing, folder scanning, or codec initialization) never crashes
 * sibling modules or the 120FPS UI shell.
 */
enum class SandboxId(val label: String) {
    STORAGE("Storage & SAF"),
    THUMBNAIL("Thumbnail & Palette"),
    SUBTITLE("Subtitles"),
    PLAYER("Media3 Engine"),
    DATABASE("Local Vault"),
    METADATA_AGENT("Agente Metadatos & IA"),
}

enum class SandboxStatus {
    HEALTHY,
    DEGRADED,
}

enum class WorkPriority(val rank: Int) {
    HERO(0),
    VISIBLE(1),
    BACKGROUND(2),
}

data class SandboxDiagnostic(
    val sandboxId: SandboxId,
    val status: SandboxStatus,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

sealed class SandboxResult<out T> {
    data class Success<T>(val data: T) : SandboxResult<T>()

    data class IsolatedFailure(
        val sandboxId: SandboxId,
        val message: String,
        val cause: Throwable? = null,
    ) : SandboxResult<Nothing>()

    fun getOrNull(): T? = (this as? Success)?.data
}

class SandboxSupervisor(
    private val errorStore: DiagnosticsErrorStore? = null,
) {
    private val _diagnostics = MutableStateFlow<Map<SandboxId, SandboxDiagnostic>>(
        SandboxId.entries.associateWith { id ->
            SandboxDiagnostic(id, SandboxStatus.HEALTHY, "Operativo")
        },
    )
    val diagnostics: StateFlow<Map<SandboxId, SandboxDiagnostic>> = _diagnostics.asStateFlow()

    val errorEntries: StateFlow<List<DiagnosticErrorEntry>> =
        errorStore?.entries ?: MutableStateFlow(emptyList())

    val authorizationPolicy: StateFlow<ErrorAuthorizationPolicy> =
        errorStore?.policy ?: MutableStateFlow(ErrorAuthorizationPolicy())

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        runCatching { Log.e("SandboxSupervisor", "Uncaught isolated coroutine error", throwable) }
        errorStore?.recordIncident(
            sandboxId = SandboxId.PLAYER,
            severity = ErrorSeverity.CRITICAL,
            message = throwable.localizedMessage ?: "Error asíncrono aislado",
            detail = "${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}",
            wasAutoRepaired = false,
        )
    }

    val isolatedScope: CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + exceptionHandler,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val serialStorageDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    @OptIn(ExperimentalCoroutinesApi::class)
    val boundedMediaDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4)

    @OptIn(ExperimentalCoroutinesApi::class)
    val boundedComputeDispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(2)

    fun updateErrorAuthorizationPolicy(
        errorLoggingAuthorized: Boolean,
        autoSelfHealEnabled: Boolean,
    ) {
        errorStore?.updatePolicy(
            errorLoggingAuthorized = errorLoggingAuthorized,
            autoSelfHealEnabled = autoSelfHealEnabled,
        )
    }

    fun isAutoSelfHealEnabled(): Boolean = errorStore?.isAutoSelfHealEnabled() ?: true

    fun isErrorLoggingAuthorized(): Boolean = errorStore?.isLoggingAuthorized() ?: true

    fun clearErrorHistory(): Long = errorStore?.clearHistory() ?: 0L

    fun getErrorLogSizeBytes(): Long = errorStore?.getLogFileSizeBytes() ?: 0L

    fun installCrashGuard() {
        errorStore?.installUncaughtCrashGuard()
    }

    suspend fun <T> runIsolated(
        sandboxId: SandboxId,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        fallbackMessage: String = "Error aislado en ${sandboxId.label}",
        block: suspend () -> T,
    ): SandboxResult<T> {
        return try {
            val result = withContext(dispatcher) { block() }
            markHealthy(sandboxId)
            SandboxResult.Success(result)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val msg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackMessage
            val cleanMsg = DiagnosticsErrorStore.sanitizeDiagnosticText(msg)
            runCatching { Log.w("Sandbox[${sandboxId.name}]", cleanMsg, t) }
            markDegraded(
                sandboxId = sandboxId,
                message = cleanMsg,
                detail = "${t.javaClass.simpleName}: ${t.message.orEmpty()}",
                severity = ErrorSeverity.WARNING,
            )
            SandboxResult.IsolatedFailure(sandboxId, cleanMsg, t)
        }
    }

    fun markHealthy(sandboxId: SandboxId) {
        _diagnostics.update { current ->
            current + (sandboxId to SandboxDiagnostic(sandboxId, SandboxStatus.HEALTHY, "Operativo"))
        }
    }

    fun markDegraded(
        sandboxId: SandboxId,
        message: String,
        detail: String = "",
        severity: ErrorSeverity = ErrorSeverity.WARNING,
    ) {
        val cleanMsg = DiagnosticsErrorStore.sanitizeDiagnosticText(message)
        _diagnostics.update { current ->
            current + (sandboxId to SandboxDiagnostic(sandboxId, SandboxStatus.DEGRADED, cleanMsg))
        }
        errorStore?.recordIncident(
            sandboxId = sandboxId,
            severity = severity,
            message = cleanMsg,
            detail = detail,
            wasAutoRepaired = false,
        )
    }

    fun recordAutoRepaired(
        sandboxId: SandboxId,
        rootCause: String,
        repairAction: String,
        severity: ErrorSeverity = ErrorSeverity.INFO,
    ) {
        errorStore?.recordIncident(
            sandboxId = sandboxId,
            severity = severity,
            message = rootCause,
            detail = "",
            wasAutoRepaired = true,
            repairActionApplied = repairAction,
        )
        markHealthy(sandboxId)
    }

    fun markModuleRepaired(sandboxId: SandboxId, repairAction: String) {
        markHealthy(sandboxId)
        errorStore?.markModuleRecovered(sandboxId, repairAction)
    }
}
