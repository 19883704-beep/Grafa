package com.example.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.diagnostics.CacheLayerBreakdown
import com.example.core.diagnostics.DiagnosticErrorEntry
import com.example.core.diagnostics.DiagnosticsErrorStore
import com.example.core.model.AccentSpecialEffectMode
import com.example.core.model.AiMetadataMode
import com.example.core.model.AmbientEffectLevel
import com.example.core.model.AnimationCurvePreset
import com.example.core.model.AnimationExtravaganceLevel
import com.example.core.model.AnimationSpeedPreset
import com.example.core.model.AppBackdropMode
import com.example.core.model.AppFontPreset
import com.example.core.model.AppFontWeightPreset
import com.example.core.model.AppThemePolarity
import com.example.core.model.BottomBarStyle
import com.example.core.model.BufferProfile
import com.example.core.model.CardDensityMode
import com.example.core.model.CardSelectionEffect
import com.example.core.model.CatalogTitle
import com.example.core.model.ContinueWatchingEntry
import com.example.core.model.CoverLookupState
import com.example.core.model.DecoderPreference
import com.example.core.model.DeviceLiveTelemetry
import com.example.core.model.DynamicColorHarmonyMode
import com.example.core.model.EasterEggHomeFilter
import com.example.core.model.EasterEggId
import com.example.core.model.EasterEggTerminalParser
import com.example.core.model.EditorLookupContext
import com.example.core.model.FrameRateMatchMode
import com.example.core.model.GlobalAccentPreset
import com.example.core.model.HapticIntensityLevel
import com.example.core.model.HeroBannerStyle
import com.example.core.model.LibraryTab
import com.example.core.model.LinkedFolder
import com.example.core.model.LoadingAnimationStyle
import com.example.core.model.MediaCategory
import com.example.core.model.MetadataLanguagePreference
import com.example.core.model.MetadataLookupState
import com.example.core.model.MetadataNetworkProfile
import com.example.core.model.MotionProfile
import com.example.core.model.PageTransitionType
import com.example.core.model.PlayerOrientationMode
import com.example.core.model.RefreshRatePolicy
import com.example.core.model.RenderQualityProfile
import com.example.core.model.ResolvedPlayerSettings
import com.example.core.model.ResourcePowerMode
import com.example.core.model.ResumePolicy
import com.example.core.model.SeekPrecisionMode
import com.example.core.model.SeriesGroup
import com.example.core.model.SortOption
import com.example.core.model.StatsPeriod
import com.example.core.model.SystemDiagnosticsReport
import com.example.core.model.TactileFeedbackMode
import com.example.core.model.TerminalCommandResult
import com.example.core.model.ThumbnailQualityMode
import com.example.core.model.TransitionStyle
import com.example.core.model.UserPlayerSettings
import com.example.core.model.VideoAspectMode
import com.example.core.model.VideoItem
import com.example.core.model.VideoMetadataDraft
import com.example.core.model.VisualThemePreset
import com.example.core.model.WatchStatistics
import com.example.core.model.WindowOpenStyle
import com.example.core.sandbox.SandboxDiagnostic
import com.example.core.sandbox.SandboxId
import com.example.core.sandbox.SandboxResult
import com.example.core.sandbox.SandboxSupervisor
import com.example.core.util.CatalogGrouper
import com.example.core.util.FormatUtils
import com.example.data.local.PreferencesDataStore
import com.example.data.repository.MediaLibraryRepository
import com.example.sandbox.metadata.ProviderHealthSnapshot
import com.example.sandbox.storage.FolderScannerSandbox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class SettingsSubpage(val title: String) {
    HUB("Ajustes"),
    APPEARANCE("Apariencia y estilos"),
    LAYOUT_DISPLAY("Diseño y pantalla"),
    ENGINE_RESOURCES("Motor y rendimiento"),
    PLAYER_BEHAVIOR("Reproductor y gestos"),
    LIBRARY_METADATA("Biblioteca e IA"),
    SYSTEM_CACHE("Sistema y caché"),
    PRIVATE_VAULT("Bóveda Privada"),
    SECRET_VAULT("Bóveda Secreta"),
}

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.HOME,
    val settingsSubpage: SettingsSubpage = SettingsSubpage.HUB,
    val statsPeriod: StatsPeriod = StatsPeriod.WEEK,
    val homeCategoryFilter: MediaCategory = MediaCategory.ALL,
    val homeSearchQuery: String = "",
    val isHomeSearchActive: Boolean = false,
    val allVideos: List<VideoItem> = emptyList(),
    val catalogTitles: List<CatalogTitle> = emptyList(),
    val continueWatching: List<ContinueWatchingEntry> = emptyList(),
    val seriesGroups: List<SeriesGroup> = emptyList(),
    val selectedCatalogTitle: CatalogTitle? = null,
    val linkedFolders: List<LinkedFolder> = emptyList(),
    val watchStatistics: WatchStatistics = WatchStatistics(),
    val settings: UserPlayerSettings = UserPlayerSettings(),
    val resolvedSettings: ResolvedPlayerSettings = ResolvedPlayerSettings(),
    val liveTelemetry: DeviceLiveTelemetry? = null,
    val sandboxDiagnostics: Map<SandboxId, SandboxDiagnostic> = emptyMap(),
    val errorEntries: List<DiagnosticErrorEntry> = emptyList(),
    val diagnosticsReport: SystemDiagnosticsReport = SystemDiagnosticsReport(),
    val isRunningDiagnostics: Boolean = false,
    val thumbnailCacheFiles: Int = 0,
    val thumbnailCacheBytes: Long = 0L,
    val isScanning: Boolean = false,
    val statusBanner: String? = null,
    val statusBannerId: Long = 0L,
    val isTestingGemini: Boolean = false,
    val geminiTestStatus: String? = null,
    val isBatchIdentifying: Boolean = false,
    val batchIdentifyStatus: String? = null,
    val metadataProviders: List<ProviderHealthSnapshot> = emptyList(),
    val metadataCacheEntries: Int = 0,
    val editingVideo: VideoItem? = null,
    val editingHasSafWrite: Boolean = false,
    val editingSeriesEpisodeCount: Int = 1,
    val metadataLookupState: MetadataLookupState = MetadataLookupState.Idle,
    val coverLookupState: CoverLookupState = CoverLookupState.Idle,
    val isCineOracleOpen: Boolean = false,
    val cineOracleCandidates: List<CatalogTitle> = emptyList(),
    val cineOracleWinner: CatalogTitle? = null,
    val cineOracleSpinId: Long = 0L,
    val showCinephilePassport: Boolean = false,
    val privateVaultVideos: List<VideoItem> = emptyList(),
    val isPrivateVaultUnlocked: Boolean = false,
    val geminiKeyInvalidated: Boolean = false,
)

private data class LibraryControlState(
    val tab: LibraryTab = LibraryTab.HOME,
    val settingsSubpage: SettingsSubpage = SettingsSubpage.HUB,
    val statsPeriod: StatsPeriod = StatsPeriod.WEEK,
    val homeCategoryFilter: MediaCategory = MediaCategory.ALL,
    val homeSearchQuery: String = "",
    val isHomeSearchActive: Boolean = false,
    val selectedTitleGroupKey: String? = null,
    val isScanning: Boolean = false,
    val statusBanner: String? = null,
    val statusBannerId: Long = 0L,
    val cacheFiles: Int = 0,
    val cacheBytes: Long = 0L,
    val diagnosticsReport: SystemDiagnosticsReport = SystemDiagnosticsReport(),
    val isRunningDiagnostics: Boolean = false,
    val isTestingGemini: Boolean = false,
    val geminiTestStatus: String? = null,
    val isBatchIdentifying: Boolean = false,
    val batchIdentifyStatus: String? = null,
    val metadataProviders: List<ProviderHealthSnapshot> = emptyList(),
    val metadataCacheEntries: Int = 0,
    val editingVideo: VideoItem? = null,
    val editingHasSafWrite: Boolean = false,
    val metadataLookupState: MetadataLookupState = MetadataLookupState.Idle,
    val coverLookupState: CoverLookupState = CoverLookupState.Idle,
    val isCineOracleOpen: Boolean = false,
    val cineOracleCandidates: List<CatalogTitle> = emptyList(),
    val cineOracleWinner: CatalogTitle? = null,
    val cineOracleSpinId: Long = 0L,
    val showCinephilePassport: Boolean = false,
    val isPrivateVaultUnlocked: Boolean = false,
)

class LibraryViewModel(
    private val repository: MediaLibraryRepository,
    private val preferences: PreferencesDataStore,
    private val supervisor: SandboxSupervisor,
    private val telemetryFlow: StateFlow<DeviceLiveTelemetry>? = null,
    private val isSystemReduceAnimations: () -> Boolean = { false },
    private val cacheRootDir: File? = null,
    private val errorStore: DiagnosticsErrorStore? = null,
) : ViewModel() {

    private val controlState = MutableStateFlow(LibraryControlState())
    private var statsBadgeTapCount = 0
    private var lastStatsBadgeTapMs = 0L
    private var systemModulesTapCount = 0
    private var lastSystemModulesTapMs = 0L
    private var lastShakeTriggeredMs = 0L
    private val statsPeriodFlow = controlState
        .map { it.statsPeriod }
        .distinctUntilChanged()
    private val effectiveTelemetryFlow = telemetryFlow ?: flowOf<DeviceLiveTelemetry?>(null)
    private val resolvedSettingsFlow = if (telemetryFlow != null) {
        preferences.observeResolvedSettings(
            telemetryFlow = telemetryFlow,
            isSystemReduceAnimations = isSystemReduceAnimations,
        )
    } else {
        preferences.resolvedSettings
    }
    private val dailyGoalMinutesFlow = resolvedSettingsFlow
        .map { it.effective.dailyGoalMinutes }
        .distinctUntilChanged()

    private val dataSourcesFlow = combine(
        repository.videos,
        repository.linkedFolders,
        repository.observeWatchStatistics(statsPeriodFlow, dailyGoalMinutesFlow),
    ) { videos, folders, stats ->
        Triple(videos, folders, stats)
    }

    private val diagnosticsBundleFlow = combine(
        supervisor.diagnostics,
        supervisor.errorEntries,
        preferences.geminiKeyInvalidated,
    ) { diagnostics, errors, keyInvalidated ->
        Triple(diagnostics, errors, keyInvalidated)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        dataSourcesFlow,
        resolvedSettingsFlow,
        effectiveTelemetryFlow,
        diagnosticsBundleFlow,
        controlState,
    ) { (videos, folders, stats), resolved, telemetry, (diagnostics, errorEntries, geminiKeyInvalidated), controls ->
        val effective = resolved.effective
        val publicVideos = videos.filter { !it.isPrivateVault }
        val vaultVideos = videos
            .filter { it.isPrivateVault }
            .sortedByDescending { maxOf(it.lastPlayedAt, it.dateAddedMs) }

        val minDurationMs = effective.minVideoDurationSeconds.toLong() * 1000L
        val filteredVideos = if (minDurationMs > 0L) {
            publicVideos.filter {
                it.durationMs == 0L ||
                    it.durationMs >= minDurationMs ||
                    it.isPinnedDirectPick ||
                    it.folderUri == FolderScannerSandbox.DEMO_FOLDER_URI
            }
        } else {
            publicVideos
        }

        val sortedHomeVideos = sortVideos(filteredVideos, effective.defaultCatalogSort)
        val seriesCandidates = filteredVideos.filter {
            it.inferredCategory == MediaCategory.SERIES || it.inferredCategory == MediaCategory.ANIME
        }
        val groupedSeries = CatalogGrouper.buildSeriesGroups(seriesCandidates)
        val rawCatalogTitles = CatalogGrouper.buildCatalogTitles(filteredVideos)
        val sortedCatalogTitles = sortCatalogTitles(rawCatalogTitles, effective.defaultCatalogSort)
        val continueList = CatalogGrouper.buildContinueWatching(rawCatalogTitles)
        val activeCatalogTitle = controls.selectedTitleGroupKey?.let { key ->
            sortedCatalogTitles.firstOrNull { it.groupKey == key }
        }
        val editingEpisodeCount = controls.editingVideo?.let { editing ->
            sortedCatalogTitles.firstOrNull { group ->
                group.episodes.any { it.uri == editing.uri }
            }?.episodes?.size ?: 1
        } ?: 1

        LibraryUiState(
            selectedTab = controls.tab,
            settingsSubpage = controls.settingsSubpage,
            statsPeriod = controls.statsPeriod,
            homeCategoryFilter = controls.homeCategoryFilter,
            homeSearchQuery = controls.homeSearchQuery,
            isHomeSearchActive = controls.isHomeSearchActive,
            allVideos = sortedHomeVideos,
            catalogTitles = sortedCatalogTitles,
            continueWatching = continueList,
            seriesGroups = groupedSeries,
            selectedCatalogTitle = activeCatalogTitle,
            linkedFolders = folders,
            watchStatistics = stats,
            settings = effective,
            resolvedSettings = resolved,
            liveTelemetry = telemetry,
            sandboxDiagnostics = diagnostics,
            errorEntries = errorEntries,
            diagnosticsReport = controls.diagnosticsReport,
            isRunningDiagnostics = controls.isRunningDiagnostics,
            thumbnailCacheFiles = controls.cacheFiles,
            thumbnailCacheBytes = controls.cacheBytes,
            isScanning = controls.isScanning,
            statusBanner = controls.statusBanner,
            statusBannerId = controls.statusBannerId,
            isTestingGemini = controls.isTestingGemini,
            geminiTestStatus = controls.geminiTestStatus,
            isBatchIdentifying = controls.isBatchIdentifying,
            batchIdentifyStatus = controls.batchIdentifyStatus,
            metadataProviders = controls.metadataProviders,
            metadataCacheEntries = controls.metadataCacheEntries,
            editingVideo = controls.editingVideo,
            editingHasSafWrite = controls.editingHasSafWrite,
            editingSeriesEpisodeCount = editingEpisodeCount,
            metadataLookupState = controls.metadataLookupState,
            coverLookupState = controls.coverLookupState,
            isCineOracleOpen = controls.isCineOracleOpen,
            cineOracleCandidates = controls.cineOracleCandidates,
            cineOracleWinner = controls.cineOracleWinner,
            cineOracleSpinId = controls.cineOracleSpinId,
            showCinephilePassport = controls.showCinephilePassport,
            privateVaultVideos = vaultVideos,
            isPrivateVaultUnlocked = controls.isPrivateVaultUnlocked,
            geminiKeyInvalidated = geminiKeyInvalidated,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState(),
    )

    init {
        viewModelScope.launch {
            val initialSettings = preferences.settings.first()
            repository.syncBundledDemoState(initialSettings.enableDemoVideo, initialSettings)
            if (initialSettings.autoScanOnLaunch) {
                rescanAll()
            } else {
                refreshCacheMetrics()
            }
        }
    }

    private fun sortVideos(videos: List<VideoItem>, sort: SortOption): List<VideoItem> {
        return when (sort) {
            SortOption.RECENT -> videos.sortedByDescending { maxOf(it.lastPlayedAt, it.dateAddedMs) }
            SortOption.TITLE -> videos.sortedBy { it.title.lowercase() }
            SortOption.DURATION -> videos.sortedByDescending { it.durationMs }
            SortOption.SIZE -> videos.sortedByDescending { it.sizeBytes }
        }
    }

    private fun sortCatalogTitles(titles: List<CatalogTitle>, sort: SortOption): List<CatalogTitle> {
        return when (sort) {
            SortOption.RECENT -> titles.sortedByDescending { it.lastActivityMs }
            SortOption.TITLE -> titles.sortedBy { it.displayTitle.lowercase() }
            SortOption.DURATION -> titles.sortedByDescending { it.totalDurationMs }
            SortOption.SIZE -> titles.sortedByDescending { title -> title.episodes.sumOf { it.sizeBytes } }
        }
    }

    fun selectTab(tab: LibraryTab) {
        controlState.update {
            val stayInPrivateVault = tab == LibraryTab.SETTINGS && it.settingsSubpage == SettingsSubpage.PRIVATE_VAULT
            it.copy(
                tab = tab,
                settingsSubpage = if (tab == LibraryTab.SETTINGS) it.settingsSubpage else SettingsSubpage.HUB,
                isPrivateVaultUnlocked = if (stayInPrivateVault) it.isPrivateVaultUnlocked else false,
            )
        }
        if (tab == LibraryTab.SETTINGS) {
            refreshCacheMetrics()
        }
    }

    fun openSettingsSubpage(subpage: SettingsSubpage) {
        controlState.update {
            it.copy(
                settingsSubpage = subpage,
                isPrivateVaultUnlocked = if (subpage == SettingsSubpage.PRIVATE_VAULT) it.isPrivateVaultUnlocked else false,
            )
        }
        if (subpage == SettingsSubpage.ENGINE_RESOURCES || subpage == SettingsSubpage.SYSTEM_CACHE) {
            refreshCacheMetrics()
        }
        if (subpage == SettingsSubpage.LIBRARY_METADATA) {
            refreshMetadataEngineHealth()
        }
        if (subpage == SettingsSubpage.SYSTEM_CACHE && controlState.value.diagnosticsReport.checkedAtMs == 0L) {
            runSystemDiagnosticsCheck(cleanOrphans = false)
        }
    }

    fun backFromSettingsSubpage() {
        controlState.update {
            it.copy(
                settingsSubpage = SettingsSubpage.HUB,
                isPrivateVaultUnlocked = false,
            )
        }
    }

    fun selectStatsPeriod(period: StatsPeriod) {
        controlState.update { it.copy(statsPeriod = period) }
    }

    fun selectHomeCategory(category: MediaCategory) {
        controlState.update { it.copy(homeCategoryFilter = category) }
    }

    fun toggleHomeSearch(active: Boolean? = null) {
        controlState.update { curr ->
            val next = active ?: !curr.isHomeSearchActive
            curr.copy(
                isHomeSearchActive = next,
                homeSearchQuery = if (!next) "" else curr.homeSearchQuery,
            )
        }
    }

    fun updateHomeSearchQuery(query: String) {
        when (val cmd = EasterEggTerminalParser.parse(query)) {
            is TerminalCommandResult.ApplyHomeFilter -> {
                controlState.update { it.copy(homeSearchQuery = "", isHomeSearchActive = false) }
                viewModelScope.launch {
                    preferences.updateEasterEggHomeFilter(cmd.filter)
                    val newlyUnlocked = preferences.unlockEasterEgg(EasterEggId.TERMINAL_NOIR_MATRIX)
                    val totalUnlocked = preferences.settings.first().unlockedEasterEggs.size
                    val msg = when {
                        newlyUnlocked -> "Secreto desbloqueado ($totalUnlocked/${EasterEggId.entries.size}): ${cmd.filter.label}"
                        cmd.filter == EasterEggHomeFilter.NONE -> "Filtro visual restaurado a Normal"
                        else -> "Modo ${cmd.filter.label} activado"
                    }
                    postStatusBanner(msg)
                }
            }

            TerminalCommandResult.TogglePrismOverdrive -> {
                controlState.update { it.copy(homeSearchQuery = "", isHomeSearchActive = false) }
                viewModelScope.launch {
                    val current = preferences.settings.first()
                    val nextPrism = !current.easterEggPrismOverdrive
                    preferences.updateEasterEggPrismOverdrive(nextPrism)
                    val newlyUnlocked = preferences.unlockEasterEgg(EasterEggId.TERMINAL_NOIR_MATRIX)
                    val totalUnlocked = preferences.settings.first().unlockedEasterEggs.size
                    val msg = if (newlyUnlocked) {
                        "Secreto desbloqueado ($totalUnlocked/${EasterEggId.entries.size}): Prism Overdrive 2K+"
                    } else if (nextPrism) {
                        "Prism Overdrive 2K+ activado"
                    } else {
                        "Prism Overdrive 2K+ desactivado"
                    }
                    postStatusBanner(msg)
                }
            }

            TerminalCommandResult.OpenVault -> {
                controlState.update {
                    it.copy(
                        homeSearchQuery = "",
                        isHomeSearchActive = false,
                        tab = LibraryTab.SETTINGS,
                        settingsSubpage = SettingsSubpage.SECRET_VAULT,
                    )
                }
                viewModelScope.launch {
                    val newlyUnlocked = preferences.unlockEasterEgg(EasterEggId.TERMINAL_NOIR_MATRIX)
                    val totalUnlocked = preferences.settings.first().unlockedEasterEggs.size
                    postStatusBanner(
                        if (newlyUnlocked) {
                            "Secreto desbloqueado ($totalUnlocked/${EasterEggId.entries.size}): Bóveda Secreta"
                        } else {
                            "Acceso directo: Bóveda Secreta"
                        },
                    )
                }
            }

            is TerminalCommandResult.UnknownCommand,
            TerminalCommandResult.NotACommand,
            -> {
                controlState.update { it.copy(homeSearchQuery = query) }
            }
        }
    }

    fun submitHomeSearch() {
        val currentQuery = controlState.value.homeSearchQuery
        if (EasterEggTerminalParser.parse(currentQuery) is TerminalCommandResult.UnknownCommand) {
            controlState.update { it.copy(homeSearchQuery = "", isHomeSearchActive = false) }
            postStatusBanner("Orden desconocida: usa //noir, //matrix, //prism, //vault o //clear")
        }
    }

    fun clearHomeSearch() {
        controlState.update { it.copy(homeSearchQuery = "", isHomeSearchActive = false) }
    }

    fun openTitleDetail(title: CatalogTitle) {
        controlState.update { it.copy(selectedTitleGroupKey = title.groupKey) }
    }

    fun openTitleDetailForSeriesGroup(series: SeriesGroup) {
        val firstUri = series.episodes.firstOrNull()?.uri ?: return
        val match = uiState.value.catalogTitles.firstOrNull { title ->
            title.episodes.any { it.uri == firstUri }
        }
        controlState.update { it.copy(selectedTitleGroupKey = match?.groupKey) }
    }

    fun openTitleDetailForVideo(video: VideoItem) {
        val match = uiState.value.catalogTitles.firstOrNull { title ->
            title.episodes.any { it.uri == video.uri }
        }
        controlState.update { it.copy(selectedTitleGroupKey = match?.groupKey) }
    }

    fun closeTitleDetail() {
        controlState.update { it.copy(selectedTitleGroupKey = null) }
    }

    fun ensureEpisodeClips(episodes: List<VideoItem>) {
        if (episodes.isEmpty()) return
        viewModelScope.launch {
            val currentSettings = preferences.settings.first()
            repository.ensureEpisodeClips(episodes, currentSettings)
        }
    }

    fun updateDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch { preferences.updateDailyGoalMinutes(minutes) }
    }

    fun dismissBanner() {
        controlState.update { it.copy(statusBanner = null) }
    }

    private fun postStatusBanner(message: String) {
        controlState.update { it.copy(statusBanner = message, statusBannerId = it.statusBannerId + 1L) }
    }

    // --- Easter Eggs & Bóveda Secreta ---
    fun triggerCineOracle(fromShake: Boolean = false) {
        val now = System.currentTimeMillis()
        if (fromShake) {
            if (now - lastShakeTriggeredMs < 2_500L) return
            lastShakeTriggeredMs = now
        }
        val titles = uiState.value.catalogTitles
        if (titles.isEmpty()) {
            postStatusBanner("Agrega al menos un título para invocar al Cine-Oráculo")
            return
        }
        val unwatchedOrInProgress = titles.filter { it.overallProgress < 0.96f }
        val pool = unwatchedOrInProgress.ifEmpty { titles }
        val winner = pool.random()
        val roulette = buildList {
            add(winner)
            addAll(titles.filter { it.groupKey != winner.groupKey }.shuffled().take(9))
        }.shuffled()
        controlState.update {
            it.copy(
                tab = if (it.tab == LibraryTab.SETTINGS) LibraryTab.HOME else it.tab,
                settingsSubpage = SettingsSubpage.HUB,
                isCineOracleOpen = true,
                cineOracleCandidates = roulette,
                cineOracleWinner = winner,
                cineOracleSpinId = it.cineOracleSpinId + 1L,
            )
        }
        viewModelScope.launch {
            val newlyUnlocked = preferences.unlockEasterEgg(EasterEggId.CINE_ORACLE)
            if (newlyUnlocked) {
                val totalUnlocked = preferences.settings.first().unlockedEasterEggs.size
                postStatusBanner("Secreto desbloqueado ($totalUnlocked/${EasterEggId.entries.size}): Cine-Oráculo")
            }
        }
    }

    fun respinCineOracle() {
        triggerCineOracle(fromShake = false)
    }

    fun dismissCineOracle() {
        controlState.update { it.copy(isCineOracleOpen = false) }
    }

    fun onStatsAutoIaBadgeTap() {
        val now = System.currentTimeMillis()
        if (now - lastStatsBadgeTapMs > 2_000L) {
            statsBadgeTapCount = 0
        }
        lastStatsBadgeTapMs = now
        statsBadgeTapCount += 1
        if (statsBadgeTapCount >= 5) {
            statsBadgeTapCount = 0
            openCinephilePassportInternal()
        }
    }

    fun openCinephilePassportFromVault() {
        openCinephilePassportInternal()
    }

    private fun openCinephilePassportInternal() {
        controlState.update { it.copy(showCinephilePassport = true) }
        viewModelScope.launch {
            val newlyUnlocked = preferences.unlockEasterEgg(EasterEggId.CINEPHILE_PASSPORT)
            if (newlyUnlocked) {
                val totalUnlocked = preferences.settings.first().unlockedEasterEggs.size
                postStatusBanner("Secreto desbloqueado ($totalUnlocked/${EasterEggId.entries.size}): Pasaporte de Cineasta")
            }
        }
    }

    fun dismissCinephilePassport() {
        controlState.update { it.copy(showCinephilePassport = false) }
    }

    fun onSystemModulesHeaderTap() {
        val now = System.currentTimeMillis()
        if (now - lastSystemModulesTapMs > 2_200L) {
            systemModulesTapCount = 0
        }
        lastSystemModulesTapMs = now
        systemModulesTapCount += 1
        val remaining = 7 - systemModulesTapCount
        when {
            remaining in 1..3 -> {
                postStatusBanner("Faltan $remaining toques para la Bóveda Secreta")
            }
            remaining <= 0 -> {
                systemModulesTapCount = 0
                controlState.update { it.copy(settingsSubpage = SettingsSubpage.SECRET_VAULT) }
                viewModelScope.launch {
                    val newlyUnlocked = preferences.unlockEasterEgg(EasterEggId.PRISM_OVERDRIVE_VAULT)
                    preferences.updateEasterEggPrismOverdrive(true)
                    val totalUnlocked = preferences.settings.first().unlockedEasterEggs.size
                    postStatusBanner(
                        if (newlyUnlocked) {
                            "Bóveda Secreta desbloqueada ($totalUnlocked/${EasterEggId.entries.size}) • Prism Overdrive 2K+"
                        } else {
                            "Bóveda Secreta abierta • Prism Overdrive 2K+ activo"
                        },
                    )
                }
            }
        }
    }

    fun toggleProjector35mmFromVault(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEasterEggProjector35mm(enabled) }
    }

    fun toggleDirectorsCutHudFromVault(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEasterEggDirectorsCutHud(enabled) }
    }

    fun setHomeFilterFromVault(filter: EasterEggHomeFilter) {
        viewModelScope.launch { preferences.updateEasterEggHomeFilter(filter) }
    }

    fun togglePrismOverdriveFromVault(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEasterEggPrismOverdrive(enabled) }
    }

    fun rescanAll() {
        viewModelScope.launch {
            controlState.update { it.copy(isScanning = true) }
            val currentSettings = preferences.settings.first()
            repository.syncAllSources(currentSettings)
            refreshCacheMetrics()
            controlState.update { it.copy(isScanning = false) }
        }
    }

    fun refreshCacheMetrics() {
        viewModelScope.launch {
            val (count, bytes, breakdown) = withContext(Dispatchers.IO) {
                val (c, b) = repository.getThumbnailCacheStats()
                val bdown = cacheRootDir?.let {
                    repository.inspectCacheBreakdown(it, supervisor.getErrorLogSizeBytes())
                }
                Triple(c, b, bdown)
            }
            controlState.update { current ->
                current.copy(
                    cacheFiles = count,
                    cacheBytes = bytes,
                    metadataCacheEntries = breakdown?.metadataEntries ?: current.metadataCacheEntries,
                    diagnosticsReport = if (breakdown != null) {
                        current.diagnosticsReport.copy(
                            cacheFilesCount = breakdown.thumbnailFiles,
                            cacheBytes = breakdown.thumbnailBytes,
                            coilCacheFilesCount = breakdown.coilFiles,
                            coilCacheBytes = breakdown.coilBytes,
                            tempCacheFilesCount = breakdown.tempFiles,
                            tempCacheBytes = breakdown.tempBytes,
                            metadataCacheEntries = breakdown.metadataEntries,
                            errorLogBytes = breakdown.errorLogBytes,
                        )
                    } else {
                        current.diagnosticsReport
                    },
                )
            }
        }
    }

    fun clearThumbnailCache() {
        viewModelScope.launch {
            val res = repository.clearThumbnailCache()
            refreshCacheMetrics()
            val msg = when (res) {
                is SandboxResult.Success -> "Miniaturas liberadas (${FormatUtils.formatFileSize(res.data)})"
                is SandboxResult.IsolatedFailure -> res.message
            }
            postStatusBanner(msg)
        }
    }

    fun clearCoilAndTempCache() {
        val dir = cacheRootDir ?: return
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                repository.clearCoilImageCache(dir) + repository.clearTempCache(dir)
            }
            refreshCacheMetrics()
            postStatusBanner("Portadas y temporales liberados (${FormatUtils.formatFileSize(freed)})")
        }
    }

    fun clearAllUnifiedCaches() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                if (cacheRootDir != null) {
                    repository.clearAllUnifiedCaches(cacheRootDir)
                } else {
                    repository.clearMetadataCache()
                    repository.clearThumbnailCache().getOrNull() ?: 0L
                }
            }
            refreshCacheMetrics()
            postStatusBanner("Caché unificada liberada (${FormatUtils.formatFileSize(freed)})")
        }
    }

    fun regenerateAllThumbnails() {
        viewModelScope.launch {
            controlState.update { it.copy(isScanning = true) }
            val currentSettings = preferences.settings.first()
            repository.regenerateAllThumbnails(currentSettings)
            refreshCacheMetrics()
            controlState.update {
                it.copy(
                    isScanning = false,
                    statusBanner = "Regenerando miniaturas en segundo plano",
                    statusBannerId = it.statusBannerId + 1L,
                )
            }
        }
    }

    fun linkFolder(treeUri: Uri) {
        viewModelScope.launch {
            controlState.update { it.copy(isScanning = true, statusBanner = null) }
            val currentSettings = preferences.settings.first()
            when (val res = repository.linkFolder(treeUri, currentSettings)) {
                is SandboxResult.Success -> {
                    refreshCacheMetrics()
                    controlState.update {
                        it.copy(
                            isScanning = false,
                            statusBanner = "${res.data} videos añadidos",
                            statusBannerId = it.statusBannerId + 1L,
                        )
                    }
                }

                is SandboxResult.IsolatedFailure -> {
                    controlState.update {
                        it.copy(
                            isScanning = false,
                            statusBanner = res.message,
                            statusBannerId = it.statusBannerId + 1L,
                        )
                    }
                }
            }
        }
    }

    fun unlinkFolder(treeUri: String) {
        viewModelScope.launch {
            repository.unlinkFolder(treeUri)
        }
    }

    fun importDirectVideos(uris: List<Uri>, onSingleReady: ((String) -> Unit)? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            controlState.update { it.copy(isScanning = true) }
            val currentSettings = preferences.settings.first()
            when (val res = repository.importDirectVideos(uris, currentSettings)) {
                is SandboxResult.Success -> {
                    refreshCacheMetrics()
                    controlState.update { it.copy(isScanning = false) }
                    if (res.data.size == 1 && onSingleReady != null) {
                        onSingleReady(res.data.first().uri)
                    } else if (res.data.isNotEmpty()) {
                        postStatusBanner("${res.data.size} videos añadidos")
                    }
                }

                is SandboxResult.IsolatedFailure -> {
                    controlState.update {
                        it.copy(
                            isScanning = false,
                            statusBanner = res.message,
                            statusBannerId = it.statusBannerId + 1L,
                        )
                    }
                }
            }
        }
    }

    // --- Appearance & Visual Styles ---
    fun updateLockThemePolarityOnPreset(locked: Boolean) {
        viewModelScope.launch { preferences.updateLockThemePolarityOnPreset(locked) }
    }

    fun updateLockAccentOnPreset(locked: Boolean) {
        viewModelScope.launch { preferences.updateLockAccentOnPreset(locked) }
    }

    fun updateLockMotionOnPreset(locked: Boolean) {
        viewModelScope.launch { preferences.updateLockMotionOnPreset(locked) }
    }

    fun updateThemePolarity(polarity: AppThemePolarity) {
        viewModelScope.launch { preferences.updateThemePolarity(polarity) }
    }

    fun updateBackdropMode(mode: AppBackdropMode) {
        viewModelScope.launch { preferences.updateBackdropMode(mode) }
    }

    fun updateBackdropIntensity(intensity: Float) {
        viewModelScope.launch { preferences.updateBackdropIntensity(intensity) }
    }

    fun updateAccentPreset(preset: GlobalAccentPreset) {
        viewModelScope.launch { preferences.updateAccentPreset(preset) }
    }

    fun updateEnableDualPalette(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEnableDualPalette(enabled) }
    }

    fun updateSecondaryAccentPreset(preset: GlobalAccentPreset?) {
        viewModelScope.launch { preferences.updateSecondaryAccentPreset(preset) }
    }

    fun updateCustomPrimaryAccentHex(hex: String) {
        viewModelScope.launch { preferences.updateCustomPrimaryAccentHex(hex) }
    }

    fun updateCustomSecondaryAccentHex(hex: String) {
        viewModelScope.launch { preferences.updateCustomSecondaryAccentHex(hex) }
    }

    fun updateDynamicHarmonyMode(mode: DynamicColorHarmonyMode) {
        viewModelScope.launch { preferences.updateDynamicHarmonyMode(mode) }
    }

    fun updateEnableDualAliveFlow(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEnableDualAliveFlow(enabled) }
    }

    fun updateAccentSpecialEffectMode(mode: AccentSpecialEffectMode) {
        viewModelScope.launch { preferences.updateAccentSpecialEffectMode(mode) }
    }

    fun updateGlassBlurDp(dp: Int) {
        viewModelScope.launch { preferences.updateGlassBlurDp(dp) }
    }

    fun updateGlassBlurIntensity(intensity: Float) {
        viewModelScope.launch { preferences.updateGlassBlurIntensity(intensity) }
    }

    fun updateGlassCardOpacity(opacity: Float) {
        viewModelScope.launch { preferences.updateGlassCardOpacity(opacity) }
    }

    fun updateGlassBorderOpacity(opacity: Float) {
        viewModelScope.launch { preferences.updateGlassBorderOpacity(opacity) }
    }

    fun updateGlassBorderWidthDp(widthDp: Float) {
        viewModelScope.launch { preferences.updateGlassBorderWidthDp(widthDp) }
    }

    fun updateGlassShadowIntensity(intensity: Float) {
        viewModelScope.launch { preferences.updateGlassShadowIntensity(intensity) }
    }

    fun updateShowGlassSpecularHighlight(show: Boolean) {
        viewModelScope.launch { preferences.updateShowGlassSpecularHighlight(show) }
    }

    fun updateGlassSpecularIntensity(intensity: Float) {
        viewModelScope.launch { preferences.updateGlassSpecularIntensity(intensity) }
    }

    fun updateAmbientGlowIntensity(intensity: Float) {
        viewModelScope.launch { preferences.updateAmbientGlowIntensity(intensity) }
    }

    fun updateHaloOnlyOnSelected(onlySelected: Boolean) {
        viewModelScope.launch { preferences.updateHaloOnlyOnSelected(onlySelected) }
    }

    fun updateLiquidGlassIntensity(intensity: Float) {
        viewModelScope.launch { preferences.updateLiquidGlassIntensity(intensity) }
    }

    fun updateMatteIntensity(intensity: Float) {
        viewModelScope.launch { preferences.updateMatteIntensity(intensity) }
    }

    fun updateAllCornerRadiiPreset(dp: Int) {
        viewModelScope.launch { preferences.updateAllCornerRadiiPreset(dp) }
    }

    fun updateCardCornerRadiusDp(radiusDp: Int) {
        viewModelScope.launch { preferences.updateCardCornerRadiusDp(radiusDp) }
    }

    fun updateButtonCornerRadiusDp(radiusDp: Int) {
        viewModelScope.launch { preferences.updateButtonCornerRadiusDp(radiusDp) }
    }

    fun updateWindowCornerRadiusDp(radiusDp: Int) {
        viewModelScope.launch { preferences.updateWindowCornerRadiusDp(radiusDp) }
    }

    fun updateControlCornerRadiusDp(radiusDp: Int) {
        viewModelScope.launch { preferences.updateControlCornerRadiusDp(radiusDp) }
    }

    fun updateFontPreset(preset: AppFontPreset) {
        viewModelScope.launch { preferences.updateFontPreset(preset) }
    }

    fun updateFontWeightPreset(weight: AppFontWeightPreset) {
        viewModelScope.launch { preferences.updateFontWeightPreset(weight) }
    }

    fun updateUiTextScale(scale: Float) {
        viewModelScope.launch { preferences.updateUiTextScale(scale) }
    }

    fun updateMotionProfile(profile: MotionProfile) {
        viewModelScope.launch { preferences.updateMotionProfile(profile) }
    }

    fun updateReduceMotion(reduce: Boolean) {
        viewModelScope.launch { preferences.updateReduceMotion(reduce) }
    }

    fun updateAnimationSpeedPreset(preset: AnimationSpeedPreset) {
        viewModelScope.launch { preferences.updateAnimationSpeedPreset(preset) }
    }

    fun updateAnimationSpeedScale(scale: Float) {
        viewModelScope.launch { preferences.updateAnimationSpeedScale(scale) }
    }

    fun updatePageTransitionType(type: PageTransitionType) {
        viewModelScope.launch { preferences.updatePageTransitionType(type) }
    }

    fun updateTransitionStyle(style: TransitionStyle) {
        viewModelScope.launch { preferences.updateTransitionStyle(style) }
    }

    fun updateAnimationCurve(curve: AnimationCurvePreset) {
        viewModelScope.launch { preferences.updateAnimationCurve(curve) }
    }

    fun updateCardSelectionEffect(effect: CardSelectionEffect) {
        viewModelScope.launch { preferences.updateCardSelectionEffect(effect) }
    }

    fun updateAmbientEffectLevel(level: AmbientEffectLevel) {
        viewModelScope.launch { preferences.updateAmbientEffectLevel(level) }
    }

    fun updateTactileFeedbackMode(mode: TactileFeedbackMode) {
        viewModelScope.launch { preferences.updateTactileFeedbackMode(mode) }
    }

    fun updateHapticIntensityLevel(level: HapticIntensityLevel) {
        viewModelScope.launch { preferences.updateHapticIntensityLevel(level) }
    }

    fun updateLoadingAnimationStyle(style: LoadingAnimationStyle) {
        viewModelScope.launch { preferences.updateLoadingAnimationStyle(style) }
    }

    fun updateWindowOpenStyle(style: WindowOpenStyle) {
        viewModelScope.launch { preferences.updateWindowOpenStyle(style) }
    }

    fun applyVisualThemePreset(preset: VisualThemePreset) {
        viewModelScope.launch {
            preferences.applyVisualThemePreset(preset)
            postStatusBanner("Estilo «${preset.label}» aplicado")
        }
    }

    fun resetAppearanceToDefaults() {
        viewModelScope.launch {
            preferences.resetAppearanceToDefaults()
            postStatusBanner("Apariencia restablecida por defecto")
        }
    }

    // --- Layout & Display ---
    fun updateHeroBannerStyle(style: HeroBannerStyle) {
        viewModelScope.launch { preferences.updateHeroBannerStyle(style) }
    }

    fun updateBottomBarStyle(style: BottomBarStyle) {
        viewModelScope.launch { preferences.updateBottomBarStyle(style) }
    }

    fun updateCardDensity(density: CardDensityMode) {
        viewModelScope.launch { preferences.updateCardDensity(density) }
    }

    fun updateGridColumnOverride(columns: Int) {
        viewModelScope.launch { preferences.updateGridColumnOverride(columns) }
    }

    fun updatePosterCornerRadiusDp(radiusDp: Int) {
        viewModelScope.launch { preferences.updatePosterCornerRadiusDp(radiusDp) }
    }

    fun updateShowPosterProgressBars(show: Boolean) {
        viewModelScope.launch { preferences.updateShowPosterProgressBars(show) }
    }

    fun updateShowPosterBadges(show: Boolean) {
        viewModelScope.launch { preferences.updateShowPosterBadges(show) }
    }

    // --- Calidad de renderizado ---
    fun updateRenderQualityProfile(profile: RenderQualityProfile) {
        viewModelScope.launch { preferences.updateRenderQualityProfile(profile) }
    }

    fun updateEnableMaxRenderMode(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEnableMaxRenderMode(enabled) }
    }

    fun updateEnableAutoThermal(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEnableAutoThermal(enabled) }
    }

    fun updateEnableIconQualityEnhancement(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEnableIconQualityEnhancement(enabled) }
    }

    fun updateEnableGpuShaders(enabled: Boolean) {
        viewModelScope.launch { preferences.updateEnableGpuShaders(enabled) }
    }

    fun updateAnimationExtravagance(level: AnimationExtravaganceLevel) {
        viewModelScope.launch { preferences.updateAnimationExtravagance(level) }
    }

    // --- Engine & Resources ---
    fun updateResourcePowerMode(mode: ResourcePowerMode) {
        viewModelScope.launch { preferences.updateResourcePowerMode(mode) }
    }

    fun updateDecoderPreference(pref: DecoderPreference) {
        viewModelScope.launch { preferences.updateDecoderPreference(pref) }
    }

    fun updateSoftwareDecoderFallback(enabled: Boolean) {
        viewModelScope.launch { preferences.updateSoftwareDecoderFallback(enabled) }
    }

    fun updateBufferProfile(profile: BufferProfile) {
        viewModelScope.launch { preferences.updateBufferProfile(profile) }
    }

    fun updateRefreshRatePolicy(policy: RefreshRatePolicy) {
        viewModelScope.launch { preferences.updateRefreshRatePolicy(policy) }
    }

    fun updateFrameRateMatchMode(mode: FrameRateMatchMode) {
        viewModelScope.launch { preferences.updateFrameRateMatchMode(mode) }
    }

    fun updateSeekPrecisionMode(mode: SeekPrecisionMode) {
        viewModelScope.launch { preferences.updateSeekPrecisionMode(mode) }
    }

    fun updateVideoTunneling(enabled: Boolean) {
        viewModelScope.launch { preferences.updateVideoTunneling(enabled) }
    }

    fun updateAudioOffload(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAudioOffload(enabled) }
    }

    fun updateThumbnailQualityMode(mode: ThumbnailQualityMode) {
        viewModelScope.launch { preferences.updateThumbnailQualityMode(mode) }
    }

    fun updateMaxThumbnailCacheMb(limitMb: Int) {
        viewModelScope.launch {
            preferences.updateMaxThumbnailCacheMb(limitMb)
            if (limitMb > 0) {
                repository.pruneThumbnailCache(limitMb)
                refreshCacheMetrics()
            }
        }
    }

    fun updatePauseThumbnailsDuringPlayback(paused: Boolean) {
        viewModelScope.launch { preferences.updatePauseThumbnailsDuringPlayback(paused) }
    }

    // --- Player Behavior & Gestures ---
    fun updateSeekStepSeconds(seconds: Int) {
        viewModelScope.launch { preferences.updateSeekStepSeconds(seconds) }
    }

    fun updateDoubleTapSeek(enabled: Boolean) {
        viewModelScope.launch { preferences.updateDoubleTapSeek(enabled) }
    }

    fun updateCenterDoubleTapPlayPause(enabled: Boolean) {
        viewModelScope.launch { preferences.updateCenterDoubleTapPlayPause(enabled) }
    }

    fun updateHoldSpeedGesture(enabled: Boolean) {
        viewModelScope.launch { preferences.updateHoldSpeedGesture(enabled) }
    }

    fun updateHoldSpeedMultiplier(multiplier: Float) {
        viewModelScope.launch { preferences.updateHoldSpeedMultiplier(multiplier) }
    }

    fun updatePinchToZoom(enabled: Boolean) {
        viewModelScope.launch { preferences.updatePinchToZoom(enabled) }
    }

    fun updateBrightnessGesture(enabled: Boolean) {
        viewModelScope.launch { preferences.updateBrightnessGesture(enabled) }
    }

    fun updateVolumeGesture(enabled: Boolean) {
        viewModelScope.launch { preferences.updateVolumeGesture(enabled) }
    }

    fun updateSeekDragGesture(enabled: Boolean) {
        viewModelScope.launch { preferences.updateSeekDragGesture(enabled) }
    }

    fun updateSeekGestureSensitivity(sensitivity: Float) {
        viewModelScope.launch { preferences.updateSeekGestureSensitivity(sensitivity) }
    }

    fun updateGestureEdgeGuard(enabled: Boolean) {
        viewModelScope.launch { preferences.updateGestureEdgeGuard(enabled) }
    }

    fun updatePlayerHaptics(enabled: Boolean) {
        viewModelScope.launch { preferences.updatePlayerHaptics(enabled) }
    }

    fun updateHudAutoHideMs(ms: Long) {
        viewModelScope.launch { preferences.updateHudAutoHideMs(ms) }
    }

    fun updateOrientationMode(mode: PlayerOrientationMode) {
        viewModelScope.launch { preferences.updateOrientationMode(mode) }
    }

    fun updateResumePolicy(policy: ResumePolicy) {
        viewModelScope.launch { preferences.updateResumePolicy(policy) }
    }

    fun updateDefaultAspectMode(mode: VideoAspectMode) {
        viewModelScope.launch { preferences.updateDefaultAspectMode(mode) }
    }

    fun updateRememberLastBrightness(enabled: Boolean) {
        viewModelScope.launch { preferences.updateRememberLastBrightness(enabled) }
    }

    fun updateRequireLongPressToUnlock(enabled: Boolean) {
        viewModelScope.launch { preferences.updateRequireLongPressToUnlock(enabled) }
    }

    fun updateAutoHideLockPill(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAutoHideLockPill(enabled) }
    }

    fun updateUseGlobalAccentInPlayer(enabled: Boolean) {
        viewModelScope.launch { preferences.updateUseGlobalAccentInPlayer(enabled) }
    }

    fun updateAutoPlayNextEpisode(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAutoPlayNextEpisode(enabled) }
    }

    fun updateRememberSpeedPerVideo(enabled: Boolean) {
        viewModelScope.launch { preferences.updateRememberSpeedPerVideo(enabled) }
    }

    fun updateAutoEnterPipOnLeave(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAutoEnterPipOnLeave(enabled) }
    }

    fun updateAllowBackgroundAudioPlayback(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAllowBackgroundAudioPlayback(enabled) }
    }

    fun updateSecureScreenInPrivateVault(enabled: Boolean) {
        viewModelScope.launch { preferences.updateSecureScreenInPrivateVault(enabled) }
    }

    fun updateDefaultSpeed(speed: Float) {
        viewModelScope.launch { preferences.updateDefaultSpeed(speed) }
    }

    fun updateSubtitleTextScale(scale: Float) {
        viewModelScope.launch { preferences.updateSubtitleScale(scale) }
    }

    fun updateSubtitleBackdropOpacity(opacity: Float) {
        viewModelScope.launch { preferences.updateSubtitleBackdropOpacity(opacity) }
    }

    // --- Private Vault & HTTPS Streams ---
    fun setPrivateVaultUnlocked(unlocked: Boolean) {
        controlState.update { it.copy(isPrivateVaultUnlocked = unlocked) }
    }

    fun setVideoPrivateVault(videoUri: String, isPrivate: Boolean) {
        viewModelScope.launch {
            val ok = repository.setVideoPrivateVault(videoUri, isPrivate)
            if (ok) {
                if (isPrivate) {
                    controlState.update { it.copy(selectedTitleGroupKey = null) }
                }
                postStatusBanner(
                    if (isPrivate) "Movido a Bóveda Privada" else "Devuelto al catálogo principal",
                )
            }
        }
    }

    fun addHttpsStream(
        rawUrl: String,
        customTitle: String?,
        category: MediaCategory,
        onSuccess: (VideoItem) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            when (val res = repository.addOptionalHttpsStream(rawUrl, customTitle, category)) {
                is SandboxResult.Success -> {
                    postStatusBanner("Stream añadido: ${res.data.title}")
                    onSuccess(res.data)
                }

                is SandboxResult.IsolatedFailure -> {
                    onError(res.message)
                }
            }
        }
    }

    fun hasMediaStoreVideoPermission(): Boolean = repository.hasMediaStoreVideoPermission()

    fun rescanAfterMediaStorePermissionGranted() {
        viewModelScope.launch {
            preferences.updateScanMediaStoreVideos(true)
            rescanAll()
        }
    }

    // --- Library & Scanning ---
    fun updateEnableDemoVideo(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateEnableDemoVideo(enabled)
            val currentSettings = preferences.settings.first()
            repository.syncBundledDemoState(enabled, currentSettings)
            postStatusBanner(
                if (enabled) "Video demo (30s • 2K) activado"
                else "Video demo desactivado",
            )
        }
    }

    fun updateDefaultCatalogSort(sort: SortOption) {
        viewModelScope.launch { preferences.updateDefaultCatalogSort(sort) }
    }

    fun updateScanMediaStoreVideos(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateScanMediaStoreVideos(enabled)
            if (enabled) {
                rescanAll()
            }
        }
    }

    fun updateMinVideoDurationSeconds(seconds: Int) {
        viewModelScope.launch { preferences.updateMinVideoDurationSeconds(seconds) }
    }

    fun updateAutoScanOnLaunch(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAutoScanOnLaunch(enabled) }
    }

    // --- AI Metadata & SAF/NFO ---
    fun refreshMetadataEngineHealth() {
        controlState.update {
            it.copy(
                metadataProviders = repository.getMetadataProviderHealth(),
                metadataCacheEntries = repository.getMetadataCacheSize(),
            )
        }
    }

    fun clearMetadataQueryCache() {
        repository.clearMetadataCache()
        refreshMetadataEngineHealth()
        postStatusBanner("Caché y bloqueos de catálogos restablecidos")
    }

    fun updateGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            preferences.updateGeminiApiKey(apiKey)
            repository.clearMetadataCache()
            refreshMetadataEngineHealth()
            controlState.update { it.copy(geminiTestStatus = "Clave guardada localmente") }
            postStatusBanner("Gemini API Key guardada en el dispositivo")
        }
    }

    fun clearGeminiApiKey() {
        viewModelScope.launch {
            preferences.updateGeminiApiKey("")
            repository.clearMetadataCache()
            refreshMetadataEngineHealth()
            controlState.update { it.copy(geminiTestStatus = "Clave eliminada") }
            postStatusBanner("Gemini API Key eliminada")
        }
    }

    fun updateGeminiModelId(modelId: String) {
        viewModelScope.launch { preferences.updateGeminiModelId(modelId) }
    }

    fun updateAiMetadataMode(mode: AiMetadataMode) {
        viewModelScope.launch { preferences.updateAiMetadataMode(mode) }
    }

    fun updateVisualFrameFallback(enabled: Boolean) {
        viewModelScope.launch { preferences.updateVisualFrameFallback(enabled) }
    }

    fun updateAniListSource(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAniListSource(enabled) }
    }

    fun updateJikanSource(enabled: Boolean) {
        viewModelScope.launch { preferences.updateJikanSource(enabled) }
    }

    fun updateTvMazeSource(enabled: Boolean) {
        viewModelScope.launch { preferences.updateTvMazeSource(enabled) }
    }

    fun updateOpenMovieSource(enabled: Boolean) {
        viewModelScope.launch { preferences.updateOpenMovieSource(enabled) }
    }

    fun updateWikipediaEsSource(enabled: Boolean) {
        viewModelScope.launch { preferences.updateWikipediaEsSource(enabled) }
    }

    fun updateMetadataLanguagePreference(pref: MetadataLanguagePreference) {
        viewModelScope.launch { preferences.updateMetadataLanguagePreference(pref) }
    }

    fun updateMetadataMinConfidence(confidence: Float) {
        viewModelScope.launch { preferences.updateMetadataMinConfidence(confidence) }
    }

    fun updateMetadataNetworkProfile(profile: MetadataNetworkProfile) {
        viewModelScope.launch { preferences.updateMetadataNetworkProfile(profile) }
    }

    fun updateMaxAiCallsPerBatch(maxCalls: Int) {
        viewModelScope.launch { preferences.updateMaxAiCallsPerBatch(maxCalls) }
    }

    fun updateProtectEditedMetadata(enabled: Boolean) {
        viewModelScope.launch { preferences.updateProtectEditedMetadata(enabled) }
    }

    fun updateSyncNfoSidecarFiles(enabled: Boolean) {
        viewModelScope.launch { preferences.updateSyncNfoSidecarFiles(enabled) }
    }

    fun updateAutoIdentifyOnScan(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAutoIdentifyOnScan(enabled) }
    }

    fun testGeminiConnection(draftKey: String, modelId: String) {
        viewModelScope.launch {
            val trimmed = draftKey.trim()
            if (trimmed.isNotBlank()) {
                preferences.updateGeminiApiKey(trimmed)
            }
            controlState.update { it.copy(isTestingGemini = true, geminiTestStatus = "Probando conexión con Gemini…") }
            val msg = when (val res = repository.testGeminiConnection(trimmed, modelId)) {
                is SandboxResult.Success -> res.data
                is SandboxResult.IsolatedFailure -> res.message
            }
            controlState.update { it.copy(isTestingGemini = false, geminiTestStatus = msg) }
            refreshMetadataEngineHealth()
        }
    }

    fun batchIdentifyPending() {
        if (controlState.value.isBatchIdentifying) return
        viewModelScope.launch {
            val currentSettings = uiState.value.settings
            controlState.update {
                it.copy(
                    isBatchIdentifying = true,
                    batchIdentifyStatus = "Analizando biblioteca pendiente…",
                )
            }
            val (identified, skipped) = repository.batchIdentifyPending(currentSettings) { done, total, title ->
                controlState.update {
                    it.copy(batchIdentifyStatus = "Identificando $done/$total: $title")
                }
            }
            val summary = when {
                identified == 0 && skipped == 0 -> "No hay archivos pendientes por identificar"
                else -> "Identificados: $identified • Omitidos: $skipped"
            }
            controlState.update {
                it.copy(
                    isBatchIdentifying = false,
                    batchIdentifyStatus = summary,
                    statusBanner = summary,
                    statusBannerId = it.statusBannerId + 1L,
                )
            }
            refreshMetadataEngineHealth()
        }
    }

    // --- System Diagnostics, Error Authorization & Self-Healing ---
    fun updateErrorLoggingAuthorized(authorized: Boolean) {
        viewModelScope.launch {
            preferences.updateErrorLoggingAuthorized(authorized)
            val autoHeal = uiState.value.settings.autoSelfHealEnabled
            supervisor.updateErrorAuthorizationPolicy(
                errorLoggingAuthorized = authorized,
                autoSelfHealEnabled = autoHeal,
            )
            postStatusBanner(
                if (authorized) {
                    "Registro local de errores autorizado"
                } else {
                    "Registro de errores pausado por el usuario"
                },
            )
        }
    }

    fun updateAutoSelfHealEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.updateAutoSelfHealEnabled(enabled)
            val loggingAuth = uiState.value.settings.errorLoggingAuthorized
            supervisor.updateErrorAuthorizationPolicy(
                errorLoggingAuthorized = loggingAuth,
                autoSelfHealEnabled = enabled,
            )
            postStatusBanner(
                if (enabled) {
                    "Autorreparación automática activada"
                } else {
                    "Autorreparación automática desactivada"
                },
            )
        }
    }

    fun clearErrorHistory() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                supervisor.clearErrorHistory()
            }
            refreshCacheMetrics()
            postStatusBanner(
                if (freed > 0L) {
                    "Historial de errores limpiado (${FormatUtils.formatFileSize(freed)})"
                } else {
                    "Historial de errores limpio"
                },
            )
        }
    }

    fun repairModule(sandboxId: SandboxId) {
        viewModelScope.launch {
            val maxMb = uiState.value.settings.maxThumbnailCacheMb
            val action = withContext(Dispatchers.IO) {
                repository.repairModule(
                    sandboxId = sandboxId,
                    cacheRootDir = cacheRootDir,
                    maxThumbnailCacheMb = maxMb,
                )
            }
            refreshCacheMetrics()
            postStatusBanner("${sandboxId.label}: $action")
        }
    }

    fun buildSanitizedDiagnosticsReport(appVersion: String = "1.0"): String {
        val report = uiState.value.diagnosticsReport
        val breakdown = CacheLayerBreakdown(
            thumbnailFiles = report.cacheFilesCount,
            thumbnailBytes = report.cacheBytes,
            coilFiles = report.coilCacheFilesCount,
            coilBytes = report.coilCacheBytes,
            metadataEntries = report.metadataCacheEntries,
            tempFiles = report.tempCacheFilesCount,
            tempBytes = report.tempCacheBytes,
            errorLogBytes = report.errorLogBytes,
        )
        val moduleStates = SandboxId.entries.associateWith { id ->
            val diag = uiState.value.sandboxDiagnostics[id]
            if (diag == null) "Operativo" else "${diag.status.name} (${diag.message})"
        }
        return errorStore?.buildSanitizedReportText(
            appVersion = appVersion,
            cache = breakdown,
            moduleStates = moduleStates,
            activeRuleCount = uiState.value.resolvedSettings.activeRuleSummaries.size,
        ) ?: buildString {
            appendLine("=== INFORME DE DIAGNÓSTICO GRAFENO ===")
            appendLine(report.summaryMessage)
            moduleStates.forEach { (id, status) -> appendLine("• ${id.label}: $status") }
        }
    }

    fun runSystemDiagnosticsCheck(
        cleanOrphans: Boolean = false,
        autoHeal: Boolean = uiState.value.settings.autoSelfHealEnabled,
    ) {
        if (controlState.value.isRunningDiagnostics) return
        viewModelScope.launch {
            controlState.update { it.copy(isRunningDiagnostics = true) }
            val maxMb = uiState.value.settings.maxThumbnailCacheMb
            val report = withContext(Dispatchers.IO) {
                repository.runSystemDiagnosticsCheck(
                    cacheRootDir = cacheRootDir,
                    cleanOrphans = cleanOrphans,
                    autoHeal = autoHeal,
                    maxThumbnailCacheMb = maxMb,
                )
            }
            controlState.update {
                it.copy(
                    isRunningDiagnostics = false,
                    diagnosticsReport = report,
                    cacheFiles = report.cacheFilesCount,
                    cacheBytes = report.cacheBytes,
                    metadataCacheEntries = report.metadataCacheEntries,
                    statusBanner = when {
                        cleanOrphans && report.orphanedCacheFilesRemoved > 0 ->
                            "${report.orphanedCacheFilesRemoved} miniaturas huérfanas eliminadas"
                        cleanOrphans ->
                            "Caché limpia: no había miniaturas huérfanas"
                        autoHeal && report.autoHealActionsApplied.isNotEmpty() ->
                            "Diagnóstico y autorreparación: ${report.autoHealActionsApplied.size} acción(es)"
                        else -> it.statusBanner
                    },
                    statusBannerId = if (cleanOrphans || (autoHeal && report.autoHealActionsApplied.isNotEmpty())) {
                        it.statusBannerId + 1L
                    } else {
                        it.statusBannerId
                    },
                )
            }
        }
    }

    fun cleanOrphanedThumbnails() {
        runSystemDiagnosticsCheck(cleanOrphans = true, autoHeal = uiState.value.settings.autoSelfHealEnabled)
    }

    // --- Metadata Editor ---
    fun openMetadataEditor(video: VideoItem) {
        controlState.update {
            it.copy(
                editingVideo = video,
                editingHasSafWrite = false,
                metadataLookupState = MetadataLookupState.Idle,
                coverLookupState = CoverLookupState.Idle,
            )
        }
        viewModelScope.launch {
            val writable = repository.hasSafWriteAccess(video.uri)
            controlState.update { current ->
                if (current.editingVideo?.uri == video.uri) {
                    current.copy(editingHasSafWrite = writable)
                } else current
            }
        }
    }

    fun closeMetadataEditor() {
        controlState.update {
            it.copy(
                editingVideo = null,
                editingHasSafWrite = false,
                metadataLookupState = MetadataLookupState.Idle,
                coverLookupState = CoverLookupState.Idle,
            )
        }
    }

    fun resetMetadataLookupState() {
        controlState.update { it.copy(metadataLookupState = MetadataLookupState.Idle) }
    }

    fun resetCoverLookupState() {
        controlState.update { it.copy(coverLookupState = CoverLookupState.Idle) }
    }

    fun lookupMetadataForEditor(
        allowAi: Boolean,
        editorContext: EditorLookupContext? = null,
    ) {
        val targetVideo = controlState.value.editingVideo ?: return
        val currentSettings = uiState.value.settings
        viewModelScope.launch {
            controlState.update {
                it.copy(metadataLookupState = MetadataLookupState.Resolving("Analizando archivo y buscando coincidencia…"))
            }
            val result = repository.identifyVideoMetadataWithCovers(
                video = targetVideo,
                settings = currentSettings,
                allowAi = allowAi,
                editorContext = editorContext,
                onStage = { stage ->
                    controlState.update {
                        if (it.editingVideo?.uri == targetVideo.uri) {
                            it.copy(metadataLookupState = MetadataLookupState.Resolving(stage))
                        } else it
                    }
                },
            )
            controlState.update { current ->
                if (current.editingVideo?.uri != targetVideo.uri) return@update current
                when (result) {
                    is SandboxResult.Success -> {
                        val outcome = result.data
                        val candidate = outcome.draft
                        val pct = (candidate.confidence * 100).toInt().coerceIn(0, 100)
                        val coverNote = if (outcome.coverCandidates.isEmpty()) {
                            " • Sin portada automática"
                        } else {
                            " • ${outcome.coverCandidates.size} portada(s)"
                        }
                        current.copy(
                            metadataLookupState = MetadataLookupState.PreviewReady(
                                candidate = candidate,
                                note = "${candidate.source.label} • Confianza $pct%$coverNote",
                                coverCandidates = outcome.coverCandidates,
                            ),
                            coverLookupState = if (outcome.coverCandidates.isNotEmpty()) {
                                CoverLookupState.Ready(
                                    candidates = outcome.coverCandidates,
                                    note = "${outcome.coverCandidates.size} portada(s) oficiales encontradas",
                                )
                            } else {
                                current.coverLookupState
                            },
                        )
                    }

                    is SandboxResult.IsolatedFailure -> {
                        current.copy(metadataLookupState = MetadataLookupState.Error(result.message))
                    }
                }
            }
        }
    }

    fun lookupCoversForEditor(
        allowAi: Boolean,
        editorContext: EditorLookupContext,
    ) {
        val targetVideo = controlState.value.editingVideo ?: return
        val currentSettings = uiState.value.settings
        viewModelScope.launch {
            controlState.update {
                it.copy(coverLookupState = CoverLookupState.Searching("Buscando portada original…"))
            }
            val result = repository.searchCoversForEditor(
                video = targetVideo,
                settings = currentSettings,
                allowAi = allowAi,
                editorContext = editorContext,
                onStage = { stage ->
                    controlState.update {
                        if (it.editingVideo?.uri == targetVideo.uri) {
                            it.copy(coverLookupState = CoverLookupState.Searching(stage))
                        } else it
                    }
                },
            )
            controlState.update { current ->
                if (current.editingVideo?.uri != targetVideo.uri) return@update current
                when (result) {
                    is SandboxResult.Success -> {
                        val outcome = result.data
                        current.copy(
                            coverLookupState = CoverLookupState.Ready(
                                candidates = outcome.candidates,
                                note = outcome.note,
                            ),
                        )
                    }

                    is SandboxResult.IsolatedFailure -> {
                        current.copy(coverLookupState = CoverLookupState.Error(result.message))
                    }
                }
            }
        }
    }

    fun saveVideoMetadata(draft: VideoMetadataDraft) {
        val currentSettings = uiState.value.settings
        viewModelScope.launch {
            controlState.update { it.copy(isScanning = true) }
            when (val res = repository.saveEditedMetadata(draft, currentSettings.syncNfoSidecarFiles)) {
                is SandboxResult.Success -> {
                    controlState.update {
                        it.copy(
                            isScanning = false,
                            editingVideo = null,
                            metadataLookupState = MetadataLookupState.Idle,
                            coverLookupState = CoverLookupState.Idle,
                            statusBanner = res.data.message,
                            statusBannerId = it.statusBannerId + 1L,
                        )
                    }
                }

                is SandboxResult.IsolatedFailure -> {
                    controlState.update {
                        it.copy(
                            isScanning = false,
                            metadataLookupState = MetadataLookupState.Error(res.message),
                        )
                    }
                }
            }
        }
    }

    fun clearWatchStats() {
        viewModelScope.launch {
            repository.clearWatchStats()
            postStatusBanner("Estadísticas reiniciadas")
        }
    }

    fun resetAllSettingsToDefaults() {
        viewModelScope.launch {
            preferences.resetToDefaults()
            postStatusBanner("Ajustes restablecidos a valores de fábrica")
        }
    }

    class Factory(
        private val repository: MediaLibraryRepository,
        private val preferences: PreferencesDataStore,
        private val supervisor: SandboxSupervisor,
        private val telemetryFlow: StateFlow<DeviceLiveTelemetry>? = null,
        private val isSystemReduceAnimations: () -> Boolean = { false },
        private val cacheRootDir: File? = null,
        private val errorStore: DiagnosticsErrorStore? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                repository = repository,
                preferences = preferences,
                supervisor = supervisor,
                telemetryFlow = telemetryFlow,
                isSystemReduceAnimations = isSystemReduceAnimations,
                cacheRootDir = cacheRootDir,
                errorStore = errorStore,
            ) as T
        }
    }
}
