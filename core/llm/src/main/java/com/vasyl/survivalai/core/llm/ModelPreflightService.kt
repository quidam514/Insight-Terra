package com.vasyl.survivalai.core.llm

import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ModelPreflightStatus(val label: String) {
    Ready("Ready"),
    NoModelConfigured("No model configured"),
    ModelMissing("Model missing"),
    ModelInvalid("Model invalid"),
    RuntimeMissing("Runtime missing"),
    NativeLoadFailure("Native load failure"),
    UnsupportedAbi("Unsupported ABI"),
}

data class ModelPreflightReport(
    val status: ModelPreflightStatus,
    val summary: String,
    val modelFileName: String = "",
    val modelPath: String = "",
    val profile: PromptTemplateProfile? = null,
    val metadata: GgufPromptMetadata? = null,
    val metadataAvailable: Boolean = false,
    val runtimeAvailable: Boolean = false,
    val runtimeSummary: String = "",
) {
    val ready: Boolean
        get() = status == ModelPreflightStatus.Ready
}

@Singleton
class ModelPreflightService @Inject constructor(
    private val ggufPromptMetadataReader: GgufPromptMetadataReader,
    private val promptTemplateLayer: PromptTemplateLayer,
    private val nativeRuntimeStatusProvider: NativeRuntimeStatusProvider,
) {
    /** Validates the selected GGUF and confirms that local inference can run in the current build. */
    suspend fun inspect(
        modelPath: String,
        modelFileName: String,
    ): ModelPreflightReport = withContext(Dispatchers.IO) {
        if (modelPath.isBlank()) {
            return@withContext ModelPreflightReport(
                status = ModelPreflightStatus.NoModelConfigured,
                summary = "Active agent has no local GGUF path. Reinstall or reselect the model pack.",
                modelFileName = modelFileName,
                runtimeSummary = nativeRuntimeStatusProvider.currentStatus().summary,
            )
        }

        val modelFile = File(modelPath)
        if (!modelFile.exists()) {
            return@withContext ModelPreflightReport(
                status = ModelPreflightStatus.ModelMissing,
                summary = "Active GGUF is missing from local storage.",
                modelFileName = modelFileName,
                modelPath = modelPath,
                runtimeSummary = nativeRuntimeStatusProvider.currentStatus().summary,
            )
        }
        if (!modelFile.isFile) {
            return@withContext ModelPreflightReport(
                status = ModelPreflightStatus.ModelInvalid,
                summary = "Configured model path does not point to a file.",
                modelFileName = modelFileName,
                modelPath = modelPath,
                runtimeSummary = nativeRuntimeStatusProvider.currentStatus().summary,
            )
        }
        if (!modelFile.canRead()) {
            return@withContext ModelPreflightReport(
                status = ModelPreflightStatus.ModelInvalid,
                summary = "Configured GGUF exists but is not readable by the app.",
                modelFileName = modelFileName,
                modelPath = modelPath,
                runtimeSummary = nativeRuntimeStatusProvider.currentStatus().summary,
            )
        }
        if (!ggufPromptMetadataReader.isGguf(modelFile)) {
            return@withContext ModelPreflightReport(
                status = ModelPreflightStatus.ModelInvalid,
                summary = "Configured model file is not a valid GGUF.",
                modelFileName = modelFileName,
                modelPath = modelPath,
                runtimeSummary = nativeRuntimeStatusProvider.currentStatus().summary,
            )
        }

        val metadata = ggufPromptMetadataReader.read(modelFile)
        val profile = promptTemplateLayer.resolveProfile(modelFileName, metadata)
        val runtimeStatus = nativeRuntimeStatusProvider.currentStatus()
        if (!runtimeStatus.available) {
            return@withContext ModelPreflightReport(
                status = when (runtimeStatus.failureReason) {
                    NativeRuntimeFailureReason.RuntimeMissingFromBuild -> ModelPreflightStatus.RuntimeMissing
                    NativeRuntimeFailureReason.UnsupportedAbi -> ModelPreflightStatus.UnsupportedAbi
                    NativeRuntimeFailureReason.NativeLibraryLoadFailure -> ModelPreflightStatus.NativeLoadFailure
                    NativeRuntimeFailureReason.None -> ModelPreflightStatus.NativeLoadFailure
                },
                summary = runtimeStatus.summary,
                modelFileName = modelFileName,
                modelPath = modelPath,
                profile = profile,
                metadata = metadata,
                metadataAvailable = metadata != null,
                runtimeAvailable = false,
                runtimeSummary = runtimeStatus.summary,
            )
        }
        val summary = when {
            !metadata?.chatTemplate.isNullOrBlank() ->
                buildString {
                    append("Model is ready. Embedded GGUF chat template detected.")
                    metadata?.contextSize?.let {
                        append(' ')
                        append("Context window: ")
                        append(it)
                        append(" tokens.")
                    }
                }

            metadata != null ->
                buildString {
                    append("Model is ready. Prompt profile resolved as ${profile.label}.")
                    metadata.contextSize?.let {
                        append(' ')
                        append("Context window: ")
                        append(it)
                        append(" tokens.")
                    }
                }

            else ->
                "Model is readable. Metadata parsing was unavailable, so prompt resolution falls back to the file name."
        }

        ModelPreflightReport(
            status = ModelPreflightStatus.Ready,
            summary = summary,
            modelFileName = modelFileName,
            modelPath = modelPath,
            profile = profile,
            metadata = metadata,
            metadataAvailable = metadata != null,
            runtimeAvailable = true,
            runtimeSummary = runtimeStatus.summary,
        )
    }

    fun noActiveAgentReport(): ModelPreflightReport = ModelPreflightReport(
        status = ModelPreflightStatus.NoModelConfigured,
        summary = "No active agent is configured.",
        runtimeSummary = nativeRuntimeStatusProvider.currentStatus().summary,
    )
}
