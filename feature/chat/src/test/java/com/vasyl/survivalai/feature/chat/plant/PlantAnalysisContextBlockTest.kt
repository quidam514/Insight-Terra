package com.vasyl.survivalai.feature.chat.plant

import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantRecognitionSource
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantAnalysisContextBlockTest {
    @Test
    fun `context block preserves structured current and prior plant analysis`() {
        val earlierCard = plantCard(
            scanId = "scan-1",
            topCandidateName = "Peony",
            scientificName = "Paeonia lactiflora",
            confidence = 0.63f,
            confidenceBand = PlantConfidenceBand.Medium,
            topCandidates = listOf(
                PlantCandidate("peony", "Peony", 0.63f),
                PlantCandidate("camellia", "Camellia", 0.22f),
            ),
            genericVisionCaption = "Pink layered blossoms with green foliage.",
            genericVisionObjects = listOf("flower", "leaf"),
        )
        val latestCard = plantCard(
            scanId = "scan-2",
            topCandidateName = "Rose",
            scientificName = "Rosa rubiginosa",
            confidence = 0.34f,
            confidenceBand = PlantConfidenceBand.Low,
            warningBadge = PlantWarningBadge.LowConfidence,
            topCandidates = listOf(
                PlantCandidate("rose", "Rose", 0.34f),
                PlantCandidate("peony", "Peony", 0.28f),
                PlantCandidate("camellia", "Camellia", 0.17f),
            ),
            genericVisionCaption = "Pink clustered blossoms with serrated green foliage.",
            genericVisionObjects = listOf("flower", "leaf", "foliage"),
            whyThisResult = "Classifier ranked Rose first at 34% confidence. Generic vision context: thorny stems and clustered blooms.",
        )

        val block = buildPlantAnalysisContextBlock(listOf(earlierCard, latestCard))

        assertTrue(block.contains("## Plant Analysis Context"))
        assertTrue(block.contains("Source: On-device image analysis from this chat session."))
        assertTrue(block.contains("Source Attachment: rose.png"))
        assertTrue(block.contains("Requested Prompt: what is this plant?"))
        assertTrue(block.contains("Scientific Name: Rosa rubiginosa"))
        assertTrue(block.contains("Confidence: Low confidence (34%)"))
        assertTrue(block.contains("Classifier Version: plant-id-v1"))
        assertTrue(block.contains("Vision Summary: Pink clustered blossoms with serrated green foliage."))
        assertTrue(block.contains("Vision Tags: flower, leaf, foliage"))
        assertTrue(block.contains("Alternatives: Peony 28%, Camellia 17%"))
        assertTrue(block.contains("Fusion Rationale: Classifier ranked Rose first at 34% confidence. Generic vision context: thorny stems and clustered blooms."))
        assertTrue(block.contains("Observed Traits:"))
        assertTrue(block.contains("Warning Flags: low-confidence scan"))
        assertTrue(block.contains("Recent Prior Scans:"))
        assertTrue(block.contains("Peony (Paeonia lactiflora) | Medium confidence (63%)"))
    }

    @Test
    fun `empty card history produces no plant context block`() {
        assertEquals("", buildPlantAnalysisContextBlock(emptyList()))
    }

    private fun plantCard(
        scanId: String,
        topCandidateName: String,
        scientificName: String,
        confidence: Float,
        confidenceBand: PlantConfidenceBand,
        warningBadge: PlantWarningBadge = PlantWarningBadge.None,
        topCandidates: List<PlantCandidate>,
        genericVisionCaption: String = "",
        genericVisionObjects: List<String> = emptyList(),
        whyThisResult: String = "",
    ): PlantIdentificationCardData = PlantIdentificationCardData(
        scanId = scanId,
        sourceMessageId = 1L,
        sourceAttachmentId = "attachment-1",
        sourceAttachmentName = "rose.png",
        sourceAttachmentPath = "/tmp/rose.png",
        imageHash = "hash-$scanId",
        requestedPrompt = "what is this plant?",
        topCandidateName = topCandidateName,
        scientificName = scientificName,
        confidence = confidence,
        confidenceBand = confidenceBand,
        topCandidates = topCandidates,
        notes = "Use the observed traits and compare the top candidates before relying on this identification.",
        habitatRegion = "",
        warningBadge = warningBadge,
        resultSource = PlantRecognitionSource.Fused,
        genericVisionCaption = genericVisionCaption,
        genericVisionObjects = genericVisionObjects,
        whyThisResult = whyThisResult,
        createdAtEpochMillis = 1_700_000_000_000L,
        classifierVersion = "plant-id-v1",
    )
}
