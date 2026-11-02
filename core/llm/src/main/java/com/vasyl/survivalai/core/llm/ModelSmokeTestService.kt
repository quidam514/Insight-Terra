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
        preflightFailure(agent)?.let { failure -> return@withContext failure }
        val compiledPrompt = compileReadinessPrompt(agent, systemSections)
        val responseBuilder = StringBuilder()
        val completed = try {
            collectReadinessResponse(
                agent = agent,
                compiledPrompt = compiledPrompt,
                runtimeSettings = runtimeSettings,
                timeoutMillis = timeoutMillis,
                responseBuilder = responseBuilder,
            )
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

        evaluateSmokeTestResult(
            completed = completed,
            responsePreview = responsePreview(responseBuilder),
        )
    }

    private suspend fun preflightFailure(agent: AgentSummary): ModelSmokeTestResult? {
        val preflight = modelPreflightService.inspect(
            modelPath = agent.packLocalPath,
            modelFileName = agent.packFileName,
        )
        return if (preflight.ready) {
            null
        } else {
            ModelSmokeTestResult(
                success = false,
                summary = preflight.summary,
            )
        }
    }

    private fun compileReadinessPrompt(
        agent: AgentSummary,
        systemSections: List<String>,
    ): CompiledPrompt = promptTemplateLayer.compile(
        modelPath = agent.packLocalPath,
        modelFileName = agent.packFileName,
        agentName = agent.name,
        systemSections = systemSections,
        userPrompt = "Reply with exactly READY.",
    )

    private suspend fun collectReadinessResponse(
        agent: AgentSummary,
        compiledPrompt: CompiledPrompt,
        runtimeSettings: LlmRuntimeSettings,
        timeoutMillis: Long,
        responseBuilder: StringBuilder,
    ): Boolean = withTimeoutOrNull(timeoutMillis.coerceAtLeast(MIN_SMOKE_TEST_TIMEOUT_MS)) {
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

    private fun evaluateSmokeTestResult(
        completed: Boolean,
        responsePreview: String,
    ): ModelSmokeTestResult = when {
        !completed -> {
            ModelSmokeTestResult(
                success = false,
                summary = "Smoke test timed out before the local model completed a response.",
                responsePreview = responsePreview,
            )
        }
        responsePreview.isBlank() -> {
            ModelSmokeTestResult(
                success = false,
                summary = "Smoke test returned no output from the local model.",
            )
        }
        else -> {
            ModelSmokeTestResult(
                success = true,
                summary = smokeTestSuccessSummary(responsePreview),
                responsePreview = responsePreview,
            )
        }
    }

    private companion object {
        const val SMOKE_TEST_TIMEOUT_MS = 45_000L
        const val MIN_SMOKE_TEST_TIMEOUT_MS = 1_000L
        const val SMOKE_TEST_MAX_TOKENS = 24
    }
}

private fun smokeTestSuccessSummary(responsePreview: String): String =
    if (responsePreview.contains("ready", ignoreCase = true)) {
        "Smoke test passed. The local model generated the expected readiness response."
    } else {
        "Smoke test passed. The local model generated output, but not the exact READY probe."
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
