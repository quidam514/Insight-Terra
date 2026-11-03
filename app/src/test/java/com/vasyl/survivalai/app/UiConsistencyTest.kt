package com.vasyl.survivalai.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the design system: gradients only in the shared panel helper, large radii, uppercase or tracked labels in
 * composable UI, raw colour literals outside the theme, or the retired token and font names.
 * Files that still violate a rule would be listed in [allowedFiles], which is now empty.
 */
class UiConsistencyTest {
    private val rules = listOf(
        "Brush." to Regex("""\bBrush\."""),
        "letterSpacing" to Regex("""letterSpacing"""),
        "OutfitFamily" to Regex("""\bOutfitFamily\b"""),
        "SpaceGroteskFamily" to Regex("""\bSpaceGroteskFamily\b"""),
        "DmMonoFamily" to Regex("""\bDmMonoFamily\b"""),
        "retired colour token" to Regex(
            """\b(Terra(Bg|Base|Surface|Border|Accent|Warn|Danger|Info|Purple|Gold|Text|OnAccent|Logo)\w*""" +
                """|Bg(Deep|Card)\w*|Accent(Teal|Amber|Red|Green|Blue|Purple|Gold)\w*""" +
                """|Text(Primary|Secondary|Muted)|Border(Subtle|Accent)|Console[A-Z]\w*)\b""",
        ),
    )

    /** Uppercasing is a display concern, so only composable UI files are checked for it. */
    private val uppercase = Regex("""\.uppercase\(\)""")
    private val composable = Regex("""@Composable""")

    /** Matches the whole argument list so named corners such as `topStart = 16.dp` are caught. */
    private val cornerShape = Regex("""RoundedCornerShape\(([^)]*)\)""")
    private val dpValue = Regex("""(\d+(?:\.\d+)?)\.dp""")
    private val colorLiteral = Regex("""Color\(0x""")

    @Test
    fun sourcesFollowTheDesignSystem() {
        val repoRoot = repoRoot()
        val failing = sourceFiles(repoRoot).filter { (path, file) ->
            violations(path, file).isNotEmpty()
        }.map { it.first }.toSet()

        val unexpected = failing - allowedFiles
        assertTrue(
            "Files break the design system rules and are not allowlisted:\n" +
                unexpected.sorted().joinToString("\n") { path ->
                    "$path: " + violations(path, File(repoRoot, path)).joinToString()
                },
            unexpected.isEmpty(),
        )

        val stale = allowedFiles - failing
        assertTrue(
            "Allowlisted files no longer violate any rule, remove them from allowedFiles:\n" +
                stale.sorted().joinToString("\n"),
            stale.isEmpty(),
        )
    }

    private fun violations(path: String, file: File): List<String> {
        val text = file.readText()
        val found = mutableListOf<String>()
        rules.forEach { (name, regex) ->
            // Gradients live in one shared helper; no screen builds its own Brush.
            if (name == "Brush." && path == gradientHelper) return@forEach
            if (regex.containsMatchIn(text)) found += name
        }
        val tooRound = cornerShape.findAll(text).any { shape ->
            dpValue.findAll(shape.groupValues[1]).any { it.groupValues[1].toDouble() > 12.0 }
        }
        if (tooRound) found += "RoundedCornerShape above 12dp"
        if (composable.containsMatchIn(text) && uppercase.containsMatchIn(text)) found += ".uppercase() in UI"
        if (!path.contains("/theme/") && colorLiteral.containsMatchIn(text)) found += "Color(0x outside theme"
        return found
    }

    private fun repoRoot(): File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").exists() }

    private fun sourceFiles(repoRoot: File): List<Pair<String, File>> =
        listOf("app", "core", "feature").flatMap { group ->
            File(repoRoot, group).walkTopDown()
                .filter { it.isDirectory && it.path.replace('\\', '/').endsWith("src/main") }
                .flatMap { root -> root.walkTopDown().filter { it.extension == "kt" }.toList() }
                .map { file -> file.relativeTo(repoRoot).path.replace('\\', '/') to file }
                .toList()
        }

    private val gradientHelper = "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/AppPanel.kt"

    @Test
    fun gradientsAreOnlyBuiltInTheSharedPanelHelper() {
        val repoRoot = repoRoot()
        assertTrue("Shared gradient helper is missing", File(repoRoot, gradientHelper).exists())
    }

    val allowedFiles: Set<String> = emptySet()
}
