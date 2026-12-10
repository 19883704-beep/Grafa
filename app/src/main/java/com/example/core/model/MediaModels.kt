package com.example.core.model

import com.example.core.util.MediaClassifier

enum class LibraryTab {
    HOME,
    SERIES,
    STATS,
    SETTINGS,
}

enum class MediaCategory(val label: String) {
    ALL("Todo"),
    MOVIES("Películas"),
    SERIES("Series"),
    ANIME("Anime"),
}

enum class SortOption(val label: String) {
    RECENT("Recientes"),
    TITLE("Nombre"),
    DURATION("Duración"),
    SIZE("Tamaño"),
}

enum class VideoAspectMode(val label: String) {
    FIT("Ajustar"),
    FILL("Rellenar"),
    ZOOM("Zoom"),
    RATIO_16_9("16:9"),
    RATIO_21_9("21:9"),
}

enum class DecoderPreference(val label: String) {
    AUTO_HARDWARE_FIRST("Automático (Hardware + FFmpeg)"),
    FFMPEG_PREFER("Software FFmpeg"),
    HARDWARE_ONLY("Solo Hardware"),
}

enum class AudioChannelMixMode(val label: String, val shortLabel: String, val subtitle: String) {
    ORIGINAL("Original", "Original", "Conserva salida nativa (Estéreo, 5.1, 7.1 o Dolby)"),
    STEREO("Estéreo 2.0", "Estéreo", "Mezcla envolvente 5.1/7.1 a 2 canales balanceados"),
    MONO("Mono 1.0", "Mono", "Unifica ambos canales para escucha con un auricular o claridad"),
}

enum class VideoSurfaceMode(val label: String, val subtitle: String) {
    HDR_SURFACE_VIEW("SurfaceView HDR Real", "Salida directa 10-bit para HDR10, HLG y Dolby Vision"),
    COMPATIBILITY_TEXTURE("TextureView", "Superficie compuesta tradicional SDR"),
}

enum class OfflineSubtitleLanguage(
    val label: String,
    val shortCode: String,
    val bcp47Tag: String,
    val supportsTarget: Boolean,
) {
    AUTO("Auto", "AUTO", "", false),
    SPANISH("Español", "ES", "es", true),
    ENGLISH("Inglés", "EN", "en", true),
    JAPANESE("Japonés", "JA", "ja", true),
    KOREAN("Coreano", "KO", "ko", true);

    companion object {
        val targetLanguages: List<OfflineSubtitleLanguage>
            get() = entries.filter { it.supportsTarget }
    }
}

enum class SubtitleColorPreset(val label: String, val argbHex: Long) {
    PURE_WHITE("Blanco", 0xFFFFFFFFL),
    AMBER_YELLOW("Ámbar", 0xFFFFD447L),
    GLACIAL_CYAN("Cian", 0xFF67E8F9L),
    WARM_CREAM("Crema", 0xFFF5E6C8L),
    MINT_GREEN("Menta", 0xFF6EE7B7L),
    SAKURA_PINK("Sakura", 0xFFF9A8D4L),
}

enum class SubtitleFontStyle(val label: String, val tag: String) {
    MODERN_SANS("Moderna", "Aa"),
    CINEMA_GEOMETRIC("Cinema", "Aa"),
    ANIME_ROUNDED("Anime", "Aa"),
    EDITORIAL_SERIF("Editorial", "Aa"),
    POSTER_CONDENSED("Cartel", "AA"),
    TECH_MONO("Mono", "01"),
}

enum class SubtitleBackgroundMode(val label: String) {
    NONE("Sin"),
    SOFT_PILL("Cápsula"),
    DARK_BOX("Caja"),
    CINEMA_BAR("Tira"),
}

enum class SubtitleEdgeStyle(val label: String) {
    SHADOW_SOFT("Sombra"),
    OUTLINE_THIN("Borde"),
    OUTLINE_BOLD("Contorno+"),
    CLEAN_NONE("Limpio"),
}

enum class SubtitleVerticalPosition(val label: String) {
    BOTTOM("Inferior"),
    LOWER_MID("Media"),
    TOP("Superior"),
}

enum class SubtitleStylePreset(
    val label: String,
    val color: SubtitleColorPreset,
    val font: SubtitleFontStyle,
    val backgroundMode: SubtitleBackgroundMode,
    val edgeStyle: SubtitleEdgeStyle,
    val backdropOpacity: Float,
    val textScale: Float,
    val dualLineRecommended: Boolean,
) {
    CINEMA_CLASSIC(
        label = "Cine Clásico",
        color = SubtitleColorPreset.PURE_WHITE,
        font = SubtitleFontStyle.MODERN_SANS,
        backgroundMode = SubtitleBackgroundMode.DARK_BOX,
        edgeStyle = SubtitleEdgeStyle.SHADOW_SOFT,
        backdropOpacity = 0.58f,
        textScale = 1.0f,
        dualLineRecommended = false,
    ),
    ANIME_CRISP(
        label = "Anime Pro",
        color = SubtitleColorPreset.PURE_WHITE,
        font = SubtitleFontStyle.ANIME_ROUNDED,
        backgroundMode = SubtitleBackgroundMode.NONE,
        edgeStyle = SubtitleEdgeStyle.OUTLINE_BOLD,
        backdropOpacity = 0.0f,
        textScale = 1.06f,
        dualLineRecommended = false,
    ),
    ANIME_DUAL(
        label = "Anime Doble",
        color = SubtitleColorPreset.PURE_WHITE,
        font = SubtitleFontStyle.ANIME_ROUNDED,
        backgroundMode = SubtitleBackgroundMode.SOFT_PILL,
        edgeStyle = SubtitleEdgeStyle.OUTLINE_THIN,
        backdropOpacity = 0.36f,
        textScale = 1.0f,
        dualLineRecommended = true,
    ),
    RETRO_35MM(
        label = "35mm Ámbar",
        color = SubtitleColorPreset.AMBER_YELLOW,
        font = SubtitleFontStyle.EDITORIAL_SERIF,
        backgroundMode = SubtitleBackgroundMode.NONE,
        edgeStyle = SubtitleEdgeStyle.OUTLINE_BOLD,
        backdropOpacity = 0.0f,
        textScale = 1.05f,
        dualLineRecommended = false,
    ),
    GLASS_CAPSULE(
        label = "Cristal",
        color = SubtitleColorPreset.PURE_WHITE,
        font = SubtitleFontStyle.CINEMA_GEOMETRIC,
        backgroundMode = SubtitleBackgroundMode.SOFT_PILL,
        edgeStyle = SubtitleEdgeStyle.SHADOW_SOFT,
        backdropOpacity = 0.46f,
        textScale = 1.0f,
        dualLineRecommended = false,
    ),
    NEON_CYAN(
        label = "Neón Cian",
        color = SubtitleColorPreset.GLACIAL_CYAN,
        font = SubtitleFontStyle.TECH_MONO,
        backgroundMode = SubtitleBackgroundMode.SOFT_PILL,
        edgeStyle = SubtitleEdgeStyle.OUTLINE_THIN,
        backdropOpacity = 0.52f,
        textScale = 0.96f,
        dualLineRecommended = false,
    ),
    HIGH_CONTRAST(
        label = "Alto Contraste",
        color = SubtitleColorPreset.AMBER_YELLOW,
        font = SubtitleFontStyle.POSTER_CONDENSED,
        backgroundMode = SubtitleBackgroundMode.DARK_BOX,
        edgeStyle = SubtitleEdgeStyle.OUTLINE_THIN,
        backdropOpacity = 0.84f,
        textScale = 1.18f,
        dualLineRecommended = false,
    ),
    MINIMAL_CLEAN(
        label = "Minimal Puro",
        color = SubtitleColorPreset.WARM_CREAM,
        font = SubtitleFontStyle.MODERN_SANS,
        backgroundMode = SubtitleBackgroundMode.NONE,
        edgeStyle = SubtitleEdgeStyle.SHADOW_SOFT,
        backdropOpacity = 0.0f,
        textScale = 1.0f,
        dualLineRecommended = false,
    ),
    CUSTOM(
        label = "Personalizado",
        color = SubtitleColorPreset.PURE_WHITE,
        font = SubtitleFontStyle.MODERN_SANS,
        backgroundMode = SubtitleBackgroundMode.DARK_BOX,
        edgeStyle = SubtitleEdgeStyle.SHADOW_SOFT,
        backdropOpacity = 0.58f,
        textScale = 1.0f,
        dualLineRecommended = false,
    );

    companion object {
        val selectablePresets: List<SubtitleStylePreset>
            get() = entries.filter { it != CUSTOM }
    }
}

data class EpisodeCarouselState(
    val seriesTitle: String = "",
    val episodes: List<VideoItem> = emptyList(),
    val seasons: List<Int> = emptyList(),
    val selectedSeason: Int? = null,
    val currentVideoUri: String = "",
) {
    val visibleEpisodes: List<VideoItem>
        get() = if (selectedSeason == null) {
            episodes
        } else {
            episodes.filter { it.seasonNumber == selectedSeason }
        }
}

data class LinkedFolder(
    val treeUri: String,
    val displayName: String,
    val lastScannedAt: Long,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val isAccessible: Boolean,
)

enum class MetadataSource(val label: String) {
    LOCAL("Local"),
    NFO("Archivo NFO"),
    ANILIST("AniList"),
    JIKAN("Jikan MAL"),
    TVMAZE("TVMaze"),
    OPEN_MOVIE("iTunes ES"),
    WIKIPEDIA_ES("Wikipedia ES"),
    GEMINI_TEXT("Gemini Texto"),
    GEMINI_VISION("Gemini Visión"),
    MANUAL("Manual"),
}

enum class MetadataLanguagePreference(val label: String, val subtitle: String) {
    SPANISH_FIRST("Español prioritario", "Prioriza sinopsis, títulos y géneros en español"),
    SMART_BILINGUAL("Mixto inteligente", "Ficha en español usando respaldo original en catálogos técnicos"),
    ORIGINAL_FIRST("Original / Inglés", "Conserva títulos romaji o en inglés y descripciones originales"),
}

enum class MetadataNetworkProfile(
    val label: String,
    val subtitle: String,
    val connectTimeoutSec: Int,
    val readTimeoutSec: Int,
    val maxRetries: Int,
    val rateLimitCooldownSec: Int,
) {
    FAST("Rápido", "Timeout 8s • 1 reintento • Enfriamiento 25s", 8, 8, 1, 25),
    BALANCED("Estándar", "Timeout 14s • 2 reintentos + backoff • Enfriamiento 45s", 10, 14, 2, 45),
    RESILIENT("Resiliente", "Timeout 22s • 3 reintentos + protección 429 • Enfriamiento 90s", 14, 22, 3, 90),
}

enum class AiMetadataMode(val label: String, val subtitle: String) {
    AUTO_SMART("Automático inteligente", "Solo usa Gemini si fallan heurística y bases gratis"),
    ON_DEMAND_ONLY("Solo bajo demanda", "Ahorra al máximo tu cuota gratuita diaria"),
    OFFLINE_ONLY("Solo offline", "Sin consultas a internet ni IA"),
}

enum class GeminiFreeModel(val modelId: String, val label: String) {
    FLASH_LITE_35("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite (Máx. cuota gratis)"),
    FLASH_38("gemini-3.8-flash", "Gemini 3.8 Flash"),
    HYDROGEN_4("gemini-4-hydrogen", "Gemini 4 Hydrogen"),
}

data class VideoItem(
    val uri: String,
    val folderUri: String,
    val folderName: String,
    val title: String,
    val fileName: String,
    val containerFormat: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
    val accentColorArgb: Long,
    val sidecarSubtitleUri: String?,
    val sidecarSubtitleMime: String?,
    val lastPositionMs: Long,
    val lastPlayedAt: Long,
    val dateAddedMs: Long,
    val isPinnedDirectPick: Boolean,
    val detectedCategory: MediaCategory? = null,
    val synopsis: String? = null,
    val studioOrAuthor: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val releaseYear: Int? = null,
    val genres: String? = null,
    val posterRemoteUrl: String? = null,
    val metadataSource: MetadataSource = MetadataSource.LOCAL,
    val identificationConfidence: Float = 0f,
    val isMetadataLocked: Boolean = false,
    val isPrivateVault: Boolean = false,
    val isRemoteStream: Boolean = false,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val inferredCategory: MediaCategory
        get() = detectedCategory ?: MediaClassifier.classify(
            title = title,
            fileName = fileName,
            folderName = folderName,
            durationMs = durationMs,
            sidecarSubtitleMime = sidecarSubtitleMime,
            sidecarSubtitleUri = sidecarSubtitleUri,
        )

    val resolutionLabel: String
        get() = when {
            width >= 3800 || height >= 2100 -> "4K"
            width >= 2500 || height >= 1400 -> "2K"
            width >= 1900 || height >= 1060 -> "1080p"
            width >= 1260 || height >= 700 -> "720p"
            width > 0 && height > 0 -> "${height}p"
            else -> containerFormat.uppercase()
        }
}

data class SeriesGroup(
    val groupKey: String,
    val displayTitle: String,
    val episodes: List<VideoItem>,
    val coverThumbnailPath: String?,
    val coverPosterRemoteUrl: String? = null,
    val accentColorArgb: Long,
    val totalDurationMs: Long,
    val overallProgress: Float,
)

data class CatalogTitle(
    val groupKey: String,
    val displayTitle: String,
    val category: MediaCategory,
    val episodes: List<VideoItem>,
    val synopsis: String? = null,
    val studioOrAuthor: String? = null,
    val genres: String? = null,
    val releaseYear: Int? = null,
    val coverThumbnailPath: String? = null,
    val coverPosterRemoteUrl: String? = null,
    val accentColorArgb: Long,
    val totalDurationMs: Long,
    val overallProgress: Float,
    val lastActivityMs: Long,
) {
    val isEpisodic: Boolean
        get() = episodes.size > 1 || category == MediaCategory.SERIES || category == MediaCategory.ANIME

    val primaryPlayableVideo: VideoItem
        get() = episodes
            .filter { it.lastPlayedAt > 0L && it.progressFraction < 0.96f }
            .maxByOrNull { it.lastPlayedAt }
            ?: episodes.firstOrNull { it.progressFraction < 0.96f }
            ?: episodes.first()
}

data class ContinueWatchingEntry(
    val catalogTitle: CatalogTitle,
    val activeVideo: VideoItem,
)

data class EditorLookupContext(
    val editedTitle: String = "",
    val editedCategory: MediaCategory? = null,
    val editedSeason: Int? = null,
    val editedEpisode: Int? = null,
    val editedYear: Int? = null,
)

data class CoverCandidate(
    val url: String,
    val sourceLabel: String,
    val titleHint: String = "",
)

data class VideoMetadataDraft(
    val videoUri: String,
    val title: String,
    val category: MediaCategory,
    val synopsis: String = "",
    val studioOrAuthor: String = "",
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val releaseYear: Int? = null,
    val genres: String = "",
    val posterRemoteUrl: String? = null,
    val customFileName: String = "",
    val source: MetadataSource = MetadataSource.LOCAL,
    val confidence: Float = 0f,
    val lockManualEdits: Boolean = true,
    val applyCoverToSeries: Boolean = false,
)

sealed interface MetadataLookupState {
    data object Idle : MetadataLookupState
    data class Resolving(val stage: String) : MetadataLookupState
    data class PreviewReady(
        val candidate: VideoMetadataDraft,
        val note: String,
        val coverCandidates: List<CoverCandidate> = emptyList(),
    ) : MetadataLookupState
    data class Error(val message: String) : MetadataLookupState
}

sealed interface CoverLookupState {
    data object Idle : CoverLookupState
    data class Searching(val stage: String) : CoverLookupState
    data class Ready(val candidates: List<CoverCandidate>, val note: String) : CoverLookupState
    data class Error(val message: String) : CoverLookupState
}

enum class StatsPeriod(val label: String, val daysCount: Int?) {
    TODAY("Hoy", 1),
    WEEK("7D", 7),
    MONTH("30D", 30),
    ALL_TIME("Todo", null),
}

enum class TimeOfDaySlot(val label: String, val rangeLabel: String) {
    MORNING("Mañana", "06–12h"),
    AFTERNOON("Tarde", "12–18h"),
    NIGHT("Noche", "18–00h"),
    LATE_NIGHT("Madrugada", "00–06h"),
}

data class LiveWatchSession(
    val videoUri: String,
    val title: String,
    val category: MediaCategory,
    val speed: Float,
    val sessionWatchedMs: Long,
    val isActivelyPlaying: Boolean,
    val updatedAtMs: Long,
)

data class DailyWatchStat(
    val key: String,
    val dayLabel: String,
    val moviesMs: Long = 0L,
    val seriesMs: Long = 0L,
    val animeMs: Long = 0L,
) {
    val totalMs: Long get() = moviesMs + seriesMs + animeMs
}

data class TimeSlotStat(
    val slot: TimeOfDaySlot,
    val watchedMs: Long,
)

data class TitleWatchStat(
    val videoUri: String,
    val title: String,
    val category: MediaCategory,
    val watchedMs: Long,
    val progressFraction: Float,
    val isCompleted: Boolean,
)

data class WatchStatistics(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val totalWatchTimeMs: Long = 0L,
    val todayWatchTimeMs: Long = 0L,
    val dailyGoalMinutes: Int = 60,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val moviesWatchTimeMs: Long = 0L,
    val seriesWatchTimeMs: Long = 0L,
    val animeWatchTimeMs: Long = 0L,
    val moviesCompletedCount: Int = 0,
    val seriesCompletedCount: Int = 0,
    val animeCompletedCount: Int = 0,
    val completedTitlesCount: Int = 0,
    val watchedTitlesCount: Int = 0,
    val totalLibraryTitlesCount: Int = 0,
    val totalLibraryDurationMs: Long = 0L,
    val weightedAverageSpeed: Float = 1.0f,
    val dailyBreakdown: List<DailyWatchStat> = emptyList(),
    val timeOfDayBreakdown: List<TimeSlotStat> = emptyList(),
    val peakTimeSlot: TimeOfDaySlot? = null,
    val topTitles: List<TitleWatchStat> = emptyList(),
    val liveSession: LiveWatchSession? = null,
)

data class AudioTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val codec: String,
    val channels: Int,
    val isSelected: Boolean,
)

data class SubtitleTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val format: String,
    val isSelected: Boolean,
    val isExternal: Boolean = false,
)

data class VideoChapter(
    val index: Int,
    val title: String,
    val startTimeMs: Long,
    val endTimeMs: Long? = null,
)

enum class AppBackdropMode(
    val label: String,
    val appearanceDesc: String,
    val gradientStartHex: Long,
    val gradientEndHex: Long,
    val isLight: Boolean = false,
    val hasTexture: Boolean = false,
) {
    AMOLED_PURE(
        label = "LED Puro",
        appearanceDesc = "Negro AMOLED absoluto",
        gradientStartHex = 0xFF000000L,
        gradientEndHex = 0xFF080D13L,
        isLight = false,
    ),
    DEEP_SLATE(
        label = "Pizarra Profunda",
        appearanceDesc = "Grafito azulado",
        gradientStartHex = 0xFF080A0EL,
        gradientEndHex = 0xFF1C2028L,
        isLight = false,
    ),
    DYNAMIC_OBSIDIAN(
        label = "Obsidiana Dinámica",
        appearanceDesc = "Negro con azul petróleo",
        gradientStartHex = 0xFF071722L,
        gradientEndHex = 0xFF102D40L,
        isLight = false,
    ),
    CRYSTAL_MIST(
        label = "Niebla de Cristal",
        appearanceDesc = "Blanco frío",
        gradientStartHex = 0xFFEAF2F7L,
        gradientEndHex = 0xFFD7E5EFL,
        isLight = true,
    ),
    DARK_GALAXY(
        label = "Galaxia Oscura",
        appearanceDesc = "Espacio y estrellas",
        gradientStartHex = 0xFF0A0715L,
        gradientEndHex = 0xFF25123BL,
        isLight = false,
        hasTexture = true,
    ),
    NIGHT_OCEAN(
        label = "Océano Nocturno",
        appearanceDesc = "Ondas azuladas",
        gradientStartHex = 0xFF03121BL,
        gradientEndHex = 0xFF0B3445L,
        isLight = false,
        hasTexture = true,
    ),
    MIDNIGHT_FOREST(
        label = "Bosque de Medianoche",
        appearanceDesc = "Paisaje verde oscuro",
        gradientStartHex = 0xFF081610L,
        gradientEndHex = 0xFF193328L,
        isLight = false,
        hasTexture = true,
    ),
    FRACTURED_GRAPHITE(
        label = "Grafito Fracturado",
        appearanceDesc = "Textura de piedra",
        gradientStartHex = 0xFF080A0DL,
        gradientEndHex = 0xFF202832L,
        isLight = false,
        hasTexture = true,
    ),
    CINEMA_HALL(
        label = "Sala Cinematográfica",
        appearanceDesc = "Degradado negro y marrón",
        gradientStartHex = 0xFF120D09L,
        gradientEndHex = 0xFF302013L,
        isLight = false,
    ),
    NIGHT_NEBULA(
        label = "Nebulosa Nocturna",
        appearanceDesc = "Nebulosa violeta y rosa",
        gradientStartHex = 0xFF130A19L,
        gradientEndHex = 0xFF34162EL,
        isLight = false,
        hasTexture = true,
    ),
}

enum class AppThemePolarity(val label: String, val isLight: Boolean) {
    DARK("Oscuro", false),
    LIGHT("Claro", true),
}

enum class GlobalAccentPreset(
    val label: String,
    val moodSubtitle: String,
    val hexArgb: Long,
) {
    GLACIAL_CYAN("Cian", "Frío ártico y vidrio limpio", 0xFF35C5F4L),
    NETFLIX_CRIMSON("Rojo", "Proyector clásico de alto impacto", 0xFFF04452L),
    ELECTRIC_VIOLET("Violeta", "Atmósfera synthwave profunda", 0xFFA855F7L),
    EMERALD_PULSE("Esmeralda", "Bio-luminiscencia equilibrada", 0xFF10B981L),
    AMBER_GOLD("Ámbar", "Calidez analógica de 35 mm", 0xFFFFB020L),
    SAKURA_NEON("Rosa", "Estética espacial luminosa", 0xFFFF4ED8L),
    COBALT_BLUE("Azul", "Precisión eléctrica nocturna", 0xFF438EFFL),
    ABYSSAL_TEAL("Turquesa", "Brillo marino de alto contraste", 0xFF27D5D0L),
    TITANIUM_SILVER("Plata", "Monocromo de aluminio pulido", 0xFFA3B3C5L),
    SUNSET_ORANGE("Naranja", "Destello cálido cinematográfico", 0xFFF07832L),
    DYNAMIC_POSTER("Dinámico", "Extraído de tu título activo", 0xFF35C5F4L),
    CUSTOM_HEX("Código HEX", "Color hexadecimal libre #RRGGBB", 0xFF35C5F4L),
}

enum class DynamicColorHarmonyMode(val label: String, val subtitle: String) {
    ANALOGOUS("Análogo vivo", "Transición sedosa +34° desde el póster"),
    SPLIT_COMPLEMENTARY("Contraste dual", "Complementario dividido +150° cinematográfico"),
    CINEMA_TEMPERATURE("Cálido / Frío", "Contrapunto térmico según tono del póster"),
}

enum class AccentSpecialEffectMode(val label: String, val subtitle: String) {
    NONE("Desactivado", "Superficies limpias sin efectos especiales"),
    DUAL_AURORA("Aurora dual", "Flujo vivo continuo entre acento principal y secundario"),
    ANAMORPHIC_FLARE("Destello anamórfico", "Haz óptico de cine 2K+ en bordes y tarjetas"),
    PRISMATIC_RIPPLE("Onda prismática", "Expansión radial bicolor sincronizada al toque"),
    FULL_SUITE_2K("Suite completa 2K+", "Aurora dual + destello anamórfico + onda prismática"),
}

enum class HapticIntensityLevel(val label: String, val scale: Float) {
    SUBTLE("Sutil", 0.55f),
    BALANCED("Equilibrada", 0.88f),
    CRISP("Nítida", 1.18f),
}

enum class AppFontPreset(val label: String, val sampleTag: String) {
    SPACE_INTER("Space Grotesk + Inter", "Moderno"),
    INTER("Inter", "Limpio"),
    OUTFIT("Outfit", "Geométrico"),
    SPACE_GROTESK("Space Grotesk", "Técnico"),
    JETBRAINS_MONO("JetBrains Mono", "Mono"),
    PLAYFAIR_EDITORIAL("Playfair Display", "Serif Cine"),
    SYNE_FUTURISTIC("Syne Display", "Futurista"),
    BEBAS_CINEMA("Bebas Neue", "Cartelera"),
    NUNITO_ROUNDED("Nunito", "Orgánica"),
}

enum class AppFontWeightPreset(val label: String) {
    LIGHT("Ligero"),
    REGULAR("Normal"),
    MEDIUM("Medio"),
    SEMIBOLD("Seminegrita"),
}

enum class MotionProfile(val label: String) {
    FLUID_120HZ("120 Hz Fluido"),
    REDUCED("Reducido"),
    INSTANT("Instantáneo"),
}

enum class TransitionStyle(val label: String, val subtitle: String) {
    CINEMA_SPRING("Resorte Cinema", "Profundidad orgánica y rebote suave"),
    SILK_SLIDE("Deslizamiento Sedoso", "Desplazamiento lateral limpio sin rebote"),
    CROSSFADE_PURE("Fundido Puro", "Disolvencia cinematográfica minimalista"),
    IRIS_SCALE("Escala Iris", "Apertura con zoom sutil y enfoque"),
}

enum class AnimationCurvePreset(val label: String, val subtitle: String) {
    EASE_OUT("Ease Out", "Entrada ágil y frenado suave"),
    EASE_IN_OUT("Ease In Out", "Aceleración y frenado cinematográfico"),
    SPRING_ORGANIC("Spring suave", "Física elástica fluida a 120 Hz"),
    SPRING_LIGHT("Spring ligera", "Rebote breve y expresivo"),
}

enum class AnimationSpeedPreset(
    val label: String,
    val durationMs: Int,
    val speedScale: Float,
) {
    INSTANT_100("Instantánea", 100, 1.8f),
    FAST_160("Rápida", 160, 1.35f),
    NORMAL_240("Normal", 240, 1.0f),
    SLOW_350("Lenta", 350, 0.72f),
}

enum class PageTransitionType(val label: String, val subtitle: String) {
    SLIDE("Deslizamiento", "Desplazamiento direccional limpio entre páginas"),
    FADE("Fundido", "Disolvencia gradual sin desplazamiento"),
    SCALE("Escala", "Zoom sutil de enfoque al navegar"),
    NONE("Ninguna", "Cambio directo sin transición"),
}

enum class CardSelectionEffect(val label: String, val subtitle: String) {
    GLOW_BORDER("Borde luminoso", "Resalta el contorno con brillo progresivo"),
    SCALE("Escala", "Pulso sutil de tamaño al enfocar o tocar"),
    COLOR_SHIFT("Cambio de color", "Contraste directo de superficie y tinte"),
}

enum class AmbientEffectLevel(val label: String, val multiplier: Float) {
    OFF("Desactivados", 0f),
    SUBTLE("Sutiles", 0.55f),
    INTENSE("Intensos", 1.15f),
}

enum class TactileFeedbackMode(val label: String) {
    VISUAL("Visual"),
    HAPTIC("Vibración"),
    SYNCED("Sincronizado"),
    OFF("Desactivada"),
}

enum class LoadingAnimationStyle(val label: String) {
    CIRCULAR("Circular"),
    LINES("Líneas"),
    SKELETON("Esqueleto"),
    NONE("Ninguna"),
}

enum class WindowOpenStyle(val label: String) {
    FADE("Fundido"),
    SCALE("Escala"),
    SLIDE("Deslizamiento"),
}

enum class VisualThemePreset(
    val numberTag: String,
    val label: String,
    val subtitle: String,
    val materialName: String,
    val isTopFavorite: Boolean,
    val favoriteRank: Int,
    val isPrimaryRecommendation: Boolean,
    val backdropMode: AppBackdropMode,
    val themePolarity: AppThemePolarity,
    val gradientStartHex: Long,
    val gradientEndHex: Long,
    val primaryAccent: GlobalAccentPreset,
    val secondaryAccent: GlobalAccentPreset?,
    val enableDualPalette: Boolean,
    val cardOpacity: Float,
    val blurDp: Int,
    val borderOpacity: Float,
    val borderThicknessDp: Float,
    val shadowIntensity: Float,
    val specularHighlight: Boolean,
    val ambientGlow: Float,
    val haloOnlyOnSelected: Boolean,
    val cornerRadiusDp: Int,
    val fontPreset: AppFontPreset,
    val fontWeightPreset: AppFontWeightPreset,
    val animSpeedPreset: AnimationSpeedPreset,
    val pageTransitionType: PageTransitionType,
    val transitionStyle: TransitionStyle,
    val animationCurve: AnimationCurvePreset,
    val cardSelectionEffect: CardSelectionEffect,
    val ambientEffectLevel: AmbientEffectLevel,
    val windowOpenStyle: WindowOpenStyle,
    val cardDensity: CardDensityMode,
    val heroBannerStyle: HeroBannerStyle,
    val bottomBarStyle: BottomBarStyle,
    val adaptivePolarity: Boolean = false,
) {
    ARCTIC_CRYSTAL(
        numberTag = "01",
        label = "Cristal Ártico",
        subtitle = "Cristal azul frío, reflejos suaves y halos cian",
        materialName = "Cristal translúcido",
        isTopFavorite = true,
        favoriteRank = 1,
        isPrimaryRecommendation = true,
        backdropMode = AppBackdropMode.DYNAMIC_OBSIDIAN,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF071722L,
        gradientEndHex = 0xFF102D40L,
        primaryAccent = GlobalAccentPreset.GLACIAL_CYAN,
        secondaryAccent = GlobalAccentPreset.ELECTRIC_VIOLET,
        enableDualPalette = true,
        cardOpacity = 0.84f,
        blurDp = 18,
        borderOpacity = 0.24f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.40f,
        specularHighlight = true,
        ambientGlow = 0.45f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 20,
        fontPreset = AppFontPreset.SPACE_INTER,
        fontWeightPreset = AppFontWeightPreset.REGULAR,
        animSpeedPreset = AnimationSpeedPreset.NORMAL_240,
        pageTransitionType = PageTransitionType.SLIDE,
        transitionStyle = TransitionStyle.SILK_SLIDE,
        animationCurve = AnimationCurvePreset.EASE_OUT,
        cardSelectionEffect = CardSelectionEffect.GLOW_BORDER,
        ambientEffectLevel = AmbientEffectLevel.SUBTLE,
        windowOpenStyle = WindowOpenStyle.SLIDE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
    ),
    LIQUID_GLASS(
        numberTag = "02",
        label = "Cristal Glass",
        subtitle = "Cristal líquido adaptativo con lente óptica y borde prismático",
        materialName = "Cristal líquido",
        isTopFavorite = true,
        favoriteRank = 2,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.DYNAMIC_OBSIDIAN,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF0A1D2EL,
        gradientEndHex = 0xFF1D3557L,
        primaryAccent = GlobalAccentPreset.GLACIAL_CYAN,
        secondaryAccent = GlobalAccentPreset.ELECTRIC_VIOLET,
        enableDualPalette = true,
        cardOpacity = 0.62f,
        blurDp = 24,
        borderOpacity = 0.36f,
        borderThicknessDp = 1.2f,
        shadowIntensity = 0.28f,
        specularHighlight = true,
        ambientGlow = 0.72f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 24,
        fontPreset = AppFontPreset.INTER,
        fontWeightPreset = AppFontWeightPreset.MEDIUM,
        animSpeedPreset = AnimationSpeedPreset.NORMAL_240,
        pageTransitionType = PageTransitionType.SCALE,
        transitionStyle = TransitionStyle.CINEMA_SPRING,
        animationCurve = AnimationCurvePreset.SPRING_LIGHT,
        cardSelectionEffect = CardSelectionEffect.SCALE,
        ambientEffectLevel = AmbientEffectLevel.INTENSE,
        windowOpenStyle = WindowOpenStyle.SCALE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
        adaptivePolarity = true,
    ),
    CINE_NOIR(
        numberTag = "03",
        label = "Cine Noir",
        subtitle = "Oscuro, sobrio y contraste marcado de sala",
        materialName = "Grafito mate",
        isTopFavorite = true,
        favoriteRank = 3,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.DEEP_SLATE,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF080A0EL,
        gradientEndHex = 0xFF1C2028L,
        primaryAccent = GlobalAccentPreset.NETFLIX_CRIMSON,
        secondaryAccent = GlobalAccentPreset.TITANIUM_SILVER,
        enableDualPalette = false,
        cardOpacity = 0.96f,
        blurDp = 4,
        borderOpacity = 0.14f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.82f,
        specularHighlight = false,
        ambientGlow = 0f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 12,
        fontPreset = AppFontPreset.OUTFIT,
        fontWeightPreset = AppFontWeightPreset.MEDIUM,
        animSpeedPreset = AnimationSpeedPreset.FAST_160,
        pageTransitionType = PageTransitionType.FADE,
        transitionStyle = TransitionStyle.CROSSFADE_PURE,
        animationCurve = AnimationCurvePreset.EASE_IN_OUT,
        cardSelectionEffect = CardSelectionEffect.COLOR_SHIFT,
        ambientEffectLevel = AmbientEffectLevel.OFF,
        windowOpenStyle = WindowOpenStyle.FADE,
        cardDensity = CardDensityMode.COMFORT,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.DOCKED_BAR,
    ),
    DIGITAL_AURORA(
        numberTag = "04",
        label = "Aurora Digital",
        subtitle = "Cian dominante y reflejos violeta armónicos",
        materialName = "Cristal vítreo",
        isTopFavorite = false,
        favoriteRank = 0,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.DYNAMIC_OBSIDIAN,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF071323L,
        gradientEndHex = 0xFF1A1940L,
        primaryAccent = GlobalAccentPreset.GLACIAL_CYAN,
        secondaryAccent = GlobalAccentPreset.ELECTRIC_VIOLET,
        enableDualPalette = true,
        cardOpacity = 0.86f,
        blurDp = 22,
        borderOpacity = 0.26f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.45f,
        specularHighlight = true,
        ambientGlow = 0.90f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 24,
        fontPreset = AppFontPreset.SPACE_GROTESK,
        fontWeightPreset = AppFontWeightPreset.REGULAR,
        animSpeedPreset = AnimationSpeedPreset.NORMAL_240,
        pageTransitionType = PageTransitionType.SLIDE,
        transitionStyle = TransitionStyle.CINEMA_SPRING,
        animationCurve = AnimationCurvePreset.SPRING_ORGANIC,
        cardSelectionEffect = CardSelectionEffect.GLOW_BORDER,
        ambientEffectLevel = AmbientEffectLevel.INTENSE,
        windowOpenStyle = WindowOpenStyle.SCALE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
    ),
    CINEMATIC_AMBER(
        numberTag = "05",
        label = "Ámbar Cinemático",
        subtitle = "Atmósfera cálida dorada de sala de cine",
        materialName = "Cristal bronce",
        isTopFavorite = false,
        favoriteRank = 0,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.CINEMA_HALL,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF120D09L,
        gradientEndHex = 0xFF302013L,
        primaryAccent = GlobalAccentPreset.AMBER_GOLD,
        secondaryAccent = GlobalAccentPreset.SUNSET_ORANGE,
        enableDualPalette = true,
        cardOpacity = 0.90f,
        blurDp = 14,
        borderOpacity = 0.22f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.55f,
        specularHighlight = true,
        ambientGlow = 0.45f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 16,
        fontPreset = AppFontPreset.OUTFIT,
        fontWeightPreset = AppFontWeightPreset.REGULAR,
        animSpeedPreset = AnimationSpeedPreset.SLOW_350,
        pageTransitionType = PageTransitionType.FADE,
        transitionStyle = TransitionStyle.CROSSFADE_PURE,
        animationCurve = AnimationCurvePreset.EASE_IN_OUT,
        cardSelectionEffect = CardSelectionEffect.GLOW_BORDER,
        ambientEffectLevel = AmbientEffectLevel.SUBTLE,
        windowOpenStyle = WindowOpenStyle.FADE,
        cardDensity = CardDensityMode.COMFORT,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
    ),
    VIOLET_NEON(
        numberTag = "06",
        label = "Neón Violeta",
        subtitle = "Futurista, expresivo e iluminación ambiental",
        materialName = "Cristal oscuro",
        isTopFavorite = false,
        favoriteRank = 0,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.DARK_GALAXY,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF0A0715L,
        gradientEndHex = 0xFF25123BL,
        primaryAccent = GlobalAccentPreset.ELECTRIC_VIOLET,
        secondaryAccent = GlobalAccentPreset.SAKURA_NEON,
        enableDualPalette = true,
        cardOpacity = 0.82f,
        blurDp = 20,
        borderOpacity = 0.32f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.58f,
        specularHighlight = true,
        ambientGlow = 1.15f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 22,
        fontPreset = AppFontPreset.SPACE_GROTESK,
        fontWeightPreset = AppFontWeightPreset.MEDIUM,
        animSpeedPreset = AnimationSpeedPreset.NORMAL_240,
        pageTransitionType = PageTransitionType.SCALE,
        transitionStyle = TransitionStyle.IRIS_SCALE,
        animationCurve = AnimationCurvePreset.SPRING_LIGHT,
        cardSelectionEffect = CardSelectionEffect.SCALE,
        ambientEffectLevel = AmbientEffectLevel.INTENSE,
        windowOpenStyle = WindowOpenStyle.SCALE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
    ),
    MATTE_MINIMAL(
        numberTag = "07",
        label = "Minimal Mate",
        subtitle = "Cerámica mate micro-granulada, sombras planas y trazo limpio",
        materialName = "Cerámica mate",
        isTopFavorite = true,
        favoriteRank = 4,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.DEEP_SLATE,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF111820L,
        gradientEndHex = 0xFF202B35L,
        primaryAccent = GlobalAccentPreset.COBALT_BLUE,
        secondaryAccent = GlobalAccentPreset.TITANIUM_SILVER,
        enableDualPalette = false,
        cardOpacity = 1.00f,
        blurDp = 0,
        borderOpacity = 0.18f,
        borderThicknessDp = 1.1f,
        shadowIntensity = 0.34f,
        specularHighlight = false,
        ambientGlow = 0f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 14,
        fontPreset = AppFontPreset.INTER,
        fontWeightPreset = AppFontWeightPreset.REGULAR,
        animSpeedPreset = AnimationSpeedPreset.FAST_160,
        pageTransitionType = PageTransitionType.FADE,
        transitionStyle = TransitionStyle.CROSSFADE_PURE,
        animationCurve = AnimationCurvePreset.EASE_OUT,
        cardSelectionEffect = CardSelectionEffect.COLOR_SHIFT,
        ambientEffectLevel = AmbientEffectLevel.OFF,
        windowOpenStyle = WindowOpenStyle.FADE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.COMPACT,
        bottomBarStyle = BottomBarStyle.DOCKED_BAR,
    ),
    OLED_OBSIDIAN(
        numberTag = "08",
        label = "Obsidiana OLED",
        subtitle = "Negro profundo AMOLED e iluminación selectiva",
        materialName = "Obsidiana",
        isTopFavorite = true,
        favoriteRank = 5,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.AMOLED_PURE,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF000000L,
        gradientEndHex = 0xFF080D13L,
        primaryAccent = GlobalAccentPreset.GLACIAL_CYAN,
        secondaryAccent = GlobalAccentPreset.COBALT_BLUE,
        enableDualPalette = true,
        cardOpacity = 0.94f,
        blurDp = 8,
        borderOpacity = 0.16f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.65f,
        specularHighlight = false,
        ambientGlow = 0.55f,
        haloOnlyOnSelected = true,
        cornerRadiusDp = 18,
        fontPreset = AppFontPreset.INTER,
        fontWeightPreset = AppFontWeightPreset.REGULAR,
        animSpeedPreset = AnimationSpeedPreset.FAST_160,
        pageTransitionType = PageTransitionType.SLIDE,
        transitionStyle = TransitionStyle.SILK_SLIDE,
        animationCurve = AnimationCurvePreset.EASE_OUT,
        cardSelectionEffect = CardSelectionEffect.GLOW_BORDER,
        ambientEffectLevel = AmbientEffectLevel.SUBTLE,
        windowOpenStyle = WindowOpenStyle.SLIDE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
    ),
    CLEAR_CRYSTAL(
        numberTag = "09",
        label = "Claro Cristal",
        subtitle = "Superficies blancas luminosas y reflejos suaves",
        materialName = "Vidrio esmerilado claro",
        isTopFavorite = false,
        favoriteRank = 0,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.CRYSTAL_MIST,
        themePolarity = AppThemePolarity.LIGHT,
        gradientStartHex = 0xFFEAF2F7L,
        gradientEndHex = 0xFFD7E5EFL,
        primaryAccent = GlobalAccentPreset.GLACIAL_CYAN,
        secondaryAccent = GlobalAccentPreset.COBALT_BLUE,
        enableDualPalette = true,
        cardOpacity = 0.72f,
        blurDp = 18,
        borderOpacity = 0.28f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.24f,
        specularHighlight = true,
        ambientGlow = 0.42f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 20,
        fontPreset = AppFontPreset.INTER,
        fontWeightPreset = AppFontWeightPreset.REGULAR,
        animSpeedPreset = AnimationSpeedPreset.NORMAL_240,
        pageTransitionType = PageTransitionType.SLIDE,
        transitionStyle = TransitionStyle.SILK_SLIDE,
        animationCurve = AnimationCurvePreset.EASE_OUT,
        cardSelectionEffect = CardSelectionEffect.GLOW_BORDER,
        ambientEffectLevel = AmbientEffectLevel.SUBTLE,
        windowOpenStyle = WindowOpenStyle.SLIDE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
    ),
    DEEP_OCEAN(
        numberTag = "10",
        label = "Océano Profundo",
        subtitle = "Tonos marinos, reflejos acuáticos y calma profunda",
        materialName = "Vidrio marino",
        isTopFavorite = false,
        favoriteRank = 0,
        isPrimaryRecommendation = false,
        backdropMode = AppBackdropMode.NIGHT_OCEAN,
        themePolarity = AppThemePolarity.DARK,
        gradientStartHex = 0xFF03121BL,
        gradientEndHex = 0xFF0B3445L,
        primaryAccent = GlobalAccentPreset.ABYSSAL_TEAL,
        secondaryAccent = GlobalAccentPreset.GLACIAL_CYAN,
        enableDualPalette = true,
        cardOpacity = 0.85f,
        blurDp = 20,
        borderOpacity = 0.22f,
        borderThicknessDp = 1.0f,
        shadowIntensity = 0.45f,
        specularHighlight = true,
        ambientGlow = 0.70f,
        haloOnlyOnSelected = false,
        cornerRadiusDp = 22,
        fontPreset = AppFontPreset.INTER,
        fontWeightPreset = AppFontWeightPreset.REGULAR,
        animSpeedPreset = AnimationSpeedPreset.NORMAL_240,
        pageTransitionType = PageTransitionType.SLIDE,
        transitionStyle = TransitionStyle.SILK_SLIDE,
        animationCurve = AnimationCurvePreset.EASE_OUT,
        cardSelectionEffect = CardSelectionEffect.SCALE,
        ambientEffectLevel = AmbientEffectLevel.SUBTLE,
        windowOpenStyle = WindowOpenStyle.SLIDE,
        cardDensity = CardDensityMode.BALANCED,
        heroBannerStyle = HeroBannerStyle.IMMERSIVE,
        bottomBarStyle = BottomBarStyle.FLOATING_PILL,
    );

    companion object {
        val topFavorites: List<VisualThemePreset> by lazy {
            entries.filter { it.isTopFavorite }.sortedBy { it.favoriteRank }
        }
    }
}

enum class HeroBannerStyle(val label: String) {
    IMMERSIVE("Inmersivo"),
    COMPACT("Compacto"),
    HIDDEN("Oculto"),
}

enum class BottomBarStyle(val label: String) {
    FLOATING_PILL("Cápsula Flotante"),
    DOCKED_BAR("Barra Acoplada"),
}

enum class CardDensityMode(
    val label: String,
    val gridSpacingDp: Int,
) {
    COMPACT("Compacta", 8),
    BALANCED("Equilibrada", 12),
    COMFORT("Amplia", 16),
}

enum class RenderQualityProfile(
    val label: String,
    val subtitle: String,
) {
    AUTO("Automático", "Adapta calidad y animaciones al hardware; habilita Auto térmico"),
    HIGH("Alto", "Texturas 2K, desenfoque completo y animaciones elegantes a 120 Hz"),
    MEDIUM("Medio", "Balance de rendimiento y batería: texturas 1080p y animaciones ágiles"),
    LOW("Bajo", "Máximo ahorro de batería y CPU/GPU: texturas 720p y movimiento mínimo"),
}

enum class AnimationExtravaganceLevel(
    val label: String,
    val subtitle: String,
) {
    MINIMAL("Mínima", "Cambios directos sin deformaciones ni brillos continuos"),
    SUBTLE("Sutil", "Micro-transiciones limpias de bajo consumo GPU"),
    ELEGANT("Elegante", "Resortes fluidos, píldoras centradas y tarjetas escalonadas"),
    EXTRAVAGANT("Extravagante", "Cápsula líquida, paralaje Hero, barrido especular, odómetros y blur vivo"),
}

enum class ResourcePowerMode(
    val label: String,
    val subtitle: String,
    val maxThumbnailPermits: Int,
) {
    HIGH_PERFORMANCE("Alto Rendimiento", "Máxima fluidez 120 Hz, shaders GPU plenos, 4 hilos y búfer prioritario", 4),
    BALANCED("Equilibrado", "Balance óptimo entre fluidez 120 Hz, RAM y consumo energético", 2),
    BATTERY_SAVER("Ahorro de Batería", "Fuerza 60 Hz, atenúa GPU, limita búfer 4K, pausa extracción y usa 1 hilo", 1),
}

enum class ThumbnailQualityMode(
    val label: String,
    val maxWidthPx: Int,
    val jpegQuality: Int,
) {
    ECO_480P("Eco 480p", 480, 76),
    STANDARD_720P("Estándar 720p", 720, 84),
    HIGH_960P("Alta 1080p", 1080, 90),
    ULTRA_1440P("Ultra 2K (1440p)", 1440, 93),
    NATIVE_2160P("Máxima >2K (2160p+)", 2160, 96),
}

enum class BufferProfile(
    val label: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val startPlayMs: Int,
    val rebufferMs: Int,
    val prioritizeTimeOverSize: Boolean,
    val estimatedRamLabel: String,
) {
    LOW_RAM("Bajo consumo RAM", 6_000, 16_000, 1_000, 2_000, false, "~60 MB"),
    BALANCED("Equilibrado", 15_000, 45_000, 1_800, 3_500, false, "~130 MB"),
    CINEMA_4K("Cine 4K Máximo", 30_000, 90_000, 2_500, 5_000, true, "~280 MB"),
}

enum class RefreshRatePolicy(val label: String) {
    MAX_120HZ("Máximo 120 Hz"),
    BATTERY_60HZ("Ahorro 60 Hz"),
    SYSTEM_AUTO("Nativo"),
}

enum class SeekPrecisionMode(val label: String, val subtitle: String) {
    FAST_KEYFRAME("Cuadro clave rápido", "Búsqueda instantánea al keyframe más cercano (mínimo pico CPU en 4K/AV1)"),
    EXACT_FRAME("Precisión exacta", "Posición exacta cuadro a cuadro (mayor uso de CPU al arrastrar)"),
}

enum class FrameRateMatchMode(val label: String, val subtitle: String) {
    OFF("Fijo según perfil", "Conserva la frecuencia de pantalla seleccionada sin cambios al reproducir"),
    SEAMLESS_ONLY("Adaptativo fluido", "Ajusta los Hz al flujo del video (24/60 fps) sin parpadeo en paneles LTPO"),
}

enum class PlayerOrientationMode(val label: String) {
    AUTO_BY_VIDEO("Según video"),
    AUTO_SENSOR("Sensor"),
    LANDSCAPE_LOCK("Horizontal"),
    PORTRAIT_LOCK("Vertical"),
}

enum class ResumePolicy(val label: String) {
    CONTINUE_WHERE_LEFT("Continuar"),
    ALWAYS_START("Desde el inicio"),
}

data class SystemDiagnosticsReport(
    val checkedAtMs: Long = 0L,
    val totalFolders: Int = 0,
    val accessibleFolders: Int = 0,
    val writableFolders: Int = 0,
    val revokedFolders: Int = 0,
    val hardwareVideoDecoderCount: Int = 0,
    val ffmpegExtensionReady: Boolean = true,
    val cacheFilesCount: Int = 0,
    val cacheBytes: Long = 0L,
    val coilCacheFilesCount: Int = 0,
    val coilCacheBytes: Long = 0L,
    val tempCacheFilesCount: Int = 0,
    val tempCacheBytes: Long = 0L,
    val metadataCacheEntries: Int = 0,
    val errorLogBytes: Long = 0L,
    val orphanedCacheFilesRemoved: Int = 0,
    val corruptedThumbnailsRemoved: Int = 0,
    val repairedDbThumbnailRefs: Int = 0,
    val resetProvidersCount: Int = 0,
    val autoHealActionsApplied: List<String> = emptyList(),
    val lastAutoHealAtMs: Long = 0L,
    val summaryMessage: String = "Pulsa comprobar para auditar almacenamiento, códecs y caché.",
) {
    val totalCacheBytes: Long
        get() = cacheBytes + coilCacheBytes + tempCacheBytes + errorLogBytes
}

data class UserPlayerSettings(
    // 1. Apariencia y Estilos Visuales
    val activeVisualPreset: VisualThemePreset = VisualThemePreset.ARCTIC_CRYSTAL,
    val lockThemePolarityOnPreset: Boolean = false,
    val lockAccentOnPreset: Boolean = false,
    val lockMotionOnPreset: Boolean = false,

    // Fondo y color de acento
    val themePolarity: AppThemePolarity = AppThemePolarity.DARK,
    val backdropMode: AppBackdropMode = AppBackdropMode.DYNAMIC_OBSIDIAN,
    val backdropIntensity: Float = 0.68f, // 0f..1f (controla textura >2K y capa oscura/intensidad)
    val accentPreset: GlobalAccentPreset = GlobalAccentPreset.GLACIAL_CYAN,
    val enableDualPalette: Boolean = true,
    val secondaryAccentPreset: GlobalAccentPreset? = GlobalAccentPreset.ELECTRIC_VIOLET,
    val customPrimaryAccentHex: String = "#35C5F4",
    val customSecondaryAccentHex: String = "#A855F7",
    val recentCustomHexColors: List<String> = listOf("#35C5F4", "#A855F7", "#F04452", "#10B981", "#FFB020", "#FF4ED8"),
    val dynamicHarmonyMode: DynamicColorHarmonyMode = DynamicColorHarmonyMode.SPLIT_COMPLEMENTARY,
    val enableDualAliveFlow: Boolean = true,
    val accentSpecialEffectMode: AccentSpecialEffectMode = AccentSpecialEffectMode.FULL_SUITE_2K,

    // Material de cristal y halo ambiental
    val glassCardOpacity: Float = 0.84f,
    val glassBlurDp: Int = 18,
    val glassBlurIntensity: Float = 1.0f,
    val showGlassSpecularHighlight: Boolean = true,
    val glassSpecularIntensity: Float = 0.65f,
    val glassBorderOpacity: Float = 0.24f,
    val glassBorderWidthDp: Float = 1.0f,
    val glassShadowIntensity: Float = 0.40f,
    val ambientGlowIntensity: Float = 0.45f,
    val haloOnlyOnSelected: Boolean = false,
    val liquidGlassIntensity: Float = 0.78f,
    val matteIntensity: Float = 0.68f,

    // Curvatura y geometría
    val posterCornerRadiusDp: Int = 20,
    val cardCornerRadiusDp: Int = 20,
    val buttonCornerRadiusDp: Int = 14,
    val windowCornerRadiusDp: Int = 22,
    val controlCornerRadiusDp: Int = 12,

    // Tipografía
    val fontPreset: AppFontPreset = AppFontPreset.SPACE_INTER,
    val fontWeightPreset: AppFontWeightPreset = AppFontWeightPreset.REGULAR,
    val uiTextScale: Float = 1.0f,

    // Animaciones y transiciones independientes
    val motionProfile: MotionProfile = MotionProfile.FLUID_120HZ,
    val reduceMotion: Boolean = false,
    val animationSpeedPreset: AnimationSpeedPreset = AnimationSpeedPreset.NORMAL_240,
    val animationSpeedScale: Float = 1.0f,
    val pageTransitionType: PageTransitionType = PageTransitionType.SLIDE,
    val transitionStyle: TransitionStyle = TransitionStyle.SILK_SLIDE,
    val animationCurve: AnimationCurvePreset = AnimationCurvePreset.EASE_OUT,
    val cardSelectionEffect: CardSelectionEffect = CardSelectionEffect.GLOW_BORDER,
    val ambientEffectLevel: AmbientEffectLevel = AmbientEffectLevel.SUBTLE,
    val tactileFeedbackMode: TactileFeedbackMode = TactileFeedbackMode.SYNCED,
    val hapticIntensityLevel: HapticIntensityLevel = HapticIntensityLevel.BALANCED,
    val loadingAnimationStyle: LoadingAnimationStyle = LoadingAnimationStyle.CIRCULAR,
    val windowOpenStyle: WindowOpenStyle = WindowOpenStyle.SLIDE,

    // 2. Diseño de Interfaz y Pantalla
    val heroBannerStyle: HeroBannerStyle = HeroBannerStyle.IMMERSIVE,
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.FLOATING_PILL,
    val cardDensity: CardDensityMode = CardDensityMode.BALANCED,
    val gridColumnOverride: Int = 0, // 0 = Auto
    val showPosterProgressBars: Boolean = true,
    val showPosterBadges: Boolean = true,
    val refreshRatePolicy: RefreshRatePolicy = RefreshRatePolicy.MAX_120HZ,
    val frameRateMatchMode: FrameRateMatchMode = FrameRateMatchMode.SEAMLESS_ONLY,

    // 3. Motor de Video, Renderizado y Recursos
    val renderQualityProfile: RenderQualityProfile = RenderQualityProfile.AUTO,
    val enableMaxRenderMode: Boolean = false,
    val enableAutoThermal: Boolean = true,
    val enableIconQualityEnhancement: Boolean = false,
    val enableGpuShaders: Boolean = true,
    val animationExtravagance: AnimationExtravaganceLevel = AnimationExtravaganceLevel.ELEGANT,
    val resourcePowerMode: ResourcePowerMode = ResourcePowerMode.BALANCED,
    val decoderPreference: DecoderPreference = DecoderPreference.AUTO_HARDWARE_FIRST,
    val enableSoftwareDecoderFallback: Boolean = true,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val seekPrecisionMode: SeekPrecisionMode = SeekPrecisionMode.FAST_KEYFRAME,
    val enableVideoTunneling: Boolean = false,
    val enableAudioOffload: Boolean = false,
    val thumbnailQualityMode: ThumbnailQualityMode = ThumbnailQualityMode.ULTRA_1440P,

    // 4. Comportamiento del Reproductor y Gestos
    val seekStepSeconds: Int = 10,
    val enableDoubleTapSeek: Boolean = true,
    val enableCenterDoubleTapPlayPause: Boolean = true,
    val enableHoldSpeedGesture: Boolean = true,
    val holdSpeedMultiplier: Float = 2.0f,
    val enablePinchToZoom: Boolean = true,
    val enableBrightnessGesture: Boolean = true,
    val enableVolumeGesture: Boolean = true,
    val enableSeekDragGesture: Boolean = true,
    val seekGestureSensitivity: Float = 1.0f,
    val enableGestureEdgeGuard: Boolean = true,
    val enablePlayerHaptics: Boolean = true,
    val hudAutoHideMs: Long = 3500L,
    val orientationMode: PlayerOrientationMode = PlayerOrientationMode.LANDSCAPE_LOCK,
    val resumePolicy: ResumePolicy = ResumePolicy.CONTINUE_WHERE_LEFT,
    val defaultAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val rememberLastBrightness: Boolean = true,
    val savedPlayerBrightness: Float = -1f,
    val requireLongPressToUnlock: Boolean = true,
    val autoHideLockPill: Boolean = true,
    val useGlobalAccentInPlayer: Boolean = true,
    val autoPlayNextEpisode: Boolean = true,
    val rememberSpeedPerVideo: Boolean = true,
    val autoEnterPipOnLeave: Boolean = true,
    val allowBackgroundAudioPlayback: Boolean = true,
    val secureScreenInPrivateVault: Boolean = true,
    val defaultSpeed: Float = 1.0f,
    val subtitleTextScale: Float = 1.0f,
    val subtitleBackdropOpacity: Float = 0.58f,
    val subtitleStylePreset: SubtitleStylePreset = SubtitleStylePreset.CINEMA_CLASSIC,
    val subtitleColorPreset: SubtitleColorPreset = SubtitleColorPreset.PURE_WHITE,
    val subtitleFontStyle: SubtitleFontStyle = SubtitleFontStyle.MODERN_SANS,
    val subtitleBackgroundMode: SubtitleBackgroundMode = SubtitleBackgroundMode.DARK_BOX,
    val subtitleEdgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.SHADOW_SOFT,
    val subtitleVerticalPosition: SubtitleVerticalPosition = SubtitleVerticalPosition.BOTTOM,
    val subtitleBottomMarginDp: Int = 24,
    val subtitleDualLineMode: Boolean = false,
    val audioChannelMixMode: AudioChannelMixMode = AudioChannelMixMode.ORIGINAL,
    val audioDialogueBoost: Boolean = false,
    val audioNightModeDrc: Boolean = false,
    val preferHdrSurfaceView: Boolean = true,
    val offlineSubtitleSourceLang: OfflineSubtitleLanguage = OfflineSubtitleLanguage.JAPANESE,
    val offlineSubtitleTargetLang: OfflineSubtitleLanguage = OfflineSubtitleLanguage.SPANISH,
    val dailyGoalMinutes: Int = 60,

    // 5. Biblioteca e IA de Metadatos
    val enableDemoVideo: Boolean = true,
    val defaultCatalogSort: SortOption = SortOption.RECENT,
    val scanMediaStoreVideos: Boolean = true,
    val minVideoDurationSeconds: Int = 0,
    val autoScanOnLaunch: Boolean = true,
    val geminiApiKey: String = "",
    val geminiModelId: String = GeminiFreeModel.FLASH_LITE_35.modelId,
    val aiMetadataMode: AiMetadataMode = AiMetadataMode.AUTO_SMART,
    val enableVisualFrameFallback: Boolean = true,
    val enableAniListSource: Boolean = true,
    val enableJikanSource: Boolean = true,
    val enableTvMazeSource: Boolean = true,
    val enableOpenMovieSource: Boolean = true,
    val enableWikipediaEsSource: Boolean = true,
    val metadataLanguagePreference: MetadataLanguagePreference = MetadataLanguagePreference.SPANISH_FIRST,
    val metadataMinConfidence: Float = 0.70f,
    val metadataNetworkProfile: MetadataNetworkProfile = MetadataNetworkProfile.BALANCED,
    val maxAiCallsPerBatch: Int = 15, // 0 = Sin límite
    val protectEditedMetadata: Boolean = true,
    val syncNfoSidecarFiles: Boolean = true,
    val autoIdentifyOnScan: Boolean = false,

    // 6. Sistema, Caché y Autorización de Errores
    val maxThumbnailCacheMb: Int = 250, // 0 = Ilimitado
    val pauseThumbnailsDuringPlayback: Boolean = true,
    val errorLoggingAuthorized: Boolean = true,
    val autoSelfHealEnabled: Boolean = true,

    // 7. Bóveda Secreta & Easter Eggs
    val unlockedEasterEggs: Map<EasterEggId, Long> = emptyMap(),
    val easterEggProjector35mm: Boolean = false,
    val easterEggDirectorsCutHud: Boolean = false,
    val easterEggHomeFilter: EasterEggHomeFilter = EasterEggHomeFilter.NONE,
    val easterEggPrismOverdrive: Boolean = false,
)
