package com.example

import com.example.core.model.AccentSpecialEffectMode
import com.example.core.model.AiMetadataMode
import com.example.core.model.AnimationCurvePreset
import com.example.core.model.AnimationExtravaganceLevel
import com.example.core.model.AmbientEffectLevel
import com.example.core.model.AppBackdropMode
import com.example.core.model.AppThemePolarity
import com.example.core.model.BufferProfile
import com.example.core.model.DecoderPreference
import com.example.core.model.DeviceLiveTelemetry
import com.example.core.model.DynamicColorHarmonyMode
import com.example.core.model.EngineResourceWeightEvaluator
import com.example.core.model.FrameRateMatchMode
import com.example.core.model.HapticIntensityLevel
import com.example.core.model.MotionProfile
import com.example.core.model.PageTransitionType
import com.example.core.model.RefreshRatePolicy
import com.example.core.model.RenderQualityProfile
import com.example.core.model.ResourcePowerMode
import com.example.core.model.SeekPrecisionMode
import com.example.core.model.SettingRuleKey
import com.example.core.model.SettingsPolicyResolver
import com.example.core.model.TactileFeedbackMode
import com.example.core.model.ThermalStateLevel
import com.example.core.model.ThumbnailQualityMode
import com.example.core.model.TransitionStyle
import com.example.core.model.UserPlayerSettings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.core.model.GlobalAccentPreset
import com.example.core.model.VisualThemePreset
import com.example.ui.theme.AbyssalObsidian
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.PureBlackAmoled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPolicyResolverTest {

    @Test
    fun `amoled pure locks glass blur and ambient glow without mutating raw intent`() {
        val raw = UserPlayerSettings(
            backdropMode = AppBackdropMode.AMOLED_PURE,
            glassBlurIntensity = 1.25f,
            ambientGlowIntensity = 1.3f,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertFalse(resolved.isEnabled(SettingRuleKey.GLASS_BLUR))
        assertFalse(resolved.isEnabled(SettingRuleKey.AMBIENT_GLOW))
        assertEquals(0.3f, resolved.effective.glassBlurIntensity, 0.001f)
        assertEquals(0f, resolved.effective.ambientGlowIntensity, 0.001f)
        assertEquals(1.25f, resolved.raw.glassBlurIntensity, 0.001f)
        assertEquals(1.3f, resolved.raw.ambientGlowIntensity, 0.001f)
    }

    @Test
    fun `instant motion profile disables transition style curve and speed`() {
        val raw = UserPlayerSettings(
            motionProfile = MotionProfile.INSTANT,
            transitionStyle = TransitionStyle.IRIS_SCALE,
            animationCurve = AnimationCurvePreset.SPRING_ORGANIC,
            animationSpeedScale = 1.4f,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertFalse(resolved.isEnabled(SettingRuleKey.TRANSITION_STYLE))
        assertFalse(resolved.isEnabled(SettingRuleKey.ANIMATION_CURVE))
        assertFalse(resolved.isEnabled(SettingRuleKey.ANIMATION_SPEED))
        assertEquals(0f, resolved.effective.animationSpeedScale, 0.001f)
        assertTrue(resolved.activeRuleSummaries.isNotEmpty())
    }

    @Test
    fun `reduced motion caps excessive animation speed smoothly`() {
        val raw = UserPlayerSettings(
            motionProfile = MotionProfile.REDUCED,
            animationSpeedScale = 1.5f,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertTrue(resolved.isEnabled(SettingRuleKey.ANIMATION_SPEED))
        assertTrue(resolved.isOverridden(SettingRuleKey.ANIMATION_SPEED))
        assertEquals(0.75f, resolved.effective.animationSpeedScale, 0.001f)
    }

    @Test
    fun `battery saver forces 60hz caps blur and glow disables frame rate match and pauses thumbs`() {
        val raw = UserPlayerSettings(
            backdropMode = AppBackdropMode.DYNAMIC_OBSIDIAN,
            resourcePowerMode = ResourcePowerMode.BATTERY_SAVER,
            refreshRatePolicy = RefreshRatePolicy.MAX_120HZ,
            frameRateMatchMode = FrameRateMatchMode.SEAMLESS_ONLY,
            pauseThumbnailsDuringPlayback = false,
            bufferProfile = BufferProfile.CINEMA_4K,
            glassBlurIntensity = 1.3f,
            ambientGlowIntensity = 1.2f,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertFalse(resolved.isEnabled(SettingRuleKey.REFRESH_RATE))
        assertFalse(resolved.isEnabled(SettingRuleKey.FRAME_RATE_MATCH))
        assertFalse(resolved.isEnabled(SettingRuleKey.PAUSE_THUMBS_PLAYBACK))
        assertEquals(RefreshRatePolicy.BATTERY_60HZ, resolved.effective.refreshRatePolicy)
        assertEquals(FrameRateMatchMode.OFF, resolved.effective.frameRateMatchMode)
        assertTrue(resolved.effective.pauseThumbnailsDuringPlayback)
        assertEquals(BufferProfile.BALANCED, resolved.effective.bufferProfile)
        assertEquals(0.55f, resolved.effective.glassBlurIntensity, 0.001f)
        assertEquals(0.50f, resolved.effective.ambientGlowIntensity, 0.001f)
        assertEquals(1, resolved.effective.resourcePowerMode.maxThumbnailPermits)
    }

    @Test
    fun `60hz refresh policy disables seamless frame rate matching`() {
        val resolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                resourcePowerMode = ResourcePowerMode.BALANCED,
                refreshRatePolicy = RefreshRatePolicy.BATTERY_60HZ,
                frameRateMatchMode = FrameRateMatchMode.SEAMLESS_ONLY,
            ),
        )
        assertFalse(resolved.isEnabled(SettingRuleKey.FRAME_RATE_MATCH))
        assertEquals(FrameRateMatchMode.OFF, resolved.effective.frameRateMatchMode)
    }

    @Test
    fun `hardware only honors explicit disable of software fallback while ffmpeg locks it on`() {
        val strictHw = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                decoderPreference = DecoderPreference.HARDWARE_ONLY,
                enableSoftwareDecoderFallback = false,
            ),
        )
        assertTrue(strictHw.isEnabled(SettingRuleKey.SOFTWARE_DECODER_FALLBACK))
        assertFalse(strictHw.effective.enableSoftwareDecoderFallback)

        val ffmpegLocked = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                decoderPreference = DecoderPreference.FFMPEG_PREFER,
                enableSoftwareDecoderFallback = false,
            ),
        )
        assertFalse(ffmpegLocked.isEnabled(SettingRuleKey.SOFTWARE_DECODER_FALLBACK))
        assertTrue(ffmpegLocked.effective.enableSoftwareDecoderFallback)
    }

    @Test
    fun `ffmpeg decoder disables video tunneling and dsp audio offload`() {
        val raw = UserPlayerSettings(
            decoderPreference = DecoderPreference.FFMPEG_PREFER,
            enableVideoTunneling = true,
            enableAudioOffload = true,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertFalse(resolved.isEnabled(SettingRuleKey.VIDEO_TUNNELING))
        assertFalse(resolved.isEnabled(SettingRuleKey.AUDIO_OFFLOAD))
        assertFalse(resolved.effective.enableVideoTunneling)
        assertFalse(resolved.effective.enableAudioOffload)
        assertTrue(resolved.raw.enableVideoTunneling)
    }

    @Test
    fun `player seek gesture locks sensitivity when drag is off and warns when double tap is also off`() {
        val raw = UserPlayerSettings(
            enableSeekDragGesture = false,
            enableDoubleTapSeek = false,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertFalse(resolved.isEnabled(SettingRuleKey.SEEK_GESTURE_SENSITIVITY))
        assertNotNull(resolved.reason(SettingRuleKey.SEEK_NAVIGATION_WARNING))
    }

    @Test
    fun `offline ai mode suspends online catalogs gemini model visual fallback and auto identify`() {
        val raw = UserPlayerSettings(
            aiMetadataMode = AiMetadataMode.OFFLINE_ONLY,
            geminiApiKey = "AIzaTest123",
            enableAniListSource = true,
            enableJikanSource = true,
            enableTvMazeSource = true,
            enableOpenMovieSource = true,
            enableWikipediaEsSource = true,
            enableVisualFrameFallback = true,
            autoIdentifyOnScan = true,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertFalse(resolved.isEnabled(SettingRuleKey.ONLINE_CATALOGS))
        assertFalse(resolved.isEnabled(SettingRuleKey.METADATA_NETWORK_PROFILE))
        assertFalse(resolved.isEnabled(SettingRuleKey.METADATA_MAX_AI_BATCH))
        assertFalse(resolved.isEnabled(SettingRuleKey.GEMINI_MODEL))
        assertFalse(resolved.isEnabled(SettingRuleKey.VISUAL_FRAME_FALLBACK))
        assertFalse(resolved.isEnabled(SettingRuleKey.AUTO_IDENTIFY_ON_SCAN))
        assertFalse(resolved.effective.enableAniListSource)
        assertFalse(resolved.effective.enableJikanSource)
        assertFalse(resolved.effective.enableTvMazeSource)
        assertFalse(resolved.effective.enableOpenMovieSource)
        assertFalse(resolved.effective.enableWikipediaEsSource)
        assertFalse(resolved.effective.enableVisualFrameFallback)
        assertFalse(resolved.effective.autoIdentifyOnScan)
    }

    @Test
    fun `strict metadata confidence with auto identify emits informative threshold notice`() {
        val resolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                aiMetadataMode = AiMetadataMode.AUTO_SMART,
                geminiApiKey = "",
                metadataMinConfidence = 0.85f,
                autoIdentifyOnScan = true,
            ),
        )
        assertNotNull(resolved.reason(SettingRuleKey.METADATA_CONFIDENCE_THRESHOLD))
        assertFalse(resolved.isEnabled(SettingRuleKey.METADATA_MAX_AI_BATCH))
    }

    @Test
    fun `thumbnail quality presets have coherent resolution and compression bounds`() {
        assertTrue(ThumbnailQualityMode.ECO_480P.maxWidthPx < ThumbnailQualityMode.STANDARD_720P.maxWidthPx)
        assertTrue(ThumbnailQualityMode.STANDARD_720P.maxWidthPx < ThumbnailQualityMode.HIGH_960P.maxWidthPx)
        assertTrue(ThumbnailQualityMode.HIGH_960P.maxWidthPx < ThumbnailQualityMode.ULTRA_1440P.maxWidthPx)
        assertTrue(ThumbnailQualityMode.ULTRA_1440P.maxWidthPx < ThumbnailQualityMode.NATIVE_2160P.maxWidthPx)
        assertTrue(ThumbnailQualityMode.ECO_480P.jpegQuality in 50..95)
        assertTrue(ThumbnailQualityMode.NATIVE_2160P.jpegQuality in 50..98)
    }

    @Test
    fun `resource weight evaluator differentiates light battery config vs demanding 4k config`() {
        val lightResolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                backdropMode = AppBackdropMode.AMOLED_PURE,
                renderQualityProfile = RenderQualityProfile.LOW,
                resourcePowerMode = ResourcePowerMode.BATTERY_SAVER,
                decoderPreference = DecoderPreference.HARDWARE_ONLY,
                enableSoftwareDecoderFallback = false,
                bufferProfile = BufferProfile.LOW_RAM,
                seekPrecisionMode = SeekPrecisionMode.FAST_KEYFRAME,
                enableVideoTunneling = true,
                enableAudioOffload = true,
                thumbnailQualityMode = ThumbnailQualityMode.ECO_480P,
            ),
        )
        val heavyResolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                backdropMode = AppBackdropMode.DYNAMIC_OBSIDIAN,
                renderQualityProfile = RenderQualityProfile.HIGH,
                enableMaxRenderMode = true,
                resourcePowerMode = ResourcePowerMode.HIGH_PERFORMANCE,
                decoderPreference = DecoderPreference.FFMPEG_PREFER,
                bufferProfile = BufferProfile.CINEMA_4K,
                seekPrecisionMode = SeekPrecisionMode.EXACT_FRAME,
                thumbnailQualityMode = ThumbnailQualityMode.NATIVE_2160P,
                pauseThumbnailsDuringPlayback = false,
                glassBlurIntensity = 1.35f,
                ambientGlowIntensity = 1.35f,
            ),
        )

        val lightWeight = EngineResourceWeightEvaluator.evaluate(lightResolved.effective)
        val heavyWeight = EngineResourceWeightEvaluator.evaluate(heavyResolved.effective)

        assertTrue(heavyWeight.cpuFraction > lightWeight.cpuFraction)
        assertTrue(heavyWeight.gpuFraction > lightWeight.gpuFraction)
        assertTrue(heavyWeight.ramFraction > lightWeight.ramFraction)
        assertTrue(heavyWeight.batteryFraction > lightWeight.batteryFraction)
        assertEquals(4, heavyWeight.activePermitCount)
        assertEquals(1, lightWeight.activePermitCount)
    }

    @Test
    fun `active visual preset remains preserved across opacity changes in all backdrop modes`() {
        AppBackdropMode.entries.forEach { mode ->
            listOf(0.35f, 0.55f, 0.84f, 1.0f).forEach { opacity ->
                val raw = UserPlayerSettings(
                    backdropMode = mode,
                    activeVisualPreset = VisualThemePreset.ARCTIC_CRYSTAL,
                    glassCardOpacity = opacity,
                )
                val resolved = SettingsPolicyResolver.resolve(raw)
                assertEquals(
                    VisualThemePreset.ARCTIC_CRYSTAL,
                    resolved.effective.activeVisualPreset,
                )
                assertEquals(opacity, resolved.effective.glassCardOpacity, 0.001f)
            }
        }
    }

    @Test
    fun `all 10 visual theme presets and top 5 favorites are distinct and obey amoled and dual palette rules`() {
        assertEquals(10, VisualThemePreset.entries.size)
        assertEquals(10, AppBackdropMode.entries.size)
        assertTrue(VisualThemePreset.entries.contains(VisualThemePreset.LIQUID_GLASS))
        assertTrue(VisualThemePreset.LIQUID_GLASS.adaptivePolarity)
        assertTrue(
            VisualThemePreset.entries.none {
                it.name in setOf("FRACTURED_GRAPHITE", "NEBULA_ROSE", "EMERALD_FOREST")
            },
        )

        val favorites = VisualThemePreset.topFavorites
        assertEquals(5, favorites.size)
        assertEquals(VisualThemePreset.ARCTIC_CRYSTAL, favorites.first())
        assertTrue(favorites.first().isPrimaryRecommendation)

        val signatures = VisualThemePreset.entries.map {
            "${it.backdropMode}_${it.themePolarity}_${it.primaryAccent}_${it.cardOpacity}_${it.blurDp}_${it.cornerRadiusDp}_${it.fontPreset}_${it.pageTransitionType}"
        }.toSet()
        assertEquals(VisualThemePreset.entries.size, signatures.size)

        val neon = VisualThemePreset.VIOLET_NEON
        val resolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                backdropMode = AppBackdropMode.AMOLED_PURE,
                haloOnlyOnSelected = false,
                activeVisualPreset = neon,
                glassBlurIntensity = 1.0f,
                ambientGlowIntensity = neon.ambientGlow,
            ),
        )
        assertEquals(neon, resolved.effective.activeVisualPreset)
        assertEquals(0f, resolved.effective.ambientGlowIntensity, 0.001f)
        assertEquals(0.3f, resolved.effective.glassBlurIntensity, 0.001f)

        val selectiveOled = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                backdropMode = AppBackdropMode.AMOLED_PURE,
                haloOnlyOnSelected = true,
                ambientGlowIntensity = 0.55f,
            ),
        )
        assertTrue(selectiveOled.isEnabled(SettingRuleKey.AMBIENT_GLOW))
        assertEquals(0.55f, selectiveOled.effective.ambientGlowIntensity, 0.001f)
    }

    @Test
    fun `reduceMotion disables ambient effects and dual palette toggles harmonic secondary`() {
        val reduced = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                reduceMotion = true,
                ambientEffectLevel = AmbientEffectLevel.INTENSE,
                ambientGlowIntensity = 0.9f,
                haloOnlyOnSelected = false,
                animationSpeedScale = 1.2f,
            ),
        )
        assertEquals(AmbientEffectLevel.OFF, reduced.effective.ambientEffectLevel)
        assertEquals(0f, reduced.effective.ambientGlowIntensity, 0.001f)
        assertTrue(reduced.effective.animationSpeedScale <= 0.70f)

        val dual = DynamicColorEngine.resolveDualAccentPair(
            preset = GlobalAccentPreset.GLACIAL_CYAN,
            isLight = false,
            enableDualPalette = true,
            secondaryPreset = GlobalAccentPreset.ELECTRIC_VIOLET,
        )
        val mono = DynamicColorEngine.resolveDualAccentPair(
            preset = GlobalAccentPreset.GLACIAL_CYAN,
            isLight = false,
            enableDualPalette = false,
            secondaryPreset = GlobalAccentPreset.ELECTRIC_VIOLET,
        )
        assertNotEquals(dual.secondaryGlow, mono.secondaryGlow)
    }

    @Test
    fun `dynamic color engine normalizes dark muddy and washed-out seeds and generates dual palettes`() {
        val darkMud = Color(0xFF0E293B)
        val normalizedDark = DynamicColorEngine.normalizeDynamicAccent(darkMud, isLight = false)
        assertTrue("Expected boosted luminance in dark mode, was ${normalizedDark.luminance()}", normalizedDark.luminance() > 0.16f)

        val washedPastel = Color(0xFFF5F8FA)
        val normalizedLight = DynamicColorEngine.normalizeDynamicAccent(washedPastel, isLight = true)
        assertTrue("Expected strong contrast in light mode, was ${normalizedLight.luminance()}", normalizedLight.luminance() < 0.35f)

        GlobalAccentPreset.entries
            .filter { it != GlobalAccentPreset.CUSTOM_HEX }
            .forEach { preset ->
                val darkPair = DynamicColorEngine.resolveDualAccentPair(preset, darkMud, isLight = false)
                val lightPair = DynamicColorEngine.resolveDualAccentPair(preset, darkMud, isLight = true)
                assertNotEquals(darkPair.primary, darkPair.secondaryGlow)
                assertNotEquals(lightPair.primary, lightPair.secondaryGlow)
                assertTrue(
                    "Expected dark primary in light mode for $preset, got ${lightPair.primary.luminance()}",
                    lightPair.primary.luminance() < 0.45f,
                )
            }
    }

    @Test
    fun `dynamic obsidian canvas tints smoothly while amoled stays pure black`() {
        val rubySeed = Color(0xFFE50914)
        val obsidianCanvas = DynamicColorEngine.resolveCanvasColor(AppBackdropMode.DYNAMIC_OBSIDIAN, rubySeed, isLight = false)
        val amoledCanvas = DynamicColorEngine.resolveCanvasColor(AppBackdropMode.AMOLED_PURE, rubySeed, isLight = false)
        val slateCanvas = DynamicColorEngine.resolveCanvasColor(AppBackdropMode.DEEP_SLATE, rubySeed, isLight = false)

        assertEquals(PureBlackAmoled, amoledCanvas)
        assertEquals(DeepSlate, slateCanvas)
        assertNotEquals(AbyssalObsidian, obsidianCanvas)
        assertTrue(obsidianCanvas.red > AbyssalObsidian.red)

        val lightGrad = DynamicColorEngine.resolveCanvasGradient(AppBackdropMode.MIDNIGHT_FOREST, rubySeed, isLight = true)
        assertTrue(lightGrad.first.luminance() > 0.7f)
    }

    @Test
    fun `disabling double tap or hold speed locks dependent gesture controls without mutating raw intent`() {
        val raw = UserPlayerSettings(
            enableDoubleTapSeek = false,
            enableCenterDoubleTapPlayPause = true,
            enableHoldSpeedGesture = false,
            holdSpeedMultiplier = 1.5f,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertFalse(resolved.isEnabled(SettingRuleKey.CENTER_DOUBLE_TAP_PLAY_PAUSE))
        assertFalse(resolved.effective.enableCenterDoubleTapPlayPause)
        assertTrue(resolved.raw.enableCenterDoubleTapPlayPause)
        assertFalse(resolved.isEnabled(SettingRuleKey.HOLD_SPEED_MULTIPLIER))
        assertEquals(1.5f, resolved.raw.holdSpeedMultiplier, 0.001f)
    }

    @Test
    fun `pinch zoom with video tunneling and hold speed with audio offload emit informative notices`() {
        val raw = UserPlayerSettings(
            decoderPreference = DecoderPreference.AUTO_HARDWARE_FIRST,
            enablePinchToZoom = true,
            enableVideoTunneling = true,
            enableHoldSpeedGesture = true,
            enableAudioOffload = true,
        )
        val resolved = SettingsPolicyResolver.resolve(raw)

        assertNotNull(resolved.reason(SettingRuleKey.PINCH_ZOOM_TUNNELING_NOTE))
        assertNotNull(resolved.reason(SettingRuleKey.HOLD_SPEED_OFFLOAD_NOTE))
    }

    @Test
    fun `auto thermal switch is strictly gated on automatic profile and unlocked there`() {
        listOf(
            RenderQualityProfile.HIGH,
            RenderQualityProfile.MEDIUM,
            RenderQualityProfile.LOW,
        ).forEach { manualProfile ->
            val resolved = SettingsPolicyResolver.resolve(
                UserPlayerSettings(
                    renderQualityProfile = manualProfile,
                    enableAutoThermal = true,
                    enableMaxRenderMode = false,
                ),
            )
            assertFalse("Auto thermal must be locked for $manualProfile", resolved.isEnabled(SettingRuleKey.AUTO_THERMAL))
            assertFalse(resolved.effective.enableAutoThermal)
            assertTrue(resolved.raw.enableAutoThermal)
        }

        val autoResolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                renderQualityProfile = RenderQualityProfile.AUTO,
                enableAutoThermal = true,
                enableMaxRenderMode = false,
            ),
        )
        assertTrue(autoResolved.isEnabled(SettingRuleKey.AUTO_THERMAL))
        assertTrue(autoResolved.effective.enableAutoThermal)
    }

    @Test
    fun `auto thermal scales effective tier across cool moderate and severe states without mutating raw intent`() {
        val raw = UserPlayerSettings(
            renderQualityProfile = RenderQualityProfile.AUTO,
            enableAutoThermal = true,
            enableMaxRenderMode = false,
        )

        val cool = DeviceLiveTelemetry(
            displaySupportedMaxHz = 120,
            systemRamTotalMb = 12288L,
            systemRamFraction = 0.40f,
            batteryPercent = 85,
            batteryTempCelsius = 33.0f,
            thermalLevel = ThermalStateLevel.NOMINAL,
        )
        val warm = cool.copy(
            batteryTempCelsius = 40.5f,
            thermalLevel = ThermalStateLevel.MODERATE,
        )
        val hot = cool.copy(
            batteryTempCelsius = 44.5f,
            thermalLevel = ThermalStateLevel.SEVERE,
        )

        val coolResolved = SettingsPolicyResolver.resolve(raw, telemetry = cool)
        val warmResolved = SettingsPolicyResolver.resolve(raw, telemetry = warm)
        val hotResolved = SettingsPolicyResolver.resolve(raw, telemetry = hot)

        assertEquals(RenderQualityProfile.HIGH, coolResolved.effectiveRenderTier)
        assertEquals(RenderQualityProfile.MEDIUM, warmResolved.effectiveRenderTier)
        assertEquals(RenderQualityProfile.LOW, hotResolved.effectiveRenderTier)
        assertNotNull(warmResolved.thermalStepDownReason)
        assertNotNull(hotResolved.thermalStepDownReason)
        assertEquals(RenderQualityProfile.AUTO, hotResolved.raw.renderQualityProfile)
        assertEquals(ThumbnailQualityMode.ECO_480P, hotResolved.effective.thumbnailQualityMode)
    }

    @Test
    fun `max render mode forces 2k icons shaders and extravagant motion while respecting system reduce animations`() {
        val raw = UserPlayerSettings(
            renderQualityProfile = RenderQualityProfile.LOW,
            enableMaxRenderMode = true,
            enableAutoThermal = true,
            enableIconQualityEnhancement = false,
            enableGpuShaders = false,
            animationExtravagance = AnimationExtravaganceLevel.MINIMAL,
            motionProfile = MotionProfile.REDUCED,
            thumbnailQualityMode = ThumbnailQualityMode.ECO_480P,
        )

        val flagshipResolved = SettingsPolicyResolver.resolve(raw, systemReduceAnimations = false)
        assertTrue(flagshipResolved.effective.enableMaxRenderMode)
        assertFalse(flagshipResolved.isEnabled(SettingRuleKey.AUTO_THERMAL))
        assertFalse(flagshipResolved.effective.enableAutoThermal)
        assertTrue(flagshipResolved.effective.enableIconQualityEnhancement)
        assertTrue(flagshipResolved.effective.enableGpuShaders)
        assertEquals(ThumbnailQualityMode.NATIVE_2160P, flagshipResolved.effective.thumbnailQualityMode)
        assertEquals(AnimationExtravaganceLevel.EXTRAVAGANT, flagshipResolved.effective.animationExtravagance)
        assertEquals(MotionProfile.FLUID_120HZ, flagshipResolved.effective.motionProfile)

        // System accessibility Reduce Animations still wins over motion & extravagance
        val a11yResolved = SettingsPolicyResolver.resolve(raw, systemReduceAnimations = true)
        assertEquals(MotionProfile.INSTANT, a11yResolved.effective.motionProfile)
        assertEquals(AnimationExtravaganceLevel.MINIMAL, a11yResolved.effective.animationExtravagance)
        assertEquals(0f, a11yResolved.effective.animationSpeedScale, 0.001f)
        // High-res icons & >2K textures remain intact even when motion is reduced for accessibility
        assertEquals(ThumbnailQualityMode.NATIVE_2160P, a11yResolved.effective.thumbnailQualityMode)
        assertTrue(a11yResolved.effective.enableIconQualityEnhancement)
    }

    @Test
    fun `liquid glass intensity obeys amoled and battery saver caps without mutating raw intent`() {
        val amoledResolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                activeVisualPreset = VisualThemePreset.LIQUID_GLASS,
                backdropMode = AppBackdropMode.AMOLED_PURE,
                haloOnlyOnSelected = false,
                liquidGlassIntensity = 0.92f,
            ),
        )
        assertEquals(0.55f, amoledResolved.effective.liquidGlassIntensity, 0.001f)
        assertEquals(0.92f, amoledResolved.raw.liquidGlassIntensity, 0.001f)
        assertTrue(amoledResolved.isOverridden(SettingRuleKey.LIQUID_GLASS_INTENSITY))

        val batteryResolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                activeVisualPreset = VisualThemePreset.LIQUID_GLASS,
                backdropMode = AppBackdropMode.DYNAMIC_OBSIDIAN,
                resourcePowerMode = ResourcePowerMode.BATTERY_SAVER,
                enableMaxRenderMode = false,
                liquidGlassIntensity = 0.92f,
            ),
        )
        assertEquals(0.60f, batteryResolved.effective.liquidGlassIntensity, 0.001f)
        assertEquals(0.92f, batteryResolved.raw.liquidGlassIntensity, 0.001f)
    }

    @Test
    fun `ceramic matte minimal locks glass blur specular and ambient glow while honoring matte intensity`() {
        val resolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                activeVisualPreset = VisualThemePreset.MATTE_MINIMAL,
                glassBlurDp = 16,
                glassBlurIntensity = 1.0f,
                showGlassSpecularHighlight = true,
                glassSpecularIntensity = 0.85f,
                ambientGlowIntensity = 0.90f,
                matteIntensity = 0.82f,
            ),
        )
        assertFalse(resolved.isEnabled(SettingRuleKey.GLASS_BLUR))
        assertFalse(resolved.isEnabled(SettingRuleKey.AMBIENT_GLOW))
        assertEquals(0, resolved.effective.glassBlurDp)
        assertEquals(0f, resolved.effective.glassBlurIntensity, 0.001f)
        assertFalse(resolved.effective.showGlassSpecularHighlight)
        assertEquals(0f, resolved.effective.glassSpecularIntensity, 0.001f)
        assertEquals(0f, resolved.effective.ambientGlowIntensity, 0.001f)
        assertEquals(0.82f, resolved.effective.matteIntensity, 0.001f)
        assertEquals(16, resolved.raw.glassBlurDp)
    }

    @Test
    fun `custom hex parsing contrast check and harmonic secondary modes work deterministically`() {
        val parsed = DynamicColorEngine.parseHexColorOrNull("#FF5733")
        assertNotNull(parsed)
        assertEquals("#FF5733", DynamicColorEngine.colorToHex(parsed!!))
        assertEquals(null, DynamicColorEngine.parseHexColorOrNull("#XYZ123"))

        val darkBg = AbyssalObsidian
        val veryDarkColor = Color(0xFF0A0F18)
        assertTrue(DynamicColorEngine.contrastRatio(veryDarkColor, darkBg) < 3.0f)
        val improved = DynamicColorEngine.suggestReadableContrast(veryDarkColor, isLight = false)
        assertTrue(DynamicColorEngine.contrastRatio(improved, darkBg) >= 4.5f)

        val customPair = DynamicColorEngine.resolveDualAccentPair(
            preset = GlobalAccentPreset.CUSTOM_HEX,
            isLight = false,
            enableDualPalette = true,
            secondaryPreset = GlobalAccentPreset.CUSTOM_HEX,
            customPrimaryHex = "#FF5733",
            customSecondaryHex = "#22D3EE",
        )
        assertEquals("#FF5733", DynamicColorEngine.colorToHex(customPair.primary))
        assertEquals("#22D3EE", DynamicColorEngine.colorToHex(customPair.secondaryGlow))

        val analogous = DynamicColorEngine.computeHarmonicSecondary(
            primary = Color(0xFF35C5F4),
            isLight = false,
            harmonyMode = DynamicColorHarmonyMode.ANALOGOUS,
        )
        val splitComp = DynamicColorEngine.computeHarmonicSecondary(
            primary = Color(0xFF35C5F4),
            isLight = false,
            harmonyMode = DynamicColorHarmonyMode.SPLIT_COMPLEMENTARY,
        )
        val cinemaTemp = DynamicColorEngine.computeHarmonicSecondary(
            primary = Color(0xFF35C5F4),
            isLight = false,
            harmonyMode = DynamicColorHarmonyMode.CINEMA_TEMPERATURE,
        )
        assertNotEquals(analogous, splitComp)
        assertNotEquals(splitComp, cinemaTemp)
    }

    @Test
    fun `accent special effects dual alive flow and haptic intensity obey reduce motion and tactile policies`() {
        val reducedResolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                reduceMotion = true,
                enableDualAliveFlow = true,
                accentSpecialEffectMode = AccentSpecialEffectMode.FULL_SUITE_2K,
                tactileFeedbackMode = TactileFeedbackMode.VISUAL,
                hapticIntensityLevel = HapticIntensityLevel.CRISP,
            ),
        )
        assertFalse(reducedResolved.isEnabled(SettingRuleKey.DUAL_ALIVE_FLOW))
        assertFalse(reducedResolved.isEnabled(SettingRuleKey.ACCENT_SPECIAL_EFFECTS))
        assertFalse(reducedResolved.isEnabled(SettingRuleKey.HAPTIC_INTENSITY))
        assertFalse(reducedResolved.effective.enableDualAliveFlow)
        assertEquals(AccentSpecialEffectMode.NONE, reducedResolved.effective.accentSpecialEffectMode)

        val syncedResolved = SettingsPolicyResolver.resolve(
            UserPlayerSettings(
                tactileFeedbackMode = TactileFeedbackMode.SYNCED,
                hapticIntensityLevel = HapticIntensityLevel.CRISP,
                accentSpecialEffectMode = AccentSpecialEffectMode.FULL_SUITE_2K,
            ),
        )
        assertTrue(syncedResolved.isEnabled(SettingRuleKey.HAPTIC_INTENSITY))
        assertTrue(syncedResolved.isEnabled(SettingRuleKey.ACCENT_SPECIAL_EFFECTS))
        assertEquals(HapticIntensityLevel.CRISP, syncedResolved.effective.hapticIntensityLevel)
    }
}
