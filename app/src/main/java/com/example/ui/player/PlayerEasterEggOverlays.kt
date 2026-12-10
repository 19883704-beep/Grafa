package com.example.ui.player

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.core.model.DecoderPreference
import com.example.core.model.MotionProfile
import com.example.sandbox.player.PcmSpectrumAnalyzer
import com.example.sandbox.player.PlayerEngineState
import com.example.sandbox.player.PlayerTimelineState
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoTransitions
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PROJECTOR_35MM_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float uMotionScale;

    float hash21(float2 p) {
        p = fract(p * float2(123.34, 456.21));
        p += dot(p, p + 45.32);
        return fract(p.x * p.y);
    }

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(uResolution, float2(1.0));
        float2 centered = uv - float2(0.5);
        float dist = length(centered * float2(1.0, 0.86));

        // Optical gate vignette (warm tungsten perimeter)
        float vignette = smoothstep(0.36, 0.88, dist);

        // 24 fps quantized film grain seed
        float frameTick = floor(uTime * 24.0 * max(uMotionScale, 0.01));
        float2 grainCoord = floor(fragCoord * 0.55) + float2(frameTick * 17.0, frameTick * 31.0);
        float grain = hash21(grainCoord) - 0.5;

        // Subtle vertical gate hair / micro-scratch on rare frames
        float scratchBand = smoothstep(0.0028, 0.0, abs(uv.x - (0.18 + 0.64 * hash21(float2(frameTick, 3.0)))));
        float scratchGate = step(0.92, hash21(float2(frameTick, 9.0))) * scratchBand * 0.10;

        // Gentle 24Hz shutter micro-pulse
        float shutter = sin(uTime * 150.796) * 0.012 * uMotionScale;

        float warmStrength = vignette * 0.34 + max(0.0, shutter);
        float grainOverlay = grain * (0.085 + vignette * 0.055) + scratchGate;

        half3 tint = half3(0.18, 0.11, 0.04) * half(warmStrength) + half3(0.95, 0.88, 0.74) * half(max(0.0, grainOverlay));
        float alpha = clamp(vignette * 0.42 + abs(grainOverlay) * 0.45 + max(0.0, shutter), 0.0, 0.56);
        return half4(tint, half(alpha));
    }
"""

@Composable
fun FilmProjector35mmOverlay(
    enabled: Boolean,
    isInPip: Boolean,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val allowMotion = !visualConfig.reduceMotion &&
        visualConfig.motionProfile != MotionProfile.INSTANT &&
        lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    AnimatedVisibility(
        visible = enabled && !isInPip,
        enter = fadeIn(GrafenoTransitions.floatSpec(visualConfig, 260)),
        exit = fadeOut(GrafenoTransitions.floatSpec(visualConfig, 220)),
        modifier = modifier,
    ) {
        val timePhase = if (allowMotion) {
            val infinite = rememberInfiniteTransition(label = "projector_35mm_clock")
            val anim by infinite.animateFloat(
                initialValue = 0f,
                targetValue = 20f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 20_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "projector_35mm_time",
            )
            anim
        } else {
            1.4f
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && visualConfig.enableGpuShaders) {
            Projector35mmAgslLayer(
                timeSec = timePhase,
                motionScale = if (allowMotion) 1f else 0f,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Projector35mmCanvasFallback(
                timeSec = timePhase,
                allowMotion = allowMotion,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Projector35mmAgslLayer(
    timeSec: Float,
    motionScale: Float,
    modifier: Modifier = Modifier,
) {
    val shader = remember {
        runCatching { RuntimeShader(PROJECTOR_35MM_AGSL) }.getOrNull()
    }
    if (shader == null) {
        Projector35mmCanvasFallback(
            timeSec = timeSec,
            allowMotion = motionScale > 0f,
            modifier = modifier,
        )
        return
    }
    val brush = remember(shader) { ShaderBrush(shader) }
    val sepiaCueColor = Color(0xFFF6D992)

    Canvas(modifier = modifier.testTag("projector_35mm_overlay")) {
        shader.setFloatUniform("uResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        shader.setFloatUniform("uTime", timeSec)
        shader.setFloatUniform("uMotionScale", motionScale)
        drawRect(brush = brush)

        // Authentic cinema changeover cue mark ("cigarette burn") once every 20s for ~0.42s
        val cyclePos = timeSec % 20f
        if (cyclePos in 19.35f..19.77f && motionScale > 0f) {
            val cueAlpha = (1f - kotlin.math.abs(cyclePos - 19.56f) / 0.21f).coerceIn(0f, 1f) * 0.72f
            val center = Offset(size.width * 0.945f, size.height * 0.11f)
            drawCircle(
                color = Color.Black.copy(alpha = cueAlpha * 0.65f),
                radius = 12.dp.toPx(),
                center = center,
            )
            drawCircle(
                color = sepiaCueColor.copy(alpha = cueAlpha),
                radius = 9.5.dp.toPx(),
                center = center,
                style = Stroke(width = 2.2.dp.toPx()),
            )
            drawCircle(
                color = sepiaCueColor.copy(alpha = cueAlpha * 0.55f),
                radius = 4.5.dp.toPx(),
                center = center,
            )
        }
    }
}

@Composable
private fun Projector35mmCanvasFallback(
    timeSec: Float,
    allowMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val warmGate = Color(0xFF28180A)
    val grainTint = Color(0xFFF5E6C4)
    Canvas(modifier = modifier.testTag("projector_35mm_overlay")) {
        val pulse = if (allowMotion) (sin(timeSec * 48f) * 0.015f) else 0f
        drawRect(
            brush = Brush.radialGradient(
                0.0f to Color.Transparent,
                0.56f to warmGate.copy(alpha = (0.10f + pulse).coerceAtLeast(0f)),
                1.0f to warmGate.copy(alpha = (0.42f + pulse).coerceIn(0f, 0.52f)),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = maxOf(size.width, size.height) * 0.72f,
            ),
        )
        // Lightweight organic 35mm grain speckles (48 deterministic dots quantized at 24fps)
        val tick = if (allowMotion) (timeSec * 24f).toInt() else 7
        for (i in 0 until 48) {
            val sx = (((i * 73 + tick * 37) * 97) % 1000) / 1000f
            val sy = (((i * 131 + tick * 53) * 61) % 1000) / 1000f
            val radius = (1.0f + ((i + tick) % 2) * 0.6f).dp.toPx()
            drawCircle(
                color = grainTint.copy(alpha = 0.045f),
                radius = radius,
                center = Offset(sx * size.width, sy * size.height),
            )
        }
    }
}

@Composable
fun DirectorsCutHudOverlay(
    visible: Boolean,
    isInPip: Boolean,
    engineState: PlayerEngineState,
    timelineState: PlayerTimelineState,
    accentColor: Color,
    maxWidthPx: Float,
    maxHeightPx: Float,
    onSampleSpectrum: (FloatArray) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val spectrumBands = remember { FloatArray(PcmSpectrumAnalyzer.BAND_COUNT) }
    val peakHold = remember { FloatArray(PcmSpectrumAnalyzer.BAND_COUNT) }
    var spectrumFrameCounter by remember { mutableLongStateOf(0L) }

    LaunchedEffect(
        visible,
        isInPip,
        engineState.isPlaying,
        engineState.audioOffloadEnabled,
        lifecycleState,
    ) {
        if (!visible || isInPip || !lifecycleState.isAtLeast(Lifecycle.State.STARTED)) return@LaunchedEffect
        val pollDelayMs = if (visualConfig.motionProfile == MotionProfile.INSTANT || visualConfig.reduceMotion) 120L else 33L
        while (isActive) {
            onSampleSpectrum(spectrumBands)
            for (i in spectrumBands.indices) {
                if (!engineState.isPlaying) {
                    spectrumBands[i] *= 0.82f
                }
                val current = spectrumBands[i].coerceIn(0f, 1f)
                peakHold[i] = maxOf(current, peakHold[i] * 0.94f)
            }
            spectrumFrameCounter++
            delay(pollDelayMs)
        }
    }

    AnimatedVisibility(
        visible = visible && !isInPip,
        enter = fadeIn(GrafenoTransitions.floatSpec(visualConfig, 200)),
        exit = fadeOut(GrafenoTransitions.floatSpec(visualConfig, 160)),
        modifier = modifier,
    ) {
        val secondary = visualConfig.secondaryAccentColor
        val decoderLabel = when (engineState.decoderPreference) {
            DecoderPreference.AUTO_HARDWARE_FIRST -> "Auto HW+FFmpeg"
            DecoderPreference.FFMPEG_PREFER -> "FFmpeg SW"
            DecoderPreference.HARDWARE_ONLY -> "MediaCodec HW"
        }
        val resolutionText = if (engineState.videoWidth > 0 && engineState.videoHeight > 0) {
            "${engineState.videoWidth}×${engineState.videoHeight}"
        } else {
            "--"
        }
        val fpsText = if (engineState.videoFps > 0f) {
            String.format(Locale.US, "%.2f fps", engineState.videoFps)
        } else {
            "Auto fps"
        }
        val audioRateText = if (engineState.audioSampleRateHz > 0) {
            String.format(Locale.US, "%.1f kHz", engineState.audioSampleRateHz / 1000f)
        } else {
            "-- kHz"
        }

        Surface(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .pointerInput(maxWidthPx, maxHeightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val boundX = (maxWidthPx * 0.45f).coerceAtLeast(120f)
                        val boundY = (maxHeightPx * 0.42f).coerceAtLeast(120f)
                        offsetX = (offsetX + dragAmount.x).coerceIn(-boundX, boundX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(-boundY, boundY)
                    }
                }
                .widthIn(min = 248.dp, max = 310.dp)
                .testTag("directors_cut_hud"),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0A0D14).copy(alpha = 0.82f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MovieFilter,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "DIRECTOR'S CUT HUD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (engineState.isPlaying) visualConfig.emeraldAccent else visualConfig.amberAccent,
                            ),
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .size(32.dp)
                            .testTag("directors_cut_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar monitor Director's Cut",
                            tint = Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // Telemetry Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TelemetryCell(
                        label = "CÓDEC / RES",
                        value = "${engineState.videoCodecLabel.ifBlank { "--" }} · $resolutionText",
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryCell(
                        label = "COLOR / FPS",
                        value = "${engineState.videoHdrLabel} · $fpsText",
                        accentColor = secondary,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TelemetryCell(
                        label = "MOTOR / BÚFER",
                        value = "$decoderLabel · ${timelineState.bufferedPercentage}%",
                        accentColor = visualConfig.emeraldAccent,
                        modifier = Modifier.weight(1f),
                    )
                    TelemetryCell(
                        label = "AUDIO / VEL",
                        value = "${engineState.audioChannelLayoutLabel.ifBlank { "PCM" }} · $audioRateText · ${String.format(Locale.US, "%.2gx", engineState.playbackSpeed)}",
                        accentColor = visualConfig.amberAccent,
                        modifier = Modifier.weight(1f),
                    )
                }

                // 12-band PCM Spectrum Bar Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "ESPECTRO PCM 12-BAND",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        Text(
                            text = if (engineState.audioOffloadEnabled) "DSP OFFLOAD" else "${engineState.videoColorSpaceLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                            ),
                            color = if (engineState.audioOffloadEnabled) visualConfig.amberAccent else secondary,
                        )
                    }

                    if (engineState.audioOffloadEnabled) {
                        Text(
                            text = "Offload hardware activo: el flujo omite mezcla PCM",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    } else {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .testTag("directors_cut_spectrum_canvas"),
                        ) {
                            // Read tick counter inside draw block so Canvas invalidates smoothly without recomposition
                            val frameTick = spectrumFrameCounter
                            if (frameTick >= 0L) {
                                val count = spectrumBands.size
                                val gap = 4.dp.toPx()
                                val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                                val minBarH = 3.dp.toPx()
                                val barBrush = Brush.verticalGradient(
                                    colors = listOf(secondary, accentColor),
                                    startY = 0f,
                                    endY = size.height,
                                )

                                for (i in 0 until count) {
                                    val x = i * (barWidth + gap)
                                    val amp = spectrumBands[i].coerceIn(0f, 1f)
                                    val barH = (minBarH + (size.height - minBarH) * amp).coerceIn(minBarH, size.height)
                                    val topY = size.height - barH

                                    // Dim backdrop track
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.08f),
                                        topLeft = Offset(x, 0f),
                                        size = Size(barWidth, size.height),
                                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                    )

                                    // Active spectral level
                                    drawRoundRect(
                                        brush = barBrush,
                                        topLeft = Offset(x, topY),
                                        size = Size(barWidth, barH),
                                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                    )

                                    // Peak cap dot/line
                                    val peakY = (size.height - (minBarH + (size.height - minBarH) * peakHold[i].coerceIn(0f, 1f)))
                                        .coerceIn(0f, size.height - 2.dp.toPx())
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.88f),
                                        topLeft = Offset(x, peakY),
                                        size = Size(barWidth, 2.dp.toPx()),
                                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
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
private fun TelemetryCell(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = accentColor.copy(alpha = 0.92f),
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontFeatureSettings = "tnum",
            ),
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
