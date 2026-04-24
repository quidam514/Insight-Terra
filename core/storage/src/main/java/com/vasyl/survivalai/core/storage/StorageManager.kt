package com.vasyl.survivalai.core.storage

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun appStorageRoot(): File = context.filesDir

    fun modelsDirectory(): File = File(appStorageRoot(), "models").apply { mkdirs() }

    fun agentModelsDirectory(): File = File(modelsDirectory(), "agents").apply { mkdirs() }

    fun supportModelsDirectory(): File = File(modelsDirectory(), "support_models").apply { mkdirs() }

    fun visionSupportModelsDirectory(): File = File(supportModelsDirectory(), "vision").apply { mkdirs() }

    fun mapsDirectory(): File = File(appStorageRoot(), "maps").apply { mkdirs() }

    fun mapSnapshotsDirectory(): File = File(mapsDirectory(), "snapshots").apply { mkdirs() }

    fun knowledgeVaultRootDirectory(): File = File(appStorageRoot(), "knowledge_vault").apply { mkdirs() }

    fun knowledgeVaultPackagesDirectory(): File = File(knowledgeVaultRootDirectory(), "packages").apply { mkdirs() }

    fun knowledgeVaultDocumentsDirectory(): File = File(knowledgeVaultRootDirectory(), "documents").apply { mkdirs() }

    fun uploadsDirectory(): File = File(appStorageRoot(), "uploads").apply { mkdirs() }

    fun uploadsDocumentsDirectory(): File = File(uploadsDirectory(), "documents").apply { mkdirs() }

    fun uploadsPicturesDirectory(): File = File(uploadsDirectory(), "pictures").apply { mkdirs() }

    fun chatExportsDirectory(): File = File(appStorageRoot(), "chat_exports").apply { mkdirs() }

    fun diagnosticsDirectory(): File = File(appStorageRoot(), "diagnostics").apply { mkdirs() }

    fun plantIdDirectory(): File = File(appStorageRoot(), "plant_id").apply { mkdirs() }

    fun plantIdAssetsDirectory(): File = File(plantIdDirectory(), "assets").apply { mkdirs() }

    fun plantIdCacheDirectory(): File = File(plantIdDirectory(), "cache").apply { mkdirs() }

    fun llmDirectory(): File = agentModelsDirectory()

    fun knowledgeVaultDirectory(): File = knowledgeVaultPackagesDirectory()

    fun vaultDirectory(): File = knowledgeVaultDocumentsDirectory()

    fun visionDirectory(): File = visionSupportModelsDirectory()
}
