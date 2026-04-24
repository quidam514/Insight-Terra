package com.vasyl.survivalai.core.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.vasyl.survivalai.core.common.model.isSupportedZimFileExtension
import com.vasyl.survivalai.core.common.model.ModelFitTier
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.ModelSetupStatus
import com.vasyl.survivalai.core.common.model.OfflineMapActivationResult
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PackUploadType
import com.vasyl.survivalai.core.common.model.resolveInstalledZimArchiveFiles
import com.vasyl.survivalai.core.common.model.resolveSingleArchiveSetFromDirectory
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.storage.StorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class PacksRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val packsDao: PacksDao,
    private val storageManager: StorageManager,
    private val mapPackLifecycleManager: MapPackLifecycleManager,
) {
    fun observePacks(): Flow<List<PackSummary>> = packsDao.observeAll().map { packs ->
        packs.map(PackEntity::toSummary)
    }

    fun observeKnowledgeVaultPacks(): Flow<List<PackSummary>> =
        packsDao.observeByCategory(PackCategory.KnowledgeVault.name).map { packs ->
            packs.map(PackEntity::toSummary)
        }

    fun observeMapPacks(): Flow<List<PackSummary>> =
        packsDao.observeByCategory(PackCategory.Maps.name).map { packs ->
            packs.map(PackEntity::toSummary)
        }

    fun observeVisionSupportPacks(): Flow<List<PackSummary>> =
        packsDao.observeByCategory(PackCategory.Llm.name).map { packs ->
            packs.filter(::isVisionSupportPack).map(PackEntity::toSummary)
        }

    suspend fun seedDefaultsIfEmpty() {
        listOf(DEFAULT_CHAT_ID, DEFAULT_VISION_ID, DEFAULT_WIKIPEDIA_ID, DEFAULT_STREET_BASEMAP_ID).forEach { id ->
            val existingPack = packsDao.getById(id) ?: return@forEach
            val fileMissing = existingPack.localPath.isBlank() || !File(existingPack.localPath).exists()
            if (existingPack.source == PackSource.BundledDefault.name && fileMissing) {
                packsDao.deleteById(id)
            }
        }
        seedBundledStreetBasemapIfNeeded()
    }

    suspend fun importPack(uploadType: PackUploadType, uri: Uri): PackInstallResult {
        val metadata = resolveMetadata(uri)
        val extension = metadata.name.substringAfterLast('.', "").lowercase()
        if (!isSupportedUpload(uploadType, extension)) {
            return PackInstallResult(
                errorMessage = "Expected ${uploadType.allowedExtensions.joinToString()} but received .$extension.",
            )
        }

        val destinationDirectory = resolveInstallDirectory(uploadType, metadata.name)
        val installedPath = installPackLocally(
            uploadType = uploadType,
            uri = uri,
            metadata = metadata,
            destinationDirectory = destinationDirectory,
            extension = extension,
        ) ?: return PackInstallResult(
            errorMessage = "Unable to access the selected package for local installation.",
        )
        if (uploadType == PackUploadType.KnowledgeVault) {
            val validationError = ZimArchiveValidator.validationErrorOrNull(installedPath)
            if (validationError != null) {
                deleteKnowledgeVaultPayload(installedPath.absolutePath)
                return PackInstallResult(errorMessage = validationError)
            }
        } else if (uploadType == PackUploadType.Llm) {
            val validationError = GgufArchiveValidator.validationErrorOrNull(installedPath)
            if (validationError != null) {
                deleteLocalPayload(installedPath.absolutePath)
                return PackInstallResult(errorMessage = validationError)
            }
        } else if (uploadType == PackUploadType.Maps) {
            val validationError = renderableMapValidationErrorOrNull(installedPath)
            if (validationError != null) {
                deleteLocalPayload(installedPath.absolutePath)
                return PackInstallResult(errorMessage = validationError)
            }
        }
        val isVisionSupportPack = uploadType == PackUploadType.Llm && isVisionSupportPackName(metadata.name)
        val displayTitle = metadata.name.substringBeforeLast('.').replace('_', ' ').trim()

        val entity = PackEntity(
            id = resolveId(uploadType, metadata.name),
            title = displayTitle,
            fileName = metadata.name,
            category = uploadType.category.name,
            status = when (uploadType) {
                PackUploadType.KnowledgeVault -> PackStatus.Installed.name
                else -> PackStatus.Imported.name
            },
            sizeBytes = metadata.sizeBytes,
            source = PackSource.UserImport.name,
            description = when (uploadType) {
                PackUploadType.Llm -> if (isVisionSupportPack) {
                    "User-provided vision support model copied into local app storage and routed by the active instruct agent."
                } else {
                    "User-provided GGUF agent model copied into local app storage for local inference."
                }
                PackUploadType.KnowledgeVault -> "Offline knowledge vault package copied into local app storage for packaged retrieval sources."
                PackUploadType.Maps -> "User-provided offline map package copied into local app storage for the local MapLibre navigation stack."
            },
            formatSpec = when (uploadType) {
                PackUploadType.Llm -> "GGUF"
                PackUploadType.KnowledgeVault -> "ZIM"
                PackUploadType.Maps -> extension.uppercase().ifBlank { "MAP DATA" }
            },
            hardwareFit = when (uploadType) {
                PackUploadType.Llm -> if (isVisionSupportPack) "6 GB+ RAM" else "User selected"
                PackUploadType.KnowledgeVault -> "Storage bound"
                PackUploadType.Maps -> "Storage bound"
            },
            tags = when (uploadType) {
                PackUploadType.Llm -> if (isVisionSupportPack) "Imported,Vision,Support" else "Imported,Agent"
                PackUploadType.KnowledgeVault -> if (metadata.name.contains("wikipedia", ignoreCase = true)) "Wikipedia,Imported" else "Imported,Knowledge Vault"
                PackUploadType.Maps -> "Map"
            },
            localPath = installedPath.absolutePath,
            metadataJson = "",
        )

        packsDao.upsert(entity)
        val mapActivationResult = if (uploadType == PackUploadType.Maps) {
            mapPackLifecycleManager.onPackInstalled(entity.id)
        } else {
            null
        }
        return PackInstallResult(
            successMessage = mapActivationResult?.message,
            mapActivation = mapActivationResult,
        )
    }

    suspend fun installPackageStorePack(
        pack: PackStoreSummary,
        downloadedFile: File,
        source: PackSource = PackSource.PackageStore,
        remoteRepoId: String = "",
        modality: ModelModality? = null,
        fitTier: ModelFitTier? = null,
        recommendationReason: String = "",
        sourceRevision: String = "",
        modelFamily: String = "",
        quantization: String = "",
        benchmarkRecommended: Boolean = false,
    ): PackInstallResult {
        val existingPack = packsDao.getById(pack.id)
        val uploadType = when (pack.category) {
            PackCategory.Llm -> PackUploadType.Llm
            PackCategory.Maps -> PackUploadType.Maps
            PackCategory.KnowledgeVault -> PackUploadType.KnowledgeVault
        }
        val extension = resolvePackageStoreInstallExtension(
            uploadType = uploadType,
            requestedFileName = pack.fileName,
            sourceFile = downloadedFile,
        )
        if (!isSupportedDownloadedInstall(uploadType, extension, downloadedFile)) {
            return PackInstallResult(
                errorMessage = "Package Store item ${pack.fileName} is not supported for ${uploadType.label}.",
            )
        }

        val destinationDirectory = resolveInstallDirectory(uploadType, pack.fileName)
        val installedPath = installPackLocallyFromFile(
            uploadType = uploadType,
            sourceFile = downloadedFile,
            fileName = pack.fileName,
            destinationDirectory = destinationDirectory,
            extension = extension,
        ) ?: return PackInstallResult(
            errorMessage = "Downloaded package could not be installed into local storage.",
        )
        if (uploadType == PackUploadType.KnowledgeVault) {
            val validationError = ZimArchiveValidator.validationErrorOrNull(installedPath)
            if (validationError != null) {
                deleteKnowledgeVaultPayload(installedPath.absolutePath)
                return PackInstallResult(errorMessage = validationError)
            }
        } else if (uploadType == PackUploadType.Llm) {
            val validationError = GgufArchiveValidator.validationErrorOrNull(installedPath)
            if (validationError != null) {
                deleteLocalPayload(installedPath.absolutePath)
                return PackInstallResult(errorMessage = validationError)
            }
        } else if (uploadType == PackUploadType.Maps) {
            val validationError = renderableMapValidationErrorOrNull(installedPath)
            if (validationError != null) {
                deleteLocalPayload(installedPath.absolutePath)
                return PackInstallResult(errorMessage = validationError)
            }
        }
        val metadataRecord = PackInstallMetadataRecord(
            remoteRepoId = remoteRepoId,
            modality = modality?.name.orEmpty(),
            fitTier = fitTier?.name.orEmpty(),
            recommendationReason = recommendationReason,
            setupStatus = when {
                modality == null -> ModelSetupStatus.NotApplicable.name
                else -> ModelSetupStatus.Pending.name
            },
            sourceRevision = sourceRevision,
            rootDirectoryPath = if (uploadType == PackUploadType.Llm && downloadedFile.isDirectory) {
                installedPath.parentFile?.absolutePath.orEmpty()
            } else {
                ""
            },
            installedAtEpochMillis = System.currentTimeMillis(),
            modelFamily = modelFamily,
            quantization = quantization,
            benchmarkRecommended = benchmarkRecommended,
        )

        val entity = PackEntity(
            id = pack.id,
            title = pack.title,
            fileName = pack.fileName,
            category = pack.category.name,
            status = PackStatus.Installed.name,
            sizeBytes = pack.sizeBytes.takeIf { it > 0L }
                ?: installedPath.takeIf(File::isFile)?.length()
                ?: downloadedFile.length(),
            source = source.name,
            description = pack.description,
            formatSpec = pack.formatSpec,
            hardwareFit = pack.hardwareFit,
            tags = pack.tags.joinToString(","),
            localPath = installedPath.absolutePath,
            metadataJson = metadataRecord.toJsonString(),
        )
        packsDao.upsert(entity)
        existingPack
            ?.takeIf { it.localPath.isNotBlank() && it.localPath != installedPath.absolutePath }
            ?.let(::deleteInstalledPayload)
        val mapActivationResult = if (uploadType == PackUploadType.Maps) {
            mapPackLifecycleManager.onPackInstalled(entity.id)
        } else {
            null
        }
        return PackInstallResult(
            successMessage = mapActivationResult?.message,
            mapActivation = mapActivationResult,
        )
    }

    suspend fun removePack(packId: String): String {
        val existingPack = packsDao.getById(packId) ?: return "Package is no longer installed locally."
        if (!deleteInstalledPayload(existingPack)) {
            return "Unable to remove ${existingPack.title} from local storage."
        }
        packsDao.deleteById(packId)
        val mapLifecycleMessage = if (existingPack.category == PackCategory.Maps.name) {
            mapPackLifecycleManager.onPackRemoved(packId).message
        } else {
            null
        }
        return mapLifecycleMessage.orEmpty()
    }

    suspend fun updatePackSetupStatus(
        packId: String,
        status: ModelSetupStatus,
    ) {
        val existingPack = packsDao.getById(packId) ?: return
        val metadata = existingPack.metadataJson.toPackInstallMetadataRecord().copy(
            setupStatus = status.name,
        )
        packsDao.upsert(existingPack.copy(metadataJson = metadata.toJsonString()))
    }

    suspend fun renameDefaultAgentPack(title: String) {
        val current = packsDao.getById(DEFAULT_CHAT_ID) ?: return
        packsDao.upsert(current.copy(title = title))
    }

    private fun resolveMetadata(uri: Uri): FileMetadata {
        val resolver = context.contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                    val size = if (sizeIndex >= 0) cursor.getLong(sizeIndex) else 0L
                    if (!name.isNullOrBlank()) {
                        return FileMetadata(name = name, sizeBytes = size)
                    }
                }
            }
        val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "imported-package"
        return FileMetadata(name = fallbackName, sizeBytes = 0L)
    }

    private fun resolveId(uploadType: PackUploadType, name: String): String = when {
        uploadType == PackUploadType.Llm && (
            name.equals(DEFAULT_CHAT_FILE_NAME, ignoreCase = true) ||
                name.equals(LEGACY_BRANDED_CHAT_FILE_NAME, ignoreCase = true) ||
                name.equals(LEGACY_DEFAULT_CHAT_FILE_NAME, ignoreCase = true)
            ) ->
            DEFAULT_CHAT_ID
        uploadType == PackUploadType.Llm && isVisionSupportPackName(name) ->
            DEFAULT_VISION_ID
        uploadType == PackUploadType.KnowledgeVault && name.contains("wikipedia", ignoreCase = true) ->
            DEFAULT_WIKIPEDIA_ID
        else -> UUID.randomUUID().toString()
    }

    private fun resolveInstallDirectory(uploadType: PackUploadType, fileName: String): File = when (uploadType) {
        PackUploadType.Llm -> if (isVisionSupportPackName(fileName)) {
            storageManager.visionSupportModelsDirectory()
        } else {
            storageManager.agentModelsDirectory()
        }
        PackUploadType.KnowledgeVault -> storageManager.knowledgeVaultPackagesDirectory()
        PackUploadType.Maps -> storageManager.mapsDirectory()
    }

    private fun installPackLocally(
        uploadType: PackUploadType,
        uri: Uri,
        metadata: FileMetadata,
        destinationDirectory: File,
        extension: String,
    ): File? {
        if (uploadType == PackUploadType.KnowledgeVault && extension == "zip") {
            val extractedDirectory = uniqueDestinationDirectory(
                destinationDirectory,
                metadata.name.substringBeforeLast('.', metadata.name),
            )
            if (!extractZipToDirectory(uri, extractedDirectory)) {
                extractedDirectory.deleteRecursively()
                return null
            }
            return resolveSingleArchiveSetFromDirectory(extractedDirectory).firstOrNull()
                ?.takeIf(File::exists)
                ?: run {
                    extractedDirectory.deleteRecursively()
                    null
                }
        }
        if (uploadType == PackUploadType.Maps && extension == "zip") {
            val extractedDirectory = uniqueDestinationDirectory(
                destinationDirectory,
                metadata.name.substringBeforeLast('.', metadata.name),
            )
            if (!extractZipToDirectory(uri, extractedDirectory)) {
                extractedDirectory.deleteRecursively()
                return null
            }
            return extractedDirectory
        }

        return copyToLocalStorage(uri, metadata.name, destinationDirectory)
    }

    private fun installPackLocallyFromFile(
        uploadType: PackUploadType,
        sourceFile: File,
        fileName: String,
        destinationDirectory: File,
        extension: String,
    ): File? {
        if (uploadType == PackUploadType.Llm && sourceFile.isDirectory) {
            return copyLlmPackageDirectory(
                sourceDirectory = sourceFile,
                destinationDirectory = destinationDirectory,
                primaryFileName = fileName,
            )
        }
        if (uploadType == PackUploadType.Maps && sourceFile.isDirectory) {
            return copyMapPackageDirectory(
                sourceDirectory = sourceFile,
                destinationDirectory = destinationDirectory,
                packageName = fileName,
            )
        }
        if (uploadType == PackUploadType.KnowledgeVault && sourceFile.isDirectory) {
            return copyKnowledgeVaultArchiveSet(sourceFile, destinationDirectory)
        }
        if (uploadType == PackUploadType.KnowledgeVault && extension == "zip") {
            val extractedDirectory = uniqueDestinationDirectory(
                destinationDirectory,
                fileName.substringBeforeLast('.', fileName),
            )
            if (!extractZipFileToDirectory(sourceFile, extractedDirectory)) {
                extractedDirectory.deleteRecursively()
                return null
            }
            return resolveSingleArchiveSetFromDirectory(extractedDirectory).firstOrNull()
                ?.takeIf(File::exists)
                ?: run {
                    extractedDirectory.deleteRecursively()
                    null
                }
        }
        if (uploadType == PackUploadType.Maps && extension == "zip") {
            val extractedDirectory = uniqueDestinationDirectory(
                destinationDirectory,
                fileName.substringBeforeLast('.', fileName),
            )
            if (!extractZipFileToDirectory(sourceFile, extractedDirectory)) {
                extractedDirectory.deleteRecursively()
                return null
            }
            return extractedDirectory
        }

        return copyFileToLocalStorage(sourceFile, fileName, destinationDirectory)
    }

    private fun copyKnowledgeVaultArchiveSet(sourceDirectory: File, destinationDirectory: File): File? {
        val archiveFiles = resolveSingleArchiveSetFromDirectory(sourceDirectory)
        if (archiveFiles.isEmpty()) return null

        val targetDirectory = uniqueDestinationDirectory(
            destinationDirectory,
            archiveFiles.first().name.substringBeforeLast('.', archiveFiles.first().name),
        )
        archiveFiles.forEach { source ->
            val destination = File(targetDirectory, sanitizeFileName(source.name))
            source.inputStream().use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        return File(targetDirectory, sanitizeFileName(archiveFiles.first().name))
            .takeIf(File::exists)
    }

    private fun copyLlmPackageDirectory(
        sourceDirectory: File,
        destinationDirectory: File,
        primaryFileName: String,
    ): File? {
        val targetDirectory = uniqueDestinationDirectory(
            destinationDirectory,
            primaryFileName.substringBeforeLast('.', primaryFileName),
        )
        sourceDirectory.walkTopDown()
            .filter(File::isFile)
            .forEach { source ->
                val relativePath = source.relativeTo(sourceDirectory).path
                val destination = File(targetDirectory, relativePath.replace('\\', '/'))
                destination.parentFile?.mkdirs()
                source.inputStream().use { input ->
                    destination.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
        return File(targetDirectory, sanitizeFileName(primaryFileName))
            .takeIf(File::exists)
            ?: File(targetDirectory, primaryFileName).takeIf(File::exists)
            ?: targetDirectory.walkTopDown().firstOrNull { file ->
                file.isFile && file.name.equals(primaryFileName, ignoreCase = true)
            }
    }

    private fun copyMapPackageDirectory(
        sourceDirectory: File,
        destinationDirectory: File,
        packageName: String,
    ): File? {
        val targetDirectory = uniqueDestinationDirectory(
            destinationDirectory,
            packageName.substringBeforeLast('.', packageName),
        )
        sourceDirectory.walkTopDown()
            .filter(File::isFile)
            .forEach { source ->
                val relativePath = source.relativeTo(sourceDirectory).path
                val destination = File(targetDirectory, relativePath.replace('\\', '/'))
                destination.parentFile?.mkdirs()
                source.inputStream().use { input ->
                    destination.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
        return targetDirectory.takeIf(File::exists)
    }

    private fun copyToLocalStorage(uri: Uri, fileName: String, destinationDirectory: File): File? {
        val destinationFile = uniqueDestinationFile(destinationDirectory, sanitizeFileName(fileName))
        context.contentResolver.openInputStream(uri)?.use { input ->
            destinationFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        return destinationFile
    }

    private fun copyFileToLocalStorage(sourceFile: File, fileName: String, destinationDirectory: File): File? {
        if (!sourceFile.exists() || !sourceFile.isFile) return null
        val destinationFile = uniqueDestinationFile(destinationDirectory, sanitizeFileName(fileName))
        sourceFile.inputStream().use { input ->
            destinationFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        return destinationFile
    }

    private fun extractZipToDirectory(uri: Uri, destinationDirectory: File): Boolean {
        destinationDirectory.mkdirs()
        return context.contentResolver.openInputStream(uri)?.use { inputStream ->
            ZipInputStream(BufferedInputStream(inputStream)).use { zipInput ->
                generateSequence { zipInput.nextEntry }
                    .forEach { entry ->
                        if (!writeZipEntry(destinationDirectory, zipInput, entry)) {
                            return false
                        }
                    }
            }
            true
        } ?: false
    }

    private fun extractZipFileToDirectory(sourceFile: File, destinationDirectory: File): Boolean {
        destinationDirectory.mkdirs()
        return sourceFile.inputStream().use { inputStream ->
            ZipInputStream(BufferedInputStream(inputStream)).use { zipInput ->
                generateSequence { zipInput.nextEntry }
                    .forEach { entry ->
                        if (!writeZipEntry(destinationDirectory, zipInput, entry)) {
                            return false
                        }
                    }
            }
            true
        }
    }

    private fun writeZipEntry(
        destinationDirectory: File,
        zipInput: ZipInputStream,
        entry: ZipEntry,
    ): Boolean {
        val sanitizedName = entry.name.replace('\\', '/')
        if (sanitizedName.contains("../")) return false

        val target = File(destinationDirectory, sanitizedName)
        val canonicalDestination = destinationDirectory.canonicalFile
        val canonicalTarget = target.canonicalFile
        if (!canonicalTarget.path.startsWith(canonicalDestination.path)) return false

        if (entry.isDirectory) {
            canonicalTarget.mkdirs()
            return true
        }

        canonicalTarget.parentFile?.mkdirs()
        canonicalTarget.outputStream().use { output ->
            zipInput.copyTo(output)
        }
        return true
    }

    private fun sanitizeFileName(fileName: String): String =
        fileName.replace(Regex("[^A-Za-z0-9._ -]"), "_")

    private fun isSupportedDownloadedInstall(
        uploadType: PackUploadType,
        extension: String,
        sourceFile: File,
    ): Boolean =
        (uploadType == PackUploadType.Maps && sourceFile.isDirectory) ||
            isSupportedUpload(uploadType, extension)

    private fun isSupportedUpload(uploadType: PackUploadType, extension: String): Boolean = when (uploadType) {
        PackUploadType.KnowledgeVault -> extension == "zip" || isSupportedZimFileExtension(extension)
        else -> uploadType.allowedExtensions.isEmpty() || extension in uploadType.allowedExtensions
    }

    private fun deleteKnowledgeVaultPayload(localPath: String): Boolean {
        val archiveFiles = resolveInstalledZimArchiveFiles(localPath)
        if (archiveFiles.isEmpty()) {
            val localFile = File(localPath)
            if (!localFile.exists()) return true
            return if (localFile.isDirectory) {
                localFile.deleteRecursively()
            } else {
                localFile.delete()
            }
        }

        val archiveParent = archiveFiles.firstOrNull()?.parentFile
        val deleted = archiveFiles.all { archiveFile ->
            !archiveFile.exists() || archiveFile.delete()
        }
        if (deleted && archiveParent != null && archiveParent.isDirectory && archiveParent.listFiles().isNullOrEmpty()) {
            archiveParent.delete()
        }
        return deleted && archiveFiles.none(File::exists)
    }

    private fun deleteInstalledPayload(pack: PackEntity): Boolean {
        if (pack.category == PackCategory.KnowledgeVault.name) {
            return deleteKnowledgeVaultPayload(pack.localPath)
        }
        val metadata = pack.metadataJson.toPackInstallMetadataRecord()
        val rootDirectoryPath = metadata.rootDirectoryPath.trim()
        if (rootDirectoryPath.isNotBlank()) {
            val rootDirectory = File(rootDirectoryPath)
            return !rootDirectory.exists() || rootDirectory.deleteRecursively()
        }
        val localPath = pack.localPath.trim()
        if (localPath.isBlank()) return true
        val localFile = File(localPath)
        if (!localFile.exists()) return true
        return if (localFile.isDirectory) {
            localFile.deleteRecursively()
        } else {
            localFile.delete()
        }
    }

    private fun deleteLocalPayload(localPath: String) {
        val localFile = File(localPath)
        if (!localFile.exists()) return
        if (localFile.isDirectory) {
            localFile.deleteRecursively()
        } else {
            localFile.delete()
        }
    }

    private fun uniqueDestinationFile(directory: File, fileName: String): File {
        val baseName = fileName.substringBeforeLast('.', fileName)
        val extension = fileName.substringAfterLast('.', "")
        var candidate = File(directory, fileName)
        var index = 1
        while (candidate.exists()) {
            val suffix = "-$index"
            val resolvedName = if (extension.isBlank()) {
                "$baseName$suffix"
            } else {
                "$baseName$suffix.$extension"
            }
            candidate = File(directory, resolvedName)
            index += 1
        }
        return candidate
    }

    private fun uniqueDestinationDirectory(directory: File, baseName: String): File {
        val sanitizedBaseName = sanitizeFileName(baseName)
        var candidate = File(directory, sanitizedBaseName)
        var index = 1
        while (candidate.exists()) {
            candidate = File(directory, "$sanitizedBaseName-$index")
            index += 1
        }
        candidate.mkdirs()
        return candidate
    }

    private data class FileMetadata(
        val name: String,
        val sizeBytes: Long,
    )

    data class PackInstallMetadataRecord(
        val remoteRepoId: String = "",
        val modality: String = "",
        val fitTier: String = "",
        val recommendationReason: String = "",
        val setupStatus: String = "",
        val sourceRevision: String = "",
        val rootDirectoryPath: String = "",
        val installedAtEpochMillis: Long = 0L,
        val modelFamily: String = "",
        val quantization: String = "",
        val benchmarkRecommended: Boolean = false,
    ) {
        fun toJsonString(): String = JsonObject().apply {
            addProperty("remoteRepoId", remoteRepoId)
            addProperty("modality", modality)
            addProperty("fitTier", fitTier)
            addProperty("recommendationReason", recommendationReason)
            addProperty("setupStatus", setupStatus)
            addProperty("sourceRevision", sourceRevision)
            addProperty("rootDirectoryPath", rootDirectoryPath)
            addProperty("installedAtEpochMillis", installedAtEpochMillis)
            addProperty("modelFamily", modelFamily)
            addProperty("quantization", quantization)
            addProperty("benchmarkRecommended", benchmarkRecommended)
        }.toString()
    }

    private companion object {
        const val DEFAULT_CHAT_ID = "default-chat-survival-safe-q4"
        const val DEFAULT_VISION_ID = "default-vision-smolvlm-500m"
        const val DEFAULT_WIKIPEDIA_ID = "default-kv-wikipedia-mini"
        const val DEFAULT_STREET_BASEMAP_ID = "default-map-street-detail-toronto"
        const val DEFAULT_CHAT_FILE_NAME = "Insight_Terra_Companion_Q4.gguf"
        const val LEGACY_BRANDED_CHAT_FILE_NAME = "Insight_Survival_Companion_Q4.gguf"
        const val LEGACY_DEFAULT_CHAT_FILE_NAME = "survival_safe_Q4.gguf"
        const val DEFAULT_VISION_FILE_NAME = "SmolVLM-500M-Instruct-GGUF"
        const val DEFAULT_WIKIPEDIA_FILE_NAME = "wikipedia_en_all_mini_2026-03.zim"
        const val BUNDLED_MAP_ASSET_ROOT = "bundled_maps/toronto_street_detail_v1"
        const val BUNDLED_MAP_DIRECTORY_NAME = "bundled_toronto_street_detail_v1"
    }

    private fun isVisionSupportPackName(name: String): Boolean {
        val normalized = name.lowercase()
        return VisionSupportKeywords.any(normalized::contains)
    }

    private fun isVisionSupportPack(pack: PackEntity): Boolean {
        val normalizedTags = pack.tags.lowercase()
        return pack.metadataJson.toPackInstallMetadataRecord().modality == ModelModality.Vision.name ||
            isVisionSupportPackName(pack.fileName) ||
            isVisionSupportPackName(pack.title) ||
            normalizedTags.contains("vision") ||
            normalizedTags.contains("support")
    }

    private val VisionSupportKeywords = listOf("smolvlm", "vision", "vlm", "multimodal", "mmproj")

    private suspend fun seedBundledStreetBasemapIfNeeded() {
        val installedMaps = packsDao.getByCategory(PackCategory.Maps.name)
        val hasPrimaryRenderableMap = installedMaps.any { pack ->
            pack.localPath.isNotBlank() &&
                File(pack.localPath).exists() &&
                inspectOfflineMapTarget(File(pack.localPath)).isPrimaryMapRenderable
        }
        if (hasPrimaryRenderableMap) {
            return
        }
        val bundledAssetEntries = context.assets.list(BUNDLED_MAP_ASSET_ROOT).orEmpty()
        if (bundledAssetEntries.isEmpty()) {
            return
        }

        val installRoot = File(storageManager.mapsDirectory(), BUNDLED_MAP_DIRECTORY_NAME)
        if (installRoot.exists()) {
            installRoot.deleteRecursively()
        }
        installRoot.mkdirs()
        copyAssetDirectory(
            assetPath = BUNDLED_MAP_ASSET_ROOT,
            destination = installRoot,
        )

        val validationError = renderableMapValidationErrorOrNull(installRoot)
        if (validationError != null) {
            installRoot.deleteRecursively()
            return
        }

        val sizeBytes = installRoot.walkTopDown()
            .filter(File::isFile)
            .sumOf(File::length)

        packsDao.upsert(
            PackEntity(
                id = DEFAULT_STREET_BASEMAP_ID,
                title = "Toronto Street Detail",
                fileName = BUNDLED_MAP_DIRECTORY_NAME,
                category = PackCategory.Maps.name,
                status = PackStatus.Installed.name,
                sizeBytes = sizeBytes,
                source = PackSource.BundledDefault.name,
                description = "Bundled local street-detail basemap used when no primary offline road map is installed.",
                formatSpec = "MapLibre style bundle",
                hardwareFit = "Storage bound",
                tags = "Map,Bundled,Street detail",
                localPath = installRoot.absolutePath,
                metadataJson = "",
            ),
        )
        mapPackLifecycleManager.onPackInstalled(DEFAULT_STREET_BASEMAP_ID)
    }

    private fun copyAssetDirectory(
        assetPath: String,
        destination: File,
    ) {
        val children = context.assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            destination.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            }
            return
        }

        destination.mkdirs()
        children.forEach { child ->
            copyAssetDirectory(
                assetPath = "$assetPath/$child",
                destination = File(destination, child),
            )
        }
    }
}

data class PackInstallResult(
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val mapActivation: OfflineMapActivationResult? = null,
) {
    val isSuccess: Boolean
        get() = errorMessage == null
}

private fun PackEntity.toSummary(): PackSummary {
    val metadata = metadataJson.toPackInstallMetadataRecord()
    return PackSummary(
    id = id,
    title = title,
    fileName = fileName,
    category = PackCategory.valueOf(category),
    status = PackStatus.valueOf(status),
    sizeBytes = sizeBytes,
    source = PackSource.valueOf(source),
    description = description,
    formatSpec = formatSpec,
    hardwareFit = hardwareFit,
    tags = tags.toTagList(),
    localPath = localPath,
    remoteRepoId = metadata.remoteRepoId,
    modality = metadata.modality.takeIf(String::isNotBlank)?.let(ModelModality::valueOf),
    fitTier = metadata.fitTier.takeIf(String::isNotBlank)?.let(ModelFitTier::valueOf),
    setupStatus = metadata.setupStatus.takeIf(String::isNotBlank)
        ?.let(ModelSetupStatus::valueOf)
        ?: ModelSetupStatus.NotApplicable,
    recommendationReason = metadata.recommendationReason,
    )
}

private fun String.toTagList(): List<String> = split(',')
    .map(String::trim)
    .filter(String::isNotBlank)

internal fun renderableMapValidationErrorOrNull(target: File): String? =
    inspectOfflineMapTarget(target).validationErrors.firstOrNull()

internal fun resolvePackageStoreInstallExtension(
    uploadType: PackUploadType,
    requestedFileName: String,
    sourceFile: File,
): String {
    val requestedExtension = requestedFileName.substringAfterLast('.', "").lowercase()
    if (uploadType != PackUploadType.Maps || sourceFile.isDirectory) {
        return requestedExtension
    }
    return when {
        requestedExtension == "zip" && !sourceFile.looksLikeZipArchive() && sourceFile.looksLikeJsonPayload() ->
            "json"
        requestedExtension.isBlank() && sourceFile.looksLikeJsonPayload() ->
            "json"
        else ->
            requestedExtension
    }
}

internal fun containsRenderableMapPayload(directory: File): Boolean =
    inspectOfflineMapTarget(directory).isRenderable

internal fun isMapStyleJson(file: File): Boolean =
    inspectOfflineMapTarget(file).stylePath != null

internal fun isGeoJsonPayload(file: File): Boolean =
    inspectOfflineMapTarget(file).overlayPath != null

private fun File.looksLikeZipArchive(): Boolean = runCatching {
    if (!exists() || !isFile) return@runCatching false
    inputStream().use { input ->
        val signature = ByteArray(4)
        if (input.read(signature) != 4) return@use false
        signature[0] == 0x50.toByte() &&
            signature[1] == 0x4B.toByte() &&
            signature[2] in setOf(0x03.toByte(), 0x05.toByte(), 0x07.toByte()) &&
            signature[3] in setOf(0x04.toByte(), 0x06.toByte(), 0x08.toByte())
    }
}.getOrDefault(false)

private fun File.looksLikeJsonPayload(): Boolean = runCatching {
    if (!exists() || !isFile) return@runCatching false
    inputStream().buffered().use { input ->
        var next = input.read()
        while (next >= 0) {
            val candidate = next.toChar()
            if (!candidate.isWhitespace()) {
                return@use candidate == '{' || candidate == '['
            }
            next = input.read()
        }
        false
    }
}.getOrDefault(false)

private fun String.toPackInstallMetadataRecord(): PacksRepository.PackInstallMetadataRecord = runCatching {
    if (isBlank()) return@runCatching PacksRepository.PackInstallMetadataRecord()
    val json = JsonParser.parseString(this).takeIf { it.isJsonObject }?.asJsonObject
        ?: return@runCatching PacksRepository.PackInstallMetadataRecord()
    PacksRepository.PackInstallMetadataRecord(
        remoteRepoId = json.stringOrEmpty("remoteRepoId"),
        modality = json.stringOrEmpty("modality"),
        fitTier = json.stringOrEmpty("fitTier"),
        recommendationReason = json.stringOrEmpty("recommendationReason"),
        setupStatus = json.stringOrEmpty("setupStatus"),
        sourceRevision = json.stringOrEmpty("sourceRevision"),
        rootDirectoryPath = json.stringOrEmpty("rootDirectoryPath"),
        installedAtEpochMillis = json.longOrDefault("installedAtEpochMillis"),
        modelFamily = json.stringOrEmpty("modelFamily"),
        quantization = json.stringOrEmpty("quantization"),
        benchmarkRecommended = json.booleanOrDefault("benchmarkRecommended"),
    )
}.getOrDefault(PacksRepository.PackInstallMetadataRecord())

private fun JsonObject.stringOrEmpty(name: String): String = get(name)?.takeIf { !it.isJsonNull }?.asString.orEmpty()

private fun JsonObject.longOrDefault(name: String): Long = get(name)?.takeIf { !it.isJsonNull }?.asLong ?: 0L

private fun JsonObject.booleanOrDefault(name: String): Boolean =
    get(name)?.takeIf { !it.isJsonNull }?.asBoolean ?: false
