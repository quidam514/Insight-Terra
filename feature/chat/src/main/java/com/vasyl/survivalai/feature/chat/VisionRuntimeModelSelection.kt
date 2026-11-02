package com.vasyl.survivalai.feature.chat

import java.io.File
import com.vasyl.survivalai.core.common.model.AgentSummary

internal data class VisionRuntimeModelSelection(
    val modelPath: String,
    val modelFileName: String,
    val projectorPath: String?,
)

internal fun selectRuntimeModel(
    activeAgent: AgentSummary,
    useNativeVision: Boolean,
): VisionRuntimeModelSelection {
    if (!useNativeVision) {
        return VisionRuntimeModelSelection(
            modelPath = activeAgent.packLocalPath,
            modelFileName = activeAgent.packFileName,
            projectorPath = null,
        )
    }

    val modelPath = if (activeAgent.nativeVisionSupport) {
        activeAgent.packLocalPath
    } else {
        activeAgent.supportModelLocalPath.takeIf(String::isNotBlank)
            ?: activeAgent.packLocalPath
    }
    val modelFileName = if (activeAgent.nativeVisionSupport) {
        activeAgent.packFileName
    } else {
        activeAgent.supportModelFileName.takeIf(String::isNotBlank)
            ?: activeAgent.packFileName
    }
    val projectorPath = resolveVisionProjectorPath(modelPath)
        ?: error("Vision model projector (mmproj GGUF) is missing for $modelFileName.")
    return VisionRuntimeModelSelection(modelPath, modelFileName, projectorPath)
}

/** Resolves the mmproj GGUF installed alongside a vision model GGUF. */
@Suppress("ReturnCount") // File-system guard clauses keep invalid package states explicit.
internal fun resolveVisionProjectorPath(modelPath: String): String? {
    val modelFile = File(modelPath)
    if (!modelFile.exists()) return null
    val searchRoot = if (modelFile.isDirectory) modelFile else modelFile.parentFile ?: return null
    if (!searchRoot.isDirectory) return null

    val modelCanonicalPath = modelFile.canonicalPath
    val candidates = (if (modelFile.isDirectory) {
        searchRoot.walkTopDown()
    } else {
        searchRoot.listFiles().orEmpty().asSequence()
    })
        .filter(File::isFile)
        .filter { file -> file.extension.equals("gguf", ignoreCase = true) }
        .filter { file -> file.name.contains("mmproj", ignoreCase = true) }
        .filter { file -> file.canonicalPath != modelCanonicalPath }
        .toList()
    return candidates.singleOrNull()?.absolutePath
}
