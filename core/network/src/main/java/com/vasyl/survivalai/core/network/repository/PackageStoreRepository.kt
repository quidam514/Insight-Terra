package com.vasyl.survivalai.core.network.repository

import android.content.Context
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.vasyl.survivalai.core.common.model.PackDownloadPart
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.KnowledgeVaultSourceOptionSummary
import com.vasyl.survivalai.core.network.BuildConfig
import com.vasyl.survivalai.core.network.api.PackService
import com.vasyl.survivalai.core.network.model.KnowledgeVaultSourceOptionDto
import com.vasyl.survivalai.core.network.model.MapSourceOptionDto
import com.vasyl.survivalai.core.network.model.PackDownloadPartDto
import com.vasyl.survivalai.core.network.model.PackManifestDto
import com.vasyl.survivalai.core.network.model.PackDownloadUrlRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.Reader
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.stream.JsonReader
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import kotlinx.coroutines.CancellationException

enum class PackageStoreSourceMode(val label: String) {
    LiveRemote("Live Remote"),
    EmbeddedConfigured("Embedded Fallback"),
    EmbeddedRecovered("Recovered Fallback"),
}

enum class PackageStoreFallbackScope(val label: String) {
    Catalog("catalog"),
    MapSourceOptions("map source options"),
    KnowledgeVaultSourceOptions("knowledge source options"),
}

data class PackageStoreSourceStatus(
    val mode: PackageStoreSourceMode,
    val configuredBaseUrl: String,
    val operatorSummary: String,
    val detail: String,
    val fallbackScopes: Set<PackageStoreFallbackScope> = emptySet(),
)

@Singleton
class PackageStoreRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val packService: PackService,
    private val okHttpClient: OkHttpClient,
) {
    private companion object {
        const val TAG = "PackageStoreRepository"
        const val DOWNLOAD_MAX_ATTEMPTS = 3
    }

    private val sourceStatusState = MutableStateFlow(
        PackageStoreSourceStatus(
            mode = if (shouldUseEmbeddedFallback()) {
                PackageStoreSourceMode.EmbeddedConfigured
            } else {
                PackageStoreSourceMode.LiveRemote
            },
            configuredBaseUrl = BuildConfig.PACK_STORE_BASE_URL,
            operatorSummary = if (shouldUseEmbeddedFallback()) {
                "Embedded store catalog is configured for this build."
            } else {
                "Remote Package Store link is configured."
            },
            detail = if (shouldUseEmbeddedFallback()) {
                "The build points at offline.invalid, so Package Store will operate from embedded catalogs."
            } else {
                "Remote catalog traffic will use ${BuildConfig.PACK_STORE_BASE_URL} until a fallback is required."
            },
        ),
    )

    val sourceStatus: StateFlow<PackageStoreSourceStatus> = sourceStatusState.asStateFlow()

    suspend fun fetchCatalog(): List<PackStoreSummary> = withContext(Dispatchers.IO) {
        fetchCatalogDtos()
            .mapNotNull(PackManifestDto::toPackStoreSummaryOrNull)
            .sortedWith(compareBy(PackStoreSummary::category, PackStoreSummary::title))
    }

    suspend fun fetchMapSourceOptions(packId: String): List<MapSourceOptionSummary> = withContext(Dispatchers.IO) {
        fetchMapSourceOptionDtos(packId)
            .map(MapSourceOptionDto::toMapSourceOptionSummary)
            .sortedWith(
            compareBy<MapSourceOptionSummary>(
                { it.groupSortOrder() },
                MapSourceOptionSummary::groupLabel,
                { it.regionSortOrder() },
                MapSourceOptionSummary::title,
            ),
        )
    }

    suspend fun fetchKnowledgeVaultSourceOptions(
        packId: String,
    ): List<KnowledgeVaultSourceOptionSummary> = withContext(Dispatchers.IO) {
        fetchKnowledgeVaultSourceOptionDtos(packId)
            .map(KnowledgeVaultSourceOptionDto::toKnowledgeVaultSourceOptionSummary)
            .sortedWith(compareBy(KnowledgeVaultSourceOptionSummary::groupLabel, KnowledgeVaultSourceOptionSummary::title))
    }

    suspend fun downloadToCache(pack: PackStoreSummary): File = withContext(Dispatchers.IO) {
        downloadToCache(pack, onProgress = { _, _ -> })
    }

    suspend fun downloadToCache(
        pack: PackStoreSummary,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        check(pack.deliveryMode == PackStoreDeliveryMode.DirectDownload) {
            "${pack.title} is not a directly downloadable package."
        }

        // Stage large package downloads under filesDir so multi-GB transfers are not treated as disposable cache.
        val stagingDirectory = File(context.filesDir, "package-store-staging").apply {
            mkdirs()
        }
        check(stagingDirectory.exists()) {
            "Package staging directory could not be prepared."
        }

        if (
            pack.category == PackCategory.Maps &&
            pack.sourceUrl.contains("geoboundaries.org/api/current/") &&
            (pack.downloadUrl.isBlank() || pack.downloadUrl == pack.sourceUrl)
        ) {
            return@withContext downloadGeoBoundariesOverlay(
                pack = pack,
                stagingDirectory = stagingDirectory,
                onProgress = onProgress,
            )
        }

        if (pack.downloadParts.isNotEmpty()) {
            val temporaryDirectory = File(stagingDirectory, "${pack.id}-parts").apply {
                deleteRecursively()
                mkdirs()
            }
            check(temporaryDirectory.exists()) {
                "Multipart package staging directory could not be prepared."
            }

            return@withContext try {
                val expectedTotalBytes = pack.downloadParts.sumOf { part ->
                    part.sizeBytes.coerceAtLeast(0L)
                }.takeIf { it > 0L }
                var downloadedBytes = 0L
                pack.downloadParts.forEach { part ->
                    val temporaryPart = File(temporaryDirectory, sanitizeFileName(part.fileName)).apply {
                        if (exists()) {
                            delete()
                        }
                    }
                    downloadIntoFile(
                        url = part.downloadUrl,
                        destination = temporaryPart,
                        missingUrlMessage = "${pack.title} is missing a usable part URL for ${part.fileName}.",
                        onProgress = { partBytesDownloaded, partTotalBytes ->
                            val aggregateTotalBytes = expectedTotalBytes ?: partTotalBytes?.let { downloadedBytes + it }
                            onProgress(downloadedBytes + partBytesDownloaded, aggregateTotalBytes)
                        },
                    )
                    downloadedBytes += temporaryPart.length()
                    onProgress(downloadedBytes, expectedTotalBytes)
                    DownloadedPackageVerifier.verifyOrNull(
                        file = temporaryPart,
                        expectedSha256 = part.sha256,
                    )?.let { message ->
                        error(message)
                    }
                }
                temporaryDirectory
            } catch (throwable: Throwable) {
                temporaryDirectory.deleteRecursively()
                throw throwable
            }
        }

        val resolvedUrl = when {
            pack.downloadUrl.isNotBlank() -> pack.downloadUrl
            pack.sourceUrl.isNotBlank() -> pack.sourceUrl
            else -> {
            packService.getDownloadUrl(
                PackDownloadUrlRequest(packId = pack.id),
            ).url
            }
        }
        val temporaryFile = File(stagingDirectory, "${pack.id}-${sanitizeFileName(pack.fileName)}").apply {
            if (exists()) {
                delete()
            }
        }
        return@withContext try {
            downloadIntoFile(
                url = resolvedUrl,
                destination = temporaryFile,
                missingUrlMessage = "${pack.title} does not currently expose a usable download URL.",
                onProgress = onProgress,
            )
            DownloadedPackageVerifier.verifyOrNull(
                file = temporaryFile,
                expectedSha256 = pack.sha256,
            )?.let { message ->
                error(message)
            }
            temporaryFile
        } catch (throwable: Throwable) {
            temporaryFile.delete()
            throw throwable
        }
    }

    private suspend fun fetchCatalogDtos() = if (shouldUseEmbeddedFallback()) {
        embeddedPackManifestDtos().also { catalog ->
            sourceStatusState.value = PackageStoreSourceStatus(
                mode = PackageStoreSourceMode.EmbeddedConfigured,
                configuredBaseUrl = BuildConfig.PACK_STORE_BASE_URL,
                operatorSummary = "Embedded Package Store catalog is active.",
                detail = "${catalog.size} published package(s) are being served from the embedded manifest because the configured base URL is offline.invalid.",
            )
        }
    } else {
        runCatching { packService.getPacks() }
            .onSuccess { catalog ->
                sourceStatusState.value = PackageStoreSourceStatus(
                    mode = PackageStoreSourceMode.LiveRemote,
                    configuredBaseUrl = BuildConfig.PACK_STORE_BASE_URL,
                    operatorSummary = "Live Package Store catalog is responding.",
                    detail = "${catalog.size} published package(s) loaded from ${BuildConfig.PACK_STORE_BASE_URL}.",
                    fallbackScopes = sourceStatusState.value.fallbackScopes - PackageStoreFallbackScope.Catalog,
                )
            }
            .getOrElse { throwable ->
                embeddedPackManifestDtos().also { catalog ->
                    sourceStatusState.value = PackageStoreSourceStatus(
                        mode = PackageStoreSourceMode.EmbeddedRecovered,
                        configuredBaseUrl = BuildConfig.PACK_STORE_BASE_URL,
                        operatorSummary = "Remote catalog failed, embedded fallback recovered Package Store access.",
                        detail = "${catalog.size} package(s) loaded from the embedded manifest after remote fetch failure: ${throwable.message ?: "Unknown error"}",
                        fallbackScopes = sourceStatusState.value.fallbackScopes + PackageStoreFallbackScope.Catalog,
                    )
                }
            }
    }

    private suspend fun fetchMapSourceOptionDtos(packId: String) = if (shouldUseEmbeddedFallback()) {
        embeddedMapSourceOptions(packId)
    } else {
        runCatching { packService.getMapSourceOptions(packId) }
            .onSuccess {
                clearFallbackScope(PackageStoreFallbackScope.MapSourceOptions)
            }
            .getOrElse {
                markFallbackScope(PackageStoreFallbackScope.MapSourceOptions)
                embeddedMapSourceOptions(packId)
            }
    }

    private suspend fun fetchKnowledgeVaultSourceOptionDtos(packId: String) = if (shouldUseEmbeddedFallback()) {
        fetchEmbeddedKnowledgeVaultSourceOptions(packId)
    } else {
        runCatching { packService.getKnowledgeVaultSourceOptions(packId) }
            .onSuccess {
                clearFallbackScope(PackageStoreFallbackScope.KnowledgeVaultSourceOptions)
            }
            .getOrElse {
                markFallbackScope(PackageStoreFallbackScope.KnowledgeVaultSourceOptions)
                fetchEmbeddedKnowledgeVaultSourceOptions(packId)
            }
    }

    private fun shouldUseEmbeddedFallback(): Boolean =
        BuildConfig.PACK_STORE_BASE_URL.contains("offline.invalid", ignoreCase = true)

    private fun markFallbackScope(scope: PackageStoreFallbackScope) {
        sourceStatusState.value = sourceStatusState.value.copy(
            fallbackScopes = sourceStatusState.value.fallbackScopes + scope,
        )
    }

    private fun clearFallbackScope(scope: PackageStoreFallbackScope) {
        sourceStatusState.value = sourceStatusState.value.copy(
            fallbackScopes = sourceStatusState.value.fallbackScopes - scope,
        )
    }

    private suspend fun fetchEmbeddedKnowledgeVaultSourceOptions(packId: String) =
        if (packId != "vault-wikipedia-catalog") {
            emptyList()
        } else {
            runCatching {
                embeddedKnowledgeVaultSourceOptionsFromHtml(fetchText(embeddedWikipediaCatalogUrl))
            }.getOrElse {
                embeddedKnowledgeVaultFallbackOptions()
            }
        }

    private suspend fun fetchText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            check(response.isSuccessful) {
                "Catalog request failed with HTTP ${response.code}."
            }
            val body = response.body ?: error("Catalog request returned an empty body.")
            return body.string()
        }
    }

    private fun embeddedKnowledgeVaultFallbackOptions() = embeddedPackManifestDtos()
        .asSequence()
        .filter { dto ->
            dto.category.equals("knowledge_vault", ignoreCase = true) &&
                dto.deliveryMode.equals("direct_download", ignoreCase = true) &&
                dto.sourceUrl.isNotBlank()
        }
        .map { dto ->
            val entry = EmbeddedWikipediaCatalogEntry(
                snapshot = dto.id.substringAfterLast('-', missingDelimiterValue = "current"),
                baseKey = dto.fileName.substringBeforeLast('.'),
                primaryFileName = dto.fileName,
                sizeBytes = dto.sizeBytes,
                downloadParts = dto.downloadParts.orEmpty(),
            )
            toEmbeddedKnowledgeVaultSourceOption(entry)
        }
        .sortedWith(compareBy({ it.groupLabel }, { it.title }))
        .toList()

    private suspend fun downloadGeoBoundariesOverlay(
        pack: PackStoreSummary,
        stagingDirectory: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): File {
        val temporaryFile = File(stagingDirectory, "${pack.id}-${sanitizeFileName(pack.fileName)}").apply {
            if (exists()) {
                delete()
            }
        }
        return try {
            onProgress(0L, null)
            val metadataJson = fetchJsonObject(pack.sourceUrl)
            val geometryUrl = metadataJson.stringOrNull("simplifiedGeometryGeoJSON")
                ?: metadataJson.stringOrNull("gjDownloadURL")
                ?: error("No GeoJSON download URL is published for ${pack.title}.")
            temporaryFile.writeText(fetchGeoJsonOverlay(pack, metadataJson, geometryUrl))
            onProgress(temporaryFile.length(), temporaryFile.length())
            temporaryFile
        } catch (throwable: Throwable) {
            temporaryFile.delete()
            throw throwable
        }
    }

    private suspend fun fetchJsonObject(url: String): JsonObject {
        val request = Request.Builder()
            .url(url)
            .header("accept", "application/geo+json, application/json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            check(response.isSuccessful) {
                "Package source request failed with HTTP ${response.code}."
            }
            val body = response.body ?: error("Package source returned an empty body.")
            return JsonParser.parseString(body.string()).asJsonObject
        }
    }

    private suspend fun fetchGeoJsonOverlay(
        pack: PackStoreSummary,
        metadataJson: JsonObject,
        geometryUrl: String,
    ): String {
        val request = Request.Builder()
            .url(geometryUrl)
            .header("accept", "application/geo+json, application/json")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            check(response.isSuccessful) {
                "Package source request failed with HTTP ${response.code}."
            }
            val body = response.body ?: error("Package source returned an empty body.")
            body.charStream().use { reader ->
                return renderBoundaryOverlayJson(
                    pack = pack,
                    metadataJson = metadataJson,
                    sourceOverlayReader = reader,
                )
            }
        }
    }

    private fun selectBoundaryFeatures(pack: PackStoreSummary, features: JsonArray): JsonArray {
        val boundaryName = if (pack.sourceUrl.endsWith("/ADM1/")) pack.title.trim().lowercase() else null
        val selected = JsonArray()
        features.forEach { feature ->
            if (!feature.isJsonObject) return@forEach
            val geometry = feature.asJsonObject.get("geometry")
            if (geometry == null || geometry.isJsonNull) return@forEach
            if (boundaryName == null) {
                selected.add(feature)
                return@forEach
            }
            val properties = feature.asJsonObject.jsonObjectOrNull("properties")
            val shapeName = properties?.stringOrNull("shapeName")
                ?: properties?.stringOrNull("name")
                ?: ""
            if (shapeName.trim().lowercase() == boundaryName) {
                selected.add(feature)
            }
        }
        return selected
    }

    private fun maybePushCenterMarker(features: JsonArray, title: String) {
        val bounds = calculateFeatureBounds(features) ?: return
        val marker = JsonObject().apply {
            addProperty("type", "Feature")
            add("properties", JsonObject().apply {
                addProperty("markerTitle", title)
                addProperty("markerType", "boundary-center")
            })
            add("geometry", JsonObject().apply {
                addProperty("type", "Point")
                add("coordinates", JsonArray().apply {
                    add(bounds.centerLongitude())
                    add(bounds.centerLatitude())
                })
            })
        }
        features.add(marker)
    }

    private fun calculateFeatureBounds(features: JsonArray): BoundaryBounds? {
        var minLongitude = Double.POSITIVE_INFINITY
        var maxLongitude = Double.NEGATIVE_INFINITY
        var minLatitude = Double.POSITIVE_INFINITY
        var maxLatitude = Double.NEGATIVE_INFINITY

        features.forEach { feature ->
            extendBounds(feature.asJsonObject["geometry"]) { longitude, latitude ->
                minLongitude = minOf(minLongitude, longitude)
                maxLongitude = maxOf(maxLongitude, longitude)
                minLatitude = minOf(minLatitude, latitude)
                maxLatitude = maxOf(maxLatitude, latitude)
            }
        }

        return if (
            minLongitude.isFinite() &&
            maxLongitude.isFinite() &&
            minLatitude.isFinite() &&
            maxLatitude.isFinite()
        ) {
            BoundaryBounds(
                minLongitude = minLongitude,
                maxLongitude = maxLongitude,
                minLatitude = minLatitude,
                maxLatitude = maxLatitude,
            )
        } else {
            null
        }
    }

    private fun extendBounds(
        geometry: JsonElement?,
        onCoordinate: (longitude: Double, latitude: Double) -> Unit,
    ) {
        if (geometry == null || geometry.isJsonNull) return
        visitCoordinates(geometry.asJsonObject["coordinates"], onCoordinate)
    }

    private fun visitCoordinates(
        value: JsonElement?,
        onCoordinate: (longitude: Double, latitude: Double) -> Unit,
    ) {
        if (value == null || !value.isJsonArray) return
        val array = value.asJsonArray
        if (
            array.size() >= 2 &&
            array[0].isJsonPrimitive &&
            array[1].isJsonPrimitive &&
            array[0].asJsonPrimitive.isNumber &&
            array[1].asJsonPrimitive.isNumber
        ) {
            onCoordinate(array[0].asDouble, array[1].asDouble)
            return
        }
        array.forEach { nested -> visitCoordinates(nested, onCoordinate) }
    }

    private suspend fun downloadIntoFile(
        url: String,
        destination: File,
        missingUrlMessage: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ) {
        check(url.isNotBlank()) {
            missingUrlMessage
        }
        var lastFailure: Throwable? = null
        repeat(DOWNLOAD_MAX_ATTEMPTS) { attemptIndex ->
            currentCoroutineContext().ensureActive()
            runCatching {
                downloadIntoFileOnce(
                    url = url,
                    destination = destination,
                    onProgress = onProgress,
                )
            }.onSuccess {
                return
            }.onFailure { throwable ->
                if (throwable is CancellationException) {
                    throw throwable
                }
                lastFailure = throwable
                Log.w(
                    TAG,
                    "Package download attempt ${attemptIndex + 1}/$DOWNLOAD_MAX_ATTEMPTS failed for ${destination.name}: ${throwable.message}",
                    throwable,
                )
            }
        }

        throw IOException(
            "Package download failed after $DOWNLOAD_MAX_ATTEMPTS attempts: ${lastFailure?.message ?: "unknown error"}.",
            lastFailure,
        )
    }

    private suspend fun downloadIntoFileOnce(
        url: String,
        destination: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ) {
        val existingBytes = destination.takeIf { it.exists() && it.isFile }?.length()?.takeIf { it > 0L } ?: 0L
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "InsightTerra/${BuildConfig.BUILD_TYPE} Android")
            .apply {
                if (existingBytes > 0L) {
                    header("Range", "bytes=$existingBytes-")
                }
            }
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (existingBytes > 0L && response.code == 416) {
                val totalBytes = parseContentRangeTotal(response.header("Content-Range"))
                if (totalBytes != null && existingBytes == totalBytes) {
                    onProgress(existingBytes, totalBytes)
                    return
                }
                destination.delete()
                throw IOException("Package download resume offset was rejected by the server.")
            }
            check(response.isSuccessful) {
                "Package download failed with HTTP ${response.code}."
            }
            val body = response.body ?: error("Package download returned an empty body.")
            val appendToPartial = existingBytes > 0L && response.code == 206
            val startingBytes = if (appendToPartial) existingBytes else 0L
            if (existingBytes > 0L && !appendToPartial) {
                destination.delete()
            }
            val responseBytes = body.contentLength().takeIf { it >= 0L }
            val totalBytes = if (appendToPartial) {
                parseContentRangeTotal(response.header("Content-Range")) ?: responseBytes?.let { startingBytes + it }
            } else {
                responseBytes
            }
            var downloadedBytes = startingBytes
            onProgress(downloadedBytes, totalBytes)
            body.byteStream().use { input ->
                FileOutputStream(destination, appendToPartial).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        onProgress(downloadedBytes, totalBytes)
                    }
                }
            }
            if (totalBytes != null && downloadedBytes != totalBytes) {
                throw IOException(
                    "Package download ended early. Expected $totalBytes bytes but received $downloadedBytes bytes.",
                )
            }
        }
    }

    private fun parseContentRangeTotal(value: String?): Long? {
        val total = value
            ?.substringAfter('/', missingDelimiterValue = "")
            ?.takeIf { it.isNotBlank() && it != "*" }
            ?: return null
        return total.toLongOrNull()
    }

    private fun String.toPackCategoryOrNull(): PackCategory? = when (trim().lowercase()) {
        "llm", "agent", "agents" -> PackCategory.Llm
        "maps", "map" -> PackCategory.Maps
        "knowledge_vault", "knowledge-vault", "knowledgevault", "vault" -> PackCategory.KnowledgeVault
        else -> null
    }

    private fun String.toDeliveryModeOrNull(): PackStoreDeliveryMode? = when (trim().lowercase()) {
        "direct_download", "direct-download", "download" -> PackStoreDeliveryMode.DirectDownload
        "external_catalog", "external-catalog", "external" -> PackStoreDeliveryMode.ExternalCatalog
        "placeholder", "coming_soon", "coming-soon" -> PackStoreDeliveryMode.Placeholder
        else -> null
    }

    private fun MapSourceOptionSummary.groupSortOrder(): Int = when (groupLabel) {
        "Canada" -> 0
        "United States" -> 1
        else -> 2
    }

    private fun MapSourceOptionSummary.regionSortOrder(): Int = when (regionLabel) {
        "Full Country" -> 0
        "Province", "State" -> 1
        else -> 2
    }

    private fun sanitizeFileName(fileName: String): String =
        fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun JsonObject.stringOrNull(name: String): String? = get(name)
        ?.takeUnless(JsonElement::isJsonNull)
        ?.takeIf(JsonElement::isJsonPrimitive)
        ?.asString
        ?.takeIf(String::isNotBlank)

    private fun JsonObject.jsonObjectOrNull(name: String): JsonObject? = get(name)
        ?.takeUnless(JsonElement::isJsonNull)
        ?.takeIf(JsonElement::isJsonObject)
        ?.asJsonObject

    private fun JsonObject.jsonArrayOrEmpty(name: String): JsonArray = get(name)
        ?.takeUnless(JsonElement::isJsonNull)
        ?.takeIf(JsonElement::isJsonArray)
        ?.asJsonArray
        ?: JsonArray()
}

internal fun PackManifestDto.toPackStoreSummaryOrNull(): PackStoreSummary? {
    val category = when (category.trim().lowercase()) {
        "llm", "agent", "agents" -> PackCategory.Llm
        "maps", "map" -> PackCategory.Maps
        "knowledge_vault", "knowledge-vault", "knowledgevault", "vault" -> PackCategory.KnowledgeVault
        else -> return null
    }
    val deliveryMode = when (deliveryMode.trim().lowercase()) {
        "direct_download", "direct-download", "download" -> PackStoreDeliveryMode.DirectDownload
        "external_catalog", "external-catalog", "external" -> PackStoreDeliveryMode.ExternalCatalog
        "placeholder", "coming_soon", "coming-soon" -> PackStoreDeliveryMode.Placeholder
        else -> return null
    }
    return PackStoreSummary(
        id = id,
        title = title,
        fileName = fileName,
        category = category,
        sizeBytes = sizeBytes,
        description = description,
        formatSpec = formatSpec,
        hardwareFit = hardwareFit,
        tags = tags.orEmpty(),
        deliveryMode = deliveryMode,
        providerLabel = providerLabel,
        sourceUrl = sourceUrl,
        sha256 = sha256.orEmpty(),
        downloadParts = downloadParts.toPackDownloadParts(),
        downloadUrl = resolveManifestDownloadUrl(sourceUrl),
    )
}

private fun resolveManifestDownloadUrl(sourceUrl: String): String {
    if (sourceUrl.isBlank()) return ""
    val normalizedSourceUrl = sourceUrl.trim()
    val lowerSourceUrl = normalizedSourceUrl.lowercase()

    if (lowerSourceUrl.contains("download=true") || lowerSourceUrl.contains("raw=true")) {
        return normalizedSourceUrl
    }

    if (lowerSourceUrl.contains("huggingface.co") && lowerSourceUrl.contains("/resolve/")) {
        return normalizedSourceUrl
    }

    val normalizedPath = runCatching { URI(normalizedSourceUrl).path.orEmpty() }
        .getOrElse { normalizedSourceUrl }
        .lowercase()

    val hasDirectFileExtension = listOf(
        ".gguf",
        ".safetensors",
        ".ggml",
        ".onnx",
        ".bin",
        ".pt",
        ".json",
        ".geojson",
        ".zip",
        ".zim",
        ".tar",
        ".gz",
        ".tgz",
        ".tar.gz",
        ".xz",
    ).any { extension -> normalizedPath.endsWith(extension) }

    return if (hasDirectFileExtension) normalizedSourceUrl else ""
}

internal fun MapSourceOptionDto.toMapSourceOptionSummary(): MapSourceOptionSummary = MapSourceOptionSummary(
    id = id,
    generatedPackId = generatedPackId,
    sourcePackId = sourcePackId,
    title = title,
    regionLabel = regionLabel,
    groupLabel = groupLabel,
    fileName = fileName,
    sizeBytes = sizeBytes,
    description = description,
    formatSpec = formatSpec,
    providerLabel = providerLabel,
    downloadUrl = downloadUrl,
    sourceUrl = sourceUrl,
    tags = tags.orEmpty(),
    warning = warning.orEmpty(),
    sha256 = sha256.orEmpty(),
)

internal fun KnowledgeVaultSourceOptionDto.toKnowledgeVaultSourceOptionSummary(): KnowledgeVaultSourceOptionSummary =
    KnowledgeVaultSourceOptionSummary(
        id = id,
        generatedPackId = generatedPackId,
        sourcePackId = sourcePackId,
        title = title,
        languageLabel = languageLabel,
        groupLabel = groupLabel,
        variantLabel = variantLabel,
        fileName = fileName,
        sizeBytes = sizeBytes,
        description = description,
        formatSpec = formatSpec,
        providerLabel = providerLabel,
        downloadUrl = downloadUrl,
        sourceUrl = sourceUrl,
        tags = tags.orEmpty(),
        warning = warning.orEmpty(),
        sha256 = sha256.orEmpty(),
        downloadParts = downloadParts.toPackDownloadParts(),
    )

internal fun List<PackDownloadPartDto>?.toPackDownloadParts(): List<PackDownloadPart> = orEmpty().map { part ->
    PackDownloadPart(
        fileName = part.fileName,
        downloadUrl = part.downloadUrl,
        sizeBytes = part.sizeBytes,
        sha256 = part.sha256.orEmpty(),
    )
}

internal fun renderBoundaryOverlayJson(
    pack: PackStoreSummary,
    metadataJson: JsonObject,
    sourceOverlayReader: Reader,
): String {
    val renderedFeatures = JsonArray()
    JsonReader(sourceOverlayReader).use { reader ->
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "features" -> readSelectedBoundaryFeatures(reader, pack, metadataJson, renderedFeatures)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
    }
    check(renderedFeatures.size() > 0) {
        "No boundary geometry could be resolved for ${pack.title}."
    }
    pushBoundaryCenterMarker(renderedFeatures, pack.title)
    return JsonObject().apply {
        addProperty("type", "FeatureCollection")
        add("features", renderedFeatures)
    }.toString()
}

private fun readSelectedBoundaryFeatures(
    reader: JsonReader,
    pack: PackStoreSummary,
    metadataJson: JsonObject,
    renderedFeatures: JsonArray,
) {
    reader.beginArray()
    while (reader.hasNext()) {
        val feature = JsonParser.parseReader(reader)
        if (!feature.isJsonObject || !shouldKeepBoundaryFeature(pack, feature.asJsonObject)) continue
        renderedFeatures.add(enrichBoundaryFeature(feature.asJsonObject, pack, metadataJson))
    }
    reader.endArray()
}

private fun shouldKeepBoundaryFeature(pack: PackStoreSummary, feature: JsonObject): Boolean {
    val boundaryName = if (pack.sourceUrl.endsWith("/ADM1/")) pack.title.trim().lowercase() else null
    val geometry = feature.get("geometry")
    if (geometry == null || geometry.isJsonNull) return false
    if (boundaryName == null) return true
    val properties = feature.getJsonObjectOrNull("properties")
    val shapeName = properties?.getStringOrNull("shapeName")
        ?: properties?.getStringOrNull("name")
        ?: ""
    return shapeName.trim().lowercase() == boundaryName
}

private fun enrichBoundaryFeature(feature: JsonObject, pack: PackStoreSummary, metadataJson: JsonObject): JsonObject {
    val objectFeature = feature.deepCopy()
    val properties = objectFeature.getJsonObjectOrNull("properties")?.deepCopy() ?: JsonObject()
    properties.addProperty("overlayTitle", pack.title)
    properties.addProperty("overlayRegion", pack.tags.joinToString(separator = ", "))
    properties.addProperty("overlayProvider", pack.providerLabel)
    properties.addProperty("overlayLicense", metadataJson.getStringOrNull("boundaryLicense").orEmpty())
    properties.addProperty("overlaySource", metadataJson.getStringOrNull("boundarySource").orEmpty())
    properties.addProperty("overlayBuildDate", metadataJson.getStringOrNull("buildDate").orEmpty())
    objectFeature.add("properties", properties)
    return objectFeature
}

private fun pushBoundaryCenterMarker(features: JsonArray, title: String) {
    val bounds = calculateBoundaryBounds(features) ?: return
    val marker = JsonObject().apply {
        addProperty("type", "Feature")
        add("properties", JsonObject().apply {
            addProperty("markerTitle", title)
            addProperty("markerType", "boundary-center")
        })
        add("geometry", JsonObject().apply {
            addProperty("type", "Point")
            add("coordinates", JsonArray().apply {
                add(bounds.centerLongitude())
                add(bounds.centerLatitude())
            })
        })
    }
    features.add(marker)
}

private fun calculateBoundaryBounds(features: JsonArray): BoundaryBounds? {
    var minLongitude = Double.POSITIVE_INFINITY
    var maxLongitude = Double.NEGATIVE_INFINITY
    var minLatitude = Double.POSITIVE_INFINITY
    var maxLatitude = Double.NEGATIVE_INFINITY

    features.forEach { feature ->
        extendBoundaryBounds(feature.asJsonObject["geometry"]) { longitude, latitude ->
            minLongitude = minOf(minLongitude, longitude)
            maxLongitude = maxOf(maxLongitude, longitude)
            minLatitude = minOf(minLatitude, latitude)
            maxLatitude = maxOf(maxLatitude, latitude)
        }
    }

    return if (
        minLongitude.isFinite() &&
        maxLongitude.isFinite() &&
        minLatitude.isFinite() &&
        maxLatitude.isFinite()
    ) {
        BoundaryBounds(
            minLongitude = minLongitude,
            maxLongitude = maxLongitude,
            minLatitude = minLatitude,
            maxLatitude = maxLatitude,
        )
    } else {
        null
    }
}

private fun extendBoundaryBounds(
    geometry: JsonElement?,
    onCoordinate: (longitude: Double, latitude: Double) -> Unit,
) {
    if (geometry == null || geometry.isJsonNull) return
    visitBoundaryCoordinates(geometry.asJsonObject["coordinates"], onCoordinate)
}

private fun visitBoundaryCoordinates(
    value: JsonElement?,
    onCoordinate: (longitude: Double, latitude: Double) -> Unit,
) {
    if (value == null || !value.isJsonArray) return
    val array = value.asJsonArray
    if (
        array.size() >= 2 &&
        array[0].isJsonPrimitive &&
        array[1].isJsonPrimitive &&
        array[0].asJsonPrimitive.isNumber &&
        array[1].asJsonPrimitive.isNumber
    ) {
        onCoordinate(array[0].asDouble, array[1].asDouble)
        return
    }
    array.forEach { nested -> visitBoundaryCoordinates(nested, onCoordinate) }
}

private fun JsonObject.getStringOrNull(name: String): String? = get(name)
    ?.takeUnless(JsonElement::isJsonNull)
    ?.takeIf(JsonElement::isJsonPrimitive)
    ?.asString
    ?.takeIf(String::isNotBlank)

private fun JsonObject.getJsonObjectOrNull(name: String): JsonObject? = get(name)
    ?.takeUnless(JsonElement::isJsonNull)
    ?.takeIf(JsonElement::isJsonObject)
    ?.asJsonObject

private data class BoundaryBounds(
    val minLongitude: Double,
    val maxLongitude: Double,
    val minLatitude: Double,
    val maxLatitude: Double,
) {
    fun centerLatitude(): Double = (minLatitude + maxLatitude) / 2.0

    fun centerLongitude(): Double {
        val west = normalizeBoundaryLongitude(minLongitude)
        val east = normalizeBoundaryLongitude(maxLongitude)
        val span = east - west
        return if (span <= 180.0) {
            (west + east) / 2.0
        } else {
            normalizeBoundaryLongitude(((west + 360.0) + east) / 2.0)
        }
    }
}

private fun normalizeBoundaryLongitude(longitude: Double): Double {
    var normalized = longitude % 360.0
    if (normalized <= -180.0) {
        normalized += 360.0
    }
    if (normalized > 180.0) {
        normalized -= 360.0
    }
    return normalized
}
