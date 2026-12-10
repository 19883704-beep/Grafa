package com.example.ui.library

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.example.R
import com.example.core.model.AnimationExtravaganceLevel
import com.example.core.model.BottomBarStyle
import com.example.core.model.CatalogTitle
import com.example.core.model.EasterEggHomeFilter
import com.example.core.model.EasterEggId
import com.example.core.model.LibraryTab
import com.example.core.model.MediaCategory
import com.example.core.model.MotionProfile
import com.example.core.model.SeriesGroup
import com.example.core.model.VideoItem
import com.example.core.util.CatalogGrouper
import com.example.ui.components.DynamicAmbientBackdrop
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GrafenoEnhancedIcon
import com.example.ui.components.GrafenoFloatingNotificationPill
import com.example.ui.components.MatrixPhosphorCascadeOverlay
import com.example.ui.components.grafenoAnamorphicAccentSweep
import com.example.ui.components.grafenoCinemaNoirFilter
import com.example.ui.components.grafenoDualChromaticBorder
import com.example.ui.components.grafenoLiquidTouchPulse
import com.example.ui.components.grafenoLiveOverlayBlur
import com.example.ui.components.grafenoPrismaticTapRipple
import com.example.ui.components.grafenoSpecularSheen
import com.example.ui.components.grafenoStaggeredEntrance
import com.example.ui.theme.DynamicColorEngine
import com.example.ui.theme.LocalGrafenoHapticEngine
import com.example.ui.theme.LocalGrafenoVisualConfig
import com.example.ui.theme.GrafenoHapticEvent
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.PearlSurface
import kotlin.math.sqrt

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    windowSizeClass: WindowSizeClass,
    onOpenPlayer: (String) -> Unit,
    onFocusedPosterChanged: (Long?, String?) -> Unit = { _, _ -> },
    onVaultSecurityChanged: (Boolean) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showHttpsStreamDialog by remember { mutableStateOf(false) }

    val isPrivateVaultSecureSurface = state.selectedTab == LibraryTab.SETTINGS &&
        state.settingsSubpage == SettingsSubpage.PRIVATE_VAULT &&
        state.settings.secureScreenInPrivateVault
    LaunchedEffect(isPrivateVaultSecureSurface) {
        onVaultSecurityChanged(isPrivateVaultSecureSurface)
    }
    DisposableEffect(Unit) {
        onDispose { onVaultSecurityChanged(false) }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        uri?.let { viewModel.linkFolder(it) }
    }

    val openDocumentVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        viewModel.importDirectVideos(uris) { singleUri ->
            onOpenPlayer(singleUri)
        }
    }

    val visualConfig = LocalGrafenoVisualConfig.current
    val hapticEngine = LocalGrafenoHapticEngine.current

    val featuredTitle = remember(state.catalogTitles, state.homeCategoryFilter) {
        CatalogGrouper.selectFeaturedTitle(state.catalogTitles, state.homeCategoryFilter)
    }
    val focusedCatalogTitle = state.selectedCatalogTitle ?: featuredTitle
    LaunchedEffect(focusedCatalogTitle?.accentColorArgb, focusedCatalogTitle?.coverThumbnailPath) {
        onFocusedPosterChanged(
            focusedCatalogTitle?.accentColorArgb,
            focusedCatalogTitle?.coverThumbnailPath,
        )
    }

    val isExpandedWidth = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val dominantAccent = remember(
        state.continueWatching,
        state.allVideos,
        focusedCatalogTitle?.accentColorArgb,
    ) {
        DynamicColorEngine.resolveActiveTitleSeedColor(
            videos = state.allVideos,
            continueWatching = state.continueWatching,
            focusedAccentArgb = focusedCatalogTitle?.accentColorArgb,
        )
    }

    val selectTabWithHaptics: (LibraryTab) -> Unit = { tab ->
        if (tab != state.selectedTab) {
            hapticEngine?.perform(GrafenoHapticEvent.PAGE_TRANSITION, visualConfig)
        } else {
            hapticEngine?.perform(GrafenoHapticEvent.CARD_SELECT, visualConfig)
        }
        viewModel.selectTab(tab)
    }

    val overlayActive = state.selectedCatalogTitle != null ||
        state.editingVideo != null ||
        state.isCineOracleOpen ||
        state.showCinephilePassport

    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val shakeDetectorActive = lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        (state.selectedTab == LibraryTab.HOME || state.selectedTab == LibraryTab.SERIES) &&
        !overlayActive &&
        !state.isHomeSearchActive
    DisposableEffect(shakeDetectorActive, context) {
        if (!shakeDetectorActive) {
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sensorManager == null || accelerometer == null) {
                onDispose { }
            } else {
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        val values = event?.values ?: return
                        if (values.size < 3) return
                        val x = values[0]
                        val y = values[1]
                        val z = values[2]
                        val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                        if (gForce >= 2.4f) {
                            hapticEngine?.perform(GrafenoHapticEvent.PRIMARY_ACTION, visualConfig)
                            viewModel.triggerCineOracle(fromShake = true)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
                onDispose {
                    sensorManager.unregisterListener(listener)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .grafenoLiveOverlayBlur(active = overlayActive),
    ) {
        DynamicAmbientBackdrop(
            accentColor = if (visualConfig.backdropMode == com.example.core.model.AppBackdropMode.DYNAMIC_OBSIDIAN) {
                DynamicColorEngine.normalizeDynamicAccent(dominantAccent, isLight = false)
            } else {
                visualConfig.accentColor
            },
            blurIntensity = visualConfig.glassBlurIntensity,
        )

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpandedWidth) {
                LibraryNavigationRail(
                    selectedTab = state.selectedTab,
                    onSelectTab = selectTabWithHaptics,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val showBottomPill = !isExpandedWidth &&
                    state.selectedCatalogTitle == null &&
                    !(state.selectedTab == LibraryTab.SETTINGS && state.settingsSubpage != SettingsSubpage.HUB)
                val bottomSafePadding = when {
                    !showBottomPill -> 28.dp
                    visualConfig.bottomBarStyle == BottomBarStyle.DOCKED_BAR -> 92.dp
                    else -> 112.dp
                }
                val autoColumns = when (windowSizeClass.widthSizeClass) {
                    WindowWidthSizeClass.Expanded -> 4
                    WindowWidthSizeClass.Medium -> 3
                    else -> 2
                }
                val posterColumns = state.settings.gridColumnOverride.takeIf { it in 2..4 } ?: autoColumns

                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = { GrafenoTransitions.contentTransform(visualConfig) },
                    label = "tab_content_transition",
                ) { activeTab ->
                    when (activeTab) {
                        LibraryTab.HOME -> {
                            NetflixHomeFeed(
                                state = state,
                                columns = posterColumns,
                                bottomPadding = bottomSafePadding,
                                onSelectCategory = viewModel::selectHomeCategory,
                                onToggleSearch = { viewModel.toggleHomeSearch() },
                                onSearchQueryChange = viewModel::updateHomeSearchQuery,
                                onClearSearch = viewModel::clearHomeSearch,
                                onOpenTitleDetail = { title ->
                                    hapticEngine?.perform(GrafenoHapticEvent.WINDOW_OPEN, visualConfig)
                                    viewModel.openTitleDetail(title)
                                },
                                onPlayVideo = { uri ->
                                    hapticEngine?.perform(GrafenoHapticEvent.PRIMARY_ACTION, visualConfig)
                                    onOpenPlayer(uri)
                                },
                                onEditMetadata = viewModel::openMetadataEditor,
                                onAddFolder = { folderPicker.launch(null) },
                                onPickVideos = {
                                    openDocumentVideoPicker.launch(
                                        arrayOf("video/*", "application/x-matroska"),
                                    )
                                },
                                onEnableDemoVideo = { viewModel.updateEnableDemoVideo(true) },
                                onAddHttpsStream = { showHttpsStreamDialog = true },
                                onSearchSubmit = viewModel::submitHomeSearch,
                                onLongPressAllCategory = { viewModel.triggerCineOracle(fromShake = false) },
                            )
                        }

                        LibraryTab.SERIES -> {
                            SeriesTabContent(
                                state = state,
                                columns = posterColumns,
                                bottomPadding = bottomSafePadding,
                                onSelectSeries = { series ->
                                    hapticEngine?.perform(GrafenoHapticEvent.WINDOW_OPEN, visualConfig)
                                    viewModel.openTitleDetailForSeriesGroup(series)
                                },
                            )
                        }

                        LibraryTab.STATS -> {
                            StatsDashboardScreen(
                                stats = state.watchStatistics,
                                selectedPeriod = state.statsPeriod,
                                onSelectPeriod = viewModel::selectStatsPeriod,
                                onUpdateDailyGoalMinutes = viewModel::updateDailyGoalMinutes,
                                onOpenPlayer = onOpenPlayer,
                                bottomPadding = bottomSafePadding,
                                isPassportUnlocked = EasterEggId.CINEPHILE_PASSPORT in state.settings.unlockedEasterEggs,
                                onAutoIaBadgeTap = viewModel::onStatsAutoIaBadgeTap,
                                onOpenPassport = viewModel::openCinephilePassportFromVault,
                            )
                        }

                        LibraryTab.SETTINGS -> {
                            SettingsWorkspace(
                                state = state,
                                viewModel = viewModel,
                                bottomPadding = bottomSafePadding,
                                onAddFolder = { folderPicker.launch(null) },
                                onPickVideos = {
                                    openDocumentVideoPicker.launch(
                                        arrayOf("video/*", "application/x-matroska"),
                                    )
                                },
                                onOpenPlayer = onOpenPlayer,
                                onOpenHttpsStreamDialog = { showHttpsStreamDialog = true },
                            )
                        }
                    }
                }

                // Subtle top scanning progress indicator
                if (state.isScanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .height(2.dp)
                            .clip(CircleShape),
                        color = visualConfig.accentColor,
                        trackColor = visualConfig.trackSubtle,
                    )
                }

                // Bottom Navigation Bar: Floating Liquid Pill vs Docked Full-Width Bar
                if (showBottomPill) {
                    if (visualConfig.bottomBarStyle == BottomBarStyle.DOCKED_BAR) {
                        DockedFrostedBottomBar(
                            selectedTab = state.selectedTab,
                            onSelectTab = selectTabWithHaptics,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    } else {
                        FloatingLiquidBottomBar(
                            selectedTab = state.selectedTab,
                            onSelectTab = selectTabWithHaptics,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = state.selectedCatalogTitle != null,
        enter = GrafenoTransitions.overlayEnter(visualConfig),
        exit = GrafenoTransitions.overlayExit(visualConfig),
    ) {
        state.selectedCatalogTitle?.let { activeTitle ->
            TitleDetailOverlay(
                title = activeTitle,
                onClose = viewModel::closeTitleDetail,
                onPlayVideo = onOpenPlayer,
                onEditVideo = viewModel::openMetadataEditor,
                onAutoIdentifyVideo = { target ->
                    viewModel.openMetadataEditor(target)
                    viewModel.lookupMetadataForEditor(allowAi = true)
                },
                onDisableDemo = {
                    viewModel.updateEnableDemoVideo(false)
                    viewModel.closeTitleDetail()
                },
                onEnsureEpisodeClips = viewModel::ensureEpisodeClips,
            )
        }
    }

    val bannerKey = state.statusBanner to state.statusBannerId
    LaunchedEffect(bannerKey) {
        if (state.statusBanner != null) {
            delay(3400L)
            viewModel.dismissBanner()
        }
    }

    val hasLeftBackButton = state.selectedCatalogTitle != null ||
        (state.selectedTab == LibraryTab.SETTINGS && state.settingsSubpage != SettingsSubpage.HUB)
    val needsHomeTopBarClearance = state.selectedCatalogTitle == null &&
        state.selectedTab == LibraryTab.HOME
    val floatingPillTopClearance by animateDpAsState(
        targetValue = if (needsHomeTopBarClearance) 66.dp else 14.dp,
        animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
        label = "floating_notification_top_clearance",
    )
    val floatingPillStartClearance by animateDpAsState(
        targetValue = if (hasLeftBackButton) 74.dp else 16.dp,
        animationSpec = GrafenoTransitions.dpSpec(visualConfig, baseMs = 200),
        label = "floating_notification_start_clearance",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                start = if (isExpandedWidth && state.selectedCatalogTitle == null) 80.dp else 0.dp,
                top = floatingPillTopClearance,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        GrafenoFloatingNotificationPill(
            message = state.statusBanner,
            notificationId = state.statusBannerId,
            onDismiss = viewModel::dismissBanner,
            startClearance = floatingPillStartClearance,
            endClearance = 16.dp,
            slotHeight = 48.dp,
            pillTestTag = "top_status_banner",
        )
    }

    state.editingVideo?.let { targetVideo ->
        MetadataEditorSheet(
            video = targetVideo,
            settings = state.settings,
            hasSafWriteAccess = state.editingHasSafWrite,
            seriesEpisodeCount = state.editingSeriesEpisodeCount,
            lookupState = state.metadataLookupState,
            coverLookupState = state.coverLookupState,
            onDismiss = viewModel::closeMetadataEditor,
            onLookup = { allowAi, editorContext ->
                viewModel.lookupMetadataForEditor(allowAi = allowAi, editorContext = editorContext)
            },
            onLookupCovers = { allowAi, editorContext ->
                viewModel.lookupCoversForEditor(allowAi = allowAi, editorContext = editorContext)
            },
            onResetLookup = viewModel::resetMetadataLookupState,
            onResetCoverLookup = viewModel::resetCoverLookupState,
            onSave = viewModel::saveVideoMetadata,
            onRequestRelinkFolder = { folderPicker.launch(null) },
        )
    }

    val oracleWinner = state.cineOracleWinner
    if (state.isCineOracleOpen && oracleWinner != null) {
        CineOracleDialog(
            candidates = state.cineOracleCandidates,
            winner = oracleWinner,
            spinId = state.cineOracleSpinId,
            onPlay = { uri ->
                viewModel.dismissCineOracle()
                onOpenPlayer(uri)
            },
            onRespin = viewModel::respinCineOracle,
            onDismiss = viewModel::dismissCineOracle,
        )
    }

    if (state.showCinephilePassport) {
        CinephilePassportSheet(
            stats = state.watchStatistics,
            catalogTitles = state.catalogTitles,
            onDismiss = viewModel::dismissCinephilePassport,
        )
    }

    if (showHttpsStreamDialog) {
        HttpsStreamDialog(
            onDismiss = { showHttpsStreamDialog = false },
            onAddStream = { rawUrl, customTitle, category, onError ->
                viewModel.addHttpsStream(
                    rawUrl = rawUrl,
                    customTitle = customTitle,
                    category = category,
                    onSuccess = { item ->
                        showHttpsStreamDialog = false
                        onOpenPlayer(item.uri)
                    },
                    onError = onError,
                )
            },
        )
    }
}

@Composable
private fun SeriesTabContent(
    state: LibraryUiState,
    columns: Int,
    bottomPadding: Dp,
    onSelectSeries: (SeriesGroup) -> Unit,
) {
    val spacing = LocalGrafenoVisualConfig.current.cardDensity.gridSpacingDp.dp
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val noirEnabled = state.settings.easterEggHomeFilter == EasterEggHomeFilter.NOIR
    val matrixEnabled = state.settings.easterEggHomeFilter == EasterEggHomeFilter.MATRIX
    Box(
        modifier = Modifier
            .fillMaxSize()
            .grafenoCinemaNoirFilter(noirEnabled),
    ) {
        MatrixPhosphorCascadeOverlay(enabled = matrixEnabled)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = statusBarTop + 16.dp, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing + 2.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(state.seriesGroups, key = { _, it -> it.groupKey }) { index, series ->
                SeriesPosterCard(
                    series = series,
                    onClick = { onSelectSeries(series) },
                    modifier = Modifier.grafenoStaggeredEntrance(index),
                )
            }
        }
    }
}

@Composable
private fun FloatingLiquidBottomBar(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = remember {
        listOf(
            Triple(LibraryTab.HOME, R.string.tab_home, Icons.Rounded.Home),
            Triple(LibraryTab.SERIES, R.string.tab_series, Icons.Rounded.LiveTv),
            Triple(LibraryTab.STATS, R.string.tab_stats, Icons.Rounded.BarChart),
            Triple(LibraryTab.SETTINGS, R.string.tab_settings, Icons.Rounded.Tune),
        )
    }

    val visualConfig = LocalGrafenoVisualConfig.current
    FrostedGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp),
        shape = RoundedCornerShape(30.dp),
        containerAlpha = if (visualConfig.isLight) 0.90f else 0.78f,
        tintColor = if (visualConfig.isLight) PearlSurface else visualConfig.glassSurfaceTint,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
        ) {
            val slotWidth = maxWidth / tabs.size.toFloat()
            val selectedIndex = tabs.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)

            val isExtravagant = visualConfig.animationExtravagance == AnimationExtravaganceLevel.EXTRAVAGANT
            val isLiquidGlass = visualConfig.isLiquidGlassActive
            val targetOffset = slotWidth * selectedIndex
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = GrafenoTransitions.dpSpec(
                    config = visualConfig,
                    baseMs = if (isLiquidGlass) 260 else 240,
                    dampingRatio = when {
                        isLiquidGlass -> 0.62f
                        isExtravagant -> 0.65f
                        else -> 0.76f
                    },
                    stiffness = when {
                        isLiquidGlass -> 360f
                        isExtravagant -> 380f
                        else -> 430f
                    },
                ),
                label = "liquid_pill_offset",
            )

            val travelFraction = if (isLiquidGlass &&
                !visualConfig.reduceMotion &&
                visualConfig.motionProfile != MotionProfile.INSTANT &&
                slotWidth.value > 0f
            ) {
                (kotlin.math.abs((targetOffset - indicatorOffset).value) / slotWidth.value).coerceIn(0f, 1.5f)
            } else {
                0f
            }
            val lensStretchX = 1f + (travelFraction * (0.24f + visualConfig.liquidGlassIntensity * 0.14f)).coerceIn(0f, 0.42f)
            val lensSquashY = 1f - (travelFraction * 0.10f).coerceIn(0f, 0.14f)

            val activeAccent = visualConfig.accentColor
            val capsuleBorderBrush = if (isLiquidGlass) {
                val intensityBoost = (0.38f + visualConfig.liquidGlassIntensity * 0.52f).coerceIn(0.35f, 0.92f)
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = intensityBoost),
                        activeAccent.copy(alpha = (intensityBoost * 0.9f).coerceIn(0.25f, 0.85f)),
                        visualConfig.secondaryAccentColor.copy(alpha = (intensityBoost * 0.75f).coerceIn(0.20f, 0.75f)),
                        Color.White.copy(alpha = (intensityBoost * 0.65f).coerceIn(0.20f, 0.65f)),
                    ),
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = if (visualConfig.isLight) 0.40f else 0.48f),
                        activeAccent.copy(alpha = if (visualConfig.isLight) 0.10f else 0.12f),
                    ),
                )
            }

            // Sliding liquid glass capsule indicator
            Surface(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .height(54.dp)
                    .graphicsLayer {
                        scaleX = lensStretchX
                        scaleY = lensSquashY
                    }
                    .grafenoDualChromaticBorder(cornerRadius = 24.dp, strokeWidth = 1.25.dp)
                    .grafenoAnamorphicAccentSweep(cornerRadius = 24.dp)
                    .grafenoSpecularSheen(
                        accentColor = activeAccent,
                        cornerRadius = 24.dp,
                        enabled = if (isLiquidGlass) true else null,
                    ),
                shape = RoundedCornerShape(24.dp),
                color = activeAccent.copy(
                    alpha = when {
                        isLiquidGlass && visualConfig.isLight -> 0.16f + visualConfig.liquidGlassIntensity * 0.08f
                        isLiquidGlass -> 0.18f + visualConfig.liquidGlassIntensity * 0.10f
                        visualConfig.isLight -> 0.13f
                        else -> 0.16f
                    },
                ),
                border = BorderStroke(
                    width = if (isLiquidGlass) 1.25.dp else 1.dp,
                    brush = capsuleBorderBrush,
                ),
            ) {}

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { (tab, labelRes, icon) ->
                    val isSelected = tab == selectedTab
                    LiquidPillItem(
                        label = stringResource(labelRes),
                        icon = icon,
                        selected = isSelected,
                        testTag = "tab_${tab.name.lowercase()}",
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.width(slotWidth),
                    )
                }
            }
        }
    }
}

@Composable
private fun DockedFrostedBottomBar(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = remember {
        listOf(
            Triple(LibraryTab.HOME, R.string.tab_home, Icons.Rounded.Home),
            Triple(LibraryTab.SERIES, R.string.tab_series, Icons.Rounded.LiveTv),
            Triple(LibraryTab.STATS, R.string.tab_stats, Icons.Rounded.BarChart),
            Triple(LibraryTab.SETTINGS, R.string.tab_settings, Icons.Rounded.Tune),
        )
    }
    val visualConfig = LocalGrafenoVisualConfig.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (visualConfig.isLight) PearlSurface.copy(alpha = 0.94f) else Color(0xEB0B111E),
        border = BorderStroke(1.dp, visualConfig.subtleBorderColor),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (tab, labelRes, icon) ->
                val isSelected = tab == selectedTab
                LiquidPillItem(
                    label = stringResource(labelRes),
                    icon = icon,
                    selected = isSelected,
                    testTag = "tab_${tab.name.lowercase()}",
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LiquidPillItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val visualConfig = LocalGrafenoVisualConfig.current
    val iconScale by animateFloatAsState(
        targetValue = if (selected) {
            if (visualConfig.isLiquidGlassActive) 1.18f else 1.12f
        } else 0.98f,
        animationSpec = GrafenoTransitions.floatSpec(
            config = visualConfig,
            baseMs = 200,
            dampingRatio = if (visualConfig.isLiquidGlassActive) 0.56f else 0.68f,
        ),
        label = "pill_icon_scale",
    )
    val activeAccent = visualConfig.accentColor
    val contentColor by animateColorAsState(
        targetValue = if (selected) activeAccent else visualConfig.inkSecondary,
        animationSpec = GrafenoTransitions.colorSpec(visualConfig, baseMs = 180),
        label = "pill_color",
    )

    Column(
        modifier = modifier
            .height(54.dp)
            .grafenoLiquidTouchPulse(
                interactionSource = interactionSource,
                cornerRadius = 24.dp,
            )
            .grafenoPrismaticTapRipple(cornerRadius = 24.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GrafenoEnhancedIcon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LibraryNavigationRail(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit,
) {
    val visualConfig = LocalGrafenoVisualConfig.current
    NavigationRail(
        containerColor = if (visualConfig.isLight) PearlSurface.copy(alpha = 0.88f) else Color(0xAA0A0F1A),
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        val activeAccent = visualConfig.accentColor
        val colors = NavigationRailItemDefaults.colors(
            selectedIconColor = activeAccent,
            selectedTextColor = activeAccent,
            indicatorColor = activeAccent.copy(alpha = if (visualConfig.isLight) 0.13f else 0.16f),
            unselectedIconColor = visualConfig.inkSecondary,
            unselectedTextColor = visualConfig.inkSecondary,
        )
        NavigationRailItem(
            selected = selectedTab == LibraryTab.HOME,
            onClick = { onSelectTab(LibraryTab.HOME) },
            icon = { GrafenoEnhancedIcon(Icons.Rounded.Home, contentDescription = stringResource(R.string.tab_home)) },
            label = { Text(stringResource(R.string.tab_home)) },
            colors = colors,
        )
        NavigationRailItem(
            selected = selectedTab == LibraryTab.SERIES,
            onClick = { onSelectTab(LibraryTab.SERIES) },
            icon = { GrafenoEnhancedIcon(Icons.Rounded.LiveTv, contentDescription = stringResource(R.string.tab_series)) },
            label = { Text(stringResource(R.string.tab_series)) },
            colors = colors,
        )
        NavigationRailItem(
            selected = selectedTab == LibraryTab.STATS,
            onClick = { onSelectTab(LibraryTab.STATS) },
            icon = { GrafenoEnhancedIcon(Icons.Rounded.BarChart, contentDescription = stringResource(R.string.tab_stats)) },
            label = { Text(stringResource(R.string.tab_stats)) },
            colors = colors,
        )
        NavigationRailItem(
            selected = selectedTab == LibraryTab.SETTINGS,
            onClick = { onSelectTab(LibraryTab.SETTINGS) },
            icon = { GrafenoEnhancedIcon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.tab_settings)) },
            label = { Text(stringResource(R.string.tab_settings)) },
            colors = colors,
        )
    }
}
