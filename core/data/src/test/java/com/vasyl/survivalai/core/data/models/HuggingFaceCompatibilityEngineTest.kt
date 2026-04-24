package com.vasyl.survivalai.core.data.models

import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoFileDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HuggingFaceCompatibilityEngineTest {
    private val engine = HuggingFaceCompatibilityEngine()

    @Test
    fun `text candidate keeps gguf artifacts only`() {
        val candidate = mappedCandidate(
            repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modality = ModelModality.Text,
            pipelineTag = "text-generation",
            tags = listOf("gguf", "chat", "conversational"),
            files = listOf(
                HuggingFaceRepoFileDto(path = "model-q4_k_m.gguf", sizeBytes = 100L),
                HuggingFaceRepoFileDto(path = "README.md", sizeBytes = 1L),
            ),
        )

        val compatible = engine.compatibleModelOrNull(candidate) { path -> "https://example.test/$path" }

        assertNotNull(compatible)
        assertEquals(ModelModality.Text, compatible?.modality)
        assertEquals(1, compatible?.compatibleFiles?.size)
        assertTrue(compatible?.compatibleFiles?.first()?.auxiliaryParts?.isEmpty() == true)
    }

    @Test
    fun `vision candidate requires mmproj companion`() {
        val withoutMmproj = mappedCandidate(
            repoId = "ggml-org/SmolVLM-500M-Instruct-GGUF",
            modality = ModelModality.Vision,
            pipelineTag = "",
            tags = listOf("gguf", "multimodal"),
            files = listOf(
                HuggingFaceRepoFileDto(path = "vision-q8_0.gguf", sizeBytes = 100L),
            ),
        )

        val withMmproj = withoutMmproj.copy(
            files = withoutMmproj.files + HuggingFaceRepoFileDto(path = "mmproj-q8_0.gguf", sizeBytes = 20L),
        )

        assertNull(engine.compatibleModelOrNull(withoutMmproj) { path -> path })
        val compatible = engine.compatibleModelOrNull(withMmproj) { path -> path }
        assertNotNull(compatible)
        assertEquals(1, compatible?.compatibleFiles?.first()?.auxiliaryParts?.size)
    }

    @Test
    fun `candidate without gguf files is excluded`() {
        val candidate = mappedCandidate(
            repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modality = ModelModality.Text,
            pipelineTag = "text-generation",
            tags = listOf("chat"),
            files = listOf(HuggingFaceRepoFileDto(path = "README.md", sizeBytes = 1L)),
        )

        assertNull(engine.compatibleModelOrNull(candidate) { path -> path })
    }

    @Test
    fun `search candidate can infer text modality without curated hint`() {
        val candidate = mappedCandidate(
            repoId = "bartowski/Qwen2.5-1.5B-Instruct-GGUF",
            modality = null,
            pipelineTag = "text-generation",
            tags = listOf("gguf", "chat", "instruct"),
            files = listOf(
                HuggingFaceRepoFileDto(path = "qwen2.5-1.5b-instruct-q4_k_m.gguf", sizeBytes = 100L),
            ),
        )

        val compatible = engine.compatibleModelOrNull(candidate) { path -> "https://example.test/$path" }

        assertNotNull(compatible)
        assertEquals(ModelModality.Text, compatible?.modality)
    }

    @Test
    fun `gguf-only search candidate without text cues is excluded`() {
        val candidate = mappedCandidate(
            repoId = "acme/bge-small-en-gguf",
            modality = null,
            pipelineTag = "",
            tags = listOf("gguf", "embedding"),
            files = listOf(
                HuggingFaceRepoFileDto(path = "bge-small-en-q4_k_m.gguf", sizeBytes = 100L),
            ),
        )

        val compatible = engine.compatibleModelOrNull(candidate) { path -> "https://example.test/$path" }

        assertNull(compatible)
    }

    private fun mappedCandidate(
        repoId: String,
        modality: ModelModality?,
        pipelineTag: String,
        tags: List<String>,
        files: List<HuggingFaceRepoFileDto>,
    ): MappedHuggingFaceModelCandidate = MappedHuggingFaceModelCandidate(
        repoId = repoId,
        author = repoId.substringBefore('/'),
        displayName = repoId.substringAfter('/'),
        summary = "summary",
        modelFamily = "family",
        architecture = "architecture",
        tags = tags,
        pipelineTag = pipelineTag,
        license = "apache-2.0",
        lastUpdatedTimestamp = "2026-04-03T00:00:00.000Z",
        downloads = 100,
        likes = 10,
        gated = false,
        privateRepo = false,
        usageNotes = "notes",
        curatedModalityHint = modality,
        files = files,
    )
}
