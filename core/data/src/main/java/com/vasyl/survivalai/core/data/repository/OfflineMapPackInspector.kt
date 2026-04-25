package com.vasyl.survivalai.core.data.repository

import android.util.Log
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.vasyl.survivalai.core.common.model.GeoBounds
import com.vasyl.survivalai.core.common.model.MapRuntimeCenter
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.OfflineMapCapabilities
import com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor
import com.vasyl.survivalai.core.common.model.PackSummary
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class OfflineMapPackInspector @Inject constructor() {
    fun inspect(pack: PackSummary): OfflineMapValidationDescriptor {
        val localPath = pack.localPath.trim()
        if (localPath.isBlank()) {
            return invalidDescriptor("Pack does not have a local storage path.")
        }
        val descriptor = inspectLocalTarget(File(localPath))
        if (descriptor.isRenderable) {
            Log.i(
                TAG,
                "Offline map validation passed for ${pack.id} (${pack.title}) with ${descriptor.validationWarnings.size} warning(s)",
            )
        }
        return descriptor
    }
}

internal fun inspectOfflineMapTarget(target: File): OfflineMapValidationDescriptor = inspectLocalTarget(target)

private fun inspectLocalTarget(target: File): OfflineMapValidationDescriptor {
    if (!target.exists()) {
        return invalidDescriptor("Pack files are missing from local storage.")
    }
    return when {
        target.isDirectory -> inspectDirectory(target)
        target.extension.equals("mbtiles", ignoreCase = true) -> invalidArchiveDescriptor(MapTileSourceType.MBTILES)
        target.extension.equals("pmtiles", ignoreCase = true) -> invalidArchiveDescriptor(MapTileSourceType.PMTILES)
        target.extension.equals("geojson", ignoreCase = true) -> inspectGeoJsonFile(target)
        target.extension.equals("json", ignoreCase = true) -> inspectJsonFile(target)
        else -> invalidDescriptor("Unsupported map package format for in-app rendering.")
    }
}

private fun inspectDirectory(directory: File): OfflineMapValidationDescriptor {
    val manifestFile = directory.walkTopDown()
        .firstOrNull { it.isFile && it.name.equals("manifest.json", ignoreCase = true) }
    val manifest = manifestFile?.readText()?.let(::parseJsonObject)
    val styleFile = resolveStyleFile(directory, manifest)
    val overlayFile = resolveGeoJsonFile(directory)
    val warnings = mutableListOf<String>()
    if (manifestFile == null) {
        warnings += "No manifest.json was found. Using inferred map metadata."
    }

    val bounds = manifest?.optJSONObject("bounds")?.toGeoBounds()
    val center = manifest?.optJSONObject("center")?.toRuntimeCenter()
    val minZoom = manifest?.optDoubleOrNull("minZoom")
    val maxZoom = manifest?.optDoubleOrNull("maxZoom")
    val tileSourceType = detectDirectorySourceType(directory, manifest, styleFile)

    if (styleFile != null) {
        return inspectStyleFile(
            styleFile = styleFile,
            tileSourceType = tileSourceType,
            bounds = bounds,
            center = center,
            minZoom = minZoom,
            maxZoom = maxZoom,
            warnings = warnings,
            overlayFile = overlayFile,
        )
    }

    if (overlayFile != null) {
        return inspectGeoJsonFile(
            file = overlayFile,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = bounds,
            center = center,
            minZoom = minZoom,
            maxZoom = maxZoom,
            warnings = warnings + "This pack renders as an offline overlay on top of the fallback base style.",
        )
    }

    return invalidDescriptor(
        "Map package did not contain a renderable GeoJSON overlay or MapLibre style pack.",
        warnings = warnings,
    )
}

private fun inspectJsonFile(file: File): OfflineMapValidationDescriptor {
    val content = runCatching { file.readText() }.getOrNull()
        ?: return invalidDescriptor("Map JSON must be a valid GeoJSON overlay or a MapLibre style pack.")
    val json = runCatching { JSONObject(content) }.getOrNull()
    return when {
        json != null && isMapStyleJsonObject(json) ->
            inspectStyleFile(
                styleFile = file,
                tileSourceType = MapTileSourceType.STYLE_BUNDLE,
            )
        isValidGeoJsonPayload(file) ->
            inspectGeoJsonFile(file)
        else ->
            invalidDescriptor("Map JSON must be a valid GeoJSON overlay or a MapLibre style pack.")
    }
}

private fun inspectGeoJsonFile(
    file: File,
    tileSourceType: MapTileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
    bounds: GeoBounds? = null,
    center: MapRuntimeCenter? = null,
    minZoom: Double? = null,
    maxZoom: Double? = null,
    warnings: List<String> = listOf("This pack renders as an offline overlay on top of the fallback base style."),
): OfflineMapValidationDescriptor {
    if (!isValidGeoJsonPayload(file)) {
        return invalidDescriptor("Map overlay is not valid GeoJSON.", warnings = warnings)
    }
    return OfflineMapValidationDescriptor(
        overlayPath = file.absolutePath,
        tileSourceType = tileSourceType,
        bounds = bounds,
        center = center,
        minZoom = minZoom,
        maxZoom = maxZoom,
        isRenderable = true,
        validationWarnings = warnings,
    )
}

private fun inspectStyleFile(
    styleFile: File,
    tileSourceType: MapTileSourceType,
    bounds: GeoBounds? = null,
    center: MapRuntimeCenter? = null,
    minZoom: Double? = null,
    maxZoom: Double? = null,
    warnings: List<String> = emptyList(),
    overlayFile: File? = null,
): OfflineMapValidationDescriptor {
    val styleJson = runCatching { JSONObject(styleFile.readText()) }.getOrNull()
        ?: return invalidDescriptor("The style file is not valid JSON.", warnings = warnings)
    if (!isMapStyleJsonObject(styleJson)) {
        return invalidDescriptor(
            "Map JSON must be a valid GeoJSON overlay or a MapLibre style pack.",
            warnings = warnings,
        )
    }

    val errors = mutableListOf<String>()
    val styleWarnings = mutableListOf<String>()
    val rootDirectory = styleFile.parentFile ?: styleFile.parentFile

    rewriteSpritePath(styleJson, rootDirectory, errors)
    rewritePath(styleJson, "glyphs", rootDirectory, errors, "glyphs")

    val sources = styleJson.optJSONObject("sources")
    if (sources == null || sources.length() == 0) {
        errors += "The style does not define any local sources."
    } else {
        val sourceNames = sources.keys()
        while (sourceNames.hasNext()) {
            val sourceName = sourceNames.next()
            val source = sources.optJSONObject(sourceName)
            if (source == null) {
                errors += "The $sourceName source is not a valid JSON object."
                continue
            }
            validateSource(sourceName, source, rootDirectory, errors)
        }
    }

    val layers = styleJson.optJSONArray("layers")
    if (layers == null || layers.length() == 0) {
        errors += "The style does not define any layers."
    }

    val overlayPath = overlayFile?.takeIf(File::exists)?.absolutePath
    if (overlayFile != null && overlayPath == null) {
        styleWarnings += "The inferred overlay payload could not be read."
    }

    if (errors.isNotEmpty()) {
        Log.w(TAG, "Offline map validation failed for ${styleFile.absolutePath}: ${errors.joinToString()}")
        return invalidDescriptor(
            error = errors.first(),
            errors = errors,
            warnings = warnings + styleWarnings,
        )
    }

    if (tileSourceType == MapTileSourceType.MBTILES || tileSourceType == MapTileSourceType.PMTILES) {
        return invalidArchiveDescriptor(tileSourceType, warnings = warnings + styleWarnings)
    }

    val capabilities = detectOfflineMapCapabilities(styleJson, tileSourceType)
    return OfflineMapValidationDescriptor(
        stylePath = styleFile.absolutePath,
        resolvedStyleJson = styleJson.toString(),
        overlayPath = overlayPath,
        tileSourceType = tileSourceType,
        bounds = bounds,
        center = center,
        minZoom = minZoom,
        maxZoom = maxZoom,
        isRenderable = true,
        validationWarnings = warnings + styleWarnings,
        capabilities = capabilities,
    )
}

private fun validateSource(
    sourceName: String,
    source: JSONObject,
    rootDirectory: File,
    errors: MutableList<String>,
) {
    val sourceType = source.optString("type").lowercase()
    when {
        source.has("tiles") -> rewriteTilesArray(source, rootDirectory, sourceName, errors)
        source.has("url") -> rewritePath(source, "url", rootDirectory, errors, "source:$sourceName")
        sourceType == "geojson" && source.has("data") -> {
            if (source.opt("data") is String) {
                rewritePath(source, "data", rootDirectory, errors, "source:$sourceName:data")
            }
        }
        sourceType == "geojson" && source.has("data").not() ->
            errors += "The $sourceName GeoJSON source does not define local data."
        sourceType in setOf("vector", "raster", "raster-dem") ->
            errors += "The $sourceName source does not define local tiles or a local URL."
    }
}

private fun rewriteTilesArray(
    source: JSONObject,
    rootDirectory: File,
    sourceName: String,
    errors: MutableList<String>,
) {
    val tiles = source.optJSONArray("tiles")
    if (tiles == null || tiles.length() == 0) {
        errors += "The $sourceName source does not define any local tile templates."
        return
    }
    val rewrittenTiles = JSONArray()
    for (index in 0 until tiles.length()) {
        val tile = tiles.optString(index)
        if (tile.isBlank()) {
            errors += "The $sourceName source contains an empty tile template."
            continue
        }
        rewrittenTiles.put(resolveLocalReference(tile, rootDirectory, errors, "source:$sourceName:tile"))
    }
    source.put("tiles", rewrittenTiles)
}

private fun rewriteSpritePath(
    styleJson: JSONObject,
    rootDirectory: File,
    errors: MutableList<String>,
) {
    val originalValue = styleJson.optString("sprite")
    if (originalValue.isBlank()) return
    styleJson.put("sprite", resolveSpriteReference(originalValue, rootDirectory, errors))
}

private fun rewritePath(
    target: JSONObject,
    key: String,
    rootDirectory: File,
    errors: MutableList<String>,
    label: String,
) {
    val originalValue = target.optString(key)
    if (originalValue.isBlank()) return
    target.put(key, resolveLocalReference(originalValue, rootDirectory, errors, label))
}

private fun resolveSpriteReference(
    originalValue: String,
    rootDirectory: File,
    errors: MutableList<String>,
): String {
    if (originalValue.startsWith("asset://") || originalValue.startsWith("file://")) {
        return originalValue
    }
    if (isRemoteReference(originalValue)) {
        errors += "The sprite reference points at a remote URL: $originalValue"
        return originalValue
    }
    if (hasUnsupportedScheme(originalValue)) {
        errors += "The sprite reference uses an unsupported URI scheme: $originalValue"
        return originalValue
    }

    val normalized = originalValue.removePrefix("./")
    val spriteBase = File(rootDirectory, normalized)
    val spriteJson = File(rootDirectory, "$normalized.json")
    val spritePng = File(rootDirectory, "$normalized.png")
    val spriteJson2x = File(rootDirectory, "${normalized}@2x.json")
    val spritePng2x = File(rootDirectory, "${normalized}@2x.png")
    val jsonPresent = spriteJson.exists() || spriteJson2x.exists()
    val pngPresent = spritePng.exists() || spritePng2x.exists()
    if (!spriteBase.exists() && (!jsonPresent || !pngPresent)) {
        errors += "The sprite reference could not be resolved locally: $originalValue"
        return originalValue
    }
    return spriteBase.toURI().toString()
}

private fun resolveLocalReference(
    originalValue: String,
    rootDirectory: File,
    errors: MutableList<String>,
    label: String,
): String {
    if (originalValue.startsWith("asset://")) {
        return originalValue
    }
    if (originalValue.startsWith("file://")) {
        val localFile = runCatching { File(java.net.URI(originalValue)) }.getOrNull()
        if (localFile == null || !localFile.exists()) {
            errors += "The $label reference could not be resolved locally: $originalValue"
        }
        return originalValue
    }
    if (isRemoteReference(originalValue)) {
        errors += "The $label reference still points at a remote URL: $originalValue"
        return originalValue
    }
    if (hasUnsupportedScheme(originalValue)) {
        errors += "The $label reference uses an unsupported URI scheme: $originalValue"
        return originalValue
    }

    val normalizedValue = originalValue.removePrefix("./")
    val templateStart = normalizedValue.indexOf('{').takeIf { it >= 0 } ?: Int.MAX_VALUE
    val queryStart = normalizedValue.indexOfAny(charArrayOf('?', '#')).takeIf { it >= 0 } ?: Int.MAX_VALUE
    val splitIndex = minOf(templateStart, queryStart)
    val staticPath = if (splitIndex == Int.MAX_VALUE) normalizedValue else normalizedValue.substring(0, splitIndex)
    val suffix = if (splitIndex == Int.MAX_VALUE) "" else normalizedValue.substring(splitIndex)
    val candidate = File(rootDirectory, staticPath)
    if (!candidate.exists()) {
        errors += "The $label reference could not be resolved locally: $originalValue"
        return originalValue
    }
    val baseUri = candidate.toURI().toString().let { uri ->
        if (candidate.isDirectory && suffix.isNotBlank() && uri.endsWith("/").not()) "$uri/" else uri
    }
    return if (suffix.isBlank()) {
        baseUri
    } else {
        baseUri + suffix.removePrefix("/")
    }
}

private fun resolveStyleFile(
    directory: File,
    manifest: JSONObject?,
): File? {
    val manifestStyle = manifest?.optString("style").orEmpty()
    if (manifestStyle.isNotBlank()) {
        val candidate = File(directory, manifestStyle)
        if (candidate.exists()) return candidate
    }
    return directory.walkTopDown().firstOrNull { file ->
        file.isFile && file.extension.equals("json", ignoreCase = true) && runCatching {
            isMapStyleJsonObject(JSONObject(file.readText()))
        }.getOrDefault(false)
    }
}

private fun resolveGeoJsonFile(directory: File): File? = directory.walkTopDown().firstOrNull { file ->
    file.isFile && when {
        file.extension.equals("geojson", ignoreCase = true) -> true
        file.extension.equals("json", ignoreCase = true) &&
            !file.name.equals("manifest.json", ignoreCase = true) &&
            !file.name.equals("style.json", ignoreCase = true) ->
            isValidGeoJsonPayload(file)
        else -> false
    }
}

private fun detectDirectorySourceType(
    directory: File,
    manifest: JSONObject?,
    styleFile: File?,
): MapTileSourceType {
    val format = manifest?.optString("format").orEmpty().lowercase()
    val tileArchive = manifest?.optString("tileArchive").orEmpty().lowercase()
    return when {
        tileArchive.endsWith(".mbtiles") || directory.walkTopDown().any { it.name.endsWith(".mbtiles", ignoreCase = true) } ->
            MapTileSourceType.MBTILES
        tileArchive.endsWith(".pmtiles") || directory.walkTopDown().any { it.name.endsWith(".pmtiles", ignoreCase = true) } ->
            MapTileSourceType.PMTILES
        format.contains("vector") -> MapTileSourceType.DIRECTORY_VECTOR
        format.contains("raster") -> MapTileSourceType.DIRECTORY_RASTER
        styleFile != null -> MapTileSourceType.STYLE_BUNDLE
        else -> MapTileSourceType.UNKNOWN
    }
}

private fun isMapStyleJsonObject(json: JSONObject): Boolean =
    json.has("version") && json.has("sources") && json.has("layers") &&
        json.optJSONObject("sources") != null &&
        json.optJSONArray("layers") != null

private fun detectOfflineMapCapabilities(
    styleJson: JSONObject,
    tileSourceType: MapTileSourceType,
): OfflineMapCapabilities {
    val sourceTokens = mutableListOf<String>()
    val sources = styleJson.optJSONObject("sources")
    if (sources != null) {
        val sourceNames = sources.keys()
        while (sourceNames.hasNext()) {
            val sourceName = sourceNames.next()
            val source = sources.optJSONObject(sourceName) ?: continue
            sourceTokens += sourceName
            sourceTokens += source.optString("type")
        }
    }

    val layerTokens = mutableListOf<String>()
    val layers = styleJson.optJSONArray("layers")
    if (layers != null) {
        for (index in 0 until layers.length()) {
            val layer = layers.optJSONObject(index) ?: continue
            layerTokens += layer.optString("id")
            layerTokens += layer.optString("type")
            layerTokens += layer.optString("source")
            layerTokens += layer.optString("source-layer")
        }
    }

    val allTokens = (sourceTokens + layerTokens).map { it.lowercase() }
    fun containsAny(vararg needles: String): Boolean = allTokens.any { token ->
        needles.any { needle -> token.contains(needle) }
    }
    val hasVectorTiles = sourceTokens.any { it.equals("vector", ignoreCase = true) } ||
        tileSourceType == MapTileSourceType.DIRECTORY_VECTOR
    val hasRasterTiles = sourceTokens.any { it.equals("raster", ignoreCase = true) } ||
        tileSourceType == MapTileSourceType.DIRECTORY_RASTER
    val hasTerrain = sourceTokens.any { it.equals("raster-dem", ignoreCase = true) } ||
        containsAny("terrain", "dem", "elevation")

    return OfflineMapCapabilities(
        hasVectorTiles = hasVectorTiles,
        hasRasterTiles = hasRasterTiles,
        hasArchiveTiles = tileSourceType == MapTileSourceType.MBTILES || tileSourceType == MapTileSourceType.PMTILES,
        hasTerrain = hasTerrain,
        hasHillshade = containsAny("hillshade"),
        hasContours = containsAny("contour"),
        hasLandcover = containsAny("landcover", "landuse"),
        hasWater = containsAny("water", "waterway"),
        hasRoads = containsAny("road", "street", "highway", "transportation"),
    )
}

private fun isValidGeoJsonPayload(file: File): Boolean = runCatching {
    file.reader().use { reader ->
        isGeoJsonObject(JsonReader(reader))
    }
}.getOrDefault(false)

private fun isGeoJsonObject(json: JSONObject): Boolean = when (json.optString("type")) {
    "FeatureCollection" -> json.optJSONArray("features") != null
    "Feature" -> json.has("geometry")
    "Point", "MultiPoint", "LineString", "MultiLineString", "Polygon", "MultiPolygon", "GeometryCollection" ->
        json.has("coordinates") || json.has("geometries")
    else -> json.has("features") || json.has("geometry")
}

private fun isGeoJsonObject(reader: JsonReader): Boolean {
    var type: String? = null
    var hasFeatures = false
    var hasGeometry = false
    var hasCoordinates = false
    var hasGeometries = false

    if (reader.peek() != JsonToken.BEGIN_OBJECT) return false
    reader.beginObject()
    while (reader.hasNext()) {
        when (reader.nextName()) {
            "type" -> type = if (reader.peek() == JsonToken.STRING) reader.nextString() else {
                reader.skipValue()
                null
            }

            "features" -> {
                hasFeatures = reader.peek() == JsonToken.BEGIN_ARRAY
                reader.skipValue()
            }

            "geometry" -> {
                hasGeometry = reader.peek() == JsonToken.BEGIN_OBJECT || reader.peek() == JsonToken.NULL
                reader.skipValue()
            }

            "coordinates" -> {
                hasCoordinates = reader.peek() == JsonToken.BEGIN_ARRAY
                reader.skipValue()
            }

            "geometries" -> {
                hasGeometries = reader.peek() == JsonToken.BEGIN_ARRAY
                reader.skipValue()
            }

            else -> reader.skipValue()
        }
    }
    reader.endObject()

    return when (type) {
        "FeatureCollection" -> hasFeatures
        "Feature" -> hasGeometry
        "Point", "MultiPoint", "LineString", "MultiLineString", "Polygon", "MultiPolygon" -> hasCoordinates
        "GeometryCollection" -> hasGeometries
        else -> hasFeatures || hasGeometry
    }
}

private fun parseJsonObject(content: String): JSONObject? = runCatching { JSONObject(content) }.getOrNull()

private fun JSONObject.optDoubleOrNull(name: String): Double? =
    if (has(name) && !isNull(name)) optDouble(name) else null

private fun JSONObject.toGeoBounds(): GeoBounds? {
    val north = optDoubleOrNull("north") ?: return null
    val south = optDoubleOrNull("south") ?: return null
    val east = optDoubleOrNull("east") ?: return null
    val west = optDoubleOrNull("west") ?: return null
    return GeoBounds(
        north = north,
        south = south,
        east = east,
        west = west,
    )
}

private fun JSONObject.toRuntimeCenter(): MapRuntimeCenter? {
    val lat = optDoubleOrNull("lat") ?: return null
    val lon = optDoubleOrNull("lon") ?: return null
    return MapRuntimeCenter(
        lat = lat,
        lon = lon,
        zoom = optDoubleOrNull("zoom"),
    )
}

private fun invalidDescriptor(
    error: String,
    errors: List<String> = listOf(error),
    warnings: List<String> = emptyList(),
    tileSourceType: MapTileSourceType = MapTileSourceType.UNKNOWN,
    capabilities: OfflineMapCapabilities = OfflineMapCapabilities(),
): OfflineMapValidationDescriptor = OfflineMapValidationDescriptor(
    tileSourceType = tileSourceType,
    isRenderable = false,
    validationErrors = errors,
    validationWarnings = warnings,
    capabilities = capabilities,
)

private fun invalidArchiveDescriptor(
    tileSourceType: MapTileSourceType,
    warnings: List<String> = emptyList(),
): OfflineMapValidationDescriptor = invalidDescriptor(
    error = "${tileSourceType.name} archives are not renderable until a MapLibre archive resource pipeline is available.",
    warnings = warnings,
    tileSourceType = tileSourceType,
    capabilities = OfflineMapCapabilities(hasArchiveTiles = true),
)

private fun isRemoteReference(value: String): Boolean =
    value.startsWith("http://") || value.startsWith("https://") || value.startsWith("mapbox://")

private fun hasUnsupportedScheme(value: String): Boolean =
    value.contains("://") && !value.startsWith("asset://") && !value.startsWith("file://") && !isRemoteReference(value)

private const val TAG = "OfflineMapInspector"
