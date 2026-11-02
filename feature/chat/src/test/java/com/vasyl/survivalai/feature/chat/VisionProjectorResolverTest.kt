package com.vasyl.survivalai.feature.chat

import java.nio.file.Files
import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.AgentSummary
import kotlin.io.path.createFile
import kotlin.io.path.createDirectories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VisionProjectorResolverTest {
    @Test
    fun `resolves mmproj sibling without selecting primary model`() {
        val root = Files.createTempDirectory("vision-projector").toFile().toPath()
        try {
            val model = root.resolve("SmolVLM-500M-Q8.gguf").createFile()
            root.resolve("mmproj-model-f16.gguf").createFile()
            root.resolve("tokenizer.gguf").createFile()

            assertEquals(
                root.resolve("mmproj-model-f16.gguf").toFile().absolutePath,
                resolveVisionProjectorPath(model.toFile().absolutePath),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `resolves projector recursively from installed model directory`() {
        val root = Files.createTempDirectory("vision-projector").toFile().toPath()
        try {
            val modelDirectory = root.resolve("SmolVLM-500M-Instruct-GGUF").createDirectories()
            modelDirectory.resolve("model.gguf").createFile()
            val projector = modelDirectory.resolve("aux").createDirectories()
                .resolve("mmproj-model-f32.gguf").createFile()

            assertEquals(
                projector.toFile().absolutePath,
                resolveVisionProjectorPath(modelDirectory.toFile().absolutePath),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `returns null when no mmproj gguf is installed`() {
        val root = Files.createTempDirectory("vision-projector").toFile().toPath()
        try {
            val model = root.resolve("SmolVLM-500M-Q8.gguf").createFile()
            root.resolve("projector.bin").createFile()

            assertNull(resolveVisionProjectorPath(model.toFile().absolutePath))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `returns null for ambiguous projectors`() {
        val root = Files.createTempDirectory("vision-projector").toFile().toPath()
        try {
            val model = root.resolve("SmolVLM-500M-Q8.gguf").createFile()
            root.resolve("mmproj-model-f16.gguf").createFile()
            root.resolve("mmproj-model-f32.gguf").createFile()

            assertNull(resolveVisionProjectorPath(model.toFile().absolutePath))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `returns null for missing model input`() {
        val root = Files.createTempDirectory("vision-projector").toFile().toPath()
        try {
            assertNull(resolveVisionProjectorPath(root.resolve("missing-model.gguf").toString()))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `text selection keeps active text model and no projector`() {
        val agent = agent(
            modelPath = "/models/qwen.gguf",
            supportPath = "/models/SmolVLM.gguf",
            supportFileName = "SmolVLM.gguf",
            supportsVision = true,
        )

        val selection = selectRuntimeModel(agent, useNativeVision = false)

        assertEquals("/models/qwen.gguf", selection.modelPath)
        assertEquals("qwen.gguf", selection.modelFileName)
        assertNull(selection.projectorPath)
    }

    @Test
    fun `vision selection uses support model and its projector`() {
        val root = Files.createTempDirectory("vision-selection").toFile().toPath()
        try {
            val model = root.resolve("SmolVLM.gguf").createFile()
            val projector = root.resolve("mmproj-SmolVLM-f16.gguf").createFile()
            val agent = agent(
                modelPath = "/models/qwen.gguf",
                supportPath = model.toFile().absolutePath,
                supportFileName = model.fileName.toString(),
                supportsVision = true,
            )

            val selection = selectRuntimeModel(agent, useNativeVision = true)

            assertEquals(model.toFile().absolutePath, selection.modelPath)
            assertEquals(projector.toFile().absolutePath, selection.projectorPath)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun agent(
        modelPath: String,
        supportPath: String,
        supportFileName: String,
        supportsVision: Boolean,
    ) = AgentSummary(
        id = "agent",
        name = "Agent",
        packId = "qwen",
        packName = "Qwen",
        packFileName = "qwen.gguf",
        packLocalPath = modelPath,
        supportModelPackId = "vision",
        supportModelName = "SmolVLM",
        supportModelFileName = supportFileName,
        supportModelLocalPath = supportPath,
        nativeVisionSupport = false,
        supportsVision = supportsVision,
        personaPreset = AgentPersonaPreset.Survivalist,
        personaDetails = "",
        customInstructions = "",
        isActive = true,
    )
}
