package com.vasyl.survivalai.app.runtime

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.pressBack
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vasyl.survivalai.app.MainActivity
import com.vasyl.survivalai.app.di.RuntimePackageEntryPoint
import com.vasyl.survivalai.app.testing.prepareConnectedDeviceForUiTest
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationSmokeTest {
    private companion object {
        const val CHAT_COMPOSER_TAG = "chat_composer"
        const val CHAT_COMPOSER_ATTACH_BUTTON_TAG = "chat_composer_attach"
        const val CHAT_COMPOSER_INPUT_TAG = "chat_composer_input"
        const val CHAT_COMPOSER_SEND_BUTTON_TAG = "chat_composer_send"
    }

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun prepareDevice() {
        prepareConnectedDeviceForUiTest()
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    @Test
    fun onboardingRouteRendersWhenSetupIsIncomplete() {
        launchApp(onboardingComplete = false)
        waitForAppEntry()

        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Continue")
        }
        assertTrue(
            "Expected onboarding to expose the Continue action.",
            composeRule.onAllNodesWithText("Continue", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty(),
        )
    }

    @Test
    fun onboardingRouteDrawsVisibleContentWhenSetupIsIncomplete() {
        launchApp(onboardingComplete = false)
        waitForAppEntry()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Continue")
        }

        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        val visiblePixelCount = countPixelsDifferentFrom(Color(0xFF070D14).toArgb())
        assertTrue(
            "Expected onboarding to draw visible content, " +
                "but only $visiblePixelCount sampled pixels differed from the background.",
            visiblePixelCount > 12,
        )
    }

    @Test
    fun settingsCanOpenPackageStoreFromMainShell() {
        launchApp(onboardingComplete = true)
        waitForShellEntry()

        composeRule.onNodeWithTag("bottom_nav_settings").performClick()
        composeRule.onNodeWithTag("settings_configure_Downloads", useUnmergedTree = true)
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            hasText("Downloads")
        }
        assertTrue(
            "Expected downloads screen to expose its title.",
            composeRule.onAllNodesWithText("Downloads", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty(),
        )
    }

    @Test
    fun chatTabShowsComposerSurface() {
        launchApp(onboardingComplete = true)
        waitForShellEntry()

        composeRule.onNodeWithTag("bottom_nav_chat").performClick()
        composeRule.onNodeWithTag(CHAT_COMPOSER_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_COMPOSER_ATTACH_BUTTON_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_COMPOSER_INPUT_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHAT_COMPOSER_SEND_BUTTON_TAG)
            .assertIsDisplayed()
            .assertHeightIsEqualTo(48.dp)
        composeRule.onAllNodesWithText("Vision").assertCountEquals(0)
        composeRule.onAllNodesWithText("Plant ID").assertCountEquals(0)

        composeRule.onNodeWithTag(CHAT_COMPOSER_INPUT_TAG)
            .performTextInput("Line 1\nLine 2\nLine 3\nLine 4")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(CHAT_COMPOSER_SEND_BUTTON_TAG)
            .assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun meshTabOpensNearbyAndSettingsStackRoutes() {
        launchApp(onboardingComplete = true)
        waitForShellEntry()

        composeRule.onNodeWithTag("bottom_nav_meshchat").performClick()
        waitForText("Join a channel")

        composeRule.onNodeWithContentDescription("Nearby peers").performClick()
        waitForText("Nearby Devices")
        pressBack()
        waitForText("Join a channel")

        composeRule.onNodeWithContentDescription("Mesh settings").performClick()
        waitForText("Insight Mesh Settings")
    }

    @Test
    fun homeQuickActionsOpenStoreAndPackageLibrary() {
        launchApp(onboardingComplete = true)
        waitForHomeShortcuts()

        composeRule.onNodeWithTag("home_chip_OpenCatalog", useUnmergedTree = true).performClick()
        waitForText("Store")

        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        waitForHomeShortcuts()

        composeRule.onNodeWithTag("home_chip_OpenLibrary", useUnmergedTree = true).performClick()
        waitForText("Library")
    }

    @Test
    fun mapsTabRendersSearchAndOverlayChrome() {
        launchApp(onboardingComplete = true)
        waitForShellEntry()

        composeRule.onNodeWithTag("bottom_nav_maps").performClick()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText("Search places or coordinates")
        }
        composeRule.onNodeWithText("Search places or coordinates").assertIsDisplayed()
    }

    @Test
    fun mapsFullscreenRouteCanEnterAndExit() {
        launchApp(onboardingComplete = true)
        waitForShellEntry()

        composeRule.onNodeWithTag("bottom_nav_maps").performClick()
        waitForText("Search places or coordinates")

        composeRule.onNodeWithContentDescription("Open fullscreen").performClick()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasContentDescription("Exit fullscreen") && !hasTag("bottom_nav_home")
        }

        composeRule.onNodeWithContentDescription("Exit fullscreen").performClick()
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasContentDescription("Open fullscreen") && hasTag("bottom_nav_home")
        }
    }

    private fun launchApp(onboardingComplete: Boolean) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking {
            runtimeEntryPoint(context.applicationContext)
                .preferencesRepository()
                .setOnboardingComplete(onboardingComplete)
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForAppEntry() {
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasTag("bottom_nav_home") || hasText("Continue")
        }
    }

    private fun waitForShellEntry() {
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasTag("bottom_nav_home")
        }
    }

    /** The tab bar shows during Home's Loading state; the shortcut chips only exist once Home is ready. */
    private fun waitForHomeShortcuts() {
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasTag("home_chip_OpenLibrary")
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 20_000) {
            hasText(text)
        }
        composeRule.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
    }

    private fun runtimeEntryPoint(appContext: android.content.Context): RuntimePackageEntryPoint =
        EntryPointAccessors.fromApplication(appContext, RuntimePackageEntryPoint::class.java)

    private fun hasTag(tag: String): Boolean = runCatching {
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }.getOrDefault(false)

    private fun hasText(text: String): Boolean = runCatching {
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }.getOrDefault(false)

    private fun hasContentDescription(description: String): Boolean = runCatching {
        composeRule.onAllNodesWithContentDescription(description, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .isNotEmpty()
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
