package com.vasyl.survivalai.feature.maps

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.ComponentCallbacks2
import android.net.Uri
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.common.model.calculateNavigationVector
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.haversineDistanceMeters
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.OfflineMapActivationOutcome
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.RecentMapPlaceSummary
import com.vasyl.survivalai.core.common.model.SavedMapTrackSummary
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.totalTrailDistanceMeters
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.common.model.toLocationSnapshotOrNull
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.MeshMapContact
import com.vasyl.survivalai.core.data.repository.MeshMapOverlayState
import com.vasyl.survivalai.core.data.repository.MeshMapPath
import com.vasyl.survivalai.core.data.repository.MeshMapRepository
import com.vasyl.survivalai.core.data.repository.MapsRepository
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.data.repository.SharedContextAttachmentRepository
import com.vasyl.survivalai.core.ui.components.buttons.GhostButton
import com.vasyl.survivalai.core.ui.components.buttons.PrimaryButton
import com.vasyl.survivalai.core.ui.components.TerraScreenBackground
import com.vasyl.survivalai.core.ui.components.TerraScreenGradient
import com.vasyl.survivalai.core.ui.components.inputs.AppTextField
import com.vasyl.survivalai.core.ui.components.layout.ConsolePageHeader
import com.vasyl.survivalai.core.ui.theme.LocalSpacing
import com.vasyl.survivalai.core.ui.theme.DmMonoFamily
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraWarnDim
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.net.URLEncoder
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

const val mapsRoute = "maps"
const val mapsFullscreenRoute = "maps/fullscreen"

data class RegionalMapDownloadUiState(
    val sourcePacks: List<PackStoreSummary> = emptyList(),
    val selectedSourcePackId: String? = null,
    val options: List<MapSourceOptionSummary> = emptyList(),
    val selectedGroupLabel: String? = null,
    val selectedOptionId: String? = null,
    val loading: Boolean = false,
    val downloadingOptionId: String? = null,
    val downloadProgress: Float? = null,
)

data class MapsUiState(
    val telemetry: GpsTelemetry = GpsTelemetry(),
    val savedLocations: List<SavedLocationSummary> = emptyList(),
    val visibleSavedLocations: List<SavedLocationSummary> = emptyList(),
    val recentSearches: List<MapSearchResultUi> = emptyList(),
    val backtrackTrail: List<LocationSnapshot> = emptyList(),
    val meshOverlay: MeshMapOverlayState = MeshMapOverlayState(),
    val savedTracks: List<SavedMapTrackSummary> = emptyList(),
    val editingSavedTrackId: String? = null,
    val savedTrackDraftTitle: String = "",
    val mapPacks: List<PackSummary> = emptyList(),
    val renderableMapPackIds: Set<String> = emptySet(),
    val activeMapPackId: String = "",
    val activePack: MapPackRuntime? = null,
    val supportingOverlayPacks: List<MapPackRuntime> = emptyList(),
    val selectedPackIssue: String? = null,
    val activeNavigationTarget: SavedLocationSummary? = null,
    val activeNavigationPlace: MapPlaceSelection? = null,
    val navigationOrigin: LocationSnapshot? = null,
    val navigationWaypoints: List<MapPlaceSelection> = emptyList(),
    val selectedRouteAlternativeIndex: Int = 0,
    val navigationReplayUi: NavigationReplayUi? = null,
    val nativeRouteGuidance: NativeRouteGuidanceUi? = null,
    val selectedPlace: MapPlaceSelection? = null,
    val selectedRouteMode: MapRouteMode = MapRouteMode.Drive,
    val routePreview: RoutePreviewUi? = null,
    val backtrackEnabled: Boolean = false,
    val followGps: Boolean = true,
    val headingUp: Boolean = true,
    val showGrid: Boolean = true,
    val currentViewport: SavedMapViewport? = null,
    val renderState: MapRenderState = MapRenderState.Uninitialized,
    val diagnostics: MapDiagnosticsUi? = null,
    val searchQuery: String = "",
    val searchResults: List<MapSearchResultUi> = emptyList(),
    val waypointTitle: String = "",
    val waypointNote: String = "",
    val waypointCategory: String = "",
    val bookmarkCategories: List<String> = emptyList(),
    val selectedBookmarkCategory: String? = null,
    val mapLabelLocale: MapLabelLocale = MapLabelLocale.Device,
    val regionalMapDownload: RegionalMapDownloadUiState? = null,
    val message: String? = null,
)

@HiltViewModel
class MapsViewModel @Inject constructor(
    private val mapsRepository: MapsRepository,
    private val meshMapRepository: MeshMapRepository? = null,
    private val mapsInterchangeRepository: MapsInterchangeRepository,
    private val mapsRegionalCatalogRepository: MapsRegionalCatalogRepository,
    private val packsRepository: PacksRepository,
    private val gpsTracker: OfflineGpsTracker,
    private val preferencesRepository: AppPreferencesRepository,
    private val sharedContextAttachmentRepository: SharedContextAttachmentRepository,
    private val locationContextProvider: LocationContextProvider,
    private val mapPackLifecycleManager: MapPackLifecycleManager,
    private val mapPackResolver: MapPackResolver,
) : ViewModel() {
    private data class MapsRepositoryState(
        val savedLocations: List<SavedLocationSummary>,
        val recentSearches: List<RecentMapPlaceSummary>,
        val navigationOverride: RecentMapPlaceSummary?,
        val backtrackTrail: List<LocationSnapshot>,
        val meshOverlay: MeshMapOverlayState,
        val savedTracks: List<SavedMapTrackSummary>,
        val mapCatalog: OfflineMapCatalogState,
        val preferences: AppPreferences,
    )

    private data class RuntimeUiState(
        val activePack: MapPackRuntime?,
        val supportingOverlayPacks: List<MapPackRuntime>,
        val renderableMapPackIds: Set<String>,
        val renderState: MapRenderState,
        val diagnostics: MapDiagnosticsUi?,
        val regionalMapDownload: RegionalMapDownloadUiState?,
    )

    private data class ExperienceUiState(
        val searchQuery: String,
        val selectedPlace: MapPlaceSelection?,
        val routeMode: MapRouteMode,
        val navigationSelectionOverride: MapPlaceSelection?,
        val navigationOrigin: LocationSnapshot?,
        val navigationWaypoints: List<MapPlaceSelection>,
        val selectedRouteAlternativeIndex: Int,
        val bookmarkCategoryFilter: String?,
        val editingSavedTrackId: String?,
        val savedTrackDraftTitle: String,
    )

    private data class MapsUiInputs(
        val telemetry: GpsTelemetry,
        val repositoryState: MapsRepositoryState,
        val formState: WaypointFormState,
        val runtimeUiState: RuntimeUiState,
        val experienceUiState: ExperienceUiState,
        val navigationReplayUi: NavigationReplayUi?,
    )

    private data class ExperienceSelectionState(
        val selectedPlace: MapPlaceSelection?,
        val routeMode: MapRouteMode,
        val navigationSelectionOverride: MapPlaceSelection?,
        val navigationOrigin: LocationSnapshot?,
        val navigationWaypoints: List<MapPlaceSelection>,
        val selectedRouteAlternativeIndex: Int,
        val bookmarkCategoryFilter: String?,
        val editingSavedTrackId: String?,
        val savedTrackDraftTitle: String,
    )

    private data class WaypointFormState(
        val title: String,
        val note: String,
        val category: String,
        val message: String?,
    )

    private val waypointTitle = MutableStateFlow("")
    private val waypointNote = MutableStateFlow("")
    private val waypointCategory = MutableStateFlow("")
    private val message = MutableStateFlow<String?>(null)
    private val renderState = MutableStateFlow<MapRenderState>(MapRenderState.Uninitialized)
    private val diagnostics = MutableStateFlow<MapDiagnosticsUi?>(null)
    private val regionalMapDownload = MutableStateFlow<RegionalMapDownloadUiState?>(null)
    private var regionalDownloadJob: kotlinx.coroutines.Job? = null
    private val pendingActivationErrors = MutableStateFlow<List<String>>(emptyList())
    private val searchQuery = MutableStateFlow("")
    private val runtimeSearchResults = MutableStateFlow<List<MapSearchResultUi>>(emptyList())
    private val runtimeRouteGuidance = MutableStateFlow<NativeRouteGuidanceUi?>(null)
    private val selectedPlace = MutableStateFlow<MapPlaceSelection?>(null)
    private val routeMode = MutableStateFlow(MapRouteMode.Drive)
    private val navigationSelectionOverride = MutableStateFlow<MapPlaceSelection?>(null)
    private val navigationOrigin = MutableStateFlow<LocationSnapshot?>(null)
    private val navigationWaypoints = MutableStateFlow<List<MapPlaceSelection>>(emptyList())
    private val selectedRouteAlternativeIndex = MutableStateFlow(0)
    private val bookmarkCategoryFilter = MutableStateFlow<String?>(null)
    private val editingSavedTrackId = MutableStateFlow<String?>(null)
    private val savedTrackDraftTitle = MutableStateFlow("")
    private val navigationReplay = MutableStateFlow<NavigationReplayState?>(null)
    private var navigationReplayJob: Job? = null
    private var lastReportedRuntimeFailure: Pair<String, String>? = null
    private val formState = combine(
        waypointTitle,
        waypointNote,
        waypointCategory,
        message,
    ) { title, note, category, message ->
        WaypointFormState(
            title = title,
            note = note,
            category = category,
            message = message,
        )
    }
    private val repositoryMapsData = combine(
        mapsRepository.observeSavedLocations(),
        mapsRepository.observeRecentSearches(),
        mapsRepository.observeNavigationOverride(),
        mapsRepository.observeBacktrackTrail(),
        mapsRepository.observeSavedTracks(),
    ) { savedLocations, recentSearches, navigationOverride, backtrackTrail, savedTracks ->
        RepositoryMapsData(
            savedLocations = savedLocations,
            recentSearches = recentSearches,
            navigationOverride = navigationOverride,
            backtrackTrail = backtrackTrail,
            savedTracks = savedTracks,
        )
    }
    private val repositoryState = combine(
        repositoryMapsData,
        mapPackLifecycleManager.observeCatalogState(),
        preferencesRepository.observePreferences(),
        meshMapRepository?.observeOverlayState() ?: flowOf(MeshMapOverlayState()),
    ) { repositoryMapsData: RepositoryMapsData, mapCatalog: OfflineMapCatalogState, preferences: AppPreferences, meshOverlay: MeshMapOverlayState ->
        MapsRepositoryState(
            savedLocations = repositoryMapsData.savedLocations,
            recentSearches = repositoryMapsData.recentSearches,
            navigationOverride = repositoryMapsData.navigationOverride,
            backtrackTrail = repositoryMapsData.backtrackTrail,
            meshOverlay = meshOverlay,
            savedTracks = repositoryMapsData.savedTracks,
            mapCatalog = mapCatalog,
            preferences = preferences,
        )
    }

    private data class RepositoryMapsData(
        val savedLocations: List<SavedLocationSummary>,
        val recentSearches: List<RecentMapPlaceSummary>,
        val navigationOverride: RecentMapPlaceSummary?,
        val backtrackTrail: List<LocationSnapshot>,
        val savedTracks: List<SavedMapTrackSummary>,
    )
    private val mapCatalogState = repositoryState
        .map { repositoryState -> repositoryState.mapCatalog }
        .distinctUntilChanged()

    private val activePackRuntime = mapCatalogState
        .map { mapCatalog: OfflineMapCatalogState ->
            withContext(Dispatchers.IO) {
                val activePackState = mapCatalog.activePack
                if (activePackState != null) {
                    mapPackResolver.resolvePack(activePackState)
                } else {
                    null
                }
            }
        }
        .distinctUntilChanged()
    private val overlayPackRuntimes = mapCatalogState
        .map { mapCatalog: OfflineMapCatalogState ->
            withContext(Dispatchers.IO) {
                val runtimes = mutableListOf<MapPackRuntime>()
                for (packState in mapCatalog.packs) {
                    if (packState.descriptor.tileSourceType == MapTileSourceType.GEOJSON_OVERLAY) {
                        runtimes += mapPackResolver.resolvePack(packState)
                    }
                }
                runtimes
            }
        }
    private val supportingOverlayPacks = overlayPackRuntimes
        .map { runtimes ->
            runtimes.filter { runtime ->
                runtime.isRenderable && (runtime.overlayFeatures != null || !runtime.overlayPath.isNullOrBlank())
            }
        }
    private val renderableMapPackIds = mapCatalogState
        .map { mapCatalog: OfflineMapCatalogState ->
            mapCatalog.renderReadyPacks.mapTo(mutableSetOf()) { packState -> packState.pack.id }
        }
        .distinctUntilChanged()

    private val runtimePackState = combine(
        activePackRuntime,
        supportingOverlayPacks,
        renderableMapPackIds,
    ) { activePack, supportingOverlayPacks, renderableMapPackIds ->
        Triple(activePack, supportingOverlayPacks, renderableMapPackIds)
    }

    private val runtimeUiState = combine(
        runtimePackState,
        renderState,
        diagnostics,
        regionalMapDownload,
    ) { runtimePackState, renderState, diagnostics, regionalMapDownload ->
        RuntimeUiState(
            activePack = runtimePackState.first,
            supportingOverlayPacks = runtimePackState.second,
            renderableMapPackIds = runtimePackState.third,
            renderState = renderState,
            diagnostics = diagnostics,
            regionalMapDownload = regionalMapDownload,
        )
    }
    private val savedTrackEditState = combine(
        editingSavedTrackId,
        savedTrackDraftTitle,
    ) { editingSavedTrackId, savedTrackDraftTitle ->
        editingSavedTrackId to savedTrackDraftTitle
    }
    private data class NavigationPlanningState(
        val origin: LocationSnapshot?,
        val waypoints: List<MapPlaceSelection>,
        val selectedAlternativeIndex: Int,
    )

    private data class NavigationSelectionState(
        val selectedPlace: MapPlaceSelection?,
        val routeMode: MapRouteMode,
        val navigationSelectionOverride: MapPlaceSelection?,
    )

    private val navigationPlanningState = combine(
        navigationOrigin,
        navigationWaypoints,
        selectedRouteAlternativeIndex,
    ) { navigationOrigin, navigationWaypoints, selectedRouteAlternativeIndex ->
        NavigationPlanningState(
            origin = navigationOrigin,
            waypoints = navigationWaypoints,
            selectedAlternativeIndex = selectedRouteAlternativeIndex,
        )
    }
    private val navigationSelectionState = combine(
        selectedPlace,
        routeMode,
        navigationSelectionOverride,
    ) { selectedPlace, routeMode, navigationSelectionOverride ->
        NavigationSelectionState(
            selectedPlace = selectedPlace,
            routeMode = routeMode,
            navigationSelectionOverride = navigationSelectionOverride,
        )
    }
    private val experienceSelectionState = combine(
        navigationSelectionState,
        navigationPlanningState,
        bookmarkCategoryFilter,
        savedTrackEditState,
    ) { navigationSelectionState, navigationPlanningState, bookmarkCategoryFilter, savedTrackEditState ->
        ExperienceSelectionState(
            selectedPlace = navigationSelectionState.selectedPlace,
            routeMode = navigationSelectionState.routeMode,
            navigationSelectionOverride = navigationSelectionState.navigationSelectionOverride,
            navigationOrigin = navigationPlanningState.origin,
            navigationWaypoints = navigationPlanningState.waypoints,
            selectedRouteAlternativeIndex = navigationPlanningState.selectedAlternativeIndex,
            bookmarkCategoryFilter = bookmarkCategoryFilter,
            editingSavedTrackId = savedTrackEditState.first,
            savedTrackDraftTitle = savedTrackEditState.second,
        )
    }
    private val experienceUiState = combine(
        searchQuery,
        experienceSelectionState,
    ) { searchQuery, experienceSelectionState ->
        ExperienceUiState(
            searchQuery = searchQuery,
            selectedPlace = experienceSelectionState.selectedPlace,
            routeMode = experienceSelectionState.routeMode,
            navigationSelectionOverride = experienceSelectionState.navigationSelectionOverride,
            navigationOrigin = experienceSelectionState.navigationOrigin,
            navigationWaypoints = experienceSelectionState.navigationWaypoints,
            selectedRouteAlternativeIndex = experienceSelectionState.selectedRouteAlternativeIndex,
            bookmarkCategoryFilter = experienceSelectionState.bookmarkCategoryFilter,
            editingSavedTrackId = experienceSelectionState.editingSavedTrackId,
            savedTrackDraftTitle = experienceSelectionState.savedTrackDraftTitle,
        )
    }

    private val displayTelemetry = combine(
        gpsTracker.telemetry,
        navigationReplay,
    ) { liveTelemetry, replayState ->
        replayState?.telemetry ?: liveTelemetry
    }

    private val presentationState = combine(
        experienceUiState,
        navigationReplay,
    ) { experienceUiState, replayState ->
        experienceUiState to replayState?.toUi()
    }

    private val mapsUiInputs = combine(
        displayTelemetry,
        repositoryState,
        formState,
        runtimeUiState,
        presentationState,
    ) { telemetry, repositoryState, formState, runtimeUiState, presentationState ->
        MapsUiInputs(
            telemetry = telemetry,
            repositoryState = repositoryState,
            formState = formState,
            runtimeUiState = runtimeUiState,
            experienceUiState = presentationState.first,
            navigationReplayUi = presentationState.second,
        )
    }

    val uiState: StateFlow<MapsUiState> = combine(
        mapsUiInputs,
        runtimeSearchResults,
        runtimeRouteGuidance,
    ) { inputs, runtimeSearchResults, runtimeRouteGuidance ->
        val telemetry = inputs.telemetry
        val repositoryState = inputs.repositoryState
        val formState = inputs.formState
        val runtimeUiState = inputs.runtimeUiState
        val experienceUiState = inputs.experienceUiState
        val activePackRuntime = runtimeUiState.activePack
        val renderState = runtimeUiState.renderState
        val diagnostics = runtimeUiState.diagnostics
        val sortedSavedLocations = repositoryState.savedLocations.sortedWith(
            compareBy<SavedLocationSummary> { savedLocation ->
                telemetry.latitude?.let { latitude ->
                    telemetry.longitude?.let { longitude ->
                        calculateNavigationVector(
                            latitudeA = latitude,
                            longitudeA = longitude,
                            latitudeB = savedLocation.latitude,
                            longitudeB = savedLocation.longitude,
                        ).distanceMeters
                    }
                } ?: Double.MAX_VALUE
            }.thenByDescending { it.capturedAtEpochMillis },
        )
        val savedNavigationTarget = sortedSavedLocations.firstOrNull {
            it.id == repositoryState.preferences.activeNavigationTargetId
        }
        val resolvedNavigationPlace =
            experienceUiState.navigationSelectionOverride ?: savedNavigationTarget?.toMapPlaceSelection()
        val effectiveSelectedPlace = experienceUiState.selectedPlace ?: resolvedNavigationPlace
        val bookmarkCategories = buildBookmarkCategories(sortedSavedLocations)
        val visibleSavedLocations = filterSavedLocationsByCategory(
            savedLocations = sortedSavedLocations,
            selectedCategory = experienceUiState.bookmarkCategoryFilter,
        )
        val localSearchResults = buildSearchResults(
            query = experienceUiState.searchQuery,
            savedLocations = sortedSavedLocations,
            telemetry = telemetry,
        )
        MapsUiState(
            telemetry = telemetry,
            savedLocations = sortedSavedLocations,
            visibleSavedLocations = visibleSavedLocations,
            recentSearches = buildRecentSearchResults(
                recentSearches = repositoryState.recentSearches,
                telemetry = telemetry,
            ),
            backtrackTrail = repositoryState.backtrackTrail,
            meshOverlay = repositoryState.meshOverlay,
            savedTracks = repositoryState.savedTracks,
            editingSavedTrackId = experienceUiState.editingSavedTrackId,
            savedTrackDraftTitle = experienceUiState.savedTrackDraftTitle,
            mapPacks = repositoryState.mapCatalog.packs.map { it.pack },
            renderableMapPackIds = runtimeUiState.renderableMapPackIds,
            activeMapPackId = repositoryState.mapCatalog.activePackId,
            activePack = activePackRuntime,
            supportingOverlayPacks = runtimeUiState.supportingOverlayPacks,
            selectedPackIssue = repositoryState.mapCatalog.selectedPackIssue,
            activeNavigationTarget = savedNavigationTarget,
            activeNavigationPlace = resolvedNavigationPlace,
            navigationOrigin = experienceUiState.navigationOrigin,
            navigationWaypoints = experienceUiState.navigationWaypoints,
            selectedRouteAlternativeIndex = experienceUiState.selectedRouteAlternativeIndex,
            navigationReplayUi = inputs.navigationReplayUi,
            nativeRouteGuidance = runtimeRouteGuidance,
            selectedPlace = effectiveSelectedPlace,
            selectedRouteMode = experienceUiState.routeMode,
            routePreview = buildRoutePreview(
                routeMode = experienceUiState.routeMode,
                currentFix = telemetry.toLocationSnapshotOrNull(),
                destination = effectiveSelectedPlace,
            ),
            backtrackEnabled = repositoryState.preferences.backtrackEnabled,
            followGps = repositoryState.preferences.followGpsOnMaps,
            headingUp = repositoryState.preferences.headingUpOnMaps,
            showGrid = repositoryState.preferences.showGridOnMaps,
            mapLabelLocale = MapLabelLocale.fromCode(repositoryState.preferences.mapLabelLocaleCode),
            currentViewport = repositoryState.preferences.savedMapViewport,
            renderState = renderState,
            diagnostics = diagnostics,
            searchQuery = experienceUiState.searchQuery,
            searchResults = mergeSearchResults(
                primary = localSearchResults,
                secondary = runtimeSearchResults,
            ),
            waypointTitle = formState.title,
            waypointNote = formState.note,
            waypointCategory = formState.category,
            bookmarkCategories = bookmarkCategories,
            selectedBookmarkCategory = experienceUiState.bookmarkCategoryFilter,
            regionalMapDownload = runtimeUiState.regionalMapDownload,
            message = formState.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapsUiState(),
    )

    val headingState: StateFlow<Float> = uiState
        .map { state ->
            state.telemetry.bearingDegrees
                ?: state.diagnostics?.bearingDegrees?.toFloat()
                ?: 0f
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0f,
        )

    init {
        viewModelScope.launch {
            packsRepository.seedDefaultsIfEmpty()
            gpsTracker.refreshState()
            mapPackLifecycleManager.reconcileSelection()
        }
        viewModelScope.launch {
            combine(activePackRuntime, renderState) { runtime, currentRenderState ->
                runtime to currentRenderState
            }.collect { (runtime, currentRenderState) ->
                if (runtime == null) return@collect
                if (runtime.isRenderable) {
                    if (shouldClearRuntimeFailure(runtime, currentRenderState)) {
                        mapPackLifecycleManager.clearRuntimeFailure(runtime.packId)
                    }
                } else {
                    val result = mapPackLifecycleManager.reportRuntimeFailure(
                        packId = runtime.packId,
                        errors = runtime.validationErrors,
                    )
                    message.value = result.message ?: message.value
                }
            }
        }
        viewModelScope.launch {
            overlayPackRuntimes.collect { runtimes ->
                for (runtime in runtimes) {
                    if (runtime.isRenderable) {
                        mapPackLifecycleManager.clearRuntimeFailure(runtime.packId)
                    } else {
                        mapPackLifecycleManager.reportRuntimeFailure(
                            packId = runtime.packId,
                            errors = runtime.validationErrors,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(
                repositoryState.map { it.mapCatalog.activePackId }.distinctUntilChanged(),
                renderState,
            ) { activePackId, currentRenderState ->
                activePackId to currentRenderState
            }.collect { (activePackId, currentRenderState) ->
                val failureMessage = currentRenderState.runtimeFailureMessageOrNull()
                if (failureMessage == null) {
                    lastReportedRuntimeFailure = null
                    return@collect
                }
                if (activePackId.isBlank()) {
                    return@collect
                }
                val failureToken = activePackId to failureMessage
                if (lastReportedRuntimeFailure == failureToken) {
                    return@collect
                }
                reportRuntimeFailure(failureToken)
            }
        }
        viewModelScope.launch {
            combine(
                mapCatalogState,
                activePackRuntime,
                pendingActivationErrors,
            ) { mapCatalog, runtime, activationErrors ->
                Triple(mapCatalog, runtime, activationErrors)
            }.collect { (mapCatalog, runtime, activationErrors) ->
                val selectedErrors = mapCatalog.packs.firstOrNull { it.pack.id == mapCatalog.selectedPackId }
                    ?.descriptor
                    ?.validationErrors
                    .orEmpty()
                val nextState = resolveInitialMapRenderState(
                    selectedPackIssue = mapCatalog.selectedPackIssue,
                    selectedPackErrors = selectedErrors,
                    attemptedPackErrors = activationErrors,
                    activePack = runtime,
                )
                renderState.update { currentState ->
                    reconcileMapRenderState(
                        currentState = currentState,
                        nextState = nextState,
                        activePack = runtime,
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(
                preferencesRepository.observePreferences(),
                mapsRepository.observeNavigationOverride(),
            ) { preferences, navigationOverride ->
                preferences.activeNavigationTargetId to navigationOverride
            }.collect { (activeNavigationTargetId, navigationOverride) ->
                if (activeNavigationTargetId != null) {
                    if (navigationSelectionOverride.value != null) {
                        navigationSelectionOverride.value = null
                    }
                } else {
                    val restoredOverride = navigationOverride?.toMapPlaceSelection()
                    if (navigationSelectionOverride.value != restoredOverride) {
                        navigationSelectionOverride.value = restoredOverride
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(
                gpsTracker.telemetry,
                preferencesRepository.observePreferences(),
            ) { telemetry, preferences ->
                telemetry to preferences.backtrackEnabled
            }.collect { (telemetry, backtrackEnabled) ->
                if (!backtrackEnabled) return@collect
                val latitude = telemetry.latitude ?: return@collect
                val longitude = telemetry.longitude ?: return@collect
                val capturedAt = telemetry.lastFixEpochMillis ?: return@collect
                val snapshot = LocationSnapshot(
                    latitude = latitude,
                    longitude = longitude,
                    accuracyMeters = telemetry.accuracyMeters,
                    capturedAtEpochMillis = capturedAt,
                    altitudeMeters = telemetry.altitudeMeters,
                )
                mapsRepository.recordBacktrackPoint(snapshot)
            }
        }
        viewModelScope.launch {
            combine(
                preferencesRepository.observePreferences(),
                navigationSelectionOverride,
            ) { preferences, navigationOverride ->
                resolveMapsTrackingMode(
                    preferences = preferences,
                    navigationSelectionOverride = navigationOverride,
                )
            }.distinctUntilChanged().collect { trackingMode ->
                gpsTracker.setTrackingMode(trackingMode)
            }
        }
    }

    fun refreshTrackingState() {
        gpsTracker.refreshState()
    }

    fun startTracking() {
        gpsTracker.startTracking()
    }

    fun stopTracking() {
        gpsTracker.stopTracking()
    }

    fun activateMapPack(packId: String) {
        viewModelScope.launch {
            val activationResult = mapPackLifecycleManager.activatePack(packId)
            if (activationResult.outcome == OfflineMapActivationOutcome.InvalidPack) {
                val activationErrors = activationResult.packState?.descriptor?.validationErrors
                    ?.ifEmpty { listOf("The selected map pack failed validation.") }
                    ?: listOf("The selected map pack failed validation.")
                pendingActivationErrors.value = activationErrors
                renderState.value = MapRenderState.InvalidPack(
                    activationErrors,
                )
                diagnostics.value = null
                message.value = activationResult.message
                return@launch
            }
            pendingActivationErrors.value = emptyList()
            if (activationResult.activePackId.isNotBlank()) {
                renderState.value = MapRenderState.LoadingPack
            }
            message.value = activationResult.message
        }
    }

    fun clearActiveMapPack() {
        viewModelScope.launch {
            val result = mapPackLifecycleManager.clearActivePack()
            pendingActivationErrors.value = emptyList()
            renderState.value = MapRenderState.NoPack("No offline map pack is active.")
            diagnostics.value = null
            message.value = result.message
        }
    }

    fun retryMapPackValidation() {
        viewModelScope.launch {
            lastReportedRuntimeFailure = null
            pendingActivationErrors.value = emptyList()
            mapPackLifecycleManager.resetRuntimeFailures()
            message.value = mapPackLifecycleManager.reconcileSelection().message
        }
    }

    fun openRegionalMapDownloader() {
        val current = regionalMapDownload.value
        viewModelScope.launch {
            regionalMapDownload.value = current?.copy(loading = true) ?: RegionalMapDownloadUiState(loading = true)
            val catalog = runCatching { mapsRegionalCatalogRepository.fetchCatalog() }
                .getOrElse { error ->
                    regionalMapDownload.value = null
                    message.value = error.message ?: "Regional map catalog could not be loaded."
                    return@launch
                }
            val sourcePacks = catalog.sourcePacks
            if (sourcePacks.isEmpty()) {
                regionalMapDownload.value = null
                message.value = "No regional map catalogs are currently published."
                return@launch
            }
            val selectedSourcePackId = current?.selectedSourcePackId
                ?.takeIf { candidate -> sourcePacks.any { it.id == candidate } }
                ?: sourcePacks.first().id
            val currentSelection = current?.takeIf { it.selectedSourcePackId == selectedSourcePackId }
            loadRegionalMapOptions(
                sourcePackId = selectedSourcePackId,
                sourcePacks = sourcePacks,
                preferredGroupLabel = currentSelection?.selectedGroupLabel,
                preferredOptionId = currentSelection?.selectedOptionId,
            )
        }
    }

    fun dismissRegionalMapDownloader() {
        regionalMapDownload.value = null
    }

    fun selectRegionalMapSourcePack(packId: String) {
        val selector = regionalMapDownload.value ?: return
        if (selector.sourcePacks.none { it.id == packId }) return
        viewModelScope.launch {
            loadRegionalMapOptions(packId, selector.sourcePacks)
        }
    }

    fun selectRegionalMapGroup(groupLabel: String) {
        val selector = regionalMapDownload.value ?: return
        if (selector.options.none { it.groupLabel == groupLabel }) return
        regionalMapDownload.value = selector.copy(
            selectedGroupLabel = groupLabel,
            selectedOptionId = selector.options.firstOptionIdForGroup(groupLabel),
        )
    }

    fun selectRegionalMapOption(optionId: String) {
        val selector = regionalMapDownload.value ?: return
        if (selector.options.none { it.id == optionId }) return
        regionalMapDownload.value = selector.copy(selectedOptionId = optionId)
    }

    fun downloadSelectedRegionalMap() {
        val selector = regionalMapDownload.value ?: return
        val option = selector.options.firstOrNull { it.id == selector.selectedOptionId } ?: run {
            message.value = "Choose a regional map before starting the download."
            return
        }
        val sourcePackId = selector.selectedSourcePackId ?: option.sourcePackId
        regionalDownloadJob?.cancel()
        regionalDownloadJob = viewModelScope.launch {
            regionalMapDownload.value = selector.copy(
                downloadingOptionId = option.id,
                downloadProgress = null,
            )
            val result = runCatching {
                mapsRegionalCatalogRepository.installOption(option) { progress ->
                    regionalMapDownload.value = regionalMapDownload.value?.copy(
                        downloadingOptionId = option.id,
                        downloadProgress = progress,
                    )
                }
            }
                .getOrElse { error ->
                    loadRegionalMapOptions(
                        sourcePackId = sourcePackId,
                        sourcePacks = selector.sourcePacks,
                        preferredGroupLabel = selector.selectedGroupLabel,
                        preferredOptionId = selector.selectedOptionId,
                    )
                    regionalDownloadJob = null
                    message.value = if (error is kotlinx.coroutines.CancellationException) {
                        "Regional map download cancelled."
                    } else {
                        error.message ?: "Regional map download failed."
                    }
                    return@launch
                }
            loadRegionalMapOptions(
                sourcePackId = sourcePackId,
                sourcePacks = selector.sourcePacks,
                preferredGroupLabel = selector.selectedGroupLabel,
                preferredOptionId = option.id,
            )
            message.value = result.message
            regionalDownloadJob = null
        }
    }

    fun cancelRegionalMapDownload() {
        regionalDownloadJob?.cancel()
        regionalDownloadJob = null
        regionalMapDownload.value = regionalMapDownload.value?.copy(
            downloadingOptionId = null,
            downloadProgress = null,
        )
        message.value = "Regional map download cancelled."
    }

    fun updateWaypointTitle(value: String) {
        waypointTitle.value = value
    }

    private suspend fun loadRegionalMapOptions(
        sourcePackId: String,
        sourcePacks: List<PackStoreSummary>,
        preferredGroupLabel: String? = null,
        preferredOptionId: String? = null,
    ) {
        regionalMapDownload.value = RegionalMapDownloadUiState(
            sourcePacks = sourcePacks,
            selectedSourcePackId = sourcePackId,
            selectedGroupLabel = preferredGroupLabel,
            selectedOptionId = preferredOptionId,
            loading = true,
        )
        val options = runCatching { mapsRegionalCatalogRepository.fetchOptions(sourcePackId) }
            .getOrElse { error ->
                regionalMapDownload.value = null
                message.value = error.message ?: "Regional map options could not be loaded."
                return
            }
        val initialGroupLabel = when {
            preferredOptionId != null -> options.firstOrNull { it.id == preferredOptionId }?.groupLabel
            preferredGroupLabel != null && options.any { it.groupLabel == preferredGroupLabel } -> preferredGroupLabel
            else -> options.map(MapSourceOptionSummary::groupLabel).distinct().firstOrNull()
        }
        val resolvedOptionId = preferredOptionId
            ?.takeIf { candidate -> options.any { it.id == candidate } }
            ?: initialGroupLabel?.let { options.firstOptionIdForGroup(it) }
        regionalMapDownload.value = RegionalMapDownloadUiState(
            sourcePacks = sourcePacks,
            selectedSourcePackId = sourcePackId,
            options = options,
            selectedGroupLabel = initialGroupLabel,
            selectedOptionId = resolvedOptionId,
            loading = false,
        )
        if (options.isEmpty()) {
            val sourceLabel = sourcePacks.firstOrNull { it.id == sourcePackId }?.title ?: "the selected source"
            message.value = "No regional downloads are currently published for $sourceLabel."
        }
    }

    fun updateWaypointNote(value: String) {
        waypointNote.value = value
    }

    fun updateWaypointCategory(value: String) {
        waypointCategory.value = value
    }

    fun updateSearchQuery(value: String) {
        searchQuery.value = value
    }

    fun updateRuntimeSearchResults(results: List<MapSearchResultUi>) {
        runtimeSearchResults.value = results
    }

    fun updateRuntimeRouteGuidance(guidance: NativeRouteGuidanceUi?) {
        runtimeRouteGuidance.value = guidance
    }

    fun clearSelectedPlace() {
        selectedPlace.value = null
    }

    fun selectSearchResult(place: MapPlaceSelection) {
        selectedPlace.value = place
        searchQuery.value = ""
        focusOnPlace(place, "Map focus moved to ${place.title}.")
        viewModelScope.launch {
            mapsRepository.recordRecentSearch(place.toRecentMapPlaceSummary())
        }
    }

    fun selectRecentSearch(place: MapPlaceSelection) {
        selectedPlace.value = place
        focusOnPlace(place, "Recent place loaded: ${place.title}.")
        viewModelScope.launch {
            mapsRepository.recordRecentSearch(place.toRecentMapPlaceSummary())
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            mapsRepository.clearRecentSearches()
            message.value = "Recent map searches cleared."
        }
    }

    fun selectSavedLocation(locationId: Long) {
        val location = uiState.value.savedLocations.firstOrNull { it.id == locationId } ?: run {
            message.value = "Saved place is no longer available."
            return
        }
        val place = location.toMapPlaceSelection()
        selectedPlace.value = place
        waypointTitle.value = location.title
        waypointNote.value = location.note
        waypointCategory.value = location.category
        focusOnPlace(place, "${location.title} selected.")
    }

    fun selectDroppedPin(latitude: Double, longitude: Double) {
        val place = MapPlaceSelection(
            title = "Dropped pin",
            subtitle = "Long press selection",
            latitude = latitude,
            longitude = longitude,
            source = MapPlaceSource.DroppedPin,
            capturedAtEpochMillis = System.currentTimeMillis(),
        )
        selectedPlace.value = place
        focusOnPlace(place, "Dropped pin set at ${formatCoordinates(latitude, longitude)}.")
    }

    fun selectRuntimePlace(place: MapPlaceSelection?) {
        selectedPlace.value = place
        if (place != null) {
            searchQuery.value = ""
        }
    }

    fun setNavigationTarget(locationId: Long) {
        viewModelScope.launch {
            clearNavigationReplayState()
            navigationSelectionOverride.value = null
            navigationOrigin.value = gpsTracker.currentSnapshotOrLastKnown() ?: navigationOrigin.value
            selectedRouteAlternativeIndex.value = 0
            preferencesRepository.setActiveNavigationTargetId(locationId)
            mapsRepository.setNavigationOverride(null)
            message.value = "Waypoint locked as the active navigation target."
        }
    }

    fun addSelectedPlaceAsNavigationStop() {
        val place = uiState.value.selectedPlace ?: run {
            message.value = "Select a place before adding a route stop."
            return
        }
        val currentTarget = uiState.value.activeNavigationPlace
        if (currentTarget != null && sameMapPlace(currentTarget, place)) {
            message.value = "${place.title} is already the route destination."
            return
        }
        if (navigationWaypoints.value.any { existing -> sameMapPlace(existing, place) }) {
            message.value = "${place.title} is already in the route stop list."
            return
        }
        if (navigationWaypoints.value.size >= MAX_NAVIGATION_STOPS) {
            message.value = "MapLibre-style waypoint routing is limited to $MAX_NAVIGATION_STOPS stops."
            return
        }
        navigationWaypoints.value = navigationWaypoints.value + place
        navigationOrigin.value = gpsTracker.currentSnapshotOrLastKnown() ?: navigationOrigin.value
        selectedRouteAlternativeIndex.value = 0
        message.value = "${place.title} added as route stop ${navigationWaypoints.value.size}."
    }

    fun removeNavigationWaypoint(index: Int) {
        val currentWaypoints = navigationWaypoints.value
        if (index !in currentWaypoints.indices) return
        val removed = currentWaypoints[index]
        navigationWaypoints.value = currentWaypoints.filterIndexed { waypointIndex, _ ->
            waypointIndex != index
        }
        selectedRouteAlternativeIndex.value = 0
        message.value = "${removed.title} removed from the route stop list."
    }

    fun clearNavigationWaypoints() {
        if (navigationWaypoints.value.isEmpty()) return
        navigationWaypoints.value = emptyList()
        selectedRouteAlternativeIndex.value = 0
        message.value = "Route stops cleared."
    }

    fun startNavigationToSelectedPlace() {
        val place = selectedPlace.value ?: uiState.value.selectedPlace ?: run {
            message.value = "Select a place before starting navigation."
            return
        }
        viewModelScope.launch {
            clearNavigationReplayState()
            navigationOrigin.value = gpsTracker.currentSnapshotOrLastKnown() ?: navigationOrigin.value
            navigationWaypoints.value = navigationWaypoints.value.filterNot { waypoint ->
                sameMapPlace(waypoint, place)
            }
            selectedRouteAlternativeIndex.value = 0
            if (place.source == MapPlaceSource.SavedLocation && place.id != null) {
                navigationSelectionOverride.value = null
                preferencesRepository.setActiveNavigationTargetId(place.id)
                mapsRepository.setNavigationOverride(null)
            } else {
                preferencesRepository.setActiveNavigationTargetId(null)
                navigationSelectionOverride.value = place
                mapsRepository.setNavigationOverride(place.toRecentMapPlaceSummary())
            }
            val routeStopCount = navigationWaypoints.value.size
            message.value = if (routeStopCount > 0) {
                "Navigation preview locked on ${place.title} via $routeStopCount stop(s)."
            } else {
                "Navigation preview locked on ${place.title}."
            }
        }
    }

    fun clearNavigationTarget() {
        viewModelScope.launch {
            clearNavigationReplayState()
            navigationSelectionOverride.value = null
            navigationOrigin.value = null
            navigationWaypoints.value = emptyList()
            selectedRouteAlternativeIndex.value = 0
            preferencesRepository.setActiveNavigationTargetId(null)
            mapsRepository.setNavigationOverride(null)
            message.value = "Navigation target cleared."
        }
    }

    fun selectRouteAlternative(index: Int) {
        selectedRouteAlternativeIndex.value = index
    }

    fun setRouteMode(mode: MapRouteMode) {
        if (navigationReplay.value != null) {
            clearNavigationReplayState()
            message.value = "Route simulation stopped because the route mode changed."
        }
        routeMode.value = mode
        selectedRouteAlternativeIndex.value = 0
    }

    fun toggleNavigationReplay() {
        val activeReplay = navigationReplay.value
        if (activeReplay != null) {
            clearNavigationReplayState()
            message.value = "Route simulation stopped."
            return
        }

        val target = uiState.value.activeNavigationPlace ?: run {
            message.value = "Select a navigation target before starting route simulation."
            return
        }
        val replayState = beginNavigationReplay(
            seedTelemetry = gpsTracker.telemetry.value,
            target = target,
            routeMode = uiState.value.selectedRouteMode,
        ) ?: run {
            message.value = "Acquire a live GPS fix before starting route simulation."
            return
        }

        navigationReplay.value = replayState
        navigationReplayJob?.cancel()
        navigationReplayJob = viewModelScope.launch {
            preferencesRepository.setFollowGpsOnMaps(true)
            if (replayState.arrived) {
                message.value = "Route simulation is already at ${target.title}."
                return@launch
            }
            message.value = "Route simulation started toward ${target.title}."
            while (isActive) {
                delay(NAVIGATION_REPLAY_STEP_INTERVAL_MS)
                val currentReplay = navigationReplay.value ?: break
                val nextReplay = advanceNavigationReplay(currentReplay)
                navigationReplay.value = nextReplay
                if (nextReplay.arrived) {
                    message.value = "Route simulation arrived at ${nextReplay.target.title}."
                    break
                }
            }
        }
    }

    fun setBookmarkCategoryFilter(category: String?) {
        bookmarkCategoryFilter.value = category
    }

    fun toggleGrid() {
        viewModelScope.launch {
            val nextEnabled = !uiState.value.showGrid
            preferencesRepository.setShowGridOnMaps(nextEnabled)
            message.value = if (nextEnabled) {
                "Grid overlay enabled."
            } else {
                "Grid overlay hidden."
            }
        }
    }

    fun setMapLabelLocale(locale: MapLabelLocale) {
        viewModelScope.launch {
            preferencesRepository.setMapLabelLocaleCode(locale.code)
            message.value = "Map labels switched to ${locale.label.lowercase(Locale.US)}."
        }
    }

    fun queueActiveNavigationBriefForChat(onQueued: () -> Unit = {}) {
        viewModelScope.launch {
            val state = uiState.value
            val target = state.activeNavigationPlace
            if (target == null) {
                message.value = "No active navigation target is selected."
                return@launch
            }
            val currentFix = state.telemetry.toLocationSnapshotOrNull() ?: gpsTracker.currentSnapshotOrLastKnown()
            sharedContextAttachmentRepository.queueNavigationAttachment(
                name = "Navigation brief ${target.title}",
                contextSummary = buildNavigationContextSummary(
                    target = target,
                    telemetry = state.telemetry,
                    currentFix = currentFix,
                    backtrackTrail = state.backtrackTrail,
                    activeMapLabel = resolveActiveMapLabel(
                        activePack = state.activePack,
                        supportingOverlayPacks = state.supportingOverlayPacks,
                    ),
                    routeGuidance = state.nativeRouteGuidance,
                ),
            )
            message.value = "Navigation brief attached. Opening Agent."
            onQueued()
        }
    }

    fun queueBacktrackTrailForChat(onQueued: () -> Unit = {}) {
        viewModelScope.launch {
            val state = uiState.value
            val trail = state.backtrackTrail
            if (trail.isEmpty()) {
                message.value = "There is no backtrack trail to attach."
                return@launch
            }
            val currentFix = state.telemetry.toLocationSnapshotOrNull() ?: gpsTracker.currentSnapshotOrLastKnown()
            sharedContextAttachmentRepository.queueNavigationAttachment(
                name = "Trail brief",
                contextSummary = buildTrailContextSummary(
                    trail = trail,
                    currentFix = currentFix,
                    activeMapLabel = resolveActiveMapLabel(
                        activePack = state.activePack,
                        supportingOverlayPacks = state.supportingOverlayPacks,
                    ),
                ),
            )
            message.value = "Trail brief attached. Opening Agent."
            onQueued()
        }
    }

    fun toggleBacktrack() {
        viewModelScope.launch {
            val nextEnabled = !uiState.value.backtrackEnabled
            preferencesRepository.setBacktrackEnabled(nextEnabled)
            if (nextEnabled) {
                gpsTracker.currentSnapshotOrLastKnown()?.let { snapshot ->
                    mapsRepository.recordBacktrackPoint(snapshot)
                }
            }
            message.value = if (nextEnabled) {
                "Backtrack breadcrumbs are recording while live GPS updates are active."
            } else {
                "Backtrack recording paused."
            }
        }
    }

    fun clearBacktrackTrail() {
        viewModelScope.launch {
            mapsRepository.clearBacktrackTrail()
            message.value = "Backtrack trail cleared from local storage."
        }
    }

    fun archiveBacktrackTrail() {
        viewModelScope.launch {
            val trail = uiState.value.backtrackTrail
            if (trail.isEmpty()) {
                message.value = "There is no backtrack trail to archive."
                return@launch
            }
            val summary = mapsRepository.saveTrack(
                title = defaultSavedTrackTitle(trail),
                points = trail,
                sourceLabel = "Backtrack trail",
            )
            message.value = "Archived ${summary.title} with ${summary.pointCount} point(s)."
        }
    }

    fun loadSavedTrack(trackId: String) {
        viewModelScope.launch {
            val track = mapsRepository.loadSavedTrack(trackId)
            if (track == null) {
                message.value = "Saved track is no longer available."
                return@launch
            }
            mapsRepository.replaceBacktrackTrail(track.points)
            focusOnTrack(
                points = track.points,
                confirmationMessage = "Loaded ${track.summary.title} into the active trail.",
            )
        }
    }

    fun beginSavedTrackEdit(trackId: String) {
        val track = uiState.value.savedTracks.firstOrNull { savedTrack -> savedTrack.id == trackId } ?: run {
            message.value = "Saved track is no longer available."
            return
        }
        editingSavedTrackId.value = track.id
        savedTrackDraftTitle.value = track.title
    }

    fun updateSavedTrackDraftTitle(value: String) {
        savedTrackDraftTitle.value = value
    }

    fun cancelSavedTrackEdit() {
        editingSavedTrackId.value = null
        savedTrackDraftTitle.value = ""
    }

    fun renameSavedTrack(trackId: String) {
        viewModelScope.launch {
            val title = savedTrackDraftTitle.value.trim()
            if (title.isBlank()) {
                message.value = "Saved track title cannot be blank."
                return@launch
            }
            val updated = mapsRepository.updateSavedTrackTitle(trackId, title)
            if (updated == null) {
                message.value = "Saved track is no longer available."
                return@launch
            }
            editingSavedTrackId.value = null
            savedTrackDraftTitle.value = ""
            message.value = "${updated.title} renamed in local tracks."
        }
    }

    fun deleteSavedTrack(trackId: String) {
        viewModelScope.launch {
            val trackTitle = uiState.value.savedTracks.firstOrNull { track -> track.id == trackId }?.title
            if (mapsRepository.deleteSavedTrack(trackId)) {
                if (editingSavedTrackId.value == trackId) {
                    editingSavedTrackId.value = null
                    savedTrackDraftTitle.value = ""
                }
                message.value = "${trackTitle ?: "Saved track"} removed from local storage."
            } else {
                message.value = "Saved track is no longer available."
            }
        }
    }

    fun deleteSavedLocation(locationId: Long) {
        viewModelScope.launch {
            val location = uiState.value.savedLocations.firstOrNull { it.id == locationId }
            mapsRepository.deleteLocation(locationId)
            if (uiState.value.activeNavigationTarget?.id == locationId) {
                preferencesRepository.setActiveNavigationTargetId(null)
                navigationSelectionOverride.value = null
                navigationOrigin.value = null
                mapsRepository.setNavigationOverride(null)
            }
            if (uiState.value.selectedPlace?.id == locationId) {
                selectedPlace.value = null
            }
            navigationWaypoints.value = navigationWaypoints.value.filterNot { waypoint ->
                waypoint.id == locationId
            }
            message.value = "${location?.title ?: "Saved place"} removed from local storage."
        }
    }

    fun saveCurrentLocation() {
        val snapshot = gpsTracker.currentSnapshotOrLastKnown()
        if (snapshot == null) {
            message.value = "No GPS fix is available yet."
            return
        }

        viewModelScope.launch {
            mapsRepository.saveLocation(
                title = waypointTitle.value.trim().ifBlank {
                    "Waypoint ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(snapshot.capturedAtEpochMillis))}"
                },
                note = waypointNote.value.trim().ifBlank {
                    "Captured from the offline GPS command map."
                },
                snapshot = snapshot,
                category = normalizeBookmarkCategory(waypointCategory.value),
            )
            waypointTitle.value = ""
            waypointNote.value = ""
            waypointCategory.value = ""
            message.value = "Waypoint saved to the offline map log."
        }
    }

    fun saveSelectedPlace() {
        val place = uiState.value.selectedPlace ?: run {
            message.value = "Select a place before saving it."
            return
        }
        viewModelScope.launch {
            val resolvedTitle = waypointTitle.value.trim().ifBlank { place.title }
            val resolvedNote = waypointNote.value.trim().ifBlank {
                place.note.ifBlank { "Saved from the map place card." }
            }
            val resolvedCategory = normalizeBookmarkCategory(
                waypointCategory.value.ifBlank { place.category },
            )
            if (place.source == MapPlaceSource.SavedLocation && place.id != null) {
                mapsRepository.updateLocation(
                    locationId = place.id,
                    title = resolvedTitle,
                    note = resolvedNote,
                    category = resolvedCategory,
                )
                selectedPlace.value = place.copy(
                    title = resolvedTitle,
                    note = resolvedNote,
                    category = resolvedCategory,
                )
                message.value = "${place.title} updated in local bookmarks."
            } else {
                mapsRepository.saveLocation(
                    title = resolvedTitle,
                    note = resolvedNote,
                    category = resolvedCategory,
                    latitude = place.latitude,
                    longitude = place.longitude,
                    capturedAtEpochMillis = place.capturedAtEpochMillis ?: System.currentTimeMillis(),
                )
                message.value = "${place.title} saved to local bookmarks."
            }
            waypointTitle.value = ""
            waypointNote.value = ""
            waypointCategory.value = ""
        }
    }

    fun importPlaces(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching { mapsInterchangeRepository.importPlaces(uri) }
                .getOrElse { error ->
                    message.value = error.message ?: "Import failed."
                    return@launch
                }
            result.places.forEach { place ->
                mapsRepository.saveLocation(
                    title = place.title,
                    note = place.note.ifBlank { "Imported from ${result.sourceLabel}." },
                    category = normalizeBookmarkCategory(place.category),
                    latitude = place.latitude,
                    longitude = place.longitude,
                    capturedAtEpochMillis = place.capturedAtEpochMillis ?: System.currentTimeMillis(),
                )
            }
            message.value = if (result.places.isEmpty()) {
                "No importable places were found in ${result.sourceLabel}."
            } else {
                "Imported ${result.places.size} place(s) from ${result.sourceLabel}."
            }
        }
    }

    fun importBacktrackTrail(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching { mapsInterchangeRepository.importTrack(uri) }
                .getOrElse { error ->
                    message.value = error.message ?: "Track import failed."
                    return@launch
                }
            val importedTracks = result.tracks.filter { track -> track.points.isNotEmpty() }
            val primaryTrack = result.primaryTrack
            if (primaryTrack == null || importedTracks.isEmpty()) {
                message.value = "No track points were found in ${result.sourceLabel}."
                return@launch
            }
            mapsRepository.replaceBacktrackTrail(primaryTrack.points)
            val archiveTitles = buildImportedTrackArchiveTitles(
                tracks = importedTracks,
                sourceLabel = result.sourceLabel,
            )
            val archivedTracks = importedTracks.mapIndexed { index, track ->
                mapsRepository.saveTrack(
                    title = archiveTitles[index],
                    points = track.points,
                    sourceLabel = listOfNotNull(
                        result.sourceLabel,
                        track.category.takeIf(String::isNotBlank),
                    ).joinToString(" | "),
                )
            }
            val primaryTrackTitle = importedTracks.indexOf(primaryTrack)
                .takeIf { index -> index >= 0 }
                ?.let { index -> archiveTitles[index] }
            val confirmationMessage = if (archivedTracks.size == 1) {
                "Imported ${primaryTrack.points.size} track point(s) into the backtrack trail and archived ${archivedTracks.single().title}."
            } else {
                "Imported ${archivedTracks.size} track(s) from ${result.sourceLabel}. Loaded ${primaryTrackTitle ?: "the primary track"} into the backtrack trail."
            }
            focusOnTrack(
                points = primaryTrack.points,
                confirmationMessage = confirmationMessage,
            )
        }
    }

    fun exportSavedPlaces(uri: Uri) {
        viewModelScope.launch {
            val places = uiState.value.visibleSavedLocations.ifEmpty { uiState.value.savedLocations }
            if (places.isEmpty()) {
                message.value = "There are no saved places to export."
                return@launch
            }
            val result = runCatching { mapsInterchangeRepository.exportPlaces(uri, places) }
                .getOrElse { error ->
                    message.value = error.message ?: "Export failed."
                    return@launch
                }
            message.value = "Exported ${result.exportedCount} place(s) to ${result.destinationLabel}."
        }
    }

    fun exportBacktrackTrail(uri: Uri) {
        viewModelScope.launch {
            val trail = uiState.value.backtrackTrail
            if (trail.isEmpty()) {
                message.value = "There is no backtrack trail to export."
                return@launch
            }
            val result = runCatching { mapsInterchangeRepository.exportTrack(uri, trail) }
                .getOrElse { error ->
                    message.value = error.message ?: "Track export failed."
                    return@launch
            }
            message.value = "Exported ${result.exportedCount} track point(s) to ${result.destinationLabel}."
        }
    }

    fun exportSavedTrack(trackId: String, uri: Uri) {
        viewModelScope.launch {
            val track = mapsRepository.loadSavedTrack(trackId)
            if (track == null) {
                message.value = "Saved track is no longer available."
                return@launch
            }
            val result = runCatching { mapsInterchangeRepository.exportTrack(uri, track.points) }
                .getOrElse { error ->
                    message.value = error.message ?: "Track export failed."
                    return@launch
            }
            message.value = "Exported ${track.summary.title} to ${result.destinationLabel}."
        }
    }

    fun queueSavedTrackForChat(trackId: String, onQueued: () -> Unit = {}) {
        viewModelScope.launch {
            val track = mapsRepository.loadSavedTrack(trackId)
            if (track == null) {
                message.value = "Saved track is no longer available."
                return@launch
            }
            val state = uiState.value
            val currentFix = state.telemetry.toLocationSnapshotOrNull() ?: gpsTracker.currentSnapshotOrLastKnown()
            sharedContextAttachmentRepository.queueNavigationAttachment(
                name = "Trail ${track.summary.title}",
                contextSummary = buildTrailContextSummary(
                    trail = track.points,
                    currentFix = currentFix,
                    activeMapLabel = resolveActiveMapLabel(
                        activePack = state.activePack,
                        supportingOverlayPacks = state.supportingOverlayPacks,
                    ),
                ),
            )
            message.value = "${track.summary.title} attached. Opening Agent."
            onQueued()
        }
    }

    fun queueTacticalSectorForChat(onQueued: () -> Unit = {}) {
        viewModelScope.launch {
            val state = uiState.value
            val manualCenter = state.currentViewport
                ?.takeUnless { state.followGps }
                ?.let { viewport -> LatLng(viewport.centerLat, viewport.centerLon) }
            val summary = buildTacticalSectorSummary(
                telemetry = state.telemetry,
                savedLocations = state.savedLocations,
                activeNavigationTarget = state.activeNavigationPlace,
                manualCenter = manualCenter,
            )
            sharedContextAttachmentRepository.queueLocationAttachment(
                name = "Tactical sector",
                contextSummary = buildTacticalSectorContextSummary(
                    summary = summary,
                    activeMapLabel = resolveActiveMapLabel(
                        activePack = state.activePack,
                        supportingOverlayPacks = state.supportingOverlayPacks,
                    ),
                ),
            )
            message.value = "Sector brief attached. Opening Agent."
            onQueued()
        }
    }

    fun queueCurrentLocationForChat(onQueued: () -> Unit = {}) {
        viewModelScope.launch {
            val preferences = preferencesRepository.observePreferences().first()
            if (!preferences.locationContextEnabled) {
                message.value = "Enable Location Context in Settings before sharing your current fix."
                return@launch
            }
            val locationBlock = locationContextProvider.buildLocationBlock()
            if (locationBlock == null) {
                message.value = "No live or last-known location context is available yet."
                return@launch
            }
            sharedContextAttachmentRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = buildString {
                    append("Location attachment from Maps")
                    append('\n')
                    append(locationBlock.content)
                },
            )
            message.value = "Current coordinates attached. Opening Agent for a location-aware prompt."
            onQueued()
        }
    }

    fun queueWaypointForChat(locationId: Long, onQueued: () -> Unit = {}) {
        viewModelScope.launch {
            val state = uiState.value
            val location = state.savedLocations.firstOrNull { it.id == locationId }
            if (location == null) {
                message.value = "Waypoint is no longer available."
                return@launch
            }
            val currentFix = state.telemetry.toLocationSnapshotOrNull() ?: gpsTracker.currentSnapshotOrLastKnown()
            sharedContextAttachmentRepository.queueNavigationAttachment(
                name = "Waypoint ${location.title}",
                contextSummary = buildWaypointContextSummary(
                    location = location.toMapPlaceSelection(),
                    currentFix = currentFix,
                ),
            )
            message.value = "${location.title} attached. Opening Agent."
            onQueued()
        }
    }

    fun queueSelectedPlaceForChat(onQueued: () -> Unit = {}) {
        viewModelScope.launch {
            val state = uiState.value
            val place = state.selectedPlace
            if (place == null) {
                message.value = "Select a place before sending it to Agent."
                return@launch
            }
            val currentFix = state.telemetry.toLocationSnapshotOrNull() ?: gpsTracker.currentSnapshotOrLastKnown()
            sharedContextAttachmentRepository.queueNavigationAttachment(
                name = "Place ${place.title}",
                contextSummary = buildWaypointContextSummary(
                    location = place,
                    currentFix = currentFix,
                ),
            )
            message.value = "${place.title} attached. Opening Agent."
            onQueued()
        }
    }

    fun dismissMessage() {
        message.value = null
    }

    fun showMessage(text: String) {
        message.value = text
    }

    fun setFollowGps(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFollowGpsOnMaps(enabled)
        }
    }

    fun setHeadingUp(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHeadingUpOnMaps(enabled)
        }
    }

    fun persistViewport(viewport: SavedMapViewport?) {
        viewModelScope.launch {
            preferencesRepository.setSavedMapViewport(viewport)
        }
    }

    fun updateRenderState(state: MapRenderState) {
        renderState.value = state
    }

    fun updateDiagnostics(next: MapDiagnosticsUi?) {
        diagnostics.value = next
    }

    fun queueMapSnapshotForChat(bitmap: Bitmap) {
        viewModelScope.launch {
            val state = uiState.value
            sharedContextAttachmentRepository.queueMapSnapshotAttachment(
                bitmap = bitmap,
                name = "map-snapshot-${System.currentTimeMillis()}.png",
                contextSummary = buildMapSnapshotContextSummary(state),
            )
            message.value = "Map snapshot queued for chat."
        }
    }

    private suspend fun focusOnTrack(
        points: List<LocationSnapshot>,
        confirmationMessage: String,
    ) {
        val viewport = buildTrackViewport(
            points = points,
            packId = uiState.value.activePack?.packId,
            fallbackZoom = uiState.value.currentViewport?.zoom ?: DEFAULT_MANUAL_SEARCH_ZOOM,
        ) ?: run {
            message.value = confirmationMessage
            return
        }
        preferencesRepository.setFollowGpsOnMaps(false)
        preferencesRepository.setSavedMapViewport(viewport)
        message.value = confirmationMessage
    }

    private fun focusOnPlace(place: MapPlaceSelection, confirmationMessage: String) {
        viewModelScope.launch {
            preferencesRepository.setFollowGpsOnMaps(false)
            preferencesRepository.setSavedMapViewport(
                SavedMapViewport(
                    centerLat = place.latitude,
                    centerLon = place.longitude,
                    zoom = uiState.value.currentViewport?.zoom ?: uiState.value.activePack?.center?.zoom ?: DEFAULT_MANUAL_SEARCH_ZOOM,
                    bearing = uiState.value.currentViewport?.bearing ?: 0.0,
                    pitch = uiState.value.currentViewport?.pitch ?: 0.0,
                    packId = uiState.value.activePack?.packId,
                ),
            )
            message.value = confirmationMessage
        }
    }

    private fun clearNavigationReplayState() {
        navigationReplayJob?.cancel()
        navigationReplayJob = null
        navigationReplay.value = null
    }

    private suspend fun reportRuntimeFailure(failureToken: Pair<String, String>) {
        if (lastReportedRuntimeFailure == failureToken) {
            return
        }
        val (packId, failureMessage) = failureToken
        lastReportedRuntimeFailure = failureToken
        val lifecycleResult = mapPackLifecycleManager.reportRuntimeFailure(
            packId = packId,
            errors = listOf(failureMessage),
        )
        message.value = mergeRuntimeFailureMessage(
            failureMessage = failureMessage,
            lifecycleMessage = lifecycleResult.message,
        )
    }

    override fun onCleared() {
        clearNavigationReplayState()
        super.onCleared()
    }
}

internal fun resolveInitialMapRenderState(
    selectedPackIssue: String?,
    selectedPackErrors: List<String>,
    attemptedPackErrors: List<String>,
    activePack: MapPackRuntime?,
): MapRenderState = when {
    selectedPackIssue != null -> MapRenderState.InvalidPack(
        selectedPackErrors.ifEmpty { listOf(selectedPackIssue) },
    )
    attemptedPackErrors.isNotEmpty() -> MapRenderState.InvalidPack(attemptedPackErrors)
    activePack == null -> MapRenderState.NoPack("No offline map pack is active. Install or activate one from Packages.")
    !activePack.isRenderable -> MapRenderState.InvalidPack(
        activePack.validationErrors.ifEmpty { listOf("The active map pack failed validation.") },
    )
    else -> MapRenderState.LoadingPack
}

private fun MapRenderState.runtimeFailureMessageOrNull(): String? = when (this) {
    is MapRenderState.StyleLoadFailed -> message
    else -> null
}

internal fun shouldClearRuntimeFailure(
    runtime: MapPackRuntime,
    renderState: MapRenderState,
): Boolean =
    renderState is MapRenderState.Ready && renderState.pack.packId == runtime.packId

private fun mergeRuntimeFailureMessage(
    failureMessage: String,
    lifecycleMessage: String?,
): String = lifecycleMessage
    ?.takeIf { it.isNotBlank() && !it.contains(failureMessage) }
    ?.let { "$failureMessage\n$it" }
    ?: failureMessage

internal fun reconcileMapRenderState(
    currentState: MapRenderState,
    nextState: MapRenderState,
    activePack: MapPackRuntime?,
): MapRenderState = when (nextState) {
    is MapRenderState.InvalidPack, is MapRenderState.NoPack -> nextState
    MapRenderState.LoadingPack -> when (currentState) {
        is MapRenderState.Ready ->
            if (currentState.pack.packId == activePack?.packId) currentState else nextState
        MapRenderState.InitializingRenderer,
        MapRenderState.LoadingStyle,
        is MapRenderState.StyleLoadFailed,
        is MapRenderState.TileSourceFailed,
        is MapRenderState.CameraOutOfBounds -> currentState
        else -> nextState
    }
    else -> nextState
}

@Composable
fun MapsScreen(
    viewModel: MapsViewModel = hiltViewModel(),
    fullscreen: Boolean = false,
    onEnterFullscreen: () -> Unit = {},
    onExitFullscreen: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onOpenPacks: () -> Unit = {},
    onOpenInsightStore: () -> Unit = {},
) {
    MapsNavigationScreenContent(
        viewModel = viewModel,
        fullscreen = fullscreen,
        onEnterFullscreen = onEnterFullscreen,
        onExitFullscreen = onExitFullscreen,
        onOpenChat = onOpenChat,
        onOpenPacks = onOpenPacks,
        onOpenInsightStore = onOpenInsightStore,
    )
}

@Composable
private fun MapsScreenContent(
    viewModel: MapsViewModel,
    fullscreen: Boolean,
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenPacks: () -> Unit,
    onOpenInsightStore: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val pipelineStatus = remember(
        uiState.mapPacks,
        uiState.activePack,
        uiState.activeMapPackId,
        uiState.selectedPackIssue,
        uiState.renderState,
    ) {
        buildMapPipelineStatus(uiState)
    }
    val selectableMapPacks = remember(uiState.mapPacks, uiState.renderableMapPackIds) {
        uiState.mapPacks.filter { it.id in uiState.renderableMapPackIds }
    }
    val navigationVector = remember(
        uiState.activeNavigationPlace,
        uiState.telemetry.latitude,
        uiState.telemetry.longitude,
    ) {
        val target = uiState.activeNavigationPlace
        val latitude = uiState.telemetry.latitude
        val longitude = uiState.telemetry.longitude
        if (target != null && latitude != null && longitude != null) {
            calculateNavigationVector(
                latitudeA = latitude,
                longitudeA = longitude,
                latitudeB = target.latitude,
                longitudeB = target.longitude,
            )
        } else {
            null
        }
    }
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val locationAccessState = remember(uiState.telemetry) {
        deriveMapLocationAccessState(uiState.telemetry)
    }
    val degradedLocationAccessState = locationAccessState as? MapLocationAccessState.Degraded
    val locateControl = remember(uiState.telemetry, uiState.followGps) {
        deriveMapLocateControl(
            telemetry = uiState.telemetry,
            followGps = uiState.followGps,
        )
    }
    var coordinateQuery by rememberSaveable { mutableStateOf("") }
    var snapshotRequestId by rememberSaveable { mutableStateOf(0) }
    var zoomInRequestId by rememberSaveable { mutableStateOf(0) }
    var zoomOutRequestId by rememberSaveable { mutableStateOf(0) }
    var overviewRouteRequestId by rememberSaveable { mutableStateOf(0) }
    var resetNorthUpRequestId by rememberSaveable { mutableStateOf(0) }
    var togglePerspectiveRequestId by rememberSaveable { mutableStateOf(0) }
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingSavedTrackExportId by rememberSaveable { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshTrackingState()
        if (hasLocationPermission(context)) {
            viewModel.startTracking()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importPlaces(uri)
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/geo+json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportSavedPlaces(uri)
        }
    }
    val trailImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importBacktrackTrail(uri)
        }
    }
    val trailExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/gpx+xml"),
    ) { uri ->
        if (uri != null) {
            pendingSavedTrackExportId?.let { trackId ->
                viewModel.exportSavedTrack(trackId, uri)
            } ?: viewModel.exportBacktrackTrail(uri)
        }
        pendingSavedTrackExportId = null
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

    TerraScreenBackground(
        modifier = Modifier.imePadding(),
        gradient = TerraScreenGradient.Maps,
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
                    viewModel.showMessage("Follow paused after manual map movement.")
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

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = spacing.md, top = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Surface(
                color = TerraSurface,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TerraBorder),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "LIVE FIX",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = formatCoordinates(uiState.telemetry),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = DmMonoFamily),
                        color = TerraTextPrimary,
                    )
                    Text(
                        text = buildString {
                            append(uiState.telemetry.accuracyMeters?.let { "${it.format(1)} m accuracy" } ?: "Awaiting live fix")
                            append(" | ")
                            append(if (uiState.followGps) "Follow GPS" else "Manual view")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TerraTextMuted,
                    )
                }
            }

            Surface(
                color = TerraSurface,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TerraBorder),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "MAP STACK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = uiState.activePack?.displayName ?: "Maps",
                        style = MaterialTheme.typography.labelLarge,
                        color = TerraTextPrimary,
                    )
                    Text(
                        text = "${pipelineStatus.installLabel} | ${pipelineStatus.activationLabel} | ${pipelineStatus.renderLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TerraTextMuted,
                    )
                }
            }

            Surface(
                color = TerraSurface,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TerraBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    AppTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        label = "Search saved places or enter coordinates",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (uiState.searchQuery.isBlank() && uiState.recentSearches.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recent places",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            GhostButton(
                                text = "Clear",
                                onClick = viewModel::clearRecentSearches,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            uiState.recentSearches.forEach { result ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectRecentSearch(result.place) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(text = result.place.title, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = result.supportingText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else if (uiState.searchResults.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            uiState.searchResults.forEach { result ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectSearchResult(result.place) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(text = result.place.title, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = result.supportingText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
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
                    .padding(horizontal = spacing.lg),
            )
        }

        if (degradedLocationAccessState != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = spacing.md, top = spacing.md * 10),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = degradedLocationAccessState.title,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = degradedLocationAccessState.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GhostButton(
                        text = degradedLocationAccessState.actionLabel,
                        onClick = {
                            when (degradedLocationAccessState.action) {
                                MapLocationAction.PermissionPrompt -> {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                }

                                MapLocationAction.AppSettings -> {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                            .setData(Uri.fromParts("package", context.packageName, null))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }

                                MapLocationAction.GpsSettings -> {
                                    context.startActivity(
                                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            FloatingMapAction(
                label = "+",
                onClick = {
                    if (uiState.followGps) {
                        viewModel.setFollowGps(false)
                    }
                    zoomInRequestId += 1
                },
            )
            FloatingMapAction(
                label = "-",
                onClick = {
                    if (uiState.followGps) {
                        viewModel.setFollowGps(false)
                    }
                    zoomOutRequestId += 1
                },
            )
            FloatingMapAction(
                label = locateControl.label,
                onClick = {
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
                },
            )
            if (uiState.activeNavigationPlace != null) {
                FloatingMapAction(
                    label = "Route",
                    onClick = { overviewRouteRequestId += 1 },
                )
            }
            FloatingMapAction(
                label = "North",
                onClick = { resetNorthUpRequestId += 1 },
            )
            FloatingMapAction(
                label = "Tilt",
                onClick = { togglePerspectiveRequestId += 1 },
            )
            FloatingMapAction(
                label = if (detailsExpanded) "Hide" else "More",
                onClick = { detailsExpanded = !detailsExpanded },
            )
        }

        if (fullscreen) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = spacing.md, vertical = spacing.md),
            ) {
                Text(
                    text = "${uiState.diagnostics?.centerLabel ?: formatCoordinates(uiState.telemetry)} | ${renderStateLabel(uiState.renderState)}",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        CompactMapStatusChip(
                            label = "Fix",
                            value = buildCompactFixStatusLabel(
                                telemetry = uiState.telemetry,
                                followGps = uiState.followGps,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        CompactMapStatusChip(
                            label = "Map",
                            value = uiState.activePack?.displayName ?: "Grid",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    CompactMapStatusChip(
                        label = "Pipeline",
                        value = "${pipelineStatus.validationLabel} | ${pipelineStatus.activationLabel} | ${pipelineStatus.renderLabel}",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        CompactMapStatusChip(
                            label = "View",
                            value = if (uiState.followGps) "Follow GPS" else "Manual view",
                            modifier = Modifier.weight(1f),
                        )
                        CompactMapStatusChip(
                            label = "Locate",
                            value = locateControl.label,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    uiState.activeNavigationPlace?.let { target ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                CompactMapStatusChip(
                                    label = "Target",
                                    value = buildString {
                                        append(target.title)
                                        navigationVector?.let { vector ->
                                            append(" | ")
                                            append(formatDistanceMeters(vector.distanceMeters))
                                            append(" @ ")
                                            append(formatBearing(vector.bearingDegrees))
                                        } ?: append(" | Awaiting live fix")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (uiState.navigationWaypoints.isNotEmpty()) {
                                    Text(
                                        text = "Route stops",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    uiState.navigationWaypoints.forEachIndexed { index, waypoint ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            CompactMapStatusChip(
                                                label = "Stop ${index + 1}",
                                                value = waypoint.title,
                                                modifier = Modifier.weight(1f),
                                            )
                                            GhostButton(
                                                text = "Remove",
                                                onClick = { viewModel.removeNavigationWaypoint(index) },
                                            )
                                        }
                                    }
                                }
                                uiState.nativeRouteGuidance?.let { guidance ->
                                    Text(
                                        text = guidance.headline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (guidance.isError) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    guidance.detail.takeIf(String::isNotBlank)?.let { detail ->
                                        Text(
                                            text = detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    guidance.secondaryDetail.takeIf(String::isNotBlank)?.let { detail ->
                                        Text(
                                            text = detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (guidance.alternatives.isNotEmpty()) {
                                        Text(
                                            text = "Route alternatives",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                        ) {
                                            guidance.alternatives.forEach { alternative ->
                                                Surface(
                                                    color = if (alternative.isSelected) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier.clickable {
                                                        viewModel.selectRouteAlternative(alternative.index)
                                                    },
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    ) {
                                                        Text(
                                                            text = alternative.label,
                                                            style = MaterialTheme.typography.labelLarge,
                                                        )
                                                        Text(
                                                            text = alternative.detail,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    guidance.facts.chunked(2).forEach { factRow ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                        ) {
                                            factRow.forEach { fact ->
                                                CompactMapStatusChip(
                                                    label = fact.label,
                                                    value = fact.value,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            if (factRow.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                    if (guidance.maneuvers.isNotEmpty()) {
                                        Text(
                                            text = "Upcoming maneuvers",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        guidance.maneuvers.take(5).forEach { maneuver ->
                                            Text(
                                                text = listOfNotNull(
                                                    maneuver.distanceLabel.takeIf(String::isNotBlank),
                                                    maneuver.instruction,
                                                ).joinToString(" | "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            maneuver.laneGuidance.takeIf(String::isNotBlank)?.let { lanes ->
                                                Text(
                                                    text = "Lanes: $lanes",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        if (guidance.maneuvers.size > 5) {
                                            Text(
                                                text = "+${guidance.maneuvers.size - 5} more",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                uiState.navigationReplayUi?.let { replay ->
                                    CompactMapStatusChip(
                                        label = "Replay",
                                        value = replay.detailLabel,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    GhostButton(
                                        text = if (uiState.navigationReplayUi == null) "Simulate" else "Stop Sim",
                                        onClick = viewModel::toggleNavigationReplay,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GhostButton(
                                        text = "Attach Brief",
                                        onClick = { viewModel.queueActiveNavigationBriefForChat(onOpenChat) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (uiState.navigationWaypoints.isNotEmpty()) {
                                    GhostButton(
                                        text = "Clear Stops",
                                        onClick = viewModel::clearNavigationWaypoints,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                GhostButton(
                                    text = "Clear Target",
                                    onClick = viewModel::clearNavigationTarget,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    uiState.selectedPlace?.let { selectedPlace ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Text(text = selectedPlace.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = listOf(
                                        selectedPlace.subtitle,
                                        formatCoordinates(selectedPlace.latitude, selectedPlace.longitude),
                                    ).filter(String::isNotBlank).joinToString(" | "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                uiState.routePreview?.let { preview ->
                                    Text(
                                        text = buildString {
                                            append(preview.mode.label)
                                            append(" | ")
                                            append(formatDistanceMeters(preview.distanceMeters))
                                            append(" | ")
                                            append("${preview.etaMinutes} min ETA")
                                            preview.bearingDegrees?.let { bearing ->
                                                append(" | ")
                                                append(formatBearing(bearing))
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    MapRouteMode.entries.forEach { mode ->
                                        Surface(
                                            color = if (mode == uiState.selectedRouteMode) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            } else {
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.clickable { viewModel.setRouteMode(mode) },
                                        ) {
                                            Text(
                                                text = mode.label,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    GhostButton(
                                        text = "Navigate",
                                        onClick = viewModel::startNavigationToSelectedPlace,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GhostButton(
                                        text = "Add Stop",
                                        onClick = viewModel::addSelectedPlaceAsNavigationStop,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GhostButton(
                                        text = "Attach",
                                        onClick = { viewModel.queueSelectedPlaceForChat(onOpenChat) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    GhostButton(
                                        text = if (selectedPlace.source == MapPlaceSource.SavedLocation) "Update" else "Save",
                                        onClick = viewModel::saveSelectedPlace,
                                        modifier = Modifier.weight(1f),
                                    )
                                    GhostButton(
                                        text = "Clear",
                                        onClick = viewModel::clearSelectedPlace,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        GhostButton(
                            text = "Save",
                            onClick = viewModel::saveCurrentLocation,
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            text = "Attach",
                            onClick = { viewModel.queueCurrentLocationForChat(onOpenChat) },
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            text = "Sector",
                            onClick = { viewModel.queueTacticalSectorForChat(onOpenChat) },
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            text = "Share",
                            onClick = { snapshotRequestId += 1 },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (detailsExpanded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GhostButton(
                                text = if (fullscreen) "Exit full" else "Full screen",
                                onClick = {
                                    if (fullscreen) onExitFullscreen() else onEnterFullscreen()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(
                                text = if (uiState.followGps) "Following GPS" else "Manual view",
                                onClick = { viewModel.setFollowGps(!uiState.followGps) },
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(
                                text = if (uiState.showGrid) "Grid on" else "Grid off",
                                onClick = viewModel::toggleGrid,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GhostButton(
                                text = "Import",
                                onClick = {
                                    importLauncher.launch(
                                        arrayOf(
                                            "application/json",
                                            "application/geo+json",
                                            "application/gpx+xml",
                                            "application/vnd.google-earth.kml+xml",
                                            "text/xml",
                                            "*/*",
                                        ),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(
                                text = "Export",
                                onClick = {
                                    exportLauncher.launch("insight-terra-saved-places.geojson")
                                },
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(
                                text = "Backtrack",
                                onClick = viewModel::toggleBacktrack,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GhostButton(
                                text = "Import Trail",
                                onClick = {
                                    trailImportLauncher.launch(
                                        arrayOf(
                                            "application/gpx+xml",
                                            "application/geo+json",
                                            "application/json",
                                            "text/xml",
                                        ),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(
                                text = "Export Trail",
                                onClick = {
                                    pendingSavedTrackExportId = null
                                    trailExportLauncher.launch("insight-terra-backtrack.gpx")
                                },
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(
                                text = "Archive Trail",
                                onClick = viewModel::archiveBacktrackTrail,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GhostButton(
                                text = "Attach Trail",
                                onClick = { viewModel.queueBacktrackTrailForChat(onOpenChat) },
                                modifier = Modifier.weight(1f),
                            )
                            GhostButton(
                                text = "Clear Trail",
                                onClick = viewModel::clearBacktrackTrail,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (uiState.savedTracks.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    Text(text = "Saved Tracks", style = MaterialTheme.typography.titleSmall)
                                    uiState.savedTracks.take(4).forEach { track ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(spacing.sm),
                                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                            ) {
                                                val editingTrack = uiState.editingSavedTrackId == track.id
                                                if (editingTrack) {
                                                    AppTextField(
                                                        value = uiState.savedTrackDraftTitle,
                                                        onValueChange = viewModel::updateSavedTrackDraftTitle,
                                                        label = "Track name",
                                                        modifier = Modifier.fillMaxWidth(),
                                                        singleLine = true,
                                                    )
                                                } else {
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                    )
                                                }
                                                Text(
                                                    text = buildSavedTrackMetadataLabel(track),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                                ) {
                                                    if (editingTrack) {
                                                        GhostButton(
                                                            text = "Save",
                                                            onClick = { viewModel.renameSavedTrack(track.id) },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        GhostButton(
                                                            text = "Cancel",
                                                            onClick = viewModel::cancelSavedTrackEdit,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    } else {
                                                        GhostButton(
                                                            text = "Load",
                                                            onClick = { viewModel.loadSavedTrack(track.id) },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        GhostButton(
                                                            text = "Attach",
                                                            onClick = { viewModel.queueSavedTrackForChat(track.id, onOpenChat) },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        GhostButton(
                                                            text = "Edit",
                                                            onClick = { viewModel.beginSavedTrackEdit(track.id) },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                }
                                                if (!editingTrack) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                                    ) {
                                                        GhostButton(
                                                            text = "Export",
                                                            onClick = {
                                                                pendingSavedTrackExportId = track.id
                                                                trailExportLauncher.launch(suggestedTrackExportFileName(track))
                                                            },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        GhostButton(
                                                            text = "Delete",
                                                            onClick = { viewModel.deleteSavedTrack(track.id) },
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            GhostButton(
                                text = if (uiState.regionalMapDownload == null) "Regions" else "Refresh Regions",
                                onClick = viewModel::openRegionalMapDownloader,
                                modifier = Modifier.weight(1f),
                            )
                            if (uiState.regionalMapDownload != null) {
                                GhostButton(
                                    text = "Hide Regions",
                                    onClick = viewModel::dismissRegionalMapDownloader,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        uiState.regionalMapDownload?.let { selector ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    Text(
                                        text = "Regional downloader",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    if (selector.loading) {
                                        Text(
                                            text = "Loading regional map catalogs...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                        ) {
                                            selector.sourcePacks.forEach { sourcePack ->
                                                Surface(
                                                    color = if (selector.selectedSourcePackId == sourcePack.id) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                                    },
                                                    shape = RoundedCornerShape(18.dp),
                                                    modifier = Modifier.clickable {
                                                        viewModel.selectRegionalMapSourcePack(sourcePack.id)
                                                    },
                                                ) {
                                                    Text(
                                                        text = sourcePack.title,
                                                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                        }

                                        val groupedOptions = selector.options.groupOptionsForRegionalSelector()
                                        if (groupedOptions.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                            ) {
                                                groupedOptions.forEach { group ->
                                                    Surface(
                                                        color = if (selector.selectedGroupLabel == group.label) {
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                                        },
                                                        shape = RoundedCornerShape(18.dp),
                                                        modifier = Modifier.clickable {
                                                            viewModel.selectRegionalMapGroup(group.label)
                                                        },
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                                        ) {
                                                            Text(text = group.label, style = MaterialTheme.typography.labelLarge)
                                                            Text(
                                                                text = group.summary,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        selector.options
                                            .filter { option ->
                                                selector.selectedGroupLabel == null || option.groupLabel == selector.selectedGroupLabel
                                            }
                                            .forEach { option ->
                                                Surface(
                                                    color = if (selector.selectedOptionId == option.id) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { viewModel.selectRegionalMapOption(option.id) },
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(spacing.md),
                                                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                                    ) {
                                                        Text(text = option.title, style = MaterialTheme.typography.labelLarge)
                                                        Text(
                                                            text = "${option.regionLabel} | ${option.sizeBytes.toReadableSize()} | ${option.providerLabel}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                        Text(
                                                            text = option.description,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                        option.warning.takeIf(String::isNotBlank)?.let { warning ->
                                                            Text(
                                                                text = warning,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                        if (selector.options.isNotEmpty()) {
                                            selector.downloadingOptionId?.let {
                                                Text(
                                                    text = selector.downloadProgress?.let { progress ->
                                                        "Download progress: ${(progress * 100).toInt()}%"
                                                    } ?: "Download in progress...",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                            ) {
                                                GhostButton(
                                                    text = if (selector.downloadingOptionId != null) "Downloading..." else "Download Region",
                                                    onClick = viewModel::downloadSelectedRegionalMap,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                GhostButton(
                                                    text = if (selector.downloadingOptionId != null) "Cancel" else "Open Packs",
                                                    onClick = {
                                                        if (selector.downloadingOptionId != null) {
                                                            viewModel.cancelRegionalMapDownload()
                                                        } else {
                                                            onOpenPacks()
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            AppTextField(
                                value = coordinateQuery,
                                onValueChange = { coordinateQuery = it },
                                label = "Lat, Lon",
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            PrimaryButton(
                                text = "Go",
                                onClick = {
                                    val coordinates = parseCoordinateSearchInput(coordinateQuery)
                                    if (coordinates == null) {
                                        viewModel.showMessage("Enter decimal coordinates like 49.2827, -123.1207.")
                                    } else {
                                        viewModel.persistViewport(
                                            SavedMapViewport(
                                                centerLat = coordinates.latitude,
                                                centerLon = coordinates.longitude,
                                                zoom = uiState.currentViewport?.zoom ?: DEFAULT_MANUAL_SEARCH_ZOOM,
                                                bearing = uiState.currentViewport?.bearing ?: 0.0,
                                                pitch = uiState.currentViewport?.pitch ?: 0.0,
                                                packId = uiState.activePack?.packId,
                                            ),
                                        )
                                        viewModel.setFollowGps(false)
                                        viewModel.showMessage("Viewport moved to ${formatCoordinates(coordinates.latitude, coordinates.longitude)}.")
                                    }
                                },
                                modifier = Modifier.weight(0.35f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            AppTextField(
                                value = uiState.waypointTitle,
                                onValueChange = viewModel::updateWaypointTitle,
                                label = "Waypoint name",
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            AppTextField(
                                value = uiState.waypointNote,
                                onValueChange = viewModel::updateWaypointNote,
                                label = "Note",
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                        }

                        AppTextField(
                            value = uiState.waypointCategory,
                            onValueChange = viewModel::updateWaypointCategory,
                            label = "Collection",
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )

                        if (selectableMapPacks.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                selectableMapPacks.forEach { pack ->
                                    Surface(
                                        color = if (pack.id == uiState.activeMapPackId) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.clickable { viewModel.activateMapPack(pack.id) },
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                        ) {
                                            Text(text = pack.title, style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                text = pack.sizeBytes.toReadableSize(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (uiState.mapPacks.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Installed map packs need to pass validation before they can be activated here.",
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (uiState.savedLocations.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    Surface(
                                        color = if (uiState.selectedBookmarkCategory == null) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.clickable {
                                            viewModel.setBookmarkCategoryFilter(null)
                                        },
                                    ) {
                                        Text(
                                            text = "All",
                                            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                    uiState.bookmarkCategories.forEach { category ->
                                        Surface(
                                            color = if (uiState.selectedBookmarkCategory == category) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.clickable {
                                                viewModel.setBookmarkCategoryFilter(category)
                                            },
                                        ) {
                                            Text(
                                                text = bookmarkCategoryDisplayLabel(category),
                                                modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                }

                                uiState.visibleSavedLocations.take(3).forEach { location ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(spacing.md),
                                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                        ) {
                                            Text(text = location.title, style = MaterialTheme.typography.titleMedium)
                                            if (location.category.isNotBlank()) {
                                                Text(
                                                    text = location.category,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Text(
                                                text = formatCoordinates(location.latitude, location.longitude),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                                GhostButton(
                                                    text = "Open",
                                                    onClick = { viewModel.selectSavedLocation(location.id) },
                                                )
                                                GhostButton(
                                                    text = "Target",
                                                    onClick = { viewModel.setNavigationTarget(location.id) },
                                                )
                                                GhostButton(
                                                    text = "Attach",
                                                    onClick = { viewModel.queueWaypointForChat(location.id, onOpenChat) },
                                                )
                                                GhostButton(
                                                    text = "Delete",
                                                    onClick = { viewModel.deleteSavedLocation(location.id) },
                                                )
                                            }
                                        }
                                    }
                                }
                                if (uiState.visibleSavedLocations.isEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "No saved places are in ${bookmarkCategoryDisplayLabel(uiState.selectedBookmarkCategory)}.",
                                            modifier = Modifier.padding(spacing.md),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            CompactMapStatusChip(
                                label = "Center",
                                value = uiState.diagnostics?.centerLabel ?: formatCoordinates(uiState.telemetry),
                                modifier = Modifier.weight(1f),
                            )
                            CompactMapStatusChip(
                                label = "Camera",
                                value = buildString {
                                    append("Z ")
                                    append(uiState.diagnostics?.zoomLabel ?: "--")
                                    append(" | ")
                                    append(uiState.diagnostics?.bearingLabel ?: "0°")
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        uiState.selectedPackIssue?.let { issue ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.74f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = issue,
                                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }

                    uiState.message?.let { message ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                GhostButton(
                                    text = "Dismiss",
                                    onClick = viewModel::dismissMessage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OfflineMapPanel(
    telemetry: GpsTelemetry,
    savedLocations: List<SavedLocationSummary>,
    backtrackTrail: List<LocationSnapshot>,
    meshOverlay: MeshMapOverlayState,
    activeMapPack: MapPackRuntime?,
    supportingOverlayPacks: List<MapPackRuntime>,
    activeNavigationTarget: MapPlaceSelection?,
    navigationOrigin: LocationSnapshot?,
    navigationWaypoints: List<MapPlaceSelection>,
    selectedRouteAlternativeIndex: Int,
    selectedPlace: MapPlaceSelection?,
    followUser: Boolean,
    headingUp: Boolean,
    currentViewport: SavedMapViewport?,
    showGrid: Boolean,
    mapLabelLocale: MapLabelLocale,
    searchQuery: String,
    routeMode: MapRouteMode,
    snapshotRequestId: Int,
    zoomInRequestId: Int,
    zoomOutRequestId: Int,
    overviewRouteRequestId: Int,
    resetNorthUpRequestId: Int,
    togglePerspectiveRequestId: Int,
    onMapLongPress: (Double, Double) -> Unit,
    onPlaceSelectionChanged: (MapPlaceSelection?) -> Unit,
    onSearchResultsChanged: (List<MapSearchResultUi>) -> Unit,
    onRouteGuidanceChanged: (NativeRouteGuidanceUi?) -> Unit,
    onPersistViewport: (SavedMapViewport?) -> Unit,
    onRenderStateChanged: (MapRenderState) -> Unit,
    onDiagnosticsChanged: (MapDiagnosticsUi?) -> Unit,
    onFollowPausedByGesture: () -> Unit,
    onSnapshotCaptured: (Bitmap?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coordinator = rememberMapsRuntimeEngine(
        onViewportPersisted = { viewport ->
            onPersistViewport(viewport)
        },
    )
    val mapView = remember(coordinator, context) {
        coordinator.createView(context)
    }
    val renderStateUpdateGate = remember(mapView) { AtomicBoolean(true) }
    val streetLabels by coordinator.streetLabels.collectAsState()
    val supportingOverlayKey = remember(supportingOverlayPacks) {
        supportingOverlayPacks.supportingOverlayReloadKey()
    }
    val activeOverlayKey = remember(activeMapPack) {
        activeMapPack?.overlayContentFingerprint().orEmpty()
    }
    var manualMapCenter by remember { mutableStateOf<LatLng?>(null) }
    var lastFollowSnapshot by remember { mutableStateOf<LocationSnapshot?>(null) }
    var lastFollowBearing by remember { mutableStateOf<Double?>(null) }
    var manualViewportSeeded by rememberSaveable(activeMapPack?.packId) { mutableStateOf(false) }

    DisposableEffect(mapView, lifecycleOwner) {
        val memoryCallbacks = object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            override fun onLowMemory() {
                coordinator.onLowMemory()
            }

            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
                    coordinator.onLowMemory()
                }
            }
        }
        val observer = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                coordinator.onStart()
            }

            override fun onResume(owner: LifecycleOwner) {
                coordinator.onResume()
            }

            override fun onPause(owner: LifecycleOwner) {
                coordinator.onPause()
            }

            override fun onStop(owner: LifecycleOwner) {
                coordinator.onStop()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                coordinator.onDestroy()
            }
        }

        context.applicationContext.registerComponentCallbacks(memoryCallbacks)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            renderStateUpdateGate.set(false)
            context.applicationContext.unregisterComponentCallbacks(memoryCallbacks)
            lifecycleOwner.lifecycle.removeObserver(observer)
            coordinator.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        coordinator.setOnUserCameraGestureListener(onFollowPausedByGesture)
        coordinator.setOnMapLongPressListener(onMapLongPress)
        coordinator.setOnPlaceSelectionListener(onPlaceSelectionChanged)
        coordinator.setOnSearchResultsListener(onSearchResultsChanged)
        coordinator.setOnRouteGuidanceListener(onRouteGuidanceChanged)
        coordinator.setOnDiagnosticsListener(onDiagnosticsChanged)
        coordinator.attach(mapView)
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    LaunchedEffect(
        onFollowPausedByGesture,
        onMapLongPress,
        onPlaceSelectionChanged,
        onSearchResultsChanged,
        onRouteGuidanceChanged,
    ) {
        coordinator.setOnUserCameraGestureListener(onFollowPausedByGesture)
        coordinator.setOnMapLongPressListener(onMapLongPress)
        coordinator.setOnPlaceSelectionListener(onPlaceSelectionChanged)
        coordinator.setOnSearchResultsListener(onSearchResultsChanged)
        coordinator.setOnRouteGuidanceListener(onRouteGuidanceChanged)
        coordinator.setOnDiagnosticsListener(onDiagnosticsChanged)
    }

    LaunchedEffect(
        coordinator,
        activeMapPack?.packId,
        activeMapPack?.resolvedStyleJson,
        activeMapPack?.stylePath,
        activeOverlayKey,
        supportingOverlayKey,
    ) {
        coordinator.loadPack(
            pack = activeMapPack,
            supportingOverlays = supportingOverlayPacks,
        )
        coordinator.restoreViewport(currentViewport)
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    LaunchedEffect(coordinator, mapView) {
        coordinator.renderState.collect { state ->
            if (renderStateUpdateGate.get()) {
                onRenderStateChanged(state)
                onDiagnosticsChanged(coordinator.diagnostics())
            }
        }
    }

    LaunchedEffect(
        telemetry,
        savedLocations,
        backtrackTrail,
        meshOverlay,
        activeNavigationTarget?.id,
        activeNavigationTarget?.latitude,
        activeNavigationTarget?.longitude,
        navigationOrigin?.latitude,
        navigationOrigin?.longitude,
        navigationOrigin?.capturedAtEpochMillis,
        navigationWaypoints,
        selectedRouteAlternativeIndex,
        selectedPlace?.id,
        selectedPlace?.latitude,
        selectedPlace?.longitude,
        manualMapCenter?.latitude,
        manualMapCenter?.longitude,
        activeMapPack?.packId,
        activeOverlayKey,
        supportingOverlayKey,
        showGrid,
        followUser,
        searchQuery,
        routeMode,
        mapLabelLocale,
    ) {
        coordinator.updateContext(
            MapsRuntimeContext(
                telemetry = telemetry,
                savedLocations = savedLocations,
                backtrackTrail = backtrackTrail,
                meshOverlay = meshOverlay,
                activeNavigationTarget = activeNavigationTarget,
                navigationOrigin = navigationOrigin,
                navigationWaypoints = navigationWaypoints,
                selectedRouteAlternativeIndex = selectedRouteAlternativeIndex,
                selectedPlace = selectedPlace,
                searchQuery = searchQuery,
                routeMode = routeMode,
                mapLabelLocale = mapLabelLocale,
                manualCenter = manualMapCenter,
                showGrid = showGrid,
                followUser = followUser,
            ),
        )
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    LaunchedEffect(
        followUser,
        telemetry.latitude,
        telemetry.longitude,
        currentViewport?.centerLat,
        currentViewport?.centerLon,
        activeMapPack?.packId,
        supportingOverlayPacks.size,
        supportingOverlayPacks.firstOrNull()?.packId,
    ) {
        val effectiveViewportPack = activeMapPack ?: preferredSupportingOverlayPack(supportingOverlayPacks)
        val restoreViewportTarget = resolveFollowViewportRestoreTarget(
            currentViewport = currentViewport,
            activePack = activeMapPack,
            supportingOverlayPacks = supportingOverlayPacks,
        )
        if (followUser) {
            manualMapCenter = null
            val hasNavigationTarget = activeNavigationTarget != null
            if (!hasNavigationTarget) {
                lastFollowBearing = null
            }
            val snapshot = telemetry.toLocationSnapshotOrNull()
            val shouldRestoreOverlayOverview =
                activeMapPack == null &&
                    supportingOverlayPacks.isNotEmpty() &&
                    snapshot == null &&
                    (currentViewport == null || currentViewport.packId != effectiveViewportPack?.packId)
            val preserveOverlayOverview = shouldPreserveOverlayOverviewWhileFollowing(
                previousFix = lastFollowSnapshot,
                liveFix = snapshot,
                currentViewport = currentViewport,
                activePack = effectiveViewportPack,
                isOverlayOnlyMode = activeMapPack == null && supportingOverlayPacks.isNotEmpty(),
            )
            val shouldSeedFromLiveFix = shouldSeedManualViewportFromLiveFix(
                liveFix = snapshot,
                currentViewport = currentViewport,
                activePack = effectiveViewportPack,
            )
            if (shouldRestoreOverlayOverview) {
                coordinator.restoreViewport(restoreViewportTarget)
                lastFollowSnapshot = null
            } else if (preserveOverlayOverview) {
                if (currentViewport == null || currentViewport.packId != effectiveViewportPack?.packId) {
                    coordinator.restoreViewport(restoreViewportTarget)
                } else if (restoreViewportTarget == null) {
                    coordinator.restoreViewport(null)
                }
                lastFollowSnapshot = snapshot
            } else if (
                shouldRecenterFollowingViewport(
                    previousFix = lastFollowSnapshot,
                    candidateFix = snapshot,
                    currentViewport = currentViewport,
                    activePack = effectiveViewportPack,
                )
            ) {
                val liveFix = checkNotNull(snapshot)
                val targetFollowBearing = resolveFollowViewportBearing(
                    telemetry = telemetry,
                    headingUpEnabled = headingUp,
                    hasNavigationTarget = hasNavigationTarget,
                )
                val followBearing = smoothFollowViewportBearing(
                    previousBearing = lastFollowBearing,
                    targetBearing = targetFollowBearing,
                )
                coordinator.centerOn(
                    latitude = liveFix.latitude,
                    longitude = liveFix.longitude,
                    zoom = resolveFollowViewportZoom(
                        currentViewport = currentViewport,
                        activePack = effectiveViewportPack,
                        hasSupportingOverlays = supportingOverlayPacks.isNotEmpty(),
                        seedingFromLiveFix = shouldSeedFromLiveFix,
                    ),
                    bearing = followBearing,
                    tilt = resolveFollowViewportPitch(
                        hasNavigationTarget = hasNavigationTarget,
                        bearingDegrees = followBearing,
                    ),
                )
                lastFollowSnapshot = liveFix
                lastFollowBearing = followBearing
            }
        } else {
            lastFollowBearing = null
            val snapshot = telemetry.toLocationSnapshotOrNull()
            if (!manualViewportSeeded && shouldSeedManualViewportFromLiveFix(snapshot, currentViewport, effectiveViewportPack)) {
                val liveFix = checkNotNull(snapshot)
                manualMapCenter = LatLng(liveFix.latitude, liveFix.longitude)
                coordinator.centerOn(
                    latitude = liveFix.latitude,
                    longitude = liveFix.longitude,
                    zoom = currentViewport?.zoom ?: effectiveViewportPack?.center?.zoom ?: 15.0,
                )
                lastFollowSnapshot = liveFix
                manualViewportSeeded = true
            } else if (currentViewport != null) {
                manualMapCenter = LatLng(currentViewport.centerLat, currentViewport.centerLon)
                coordinator.restoreViewport(currentViewport)
                lastFollowSnapshot = null
                manualViewportSeeded = true
            } else if (!manualViewportSeeded && snapshot != null) {
                manualMapCenter = LatLng(snapshot.latitude, snapshot.longitude)
                coordinator.centerOn(
                    latitude = snapshot.latitude,
                    longitude = snapshot.longitude,
                    zoom = effectiveViewportPack?.center?.zoom ?: 15.0,
                )
                lastFollowSnapshot = snapshot
                manualViewportSeeded = true
            }
        }
    }

    LaunchedEffect(snapshotRequestId) {
        if (snapshotRequestId <= 0) return@LaunchedEffect
        onSnapshotCaptured(coordinator.captureSnapshot())
    }

    LaunchedEffect(zoomInRequestId) {
        if (zoomInRequestId <= 0) return@LaunchedEffect
        coordinator.adjustZoom(delta = 1.0)
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    LaunchedEffect(zoomOutRequestId) {
        if (zoomOutRequestId <= 0) return@LaunchedEffect
        coordinator.adjustZoom(delta = -1.0)
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    LaunchedEffect(overviewRouteRequestId) {
        if (overviewRouteRequestId <= 0) return@LaunchedEffect
        coordinator.overviewRoute()
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    LaunchedEffect(resetNorthUpRequestId) {
        if (resetNorthUpRequestId <= 0) return@LaunchedEffect
        coordinator.resetNorthUp()
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    LaunchedEffect(togglePerspectiveRequestId) {
        if (togglePerspectiveRequestId <= 0) return@LaunchedEffect
        coordinator.togglePerspective()
        onDiagnosticsChanged(coordinator.diagnostics())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .heightIn(min = 320.dp),
    ) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { },
        )
        StreetLabelOverlay(
            labels = streetLabels,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun StreetLabelOverlay(
    labels: List<MapStreetLabelUi>,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        labels.forEach { label ->
            val backgroundColor = when (label.emphasis) {
                MapStreetLabelEmphasis.Highway -> TerraWarnDim.copy(alpha = 0.8f)
                MapStreetLabelEmphasis.Arterial -> TerraAccentDim.copy(alpha = 0.8f)
                MapStreetLabelEmphasis.Street -> TerraBase.copy(alpha = 0.82f)
                MapStreetLabelEmphasis.Poi -> TerraWarnDim.copy(alpha = 0.62f)
            }
            val contentColor = when (label.emphasis) {
                MapStreetLabelEmphasis.Highway -> TerraTextPrimary
                MapStreetLabelEmphasis.Arterial -> TerraTextPrimary
                MapStreetLabelEmphasis.Street -> TerraTextPrimary
                MapStreetLabelEmphasis.Poi -> TerraTextPrimary
            }
            Surface(
                color = backgroundColor,
                contentColor = contentColor,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.offset {
                    IntOffset(
                        x = label.xPx.roundToInt(),
                        y = label.yPx.roundToInt(),
                    )
                },
            ) {
                Text(
                    text = label.text,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
private fun FloatingMapAction(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

internal sealed interface MapLocationAccessState {
    data object Ready : MapLocationAccessState

    data class Degraded(
        val title: String,
        val body: String,
        val actionLabel: String,
        val action: MapLocationAction,
    ) : MapLocationAccessState
}

internal data class MapPipelineStatusUi(
    val installLabel: String,
    val validationLabel: String,
    val activationLabel: String,
    val renderLabel: String,
)

internal fun shouldShowBlockingMapOverlay(
    state: MapRenderState,
    hasSupportingOverlays: Boolean = false,
): Boolean = when (state) {
    MapRenderState.Uninitialized,
    MapRenderState.ValidatingPack,
    MapRenderState.LoadingPack,
    MapRenderState.InitializingRenderer,
    MapRenderState.LoadingStyle,
    is MapRenderState.Ready,
    -> false

    is MapRenderState.NoPack,
    -> !hasSupportingOverlays

    is MapRenderState.InvalidPack,
    is MapRenderState.StyleLoadFailed,
    is MapRenderState.TileSourceFailed,
    is MapRenderState.CameraOutOfBounds,
    -> true
}

internal enum class MapLocationAction {
    PermissionPrompt,
    AppSettings,
    GpsSettings,
}

internal enum class MapLocateControlAction {
    PermissionPrompt,
    AppSettings,
    GpsSettings,
    FollowGps,
}

internal data class MapLocateControlUi(
    val label: String,
    val action: MapLocateControlAction,
)

internal fun deriveMapLocationAccessState(telemetry: GpsTelemetry): MapLocationAccessState = when {
    !telemetry.permissionGranted -> MapLocationAccessState.Degraded(
        title = "Location access off",
        body = "Grant location access to center on the device and save live waypoints.",
        actionLabel = "Enable location",
        action = MapLocationAction.PermissionPrompt,
    )

    !telemetry.precisePermissionGranted -> MapLocationAccessState.Degraded(
        title = "Approximate location active",
        body = "The map can still render and save context, but precise GNSS tracking needs precise location in app settings.",
        actionLabel = "Open app settings",
        action = MapLocationAction.AppSettings,
    )

    !telemetry.providerEnabled -> MapLocationAccessState.Degraded(
        title = "GPS provider off",
        body = "Turn on location services to restore live positioning and waypoint range.",
        actionLabel = "Open GPS settings",
        action = MapLocationAction.GpsSettings,
    )

    else -> MapLocationAccessState.Ready
}

internal fun deriveMapLocateControl(
    telemetry: GpsTelemetry,
    followGps: Boolean,
): MapLocateControlUi {
    val accessState = deriveMapLocationAccessState(telemetry)
    return when (accessState) {
        MapLocationAccessState.Ready -> MapLocateControlUi(
            label = if (followGps) "Following" else "Locate",
            action = MapLocateControlAction.FollowGps,
        )

        is MapLocationAccessState.Degraded -> when (accessState.action) {
            MapLocationAction.PermissionPrompt -> MapLocateControlUi(
                label = "Enable",
                action = MapLocateControlAction.PermissionPrompt,
            )

            MapLocationAction.AppSettings -> MapLocateControlUi(
                label = "Precise",
                action = MapLocateControlAction.AppSettings,
            )

            MapLocationAction.GpsSettings -> MapLocateControlUi(
                label = "GPS on",
                action = MapLocateControlAction.GpsSettings,
            )
        }
    }
}

internal fun buildMapPipelineStatus(uiState: MapsUiState): MapPipelineStatusUi {
    val primaryReadyCount = uiState.renderableMapPackIds.size
    val supportingOverlayCount = uiState.supportingOverlayPacks.size
    val installLabel = when {
        uiState.mapPacks.isEmpty() -> "None"
        uiState.activePack != null -> "Installed"
        primaryReadyCount > 0 -> "$primaryReadyCount ready"
        supportingOverlayCount == 1 -> "1 overlay"
        supportingOverlayCount > 1 -> "$supportingOverlayCount overlays"
        else -> "${uiState.mapPacks.size} installed"
    }
    val validationLabel = when {
        uiState.selectedPackIssue != null -> "Issue"
        uiState.activePack?.isRenderable == true -> "Passed"
        primaryReadyCount > 0 -> "Ready"
        supportingOverlayCount > 0 -> "Overlay"
        uiState.mapPacks.isNotEmpty() -> "Pending"
        else -> "None"
    }
    val activationLabel = when {
        uiState.activeMapPackId.isNotBlank() -> "Active"
        supportingOverlayCount > 0 -> "Grid + overlay"
        uiState.selectedPackIssue != null -> "Invalid"
        else -> "Grid"
    }
    return MapPipelineStatusUi(
        installLabel = installLabel,
        validationLabel = validationLabel,
        activationLabel = activationLabel,
        renderLabel = renderStateLabel(uiState.renderState, supportingOverlayCount),
    )
}

internal fun shouldRecenterOnGpsFix(
    previousFix: LocationSnapshot?,
    candidateFix: LocationSnapshot,
): Boolean {
    if (previousFix == null) return true
    if (candidateFix.capturedAtEpochMillis <= previousFix.capturedAtEpochMillis) return false
    val distanceMeters = haversineDistanceMeters(
        latitudeA = previousFix.latitude,
        longitudeA = previousFix.longitude,
        latitudeB = candidateFix.latitude,
        longitudeB = candidateFix.longitude,
    )
    val elapsedMillis = candidateFix.capturedAtEpochMillis - previousFix.capturedAtEpochMillis
    val movementThreshold = maxOf(
        MIN_FOLLOW_RECENTER_DISTANCE_METERS,
        candidateFix.accuracyMeters?.toDouble() ?: 0.0,
    )
    return distanceMeters >= movementThreshold || elapsedMillis >= MAX_FOLLOW_REUSE_INTERVAL_MS
}

internal fun shouldRecenterFollowingViewport(
    previousFix: LocationSnapshot?,
    candidateFix: LocationSnapshot?,
    currentViewport: SavedMapViewport?,
    activePack: MapPackRuntime?,
): Boolean {
    candidateFix ?: return false
    val preserveOverlayOverview = shouldPreserveOverlayOverviewWhileFollowing(
        previousFix = previousFix,
        liveFix = candidateFix,
        currentViewport = currentViewport,
        activePack = activePack,
        isOverlayOnlyMode = activePack?.tileSourceType == MapTileSourceType.GEOJSON_OVERLAY,
    )
    if (preserveOverlayOverview) {
        return false
    }
    return shouldSeedManualViewportFromLiveFix(
        liveFix = candidateFix,
        currentViewport = currentViewport,
        activePack = activePack,
    ) || shouldRecenterOnGpsFix(
        previousFix = previousFix,
        candidateFix = candidateFix,
    )
}

internal fun resolveFollowViewportZoom(
    currentViewport: SavedMapViewport?,
    activePack: MapPackRuntime?,
    hasSupportingOverlays: Boolean,
    seedingFromLiveFix: Boolean,
): Double {
    val packCenterZoom = activePack?.center?.zoom
    return when {
        seedingFromLiveFix && packCenterZoom != null -> packCenterZoom
        seedingFromLiveFix && hasSupportingOverlays -> FOLLOW_OVERLAY_OPERATIONAL_ZOOM
        else -> currentViewport?.zoom ?: packCenterZoom ?: 15.0
    }
}

internal fun resolveFollowViewportBearing(
    telemetry: GpsTelemetry,
    headingUpEnabled: Boolean,
    hasNavigationTarget: Boolean,
): Double? {
    if (!headingUpEnabled) return null
    if (!hasNavigationTarget) return null
    val speed = telemetry.speedMetersPerSecond ?: return null
    if (speed < MIN_NAVIGATION_FOLLOW_BEARING_SPEED_MPS) return null
    val rawBearing = telemetry.bearingDegrees?.toDouble() ?: return null
    if (!rawBearing.isFinite()) return null
    val normalized = rawBearing % 360.0
    return if (normalized < 0.0) normalized + 360.0 else normalized
}

internal fun smoothFollowViewportBearing(
    previousBearing: Double?,
    targetBearing: Double?,
): Double? {
    targetBearing ?: return null
    val normalizedTarget = normalizeBearingDegrees(targetBearing)
    val normalizedPrevious = previousBearing?.let(::normalizeBearingDegrees) ?: return normalizedTarget
    val rawDelta = normalizeBearingDegrees(normalizedTarget - normalizedPrevious + 180.0) - 180.0
    if (abs(rawDelta) <= FOLLOW_NAVIGATION_BEARING_SETTLE_THRESHOLD_DEGREES) {
        return normalizedTarget
    }
    val blendedDelta = (rawDelta * FOLLOW_NAVIGATION_BEARING_BLEND_FACTOR)
        .coerceIn(
            -FOLLOW_NAVIGATION_BEARING_MAX_STEP_DEGREES,
            FOLLOW_NAVIGATION_BEARING_MAX_STEP_DEGREES,
        )
    return normalizeBearingDegrees(normalizedPrevious + blendedDelta)
}

internal fun resolveFollowViewportPitch(
    hasNavigationTarget: Boolean,
    bearingDegrees: Double?,
): Double? {
    if (!hasNavigationTarget) return null
    if (bearingDegrees == null) return null
    return FOLLOW_NAVIGATION_PITCH_DEGREES
}

private fun normalizeBearingDegrees(value: Double): Double {
    val normalized = value % 360.0
    return if (normalized < 0.0) normalized + 360.0 else normalized
}

internal fun shouldSeedManualViewportFromLiveFix(
    liveFix: LocationSnapshot?,
    currentViewport: SavedMapViewport?,
    activePack: MapPackRuntime?,
): Boolean {
    liveFix ?: return false
    val bounds = activePack?.bounds
    if (bounds != null && !bounds.contains(liveFix.latitude, liveFix.longitude)) {
        return false
    }
    currentViewport ?: return true
    if (!currentViewport.packId.isNullOrBlank() && currentViewport.packId != activePack?.packId) {
        return true
    }
    if (bounds != null && !bounds.contains(currentViewport.centerLat, currentViewport.centerLon)) {
        return true
    }
    if (
        activePack?.tileSourceType == MapTileSourceType.GEOJSON_OVERLAY &&
        currentViewport.packId == activePack.packId
    ) {
        return false
    }
    return haversineDistanceMeters(
        latitudeA = currentViewport.centerLat,
        longitudeA = currentViewport.centerLon,
        latitudeB = liveFix.latitude,
        longitudeB = liveFix.longitude,
    ) >= MANUAL_VIEWPORT_LIVE_FIX_SEED_DISTANCE_METERS
}

internal fun shouldPreserveOverlayOverviewWhileFollowing(
    @Suppress("UNUSED_PARAMETER")
    previousFix: LocationSnapshot?,
    liveFix: LocationSnapshot?,
    currentViewport: SavedMapViewport?,
    activePack: MapPackRuntime?,
    isOverlayOnlyMode: Boolean,
): Boolean {
    if (!isOverlayOnlyMode) return false
    val overlayPack = activePack ?: return false
    if (overlayPack.tileSourceType != MapTileSourceType.GEOJSON_OVERLAY) return false
    val bounds = overlayPack.bounds ?: return false
    val fix = liveFix ?: return false
    if (!bounds.contains(fix.latitude, fix.longitude)) return false
    return currentViewport == null || currentViewport.packId == overlayPack.packId
}

internal fun resolveFollowViewportRestoreTarget(
    currentViewport: SavedMapViewport?,
    activePack: MapPackRuntime?,
    supportingOverlayPacks: List<MapPackRuntime>,
): SavedMapViewport? {
    if (activePack != null || supportingOverlayPacks.isEmpty()) {
        return currentViewport
    }
    val overlayPack = preferredSupportingOverlayPack(supportingOverlayPacks) ?: return currentViewport
    return if (currentViewport == null || currentViewport.packId == overlayPack.packId) {
        null
    } else {
        currentViewport
    }
}

@Composable
private fun CompactMapStatusChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.64f),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

internal fun buildCompactFixStatusLabel(
    telemetry: GpsTelemetry,
    followGps: Boolean,
): String {
    val coordinateLabel = formatCoordinates(telemetry)
    val secondaryLabel = telemetry.accuracyMeters?.let { "${it.format(1)} m" }
        ?: telemetry.statusLabel.ifBlank { "Awaiting fix" }
    val modeLabel = if (followGps) "Following" else "Manual"
    return "$coordinateLabel | $secondaryLabel | $modeLabel"
}

@Composable
internal fun MapStateOverlay(
    uiState: MapsUiState,
    selectableMapPacks: List<PackSummary>,
    onSelectPack: (String) -> Unit,
    onRetryValidation: () -> Unit,
    onClearInvalidSelection: () -> Unit,
    onOpenPacks: () -> Unit,
    onOpenInsightStore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "OFFLINE MAP STATUS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = renderStateTitle(uiState.renderState),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = renderStateBody(uiState.renderState),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                uiState.renderState is MapRenderState.InvalidPack || uiState.renderState is MapRenderState.NoPack -> {
                    PrimaryButton(
                        text = "Retry Validation",
                        onClick = onRetryValidation,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GhostButton(
                        text = "Use Tactical Grid",
                        onClick = onClearInvalidSelection,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GhostButton(
                        text = "Open Packages",
                        onClick = onOpenPacks,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GhostButton(
                        text = "Browse Catalog",
                        onClick = onOpenInsightStore,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (selectableMapPacks.isNotEmpty()) {
                        Text(
                            text = "Render-ready installed maps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        selectableMapPacks.take(3).forEach { pack ->
                            GhostButton(
                                text = pack.title,
                                onClick = { onSelectPack(pack.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

private fun renderStateTitle(state: MapRenderState): String = when (state) {
    MapRenderState.Uninitialized -> "Map renderer waiting"
    MapRenderState.InitializingRenderer -> "Initializing renderer"
    MapRenderState.ValidatingPack -> "Validating map pack"
    MapRenderState.LoadingPack -> "Validating map pack"
    MapRenderState.LoadingStyle -> "Loading local style"
    is MapRenderState.NoPack -> "No offline map active"
    is MapRenderState.InvalidPack -> "Map pack invalid"
    is MapRenderState.StyleLoadFailed -> "Style load failed"
    is MapRenderState.TileSourceFailed -> "Tile source failed"
    is MapRenderState.CameraOutOfBounds -> "Coordinates outside pack bounds"
    is MapRenderState.Ready -> "Map ready"
}

private fun renderStateBody(state: MapRenderState): String = when (state) {
    MapRenderState.Uninitialized ->
        "The map view has not attached to MapLibre yet."
    MapRenderState.InitializingRenderer ->
        "Preparing the offline renderer and restoring the previous viewport."
    MapRenderState.ValidatingPack ->
        "Inspecting the active map pack and validating its local files."
    MapRenderState.LoadingPack ->
        "Inspecting the active map pack and validating its local files."
    MapRenderState.LoadingStyle ->
        "Resolving the local style bundle and mounting offline sources."
    is MapRenderState.NoPack ->
        state.reason
    is MapRenderState.InvalidPack ->
        state.errors.joinToString(separator = "\n")
    is MapRenderState.StyleLoadFailed ->
        state.message
    is MapRenderState.TileSourceFailed ->
        state.message
    is MapRenderState.CameraOutOfBounds ->
        state.message
    is MapRenderState.Ready ->
        state.pack.validationWarnings.firstOrNull()
            ?: "Offline map pack is mounted and ready."
}

private fun renderStateLabel(
    state: MapRenderState,
    supportingOverlayCount: Int = 0,
): String = when {
    state is MapRenderState.NoPack && supportingOverlayCount == 1 -> "Grid + overlay"
    state is MapRenderState.NoPack && supportingOverlayCount > 1 -> "Grid + overlays"
    else -> when (state) {
    MapRenderState.Uninitialized -> "Idle"
    MapRenderState.InitializingRenderer -> "Initializing"
    MapRenderState.ValidatingPack -> "Validating"
    MapRenderState.LoadingPack -> "Validating"
    MapRenderState.LoadingStyle -> "Loading style"
    is MapRenderState.NoPack -> "Grid only"
    is MapRenderState.InvalidPack -> "Invalid pack"
    is MapRenderState.StyleLoadFailed -> "Style error"
    is MapRenderState.TileSourceFailed -> "Tile error"
    is MapRenderState.CameraOutOfBounds -> "Out of bounds"
    is MapRenderState.Ready -> "Ready"
    }
}

private const val MIN_FOLLOW_RECENTER_DISTANCE_METERS = 10.0
private const val MAX_FOLLOW_REUSE_INTERVAL_MS = 30_000L
private const val MANUAL_VIEWPORT_LIVE_FIX_SEED_DISTANCE_METERS = 250_000.0
private const val FOLLOW_OVERLAY_OPERATIONAL_ZOOM = 4.5
private const val MIN_NAVIGATION_FOLLOW_BEARING_SPEED_MPS = 0.8f
private const val FOLLOW_NAVIGATION_PITCH_DEGREES = 45.0
private const val FOLLOW_NAVIGATION_BEARING_BLEND_FACTOR = 0.35
private const val FOLLOW_NAVIGATION_BEARING_MAX_STEP_DEGREES = 18.0
private const val FOLLOW_NAVIGATION_BEARING_SETTLE_THRESHOLD_DEGREES = 2.0

internal fun ensureOfflineLayers(style: Style) {
    if (style.getSource(GRID_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(GRID_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(ACTIVE_PACK_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(buildActiveOverlaySource())
    }
    if (style.getSource(BACKTRACK_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(BACKTRACK_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(MESH_PATH_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(MESH_PATH_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(MESH_CONTACT_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(MESH_CONTACT_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(NAVIGATION_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(NAVIGATION_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(NAVIGATION_ALTERNATIVES_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(NAVIGATION_ALTERNATIVES_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(NAVIGATION_MANEUVER_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(NAVIGATION_MANEUVER_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(TARGET_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(TARGET_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(SELECTED_PLACE_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(SELECTED_PLACE_SOURCE_ID, emptyFeatureCollection()))
    }
    if (style.getSource(WAYPOINT_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(
            GeoJsonSource(
                WAYPOINT_SOURCE_ID,
                emptyFeatureCollection(),
                GeoJsonOptions()
                    .withCluster(true)
                    .withClusterMaxZoom(WAYPOINT_CLUSTER_MAX_ZOOM)
                    .withClusterRadius(WAYPOINT_CLUSTER_RADIUS)
                    .withClusterMinPoints(2),
            ),
        )
    }
    if (style.getSource(FIX_SOURCE_ID) as? GeoJsonSource == null) {
        style.addSource(GeoJsonSource(FIX_SOURCE_ID, emptyFeatureCollection()))
    }

    if (style.getLayer(GRID_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(GRID_LAYER_ID, GRID_SOURCE_ID).withProperties(
                lineColor("#33576A"),
                lineWidth(1.35f),
                lineOpacity(0.74f),
            ),
        )
    }
    ensureActiveOverlayLayers(style)
    if (style.getLayer(BACKTRACK_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(BACKTRACK_LAYER_ID, BACKTRACK_SOURCE_ID).withProperties(
                lineColor("#61C79C"),
                lineWidth(3.0f),
                lineOpacity(0.78f),
            ),
        )
    }
    if (style.getLayer(MESH_PATH_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(MESH_PATH_LAYER_ID, MESH_PATH_SOURCE_ID).withProperties(
                lineColor(Expression.get("color")),
                lineWidth(3.0f),
                lineOpacity(0.82f),
                lineDasharray(arrayOf(1.4f, 1.2f)),
            ),
        )
    }
    if (style.getLayer(NAVIGATION_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(NAVIGATION_CASING_LAYER_ID, NAVIGATION_SOURCE_ID).withProperties(
                lineColor("#132129"),
                lineWidth(7.0f),
                lineOpacity(0.82f),
            ),
        )
    }
    if (style.getLayer(NAVIGATION_ALTERNATIVES_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(NAVIGATION_ALTERNATIVES_LAYER_ID, NAVIGATION_ALTERNATIVES_SOURCE_ID).withProperties(
                lineColor("#6D8B8F"),
                lineWidth(2.8f),
                lineOpacity(0.62f),
            ),
        )
    }
    if (style.getLayer(NAVIGATION_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(NAVIGATION_LAYER_ID, NAVIGATION_SOURCE_ID).withProperties(
                lineColor("#E4A45A"),
                lineWidth(4.0f),
                lineOpacity(0.92f),
            ),
        )
    }
    if (style.getLayer(NAVIGATION_MANEUVER_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(NAVIGATION_MANEUVER_LAYER_ID, NAVIGATION_MANEUVER_SOURCE_ID).withProperties(
                lineColor("#FFE9C9"),
                lineWidth(3.2f),
                lineOpacity(0.96f),
            ),
        )
    }
    if (style.getLayer(TARGET_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(TARGET_LAYER_ID, TARGET_SOURCE_ID).withProperties(
                circleColor("#E4A45A"),
                circleRadius(8.2f),
                circleOpacity(0.95f),
                circleStrokeColor("#22150A"),
                circleStrokeWidth(2.4f),
            ),
        )
    }
    if (style.getLayer(SELECTED_PLACE_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(SELECTED_PLACE_LAYER_ID, SELECTED_PLACE_SOURCE_ID).withProperties(
                circleColor("#7CD6D1"),
                circleRadius(7.2f),
                circleOpacity(0.92f),
                circleStrokeColor("#0A1820"),
                circleStrokeWidth(2.1f),
            ),
        )
    }
    if (style.getLayer(WAYPOINT_CLUSTER_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(WAYPOINT_CLUSTER_LAYER_ID, WAYPOINT_SOURCE_ID)
                .withFilter(Expression.has("point_count"))
                .withProperties(
                    circleColor("#D97F3D"),
                    circleRadius(18f),
                    circleOpacity(0.92f),
                    circleStrokeColor("#0C1822"),
                    circleStrokeWidth(2.4f),
                ),
        )
    }
    if (style.getLayer(WAYPOINT_CLUSTER_COUNT_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(WAYPOINT_CLUSTER_COUNT_LAYER_ID, WAYPOINT_SOURCE_ID)
                .withFilter(Expression.has("point_count"))
                .withProperties(
                    textField(Expression.get("point_count_abbreviated")),
                    textColor("#F5FBFF"),
                    textSize(12f),
                ),
        )
    }
    if (style.getLayer(WAYPOINT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(WAYPOINT_LAYER_ID, WAYPOINT_SOURCE_ID)
                .withFilter(Expression.not(Expression.has("point_count")))
                .withProperties(
                    circleColor("#E4A45A"),
                    circleRadius(5.5f),
                    circleOpacity(0.9f),
                    circleStrokeColor("#0C1822"),
                    circleStrokeWidth(1.8f),
                ),
        )
    }
    if (style.getLayer(FIX_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(FIX_LAYER_ID, FIX_SOURCE_ID).withProperties(
                circleColor("#7EE0BE"),
                circleRadius(7.5f),
                circleOpacity(0.95f),
                circleStrokeColor("#081018"),
                circleStrokeWidth(2.2f),
            ),
        )
    }
    if (style.getLayer(MESH_CONTACT_OFFLINE_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(MESH_CONTACT_OFFLINE_LAYER_ID, MESH_CONTACT_SOURCE_ID)
                .withFilter(Expression.eq(Expression.get("nearby"), false))
                .withProperties(
                    circleColor(Expression.get("color")),
                    circleRadius(6.0f),
                    circleOpacity(0.42f),
                    circleStrokeColor("#071019"),
                    circleStrokeWidth(1.6f),
                ),
        )
    }
    if (style.getLayer(MESH_CONTACT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(MESH_CONTACT_LAYER_ID, MESH_CONTACT_SOURCE_ID)
                .withFilter(Expression.eq(Expression.get("nearby"), true))
                .withProperties(
                    circleColor(Expression.get("color")),
                    circleRadius(7.0f),
                    circleOpacity(0.92f),
                    circleStrokeColor("#071019"),
                    circleStrokeWidth(2.2f),
                ),
        )
    }
    if (style.getLayer(MESH_CONTACT_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(MESH_CONTACT_LABEL_LAYER_ID, MESH_CONTACT_SOURCE_ID).withProperties(
                textField(Expression.get("label")),
                textColor("#F5FBFF"),
                textHaloColor("#071019"),
                textHaloWidth(1.4f),
                textSize(11f),
            ),
        )
    }
}

internal fun updateOfflineSources(
    style: Style,
    telemetry: GpsTelemetry,
    savedLocations: List<SavedLocationSummary>,
    backtrackTrail: List<LocationSnapshot>,
    meshOverlay: MeshMapOverlayState,
    activeNavigationTarget: MapPlaceSelection?,
    selectedPlace: MapPlaceSelection?,
    activeOverlay: FeatureCollection?,
    activeOverlayPath: String? = null,
    activeOverlayGeoJson: String? = null,
    refreshActiveOverlay: Boolean = true,
    showGrid: Boolean,
    currentZoom: Double?,
    manualCenter: LatLng? = null,
    navigationRoute: FeatureCollection = emptyFeatureCollection(),
    alternativeNavigationRoutes: FeatureCollection = emptyFeatureCollection(),
    maneuverArrow: FeatureCollection = emptyFeatureCollection(),
) {
    val center = manualCenter ?: resolveMapCenter(telemetry, savedLocations, activeNavigationTarget)
    (style.getSource(GRID_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        if (showGrid) {
            FeatureCollection.fromFeatures(
                buildGridFeatures(
                    centerLatitude = center.latitude,
                    centerLongitude = center.longitude,
                    zoom = currentZoom,
                ),
            )
        } else {
            emptyFeatureCollection()
        },
    )
    val activeOverlaySource = style.getSource(ACTIVE_PACK_SOURCE_ID) as? GeoJsonSource
    if (refreshActiveOverlay) {
        resetActiveOverlaySource(
            style = style,
            activeOverlay = activeOverlay,
            activeOverlayPath = activeOverlayPath,
            activeOverlayGeoJson = activeOverlayGeoJson,
        )
    } else if (activeOverlaySource == null) {
        style.addSource(buildActiveOverlaySource())
        ensureActiveOverlayLayers(style)
    }
    (style.getSource(BACKTRACK_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        buildBacktrackFeatureCollection(backtrackTrail),
    )
    (style.getSource(MESH_PATH_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        buildMeshPathFeatureCollection(meshOverlay.paths),
    )
    (style.getSource(MESH_CONTACT_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        buildMeshContactFeatureCollection(meshOverlay.contacts),
    )
    (style.getSource(NAVIGATION_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        navigationRoute,
    )
    (style.getSource(NAVIGATION_ALTERNATIVES_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        alternativeNavigationRoutes,
    )
    (style.getSource(NAVIGATION_MANEUVER_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        maneuverArrow,
    )
    (style.getSource(TARGET_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        buildTargetFeatureCollection(activeNavigationTarget),
    )
    (style.getSource(SELECTED_PLACE_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        buildTargetFeatureCollection(selectedPlace),
    )
    (style.getSource(WAYPOINT_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        FeatureCollection.fromFeatures(
            savedLocations.map { savedLocation ->
                Feature.fromGeometry(Point.fromLngLat(savedLocation.longitude, savedLocation.latitude))
            },
        ),
    )
    (style.getSource(FIX_SOURCE_ID) as? GeoJsonSource)?.setGeoJson(
        FeatureCollection.fromFeatures(
            telemetry.latitude?.let { latitude ->
                telemetry.longitude?.let { longitude ->
                    listOf(Feature.fromGeometry(Point.fromLngLat(longitude, latitude)))
                }
            } ?: emptyList(),
        ),
    )
}

private fun resetActiveOverlaySource(
    style: Style,
    activeOverlay: FeatureCollection?,
    activeOverlayPath: String?,
    activeOverlayGeoJson: String?,
) {
    ACTIVE_PACK_RENDER_LAYER_IDS.forEach { layerId ->
        runCatching { style.removeLayer(layerId) }
    }
    runCatching { style.removeSource(ACTIVE_PACK_SOURCE_ID) }
    val overlayDocument = activeOverlayPath?.takeIf(String::isNotBlank)?.let { path ->
        runCatching { File(path).readText() }.getOrNull()
    }
    val source = when {
        !overlayDocument.isNullOrBlank() -> buildActiveOverlaySource(geoJson = overlayDocument)
        !activeOverlayGeoJson.isNullOrBlank() -> buildActiveOverlaySource(geoJson = activeOverlayGeoJson)
        activeOverlay != null -> buildActiveOverlaySource(featureCollection = activeOverlay)
        else -> buildActiveOverlaySource()
    }
    style.addSource(source)
    ensureActiveOverlayLayers(style)
}

private fun buildActiveOverlaySource(
    featureCollection: FeatureCollection = emptyFeatureCollection(),
    geoJson: String? = null,
): GeoJsonSource {
    val options = GeoJsonOptions()
        .withSynchronousUpdate(true)
        .withBuffer(128)
        .withTolerance(0.1f)
    return if (!geoJson.isNullOrBlank()) {
        GeoJsonSource(ACTIVE_PACK_SOURCE_ID, geoJson, options)
    } else {
        GeoJsonSource(ACTIVE_PACK_SOURCE_ID, featureCollection, options)
    }
}

private fun ensureActiveOverlayLayers(style: Style) {
    if (style.getLayer(ACTIVE_PACK_FILL_LAYER_ID) == null) {
        style.addLayer(
            FillLayer(ACTIVE_PACK_FILL_LAYER_ID, ACTIVE_PACK_SOURCE_ID).withProperties(
                fillColor("#4F846B"),
                fillOpacity(0.30f),
            ),
        )
    }
    if (style.getLayer(ACTIVE_PACK_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(ACTIVE_PACK_LINE_LAYER_ID, ACTIVE_PACK_SOURCE_ID).withProperties(
                lineColor("#D7FFE8"),
                lineWidth(3.6f),
                lineOpacity(0.98f),
            ),
        )
    }
    if (style.getLayer(ACTIVE_PACK_POINT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(ACTIVE_PACK_POINT_LAYER_ID, ACTIVE_PACK_SOURCE_ID).withProperties(
                circleColor("#D7FFE8"),
                circleRadius(4.5f),
                circleOpacity(0.9f),
                circleStrokeColor("#071019"),
                circleStrokeWidth(1.4f),
            ),
        )
    }
    if (style.getLayer(ACTIVE_PACK_LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(ACTIVE_PACK_LABEL_LAYER_ID, ACTIVE_PACK_SOURCE_ID).withProperties(
                textField(
                    Expression.coalesce(
                        Expression.get("name"),
                        Expression.get("title"),
                        Expression.get("label"),
                        Expression.literal("Boundary"),
                    ),
                ),
                textColor("#F2FFF8"),
                textSize(13f),
                textHaloColor("#071019"),
                textHaloWidth(1.4f),
            ),
        )
    }
}

private fun buildGridFeatures(
    centerLatitude: Double,
    centerLongitude: Double,
    zoom: Double?,
): List<Feature> {
    val step = when {
        zoom == null || zoom < 4.5 -> 5.0
        zoom < 6.5 -> 1.0
        zoom < 8.5 -> 0.25
        zoom < 10.5 -> 0.1
        zoom < 12.5 -> 0.05
        zoom < 14.0 -> 0.02
        else -> 0.01
    }
    val halfSpan = when {
        zoom == null || zoom < 4.5 -> 20.0
        zoom < 6.5 -> 6.0
        zoom < 8.5 -> 1.5
        zoom < 10.5 -> 0.6
        zoom < 12.5 -> 0.3
        zoom < 14.0 -> 0.16
        else -> 0.08
    }
    val minLatitude = (centerLatitude - halfSpan).coerceIn(-85.0, 85.0)
    val maxLatitude = (centerLatitude + halfSpan).coerceIn(-85.0, 85.0)
    val minLongitude = centerLongitude - halfSpan
    val maxLongitude = centerLongitude + halfSpan
    val features = mutableListOf<Feature>()

    var latitude = floor(minLatitude / step) * step
    while (latitude <= maxLatitude + 0.0001) {
        gridLongitudeSegments(minLongitude, maxLongitude).forEach { segment ->
            features += Feature.fromGeometry(
                LineString.fromLngLats(
                    listOf(
                        Point.fromLngLat(segment.first, latitude),
                        Point.fromLngLat(segment.second, latitude),
                    ),
                ),
            )
        }
        latitude += step
    }

    var longitude = floor(minLongitude / step) * step
    while (longitude <= maxLongitude + 0.0001) {
        val normalizedLongitude = normalizeMapLongitude(longitude)
        features += Feature.fromGeometry(
            LineString.fromLngLats(
                listOf(
                    Point.fromLngLat(normalizedLongitude, minLatitude),
                    Point.fromLngLat(normalizedLongitude, maxLatitude),
                ),
            ),
        )
        longitude += step
    }

    return features
}

private fun resolveMapCenter(
    telemetry: GpsTelemetry,
    savedLocations: List<SavedLocationSummary>,
    activeNavigationTarget: MapPlaceSelection? = null,
) : LatLng {
    val latitude = telemetry.latitude
    val longitude = telemetry.longitude
    return when {
        latitude != null && longitude != null -> LatLng(latitude, longitude)
        activeNavigationTarget != null -> LatLng(activeNavigationTarget.latitude, activeNavigationTarget.longitude)
        savedLocations.isNotEmpty() -> LatLng(savedLocations.first().latitude, savedLocations.first().longitude)
        else -> DEFAULT_CENTER
    }
}

private fun buildBacktrackFeatureCollection(
    backtrackTrail: List<LocationSnapshot>,
): FeatureCollection {
    if (backtrackTrail.size < 2) return emptyFeatureCollection()
    return FeatureCollection.fromFeatures(
        listOf(
            Feature.fromGeometry(
                LineString.fromLngLats(
                    backtrackTrail.map { snapshot ->
                        Point.fromLngLat(snapshot.longitude, snapshot.latitude)
                    },
                ),
            ),
        ),
    )
}

private fun buildMeshPathFeatureCollection(paths: List<MeshMapPath>): FeatureCollection = FeatureCollection.fromFeatures(
    paths.filter { it.points.size >= 2 }.map { path ->
        Feature.fromGeometry(
            LineString.fromLngLats(
                path.points.map { point -> Point.fromLngLat(point.longitude, point.latitude) },
            ),
        ).apply {
            addStringProperty("color", path.color)
            addStringProperty("label", path.username)
            addBooleanProperty("local", path.isLocalUser)
        }
    },
)

private fun buildMeshContactFeatureCollection(contacts: List<MeshMapContact>): FeatureCollection = FeatureCollection.fromFeatures(
    contacts.map { contact ->
        Feature.fromGeometry(Point.fromLngLat(contact.longitude, contact.latitude)).apply {
            addStringProperty("color", contact.color)
            addStringProperty("label", contact.username)
            addStringProperty("signal", contact.signalQuality)
            addBooleanProperty("nearby", contact.isNearby)
            addNumberProperty("lastSeenAtMs", contact.lastSeenAtMs)
        }
    },
)

private fun buildNavigationFeatureCollection(
    telemetry: GpsTelemetry,
    activeNavigationTarget: MapPlaceSelection?,
): FeatureCollection {
    val latitude = telemetry.latitude ?: return emptyFeatureCollection()
    val longitude = telemetry.longitude ?: return emptyFeatureCollection()
    val target = activeNavigationTarget ?: return emptyFeatureCollection()
    return FeatureCollection.fromFeatures(
        listOf(
            Feature.fromGeometry(
                LineString.fromLngLats(
                    listOf(
                        Point.fromLngLat(longitude, latitude),
                        Point.fromLngLat(target.longitude, target.latitude),
                    ),
                ),
            ),
        ),
    )
}

private fun buildTargetFeatureCollection(
    activeNavigationTarget: MapPlaceSelection?,
): FeatureCollection {
    val target = activeNavigationTarget ?: return emptyFeatureCollection()
    return FeatureCollection.fromFeatures(
        listOf(
            Feature.fromGeometry(Point.fromLngLat(target.longitude, target.latitude)),
        ),
    )
}

private fun emptyFeatureCollection(): FeatureCollection = FeatureCollection.fromFeatures(emptyList<Feature>())

internal data class TacticalSectorSummary(
    val centerCoordinates: String,
    val focusModeLabel: String,
    val accuracyLabel: String,
    val altitudeLabel: String,
    val referenceTitle: String,
    val referenceBody: String,
)

internal fun parseCoordinateSearchInput(input: String): LatLng? {
    val match = Regex(
        pattern = """^\s*([+-]?\d+(?:\.\d+)?)\s*[, ]\s*([+-]?\d+(?:\.\d+)?)\s*$""",
    ).matchEntire(input) ?: return null
    val latitude = match.groupValues[1].toDoubleOrNull() ?: return null
    val longitude = match.groupValues[2].toDoubleOrNull() ?: return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return LatLng(latitude, longitude)
}

internal fun buildTacticalSectorSummary(
    telemetry: GpsTelemetry,
    savedLocations: List<SavedLocationSummary>,
    activeNavigationTarget: MapPlaceSelection?,
    manualCenter: LatLng?,
): TacticalSectorSummary {
    val effectiveCenter = manualCenter ?: resolveMapCenter(
        telemetry = telemetry,
        savedLocations = savedLocations,
        activeNavigationTarget = activeNavigationTarget,
    )
    val anchorLatitude = telemetry.latitude ?: manualCenter?.latitude
    val anchorLongitude = telemetry.longitude ?: manualCenter?.longitude
    val nearestSavedLocation = if (anchorLatitude != null && anchorLongitude != null) {
        savedLocations.minByOrNull { saved ->
            calculateNavigationVector(
                latitudeA = anchorLatitude,
                longitudeA = anchorLongitude,
                latitudeB = saved.latitude,
                longitudeB = saved.longitude,
            ).distanceMeters
        }
    } else {
        savedLocations.firstOrNull()
    }
    val referenceTitle = when {
        activeNavigationTarget != null -> "Target: ${activeNavigationTarget.title}"
        nearestSavedLocation != null -> "Nearest landmark: ${nearestSavedLocation.title}"
        else -> "Sector reference"
    }
    val referenceBody = when {
        activeNavigationTarget != null && anchorLatitude != null && anchorLongitude != null -> {
            val vector = calculateNavigationVector(
                latitudeA = anchorLatitude,
                longitudeA = anchorLongitude,
                latitudeB = activeNavigationTarget.latitude,
                longitudeB = activeNavigationTarget.longitude,
            )
            "${formatCoordinates(activeNavigationTarget.latitude, activeNavigationTarget.longitude)}\n" +
                "Range ${formatDistanceMeters(vector.distanceMeters)} | Bearing ${formatBearing(vector.bearingDegrees)}"
        }

        activeNavigationTarget != null -> {
            "${formatCoordinates(activeNavigationTarget.latitude, activeNavigationTarget.longitude)}\n" +
                "Acquire a live fix to compute range and bearing."
        }

        nearestSavedLocation != null && anchorLatitude != null && anchorLongitude != null -> {
            val vector = calculateNavigationVector(
                latitudeA = anchorLatitude,
                longitudeA = anchorLongitude,
                latitudeB = nearestSavedLocation.latitude,
                longitudeB = nearestSavedLocation.longitude,
            )
            "${formatCoordinates(nearestSavedLocation.latitude, nearestSavedLocation.longitude)}\n" +
                "Range ${formatDistanceMeters(vector.distanceMeters)}"
        }

        nearestSavedLocation != null -> {
            "${formatCoordinates(nearestSavedLocation.latitude, nearestSavedLocation.longitude)}\n" +
                "Saved waypoint ready for manual sector reference."
        }

        else -> "Search coordinates, save a waypoint, or lock a navigation target to build a sector brief."
    }
    return TacticalSectorSummary(
        centerCoordinates = formatCoordinates(effectiveCenter.latitude, effectiveCenter.longitude),
        focusModeLabel = when {
            manualCenter != null -> "MANUAL SEARCH"
            activeNavigationTarget != null -> "TARGET LOCK"
            telemetry.latitude != null && telemetry.longitude != null -> "LIVE GNSS"
            else -> "OFFLINE GRID"
        },
        accuracyLabel = telemetry.accuracyMeters?.let { "${it.format(1)} m" } ?: "Awaiting fix",
        altitudeLabel = telemetry.altitudeMeters?.let { String.format(Locale.US, "%.0f m", it) } ?: "No altitude",
        referenceTitle = referenceTitle,
        referenceBody = referenceBody,
    )
}

internal fun buildWaypointContextSummary(
    location: MapPlaceSelection,
    currentFix: LocationSnapshot?,
): String = buildString {
    appendLine("Waypoint attachment from Maps")
    appendLine("Title: ${location.title}")
    location.category.takeIf(String::isNotBlank)?.let { appendLine("Collection: $it") }
    appendLine("Coordinates: ${formatCoordinates(location.latitude, location.longitude)}")
    appendLine("Note: ${location.note.ifBlank { "No note recorded." }}")
    appendLine("Captured: ${location.capturedAtEpochMillis?.let(::formatTimestamp) ?: "Unknown"}")
    currentFix?.let { fix ->
        val vector = calculateNavigationVector(
            latitudeA = fix.latitude,
            longitudeA = fix.longitude,
            latitudeB = location.latitude,
            longitudeB = location.longitude,
        )
        appendLine("Current range: ${formatDistanceMeters(vector.distanceMeters)}")
        append("Current bearing: ${formatBearing(vector.bearingDegrees)}")
    } ?: append("Current range unavailable until a fix is acquired.")
}.trim()

internal fun buildMapContextSnapshot(
    state: MapsUiState,
): MapContextSnapshotUi = MapContextSnapshotUi(
    activeMapLabel = resolveActiveMapLabel(
        activePack = state.activePack,
        supportingOverlayPacks = state.supportingOverlayPacks,
    ),
    renderStateLabel = renderStateLabel(state.renderState, state.supportingOverlayPacks.size),
    centerLabel = state.diagnostics?.centerLabel ?: formatCoordinates(state.telemetry),
    zoomLabel = state.diagnostics?.zoomLabel?.takeIf(String::isNotBlank) ?: "Unknown",
    bearingLabel = state.diagnostics?.bearingLabel?.takeIf(String::isNotBlank) ?: "Unknown",
    pitchLabel = state.diagnostics?.pitchLabel?.takeIf(String::isNotBlank) ?: "Unknown",
    telemetryStatus = state.telemetry.statusLabel,
    navigationReplay = state.navigationReplayUi,
    selectedPlace = state.selectedPlace,
    activeNavigationTarget = state.activeNavigationPlace,
    routeGuidance = state.nativeRouteGuidance,
    backtrackPointCount = state.backtrackTrail.size,
)

internal fun resolveActiveMapLabel(
    activePack: MapPackRuntime?,
    supportingOverlayPacks: List<MapPackRuntime>,
): String = when {
    activePack != null && supportingOverlayPacks.isEmpty() -> activePack.displayName
    activePack != null -> "${activePack.displayName} + ${supportingOverlayPacks.size} overlay${if (supportingOverlayPacks.size == 1) "" else "s"}"
    supportingOverlayPacks.isEmpty() -> "Offline grid"
    supportingOverlayPacks.size == 1 -> "Offline grid + ${supportingOverlayPacks.first().displayName}"
    else -> "Offline grid + ${supportingOverlayPacks.size} overlays"
}

internal fun buildMapSnapshotContextSummary(
    state: MapsUiState,
): String = buildString {
    val snapshot = buildMapContextSnapshot(state)
    appendLine("Map snapshot from Maps")
    appendLine("Map source: ${snapshot.activeMapLabel}")
    appendLine("Renderer: ${snapshot.renderStateLabel}")
    appendLine("Center: ${snapshot.centerLabel}")
    appendLine("Viewport: zoom ${snapshot.zoomLabel} | bearing ${snapshot.bearingLabel} | pitch ${snapshot.pitchLabel}")
    appendLine("Telemetry: ${snapshot.telemetryStatus}")
    snapshot.navigationReplay?.let { replay ->
        appendLine("Replay: ${replay.detailLabel}")
    }
    snapshot.selectedPlace?.let { selectedPlace ->
        appendLine("Selected point: ${selectedPlace.title}")
        appendLine("Selected coordinates: ${formatCoordinates(selectedPlace.latitude, selectedPlace.longitude)}")
    }
    snapshot.activeNavigationTarget?.let { target ->
        appendLine("Active target: ${target.title}")
        appendLine("Target coordinates: ${formatCoordinates(target.latitude, target.longitude)}")
    }
    snapshot.routeGuidance?.let { guidance ->
        appendLine("Route: ${guidance.headline}")
        guidance.detail.takeIf(String::isNotBlank)?.let { detail ->
            appendLine("Instruction: $detail")
        }
    }
    append("Backtrack points: ${snapshot.backtrackPointCount}")
}.trim()

internal fun buildTacticalSectorContextSummary(
    summary: TacticalSectorSummary,
    activeMapLabel: String,
): String = buildString {
    appendLine("Tactical sector brief from Maps")
    appendLine("Map source: $activeMapLabel")
    appendLine("Center: ${summary.centerCoordinates}")
    appendLine("Focus mode: ${summary.focusModeLabel}")
    appendLine("Accuracy: ${summary.accuracyLabel}")
    appendLine("Altitude: ${summary.altitudeLabel}")
    appendLine(summary.referenceTitle)
    append(summary.referenceBody)
}.trim()

internal fun buildNavigationContextSummary(
    target: MapPlaceSelection,
    telemetry: GpsTelemetry,
    currentFix: LocationSnapshot?,
    backtrackTrail: List<LocationSnapshot>,
    activeMapLabel: String,
    routeGuidance: NativeRouteGuidanceUi? = null,
): String = buildString {
    appendLine("Navigation brief from Maps")
    appendLine("Map source: $activeMapLabel")
    appendLine("Target: ${target.title}")
    target.category.takeIf(String::isNotBlank)?.let { appendLine("Collection: $it") }
    appendLine("Target coordinates: ${formatCoordinates(target.latitude, target.longitude)}")
    appendLine("Target note: ${target.note.ifBlank { "No note recorded." }}")
    appendLine("Telemetry status: ${telemetry.statusLabel}")
    appendLine("Backtrack: ${if (backtrackTrail.isEmpty()) "No trail recorded." else "${backtrackTrail.size} point(s), ${formatDistanceMeters(totalTrailDistanceMeters(backtrackTrail))} total."}")
    routeGuidance?.let { guidance ->
        appendLine("Route guidance: ${guidance.headline}")
        guidance.detail.takeIf(String::isNotBlank)?.let { appendLine("Primary instruction: $it") }
        guidance.secondaryDetail.takeIf(String::isNotBlank)?.let { appendLine("Next instruction: $it") }
        guidance.facts.forEach { fact ->
            appendLine("${fact.label}: ${fact.value}")
        }
        if (guidance.maneuvers.isNotEmpty()) {
            appendLine("Upcoming maneuvers:")
            guidance.maneuvers.take(5).forEachIndexed { index, maneuver ->
                val prefix = maneuver.distanceLabel.takeIf(String::isNotBlank)?.let { "$it: " }.orEmpty()
                appendLine("${index + 1}. $prefix${maneuver.instruction}")
                maneuver.laneGuidance.takeIf(String::isNotBlank)?.let { lanes ->
                    appendLine("Lanes: $lanes")
                }
            }
            if (guidance.maneuvers.size > 5) {
                appendLine("More maneuvers available: ${guidance.maneuvers.size - 5}")
            }
        }
    }
    currentFix?.let { fix ->
        val vector = calculateNavigationVector(
            latitudeA = fix.latitude,
            longitudeA = fix.longitude,
            latitudeB = target.latitude,
            longitudeB = target.longitude,
        )
        appendLine("Current fix: ${formatCoordinates(fix.latitude, fix.longitude)}")
        fix.accuracyMeters?.let { appendLine("Accuracy: ${it.format(1)} m") }
        appendLine("Live range: ${formatDistanceMeters(vector.distanceMeters)}")
        append("Live bearing: ${formatBearing(vector.bearingDegrees)}")
    } ?: append("Current fix unavailable. Share location first or reacquire GNSS to compute live range and bearing.")
}.trim()

internal fun buildTrailContextSummary(
    trail: List<LocationSnapshot>,
    currentFix: LocationSnapshot?,
    activeMapLabel: String,
): String = buildString {
    val start = trail.first()
    val end = trail.last()
    appendLine("Trail brief from Maps")
    appendLine("Map source: $activeMapLabel")
    appendLine("Point count: ${trail.size}")
    appendLine("Trail distance: ${formatDistanceMeters(totalTrailDistanceMeters(trail))}")
    appendLine("Start: ${formatCoordinates(start.latitude, start.longitude)}")
    appendLine("End: ${formatCoordinates(end.latitude, end.longitude)}")
    appendLine("Capture window: ${formatTimestamp(start.capturedAtEpochMillis)} -> ${formatTimestamp(end.capturedAtEpochMillis)}")
    currentFix?.let { fix ->
        val startVector = calculateNavigationVector(
            latitudeA = fix.latitude,
            longitudeA = fix.longitude,
            latitudeB = start.latitude,
            longitudeB = start.longitude,
        )
        val endVector = calculateNavigationVector(
            latitudeA = fix.latitude,
            longitudeA = fix.longitude,
            latitudeB = end.latitude,
            longitudeB = end.longitude,
        )
        appendLine("Current fix: ${formatCoordinates(fix.latitude, fix.longitude)}")
        fix.accuracyMeters?.let { appendLine("Accuracy: ${it.format(1)} m") }
        appendLine("Current to start: ${formatDistanceMeters(startVector.distanceMeters)} at ${formatBearing(startVector.bearingDegrees)}")
        append("Current to end: ${formatDistanceMeters(endVector.distanceMeters)} at ${formatBearing(endVector.bearingDegrees)}")
    } ?: append("Current fix unavailable. Reacquire GNSS to compute live range and bearing to the trail.")
}.trim()

internal fun resolveMapsTrackingMode(
    preferences: AppPreferences,
    navigationSelectionOverride: MapPlaceSelection?,
): GpsTrackingMode = when {
    preferences.activeNavigationTargetId != null || navigationSelectionOverride != null -> GpsTrackingMode.Navigation
    preferences.followGpsOnMaps || preferences.backtrackEnabled -> GpsTrackingMode.Follow
    else -> GpsTrackingMode.Passive
}

internal fun normalizeBookmarkCategory(value: String): String = value.trim()

internal fun buildBookmarkCategories(
    savedLocations: List<SavedLocationSummary>,
): List<String> = buildList {
    if (savedLocations.any { it.category.isBlank() }) {
        add("")
    }
    addAll(
        savedLocations.mapNotNull { location ->
            location.category.trim().takeIf(String::isNotBlank)
        }.distinct().sorted(),
    )
}

internal fun filterSavedLocationsByCategory(
    savedLocations: List<SavedLocationSummary>,
    selectedCategory: String?,
): List<SavedLocationSummary> = when (selectedCategory) {
    null -> savedLocations
    "" -> savedLocations.filter { it.category.isBlank() }
    else -> savedLocations.filter { it.category == selectedCategory }
}

internal fun mergeSearchResults(
    primary: List<MapSearchResultUi>,
    secondary: List<MapSearchResultUi>,
): List<MapSearchResultUi> {
    if (primary.isEmpty()) return secondary.take(6)
    if (secondary.isEmpty()) return primary.take(6)

    val merged = LinkedHashMap<String, MapSearchResultUi>()
    (primary + secondary).forEach { result ->
        val key = listOf(
            result.place.id?.toString().orEmpty(),
            result.place.title.lowercase(Locale.US),
            result.place.latitude.toString(),
            result.place.longitude.toString(),
        ).joinToString("|")
        merged.putIfAbsent(key, result)
    }
    return merged.values.take(6)
}

internal fun bookmarkCategoryDisplayLabel(category: String?): String = when {
    category == null -> "All"
    category.isBlank() -> "Unsorted"
    else -> category
}

private fun defaultSavedTrackTitle(points: List<LocationSnapshot>): String {
    val timestamp = points.maxOfOrNull(LocationSnapshot::capturedAtEpochMillis) ?: System.currentTimeMillis()
    return "Trail ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))}"
}

private fun importedTrackTitle(sourceLabel: String): String {
    val fileLabel = sourceLabel.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
    return fileLabel.trim().ifBlank { "Imported trail" }
}

private fun buildImportedTrackArchiveTitles(
    tracks: List<ImportedMapTrack>,
    sourceLabel: String,
): List<String> {
    val baseTitles = tracks.map { track ->
        track.title.trim().ifBlank { importedTrackTitle(sourceLabel) }
    }
    val totalOccurrences = baseTitles.groupingBy { title -> title }.eachCount()
    val seenOccurrences = mutableMapOf<String, Int>()
    return baseTitles.map { baseTitle ->
        val occurrence = seenOccurrences.getOrDefault(baseTitle, 0) + 1
        seenOccurrences[baseTitle] = occurrence
        if (totalOccurrences.getValue(baseTitle) == 1 || occurrence == 1) {
            baseTitle
        } else {
            "$baseTitle $occurrence"
        }
    }
}

private fun buildSavedTrackMetadataLabel(track: SavedMapTrackSummary): String = listOfNotNull(
    "${track.pointCount} pts",
    formatDistanceMeters(track.distanceMeters),
    buildSavedTrackTimeLabel(track),
    track.sourceLabel.takeIf(String::isNotBlank),
).joinToString(" | ")

private fun suggestedTrackExportFileName(track: SavedMapTrackSummary): String {
    val normalized = buildString {
        track.title.lowercase(Locale.US).forEach { character ->
            when {
                character.isLetterOrDigit() -> append(character)
                character == ' ' || character == '-' || character == '_' -> append('-')
            }
        }
    }.trim('-').ifBlank { "saved-track" }
    return "$normalized.gpx"
}

private fun buildSavedTrackTimeLabel(track: SavedMapTrackSummary): String {
    val formatter = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    val startedAt = track.startedAtEpochMillis
    val endedAt = track.endedAtEpochMillis
    return when {
        startedAt != null && endedAt != null ->
            "${formatter.format(Date(startedAt))} to ${formatter.format(Date(endedAt))}"
        endedAt != null -> formatter.format(Date(endedAt))
        else -> formatter.format(Date(track.savedAtEpochMillis))
    }
}

private fun buildTrackViewport(
    points: List<LocationSnapshot>,
    packId: String?,
    fallbackZoom: Double,
): SavedMapViewport? {
    if (points.isEmpty()) return null
    val minLatitude = points.minOf(LocationSnapshot::latitude)
    val maxLatitude = points.maxOf(LocationSnapshot::latitude)
    val minLongitude = points.minOf(LocationSnapshot::longitude)
    val maxLongitude = points.maxOf(LocationSnapshot::longitude)
    val centerLat = (minLatitude + maxLatitude) / 2.0
    val centerLon = centerLongitudeAcrossDateline(minLongitude, maxLongitude)
    val northSouthSpanMeters = calculateNavigationVector(
        latitudeA = minLatitude,
        longitudeA = centerLon,
        latitudeB = maxLatitude,
        longitudeB = centerLon,
    ).distanceMeters
    val eastWestSpanMeters = calculateNavigationVector(
        latitudeA = centerLat,
        longitudeA = minLongitude,
        latitudeB = centerLat,
        longitudeB = maxLongitude,
    ).distanceMeters
    val spanMeters = max(northSouthSpanMeters, eastWestSpanMeters)
    return SavedMapViewport(
        centerLat = centerLat,
        centerLon = centerLon,
        zoom = resolveTrackViewportZoom(spanMeters, fallbackZoom),
        bearing = 0.0,
        pitch = 0.0,
        packId = packId,
    )
}

private fun gridLongitudeSegments(minLongitude: Double, maxLongitude: Double): List<Pair<Double, Double>> {
    val normalizedMin = normalizeMapLongitude(minLongitude)
    val normalizedMax = normalizeMapLongitude(maxLongitude)
    return if (normalizedMin <= normalizedMax && maxLongitude - minLongitude <= 360.0) {
        listOf(normalizedMin to normalizedMax)
    } else {
        listOf(
            normalizedMin to 180.0,
            -180.0 to normalizedMax,
        )
    }
}

private fun centerLongitudeAcrossDateline(minLongitude: Double, maxLongitude: Double): Double {
    val west = normalizeMapLongitude(minLongitude)
    val east = normalizeMapLongitude(maxLongitude)
    val span = east - west
    return if (span <= 180.0) {
        (west + east) / 2.0
    } else {
        normalizeMapLongitude(((west + 360.0) + east) / 2.0)
    }
}

private fun normalizeMapLongitude(longitude: Double): Double {
    var normalized = longitude % 360.0
    if (normalized <= -180.0) {
        normalized += 360.0
    }
    if (normalized > 180.0) {
        normalized -= 360.0
    }
    return normalized
}

private fun resolveTrackViewportZoom(spanMeters: Double, fallbackZoom: Double): Double = when {
    spanMeters <= 150.0 -> max(fallbackZoom, 16.0)
    spanMeters <= 400.0 -> max(fallbackZoom, 15.0)
    spanMeters <= 1_000.0 -> max(fallbackZoom, 14.0)
    spanMeters <= 3_000.0 -> max(fallbackZoom, 13.0)
    spanMeters <= 10_000.0 -> max(fallbackZoom, 11.5)
    spanMeters <= 30_000.0 -> max(fallbackZoom, 10.0)
    spanMeters <= 80_000.0 -> max(fallbackZoom, 8.5)
    else -> minOf(fallbackZoom, 7.0)
}

internal data class RegionalMapSourceGroupSummary(
    val label: String,
    val summary: String,
)

internal fun List<MapSourceOptionSummary>.groupOptionsForRegionalSelector(): List<RegionalMapSourceGroupSummary> = groupBy(
    MapSourceOptionSummary::groupLabel,
).map { (groupLabel, options) ->
    val provinceCount = options.count { it.regionLabel == "Province" }
    val stateCount = options.count { it.regionLabel == "State" }
    val summary = when {
        provinceCount > 0 -> "Full country plus $provinceCount province and territory downloads."
        stateCount > 0 -> "Full country plus $stateCount state downloads."
        else -> "Single full-country download."
    }
    RegionalMapSourceGroupSummary(
        label = groupLabel,
        summary = summary,
    )
}

internal fun List<MapSourceOptionSummary>.firstOptionIdForGroup(groupLabel: String): String? = firstOrNull {
    it.groupLabel == groupLabel
}?.id

internal fun formatCoordinates(telemetry: GpsTelemetry): String {
    val latitude = telemetry.latitude
    val longitude = telemetry.longitude
    return if (latitude != null && longitude != null) {
        formatCoordinates(latitude, longitude)
    } else {
        "Awaiting fix"
    }
}

internal fun formatCoordinates(latitude: Double, longitude: Double): String =
    String.format(Locale.US, "%.5f, %.5f", latitude, longitude)

internal fun buildExternalMapUri(
    latitude: Double,
    longitude: Double,
    label: String,
): Uri = Uri.parse(buildExternalMapUriString(latitude, longitude, label))

internal fun buildExternalMapUriString(
    latitude: Double,
    longitude: Double,
    label: String,
): String {
    require(latitude in -90.0..90.0) { "Latitude must be between -90 and 90 degrees." }
    require(longitude in -180.0..180.0) { "Longitude must be between -180 and 180 degrees." }
    val encodedLabel = URLEncoder.encode(label.ifBlank { formatCoordinates(latitude, longitude) }, Charsets.UTF_8.name())
        .replace("+", "%20")
    return "geo:0,0?q=$latitude,$longitude($encodedLabel)"
}

private fun formatDistanceMeters(distanceMeters: Double): String = when {
    distanceMeters >= 1_000.0 -> String.format(Locale.US, "%.2f km", distanceMeters / 1_000.0)
    else -> String.format(Locale.US, "%.0f m", distanceMeters)
}

private fun formatBearing(bearingDegrees: Double): String =
    String.format(Locale.US, "%.0f°", bearingDegrees)

private fun formatTimestamp(epochMillis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(epochMillis))

private fun Float.format(decimals: Int): String = String.format(Locale.US, "%.${decimals}f", this)

internal fun shareMapSnapshot(
    context: Context,
    bitmap: Bitmap,
    caption: String,
) {
    val shareDirectory = File(context.cacheDir, "map-shares").apply { mkdirs() }
    val snapshotFile = File(shareDirectory, "map-snapshot-${System.currentTimeMillis()}.png")
    snapshotFile.outputStream().use { output ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
    }
    val snapshotUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        snapshotFile,
    )
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, snapshotUri)
        putExtra(Intent.EXTRA_TEXT, caption)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share map snapshot"))
}

internal fun hasLocationPermission(context: Context): Boolean {
    val fineGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarseGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fineGranted || coarseGranted
}

internal fun sameMapPlace(
    left: MapPlaceSelection,
    right: MapPlaceSelection,
): Boolean = when {
    left.id != null && right.id != null -> left.id == right.id
    else -> abs(left.latitude - right.latitude) < 0.000001 &&
        abs(left.longitude - right.longitude) < 0.000001 &&
        left.title.equals(right.title, ignoreCase = true)
}

private const val GRID_SOURCE_ID = "insight-grid-source"
private const val GRID_LAYER_ID = "insight-grid-layer"
private const val ACTIVE_PACK_SOURCE_ID = "insight-pack-source"
internal const val ACTIVE_PACK_FILL_LAYER_ID = "insight-pack-fill-layer"
internal const val ACTIVE_PACK_LINE_LAYER_ID = "insight-pack-line-layer"
internal const val ACTIVE_PACK_POINT_LAYER_ID = "insight-pack-point-layer"
internal const val ACTIVE_PACK_LABEL_LAYER_ID = "insight-pack-label-layer"
private const val BACKTRACK_SOURCE_ID = "insight-backtrack-source"
private const val BACKTRACK_LAYER_ID = "insight-backtrack-layer"
private const val MESH_PATH_SOURCE_ID = "insight-mesh-path-source"
private const val MESH_PATH_LAYER_ID = "insight-mesh-path-layer"
private const val MESH_CONTACT_SOURCE_ID = "insight-mesh-contact-source"
private const val MESH_CONTACT_OFFLINE_LAYER_ID = "insight-mesh-contact-offline-layer"
private const val MESH_CONTACT_LAYER_ID = "insight-mesh-contact-layer"
private const val MESH_CONTACT_LABEL_LAYER_ID = "insight-mesh-contact-label-layer"
private const val NAVIGATION_SOURCE_ID = "insight-navigation-source"
private const val NAVIGATION_ALTERNATIVES_SOURCE_ID = "insight-navigation-alternatives-source"
private const val NAVIGATION_CASING_LAYER_ID = "insight-navigation-casing-layer"
private const val NAVIGATION_ALTERNATIVES_LAYER_ID = "insight-navigation-alternatives-layer"
private const val NAVIGATION_LAYER_ID = "insight-navigation-layer"
private const val NAVIGATION_MANEUVER_SOURCE_ID = "insight-navigation-maneuver-source"
private const val NAVIGATION_MANEUVER_LAYER_ID = "insight-navigation-maneuver-layer"
private const val TARGET_SOURCE_ID = "insight-target-source"
private const val TARGET_LAYER_ID = "insight-target-layer"
private const val SELECTED_PLACE_SOURCE_ID = "insight-selected-place-source"
private const val SELECTED_PLACE_LAYER_ID = "insight-selected-place-layer"
private const val WAYPOINT_SOURCE_ID = "insight-waypoint-source"
private const val WAYPOINT_CLUSTER_LAYER_ID = "insight-waypoint-cluster-layer"
private const val WAYPOINT_CLUSTER_COUNT_LAYER_ID = "insight-waypoint-cluster-count-layer"
private const val WAYPOINT_LAYER_ID = "insight-waypoint-layer"
private const val FIX_SOURCE_ID = "insight-fix-source"
private const val FIX_LAYER_ID = "insight-fix-layer"
private const val WAYPOINT_CLUSTER_MAX_ZOOM = 13
private const val WAYPOINT_CLUSTER_RADIUS = 48
private const val MAX_NAVIGATION_STOPS = 2
private const val DEFAULT_MANUAL_SEARCH_ZOOM = 13.5
internal val ACTIVE_PACK_RENDER_LAYER_IDS = arrayOf(
    ACTIVE_PACK_FILL_LAYER_ID,
    ACTIVE_PACK_LINE_LAYER_ID,
    ACTIVE_PACK_POINT_LAYER_ID,
    ACTIVE_PACK_LABEL_LAYER_ID,
)
internal val DEFAULT_CENTER = LatLng(43.6532, -79.3832)
