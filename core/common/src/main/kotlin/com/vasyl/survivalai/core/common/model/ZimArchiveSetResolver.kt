package com.vasyl.survivalai.core.common.model

import java.io.File

private val splitZimExtensionPattern = Regex("^zim[a-z]{2}$")

fun isSupportedZimFileExtension(extension: String): Boolean {
    val normalizedExtension = extension.trim().lowercase()
    return normalizedExtension == "zim" || normalizedExtension.matches(splitZimExtensionPattern)
}

fun resolveInstalledZimArchiveFiles(localPath: String): List<File> =
    resolveInstalledZimArchiveFiles(File(localPath))

fun resolveInstalledZimArchiveFiles(localFile: File): List<File> {
    if (!localFile.exists()) return emptyList()
    if (localFile.isDirectory) return resolveSingleArchiveSetFromDirectory(localFile)
    if (!localFile.isFile) return emptyList()

    val extension = localFile.extension.lowercase()
    if (extension == "zim") {
        return listOf(localFile)
    }
    if (!extension.matches(splitZimExtensionPattern)) {
        return emptyList()
    }

    val parentDirectory = localFile.parentFile ?: return listOf(localFile)
    val baseName = localFile.name.substringBeforeLast('.', localFile.name)
    return parentDirectory.listFiles()
        ?.filter { candidate ->
            candidate.isFile &&
                candidate.name.substringBeforeLast('.', candidate.name) == baseName &&
                candidate.extension.lowercase().matches(splitZimExtensionPattern)
        }
        ?.sortedBy { candidate -> candidate.extension.lowercase() }
        ?.takeIf { files -> files.firstOrNull()?.extension?.lowercase() == "zimaa" }
        .orEmpty()
}

fun resolveSingleArchiveSetFromDirectory(directory: File): List<File> {
    if (!directory.exists() || !directory.isDirectory) return emptyList()

    val files = directory.listFiles()
        ?.filter(File::isFile)
        .orEmpty()

    val standaloneArchives = files
        .filter { it.extension.equals("zim", ignoreCase = true) }
        .sortedBy { it.getName() }
    if (standaloneArchives.size == 1) {
        return standaloneArchives
    }

    val splitArchiveGroups = files
        .filter { candidate -> candidate.extension.lowercase().matches(splitZimExtensionPattern) }
        .groupBy { candidate -> candidate.name.substringBeforeLast('.', candidate.name) }
        .values
        .map { group -> group.sortedBy { candidate -> candidate.extension.lowercase() } }
        .filter { group -> group.firstOrNull()?.extension?.lowercase() == "zimaa" }
        .sortedBy { group -> group.first().name }

    return splitArchiveGroups.singleOrNull().orEmpty()
}
