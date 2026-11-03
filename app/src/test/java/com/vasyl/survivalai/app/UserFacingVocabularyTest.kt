package com.vasyl.survivalai.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the naming glossary in FRONTEND.md: shipped string literals must not use tactical or
 * military wording. Internal identifiers that must stay stable (WorkManager names, animation labels)
 * are allowlisted explicitly.
 */
class UserFacingVocabularyTest {
    private val banned = Regex(
        "tactical|field session|field kit|field-|field guid|field analy|field note|mission domain|" +
            "readiness|critical|reconnaissance|\\boperators?\\b|\\bsector|expedition|provision|\\bwaypoint",
        RegexOption.IGNORE_CASE,
    )

    private val allowedLiterals = setOf(
        "onboarding_provision_pack_",
        "provisioning_ratio",
        "Field Session", // legacy chat title prefix, matched so old sessions are still treated as untitled
    )

    private val stringLiteral = Regex("\"([^\"\\n\\\\]|\\\\.)*\"")

    @Test
    fun shippedStringsAvoidTacticalWording() {
        val repoRoot = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }
        val sourceRoots = listOf("app", "core", "feature").flatMap { group ->
            File(repoRoot, group).walkTopDown()
                .filter { it.isDirectory && it.path.replace('\\', '/').endsWith("src/main") }
                .toList()
        }

        val violations = sourceRoots.flatMap { root ->
            root.walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
                file.readLines().withIndex().flatMap { (index, line) ->
                    if (line.trimStart().startsWith("//") || line.trimStart().startsWith("*")) {
                        emptyList()
                    } else {
                        stringLiteral.findAll(line)
                            .map { it.value.trim('"') }
                            .filter { literal -> literal !in allowedLiterals && !isInternalKey(literal) }
                            .filter { literal -> banned.containsMatchIn(literal) }
                            .map { literal -> "${file.name}:${index + 1} \"$literal\"" }
                            .toList()
                    }
                }
            }.toList()
        }

        assertTrue(
            "User-facing strings use tactical wording (see Naming Glossary in FRONTEND.md):\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    // Identifier-like literals (ids, map layer names, file names) are not user-facing text.
    private fun isInternalKey(literal: String): Boolean =
        !literal.contains(' ') &&
            (literal.contains('_') || literal.contains('$') || literal.contains('-') && literal == literal.lowercase())
}
