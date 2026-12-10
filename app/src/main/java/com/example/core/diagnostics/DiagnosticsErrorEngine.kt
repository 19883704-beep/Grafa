package com.example.core.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.core.sandbox.SandboxId
import com.example.core.util.FormatUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ErrorSeverity(val label: String) {
    INFO("Info"),
    WARNING("Aviso"),
    CRITICAL("Crítico"),
}

@Serializable
data class DiagnosticErrorEntry(
    val id: String,
    val timestampMs: Long,
    val sandboxIdName: String,
    val severity: ErrorSeverity = ErrorSeverity.WARNING,
    val message: String,
    val detail: String = "",
    val wasAutoRepaired: Boolean = false,
    val repairActionApplied: String? = null,
    val occurrences: Int = 1,
) {
    val sandboxId: SandboxId?
        get() = SandboxId.entries.firstOrNull { it.name == sandboxIdName }
}

data class ErrorAuthorizationPolicy(
    val errorLoggingAuthorized: Boolean = true,
    val autoSelfHealEnabled: Boolean = true,
)

data class CacheLayerBreakdown(
    val thumbnailFiles: Int = 0,
    val thumbnailBytes: Long = 0L,
    val coilFiles: Int = 0,
    val coilBytes: Long = 0L,
    val metadataEntries: Int = 0,
    val tempFiles: Int = 0,
    val tempBytes: Long = 0L,
    val errorLogBytes: Long = 0L,
) {
    val totalBytes: Long
        get() = thumbnailBytes + coilBytes + tempBytes + errorLogBytes
}

/**
 * Local-only, privacy-sanitized error registry and crash guard for Grafeno.
 * Respects user authorization toggles before persisting any incident to disk,
 * redacts API keys/tokens automatically, and tracks auto-repaired recoveries.
 */
class DiagnosticsErrorStore(context: Context) {
    private val appContext = context.applicationContext
    private val diagnosticsDir = File(appContext.filesDir, "diagnostics").apply { mkdirs() }
    private val logFile = File(diagnosticsDir, "grafeno_error_log.json")
    private val lock = Any()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val _policy = MutableStateFlow(ErrorAuthorizationPolicy())
    val policy: StateFlow<ErrorAuthorizationPolicy> = _policy.asStateFlow()

    private val _entries = MutableStateFlow<List<DiagnosticErrorEntry>>(loadInitialEntries())
    val entries: StateFlow<List<DiagnosticErrorEntry>> = _entries.asStateFlow()

    @Volatile
    private var crashGuardInstalled = false

    fun updatePolicy(
        errorLoggingAuthorized: Boolean,
        autoSelfHealEnabled: Boolean,
    ) {
        _policy.value = ErrorAuthorizationPolicy(
            errorLoggingAuthorized = errorLoggingAuthorized,
            autoSelfHealEnabled = autoSelfHealEnabled,
        )
    }

    fun isLoggingAuthorized(): Boolean = _policy.value.errorLoggingAuthorized

    fun isAutoSelfHealEnabled(): Boolean = _policy.value.autoSelfHealEnabled

    fun recordIncident(
        sandboxId: SandboxId,
        severity: ErrorSeverity,
        message: String,
        detail: String = "",
        wasAutoRepaired: Boolean = false,
        repairActionApplied: String? = null,
    ): DiagnosticErrorEntry? {
        if (!_policy.value.errorLoggingAuthorized) {
            return null
        }
        val cleanMessage = sanitizeDiagnosticText(message).ifBlank { "Incidencia en ${sandboxId.label}" }
        val cleanDetail = sanitizeDiagnosticText(detail).take(240)
        val cleanRepair = repairActionApplied?.let { sanitizeDiagnosticText(it).take(160) }
        val now = System.currentTimeMillis()

        val entry = synchronized(lock) {
            val current = _entries.value.toMutableList()
            val existingIdx = current.indexOfFirst {
                it.sandboxIdName == sandboxId.name &&
                    it.message == cleanMessage &&
                    it.wasAutoRepaired == wasAutoRepaired &&
                    (now - it.timestampMs) < 120_000L
            }
            val resulting = if (existingIdx >= 0) {
                val prev = current[existingIdx]
                val updated = prev.copy(
                    timestampMs = now,
                    severity = if (severity.ordinal > prev.severity.ordinal) severity else prev.severity,
                    detail = cleanDetail.ifBlank { prev.detail },
                    repairActionApplied = cleanRepair ?: prev.repairActionApplied,
                    occurrences = prev.occurrences + 1,
                )
                current.removeAt(existingIdx)
                current.add(0, updated)
                updated
            } else {
                val created = DiagnosticErrorEntry(
                    id = UUID.randomUUID().toString().take(12),
                    timestampMs = now,
                    sandboxIdName = sandboxId.name,
                    severity = severity,
                    message = cleanMessage,
                    detail = cleanDetail,
                    wasAutoRepaired = wasAutoRepaired,
                    repairActionApplied = cleanRepair,
                    occurrences = 1,
                )
                current.add(0, created)
                created
            }
            val trimmed = current.take(MAX_STORED_ENTRIES)
            _entries.value = trimmed
            persistEntriesLocked(trimmed)
            resulting
        }
        return entry
    }

    fun markModuleRecovered(
        sandboxId: SandboxId,
        repairAction: String,
    ) {
        if (!_policy.value.errorLoggingAuthorized) return
        val cleanAction = sanitizeDiagnosticText(repairAction).take(160)
        synchronized(lock) {
            val current = _entries.value.toMutableList()
            var changed = false
            for (i in current.indices) {
                val item = current[i]
                if (item.sandboxIdName == sandboxId.name && !item.wasAutoRepaired) {
                    current[i] = item.copy(
                        wasAutoRepaired = true,
                        repairActionApplied = cleanAction,
                    )
                    changed = true
                }
            }
            if (changed) {
                _entries.value = current
                persistEntriesLocked(current)
            }
        }
    }

    fun clearHistory(): Long {
        synchronized(lock) {
            val freed = if (logFile.exists()) logFile.length().coerceAtLeast(0L) else 0L
            runCatching { if (logFile.exists()) logFile.delete() }
            _entries.value = emptyList()
            return freed
        }
    }

    fun getLogFileSizeBytes(): Long = synchronized(lock) {
        if (logFile.exists()) logFile.length().coerceAtLeast(0L) else 0L
    }

    fun installUncaughtCrashGuard() {
        if (crashGuardInstalled) return
        synchronized(lock) {
            if (crashGuardInstalled) return
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    if (_policy.value.errorLoggingAuthorized) {
                        val detail = "${throwable.javaClass.simpleName} en hilo ${thread.name}: ${throwable.message.orEmpty()}"
                        recordIncident(
                            sandboxId = SandboxId.PLAYER,
                            severity = ErrorSeverity.CRITICAL,
                            message = "Excepción crítica controlada por Grafeno CrashGuard",
                            detail = detail,
                            wasAutoRepaired = false,
                        )
                    }
                }
                previous?.uncaughtException(thread, throwable)
            }
            crashGuardInstalled = true
        }
    }

    fun buildSanitizedReportText(
        appVersion: String,
        cache: CacheLayerBreakdown,
        moduleStates: Map<SandboxId, String>,
        activeRuleCount: Int,
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val policySnapshot = _policy.value
        val logSnapshot = _entries.value.take(15)
        return buildString {
            appendLine("=== INFORME DE DIAGNÓSTICO GRAFENO ===")
            appendLine("Fecha: ${dateFmt.format(Date())}")
            appendLine("Versión app: Grafeno $appVersion")
            appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})")
            appendLine("Autorización registro: ${if (policySnapshot.errorLoggingAuthorized) "Activa" else "Desactivada"}")
            appendLine("Autorreparación automática: ${if (policySnapshot.autoSelfHealEnabled) "Activa" else "Desactivada"}")
            appendLine("Reglas de coherencia activas: $activeRuleCount")
            appendLine()
            appendLine("--- Caché unificada (${FormatUtils.formatFileSize(cache.totalBytes)}) ---")
            appendLine("Miniaturas: ${cache.thumbnailFiles} archivos (${FormatUtils.formatFileSize(cache.thumbnailBytes)})")
            appendLine("Portadas e imágenes: ${cache.coilFiles} archivos (${FormatUtils.formatFileSize(cache.coilBytes)})")
            appendLine("Consultas IA/Catálogos: ${cache.metadataEntries} entradas en RAM")
            appendLine("Temporales: ${cache.tempFiles} archivos (${FormatUtils.formatFileSize(cache.tempBytes)})")
            appendLine("Bitácora local: ${FormatUtils.formatFileSize(cache.errorLogBytes)}")
            appendLine()
            appendLine("--- Módulos aislados ---")
            SandboxId.entries.forEach { id ->
                appendLine("• ${id.label}: ${moduleStates[id] ?: "Operativo"}")
            }
            appendLine()
            appendLine("--- Incidentes recientes (${logSnapshot.size}) ---")
            if (logSnapshot.isEmpty()) {
                appendLine("Sin incidentes registrados.")
            } else {
                logSnapshot.forEach { entry ->
                    val statusTag = if (entry.wasAutoRepaired) "AUTORREPARADO" else entry.severity.label.uppercase()
                    val ts = dateFmt.format(Date(entry.timestampMs))
                    appendLine("[$ts][$statusTag][${entry.sandboxId?.label ?: entry.sandboxIdName}] x${entry.occurrences}: ${entry.message}")
                    if (!entry.repairActionApplied.isNullOrBlank()) {
                        appendLine("   ↳ Reparación: ${entry.repairActionApplied}")
                    }
                    if (entry.detail.isNotBlank()) {
                        appendLine("   ↳ Detalle: ${entry.detail}")
                    }
                }
            }
        }
    }

    private fun loadInitialEntries(): List<DiagnosticErrorEntry> {
        return synchronized(lock) {
            if (!logFile.exists()) return@synchronized emptyList()
            runCatching {
                val raw = logFile.readText()
                if (raw.isBlank()) emptyList() else json.decodeFromString<List<DiagnosticErrorEntry>>(raw)
            }.getOrElse {
                runCatching { logFile.delete() }
                emptyList()
            }
        }
    }

    private fun persistEntriesLocked(items: List<DiagnosticErrorEntry>) {
        runCatching {
            if (!diagnosticsDir.exists()) diagnosticsDir.mkdirs()
            logFile.writeText(json.encodeToString(items))
        }.onFailure { err ->
            runCatching { Log.w("GrafenoDiagnostics", "Unable to persist diagnostic log", err) }
        }
    }

    companion object {
        private const val MAX_STORED_ENTRIES = 60

        private val GEMINI_KEY_REGEX = Regex("""AIza[0-9A-Za-z\-_]{16,}""")
        private val BEARER_REGEX = Regex("""(?i)(Bearer\s+)[A-Za-z0-9\-._~+/]+=*""")
        private val QUERY_SECRET_REGEX = Regex("""(?i)(key|api_key|token|secret|password)=([^&\s]+)""")

        fun sanitizeDiagnosticText(raw: String): String {
            if (raw.isBlank()) return ""
            return raw
                .replace(GEMINI_KEY_REGEX, "[CLAVE_OCULTA]")
                .replace(BEARER_REGEX, "$1[TOKEN_OCULTO]")
                .replace(QUERY_SECRET_REGEX, "$1=[OCULTO]")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }
    }
}
