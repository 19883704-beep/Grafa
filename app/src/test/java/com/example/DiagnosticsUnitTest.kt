package com.example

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
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsUnitTest {

    @Test
    fun `sanitizeDiagnosticText redacts gemini keys bearer tokens and query secrets`() {
        val raw = "HTTP 401 token=secret999 Gemini AIzaSySecretDemoToken1234567890 Bearer eyJhbGciOi.payload.sig&password=hidden123\n  retry"
        val clean = DiagnosticsErrorStore.sanitizeDiagnosticText(raw)

        assertFalse(clean.contains("AIzaSySecretDemoToken"))
        assertFalse(clean.contains("eyJhbGciOi.payload.sig"))
        assertFalse(clean.contains("secret999"))
        assertFalse(clean.contains("hidden123"))
        assertTrue(clean.contains("[CLAVE_OCULTA]"))
        assertTrue(clean.contains("[TOKEN_OCULTO]"))
        assertTrue(clean.contains("token=[OCULTO]"))
        assertTrue(clean.contains("password=[OCULTO]"))
    }

    @Test
    fun `cacheLayerBreakdown sums all storage layers accurately`() {
        val breakdown = CacheLayerBreakdown(
            thumbnailFiles = 12,
            thumbnailBytes = 500_000L,
            coilFiles = 5,
            coilBytes = 250_000L,
            metadataEntries = 8,
            tempFiles = 2,
            tempBytes = 50_000L,
            errorLogBytes = 12_000L,
        )
        assertEquals(812_000L, breakdown.totalBytes)
    }

    @Test
    fun `sandboxSupervisor isolates degradation and recovers on auto-repair`() = runTest {
        val supervisor = SandboxSupervisor()

        supervisor.runIsolated(
            sandboxId = SandboxId.THUMBNAIL,
            dispatcher = Dispatchers.Unconfined,
            fallbackMessage = "Miniatura ilegible",
        ) {
            error("Decode failure with api_key=topsecret")
        }
        assertEquals(SandboxStatus.DEGRADED, supervisor.diagnostics.value[SandboxId.THUMBNAIL]?.status)
        assertEquals(SandboxStatus.HEALTHY, supervisor.diagnostics.value[SandboxId.PLAYER]?.status)

        supervisor.recordAutoRepaired(
            sandboxId = SandboxId.THUMBNAIL,
            rootCause = "Miniaturas corruptas purgadas",
            repairAction = "Limpieza automática ejecutada",
            severity = ErrorSeverity.INFO,
        )
        assertEquals(SandboxStatus.HEALTHY, supervisor.diagnostics.value[SandboxId.THUMBNAIL]?.status)
    }
}
