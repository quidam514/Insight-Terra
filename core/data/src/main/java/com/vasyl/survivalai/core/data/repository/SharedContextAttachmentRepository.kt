package com.vasyl.survivalai.core.data.repository

import android.graphics.Bitmap
import com.vasyl.survivalai.core.common.model.SharedContextAttachment
import com.vasyl.survivalai.core.common.model.SharedContextAttachmentType
import com.vasyl.survivalai.core.storage.StorageManager
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

@Singleton
class SharedContextAttachmentRepository @Inject constructor(
    private val storageManager: StorageManager,
) {
    private val pendingAttachments = MutableStateFlow<List<SharedContextAttachment>>(emptyList())

    fun observePendingAttachments(): StateFlow<List<SharedContextAttachment>> = pendingAttachments.asStateFlow()

    fun replacePendingAttachments(attachments: List<SharedContextAttachment>) {
        pendingAttachments.value = attachments.distinctBy(SharedContextAttachment::id)
    }

    fun mergePendingAttachments(attachments: List<SharedContextAttachment>) {
        if (attachments.isEmpty()) return
        pendingAttachments.update { current ->
            (current + attachments).distinctBy(SharedContextAttachment::id)
        }
    }

    fun clearPendingAttachments() {
        val attachmentsToDelete = pendingAttachments.value
        pendingAttachments.value = emptyList()
        attachmentsToDelete.forEach(::deleteLocalPayload)
    }

    fun removePendingAttachment(attachmentId: String) {
        var removedAttachments = emptyList<SharedContextAttachment>()
        pendingAttachments.update { current ->
            removedAttachments = current.filter { it.id == attachmentId }
            current.filterNot { it.id == attachmentId }
        }
        removedAttachments.forEach(::deleteLocalPayload)
    }

    fun queueLocationAttachment(
        name: String,
        contextSummary: String,
    ): SharedContextAttachment {
        return queueTextAttachment(
            name = name,
            type = SharedContextAttachmentType.Location,
            contextSummary = contextSummary,
        )
    }

    fun queueNavigationAttachment(
        name: String,
        contextSummary: String,
    ): SharedContextAttachment {
        return queueTextAttachment(
            name = name,
            type = SharedContextAttachmentType.Navigation,
            contextSummary = contextSummary,
        )
    }

    suspend fun queueMapSnapshotAttachment(
        bitmap: Bitmap,
        name: String,
        contextSummary: String,
    ): SharedContextAttachment = withContext(Dispatchers.IO) {
        val destination = uniqueSnapshotFile(name)
        destination.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        val attachment = SharedContextAttachment(
            id = UUID.randomUUID().toString(),
            name = destination.name,
            type = SharedContextAttachmentType.MapSnapshot,
            contextSummary = contextSummary,
            localPath = destination.absolutePath,
            createdAtEpochMillis = System.currentTimeMillis(),
        )
        pendingAttachments.update { current -> current + attachment }
        attachment
    }

    private fun uniqueSnapshotFile(name: String): File {
        val directory = storageManager.mapSnapshotsDirectory()
        val sanitizedName = sanitizeFileName(name)
        var candidate = File(directory, sanitizedName)
        var index = 1
        while (candidate.exists()) {
            val baseName = sanitizedName.substringBeforeLast('.', sanitizedName)
            val extension = sanitizedName.substringAfterLast('.', "")
            val resolvedName = if (extension.isBlank()) {
                "$baseName-$index"
            } else {
                "$baseName-$index.$extension"
            }
            candidate = File(directory, resolvedName)
            index += 1
        }
        return candidate
    }

    private fun queueTextAttachment(
        name: String,
        type: SharedContextAttachmentType,
        contextSummary: String,
    ): SharedContextAttachment {
        val attachment = SharedContextAttachment(
            id = UUID.randomUUID().toString(),
            name = name,
            type = type,
            contextSummary = contextSummary,
            localPath = "",
            createdAtEpochMillis = System.currentTimeMillis(),
        )
        pendingAttachments.update { current -> current + attachment }
        return attachment
    }

    private fun deleteLocalPayload(attachment: SharedContextAttachment) {
        val localPath = attachment.localPath.trim()
        if (localPath.isBlank()) return

        val localFile = File(localPath)
        if (!localFile.exists()) return

        if (localFile.isDirectory) {
            localFile.deleteRecursively()
        } else {
            localFile.delete()
        }
    }

    private fun sanitizeFileName(fileName: String): String =
        fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
