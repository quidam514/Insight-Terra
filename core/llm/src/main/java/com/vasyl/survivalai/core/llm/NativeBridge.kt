package com.vasyl.survivalai.core.llm

internal class NativeBridge {
    /** Reports whether this build includes an operational llama.cpp native runtime. */
    external fun isRuntimeAvailable(): Boolean

    /** Returns a stable code describing the native runtime state for actionable UI errors. */
    external fun runtimeStatusCode(): Int

    /** Returns a user-safe runtime status message for diagnostics and failure handling. */
    external fun runtimeStatusMessage(): String

    external fun initRuntime(nativeLibDir: String)

    external fun loadModel(modelPath: String, useMmap: Boolean, useMlock: Boolean): Int

    @Suppress("LongParameterList")
    external fun prepareContext(
        contextSize: Int,
        chatTemplate: String,
        visionProjectorPath: String,
        threadCount: Int,
        temperature: Float,
        topK: Int,
        topP: Float,
        minP: Float,
        repetitionPenalty: Float,
    ): Int

    external fun processSystemPrompt(systemPrompt: String): Int

    external fun processUserPrompt(userPrompt: String, predictLength: Int): Int

    external fun processUserPromptWithImages(
        userPrompt: String,
        imagePaths: Array<String>,
        predictLength: Int,
    ): Int

    external fun generateNextToken(): String?

    external fun cancelGeneration()

    external fun unloadModel()

    external fun shutdownRuntime()

    companion object {
        init {
            System.loadLibrary("llama_bridge")
        }
    }
}
