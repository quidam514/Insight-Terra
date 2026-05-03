package com.vasyl.survivalai.core.common.model

data class MapRuntimeCenter(
    val lat: Double,
    val lon: Double,
    val zoom: Double? = null,
)

enum class MapTileSourceType {
    MBTILES,
    PMTILES,
    DIRECTORY_RASTER,
    DIRECTORY_VECTOR,
    STYLE_BUNDLE,
    GEOJSON_OVERLAY,
    UNKNOWN,
}

data class OfflineMapCapabilities(
    val hasVectorTiles: Boolean = false,
    val hasRasterTiles: Boolean = false,
    val hasArchiveTiles: Boolean = false,
    val hasTerrain: Boolean = false,
    val hasHillshade: Boolean = false,
    val hasContours: Boolean = false,
    val hasLandcover: Boolean = false,
    val hasWater: Boolean = false,
    val hasRoads: Boolean = false,
)

data class OfflineMapValidationDescriptor(
    val stylePath: String? = null,
    val resolvedStyleJson: String? = null,
    val archivePath: String? = null,
    val archiveTileTemplate: String? = null,
    val overlayPath: String? = null,
    val tileSourceType: MapTileSourceType = MapTileSourceType.UNKNOWN,
    val bounds: GeoBounds? = null,
    val center: MapRuntimeCenter? = null,
    val minZoom: Double? = null,
    val maxZoom: Double? = null,
    val isRenderable: Boolean = false,
    val validationErrors: List<String> = emptyList(),
    val validationWarnings: List<String> = emptyList(),
    val capabilities: OfflineMapCapabilities = OfflineMapCapabilities(),
) {
    val isPrimaryMapRenderable: Boolean
        get() = isRenderable && tileSourceType != MapTileSourceType.GEOJSON_OVERLAY
}

enum class OfflineMapPackLifecycleStatus(val label: String) {
    Active("Active"),
    Available("Render-ready"),
    InvalidSelected("Selected but invalid"),
    Invalid("Invalid"),
}

data class OfflineMapPackState(
    val pack: PackSummary,
    val descriptor: OfflineMapValidationDescriptor,
    val lifecycleStatus: OfflineMapPackLifecycleStatus,
)

data class OfflineMapCatalogState(
    val selectedPackId: String = "",
    val activePackId: String = "",
    val selectedPackIssue: String? = null,
    val packs: List<OfflineMapPackState> = emptyList(),
) {
    val activePack: OfflineMapPackState?
        get() = packs.firstOrNull { it.lifecycleStatus == OfflineMapPackLifecycleStatus.Active }

    val renderReadyPacks: List<OfflineMapPackState>
        get() = packs.filter { it.descriptor.isPrimaryMapRenderable }
}

enum class OfflineMapActivationOutcome {
    Activated,
    AutoActivated,
    AvailableNotActivated,
    Cleared,
    InvalidPack,
    MissingPack,
    AlreadyActive,
    NoChange,
}

data class OfflineMapActivationResult(
    val outcome: OfflineMapActivationOutcome,
    val activePackId: String = "",
    val message: String? = null,
    val packState: OfflineMapPackState? = null,
)
