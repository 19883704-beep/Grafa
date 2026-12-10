package com.example.sandbox.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.GrafenoApp
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Servicio Media3 en primer plano para reproducción en segundo plano (solo audio),
 * controles multimedia en pantalla de bloqueo, auriculares Bluetooth y notificación.
 */
@OptIn(UnstableApi::class)
class GrafenoPlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var hasEnteredForeground = false

    override fun onCreate() {
        activeInstance = this
        super.onCreate()
        ensurePlaybackChannel()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notification_channel_playback)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_playback)
            }
        setMediaNotificationProvider(notificationProvider)

        if (pendingForegroundStart) {
            ensureForegroundPromoted()
        }

        val app = application as? GrafenoApp ?: return
        serviceScope.launch {
            app.container.playerSandbox.playerInstance.collectLatest { exoPlayer ->
                if (exoPlayer == null) {
                    releaseSession()
                    if (hasEnteredForeground || pendingStopRequested) {
                        pendingStopRequested = false
                        stopForegroundAndSelf()
                    }
                } else {
                    attachOrUpdateSession(exoPlayer)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val startedAsForeground = intent?.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false) == true

        if (startedAsForeground || pendingForegroundStart || (action != null && action != ACTION_STOP_PLAYBACK)) {
            ensureForegroundPromoted()
        }
        pendingForegroundStart = false

        val result = super.onStartCommand(intent, flags, startId)

        val player = (application as? GrafenoApp)?.container?.playerSandbox?.playerInstance?.value
        val shouldStopImmediately = action == ACTION_STOP_PLAYBACK ||
            pendingStopRequested ||
            player == null

        if (shouldStopImmediately) {
            pendingStopRequested = false
            stopForegroundAndSelf(startId)
            return START_NOT_STICKY
        }

        return START_NOT_STICKY
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        try {
            super.onUpdateNotification(session, startInForegroundRequired)
            hasEnteredForeground = startInForegroundRequired
        } catch (t: Throwable) {
            Log.w(TAG, "onUpdateNotification fallback triggered", t)
            if (startInForegroundRequired && !hasEnteredForeground) {
                ensureForegroundPromoted()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
            stopForegroundAndSelf()
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        super.onTimeout(startId, fgsType)
        stopForegroundAndSelf(startId)
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        pendingForegroundStart = false
        pendingStopRequested = false
        hasEnteredForeground = false
        serviceScope.cancel()
        releaseSession()
        super.onDestroy()
    }

    private fun ensureForegroundPromoted(): Boolean {
        if (hasEnteredForeground) return true
        ensurePlaybackChannel()
        val notification = buildBootstrapNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        return runCatching {
            ServiceCompat.startForeground(
                this,
                DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID,
                notification,
                fgsType,
            )
            hasEnteredForeground = true
            true
        }.onFailure { err ->
            Log.w(TAG, "Unable to promote playback service to foreground", err)
        }.getOrDefault(false)
    }

    private fun stopForegroundAndSelf(startId: Int? = null) {
        hasEnteredForeground = false
        pendingForegroundStart = false
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        if (startId != null) {
            stopSelf(startId)
        } else {
            stopSelf()
        }
    }

    private fun buildBootstrapNotification(): Notification {
        val player = (application as? GrafenoApp)?.container?.playerSandbox?.playerInstance?.value
        val mediaTitle = player?.currentMediaItem?.mediaMetadata?.title?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: getString(R.string.app_name)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_playback)
            .setContentTitle(mediaTitle)
            .setContentText(getString(R.string.notification_playback_active))
            .setContentIntent(createSessionActivityPendingIntent())
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun attachOrUpdateSession(player: Player) {
        val current = mediaSession
        if (current != null) {
            if (current.player === player) return
            removeSession(current)
            current.release()
            mediaSession = null
        }

        val newSession = MediaSession.Builder(this, player)
            .setId(SESSION_ID)
            .setSessionActivity(createSessionActivityPendingIntent())
            .build()
        mediaSession = newSession
        addSession(newSession)
    }

    private fun createSessionActivityPendingIntent(): PendingIntent {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            SESSION_ACTIVITY_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun releaseSession() {
        mediaSession?.let { existing ->
            runCatching { removeSession(existing) }
            runCatching { existing.release() }
            mediaSession = null
        }
    }

    private fun ensurePlaybackChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_playback),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_playback_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "GrafenoPlaybackService"
        const val CHANNEL_ID = "grafeno_playback"
        private const val SESSION_ID = "grafeno_media_session"
        private const val SESSION_ACTIVITY_REQUEST_CODE = 4207
        private const val ACTION_START_PLAYBACK = "com.example.sandbox.player.ACTION_START_PLAYBACK"
        private const val ACTION_STOP_PLAYBACK = "com.example.sandbox.player.ACTION_STOP_PLAYBACK"
        private const val EXTRA_STARTED_AS_FOREGROUND = "extra_started_as_foreground"

        @Volatile
        private var pendingForegroundStart = false

        @Volatile
        private var pendingStopRequested = false

        @Volatile
        private var activeInstance: GrafenoPlaybackService? = null

        fun startIfNeeded(context: Context) {
            val app = context.applicationContext as? GrafenoApp
            val player = app?.container?.playerSandbox?.playerInstance?.value ?: return
            if (!player.playWhenReady && !player.isPlaying) return

            pendingStopRequested = false
            pendingForegroundStart = true

            val intent = Intent(context, GrafenoPlaybackService::class.java).apply {
                action = ACTION_START_PLAYBACK
                putExtra(EXTRA_STARTED_AS_FOREGROUND, true)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { err ->
                pendingForegroundStart = false
                Log.w(TAG, "startForegroundService failed", err)
            }
        }

        fun stop(context: Context) {
            val instance = activeInstance
            if (instance != null) {
                if (pendingForegroundStart && !instance.hasEnteredForeground) {
                    // Ensure foreground contract is fulfilled before stopping
                    pendingStopRequested = true
                    if (instance.ensureForegroundPromoted()) {
                        pendingStopRequested = false
                        instance.stopForegroundAndSelf()
                    }
                } else {
                    pendingStopRequested = false
                    instance.stopForegroundAndSelf()
                }
                return
            }

            if (pendingForegroundStart) {
                // Do not call stopService() before onCreate/onStartCommand promotes to foreground;
                // GrafenoPlaybackService will promote synchronously and stop immediately.
                pendingStopRequested = true
                return
            }

            runCatching {
                context.stopService(Intent(context, GrafenoPlaybackService::class.java))
            }
        }
    }
}
