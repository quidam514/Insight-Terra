package com.vasyl.survivalai.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the calm design system: no gradients, large radii, uppercase or tracked labels, or raw
 * colour literals outside the theme. Files that still violate a rule are listed in [allowedFiles];
 * each migration task removes its files from that set until it is empty.
 */
class UiConsistencyTest {
    private val rules = listOf(
        "Brush." to Regex("""\bBrush\."""),
        ".uppercase()" to Regex("""\.uppercase\(\)"""),
        "letterSpacing" to Regex("""letterSpacing"""),
    )
    private val cornerRadius = Regex("""RoundedCornerShape\(\s*(\d+(?:\.\d+)?)\.dp\s*\)""")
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
        rules.forEach { (name, regex) -> if (regex.containsMatchIn(text)) found += name }
        if (cornerRadius.findAll(text).any { it.groupValues[1].toDouble() > 12.0 }) {
            found += "RoundedCornerShape above 12dp"
        }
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

    val allowedFiles: Set<String> = setOf(
        "app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt",
        "app/src/main/java/com/vasyl/survivalai/app/home/HomeScreen.kt",
        "core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/RemoteModelSupport.kt",
        "core/data/src/main/java/com/vasyl/survivalai/core/data/repository/PacksRepository.kt",
        "core/data/src/main/java/com/vasyl/survivalai/core/data/repository/VaultRepository.kt",
        "core/storage/src/main/java/com/vasyl/survivalai/core/storage/DeviceCapabilityAnalyzer.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/TerraVisuals.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/buttons/GhostButton.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/buttons/PrimaryButton.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/cards/ConsoleToolTile.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/cards/FeatureCard.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/chips/ConsoleChip.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/inputs/AppTextField.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/layout/ConsolePageHeader.kt",
        "core/ui/src/main/java/com/vasyl/survivalai/core/ui/icons/AppIcons.kt",
        "feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatMessageActionSheet.kt",
        "feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatScreen.kt",
        "feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatSessionComponents.kt",
        "feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/CompassWidget.kt",
        "feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsBottomSheet.kt",
        "feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsNavigationScreenContent.kt",
        "feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt",
        "feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/StatusPillRow.kt",
        "feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/NostrInternetTransportManager.kt",
        "feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/NostrMeshBridge.kt",
        "feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshScreens.kt",
        "feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt",
        "feature/packs/src/main/java/com/vasyl/survivalai/feature/packs/PacksScreen.kt",
        "feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/AgentSettingsScreen.kt",
        "feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/MapsSettingsScreen.kt",
        "feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/PackageStoreScreen.kt",
        "feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsPalette.kt",
    )
}
