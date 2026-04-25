package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.GeoBounds
import com.vasyl.survivalai.core.common.model.MapRuntimeCenter
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.OfflineMapCapabilities
import org.maplibre.geojson.FeatureCollection

data class MapPackRuntime(
    val packId: String,
    val displayName: String,
    val version: String,
    val storagePath: String,
    val overlayPath: String? = null,
    val stylePath: String?,
    val tileSourceType: MapTileSourceType,
    val bounds: GeoBounds?,
    val center: MapRuntimeCenter?,
    val minZoom: Double?,
    val maxZoom: Double?,
    val isInstalled: Boolean,
    val isActive: Boolean,
    val isRenderable: Boolean,
    val validationErrors: List<String>,
    val validationWarnings: List<String> = emptyList(),
    val capabilities: OfflineMapCapabilities = OfflineMapCapabilities(),
    val resolvedStyleJson: String? = null,
    val overlayGeoJson: String? = null,
    val overlayFeatures: FeatureCollection? = null,
)

sealed interface MapRenderState {
    data object Uninitialized : MapRenderState
    data object ValidatingPack : MapRenderState
    data object LoadingPack : MapRenderState
    data class NoPack(val reason: String) : MapRenderState
    data class InvalidPack(val errors: List<String>) : MapRenderState
    data object InitializingRenderer : MapRenderState
    data object LoadingStyle : MapRenderState
    data class StyleLoadFailed(val message: String) : MapRenderState
    data class TileSourceFailed(val message: String) : MapRenderState
    data class CameraOutOfBounds(val message: String) : MapRenderState
    data class Ready(val pack: MapPackRuntime) : MapRenderState
}

enum class MapStreetLabelEmphasis {
    Street,
    Arterial,
    Highway,
    Poi,
}

data class MapStreetLabelUi(
    val id: String,
    val text: String,
    val xPx: Float,
    val yPx: Float,
    val emphasis: MapStreetLabelEmphasis,
)

data class MapDiagnosticsUi(
    val activePackId: String = "",
    val activePackVersion: String = "",
    val styleResolved: Boolean = false,
    val tileSourceType: String = "",
    val mapLabelLocaleLabel: String = "",
    val rendererState: String = "",
    val centerLabel: String = "",
    val centerLatitude: Double? = null,
    val centerLongitude: Double? = null,
    val zoomLabel: String = "",
    val zoomLevel: Double? = null,
    val bearingLabel: String = "",
    val bearingDegrees: Double? = null,
    val pitchLabel: String = "",
    val pitchDegrees: Double? = null,
    val lastTileError: String = "",
    val boundsLabel: String = "",
)

data class TacticalSector(
    val id: String,
    val label: String,
    val bounds: GeoBounds,
    val centerLat: Double,
    val centerLon: Double,
)
