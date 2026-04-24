package com.vasyl.survivalai.core.network.huggingface

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class HuggingFaceApiService @Inject constructor(
    private val okHttpClient: OkHttpClient,
) {
    suspend fun searchRepos(
        query: String,
        limit: Int = 12,
        authToken: String? = null,
    ): List<HuggingFaceRepoDto> = withContext(Dispatchers.IO) {
        val normalizedQuery = query.trim()
        require(normalizedQuery.isNotBlank()) {
            "Search query must not be blank."
        }
        val encodedQuery = java.net.URLEncoder.encode(normalizedQuery, Charsets.UTF_8.name())
        val resultsJson = executeJsonArray(
            url = "$BASE_URL/api/models?search=$encodedQuery&limit=$limit&full=true&config=true",
            authToken = authToken,
            missingBodyMessage = "Hugging Face returned an empty search result for $normalizedQuery.",
        )
        buildList {
            for (index in 0 until resultsJson.length()) {
                val item = resultsJson.optJSONObject(index) ?: continue
                item.toRepoDto()?.let(::add)
            }
        }
    }

    suspend fun fetchRepo(
        repoId: String,
        authToken: String? = null,
    ): HuggingFaceRepoDto = withContext(Dispatchers.IO) {
        val repoJson = executeJsonObject(
            url = "$BASE_URL/api/models/$repoId",
            authToken = authToken,
            missingBodyMessage = "Hugging Face returned an empty repo payload for $repoId.",
        )
        repoJson.toRepoDto(repoId)
            ?: error("Hugging Face returned an invalid repo payload for $repoId.")
    }

    suspend fun fetchRepoTree(
        repoId: String,
        revision: String = DEFAULT_REVISION,
        authToken: String? = null,
    ): List<HuggingFaceRepoFileDto> = withContext(Dispatchers.IO) {
        val (namespace, repo) = splitRepoId(repoId)
        val treeJson = executeJsonArray(
            url = "$BASE_URL/api/models/$namespace/$repo/tree/$revision?recursive=1&expand=1",
            authToken = authToken,
            missingBodyMessage = "Hugging Face returned an empty file list for $repoId.",
        )
        treeJson.toFileDtos()
    }

    fun buildDownloadUrl(
        repoId: String,
        revision: String,
        filePath: String,
    ): String = "$BASE_URL/$repoId/resolve/$revision/$filePath?download=true"

    private fun executeJsonObject(
        url: String,
        authToken: String?,
        missingBodyMessage: String,
    ): JSONObject {
        val request = Request.Builder()
            .url(url)
            .applyAuth(authToken)
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string()
            check(response.isSuccessful) {
                resolveFailureMessage(
                    code = response.code,
                    responseBody = body,
                )
            }
            check(!body.isNullOrBlank()) { missingBodyMessage }
            return JSONObject(body)
        }
    }

    private fun executeJsonArray(
        url: String,
        authToken: String?,
        missingBodyMessage: String,
    ): JSONArray {
        val request = Request.Builder()
            .url(url)
            .applyAuth(authToken)
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string()
            check(response.isSuccessful) {
                resolveFailureMessage(
                    code = response.code,
                    responseBody = body,
                )
            }
            check(!body.isNullOrBlank()) { missingBodyMessage }
            return JSONArray(body)
        }
    }

    private fun Request.Builder.applyAuth(authToken: String?): Request.Builder = apply {
        authToken?.trim()
            ?.takeIf(String::isNotBlank)
            ?.let { header("Authorization", "Bearer $it") }
    }

    private fun splitRepoId(repoId: String): Pair<String, String> {
        val parts = repoId.split('/')
        require(parts.size == 2 && parts.none(String::isBlank)) {
            "Hugging Face repo id must use namespace/repo format."
        }
        return parts[0] to parts[1]
    }

    private fun resolveFailureMessage(
        code: Int,
        responseBody: String?,
    ): String = when (code) {
        401, 403 -> "Hugging Face denied access to this model. Public access is required unless authenticated support is configured."
        404 -> "The selected Hugging Face model could not be found."
        429 -> "Hugging Face rate-limited the request. Retry in a moment."
        else -> {
            val responseMessage = responseBody
                ?.takeIf(String::isNotBlank)
                ?.let { runCatching { JSONObject(it).optString("error") }.getOrNull() }
                ?.takeIf(String::isNotBlank)
            responseMessage ?: "Hugging Face request failed with HTTP $code."
        }
    }

    private fun JSONArray.toFileDtos(): List<HuggingFaceRepoFileDto> = buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            if (item.optString("type") != "file") continue
            add(
                HuggingFaceRepoFileDto(
                    path = item.optString("path"),
                    sizeBytes = item.optLong("size"),
                ),
            )
        }
    }

    private fun JSONObject.toRepoDto(fallbackRepoId: String? = null): HuggingFaceRepoDto? {
        val resolvedRepoId = optString("id")
            .ifBlank { optString("modelId") }
            .ifBlank { fallbackRepoId.orEmpty() }
            .takeIf(String::isNotBlank)
            ?: return null
        return HuggingFaceRepoDto(
            repoId = resolvedRepoId,
            author = optString("author").ifBlank { resolvedRepoId.substringBefore('/') },
            displayName = optString("modelId").ifBlank { resolvedRepoId.substringAfter('/') },
            summary = optString("description")
                .ifBlank { optString("summary") }
                .ifBlank { optJSONObject("cardData")?.toString().orEmpty() },
            pipelineTag = optString("pipeline_tag"),
            tags = optJSONArray("tags").toStringList(),
            license = extractLicense(),
            lastModified = optString("lastModified"),
            downloads = optLong("downloads"),
            likes = optLong("likes"),
            gated = optBoolean("gated"),
            privateRepo = optBoolean("private"),
            modelFamily = extractModelFamily(),
            architecture = extractArchitecture(),
        )
    }

    private fun JSONObject.extractLicense(): String {
        val cardData = optJSONObject("cardData")
        return cardData?.optString("license_name")
            ?.takeIf(String::isNotBlank)
            ?: cardData?.optString("license")
                ?.takeIf(String::isNotBlank)
            ?: optJSONArray("tags")
                .toStringList()
                .firstOrNull { it.startsWith("license:") }
                ?.substringAfter("license:")
                .orEmpty()
    }

    private fun JSONObject.extractModelFamily(): String {
        val cardData = optJSONObject("cardData")
        val baseModel = cardData?.opt("base_model")
        val resolvedBaseModel = when (baseModel) {
            is JSONArray -> baseModel.optString(0)
            is String -> baseModel
            else -> null
        }
        return resolvedBaseModel
            ?.substringAfterLast('/')
            ?.takeIf(String::isNotBlank)
            ?: optString("modelId").substringBefore("-GGUF", optString("modelId"))
    }

    private fun JSONObject.extractArchitecture(): String {
        val config = optJSONObject("config")
        return config?.optJSONArray("architectures")
            ?.optString(0)
            ?.takeIf(String::isNotBlank)
            ?: extractModelFamily()
    }

    private fun JSONArray?.toStringList(): List<String> = buildList {
        if (this@toStringList == null) return@buildList
        for (index in 0 until length()) {
            optString(index)
                .takeIf(String::isNotBlank)
                ?.let(::add)
        }
    }

    private companion object {
        const val BASE_URL = "https://huggingface.co"
        const val DEFAULT_REVISION = "main"
    }
}
