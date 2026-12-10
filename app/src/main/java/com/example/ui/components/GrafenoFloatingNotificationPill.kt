package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.AnimationExtravaganceLevel
import com.example.core.model.AppBackdropMode
import com.example.core.model.MotionProfile
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.GrafenoVisualConfig
import com.example.ui.theme.InkDarkPrimary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
internal data class GrafenoNotificationVisualSpec(
    val icon: ImageVector,
    val badgeColor: Color,
)

private fun resolveNotificationVisualSpec(
    message: String,
    accent: Color,
    visualConfig: GrafenoVisualConfig,
): GrafenoNotificationVisualSpec {
    val lower = message.lowercase()
    return when {
        "secreto desbloqueado" in lower ||
            "bóveda" in lower ||
            "oráculo" in lower ||
            "35mm" in lower ||
            "prism" in lower ||
            "director's cut" in lower ||
            "pasaporte" in lower ||
            "noir" in lower ||
            "matrix" in lower -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.AutoAwesome,
                badgeColor = visualConfig.amberAccent,
            )
        }
        "limitad" in lower || "error" in lower || "no se pudo" in lower || "fallo" in lower || "sin " in lower -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.Info,
                badgeColor = visualConfig.amberAccent,
            )
        }
        "estilo" in lower || "apariencia" in lower || "paleta" in lower || "tema" in lower -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.AutoAwesome,
                badgeColor = accent,
            )
        }
        "siguiente:" in lower -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.SkipNext,
                badgeColor = accent,
            )
        }
        "subtítulo" in lower || "subtitulo" in lower || ".srt" in lower || ".ass" in lower -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.Subtitles,
                badgeColor = accent,
            )
        }
        "regenerando" in lower || "escane" in lower || "buscando" in lower || "sincroniz" in lower -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.Sync,
                badgeColor = visualConfig.secondaryAccentColor,
            )
        }
        "añadid" in lower || "aplicad" in lower || "guardad" in lower || "completad" in lower || "limp" in lower || "repar" in lower -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.CheckCircle,
                badgeColor = visualConfig.emeraldAccent,
            )
        }
        else -> {
            GrafenoNotificationVisualSpec(
                icon = Icons.Rounded.Tune,
                badgeColor = accent,
            )
        }
    }
}

/**
 * Compact, theme-adaptive floating notification pill (Dynamic Island / Grafeno glass style).
 */
@Composable
fun GrafenoFloatingNotificationPill(
    message: String?,
    notificationId: Long = 0L,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null,
    forceDarkSurface: Boolean = false,
    startClearance: Dp = 16.dp,
    endClearance: Dp = 16.dp,
    slotHeight: Dp = 48.dp,
    pillTestTag: String = "top_status_banner",
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var lastPayload by remember { mutableStateOf<Pair<String, Long>?>(null) }
    if (message != null) {
        lastPayload = message to notificationId
    }

    val dragOffsetY = remember { Animatable(0f) }
    LaunchedEffect(message, notificationId) {
        if (message != null) {
            dragOffsetY.snapTo(0f)
        }
    }

    val isInstant = visualConfig.motionProfile == MotionProfile.INSTANT ||
        visualConfig.animationSpeedScale <= 0.01f
    val isReduced = visualConfig.reduceMotion ||
        visualConfig.animationExtravagance == AnimationExtravaganceLevel.MINIMAL

    val enterTransition = remember(visualConfig) {
        when {
            isInstant -> fadeIn(androidx.compose.animation.core.snap())
            isReduced -> fadeIn(GrafenoTransitions.floatSpec(visualConfig, baseMs = 160))
            visualConfig.isLiquidGlassActive -> {
                fadeIn(tween(190)) +
                    scaleIn(
                        animationSpec = spring(
                            dampingRatio = 0.64f,
                            stiffness = 430f,
                        ),
                        initialScale = 0.84f,
                    ) +
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = 0.68f,
                            stiffness = 420f,
                        ),
                    ) { -(it * 0.45f).roundToInt() }
            }
            visualConfig.isCeramicMatteActive -> {
                fadeIn(GrafenoTransitions.floatSpec(visualConfig, baseMs = 150)) +
                    slideInVertically(GrafenoTransitions.intOffsetSpec(visualConfig, baseMs = 160)) {
                        -(it * 0.25f).roundToInt()
                    }
            }
            else -> {
                fadeIn(GrafenoTransitions.floatSpec(visualConfig, baseMs = 180)) +
                    scaleIn(
                        animationSpec = GrafenoTransitions.floatSpec(
                            config = visualConfig,
                            baseMs = 220,
                            dampingRatio = 0.78f,
                            stiffness = 440f,
                        ),
                        initialScale = 0.90f,
                    ) +
                    slideInVertically(GrafenoTransitions.intOffsetSpec(visualConfig, baseMs = 200)) {
                        -(it * 0.35f).roundToInt()
                    }
            }
        }
    }

    val exitTransition = remember(visualConfig) {
        when {
            isInstant -> fadeOut(androidx.compose.animation.core.snap())
            isReduced -> fadeOut(GrafenoTransitions.floatSpec(visualConfig, baseMs = 140))
            else -> {
                fadeOut(GrafenoTransitions.floatSpec(visualConfig, baseMs = 150)) +
                    scaleOut(
                        animationSpec = GrafenoTransitions.floatSpec(visualConfig, baseMs = 160),
                        targetScale = 0.92f,
                    ) +
                    slideOutVertically(GrafenoTransitions.intOffsetSpec(visualConfig, baseMs = 160)) {
                        -(it * 0.30f).roundToInt()
                    }
            }
        }
    }

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            AnimatedVisibility(
                visible = message != null,
                enter = enterTransition,
                exit = exitTransition,
            ) {
                val payload = lastPayload ?: return@AnimatedVisibility
                val activeAccent = accentOverride ?: visualConfig.accentColor
                val isLightEffective = visualConfig.isLight && !forceDarkSurface
                val isLiquidGlass = visualConfig.isLiquidGlassActive
                val isCeramicMatte = visualConfig.isCeramicMatteActive && !forceDarkSurface
                val liquidIntensity = visualConfig.liquidGlassIntensity.coerceIn(0f, 1f)
                val matteIntensity = visualConfig.matteIntensity.coerceIn(0f, 1f)

                val pillCornerDp: Dp? = if (isCeramicMatte) {
                    visualConfig.buttonCornerRadiusDp.coerceIn(14, 24).dp
                } else {
                    null
                }
                val pillShape = if (pillCornerDp != null) RoundedCornerShape(pillCornerDp) else CircleShape
                val shadowCornerDp = pillCornerDp ?: 26.dp

                val rawTint = if (forceDarkSurface) Color(0xFF0E1522) else visualConfig.glassSurfaceTint
                val pillSurfaceTint = when {
                    isCeramicMatte -> {
                        val mineralTarget = if (isLightEffective) Color(0xFFF3F6F9) else Color(0xFF1A222C)
                        lerp(rawTint, mineralTarget, 0.34f + matteIntensity * 0.40f)
                    }
                    isLiquidGlass && isLightEffective -> {
                        lerp(rawTint, Color(0xFFF8FCFF), 0.38f + liquidIntensity * 0.24f)
                    }
                    isLiquidGlass -> {
                        lerp(rawTint, activeAccent, 0.05f + liquidIntensity * 0.07f)
                    }
                    visualConfig.backdropMode == AppBackdropMode.AMOLED_PURE || forceDarkSurface -> {
                        lerp(Color(0xFF0B1019), activeAccent, 0.04f)
                    }
                    else -> rawTint
                }

                val surfaceAlpha = when {
                    isCeramicMatte -> (0.90f + matteIntensity * 0.10f).coerceIn(0.90f, 1.0f)
                    forceDarkSurface -> 0.86f
                    isLightEffective -> maxOf(0.86f, visualConfig.glassCardOpacity).coerceIn(0.82f, 0.98f)
                    visualConfig.glassCardOpacity >= 0.99f -> 0.98f
                    else -> (0.76f + (visualConfig.glassCardOpacity - 0.50f) * 0.40f).coerceIn(0.72f, 0.96f)
                }

                val borderAlpha = when {
                    isCeramicMatte -> (visualConfig.glassBorderOpacity * (0.75f + matteIntensity * 0.55f)).coerceIn(0.14f, 0.42f)
                    isLiquidGlass -> (visualConfig.glassBorderOpacity * (0.90f + liquidIntensity * 0.95f)).coerceIn(0.24f, 0.78f)
                    else -> maxOf(0.20f, visualConfig.glassBorderOpacity).coerceIn(0.18f, 0.54f)
                }
                val borderWidth = if (isLiquidGlass) {
                    maxOf(1.15.dp, visualConfig.glassBorderWidthDp.dp)
                } else {
                    visualConfig.glassBorderWidthDp.coerceIn(0.8f, 1.8f).dp
                }

                val borderBrush = when {
                    isLiquidGlass -> Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (borderAlpha * 1.3f).coerceIn(0.25f, 0.92f)),
                            activeAccent.copy(alpha = (borderAlpha * 0.95f).coerceIn(0.20f, 0.72f)),
                            visualConfig.secondaryAccentColor.copy(alpha = (borderAlpha * 0.78f).coerceIn(0.14f, 0.58f)),
                            Color.White.copy(alpha = (borderAlpha * 0.65f).coerceIn(0.16f, 0.52f)),
                        ),
                    )
                    isCeramicMatte -> {
                        val tone = if (isLightEffective) Color(0xFF94A3B8) else Color(0xFFE2E8F0)
                        Brush.linearGradient(
                            colors = listOf(
                                tone.copy(alpha = borderAlpha),
                                tone.copy(alpha = borderAlpha * 0.72f),
                            ),
                        )
                    }
                    isLightEffective -> Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.85f),
                            Color(0xFFCBD5E1).copy(alpha = 0.48f),
                            activeAccent.copy(alpha = 0.45f),
                        ),
                    )
                    else -> Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = borderAlpha * 1.1f),
                            activeAccent.copy(alpha = borderAlpha * 0.75f),
                            visualConfig.secondaryAccentColor.copy(alpha = borderAlpha * 0.55f),
                        ),
                    )
                }

                val specularOverlayModifier = when {
                    isCeramicMatte -> Modifier.grafenoCeramicMatteGrain(intensity = matteIntensity, enabled = true)
                    visualConfig.showGlassSpecularHighlight || isLiquidGlass -> {
                        val spec = if (isLiquidGlass) {
                            (0.55f + liquidIntensity * 0.55f).coerceIn(0.4f, 1.1f)
                        } else {
                            visualConfig.glassSpecularIntensity.coerceIn(0.2f, 1f)
                        }
                        Modifier.background(
                            brush = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = (if (isLightEffective) 0.42f else 0.14f) * spec),
                                0.42f to activeAccent.copy(alpha = 0.045f * spec),
                                1.0f to Color.Transparent,
                            ),
                        )
                    }
                    else -> Modifier
                }

                val dismissThresholdPx = with(density) { 22.dp.toPx() }
                val dragFadeDistancePx = with(density) { 46.dp.toPx() }
                val interactionSource = remember { MutableInteractionSource() }
                val inkTextColor = if (isLightEffective) InkDarkPrimary else InkPrimary

                val sizeSpec = remember(visualConfig) {
                    if (isInstant) {
                        androidx.compose.animation.core.snap<IntSize>()
                    } else {
                        spring(
                            dampingRatio = if (isLiquidGlass) 0.68f else 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .wrapContentWidth()
                        .widthIn(min = 120.dp, max = 332.dp)
                        .graphicsLayer {
                            val dy = dragOffsetY.value
                            translationY = dy
                            alpha = if (dy < 0f) {
                                (1f - (-dy / dragFadeDistancePx)).coerceIn(0.25f, 1f)
                            } else {
                                1f
                            }
                        }
                        .pointerInput(payload.second) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (dragOffsetY.value <= -dismissThresholdPx) {
                                            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                                            onDismiss()
                                        } else {
                                            dragOffsetY.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        dragOffsetY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f))
                                    }
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    scope.launch {
                                        val next = (dragOffsetY.value + dragAmount).coerceIn(-dragFadeDistancePx, 8f)
                                        dragOffsetY.snapTo(next)
                                    }
                                },
                            )
                        }
                        .grafenoOuterShadow(
                            shape = pillShape,
                            intensity = maxOf(0.32f, visualConfig.glassShadowIntensity),
                            isLight = isLightEffective,
                            isSelected = false,
                            flatMatte = isCeramicMatte,
                        )
                        .grafenoLiquidTouchPulse(
                            interactionSource = interactionSource,
                            accentColor = activeAccent,
                            cornerRadius = shadowCornerDp,
                        )
                        .clip(pillShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
                                onDismiss()
                            },
                        )
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = payload.first
                        }
                        .testTag(pillTestTag),
                    shape = pillShape,
                    color = pillSurfaceTint.copy(alpha = surfaceAlpha),
                    border = BorderStroke(width = borderWidth, brush = borderBrush),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                ) {
                    Box(
                        modifier = specularOverlayModifier
                            .grafenoDualChromaticBorder(cornerRadius = shadowCornerDp, strokeWidth = 1.2.dp)
                            .grafenoPrismOverdriveHalo(cornerRadius = shadowCornerDp, strokeWidth = 1.35.dp)
                            .grafenoAnamorphicAccentSweep(cornerRadius = shadowCornerDp)
                            .grafenoSpecularSheen(accentColor = activeAccent, cornerRadius = shadowCornerDp)
                            .animateContentSize(animationSpec = sizeSpec),
                    ) {
                        AnimatedContent(
                            targetState = payload,
                            transitionSpec = {
                                if (isInstant || isReduced) {
                                    fadeIn(tween(110)) togetherWith fadeOut(tween(90))
                                } else {
                                    (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 3 }) togetherWith
                                        (fadeOut(tween(110)) + slideOutVertically(tween(150)) { -it / 3 })
                                }
                            },
                            label = "floating_pill_payload",
                        ) { (text, _) ->
                            val spec = remember(text, activeAccent, visualConfig) {
                                resolveNotificationVisualSpec(text, activeAccent, visualConfig)
                            }
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .drawBehind {
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(
                                                        spec.badgeColor.copy(alpha = 0.28f),
                                                        Color.Transparent,
                                                    ),
                                                ),
                                                radius = size.maxDimension * 0.72f,
                                            )
                                        }
                                        .clip(CircleShape)
                                        .background(spec.badgeColor.copy(alpha = if (isLightEffective) 0.16f else 0.20f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GrafenoEnhancedIcon(
                                        imageVector = spec.icon,
                                        contentDescription = null,
                                        tint = spec.badgeColor,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }

                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = inkTextColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        measurePolicy = { measurables, constraints ->
            val startPx = startClearance.roundToPx().coerceAtLeast(0)
            val endPx = endClearance.roundToPx().coerceAtLeast(0)
            val minSlotH = slotHeight.roundToPx().coerceAtLeast(0)
            val maxAvailW = (constraints.maxWidth - startPx - endPx).coerceAtLeast(120.dp.roundToPx())
            val childConstraints = constraints.copy(
                minWidth = 0,
                maxWidth = minOf(constraints.maxWidth, maxAvailW),
                minHeight = 0,
            )
            val placeables = measurables.map { it.measure(childConstraints) }
            val placeable = placeables.firstOrNull { it.width > 0 && it.height > 0 }
            if (placeable == null) {
                layout(constraints.maxWidth, 0) {}
            } else {
                val layoutW = constraints.maxWidth
                val layoutH = maxOf(minSlotH, placeable.height)
                val minX = startPx.coerceAtMost((layoutW - placeable.width).coerceAtLeast(0))
                val maxX = (layoutW - endPx - placeable.width).coerceAtLeast(minX)
                val centeredX = ((layoutW - placeable.width) / 2).coerceIn(minX, maxX)
                val centeredY = ((layoutH - placeable.height) / 2).coerceAtLeast(0)
                layout(layoutW, layoutH) {
                    placeable.placeRelative(centeredX, centeredY)
                }
            }
        },
    )
}
