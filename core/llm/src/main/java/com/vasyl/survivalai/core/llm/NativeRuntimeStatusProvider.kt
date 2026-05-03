package com.vasyl.survivalai.core.llm

import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

enum class NativeRuntimeFailureReason {
    None,
    RuntimeMissingFromBuild,
    NativeLibraryLoadFailure,
    UnsupportedAbi,
}

data class NativeRuntimeStatus(
    val available: Boolean,
    val summary: String,
    val failureReason: NativeRuntimeFailureReason = NativeRuntimeFailureReason.None,
)

private const val RUNTIME_MISSING_SUMMARY =
    "The local llama.cpp runtime was not bundled into this build. " +
        "Install a supported APK or rebuild with the vendored native runtime."

internal fun resolveNativeRuntimeStatus(
    runtimeAvailable: Boolean,
    runtimeCode: Int,
    statusMessage: String,
): NativeRuntimeStatus {
    val failureReason = when {
        runtimeAvailable -> NativeRuntimeFailureReason.None
        runtimeCode == 1 -> NativeRuntimeFailureReason.RuntimeMissingFromBuild
        else -> NativeRuntimeFailureReason.NativeLibraryLoadFailure
    }

    return NativeRuntimeStatus(
        available = runtimeAvailable,
        summary = when (failureReason) {
            NativeRuntimeFailureReason.RuntimeMissingFromBuild ->
                RUNTIME_MISSING_SUMMARY
            else -> statusMessage
        },
        failureReason = failureReason,
    )
}

/**
 * Reports whether the packaged native bridge can currently execute local llama.cpp inference.
 */
interface NativeRuntimeStatusProvider {
    fun currentStatus(): NativeRuntimeStatus
}

@Singleton
class NativeBridgeRuntimeStatusProvider @Inject constructor() : NativeRuntimeStatusProvider {
    override fun currentStatus(): NativeRuntimeStatus {
        val bridge = runCatching { NativeBridge() }
            .getOrElse { throwable ->
                val reason = when {
                    throwable is UnsatisfiedLinkError &&
                        throwable.message.orEmpty().contains("dlopen failed", ignoreCase = true) ->
                        NativeRuntimeFailureReason.UnsupportedAbi
                    else -> NativeRuntimeFailureReason.NativeLibraryLoadFailure
                }
                Log.w(TAG, "Failed to load llama_bridge", throwable)
                return NativeRuntimeStatus(
                    available = false,
                    summary = when (reason) {
                        NativeRuntimeFailureReason.UnsupportedAbi ->
                            "The local LLM runtime is missing native support for this device ABI. Reinstall a compatible build."
                        else ->
                            throwable.message ?: "The local LLM runtime failed to load. Reinstall or update this build."
                    },
                    failureReason = reason,
                )
            }

        val runtimeAvailable = runCatching { bridge.isRuntimeAvailable() }.getOrDefault(false)
        val runtimeCode = runCatching { bridge.runtimeStatusCode() }.getOrDefault(1)
        val statusMessage = runCatching { bridge.runtimeStatusMessage() }
            .getOrElse { throwable ->
                throwable.message ?: "Local LLM runtime status is unavailable."
            }
            .ifBlank {
                if (runtimeAvailable) {
                    "Local llama.cpp runtime is available."
                } else {
                    "Local LLM runtime is unavailable in this build."
                }
            }

        return resolveNativeRuntimeStatus(
            runtimeAvailable = runtimeAvailable,
            runtimeCode = runtimeCode,
            statusMessage = statusMessage,
        )
    }

    private companion object {
        const val TAG = "NativeRuntimeStatus"
    }
}
