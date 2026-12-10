package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.R
import com.example.core.model.AccentSpecialEffectMode
import com.example.core.model.AmbientEffectLevel
import com.example.core.model.AppBackdropMode
import com.example.core.model.CardSelectionEffect
import com.example.core.model.MotionProfile
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.LocalDualChromaticPhase
import com.example.ui.theme.LocalGrafenoVisualConfig

/**
 * Dynamic ambient background layer that renders:
 * 1) Native GPU vertical/diagonal gradient for all 10 backdrop modes
 * 2) >2K high-res procedural artwork textures for textured modes modulated by backdropIntensity
 * 3) Dual-accent ambient glow halos (automatically paused when lifecycle is paused/stopped or reduceMotion is active)
 */
@Composable
fun DynamicAmbientBackdrop(
    accentColor: Color,
    blurIntensity: Float,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isLifecycleActive = lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    val gradStart by animateColorAsState(
        targetValue = visualConfig.canvasGradientStart,
        animationSpec = GrafenoTransitions.colorSpec(visualConfig, baseMs = 340),
        label = "ambient_canvas_start",
    )
    val gradEnd by animateColorAsState(
        targetValue = visualConfig.canvasGradientEnd,
        animationSpec = GrafenoTransitions.colorSpec(visualConfig, baseMs = 340),
        label = "ambient_canvas_end",
    )

    val textureRes = when (visualConfig.backdropMode) {
        AppBackdropMode.DARK_GALAXY -> R.drawable.img_backdrop_galaxy_1796644634259
        AppBackdropMode.NIGHT_OCEAN -> R.drawable.img_backdrop_ocean_1796644634442
        AppBackdropMode.MIDNIGHT_FOREST -> R.drawable.img_backdrop_forest_1796644634535
        AppBackdropMode.FRACTURED_GRAPHITE -> R.drawable.img_backdrop_graphite_1796644634541
        AppBackdropMode.NIGHT_NEBULA -> R.drawable.img_backdrop_nebula_1796644635430
        else -> null
    }

    val effectiveGlow = if (visualConfig.haloOnlyOnSelected ||
        visualConfig.ambientEffectLevel == AmbientEffectLevel.OFF ||
        visualConfig.backdropMode == AppBackdropMode.AMOLED_PURE
    ) {
        0f
    } else {
        (visualConfig.ambientGlowIntensity * visualConfig.ambientEffectLevel.multiplier).coerceIn(0f, 1.5f)
    }

    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = GrafenoTransitions.colorSpec(visualConfig, baseMs = 340),
        label = "ambient_accent",
    )
    val animatedSecondaryGlow by animateColorAsState(
        targetValue = visualConfig.secondaryAccentColor,
        animationSpec = GrafenoTransitions.colorSpec(visualConfig, baseMs = 340),
        label = "ambient_secondary_glow",
    )

    val dualPhaseState = LocalDualChromaticPhase.current
    val dualAuroraActive = isLifecycleActive &&
        !visualConfig.reduceMotion &&
        visualConfig.motionProfile != MotionProfile.INSTANT &&
        effectiveGlow > 0.04f &&
        (visualConfig.enableDualAliveFlow ||
            visualConfig.accentSpecialEffectMode == AccentSpecialEffectMode.DUAL_AURORA ||
            visualConfig.accentSpecialEffectMode == AccentSpecialEffectMode.FULL_SUITE_2K ||
            visualConfig.ambientEffectLevel == AmbientEffectLevel.INTENSE)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(gradStart, gradEnd),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            ),
    ) {
        if (textureRes != null) {
            val textureAlpha = (0.18f + visualConfig.backdropIntensity * 0.62f).coerceIn(0.14f, 0.85f)
            Image(
                painter = painterResource(id = textureRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = if (visualConfig.isLight) textureAlpha * 0.35f else textureAlpha,
                modifier = Modifier.fillMaxSize(),
            )
            // Legibility veil modulated inversely by backdropIntensity
            val veilAlpha = if (visualConfig.isLight) {
                (0.76f - visualConfig.backdropIntensity * 0.25f).coerceIn(0.45f, 0.82f)
            } else {
                (0.72f - visualConfig.backdropIntensity * 0.44f).coerceIn(0.22f, 0.78f)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                gradStart.copy(alpha = veilAlpha * 0.85f),
                                gradEnd.copy(alpha = veilAlpha),
                            ),
                        ),
                    ),
            )
        }

        if (effectiveGlow > 0.01f) {
            val effectiveBlur = minOf(blurIntensity, visualConfig.glassBlurIntensity).coerceIn(0.2f, 1.4f)
            val blurRadiusPx = 90f * effectiveBlur
            val isObsidianDynamic = visualConfig.backdropMode == AppBackdropMode.DYNAMIC_OBSIDIAN
            val primaryGlowAlpha = ((when {
                visualConfig.isLight -> 0.22f
                isObsidianDynamic -> 0.42f
                else -> 0.34f
            }) * effectiveGlow).coerceIn(0f, 0.72f)
            val secondaryGlowAlpha = ((if (visualConfig.isLight) 0.14f else 0.18f) * effectiveGlow).coerceIn(0f, 0.46f)
            val companionGlowAlpha = ((if (visualConfig.isLight) 0.11f else 0.15f) * effectiveGlow).coerceIn(0f, 0.36f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlur > 0.25f) {
                            renderEffect = RenderEffect
                                .createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
                                .asComposeRenderEffect()
                        }
                    }
                    .drawBehind {
                        val phase = if (dualAuroraActive) dualPhaseState.value else 0.25f
                        val wave = kotlin.math.sin(phase * 2f * kotlin.math.PI.toFloat())
                        val cosWave = kotlin.math.cos(phase * 2f * kotlin.math.PI.toFloat())
                        val driftRange = if (visualConfig.ambientEffectLevel == AmbientEffectLevel.INTENSE) 0.11f else 0.06f
                        val c1x = size.width * (0.20f + (wave * 0.5f + 0.5f) * driftRange)
                        val c1y = size.height * (0.12f + (cosWave * 0.5f + 0.5f) * (driftRange * 0.7f))
                        val breath1 = if (dualAuroraActive) (0.90f + 0.14f * wave) else 1f
                        val breath2 = if (dualAuroraActive) (0.90f - 0.14f * wave) else 1f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    animatedAccent.copy(alpha = (primaryGlowAlpha * breath1).coerceIn(0f, 0.78f)),
                                    animatedSecondaryGlow.copy(alpha = (secondaryGlowAlpha * 0.85f * breath2).coerceIn(0f, 0.52f)),
                                    Color.Transparent,
                                ),
                                center = Offset(c1x, c1y),
                                radius = size.maxDimension * 0.74f,
                            ),
                            radius = size.maxDimension * 0.74f,
                            center = Offset(c1x, c1y),
                        )
                        val c2x = size.width * (0.86f - (wave * 0.5f + 0.5f) * driftRange)
                        val c2y = size.height * (0.78f - (cosWave * 0.5f + 0.5f) * (driftRange * 0.75f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    animatedSecondaryGlow.copy(alpha = (companionGlowAlpha * 1.15f * breath2).coerceIn(0f, 0.48f)),
                                    animatedAccent.copy(alpha = (secondaryGlowAlpha * 0.75f * breath1).coerceIn(0f, 0.38f)),
                                    Color.Transparent,
                                ),
                                center = Offset(c2x, c2y),
                                radius = size.maxDimension * 0.68f,
                            ),
                            radius = size.maxDimension * 0.68f,
                            center = Offset(c2x, c2y),
                        )
                    },
            )
        }
    }
}

/**
 * High-craft translucent or matte glass surface honoring live user opacity (up to 100% matte),
 * border width & brightness, shadow elevation, specular highlight intensity, curvature, and selection glow.
 */
@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    containerAlpha: Float = 0.62f,
    tintColor: Color? = null,
    borderThickness: Dp? = null,
    isSelected: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val isLight = visualConfig.isLight
    val isLiquidGlass = visualConfig.isLiquidGlassActive
    val liquidIntensity = visualConfig.liquidGlassIntensity.coerceIn(0f, 1f)
    val isCeramicMatte = visualConfig.isCeramicMatteActive
    val matteIntensity = visualConfig.matteIntensity.coerceIn(0f, 1f)

    val resolvedShape = shape ?: RoundedCornerShape(visualConfig.cardCornerRadiusDp.dp)
    val resolvedBorderWidth = borderThickness ?: visualConfig.glassBorderWidthDp.dp

    val rawTint = tintColor ?: visualConfig.glassSurfaceTint
    val effectiveTint = when {
        isCeramicMatte -> {
            val mineralTarget = if (isLight) Color(0xFFF3F6F9) else Color(0xFF1A222C)
            androidx.compose.ui.graphics.lerp(rawTint, mineralTarget, 0.28f + matteIntensity * 0.42f)
        }
        isLiquidGlass && isLight -> {
            androidx.compose.ui.graphics.lerp(rawTint, Color(0xFFF8FCFF), 0.35f + liquidIntensity * 0.25f)
        }
        isLiquidGlass -> {
            androidx.compose.ui.graphics.lerp(rawTint, visualConfig.accentColor.copy(alpha = 1f), 0.04f + liquidIntensity * 0.06f)
        }
        else -> rawTint
    }

    val baseSurfaceTint = if (isSelected && visualConfig.cardSelectionEffect == CardSelectionEffect.COLOR_SHIFT) {
        androidx.compose.ui.graphics.lerp(effectiveTint, visualConfig.accentColor, if (isLight) 0.22f else 0.30f)
    } else {
        effectiveTint
    }

    val effectiveAlpha = when {
        isCeramicMatte -> (0.86f + matteIntensity * 0.14f).coerceIn(0.86f, 1.0f)
        visualConfig.glassCardOpacity >= 0.99f -> 1.0f
        else -> {
            val t = ((visualConfig.glassCardOpacity - 0.30f) / 0.70f).coerceIn(0f, 1f)
            val hierarchyBias = ((containerAlpha - 0.62f) * 0.25f).coerceIn(-0.08f, 0.12f)
            val liquidClarityOffset = if (isLiquidGlass) -(0.06f * liquidIntensity) else 0f
            if (isLight) {
                (0.32f + t * 0.65f + hierarchyBias + liquidClarityOffset).coerceIn(0.30f, 0.98f)
            } else {
                (0.28f + t * 0.68f + hierarchyBias + liquidClarityOffset).coerceIn(0.24f, 0.98f)
            }
        }
    }

    val baseBorderAlpha = if (isCeramicMatte) {
        (visualConfig.glassBorderOpacity * (0.65f + matteIntensity * 0.65f)).coerceIn(0.08f, 0.44f)
    } else if (isLiquidGlass) {
        (visualConfig.glassBorderOpacity * (0.72f + liquidIntensity * 0.92f)).coerceIn(0.14f, 0.75f)
    } else {
        visualConfig.glassBorderOpacity.coerceIn(0f, 0.50f)
    }
    val borderAlpha = if (isSelected && visualConfig.cardSelectionEffect == CardSelectionEffect.GLOW_BORDER) {
        maxOf(baseBorderAlpha, 0.65f)
    } else {
        baseBorderAlpha
    }

    val borderBrush = when {
        isSelected -> Brush.linearGradient(
            colors = listOf(
                visualConfig.accentColor.copy(alpha = 0.90f),
                visualConfig.secondaryAccentColor.copy(alpha = 0.72f),
            ),
        )
        isLiquidGlass -> {
            val whitePrism = Color.White.copy(alpha = (borderAlpha * (if (isLight) 1.35f else 1.15f)).coerceIn(0.18f, 0.92f))
            val coolPrism = visualConfig.accentColor.copy(alpha = (borderAlpha * 0.85f).coerceIn(0.10f, 0.65f))
            val violetPrism = visualConfig.secondaryAccentColor.copy(alpha = (borderAlpha * 0.72f).coerceIn(0.08f, 0.55f))
            val bounceRim = Color.White.copy(alpha = (borderAlpha * 0.55f).coerceIn(0.08f, 0.48f))
            Brush.linearGradient(
                colors = listOf(whitePrism, coolPrism, violetPrism, bounceRim),
            )
        }
        isCeramicMatte -> {
            val tone = if (isLight) Color(0xFF94A3B8) else Color(0xFFE2E8F0)
            Brush.linearGradient(
                colors = listOf(
                    tone.copy(alpha = borderAlpha * 1.05f),
                    tone.copy(alpha = borderAlpha * 0.72f),
                ),
            )
        }
        isLight -> {
            val whiteRimAlpha = (borderAlpha * 1.85f).coerceIn(0f, 0.85f)
            val coolIceRimAlpha = (borderAlpha * 0.72f).coerceIn(0f, 0.32f)
            val accentRimAlpha = (borderAlpha * 0.95f).coerceIn(0f, 0.44f)
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = whiteRimAlpha),
                    Color(0xFFCBD5E1).copy(alpha = coolIceRimAlpha),
                    visualConfig.accentColor.copy(alpha = accentRimAlpha),
                ),
            )
        }
        else -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = borderAlpha),
                Color.White.copy(alpha = borderAlpha * 0.35f),
                visualConfig.accentColor.copy(alpha = borderAlpha * 0.55f),
            ),
        )
    }

    val specularIntensity = when {
        isCeramicMatte -> 0f
        isLiquidGlass -> ((if (visualConfig.showGlassSpecularHighlight) visualConfig.glassSpecularIntensity else 0.45f) *
            (0.45f + liquidIntensity * 0.75f)).coerceIn(0f, 1.15f)
        visualConfig.showGlassSpecularHighlight -> visualConfig.glassSpecularIntensity.coerceIn(0f, 1f)
        else -> 0f
    }

    val surfaceModifier = when {
        isCeramicMatte -> {
            Modifier.grafenoCeramicMatteGrain(intensity = matteIntensity, enabled = true)
        }
        isLiquidGlass && specularIntensity > 0.02f -> {
            val topAlpha = (if (isLight) 0.44f else 0.16f) * specularIntensity
            val midAccent = visualConfig.accentColor.copy(alpha = 0.045f * specularIntensity * liquidIntensity)
            val bottomRimAlpha = (if (isLight) 0.24f else 0.07f) * specularIntensity
            Modifier.background(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = topAlpha.coerceIn(0f, 0.55f)),
                    0.26f to midAccent,
                    0.78f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = bottomRimAlpha.coerceIn(0f, 0.30f)),
                ),
            )
        }
        specularIntensity > 0.02f -> {
            Modifier.background(
                brush = if (isLight) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f * specularIntensity),
                            Color.Transparent,
                        ),
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.09f * specularIntensity),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.02f * specularIntensity),
                        ),
                    )
                },
            )
        }
        else -> Modifier
    }

    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected && visualConfig.cardSelectionEffect == CardSelectionEffect.SCALE) 1.035f else 1.0f,
        animationSpec = GrafenoTransitions.floatSpec(visualConfig, baseMs = 180),
        label = "card_selection_scale",
    )

    val showBorder = (resolvedBorderWidth > 0.dp && borderAlpha > 0.01f) || isSelected
    val effectiveShadowIntensity = if (isCeramicMatte) {
        (visualConfig.glassShadowIntensity * (0.60f + matteIntensity * 0.50f)).coerceIn(0f, 0.72f)
    } else if (isLiquidGlass) {
        (visualConfig.glassShadowIntensity * (0.65f + liquidIntensity * 0.45f)).coerceIn(0f, 0.65f)
    } else {
        visualConfig.glassShadowIntensity
    }

    val selectedCornerDp = visualConfig.cardCornerRadiusDp.dp
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            }
            .grafenoOuterShadow(
                shape = resolvedShape,
                intensity = effectiveShadowIntensity,
                isLight = isLight,
                isSelected = isSelected,
                flatMatte = isCeramicMatte,
            ),
        shape = resolvedShape,
        color = baseSurfaceTint.copy(alpha = effectiveAlpha),
        border = if (showBorder) {
            BorderStroke(
                width = if (isSelected) maxOf(resolvedBorderWidth, 1.5.dp) else resolvedBorderWidth,
                brush = borderBrush,
            )
        } else null,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        val baseInnerModifier = if (isSelected) {
            surfaceModifier
                .grafenoDualChromaticBorder(cornerRadius = selectedCornerDp, strokeWidth = 1.6.dp)
                .grafenoAnamorphicAccentSweep(cornerRadius = selectedCornerDp)
        } else {
            surfaceModifier
        }
        val innerModifier = if (visualConfig.easterEggPrismOverdrive) {
            baseInnerModifier.grafenoPrismOverdriveHalo(
                cornerRadius = selectedCornerDp,
                strokeWidth = if (isSelected) 2.0.dp else 1.4.dp,
            )
        } else {
            baseInnerModifier
        }
        Box(
            modifier = innerModifier,
            content = content,
        )
    }
}

/**
 * Draws a crisp, outer-only soft drop shadow strictly outside [shape] using ClipOp.Difference,
 * preventing Android RenderNode outline shadows from bleeding dark gray behind translucent glass.
 */
fun Modifier.grafenoOuterShadow(
    shape: Shape,
    intensity: Float,
    isLight: Boolean,
    isSelected: Boolean = false,
    flatMatte: Boolean = false,
): Modifier = drawBehind {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0.01f) return@drawBehind

    val outline = shape.createOutline(size, layoutDirection, this)
    val innerPath = Path().apply { addOutline(outline) }

    val baseColor = if (isLight) Color(0xFF475569) else Color.Black
    val selectedBoost = if (isSelected && !flatMatte) 1.22f else 1.0f
    val maxSpreadPx = if (flatMatte) {
        (if (isLight) 3.2.dp else 4.2.dp).toPx() * clamped
    } else {
        (if (isLight) 5.5.dp else 7.5.dp).toPx() * clamped * selectedBoost
    }
    val yOffsetPx = if (flatMatte) {
        2.6.dp.toPx() * clamped
    } else {
        1.5.dp.toPx() * clamped
    }

    clipPath(innerPath, ClipOp.Difference) {
        val steps = if (flatMatte) 2 else 3
        for (i in 1..steps) {
            val fraction = i / steps.toFloat()
            val strokePx = maxSpreadPx * fraction
            val layerAlpha = if (flatMatte) {
                if (isLight) (0.045f * (1.1f - fraction * 0.6f) * clamped).coerceIn(0f, 0.065f)
                else (0.16f * (1.1f - fraction * 0.6f) * clamped).coerceIn(0f, 0.24f)
            } else if (isLight) {
                (0.052f * (1.15f - fraction * 0.72f) * clamped * selectedBoost).coerceIn(0f, 0.085f)
            } else {
                (0.22f * (1.15f - fraction * 0.72f) * clamped * selectedBoost).coerceIn(0f, 0.34f)
            }
            translate(top = yOffsetPx * fraction) {
                drawOutline(
                    outline = outline,
                    color = baseColor.copy(alpha = layerAlpha),
                    style = Stroke(width = strokePx * 2f),
                )
            }
        }
    }
}

/**
 * Scroll-reactive circular floating back button anchored top-left.
 */
@Composable
fun FloatingCircularBackButton(
    visible: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String = "floating_back_button",
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val density = LocalDensity.current
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = GrafenoTransitions.floatSpec(
            config = visualConfig,
            baseMs = 240,
            dampingRatio = 0.78f,
            stiffness = 460f,
        ),
        label = "floating_back_morph",
    )

    if (progress <= 0.01f && !visible) return

    val travelPx = with(density) { 10.dp.toPx() }
    val scale = 0.70f + (0.30f * progress)
    val baseAlpha = when {
        visualConfig.isLight -> maxOf(0.88f, visualConfig.glassCardOpacity)
        visualConfig.backdropMode == AppBackdropMode.AMOLED_PURE -> 0.90f
        else -> maxOf(0.76f, visualConfig.glassCardOpacity)
    }
    val interactionSource = remember { MutableInteractionSource() }

    FrostedGlassSurface(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                scaleX = scale
                scaleY = scale
                translationY = (1f - progress) * -travelPx
            }
            .grafenoLiquidTouchPulse(
                interactionSource = interactionSource,
                cornerRadius = 24.dp,
            )
            .grafenoSpecularSheen(
                accentColor = visualConfig.accentColor,
                cornerRadius = 24.dp,
            ),
        shape = CircleShape,
        containerAlpha = baseAlpha,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = visible,
                    onClick = onClick,
                )
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            GrafenoEnhancedIcon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = contentDescription,
                tint = visualConfig.inkPrimary,
            )
        }
    }
}
