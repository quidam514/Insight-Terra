package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.PlantAssetsRequiredCardData
import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantRecognitionSource
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import com.vasyl.survivalai.core.common.model.VisionAnalysis
import com.vasyl.survivalai.core.data.db.dao.ChatDao
import com.vasyl.survivalai.core.data.db.dao.ChatSessionListRow
import com.vasyl.survivalai.core.data.db.entity.ChatMessageEntity
import com.vasyl.survivalai.core.data.db.entity.ChatSessionEntity
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

const val DEFAULT_CHAT_SESSION_TITLE_PREFIX = "New chat"

/** Prefix used before the title was renamed; sessions saved with it still count as untitled. */
const val LEGACY_CHAT_SESSION_TITLE_PREFIX = "Field Session"

fun isDefaultChatSessionTitle(title: String): Boolean {
    val trimmed = title.trim()
    return trimmed.startsWith(DEFAULT_CHAT_SESSION_TITLE_PREFIX) ||
        trimmed.startsWith(LEGACY_CHAT_SESSION_TITLE_PREFIX)
}

private val legacyTimestampTitle = Regex("^" + Regex.escape(LEGACY_CHAT_SESSION_TITLE_PREFIX) + " [0-9]{6,}$")

/** Earlier versions titled new chats with a raw epoch timestamp; show those as a plain default instead. */
fun displayChatSessionTitle(title: String): String =
    if (legacyTimestampTitle.matches(title.trim())) DEFAULT_CHAT_SESSION_TITLE_PREFIX else title

private const val ATTACHMENT_DRIVEN_PROMPT_MARKER = "[Attachment-driven prompt]"

data class ChatSessionSummary(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class ChatSessionHistoryItem(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastMessagePreview: String,
    val lastMessageTimestamp: Long?,
    val messageCount: Int,
)

data class ChatMessage(
    val id: Long,
    val role: String,
    val content: String,
    val messageType: ChatMessageType,
    val draftAttachments: List<DraftChatAttachment> = emptyList(),
    val plantIdentificationCard: PlantIdentificationCardData? = null,
    val plantAssetsRequiredCard: PlantAssetsRequiredCardData? = null,
    val timestamp: Long,
)

@Singleton
class ChatRepository @Inject constructor(
    private val chatDao: ChatDao,
) {
    suspend fun getOrCreateLatestSession(): Long {
        val latest = chatDao.latestSession()
        return if (latest != null) {
            latest.id
        } else {
            createSession()
        }
    }

    suspend fun createSession(title: String = defaultSessionTitle()): Long {
        val now = System.currentTimeMillis()
        return chatDao.insertSession(
            ChatSessionEntity(
                title = title,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun appendMessage(
        sessionId: Long,
        role: String,
        content: String,
        messageType: ChatMessageType = ChatMessageType.Text,
        metadataJson: String = "",
    ): Long {
        val now = System.currentTimeMillis()
        val insertedId = chatDao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                content = content,
                messageType = messageType.name,
                metadataJson = metadataJson,
                timestamp = now,
            ),
        )
        chatDao.touchSession(sessionId, now)
        return insertedId
    }

    fun observeMessages(sessionId: Long): Flow<List<ChatMessage>> = chatDao.observeMessages(sessionId)
        .map { entities -> entities.map(::toChatMessage) }

    fun observeSessions(): Flow<List<ChatSessionHistoryItem>> = chatDao.observeSessions()
        .map { rows -> rows.map(::toChatSessionHistoryItem) }

    suspend fun getMessages(sessionId: Long): List<ChatMessage> = chatDao.getMessages(sessionId).map(::toChatMessage)

    suspend fun getSessionSummary(sessionId: Long): ChatSessionSummary? = chatDao.getSession(sessionId)?.let { session ->
        ChatSessionSummary(
            id = session.id,
            title = displayChatSessionTitle(session.title),
            createdAt = session.createdAt,
            updatedAt = session.updatedAt,
        )
    }

    suspend fun renameSession(sessionId: Long, title: String) {
        chatDao.updateSessionTitle(sessionId, title)
        chatDao.touchSession(sessionId, System.currentTimeMillis())
    }

    suspend fun clearSession(sessionId: Long) {
        chatDao.clearSessionMessages(sessionId)
        chatDao.touchSession(sessionId, System.currentTimeMillis())
    }

    suspend fun deleteMessagesFrom(sessionId: Long, fromMessageId: Long) {
        chatDao.deleteMessagesFrom(sessionId, fromMessageId)
        chatDao.touchSession(sessionId, System.currentTimeMillis())
    }

    suspend fun deleteSession(sessionId: Long) {
        chatDao.deleteSession(sessionId)
    }

    suspend fun getPlantIdentificationCards(sessionId: Long): List<PlantIdentificationCardData> =
        getMessages(sessionId).mapNotNull { it.plantIdentificationCard }

    private fun toChatMessage(entity: ChatMessageEntity): ChatMessage {
        val messageType = runCatching { ChatMessageType.valueOf(entity.messageType) }.getOrDefault(ChatMessageType.Text)
        return ChatMessage(
            id = entity.id,
            role = entity.role,
            content = entity.content,
            messageType = messageType,
            draftAttachments = entity.metadataJson
                .takeIf { messageType == ChatMessageType.Text && entity.role == "user" && it.isNotBlank() }
                ?.toDraftChatAttachmentsOrEmpty()
                .orEmpty(),
            plantIdentificationCard = entity.metadataJson
                .takeIf { messageType == ChatMessageType.PlantIdentificationCard && it.isNotBlank() }
                ?.toPlantIdentificationCardDataOrNull(),
            plantAssetsRequiredCard = entity.metadataJson
                .takeIf { messageType == ChatMessageType.PlantAssetsRequired && it.isNotBlank() }
                ?.toPlantAssetsRequiredCardDataOrNull(),
            timestamp = entity.timestamp,
        )
    }

    private fun toChatSessionHistoryItem(row: ChatSessionListRow): ChatSessionHistoryItem = ChatSessionHistoryItem(
        id = row.id,
        title = displayChatSessionTitle(row.title),
        createdAt = row.createdAt,
        updatedAt = row.updatedAt,
        lastMessagePreview = summarizeSessionPreview(row.lastMessagePreview),
        lastMessageTimestamp = row.lastMessageTimestamp,
        messageCount = row.messageCount,
    )

    private fun defaultSessionTitle(): String {
        val started = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date())
        return "$DEFAULT_CHAT_SESSION_TITLE_PREFIX $started"
    }
}

private fun summarizeSessionPreview(content: String, maxLength: Int = 96): String {
    val normalizedLines = content.lineSequence()
        .map(String::trim)
        .filter(String::isNotBlank)
        .toList()
    val firstLine = normalizedLines.firstOrNull().orEmpty()
    if (firstLine.isBlank()) return ""
    if (firstLine != ATTACHMENT_DRIVEN_PROMPT_MARKER) {
        return firstLine.replace(Regex("\\s+"), " ").take(maxLength)
    }

    val firstAttachmentLine = normalizedLines
        .dropWhile { it != "Attachments:" }
        .drop(1)
        .firstOrNull()
        ?.removePrefix("- ")
        ?.replace(Regex("\\s+"), " ")
        .orEmpty()
    if (firstAttachmentLine.isNotBlank()) {
        return "Attachment: ${firstAttachmentLine.take(maxLength - "Attachment: ".length)}"
    }
    return "Attachment-driven prompt"
}

fun PlantIdentificationCardData.toMetadataJson(): String = JsonObject().apply {
    addProperty("scanId", scanId)
    addProperty("sourceMessageId", sourceMessageId)
    addProperty("sourceAttachmentId", sourceAttachmentId)
    addProperty("sourceAttachmentName", sourceAttachmentName)
    addProperty("sourceAttachmentPath", sourceAttachmentPath)
    addProperty("imageHash", imageHash)
    addProperty("requestedPrompt", requestedPrompt)
    addProperty("topCandidateName", topCandidateName)
    addProperty("scientificName", scientificName)
    addProperty("confidence", confidence)
    addProperty("confidenceBand", confidenceBand.name)
    addProperty("notes", notes)
    addProperty("habitatRegion", habitatRegion)
    addProperty("warningBadge", warningBadge.name)
    addProperty("resultSource", resultSource.name)
    addProperty("genericVisionCaption", genericVisionCaption)
    add("genericVisionObjects", genericVisionObjects.toJsonArray())
    addProperty("whyThisResult", whyThisResult)
    addProperty("createdAtEpochMillis", createdAtEpochMillis)
    addProperty("classifierVersion", classifierVersion)
    add(
        "topCandidates",
        JsonArray().apply {
            topCandidates.forEach { candidate ->
                add(
                    JsonObject().apply {
                        addProperty("label", candidate.label)
                        addProperty("displayName", candidate.displayName)
                        addProperty("confidence", candidate.confidence)
                    },
                )
            }
        },
    )
}.toString()

fun List<DraftChatAttachment>.toChatMessageMetadataJson(): String = JsonObject().apply {
    add(
        "draftAttachments",
        JsonArray().apply {
            this@toChatMessageMetadataJson.forEach { attachment ->
                add(
                    JsonObject().apply {
                        addProperty("id", attachment.id)
                        addProperty("name", attachment.name)
                        addProperty("typeLabel", attachment.typeLabel)
                        addProperty("contextSummary", attachment.contextSummary)
                        addProperty("localPath", attachment.localPath)
                        addProperty("promptSummary", attachment.promptSummary)
                        attachment.visionAnalysis?.let { vision ->
                            add(
                                "visionAnalysis",
                                JsonObject().apply {
                                    addProperty("caption", vision.caption)
                                    add("objects", JsonArray().apply { vision.objects.forEach(::add) })
                                    addProperty("extractedText", vision.extractedText)
                                },
                            )
                        }
                    },
                )
            }
        },
    )
}.toString()

fun PlantAssetsRequiredCardData.toMetadataJson(): String = JsonObject().apply {
    addProperty("requestedPrompt", requestedPrompt)
    addProperty("sourceAttachmentId", sourceAttachmentId)
    addProperty("sourceAttachmentName", sourceAttachmentName)
    addProperty("sourceAttachmentPath", sourceAttachmentPath)
    addProperty("reason", reason)
    addProperty("requestedAtEpochMillis", requestedAtEpochMillis)
}.toString()

internal fun String.toDraftChatAttachmentsOrEmpty(): List<DraftChatAttachment> = runCatching {
    JsonParser.parseString(this).asJsonObject.draftChatAttachments("draftAttachments")
}.getOrDefault(emptyList())

internal fun String.toPlantIdentificationCardDataOrNull(): PlantIdentificationCardData? = runCatching {
    val json = JsonParser.parseString(this).asJsonObject
    PlantIdentificationCardData(
        scanId = json.stringOrEmpty("scanId"),
        sourceMessageId = json.longOrDefault("sourceMessageId"),
        sourceAttachmentId = json.stringOrEmpty("sourceAttachmentId"),
        sourceAttachmentName = json.stringOrEmpty("sourceAttachmentName"),
        sourceAttachmentPath = json.stringOrEmpty("sourceAttachmentPath"),
        imageHash = json.stringOrEmpty("imageHash"),
        requestedPrompt = json.stringOrEmpty("requestedPrompt"),
        topCandidateName = json.stringOrEmpty("topCandidateName"),
        scientificName = json.stringOrEmpty("scientificName"),
        confidence = json.floatOrDefault("confidence"),
        confidenceBand = json.enumOrDefault("confidenceBand", PlantConfidenceBand.Low),
        topCandidates = json.plantCandidates("topCandidates"),
        notes = json.stringOrEmpty("notes"),
        habitatRegion = json.stringOrEmpty("habitatRegion"),
        warningBadge = json.enumOrDefault("warningBadge", PlantWarningBadge.None),
        resultSource = json.enumOrDefault("resultSource", PlantRecognitionSource.PlantClassifier),
        genericVisionCaption = json.stringOrEmpty("genericVisionCaption"),
        genericVisionObjects = json.stringList("genericVisionObjects"),
        whyThisResult = json.stringOrEmpty("whyThisResult"),
        createdAtEpochMillis = json.longOrDefault("createdAtEpochMillis"),
        classifierVersion = json.stringOrEmpty("classifierVersion"),
    )
}.getOrNull()

internal fun String.toPlantAssetsRequiredCardDataOrNull(): PlantAssetsRequiredCardData? = runCatching {
    val json = JsonParser.parseString(this).asJsonObject
    PlantAssetsRequiredCardData(
        requestedPrompt = json.stringOrEmpty("requestedPrompt"),
        sourceAttachmentId = json.stringOrEmpty("sourceAttachmentId"),
        sourceAttachmentName = json.stringOrEmpty("sourceAttachmentName"),
        sourceAttachmentPath = json.stringOrEmpty("sourceAttachmentPath"),
        reason = json.stringOrEmpty("reason"),
        requestedAtEpochMillis = json.longOrDefault("requestedAtEpochMillis"),
    )
}.getOrNull()

private fun List<String>.toJsonArray(): JsonArray = JsonArray().apply {
    for (value in this@toJsonArray) {
        add(value)
    }
}

private fun JsonObject.plantCandidates(name: String): List<PlantCandidate> = buildList {
    val items = jsonArrayOrNull(name) ?: return@buildList
    for (element in items) {
        val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        add(
            PlantCandidate(
                label = item.stringOrEmpty("label"),
                displayName = item.stringOrEmpty("displayName"),
                confidence = item.floatOrDefault("confidence"),
            ),
        )
    }
}

private fun JsonObject.draftChatAttachments(name: String): List<DraftChatAttachment> = buildList {
    val items = jsonArrayOrNull(name) ?: return@buildList
    for (element in items) {
        val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: continue
        add(
            DraftChatAttachment(
                id = item.stringOrEmpty("id"),
                name = item.stringOrEmpty("name"),
                typeLabel = item.stringOrEmpty("typeLabel"),
                contextSummary = item.stringOrEmpty("contextSummary"),
                localPath = item.stringOrEmpty("localPath"),
                promptSummary = item.stringOrEmpty("promptSummary"),
                visionAnalysis = item.visionAnalysisOrNull("visionAnalysis"),
            ),
        )
    }
}

private fun JsonObject.stringList(name: String): List<String> = buildList {
    val items = jsonArrayOrNull(name) ?: return@buildList
    for (element in items) {
        element.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.takeIf(String::isNotBlank)
            ?.let(::add)
    }
}

private fun JsonObject.visionAnalysisOrNull(name: String): VisionAnalysis? {
    val item = get(name)?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
    return VisionAnalysis(
        caption = item.stringOrEmpty("caption"),
        objects = item.stringList("objects"),
        extractedText = item.stringOrEmpty("extractedText").ifBlank { null },
    )
}

private fun JsonObject.stringOrEmpty(name: String): String = get(name)
    ?.takeUnless { it.isJsonNull }
    ?.asString
    .orEmpty()

private fun JsonObject.longOrDefault(name: String, default: Long = 0L): Long = get(name)
    ?.takeUnless { it.isJsonNull }
    ?.let { runCatching { it.asLong }.getOrNull() }
    ?: default

private fun JsonObject.floatOrDefault(name: String, default: Float = 0f): Float = get(name)
    ?.takeUnless { it.isJsonNull }
    ?.let { runCatching { it.asFloat }.getOrNull() }
    ?: default

private inline fun <reified T : Enum<T>> JsonObject.enumOrDefault(name: String, default: T): T = get(name)
    ?.takeUnless { it.isJsonNull }
    ?.let { runCatching { enumValueOf<T>(it.asString) }.getOrNull() }
    ?: default

private fun JsonObject.jsonArrayOrNull(name: String): JsonArray? = get(name)
    ?.takeIf { it.isJsonArray }
    ?.asJsonArray
