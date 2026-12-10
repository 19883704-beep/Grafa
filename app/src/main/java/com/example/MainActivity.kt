package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.fragment.app.FragmentActivity
import android.graphics.BitmapFactory
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import androidx.palette.graphics.Palette
import com.example.core.model.GlobalAccentPreset
import com.example.core.model.RefreshRatePolicy
import com.example.core.model.ResolvedPlayerSettings
import com.example.sandbox.pip.PipActions
import com.example.sandbox.pip.PipCoordinator
import com.example.core.util.UriSecurityValidator
import com.example.ui.navigation.GrafenoNavHost
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.GrafenoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

class MainActivity : FragmentActivity() {

    private var isInPipMode by mutableStateOf(false)
    private var isPlayerRouteActive by mutableStateOf(false)
    private var isVaultSecureActive by mutableStateOf(false)
    private var isPlayerSecureActive by mutableStateOf(false)
    private var externalVideoUri by mutableStateOf<String?>(null)
    private var currentSeekStepSeconds by mutableIntStateOf(10)
    private var currentAutoEnterPip by mutableStateOf(true)

    private val pipControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != PipActions.ACTION_PIP_CONTROL) return
            val playerSandbox = (application as GrafenoApp).container.playerSandbox
            val stepMs = currentSeekStepSeconds.coerceIn(5, 60) * 1000L
            when (intent.getIntExtra(PipActions.EXTRA_CONTROL_TYPE, -1)) {
                PipActions.CONTROL_TYPE_PLAY_PAUSE -> playerSandbox.togglePlayPause()
                PipActions.CONTROL_TYPE_SEEK_BACK -> playerSandbox.seekBy(-stepMs)
                PipActions.CONTROL_TYPE_SEEK_FORWARD -> playerSandbox.seekBy(stepMs)
            }
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        applyRefreshRatePolicy(RefreshRatePolicy.MAX_120HZ)
        handleIncomingIntent(intent)

        ContextCompat.registerReceiver(
            this,
            pipControlReceiver,
            IntentFilter(PipActions.ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        val container = (application as GrafenoApp).container

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val navController = rememberNavController()
            val resolved by remember(container) {
                container.preferences.observeResolvedSettings(
                    telemetryFlow = container.liveTelemetry,
                    isSystemReduceAnimations = container::isSystemReduceAnimationsEnabled,
                )
            }.collectAsStateWithLifecycle(
                initialValue = ResolvedPlayerSettings(),
            )
            val effectiveSettings = resolved.effective
            val videos by container.libraryRepository.videos.collectAsStateWithLifecycle(
                initialValue = emptyList(),
            )

            var focusedPosterAccentArgb by remember { mutableStateOf<Long?>(null) }
            var focusedPosterThumbnailPath by remember { mutableStateOf<String?>(null) }

            val dynamicPosterAccent = remember(videos, focusedPosterAccentArgb) {
                DynamicColorEngine.resolveActiveTitleSeedColor(
                    videos = videos,
                    focusedAccentArgb = focusedPosterAccentArgb,
                )
            }

            val usesPosterExtraction = effectiveSettings.accentPreset == GlobalAccentPreset.DYNAMIC_POSTER ||
                effectiveSettings.secondaryAccentPreset == GlobalAccentPreset.DYNAMIC_POSTER
            val candidateThumbPath = remember(focusedPosterThumbnailPath, videos) {
                focusedPosterThumbnailPath
                    ?: videos.filter { it.lastPlayedAt > 0L }.maxByOrNull { it.lastPlayedAt }?.thumbnailPath
                    ?: videos.firstOrNull { !it.thumbnailPath.isNullOrBlank() }?.thumbnailPath
            }
            val dynamicSecondaryAccent by produceState<Color?>(
                initialValue = null,
                key1 = candidateThumbPath,
                key2 = dynamicPosterAccent,
                key3 = usesPosterExtraction,
            ) {
                value = if (!usesPosterExtraction || candidateThumbPath.isNullOrBlank()) {
                    null
                } else {
                    withContext(Dispatchers.IO) {
                        extractDistinctSecondarySwatch(candidateThumbPath, dynamicPosterAccent)
                    }
                }
            }

            LaunchedEffect(effectiveSettings.seekStepSeconds, effectiveSettings.autoEnterPipOnLeave) {
                currentSeekStepSeconds = effectiveSettings.seekStepSeconds
                currentAutoEnterPip = effectiveSettings.autoEnterPipOnLeave
            }

            LaunchedEffect(effectiveSettings.refreshRatePolicy) {
                applyRefreshRatePolicy(effectiveSettings.refreshRatePolicy)
            }

            LaunchedEffect(isVaultSecureActive, isPlayerSecureActive) {
                if (isVaultSecureActive || isPlayerSecureActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val useLightSystemBars = effectiveSettings.themePolarity.isLight && !isPlayerRouteActive
            LaunchedEffect(useLightSystemBars) {
                val style = if (useLightSystemBars) {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                } else {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            DisposableEffect(this) {
                val pipListener = Consumer<PictureInPictureModeChangedInfo> { info ->
                    isInPipMode = info.isInPictureInPictureMode
                }
                addOnPictureInPictureModeChangedListener(pipListener)

                val userLeaveListener = Runnable {
                    if (
                        Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S &&
                        isPlayerRouteActive &&
                        currentAutoEnterPip &&
                        container.playerSandbox.state.value.isPlaying
                    ) {
                        val engine = container.playerSandbox.state.value
                        val params = PipCoordinator.buildParams(
                            context = this@MainActivity,
                            isPlaying = engine.isPlaying,
                            videoWidth = engine.videoWidth,
                            videoHeight = engine.videoHeight,
                            sourceRect = null,
                            autoEnterEnabled = true,
                            seekStepSeconds = currentSeekStepSeconds,
                        )
                        runCatching { enterPictureInPictureMode(params) }
                    }
                }
                addOnUserLeaveHintListener(userLeaveListener)

                onDispose {
                    removeOnPictureInPictureModeChangedListener(pipListener)
                    removeOnUserLeaveHintListener(userLeaveListener)
                }
            }

            GrafenoTheme(
                settings = resolved.raw,
                dynamicPosterAccent = dynamicPosterAccent,
                dynamicSecondaryAccent = dynamicSecondaryAccent,
                resolvedOverride = resolved,
            ) {
                GrafenoNavHost(
                    navController = navController,
                    container = container,
                    windowSizeClass = windowSizeClass,
                    isInPipMode = isInPipMode,
                    externalVideoUri = externalVideoUri,
                    onExternalVideoConsumed = { externalVideoUri = null },
                    onPlayerActiveChanged = { active -> isPlayerRouteActive = active },
                    onVaultSecurityChanged = { secure -> isVaultSecureActive = secure },
                    onPlayerSecurityChanged = { secure -> isPlayerSecureActive = secure },
                    onFocusedPosterChanged = { accentArgb, thumbPath ->
                        focusedPosterAccentArgb = accentArgb
                        focusedPosterThumbnailPath = thumbPath
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipControlReceiver) }
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val incoming = intent.data
            if (UriSecurityValidator.isSafeIncomingVideoUri(this, incoming)) {
                externalVideoUri = incoming?.toString()
            }
        }
    }

    private fun applyRefreshRatePolicy(policy: RefreshRatePolicy) {
        runCatching {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val lp = window.attributes
            lp.preferredDisplayModeId = when (policy) {
                RefreshRatePolicy.MAX_120HZ -> {
                    val highest = display.supportedModes.maxByOrNull { it.refreshRate }
                    if (highest != null && highest.refreshRate > 60f) highest.modeId else 0
                }
                RefreshRatePolicy.BATTERY_60HZ -> {
                    val sixty = display.supportedModes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
                    sixty?.modeId ?: 0
                }
                RefreshRatePolicy.SYSTEM_AUTO -> 0
            }
            window.attributes = lp
        }
    }
}

private fun extractDistinctSecondarySwatch(
    thumbnailPath: String,
    primaryColor: Color,
): Color? {
    val file = File(thumbnailPath)
    if (!file.exists() || !file.canRead()) return null
    val options = BitmapFactory.Options().apply { inSampleSize = 4 }
    val bitmap = runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
        ?: return null
    return try {
        val palette = Palette.from(bitmap).maximumColorCount(12).generate()
        val (primaryHue, _, _) = DynamicColorEngine.rgbToHsv(primaryColor)
        val candidates = listOfNotNull(
            palette.vibrantSwatch,
            palette.lightVibrantSwatch,
            palette.darkVibrantSwatch,
            palette.mutedSwatch,
            palette.lightMutedSwatch,
        )
        val distinct = candidates.firstOrNull { swatch ->
            val candidateColor = Color(swatch.rgb)
            val (h, s, _) = DynamicColorEngine.rgbToHsv(candidateColor)
            val hueDiff = abs(h - primaryHue).let { if (it > 180f) 360f - it else it }
            s >= 0.22f && hueDiff >= 28f
        }
        distinct?.let { Color(it.rgb) }
    } finally {
        bitmap.recycle()
    }
}
