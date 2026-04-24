package com.vasyl.survivalai.feature.maps

import com.google.gson.JsonObject
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.File
import java.nio.charset.StandardCharsets
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Geometry
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.MultiPoint
import org.maplibre.geojson.Point

internal fun extractSimplifiedGeoJsonPreview(
    file: File,
    fallbackLabel: String? = null,
): FeatureCollection? = runCatching {
    file.inputStream().buffered().reader(StandardCharsets.UTF_8).use { input ->
        JsonReader(input).use { reader ->
            reader.setStrictness(Strictness.LENIENT)
            parsePreviewGeoJson(reader, fallbackLabel)
        }
    }
}.getOrNull()

private fun parsePreviewGeoJson(
    reader: JsonReader,
    fallbackLabel: String?,
): FeatureCollection? {
    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
        reader.skipValue()
        return null
    }
    reader.beginObject()
    var rootType: String? = null
    var featureCollection: FeatureCollection? = null
    var geometry: Geometry? = null
    var properties: JsonObject? = null
    while (reader.hasNext()) {
        when (reader.nextName()) {
            "type" -> rootType = nextStringOrNull(reader)
            "features" -> {
                val features = parsePreviewFeatures(reader, fallbackLabel)
                featureCollection = FeatureCollection.fromFeatures(features)
            }
            "geometry" -> geometry = parsePreviewGeometry(reader)
            "properties" -> properties = parsePreviewProperties(reader, fallbackLabel)
            "coordinates" -> geometry = parsePreviewCoordinates(reader, rootType)
            else -> reader.skipValue()
        }
    }
    reader.endObject()
    return when (rootType) {
        "FeatureCollection" -> featureCollection
        "Feature" -> geometry?.let {
            FeatureCollection.fromFeatures(listOf(buildPreviewFeature(it, properties, fallbackLabel)))
        }
        "Point",
        "MultiPoint",
        "LineString",
        "MultiLineString",
        "Polygon",
        "MultiPolygon",
        -> geometry?.let {
            FeatureCollection.fromFeatures(listOf(buildPreviewFeature(it, properties, fallbackLabel)))
        }
        else -> null
    }
}

private fun parsePreviewFeatures(
    reader: JsonReader,
    fallbackLabel: String?,
): List<Feature> {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return emptyList()
    }
    if (reader.peek() != JsonToken.BEGIN_ARRAY) {
        reader.skipValue()
        return emptyList()
    }
    val features = mutableListOf<Feature>()
    reader.beginArray()
    while (reader.hasNext()) {
        parsePreviewFeature(reader, fallbackLabel)?.let { preview ->
            if (features.size < MAX_PREVIEW_FEATURES) {
                features += preview
            }
        }
    }
    reader.endArray()
    return features
}

private fun parsePreviewFeature(
    reader: JsonReader,
    fallbackLabel: String?,
): Feature? {
    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
        reader.skipValue()
        return null
    }
    reader.beginObject()
    var featureType: String? = null
    var geometry: Geometry? = null
    var properties: JsonObject? = null
    while (reader.hasNext()) {
        when (reader.nextName()) {
            "type" -> featureType = nextStringOrNull(reader)
            "geometry" -> geometry = parsePreviewGeometry(reader)
            "properties" -> properties = parsePreviewProperties(reader, fallbackLabel)
            else -> reader.skipValue()
        }
    }
    reader.endObject()
    if (featureType != null && featureType != "Feature") {
        return null
    }
    return geometry?.let { buildPreviewFeature(it, properties, fallbackLabel) }
}

private fun parsePreviewGeometry(reader: JsonReader): Geometry? {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return null
    }
    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
        reader.skipValue()
        return null
    }
    reader.beginObject()
    var geometryType: String? = null
    var geometry: Geometry? = null
    while (reader.hasNext()) {
        when (reader.nextName()) {
            "type" -> geometryType = nextStringOrNull(reader)
            "coordinates" -> geometry = parsePreviewCoordinates(reader, geometryType)
            else -> reader.skipValue()
        }
    }
    reader.endObject()
    return geometry
}

private fun parsePreviewCoordinates(
    reader: JsonReader,
    geometryType: String?,
): Geometry? = when (geometryType) {
    "Point" -> parsePreviewPoint(reader)
    "MultiPoint" -> parsePreviewMultiPoint(reader)
    "LineString" -> parsePreviewLineString(reader)
    "MultiLineString" -> parsePreviewMultiLineString(reader)
    "Polygon" -> parsePreviewPolygon(reader)
    "MultiPolygon" -> parsePreviewMultiPolygon(reader)
    else -> {
        reader.skipValue()
        null
    }
}

private fun parsePreviewProperties(
    reader: JsonReader,
    fallbackLabel: String?,
): JsonObject? {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return previewProperties(fallbackLabel)
    }
    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
        reader.skipValue()
        return previewProperties(fallbackLabel)
    }
    val properties = JsonObject()
    reader.beginObject()
    while (reader.hasNext()) {
        val name = reader.nextName()
        when (reader.peek()) {
            JsonToken.STRING -> {
                val value = reader.nextString()
                if (name in PREVIEW_PROPERTY_KEYS) {
                    properties.addProperty(name, value)
                }
            }
            JsonToken.NUMBER -> {
                val value = reader.nextDouble()
                if (name in PREVIEW_PROPERTY_KEYS) {
                    properties.addProperty(name, value)
                }
            }
            JsonToken.BOOLEAN -> {
                val value = reader.nextBoolean()
                if (name in PREVIEW_PROPERTY_KEYS) {
                    properties.addProperty(name, value)
                }
            }
            JsonToken.NULL -> reader.nextNull()
            else -> reader.skipValue()
        }
    }
    reader.endObject()
    val label = previewLabel(properties) ?: fallbackLabel
    if (!label.isNullOrBlank()) {
        if (!properties.has("name")) {
            properties.addProperty("name", label)
        }
        if (!properties.has("title")) {
            properties.addProperty("title", label)
        }
    }
    return properties.takeIf { it.size() > 0 }
}

private fun parsePreviewPoint(reader: JsonReader): Point? {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return null
    }
    if (reader.peek() != JsonToken.BEGIN_ARRAY) {
        reader.skipValue()
        return null
    }
    reader.beginArray()
    var lon: Double? = null
    var lat: Double? = null
    var index = 0
    while (reader.hasNext()) {
        val value = when (reader.peek()) {
            JsonToken.NUMBER,
            JsonToken.STRING,
            -> runCatching { reader.nextDouble() }.getOrNull()
            JsonToken.NULL -> {
                reader.nextNull()
                null
            }
            else -> {
                reader.skipValue()
                null
            }
        }
        when (index) {
            0 -> lon = value
            1 -> lat = value
        }
        index += 1
    }
    reader.endArray()
    return if (lon != null && lat != null) Point.fromLngLat(lon, lat) else null
}

private fun parsePreviewMultiPoint(reader: JsonReader): Geometry? {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return null
    }
    val sampler = PreviewPointSampler(MAX_MULTI_POINT_COORDINATES)
    reader.beginArray()
    while (reader.hasNext()) {
        parsePreviewPoint(reader)?.let(sampler::add)
    }
    reader.endArray()
    val points = sampler.finish(closed = false)
    return if (points.isNotEmpty()) MultiPoint.fromLngLats(points) else null
}

private fun parsePreviewLineString(reader: JsonReader): Geometry? {
    val points = parsePreviewPointList(
        reader = reader,
        maxPoints = MAX_LINE_STRING_POINTS,
        closed = false,
    )
    return if (points.size >= 2) LineString.fromLngLats(points) else null
}

private fun parsePreviewMultiLineString(reader: JsonReader): Geometry? {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return null
    }
    val lines = mutableListOf<List<Point>>()
    reader.beginArray()
    while (reader.hasNext()) {
        val line = parsePreviewPointList(
            reader = reader,
            maxPoints = MAX_LINE_STRING_POINTS,
            closed = false,
        )
        if (line.size >= 2 && lines.size < MAX_MULTI_LINE_STRINGS) {
            lines += line
        }
    }
    reader.endArray()
    return if (lines.isNotEmpty()) MultiLineString.fromLngLats(lines) else null
}

private fun parsePreviewPolygon(reader: JsonReader): Geometry? {
    val rings = parsePreviewRings(reader)
    val exterior = rings.firstOrNull().orEmpty()
    return if (exterior.size >= 4) LineString.fromLngLats(exterior) else null
}

private fun parsePreviewMultiPolygon(reader: JsonReader): Geometry? {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return null
    }
    val polygonCandidates = mutableListOf<PolygonPreviewCandidate>()
    reader.beginArray()
    while (reader.hasNext()) {
        val polygon = parsePreviewRings(reader)
        if (polygon.isNotEmpty()) {
            val area = polygonAreaEstimate(polygon)
            if (area > 0.0) {
                polygonCandidates += PolygonPreviewCandidate(
                    rings = polygon,
                    area = area,
                )
                if (polygonCandidates.size > MAX_MULTI_POLYGONS) {
                    val smallest = polygonCandidates.minByOrNull(PolygonPreviewCandidate::area)
                    if (smallest != null) {
                        polygonCandidates.remove(smallest)
                    }
                }
            }
        }
    }
    reader.endArray()
    val lines = polygonCandidates
        .sortedByDescending(PolygonPreviewCandidate::area)
        .mapNotNull { candidate ->
            candidate.rings.firstOrNull()?.takeIf { ring -> ring.size >= 4 }
        }
    return if (lines.isNotEmpty()) MultiLineString.fromLngLats(lines) else null
}

private fun parsePreviewRings(reader: JsonReader): List<List<Point>> {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return emptyList()
    }
    if (reader.peek() != JsonToken.BEGIN_ARRAY) {
        reader.skipValue()
        return emptyList()
    }
    val rings = mutableListOf<List<Point>>()
    reader.beginArray()
    while (reader.hasNext()) {
        val ring = parsePreviewPointList(
            reader = reader,
            maxPoints = if (rings.isEmpty()) MAX_OUTER_RING_POINTS else MAX_INNER_RING_POINTS,
            closed = true,
        )
        if (ring.size >= 4 && rings.size < MAX_POLYGON_RINGS) {
            rings += ring
        }
    }
    reader.endArray()
    return rings
}

private fun parsePreviewPointList(
    reader: JsonReader,
    maxPoints: Int,
    closed: Boolean,
): List<Point> {
    if (reader.peek() == JsonToken.NULL) {
        reader.nextNull()
        return emptyList()
    }
    if (reader.peek() != JsonToken.BEGIN_ARRAY) {
        reader.skipValue()
        return emptyList()
    }
    val sampler = PreviewPointSampler(maxPoints)
    reader.beginArray()
    while (reader.hasNext()) {
        parsePreviewPoint(reader)?.let(sampler::add)
    }
    reader.endArray()
    return sampler.finish(closed)
}

private fun buildPreviewFeature(
    geometry: Geometry,
    properties: JsonObject?,
    fallbackLabel: String?,
): Feature {
    val previewProperties = properties ?: previewProperties(fallbackLabel)
    return if (previewProperties == null || previewProperties.size() == 0) {
        Feature.fromGeometry(geometry)
    } else {
        Feature.fromGeometry(geometry, previewProperties)
    }
}

private fun previewProperties(fallbackLabel: String?): JsonObject? {
    if (fallbackLabel.isNullOrBlank()) return null
    return JsonObject().apply {
        addProperty("name", fallbackLabel)
        addProperty("title", fallbackLabel)
        addProperty("label", fallbackLabel)
    }
}

private fun previewLabel(properties: JsonObject): String? = sequenceOf(
    "name",
    "title",
    "label",
    "overlayTitle",
    "shapeName",
)
    .firstNotNullOfOrNull { key ->
        properties.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf(String::isNotBlank)
    }

private fun nextStringOrNull(reader: JsonReader): String? = when (reader.peek()) {
    JsonToken.STRING -> reader.nextString()
    JsonToken.NULL -> {
        reader.nextNull()
        null
    }
    else -> {
        reader.skipValue()
        null
    }
}

private fun sameCoordinate(first: Point, second: Point): Boolean =
    first.longitude() == second.longitude() && first.latitude() == second.latitude()

private fun polygonAreaEstimate(rings: List<List<Point>>): Double {
    val exterior = rings.firstOrNull().orEmpty()
    if (exterior.size < 4) return 0.0
    var doubledArea = 0.0
    for (index in 0 until exterior.lastIndex) {
        val start = exterior[index]
        val end = exterior[index + 1]
        doubledArea += (start.longitude() * end.latitude()) - (end.longitude() * start.latitude())
    }
    return kotlin.math.abs(doubledArea) / 2.0
}

private class PreviewPointSampler(
    private val maxPoints: Int,
) {
    private val sampled = mutableListOf<Point>()
    private var stride = 1
    private var seen = 0
    private var lastSeen: Point? = null

    fun add(point: Point) {
        seen += 1
        lastSeen = point
        if (sampled.isEmpty() || seen % stride == 0) {
            appendIfNew(point)
        }
        while (sampled.size > maxPoints) {
            stride *= 2
            val reduced = mutableListOf<Point>()
            sampled.forEachIndexed { index, candidate ->
                if (index == 0 || index == sampled.lastIndex || index % 2 == 0) {
                    if (reduced.lastOrNull()?.let { sameCoordinate(it, candidate) } != true) {
                        reduced += candidate
                    }
                }
            }
            sampled.clear()
            sampled += reduced
        }
    }

    fun finish(closed: Boolean): List<Point> {
        lastSeen?.let(::appendIfNew)
        if (closed && sampled.size >= 3) {
            val first = sampled.first()
            val last = sampled.last()
            if (!sameCoordinate(first, last)) {
                sampled += first
            }
        }
        return sampled.toList()
    }

    private fun appendIfNew(point: Point) {
        if (sampled.lastOrNull()?.let { sameCoordinate(it, point) } != true) {
            sampled += point
        }
    }
}

private val PREVIEW_PROPERTY_KEYS = setOf(
    "name",
    "title",
    "label",
    "overlayTitle",
    "shapeName",
    "shapeISO",
    "shapeType",
)

private const val MAX_PREVIEW_FEATURES = 8
private const val MAX_MULTI_POINT_COORDINATES = 256
private const val MAX_LINE_STRING_POINTS = 160
private const val MAX_MULTI_LINE_STRINGS = 8
private const val MAX_OUTER_RING_POINTS = 160
private const val MAX_INNER_RING_POINTS = 32
private const val MAX_POLYGON_RINGS = 4
private const val MAX_MULTI_POLYGONS = 8

private data class PolygonPreviewCandidate(
    val rings: List<List<Point>>,
    val area: Double,
)
