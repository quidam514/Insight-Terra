package com.vasyl.survivalai.feature.onboarding

import java.nio.file.Paths
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class OnboardingLifecycleOwnerImportTest {

    @Test
    fun onboardingScreenUsesLifecycleComposeOwner() {
        val projectDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath()
        val candidatePaths = listOf(
            projectDir.resolve(
                "feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt",
            ),
            projectDir.resolve("src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt"),
            projectDir.parent.resolve(
                "feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt",
            ),
        )
        val sourcePath = candidatePaths.firstOrNull { Files.exists(it) }
            ?: error("Unable to locate OnboardingScreen.kt from test working directory: $projectDir")
        val source = sourcePath.toFile().readText()

        assertFalse(
            "OnboardingScreen should not use deprecated Compose UI platform LocalLifecycleOwner",
            source.contains("import androidx.compose.ui.platform.LocalLifecycleOwner"),
        )
        assertTrue(
            "OnboardingScreen should use lifecycle-runtime-compose LocalLifecycleOwner",
            source.contains("import androidx.lifecycle.compose.LocalLifecycleOwner"),
        )
    }
}
