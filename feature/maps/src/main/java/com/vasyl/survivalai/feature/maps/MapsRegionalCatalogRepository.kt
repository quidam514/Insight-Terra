package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.toGeneratedMapDownloadJob
import com.vasyl.survivalai.core.common.model.toPackStoreSummary
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.network.repository.PackageStoreRepository
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class RegionalMapCatalog(
    val sourcePacks: List<PackStoreSummary>,
)

data class RegionalMapInstallResult(
    val success: Boolean,
    val message: String,
)

interface MapsRegionalCatalogRepository {
    suspend fun fetchCatalog(): RegionalMapCatalog

    suspend fun fetchOptions(sourcePackId: String): List<MapSourceOptionSummary>

    suspend fun installOption(
        option: MapSourceOptionSummary,
        onProgress: (Float?) -> Unit = {},
    ): RegionalMapInstallResult
}

@Singleton
class DefaultMapsRegionalCatalogRepository @Inject constructor(
    private val packageStoreRepository: PackageStoreRepository,
    private val packsRepository: PacksRepository,
) : MapsRegionalCatalogRepository {
    override suspend fun fetchCatalog(): RegionalMapCatalog {
        val packageStoreSources = packageStoreRepository.fetchCatalog().filter { pack ->
            pack.category == PackCategory.Maps &&
                pack.deliveryMode == PackStoreDeliveryMode.ExternalCatalog
        }
        return RegionalMapCatalog(sourcePacks = packageStoreSources)
    }

    override suspend fun fetchOptions(sourcePackId: String): List<MapSourceOptionSummary> =
        packageStoreRepository.fetchMapSourceOptions(sourcePackId)

    override suspend fun installOption(
        option: MapSourceOptionSummary,
        onProgress: (Float?) -> Unit,
    ): RegionalMapInstallResult {
        val pack = option.toGeneratedMapDownloadJob().toPackStoreSummary()
        val downloadedFile = packageStoreRepository.downloadToCache(pack) { downloadedBytes, totalBytes ->
            onProgress(downloadProgressFraction(downloadedBytes, totalBytes))
        }
        return try {
            val installResult = packsRepository.installPackageStorePack(
                pack = pack,
                downloadedFile = downloadedFile,
                source = PackSource.PackageStore,
            )
            RegionalMapInstallResult(
                success = installResult.isSuccess,
                message = installResult.errorMessage
                    ?: installResult.successMessage
                    ?: "${option.title} downloaded for offline use.",
            )
        } finally {
            downloadedFile.deleteDownloadedPayload()
        }
    }
}

private fun downloadProgressFraction(
    downloadedBytes: Long,
    totalBytes: Long?,
): Float? {
    val total = totalBytes?.takeIf { it > 0L } ?: return null
    return (downloadedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

private fun File.deleteDownloadedPayload() {
    if (!exists()) return
    if (isDirectory) {
        deleteRecursively()
    } else {
        delete()
    }
}
