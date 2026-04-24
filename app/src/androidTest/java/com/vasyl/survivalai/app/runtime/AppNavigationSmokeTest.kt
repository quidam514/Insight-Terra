package com.vasyl.survivalai.app.runtime

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vasyl.survivalai.app.MainActivity
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationSmokeTest {
    private companion object {
        const val CHAT_COMPOSER_TAG = "chat_composer"
    }

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    @Test
    fun onboardingRouteRendersWhenSetupIsIncomplete() {
        launchApp(completeOnboarding = false)

        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Launch System")
        }
        composeRule.onNodeWithText("Launch System").assertIsDisplayed()
    }

    @Test
    fun settingsCanOpenPackageStoreFromMainShell() {
        launchApp(completeOnboarding = true)

        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Packages").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            hasText("Package Store")
        }
    }

    @Test
    fun chatTabShowsComposerSurface() {
        launchApp(completeOnboarding = true)

        composeRule.onNodeWithContentDescription("Agent").performClick()
        composeRule.onNodeWithTag(CHAT_COMPOSER_TAG).assertIsDisplayed()
    }

    @Test
    fun mapsTabRendersSearchAndOverlayChrome() {
        launchApp(completeOnboarding = true)

        composeRule.onNodeWithContentDescription("Maps").performClick()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Search saved places or enter coordinates")
        }
        composeRule.onNodeWithText("Search saved places or enter coordinates").assertIsDisplayed()
    }

    private fun launchApp(completeOnboarding: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val datastoreDir = context.filesDir.parentFile?.resolve("datastore")
        datastoreDir?.resolve("survival_preferences.preferences_pb")?.delete()
        datastoreDir?.resolve("survival_preferences.preferences_pb.preferences_pb")?.delete()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasTag("home_header_logo") || hasText("Launch System")
        }
        if (!completeOnboarding) {
            return
        }

        if (hasText("Launch System")) {
            composeRule.onNodeWithText("Launch System", useUnmergedTree = true).performClick()
            composeRule.waitUntil(timeoutMillis = 20_000) {
                hasTag("home_header_logo")
            }
        }
    }

    private fun hasTag(tag: String): Boolean =
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun hasText(text: String): Boolean =
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
}
