package com.vasyl.survivalai.core.llm

import com.vasyl.survivalai.core.common.model.AgentSummary
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ModelSmokeTestResult(
    val success: Boolean,
    val summary: String,
    val responsePreview: String = "",
)

@Singleton
class ModelSmokeTestService @Inject constructor(
    private val modelPreflightService: ModelPreflightService,
    private val promptTemplateLayer: PromptTemplateLayer,
    private val llamaEngine: LlamaEngine,
) {
    suspend fun run(
        agent: AgentSummary,
        systemSections: List<String> = emptyList(),
        runtimeSettings: LlmRuntimeSettings = LlmRuntimeSettings(),
        timeoutMillis: Long = SMOKE_TEST_TIMEOUT_MS,
    ): ModelSmokeTestResult = withContext(Dispatchers.IO) {
        val preflight = modelPreflightService.inspect(
            modelPath = agent.packLocalPath,
            modelFileName = agent.packFileName,
        )
        if (!preflight.ready) {
            return@withContext ModelSmokeTestResult(
                success = false,
                summary = preflight.summary,
            )
        }

        val compiledPrompt = promptTemplateLayer.compile(
            modelPath = agent.packLocalPath,
            modelFileName = agent.packFileName,
            agentName = agent.name,
            systemSections = systemSections,
            userPrompt = "Reply with exactly READY.",
        )

        val responseBuilder = StringBuilder()
        val completed = try {
            withTimeoutOrNull(timeoutMillis.coerceAtLeast(MIN_SMOKE_TEST_TIMEOUT_MS)) {
                llamaEngine.generate(
                    PromptRequest(
                        modelPath = agent.packLocalPath,
                        prompt = compiledPrompt.userPrompt,
                        systemPrompt = compiledPrompt.systemPrompt,
                        runtimeSettings = runtimeSettings,
                        maxTokens = SMOKE_TEST_MAX_TOKENS,
                    ),
                ).collect { token ->
                    responseBuilder.append(token)
                }
                true
            } ?: false
        } catch (throwable: CancellationException) {
            throw throwable
        } catch (exception: IllegalArgumentException) {
            return@withContext smokeTestFailure(exception, responseBuilder)
        } catch (exception: IllegalStateException) {
            return@withContext smokeTestFailure(exception, responseBuilder)
        } finally {
            withContext(NonCancellable) {
                runCatching { llamaEngine.cancelGeneration() }
            }
        }

        val responsePreview = responsePreview(responseBuilder)

        if (!completed) {
            return@withContext ModelSmokeTestResult(
                success = false,
                summary = "Smoke test timed out before the local model completed a response.",
                responsePreview = responsePreview,
            )
        }

        if (responsePreview.isBlank()) {
            return@withContext ModelSmokeTestResult(
                success = false,
                summary = "Smoke test returned no output from the local model.",
            )
        }

        val matchedReady = responsePreview.contains("ready", ignoreCase = true)
        val summary = if (matchedReady) {
            "Smoke test passed. The local model generated the expected readiness response."
        } else {
            "Smoke test passed. The local model generated output, but not the exact READY probe."
        }

        ModelSmokeTestResult(
            success = true,
            summary = summary,
            responsePreview = responsePreview,
        )
    }

    private companion object {
        const val SMOKE_TEST_TIMEOUT_MS = 45_000L
        const val MIN_SMOKE_TEST_TIMEOUT_MS = 1_000L
        const val SMOKE_TEST_MAX_TOKENS = 24
    }
}

private const val RESPONSE_PREVIEW_LIMIT = 160

private fun responsePreview(responseBuilder: StringBuilder): String =
    responseBuilder.toString().trim()
        .replace('\n', ' ')
        .take(RESPONSE_PREVIEW_LIMIT)

private fun smokeTestFailure(
    exception: RuntimeException,
    responseBuilder: StringBuilder,
): ModelSmokeTestResult =
    ModelSmokeTestResult(
        success = false,
        summary = sanitizeDiagnosticMessage(
            exception.message ?: "Smoke test failed while probing the local model runtime.",
        ),
        responsePreview = responsePreview(responseBuilder),
    )

private fun sanitizeDiagnosticMessage(message: String): String = message
    .replace(Regex("[A-Za-z]:[\\\\/][^\\s]+"), "[local file]")
    .replace(Regex("(?<!:)\\/[^\\s]+"), "[local file]")
