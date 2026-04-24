package com.vasyl.survivalai.feature.maps
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.RecentMapPlaceSummary
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.calculateNavigationVector
import com.vasyl.survivalai.core.common.model.haversineDistanceMeters
import com.vasyl.survivalai.core.common.model.toLocationSnapshotOrNull
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Geometry
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.MultiPoint
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

enum class MapPlaceSource {
    CurrentFix,
    SavedLocation,
    DroppedPin,
    SearchResult,
}

enum class MapRouteMode(
    val label: String,
    val averageSpeedMetersPerSecond: Double,
) {
    Drive(label = "Drive", averageSpeedMetersPerSecond = 18.0),
    Cycle(label = "Cycle", averageSpeedMetersPerSecond = 5.5),
    Hike(label = "Hike", averageSpeedMetersPerSecond = 1.5),
    Walk(label = "Walk", averageSpeedMetersPerSecond = 1.3),
}

data class MapPlaceSelection(
    val id: Long? = null,
    val title: String,
    val subtitle: String = "",
    val note: String = "",
    val category: String = "",
    val latitude: Double,
    val longitude: Double,
    val source: MapPlaceSource,
    val capturedAtEpochMillis: Long? = null,
)

data class MapSearchResultUi(
    val place: MapPlaceSelection,
    val supportingText: String,
)

data class RoutePreviewUi(
    val mode: MapRouteMode,
    val distanceMeters: Double,
    val etaMinutes: Int,
    val bearingDegrees: Double?,
    val sourceLabel: String,
)

data class MapContextSnapshotUi(
    val activeMapLabel: String,
    val renderStateLabel: String,
    val centerLabel: String,
    val zoomLabel: String,
    val bearingLabel: String,
    val pitchLabel: String,
    val telemetryStatus: String,
    val navigationReplay: NavigationReplayUi? = null,
    val selectedPlace: MapPlaceSelection? = null,
    val activeNavigationTarget: MapPlaceSelection? = null,
    val routeGuidance: NativeRouteGuidanceUi? = null,
    val backtrackPointCount: Int = 0,
)

data class NativeRouteGuidanceUi(
    val headline: String,
    val detail: String = "",
    val secondaryDetail: String = "",
    val facts: List<NativeRouteFactUi> = emptyList(),
    val maneuvers: List<NativeRouteManeuverUi> = emptyList(),
    val alternatives: List<NativeRouteAlternativeUi> = emptyList(),
    val isBuilding: Boolean = false,
    val isError: Boolean = false,
)

data class NativeRouteFactUi(
    val label: String,
    val value: String,
)

data class NativeRouteManeuverUi(
    val distanceLabel: String,
    val instruction: String,
    val laneGuidance: String = "",
)

data class NativeRouteAlternativeUi(
    val index: Int,
    val label: String,
    val detail: String,
    val isSelected: Boolean,
)

internal fun SavedLocationSummary.toMapPlaceSelection(): MapPlaceSelection = MapPlaceSelection(
    id = id,
    title = title,
    subtitle = savedPlaceSubtitle(category),
    note = note,
    category = category,
    latitude = latitude,
    longitude = longitude,
    source = MapPlaceSource.SavedLocation,
    capturedAtEpochMillis = capturedAtEpochMillis,
)

internal fun LocationSnapshot.toMapPlaceSelection(
    title: String = "Current location",
): MapPlaceSelection = MapPlaceSelection(
    title = title,
    subtitle = "Live GNSS fix",
    latitude = latitude,
    longitude = longitude,
    source = MapPlaceSource.CurrentFix,
    capturedAtEpochMillis = capturedAtEpochMillis,
)

internal fun MapPlaceSelection.toRecentMapPlaceSummary(): RecentMapPlaceSummary = RecentMapPlaceSummary(
    id = id,
    title = title,
    subtitle = subtitle,
    note = note,
    category = category,
    latitude = latitude,
    longitude = longitude,
    source = source.name,
    capturedAtEpochMillis = capturedAtEpochMillis,
)

internal fun RecentMapPlaceSummary.toMapPlaceSelection(): MapPlaceSelection = MapPlaceSelection(
    id = id,
    title = title,
    subtitle = subtitle,
    note = note,
    category = category,
    latitude = latitude,
    longitude = longitude,
    source = MapPlaceSource.entries.firstOrNull { it.name == source } ?: MapPlaceSource.SearchResult,
    capturedAtEpochMillis = capturedAtEpochMillis,
)

internal fun buildSearchResults(
    query: String,
    savedLocations: List<SavedLocationSummary>,
    telemetry: GpsTelemetry,
): List<MapSearchResultUi> {
    val trimmedQuery = query.trim()
    if (trimmedQuery.isBlank()) return emptyList()

    val results = mutableListOf<MapSearchResultUi>()
    parseCoordinateSearchInput(trimmedQuery)?.let { coordinates ->
        results += MapSearchResultUi(
            place = MapPlaceSelection(
                title = "Dropped pin",
                subtitle = "Coordinates",
                latitude = coordinates.latitude,
                longitude = coordinates.longitude,
                source = MapPlaceSource.SearchResult,
            ),
            supportingText = formatCoordinates(coordinates.latitude, coordinates.longitude),
        )
    }

    val normalizedQuery = trimmedQuery.lowercase()
    savedLocations.forEach { savedLocation ->
        if (
            savedLocation.title.lowercase().contains(normalizedQuery) ||
            savedLocation.note.lowercase().contains(normalizedQuery) ||
            savedLocation.category.lowercase().contains(normalizedQuery)
        ) {
            val distanceLabel = telemetry.latitude?.let { latitude ->
                telemetry.longitude?.let { longitude ->
                    searchDistanceLabel(
                        haversineDistanceMeters(
                            latitudeA = latitude,
                            longitudeA = longitude,
                            latitudeB = savedLocation.latitude,
                            longitudeB = savedLocation.longitude,
                        ),
                    )
                }
            }
            results += MapSearchResultUi(
                place = savedLocation.toMapPlaceSelection(),
                supportingText = listOfNotNull(
                    savedLocation.category.takeIf(String::isNotBlank)?.let { "Collection: $it" },
                    formatCoordinates(savedLocation.latitude, savedLocation.longitude),
                    distanceLabel,
                ).joinToString(" | "),
            )
        }
    }

    telemetry.toLocationSnapshotOrNull()?.let { currentFix ->
        if (
            "current location".contains(normalizedQuery) ||
            "my location".contains(normalizedQuery) ||
            "live fix".contains(normalizedQuery)
        ) {
            results += MapSearchResultUi(
                place = currentFix.toMapPlaceSelection(),
                supportingText = formatCoordinates(currentFix.latitude, currentFix.longitude),
            )
        }
    }

    return results.distinctBy { result ->
        listOf(
            result.place.id?.toString().orEmpty(),
            result.place.title,
            result.place.latitude.toString(),
            result.place.longitude.toString(),
        ).joinToString("|")
    }.take(MAX_SEARCH_RESULTS)
}

internal fun buildOverlaySearchResults(
    query: String,
    overlayFeatures: FeatureCollection?,
    telemetry: GpsTelemetry,
): List<MapSearchResultUi> {
    val normalizedQuery = query.trim().lowercase()
    if (normalizedQuery.isBlank()) return emptyList()

    return overlayFeatures?.features().orEmpty()
        .mapNotNull { feature ->
            if (!feature.matchesOverlayQuery(normalizedQuery)) return@mapNotNull null
            val place = feature.toOverlayPlaceSelectionOrNull() ?: return@mapNotNull null
            MapSearchResultUi(
                place = place,
                supportingText = buildOverlaySupportingText(place, telemetry),
            )
        }
        .distinctBy { result ->
            listOf(
                result.place.title.lowercase(),
                result.place.latitude.toString(),
                result.place.longitude.toString(),
            ).joinToString("|")
        }
        .take(MAX_SEARCH_RESULTS)
}

internal fun mergeOverlayFeatureCollections(
    collections: List<FeatureCollection?>,
): FeatureCollection? {
    val mergedFeatures = collections.flatMap { collection ->
        collection?.features().orEmpty()
    }.filter(::shouldRenderOverlayFeature)
    return mergedFeatures.takeIf(List<Feature>::isNotEmpty)?.let(FeatureCollection::fromFeatures)
}

internal fun buildRecentSearchResults(
    recentSearches: List<RecentMapPlaceSummary>,
    telemetry: GpsTelemetry,
): List<MapSearchResultUi> = recentSearches.map { recent ->
    val distanceLabel = telemetry.latitude?.let { latitude ->
        telemetry.longitude?.let { longitude ->
            searchDistanceLabel(
                haversineDistanceMeters(
                    latitudeA = latitude,
                    longitudeA = longitude,
                    latitudeB = recent.latitude,
                    longitudeB = recent.longitude,
                ),
            )
        }
    }
    MapSearchResultUi(
        place = recent.toMapPlaceSelection(),
        supportingText = listOfNotNull(
            recent.category.takeIf(String::isNotBlank)?.let { "Collection: $it" },
            formatCoordinates(recent.latitude, recent.longitude),
            distanceLabel,
        ).joinToString(" | "),
    )
}

internal fun Feature.toOverlayPlaceSelectionOrNull(): MapPlaceSelection? {
    val anchor = overlayAnchorPoint() ?: return null
    val title = firstNonBlankProperty(OVERLAY_TITLE_PROPERTY_KEYS)
        ?: "Offline map feature"
    val category = firstNonBlankProperty(OVERLAY_CATEGORY_PROPERTY_KEYS).orEmpty()
    val geometryLabel = geometry()?.type().orEmpty().replaceFirstChar { character ->
        if (character.isLowerCase()) character.titlecase() else character.toString()
    }
    val subtitle = listOfNotNull(
        firstNonBlankProperty(OVERLAY_SUBTITLE_PROPERTY_KEYS),
        geometryLabel.takeIf(String::isNotBlank),
    ).distinct().joinToString(" • ").ifBlank {
        "Offline map overlay"
    }
    val note = firstNonBlankProperty(OVERLAY_NOTE_PROPERTY_KEYS).orEmpty()

    return MapPlaceSelection(
        title = title,
        subtitle = subtitle,
        note = note,
        category = category,
        latitude = anchor.latitude(),
        longitude = anchor.longitude(),
        source = MapPlaceSource.SearchResult,
        capturedAtEpochMillis = System.currentTimeMillis(),
    )
}

internal fun buildRoutePreview(
    routeMode: MapRouteMode,
    currentFix: LocationSnapshot?,
    destination: MapPlaceSelection?,
): RoutePreviewUi? {
    val target = destination ?: return null
    val distanceMeters = currentFix?.let { fix ->
        calculateNavigationVector(
            latitudeA = fix.latitude,
            longitudeA = fix.longitude,
            latitudeB = target.latitude,
            longitudeB = target.longitude,
        ).distanceMeters
    } ?: 0.0
    val bearingDegrees = currentFix?.let { fix ->
        calculateNavigationVector(
            latitudeA = fix.latitude,
            longitudeA = fix.longitude,
            latitudeB = target.latitude,
            longitudeB = target.longitude,
        ).bearingDegrees
    }
    return RoutePreviewUi(
        mode = routeMode,
        distanceMeters = distanceMeters,
        etaMinutes = estimateEtaMinutes(distanceMeters, routeMode.averageSpeedMetersPerSecond),
        bearingDegrees = bearingDegrees,
        sourceLabel = when (target.source) {
            MapPlaceSource.CurrentFix -> "Current fix"
            MapPlaceSource.SavedLocation -> "Saved place"
            MapPlaceSource.DroppedPin -> "Dropped pin"
            MapPlaceSource.SearchResult -> "Search result"
        },
    )
}

private fun estimateEtaMinutes(
    distanceMeters: Double,
    metersPerSecond: Double,
): Int {
    if (distanceMeters <= 0.0) return 0
    return max(1, (distanceMeters / metersPerSecond / 60.0).toInt())
}

private fun searchDistanceLabel(distanceMeters: Double): String = when {
    distanceMeters >= 1_000.0 -> String.format(java.util.Locale.US, "%.2f km", distanceMeters / 1_000.0)
    else -> String.format(java.util.Locale.US, "%.0f m", distanceMeters)
}

private fun buildOverlaySupportingText(
    place: MapPlaceSelection,
    telemetry: GpsTelemetry,
): String {
    val distanceLabel = telemetry.latitude?.let { latitude ->
        telemetry.longitude?.let { longitude ->
            searchDistanceLabel(
                haversineDistanceMeters(
                    latitudeA = latitude,
                    longitudeA = longitude,
                    latitudeB = place.latitude,
                    longitudeB = place.longitude,
                ),
            )
        }
    }
    return listOfNotNull(
        place.category.takeIf(String::isNotBlank)?.let { "Collection: $it" },
        place.subtitle.takeIf(String::isNotBlank),
        formatCoordinates(place.latitude, place.longitude),
        distanceLabel,
    ).joinToString(" | ")
}

private fun Feature.matchesOverlayQuery(normalizedQuery: String): Boolean {
    if (firstNonBlankProperty(OVERLAY_TITLE_PROPERTY_KEYS)?.contains(normalizedQuery, ignoreCase = true) == true) {
        return true
    }
    if (firstNonBlankProperty(OVERLAY_SUBTITLE_PROPERTY_KEYS)?.contains(normalizedQuery, ignoreCase = true) == true) {
        return true
    }
    if (firstNonBlankProperty(OVERLAY_CATEGORY_PROPERTY_KEYS)?.contains(normalizedQuery, ignoreCase = true) == true) {
        return true
    }
    if (firstNonBlankProperty(OVERLAY_NOTE_PROPERTY_KEYS)?.contains(normalizedQuery, ignoreCase = true) == true) {
        return true
    }
    return properties()?.entrySet()?.any { entry ->
        entry.value.toString().contains(normalizedQuery, ignoreCase = true)
    } == true
}

private fun Feature.firstNonBlankProperty(candidates: List<String>): String? = candidates.firstNotNullOfOrNull { key ->
    runCatching {
        if (!hasProperty(key)) return@runCatching null
        getStringProperty(key).trim().takeIf(String::isNotBlank)
    }.getOrNull()
}

private fun shouldRenderOverlayFeature(feature: Feature): Boolean {
    val geometry = feature.geometry() ?: return false
    if (feature.isDebugOrSampleFeature()) return false
    return when (geometry) {
        is Point,
        is MultiPoint,
        -> feature.isIntentionalPointFeature()

        else -> true
    }
}

private fun Feature.isDebugOrSampleFeature(): Boolean {
    val properties = properties()?.entrySet().orEmpty()
    return properties.any { entry ->
        val key = entry.key.lowercase()
        val value = entry.value.toString()
        when {
            key == "debug" ->
                value.equals("true", ignoreCase = true) || DEBUG_LAYER_REGEX.containsMatchIn(value)

            key.contains("debug") ->
                value.equals("true", ignoreCase = true)

            key in OVERLAY_DEBUG_PROPERTY_KEYS ->
                DEBUG_LAYER_REGEX.containsMatchIn(value)

            else -> false
        }
    }
}

private fun Feature.isIntentionalPointFeature(): Boolean {
    val anchor = overlayAnchorPoint() ?: return false
    if (!anchor.latitude().isFinite() || !anchor.longitude().isFinite()) return false
    if (firstNonBlankProperty(OVERLAY_TITLE_PROPERTY_KEYS) != null) return true
    if (firstNonBlankProperty(OVERLAY_CATEGORY_PROPERTY_KEYS) != null) return true
    if (firstNonBlankProperty(OVERLAY_SUBTITLE_PROPERTY_KEYS) != null) return true
    return properties()?.entrySet().orEmpty().any { entry ->
        val key = entry.key.lowercase()
        key in OVERLAY_POINT_HINT_PROPERTY_KEYS && entry.value.toString().isNotBlank()
    }
}

private fun Feature.overlayAnchorPoint(): Point? = geometry()?.let(::geometryAnchorPoint)

private fun geometryAnchorPoint(geometry: Geometry): Point? = when (geometry) {
    is Point -> geometry
    is MultiPoint -> averagePoint(geometry.coordinates())
    is LineString -> averagePoint(geometry.coordinates())
    is MultiLineString -> averagePoint(geometry.coordinates().flatten())
    is Polygon -> averagePoint(geometry.coordinates().flatten())
    is MultiPolygon -> averagePoint(geometry.coordinates().flatten().flatten())
    else -> null
}

private fun averagePoint(points: List<Point>): Point? {
    if (points.isEmpty()) return null
    return Point.fromLngLat(
        circularAverageLongitude(points),
        points.map(Point::latitude).average(),
    )
}

private fun circularAverageLongitude(points: List<Point>): Double {
    val meanSin = points.map { point ->
        sin(Math.toRadians(point.longitude()))
    }.average()
    val meanCos = points.map { point ->
        cos(Math.toRadians(point.longitude()))
    }.average()
    if (!meanSin.isFinite() || !meanCos.isFinite()) {
        return points.map(Point::longitude).average()
    }
    val angleDegrees = Math.toDegrees(atan2(meanSin, meanCos))
    return normalizeOverlayLongitude(angleDegrees)
}

private fun normalizeOverlayLongitude(longitude: Double): Double {
    var normalized = longitude % 360.0
    if (normalized < -180.0) {
        normalized += 360.0
    }
    if (normalized > 180.0) {
        normalized -= 360.0
    }
    return normalized
}

internal fun savedPlaceSubtitle(category: String): String = if (category.isBlank()) {
    "Saved place"
} else {
    "Saved place • $category"
}

private val OVERLAY_TITLE_PROPERTY_KEYS = listOf("title", "name", "label", "display_name")
private val OVERLAY_SUBTITLE_PROPERTY_KEYS = listOf("subtitle", "type", "class", "kind")
private val OVERLAY_CATEGORY_PROPERTY_KEYS = listOf("category", "collection", "group", "region")
private val OVERLAY_NOTE_PROPERTY_KEYS = listOf("note", "description", "details", "summary")
private val OVERLAY_POINT_HINT_PROPERTY_KEYS = setOf("icon", "marker", "symbol", "poi", "amenity")
private val OVERLAY_DEBUG_PROPERTY_KEYS = setOf("layer", "source", "debug_layer", "debug_source")
private val DEBUG_LAYER_REGEX = Regex("\\b(debug|sample|demo|test)\\b", RegexOption.IGNORE_CASE)
private const val MAX_SEARCH_RESULTS = 6
