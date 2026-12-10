package com.example.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import com.example.core.model.AnimationCurvePreset
import com.example.core.model.AnimationExtravaganceLevel
import com.example.core.model.MotionProfile
import com.example.core.model.PageTransitionType
import com.example.core.model.TransitionStyle
import com.example.core.model.WindowOpenStyle
import kotlin.math.roundToInt

/**
 * Centralized motion and transition engine driven by effective user settings:
 * (MotionProfile, reduceMotion, AnimationSpeedPreset, PageTransitionType,
 *  AnimationCurvePreset, WindowOpenStyle, AnimationExtravaganceLevel).
 */
object GrafenoTransitions {

    private fun isInstant(config: GrafenoVisualConfig): Boolean =
        config.motionProfile == MotionProfile.INSTANT ||
            config.animationSpeedScale <= 0.01f ||
            config.pageTransitionType == PageTransitionType.NONE

    private fun extravaganceDampingMultiplier(config: GrafenoVisualConfig): Float = when (config.animationExtravagance) {
        AnimationExtravaganceLevel.MINIMAL -> 1.25f
        AnimationExtravaganceLevel.SUBTLE -> 1.12f
        AnimationExtravaganceLevel.ELEGANT -> 1.0f
        AnimationExtravaganceLevel.EXTRAVAGANT -> 0.86f
    }

    private fun extravaganceDurationMultiplier(config: GrafenoVisualConfig): Float = when (config.animationExtravagance) {
        AnimationExtravaganceLevel.MINIMAL -> 0.55f
        AnimationExtravaganceLevel.SUBTLE -> 0.78f
        AnimationExtravaganceLevel.ELEGANT -> 1.0f
        AnimationExtravaganceLevel.EXTRAVAGANT -> 1.16f
    }

    private fun scaledDuration(baseMs: Int, config: GrafenoVisualConfig): Int {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return 0
        val presetRatio = config.animationSpeedPreset.durationMs / 240f
        val presetScale = config.animationSpeedPreset.speedScale.coerceAtLeast(0.5f)
        val extraSpeedFactor = (config.animationSpeedScale / presetScale).coerceIn(0.6f, 1.6f)
        val profileMultiplier = when {
            config.reduceMotion -> 0.65f
            config.motionProfile == MotionProfile.FLUID_120HZ -> 1.0f
            config.motionProfile == MotionProfile.REDUCED -> 0.78f
            else -> 0f
        }
        val extraMul = extravaganceDurationMultiplier(config)
        return ((baseMs * presetRatio * profileMultiplier * extraMul) / extraSpeedFactor)
            .roundToInt()
            .coerceIn(40, 950)
    }

    private fun easingFor(curve: AnimationCurvePreset): Easing = when (curve) {
        AnimationCurvePreset.EASE_OUT -> androidx.compose.animation.core.CubicBezierEasing(0.0f, 0.0f, 0.16f, 1.0f)
        AnimationCurvePreset.EASE_IN_OUT -> androidx.compose.animation.core.CubicBezierEasing(0.45f, 0.0f, 0.55f, 1.0f)
        AnimationCurvePreset.SPRING_ORGANIC,
        AnimationCurvePreset.SPRING_LIGHT -> FastOutSlowInEasing
    }

    private fun isSpringCurve(config: GrafenoVisualConfig): Boolean {
        if (config.reduceMotion || config.motionProfile == MotionProfile.INSTANT) return false
        if (config.isCeramicMatteActive) return false
        if (config.isLiquidGlassActive) return true
        return config.animationCurve == AnimationCurvePreset.SPRING_ORGANIC ||
            config.animationCurve == AnimationCurvePreset.SPRING_LIGHT
    }

    private fun effectiveSpringDamping(base: Float, config: GrafenoVisualConfig): Float {
        val curveAdjust = when {
            config.isLiquidGlassActive -> 0.76f
            config.animationCurve == AnimationCurvePreset.SPRING_LIGHT -> 0.80f
            else -> 1.0f
        }
        return (base * curveAdjust * extravaganceDampingMultiplier(config)).coerceIn(0.52f, 1.0f)
    }

    fun floatSpec(
        config: GrafenoVisualConfig,
        baseMs: Int = 240,
        dampingRatio: Float = 0.78f,
        stiffness: Float = Spring.StiffnessMedium,
    ): FiniteAnimationSpec<Float> {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return snap()
        if (config.animationExtravagance == AnimationExtravaganceLevel.MINIMAL) {
            return tween(durationMillis = scaledDuration(baseMs, config), easing = LinearOutSlowInEasing)
        }
        return if (isSpringCurve(config)) {
            spring(
                dampingRatio = effectiveSpringDamping(dampingRatio, config),
                stiffness = (stiffness * config.animationSpeedScale).coerceIn(140f, 1200f),
            )
        } else {
            tween(
                durationMillis = scaledDuration(baseMs, config),
                easing = easingFor(config.animationCurve),
            )
        }
    }

    fun dpSpec(
        config: GrafenoVisualConfig,
        baseMs: Int = 240,
        dampingRatio: Float = 0.76f,
        stiffness: Float = 400f,
    ): FiniteAnimationSpec<Dp> {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return snap()
        if (config.animationExtravagance == AnimationExtravaganceLevel.MINIMAL) {
            return tween(durationMillis = scaledDuration(baseMs, config), easing = LinearOutSlowInEasing)
        }
        return if (isSpringCurve(config)) {
            spring(
                dampingRatio = effectiveSpringDamping(dampingRatio, config),
                stiffness = (stiffness * config.animationSpeedScale).coerceIn(140f, 1200f),
            )
        } else {
            tween(
                durationMillis = scaledDuration(baseMs, config),
                easing = easingFor(config.animationCurve),
            )
        }
    }

    fun colorSpec(config: GrafenoVisualConfig, baseMs: Int = 220): FiniteAnimationSpec<Color> {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return snap()
        return if (isSpringCurve(config)) {
            spring(stiffness = (Spring.StiffnessMedium * config.animationSpeedScale).coerceIn(160f, 1000f))
        } else {
            tween(
                durationMillis = scaledDuration(baseMs, config),
                easing = easingFor(config.animationCurve),
            )
        }
    }

    fun intOffsetSpec(
        config: GrafenoVisualConfig,
        baseMs: Int = 260,
        dampingRatio: Float = 0.84f,
        stiffness: Float = 380f,
    ): FiniteAnimationSpec<IntOffset> {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return snap()
        return if (isSpringCurve(config)) {
            spring(
                dampingRatio = effectiveSpringDamping(dampingRatio, config),
                stiffness = (stiffness * config.animationSpeedScale).coerceIn(140f, 1000f),
            )
        } else {
            tween(
                durationMillis = scaledDuration(baseMs, config),
                easing = easingFor(config.animationCurve),
            )
        }
    }

    fun contentTransform(config: GrafenoVisualConfig): ContentTransform {
        if (isInstant(config)) {
            return fadeIn(snap()) togetherWith fadeOut(snap())
        }
        val fadeSpec = floatSpec(config, baseMs = 210)
        if (config.animationExtravagance == AnimationExtravaganceLevel.MINIMAL || config.reduceMotion) {
            return fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec)
        }
        val offsetSpec = intOffsetSpec(config, baseMs = 250)
        val isExtravagant = config.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT
        return when (config.pageTransitionType) {
            PageTransitionType.NONE -> fadeIn(snap()) togetherWith fadeOut(snap())
            PageTransitionType.FADE -> fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec)
            PageTransitionType.SCALE -> {
                (fadeIn(fadeSpec) + scaleIn(fadeSpec, initialScale = if (isExtravagant) 0.90f else 0.94f)) togetherWith
                    (fadeOut(fadeSpec) + scaleOut(fadeSpec, targetScale = 1.03f))
            }
            PageTransitionType.SLIDE -> when (config.transitionStyle) {
                TransitionStyle.CINEMA_SPRING -> {
                    (fadeIn(fadeSpec) + scaleIn(fadeSpec, initialScale = if (isExtravagant) 0.94f else 0.97f) +
                        slideInVertically(offsetSpec) { it / if (isExtravagant) 20 else 28 }) togetherWith
                        (fadeOut(fadeSpec) + scaleOut(fadeSpec, targetScale = 0.98f))
                }
                else -> {
                    (fadeIn(fadeSpec) + slideInHorizontally(offsetSpec) { it / 16 }) togetherWith
                        (fadeOut(fadeSpec) + slideOutHorizontally(offsetSpec) { -it / 20 })
                }
            }
        }
    }

    fun previewTransform(config: GrafenoVisualConfig, forward: Boolean = true): ContentTransform {
        if (isInstant(config)) {
            return fadeIn(snap()) togetherWith fadeOut(snap())
        }
        val baseMs = config.animationSpeedPreset.durationMs.coerceIn(100, 420)
        val effectiveMs = if (config.reduceMotion) (baseMs * 0.65f).roundToInt().coerceAtLeast(60) else baseMs
        val fadeSpec: FiniteAnimationSpec<Float> = tween(
            durationMillis = effectiveMs,
            easing = easingFor(config.animationCurve),
        )
        if (config.reduceMotion) {
            return fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec)
        }
        val floatMotionSpec: FiniteAnimationSpec<Float> = if (isSpringCurve(config)) {
            spring(
                dampingRatio = if (config.animationCurve == AnimationCurvePreset.SPRING_LIGHT) 0.62f else 0.78f,
                stiffness = (360f * config.animationSpeedScale).coerceIn(180f, 900f),
            )
        } else {
            tween(durationMillis = effectiveMs, easing = easingFor(config.animationCurve))
        }
        val offsetSpec: FiniteAnimationSpec<IntOffset> = if (isSpringCurve(config)) {
            spring(
                dampingRatio = if (config.animationCurve == AnimationCurvePreset.SPRING_LIGHT) 0.64f else 0.80f,
                stiffness = (360f * config.animationSpeedScale).coerceIn(180f, 900f),
            )
        } else {
            tween(durationMillis = effectiveMs, easing = easingFor(config.animationCurve))
        }
        val dir = if (forward) 1 else -1
        return when (config.pageTransitionType) {
            PageTransitionType.NONE -> fadeIn(snap()) togetherWith fadeOut(snap())
            PageTransitionType.FADE -> fadeIn(fadeSpec) togetherWith fadeOut(fadeSpec)
            PageTransitionType.SCALE -> {
                (fadeIn(fadeSpec) + scaleIn(floatMotionSpec, initialScale = 0.78f)) togetherWith
                    (fadeOut(fadeSpec) + scaleOut(floatMotionSpec, targetScale = 1.10f))
            }
            PageTransitionType.SLIDE -> {
                (fadeIn(fadeSpec) + slideInHorizontally(offsetSpec) { (it * 0.68f * dir).roundToInt() }) togetherWith
                    (fadeOut(fadeSpec) + slideOutHorizontally(offsetSpec) { -(it * 0.52f * dir).roundToInt() })
            }
        }
    }

    fun previewOverlayEnter(config: GrafenoVisualConfig): EnterTransition {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return fadeIn(snap())
        val baseMs = config.animationSpeedPreset.durationMs.coerceIn(100, 420)
        val effectiveMs = if (config.reduceMotion) (baseMs * 0.65f).roundToInt().coerceAtLeast(60) else baseMs
        val fadeSpec: FiniteAnimationSpec<Float> = tween(effectiveMs, easing = easingFor(config.animationCurve))
        if (config.reduceMotion) return fadeIn(fadeSpec)
        val floatSpec: FiniteAnimationSpec<Float> = if (isSpringCurve(config)) {
            spring(
                dampingRatio = if (config.animationCurve == AnimationCurvePreset.SPRING_LIGHT) 0.62f else 0.78f,
                stiffness = (360f * config.animationSpeedScale).coerceIn(180f, 900f),
            )
        } else {
            fadeSpec
        }
        val offsetSpec: FiniteAnimationSpec<IntOffset> = if (isSpringCurve(config)) {
            spring(
                dampingRatio = if (config.animationCurve == AnimationCurvePreset.SPRING_LIGHT) 0.64f else 0.80f,
                stiffness = (360f * config.animationSpeedScale).coerceIn(180f, 900f),
            )
        } else {
            tween(effectiveMs, easing = easingFor(config.animationCurve))
        }
        return when (config.windowOpenStyle) {
            WindowOpenStyle.FADE -> fadeIn(fadeSpec)
            WindowOpenStyle.SCALE -> fadeIn(fadeSpec) + scaleIn(floatSpec, initialScale = 0.76f)
            WindowOpenStyle.SLIDE -> fadeIn(fadeSpec) + slideInVertically(offsetSpec) { (it * 0.45f).roundToInt() }
        }
    }

    fun previewOverlayExit(config: GrafenoVisualConfig): ExitTransition {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return fadeOut(snap())
        val baseMs = config.animationSpeedPreset.durationMs.coerceIn(100, 420)
        val effectiveMs = if (config.reduceMotion) (baseMs * 0.65f).roundToInt().coerceAtLeast(60) else baseMs
        val fadeSpec: FiniteAnimationSpec<Float> = tween(effectiveMs, easing = easingFor(config.animationCurve))
        if (config.reduceMotion) return fadeOut(fadeSpec)
        val offsetSpec: FiniteAnimationSpec<IntOffset> = tween(effectiveMs, easing = easingFor(config.animationCurve))
        return when (config.windowOpenStyle) {
            WindowOpenStyle.FADE -> fadeOut(fadeSpec)
            WindowOpenStyle.SCALE -> fadeOut(fadeSpec) + scaleOut(fadeSpec, targetScale = 0.78f)
            WindowOpenStyle.SLIDE -> fadeOut(fadeSpec) + slideOutVertically(offsetSpec) { (it * 0.45f).roundToInt() }
        }
    }

    fun overlayEnter(config: GrafenoVisualConfig): EnterTransition {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return fadeIn(snap())
        val fadeSpec = floatSpec(config, baseMs = if (config.isCeramicMatteActive) 150 else 200)
        if (config.animationExtravagance == AnimationExtravaganceLevel.MINIMAL || config.reduceMotion) {
            return fadeIn(fadeSpec)
        }
        val offsetSpec = intOffsetSpec(config, baseMs = if (config.isCeramicMatteActive) 170 else 240)
        if (config.isLiquidGlassActive) {
            val elasticScale = floatSpec(config, baseMs = 260, dampingRatio = 0.68f, stiffness = 360f)
            return when (config.windowOpenStyle) {
                WindowOpenStyle.FADE -> fadeIn(fadeSpec)
                WindowOpenStyle.SCALE -> fadeIn(fadeSpec) + scaleIn(elasticScale, initialScale = 0.88f)
                WindowOpenStyle.SLIDE -> fadeIn(fadeSpec) + scaleIn(elasticScale, initialScale = 0.94f) +
                    slideInVertically(offsetSpec) { it / 10 }
            }
        }
        return when (config.windowOpenStyle) {
            WindowOpenStyle.FADE -> fadeIn(fadeSpec)
            WindowOpenStyle.SCALE -> fadeIn(fadeSpec) + scaleIn(fadeSpec, initialScale = 0.94f)
            WindowOpenStyle.SLIDE -> fadeIn(fadeSpec) + slideInVertically(offsetSpec) { it / 12 }
        }
    }

    fun overlayExit(config: GrafenoVisualConfig): ExitTransition {
        if (config.motionProfile == MotionProfile.INSTANT || config.animationSpeedScale <= 0.01f) return fadeOut(snap())
        val fadeSpec = floatSpec(config, baseMs = 170)
        if (config.animationExtravagance == AnimationExtravaganceLevel.MINIMAL || config.reduceMotion) {
            return fadeOut(fadeSpec)
        }
        val offsetSpec = intOffsetSpec(config, baseMs = 200)
        return when (config.windowOpenStyle) {
            WindowOpenStyle.FADE -> fadeOut(fadeSpec)
            WindowOpenStyle.SCALE -> fadeOut(fadeSpec) + scaleOut(fadeSpec, targetScale = 0.95f)
            WindowOpenStyle.SLIDE -> fadeOut(fadeSpec) + slideOutVertically(offsetSpec) { it / 12 }
        }
    }

    fun navEnter(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        config: GrafenoVisualConfig,
    ): EnterTransition {
        if (isInstant(config)) return fadeIn(snap())
        val fadeSpec = floatSpec(config, baseMs = 230)
        if (config.reduceMotion) return fadeIn(fadeSpec)
        val offsetSpec = intOffsetSpec(config, baseMs = 270)
        return when (config.pageTransitionType) {
            PageTransitionType.NONE -> fadeIn(snap())
            PageTransitionType.FADE -> fadeIn(fadeSpec)
            PageTransitionType.SCALE -> fadeIn(fadeSpec) + scaleIn(fadeSpec, initialScale = 0.94f)
            PageTransitionType.SLIDE -> fadeIn(fadeSpec) + with(scope) {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, offsetSpec)
            }
        }
    }

    fun navExit(
        @Suppress("UNUSED_PARAMETER") scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        config: GrafenoVisualConfig,
    ): ExitTransition {
        if (isInstant(config)) return fadeOut(snap())
        val fadeSpec = floatSpec(config, baseMs = 200)
        return when (config.pageTransitionType) {
            PageTransitionType.NONE -> fadeOut(snap())
            PageTransitionType.SCALE -> fadeOut(fadeSpec) + scaleOut(fadeSpec, targetScale = 0.97f)
            else -> fadeOut(fadeSpec)
        }
    }

    fun navPopEnter(
        @Suppress("UNUSED_PARAMETER") scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        config: GrafenoVisualConfig,
    ): EnterTransition {
        if (isInstant(config)) return fadeIn(snap())
        val fadeSpec = floatSpec(config, baseMs = 220)
        return when (config.pageTransitionType) {
            PageTransitionType.NONE -> fadeIn(snap())
            PageTransitionType.SCALE -> fadeIn(fadeSpec) + scaleIn(fadeSpec, initialScale = 0.97f)
            else -> fadeIn(fadeSpec)
        }
    }

    fun navPopExit(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        config: GrafenoVisualConfig,
    ): ExitTransition {
        if (isInstant(config)) return fadeOut(snap())
        val fadeSpec = floatSpec(config, baseMs = 220)
        if (config.reduceMotion) return fadeOut(fadeSpec)
        val offsetSpec = intOffsetSpec(config, baseMs = 260)
        return when (config.pageTransitionType) {
            PageTransitionType.NONE -> fadeOut(snap())
            PageTransitionType.FADE -> fadeOut(fadeSpec)
            PageTransitionType.SCALE -> fadeOut(fadeSpec) + scaleOut(fadeSpec, targetScale = 0.94f)
            PageTransitionType.SLIDE -> fadeOut(fadeSpec) + with(scope) {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, offsetSpec)
            }
        }
    }
}
