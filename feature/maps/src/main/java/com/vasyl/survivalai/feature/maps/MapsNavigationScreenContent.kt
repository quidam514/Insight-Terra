package com.vasyl.survivalai.feature.maps

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBackground
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppSurface
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import com.vasyl.survivalai.core.ui.theme.AppWarning

@Composable
internal fun MapsNavigationScreenContent(
    viewModel: MapsViewModel,
    fullscreen: Boolean,
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenPacks: () -> Unit,
    onOpenInsightStore: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val headingDegrees by viewModel.headingState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pipelineStatus = remember(
        uiState.mapPacks,
        uiState.activePack,
        uiState.activeMapPackId,
        uiState.selectedPackIssue,
        uiState.renderState,
        uiState.supportingOverlayPacks,
    ) {
        buildMapPipelineStatus(uiState)
    }
    val selectableMapPacks = remember(uiState.mapPacks, uiState.renderableMapPackIds) {
        uiState.mapPacks.filter { it.id in uiState.renderableMapPackIds }
    }
    val locateControl = remember(uiState.telemetry, uiState.followGps) {
        deriveMapLocateControl(
            telemetry = uiState.telemetry,
            followGps = uiState.followGps,
        )
    }
    val bottomSheetUi = remember(
        uiState.mapPacks,
        uiState.activeMapPackId,
        uiState.selectedPlace,
        uiState.activeNavigationPlace,
        uiState.navigationWaypoints,
        uiState.navigationReplayUi,
        uiState.selectedRouteMode,
        uiState.nativeRouteGuidance,
        uiState.showGrid,
        uiState.followGps,
        pipelineStatus,
    ) {
        buildMapsBottomSheetUi(
            state = uiState,
            pipelineStatus = pipelineStatus,
        )
    }

    var snapshotRequestId by rememberSaveable { mutableIntStateOf(0) }
    var zoomInRequestId by rememberSaveable { mutableIntStateOf(0) }
    var zoomOutRequestId by rememberSaveable { mutableIntStateOf(0) }
    var overviewRouteRequestId by rememberSaveable { mutableIntStateOf(0) }
    var resetNorthUpRequestId by rememberSaveable { mutableIntStateOf(0) }
    var togglePerspectiveRequestId by rememberSaveable { mutableIntStateOf(0) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var sheetExpanded by rememberSaveable(fullscreen) { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshTrackingState()
        if (hasLocationPermission(context)) {
            viewModel.startTracking()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                viewModel.refreshTrackingState()
                if (hasLocationPermission(context)) {
                    viewModel.startTracking()
                }
            }

            override fun onResume(owner: LifecycleOwner) {
                viewModel.refreshTrackingState()
            }

            override fun onStop(owner: LifecycleOwner) {
                viewModel.stopTracking()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopTracking()
        }
    }

    val launchLocateControl = {
        when (locateControl.action) {
            MapLocateControlAction.PermissionPrompt -> {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }

            MapLocateControlAction.AppSettings -> {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }

            MapLocateControlAction.GpsSettings -> {
                context.startActivity(
                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }

            MapLocateControlAction.FollowGps -> {
                viewModel.setFollowGps(true)
            }
        }
    }

    val visibleSearchResults = remember(searchExpanded, uiState.searchQuery, uiState.searchResults, uiState.recentSearches) {
        when {
            !searchExpanded -> emptyList()
            uiState.searchQuery.isBlank() -> uiState.recentSearches.take(4)
            else -> uiState.searchResults.take(5)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
    ) {
        OfflineMapPanel(
            telemetry = uiState.telemetry,
            savedLocations = uiState.savedLocations,
            backtrackTrail = uiState.backtrackTrail,
            meshOverlay = uiState.meshOverlay,
            activeMapPack = uiState.activePack,
            supportingOverlayPacks = uiState.supportingOverlayPacks,
            activeNavigationTarget = uiState.activeNavigationPlace,
            navigationOrigin = uiState.navigationOrigin,
            navigationWaypoints = uiState.navigationWaypoints,
            selectedRouteAlternativeIndex = uiState.selectedRouteAlternativeIndex,
            selectedPlace = uiState.selectedPlace,
            followUser = uiState.followGps,
            headingUp = uiState.headingUp,
            currentViewport = uiState.currentViewport,
            showGrid = uiState.showGrid,
            mapLabelLocale = uiState.mapLabelLocale,
            searchQuery = uiState.searchQuery,
            routeMode = uiState.selectedRouteMode,
            snapshotRequestId = snapshotRequestId,
            zoomInRequestId = zoomInRequestId,
            zoomOutRequestId = zoomOutRequestId,
            overviewRouteRequestId = overviewRouteRequestId,
            resetNorthUpRequestId = resetNorthUpRequestId,
            togglePerspectiveRequestId = togglePerspectiveRequestId,
            onMapLongPress = viewModel::selectDroppedPin,
            onPlaceSelectionChanged = viewModel::selectRuntimePlace,
            onSearchResultsChanged = viewModel::updateRuntimeSearchResults,
            onRouteGuidanceChanged = viewModel::updateRuntimeRouteGuidance,
            onPersistViewport = viewModel::persistViewport,
            onRenderStateChanged = viewModel::updateRenderState,
            onDiagnosticsChanged = viewModel::updateDiagnostics,
            onFollowPausedByGesture = {
                if (uiState.followGps) {
                    viewModel.setFollowGps(false)
                    viewModel.showMessage("Manual map movement paused follow mode.")
                }
            },
            onSnapshotCaptured = { bitmap ->
                if (bitmap == null) {
                    viewModel.showMessage("Map snapshot is unavailable until the renderer is ready.")
                } else {
                    viewModel.queueMapSnapshotForChat(bitmap)
                    shareMapSnapshot(
                        context = context,
                        bitmap = bitmap,
                        caption = buildMapSnapshotContextSummary(uiState),
                    )
                    onOpenChat()
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        var sheetHeightPx by remember { mutableIntStateOf(0) }

        // Search bar, control column and status line are fixed-size chrome, so their text stops growing at 130%.
        val chromeDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                chromeDensity.density,
                fontScale = minOf(chromeDensity.fontScale, MAP_CHROME_MAX_FONT_SCALE),
            ),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MapFloatingSearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = {
                        searchExpanded = true
                        viewModel.updateSearchQuery(it)
                    },
                    expanded = searchExpanded,
                    onExpandedChange = { searchExpanded = it },
                    onClearQuery = {
                        viewModel.updateSearchQuery("")
                        searchExpanded = false
                    },
                )

                if (visibleSearchResults.isNotEmpty()) {
                    SearchResultDropdown(
                        query = uiState.searchQuery,
                        results = visibleSearchResults,
                        onSelectResult = { place ->
                            if (uiState.searchQuery.isBlank()) {
                                viewModel.selectRecentSearch(place)
                            } else {
                                viewModel.selectSearchResult(place)
                            }
                            searchExpanded = false
                        },
                        onClearRecent = viewModel::clearRecentSearches,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 72.dp),
                    )
                }

                StatusPillRow(
                    telemetry = uiState.telemetry,
                    modifier = Modifier.padding(end = 120.dp),
                )
            }

            CompassWidget(
                headingDegrees = headingDegrees,
                enabled = uiState.renderState !is MapRenderState.Uninitialized,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 68.dp, end = 12.dp),
                onClick = { resetNorthUpRequestId += 1 },
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val controlsMaxHeight = (
                maxHeight - statusTop - 124.dp - with(LocalDensity.current) { sheetHeightPx.toDp() } - 24.dp
                ).coerceAtLeast(96.dp)
            Surface(
                color = ChromeSurface,
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChromeBorder),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 124.dp, end = 12.dp)
                    .heightIn(max = controlsMaxHeight),
            ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.End,
            ) {
                FloatingIconButton(
                    label = "Zoom in",
                    icon = {
                        Text(
                            text = "+",
                            color = iconTint(),
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    onClick = {
                        if (uiState.followGps) {
                            viewModel.setFollowGps(false)
                        }
                        zoomInRequestId += 1
                    },
                )
                FloatingIconButton(
                    label = "Zoom out",
                    icon = {
                        Text(
                            text = "-",
                            color = iconTint(),
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    onClick = {
                        if (uiState.followGps) {
                            viewModel.setFollowGps(false)
                        }
                        zoomOutRequestId += 1
                    },
                )
                FloatingIconButton(
                    label = "Follow location",
                    active = uiState.followGps,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.MyLocation,
                            contentDescription = "Follow location",
                            tint = iconTint(
                                active = uiState.followGps,
                                warning = locateControl.action != MapLocateControlAction.FollowGps,
                            ),
                        )
                    },
                    onClick = launchLocateControl,
                )
                if (uiState.activeNavigationPlace != null) {
                    FloatingIconButton(
                        label = "Show route overview",
                        icon = {
                            Text(
                                text = "Route",
                                color = iconTint(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        onClick = { overviewRouteRequestId += 1 },
                    )
                }
                FloatingIconButton(
                    label = if (uiState.headingUp) {
                        "Heading up, switch to north up"
                    } else {
                        "North up, switch to heading up"
                    },
                    active = uiState.headingUp,
                    icon = {
                        Text(
                            text = if (uiState.headingUp) "Head" else "North",
                            color = iconTint(
                                active = uiState.headingUp,
                                warning = uiState.headingUp && uiState.activeNavigationPlace == null,
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    onClick = {
                        val enableHeading = !uiState.headingUp
                        viewModel.setHeadingUp(enableHeading)
                        if (!enableHeading) {
                            resetNorthUpRequestId += 1
                        }
                    },
                )
                FloatingIconButton(
                    label = "Toggle tilt",
                    icon = {
                        Text(
                            text = "Tilt",
                            color = iconTint(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    onClick = {
                        if (uiState.followGps) {
                            viewModel.setFollowGps(false)
                        }
                        togglePerspectiveRequestId += 1
                    },
                )
                FloatingIconButton(
                    label = "Open layers",
                    active = sheetExpanded,
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = "Open layers",
                            tint = iconTint(active = sheetExpanded),
                        )
                    },
                    onClick = { sheetExpanded = !sheetExpanded },
                )
                FloatingIconButton(
                    label = if (fullscreen) "Exit fullscreen" else "Open fullscreen",
                    icon = {
                        Icon(
                            imageVector = if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.OpenInFull,
                            contentDescription = if (fullscreen) "Exit fullscreen" else "Open fullscreen",
                            tint = iconTint(),
                        )
                    },
                    onClick = if (fullscreen) onExitFullscreen else onEnterFullscreen,
                )
            }
            }
            }
        }

        if (shouldShowBlockingMapOverlay(uiState.renderState, uiState.supportingOverlayPacks.isNotEmpty())) {
            MapStateOverlay(
                uiState = uiState,
                selectableMapPacks = selectableMapPacks,
                onSelectPack = viewModel::activateMapPack,
                onRetryValidation = viewModel::retryMapPackValidation,
                onClearInvalidSelection = viewModel::clearActiveMapPack,
                onOpenPacks = onOpenPacks,
                onOpenInsightStore = onOpenInsightStore,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            )
        }

        uiState.message?.let { message ->
            Surface(
                color = ChromeSnackbarSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        horizontal = 16.dp,
                        vertical = if (sheetExpanded) 180.dp else 92.dp,
                    )
                    .clickable(onClick = viewModel::dismissMessage),
            ) {
                Text(
                    text = message,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = ChromeTextPrimary,
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                )
            }
        }

        MapsBottomSheet(
            ui = bottomSheetUi,
            expanded = sheetExpanded,
            onToggleExpanded = { sheetExpanded = !sheetExpanded },
            onNavigate = {
                if (uiState.selectedPlace != null) {
                    viewModel.startNavigationToSelectedPlace()
                    sheetExpanded = true
                }
            },
            onSaveLocation = {
                if (uiState.selectedPlace != null) {
                    viewModel.saveSelectedPlace()
                } else {
                    viewModel.saveCurrentLocation()
                }
            },
            onOpenOfflineMaps = onOpenPacks,
            onAttachToChat = {
                when {
                    uiState.activeNavigationPlace != null -> viewModel.queueActiveNavigationBriefForChat(onOpenChat)
                    uiState.selectedPlace != null -> viewModel.queueSelectedPlaceForChat(onOpenChat)
                    else -> viewModel.queueCurrentLocationForChat(onOpenChat)
                }
            },
            onToggleGrid = viewModel::toggleGrid,
            onOpenPackages = onOpenInsightStore,
            onSetRouteMode = {
                viewModel.setRouteMode(it)
                sheetExpanded = true
            },
            onSelectRouteAlternative = {
                viewModel.selectRouteAlternative(it)
                sheetExpanded = true
            },
            onAddStop = {
                viewModel.addSelectedPlaceAsNavigationStop()
                sheetExpanded = true
            },
            onToggleSimulation = {
                viewModel.toggleNavigationReplay()
                sheetExpanded = true
            },
            onClearNavigation = {
                if (uiState.activeNavigationPlace != null || uiState.navigationWaypoints.isNotEmpty()) {
                    viewModel.clearNavigationTarget()
                } else {
                    viewModel.clearSelectedPlace()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .onSizeChanged { sheetHeightPx = it.height },
        )
    }
}

@Composable
private fun MapFloatingSearchBar(
    query: String,
    expanded: Boolean,
    onQueryChange: (String) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onClearQuery: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        color = ChromeSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(width = 1.dp, color = ChromeBorder, shape = RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) { onExpandedChange(true) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search",
                tint = SearchIconTint,
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused || query.isNotBlank()) {
                            onExpandedChange(true)
                        }
                    },
                singleLine = true,
                textStyle = TextStyle(
                    color = ChromeTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                ),
                decorationBox = { innerTextField ->
                    if (query.isBlank()) {
                        Text(
                            text = "Search places or coordinates",
                            color = ChromeTextPlaceholder,
                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                    innerTextField()
                },
            )
            Icon(
                imageVector = if (query.isNotBlank()) Icons.Outlined.Clear else Icons.Outlined.Mic,
                contentDescription = if (query.isNotBlank()) "Clear search" else "Voice search",
                tint = SearchIconTint,
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        if (query.isNotBlank()) {
                            onClearQuery()
                        } else {
                            onExpandedChange(!expanded)
                        }
                    }
                    .padding(12.dp),
            )
        }
    }
}

@Composable
private fun SearchResultDropdown(
    query: String,
    results: List<MapSearchResultUi>,
    onSelectResult: (MapPlaceSelection) -> Unit,
    onClearRecent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ChromeSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(width = 1.dp, color = ChromeBorder, shape = RoundedCornerShape(12.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (query.isBlank()) "Recent places" else "Search results",
                    color = ChromeTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (query.isBlank()) {
                    Text(
                        text = "Clear",
                        color = AccentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = onClearRecent),
                    )
                }
            }
            results.forEach { result ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ChromeResultSurface)
                        .clickable { onSelectResult(result.place) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = result.place.title,
                            color = ChromeTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = result.supportingText,
                            color = ChromeTextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingIconButton(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) AppRaised else Color.Transparent)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        icon()
    }
}

private fun iconTint(
    active: Boolean = false,
    warning: Boolean = false,
): Color = when {
    warning -> WarningTint
    active -> AccentColor
    else -> IconTint
}

private val ChromeSurface = AppSurface
private val ChromeResultSurface = AppRaised
private val ChromeBorder = AppBorder
private val ChromeSnackbarSurface = AppSurface
private val ChromeTextPrimary = AppText.copy(alpha = 0.87f)
private val ChromeTextSecondary = AppText.copy(alpha = 0.75f)
private val ChromeTextMuted = AppText.copy(alpha = 0.6f)
private val ChromeTextPlaceholder = AppText.copy(alpha = 0.56f)
private val IconTint = AppText
private val SearchIconTint = AppTextSecondary
private val AccentColor = AppAccent
private val WarningTint = AppWarning

private const val MAP_CHROME_MAX_FONT_SCALE = 1.3f
