package com.vasyl.survivalai.app.runtime

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vasyl.survivalai.app.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationSmokeTest {
    private companion object {
        const val CHAT_COMPOSER_TAG = "chat_composer"
    }

    private val preferencesResetRule = object : ExternalResource() {
        override fun before() {
            clearPreferences()
        }
    }

    private val activityRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(preferencesResetRule)
        .around(activityRule)

    private val composeRule get() = activityRule

    @Test
    fun onboardingRouteRendersWhenSetupIsIncomplete() {
        waitForAppEntry()

        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Launch System")
        }
        composeRule.onNodeWithText("Launch System").assertIsDisplayed()
    }

    @Test
    fun onboardingRouteDrawsVisibleContentWhenSetupIsIncomplete() {
        waitForAppEntry()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Launch System")
        }

        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        val visiblePixelCount = countPixelsDifferentFrom(Color(0xFF080D14).toArgb())
        assertTrue(
            "Expected onboarding to draw visible content, " +
                "but only $visiblePixelCount sampled pixels differed from the background.",
            visiblePixelCount > 12,
        )
    }

    @Test
    fun settingsCanOpenPackageStoreFromMainShell() {
        completeOnboardingIfShown()

        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Packages").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            hasText("Package Store")
        }
    }

    @Test
    fun chatTabShowsComposerSurface() {
        completeOnboardingIfShown()

        composeRule.onNodeWithContentDescription("Agent").performClick()
        composeRule.onNodeWithTag(CHAT_COMPOSER_TAG).assertIsDisplayed()
    }

    @Test
    fun mapsTabRendersSearchAndOverlayChrome() {
        completeOnboardingIfShown()

        composeRule.onNodeWithContentDescription("Maps").performClick()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Search places or coordinates")
        }
        composeRule.onNodeWithText("Search places or coordinates").assertIsDisplayed()
    }

    private fun clearPreferences() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val datastoreDir = context.filesDir.parentFile?.resolve("datastore")
        datastoreDir?.resolve("survival_preferences.preferences_pb")?.delete()
        datastoreDir?.resolve("survival_preferences.preferences_pb.preferences_pb")?.delete()
    }

    private fun waitForAppEntry() {
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasTag("home_dashboard_header") || hasText("Launch System")
        }
    }

    private fun completeOnboardingIfShown() {
        waitForAppEntry()

        if (hasText("Launch System")) {
            composeRule.onNodeWithText("Launch System", useUnmergedTree = true).performClick()
            composeRule.waitUntil(timeoutMillis = 20_000) {
                hasTag("home_dashboard_header")
            }
        }
    }

    private fun hasTag(tag: String): Boolean = runCatching {
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }.getOrDefault(false)

    private fun hasText(text: String): Boolean = runCatching {
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }.getOrDefault(false)

    private fun countPixelsDifferentFrom(backgroundArgb: Int): Int {
        val pixelMap = composeRule.onRoot().captureToImage().toPixelMap()
        val xStep = (pixelMap.width / 30).coerceAtLeast(1)
        val yStep = (pixelMap.height / 60).coerceAtLeast(1)
        var count = 0
        var y = 0
        while (y < pixelMap.height) {
            var x = 0
            while (x < pixelMap.width) {
                if (pixelMap[x, y].toArgb() != backgroundArgb) {
                    count += 1
                }
                x += xStep
            }
            y += yStep
        }
        return count
    }
}
