package com.vasyl.survivalai.core.data.plant

import android.content.Context
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.PlantAssetStatus
import com.vasyl.survivalai.core.common.model.PlantFeatureAssetDescriptor
import com.vasyl.survivalai.core.common.model.PlantFeatureAssetFileDescriptor
import com.vasyl.survivalai.core.common.model.PlantInstalledAssetBundle
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.storage.StorageManager
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class PlantIdAssetManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: AppPreferencesRepository,
    private val storageManager: StorageManager,
) {
    fun observeStatus(): Flow<PlantAssetStatus> = preferencesRepository.observePreferences().map { prefs ->
        PlantAssetStatus(
            enabled = prefs.plantIdEnabled,
            toolEnabled = prefs.plantIdToolEnabled,
            installState = prefs.plantIdInstallState,
            assetVersion = prefs.plantIdAssetVersion,
            checksum = prefs.plantIdAssetChecksum,
            sourceChannel = prefs.plantIdAssetSourceChannel,
            installedAt = prefs.plantIdInstalledAt,
            lastVerifiedAt = prefs.plantIdLastVerifiedAt,
        )
    }

    suspend fun bundledDescriptor(): PlantFeatureAssetDescriptor = withContext(Dispatchers.IO) {
        val manifest = context.assets.open(BUNDLED_MANIFEST_PATH).bufferedReader().use { it.readText() }
        manifest.toPlantFeatureAssetDescriptor()
    }

    suspend fun getInstalledBundleOrNull(): PlantInstalledAssetBundle? = withContext(Dispatchers.IO) {
        val descriptor = bundledDescriptor()
        val installRoot = File(storageManager.plantIdAssetsDirectory(), descriptor.version)
        val modelFile = File(installRoot, descriptor.modelFileName)
        val labelsFile = File(installRoot, descriptor.labelsFileName)
        if (!installRoot.exists() || !modelFile.exists() || !labelsFile.exists()) {
            null
        } else {
            PlantInstalledAssetBundle(
                descriptor = descriptor,
                installRootPath = installRoot.absolutePath,
                modelPath = modelFile.absolutePath,
                labelsPath = labelsFile.absolutePath,
            )
        }
    }

    suspend fun isReady(): Boolean {
        val status = observeStatus().first()
        if (status.installState != PlantAssetInstallState.Ready) {
            return false
        }
        return verifyInstalledAssets()
    }

    suspend fun verifyInstalledAssets(): Boolean = withContext(Dispatchers.IO) {
        val descriptor = bundledDescriptor()
        val installRoot = File(storageManager.plantIdAssetsDirectory(), descriptor.version)
        val allFilesValid = descriptor.files.all { fileDescriptor ->
            val file = File(installRoot, fileDescriptor.fileName)
            file.exists() &&
                file.length() == fileDescriptor.sizeBytes &&
                file.sha256() == fileDescriptor.checksum
        }
        val now = System.currentTimeMillis()
        if (allFilesValid) {
            preferencesRepository.setPlantIdAssetState(
                installState = PlantAssetInstallState.Ready,
                assetVersion = descriptor.version,
                checksum = descriptor.checksum,
                sourceChannel = descriptor.sourceChannel,
                installedAt = observeStatus().first().installedAt ?: now,
                lastVerifiedAt = now,
            )
        } else {
            preferencesRepository.setPlantIdAssetState(
                installState = PlantAssetInstallState.Failed,
                assetVersion = descriptor.version,
                checksum = descriptor.checksum,
                sourceChannel = descriptor.sourceChannel,
                installedAt = null,
                lastVerifiedAt = now,
            )
        }
        allFilesValid
    }

    suspend fun installBundledAssets(
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): String = withContext(Dispatchers.IO) {
        val descriptor = bundledDescriptor()
        val installRoot = File(storageManager.plantIdAssetsDirectory(), descriptor.version)
        val stagingRoot = File(storageManager.plantIdCacheDirectory(), descriptor.version)
        installRoot.deleteRecursively()
        stagingRoot.deleteRecursively()
        installRoot.mkdirs()
        stagingRoot.mkdirs()
        preferencesRepository.setPlantIdAssetState(
            installState = PlantAssetInstallState.Installing,
            assetVersion = descriptor.version,
            checksum = descriptor.checksum,
            sourceChannel = descriptor.sourceChannel,
            installedAt = null,
            lastVerifiedAt = null,
        )
        val totalBytes = descriptor.files.sumOf { it.sizeBytes }.coerceAtLeast(1L)
        var copiedBytes = 0L
        return@withContext runCatching {
            descriptor.files.forEach { fileDescriptor ->
                val assetPath = "$BUNDLED_ASSET_ROOT/${descriptor.version}/${fileDescriptor.fileName}"
                val destination = File(stagingRoot, fileDescriptor.fileName)
                destination.parentFile?.mkdirs()
                context.assets.open(assetPath).use { input ->
                    destination.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            copiedBytes += read
                            onProgress(
                                copiedBytes / totalBytes.toFloat(),
                                "Installing ${descriptor.displayName}",
                            )
                        }
                    }
                }
                if (destination.length() != fileDescriptor.sizeBytes || destination.sha256() != fileDescriptor.checksum) {
                    error("${fileDescriptor.fileName} failed verification during Plant ID asset install.")
                }
            }
            copyDirectoryContents(stagingRoot, installRoot)
            val now = System.currentTimeMillis()
            preferencesRepository.setPlantIdAssetState(
                installState = PlantAssetInstallState.Ready,
                assetVersion = descriptor.version,
                checksum = descriptor.checksum,
                sourceChannel = descriptor.sourceChannel,
                installedAt = now,
                lastVerifiedAt = now,
            )
            ""
        }.getOrElse { throwable ->
            installRoot.deleteRecursively()
            stagingRoot.deleteRecursively()
            preferencesRepository.setPlantIdAssetState(
                installState = PlantAssetInstallState.Failed,
                assetVersion = descriptor.version,
                checksum = descriptor.checksum,
                sourceChannel = descriptor.sourceChannel,
                installedAt = null,
                lastVerifiedAt = System.currentTimeMillis(),
            )
            throwable.message ?: "Plant ID assets could not be installed."
        }.also {
            stagingRoot.deleteRecursively()
        }
    }

    suspend fun removeInstalledAssets(): String = withContext(Dispatchers.IO) {
        val descriptor = bundledDescriptor()
        val installRoot = File(storageManager.plantIdAssetsDirectory(), descriptor.version)
        if (installRoot.exists() && !installRoot.deleteRecursively()) {
            return@withContext "Unable to remove installed Plant ID assets."
        }
        preferencesRepository.clearPlantIdAssetState()
        ""
    }

    private fun File.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun copyDirectoryContents(sourceRoot: File, destinationRoot: File) {
        sourceRoot.walkTopDown().forEach { source ->
            if (source == sourceRoot) {
                return@forEach
            }
            val relativePath = source.relativeTo(sourceRoot)
            val destination = File(destinationRoot, relativePath.path)
            if (source.isDirectory) {
                destination.mkdirs()
            } else {
                destination.parentFile?.mkdirs()
                source.copyTo(destination, overwrite = true)
            }
        }
    }

    private companion object {
        const val BUNDLED_ASSET_ROOT = "plant_id_seed"
        const val BUNDLED_MANIFEST_PATH = "$BUNDLED_ASSET_ROOT/manifest.json"
    }
}

internal fun String.toPlantFeatureAssetDescriptor(): PlantFeatureAssetDescriptor {
    val json = JsonParser.parseString(this).asJsonObject
    return PlantFeatureAssetDescriptor(
        assetId = json.stringOrEmpty("assetId"),
        assetType = json.stringOrEmpty("assetType"),
        displayName = json.stringOrEmpty("displayName"),
        summary = json.stringOrEmpty("summary"),
        version = json.stringOrEmpty("version"),
        revision = json.stringOrEmpty("revision"),
        sizeBytes = json.longOrDefault("sizeBytes"),
        checksum = json.stringOrEmpty("checksum"),
        requiredAppVersion = json.stringOrEmpty("requiredAppVersion"),
        storageFootprintBytes = json.longOrDefault("storageFootprintBytes"),
        sourceChannel = json.stringOrEmpty("sourceChannel"),
        modelFileName = json.stringOrEmpty("modelFileName"),
        labelsFileName = json.stringOrEmpty("labelsFileName"),
        files = json.fileDescriptors("files"),
    )
}

private fun JsonObject.fileDescriptors(name: String): List<PlantFeatureAssetFileDescriptor> = buildList {
    val items = jsonArrayOrNull(name) ?: return@buildList
    for (element in items) {
        val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        add(
            PlantFeatureAssetFileDescriptor(
                fileName = item.stringOrEmpty("fileName"),
                sizeBytes = item.longOrDefault("sizeBytes"),
                checksum = item.stringOrEmpty("checksum"),
            ),
        )
    }
}

private fun JsonObject.stringOrEmpty(name: String): String = get(name)
    ?.takeUnless { it.isJsonNull }
    ?.asString
    .orEmpty()

private fun JsonObject.longOrDefault(name: String, default: Long = 0L): Long = get(name)
    ?.takeUnless { it.isJsonNull }
    ?.let { runCatching { it.asLong }.getOrNull() }
    ?: default

private fun JsonObject.jsonArrayOrNull(name: String): JsonArray? = get(name)
    ?.takeIf { it.isJsonArray }
    ?.asJsonArray
