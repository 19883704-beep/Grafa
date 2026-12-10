package com.example

import android.content.Context
import android.content.Intent
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.DecoderPreference
import com.example.sandbox.player.GrafenoPlaybackService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GrafenoPlaybackServiceTest {

    @Test
    fun `startCommand promotes service to foreground immediately when player is active`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as GrafenoApp
        app.container.playerSandbox.ensurePlayer(DecoderPreference.AUTO_HARDWARE_FIRST)

        try {
            val startIntent = Intent(context, GrafenoPlaybackService::class.java).apply {
                action = "com.example.sandbox.player.ACTION_START_PLAYBACK"
                putExtra("extra_started_as_foreground", true)
            }

            val controller = Robolectric.buildService(GrafenoPlaybackService::class.java, startIntent)
            val service = controller.create().startCommand(0, 1).get()
            val shadowService = Shadows.shadowOf(service)

            assertNotNull(
                "GrafenoPlaybackService must call startForeground() synchronously to prevent ForegroundServiceDidNotStartInTimeException",
                shadowService.lastForegroundNotification,
            )
            assertEquals(
                DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID,
                shadowService.lastForegroundNotificationId,
            )
            assertFalse(shadowService.isStoppedBySelf)

            GrafenoPlaybackService.stop(context)
            assertTrue(shadowService.isForegroundStopped)
            assertTrue(shadowService.isStoppedBySelf)

            controller.destroy()
        } finally {
            app.container.playerSandbox.release()
        }
    }

    @Test
    fun `startCommand with null player promotes first and stops cleanly without lingering`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as GrafenoApp
        app.container.playerSandbox.release()

        val startIntent = Intent(context, GrafenoPlaybackService::class.java).apply {
            action = "com.example.sandbox.player.ACTION_START_PLAYBACK"
            putExtra("extra_started_as_foreground", true)
        }

        val controller = Robolectric.buildService(GrafenoPlaybackService::class.java, startIntent)
        val service = controller.create().startCommand(0, 1).get()
        val shadowService = Shadows.shadowOf(service)

        assertTrue(shadowService.isForegroundStopped)
        assertTrue(shadowService.isStoppedBySelf)

        controller.destroy()
    }

    @Test
    fun `player viewmodel persistAndRelease is idempotent across repeated exit invocations`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as GrafenoApp
        val container = app.container
        container.playerSandbox.ensurePlayer(DecoderPreference.AUTO_HARDWARE_FIRST)
        assertNotNull(container.playerSandbox.playerInstance.value)

        val vm = com.example.ui.player.PlayerViewModel(
            repository = container.libraryRepository,
            playerSandbox = container.playerSandbox,
            offlineLiveSubtitleSandbox = container.offlineLiveSubtitleSandbox,
            preferences = container.preferences,
            supervisor = container.supervisor,
        )

        try {
            // Simulate repeated teardown paths (Back exit + DisposableEffect.onDispose + onCleared)
            vm.persistAndRelease()
            vm.persistAndRelease()
            vm.persistAndRelease()

            assertEquals(null, container.playerSandbox.playerInstance.value)
            assertFalse(container.playerSandbox.state.value.isPlaying)
        } finally {
            container.playerSandbox.release()
        }
    }
}
