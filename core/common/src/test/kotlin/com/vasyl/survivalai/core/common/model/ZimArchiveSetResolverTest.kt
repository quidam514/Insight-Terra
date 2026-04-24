package com.vasyl.survivalai.core.common.model

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZimArchiveSetResolverTest {

    @Test
    fun `supports full split zim extension range`() {
        assertTrue(isSupportedZimFileExtension("zim"))
        assertTrue(isSupportedZimFileExtension("zimaa"))
        assertTrue(isSupportedZimFileExtension("zimaz"))
        assertTrue(isSupportedZimFileExtension("zimba"))
        assertTrue(isSupportedZimFileExtension("zimzz"))
    }

    @Test
    fun `resolve installed archive files returns full split set in order`() {
        val directory = Files.createTempDirectory("zim-archive-set-").toFile()
        val first = File(directory, "wikipedia.zimaa").apply { writeText("a") }
        val second = File(directory, "wikipedia.zimab").apply { writeText("b") }
        val twentySeventh = File(directory, "wikipedia.zimba").apply { writeText("c") }

        val resolved = resolveInstalledZimArchiveFiles(twentySeventh)

        assertEquals(
            listOf(first.absolutePath, second.absolutePath, twentySeventh.absolutePath),
            resolved.map(File::getAbsolutePath),
        )
        directory.deleteRecursively()
    }

    @Test
    fun `resolve single archive set from directory accepts standalone zim`() {
        val directory = Files.createTempDirectory("zim-directory-").toFile()
        val archive = File(directory, "wikipedia.zim").apply { writeText("zim") }
        File(directory, "readme.txt").apply { writeText("note") }

        val resolved = resolveSingleArchiveSetFromDirectory(directory)

        assertEquals(listOf(archive.absolutePath), resolved.map(File::getAbsolutePath))
        directory.deleteRecursively()
    }

    @Test
    fun `resolve single archive set from directory rejects ambiguous split groups`() {
        val directory = Files.createTempDirectory("zim-directory-").toFile()
        File(directory, "wikipedia.zimaa").apply { writeText("a") }
        File(directory, "wikipedia.zimab").apply { writeText("b") }
        File(directory, "wiktionary.zimaa").apply { writeText("c") }
        File(directory, "wiktionary.zimab").apply { writeText("d") }

        val resolved = resolveSingleArchiveSetFromDirectory(directory)

        assertTrue(resolved.isEmpty())
        directory.deleteRecursively()
    }
}
