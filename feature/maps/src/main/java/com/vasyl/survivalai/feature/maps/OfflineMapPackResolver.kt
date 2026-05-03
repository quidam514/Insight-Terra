package com.vasyl.survivalai.feature.maps

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.vasyl.survivalai.core.common.model.GeoBounds
import com.vasyl.survivalai.core.common.model.MapRuntimeCenter
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import android.util.Log
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Geometry
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.MultiPoint
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

interface MapPackResolver {
    suspend fun resolvePack(packState: OfflineMapPackState): MapPackRuntime
}

@Singleton
class OfflineMapPackResolver @Inject constructor() : MapPackResolver {
    override suspend fun resolvePack(packState: OfflineMapPackState): MapPackRuntime {
        val descriptor = packState.descriptor
        val runtimeErrors = mutableListOf<String>()
        val resolvedStyleBundle = descriptor.resolvedStyleJson?.takeIf(String::isNotBlank)
        val resolvedStylePath = descriptor.stylePath?.takeIf(String::isNotBlank)
        val overlayPath = descriptor.overlayPath?.takeIf(String::isNotBlank)
        if (resolvedStyleBundle == null) {
            resolvedStylePath?.let { stylePath ->
                val styleFile = File(stylePath)
                if (!styleFile.exists()) {
                    runtimeErrors += "The resolved style file is missing from local storage."
                } else if (!isValidMapLibreStyleJson(styleFile.readText())) {
                    runtimeErrors += "The resolved style file is not a valid MapLibre style JSON at runtime."
                }
            }
        }
        resolvedStyleBundle?.let { resolvedStyle ->
            if (!isValidMapLibreStyleJson(resolvedStyle)) {
                runtimeErrors += "The resolved style bundle is not a valid MapLibre style JSON at runtime."
            }
        }
        val overlayFile = overlayPath?.let(::File)
        val rawOverlayFeatures = overlayFile?.let { file ->
            resolveOverlayFeatureCollection(
                file = file,
                fallbackLabel = packState.pack.title,
            )
        }
        val runtimeBounds = descriptor.bounds ?: rawOverlayFeatures?.let(::deriveOverlayBounds)
        val runtimeCenter = descriptor.center ?: runtimeBounds?.let(::deriveOverlayCenter)
        val overlayFeatures = rawOverlayFeatures?.let { features ->
            decorateOverlayFeatures(
                features = features,
                bounds = runtimeBounds,
                fallbackLabel = packState.pack.title,
                preferVisibilityPreview = overlayFile.length() > MAX_EAGER_OVERLAY_BYTES,
            )
        }
        if (descriptor.isRenderable && overlayPath != null) {
            when {
                overlayFile == null || !overlayFile.exists() -> {
                    runtimeErrors += "The resolved GeoJSON overlay is missing from local storage."
                }

                overlayFile.isDirectory -> {
                    runtimeErrors += "The resolved GeoJSON overlay path points to a directory."
                }

                overlayFeatures == null -> {
                    runtimeErrors += "GeoJSON overlay could not be parsed by the map renderer."
                }
            }
        }
        val renderableAtRuntime = descriptor.isRenderable && runtimeErrors.isEmpty()
        if (runtimeErrors.isNotEmpty()) {
            runCatching {
                Log.w(TAG, "Offline map runtime resolution failed for ${packState.pack.id}: ${runtimeErrors.joinToString()}")
            }
        } else {
            runCatching {
                Log.i(
                    TAG,
                    "Offline map runtime resolved for ${packState.pack.id} overlayFeatures=${overlayFeatures?.features().orEmpty().size} overlayBytes=${overlayFile?.length() ?: 0L}",
                )
            }
        }
        if (!renderableAtRuntime) {
            return MapPackRuntime(
                packId = packState.pack.id,
                displayName = packState.pack.title,
                version = "unknown",
                storagePath = packState.pack.localPath,
                archivePath = descriptor.archivePath,
                archiveTileTemplate = descriptor.archiveTileTemplate,
                overlayPath = overlayPath,
                stylePath = descriptor.stylePath,
                tileSourceType = descriptor.tileSourceType,
                bounds = runtimeBounds,
                center = runtimeCenter,
                minZoom = descriptor.minZoom,
                maxZoom = descriptor.maxZoom,
                isInstalled = true,
                isActive = packState.lifecycleStatus == com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus.Active,
                isRenderable = false,
                validationErrors = (descriptor.validationErrors + runtimeErrors).distinct(),
                validationWarnings = descriptor.validationWarnings,
                capabilities = descriptor.capabilities,
                resolvedStyleJson = descriptor.resolvedStyleJson,
                overlayGeoJson = null,
                overlayFeatures = null,
            )
        }
        return MapPackRuntime(
            packId = packState.pack.id,
            displayName = packState.pack.title,
            version = "unknown",
            storagePath = packState.pack.localPath,
            archivePath = descriptor.archivePath,
            archiveTileTemplate = descriptor.archiveTileTemplate,
            overlayPath = overlayPath,
            stylePath = descriptor.stylePath,
            tileSourceType = descriptor.tileSourceType,
            bounds = runtimeBounds,
            center = runtimeCenter,
            minZoom = descriptor.minZoom,
            maxZoom = descriptor.maxZoom,
            isInstalled = true,
            isActive = packState.lifecycleStatus == com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus.Active,
            isRenderable = descriptor.isRenderable,
            validationErrors = descriptor.validationErrors,
            validationWarnings = descriptor.validationWarnings,
            capabilities = descriptor.capabilities,
            resolvedStyleJson = descriptor.resolvedStyleJson,
            overlayGeoJson = null,
            overlayFeatures = overlayFeatures,
        )
    }

    private fun isValidMapLibreStyleJson(content: String): Boolean {
        val style = runCatching { JsonParser.parseString(content).asJsonObject }.getOrNull() ?: return false
        return style.has("version") && style.has("sources") && style.has("layers")
    }

    private fun resolveOverlayFeatureCollection(
        file: File,
        fallbackLabel: String,
    ): FeatureCollection? = if (file.length() > MAX_EAGER_OVERLAY_BYTES) {
        extractSimplifiedGeoJsonPreview(
            file = file,
            fallbackLabel = fallbackLabel,
        )
    } else {
        parseGeoJson(file)
    }

    private fun parseGeoJson(file: File): FeatureCollection? {
        val content = runCatching { file.readText() }.getOrNull() ?: return null
        return runCatching { FeatureCollection.fromJson(content) }.getOrElse {
            runCatching {
                FeatureCollection.fromFeatures(listOf(Feature.fromJson(content)))
            }.getOrNull()
        }
    }
}

internal const val DEFAULT_STYLE_URI = "asset://offline_map_style.json"
private const val TAG = "OfflineMapResolver"
private const val MAX_EAGER_OVERLAY_BYTES = 1_000_000L
private const val DEFAULT_OVERLAY_CENTER_ZOOM = 5.0

private fun decorateOverlayFeatures(
    features: FeatureCollection,
    bounds: GeoBounds?,
    fallbackLabel: String,
    preferVisibilityPreview: Boolean,
): FeatureCollection {
    val baseFeatures = features.features().orEmpty()
    val label = baseFeatures.firstNotNullOfOrNull(::featureLabel)
        ?: fallbackLabel.takeIf(String::isNotBlank)
        ?: "Offline overlay"
    val decoratedFeatures = mutableListOf<Feature>()
    if (baseFeatures.isNotEmpty()) {
        decoratedFeatures += baseFeatures
    }
    bounds?.let { overlayBounds ->
        decoratedFeatures += Feature.fromGeometry(
            Point.fromLngLat(
                overlayBounds.centerLongitude(),
                overlayBounds.centerLatitude(),
            ),
            JsonObject().apply {
                addProperty("name", label)
                addProperty("title", label)
                addProperty("category", "Offline overlay")
                addProperty("subtitle", "Overlay coverage")
            },
        )
        if (!preferVisibilityPreview || baseFeatures.isEmpty()) {
            decoratedFeatures += Feature.fromGeometry(
                LineString.fromLngLats(
                    listOf(
                        Point.fromLngLat(overlayBounds.west, overlayBounds.south),
                        Point.fromLngLat(overlayBounds.east, overlayBounds.south),
                        Point.fromLngLat(overlayBounds.east, overlayBounds.north),
                        Point.fromLngLat(overlayBounds.west, overlayBounds.north),
                        Point.fromLngLat(overlayBounds.west, overlayBounds.south),
                    ),
                ),
            )
        }
    }
    if (decoratedFeatures.isEmpty()) {
        return features
    }
    return FeatureCollection.fromFeatures(decoratedFeatures)
}

private fun featureLabel(feature: Feature): String? = sequenceOf("name", "title", "label")
    .mapNotNull(feature::getStringProperty)
    .firstOrNull(String::isNotBlank)

private fun deriveOverlayCenter(bounds: GeoBounds): MapRuntimeCenter = MapRuntimeCenter(
    lat = bounds.centerLatitude(),
    lon = bounds.centerLongitude(),
    zoom = DEFAULT_OVERLAY_CENTER_ZOOM,
)

private fun deriveOverlayBounds(features: FeatureCollection): GeoBounds? {
    val accumulator = BoundsAccumulator()
    features.features().orEmpty().forEach { feature ->
        extendBounds(feature.geometry(), accumulator)
    }
    return accumulator.toGeoBounds()
}

private fun extendBounds(
    geometry: Geometry?,
    accumulator: BoundsAccumulator,
) {
    when (geometry) {
        is Point -> accumulator.add(geometry)
        is MultiPoint -> geometry.coordinates().forEach(accumulator::add)
        is LineString -> geometry.coordinates().forEach(accumulator::add)
        is MultiLineString -> geometry.lineStrings().flatMap(LineString::coordinates).forEach(accumulator::add)
        is Polygon -> geometry.coordinates().flatten().forEach(accumulator::add)
        is MultiPolygon -> geometry.coordinates().flatten().flatten().forEach(accumulator::add)
        null -> Unit
        else -> Unit
    }
}

private class BoundsAccumulator {
    private var north = Double.NEGATIVE_INFINITY
    private var south = Double.POSITIVE_INFINITY
    private val longitudes = mutableListOf<Double>()

    fun add(point: Point) {
        val latitude = point.latitude()
        val longitude = normalizeOverlayLongitude(point.longitude())
        if (!latitude.isFinite() || !longitude.isFinite()) return
        north = maxOf(north, latitude)
        south = minOf(south, latitude)
        longitudes += longitude
    }

    fun toGeoBounds(): GeoBounds? {
        if (!north.isFinite() || !south.isFinite() || longitudes.isEmpty()) {
            return null
        }
        val (west, east) = deriveLongitudeBounds(longitudes)
        return GeoBounds(
            north = north,
            south = south,
            east = east,
            west = west,
        )
    }
}

private fun deriveLongitudeBounds(longitudes: List<Double>): Pair<Double, Double> {
    if (longitudes.isEmpty()) {
        return 0.0 to 0.0
    }
    if (longitudes.size == 1) {
        val only = normalizeOverlayLongitude(longitudes.first())
        return only to only
    }
    val sorted = longitudes
        .map(::normalizeOverlayLongitude)
        .sorted()
    var largestGap = Double.NEGATIVE_INFINITY
    var gapStartIndex = 0
    sorted.indices.forEach { index ->
        val current = sorted[index]
        val next = if (index == sorted.lastIndex) {
            sorted.first() + 360.0
        } else {
            sorted[index + 1]
        }
        val gap = next - current
        if (gap > largestGap) {
            largestGap = gap
            gapStartIndex = index
        }
    }
    val west = if (gapStartIndex == sorted.lastIndex) {
        sorted.first()
    } else {
        sorted[gapStartIndex + 1]
    }
    val east = sorted[gapStartIndex]
    return normalizeOverlayLongitude(west) to normalizeOverlayLongitude(east)
}

private fun normalizeOverlayLongitude(longitude: Double): Double {
    var normalized = longitude % 360.0
    if (normalized <= -180.0) {
        normalized += 360.0
    }
    if (normalized > 180.0) {
        normalized -= 360.0
    }
    return normalized
}
