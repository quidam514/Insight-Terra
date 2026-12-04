package com.vasyl.survivalai.core.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.dao.VaultDao
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity
import com.vasyl.survivalai.core.storage.StorageManager
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Singleton
class VaultRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vaultDao: VaultDao,
    private val packsDao: PacksDao,
    private val storageManager: StorageManager,
) {
    init {
        PDFBoxResourceLoader.init(context)
    }

    fun observeDocuments(): Flow<List<VaultDocumentEntity>> = vaultDao.observeAll()

    suspend fun removeDocument(documentId: String): String = withContext(Dispatchers.IO) {
        val document = vaultDao.observeAll()
            .first()
            .firstOrNull { it.id == documentId }
            ?: return@withContext "The selected document is no longer available."
        document.localPath.takeIf(String::isNotBlank)?.let { localPath ->
            val localFile = File(localPath)
            if (localFile.exists() && !localFile.delete()) {
                return@withContext "Unable to remove ${document.name} from local storage."
            }
        }
        vaultDao.deleteById(documentId)
        ""
    }

    suspend fun readDocument(document: VaultDocumentEntity): VaultDocumentReadResult = withContext(Dispatchers.IO) {
        val localFile = document.localPath.takeIf(String::isNotBlank)?.let(::File)
            ?: return@withContext VaultDocumentReadResult(
                title = document.name,
                formatLabel = "Unavailable",
                content = "",
                error = "This file is not available in local app storage.",
            )
        if (!localFile.exists() || !localFile.canRead()) {
            return@withContext VaultDocumentReadResult(
                title = document.name,
                formatLabel = localFile.extension.uppercase().ifBlank { "Document" },
                content = "",
                error = "The imported file is missing or cannot be read from local storage.",
            )
        }

        val extension = document.name.substringAfterLast('.', "").lowercase()
        val formatLabel = when (extension) {
            "pdf" -> "PDF"
            "docx" -> "DOCX"
            "txt" -> "TXT"
            "md" -> "Markdown"
            "json" -> "JSON"
            "csv" -> "CSV"
            "log" -> "LOG"
            "xml" -> "XML"
            else -> extension.uppercase().ifBlank { "Document" }
        }
        val content = extractDocumentText(extension, localFile)
        if (content.isBlank()) {
            return@withContext VaultDocumentReadResult(
                title = document.name,
                formatLabel = formatLabel,
                content = "",
                error = "A readable text view is not available for this file yet.",
            )
        }

        VaultDocumentReadResult(
            title = document.name,
            formatLabel = formatLabel,
            content = content,
        )
    }

    suspend fun importDocument(uri: Uri, tags: List<String>): String = withContext(Dispatchers.IO) {
        val metadata = resolveMetadata(uri)
        val extension = metadata.name.substringAfterLast('.', "").lowercase()
        if (extension !in SupportedExtensions) {
            val unsupportedMessage = "Supported document imports: pdf, doc, docx, txt, md. " +
                "Use Package Manager for .zim knowledge packages."
            return@withContext unsupportedMessage
        }
        val maxBytes = maxVaultImportBytes(extension)
        if (metadata.sizeBytes > maxBytes) {
            return@withContext vaultImportTooLargeMessage(maxBytes)
        }

        val localFile = copyToLocalStorage(
            uri = uri,
            fileName = metadata.name,
            directory = storageManager.knowledgeVaultDocumentsDirectory(),
            maxBytes = maxBytes,
        )
            ?: return@withContext "Unable to access the selected document for local import."

        val excerpt = extractExcerpt(extension, localFile)

        vaultDao.upsert(
            VaultDocumentEntity(
                id = UUID.randomUUID().toString(),
                name = metadata.name,
                mimeType = metadata.mimeType,
                status = if (excerpt.isBlank()) "Metadata indexed" else "RAG ready",
                importedAt = System.currentTimeMillis(),
                sizeBytes = metadata.sizeBytes,
                tags = tags.joinToString(","),
                ragEnabled = true,
                sourceUri = uri.toString(),
                localPath = localFile.absolutePath,
                excerpt = excerpt,
            ),
        )
        ""
    }

    suspend fun ingestChatDocument(uri: Uri): ChatDocumentIngestResult? = withContext(Dispatchers.IO) {
        val metadata = resolveMetadata(uri)
        val extension = metadata.name.substringAfterLast('.', "").lowercase()
        val maxBytes = maxVaultImportBytes(extension)
        if (metadata.sizeBytes > maxBytes) {
            return@withContext null
        }
        val localFile = copyToLocalStorage(
            uri = uri,
            fileName = metadata.name,
            directory = storageManager.uploadsDocumentsDirectory(),
            maxBytes = maxBytes,
        ) ?: return@withContext null
        val excerpt = extractExcerpt(extension, localFile)
        val ragEligible = extension in ChatSupportedExtensions

        vaultDao.upsert(
            VaultDocumentEntity(
                id = UUID.randomUUID().toString(),
                name = metadata.name,
                mimeType = metadata.mimeType,
                status = when {
                    !ragEligible -> "Chat upload archived"
                    excerpt.isBlank() -> "Chat upload indexed"
                    else -> "Chat upload RAG ready"
                },
                importedAt = System.currentTimeMillis(),
                sizeBytes = metadata.sizeBytes,
                tags = "Chat Upload,Uploads",
                ragEnabled = ragEligible,
                sourceUri = uri.toString(),
                localPath = localFile.absolutePath,
                excerpt = excerpt,
            ),
        )

        ChatDocumentIngestResult(
            fileName = metadata.name,
            mimeType = metadata.mimeType,
            sizeBytes = metadata.sizeBytes,
            localPath = localFile.absolutePath,
            excerpt = excerpt,
            ragIndexed = ragEligible,
        )
    }

    suspend fun buildRagContext(query: String = "", maxChars: Int = 2_800): String {
        val documents = rankDocuments(vaultDao.getAllRagDocuments(), query)
        val knowledgePackages = packsDao.getByCategory(PackCategory.KnowledgeVault.name)
        if (documents.isEmpty() && knowledgePackages.isEmpty()) return ""

        val builder = StringBuilder()
        rankPackages(knowledgePackages, query).take(4).forEach { pack ->
            builder.append(buildKnowledgePackageContext(pack)).append('\n')
        }

        documents.forEach { document ->
            val tags = document.tags.split(',')
                .map(String::trim)
                .filter(String::isNotBlank)
                .joinToString()

            builder.append("Vault source: ")
                .append(document.name)
                .append('\n')

            if (tags.isNotBlank()) {
                builder.append("Tags: ").append(tags).append('\n')
            }

            if (document.excerpt.isNotBlank()) {
                builder.append("Excerpt: ").append(document.excerpt.trim()).append('\n')
            } else {
                builder.append("Excerpt: Metadata-only import. Use document title and tags as retrieval anchors.\n")
            }
            builder.append('\n')
        }

        return builder.toString().trim().take(maxChars)
    }

    private fun resolveMetadata(uri: Uri): FileMetadata {
        val resolver = context.contentResolver
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0) cursor.getLong(sizeIndex) else 0L
                if (!name.isNullOrBlank()) {
                    val mimeType = resolver.getType(uri) ?: mimeFromName(name)
                    return FileMetadata(name = name, sizeBytes = size, mimeType = mimeType)
                }
            }
        }

        val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "vault-import"
        return FileMetadata(
            name = fallbackName,
            sizeBytes = 0L,
            mimeType = mimeFromName(fallbackName),
        )
    }

    private fun copyToLocalStorage(
        uri: Uri,
        fileName: String,
        directory: File,
        maxBytes: Long,
    ): File? {
        val destination = uniqueDestinationFile(
            directory = directory,
            fileName = sanitizeFileName(fileName),
        )
        context.contentResolver.openInputStream(uri)?.use { input ->
            destination.outputStream().use { output ->
                copyBoundedVaultInput(input, output, maxBytes)
            }
        } ?: return null
        return destination
    }

    private fun extractExcerpt(extension: String, file: File): String =
        extractDocumentText(extension, file).normalizeExcerpt()

    private fun extractDocumentText(extension: String, file: File): String = when (extension) {
        "pdf" -> readPdfText(file)
        "txt", "md", "json", "csv", "log", "xml" -> readPlainText(file)
        "docx" -> readDocxText(file)
        else -> ""
    }

    private fun readPdfText(file: File): String = runCatching {
        PDDocument.load(file).use { document ->
            PDFTextStripper().getText(document).normalizeDocumentText()
        }
    }.getOrDefault("")

    private fun readPlainText(file: File): String = file.bufferedReader().use { reader ->
        reader.readText().normalizeDocumentText()
    }

    private fun readDocxText(file: File): String {
        val bytes = file.inputStream().use { input ->
            ZipInputStream(input).use { zip ->
                var xmlBytes: ByteArray? = null
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == "word/document.xml") {
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                        xmlBytes = output.toByteArray()
                        break
                    }
                }
                xmlBytes
            }
        } ?: return ""

        return bytes.decodeToString()
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .normalizeDocumentText()
    }

    private fun sanitizeFileName(fileName: String): String =
        fileName.replace(Regex("[^A-Za-z0-9._ -]"), "_")

    private fun uniqueDestinationFile(directory: File, fileName: String): File {
        val baseName = fileName.substringBeforeLast('.', fileName)
        val extension = fileName.substringAfterLast('.', "")
        var candidate = File(directory, fileName)
        var index = 1
        while (candidate.exists()) {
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

    private fun mimeFromName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "doc" -> "application/msword"
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "txt" -> "text/plain"
        "md" -> "text/markdown"
        "json" -> "application/json"
        "csv" -> "text/csv"
        "log" -> "text/plain"
        "xml" -> "application/xml"
        else -> "application/octet-stream"
    }

    private fun rankDocuments(
        documents: List<VaultDocumentEntity>,
        query: String,
    ): List<VaultDocumentEntity> {
        val terms = queryTerms(query)
        return documents.sortedWith(
            compareByDescending<VaultDocumentEntity> { scoreDocument(it, terms) }
                .thenByDescending { it.importedAt },
        )
    }

    private fun rankPackages(
        packages: List<PackEntity>,
        query: String,
    ): List<PackEntity> {
        val terms = queryTerms(query)
        return packages.sortedWith(
            compareByDescending<PackEntity> { pack ->
                if (terms.isEmpty()) 0 else {
                    val haystack = listOf(pack.title, pack.fileName, pack.tags, pack.description)
                        .joinToString(" ")
                        .lowercase()
                    terms.fold(0) { score, term ->
                        score + if (haystack.contains(term)) 10 else 0
                    }
                }
            }.thenByDescending { it.sizeBytes },
        )
    }

    private fun queryTerms(query: String): List<String> = query.lowercase()
        .split(Regex("[^a-z0-9]+"))
        .map(String::trim)
        .filter { it.length >= 3 && it !in StopWords }
        .distinct()

    private fun scoreDocument(document: VaultDocumentEntity, terms: List<String>): Int {
        if (terms.isEmpty()) return 0

        val name = document.name.lowercase()
        val tags = document.tags.lowercase()
        val excerpt = document.excerpt.lowercase()
        return terms.sumOf { term ->
            var score = 0
            if (name.contains(term)) score += 18
            if (tags.contains(term)) score += 12
            if (excerpt.contains(term)) score += 6
            score
        }
    }

    private data class FileMetadata(
        val name: String,
        val sizeBytes: Long,
        val mimeType: String,
    )

    private companion object {
        val SupportedExtensions = setOf("pdf", "doc", "docx", "txt", "md")
        val ChatSupportedExtensions = SupportedExtensions + setOf("json", "csv", "log", "xml")
        val StopWords = setOf("the", "and", "for", "with", "from", "into", "about", "that", "this", "when", "where", "what")
    }
}

data class ChatDocumentIngestResult(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localPath: String,
    val excerpt: String,
    val ragIndexed: Boolean,
)

data class VaultDocumentReadResult(
    val title: String,
    val formatLabel: String,
    val content: String,
    val error: String? = null,
)

private fun String.normalizeDocumentText(): String = lineSequence()
    .map { line -> line.replace(Regex("\\s+"), " ").trim() }
    .joinToString("\n")
    .replace(Regex("\\n{3,}"), "\n\n")
    .trim()

private fun String.normalizeExcerpt(): String = normalizeDocumentText()
    .trim()
    .take(1_200)

internal fun maxVaultImportBytes(extension: String): Long = when (extension.lowercase()) {
    "pdf", "doc", "docx" -> MAX_BINARY_VAULT_IMPORT_BYTES
    else -> MAX_TEXT_VAULT_IMPORT_BYTES
}

internal fun copyBoundedVaultInput(
    input: InputStream,
    output: OutputStream,
    maxBytes: Long,
) {
    require(maxBytes > 0L) { "maxBytes must be positive." }
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var totalBytes = 0L
    while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        totalBytes += read
        if (totalBytes > maxBytes) {
            error(vaultImportTooLargeMessage(maxBytes))
        }
        output.write(buffer, 0, read)
    }
}

internal fun vaultImportTooLargeMessage(maxBytes: Long): String =
    "Selected document is too large. Vault imports support files up to ${maxBytes / BYTES_PER_MIB} MB."

internal fun buildKnowledgePackageContext(pack: PackEntity): String {
    val tags = pack.tags.split(',')
        .map(String::trim)
        .filter(String::isNotBlank)
        .joinToString()

    return buildString {
        append("Knowledge package: ")
            .append(pack.title)
            .append('\n')
        append("Package file: ")
            .append(pack.fileName)
            .append('\n')
        if (tags.isNotBlank()) {
            append("Tags: ").append(tags).append('\n')
        }
        append("Agent context awareness: installed package metadata is available for offline-source awareness. ")
        append("Use imported document excerpts for cited retrieval; treat ZIM packages as available offline sources ")
        append("whose article text must be opened by a vault reader before citation.")
        append('\n')
    }
}

private const val BYTES_PER_MIB = 1024L * 1024L
private const val MAX_TEXT_VAULT_IMPORT_BYTES = 8L * BYTES_PER_MIB
private const val MAX_BINARY_VAULT_IMPORT_BYTES = 32L * BYTES_PER_MIB
