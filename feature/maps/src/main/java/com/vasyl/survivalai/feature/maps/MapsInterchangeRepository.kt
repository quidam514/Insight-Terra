package com.vasyl.survivalai.feature.maps

import android.content.Context
import android.net.Uri
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.totalTrailDistanceMeters
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class ImportedMapPlace(
    val title: String,
    val note: String,
    val category: String = "",
    val latitude: Double,
    val longitude: Double,
    val capturedAtEpochMillis: Long? = null,
)

data class MapImportResult(
    val places: List<ImportedMapPlace>,
    val sourceLabel: String,
)

data class MapExportResult(
    val exportedCount: Int,
    val destinationLabel: String,
)

data class ImportedMapTrack(
    val title: String,
    val points: List<LocationSnapshot>,
    val category: String = "",
    val note: String = "",
)

data class MapTrackImportResult(
    val tracks: List<ImportedMapTrack>,
    val sourceLabel: String,
) {
    val primaryTrack: ImportedMapTrack?
        get() = tracks
            .filter { track -> track.points.isNotEmpty() }
            .maxWithOrNull(
                compareBy<ImportedMapTrack>(
                    { it.points.size },
                    { totalTrailDistanceMeters(it.points) },
                ),
            )

    val points: List<LocationSnapshot>
        get() = primaryTrack?.points.orEmpty()
}

interface MapsInterchangeRepository {
    suspend fun importPlaces(uri: Uri): MapImportResult

    suspend fun exportPlaces(uri: Uri, places: List<SavedLocationSummary>): MapExportResult

    suspend fun importTrack(uri: Uri): MapTrackImportResult

    suspend fun exportTrack(uri: Uri, points: List<LocationSnapshot>): MapExportResult
}

@Singleton
class DefaultMapsInterchangeRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : MapsInterchangeRepository {
    override suspend fun importPlaces(uri: Uri): MapImportResult = withContext(Dispatchers.IO) {
        val sourceLabel = uri.lastPathSegment ?: "selected file"
        val content = readInterchangeText(uri, sourceLabel)
        MapImportResult(
            places = parseImportedMapPlaces(
                fileName = sourceLabel,
                content = content,
            ),
            sourceLabel = sourceLabel,
        )
    }

    override suspend fun exportPlaces(
        uri: Uri,
        places: List<SavedLocationSummary>,
    ): MapExportResult = withContext(Dispatchers.IO) {
        val destinationLabel = uri.lastPathSegment ?: "selected destination"
        writeInterchangePayload(
            uri = uri,
            payload = resolvePlacesExportPayload(
                destinationLabel = destinationLabel,
                places = places,
            ),
        )
        MapExportResult(
            exportedCount = places.size,
            destinationLabel = destinationLabel,
        )
    }

    override suspend fun importTrack(uri: Uri): MapTrackImportResult = withContext(Dispatchers.IO) {
        val sourceLabel = uri.lastPathSegment ?: "selected file"
        val content = readInterchangeText(uri, sourceLabel)
        MapTrackImportResult(
            tracks = listOf(
                ImportedMapTrack(
                    title = "",
                    points = parseImportedTrackPoints(
                        fileName = sourceLabel,
                        content = content,
                    ),
                ),
            ),
            sourceLabel = sourceLabel,
        )
    }

    override suspend fun exportTrack(
        uri: Uri,
        points: List<LocationSnapshot>,
    ): MapExportResult = withContext(Dispatchers.IO) {
        val destinationLabel = uri.lastPathSegment ?: "selected destination"
        writeInterchangePayload(
            uri = uri,
            payload = resolveTrackExportPayload(
                destinationLabel = destinationLabel,
                points = points,
            ),
        )
        MapExportResult(
            exportedCount = points.size,
            destinationLabel = destinationLabel,
        )
    }

    private fun readInterchangeText(uri: Uri, sourceLabel: String): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            readBoundedInterchangeBytes(
                input = input,
                maxBytes = maxInterchangeImportBytes(sourceLabel),
            )
        }
            ?: error("Unable to read the selected file.")
        return if (sourceLabel.lowercase().endsWith(".kmz")) {
            extractKmzDocument(bytes)
                ?: error("The KMZ archive does not contain a readable KML document.")
        } else {
            bytes.toString(StandardCharsets.UTF_8)
        }
    }

    private fun resolvePlacesExportPayload(
        destinationLabel: String,
        places: List<SavedLocationSummary>,
    ): InterchangePayload {
        val normalizedLabel = destinationLabel.lowercase(Locale.US)
        return when {
            normalizedLabel.endsWith(".gpx") -> InterchangePayload.Text(buildSavedPlacesGpx(places))
            normalizedLabel.endsWith(".kml") -> InterchangePayload.Text(buildSavedPlacesKml(places))
            normalizedLabel.endsWith(".kmz") -> InterchangePayload.Binary(
                buildKmzArchive(
                    entryName = destinationLabel.substringBeforeLast('.').ifBlank { "doc" } + ".kml",
                    content = buildSavedPlacesKml(places),
                ),
            )

            else -> InterchangePayload.Text(buildSavedPlacesGeoJson(places))
        }
    }

    private fun resolveTrackExportPayload(
        destinationLabel: String,
        points: List<LocationSnapshot>,
    ): InterchangePayload {
        val normalizedLabel = destinationLabel.lowercase(Locale.US)
        return when {
            normalizedLabel.endsWith(".geojson") -> InterchangePayload.Text(buildBacktrackTrailGeoJson(points))
            normalizedLabel.endsWith(".kml") -> InterchangePayload.Text(buildBacktrackTrailKml(points))
            normalizedLabel.endsWith(".kmz") -> InterchangePayload.Binary(
                buildKmzArchive(
                    entryName = destinationLabel.substringBeforeLast('.').ifBlank { "doc" } + ".kml",
                    content = buildBacktrackTrailKml(points),
                ),
            )

            else -> InterchangePayload.Text(buildBacktrackTrailGpx(points))
        }
    }

    private fun writeInterchangePayload(uri: Uri, payload: InterchangePayload) {
        context.contentResolver.openOutputStream(uri)?.use { output ->
            when (payload) {
                is InterchangePayload.Binary -> output.write(payload.bytes)
                is InterchangePayload.Text -> output.write(payload.content.toByteArray(StandardCharsets.UTF_8))
            }
        } ?: error("Unable to write the export file.")
    }
}

private sealed interface InterchangePayload {
    data class Text(val content: String) : InterchangePayload

    data class Binary(val bytes: ByteArray) : InterchangePayload
}

internal fun parseImportedMapPlaces(
    fileName: String,
    content: String,
): List<ImportedMapPlace> {
    val normalizedName = fileName.lowercase()
    return when {
        normalizedName.endsWith(".geojson") || normalizedName.endsWith(".json") ->
            parseGeoJsonPlaces(content)
        normalizedName.endsWith(".gpx") ->
            parseGpxPlaces(content)
        normalizedName.endsWith(".kmz") ->
            parseKmlPlaces(content)
        normalizedName.endsWith(".kml") ->
            parseKmlPlaces(content)
        else -> parseByContent(content)
    }
}

internal fun buildSavedPlacesGeoJson(
    places: List<SavedLocationSummary>,
): String {
    val features = JSONArray()
    places.forEach { place ->
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put(
                    "geometry",
                    JSONObject().apply {
                        put("type", "Point")
                        put("coordinates", JSONArray().put(place.longitude).put(place.latitude))
                    },
                )
                put(
                    "properties",
                    JSONObject().apply {
                        put("title", place.title)
                        put("note", place.note)
                        put("category", place.category)
                        put("capturedAtEpochMillis", place.capturedAtEpochMillis)
                    },
                )
            },
        )
    }
    return JSONObject()
        .put("type", "FeatureCollection")
        .put("features", features)
        .toString(2)
}

internal fun buildSavedPlacesGpx(
    places: List<SavedLocationSummary>,
): String = buildString {
    appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    appendLine("""<gpx version="1.1" creator="Insight Terra">""")
    places.forEach { place ->
        appendLine("""  <wpt lat="${place.latitude}" lon="${place.longitude}">""")
        appendLine("    <name>${escapeXml(place.title)}</name>")
        place.note.takeIf(String::isNotBlank)?.let { appendLine("    <desc>${escapeXml(it)}</desc>") }
        place.category.takeIf(String::isNotBlank)?.let { appendLine("    <type>${escapeXml(it)}</type>") }
        appendLine("    <time>${formatTrackTimestamp(place.capturedAtEpochMillis)}</time>")
        appendLine("  </wpt>")
    }
    append("</gpx>")
}

internal fun buildSavedPlacesKml(
    places: List<SavedLocationSummary>,
): String = buildString {
    appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
    appendLine("  <Document>")
    appendLine("    <name>Insight Terra Places</name>")
    places.forEach { place ->
        appendLine("    <Placemark>")
        appendLine("      <name>${escapeXml(place.title)}</name>")
        place.note.takeIf(String::isNotBlank)?.let { appendLine("      <description>${escapeXml(it)}</description>") }
        if (place.category.isNotBlank()) {
            appendLine("      <ExtendedData>")
            appendLine("        <Data name=\"category\"><value>${escapeXml(place.category)}</value></Data>")
            appendLine("      </ExtendedData>")
        }
        appendLine("      <Point>")
        appendLine("        <coordinates>${place.longitude},${place.latitude},0</coordinates>")
        appendLine("      </Point>")
        appendLine("    </Placemark>")
    }
    appendLine("  </Document>")
    append("</kml>")
}

internal fun parseImportedTrackPoints(
    fileName: String,
    content: String,
): List<LocationSnapshot> {
    val normalizedName = fileName.lowercase()
    return when {
        normalizedName.endsWith(".geojson") || normalizedName.endsWith(".json") ->
            parseGeoJsonTrack(content)
        normalizedName.endsWith(".gpx") ->
            parseGpxTrack(content)
        normalizedName.endsWith(".kmz") ->
            parseKmlTrack(content)
        else -> parseTrackByContent(content)
    }
}

internal fun buildBacktrackTrailGpx(
    points: List<LocationSnapshot>,
): String = buildString {
    appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    appendLine("""<gpx version="1.1" creator="Insight Terra">""")
    appendLine("  <trk>")
    appendLine("    <name>Insight Terra Backtrack</name>")
    appendLine("    <trkseg>")
    points.forEach { point ->
        appendLine("""      <trkpt lat="${point.latitude}" lon="${point.longitude}">""")
        point.altitudeMeters?.let { appendLine("        <ele>$it</ele>") }
        appendLine("        <time>${formatTrackTimestamp(point.capturedAtEpochMillis)}</time>")
        appendLine("      </trkpt>")
    }
    appendLine("    </trkseg>")
    appendLine("  </trk>")
    append("</gpx>")
}

internal fun buildBacktrackTrailGeoJson(
    points: List<LocationSnapshot>,
): String {
    val coordinates = JSONArray()
    points.forEach { point ->
        coordinates.put(
            JSONArray().put(point.longitude).put(point.latitude).apply {
                point.altitudeMeters?.let(::put)
            },
        )
    }
    return JSONObject()
        .put("type", "FeatureCollection")
        .put(
            "features",
            JSONArray().put(
                JSONObject()
                    .put("type", "Feature")
                    .put(
                        "properties",
                        JSONObject().put("name", "Insight Terra Backtrack"),
                    )
                    .put(
                        "geometry",
                        JSONObject()
                            .put("type", "LineString")
                            .put("coordinates", coordinates),
                    ),
            ),
        )
        .toString(2)
}

internal fun buildBacktrackTrailKml(
    points: List<LocationSnapshot>,
): String = buildString {
    appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
    appendLine("  <Document>")
    appendLine("    <Placemark>")
    appendLine("      <name>Insight Terra Backtrack</name>")
    appendLine("      <LineString>")
    appendLine("        <coordinates>")
    points.forEach { point ->
        val altitude = point.altitudeMeters ?: 0.0
        appendLine("          ${point.longitude},${point.latitude},$altitude")
    }
    appendLine("        </coordinates>")
    appendLine("      </LineString>")
    appendLine("    </Placemark>")
    appendLine("  </Document>")
    append("</kml>")
}

private fun parseByContent(content: String): List<ImportedMapPlace> {
    val trimmed = content.trimStart()
    return when {
        trimmed.startsWith("{") || trimmed.startsWith("[") -> parseGeoJsonPlaces(content)
        trimmed.startsWith("<gpx", ignoreCase = true) || trimmed.contains("<gpx", ignoreCase = true) ->
            parseGpxPlaces(content)
        trimmed.startsWith("<kml", ignoreCase = true) || trimmed.contains("<kml", ignoreCase = true) ->
            parseKmlPlaces(content)
        else -> emptyList()
    }
}

private fun parseTrackByContent(content: String): List<LocationSnapshot> {
    val trimmed = content.trimStart()
    return when {
        trimmed.startsWith("{") || trimmed.startsWith("[") -> parseGeoJsonTrack(content)
        trimmed.startsWith("<gpx", ignoreCase = true) || trimmed.contains("<gpx", ignoreCase = true) ->
            parseGpxTrack(content)
        trimmed.startsWith("<kml", ignoreCase = true) || trimmed.contains("<kml", ignoreCase = true) ->
            parseKmlTrack(content)
        else -> emptyList()
    }
}

private fun parseGeoJsonPlaces(content: String): List<ImportedMapPlace> {
    val root = JSONObject(content)
    return when (root.optString("type")) {
        "FeatureCollection" -> root.optJSONArray("features")
            ?.let(::parseGeoJsonFeatureArray)
            .orEmpty()
        "Feature" -> parseGeoJsonFeature(root)?.let(::listOf).orEmpty()
        else -> emptyList()
    }
}

private fun parseGeoJsonFeatureArray(features: JSONArray): List<ImportedMapPlace> = buildList {
    for (index in 0 until features.length()) {
        parseGeoJsonFeature(features.optJSONObject(index))?.let(::add)
    }
}

private fun parseGeoJsonFeature(feature: JSONObject?): ImportedMapPlace? {
    val geometry = feature?.optJSONObject("geometry") ?: return null
    if (geometry.optString("type") != "Point") return null
    val coordinates = geometry.optJSONArray("coordinates") ?: return null
    val longitude = coordinates.optDouble(0)
    val latitude = coordinates.optDouble(1)
    val properties = feature.optJSONObject("properties")
    return ImportedMapPlace(
        title = properties?.optString("title")
            ?.takeIf(String::isNotBlank)
            ?: properties?.optString("name")
                ?.takeIf(String::isNotBlank)
            ?: "Imported place",
        note = properties?.optString("note").orEmpty(),
        category = properties?.optString("category")
            ?.takeIf(String::isNotBlank)
            ?: properties?.optString("collection")
                ?.takeIf(String::isNotBlank)
            ?: properties?.optString("folder")
                ?.takeIf(String::isNotBlank)
            .orEmpty(),
        latitude = latitude,
        longitude = longitude,
        capturedAtEpochMillis = properties?.optLong("capturedAtEpochMillis")
            ?.takeIf { it > 0L },
    )
}

private fun parseGpxPlaces(content: String): List<ImportedMapPlace> {
    val parser = buildXmlParser(content)
    val places = mutableListOf<ImportedMapPlace>()
    var currentLat: Double? = null
    var currentLon: Double? = null
    var currentName = ""
    var currentDesc = ""
    var currentType = ""
    var currentTag = ""
    var collectingPoint = false

    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        when (parser.eventType) {
            XmlPullParser.START_TAG -> {
                currentTag = parser.name
                if (currentTag in GPX_POINT_TAGS) {
                    collectingPoint = true
                    currentLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                    currentLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                    currentName = ""
                    currentDesc = ""
                    currentType = ""
                }
            }

            XmlPullParser.TEXT -> {
                if (!collectingPoint) {
                    parser.next()
                    continue
                }
                val text = parser.text.orEmpty().trim()
                if (text.isNotBlank()) {
                    when (currentTag) {
                        "name" -> currentName = text
                        "desc" -> currentDesc = text
                        "type" -> currentType = text
                    }
                }
            }

            XmlPullParser.END_TAG -> {
                if (parser.name in GPX_POINT_TAGS) {
                    val latitude = currentLat
                    val longitude = currentLon
                    if (latitude != null && longitude != null) {
                        places += ImportedMapPlace(
                            title = currentName.ifBlank { "Imported waypoint" },
                            note = currentDesc,
                            category = currentType,
                            latitude = latitude,
                            longitude = longitude,
                        )
                    }
                    collectingPoint = false
                }
                currentTag = ""
            }
        }
        parser.next()
    }

    return places
}

private fun parseKmlPlaces(content: String): List<ImportedMapPlace> {
    val parser = buildXmlParser(content)
    val places = mutableListOf<ImportedMapPlace>()
    var currentName = ""
    var currentDesc = ""
    var currentCoordinates = ""
    var currentTag = ""
    var inPlacemark = false

    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        when (parser.eventType) {
            XmlPullParser.START_TAG -> {
                currentTag = parser.name
                if (currentTag.equals("Placemark", ignoreCase = true)) {
                    inPlacemark = true
                    currentName = ""
                    currentDesc = ""
                    currentCoordinates = ""
                }
            }

            XmlPullParser.TEXT -> {
                if (!inPlacemark) {
                    parser.next()
                    continue
                }
                val text = parser.text.orEmpty().trim()
                if (text.isNotBlank()) {
                    when (currentTag) {
                        "name" -> currentName = text
                        "description" -> currentDesc = text
                        "coordinates" -> currentCoordinates = text
                    }
                }
            }

            XmlPullParser.END_TAG -> {
                if (parser.name.equals("Placemark", ignoreCase = true)) {
                    parseKmlCoordinates(currentCoordinates)?.let { (latitude, longitude) ->
                        places += ImportedMapPlace(
                            title = currentName.ifBlank { "Imported placemark" },
                            note = currentDesc,
                            latitude = latitude,
                            longitude = longitude,
                        )
                    }
                    inPlacemark = false
                }
                currentTag = ""
            }
        }
        parser.next()
    }

    return places
}

private fun parseKmlCoordinates(value: String): Pair<Double, Double>? {
    val parts = value.split(',').map(String::trim)
    if (parts.size < 2) return null
    val longitude = parts[0].toDoubleOrNull() ?: return null
    val latitude = parts[1].toDoubleOrNull() ?: return null
    return latitude to longitude
}

private fun parseKmlTrack(content: String): List<LocationSnapshot> {
    val parser = buildXmlParser(content)
    var currentTag = ""
    var currentCoordinates = ""

    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        when (parser.eventType) {
            XmlPullParser.START_TAG -> currentTag = parser.name
            XmlPullParser.TEXT -> {
                val text = parser.text.orEmpty().trim()
                if (currentTag == "coordinates" && text.isNotBlank()) {
                    currentCoordinates = text
                }
            }

            XmlPullParser.END_TAG -> {
                if (parser.name.equals("LineString", ignoreCase = true) && currentCoordinates.isNotBlank()) {
                    return parseKmlTrackCoordinates(currentCoordinates)
                }
                currentTag = ""
            }
        }
        parser.next()
    }

    return emptyList()
}

private fun parseKmlTrackCoordinates(value: String): List<LocationSnapshot> {
    val now = System.currentTimeMillis()
    return value
        .trim()
        .split(Regex("\\s+"))
        .mapIndexedNotNull { index, coordinate ->
            val parts = coordinate.split(',').map(String::trim)
            if (parts.size < 2) {
                null
            } else {
                val longitude = parts[0].toDoubleOrNull() ?: return@mapIndexedNotNull null
                val latitude = parts[1].toDoubleOrNull() ?: return@mapIndexedNotNull null
                LocationSnapshot(
                    latitude = latitude,
                    longitude = longitude,
                    accuracyMeters = null,
                    capturedAtEpochMillis = now + index * 1_000L,
                    altitudeMeters = parts.getOrNull(2)?.toDoubleOrNull(),
                )
            }
        }
}

private fun parseGeoJsonTrack(content: String): List<LocationSnapshot> {
    val root = JSONObject(content)
    val now = System.currentTimeMillis()
    return when (root.optString("type")) {
        "FeatureCollection" -> {
            val features = root.optJSONArray("features") ?: return emptyList()
            (0 until features.length()).asSequence()
                .mapNotNull { features.optJSONObject(it) }
                .mapNotNull { feature ->
                    parseGeoJsonLineString(
                        geometry = feature.optJSONObject("geometry"),
                        fallbackStartEpochMillis = now,
                    )
                }
                .firstOrNull()
                .orEmpty()
        }

        "Feature" -> parseGeoJsonLineString(
            geometry = root.optJSONObject("geometry"),
            fallbackStartEpochMillis = now,
        )

        else -> emptyList()
    }
}

private fun parseGeoJsonLineString(
    geometry: JSONObject?,
    fallbackStartEpochMillis: Long,
): List<LocationSnapshot> {
    if (geometry?.optString("type") != "LineString") return emptyList()
    val coordinates = geometry.optJSONArray("coordinates") ?: return emptyList()
    return buildList {
        for (index in 0 until coordinates.length()) {
            val coordinate = coordinates.optJSONArray(index) ?: continue
            val longitude = coordinate.optDouble(0)
            val latitude = coordinate.optDouble(1)
            val altitude = coordinate.takeIf { it.length() > 2 }?.optDouble(2)
            add(
                LocationSnapshot(
                    latitude = latitude,
                    longitude = longitude,
                    accuracyMeters = null,
                    capturedAtEpochMillis = fallbackStartEpochMillis + index * 1_000L,
                    altitudeMeters = altitude,
                ),
            )
        }
    }
}

private fun parseGpxTrack(content: String): List<LocationSnapshot> {
    val parser = buildXmlParser(content)
    val points = mutableListOf<LocationSnapshot>()
    var currentLat: Double? = null
    var currentLon: Double? = null
    var currentElevation: Double? = null
    var currentTime: Long? = null
    var currentTag = ""
    var collectingPoint = false
    var pointIndex = 0L
    val fallbackStart = System.currentTimeMillis()

    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        when (parser.eventType) {
            XmlPullParser.START_TAG -> {
                currentTag = parser.name
                if (currentTag == "trkpt") {
                    collectingPoint = true
                    currentLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                    currentLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                    currentElevation = null
                    currentTime = null
                }
            }

            XmlPullParser.TEXT -> {
                if (!collectingPoint) {
                    parser.next()
                    continue
                }
                val text = parser.text.orEmpty().trim()
                if (text.isNotBlank()) {
                    when (currentTag) {
                        "ele" -> currentElevation = text.toDoubleOrNull()
                        "time" -> currentTime = parseTrackTimestamp(text)
                    }
                }
            }

            XmlPullParser.END_TAG -> {
                if (parser.name == "trkpt") {
                    val latitude = currentLat
                    val longitude = currentLon
                    if (latitude != null && longitude != null) {
                        points += LocationSnapshot(
                            latitude = latitude,
                            longitude = longitude,
                            accuracyMeters = null,
                            capturedAtEpochMillis = currentTime ?: fallbackStart + pointIndex * 1_000L,
                            altitudeMeters = currentElevation,
                        )
                        pointIndex += 1
                    }
                    collectingPoint = false
                }
                currentTag = ""
            }
        }
        parser.next()
    }

    return points
}

private fun buildXmlParser(content: String): XmlPullParser {
    val factory = XmlPullParserFactory.newInstance()
    val parser = factory.newPullParser()
    parser.setInput(content.reader())
    return parser
}

private val GPX_POINT_TAGS = setOf("wpt", "rtept", "trkpt")

internal fun maxInterchangeImportBytes(sourceLabel: String): Long =
    if (sourceLabel.lowercase(Locale.US).endsWith(".kmz")) {
        MAX_KMZ_IMPORT_BYTES
    } else {
        MAX_TEXT_INTERCHANGE_IMPORT_BYTES
    }

internal fun readBoundedInterchangeBytes(
    input: InputStream,
    maxBytes: Long,
): ByteArray {
    require(maxBytes > 0L) { "maxBytes must be positive." }
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var totalBytes = 0L
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        totalBytes += read
        if (totalBytes > maxBytes) {
            error(
                "The selected file is too large. Maps imports support files up to " +
                    "${formatInterchangeLimit(maxBytes)}.",
            )
        }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

internal fun extractKmzDocument(
    bytes: ByteArray,
    maxExtractedBytes: Long = MAX_KMZ_EXTRACTED_KML_BYTES,
): String? {
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: return null
            if (!entry.isDirectory && entry.name.lowercase().endsWith(".kml")) {
                return readBoundedInterchangeBytes(zip, maxExtractedBytes).toString(StandardCharsets.UTF_8)
            }
        }
    }
}

private fun formatInterchangeLimit(maxBytes: Long): String =
    "${maxBytes / BYTES_PER_MIB} MB"

internal fun buildKmzArchive(
    entryName: String,
    content: String,
): ByteArray = ByteArrayOutputStream().use { output ->
    ZipOutputStream(output).use { zip ->
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }
    output.toByteArray()
}

private fun escapeXml(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&apos;")

private fun formatTrackTimestamp(epochMillis: Long): String = SimpleDateFormat(
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
    Locale.US,
).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}.format(Date(epochMillis))

private fun parseTrackTimestamp(value: String): Long? = runCatching {
    SimpleDateFormat(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        Locale.US,
    ).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.parse(value)?.time
}.getOrNull()

private const val BYTES_PER_MIB = 1024L * 1024L
private const val MAX_TEXT_INTERCHANGE_IMPORT_BYTES = 16L * BYTES_PER_MIB
private const val MAX_KMZ_IMPORT_BYTES = 32L * BYTES_PER_MIB
private const val MAX_KMZ_EXTRACTED_KML_BYTES = 16L * BYTES_PER_MIB
