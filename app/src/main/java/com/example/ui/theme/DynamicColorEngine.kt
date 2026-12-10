package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.core.model.AppBackdropMode
import com.example.core.model.ContinueWatchingEntry
import com.example.core.model.DynamicColorHarmonyMode
import com.example.core.model.GlobalAccentPreset
import com.example.core.model.VideoItem
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Immutable
data class DualAccentPair(
    val primary: Color,
    val secondaryGlow: Color,
    val onPrimary: Color,
    val onSecondary: Color = Color.White,
)

/**
 * Pure deterministic chromatic engine powering Global Accent dual palettes,
 * custom HEX parsing/contrast validation, 10 backdrop GPU gradients,
 * intelligent Dynamic Poster harmonization, and light/dark adaptation.
 */
object DynamicColorEngine {

    private val PLACEHOLDER_DEFAULT_ARGBA = setOf(
        0L,
        0xFF0E293BL,
        0xFF0F2C3EL,
        0xFF102B3FL,
    )

    fun parseHexColorOrNull(hex: String): Color? {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6 && cleaned.length != 8) return null
        val parsed = cleaned.toLongOrNull(16) ?: return null
        val argb = if (cleaned.length == 6) (0xFF000000L or parsed) else parsed
        return Color(argb.toInt())
    }

    fun parseHexColor(hex: String, fallback: Color = GlacialCyan): Color {
        return parseHexColorOrNull(hex) ?: fallback
    }

    fun colorToHex(color: Color): String {
        val rgb = color.toArgb() and 0xFFFFFF
        return String.format(java.util.Locale.US, "#%06X", rgb)
    }

    fun rgbToHsv(color: Color): Triple<Float, Float, Float> {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val h = when {
            delta <= 0.0001f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { ((it % 360f) + 360f) % 360f }
        val s = if (maxC <= 0.0001f) 0f else delta / maxC
        return Triple(h, s.coerceIn(0f, 1f), maxC.coerceIn(0f, 1f))
    }

    fun hsvToColor(h: Float, s: Float, v: Float): Color {
        return Color.hsv(
            hue = ((h % 360f) + 360f) % 360f,
            saturation = s.coerceIn(0f, 1f),
            value = v.coerceIn(0f, 1f),
        )
    }

    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance()
        val l2 = background.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    fun suggestReadableContrast(color: Color, isLight: Boolean): Color {
        val (h, s, l) = rgbToHsl(color.red, color.green, color.blue)
        val targetSat = s.coerceIn(0.35f, 0.94f)
        val targetLight = if (isLight) {
            l.coerceIn(0.24f, 0.44f)
        } else {
            l.coerceIn(0.54f, 0.74f)
        }
        return hslToColor(h, targetSat, targetLight)
    }

    fun resolveActiveTitleSeedColor(
        videos: List<VideoItem>,
        continueWatching: List<ContinueWatchingEntry> = emptyList(),
        focusedAccentArgb: Long? = null,
    ): Color {
        if (focusedAccentArgb != null && focusedAccentArgb !in PLACEHOLDER_DEFAULT_ARGBA) {
            return Color(focusedAccentArgb)
        }
        val activePlayed = videos
            .filter { it.lastPlayedAt > 0L }
            .maxByOrNull { it.lastPlayedAt }
        val continueCandidate = continueWatching.firstOrNull()?.activeVideo
        val extractedCandidate = videos.firstOrNull {
            !it.thumbnailPath.isNullOrBlank() && it.accentColorArgb !in PLACEHOLDER_DEFAULT_ARGBA
        }
        val chosen = activePlayed ?: continueCandidate ?: extractedCandidate ?: videos.firstOrNull()
            ?: return GlacialCyan

        return if (chosen.thumbnailPath.isNullOrBlank() && chosen.accentColorArgb in PLACEHOLDER_DEFAULT_ARGBA) {
            GlacialCyan
        } else {
            Color(chosen.accentColorArgb)
        }
    }

    fun resolveDualAccentPair(
        preset: GlobalAccentPreset,
        dynamicPosterAccent: Color = GlacialCyan,
        isLight: Boolean = false,
        enableDualPalette: Boolean = true,
        secondaryPreset: GlobalAccentPreset? = null,
        customPrimaryHex: String = "#35C5F4",
        customSecondaryHex: String = "#A855F7",
        dynamicHarmonyMode: DynamicColorHarmonyMode = DynamicColorHarmonyMode.SPLIT_COMPLEMENTARY,
        dynamicSecondaryOverride: Color? = null,
    ): DualAccentPair {
        val (primary, defaultSecondary) = if (isLight) {
            when (preset) {
                GlobalAccentPreset.GLACIAL_CYAN -> GlacialCyanLight to GlacialIndigoLightGlow
                GlobalAccentPreset.NETFLIX_CRIMSON -> CrimsonLight to CrimsonAmberLightGlow
                GlobalAccentPreset.ELECTRIC_VIOLET -> ElectricVioletLight to VioletMagentaLightGlow
                GlobalAccentPreset.EMERALD_PULSE -> EmeraldLight to EmeraldAquaLightGlow
                GlobalAccentPreset.AMBER_GOLD -> AmberLightMode to AmberTerracottaLightGlow
                GlobalAccentPreset.SAKURA_NEON -> SakuraPinkLight to SakuraLavenderLightGlow
                GlobalAccentPreset.COBALT_BLUE -> CobaltBlueLight to CobaltPolarLightGlow
                GlobalAccentPreset.ABYSSAL_TEAL -> AbyssalTealLight to TealSkyLightGlow
                GlobalAccentPreset.TITANIUM_SILVER -> TitaniumSilverLight to TitaniumSlateLightGlow
                GlobalAccentPreset.SUNSET_ORANGE -> SunsetOrangeLight to SunsetAmberLightGlow
                GlobalAccentPreset.DYNAMIC_POSTER -> {
                    val normalized = normalizeDynamicAccent(dynamicPosterAccent, isLight = true)
                    val smartSecondary = dynamicSecondaryOverride?.let {
                        normalizeDynamicAccent(it, isLight = true)
                    } ?: computeHarmonicSecondary(normalized, isLight = true, harmonyMode = dynamicHarmonyMode)
                    normalized to smartSecondary
                }
                GlobalAccentPreset.CUSTOM_HEX -> {
                    val custom = parseHexColor(customPrimaryHex, GlacialCyanLight)
                    custom to computeHarmonicSecondary(custom, isLight = true, harmonyMode = dynamicHarmonyMode)
                }
            }
        } else {
            when (preset) {
                GlobalAccentPreset.GLACIAL_CYAN -> GlacialCyan to GlacialIndigoGlow
                GlobalAccentPreset.NETFLIX_CRIMSON -> NetflixRed to CrimsonAmberGlow
                GlobalAccentPreset.ELECTRIC_VIOLET -> ElectricViolet to VioletMagentaGlow
                GlobalAccentPreset.EMERALD_PULSE -> EmeraldHealthy to EmeraldAquaGlow
                GlobalAccentPreset.AMBER_GOLD -> ProjectorAmber to AmberTerracottaGlow
                GlobalAccentPreset.SAKURA_NEON -> SakuraPink to SakuraLavenderGlow
                GlobalAccentPreset.COBALT_BLUE -> CobaltBlue to CobaltPolarGlow
                GlobalAccentPreset.ABYSSAL_TEAL -> AbyssalTeal to TealSkyGlow
                GlobalAccentPreset.TITANIUM_SILVER -> TitaniumSilver to TitaniumSlateGlow
                GlobalAccentPreset.SUNSET_ORANGE -> SunsetOrange to SunsetAmberGlow
                GlobalAccentPreset.DYNAMIC_POSTER -> {
                    val normalized = normalizeDynamicAccent(dynamicPosterAccent, isLight = false)
                    val smartSecondary = dynamicSecondaryOverride?.let {
                        normalizeDynamicAccent(it, isLight = false)
                    } ?: computeHarmonicSecondary(normalized, isLight = false, harmonyMode = dynamicHarmonyMode)
                    normalized to smartSecondary
                }
                GlobalAccentPreset.CUSTOM_HEX -> {
                    val custom = parseHexColor(customPrimaryHex, GlacialCyan)
                    custom to computeHarmonicSecondary(custom, isLight = false, harmonyMode = dynamicHarmonyMode)
                }
            }
        }

        val resolvedSecondary = when {
            !enableDualPalette -> {
                val neutralTarget = if (isLight) Color(0xFF475569) else Color(0xFF94A3B8)
                lerp(primary, neutralTarget, 0.48f)
            }
            secondaryPreset == null -> {
                // Explicit Auto Harmonic mode
                computeHarmonicSecondary(primary, isLight = isLight, harmonyMode = dynamicHarmonyMode)
            }
            secondaryPreset == GlobalAccentPreset.CUSTOM_HEX -> {
                parseHexColor(
                    customSecondaryHex,
                    if (isLight) ElectricVioletLight else ElectricViolet,
                )
            }
            secondaryPreset == GlobalAccentPreset.DYNAMIC_POSTER -> {
                dynamicSecondaryOverride?.let { normalizeDynamicAccent(it, isLight) }
                    ?: computeHarmonicSecondary(
                        normalizeDynamicAccent(dynamicPosterAccent, isLight),
                        isLight = isLight,
                        harmonyMode = dynamicHarmonyMode,
                    )
            }
            secondaryPreset != preset -> {
                resolvePrimaryOnly(
                    preset = secondaryPreset,
                    dynamicPosterAccent = dynamicPosterAccent,
                    isLight = isLight,
                    customPrimaryHex = customSecondaryHex,
                )
            }
            else -> defaultSecondary
        }

        val onPrimary = if (primary.luminance() > 0.44f) AbyssalObsidian else Color.White
        val onSecondary = if (resolvedSecondary.luminance() > 0.44f) AbyssalObsidian else Color.White
        return DualAccentPair(
            primary = primary,
            secondaryGlow = resolvedSecondary,
            onPrimary = onPrimary,
            onSecondary = onSecondary,
        )
    }

    private fun resolvePrimaryOnly(
        preset: GlobalAccentPreset,
        dynamicPosterAccent: Color,
        isLight: Boolean,
        customPrimaryHex: String = "#35C5F4",
    ): Color {
        return if (isLight) {
            when (preset) {
                GlobalAccentPreset.GLACIAL_CYAN -> GlacialCyanLight
                GlobalAccentPreset.NETFLIX_CRIMSON -> CrimsonLight
                GlobalAccentPreset.ELECTRIC_VIOLET -> ElectricVioletLight
                GlobalAccentPreset.EMERALD_PULSE -> EmeraldLight
                GlobalAccentPreset.AMBER_GOLD -> AmberLightMode
                GlobalAccentPreset.SAKURA_NEON -> SakuraPinkLight
                GlobalAccentPreset.COBALT_BLUE -> CobaltBlueLight
                GlobalAccentPreset.ABYSSAL_TEAL -> AbyssalTealLight
                GlobalAccentPreset.TITANIUM_SILVER -> TitaniumSilverLight
                GlobalAccentPreset.SUNSET_ORANGE -> SunsetOrangeLight
                GlobalAccentPreset.DYNAMIC_POSTER -> normalizeDynamicAccent(dynamicPosterAccent, isLight = true)
                GlobalAccentPreset.CUSTOM_HEX -> parseHexColor(customPrimaryHex, ElectricVioletLight)
            }
        } else {
            when (preset) {
                GlobalAccentPreset.GLACIAL_CYAN -> GlacialCyan
                GlobalAccentPreset.NETFLIX_CRIMSON -> NetflixRed
                GlobalAccentPreset.ELECTRIC_VIOLET -> ElectricViolet
                GlobalAccentPreset.EMERALD_PULSE -> EmeraldHealthy
                GlobalAccentPreset.AMBER_GOLD -> ProjectorAmber
                GlobalAccentPreset.SAKURA_NEON -> SakuraPink
                GlobalAccentPreset.COBALT_BLUE -> CobaltBlue
                GlobalAccentPreset.ABYSSAL_TEAL -> AbyssalTeal
                GlobalAccentPreset.TITANIUM_SILVER -> TitaniumSilver
                GlobalAccentPreset.SUNSET_ORANGE -> SunsetOrange
                GlobalAccentPreset.DYNAMIC_POSTER -> normalizeDynamicAccent(dynamicPosterAccent, isLight = false)
                GlobalAccentPreset.CUSTOM_HEX -> parseHexColor(customPrimaryHex, ElectricViolet)
            }
        }
    }

    /**
     * Guards dynamic poster colors against dark-on-dark mud (e.g. #0E293B) or
     * washed-out low-contrast pastels in Claro Cristal.
     */
    fun normalizeDynamicAccent(seed: Color, isLight: Boolean): Color {
        val (h, s, l) = rgbToHsl(seed.red, seed.green, seed.blue)
        val isNeutral = s < 0.08f
        val targetHue = if (isNeutral) 202f else h
        val targetSat = if (isLight) {
            if (isNeutral) 0.52f else s.coerceIn(0.62f, 0.88f)
        } else {
            if (isNeutral) 0.65f else s.coerceIn(0.66f, 0.94f)
        }
        val targetLight = if (isLight) {
            l.coerceIn(0.32f, 0.43f)
        } else {
            l.coerceIn(0.56f, 0.70f)
        }
        return hslToColor(targetHue, targetSat, targetLight)
    }

    /**
     * Intelligent perceptual secondary color generator supporting Analogous (+34°),
     * Split-Complementary (+150°), and Cinema Temperature counterpoint.
     */
    fun computeHarmonicSecondary(
        primary: Color,
        isLight: Boolean,
        harmonyMode: DynamicColorHarmonyMode = DynamicColorHarmonyMode.ANALOGOUS,
    ): Color {
        val (h, s, l) = rgbToHsl(primary.red, primary.green, primary.blue)
        val shiftedHue = when (harmonyMode) {
            DynamicColorHarmonyMode.ANALOGOUS -> (h + 34f) % 360f
            DynamicColorHarmonyMode.SPLIT_COMPLEMENTARY -> {
                if (h in 175f..255f) (h + 138f) % 360f else (h + 152f) % 360f
            }
            DynamicColorHarmonyMode.CINEMA_TEMPERATURE -> {
                val isCool = h in 140f..280f
                if (isCool) {
                    // Pair cool posters with warm cinema amber/coral counterpoint
                    if (h < 210f) 28f else 332f
                } else {
                    // Pair warm posters with electric cyan/indigo counterpoint
                    if (h < 60f) 202f else 248f
                }
            }
        }
        val shiftedSat = when (harmonyMode) {
            DynamicColorHarmonyMode.ANALOGOUS -> (s * 0.94f).coerceIn(0.55f, 0.90f)
            DynamicColorHarmonyMode.SPLIT_COMPLEMENTARY -> (s * 0.92f).coerceIn(0.60f, 0.92f)
            DynamicColorHarmonyMode.CINEMA_TEMPERATURE -> (s * 0.96f).coerceIn(0.64f, 0.94f)
        }
        val shiftedLight = if (isLight) {
            (l + 0.04f).coerceIn(0.34f, 0.48f)
        } else {
            (l + 0.04f).coerceIn(0.56f, 0.74f)
        }
        return hslToColor(shiftedHue, shiftedSat, shiftedLight)
    }

    /**
     * Resolves the primary base canvas color across all 10 backdrop modes.
     */
    fun resolveCanvasColor(
        backdropMode: AppBackdropMode,
        dynamicSeed: Color,
        isLight: Boolean = backdropMode.isLight,
    ): Color {
        if (isLight && backdropMode != AppBackdropMode.CRYSTAL_MIST) {
            val modeTint = Color(backdropMode.gradientEndHex)
            return lerp(PearlCanvas, modeTint, 0.08f)
        }
        if (!isLight && backdropMode == AppBackdropMode.CRYSTAL_MIST) {
            return Color(0xFF0C141D)
        }
        return when (backdropMode) {
            AppBackdropMode.AMOLED_PURE -> PureBlackAmoled
            AppBackdropMode.DEEP_SLATE -> DeepSlate
            AppBackdropMode.CRYSTAL_MIST -> PearlCanvas
            AppBackdropMode.DYNAMIC_OBSIDIAN -> {
                val vibrantSeed = normalizeDynamicAccent(dynamicSeed, isLight = false)
                lerp(AbyssalObsidian, vibrantSeed, 0.065f)
            }
            else -> Color(backdropMode.gradientStartHex)
        }
    }

    /**
     * Resolves the 2-stop GPU gradient for any of the 10 backdrop modes.
     */
    fun resolveCanvasGradient(
        backdropMode: AppBackdropMode,
        dynamicSeed: Color,
        isLight: Boolean = backdropMode.isLight,
        presetGradientOverride: Pair<Long, Long>? = null,
    ): Pair<Color, Color> {
        if (isLight) {
            if (backdropMode == AppBackdropMode.CRYSTAL_MIST) {
                return PearlCanvas to PearlCanvasEnd
            }
            val tint = Color(backdropMode.gradientEndHex)
            return lerp(PearlCanvas, tint, 0.06f) to lerp(PearlCanvasEnd, tint, 0.12f)
        }
        if (backdropMode == AppBackdropMode.CRYSTAL_MIST) {
            return Color(0xFF0A1118) to Color(0xFF172534)
        }
        if (presetGradientOverride != null) {
            val start = Color(presetGradientOverride.first)
            val end = Color(presetGradientOverride.second)
            return if (backdropMode == AppBackdropMode.DYNAMIC_OBSIDIAN) {
                val seed = normalizeDynamicAccent(dynamicSeed, isLight = false)
                lerp(start, seed, 0.045f) to lerp(end, seed, 0.06f)
            } else {
                start to end
            }
        }
        val baseStart = Color(backdropMode.gradientStartHex)
        val baseEnd = Color(backdropMode.gradientEndHex)
        return if (backdropMode == AppBackdropMode.DYNAMIC_OBSIDIAN) {
            val vibrantSeed = normalizeDynamicAccent(dynamicSeed, isLight = false)
            lerp(baseStart, vibrantSeed, 0.055f) to lerp(baseEnd, vibrantSeed, 0.08f)
        } else {
            baseStart to baseEnd
        }
    }

    /**
     * Surface tint for frosted glass & matte cards across all 10 backdrop modes.
     */
    fun resolveGlassSurfaceTint(
        backdropMode: AppBackdropMode,
        dynamicSeed: Color,
        isLight: Boolean = backdropMode.isLight,
    ): Color {
        if (isLight) {
            return PearlSurface
        }
        return when (backdropMode) {
            AppBackdropMode.AMOLED_PURE -> Color(0xFF090C11)
            AppBackdropMode.DEEP_SLATE -> Color(0xFF151E2B)
            AppBackdropMode.DYNAMIC_OBSIDIAN -> {
                val vibrantSeed = normalizeDynamicAccent(dynamicSeed, isLight = false)
                lerp(Color(0xFF111D2B), vibrantSeed, 0.09f)
            }
            AppBackdropMode.CRYSTAL_MIST -> Color(0xFF131D28)
            AppBackdropMode.DARK_GALAXY -> Color(0xFF151026)
            AppBackdropMode.NIGHT_OCEAN -> Color(0xFF09222E)
            AppBackdropMode.MIDNIGHT_FOREST -> Color(0xFF0F241B)
            AppBackdropMode.FRACTURED_GRAPHITE -> Color(0xFF151A22)
            AppBackdropMode.CINEMA_HALL -> Color(0xFF21160E)
            AppBackdropMode.NIGHT_NEBULA -> Color(0xFF221124)
        }
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) / 2f
        if (maxC == minC) {
            return Triple(0f, 0f, l)
        }
        val d = maxC - minC
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val hRaw = when (maxC) {
            r -> ((g - b) / d) + (if (g < b) 6f else 0f)
            g -> ((b - r) / d) + 2f
            else -> ((r - g) / d) + 4f
        }
        val h = ((hRaw * 60f) % 360f + 360f) % 360f
        return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        if (s <= 0.001f) {
            return Color(l, l, l, 1f)
        }
        val c = (1f - abs(2f * l - 1f)) * s
        val hueSegment = (((h % 360f) + 360f) % 360f) / 60f
        val x = c * (1f - abs(hueSegment % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            hueSegment < 1f -> Triple(c, x, 0f)
            hueSegment < 2f -> Triple(x, c, 0f)
            hueSegment < 3f -> Triple(0f, c, x)
            hueSegment < 4f -> Triple(0f, x, c)
            hueSegment < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f,
        )
    }
}
