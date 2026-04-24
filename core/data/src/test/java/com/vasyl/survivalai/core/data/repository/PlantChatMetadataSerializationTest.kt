package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.PlantAssetsRequiredCardData
import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantRecognitionSource
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.VisionAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlantChatMetadataSerializationTest {

    @Test
    fun `plant identification card metadata round trips`() {
        val metadata = PlantIdentificationCardData(
            scanId = "scan-42",
            sourceMessageId = 42L,
            sourceAttachmentId = "att-1",
            sourceAttachmentName = "leaf.jpg",
            sourceAttachmentPath = "/tmp/leaf.jpg",
            imageHash = "abc123",
            requestedPrompt = "What plant is this?",
            topCandidateName = "White Oak",
            scientificName = "Quercus alba",
            confidence = 0.91f,
            confidenceBand = PlantConfidenceBand.High,
            topCandidates = listOf(
                PlantCandidate(label = "white_oak", displayName = "White Oak", confidence = 0.91f),
                PlantCandidate(label = "red_oak", displayName = "Red Oak", confidence = 0.07f),
            ),
            notes = "Lobed leaves and pale bark",
            habitatRegion = "Ontario",
            warningBadge = PlantWarningBadge.SafetyCaution,
            resultSource = PlantRecognitionSource.Fused,
            genericVisionCaption = "A close-up of an oak leaf.",
            genericVisionObjects = listOf("leaf", "branch"),
            whyThisResult = "Classifier and generic vision both aligned.",
            createdAtEpochMillis = 1_713_120_000_000L,
            classifierVersion = "plantnet-2026.04",
        )

        val parsed = metadata.toMetadataJson().toPlantIdentificationCardDataOrNull()

        assertEquals(metadata, parsed)
    }

    @Test
    fun `malformed plant identification metadata returns null instead of throwing`() {
        val parsed = "{not valid json".toPlantIdentificationCardDataOrNull()

        assertNull(parsed)
    }

    @Test
    fun `unknown plant enums fall back to safe defaults`() {
        val parsed = """
            {
              "scanId": "scan-42",
              "sourceMessageId": 42,
              "confidenceBand": "Definitely",
              "warningBadge": "Exploding",
              "resultSource": "Magic"
            }
        """.trimIndent().toPlantIdentificationCardDataOrNull()

        assertEquals(PlantConfidenceBand.Low, parsed?.confidenceBand)
        assertEquals(PlantWarningBadge.None, parsed?.warningBadge)
        assertEquals(PlantRecognitionSource.PlantClassifier, parsed?.resultSource)
    }

    @Test
    fun `plant assets required metadata round trips`() {
        val metadata = PlantAssetsRequiredCardData(
            requestedPrompt = "Identify this flower",
            sourceAttachmentId = "att-7",
            sourceAttachmentName = "flower.jpg",
            sourceAttachmentPath = "/tmp/flower.jpg",
            reason = "Plant ID assets are not installed yet.",
            requestedAtEpochMillis = 1_713_120_123_000L,
        )

        val parsed = metadata.toMetadataJson().toPlantAssetsRequiredCardDataOrNull()

        assertEquals(metadata, parsed)
    }

    @Test
    fun `chat attachment metadata keeps structured vision analysis`() {
        val attachments = listOf(
            DraftChatAttachment(
                id = "image-1",
                name = "rose.png",
                typeLabel = "Image",
                contextSummary = "On-device vision summary\nPink clustered blossoms with green serrated foliage.",
                localPath = "/tmp/rose.png",
                promptSummary = "Pink clustered blossoms with green serrated foliage.",
                visionAnalysis = VisionAnalysis(
                    caption = "Pink clustered blossoms with green serrated foliage.",
                    objects = listOf("flower", "leaf"),
                    extractedText = null,
                ),
            ),
        )

        val parsed = attachments.toChatMessageMetadataJson().toDraftChatAttachmentsOrEmpty()

        assertEquals(attachments, parsed)
    }
}
