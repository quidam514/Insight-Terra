package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.llm.ModelPreflightReport
import com.vasyl.survivalai.core.llm.ModelPreflightStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatEngineStateLogicTest {
    @Test
    fun `no active agent maps to no-model state`() {
        assertEquals(
            ChatEngineState.NoModel,
            resolveChatEngineState(
                hasActiveAgent = false,
                isChecking = false,
                report = null,
            ),
        )
    }

    @Test
    fun `checking active agent maps to loading state`() {
        assertEquals(
            ChatEngineState.Loading,
            resolveChatEngineState(
                hasActiveAgent = true,
                isChecking = true,
                report = null,
            ),
        )
    }

    @Test
    fun `ready preflight maps to ready state`() {
        assertEquals(
            ChatEngineState.Ready,
            resolveChatEngineState(
                hasActiveAgent = true,
                isChecking = false,
                report = ModelPreflightReport(
                    status = ModelPreflightStatus.Ready,
                    summary = "Model is ready.",
                ),
            ),
        )
    }

    @Test
    fun `failed preflight maps to error state`() {
        assertEquals(
            ChatEngineState.Error,
            resolveChatEngineState(
                hasActiveAgent = true,
                isChecking = false,
                report = ModelPreflightReport(
                    status = ModelPreflightStatus.ModelInvalid,
                    summary = "Configured model file is not a valid GGUF.",
                ),
            ),
        )
    }

    @Test
    fun `blocked send reason stays actionable while runtime is being checked`() {
        assertEquals(
            "Checking local runtime and selected model.",
            resolveChatSendBlockedReason(
                hasActiveAgent = true,
                isChecking = true,
                report = null,
            ),
        )
    }
}
