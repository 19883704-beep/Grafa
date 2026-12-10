package com.example

import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.diagnostics.CacheLayerBreakdown
import com.example.core.diagnostics.DiagnosticsErrorStore
import com.example.core.diagnostics.ErrorSeverity
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxStatus
import com.example.core.sandbox.SandboxSupervisor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiagnosticsAndBrandingTest {

    @Test
    fun `diagnosticsErrorStore respects authorization toggle, sanitizes secrets, and caps ring buffer`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = DiagnosticsErrorStore(context)
        store.clearHistory()

        // When user disables authorization, zero entries are stored on disk or in memory
        store.updatePolicy(errorLoggingAuthorized = false, autoSelfHealEnabled = true)
        val blocked = store.recordIncident(
            sandboxId = SandboxId.METADATA_AGENT,
            severity = ErrorSeverity.WARNING,
            message = "Failure with key=secret123",
        )
        assertNull(blocked)
        assertTrue(store.entries.value.isEmpty())

        // Re-enable authorization and verify secret redaction
        store.updatePolicy(errorLoggingAuthorized = true, autoSelfHealEnabled = true)
        val recorded = store.recordIncident(
            sandboxId = SandboxId.METADATA_AGENT,
            severity = ErrorSeverity.WARNING,
            message = "Gemini failed with AIzaSySuperSecretToken1234567890",
            detail = "Authorization: Bearer abcdef.123456.xyz&api_key=my_secret_value",
            wasAutoRepaired = true,
            repairActionApplied = "Reinicio de circuit-breaker",
        )
        assertNotNull(recorded)
        assertFalse(recorded!!.message.contains("AIzaSySuperSecret"))
        assertTrue(recorded.message.contains("[CLAVE_OCULTA]"))
        assertFalse(recorded.detail.contains("abcdef.123456.xyz"))
        assertFalse(recorded.detail.contains("my_secret_value"))
        assertTrue(recorded.detail.contains("[TOKEN_OCULTO]"))

        // Export sanitized report contains Grafeno header and cache summary
        val report = store.buildSanitizedReportText(
            appVersion = "1.0.0",
            cache = CacheLayerBreakdown(
                thumbnailFiles = 4,
                thumbnailBytes = 204_800L,
                coilFiles = 2,
                coilBytes = 102_400L,
                metadataEntries = 3,
                tempFiles = 1,
                tempBytes = 4_096L,
                errorLogBytes = store.getLogFileSizeBytes(),
            ),
            moduleStates = mapOf(SandboxId.METADATA_AGENT to "Operativo"),
            activeRuleCount = 2,
        )
        assertTrue(report.contains("INFORME DE DIAGNÓSTICO GRAFENO"))
        assertTrue(report.contains("Miniaturas: 4 archivos"))
        assertFalse(report.contains("AIzaSySuperSecret"))

        // Verify 60-entry ring buffer cap
        for (i in 1..65) {
            store.recordIncident(
                sandboxId = SandboxId.STORAGE,
                severity = ErrorSeverity.INFO,
                message = "Evento único #$i",
            )
        }
        assertEquals(60, store.entries.value.size)

        store.clearHistory()
        assertTrue(store.entries.value.isEmpty())
    }

    @Test
    fun `sandboxSupervisor records auto-repair and marks degraded modules healthy on recovery`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = DiagnosticsErrorStore(context).apply { clearHistory() }
        val supervisor = SandboxSupervisor(store)

        supervisor.runIsolated(
            sandboxId = SandboxId.THUMBNAIL,
            dispatcher = Dispatchers.Unconfined,
            fallbackMessage = "Miniatura dañada",
        ) {
            error("Decode error")
        }
        assertEquals(SandboxStatus.DEGRADED, supervisor.diagnostics.value[SandboxId.THUMBNAIL]?.status)
        assertEquals(1, supervisor.errorEntries.value.size)
        assertFalse(supervisor.errorEntries.value.first().wasAutoRepaired)

        supervisor.markModuleRepaired(SandboxId.THUMBNAIL, "Miniaturas dañadas purgadas")
        assertEquals(SandboxStatus.HEALTHY, supervisor.diagnostics.value[SandboxId.THUMBNAIL]?.status)
        assertTrue(supervisor.errorEntries.value.first().wasAutoRepaired)
        assertEquals("Miniaturas dañadas purgadas", supervisor.errorEntries.value.first().repairActionApplied)

        store.clearHistory()
    }

    @Test
    fun `grafeno adaptive launcher icon and branding strings resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Grafeno", context.getString(R.string.app_name))

        val launcherDrawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        assertNotNull("Expected ic_launcher drawable to resolve", launcherDrawable)
        assertTrue(
            "Expected AdaptiveIconDrawable on API 36, got ${launcherDrawable?.javaClass?.simpleName}",
            launcherDrawable is AdaptiveIconDrawable,
        )

        val artDrawable = ContextCompat.getDrawable(context, R.drawable.ic_grafeno_launcher_art)
        assertNotNull("Expected Grafeno foreground art drawable", artDrawable)
        assertTrue(artDrawable!!.intrinsicWidth > 0 && artDrawable.intrinsicHeight > 0)
    }
}
