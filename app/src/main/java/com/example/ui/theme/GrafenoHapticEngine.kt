package com.example.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.example.core.model.AnimationCurvePreset
import com.example.core.model.AnimationSpeedPreset
import com.example.core.model.MotionProfile
import com.example.core.model.TactileFeedbackMode
import com.example.core.model.WindowOpenStyle
import kotlin.math.roundToInt

enum class GrafenoHapticEvent {
    CARD_SELECT,
    PAGE_TRANSITION,
    WINDOW_OPEN,
    WINDOW_CLOSE,
    PRIMARY_ACTION,
    ACCENT_APPLY,
    SLIDER_DETENT,
}

/**
 * Hardware vibrator controller synchronized with Compose animation curves, speeds,
 * and window open styles. Uses VibrationEffect.Composition primitives on API 30+
 * with amplitude-envelope waveform fallbacks on API 26-29 and safe no-op when
 * hardware lacks a vibrator or tactile mode is VISUAL/OFF.
 */
class GrafenoHapticEngine(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val hasHardwareVibrator: Boolean = runCatching {
        vibrator?.hasVibrator() == true
    }.getOrDefault(false)

    private val hasAmplitudeControl: Boolean = runCatching {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasAmplitudeControl() == true
    }.getOrDefault(false)

    private var lastTriggerMs: Long = 0L

    fun perform(
        event: GrafenoHapticEvent,
        config: GrafenoVisualConfig,
    ) {
        val vib = vibrator ?: return
        if (!hasHardwareVibrator) return
        val mode = config.tactileFeedbackMode
        if (mode != TactileFeedbackMode.HAPTIC && mode != TactileFeedbackMode.SYNCED) return

        val now = android.os.SystemClock.uptimeMillis()
        val minInterval = if (event == GrafenoHapticEvent.SLIDER_DETENT) 24L else 36L
        if (now - lastTriggerMs < minInterval) return
        lastTriggerMs = now

        val scale = config.hapticIntensityLevel.scale.coerceIn(0.45f, 1.25f)
        val durationFactor = when {
            config.motionProfile == MotionProfile.INSTANT -> 0.6f
            config.reduceMotion -> 0.72f
            else -> (config.animationSpeedPreset.durationMs / 240f).coerceIn(0.55f, 1.35f)
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val composition = buildCompositionFor(
                    vib = vib,
                    event = event,
                    curve = config.animationCurve,
                    windowOpenStyle = config.windowOpenStyle,
                    scale = scale,
                    durationFactor = durationFactor,
                )
                if (composition != null) {
                    vib.vibrate(composition)
                    return
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = buildWaveformOrOneShot(
                    event = event,
                    curve = config.animationCurve,
                    speed = config.animationSpeedPreset,
                    scale = scale,
                    durationFactor = durationFactor,
                )
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val ms = when (event) {
                    GrafenoHapticEvent.SLIDER_DETENT -> 8L
                    GrafenoHapticEvent.CARD_SELECT -> 16L
                    GrafenoHapticEvent.ACCENT_APPLY -> 24L
                    else -> 20L
                }
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        }
    }

    private fun buildCompositionFor(
        vib: Vibrator,
        event: GrafenoHapticEvent,
        curve: AnimationCurvePreset,
        windowOpenStyle: WindowOpenStyle,
        scale: Float,
        durationFactor: Float,
    ): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null

        val clickOk = vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
        val tickOk = vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
        val lowTickOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        } else {
            false
        }
        val riseOk = vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
        val fallOk = vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)

        if (!clickOk && !tickOk) return null

        val comp = VibrationEffect.startComposition()
        val strong = (0.76f * scale).coerceIn(0.25f, 1.0f)
        val mid = (0.50f * scale).coerceIn(0.18f, 0.92f)
        val soft = (0.28f * scale).coerceIn(0.12f, 0.72f)
        val echoDelay = (48f * durationFactor).roundToInt().coerceIn(22, 95)

        val secondaryTick = if (lowTickOk) {
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        } else if (tickOk) {
            VibrationEffect.Composition.PRIMITIVE_TICK
        } else {
            VibrationEffect.Composition.PRIMITIVE_CLICK
        }
        val primaryClick = if (clickOk) {
            VibrationEffect.Composition.PRIMITIVE_CLICK
        } else {
            VibrationEffect.Composition.PRIMITIVE_TICK
        }

        when (event) {
            GrafenoHapticEvent.SLIDER_DETENT -> {
                comp.addPrimitive(secondaryTick, soft)
            }

            GrafenoHapticEvent.CARD_SELECT -> {
                comp.addPrimitive(primaryClick, strong)
                if (curve == AnimationCurvePreset.SPRING_ORGANIC || curve == AnimationCurvePreset.SPRING_LIGHT) {
                    val bounceGain = if (curve == AnimationCurvePreset.SPRING_LIGHT) mid else soft
                    comp.addPrimitive(secondaryTick, bounceGain, echoDelay)
                }
            }

            GrafenoHapticEvent.PRIMARY_ACTION -> {
                comp.addPrimitive(primaryClick, strong)
                if (curve == AnimationCurvePreset.SPRING_ORGANIC || curve == AnimationCurvePreset.SPRING_LIGHT) {
                    comp.addPrimitive(secondaryTick, mid, (echoDelay * 0.85f).roundToInt())
                }
            }

            GrafenoHapticEvent.PAGE_TRANSITION -> {
                when (curve) {
                    AnimationCurvePreset.EASE_OUT -> {
                        comp.addPrimitive(primaryClick, mid)
                        if (fallOk) comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, soft, 18)
                    }
                    AnimationCurvePreset.EASE_IN_OUT -> {
                        if (riseOk) {
                            comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, soft)
                            comp.addPrimitive(primaryClick, mid, (echoDelay * 0.9f).roundToInt())
                        } else {
                            comp.addPrimitive(secondaryTick, soft)
                            comp.addPrimitive(primaryClick, mid, (echoDelay * 0.9f).roundToInt())
                        }
                    }
                    AnimationCurvePreset.SPRING_ORGANIC,
                    AnimationCurvePreset.SPRING_LIGHT -> {
                        comp.addPrimitive(primaryClick, mid)
                        comp.addPrimitive(secondaryTick, soft, echoDelay)
                        if (curve == AnimationCurvePreset.SPRING_LIGHT) {
                            comp.addPrimitive(secondaryTick, (soft * 0.65f).coerceIn(0.10f, 0.50f), (echoDelay * 0.72f).roundToInt())
                        }
                    }
                }
            }

            GrafenoHapticEvent.WINDOW_OPEN -> {
                when (windowOpenStyle) {
                    WindowOpenStyle.SCALE -> {
                        if (riseOk) comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, mid)
                        comp.addPrimitive(primaryClick, strong, 24)
                        if (curve == AnimationCurvePreset.SPRING_ORGANIC || curve == AnimationCurvePreset.SPRING_LIGHT) {
                            comp.addPrimitive(secondaryTick, soft, echoDelay)
                        }
                    }
                    WindowOpenStyle.SLIDE -> {
                        comp.addPrimitive(secondaryTick, soft)
                        comp.addPrimitive(primaryClick, mid, (echoDelay * 0.8f).roundToInt())
                    }
                    WindowOpenStyle.FADE -> {
                        comp.addPrimitive(secondaryTick, mid)
                    }
                }
            }

            GrafenoHapticEvent.WINDOW_CLOSE -> {
                if (fallOk) {
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, mid)
                } else {
                    comp.addPrimitive(secondaryTick, soft)
                }
            }

            GrafenoHapticEvent.ACCENT_APPLY -> {
                // Dual-accent signature: crisp primary beat + harmonic secondary echo
                comp.addPrimitive(primaryClick, strong)
                comp.addPrimitive(secondaryTick, mid, 44)
                if (curve == AnimationCurvePreset.SPRING_ORGANIC || curve == AnimationCurvePreset.SPRING_LIGHT) {
                    comp.addPrimitive(secondaryTick, soft, 38)
                }
            }
        }
        return comp.compose()
    }

    private fun buildWaveformOrOneShot(
        event: GrafenoHapticEvent,
        curve: AnimationCurvePreset,
        speed: AnimationSpeedPreset,
        scale: Float,
        durationFactor: Float,
    ): VibrationEffect {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            throw IllegalStateException("Requires API 26+")
        }
        if (!hasAmplitudeControl) {
            val durationMs = when (event) {
                GrafenoHapticEvent.SLIDER_DETENT -> 8L
                GrafenoHapticEvent.CARD_SELECT -> 16L
                GrafenoHapticEvent.ACCENT_APPLY -> 26L
                else -> (18L * durationFactor).toLong().coerceIn(10L, 42L)
            }
            return VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }

        val ampHigh = (195f * scale).roundToInt().coerceIn(45, 255)
        val ampMid = (128f * scale).roundToInt().coerceIn(30, 220)
        val ampLow = (72f * scale).roundToInt().coerceIn(20, 175)
        val gap = (38f * (speed.durationMs / 240f)).roundToInt().coerceIn(18, 68).toLong()

        return when (event) {
            GrafenoHapticEvent.SLIDER_DETENT -> {
                VibrationEffect.createOneShot(8L, ampLow)
            }
            GrafenoHapticEvent.CARD_SELECT,
            GrafenoHapticEvent.PRIMARY_ACTION -> {
                if (curve == AnimationCurvePreset.SPRING_ORGANIC || curve == AnimationCurvePreset.SPRING_LIGHT) {
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 14L, gap, 10L),
                        intArrayOf(0, ampHigh, 0, ampLow),
                        -1,
                    )
                } else {
                    VibrationEffect.createOneShot(15L, ampHigh)
                }
            }
            GrafenoHapticEvent.PAGE_TRANSITION,
            GrafenoHapticEvent.WINDOW_OPEN -> {
                when (curve) {
                    AnimationCurvePreset.EASE_IN_OUT -> VibrationEffect.createWaveform(
                        longArrayOf(0L, 12L, 16L, 16L, 18L, 10L),
                        intArrayOf(0, ampLow, 0, ampMid, 0, ampLow),
                        -1,
                    )
                    AnimationCurvePreset.SPRING_ORGANIC,
                    AnimationCurvePreset.SPRING_LIGHT -> VibrationEffect.createWaveform(
                        longArrayOf(0L, 16L, gap, 11L, (gap * 0.75f).toLong(), 8L),
                        intArrayOf(0, ampHigh, 0, ampMid, 0, ampLow),
                        -1,
                    )
                    AnimationCurvePreset.EASE_OUT -> VibrationEffect.createWaveform(
                        longArrayOf(0L, 18L, 14L, 10L),
                        intArrayOf(0, ampHigh, 0, ampLow),
                        -1,
                    )
                }
            }
            GrafenoHapticEvent.WINDOW_CLOSE -> {
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 12L, 16L, 8L),
                    intArrayOf(0, ampMid, 0, ampLow),
                    -1,
                )
            }
            GrafenoHapticEvent.ACCENT_APPLY -> {
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 16L, 38L, 12L),
                    intArrayOf(0, ampHigh, 0, ampMid),
                    -1,
                )
            }
        }
    }
}

val LocalGrafenoHapticEngine: ProvidableCompositionLocal<GrafenoHapticEngine?> =
    staticCompositionLocalOf { null }

@Composable
fun rememberGrafenoHapticEngine(): GrafenoHapticEngine {
    val context = LocalContext.current.applicationContext
    return remember(context) { GrafenoHapticEngine(context) }
}
