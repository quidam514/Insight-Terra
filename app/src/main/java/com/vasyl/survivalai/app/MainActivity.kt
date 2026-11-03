package com.vasyl.survivalai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vasyl.survivalai.R
import com.vasyl.survivalai.app.home.HomeScreen
import com.vasyl.survivalai.app.home.homeRoute
import com.vasyl.survivalai.core.common.model.SupportedModelFamily
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.storage.DeviceCapabilityAnalyzer
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppHairline
import com.vasyl.survivalai.core.ui.components.AppTopBar
import com.vasyl.survivalai.core.ui.components.AppTopBarLogo
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBackground
import com.vasyl.survivalai.core.ui.theme.AppBackgroundDeep
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import com.vasyl.survivalai.core.ui.theme.AppTheme
import com.vasyl.survivalai.feature.chat.ChatScreen
import com.vasyl.survivalai.feature.chat.chatRoute
import com.vasyl.survivalai.feature.maps.MapsScreen
import com.vasyl.survivalai.feature.maps.mapsFullscreenRoute
import com.vasyl.survivalai.feature.maps.mapsRoute
import com.vasyl.survivalai.feature.meshchat.MeshRoutes
import com.vasyl.survivalai.feature.meshchat.meshChatRoute
import com.vasyl.survivalai.feature.meshchat.ui.MeshChatScreen
import com.vasyl.survivalai.feature.meshchat.ui.MeshConversationScreen
import com.vasyl.survivalai.feature.meshchat.ui.MeshSettingsScreen
import com.vasyl.survivalai.feature.meshchat.ui.NearbyPeersScreen
import com.vasyl.survivalai.feature.onboarding.OnboardingRoute
import com.vasyl.survivalai.feature.packs.InsightStoreScreen
import com.vasyl.survivalai.feature.packs.PacksScreen
import com.vasyl.survivalai.feature.packs.insightStoreRoute
import com.vasyl.survivalai.feature.packs.packsRoute
import com.vasyl.survivalai.feature.settings.AgentSettingsScreen
import com.vasyl.survivalai.feature.settings.MapsSettingsScreen
import com.vasyl.survivalai.feature.settings.PackageStoreScreen
import com.vasyl.survivalai.feature.settings.SETTINGS_AGENT_ROUTE
import com.vasyl.survivalai.feature.settings.SETTINGS_MAPS_ROUTE
import com.vasyl.survivalai.feature.settings.SETTINGS_PACKAGE_STORE_ROUTE
import com.vasyl.survivalai.feature.settings.SettingsScreen
import com.vasyl.survivalai.feature.settings.SettingsViewModel
import com.vasyl.survivalai.feature.settings.settingsRoute
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // The app is dark-only, so system bars must not follow the device theme: a light-mode phone would
        // otherwise draw dark status icons and a light navigation bar over the dark UI.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            AppTheme {
                SurvivalAppRoot()
            }
        }
    }
}

private data class BottomDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

data class MainUiState(
    val preferences: AppPreferences = AppPreferences(),
    val setupReady: Boolean = false,
    val preferencesLoaded: Boolean = false,
)

internal data class ShellChromeState(
    val showTopBar: Boolean,
    val showBottomBar: Boolean,
)

internal enum class NavigationRouteMode {
    Root,
    Stack,
}

internal fun routeBelongsToRootFamily(route: String?, rootRoute: String): Boolean =
    route == rootRoute || route?.startsWith("$rootRoute/") == true

internal enum class TabTapAction {
    None,
    PopToRoot,
    Switch,
}

private val shellTabRoutes = listOf(homeRoute, chatRoute, meshChatRoute, mapsRoute, settingsRoute)

internal fun navigationModeForRoute(route: String): NavigationRouteMode =
    if (route in shellTabRoutes) NavigationRouteMode.Root else NavigationRouteMode.Stack

/** Library and Store have no tab of their own, so they stay under the tab they were opened from. */
internal fun selectedTabForRoute(route: String?, lastTab: String): String =
    shellTabRoutes.firstOrNull { tab -> routeBelongsToRootFamily(route, tab) } ?: lastTab

internal fun tabTapActionFor(tab: String, currentRoute: String?, selectedTab: String): TabTapAction = when {
    tab == currentRoute -> TabTapAction.None
    tab == selectedTab -> TabTapAction.PopToRoot
    else -> TabTapAction.Switch
}

internal fun routeShowsBackArrow(route: String?): Boolean = route != null && route !in shellTabRoutes

private val HomeLogoHeight = 88.dp
private val HomeLogoHeightCompact = 48.dp
private val CompactWindowHeight = 480.dp
private val TabLogoHeight = 48.dp

/** Tab routes carry the Insight Terra logo in the top bar; nested routes keep the back arrow and title. */
internal fun routeShowsLogo(route: String?): Boolean = route != null && route in shellTabRoutes

/** Home gets the tall brand header; other tabs a smaller logo beside their title; nested routes none. */
private fun topBarLogoHeightFor(route: String?, windowHeight: Dp): Dp? = when {
    !routeShowsLogo(route) -> null
    route == homeRoute -> if (windowHeight < CompactWindowHeight) HomeLogoHeightCompact else HomeLogoHeight
    else -> TabLogoHeight
}

/** Home shows the logo alone, since the logo already says where you are. */
internal fun topBarTitleFor(route: String?): String = if (route == homeRoute) "" else routeLabel(route)

internal fun shellChromeStateForRoute(route: String?): ShellChromeState = when (route) {
    mapsFullscreenRoute -> ShellChromeState(
        showTopBar = false,
        showBottomBar = false,
    )
    mapsRoute -> ShellChromeState(
        showTopBar = false,
        showBottomBar = true,
    )
    else -> ShellChromeState(
        showTopBar = true,
        showBottomBar = true,
    )
}

@HiltViewModel
class MainViewModel @Inject constructor(
    preferencesRepository: AppPreferencesRepository,
    agentRepository: AgentRepository,
    mapPackLifecycleManager: MapPackLifecycleManager,
    deviceCapabilityAnalyzer: DeviceCapabilityAnalyzer,
) : ViewModel() {
    // The capability scan is slow, so it runs off the main thread; until it answers, a chat model is required.
    private val requiresChatModel: Flow<Boolean> = flow {
        emit(
            runCatching {
                deviceCapabilityAnalyzer.analyze().supportedModels
                    .any { model -> model.family == SupportedModelFamily.Chat }
            }.getOrDefault(true),
        )
    }
        .flowOn(Dispatchers.Default)
        .onStart { emit(true) }

    val uiState: StateFlow<MainUiState> = combine(
        preferencesRepository.observePreferences(),
        agentRepository.observeActiveAgent(),
        mapPackLifecycleManager.observeCatalogState(),
        requiresChatModel,
    ) { preferences, activeAgent, mapCatalog, requiresChatModel ->
        val modelReady = activeAgent != null &&
            activeAgent.packLocalPath.isNotBlank() &&
            File(activeAgent.packLocalPath).exists()
        val modelRequirementSatisfied = !requiresChatModel || modelReady
        val mapRequirementSatisfied = mapCatalog.renderReadyPacks.isNotEmpty()
        MainUiState(
            preferences = preferences,
            setupReady = isSetupReady(
                modelRequirementSatisfied = modelRequirementSatisfied,
                mapRequirementSatisfied = mapRequirementSatisfied,
            ),
            preferencesLoaded = true,
        )
    }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            MainUiState(),
        )
}

@Composable
fun SurvivalAppRoot(viewModel: MainViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    // Saved so rotation and process restore do not replay the splash; a real cold start begins false.
    var splashFinished by rememberSaveable { mutableStateOf(false) }
    // A restored session starts finished but with a fresh view model, so it still waits for preferences.
    val restoredSession = remember { splashFinished }
    val stage = rootStageFor(
        splashFinished = splashFinished,
        preferencesLoaded = uiState.preferencesLoaded,
        onboardingComplete = uiState.preferences.onboardingComplete,
    )

    Crossfade(
        targetState = stage,
        animationSpec = tween(RootFadeMillis),
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        label = "root",
    ) { visibleStage ->
        when (visibleStage) {
            RootStage.Splash -> StartupSplash(
                preferencesLoaded = uiState.preferencesLoaded,
                skipHold = restoredSession,
                onFinished = { splashFinished = true },
            )
            RootStage.Onboarding -> OnboardingRoute()
            RootStage.Shell -> SurvivalShell(setupReady = uiState.setupReady)
        }
    }
}

@Composable
private fun SurvivalShell(setupReady: Boolean) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var lastTab by rememberSaveable { mutableStateOf(homeRoute) }
    val selectedTab = selectedTabForRoute(currentRoute, lastTab)
    SideEffect { lastTab = selectedTab }
    val navigateTo: (String) -> Unit = { route ->
        // A tab can restore a saved Library or Store screen, whose route does not identify the tab.
        if (navigationModeForRoute(route) == NavigationRouteMode.Root) lastTab = route
        navController.navigateToDestination(route)
    }
    val shellChrome = remember(currentRoute) {
        shellChromeStateForRoute(currentRoute)
    }
    val destinations = buildList {
        add(BottomDestination(homeRoute, stringResource(R.string.destination_home), Icons.Outlined.Home))
        add(BottomDestination(chatRoute, stringResource(R.string.destination_agent), Icons.Outlined.AutoAwesome))
        add(BottomDestination(meshChatRoute, stringResource(R.string.destination_mesh), Icons.Outlined.Forum))
        add(BottomDestination(mapsRoute, stringResource(R.string.destination_maps), Icons.Outlined.Map))
        add(BottomDestination(settingsRoute, stringResource(R.string.destination_settings), Icons.Outlined.Settings))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = if (!shellChrome.showTopBar) {
                {}
            } else {
                {
                    InsightTerraTopBar(
                        currentRoute = currentRoute,
                        setupReady = setupReady,
                        onNavigateBack = navController::navigateUpIfResumed,
                    )
                }
            },
            bottomBar = if (!shellChrome.showBottomBar) {
                {}
            } else {
                {
                    SurvivalBottomBar(
                        selectedTab = selectedTab,
                        destinations = destinations,
                        onTabClick = { tab ->
                            val action = tabTapActionFor(tab, currentRoute, selectedTab)
                            when (action) {
                                TabTapAction.None -> Unit
                                TabTapAction.PopToRoot ->
                                    if (!navController.popBackStack(tab, inclusive = false)) navigateTo(tab)
                                TabTapAction.Switch -> navigateTo(tab)
                            }
                        },
                    )
                }
            },
        ) { paddingValues ->
            NavHost(
                navController = navController,
                startDestination = homeRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    // Tell nested screens the Scaffold already handled these insets, otherwise their own
                    // navigationBarsPadding()/imePadding() would be added on top of the bottom bar.
                    .consumeWindowInsets(paddingValues),
                // The old screen is gone before the new one appears, so their text never overlaps.
                enterTransition = { fadeIn(tween(ScreenFadeInMillis, delayMillis = ScreenFadeOutMillis)) },
                exitTransition = { fadeOut(tween(ScreenFadeOutMillis)) },
            ) {
                composable(homeRoute) {
                    HomeScreen(
                        onOpenChat = { navigateTo(chatRoute) },
                        onOpenMaps = { navigateTo(mapsRoute) },
                        onOpenLibrary = { navigateTo(packsRoute) },
                        onOpenCatalog = { navigateTo(insightStoreRoute) },
                        onOpenSettings = { navigateTo(settingsRoute) },
                    )
                }
                composable(chatRoute) {
                    ChatScreen(
                        onOpenSettings = { navigateTo(settingsRoute) },
                    )
                }
                composable(meshChatRoute) {
                    MeshChatScreen(
                        onOpenNearby = { navigateTo(MeshRoutes.nearby) },
                        onOpenSettings = { navigateTo(MeshRoutes.settings) },
                        onOpenConversation = { conversationId ->
                            navigateTo(MeshRoutes.conversationRoute(conversationId))
                        },
                    )
                }
                composable(MeshRoutes.nearby) {
                    NearbyPeersScreen(
                        onOpenConversation = { conversationId ->
                            navigateTo(MeshRoutes.conversationRoute(conversationId))
                        },
                    )
                }
                composable(MeshRoutes.settings) {
                    MeshSettingsScreen()
                }
                composable(MeshRoutes.conversationPattern) {
                    MeshConversationScreen()
                }
                composable(mapsRoute) {
                    MapsScreen(
                        onEnterFullscreen = { navigateTo(mapsFullscreenRoute) },
                        onOpenChat = { navigateTo(chatRoute) },
                        onOpenPacks = { navigateTo(packsRoute) },
                        onOpenInsightStore = { navigateTo(insightStoreRoute) },
                    )
                }
                composable(mapsFullscreenRoute) {
                    MapsScreen(
                        fullscreen = true,
                        onExitFullscreen = navController::navigateUpIfResumed,
                        onOpenChat = { navigateTo(chatRoute) },
                        onOpenPacks = { navigateTo(packsRoute) },
                        onOpenInsightStore = { navigateTo(insightStoreRoute) },
                    )
                }
                composable(settingsRoute) {
                    SettingsScreen(
                        onOpenAgent = { navigateTo(SETTINGS_AGENT_ROUTE) },
                        onOpenMaps = { navigateTo(SETTINGS_MAPS_ROUTE) },
                        onOpenPackageStore = { navigateTo(SETTINGS_PACKAGE_STORE_ROUTE) },
                        onOpenLibrary = { navigateTo(packsRoute) },
                        onOpenStore = { navigateTo(insightStoreRoute) },
                    )
                }
                composable(SETTINGS_AGENT_ROUTE) { entry ->
                    // Shared with the Settings root so edits survive moving between its pages.
                    val settingsEntry = remember(entry) { navController.backStackEntryOr(settingsRoute, entry) }
                    AgentSettingsScreen(
                        viewModel = hiltViewModel(settingsEntry),
                        onBack = navController::navigateUpIfResumed,
                        onOpenPackageStore = { navigateTo(SETTINGS_PACKAGE_STORE_ROUTE) },
                    )
                }
                composable(SETTINGS_MAPS_ROUTE) { entry ->
                    val settingsEntry = remember(entry) { navController.backStackEntryOr(settingsRoute, entry) }
                    MapsSettingsScreen(
                        viewModel = hiltViewModel(settingsEntry),
                        onBack = navController::navigateUpIfResumed,
                    )
                }
                composable(SETTINGS_PACKAGE_STORE_ROUTE) {
                    val settingsViewModel: SettingsViewModel = hiltViewModel()
                    PackageStoreScreen(settingsViewModel = settingsViewModel)
                }
                composable(packsRoute) { PacksScreen(onOpenStore = { navigateTo(insightStoreRoute) }) }
                composable(insightStoreRoute) { InsightStoreScreen() }
            }
        }
    }
}

/** The entry for [route] if it is on the back stack, otherwise [fallback], so deep links never crash. */
internal fun NavController.backStackEntryOr(route: String, fallback: NavBackStackEntry): NavBackStackEntry =
    runCatching { getBackStackEntry(route) }.getOrDefault(fallback)

private const val BOTTOM_BAR_MAX_FONT_SCALE = 1.1f

internal fun isSetupReady(
    modelRequirementSatisfied: Boolean,
    mapRequirementSatisfied: Boolean,
): Boolean = modelRequirementSatisfied && mapRequirementSatisfied

internal fun shouldShowOnboarding(
    preferencesLoaded: Boolean,
    onboardingComplete: Boolean,
): Boolean = preferencesLoaded && !onboardingComplete

internal fun shouldShowStartupLoading(preferencesLoaded: Boolean): Boolean = !preferencesLoaded

@Composable
private fun InsightTerraTopBar(
    currentRoute: String?,
    setupReady: Boolean,
    onNavigateBack: () -> Unit,
) {
    val logoMotion = rememberLogoMotion(active = currentRoute == homeRoute)
    AppTopBar(
        title = topBarTitleFor(currentRoute),
        logo = topBarLogoHeightFor(currentRoute, LocalConfiguration.current.screenHeightDp.dp)?.let {
            AppTopBarLogo(
                height = it,
                centered = currentRoute == homeRoute,
                modifier = logoMotion,
            )
        },
        onBack = if (routeShowsBackArrow(currentRoute)) onNavigateBack else null,
        modifier = Modifier
            .background(AppBackground)
            .statusBarsPadding(),
        trailing = routeStatusLabel(setupReady = setupReady)?.let { status ->
            { AppBadge(text = status, tone = AppBadgeTone.Warning) }
        },
    )
}

@Composable
private fun SurvivalBottomBar(
    selectedTab: String,
    destinations: List<BottomDestination>,
    onTabClick: (String) -> Unit,
) {
    Column {
        AppHairline()
        // Five tab labels share the width, so the bar stops growing past 110% font scale.
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                density.density,
                fontScale = minOf(density.fontScale, BOTTOM_BAR_MAX_FONT_SCALE),
            ),
        ) {
            NavigationBar(
                containerColor = AppBackgroundDeep,
                contentColor = AppTextSecondary,
                tonalElevation = 0.dp,
            ) {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = destination.route == selectedTab,
                        onClick = { onTabClick(destination.route) },
                        icon = { Icon(imageVector = destination.icon, contentDescription = null) },
                        label = {
                            Text(
                                text = destination.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AppAccent,
                            selectedTextColor = AppAccent,
                            unselectedIconColor = AppTextSecondary,
                            unselectedTextColor = AppTextSecondary,
                            indicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.testTag("bottom_nav_${destination.route}"),
                    )
                }
            }
        }
    }
}

internal fun routeLabel(route: String?): String = when {
    route == homeRoute -> "Home"
    route == chatRoute -> "Assistant"
    routeBelongsToRootFamily(route, meshChatRoute) -> "Insight Mesh"
    route == mapsRoute -> "Maps"
    route == settingsRoute -> "Settings"
    route == packsRoute -> "Library"
    route == SETTINGS_PACKAGE_STORE_ROUTE -> "Downloads"
    route == SETTINGS_AGENT_ROUTE -> "My Agent"
    route == SETTINGS_MAPS_ROUTE -> "Map settings"
    route == insightStoreRoute -> "Store"
    else -> "Home"
}

/** Status chip for the top bar. Only shown while setup is incomplete; a ready app needs no badge. */
internal fun routeStatusLabel(setupReady: Boolean): String? =
    if (setupReady) null else "Needs setup"

private const val ScreenFadeOutMillis = 70
private const val RootFadeMillis = 150
private const val ScreenFadeInMillis = 150

/** The entry only resumes once its transition ends, so a double tap cannot pop two screens. */
private fun NavHostController.navigateUpIfResumed() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navigateUp()
}

private fun NavHostController.navigateToDestination(route: String) {
    if (currentDestination?.route == route) return
    when (navigationModeForRoute(route)) {
        NavigationRouteMode.Stack -> navigate(route) {
            launchSingleTop = true
        }

        NavigationRouteMode.Root -> navigate(route) {
            popUpTo(graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}
