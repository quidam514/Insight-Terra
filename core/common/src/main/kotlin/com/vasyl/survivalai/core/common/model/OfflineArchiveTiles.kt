package com.vasyl.survivalai.core.common.model

/**
 * Contract shared by the offline map pack inspector and the map runtime:
 * archive-backed tile sources are served by the app's local OkHttp interceptor
 * under this reserved host, so the styles produced for archives always point at
 * the same URL space the interceptor answers.
 */
object OfflineArchiveTiles {
    const val HOST = "insight-offline.local"
    const val TILE_PATH_PREFIX = "/tiles/"
    const val DEFAULT_ARCHIVE_KEY = "pack"

    fun tileTemplate(archiveKey: String): String =
        "https://$HOST/tiles/${sanitizeArchiveKey(archiveKey)}/{z}/{x}/{y}"

    fun archiveKeyFromTemplate(template: String): String? {
        val start = template.indexOf(TILE_PATH_PREFIX).takeIf { it >= 0 }?.plus(TILE_PATH_PREFIX.length) ?: return null
        return template.substring(start)
            .substringBefore('/')
            .takeIf(String::isNotBlank)
    }

    fun sanitizeArchiveKey(value: String): String {
        val sanitized = value.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .takeIf(String::isNotBlank)
        return sanitized ?: DEFAULT_ARCHIVE_KEY
    }
}
