package com.example.core.model

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.roundToInt

enum class EasterEggCategory(val label: String) {
    PRO_TOOL("Expediente"),
    VISUAL_EFFECT("Efecto visual"),
    UTILITY_DISCOVERY("Descubrimiento"),
}

enum class EasterEggHomeFilter(
    val label: String,
    val command: String,
) {
    NONE("Normal", "//clear"),
    NOIR("Cinema Noir", "//noir"),
    MATRIX("Protocolo Matrix", "//matrix"),
}

enum class EasterEggId(
    val code: String,
    val title: String,
    val areaLabel: String,
    val category: EasterEggCategory,
    val activationRule: String,
    val crypticHint: String,
    val summary: String,
    val scopeDescription: String,
    val supportsToggle: Boolean,
) {
    TERMINAL_NOIR_MATRIX(
        code = "EE-01",
        title = "Protocolo Terminal (//noir & //matrix)",
        areaLabel = "Inicio",
        category = EasterEggCategory.VISUAL_EFFECT,
        activationRule = "Escribe //noir, //matrix o //clear en el buscador de Inicio.",
        crypticHint = "El buscador principal responde a órdenes que comienzan con doble barra diagonal //",
        summary = "Intérprete oculto: //noir aplica revelado monocromo sobre el catálogo; //matrix activa lluvia fósforo verde en segundo plano y //clear restaura el modo normal.",
        scopeDescription = "Pestaña Inicio y Series (el prefijo // evita conflictos con búsquedas reales como «Matrix»).",
        supportsToggle = true,
    ),
    CINE_ORACLE(
        code = "EE-02",
        title = "Cine-Oráculo",
        areaLabel = "Inicio / Series",
        category = EasterEggCategory.UTILITY_DISCOVERY,
        activationRule = "Agita el teléfono en Inicio o Series (o mantén pulsado el filtro «Todo» 1 segundo).",
        crypticHint = "Cuando no sepas qué ver, agita el dispositivo en Inicio o sostén el filtro «Todo»...",
        summary = "Selector aleatorio con respuesta háptica que elige un título de tu biblioteca priorizando pendientes o en progreso.",
        scopeDescription = "Pestañas Inicio y Series.",
        supportsToggle = false,
    ),
    CINEPHILE_PASSPORT(
        code = "EE-03",
        title = "Pasaporte de Cineasta",
        areaLabel = "Estadísticas",
        category = EasterEggCategory.PRO_TOOL,
        activationRule = "Toca 5 veces continuas el botón circular de estadística en la esquina superior de Estadísticas.",
        crypticHint = "El botón circular de estadística junto a los filtros guarda tu expediente personal.",
        summary = "Analiza tu historial acumulado real, calcula tu franja horaria dominante, ritmo medio, rachas, metraje equivalente y radar de preferencias.",
        scopeDescription = "Pestaña Estadísticas (métricas globales reales de toda tu biblioteca).",
        supportsToggle = false,
    ),
}

sealed interface TerminalCommandResult {
    data object NotACommand : TerminalCommandResult
    data class ApplyHomeFilter(val filter: EasterEggHomeFilter) : TerminalCommandResult
    data class UnknownCommand(val rawCommand: String) : TerminalCommandResult
}

object EasterEggTerminalParser {
    fun parse(rawQuery: String): TerminalCommandResult {
        val trimmed = rawQuery.trim()
        if (!trimmed.startsWith("//")) return TerminalCommandResult.NotACommand
        return when (trimmed.lowercase()) {
            "//noir", "//cine-noir" -> TerminalCommandResult.ApplyHomeFilter(EasterEggHomeFilter.NOIR)
            "//matrix", "//phosphor" -> TerminalCommandResult.ApplyHomeFilter(EasterEggHomeFilter.MATRIX)
            "//clear", "//normal", "//reset" -> TerminalCommandResult.ApplyHomeFilter(EasterEggHomeFilter.NONE)
            else -> TerminalCommandResult.UnknownCommand(trimmed)
        }
    }
}

@Immutable
data class CinephilePassportMetrics(
    val archetypeTitle: String,
    val archetypeSubtitle: String,
    val archetypeBadge: String,
    val totalHoursWatched: Float,
    val totalMinutesWatched: Int,
    val reelMeters35mm: Int,
    val minutesSavedBySpeed: Int,
    val averageSpeed: Float,
    val completionRatePercent: Int,
    val completedTitlesCount: Int,
    val watchedTitlesCount: Int,
    val totalLibraryTitlesCount: Int,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val peakSlotLabel: String,
    val peakSlotSharePercent: Int,
    val moviesSharePercent: Int,
    val seriesSharePercent: Int,
    val animeSharePercent: Int,
    val moviesScore: Float,
    val seriesScore: Float,
    val animeScore: Float,
    val consistencyScore: Float,
    val topTitleName: String?,
    val topTitleMinutes: Int,
)

object CinephilePassportCalculator {
    // Standard 35mm 4-perf 24fps film travels at ~27.36 meters per minute (90 feet/min).
    private const val METERS_PER_MINUTE_35MM = 27.36

    fun compute(
        stats: WatchStatistics,
        catalogTitles: List<CatalogTitle>,
    ): CinephilePassportMetrics {
        val totalMs = stats.totalWatchTimeMs.coerceAtLeast(0L)
        val totalMinutes = totalMs / 60_000.0
        val totalMinutesRounded = totalMinutes.roundToInt().coerceAtLeast(0)
        val totalHours = (totalMinutes / 60.0).toFloat()
        val reelMeters = (totalMinutes * METERS_PER_MINUTE_35MM).roundToInt()

        val avgSpeed = stats.weightedAverageSpeed.coerceIn(0.5f, 3.0f)
        val minutesSaved = if (avgSpeed > 1.02f && totalMinutes > 0.0) {
            val realElapsedAt1x = totalMinutes * avgSpeed
            (realElapsedAt1x - totalMinutes).roundToInt().coerceAtLeast(0)
        } else {
            0
        }

        val totalCatMs = stats.moviesWatchTimeMs + stats.seriesWatchTimeMs + stats.animeWatchTimeMs
        val moviesRatio = if (totalCatMs > 0L) (stats.moviesWatchTimeMs.toFloat() / totalCatMs.toFloat()).coerceIn(0f, 1f) else 0f
        val seriesRatio = if (totalCatMs > 0L) (stats.seriesWatchTimeMs.toFloat() / totalCatMs.toFloat()).coerceIn(0f, 1f) else 0f
        val animeRatio = if (totalCatMs > 0L) (stats.animeWatchTimeMs.toFloat() / totalCatMs.toFloat()).coerceIn(0f, 1f) else 0f

        val moviesPct = (moviesRatio * 100f).roundToInt()
        val seriesPct = (seriesRatio * 100f).roundToInt()
        val animePct = (animeRatio * 100f).roundToInt()

        val totalLib = stats.totalLibraryTitlesCount.coerceAtLeast(catalogTitles.size)
        val completionPct = if (totalLib > 0) {
            ((stats.completedTitlesCount.toFloat() / totalLib.toFloat()) * 100f)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }
        val watchedRatio = if (totalLib > 0) {
            (stats.watchedTitlesCount.toFloat() / totalLib.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val streakFactor = (stats.bestStreakDays.coerceAtLeast(stats.currentStreakDays) / 14f).coerceIn(0f, 1f)
        val consistency = (0.45f * streakFactor + 0.35f * (completionPct / 100f) + 0.20f * watchedRatio).coerceIn(0f, 1f)

        val totalSlotMs = stats.timeOfDayBreakdown.sumOf { it.watchedMs }.coerceAtLeast(0L)
        val peakSlot = stats.peakTimeSlot
        val peakSlotMs = peakSlot?.let { slot ->
            stats.timeOfDayBreakdown.firstOrNull { it.slot == slot }?.watchedMs ?: 0L
        } ?: 0L
        val peakSharePct = if (totalSlotMs > 0L && peakSlotMs > 0L) {
            ((peakSlotMs.toFloat() / totalSlotMs.toFloat()) * 100f).roundToInt().coerceIn(1, 100)
        } else {
            0
        }
        val peakSlotLabel = peakSlot?.let { "${it.label} (${it.rangeLabel})" } ?: "Sin registro"

        val dominantCategoryText = when {
            totalCatMs <= 0L -> null
            animeRatio >= moviesRatio && animeRatio >= seriesRatio -> "anime"
            seriesRatio >= moviesRatio && seriesRatio >= animeRatio -> "series"
            else -> "películas"
        }
        val peakPhrase = if (peakSlot != null && peakSharePct >= 30) {
            ", con mayor actividad por la ${peakSlot.label.lowercase()} ($peakSharePct%)"
        } else {
            ""
        }

        val (title, subtitle, badge) = when {
            totalMinutes < 3.0 -> Triple(
                "Inicio de Bitácora",
                if (totalLib > 0) {
                    "Tienes $totalLib títulos listos en tu colección; reproduce alguno para trazar tu perfil."
                } else {
                    "Reproduce cualquier película, serie o anime para comenzar a registrar tus hábitos."
                },
                "SIN ACTIVIDAD",
            )
            peakSlot == TimeOfDaySlot.LATE_NIGHT && (peakSharePct == 0 || peakSharePct >= 35) -> Triple(
                "Búho Nocturno",
                buildString {
                    if (peakSharePct > 0) {
                        append("El $peakSharePct% de tus sesiones ocurre de madrugada")
                    } else {
                        append("Tu mayor actividad se concentra de madrugada")
                    }
                    if (dominantCategoryText != null) {
                        append(", con preferencia habitual por $dominantCategoryText.")
                    } else {
                        append(", aprovechando las horas tranquilas.")
                    }
                },
                "MADRUGADA · 00–06H",
            )
            animeRatio >= 0.48f -> Triple(
                "Seguidor de Anime",
                "El anime concentra el $animePct% de tu tiempo total$peakPhrase.",
                "ANIME $animePct%",
            )
            seriesRatio >= 0.50f -> Triple(
                "Maratonista de Series",
                "Las series suman el $seriesPct% de tu historial, encadenando episodios con continuidad$peakPhrase.",
                "SERIES $seriesPct%",
            )
            avgSpeed >= 1.25f -> Triple(
                "Ritmo Acelerado",
                "Mantienes una velocidad media de ${String.format(Locale.US, "%.2fx", avgSpeed)} y has optimizado $minutesSaved min.",
                String.format(Locale.US, "%.2fx MEDIA", avgSpeed),
            )
            stats.currentStreakDays >= 4 -> Triple(
                "Hábito Constante",
                "Llevas ${stats.currentStreakDays} días seguidos viendo contenido, con una mejor racha de ${stats.bestStreakDays} días.",
                "${stats.currentStreakDays}D RACHA",
            )
            moviesRatio >= 0.55f -> Triple(
                "Amante del Cine",
                "Las películas abarcan el $moviesPct% de tu tiempo acumulado$peakPhrase.",
                "CINE $moviesPct%",
            )
            else -> Triple(
                "Espectador Versátil",
                "Alternas películas ($moviesPct%), series ($seriesPct%) y anime ($animePct%)$peakPhrase.",
                "${stats.watchedTitlesCount.coerceAtLeast(1)} VISTOS",
            )
        }

        val topTitle = stats.topTitles.firstOrNull()
        val topTitleMinutes = ((topTitle?.watchedMs ?: 0L) / 60_000L).toInt().coerceAtLeast(0)

        // Keep non-zero legs readable on the 4-axis diamond while remaining strictly proportional
        fun normalizeAxis(raw: Float): Float =
            if (totalCatMs <= 0L) 0.16f else (0.14f + raw * 0.86f).coerceIn(0.14f, 1f)

        return CinephilePassportMetrics(
            archetypeTitle = title,
            archetypeSubtitle = subtitle,
            archetypeBadge = badge,
            totalHoursWatched = totalHours,
            totalMinutesWatched = totalMinutesRounded,
            reelMeters35mm = reelMeters,
            minutesSavedBySpeed = minutesSaved,
            averageSpeed = avgSpeed,
            completionRatePercent = completionPct,
            completedTitlesCount = stats.completedTitlesCount,
            watchedTitlesCount = stats.watchedTitlesCount,
            totalLibraryTitlesCount = totalLib,
            currentStreakDays = stats.currentStreakDays,
            bestStreakDays = stats.bestStreakDays,
            peakSlotLabel = peakSlotLabel,
            peakSlotSharePercent = peakSharePct,
            moviesSharePercent = moviesPct,
            seriesSharePercent = seriesPct,
            animeSharePercent = animePct,
            moviesScore = normalizeAxis(moviesRatio),
            seriesScore = normalizeAxis(seriesRatio),
            animeScore = normalizeAxis(animeRatio),
            consistencyScore = if (totalMs == 0L) 0.16f else (0.16f + consistency * 0.84f).coerceIn(0.16f, 1f),
            topTitleName = topTitle?.title,
            topTitleMinutes = topTitleMinutes,
        )
    }
}
