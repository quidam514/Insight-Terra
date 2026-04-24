package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonSerializationContext
import com.google.gson.JsonSerializer
import com.google.gson.annotations.SerializedName
import java.lang.reflect.Type
import java.security.MessageDigest

data class NostrEvent(
    var id: String = "",
    val pubkey: String,
    @SerializedName("created_at") val createdAt: Int,
    val kind: Int,
    val tags: List<List<String>>,
    val content: String,
    var sig: String? = null,
) {
    fun withComputedId(): NostrEvent {
        val (eventId, _) = calculateEventId()
        return copy(id = eventId)
    }

    fun sign(privateKeyHex: String): NostrEvent {
        val (eventId, eventHash) = calculateEventId()
        return copy(
            id = eventId,
            sig = NostrCrypto.schnorrSign(eventHash, privateKeyHex),
        )
    }

    fun isValidSignature(): Boolean {
        val signature = sig ?: return false
        if (id.isBlank() || pubkey.isBlank()) return false
        val (recomputedId, eventHash) = calculateEventId()
        return recomputedId == id && NostrCrypto.schnorrVerify(eventHash, signature, pubkey)
    }

    fun isValid(): Boolean =
        content.isNotBlank() &&
            createdAt > 0 &&
            kind >= 0 &&
            NostrCrypto.isValidPublicKey(pubkey) &&
            isValidSignature()

    private fun calculateEventId(): Pair<String, ByteArray> {
        val serialized = listOf(
            0,
            pubkey,
            createdAt,
            kind,
            tags,
            content,
        )
        val json = GsonBuilder().disableHtmlEscaping().create().toJson(serialized)
        val hash = MessageDigest.getInstance("SHA-256").digest(json.toByteArray(Charsets.UTF_8))
        return hash.toHexString() to hash
    }
}

object NostrKind {
    const val METADATA = 0
    const val TEXT_NOTE = 1
    const val SEAL = 13
    const val DIRECT_MESSAGE = 14
    const val GIFT_WRAP = 1059
    const val EPHEMERAL_EVENT = 20_000
    const val GEOHASH_PRESENCE = 20_001
}

data class NostrFilter(
    val ids: List<String>? = null,
    val authors: List<String>? = null,
    val kinds: List<Int>? = null,
    val since: Int? = null,
    val until: Int? = null,
    val limit: Int? = null,
    private val tagFilters: Map<String, List<String>>? = null,
) {
    class FilterSerializer : JsonSerializer<NostrFilter> {
        override fun serialize(
            src: NostrFilter,
            typeOfSrc: Type,
            context: JsonSerializationContext,
        ): JsonElement {
            val json = JsonObject()
            src.ids?.let { json.add("ids", context.serialize(it)) }
            src.authors?.let { json.add("authors", context.serialize(it)) }
            src.kinds?.let { json.add("kinds", context.serialize(it)) }
            src.since?.let { json.addProperty("since", it) }
            src.until?.let { json.addProperty("until", it) }
            src.limit?.let { json.addProperty("limit", it) }
            src.tagFilters?.forEach { (tag, values) ->
                json.add("#$tag", context.serialize(values))
            }
            return json
        }
    }

    class Builder {
        private var ids: List<String>? = null
        private var authors: List<String>? = null
        private var kinds: List<Int>? = null
        private var since: Int? = null
        private var until: Int? = null
        private var limit: Int? = null
        private val tagFilters = mutableMapOf<String, List<String>>()

        fun ids(vararg ids: String) = apply { this.ids = ids.toList() }
        fun authors(vararg authors: String) = apply { this.authors = authors.toList() }
        fun kinds(vararg kinds: Int) = apply { this.kinds = kinds.toList() }
        fun since(timestampMs: Long) = apply { since = (timestampMs / 1000L).toInt() }
        fun until(timestampMs: Long) = apply { until = (timestampMs / 1000L).toInt() }
        fun limit(count: Int) = apply { limit = count }
        fun tag(name: String, vararg values: String) = apply { tagFilters[name] = values.toList() }

        fun build(): NostrFilter = NostrFilter(
            ids = ids,
            authors = authors,
            kinds = kinds,
            since = since,
            until = until,
            limit = limit,
            tagFilters = tagFilters.toMap(),
        )
    }

    fun matches(event: NostrEvent): Boolean {
        if (ids != null && event.id !in ids) return false
        if (authors != null && event.pubkey !in authors) return false
        if (kinds != null && event.kind !in kinds) return false
        if (since != null && event.createdAt < since) return false
        if (until != null && event.createdAt > until) return false
        return tagFilters?.all { (tagName, requiredValues) ->
            val eventValues = event.tags
                .filter { it.firstOrNull() == tagName }
                .mapNotNull { tag -> tag.getOrNull(1) }
            requiredValues.any(eventValues::contains)
        } ?: true
    }
}

sealed class NostrRequest {
    data class Event(val event: NostrEvent) : NostrRequest()
    data class Subscribe(val subscriptionId: String, val filters: List<NostrFilter>) : NostrRequest()
    data class Close(val subscriptionId: String) : NostrRequest()

    class RequestSerializer : JsonSerializer<NostrRequest> {
        override fun serialize(
            src: NostrRequest,
            typeOfSrc: Type,
            context: JsonSerializationContext,
        ): JsonElement {
            val array = JsonArray()
            when (src) {
                is Event -> {
                    array.add("EVENT")
                    array.add(context.serialize(src.event))
                }

                is Subscribe -> {
                    array.add("REQ")
                    array.add(src.subscriptionId)
                    src.filters.forEach { filter ->
                        array.add(context.serialize(filter, NostrFilter::class.java))
                    }
                }

                is Close -> {
                    array.add("CLOSE")
                    array.add(src.subscriptionId)
                }
            }
            return array
        }
    }

    companion object {
        fun createGson(): Gson = GsonBuilder()
            .registerTypeAdapter(NostrRequest::class.java, RequestSerializer())
            .registerTypeAdapter(NostrFilter::class.java, NostrFilter.FilterSerializer())
            .disableHtmlEscaping()
            .create()

        fun toJson(request: NostrRequest): String = createGson().toJson(request, NostrRequest::class.java)
    }
}

sealed class NostrResponse {
    data class Event(val subscriptionId: String, val event: NostrEvent) : NostrResponse()
    data class EndOfStoredEvents(val subscriptionId: String) : NostrResponse()
    data class Ok(val eventId: String, val accepted: Boolean, val message: String?) : NostrResponse()
    data class Notice(val message: String) : NostrResponse()
    data class Unknown(val raw: String) : NostrResponse()

    companion object {
        fun fromJsonArray(jsonArray: JsonArray): NostrResponse {
            return try {
                when (val type = jsonArray[0].asString) {
                    "EVENT" -> {
                        if (jsonArray.size() < 3) Unknown(jsonArray.toString()) else {
                            Event(
                                subscriptionId = jsonArray[1].asString,
                                event = parseEvent(jsonArray[2].asJsonObject),
                            )
                        }
                    }

                    "EOSE" -> {
                        if (jsonArray.size() < 2) Unknown(jsonArray.toString()) else {
                            EndOfStoredEvents(jsonArray[1].asString)
                        }
                    }

                    "OK" -> {
                        if (jsonArray.size() < 3) Unknown(jsonArray.toString()) else {
                            Ok(
                                eventId = jsonArray[1].asString,
                                accepted = jsonArray[2].asBoolean,
                                message = if (jsonArray.size() > 3) jsonArray[3].asString else null,
                            )
                        }
                    }

                    "NOTICE" -> {
                        if (jsonArray.size() < 2) Unknown(jsonArray.toString()) else {
                            Notice(jsonArray[1].asString)
                        }
                    }

                    else -> Unknown("$type:${jsonArray}")
                }
            } catch (_: Exception) {
                Unknown(jsonArray.toString())
            }
        }

        private fun parseEvent(jsonObject: JsonObject): NostrEvent = NostrEvent(
            id = jsonObject.get("id")?.asString ?: "",
            pubkey = jsonObject.get("pubkey")?.asString ?: "",
            createdAt = jsonObject.get("created_at")?.asInt ?: 0,
            kind = jsonObject.get("kind")?.asInt ?: 0,
            tags = jsonObject.get("tags")?.asJsonArray?.map { tag ->
                tag.asJsonArray.map { element -> element.asString }
            } ?: emptyList(),
            content = jsonObject.get("content")?.asString ?: "",
            sig = jsonObject.get("sig")?.asString,
        )
    }
}

fun String.hexToByteArray(): ByteArray {
    require(length % 2 == 0) { "Hex string must have even length." }
    return chunked(2).map { chunk -> chunk.toInt(16).toByte() }.toByteArray()
}

fun ByteArray.toHexString(): String = joinToString("") { byte -> "%02x".format(byte) }

internal fun NostrEvent.tagValue(name: String): String? =
    tags.firstOrNull { tag -> tag.firstOrNull() == name }?.getOrNull(1)
