package com.example.core.model

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

enum class EasterEggCategory(val label: String) {
    PRO_TOOL("Herramienta Pro"),
    VISUAL_EFFECT("Espectáculo Visual"),
    UTILITY_DISCOVERY("Utilidad + Sensor"),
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
    PROJECTOR_35MM(
        code = "EE-01",
        title = "Proyector 35mm Clásico",
        areaLabel = "Reproductor",
        category = EasterEggCategory.VISUAL_EFFECT,
        activationRule = "Toca 7 veces seguidas el título del video en la barra superior del reproductor.",
        crypticHint = "En la sala oscura, toca siete veces el título proyectado sobre la pantalla...",
        summary = "Emulación óptica de celuloide 35mm acelerada por GPU (AGSL en Android 13+) con grano orgánico de haluro de plata, viñeta cálida de obturador, micro-pulso a 24 fps y marca de cambio de bobina cada 20s.",
        scopeDescription = "Solo reproductor (pausado automáticamente en PiP y atenuado si Reducir movimiento está activo).",
        supportsToggle = true,
    ),
    DIRECTORS_CUT_HUD(
        code = "EE-02",
        title = "Director's Cut & Espectro PCM",
        areaLabel = "Reproductor",
        category = EasterEggCategory.PRO_TOOL,
        activationRule = "Mantén pulsado (~700 ms) el botón «Velocidad» en la barra inferior del reproductor.",
        crypticHint = "Sostén el control de velocidad mientras la cinta gira para ver los instrumentos de cabina...",
        summary = "Monitor técnico flotante estilo broadcast con códec real, resolución, HDR/espacio de color, FPS, perfil de decodificación, búfer y analizador de espectro PCM de 12 bandas en vivo sin permisos de micrófono.",
        scopeDescription = "Reproductor (conmutación en vivo sobre Media3 sin permiso RECORD_AUDIO).",
        supportsToggle = true,
    ),
    TERMINAL_NOIR_MATRIX(
        code = "EE-03",
        title = "Protocolo Terminal (//noir & //matrix)",
        areaLabel = "Inicio",
        category = EasterEggCategory.VISUAL_EFFECT,
        activationRule = "Escribe //noir, //matrix, //prism, //vault o //clear en el buscador de Inicio.",
        crypticHint = "El buscador principal responde a órdenes secretas que comienzan con doble barra diagonal //",
        summary = "Intérprete de terminal oculto: //noir aplica revelado monocromo de alto contraste sobre el catálogo; //matrix despliega lluvia fósforo verde GPU/Canvas; //prism activa aberración prismática y //vault abre la Bóveda.",
        scopeDescription = "Pestaña Inicio y Series (el prefijo // garantiza cero colisión con búsquedas reales como «Matrix»).",
        supportsToggle = true,
    ),
    CINE_ORACLE(
        code = "EE-04",
        title = "Cine-Oráculo (Shake-to-Shuffle)",
        areaLabel = "Inicio / Series",
        category = EasterEggCategory.UTILITY_DISCOVERY,
        activationRule = "Agita el teléfono con decisión en Inicio o Series (o mantén pulsado el chip «Todo» 1 segundo).",
        crypticHint = "Cuando no sepas qué ver, agita el dispositivo en Inicio o sostén el filtro «Todo»...",
        summary = "Ruleta cinéfila con física de resorte a 120 Hz y pulsos hápticos sincronizados que selecciona un título al azar de tu biblioteca (priorizando pendientes o en progreso) para reproducirlo al instante.",
        scopeDescription = "Pestañas Inicio y Series (acelerómetro activo solo en primer plano con cooldown de 2.5s).",
        supportsToggle = false,
    ),
    CINEPHILE_PASSPORT(
        code = "EE-05",
        title = "Pasaporte de Cineasta",
        areaLabel = "Estadísticas",
        category = EasterEggCategory.PRO_TOOL,
        activationRule = "Toca 5 veces rápidas la insignia «Auto IA» en la esquina superior de Estadísticas.",
        crypticHint = "El pequeño sello «Auto IA» en Estadísticas oculta tu expediente oficial de espectador...",
        summary = "Genera tu perfil arquetípico real según tu historial Room, calcula metros equivalentes de película 35mm proyectada, horas ahorradas por velocidad >1.0x y dibuja una constelación radar de 4 ejes.",
        scopeDescription = "Pestaña Estadísticas y Bóveda Secreta (métricas 100% reales derivadas de tu biblioteca).",
        supportsToggle = false,
    ),
    PRISM_OVERDRIVE_VAULT(
        code = "EE-06",
        title = "Bóveda Secreta & Prism Overdrive 2K+",
        areaLabel = "Ajustes",
        category = EasterEggCategory.VISUAL_EFFECT,
        activationRule = "Toca 7 veces la tarjeta «Estado de módulos aislados» en Ajustes → Sistema y caché.",
        crypticHint = "Como en todo buen sistema Android, toca siete veces el diagnóstico de módulos internos...",
        summary = "Desbloquea el acceso permanente a la Bóveda Secreta en Ajustes y activa Prism Overdrive 2K+: un borde y halo de dispersión cromática multi-espectro en tiempo real a 120 Hz para tarjetas y píldoras.",
        scopeDescription = "Global (Ajustes Hub, tarjetas destacadas y píldoras flotantes; respeta ahorro e Instantáneo).",
        supportsToggle = true,
    ),
}

sealed interface TerminalCommandResult {
    data object NotACommand : TerminalCommandResult
    data class ApplyHomeFilter(val filter: EasterEggHomeFilter) : TerminalCommandResult
    data object TogglePrismOverdrive : TerminalCommandResult
    data object OpenVault : TerminalCommandResult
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
            "//prism", "//overdrive" -> TerminalCommandResult.TogglePrismOverdrive
            "//vault", "//boveda", "//bóveda", "//secrets" -> TerminalCommandResult.OpenVault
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
    val reelMeters35mm: Int,
    val minutesSavedBySpeed: Int,
    val completionRatePercent: Int,
    val moviesScore: Float,
    val seriesScore: Float,
    val animeScore: Float,
    val consistencyScore: Float,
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
        val totalHours = (totalMinutes / 60.0).toFloat()
        val reelMeters = (totalMinutes * METERS_PER_MINUTE_35MM).roundToInt()

        val avgSpeed = stats.weightedAverageSpeed.coerceIn(0.5f, 3.0f)
        val minutesSaved = if (avgSpeed > 1.02f && totalMinutes > 0.0) {
            val realElapsedAt1x = totalMinutes * avgSpeed
            (realElapsedAt1x - totalMinutes).roundToInt().coerceAtLeast(0)
        } else {
            0
        }

        val totalCatMs = (stats.moviesWatchTimeMs + stats.seriesWatchTimeMs + stats.animeWatchTimeMs)
            .coerceAtLeast(1L)
            .toFloat()
        val moviesRatio = (stats.moviesWatchTimeMs / totalCatMs).coerceIn(0f, 1f)
        val seriesRatio = (stats.seriesWatchTimeMs / totalCatMs).coerceIn(0f, 1f)
        val animeRatio = (stats.animeWatchTimeMs / totalCatMs).coerceIn(0f, 1f)

        val totalLib = stats.totalLibraryTitlesCount.coerceAtLeast(catalogTitles.size).coerceAtLeast(1)
        val completionPct = ((stats.completedTitlesCount.toFloat() / totalLib.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
        val streakScore = (stats.bestStreakDays.coerceAtLeast(stats.currentStreakDays) / 14f).coerceIn(0.08f, 1f)
        val consistency = (0.45f * streakScore + 0.55f * (completionPct / 100f)).coerceIn(0.10f, 1f)

        val peakSlot = stats.peakTimeSlot
        val (title, subtitle, badge) = when {
            totalMinutes < 3.0 -> Triple(
                "Proyeccionista Aprendiz",
                "Tu primera bobina está lista: reproduce un título para calibrar tu perfil cinéfilo.",
                "BOBINA 01",
            )
            peakSlot == TimeOfDaySlot.LATE_NIGHT -> Triple(
                "Búho Nocturno 4K",
                "Tu pico de proyección ocurre de madrugada; los contrastes OLED son tu hábitat natural.",
                "SESIÓN 00–06H",
            )
            animeRatio >= 0.50f -> Triple(
                "Archivista Sakuga",
                "Dominas el catálogo de anime con ojo atento a cada cuadro y subtítulo.",
                "ANIME ${(animeRatio * 100).roundToInt()}%",
            )
            seriesRatio >= 0.52f -> Triple(
                "Maratonista de Temporadas",
                "Encadenas episodios sin perder el hilo narrativo de tu colección.",
                "SERIES ${(seriesRatio * 100).roundToInt()}%",
            )
            avgSpeed >= 1.25f -> Triple(
                "Crononauta de Ritmo",
                "Aceleras la reproducción sin sacrificar nitidez, ganando $minutesSaved min extra.",
                String.format(java.util.Locale.US, "%.2fx AVG", avgSpeed),
            )
            stats.currentStreakDays >= 5 -> Triple(
                "Crítico Incombustible",
                "Mantienes una racha activa de ${stats.currentStreakDays} días consecutivos frente a la pantalla.",
                "${stats.currentStreakDays}D RACHA",
            )
            moviesRatio >= 0.55f -> Triple(
                "Purista de Sala Oscura",
                "Prefieres largometrajes completos con ritmo fiel de proyección cinematográfica.",
                "CINE ${(moviesRatio * 100).roundToInt()}%",
            )
            else -> Triple(
                "Curador Ecléctico",
                "Equilibras películas, series y anime con precisión de director de programación.",
                "$totalLib TÍTULOS",
            )
        }

        // Boost radar legs smoothly so non-zero ratios read clearly on the 4-axis diamond
        fun normalizeAxis(raw: Float): Float = if (totalMs == 0L) 0.18f else (0.16f + raw * 0.84f).coerceIn(0.16f, 1f)

        return CinephilePassportMetrics(
            archetypeTitle = title,
            archetypeSubtitle = subtitle,
            archetypeBadge = badge,
            totalHoursWatched = totalHours,
            reelMeters35mm = reelMeters,
            minutesSavedBySpeed = minutesSaved,
            completionRatePercent = completionPct,
            moviesScore = normalizeAxis(moviesRatio),
            seriesScore = normalizeAxis(seriesRatio),
            animeScore = normalizeAxis(animeRatio),
            consistencyScore = if (totalMs == 0L) 0.22f else (0.20f + consistency * 0.80f).coerceIn(0.20f, 1f),
        )
    }
}
