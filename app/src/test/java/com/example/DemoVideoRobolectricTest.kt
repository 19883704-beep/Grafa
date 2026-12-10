package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.sandbox.SandboxSupervisor
import com.example.data.local.PreferencesDataStore
import com.example.sandbox.storage.FolderScannerSandbox
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DemoVideoRobolectricTest {

    @Test
    fun `bundled 30s 2k demo raw video and subtitles exist and build valid entity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scanner = FolderScannerSandbox(context, SandboxSupervisor())
        val entity = scanner.createBundledDemoVideoEntity()

        assertEquals(FolderScannerSandbox.DEMO_FOLDER_URI, entity.folderUri)
        assertEquals(30_000L, entity.durationMs)
        assertEquals(2560, entity.width)
        assertEquals(1440, entity.height)
        assertTrue(entity.uri.startsWith("android.resource://${context.packageName}/"))
        assertTrue(entity.sidecarSubtitleUri?.startsWith("android.resource://${context.packageName}/") == true)

        val resolvedSubId = context.resources.getIdentifier("grafeno_demo_30s_sub", "raw", context.packageName)
        assertEquals(R.raw.grafeno_demo_30s_sub, resolvedSubId)

        val videoBytes = context.resources.openRawResource(R.raw.grafeno_demo_30s).use { it.available() }
        val subtitleText = context.resources.openRawResource(R.raw.grafeno_demo_30s_sub).bufferedReader().use { it.readText() }
        assertTrue("Expected bundled demo MP4 to be non-empty", videoBytes > 100_000)
        assertTrue("Expected SRT cues in demo subtitle resource", subtitleText.contains("00:00:00,400 -->"))
    }

    @Test
    fun `preferences datastore persists enableDemoVideo toggle accurately`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesDataStore(context)

        assertTrue(prefs.settings.first().enableDemoVideo)
        prefs.updateEnableDemoVideo(false)
        assertFalse(prefs.settings.first().enableDemoVideo)
        prefs.updateEnableDemoVideo(true)
        assertTrue(prefs.settings.first().enableDemoVideo)
    }

    @Test
    fun `preferences datastore persists subtitle style presets and switches to CUSTOM on fine edit`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesDataStore(context)

        prefs.applySubtitleStylePreset(com.example.core.model.SubtitleStylePreset.ANIME_DUAL)
        val afterPreset = prefs.settings.first()
        assertEquals(com.example.core.model.SubtitleStylePreset.ANIME_DUAL, afterPreset.subtitleStylePreset)
        assertEquals(com.example.core.model.SubtitleFontStyle.ANIME_ROUNDED, afterPreset.subtitleFontStyle)
        assertEquals(com.example.core.model.SubtitleBackgroundMode.SOFT_PILL, afterPreset.subtitleBackgroundMode)
        assertTrue(afterPreset.subtitleDualLineMode)

        prefs.updateSubtitleColorPreset(com.example.core.model.SubtitleColorPreset.SAKURA_PINK)
        prefs.updateSubtitleVerticalPosition(com.example.core.model.SubtitleVerticalPosition.TOP)
        val afterManual = prefs.settings.first()
        assertEquals(com.example.core.model.SubtitleStylePreset.CUSTOM, afterManual.subtitleStylePreset)
        assertEquals(com.example.core.model.SubtitleColorPreset.SAKURA_PINK, afterManual.subtitleColorPreset)
        assertEquals(com.example.core.model.SubtitleVerticalPosition.TOP, afterManual.subtitleVerticalPosition)
    }
}
