package com.vasyl.survivalai.core.data.preferences

const val maxMeshUsernameLength = 24

fun defaultMeshUsername(peerId: String): String {
    val suffix = peerId.filter(Char::isLetterOrDigit).takeLast(4).ifBlank { "0000" }
    return "TerraUser-$suffix"
}

fun normalizeMeshUsername(value: String): Result<String> = runCatching {
    val trimmed = value.trim()
    require(trimmed.isNotEmpty()) { "Username is required." }
    require(trimmed.length <= maxMeshUsernameLength) { "Username must be $maxMeshUsernameLength characters or fewer." }
    require(trimmed.none { it.isISOControl() }) { "Username cannot contain control characters." }
    trimmed
}
