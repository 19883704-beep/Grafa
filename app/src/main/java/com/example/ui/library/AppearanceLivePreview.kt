package com.example.ui.library

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.AppBackdropMode
import com.example.core.model.BottomBarStyle
import com.example.core.model.CatalogTitle
import com.example.core.model.MotionProfile
import com.example.core.model.ResolvedPlayerSettings
import com.example.core.model.VisualThemePreset
import com.example.ui.components.DynamicAmbientBackdrop
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.components.grafenoAnamorphicAccentSweep
import com.example.ui.components.grafenoDualChromaticBorder
import com.example.ui.components.grafenoLiquidTouchPulse
import com.example.ui.components.grafenoLiveOverlayBlur
import com.example.ui.components.grafenoPrismaticTapRipple
import com.example.ui.components.grafenoSpecularSheen
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.PearlSurface
import kotlinx.coroutines.delay

/**
 * Interactive real-time design canvas for testing all Appearance & Layout settings:
 * renders backdrop/halo, real glassBlurDp depth contrast, glass opacity & specular highlights,
 * hero layout, column grid, corner curvature across cards/buttons/windows/controls,
 * typography family/weight/scale, bottom bar geometry, interactive modal window open style,
 * card selection effects, tactile feedback, and full-travel page transitions.
 */
@Composable
fun AppearanceLivePreview(
    catalogTitles: List<CatalogTitle>,
    resolvedSettings: ResolvedPlayerSettings,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val accent = visualConfig.accentColor
    val effective = resolvedSettings.effective
    val haptic = LocalHapticFeedback.current
    val hapticEngine = LocalGrafenoHapticEngine.current

    val scenes = remember(catalogTitles) { buildCanvasScenes(catalogTitles) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var sceneIndex by remember { mutableIntStateOf(0) }
    var selectedCardIdx by remember { mutableIntStateOf(0) }
    var showWindowPreview by remember { mutableStateOf(false) }
    var transitionPulseToken by remember { mutableIntStateOf(0) }
    var isTransitionLoading by remember { mutableStateOf(false) }
    var showMotionPill by remember { mutableStateOf(false) }

    LaunchedEffect(transitionPulseToken) {
        if (transitionPulseToken > 0) {
            isTransitionLoading = true
            showMotionPill = true
            delay(420L)
            isTransitionLoading = false
            delay(1450L)
            showMotionPill = false
        }
    }

    val safeSceneIndex = sceneIndex % scenes.size
    val activeScene = scenes[safeSceneIndex]

    val canvasGlowAccent by animateColorAsState(
        targetValue = if (visualConfig.backdropMode == AppBackdropMode.DYNAMIC_OBSIDIAN) {
            DynamicColorEngine.normalizeDynamicAccent(
                seed = Color(activeScene.seedArgb),
                isLight = false,
            )
        } else {
            accent
        },
        animationSpec = GrafenoTransitions.colorSpec(visualConfig, baseMs = 280),
        label = "canvas_preview_glow",
    )

    val triggerTransition: (Int?) -> Unit = { targetPage ->
        performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.PAGE_TRANSITION)
        if (showWindowPreview) showWindowPreview = false
        pageIndex = targetPage ?: ((pageIndex + 1) % 3)
        sceneIndex = (sceneIndex + 1) % scenes.size
        selectedCardIdx = (selectedCardIdx + 1) % 4
        transitionPulseToken++
    }

    val outerShape = RoundedCornerShape(visualConfig.windowCornerRadiusDp.dp.coerceIn(10.dp, 30.dp))

    FrostedGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("appearance_live_preview_card"),
        shape = outerShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CanvasPreviewHeader(
                accent = accent,
                fontLabel = effective.fontPreset.label,
                renderBadge = if (effective.enableMaxRenderMode) {
                    "MÁXIMO >2K+"
                } else {
                    resolvedSettings.effectiveRenderTier.label
                },
                onCycleScene = { triggerTransition(null) },
            )

            // Real-time visual layout canvas
            val canvasShape = RoundedCornerShape(visualConfig.cardCornerRadiusDp.dp.coerceIn(8.dp, 26.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(252.dp)
                    .clip(canvasShape)
                    .border(
                        width = 1.dp,
                        color = if (visualConfig.isLight) {
                            Color.White.copy(alpha = 0.88f)
                        } else {
                            visualConfig.subtleBorderColor
                        },
                        shape = canvasShape,
                    )
                    .testTag("appearance_preview_canvas"),
            ) {
                DynamicAmbientBackdrop(
                    accentColor = canvasGlowAccent,
                    blurIntensity = visualConfig.glassBlurIntensity,
                    modifier = Modifier.fillMaxSize(),
                )

                // Contrast shapes behind glass surfaces so glassBlurDp & glassCardOpacity are clearly visible
                CanvasGlassBlurContrastLayer(
                    accent = canvasGlowAccent,
                    secondary = visualConfig.secondaryAccentColor,
                    blurDp = visualConfig.glassBlurDp,
                    isAmoled = visualConfig.backdropMode == AppBackdropMode.AMOLED_PURE,
                )

                // Precision subtle grid dots on canvas for tactile design reference
                val dotColor = if (visualConfig.isLight) Color(0x140F172A) else Color(0x10FFFFFF)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 18.dp.toPx()
                    var y = step
                    while (y < size.height) {
                        var x = step
                        while (x < size.width) {
                            drawCircle(color = dotColor, radius = 1.dp.toPx(), center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }

                // Interactive UI content (blurs subtly when modal window preview is active)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .grafenoLiveOverlayBlur(active = showWindowPreview, radiusPx = 18f),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    AnimatedContent(
                        targetState = pageIndex,
                        transitionSpec = { GrafenoTransitions.previewTransform(visualConfig, forward = true) },
                        label = "canvas_scene_transition",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) { currentPage ->
                        when (currentPage) {
                            0 -> PreviewCatalogPage(
                                scenes = scenes,
                                activeSceneIndex = safeSceneIndex,
                                selectedCardIdx = selectedCardIdx,
                                columns = effective.gridColumnOverride.takeIf { it in 2..4 } ?: 3,
                                heroStyle = visualConfig.heroBannerStyle,
                                density = visualConfig.cardDensity,
                                isTransitionLoading = isTransitionLoading,
                                onSelectCard = { idx -> selectedCardIdx = idx },
                                onOpenWindow = { showWindowPreview = true },
                                onCycleScene = { triggerTransition(null) },
                            )

                            1 -> PreviewDetailPage(
                                scene = activeScene,
                                isTransitionLoading = isTransitionLoading,
                                onOpenWindow = { showWindowPreview = true },
                                onCycleScene = { triggerTransition(null) },
                            )

                            else -> PreviewStatsPage(
                                isTransitionLoading = isTransitionLoading,
                                onOpenWindow = { showWindowPreview = true },
                                onCycleScene = { triggerTransition(null) },
                            )
                        }
                    }

                    CanvasBottomBarSilhouette(
                        bottomBarStyle = visualConfig.bottomBarStyle,
                        activeTab = pageIndex,
                        accent = accent,
                        onSelectTab = { tab ->
                            if (tab != pageIndex) {
                                triggerTransition(tab)
                            }
                        },
                    )
                }

                // Live transition telemetry badge shown briefly when testing a transition
                androidx.compose.animation.AnimatedVisibility(
                    visible = showMotionPill && !showWindowPreview,
                    enter = fadeIn(GrafenoTransitions.floatSpec(visualConfig, 140)) +
                        slideInVertically(GrafenoTransitions.intOffsetSpec(visualConfig, 160)) { -it / 2 },
                    exit = fadeOut(GrafenoTransitions.floatSpec(visualConfig, 180)) +
                        slideOutVertically { -it / 2 },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp),
                ) {
                    val pillText = if (visualConfig.motionProfile == MotionProfile.INSTANT || visualConfig.reduceMotion) {
                        "Instantáneo / Mov. reducido"
                    } else {
                        "${visualConfig.pageTransitionType.label} • ${visualConfig.animationSpeedPreset.durationMs}ms • ${visualConfig.animationCurve.label}"
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (visualConfig.isLight) Color(0xE60F172A) else Color(0xE60B111E),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = pillText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }

                // Interactive Modal Window Overlay testing windowOpenStyle + windowCornerRadiusDp
                androidx.compose.animation.AnimatedVisibility(
                    visible = showWindowPreview,
                    enter = GrafenoTransitions.previewOverlayEnter(visualConfig),
                    exit = GrafenoTransitions.previewOverlayExit(visualConfig),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    PreviewWindowModalOverlay(
                        scene = activeScene,
                        accent = accent,
                        onDismiss = {
                            performPreviewTactileFeedback(visualConfig, hapticEngine, haptic, GrafenoHapticEvent.WINDOW_CLOSE)
                            showWindowPreview = false
                        },
                    )
                }
            }

            CanvasFooterTelemetry(
                pageIndex = pageIndex,
                pageCount = 3,
                resolvedSettings = resolvedSettings,
                accent = accent,
                onSelectPage = { idx ->
                    if (idx != pageIndex) triggerTransition(idx)
                },
            )
        }
    }
}

@Composable
private fun CanvasGlassBlurContrastLayer(
    accent: Color,
    secondary: Color,
    blurDp: Int,
    isAmoled: Boolean,
) {
    if (isAmoled) return
    val blurPx = (blurDp.coerceIn(0, 24) * 2.2f)
    val layerModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx >= 1f) {
        Modifier.graphicsLayer {
            renderEffect = RenderEffect
                .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .then(layerModifier),
    ) {
        // Subtle architectural light shapes behind frosted cards to make glassBlurDp & opacity obvious
        val r1 = size.minDimension * 0.24f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.34f), Color.Transparent),
                center = Offset(size.width * 0.24f, size.height * 0.62f),
                radius = r1,
            ),
            radius = r1,
            center = Offset(size.width * 0.24f, size.height * 0.62f),
        )
        val r2 = size.minDimension * 0.22f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(size.width * 0.72f, size.height * 0.42f),
                radius = r2,
            ),
            radius = r2,
            center = Offset(size.width * 0.72f, size.height * 0.42f),
        )
    }
}

@Composable
private fun PreviewWindowModalOverlay(
    scene: CanvasSceneSample,
    accent: Color,
    onDismiss: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val windowRadius = visualConfig.windowCornerRadiusDp.dp.coerceIn(8.dp, 32.dp)
    val buttonRadius = visualConfig.buttonCornerRadiusDp.dp.coerceIn(4.dp, 20.dp)
    val dismissInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.44f))
            .clickable(
                interactionSource = dismissInteraction,
                indication = null,
                onClick = onDismiss,
            )
            .testTag("appearance_preview_window_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .grafenoDualChromaticBorder(cornerRadius = windowRadius, strokeWidth = 1.4.dp)
                .grafenoAnamorphicAccentSweep(cornerRadius = windowRadius)
                .grafenoSpecularSheen(accentColor = accent, cornerRadius = windowRadius),
            shape = RoundedCornerShape(windowRadius),
            containerAlpha = 0.88f,
            isSelected = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Ventana • ${visualConfig.windowOpenStyle.label}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = visualConfig.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(3.dp),
                    ) {
                        GrafenoEnhancedIcon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar ventana",
                            tint = visualConfig.inkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                Text(
                    text = "${scene.title} • Radio ${visualConfig.windowCornerRadiusDp}dp • Opacidad ${(visualConfig.glassCardOpacity * 100).toInt()}% • Blur ${visualConfig.glassBlurDp}dp",
                    style = MaterialTheme.typography.bodySmall,
                    color = visualConfig.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val acceptInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .grafenoLiquidTouchPulse(
                                interactionSource = acceptInteraction,
                                accentColor = accent,
                                cornerRadius = buttonRadius,
                            )
                            .clip(RoundedCornerShape(buttonRadius))
                            .background(accent)
                            .clickable(
                                interactionSource = acceptInteraction,
                                indication = LocalIndication.current,
                                onClick = onDismiss,
                            )
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            GrafenoEnhancedIcon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = visualConfig.onAccentColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Aceptar",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = visualConfig.onAccentColor,
                            )
                        }
                    }
                    val closeInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .grafenoLiquidTouchPulse(
                                interactionSource = closeInteraction,
                                accentColor = accent,
                                cornerRadius = buttonRadius,
                            )
                            .clip(RoundedCornerShape(buttonRadius))
                            .background(visualConfig.subtleSurfaceFill)
                            .border(1.dp, visualConfig.subtleBorderColor, RoundedCornerShape(buttonRadius))
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = LocalIndication.current,
                                onClick = onDismiss,
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Cerrar",
                            style = MaterialTheme.typography.labelSmall,
                            color = visualConfig.inkPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasPreviewHeader(
    accent: Color,
    fontLabel: String,
    renderBadge: String,
    onCycleScene: () -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val buttonRadius = visualConfig.buttonCornerRadiusDp.dp.coerceIn(6.dp, 20.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(visualConfig.controlCornerRadiusDp.dp.coerceIn(6.dp, 14.dp)))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = 0.24f),
                                visualConfig.secondaryAccentColor.copy(alpha = 0.24f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                GrafenoEnhancedIcon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
            }
            Column {
                Text(
                    text = "Vista previa en vivo",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = visualConfig.inkPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "${visualConfig.backdropMode.label} • $fontLabel • $renderBadge",
                    style = MaterialTheme.typography.labelSmall,
                    color = visualConfig.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val cycleInteraction = remember { MutableInteractionSource() }
        Surface(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 36.dp)
                .grafenoLiquidTouchPulse(
                    interactionSource = cycleInteraction,
                    accentColor = accent,
                    cornerRadius = buttonRadius,
                )
                .grafenoPrismaticTapRipple(cornerRadius = buttonRadius)
                .clip(RoundedCornerShape(buttonRadius))
                .grafenoSpecularSheen(accentColor = accent, cornerRadius = buttonRadius)
                .clickable(
                    interactionSource = cycleInteraction,
                    indication = LocalIndication.current,
                    onClick = onCycleScene,
                )
                .testTag("appearance_preview_cycle_button"),
            shape = RoundedCornerShape(buttonRadius),
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        ) {
            Text(
                text = "Probar transición",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun CanvasBottomBarSilhouette(
    bottomBarStyle: BottomBarStyle,
    activeTab: Int,
    accent: Color,
    onSelectTab: (Int) -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val isLiquidGlass = visualConfig.isLiquidGlassActive
    val animatedTabPos by animateFloatAsState(
        targetValue = activeTab.toFloat(),
        animationSpec = GrafenoTransitions.floatSpec(
            config = visualConfig,
            baseMs = 240,
            dampingRatio = if (isLiquidGlass) 0.56f else 0.72f,
            stiffness = if (isLiquidGlass) 410f else 430f,
        ),
        label = "canvas_pill_pos",
    )
    val travelDist = kotlin.math.abs(activeTab.toFloat() - animatedTabPos).coerceIn(0f, 1.5f)
    val lensStretchX = if (isLiquidGlass && !visualConfig.reduceMotion) 1f + travelDist * 0.24f else 1f
    val lensSquashY = if (isLiquidGlass && !visualConfig.reduceMotion) 1f - travelDist * 0.12f else 1f

    AnimatedContent(
        targetState = bottomBarStyle,
        transitionSpec = { GrafenoTransitions.contentTransform(visualConfig) },
        label = "canvas_bottom_bar_style",
    ) { style ->
        if (style == BottomBarStyle.DOCKED_BAR) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (visualConfig.isLight) PearlSurface.copy(alpha = 0.92f) else Color(0xE60B111E),
                border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
                shadowElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(3) { idx ->
                        val isActive = idx == activeTab
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSelectTab(idx) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (isActive) 22.dp else 10.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isActive) accent else visualConfig.inkTertiary.copy(alpha = 0.40f),
                                    ),
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                FrostedGlassSurface(
                    modifier = Modifier.fillMaxWidth(0.58f),
                    shape = CircleShape,
                    containerAlpha = if (visualConfig.isLight) 0.90f else 0.78f,
                    tintColor = if (visualConfig.isLight) PearlSurface else visualConfig.glassSurfaceTint,
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        val slotWidth = maxWidth / 3f
                        val capsuleBorder = if (isLiquidGlass) {
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.78f),
                                    accent.copy(alpha = 0.68f),
                                    visualConfig.secondaryAccentColor.copy(alpha = 0.56f),
                                ),
                            )
                        } else {
                            Brush.linearGradient(listOf(accent.copy(alpha = 0.42f), accent.copy(alpha = 0.14f)))
                        }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((slotWidth * animatedTabPos).roundToPx(), 0) }
                                .width(slotWidth)
                                .height(14.dp)
                                .graphicsLayer {
                                    scaleX = lensStretchX
                                    scaleY = lensSquashY
                                }
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            accent.copy(alpha = if (isLiquidGlass) 0.28f else 0.20f),
                                            visualConfig.secondaryAccentColor.copy(alpha = if (isLiquidGlass) 0.22f else 0.14f),
                                        ),
                                    ),
                                )
                                .grafenoDualChromaticBorder(cornerRadius = 12.dp, strokeWidth = 1.dp)
                                .border(1.dp, capsuleBorder, CircleShape),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(3) { idx ->
                                val isActive = idx == activeTab
                                Box(
                                    modifier = Modifier
                                        .width(slotWidth)
                                        .height(14.dp)
                                        .clip(CircleShape)
                                        .clickable { onSelectTab(idx) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(if (isActive) 16.dp else 8.dp)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isActive) accent else visualConfig.inkTertiary.copy(alpha = 0.36f),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasFooterTelemetry(
    pageIndex: Int,
    pageCount: Int,
    resolvedSettings: ResolvedPlayerSettings,
    accent: Color,
    onSelectPage: (Int) -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val effective = resolvedSettings.effective
    val colsLabel = if (effective.gridColumnOverride in 2..4) {
        "${effective.gridColumnOverride} col"
    } else {
        "Auto"
    }
    val finishSuffix = when (effective.activeVisualPreset) {
        VisualThemePreset.LIQUID_GLASS -> " • Cristal ${(effective.liquidGlassIntensity * 100).toInt()}%"
        VisualThemePreset.MATTE_MINIMAL -> " • Mate ${(effective.matteIntensity * 100).toInt()}%"
        else -> ""
    }
    val motionLabel = if (effective.motionProfile == MotionProfile.INSTANT || effective.reduceMotion) {
        "Mov. reducido"
    } else {
        "${effective.animationSpeedPreset.durationMs}ms • ${effective.pageTransitionType.label}"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${effective.activeVisualPreset.label}$finishSuffix • ${effective.cardCornerRadiusDp}dp • $colsLabel • $motionLabel",
            style = MaterialTheme.typography.labelSmall,
            color = visualConfig.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pageCount) { idx ->
                val active = idx == pageIndex
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelectPage(idx) }
                        .padding(vertical = 2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (active) 16.dp else 6.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(if (active) accent else visualConfig.inkTertiary.copy(alpha = 0.35f)),
                    )
                }
            }
        }
    }
}
