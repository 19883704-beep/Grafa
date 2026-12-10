package com.example.ui.player

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Rect
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.components.GrafenoFloatingNotificationPill
import com.example.R
import com.example.core.model.PlayerOrientationMode
import com.example.core.model.SubtitleVerticalPosition
import com.example.core.model.UserPlayerSettings
import com.example.core.model.VideoAspectMode
import com.example.core.util.FormatUtils
import com.example.sandbox.pip.PipCoordinator
import com.example.sandbox.player.GrafenoPlaybackService
import com.example.sandbox.player.PlayerTimelineState
import com.example.sandbox.subtitles.OfflineLiveSubtitleSandbox
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.NetflixRed
import com.example.ui.theme.NetflixSurface
import com.example.ui.theme.NetflixSurfaceElevated
import com.example.ui.theme.NetflixTrackInactive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    videoUri: String,
    viewModel: PlayerViewModel,
    isInPipMode: Boolean,
    onNavigateBack: () -> Unit,
    onPrivateVideoSecurityChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val player by viewModel.playerInstance.collectAsStateWithLifecycle()
    var manualOrientationOverride by remember(videoUri, state.settings.orientationMode) {
        mutableStateOf<Int?>(null)
    }
    var lockPillVisible by remember(videoUri) { mutableStateOf(true) }
    var isPressingUnlock by remember { mutableStateOf(false) }

    LaunchedEffect(videoUri) {
        viewModel.startVideo(videoUri)
    }

    LaunchedEffect(isInPipMode) {
        viewModel.setPipMode(isInPipMode)
    }

    LaunchedEffect(
        state.settings.orientationMode,
        videoUri,
        isInPipMode,
        state.engine.videoWidth,
        state.engine.videoHeight,
        state.videoItem?.width,
        state.videoItem?.height,
        manualOrientationOverride,
    ) {
        if (isInPipMode) return@LaunchedEffect
        val override = manualOrientationOverride
        if (override != null) {
            activity?.requestedOrientation = override
            return@LaunchedEffect
        }
        activity?.let { act ->
            act.requestedOrientation = when (state.settings.orientationMode) {
                PlayerOrientationMode.AUTO_BY_VIDEO -> {
                    val w = state.engine.videoWidth.takeIf { it > 0 } ?: (state.videoItem?.width ?: 0)
                    val h = state.engine.videoHeight.takeIf { it > 0 } ?: (state.videoItem?.height ?: 0)
                    when {
                        h > w && w > 0 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        w > 0 && h > 0 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }
                PlayerOrientationMode.AUTO_SENSOR -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                PlayerOrientationMode.LANDSCAPE_LOCK -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                PlayerOrientationMode.PORTRAIT_LOCK -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }
    }

    LaunchedEffect(state.isLocked) {
        if (state.isLocked) {
            lockPillVisible = true
        }
    }

    LaunchedEffect(state.isLocked, lockPillVisible, state.settings.autoHideLockPill, isPressingUnlock) {
        if (state.isLocked && lockPillVisible && state.settings.autoHideLockPill && !isPressingUnlock) {
            delay(2200L)
            lockPillVisible = false
        }
    }

    LaunchedEffect(
        state.controlsVisible,
        state.engine.isPlaying,
        state.activeSheet,
        state.isLocked,
        state.settings.hudAutoHideMs,
    ) {
        if (state.controlsVisible && state.engine.isPlaying && state.activeSheet == PlayerSheet.NONE && !state.isLocked) {
            delay(state.settings.hudAutoHideMs.coerceIn(1500L, 8000L))
            viewModel.hideControls()
        }
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2400L)
            viewModel.clearToast()
        }
    }

    DisposableEffect(activity, state.controlsVisible, state.isLocked, state.isInPipMode) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val lp = window.attributes
                val desiredCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                if (lp.layoutInDisplayCutoutMode != desiredCutoutMode) {
                    lp.layoutInDisplayCutoutMode = desiredCutoutMode
                    window.attributes = lp
                }
            }
            if (!state.controlsVisible || state.isLocked || state.isInPipMode) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val requireSecureWindow = state.videoItem?.isPrivateVault == true && state.settings.secureScreenInPrivateVault
    LaunchedEffect(requireSecureWindow) {
        onPrivateVideoSecurityChanged(requireSecureWindow)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(
        lifecycleOwner,
        activity,
        state.isInPipMode,
        state.settings.allowBackgroundAudioPlayback,
        state.engine.isPlaying,
    ) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                activity?.isChangingConfigurations != true &&
                !state.isInPipMode
            ) {
                if (state.settings.allowBackgroundAudioPlayback && state.engine.isPlaying) {
                    GrafenoPlaybackService.startIfNeeded(context)
                } else {
                    viewModel.pauseForBackgroundIfNeeded()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onPrivateVideoSecurityChanged(false)
            if (activity?.isChangingConfigurations != true) {
                GrafenoPlaybackService.stop(context)
            }
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val lp = act.window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                act.window.attributes = lp
                val controller = WindowCompat.getInsetsController(act.window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            viewModel.persistAndRelease()
        }
    }

    val externalSubLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { subUri: Uri? ->
        subUri?.let { viewModel.attachExternalSubtitle(it) }
    }

    BackHandler {
        if (state.activeSheet != PlayerSheet.NONE) {
            viewModel.closeSheet()
        } else if (state.isLocked) {
            if (state.settings.requireLongPressToUnlock) {
                lockPillVisible = true
                viewModel.showTransientToast("Mantén pulsado el candado para desbloquear")
            } else {
                viewModel.toggleLock()
            }
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            GrafenoPlaybackService.stop(context)
            viewModel.persistAndRelease()
            onNavigateBack()
        }
    }

    var gestureType by remember { mutableStateOf(GestureHudType.NONE) }
    var gestureLevel by remember { mutableFloatStateOf(0f) }
    var seekPreviewTargetMs by remember { mutableLongStateOf(0L) }
    var seekPreviewDeltaMs by remember { mutableLongStateOf(0L) }
    var gesturePlayPausePlaying by remember { mutableStateOf(true) }
    var pinchZoomScale by remember(videoUri) { mutableFloatStateOf(1.0f) }
    var isScrubbingBar by remember { mutableStateOf(false) }
    var scrubberPositionMs by remember { mutableLongStateOf(0L) }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    var userModifiedBrightness by remember(videoUri) { mutableStateOf(false) }
    var currentBrightness by remember(videoUri) {
        val saved = state.settings.savedPlayerBrightness
        val initial = if (state.settings.rememberLastBrightness && saved in 0.02f..1.0f) {
            saved
        } else {
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f }?.coerceIn(0.02f, 1.0f)
                ?: runCatching {
                    AndroidSettings.System.getInt(
                        context.contentResolver,
                        AndroidSettings.System.SCREEN_BRIGHTNESS,
                        140,
                    ) / 255f
                }.getOrDefault(0.55f).coerceIn(0.08f, 1.0f)
        }
        mutableFloatStateOf(initial)
    }

    fun applyBrightness(level: Float, markUserModified: Boolean = true) {
        val clamped = level.coerceIn(0.02f, 1.0f)
        if (markUserModified) userModifiedBrightness = true
        currentBrightness = clamped
        activity?.window?.let { w ->
            val lp = w.attributes
            lp.screenBrightness = clamped
            w.attributes = lp
        }
    }

    LaunchedEffect(videoUri, state.settings.rememberLastBrightness, state.settings.savedPlayerBrightness) {
        val saved = state.settings.savedPlayerBrightness
        if (!userModifiedBrightness && state.settings.rememberLastBrightness && saved in 0.02f..1.0f) {
            applyBrightness(saved, markUserModified = false)
        }
    }

    var playerRect by remember { mutableStateOf<Rect?>(null) }

    val visualConfig = LocalGrafenoVisualConfig.current
    val playerAccent = if (state.settings.useGlobalAccentInPlayer) {
        visualConfig.accentColor
    } else {
        NetflixRed
    }

    LaunchedEffect(
        state.engine.isPlaying,
        state.engine.videoWidth,
        state.engine.videoHeight,
        playerRect,
        state.settings.autoEnterPipOnLeave,
        state.settings.seekStepSeconds,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            val params = PipCoordinator.buildParams(
                context = activity,
                isPlaying = state.engine.isPlaying,
                videoWidth = state.engine.videoWidth,
                videoHeight = state.engine.videoHeight,
                sourceRect = playerRect,
                autoEnterEnabled = state.engine.isPlaying && state.settings.autoEnterPipOnLeave,
                seekStepSeconds = state.settings.seekStepSeconds,
            )
            runCatching { activity.setPictureInPictureParams(params) }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val boxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // 1. Hardware 120FPS / 10-bit HDR Video Surface Plane
        val currentPlayer = player
        if (currentPlayer != null) {
            val contentScale = when (state.aspectMode) {
                VideoAspectMode.FIT -> ContentScale.Fit
                VideoAspectMode.FILL -> ContentScale.Crop
                VideoAspectMode.ZOOM -> ContentScale.Crop
                VideoAspectMode.RATIO_16_9 -> ContentScale.Crop
                VideoAspectMode.RATIO_21_9 -> ContentScale.Crop
            }
            val aspectModifier = when (state.aspectMode) {
                VideoAspectMode.RATIO_16_9 -> Modifier.aspectRatio(16f / 9f)
                VideoAspectMode.RATIO_21_9 -> Modifier.aspectRatio(21f / 9f)
                else -> Modifier.fillMaxSize()
            }

            val wantsHdrSurface = state.settings.preferHdrSurfaceView || state.engine.tunnelingEnabled
            val requiresLegacyTextureZoom = wantsHdrSurface &&
                !state.engine.tunnelingEnabled &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                pinchZoomScale > 1.02f
            val surfaceType = if (wantsHdrSurface && !requiresLegacyTextureZoom) {
                SURFACE_TYPE_SURFACE_VIEW
            } else {
                SURFACE_TYPE_TEXTURE_VIEW
            }
            val zoomScale = if (!state.engine.tunnelingEnabled) {
                val baseAspectZoom = if (state.aspectMode == VideoAspectMode.ZOOM) 1.18f else 1.0f
                (baseAspectZoom * pinchZoomScale).coerceIn(1.0f, 2.8f)
            } else {
                1.0f
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .then(aspectModifier)
                    .clipToBounds()
                    .onGloballyPositioned { coords ->
                        val bounds = coords.boundsInWindow()
                        playerRect = Rect(
                            bounds.left.toInt(),
                            bounds.top.toInt(),
                            bounds.right.toInt(),
                            bounds.bottom.toInt(),
                        )
                    },
            ) {
                ContentFrame(
                    player = currentPlayer,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                        },
                    surfaceType = surfaceType,
                    contentScale = contentScale,
                )
            }
        }

        // 1.5 Easter Egg: 35mm Film Projector AGSL Optical Overlay (above video, below subtitles/HUD)
        FilmProjector35mmOverlay(
            enabled = state.settings.easterEggProjector35mm,
            isInPip = state.isInPipMode,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Subtitle Overlay (Multi-Style Cinema Cues + Offline Dual-Line AI Subtitles)
        val dualSubtitleOutput = OfflineLiveSubtitleSandbox.buildDualDisplay(
            state = state.offlineSubtitles,
            dualLineEnabled = state.settings.subtitleDualLineMode,
        )
        val offlineLines = dualSubtitleOutput.primaryLines
        val offlineSecondaryOriginLines = dualSubtitleOutput.secondaryOriginLines
        val showNormalCues = state.engine.subtitlesEnabled && state.engine.activeCues.isNotEmpty() && offlineLines.isEmpty()
        if (showNormalCues || offlineLines.isNotEmpty()) {
            val baseBottomClearance = when {
                state.isInPipMode -> 12.dp
                state.activeSheet == PlayerSheet.CHAPTERS -> 184.dp
                state.activeSheet == PlayerSheet.AUDIO_SUBTITLES ||
                    state.activeSheet == PlayerSheet.AUDIO ||
                    state.activeSheet == PlayerSheet.SUBTITLES ->
                    if (maxWidth > maxHeight) {
                        (maxHeight * 0.50f + 10.dp).coerceIn(178.dp, 330.dp)
                    } else {
                        224.dp
                    }
                state.activeSheet != PlayerSheet.NONE -> 154.dp
                state.controlsVisible -> 128.dp
                else -> state.settings.subtitleBottomMarginDp.coerceIn(8, 72).dp
            }
            val effectiveBottomClearance = when (state.settings.subtitleVerticalPosition) {
                SubtitleVerticalPosition.BOTTOM -> baseBottomClearance
                SubtitleVerticalPosition.LOWER_MID -> {
                    val midBoost = (maxHeight * 0.16f).coerceAtLeast(56.dp)
                    if (state.activeSheet != PlayerSheet.NONE) baseBottomClearance else baseBottomClearance + midBoost
                }
                SubtitleVerticalPosition.TOP -> 0.dp
            }
            val animatedSubtitleBottom by animateDpAsState(
                targetValue = effectiveBottomClearance,
                animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
                label = "subtitle_bottom_clearance",
            )
            val topSubtitlePadding by animateDpAsState(
                targetValue = if (state.controlsVisible && state.activeSheet == PlayerSheet.NONE && !state.isInPipMode) 64.dp else 18.dp,
                animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
                label = "subtitle_top_clearance",
            )
            val subtitleModifier = if (state.settings.subtitleVerticalPosition == SubtitleVerticalPosition.TOP) {
                Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = topSubtitlePadding, start = 24.dp, end = 24.dp)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = animatedSubtitleBottom, start = 24.dp, end = 24.dp)
            }

            SubtitleCuesOverlay(
                cues = if (showNormalCues) state.engine.activeCues else emptyList(),
                offlineLines = offlineLines,
                offlineSecondaryOriginLines = offlineSecondaryOriginLines,
                settings = state.settings,
                isInPip = state.isInPipMode,
                modifier = subtitleModifier,
            )
        }

        // 3. Unified Low-Latency Gesture Engine (Hold 2x, Pinch Zoom, Cumulative Double-Tap, Drag & Safe Lock Tap)
        if (!state.isInPipMode) {
            UnifiedPlayerGestureLayer(
                videoUri = videoUri,
                isLocked = state.isLocked,
                boxWidthPx = boxWidthPx,
                boxHeightPx = boxHeightPx,
                durationProvider = { viewModel.timelineState.value.durationMs },
                positionProvider = { viewModel.timelineState.value.positionMs },
                isPlayingNow = state.engine.isPlaying,
                tunnelingEnabled = state.engine.tunnelingEnabled,
                settings = state.settings,
                currentBrightness = currentBrightness,
                maxVolume = maxVolume,
                audioManager = audioManager,
                pinchZoomScale = pinchZoomScale,
                onPinchZoomChange = { nextScale -> pinchZoomScale = nextScale },
                onBrightnessDrag = { next -> applyBrightness(next) },
                onBrightnessCommit = { level ->
                    if (state.settings.rememberLastBrightness) {
                        viewModel.savePlayerBrightness(level)
                    }
                },
                onSeekDragCommit = { targetMs -> viewModel.seekTo(targetMs) },
                onDoubleTapSeek = { deltaMs -> viewModel.seekBy(deltaMs) },
                onDoubleTapPlayPause = viewModel::togglePlayPause,
                onSingleTapUnlocked = viewModel::toggleControlsVisibility,
                onLockedTap = {
                    lockPillVisible = if (state.settings.autoHideLockPill) true else !lockPillVisible
                },
                onHoldSpeedStart = {
                    viewModel.startHoldSpeedBoost(state.settings.holdSpeedMultiplier)
                },
                onHoldSpeedEnd = {
                    viewModel.stopHoldSpeedBoost()
                },
                onShowTunnelingZoomNotice = {
                    viewModel.showTransientToast("Zoom libre limitado por Video Tunneling en Motor")
                },
                onHudStateChange = { type, level, targetMs, deltaMs, playPausePlaying ->
                    gestureType = type
                    gestureLevel = level
                    seekPreviewTargetMs = targetMs
                    seekPreviewDeltaMs = deltaMs
                    gesturePlayPausePlaying = playPausePlaying
                },
            )
        }

        LaunchedEffect(gestureType, seekPreviewTargetMs, seekPreviewDeltaMs, gestureLevel, gesturePlayPausePlaying) {
            when (gestureType) {
                GestureHudType.SEEK -> {
                    delay(880L)
                    gestureType = GestureHudType.NONE
                }

                GestureHudType.ZOOM -> {
                    delay(760L)
                    gestureType = GestureHudType.NONE
                }

                GestureHudType.PLAY_PAUSE -> {
                    delay(650L)
                    gestureType = GestureHudType.NONE
                }

                else -> Unit
            }
        }

        // 4. Active Accent Buffering Spinner
        if (state.engine.isBuffering && state.engine.isolatedError == null) {
            CircularProgressIndicator(
                color = playerAccent,
                strokeWidth = 3.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp),
            )
        }

        // 4.5 Hold-to-Speed Floating Badge
        HoldSpeedFloatingBadge(
            visible = state.isHoldSpeedActive && !state.isInPipMode,
            speed = state.engine.playbackSpeed,
            accentColor = playerAccent,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 18.dp),
        )

        // 5. Minimalist Gesture Feedback Overlay
        AnimatedVisibility(
            visible = gestureType != GestureHudType.NONE && !state.isInPipMode,
            enter = GrafenoTransitions.overlayEnter(visualConfig),
            exit = GrafenoTransitions.overlayExit(visualConfig),
            modifier = Modifier.align(Alignment.Center),
        ) {
            PlayerGestureHudCard(
                type = gestureType,
                level = gestureLevel,
                seekTargetMs = seekPreviewTargetMs,
                seekDeltaMs = seekPreviewDeltaMs,
                isPlayingAfterToggle = gesturePlayPausePlaying,
                accentColor = playerAccent,
            )
        }

        // 5.5 Easter Egg: Director's Cut & 12-Band Live PCM Audio Spectrum HUD (Draggable)
        val timelineSnapshot by viewModel.timelineState.collectAsStateWithLifecycle()
        DirectorsCutHudOverlay(
            visible = state.settings.easterEggDirectorsCutHud,
            isInPip = state.isInPipMode,
            engineState = state.engine,
            timelineState = timelineSnapshot,
            accentColor = playerAccent,
            maxWidthPx = boxWidthPx,
            maxHeightPx = boxHeightPx,
            onSampleSpectrum = viewModel::copySpectrumBands,
            onClose = viewModel::closeDirectorsCutHud,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 64.dp, end = 16.dp),
        )

        // 6. Subtle Dynamic Top Notification Pill (aligned symmetrically with back button)
        val hasTopBarControls = state.controlsVisible && !state.isLocked && state.activeSheet == PlayerSheet.NONE
        val toastClearance by animateDpAsState(
            targetValue = when {
                hasTopBarControls -> 8.dp
                state.isHoldSpeedActive -> 60.dp
                else -> 14.dp
            },
            animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
            label = "player_toast_top_clearance",
        )
        val toastStartClearance by animateDpAsState(
            targetValue = if (hasTopBarControls) 68.dp else 16.dp,
            animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
            label = "player_toast_start_clearance",
        )
        val toastEndClearance by animateDpAsState(
            targetValue = if (hasTopBarControls) 114.dp else 16.dp,
            animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
            label = "player_toast_end_clearance",
        )
        GrafenoFloatingNotificationPill(
            message = if (state.isInPipMode) null else state.toastMessage,
            notificationId = state.toastMessage?.hashCode()?.toLong() ?: 0L,
            onDismiss = viewModel::clearToast,
            accentOverride = playerAccent,
            forceDarkSurface = true,
            startClearance = toastStartClearance,
            endClearance = toastEndClearance,
            slotHeight = 48.dp,
            pillTestTag = "player_status_pill",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = toastClearance),
        )

        // 7. Safe Discrete Lock Mode Bottom Pill
        SafeLockPill(
            visible = state.isLocked && lockPillVisible && !state.isInPipMode,
            requireLongPress = state.settings.requireLongPressToUnlock,
            accentColor = playerAccent,
            onPressingStateChange = { holding -> isPressingUnlock = holding },
            onUnlock = {
                if (state.settings.enablePlayerHaptics) {
                    if (hapticEngine != null) {
                        hapticEngine.perform(GrafenoHapticEvent.WINDOW_CLOSE, visualConfig)
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                viewModel.toggleLock()
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 28.dp),
        )

        // 8. Authentic Netflix Player HUD Overlay (hidden while a bottom action sheet is open)
        AnimatedVisibility(
            visible = state.controlsVisible &&
                !state.isLocked &&
                !state.isInPipMode &&
                state.engine.isolatedError == null &&
                state.activeSheet == PlayerSheet.NONE,
            enter = fadeIn(GrafenoTransitions.floatSpec(visualConfig, 190)),
            exit = fadeOut(GrafenoTransitions.floatSpec(visualConfig, 160)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.78f),
                            0.25f to Color.Black.copy(alpha = 0.34f),
                            0.70f to Color.Black.copy(alpha = 0.36f),
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            ) {
                // Top Bar: Back + Clean Title + Rotate + PiP
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            GrafenoPlaybackService.stop(context)
                            viewModel.persistAndRelease()
                            onNavigateBack()
                        },
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("player_back_button"),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    val titleInteraction = remember { MutableInteractionSource() }
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = titleInteraction,
                                indication = null,
                                onClick = viewModel::onPlayerTitleTap,
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("player_title_text"),
                    )

                    IconButton(
                        onClick = {
                            activity?.let { act ->
                                val isLandscape = act.resources.configuration.orientation ==
                                    Configuration.ORIENTATION_LANDSCAPE
                                val target = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                                manualOrientationOverride = target
                                act.requestedOrientation = target
                            }
                        },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = "Rotar pantalla",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        IconButton(
                            onClick = {
                                activity?.let { act ->
                                    val params = PipCoordinator.buildParams(
                                        context = act,
                                        isPlaying = state.engine.isPlaying,
                                        videoWidth = state.engine.videoWidth,
                                        videoHeight = state.engine.videoHeight,
                                        sourceRect = playerRect,
                                        autoEnterEnabled = state.engine.isPlaying && state.settings.autoEnterPipOnLeave,
                                        seekStepSeconds = state.settings.seekStepSeconds,
                                    )
                                    act.enterPictureInPictureMode(params)
                                }
                            },
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("pip_button"),
                        ) {
                            GrafenoEnhancedIcon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = stringResource(R.string.cd_pip),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Left Edge Vertical Brightness Slider
                NetflixBrightnessSlider(
                    brightness = currentBrightness,
                    accentColor = playerAccent,
                    onBrightnessChange = { next -> applyBrightness(next) },
                    onBrightnessCommit = {
                        if (state.settings.rememberLastBrightness) {
                            viewModel.savePlayerBrightness(currentBrightness)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 24.dp),
                )

                // Center Netflix Transport Controls (No circles/boxes, pure crisp white icons)
                val stepSec = state.settings.seekStepSeconds.coerceIn(5, 60)
                val stepMs = stepSec * 1000L
                val isTen = stepSec == 10
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(38.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NetflixTransportIcon(
                        icon = if (isTen) Icons.Rounded.Replay10 else Icons.Rounded.FastRewind,
                        contentDescription = "Retroceder $stepSec segundos",
                        badgeLabel = if (isTen) null else "-${stepSec}s",
                        iconSize = 42.dp,
                        touchSize = 62.dp,
                        testTag = "seek_back_button",
                        onClick = { viewModel.seekBy(-stepMs) },
                    )

                    NetflixTransportIcon(
                        icon = if (state.engine.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        badgeLabel = null,
                        iconSize = 62.dp,
                        touchSize = 76.dp,
                        testTag = "play_pause_button",
                        onClick = viewModel::togglePlayPause,
                    )

                    NetflixTransportIcon(
                        icon = if (isTen) Icons.Rounded.Forward10 else Icons.Rounded.FastForward,
                        contentDescription = "Avanzar $stepSec segundos",
                        badgeLabel = if (isTen) null else "+${stepSec}s",
                        iconSize = 42.dp,
                        touchSize = 62.dp,
                        testTag = "seek_forward_button",
                        onClick = { viewModel.seekBy(stepMs) },
                    )
                }

                // Bottom Deck: Thin Scrubber + 5 Minimal White Action Buttons (Velocidad, Bloquear, Capítulos, Audio y subtítulos, Ajustar)
                PlayerBottomTimelineDeck(
                    timelineFlow = viewModel.timelineState,
                    isScrubbingBar = isScrubbingBar,
                    scrubberPositionMs = scrubberPositionMs,
                    playbackSpeed = state.engine.playbackSpeed,
                    aspectModeLabel = state.aspectMode.label,
                    pinchZoomScale = pinchZoomScale,
                    playerAccent = playerAccent,
                    secondaryScrubberAccent = if (state.settings.useGlobalAccentInPlayer && visualConfig.enableDualPalette) {
                        visualConfig.secondaryAccentColor
                    } else {
                        null
                    },
                    enableHaptics = state.settings.enablePlayerHaptics,
                    onScrub = { targetMs ->
                        isScrubbingBar = true
                        scrubberPositionMs = targetMs
                    },
                    onScrubFinished = { targetMs ->
                        viewModel.seekTo(targetMs)
                        isScrubbingBar = false
                    },
                    onOpenSpeed = { viewModel.openSheet(PlayerSheet.SPEED) },
                    onLongPressSpeed = {
                        if (state.settings.enablePlayerHaptics) {
                            if (hapticEngine != null) {
                                hapticEngine.perform(GrafenoHapticEvent.WINDOW_OPEN, visualConfig)
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                        viewModel.onSpeedButtonLongPress()
                    },
                    onLock = {
                        if (state.settings.enablePlayerHaptics) {
                            if (hapticEngine != null) {
                                hapticEngine.perform(GrafenoHapticEvent.WINDOW_OPEN, visualConfig)
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                        viewModel.toggleLock()
                    },
                    onOpenChapters = { viewModel.openSheet(PlayerSheet.CHAPTERS) },
                    onOpenAudioSubtitles = { viewModel.openSheet(PlayerSheet.AUDIO_SUBTITLES) },
                    onOpenAspect = { viewModel.openSheet(PlayerSheet.ASPECT) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        // 9. Isolated Player Error Recovery Card
        state.engine.isolatedError?.let { errorMsg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NetflixSurface,
                    modifier = Modifier.widthIn(max = 460.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = CoralAlert,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = stringResource(R.string.error_player_playback),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.engine.canRetryWithFfmpeg) {
                                Button(
                                    onClick = viewModel::retryWithFfmpeg,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NetflixRed,
                                        contentColor = Color.White,
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(stringResource(R.string.retry_software_decode))
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    GrafenoPlaybackService.stop(context)
                                    viewModel.persistAndRelease()
                                    onNavigateBack()
                                },
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text("Volver", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // 10. Non-Invasive Bottom-Docked Cinema Action Panels
        AnimatedVisibility(
            visible = state.activeSheet != PlayerSheet.NONE && !state.isInPipMode,
            enter = GrafenoTransitions.overlayEnter(visualConfig),
            exit = GrafenoTransitions.overlayExit(visualConfig),
            modifier = Modifier.fillMaxSize(),
        ) {
            val scrimInteraction = remember { MutableInteractionSource() }
            val panelInteraction = remember { MutableInteractionSource() }
            val isAudioSubSheet = state.activeSheet == PlayerSheet.AUDIO_SUBTITLES ||
                state.activeSheet == PlayerSheet.AUDIO ||
                state.activeSheet == PlayerSheet.SUBTITLES
            val isFullBleedBottomSheet = state.activeSheet == PlayerSheet.CHAPTERS || isAudioSubSheet
            val isLandscapeSheet = maxWidth > maxHeight
            val audioSubSheetModifier = when {
                isAudioSubSheet && isLandscapeSheet ->
                    Modifier.height((maxHeight * 0.50f).coerceIn(168.dp, 320.dp))
                isAudioSubSheet ->
                    Modifier.heightIn(max = (maxHeight * 0.50f).coerceAtLeast(240.dp))
                else -> Modifier
            }
            val panelMaxWidth = when (state.activeSheet) {
                PlayerSheet.SPEED -> 380.dp
                PlayerSheet.ASPECT, PlayerSheet.SETTINGS -> 430.dp
                else -> 4000.dp
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.08f),
                            1.0f to Color.Black.copy(alpha = 0.58f),
                        ),
                    )
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = viewModel::closeSheet,
                    ),
            ) {
                Surface(
                    modifier = if (isFullBleedBottomSheet) {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .then(audioSubSheetModifier)
                            .clickable(
                                interactionSource = panelInteraction,
                                indication = null,
                                onClick = {},
                            )
                    } else {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .widthIn(max = panelMaxWidth)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = panelInteraction,
                                indication = null,
                                onClick = {},
                            )
                    },
                    shape = when {
                        state.activeSheet == PlayerSheet.CHAPTERS -> RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
                        isFullBleedBottomSheet -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                        else -> RoundedCornerShape(14.dp)
                    },
                    color = if (isFullBleedBottomSheet) {
                        Color(0xFF0E1015).copy(alpha = 0.92f)
                    } else {
                        NetflixSurface.copy(alpha = 0.94f)
                    },
                    border = if (isFullBleedBottomSheet) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.11f)),
                    shadowElevation = 18.dp,
                ) {
                    Box(
                        modifier = when {
                            state.activeSheet == PlayerSheet.CHAPTERS -> Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                .padding(bottom = 8.dp)
                            isAudioSubSheet && isLandscapeSheet -> Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                                )
                            isFullBleedBottomSheet -> Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                                )
                            else -> Modifier.fillMaxWidth()
                        },
                    ) {
                        if (isFullBleedBottomSheet) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color.White.copy(alpha = 0.10f)),
                            )
                        }

                        when (state.activeSheet) {
                            PlayerSheet.AUDIO,
                            PlayerSheet.SUBTITLES,
                            PlayerSheet.AUDIO_SUBTITLES,
                            -> AudioAndSubtitlesSheetContent(
                                audioTracks = state.engine.audioTracks,
                                subtitleTracks = state.engine.subtitleTracks,
                                subtitlesEnabled = state.engine.subtitlesEnabled,
                                engineState = state.engine,
                                offlineSubtitleState = state.offlineSubtitles,
                                settings = state.settings,
                                accentColor = playerAccent,
                                onSelectAudioTrack = { g, t -> viewModel.selectAudioTrack(g, t) },
                                onSelectSubtitleTrack = { g, t -> viewModel.selectSubtitleTrack(g, t) },
                                onDisableSubtitles = viewModel::disableSubtitles,
                                onLoadExternalSubtitle = { externalSubLauncher.launch(arrayOf("*/*")) },
                                onApplySubtitlePreset = viewModel::applySubtitleStylePreset,
                                onSelectSubtitleColor = viewModel::updateSubtitleColorPreset,
                                onSelectSubtitleFont = viewModel::updateSubtitleFontStyle,
                                onSelectSubtitleBackgroundMode = viewModel::updateSubtitleBackgroundMode,
                                onSelectSubtitleEdgeStyle = viewModel::updateSubtitleEdgeStyle,
                                onSelectSubtitleVerticalPosition = viewModel::updateSubtitleVerticalPosition,
                                onSelectSubtitleBottomMarginDp = viewModel::updateSubtitleBottomMarginDp,
                                onChangeScale = viewModel::updateSubtitleScale,
                                onChangeBackdrop = viewModel::updateSubtitleBackdropOpacity,
                                onToggleSubtitleDualLine = viewModel::updateSubtitleDualLineMode,
                                onSelectAudioMixMode = viewModel::setAudioMixMode,
                                onToggleDialogueBoost = viewModel::setDialogueBoost,
                                onToggleNightModeDrc = viewModel::setNightModeDrc,
                                onToggleOfflineSubtitles = viewModel::setOfflineLiveSubtitlesEnabled,
                                onSelectOfflineLanguages = viewModel::setOfflineSubtitleLanguages,
                                onPrepareOfflinePacks = viewModel::prepareOfflineLanguagePacks,
                                onClose = viewModel::closeSheet,
                            )

                            PlayerSheet.CHAPTERS -> EpisodeCarouselSheetContent(
                                carouselState = state.episodeCarousel,
                                accentColor = playerAccent,
                                onSelectSeason = viewModel::selectCarouselSeason,
                                onSelectEpisode = viewModel::switchEpisode,
                                chapters = state.engine.chapters,
                                currentPositionMs = timelineSnapshot.positionMs,
                                onSelectChapter = viewModel::seekToChapter,
                            )

                            PlayerSheet.SPEED -> SpeedSheetContent(
                                currentSpeed = state.engine.playbackSpeed,
                                accentColor = playerAccent,
                                onSelectSpeed = viewModel::setSpeed,
                                onClose = viewModel::closeSheet,
                            )

                            PlayerSheet.ASPECT,
                            PlayerSheet.SETTINGS,
                            -> AspectAndDecoderSheetContent(
                                aspectMode = state.aspectMode,
                                decoderPreference = state.settings.decoderPreference,
                                engineState = state.engine,
                                settings = state.settings,
                                accentColor = playerAccent,
                                onSelectAspect = {
                                    pinchZoomScale = 1.0f
                                    viewModel.setAspectMode(it)
                                },
                                onSelectDecoder = {
                                    viewModel.updateDecoderPreference(it)
                                    viewModel.closeSheet()
                                },
                                onSelectPreferHdrSurfaceView = viewModel::setPreferHdrSurfaceView,
                                onSelectBufferProfile = viewModel::setBufferProfile,
                                onSelectSeekPrecision = viewModel::setSeekPrecisionMode,
                                onClose = viewModel::closeSheet,
                            )

                            PlayerSheet.NONE -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetflixTransportIcon(
    icon: ImageVector,
    contentDescription: String,
    badgeLabel: String? = null,
    iconSize: androidx.compose.ui.unit.Dp,
    touchSize: androidx.compose.ui.unit.Dp,
    testTag: String,
    onClick: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = GrafenoTransitions.floatSpec(visualConfig, baseMs = 140, dampingRatio = 0.72f, stiffness = Spring.StiffnessHigh),
        label = "transport_scale",
    )

    Column(
        modifier = Modifier
            .sizeIn(minWidth = touchSize, minHeight = touchSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GrafenoEnhancedIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
            prominent = true,
        )
        if (badgeLabel != null) {
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White.copy(alpha = 0.92f),
            )
        }
    }
}

@Composable
private fun PlayerBottomTimelineDeck(
    timelineFlow: StateFlow<PlayerTimelineState>,
    isScrubbingBar: Boolean,
    scrubberPositionMs: Long,
    playbackSpeed: Float,
    aspectModeLabel: String,
    pinchZoomScale: Float,
    playerAccent: Color,
    secondaryScrubberAccent: Color?,
    enableHaptics: Boolean,
    onScrub: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    onOpenSpeed: () -> Unit,
    onLongPressSpeed: () -> Unit,
    onLock: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenAudioSubtitles: () -> Unit,
    onOpenAspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeline by timelineFlow.collectAsStateWithLifecycle()
    val totalDuration = timeline.durationMs.coerceAtLeast(1L)
    val displayedPos = if (isScrubbingBar) scrubberPositionMs else timeline.positionMs
    val remainingMs = (totalDuration - displayedPos).coerceAtLeast(0L)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isScrubbingBar) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NetflixSurfaceElevated.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, playerAccent.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = FormatUtils.formatDuration(displayedPos),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = FormatUtils.formatDuration(displayedPos),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White.copy(alpha = 0.92f),
            )

            NetflixTimelineScrubber(
                positionMs = displayedPos,
                bufferedPositionMs = timeline.bufferedPositionMs,
                durationMs = totalDuration,
                isScrubbing = isScrubbingBar,
                accentColor = playerAccent,
                secondaryAccentColor = secondaryScrubberAccent,
                enableHaptics = enableHaptics,
                onScrub = onScrub,
                onScrubFinished = onScrubFinished,
                modifier = Modifier
                    .weight(1f)
                    .testTag("player_scrubber"),
            )

            Text(
                text = "-${FormatUtils.formatDuration(remainingMs)}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White.copy(alpha = 0.85f),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val speedStr = if (abs(playbackSpeed - 1.0f) < 0.01f) {
                stringResource(R.string.player_speed_label)
            } else {
                String.format(Locale.US, "%.2gx", playbackSpeed)
            }
            NetflixBottomAction(
                icon = Icons.Rounded.Speed,
                label = speedStr,
                testTag = "speed_button",
                onClick = onOpenSpeed,
                onLongClick = onLongPressSpeed,
            )

            NetflixBottomAction(
                icon = Icons.Rounded.LockOpen,
                label = stringResource(R.string.player_lock),
                testTag = "lock_controls_button",
                onClick = onLock,
            )

            NetflixBottomAction(
                icon = Icons.Rounded.VideoLibrary,
                label = stringResource(R.string.player_chapters),
                testTag = "chapters_button",
                onClick = onOpenChapters,
            )

            NetflixBottomAction(
                icon = Icons.Rounded.Subtitles,
                label = stringResource(R.string.player_audio_subtitles),
                testTag = "audio_subtitles_button",
                onClick = onOpenAudioSubtitles,
            )

            val aspectLabel = if (pinchZoomScale > 1.03f) {
                "$aspectModeLabel · ${(pinchZoomScale * 100).toInt()}%"
            } else {
                aspectModeLabel
            }
            NetflixBottomAction(
                icon = Icons.Rounded.AspectRatio,
                label = aspectLabel,
                testTag = "aspect_button",
                onClick = onOpenAspect,
            )
        }
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NetflixBottomAction(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier.clickable(onClick = onClick)
                },
            )
            .padding(horizontal = 7.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        GrafenoEnhancedIcon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NetflixTimelineScrubber(
    positionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    isScrubbing: Boolean,
    accentColor: Color,
    secondaryAccentColor: Color? = null,
    enableHaptics: Boolean = true,
    onScrub: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    val fraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val bufferedFraction = (bufferedPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(fraction, 1f)
    var draggingActive by remember { mutableStateOf(false) }
    var latestTargetMs by remember { mutableLongStateOf(positionMs) }

    val thumbRadius by animateDpAsState(
        targetValue = if (isScrubbing || draggingActive) 8.5.dp else 6.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessHigh),
        label = "netflix_thumb_radius",
    )
    val trackHeight by animateDpAsState(
        targetValue = if (isScrubbing || draggingActive) 4.5.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessHigh),
        label = "netflix_track_height",
    )

    BoxWithConstraints(
        modifier = modifier
            .height(36.dp)
            .pointerInput(safeDuration) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val target = (ratio * safeDuration).toLong()
                    if (enableHaptics) {
                        hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                    }
                    onScrubFinished(target)
                }
            }
            .pointerInput(safeDuration) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        draggingActive = true
                        if (enableHaptics) {
                            hapticEngine?.perform(GrafenoHapticEvent.SLIDER_DETENT, visualConfig)
                        }
                        val ratio = (startOffset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        latestTargetMs = (ratio * safeDuration).toLong()
                        onScrub(latestTargetMs)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val ratio = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        latestTargetMs = (ratio * safeDuration).toLong()
                        onScrub(latestTargetMs)
                    },
                    onDragEnd = {
                        draggingActive = false
                        if (enableHaptics) {
                            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                        }
                        onScrubFinished(latestTargetMs)
                    },
                    onDragCancel = {
                        draggingActive = false
                        onScrubFinished(latestTargetMs)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val trackH = trackHeight.toPx()
            val radius = thumbRadius.toPx()
            val usableWidth = size.width

            // Inactive track
            drawRoundRect(
                color = NetflixTrackInactive,
                topLeft = Offset(0f, centerY - trackH / 2f),
                size = Size(usableWidth, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
            )

            // Buffered progress rail
            val bufferedWidth = (usableWidth * bufferedFraction).coerceIn(0f, usableWidth)
            if (bufferedWidth > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(0f, centerY - trackH / 2f),
                    size = Size(bufferedWidth, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
            }

            // Active accent progress (dual gradient when enabled)
            val activeWidth = (usableWidth * fraction).coerceIn(0f, usableWidth)
            if (activeWidth > 0f) {
                val progressBrush = if (secondaryAccentColor != null) {
                    Brush.horizontalGradient(
                        colors = listOf(accentColor, secondaryAccentColor),
                        startX = 0f,
                        endX = activeWidth.coerceAtLeast(1f),
                    )
                } else {
                    Brush.horizontalGradient(listOf(accentColor, accentColor))
                }
                drawRoundRect(
                    brush = progressBrush,
                    topLeft = Offset(0f, centerY - trackH / 2f),
                    size = Size(activeWidth, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
            }

            // Crisp active accent circular thumb
            val thumbX = activeWidth.coerceIn(radius, (usableWidth - radius).coerceAtLeast(radius))
            drawCircle(
                color = secondaryAccentColor ?: accentColor,
                radius = radius,
                center = Offset(thumbX, centerY),
            )
        }
    }
}

@Composable
private fun NetflixBrightnessSlider(
    brightness: Float,
    accentColor: Color,
    onBrightnessChange: (Float) -> Unit,
    onBrightnessCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = brightness.coerceIn(0.02f, 1f)
    val icon = when {
        clamped < 0.35f -> Icons.Rounded.BrightnessLow
        clamped < 0.72f -> Icons.Rounded.BrightnessMedium
        else -> Icons.Rounded.BrightnessHigh
    }

    Column(
        modifier = modifier.width(44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(116.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val ratio = 1f - (offset.y / size.height.toFloat().coerceAtLeast(1f))
                        onBrightnessChange(ratio.coerceIn(0.02f, 1f))
                        onBrightnessCommit()
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val ratio = 1f - (change.position.y / size.height.toFloat().coerceAtLeast(1f))
                            onBrightnessChange(ratio.coerceIn(0.02f, 1f))
                        },
                        onDragEnd = { onBrightnessCommit() },
                        onDragCancel = { onBrightnessCommit() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackW = 3.dp.toPx()
                val centerX = size.width / 2f
                val padV = 6.dp.toPx()
                val trackTop = padV
                val trackBottom = size.height - padV
                val trackH = (trackBottom - trackTop).coerceAtLeast(1f)

                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(centerX - trackW / 2f, trackTop),
                    size = Size(trackW, trackH),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
                )

                val fillH = trackH * clamped
                val fillTop = trackBottom - fillH
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(centerX - trackW / 2f, fillTop),
                    size = Size(trackW, fillH),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
                )

                drawCircle(
                    color = accentColor.copy(alpha = 0.35f),
                    radius = 8.5.dp.toPx(),
                    center = Offset(centerX, fillTop),
                )
                drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = Offset(centerX, fillTop),
                )
            }
        }

        GrafenoEnhancedIcon(
            imageVector = icon,
            contentDescription = stringResource(R.string.player_brightness),
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SubtitleCuesOverlay(
    cues: List<Cue>,
    offlineLines: List<String>,
    offlineSecondaryOriginLines: List<String>,
    settings: UserPlayerSettings,
    isInPip: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val baseFontSize = if (isInPip) 11f else 18f
        if (offlineLines.isNotEmpty()) {
            StyledSubtitleBlock(
                primaryLines = offlineLines,
                secondaryOriginLines = offlineSecondaryOriginLines,
                colorPreset = settings.subtitleColorPreset,
                fontStyle = settings.subtitleFontStyle,
                backgroundMode = settings.subtitleBackgroundMode,
                edgeStyle = settings.subtitleEdgeStyle,
                textScale = if (isInPip) 1.0f else settings.subtitleTextScale,
                backdropOpacity = settings.subtitleBackdropOpacity,
                baseFontSizeSp = baseFontSize,
            )
        } else {
            val bitmapCues = cues.filter { it.bitmap != null }
            val textLines = cues.mapNotNull { it.text?.toString()?.trim() }.filter { it.isNotEmpty() }
            bitmapCues.forEach { cue ->
                cue.bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Subtítulo gráfico",
                        modifier = Modifier.fillMaxWidth(0.75f),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
            if (textLines.isNotEmpty()) {
                StyledSubtitleBlock(
                    primaryLines = textLines,
                    colorPreset = settings.subtitleColorPreset,
                    fontStyle = settings.subtitleFontStyle,
                    backgroundMode = settings.subtitleBackgroundMode,
                    edgeStyle = settings.subtitleEdgeStyle,
                    textScale = if (isInPip) 1.0f else settings.subtitleTextScale,
                    backdropOpacity = settings.subtitleBackdropOpacity,
                    baseFontSizeSp = baseFontSize,
                )
            }
        }
    }
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? {
    return when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findComponentActivity()
        else -> null
    }
}
