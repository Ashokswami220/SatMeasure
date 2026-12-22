package com.pixxelight.satmeasure.ui.navigation

import android.app.Activity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import com.pixxelight.satmeasure.utils.GlobalToastManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.map.MapAction
import com.pixxelight.satmeasure.ui.map.MapViewModel
import com.pixxelight.satmeasure.ui.map.SearchedPlace
import com.pixxelight.satmeasure.ui.paywall.PaywallScreen
import com.pixxelight.satmeasure.ui.saved.SavedScreen
import com.pixxelight.satmeasure.ui.screens.AboutUsScreen
import com.pixxelight.satmeasure.ui.screens.HowToCoordinatesScreen
import com.pixxelight.satmeasure.ui.screens.MainScreen
import com.pixxelight.satmeasure.ui.screens.TutorialScreen
import com.pixxelight.satmeasure.ui.search.SearchScreen
import com.pixxelight.satmeasure.ui.settings.BusinessBrandingScreen
import com.pixxelight.satmeasure.ui.settings.DebugToolsScreen
import com.pixxelight.satmeasure.ui.settings.SettingsScreen
import com.pixxelight.satmeasure.utils.findActivity

const val ANIM_DURATION = 260
val ANIM_EASING = FastOutSlowInEasing

@Composable
fun SatMesNavApp(
    initialShareToken: String? = null,
    initialPlotId: String? = null,
    initialOwnerId: String? = null,
    useDarkTheme: Boolean = false
) {
    // --- Bottom Sheet Configuration Variables ---
    // Portrait bottom sheet peek height
    val portraitPeekHeight = dimensionResource(id = R.dimen.dimen_245)
    // Portrait  bottom sheet expanded height ratio (percentage of screen height)
    val portraitExpandedHeightRatio = 0.5f
    // Landscape bottom sheet peek height
    val landscapePeekHeight = dimensionResource(id = R.dimen.dimen_95)
    // Landscape bottom sheet expanded height ratio (percentage of screen height)
    val landscapeExpandedHeightRatio = 0.93f

    val navController = rememberNavController()
    val context = LocalContext.current
    val activity = context.findActivity()
    val mapViewModel: MapViewModel = hiltViewModel()
    val authViewModel: AuthViewModel = hiltViewModel()

    LaunchedEffect(initialShareToken) {
        if (!initialShareToken.isNullOrBlank()) {
            mapViewModel.loadSharedMeasurementByToken(initialShareToken)
        }
    }

    LaunchedEffect(initialPlotId, initialOwnerId) {
        if (initialPlotId != null && initialOwnerId != null) {
            mapViewModel.loadSharedMeasurement(initialOwnerId, initialPlotId)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: SatMesRoutes.MAP

    // Validate live Firebase Auth session whenever the user switches screens
    LaunchedEffect(currentRoute) {
        authViewModel.validateSession()
    }

    val msgSessionEnded = stringResource(id = R.string.msg_session_ended)
    LaunchedEffect(Unit) {
        authViewModel.sessionRevokedEvent.collect {
            GlobalToastManager.showToast(
                message = msgSessionEnded,
                icon = Icons.Default.Warning,
                durationMillis = 4000L
            )
        }
    }

    val navigateToDest = { route: String ->
        if (currentRoute != route) {
            if (route == SatMesRoutes.MAP) {
                navController.popBackStack(SatMesRoutes.MAP, inclusive = false)
            } else {
                navController.navigate(route) {
                    popUpTo(SatMesRoutes.MAP) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Keep MainScreen (and its GoogleMap SurfaceView) permanently mounted and stationary
            // so opening or returning from any secondary screen never tears down, reloads, or
            // jitters the map.
            MainScreen(
                currentRoute = currentRoute,
                onNavigate = navigateToDest,
                mapViewModel = mapViewModel,
                authViewModel = authViewModel,
                useDarkTheme = useDarkTheme,
                portraitPeekHeight = portraitPeekHeight,
                portraitExpandedHeightRatio = portraitExpandedHeightRatio,
                landscapePeekHeight = landscapePeekHeight,
                landscapeExpandedHeightRatio = landscapeExpandedHeightRatio
            )

            NavHost(
                navController = navController,
                startDestination = SatMesRoutes.MAP,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    if (targetState.destination.route == SatMesRoutes.MAP) {
                        EnterTransition.None
                    } else {
                        slideInHorizontally(
                            initialOffsetX = { it },
                            animationSpec = tween(ANIM_DURATION, easing = ANIM_EASING)
                        )
                    }
                },
                exitTransition = {
                    if (initialState.destination.route == SatMesRoutes.MAP) {
                        ExitTransition.None
                    } else {
                        slideOutHorizontally(
                            targetOffsetX = { -it / 4 },
                            animationSpec = tween(ANIM_DURATION, easing = ANIM_EASING)
                        )
                    }
                },
                popEnterTransition = {
                    if (targetState.destination.route == SatMesRoutes.MAP) {
                        EnterTransition.None
                    } else {
                        slideInHorizontally(
                            initialOffsetX = { -it / 4 },
                            animationSpec = tween(ANIM_DURATION, easing = ANIM_EASING)
                        )
                    }
                },
                popExitTransition = {
                    if (initialState.destination.route == SatMesRoutes.MAP) {
                        ExitTransition.None
                    } else {
                        slideOutHorizontally(
                            targetOffsetX = { it },
                            animationSpec = tween(ANIM_DURATION, easing = ANIM_EASING)
                        )
                    }
                }
            ) {

                // 1. MAP SCREEN (transparent slot; actual MainScreen stays live underneath)
                composable(route = SatMesRoutes.MAP) {
                    var backPressedTime by remember { mutableLongStateOf(0L) }

                    // Only intercept hardware back button on the MAP screen
                    val exitMessage = stringResource(id = R.string.msg_press_back_to_exit)
                    BackHandler(enabled = currentRoute == SatMesRoutes.MAP) {
                        val currentTime = System.currentTimeMillis()
                        if (currentTime - backPressedTime < 2000) {
                            activity?.finish()
                        } else {
                            backPressedTime = currentTime
                            GlobalToastManager.showToast(
                                message = exitMessage,
                                icon = Icons.Default.Info,
                                durationMillis = 2000L
                            )
                        }
                    }
                }

            // 2. HISTORY SCREEN
            composable(route = SatMesRoutes.HISTORY) {
                SavedScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToMap = { navigateToDest(SatMesRoutes.MAP) },
                    onOpenPaywall = { navController.navigate(SatMesRoutes.PAYWALL) },
                    onOpenTutorial = { navController.navigate(SatMesRoutes.TUTORIAL) },
                    mapViewModel = mapViewModel
                )
            }

            // 3. SETTINGS SCREEN
            composable(route = SatMesRoutes.SETTINGS) {
                SettingsScreen(
                    onBackClick = { navController.popBackStack() },
                    onOpenPaywall = { navController.navigate(SatMesRoutes.PAYWALL) },
                    onOpenBusinessBranding = { navController.navigate(SatMesRoutes.BUSINESS_BRANDING) },
                    onOpenDebugTools = { navController.navigate(SatMesRoutes.DEBUG_TOOLS) },
                    authViewModel = authViewModel
                )
            }

            // 3a. PDF BUSINESS BRANDING SCREEN
            composable(route = SatMesRoutes.BUSINESS_BRANDING) {
                BusinessBrandingScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            // 3b. DEBUG PLAN TESTER (only reachable in BuildConfig.DEBUG)
            composable(route = SatMesRoutes.DEBUG_TOOLS) {
                DebugToolsScreen(
                    onBackClick = { navController.popBackStack() },
                    onOpenPaywall = { navController.navigate(SatMesRoutes.PAYWALL) }
                )
            }

            // 4. PAYWALL SCREEN
            composable(route = SatMesRoutes.PAYWALL) {
                PaywallScreen(
                    onBackClick = { navController.popBackStack() },
                    onOpenBusinessBranding = { navController.navigate(SatMesRoutes.BUSINESS_BRANDING) },
                    authViewModel = authViewModel
                )
            }

            // 5. ABOUT US SCREEN
            composable(route = SatMesRoutes.ABOUT_US) {
                AboutUsScreen(onBackClick = { navController.popBackStack() })
            }

            // 6. TUTORIAL SCREEN
            composable(route = SatMesRoutes.TUTORIAL) {
                TutorialScreen(onBackClick = { navController.popBackStack() })
            }

            // 7. SEARCH SCREEN
            composable(route = SatMesRoutes.SEARCH) {
                val mapUiState by mapViewModel.uiState.collectAsState()
                SearchScreen(
                    onBackClick = { navController.popBackStack() },
                    onHowToClick = { navController.navigate(SatMesRoutes.HOW_TO) },
                    onPlaceSelected = { name, lat, lng ->
                        val point = GeoPoint(lat, lng)
                        mapViewModel.onAction(MapAction.SetSearchedPlace(SearchedPlace(name, point)))
                        mapViewModel.onAction(MapAction.SetCameraTargetBounds(listOf(point)))
                        navController.popBackStack()
                    },
                    currentUserLocation = mapUiState.currentUserLocation
                )
            }

                // 8. HOW TO GET COORDINATES SCREEN
                composable(route = SatMesRoutes.HOW_TO) {
                    HowToCoordinatesScreen(onBackClick = { navController.popBackStack() })
                }
            }
        }
    }
}