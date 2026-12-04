package com.vasyl.survivalai.core.data.repository

import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.vasyl.survivalai.core.common.model.GeoBounds
import com.vasyl.survivalai.core.common.model.MapRuntimeCenter
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.OfflineArchiveTiles
import com.vasyl.survivalai.core.common.model.OfflineMapCapabilities
import com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.isValidLatitude
import com.vasyl.survivalai.core.common.model.isValidLongitude
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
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

/**
 * Metadata shared by the style and archive inspection paths for one pack target.
 */
private data class MapPackInspectionInput(
    val tileSourceType: MapTileSourceType,
    val bounds: GeoBounds? = null,
    val center: MapRuntimeCenter? = null,
    val minZoom: Double? = null,
    val maxZoom: Double? = null,
    val warnings: List<String> = emptyList(),
    val overlayFile: File? = null,
)

/**
 * Links an archive file to the reserved tile URL template the runtime serves it under.
 */
private data class ArchiveTileContext(
    val file: File,
    val key: String,
    val template: String,
)

private fun archiveTileContext(archive: File): ArchiveTileContext {
    val key = OfflineArchiveTiles.sanitizeArchiveKey(archive.nameWithoutExtension)
    return ArchiveTileContext(
        file = archive,
        key = key,
        template = OfflineArchiveTiles.tileTemplate(key),
    )
}

private fun inspectLocalTarget(target: File): OfflineMapValidationDescriptor {
    if (!target.exists()) {
        return invalidDescriptor("Pack files are missing from local storage.")
    }
    return when {
        target.isDirectory -> inspectDirectory(target)
        target.extension.equals("mbtiles", ignoreCase = true) ->
            inspectArchiveFile(target, MapPackInspectionInput(tileSourceType = MapTileSourceType.MBTILES))
        target.extension.equals("pmtiles", ignoreCase = true) ->
            inspectArchiveFile(target, MapPackInspectionInput(tileSourceType = MapTileSourceType.PMTILES))
        target.extension.equals("geojson", ignoreCase = true) -> inspectGeoJsonFile(target)
        target.extension.equals("json", ignoreCase = true) -> inspectJsonFile(target)
        else -> invalidDescriptor("Unsupported map package format for in-app rendering.")
    }
}

private class DirectoryInspection(
    val styleFile: File?,
    val overlayFile: File?,
    val archive: File?,
    val input: MapPackInspectionInput,
)

private fun inspectDirectory(directory: File): OfflineMapValidationDescriptor {
    if (!directory.isDirectory) {
        return invalidDescriptor("Pack files are missing from local storage.")
    }
    val inspection = inspectDirectoryContents(directory)
    val input = inspection.input
    if (inspection.archive == null && input.tileSourceType.isArchiveType()) {
        return invalidArchiveDescriptor(
            input.tileSourceType,
            error = missingArchiveError(input.tileSourceType),
            warnings = input.warnings,
        )
    }
    return when {
        inspection.styleFile != null ->
            inspectStyleFile(
                styleFile = inspection.styleFile,
                input = input,
                archive = inspection.archive?.let(::archiveTileContext),
            )
        inspection.archive != null -> inspectArchiveFile(inspection.archive, input)
        inspection.overlayFile != null ->
            inspectGeoJsonFile(
                file = inspection.overlayFile,
                tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                bounds = input.bounds,
                center = input.center,
                minZoom = input.minZoom,
                maxZoom = input.maxZoom,
                warnings = input.warnings +
                    "This pack renders as an offline overlay on top of the fallback base style.",
            )
        else -> invalidDescriptor(
            "Map package did not contain a renderable GeoJSON overlay or MapLibre style pack.",
            warnings = input.warnings,
        )
    }
}

private fun inspectDirectoryContents(directory: File): DirectoryInspection {
    val manifestFile = findInDirectory(directory) {
        it.isFile && it.name.equals("manifest.json", ignoreCase = true)
    }
    val manifest = manifestFile?.readText()?.let(::parseJsonObject)
    val styleFile = resolveStyleFile(directory, manifest)
    val overlayFile = resolveGeoJsonFile(directory)
    val warnings = mutableListOf<String>()
    if (manifestFile == null) {
        warnings += "No manifest.json was found. Using inferred map metadata."
    }
    val tileSourceType = detectDirectorySourceType(directory, manifest, styleFile)
    return DirectoryInspection(
        styleFile = styleFile,
        overlayFile = overlayFile,
        archive = resolveArchiveFile(directory, manifest, tileSourceType),
        input = MapPackInspectionInput(
            tileSourceType = tileSourceType,
            bounds = manifest?.optJSONObject("bounds")?.toGeoBounds(),
            center = manifest?.optJSONObject("center")?.toRuntimeCenter(),
            minZoom = manifest?.optDoubleOrNull("minZoom"),
            maxZoom = manifest?.optDoubleOrNull("maxZoom"),
            warnings = warnings,
            overlayFile = overlayFile,
        ),
    )
}

private fun missingArchiveError(tileSourceType: MapTileSourceType): String =
    "The map package declares an ${tileSourceType.archiveLabel()} archive, " +
        "but the archive file is missing from local storage."

private fun inspectJsonFile(file: File): OfflineMapValidationDescriptor {
    val content = runCatching { file.readText() }.getOrNull()
        ?: return invalidDescriptor("Map JSON must be a valid GeoJSON overlay or a MapLibre style pack.")
    val json = runCatching { JSONObject(content) }.getOrNull()
    return when {
        json != null && isMapStyleJsonObject(json) ->
            inspectStyleFile(
                styleFile = file,
                input = MapPackInspectionInput(tileSourceType = MapTileSourceType.STYLE_BUNDLE),
                archive = null,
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

private fun inspectArchiveFile(
    archive: File,
    input: MapPackInspectionInput,
): OfflineMapValidationDescriptor {
    val archiveErrors = validateArchiveContainer(archive, input.tileSourceType)
    if (archiveErrors.isNotEmpty()) {
        Log.w(TAG, "Offline map archive validation failed for ${archive.absolutePath}: ${archiveErrors.joinToString()}")
        return invalidArchiveDescriptor(
            input.tileSourceType,
            error = archiveErrors.first(),
            errors = archiveErrors,
            warnings = input.warnings,
        )
    }

    val styleWarnings = mutableListOf<String>()
    appendArchivePayloadWarnings(archive, input.tileSourceType, styleWarnings)
    appendOverlayReadWarning(input.overlayFile, styleWarnings)
    val context = archiveTileContext(archive)
    val styleJson = buildArchiveStyleJson(context)
    return OfflineMapValidationDescriptor(
        resolvedStyleJson = styleJson.toString(),
        archivePath = archive.absolutePath,
        archiveTileTemplate = context.template,
        overlayPath = input.overlayFile?.takeIf(File::exists)?.absolutePath,
        tileSourceType = input.tileSourceType,
        bounds = input.bounds,
        center = input.center,
        minZoom = input.minZoom,
        maxZoom = input.maxZoom,
        isRenderable = true,
        validationWarnings = input.warnings + styleWarnings,
        capabilities = detectOfflineMapCapabilities(styleJson, input.tileSourceType),
    )
}

private fun buildArchiveStyleJson(context: ArchiveTileContext): JSONObject {
    val sourceId = "${context.key}-archive"
    return JSONObject().apply {
        put("version", STYLE_JSON_VERSION)
        put("name", context.file.nameWithoutExtension)
        put(
            "sources",
            JSONObject().put(
                sourceId,
                JSONObject()
                    .put("type", "raster")
                    .put("tiles", JSONArray().put(context.template))
                    .put("tileSize", RASTER_TILE_SIZE_PX),
            ),
        )
        put(
            "layers",
            JSONArray().put(
                JSONObject()
                    .put("id", sourceId)
                    .put("type", "raster")
                    .put("source", sourceId),
            ),
        )
    }
}

private fun appendArchivePayloadWarnings(
    archive: File,
    tileSourceType: MapTileSourceType,
    warnings: MutableList<String>,
) {
    if (archiveCarriesVectorTiles(archive, tileSourceType) != true) return
    warnings +=
        "The archive stores vector tiles, but the generated style renders a raster source. " +
            "Ship a style bundle beside the archive for a fully styled vector basemap."
}

private fun appendOverlayReadWarning(overlayFile: File?, warnings: MutableList<String>) {
    if (overlayFile != null && !overlayFile.exists()) {
        warnings += "The inferred overlay payload could not be read."
    }
}

private fun resolveArchiveFile(
    directory: File,
    manifest: JSONObject?,
    tileSourceType: MapTileSourceType,
): File? {
    val extension = when (tileSourceType) {
        MapTileSourceType.MBTILES -> "mbtiles"
        MapTileSourceType.PMTILES -> "pmtiles"
        else -> return null
    }
    val manifestArchive = manifest?.optString("tileArchive").orEmpty().trim()
    val manifestCandidate = manifestArchive
        .takeIf(String::isNotBlank)
        ?.let { File(directory, it.removePrefix("./")) }
    return manifestCandidate?.takeIf(File::isFile)
        ?: findInDirectory(directory) { file ->
            file.isFile && file.extension.equals(extension, ignoreCase = true)
        }
}

private fun validateArchiveContainer(
    archive: File,
    tileSourceType: MapTileSourceType,
): List<String> = when {
    !archive.isFile ->
        listOf("The ${tileSourceType.archiveLabel()} archive is missing from local storage.")
    else -> validateArchiveHeader(archive, tileSourceType)
}

private fun validateArchiveHeader(
    archive: File,
    tileSourceType: MapTileSourceType,
): List<String> {
    val header = readArchiveHeader(archive) ?: return listOf(
        "The ${tileSourceType.archiveLabel()} archive could not be read from local storage.",
    )
    return when (tileSourceType) {
        MapTileSourceType.MBTILES -> validateMbtilesHeader(header)
        MapTileSourceType.PMTILES -> validatePmtilesHeader(header)
        else -> emptyList()
    }
}

private fun readArchiveHeader(archive: File): ByteArray? = runCatching {
    archive.inputStream().buffered().use { input ->
        val bytes = ByteArray(ARCHIVE_HEADER_BYTES)
        var offset = 0
        while (offset < bytes.size) {
            val read = input.read(bytes, offset, bytes.size - offset)
            if (read < 0) break
            offset += read
        }
        bytes.copyOf(offset)
    }
}.getOrNull()

private fun validateMbtilesHeader(header: ByteArray): List<String> {
    val sqliteMagic = SQLITE_MAGIC.toByteArray(Charsets.US_ASCII)
    val validHeader = header.size >= sqliteMagic.size &&
        header.copyOfRange(0, sqliteMagic.size).contentEquals(sqliteMagic)
    return if (validHeader) {
        emptyList()
    } else {
        listOf("The MBTiles archive is not a valid SQLite database.")
    }
}

private fun validatePmtilesHeader(header: ByteArray): List<String> {
    val pmtilesMagic = PMTILES_MAGIC.toByteArray(Charsets.US_ASCII)
    val validContainer = header.size > pmtilesMagic.size &&
        header.copyOfRange(0, pmtilesMagic.size).contentEquals(pmtilesMagic)
    return when {
        !validContainer -> listOf("The PMTiles archive does not use the PMTiles container format.")
        header[pmtilesMagic.size].toInt() != PMTILES_VERSION_3 -> listOf("The PMTiles archive must use version 3.")
        else -> emptyList()
    }
}

private fun archiveCarriesVectorTiles(
    archive: File,
    tileSourceType: MapTileSourceType,
): Boolean? = runCatching {
    when (tileSourceType) {
        MapTileSourceType.MBTILES -> {
            val database = SQLiteDatabase.openDatabase(archive.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            database.use { db ->
                if (!db.hasTable("metadata")) return@runCatching null
                db.rawQuery(
                    "SELECT value FROM metadata WHERE name = 'format' LIMIT 1",
                    emptyArray(),
                ).use { cursor ->
                    val format = if (cursor.moveToFirst()) cursor.getString(0) else null
                    format?.trim()?.lowercase() == "pbf"
                }
            }
        }
        MapTileSourceType.PMTILES -> {
            RandomAccessFile(archive, "r").use { input ->
                input.seek(PMTILES_TILE_TYPE_OFFSET)
                input.read().let { tileType -> tileType == PMTILES_TILE_TYPE_VECTOR }
            }
        }
        else -> null
    }
}.getOrNull()

private fun SQLiteDatabase.hasTable(tableName: String): Boolean = rawQuery(
    "SELECT name FROM sqlite_master WHERE type='table' AND name=?",
    arrayOf(tableName),
).use { cursor ->
    cursor.moveToFirst()
}

private fun MapTileSourceType.isArchiveType(): Boolean =
    this == MapTileSourceType.MBTILES || this == MapTileSourceType.PMTILES

private fun inspectStyleFile(
    styleFile: File,
    input: MapPackInspectionInput,
    archive: ArchiveTileContext?,
): OfflineMapValidationDescriptor {
    val styleJson = runCatching { JSONObject(styleFile.readText()) }.getOrNull()
    val errors = mutableListOf<String>()
    val styleWarnings = mutableListOf<String>()
    val resolution = TileReferenceResolution(
        rootDirectory = styleFile.absoluteFile.parentFile ?: File("."),
        errors = errors,
        warnings = styleWarnings,
        archive = archive,
    )
    if (styleJson != null && isMapStyleJsonObject(styleJson)) {
        collectStyleValidationIssues(styleJson, input.tileSourceType, resolution)
    }
    appendOverlayReadWarning(input.overlayFile, styleWarnings)

    val combinedWarnings = input.warnings + styleWarnings
    return when {
        styleJson == null ->
            invalidDescriptor("The style file is not valid JSON.", warnings = input.warnings)
        !isMapStyleJsonObject(styleJson) ->
            invalidDescriptor(
                "Map JSON must be a valid GeoJSON overlay or a MapLibre style pack.",
                warnings = input.warnings,
            )
        errors.isNotEmpty() -> {
            Log.w(TAG, "Offline map validation failed for ${styleFile.absolutePath}: ${errors.joinToString()}")
            invalidDescriptor(
                error = errors.first(),
                errors = errors,
                warnings = combinedWarnings,
                tileSourceType = input.tileSourceType,
                capabilities = detectOfflineMapCapabilities(styleJson, input.tileSourceType),
            )
        }
        else -> OfflineMapValidationDescriptor(
            stylePath = styleFile.absolutePath,
            resolvedStyleJson = styleJson.toString(),
            archivePath = archive?.file?.absolutePath,
            archiveTileTemplate = archive?.template,
            overlayPath = input.overlayFile?.takeIf(File::exists)?.absolutePath,
            tileSourceType = input.tileSourceType,
            bounds = input.bounds,
            center = input.center,
            minZoom = input.minZoom,
            maxZoom = input.maxZoom,
            isRenderable = true,
            validationWarnings = combinedWarnings,
            capabilities = detectOfflineMapCapabilities(styleJson, input.tileSourceType),
        )
    }
}

private fun collectStyleValidationIssues(
    styleJson: JSONObject,
    tileSourceType: MapTileSourceType,
    resolution: TileReferenceResolution,
) {
    val archive = resolution.archive
    if (archive != null) {
        resolution.errors += validateArchiveContainer(archive.file, tileSourceType)
    }
    rewriteSpritePath(styleJson, resolution.rootDirectory, resolution.errors)
    rewritePath(styleJson, "glyphs", resolution.rootDirectory, resolution.errors, "glyphs")
    collectSourceIssues(styleJson, resolution)
    val layers = styleJson.optJSONArray("layers")
    if (layers == null || layers.length() == 0) {
        resolution.errors += "The style does not define any layers."
    }
}

private fun collectSourceIssues(
    styleJson: JSONObject,
    resolution: TileReferenceResolution,
) {
    val sources = styleJson.optJSONObject("sources")
    if (sources == null || sources.length() == 0) {
        resolution.errors += "The style does not define any local sources."
        return
    }
    val sourceNames = sources.keys()
    while (sourceNames.hasNext()) {
        val sourceName = sourceNames.next()
        val source = sources.optJSONObject(sourceName)
        if (source == null) {
            resolution.errors += "The $sourceName source is not a valid JSON object."
            continue
        }
        validateSource(sourceName, source, resolution)
    }
}

private class TileReferenceResolution(
    val rootDirectory: File,
    val errors: MutableList<String>,
    val warnings: MutableList<String>,
    val archive: ArchiveTileContext? = null,
)

private fun validateSource(
    sourceName: String,
    source: JSONObject,
    resolution: TileReferenceResolution,
) {
    val sourceType = source.optString("type").lowercase()
    when {
        source.has("tiles") -> rewriteTilesArray(source, sourceName, resolution)
        source.has("url") ->
            rewritePath(source, "url", resolution.rootDirectory, resolution.errors, "source:$sourceName")
        sourceType == "geojson" && source.has("data") -> {
            if (source.opt("data") is String) {
                rewritePath(source, "data", resolution.rootDirectory, resolution.errors, "source:$sourceName:data")
            }
        }
        sourceType == "geojson" && source.has("data").not() ->
            resolution.errors += "The $sourceName GeoJSON source does not define local data."
        sourceType in setOf("vector", "raster", "raster-dem") ->
            resolution.errors += "The $sourceName source does not define local tiles or a local URL."
    }
}

private fun rewriteTilesArray(
    source: JSONObject,
    sourceName: String,
    resolution: TileReferenceResolution,
) {
    val tiles = source.optJSONArray("tiles")
    if (tiles == null || tiles.length() == 0) {
        resolution.errors += "The $sourceName source does not define any local tile templates."
        return
    }
    val rewrittenTiles = JSONArray()
    for (index in 0 until tiles.length()) {
        val tile = tiles.optString(index)
        if (tile.isBlank()) {
            resolution.errors += "The $sourceName source contains an empty tile template."
            continue
        }
        rewrittenTiles.put(resolveTileReference(tile, "source:$sourceName:tile", resolution))
    }
    source.put("tiles", rewrittenTiles)
}

private fun resolveTileReference(
    tile: String,
    label: String,
    resolution: TileReferenceResolution,
): String {
    val archive = resolution.archive
    if (archive != null) {
        val referencesArchive = staticReferencePath(tile).equals(archive.file.name, ignoreCase = true)
        val resolvesLocally = isLocalOrRemoteResolved(tile, resolution.rootDirectory)
        if (referencesArchive || !resolvesLocally) {
            resolution.warnings +=
                "The tile template $tile is served by the offline ${archive.file.extension.uppercase()} archive."
            return archive.template
        }
    }
    return resolveLocalReference(tile, resolution.rootDirectory, resolution.errors, label)
}

private fun staticReferencePath(reference: String): String {
    val normalized = reference.removePrefix("./").removePrefix("/")
    val templateStart = normalized.indexOf('{').takeIf { it >= 0 } ?: Int.MAX_VALUE
    val queryStart = normalized.indexOfAny(charArrayOf('?', '#')).takeIf { it >= 0 } ?: Int.MAX_VALUE
    val splitIndex = minOf(templateStart, queryStart)
    val staticPath = if (splitIndex == Int.MAX_VALUE) normalized else normalized.substring(0, splitIndex)
    return staticPath.trimEnd('/')
}

private fun isLocalOrRemoteResolved(reference: String, rootDirectory: File): Boolean =
    reference.startsWith("asset://") ||
        reference.startsWith("file://") ||
        isRemoteReference(reference) ||
        File(rootDirectory, staticReferencePath(reference)).exists()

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
    return findInDirectory(directory) { file ->
        file.isFile && file.extension.equals("json", ignoreCase = true) && runCatching {
            isMapStyleJsonObject(JSONObject(file.readText()))
        }.getOrDefault(false)
    }
}

private fun resolveGeoJsonFile(directory: File): File? = findInDirectory(directory) { file ->
    file.isFile && when {
        file.extension.equals("geojson", ignoreCase = true) -> isValidGeoJsonPayload(file)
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
        tileArchive.endsWith(".mbtiles") || directoryContains(directory) {
            it.name.endsWith(".mbtiles", ignoreCase = true)
        } ->
            MapTileSourceType.MBTILES
        tileArchive.endsWith(".pmtiles") || directoryContains(directory) {
            it.name.endsWith(".pmtiles", ignoreCase = true)
        } ->
            MapTileSourceType.PMTILES
        format.contains("vector") -> MapTileSourceType.DIRECTORY_VECTOR
        format.contains("raster") -> MapTileSourceType.DIRECTORY_RASTER
        styleFile != null -> MapTileSourceType.STYLE_BUNDLE
        else -> MapTileSourceType.UNKNOWN
    }
}

private fun findInDirectory(
    directory: File,
    predicate: (File) -> Boolean,
): File? {
    if (!directory.isDirectory) return null
    return runCatching {
        directory.walkTopDown().firstOrNull(predicate)
    }.getOrNull()
}

private fun directoryContains(
    directory: File,
    predicate: (File) -> Boolean,
): Boolean {
    if (!directory.isDirectory) return false
    return runCatching {
        directory.walkTopDown().any(predicate)
    }.getOrDefault(false)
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
    file.inputStream().buffered().reader(StandardCharsets.UTF_8).use { input ->
        JsonReader(input).use { reader ->
            reader.setStrictness(Strictness.LENIENT)
            readGeoJsonObject(reader)
        }
    }
}.getOrDefault(false)

private fun readGeoJsonObject(reader: JsonReader): Boolean {
    if (reader.peek() != JsonToken.BEGIN_OBJECT) {
        reader.skipValue()
        return false
    }
    reader.beginObject()
    var geoJsonType: String? = null
    var featuresValid: Boolean? = null
    var geometrySeen = false
    var geometryValid: Boolean? = null
    var coordinatesValid: Boolean? = null
    var geometriesValid: Boolean? = null
    while (reader.hasNext()) {
        when (reader.nextName()) {
            "type" -> geoJsonType = reader.nextStringOrNull()
            "features" -> featuresValid = reader.readFeatureArray()
            "geometry" -> {
                geometrySeen = true
                geometryValid = reader.readNullableGeometryObject()
            }
            "coordinates" -> coordinatesValid = reader.readCoordinates(geoJsonType)
            "geometries" -> geometriesValid = reader.readGeometryArray()
            else -> reader.skipValue()
        }
    }
    reader.endObject()
    return when (geoJsonType) {
        "FeatureCollection" -> featuresValid == true
        "Feature" -> geometrySeen && geometryValid == true
        "Point" -> coordinatesValid == true
        "MultiPoint", "LineString" -> coordinatesValid == true
        "MultiLineString", "Polygon" -> coordinatesValid == true
        "MultiPolygon" -> coordinatesValid == true
        "GeometryCollection" -> geometriesValid == true
        else -> featuresValid == true || geometryValid == true
    }
}

private fun JsonReader.readFeatureArray(): Boolean {
    if (peek() != JsonToken.BEGIN_ARRAY) {
        skipValue()
        return false
    }
    beginArray()
    while (hasNext()) {
        if (!readGeoJsonObject(this)) {
            endArray()
            return false
        }
    }
    endArray()
    return true
}

private fun JsonReader.readNullableGeometryObject(): Boolean = when (peek()) {
    JsonToken.NULL -> {
        nextNull()
        true
    }
    JsonToken.BEGIN_OBJECT -> readGeoJsonObject(this)
    else -> {
        skipValue()
        false
    }
}

private fun JsonReader.readGeometryArray(): Boolean {
    if (peek() != JsonToken.BEGIN_ARRAY) {
        skipValue()
        return false
    }
    beginArray()
    while (hasNext()) {
        if (!readGeoJsonObject(this)) {
            endArray()
            return false
        }
    }
    endArray()
    return true
}

private fun JsonReader.readCoordinates(geoJsonType: String?): Boolean = when (geoJsonType) {
    "Point" -> readPosition()
    "MultiPoint", "LineString" -> readPositionArray()
    "MultiLineString", "Polygon" -> readNestedPositionArray(depth = 1)
    "MultiPolygon" -> readNestedPositionArray(depth = 2)
    else -> {
        skipValue()
        false
    }
}

private fun JsonReader.readNestedPositionArray(depth: Int): Boolean {
    if (depth == 0) return readPositionArray()
    if (peek() != JsonToken.BEGIN_ARRAY) {
        skipValue()
        return false
    }
    var nestedCount = 0
    beginArray()
    while (hasNext()) {
        if (!readNestedPositionArray(depth - 1)) {
            endArray()
            return false
        }
        nestedCount += 1
    }
    endArray()
    return nestedCount > 0
}

private fun JsonReader.readPositionArray(): Boolean {
    if (peek() != JsonToken.BEGIN_ARRAY) {
        skipValue()
        return false
    }
    var positionCount = 0
    beginArray()
    while (hasNext()) {
        if (!readPosition()) {
            endArray()
            return false
        }
        positionCount += 1
    }
    endArray()
    return positionCount > 0
}

private fun JsonReader.readPosition(): Boolean {
    if (peek() != JsonToken.BEGIN_ARRAY) {
        skipValue()
        return false
    }
    var longitude: Double? = null
    var latitude: Double? = null
    var altitude: Double? = null
    var coordinateIndex = 0
    beginArray()
    while (hasNext()) {
        val coordinate = nextFiniteDoubleOrNull()
        when (coordinateIndex) {
            0 -> longitude = coordinate
            1 -> latitude = coordinate
            2 -> altitude = coordinate
        }
        coordinateIndex += 1
    }
    endArray()
    return longitude?.let(::isValidLongitude) == true &&
        latitude?.let(::isValidLatitude) == true &&
        (coordinateIndex < 3 || altitude != null)
}

private fun JsonReader.nextFiniteDoubleOrNull(): Double? = when (peek()) {
    JsonToken.NUMBER,
    JsonToken.STRING,
    -> runCatching { nextDouble() }.getOrNull()?.takeIf(Double::isFinite)
    JsonToken.NULL -> {
        nextNull()
        null
    }
    else -> {
        skipValue()
        null
    }
}

private fun JsonReader.nextStringOrNull(): String? = when (peek()) {
    JsonToken.STRING -> nextString()
    JsonToken.NULL -> {
        nextNull()
        null
    }
    else -> {
        skipValue()
        null
    }
}

private fun parseJsonObject(content: String): JSONObject? = runCatching { JSONObject(content) }.getOrNull()

private fun JSONObject.optDoubleOrNull(name: String): Double? =
    if (has(name) && !isNull(name)) optDouble(name).takeIf(Double::isFinite) else null

private fun JSONObject.toGeoBounds(): GeoBounds? {
    val north = optDoubleOrNull("north") ?: return null
    val south = optDoubleOrNull("south") ?: return null
    val east = optDoubleOrNull("east") ?: return null
    val west = optDoubleOrNull("west") ?: return null
    if (!isValidLatitude(north) || !isValidLatitude(south)) return null
    if (!isValidLongitude(east) || !isValidLongitude(west)) return null
    if (north < south) return null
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
    if (!isValidLatitude(lat) || !isValidLongitude(lon)) return null
    val zoom = optDoubleOrNull("zoom")?.takeIf { it >= 0.0 }
    return MapRuntimeCenter(
        lat = lat,
        lon = lon,
        zoom = zoom,
    )
}

private fun hasValidGeoJsonCoordinates(json: JSONObject): Boolean = when (json.optString("type")) {
    "FeatureCollection" -> json.optJSONArray("features")?.allObjects(::hasValidGeoJsonCoordinates) == true
    "Feature" -> json.optJSONObject("geometry")?.let(::hasValidGeoJsonCoordinates) ?: json.isNull("geometry")
    "Point" -> json.optJSONArray("coordinates")?.isPosition() == true
    "MultiPoint", "LineString" -> json.optJSONArray("coordinates")?.allPositions() == true
    "MultiLineString", "Polygon" -> json.optJSONArray("coordinates")?.allNestedPositionArrays(depth = 1) == true
    "MultiPolygon" -> json.optJSONArray("coordinates")?.allNestedPositionArrays(depth = 2) == true
    "GeometryCollection" -> json.optJSONArray("geometries")?.allObjects(::hasValidGeoJsonCoordinates) == true
    else -> false
}

private fun JSONArray.allObjects(predicate: (JSONObject) -> Boolean): Boolean {
    if (length() == 0) return true
    for (index in 0 until length()) {
        val item = optJSONObject(index) ?: return false
        if (!predicate(item)) return false
    }
    return true
}

private fun JSONArray.allPositions(): Boolean {
    if (length() == 0) return false
    for (index in 0 until length()) {
        val position = optJSONArray(index) ?: return false
        if (!position.isPosition()) return false
    }
    return true
}

private fun JSONArray.allNestedPositionArrays(depth: Int): Boolean {
    if (depth == 0) return allPositions()
    if (length() == 0) return false
    for (index in 0 until length()) {
        val nested = optJSONArray(index) ?: return false
        if (!nested.allNestedPositionArrays(depth - 1)) return false
    }
    return true
}

private fun JSONArray.isPosition(): Boolean {
    if (length() < 2) return false
    val longitude = opt(0).asFiniteDoubleOrNull() ?: return false
    val latitude = opt(1).asFiniteDoubleOrNull() ?: return false
    val altitude = opt(2)?.asFiniteDoubleOrNull()
    return isValidLongitude(longitude) && isValidLatitude(latitude) && (length() < 3 || altitude != null)
}

private fun Any?.asFiniteDoubleOrNull(): Double? = (this as? Number)?.toDouble()?.takeIf(Double::isFinite)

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
    error: String = "${tileSourceType.archiveLabel()} archive could not be validated for offline rendering.",
    errors: List<String> = listOf(error),
    warnings: List<String> = emptyList(),
): OfflineMapValidationDescriptor = invalidDescriptor(
    error = error,
    errors = errors,
    warnings = warnings,
    tileSourceType = tileSourceType,
    capabilities = OfflineMapCapabilities(hasArchiveTiles = true),
)

private fun isRemoteReference(value: String): Boolean =
    value.startsWith("http://") || value.startsWith("https://") || value.startsWith("mapbox://")

private fun hasUnsupportedScheme(value: String): Boolean =
    value.contains("://") && !value.startsWith("asset://") && !value.startsWith("file://") && !isRemoteReference(value)

private fun MapTileSourceType.archiveLabel(): String = when (this) {
    MapTileSourceType.MBTILES -> "MBTiles"
    MapTileSourceType.PMTILES -> "PMTiles"
    else -> name
}

private const val TAG = "OfflineMapInspector"
private const val STYLE_JSON_VERSION = 8
private const val RASTER_TILE_SIZE_PX = 256
private const val ARCHIVE_HEADER_BYTES = 127
private const val SQLITE_MAGIC = "SQLite format 3\u0000"
private const val PMTILES_MAGIC = "PMTiles"
private const val PMTILES_VERSION_3 = 3
private const val PMTILES_TILE_TYPE_OFFSET = 99L
private const val PMTILES_TILE_TYPE_VECTOR = 1
