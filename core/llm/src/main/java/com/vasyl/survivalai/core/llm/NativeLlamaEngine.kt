package com.vasyl.survivalai.core.llm

import android.content.Context
import android.util.Log
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.normalized
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class NativeLlamaEngine @Inject constructor(
    @ApplicationContext context: Context,
    private val ggufPromptMetadataReader: GgufPromptMetadataReader,
) : LlamaEngine {
    private data class PreparedRuntimeState(
        val modelPath: String,
        val contextSize: Int,
        val chatTemplate: String,
        val visionProjectorPath: String,
        val threadCount: Int,
        val temperature: Float,
        val topK: Int,
        val topP: Float,
        val minP: Float,
        val repetitionPenalty: Float,
        val useMmap: Boolean,
        val useMlock: Boolean,
    )

    private val bridge = NativeBridge()
    private val nativeLibDir = context.applicationInfo.nativeLibraryDir.orEmpty()
    private val generationMutex = Mutex()

    @Volatile
    private var initialized = false

    @Volatile
    private var loadedModelPath: String? = null

    @Volatile
    private var preparedRuntimeState: PreparedRuntimeState? = null

    override fun generate(request: PromptRequest): Flow<String> = flow {
        generationMutex.withLock {
            val coroutineContext = currentCoroutineContext()
            ensureRuntimeInitialized()
            ensureModelLoaded(
                modelPath = request.modelPath,
                runtimeSettings = request.runtimeSettings,
                visionProjectorPath = request.visionProjectorPath,
            )

            check(request.systemPrompt.isNotBlank()) { "System prompt cannot be blank." }
            check(request.prompt.isNotBlank()) { "User prompt cannot be blank." }

            val systemResult = bridge.processSystemPrompt(request.systemPrompt)
            check(systemResult == 0) { "Failed to process system prompt. Code=$systemResult" }

            val userResult = if (request.useNativeVision && request.imagePaths.isNotEmpty()) {
                bridge.processUserPromptWithImages(
                    request.prompt,
                    request.imagePaths.toTypedArray(),
                    request.maxTokens.coerceAtLeast(32),
                )
            } else {
                bridge.processUserPrompt(
                    request.prompt,
                    request.maxTokens.coerceAtLeast(32),
                )
            }
            check(userResult == 0) { "Failed to process user prompt. Code=$userResult" }

            try {
                while (true) {
                    coroutineContext.ensureActive()
                    val token = bridge.generateNextToken() ?: break
                    if (token.isNotEmpty()) {
                        emit(token)
                    }
                }
            } finally {
                bridge.cancelGeneration()
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun cancelGeneration() {
        bridge.cancelGeneration()
    }

    private fun ensureRuntimeInitialized() {
        if (initialized) return
        check(nativeLibDir.isNotBlank()) { "Native library directory is not available." }
        // AUDIT-007: Repo verification must not depend on a machine-local llama.cpp checkout.
        // The stub bridge keeps the build green while failing inference with an actionable error.
        check(bridge.isRuntimeAvailable()) { bridge.runtimeStatusMessage() }
        bridge.initRuntime(nativeLibDir)
        initialized = true
    }

    private fun ensureModelLoaded(
        modelPath: String,
        runtimeSettings: LlmRuntimeSettings,
        visionProjectorPath: String?,
    ) {
        require(modelPath.isNotBlank()) { "Model path is required for inference." }

        val modelFile = File(modelPath)
        require(modelFile.exists()) { "Model file does not exist: $modelPath" }
        require(modelFile.isFile) { "Model path is not a file: $modelPath" }
        require(modelFile.canRead()) { "Model file is not readable: $modelPath" }
        require(ggufPromptMetadataReader.isGguf(modelFile)) { "Model file is not a valid GGUF: $modelPath" }
        val metadata = ggufPromptMetadataReader.read(modelFile)
        val preparedState = buildPreparedRuntimeState(
            modelPath = modelPath,
            metadata = metadata,
            runtimeSettings = runtimeSettings,
            visionProjectorPath = visionProjectorPath,
        )

        if (preparedRuntimeState == preparedState) return

        loadedModelPath?.let {
            Log.i(TAG, "Unloading previously active GGUF: $it")
            bridge.unloadModel()
            loadedModelPath = null
            preparedRuntimeState = null
        }

        Log.i(TAG, "Loading GGUF model: $modelPath")
        val loadResult = bridge.loadModel(
            modelPath = modelPath,
            useMmap = preparedState.useMmap,
            useMlock = preparedState.useMlock,
        )
        check(loadResult == 0) { "Failed to load GGUF model. Code=$loadResult" }

        val prepareResult = bridge.prepareContext(
            contextSize = preparedState.contextSize,
            chatTemplate = preparedState.chatTemplate,
            visionProjectorPath = preparedState.visionProjectorPath,
            threadCount = preparedState.threadCount,
            temperature = preparedState.temperature,
            topK = preparedState.topK,
            topP = preparedState.topP,
            minP = preparedState.minP,
            repetitionPenalty = preparedState.repetitionPenalty,
        )
        check(prepareResult == 0) { "Failed to prepare llama.cpp context. Code=$prepareResult" }

        loadedModelPath = modelPath
        preparedRuntimeState = preparedState
    }

    private fun buildPreparedRuntimeState(
        modelPath: String,
        metadata: GgufPromptMetadata?,
        runtimeSettings: LlmRuntimeSettings,
        visionProjectorPath: String?,
    ): PreparedRuntimeState {
        val normalizedSettings = runtimeSettings.normalized()
        val contextSize = LlmContextSizePolicy.resolve(
            override = normalizedSettings.contextSizeOverride,
            metadataContextSize = metadata?.contextSize,
        )
        val chatTemplate = normalizedSettings.chatTemplateOverride
            .takeIf(String::isNotBlank)
            ?: metadata?.chatTemplate.orEmpty()
        return PreparedRuntimeState(
            modelPath = modelPath,
            contextSize = contextSize,
            chatTemplate = chatTemplate,
            visionProjectorPath = visionProjectorPath?.trim().orEmpty(),
            threadCount = normalizedSettings.threadCount?.coerceAtLeast(1) ?: AUTO_THREAD_COUNT,
            temperature = normalizedSettings.temperature,
            topK = normalizedSettings.topK,
            topP = normalizedSettings.topP,
            minP = normalizedSettings.minP,
            repetitionPenalty = normalizedSettings.repetitionPenalty,
            useMmap = normalizedSettings.useMmap,
            useMlock = normalizedSettings.useMlock,
        )
    }

    private companion object {
        const val TAG = "NativeLlamaEngine"
        const val AUTO_THREAD_COUNT = 0
    }
}
