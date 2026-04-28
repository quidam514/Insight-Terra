package com.vasyl.survivalai.core.llm

import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

data class PromptRequest(
    val modelPath: String,
    val prompt: String,
    val systemPrompt: String,
    val imagePaths: List<String> = emptyList(),
    val useNativeVision: Boolean = false,
    val visionProjectorPath: String? = null,
    val runtimeSettings: LlmRuntimeSettings = LlmRuntimeSettings(),
    val maxTokens: Int = runtimeSettings.maxOutputTokens,
)

interface LlamaEngine {
    fun generate(request: PromptRequest): Flow<String>

    fun cancelGeneration()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LlmModule {
    @Binds
    @Singleton
    abstract fun bindLlamaEngine(implementation: NativeLlamaEngine): LlamaEngine

    @Binds
    @Singleton
    abstract fun bindNativeRuntimeStatusProvider(
        implementation: NativeBridgeRuntimeStatusProvider,
    ): NativeRuntimeStatusProvider
}
