package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.core.model.AccentSpecialEffectMode
import com.example.core.model.AnimationExtravaganceLevel
import com.example.core.model.AppBackdropMode
import com.example.core.model.LoadingAnimationStyle
import com.example.core.model.MotionProfile
import com.example.core.model.TactileFeedbackMode
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.LocalDualChromaticPhase
import com.example.ui.theme.LocalGrafenoVisualConfig
import kotlinx.coroutines.delay

/**
 * AGSL unsharp-mask clarity & high-DPI micro-contrast shader (Android 13+ / API 33+).
 * Samples orthogonal neighbors at sub-texel offsets to sharpen vector icon silhouettes
 * without clipping alpha or introducing halos.
 */
private const val ICON_SHARPEN_AGSL = """
    uniform shader content;
    uniform float amount;
    half4 main(float2 coord) {
        half4 center = content.eval(coord);
        if (center.a <= 0.01) return center;
        half4 left   = content.eval(coord + float2(-1.1, 0.0));
        half4 right  = content.eval(coord + float2(1.1, 0.0));
        half4 up     = content.eval(coord + float2(0.0, -1.1));
        half4 down   = content.eval(coord + float2(0.0, 1.1));
        half4 blur = (left + right + up + down) * 0.25;
        half3 highFreq = center.rgb - blur.rgb;
        half3 crisp = clamp(center.rgb + highFreq * amount, 0.0, 1.0);
        return half4(crisp, center.a);
    }
"""

/**
 * Applies post-processing clarity and micro-contrast enhancement to vector icons and small glyphs
 * when `enableIconQualityEnhancement` or `enableMaxRenderMode` is active.
 */
fun Modifier.grafenoIconPostProcess(
    enabled: Boolean? = null,
    isMaxMode: Boolean? = null,
    enableGpuShaders: Boolean? = null,
    prominent: Boolean = false,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val maxMode = isMaxMode ?: visualConfig.enableMaxRenderMode
    val baseActive = enabled ?: (visualConfig.enableIconQualityEnhancement || maxMode)
    val active = baseActive && (enabled == true || prominent || maxMode)
    if (!active) return@composed this

    val shadersOn = enableGpuShaders ?: visualConfig.enableGpuShaders
    val sharpenAmount = if (maxMode) 0.62f else 0.38f

    val agslEffect = remember(active, maxMode, shadersOn) {
        if (shadersOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val shader = RuntimeShader(ICON_SHARPEN_AGSL)
                shader.setFloatUniform("amount", sharpenAmount)
                RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
            }.getOrNull()
        } else {
            null
        }
    }

    this
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            if (agslEffect != null) {
                renderEffect = agslEffect
            }
        }
        .drawWithContent {
            drawContent()
            if (maxMode) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.09f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.34f, size.height * 0.28f),
                        radius = size.maxDimension * 0.72f,
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
            }
        }
}

@Composable
fun GrafenoEnhancedIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    forceEnhance: Boolean? = null,
    prominent: Boolean = false,
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.grafenoIconPostProcess(
            enabled = forceEnhance,
            prominent = prominent,
        ),
    )
}

/**
 * Animated diagonal specular sheen beam for primary CTAs, Hero actions, and Modo Máximo surfaces.
 */
fun Modifier.grafenoSpecularSheen(
    accentColor: Color,
    cornerRadius: Dp = 14.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val shouldRun = (enabled ?: true) &&
        lifecycleState.isAtLeast(Lifecycle.State.STARTED) &&
        !visualConfig.reduceMotion &&
        visualConfig.enableGpuShaders &&
        visualConfig.showGlassSpecularHighlight &&
        visualConfig.motionProfile != MotionProfile.INSTANT &&
        visualConfig.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT

    if (!shouldRun) return@composed this

    val durationMs = (3200f / visualConfig.animationSpeedScale.coerceIn(0.5f, 1.8f))
        .toInt()
        .coerceIn(1800, 5200)

    val transition = rememberInfiniteTransition(label = "grafeno_specular_sheen")
    val sweep by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheen_progress",
    )

    this.drawWithContent {
        drawContent()
        val beamStartX = size.width * sweep - size.height * 0.45f
        val beamEndX = beamStartX + size.width * 0.42f
        val radiusPx = cornerRadius.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = if (visualConfig.enableMaxRenderMode) 0.22f else 0.14f),
                    accentColor.copy(alpha = 0.12f),
                    Color.Transparent,
                ),
                start = Offset(beamStartX, 0f),
                end = Offset(beamEndX, size.height),
            ),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
        )
    }
}

private const val CERAMIC_MATTE_GRAIN_AGSL = """
    uniform float intensity;
    uniform float isLight;
    half4 main(float2 coord) {
        float2 cell = floor(coord * 0.90);
        float n = fract(sin(dot(cell, float2(12.9898, 78.233))) * 43758.5453);
        float signedNoise = n - 0.5;
        float lum = (signedNoise > 0.0)
            ? (isLight > 0.5 ? 0.98 : 0.86)
            : (isLight > 0.5 ? 0.42 : 0.05);
        float alpha = abs(signedNoise) * 2.0 * intensity * (isLight > 0.5 ? 0.058 : 0.072);
        return half4(lum * alpha, lum * alpha, lum * alpha, alpha);
    }
"""

private val fallbackCeramicGrainDarkBrush: ShaderBrush by lazy { createCeramicTileBrush(isLight = false) }
private val fallbackCeramicGrainLightBrush: ShaderBrush by lazy { createCeramicTileBrush(isLight = true) }

private fun createCeramicTileBrush(isLight: Boolean): ShaderBrush {
    val size = 64
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            val hash = ((x * 374761393 + y * 668265263) xor 0x5bd1e995) * 1274126177
            val n = ((hash ushr 24) and 0xFF) / 255f
            val signedNoise = n - 0.5f
            val baseColor = when {
                signedNoise > 0f && isLight -> Color.White
                signedNoise > 0f -> Color(0xFFDDE5EE)
                isLight -> Color(0xFF475569)
                else -> Color.Black
            }
            val a = (kotlin.math.abs(signedNoise) * 2f * 0.068f).coerceIn(0f, 0.08f)
            pixels[y * size + x] = baseColor.copy(alpha = a).toArgb()
        }
    }
    bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
    return ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

fun Modifier.grafenoCeramicMatteGrain(
    intensity: Float? = null,
    enabled: Boolean? = null,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val active = enabled ?: visualConfig.isCeramicMatteActive
    val effectiveIntensity = (intensity ?: visualConfig.matteIntensity).coerceIn(0f, 1f)
    if (!active || effectiveIntensity <= 0.01f) return@composed this

    val isLight = visualConfig.isLight
    val useAgsl = visualConfig.enableGpuShaders && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val agslBrush = remember(useAgsl, effectiveIntensity, isLight) {
        if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val shader = RuntimeShader(CERAMIC_MATTE_GRAIN_AGSL).apply {
                    setFloatUniform("intensity", effectiveIntensity)
                    setFloatUniform("isLight", if (isLight) 1f else 0f)
                }
                ShaderBrush(shader)
            }.getOrNull()
        } else {
            null
        }
    }

    val fallbackBrush = if (isLight) fallbackCeramicGrainLightBrush else fallbackCeramicGrainDarkBrush
    val fallbackAlpha = (0.35f + effectiveIntensity * 0.65f).coerceIn(0f, 1f)

    this.drawWithContent {
        drawContent()
        if (agslBrush != null) {
            drawRect(brush = agslBrush)
        } else {
            drawRect(brush = fallbackBrush, alpha = fallbackAlpha)
        }
    }
}

fun Modifier.grafenoLiquidTouchPulse(
    isPressed: Boolean,
    accentColor: Color? = null,
    cornerRadius: Dp = 18.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val active = (enabled ?: visualConfig.isLiquidGlassActive) &&
        !visualConfig.reduceMotion &&
        visualConfig.motionProfile != MotionProfile.INSTANT

    if (!active) return@composed this

    val intensity = visualConfig.liquidGlassIntensity.coerceIn(0f, 1f)
    val scaleAmount = 0.945f + (1f - intensity) * 0.02f
    val stretchX by animateFloatAsState(
        targetValue = if (isPressed) scaleAmount * 1.014f else 1f,
        animationSpec = spring(
            dampingRatio = if (isPressed) 0.85f else 0.52f,
            stiffness = if (isPressed) 900f else 420f,
        ),
        label = "liquid_pulse_scale_x",
    )
    val stretchY by animateFloatAsState(
        targetValue = if (isPressed) scaleAmount else 1f,
        animationSpec = spring(
            dampingRatio = if (isPressed) 0.85f else 0.50f,
            stiffness = if (isPressed) 900f else 400f,
        ),
        label = "liquid_pulse_scale_y",
    )
    val bloomAlpha by animateFloatAsState(
        targetValue = if (isPressed) (0.16f + intensity * 0.16f) else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 90 else 260),
        label = "liquid_pulse_bloom",
    )
    val resolvedAccent = accentColor ?: visualConfig.accentColor

    this
        .graphicsLayer {
            scaleX = stretchX
            scaleY = stretchY
        }
        .drawWithContent {
            drawContent()
            if (bloomAlpha > 0.005f) {
                val radiusPx = cornerRadius.toPx()
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = bloomAlpha),
                            resolvedAccent.copy(alpha = bloomAlpha * 0.55f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.35f, size.height * 0.25f),
                        radius = size.maxDimension * 0.88f,
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }
        }
}

fun Modifier.grafenoLiquidTouchPulse(
    interactionSource: InteractionSource,
    accentColor: Color? = null,
    cornerRadius: Dp = 18.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    this.grafenoLiquidTouchPulse(
        isPressed = isPressed,
        accentColor = accentColor,
        cornerRadius = cornerRadius,
        enabled = enabled,
    )
}

fun Modifier.grafenoStaggeredEntrance(
    index: Int,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val shouldAnimate = visualConfig.motionProfile != MotionProfile.INSTANT &&
        (visualConfig.animationExtravagance.ordinal >= AnimationExtravaganceLevel.ELEGANT.ordinal ||
            visualConfig.isLiquidGlassActive)

    if (!shouldAnimate) return@composed this

    val cappedIndex = index.coerceIn(0, 8)
    val progress = remember { Animatable(0f) }

    LaunchedEffect(cappedIndex) {
        if (cappedIndex > 0) {
            delay(cappedIndex * 24L)
        }
        val damping = when {
            visualConfig.isLiquidGlassActive && !visualConfig.reduceMotion -> 0.64f
            visualConfig.isCeramicMatteActive -> 1.0f
            visualConfig.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT -> 0.72f
            else -> 0.84f
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = GrafenoTransitions.floatSpec(
                config = visualConfig,
                baseMs = if (visualConfig.isCeramicMatteActive) 180 else 260,
                dampingRatio = damping,
                stiffness = if (visualConfig.isLiquidGlassActive) 360f else 380f,
            ),
        )
    }

    val p = progress.value
    val startScale = when {
        visualConfig.isLiquidGlassActive -> 0.91f
        visualConfig.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT -> 0.93f
        else -> 0.97f
    }
    val startOffset = when {
        visualConfig.isLiquidGlassActive -> 20f
        visualConfig.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT -> 22f
        else -> 10f
    }

    this.graphicsLayer {
        alpha = p.coerceIn(0f, 1f)
        val s = startScale + (1f - startScale) * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * startOffset
    }
}

fun Modifier.grafenoLiveOverlayBlur(
    active: Boolean,
    radiusPx: Float = 26f,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val allowed = active &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        visualConfig.enableGpuShaders &&
        visualConfig.backdropMode != AppBackdropMode.AMOLED_PURE &&
        visualConfig.animationExtravagance.ordinal >= AnimationExtravaganceLevel.ELEGANT.ordinal

    if (!allowed) return@composed this

    val clampedRadius = (radiusPx * visualConfig.glassBlurIntensity).coerceIn(6f, 44f)
    this.graphicsLayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            renderEffect = RenderEffect
                .createBlurEffect(clampedRadius, clampedRadius, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    }
}

@Composable
fun AnimatedOdometerText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = 1,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val useOdometer = visualConfig.motionProfile != MotionProfile.INSTANT &&
        visualConfig.animationExtravagance.ordinal >= AnimationExtravaganceLevel.ELEGANT.ordinal

    if (!useOdometer) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = style,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }

    AnimatedContent(
        targetState = text,
        transitionSpec = {
            val dur = if (visualConfig.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT) 240 else 170
            (fadeIn(tween(dur)) + slideInVertically(spring(dampingRatio = 0.82f)) { it / 3 }) togetherWith
                (fadeOut(tween(dur / 2)) + slideOutVertically(tween(dur)) { -it / 3 })
        },
        label = "odometer_text",
        modifier = modifier,
    ) { value ->
        Text(
            text = value,
            color = color,
            style = style,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GrafenoLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalGrafenoVisualConfig.current.accentColor,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    when (visualConfig.loadingAnimationStyle) {
        LoadingAnimationStyle.NONE -> Unit
        LoadingAnimationStyle.CIRCULAR -> {
            CircularProgressIndicator(
                color = color,
                strokeWidth = 2.5.dp,
                modifier = modifier.size(22.dp),
            )
        }
        LoadingAnimationStyle.LINES -> {
            LinearProgressIndicator(
                color = color,
                trackColor = visualConfig.trackSubtle,
                modifier = modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        }
        LoadingAnimationStyle.SKELETON -> {
            val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
            val alpha = if (lifecycleState.isAtLeast(Lifecycle.State.STARTED) && !visualConfig.reduceMotion) {
                val inf = rememberInfiniteTransition(label = "skeleton_pulse")
                val pulse by inf.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 0.65f,
                    animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                    label = "skeleton_alpha",
                )
                pulse
            } else {
                0.35f
            }
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(visualConfig.controlCornerRadiusDp.dp))
                        .background(color.copy(alpha = alpha)),
                )
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(visualConfig.controlCornerRadiusDp.dp))
                        .background(visualConfig.secondaryAccentColor.copy(alpha = alpha * 0.75f)),
                )
            }
        }
    }
}

private const val ANAMORPHIC_DUAL_FLARE_AGSL = """
    uniform float2 resolution;
    uniform float phase;
    uniform float4 primaryColor;
    uniform float4 secondaryColor;
    half4 main(float2 coord) {
        float2 uv = coord / max(resolution, float2(1.0, 1.0));
        float sweep = -0.35 + phase * 1.70;
        float diag = (uv.x * 0.82 + uv.y * 0.18) - sweep;
        float core = exp(-diag * diag * 78.0);
        float streak = exp(-abs(uv.y - 0.14) * 18.0) * exp(-diag * diag * 26.0);
        float intensity = clamp(core * 0.24 + streak * 0.20, 0.0, 0.38);
        float blendT = clamp(uv.x * 0.65 + sin(phase * 6.28318) * 0.2 + 0.15, 0.0, 1.0);
        half4 tint = mix(half4(primaryColor), half4(secondaryColor), half(blendT));
        return half4(tint.rgb * half(intensity), half(intensity));
    }
"""

fun Modifier.grafenoDualChromaticBorder(
    cornerRadius: Dp = 20.dp,
    strokeWidth: Dp = 1.4.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val dualModeActive = visualConfig.enableDualPalette &&
        (visualConfig.enableDualAliveFlow ||
            visualConfig.accentSpecialEffectMode == AccentSpecialEffectMode.DUAL_AURORA ||
            visualConfig.accentSpecialEffectMode == AccentSpecialEffectMode.FULL_SUITE_2K)
    val active = (enabled ?: dualModeActive) &&
        !visualConfig.reduceMotion &&
        visualConfig.motionProfile != MotionProfile.INSTANT &&
        !visualConfig.isCeramicMatteActive

    if (!active) return@composed this

    val phaseState = LocalDualChromaticPhase.current
    val primary = visualConfig.accentColor
    val secondary = visualConfig.secondaryAccentColor

    this.drawWithContent {
        drawContent()
        val p = phaseState.value
        val angle = p * 2f * kotlin.math.PI.toFloat()
        val dx = kotlin.math.cos(angle) * size.width * 0.42f
        val dy = kotlin.math.sin(angle) * size.height * 0.42f
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rPx = cornerRadius.toPx()
        val sPx = strokeWidth.toPx()
        val breathAlpha = (0.36f + 0.18f * kotlin.math.sin(angle)).coerceIn(0.22f, 0.62f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    primary.copy(alpha = breathAlpha),
                    Color.White.copy(alpha = breathAlpha * 0.52f),
                    secondary.copy(alpha = breathAlpha),
                    primary.copy(alpha = breathAlpha * 0.65f),
                ),
                start = Offset(cx - dx, cy - dy),
                end = Offset(cx + dx, cy + dy),
            ),
            cornerRadius = CornerRadius(rPx, rPx),
            style = Stroke(width = sPx),
        )
    }
}

fun Modifier.grafenoAnamorphicAccentSweep(
    cornerRadius: Dp = 20.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val mode = visualConfig.accentSpecialEffectMode
    val modeEnabled = mode == AccentSpecialEffectMode.ANAMORPHIC_FLARE ||
        mode == AccentSpecialEffectMode.FULL_SUITE_2K
    val active = (enabled ?: modeEnabled) &&
        !visualConfig.reduceMotion &&
        visualConfig.enableGpuShaders &&
        visualConfig.motionProfile != MotionProfile.INSTANT &&
        !visualConfig.isCeramicMatteActive

    if (!active) return@composed this

    val phaseState = LocalDualChromaticPhase.current
    val primary = visualConfig.accentColor
    val secondary = visualConfig.secondaryAccentColor

    val shader = remember(active) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(ANAMORPHIC_DUAL_FLARE_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val shaderBrush = remember(shader) { shader?.let(::ShaderBrush) }

    this.drawWithContent {
        drawContent()
        val p = phaseState.value
        val rPx = cornerRadius.toPx()
        if (shader != null && shaderBrush != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && size.width > 1f && size.height > 1f) {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("phase", p)
            shader.setFloatUniform("primaryColor", primary.red, primary.green, primary.blue, 1f)
            shader.setFloatUniform("secondaryColor", secondary.red, secondary.green, secondary.blue, 1f)
            drawRoundRect(
                brush = shaderBrush,
                cornerRadius = CornerRadius(rPx, rPx),
            )
        } else {
            val beamX = size.width * (-0.3f + p * 1.6f)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        primary.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.12f),
                        secondary.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    start = Offset(beamX - size.width * 0.22f, 0f),
                    end = Offset(beamX + size.width * 0.22f, size.height),
                ),
                cornerRadius = CornerRadius(rPx, rPx),
            )
        }
    }
}

fun Modifier.grafenoPrismaticTapRipple(
    cornerRadius: Dp = 18.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val effectAllowed = visualConfig.accentSpecialEffectMode == AccentSpecialEffectMode.PRISMATIC_RIPPLE ||
        visualConfig.accentSpecialEffectMode == AccentSpecialEffectMode.FULL_SUITE_2K
    val visualTactileAllowed = visualConfig.tactileFeedbackMode == TactileFeedbackMode.VISUAL ||
        visualConfig.tactileFeedbackMode == TactileFeedbackMode.SYNCED
    val active = (enabled ?: (effectAllowed || visualTactileAllowed)) &&
        !visualConfig.reduceMotion &&
        visualConfig.motionProfile != MotionProfile.INSTANT

    if (!active) return@composed this

    val tapCenterState = remember { mutableStateOf(Offset.Unspecified) }
    val rippleCounter = remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(rippleCounter.intValue) {
        if (rippleCounter.intValue > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = GrafenoTransitions.floatSpec(
                    config = visualConfig,
                    baseMs = 380,
                    dampingRatio = 0.72f,
                    stiffness = 340f,
                ),
            )
        }
    }

    val primary = visualConfig.accentColor
    val secondary = visualConfig.secondaryAccentColor

    this
        .pointerInput(active) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val down = event.changes.firstOrNull { it.pressed && !it.previousPressed }
                    if (down != null) {
                        tapCenterState.value = down.position
                        rippleCounter.intValue += 1
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            val p = progress.value
            val origin = tapCenterState.value
            if (p in 0.001f..0.995f && origin != Offset.Unspecified) {
                val fade = (1f - p).coerceIn(0f, 1f)
                val maxR = size.maxDimension * 0.95f
                val currentR = (12.dp.toPx() + maxR * p).coerceAtLeast(1f)
                val rPx = cornerRadius.toPx()
                val ringWidth = (3.5.dp.toPx() * (0.45f + fade * 0.55f)).coerceAtLeast(1f)

                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            primary.copy(alpha = 0.24f * fade),
                            secondary.copy(alpha = 0.28f * fade),
                            Color.White.copy(alpha = 0.16f * fade),
                            Color.Transparent,
                        ),
                        center = origin,
                        radius = currentR,
                    ),
                    cornerRadius = CornerRadius(rPx, rPx),
                )
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.42f * fade),
                            secondary.copy(alpha = 0.42f * fade),
                            primary.copy(alpha = 0.42f * fade),
                        ),
                        center = origin,
                    ),
                    radius = currentR * 0.72f,
                    center = origin,
                    style = Stroke(width = ringWidth),
                )
            }
        }
}

fun Modifier.grafenoCinemaNoirFilter(
    enabled: Boolean,
): Modifier = composed {
    if (!enabled) return@composed this
    val visualConfig = LocalGrafenoVisualConfig.current
    val noirEffect = remember(enabled, visualConfig.enableGpuShaders) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && visualConfig.enableGpuShaders) {
            val satMatrix = ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.12f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            satMatrix.postConcat(contrastMatrix)
            RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(satMatrix)).asComposeRenderEffect()
        } else {
            null
        }
    }

    if (noirEffect != null) {
        this.graphicsLayer {
            renderEffect = noirEffect
        }
    } else {
        this.drawWithContent {
            drawContent()
            drawRect(color = Color(0xFF0E1117).copy(alpha = 0.34f))
        }
    }
}

@Composable
fun MatrixPhosphorCascadeOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val visualConfig = LocalGrafenoVisualConfig.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val allowMotion = lifecycleState.isAtLeast(Lifecycle.State.STARTED) &&
        !visualConfig.reduceMotion &&
        visualConfig.motionProfile != MotionProfile.INSTANT

    val progress = if (allowMotion) {
        val infinite = rememberInfiniteTransition(label = "matrix_cascade_clock")
        val anim by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "matrix_cascade_phase",
        )
        anim
    } else {
        0.38f
    }

    val phosphorHead = Color(0xFFA7F3D0)
    val phosphorBody = Color(0xFF10B981)
    val columnCount = 20

    Canvas(modifier = modifier.fillMaxSize()) {
        val colSpacing = size.width / columnCount.toFloat()
        val cellHeight = 14.dp.toPx()
        val trailSteps = 12
        for (col in 0 until columnCount) {
            val speedFactor = 1f + (col % 3) * 0.45f
            val phaseOffset = ((col * 37) % 100) / 100f
            val cyclePos = (progress * speedFactor + phaseOffset) % 1f
            val headY = cyclePos * (size.height + trailSteps * cellHeight) - (trailSteps * cellHeight * 0.35f)
            val x = col * colSpacing + colSpacing * 0.5f

            for (step in 0 until trailSteps) {
                val y = headY - step * cellHeight
                if (y < -cellHeight || y > size.height + cellHeight) continue
                val fade = (1f - step.toFloat() / trailSteps.toFloat()).coerceIn(0f, 1f)
                val alpha = if (step == 0) 0.42f else (0.20f * fade)
                val glyphColor = if (step == 0) phosphorHead else phosphorBody
                val blockW = if (step == 0) 3.2.dp.toPx() else 2.2.dp.toPx()
                val blockH = (8.dp.toPx() * (0.55f + 0.45f * ((col + step) % 2))).coerceAtLeast(3f)
                drawRoundRect(
                    color = glyphColor.copy(alpha = alpha),
                    topLeft = Offset(x - blockW * 0.5f, y),
                    size = androidx.compose.ui.geometry.Size(blockW, blockH),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                )
            }
        }
    }
}

fun Modifier.grafenoPrismOverdriveHalo(
    cornerRadius: Dp = 20.dp,
    strokeWidth: Dp = 1.6.dp,
    enabled: Boolean? = null,
): Modifier = composed {
    val visualConfig = LocalGrafenoVisualConfig.current
    val active = (enabled ?: visualConfig.easterEggPrismOverdrive) && !visualConfig.isCeramicMatteActive
    if (!active) return@composed this

    val phaseState = LocalDualChromaticPhase.current
    val allowMotion = !visualConfig.reduceMotion && visualConfig.motionProfile != MotionProfile.INSTANT

    this.drawWithContent {
        drawContent()
        val phase = if (allowMotion) phaseState.value else 0.12f
        val angle = phase * 2f * kotlin.math.PI.toFloat()
        val dx = kotlin.math.cos(angle) * size.width * 0.48f
        val dy = kotlin.math.sin(angle) * size.height * 0.48f
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rPx = cornerRadius.toPx()
        val sPx = strokeWidth.toPx()
        val prismAlpha = 0.56f

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF35C5F4).copy(alpha = prismAlpha),
                    Color(0xFFA855F7).copy(alpha = prismAlpha),
                    Color(0xFFFF4ED8).copy(alpha = prismAlpha),
                    Color(0xFFFFB020).copy(alpha = prismAlpha),
                    Color(0xFF10B981).copy(alpha = prismAlpha),
                ),
                start = Offset(cx - dx, cy - dy),
                end = Offset(cx + dx, cy + dy),
            ),
            cornerRadius = CornerRadius(rPx, rPx),
            style = Stroke(width = sPx),
        )
    }
}
