package com.example.ui.navigation

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.di.AppContainer
import com.example.ui.library.LibraryScreen
import com.example.ui.library.LibraryViewModel
import com.example.ui.player.PlayerScreen
import com.example.ui.player.PlayerViewModel
import com.example.ui.theme.GrafenoTransitions
import com.example.ui.theme.LocalGrafenoVisualConfig
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

@Serializable
data class PlayerRoute(val videoUri: String)

@Composable
fun GrafenoNavHost(
    navController: NavHostController,
    container: AppContainer,
    windowSizeClass: WindowSizeClass,
    isInPipMode: Boolean,
    externalVideoUri: String?,
    onExternalVideoConsumed: () -> Unit,
    onPlayerActiveChanged: (Boolean) -> Unit,
    onVaultSecurityChanged: (Boolean) -> Unit = {},
    onPlayerSecurityChanged: (Boolean) -> Unit = {},
    onFocusedPosterChanged: (Long?, String?) -> Unit = { _, _ -> },
) {
    val visualConfig = LocalGrafenoVisualConfig.current

    LaunchedEffect(externalVideoUri) {
        if (!externalVideoUri.isNullOrBlank()) {
            navController.navigate(PlayerRoute(externalVideoUri)) {
                launchSingleTop = true
            }
            onExternalVideoConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = LibraryRoute,
        enterTransition = { GrafenoTransitions.navEnter(this, visualConfig) },
        exitTransition = { GrafenoTransitions.navExit(this, visualConfig) },
        popEnterTransition = { GrafenoTransitions.navPopEnter(this, visualConfig) },
        popExitTransition = { GrafenoTransitions.navPopExit(this, visualConfig) },
    ) {
        composable<LibraryRoute> {
            LaunchedEffect(Unit) { onPlayerActiveChanged(false) }
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.Factory(
                    repository = container.libraryRepository,
                    preferences = container.preferences,
                    supervisor = container.supervisor,
                    telemetryFlow = container.liveTelemetry,
                    isSystemReduceAnimations = container::isSystemReduceAnimationsEnabled,
                    cacheRootDir = container.cacheRootDir,
                    errorStore = container.diagnosticsErrorStore,
                ),
            )
            LibraryScreen(
                viewModel = libraryViewModel,
                windowSizeClass = windowSizeClass,
                onOpenPlayer = { uri ->
                    navController.navigate(PlayerRoute(uri)) {
                        launchSingleTop = true
                    }
                },
                onFocusedPosterChanged = onFocusedPosterChanged,
                onVaultSecurityChanged = onVaultSecurityChanged,
            )
        }

        composable<PlayerRoute> { backStackEntry ->
            val route: PlayerRoute = backStackEntry.toRoute()
            LaunchedEffect(Unit) { onPlayerActiveChanged(true) }
            val playerViewModel: PlayerViewModel = viewModel(
                factory = PlayerViewModel.Factory(
                    repository = container.libraryRepository,
                    playerSandbox = container.playerSandbox,
                    offlineLiveSubtitleSandbox = container.offlineLiveSubtitleSandbox,
                    preferences = container.preferences,
                    supervisor = container.supervisor,
                ),
            )
            PlayerScreen(
                videoUri = route.videoUri,
                viewModel = playerViewModel,
                isInPipMode = isInPipMode,
                onNavigateBack = {
                    onPlayerActiveChanged(false)
                    onPlayerSecurityChanged(false)
                    if (navController.currentBackStackEntry == backStackEntry) {
                        if (!navController.popBackStack()) {
                            navController.navigate(LibraryRoute) {
                                launchSingleTop = true
                            }
                        }
                    }
                },
                onPrivateVideoSecurityChanged = onPlayerSecurityChanged,
            )
        }
    }
}
