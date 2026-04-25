package com.vasyl.survivalai.feature.maps

import android.graphics.Bitmap
import android.view.View
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.data.repository.MeshMapOverlayState
import kotlinx.coroutines.flow.StateFlow
import org.maplibre.android.geometry.LatLng

data class MapsRuntimeContext(
    val telemetry: GpsTelemetry,
    val savedLocations: List<SavedLocationSummary>,
    val backtrackTrail: List<LocationSnapshot>,
    val meshOverlay: MeshMapOverlayState = MeshMapOverlayState(),
    val activeNavigationTarget: MapPlaceSelection?,
    val navigationOrigin: LocationSnapshot? = null,
    val navigationWaypoints: List<MapPlaceSelection> = emptyList(),
    val selectedRouteAlternativeIndex: Int = 0,
    val selectedPlace: MapPlaceSelection?,
    val searchQuery: String,
    val routeMode: MapRouteMode,
    val mapLabelLocale: MapLabelLocale,
    val manualCenter: LatLng?,
    val showGrid: Boolean,
    val followUser: Boolean,
)

interface MapsRuntimeEngine {
    val renderState: StateFlow<MapRenderState>
    val streetLabels: StateFlow<List<MapStreetLabelUi>>

    fun createView(context: Context): View

    fun setOnUserCameraGestureListener(listener: () -> Unit)

    fun setOnMapLongPressListener(listener: (Double, Double) -> Unit)

    fun setOnPlaceSelectionListener(listener: (MapPlaceSelection?) -> Unit)

    fun setOnSearchResultsListener(listener: (List<MapSearchResultUi>) -> Unit)

    fun setOnRouteGuidanceListener(listener: (NativeRouteGuidanceUi?) -> Unit)

    fun setOnDiagnosticsListener(listener: (MapDiagnosticsUi) -> Unit)

    suspend fun attach(view: View)

    fun onStart()

    fun onResume()

    fun onPause()

    fun onStop()

    fun onDestroy()

    fun onLowMemory()

    suspend fun loadPack(
        pack: MapPackRuntime?,
        supportingOverlays: List<MapPackRuntime> = emptyList(),
    )

    fun updateContext(context: MapsRuntimeContext)

    suspend fun centerOn(
        latitude: Double,
        longitude: Double,
        zoom: Double? = null,
        bearing: Double? = null,
        tilt: Double? = null,
    )

    suspend fun adjustZoom(delta: Double)

    suspend fun restoreViewport(viewport: SavedMapViewport?)

    suspend fun overviewRoute()

    suspend fun resetNorthUp()

    suspend fun togglePerspective()

    fun persistViewport()

    fun diagnostics(): MapDiagnosticsUi

    suspend fun captureSnapshot(): Bitmap?

    fun detach()
}

@Composable
internal fun rememberMapsRuntimeEngine(
    onViewportPersisted: (SavedMapViewport) -> Unit,
): MapsRuntimeEngine = remember {
    MapRenderCoordinator(onViewportPersisted = onViewportPersisted)
}
