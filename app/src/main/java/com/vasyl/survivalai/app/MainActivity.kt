package com.vasyl.survivalai.app

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.ui.components.terraScreenBrush
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.common.model.SupportedModelFamily
import com.vasyl.survivalai.core.storage.DeviceCapabilityAnalyzer
import com.vasyl.survivalai.core.ui.theme.AppTheme
import com.vasyl.survivalai.core.ui.theme.ConsolePrimary
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraLogoGradientEnd
import com.vasyl.survivalai.core.ui.theme.TerraLogoGradientStart
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
import com.vasyl.survivalai.core.ui.theme.TerraWarn
import com.vasyl.survivalai.core.ui.theme.TerraWarnDim
import com.vasyl.survivalai.core.ui.theme.TerraWarnRing
import com.vasyl.survivalai.feature.chat.ChatScreen
import com.vasyl.survivalai.feature.chat.chatRoute
import com.vasyl.survivalai.feature.meshchat.MeshRoutes
import com.vasyl.survivalai.feature.meshchat.ui.MeshChatScreen
import com.vasyl.survivalai.feature.meshchat.ui.MeshConversationScreen
import com.vasyl.survivalai.feature.meshchat.ui.MeshSettingsScreen
import com.vasyl.survivalai.feature.meshchat.ui.NearbyPeersScreen
import com.vasyl.survivalai.feature.meshchat.meshChatRoute
import com.vasyl.survivalai.app.home.HomeScreen
import com.vasyl.survivalai.app.home.homeRoute
import com.vasyl.survivalai.feature.maps.MapsScreen
import com.vasyl.survivalai.feature.maps.mapsFullscreenRoute
import com.vasyl.survivalai.feature.maps.mapsRoute
import com.vasyl.survivalai.feature.onboarding.OnboardingRoute
import com.vasyl.survivalai.feature.packs.InsightStoreScreen
import com.vasyl.survivalai.feature.packs.PacksScreen
import com.vasyl.survivalai.feature.packs.insightStoreRoute
import com.vasyl.survivalai.feature.packs.packsRoute
import com.vasyl.survivalai.feature.settings.SettingsScreen
import com.vasyl.survivalai.feature.settings.PackageStoreScreen
import com.vasyl.survivalai.feature.settings.settingsRoute
import com.vasyl.survivalai.feature.settings.SETTINGS_PACKAGE_STORE_ROUTE
import com.vasyl.survivalai.feature.settings.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import com.vasyl.survivalai.R

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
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

internal fun navigationModeForRoute(route: String): NavigationRouteMode = when (route) {
    mapsFullscreenRoute -> NavigationRouteMode.Stack
    else -> NavigationRouteMode.Root
}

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
    private val requiresChatModel: Boolean = runCatching {
        deviceCapabilityAnalyzer.analyze().supportedModels
            .any { model -> model.family == SupportedModelFamily.Chat }
    }.getOrDefault(true)

    val uiState: StateFlow<MainUiState> = combine(
        preferencesRepository.observePreferences(),
        agentRepository.observeActiveAgent(),
        mapPackLifecycleManager.observeCatalogState(),
    ) { preferences, activeAgent, mapCatalog ->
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
    val preferences = uiState.preferences

    if (shouldShowStartupLoading(uiState.preferencesLoaded)) {
        StartupLoadingSurface()
        return
    }

    if (shouldShowOnboarding(uiState.preferencesLoaded, preferences.onboardingComplete)) {
        OnboardingRoute()
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val canNavigateBack = navController.previousBackStackEntry != null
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

    BackHandler(enabled = canNavigateBack) {
        navController.navigateUp()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush()),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = if (!shellChrome.showTopBar) {
                {}
            } else {
                {
                    InsightTerraTopBar(
                        currentRoute = currentRoute,
                        setupReady = uiState.setupReady,
                        canNavigateBack = canNavigateBack,
                        onNavigateBack = { navController.navigateUp() },
                        onNavigateHome = { navController.navigateToDestination(homeRoute) },
                    )
                }
            },
            bottomBar = if (!shellChrome.showBottomBar) {
                {}
            } else {
                {
                    SurvivalBottomBar(
                        navController = navController,
                        destinations = destinations,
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
            ) {
                composable(homeRoute) {
                    HomeScreen(
                        onOpenChat = { navController.navigateToDestination(chatRoute) },
                        onOpenMaps = { navController.navigateToDestination(mapsRoute) },
                        onOpenLibrary = { navController.navigateToDestination(packsRoute) },
                        onOpenCatalog = { navController.navigateToDestination(insightStoreRoute) },
                        onOpenSettings = { navController.navigateToDestination(settingsRoute) },
                    )
                }
                composable(chatRoute) {
                    ChatScreen(
                        onOpenSettings = { navController.navigateToDestination(settingsRoute) },
                    )
                }
                composable(meshChatRoute) {
                    MeshChatScreen(
                        onOpenNearby = { navController.navigate(MeshRoutes.nearby) },
                        onOpenSettings = { navController.navigate(MeshRoutes.settings) },
                        onOpenConversation = { conversationId ->
                            navController.navigate(MeshRoutes.conversationRoute(conversationId))
                        },
                    )
                }
                composable(MeshRoutes.nearby) {
                    NearbyPeersScreen(
                        onOpenConversation = { conversationId ->
                            navController.navigate(MeshRoutes.conversationRoute(conversationId))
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
                        onEnterFullscreen = { navController.navigateToDestination(mapsFullscreenRoute) },
                        onOpenChat = { navController.navigateToDestination(chatRoute) },
                        onOpenPacks = { navController.navigateToDestination(packsRoute) },
                        onOpenInsightStore = { navController.navigateToDestination(insightStoreRoute) },
                    )
                }
                composable(mapsFullscreenRoute) {
                    MapsScreen(
                        fullscreen = true,
                        onExitFullscreen = { navController.navigateUp() },
                        onOpenChat = { navController.navigateToDestination(chatRoute) },
                        onOpenPacks = { navController.navigateToDestination(packsRoute) },
                        onOpenInsightStore = { navController.navigateToDestination(insightStoreRoute) },
                    )
                }
                composable(settingsRoute) {
                    SettingsScreen(
                        onOpenPackageStore = { navController.navigateToDestination(SETTINGS_PACKAGE_STORE_ROUTE) },
                    )
                }
                composable(SETTINGS_PACKAGE_STORE_ROUTE) {
                    val settingsViewModel: SettingsViewModel = hiltViewModel()
                    PackageStoreScreen(
                        settingsViewModel = settingsViewModel,
                        onBack = { navController.navigateUp() },
                    )
                }
                composable(packsRoute) { PacksScreen() }
                composable(insightStoreRoute) { InsightStoreScreen() }
            }
        }
    }
}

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
private fun StartupLoadingSurface() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            com.vasyl.survivalai.core.ui.components.PulsingStatusDot(
                color = ConsolePrimary,
                size = 10.dp,
            )
            Text(
                text = stringResource(R.string.startup_loading_title),
                style = MaterialTheme.typography.titleMedium,
                color = TerraTextPrimary,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.startup_loading_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = TerraTextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun InsightTerraTopBar(
    currentRoute: String?,
    setupReady: Boolean,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateHome: () -> Unit,
) {
    Surface(
        color = TerraBase,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InsightTerraTopBarMark()
            Text(
                text = routeLabel(currentRoute),
                style = MaterialTheme.typography.titleLarge,
                color = TerraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            routeStatusLabel(setupReady = setupReady)?.let { status ->
                TopBarStatusPill(text = status)
            }
            InsightTerraTopBarActions(
                currentRoute = currentRoute,
                canNavigateBack = canNavigateBack,
                onNavigateBack = onNavigateBack,
                onNavigateHome = onNavigateHome,
            )
        }
    }
}

@Composable
private fun InsightTerraTopBarMark() {
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(
                Brush.linearGradient(listOf(TerraLogoGradientStart, TerraLogoGradientEnd)),
                RoundedCornerShape(9.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_brand),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun TopBarStatusPill(text: String) {
    Surface(
        color = TerraWarnDim,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, TerraWarnRing),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = TerraWarn,
            maxLines = 1,
        )
    }
}

@Composable
private fun InsightTerraTopBarActions(
    currentRoute: String?,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateHome: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canNavigateBack) {
            HeaderActionButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                onClick = onNavigateBack,
            )
        }
        if (currentRoute != homeRoute) {
            HeaderActionButton(
                icon = Icons.Outlined.Home,
                contentDescription = stringResource(R.string.action_home),
                onClick = onNavigateHome,
            )
        }
    }
}

@Composable
private fun HeaderActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SurvivalBottomBar(
    navController: NavHostController,
    destinations: List<BottomDestination>,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Column {
        HorizontalDivider(color = TerraBorder)
        NavigationBar(
            containerColor = TerraBase,
            contentColor = TerraTextSecondary,
            tonalElevation = 0.dp,
        ) {
            destinations.forEach { destination ->
                NavigationBarItem(
                    selected = routeBelongsToRootFamily(currentRoute, destination.route),
                    onClick = { navController.navigateToDestination(destination.route) },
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
                        selectedIconColor = ConsolePrimary,
                        selectedTextColor = ConsolePrimary,
                        unselectedIconColor = TerraTextSecondary,
                        unselectedTextColor = TerraTextSecondary,
                        indicatorColor = TerraAccentDim,
                    ),
                    modifier = Modifier.testTag("bottom_nav_${destination.route}"),
                )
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
    route == insightStoreRoute -> "Store"
    else -> "Home"
}

/** Status chip for the top bar. Only shown while setup is incomplete; a ready app needs no badge. */
internal fun routeStatusLabel(setupReady: Boolean): String? =
    if (setupReady) null else "Needs setup"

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
