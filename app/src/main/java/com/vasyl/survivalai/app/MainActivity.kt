package com.vasyl.survivalai.app

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.vasyl.survivalai.core.ui.icons.AppIcons
import com.vasyl.survivalai.core.ui.theme.AppTheme
import com.vasyl.survivalai.core.ui.theme.ConsoleSurface
import com.vasyl.survivalai.core.ui.theme.ConsoleSurfaceDim
import com.vasyl.survivalai.core.ui.theme.ConsolePrimary
import com.vasyl.survivalai.core.ui.theme.DmMonoFamily
import com.vasyl.survivalai.core.ui.theme.OutfitFamily
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraAccentRing
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraLogoGradientEnd
import com.vasyl.survivalai.core.ui.theme.TerraLogoGradientStart
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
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
        enableEdgeToEdge()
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
        add(BottomDestination(chatRoute, stringResource(R.string.destination_agent), AppIcons.Agent))
        add(
            BottomDestination(
                meshChatRoute,
                stringResource(R.string.destination_mesh),
                Icons.Outlined.ChatBubbleOutline,
            ),
        )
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
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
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
                    .padding(paddingValues),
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            com.vasyl.survivalai.core.ui.components.PulsingStatusDot(
                color = ConsolePrimary,
                size = 10.dp,
            )
            Text(
                text = "Loading field kit",
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OutfitFamily,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    fontSize = 14.sp,
                ),
                color = TerraTextPrimary,
                maxLines = 1,
            )
            Text(
                text = "Restoring preferences...",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                    fontFamily = OutfitFamily,
                    fontSize = 11.sp,
                ),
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
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InsightTerraTopBarMark()
            InsightTerraTopBarTitle(
                currentRoute = currentRoute,
                setupReady = setupReady,
                modifier = Modifier.weight(1f),
            )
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
            .size(28.dp)
            .background(
                Brush.linearGradient(listOf(TerraLogoGradientStart, TerraLogoGradientEnd)),
                androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_brand),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun InsightTerraTopBarTitle(
    currentRoute: String?,
    setupReady: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "INSIGHT TERRA",
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                fontFamily = OutfitFamily,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                fontSize = 8.sp,
                letterSpacing = 1.2.sp,
            ),
            color = ConsolePrimary,
            maxLines = 1,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = routeLabel(currentRoute),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OutfitFamily,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    fontSize = 13.sp,
                ),
                color = TerraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TopBarStatusPill(
                text = routeStatusLabel(currentRoute = currentRoute, setupReady = setupReady),
            )
        }
    }
}

@Composable
private fun TopBarStatusPill(text: String) {
    Surface(
        color = TerraAccentDim,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, TerraAccentRing),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                fontFamily = OutfitFamily,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                fontSize = 8.sp,
                letterSpacing = 0.8.sp,
            ),
            color = ConsolePrimary,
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
                contentDescription = "Back",
                onClick = onNavigateBack,
            )
        }
        if (currentRoute != homeRoute) {
            HeaderActionButton(
                icon = Icons.Outlined.Home,
                contentDescription = "Home",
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
        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
@Suppress("LongMethod", "MagicNumber")
private fun SurvivalBottomBar(
    navController: NavHostController,
    destinations: List<BottomDestination>,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val compactLayout = maxWidth < 420.dp

        Surface(
            color = Color(0xEA0D1016),
            contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, Color(0x0FFFFFFF)),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .navigationBarsPadding(),
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compactLayout) 6.dp else 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compactLayout) 4.dp else 8.dp),
            ) {
                destinations.forEach { destination ->
                    val selected = routeBelongsToRootFamily(currentRoute, destination.route)
                    val showLabel = !compactLayout || selected

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                navController.navigateToDestination(destination.route)
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            color = if (selected) {
                                TerraAccentDim
                            } else {
                                Color.Transparent
                            },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        ) {
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier.padding(
                                    horizontal = if (compactLayout) 10.dp else 12.dp,
                                    vertical = 4.dp,
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (showLabel) 4.dp else 0.dp),
                            ) {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (selected) {
                                        ConsolePrimary
                                    } else {
                                        TerraTextSecondary
                                    },
                                )
                                if (showLabel) {
                                    Text(
                                        text = if (compactLayout) destination.label else destination.label.uppercase(),
                                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = OutfitFamily,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                                            fontSize = 9.sp,
                                        ),
                                        color = if (selected) {
                                            ConsolePrimary
                                        } else {
                                            TerraTextSecondary
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun routeLabel(route: String?): String = when {
    route == homeRoute -> "Dashboard"
    route == chatRoute -> "Agent"
    routeBelongsToRootFamily(route, meshChatRoute) -> "Insight Mesh"
    route == mapsRoute -> "Maps"
    route == settingsRoute -> "Settings"
    route == packsRoute -> "Packages"
    route == SETTINGS_PACKAGE_STORE_ROUTE -> "Package Store"
    route == insightStoreRoute -> "Store"
    else -> "Dashboard"
}

internal fun routeStatusLabel(
    currentRoute: String?,
    setupReady: Boolean,
): String = when {
    !setupReady -> "SETUP"
    currentRoute == homeRoute -> "READY"
    else -> "Open"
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
