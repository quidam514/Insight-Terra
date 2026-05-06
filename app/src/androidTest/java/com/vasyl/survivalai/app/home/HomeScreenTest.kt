package com.vasyl.survivalai.app.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.ui.theme.AppTheme
import com.vasyl.survivalai.app.testing.prepareConnectedDeviceForUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun prepareDevice() {
        prepareConnectedDeviceForUiTest()
    }

    @Test
    fun quickActionChipDispatchesNewChatAction() {
        var selectedAction: HomeAction? = null
        composeRule.setContent {
            AppTheme {
                HomeScreenContent(
                    uiState = populatedState(),
                    onAction = { selectedAction = it },
                )
            }
        }
        settleHomeAnimations()

        waitForTag("home_chip_NewChat")
        composeRule.onNodeWithTag("home_chip_NewChat").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertEquals(HomeAction.NewChat, selectedAction)
        }
    }

    @Test
    fun headerUsesLogoWithoutDuplicateBrandText() {
        composeRule.setContent {
            AppTheme {
                HomeScreenContent(
                    uiState = populatedState(),
                    onAction = {},
                )
            }
        }
        settleHomeAnimations()

        waitForTag("home_dashboard_header")
        composeRule.onNodeWithTag("home_dashboard_header").assertIsDisplayed()
        composeRule.onAllNodesWithText("INSIGHT TERRA").assertCountEquals(1)
    }

    @Test
    fun agentCardShowsSetupWarningWhenAgentIsMissing() {
        composeRule.setContent {
            AppTheme {
                HomeScreenContent(
                    uiState = buildHomeUiState(
                        HomeSnapshot(
                            nowMillis = NOW,
                            elapsedRealtimeMillis = 60_000L,
                            telemetry = GpsTelemetry(
                                permissionGranted = false,
                                precisePermissionGranted = false,
                                providerEnabled = false,
                            ),
                        ),
                    ),
                    onAction = {},
                )
            }
        }
        settleHomeAnimations()

        waitForText("Needs setup")
        composeRule.onAllNodesWithText("Needs setup").assertCountEquals(2)
        composeRule.onNodeWithText("Model not selected").assertIsDisplayed()
        composeRule.onAllNodesWithText("Open Settings ->").assertCountEquals(0)
    }

    @Test
    fun dashboardStopsAtFieldReadinessAfterRedesign() {
        composeRule.setContent {
            AppTheme {
                HomeScreenContent(
                    uiState = populatedState().copy(
                        location = populatedState().location.copy(message = "Camp saved"),
                    ),
                    onAction = {},
                )
            }
        }
        settleHomeAnimations()
        waitForTag("home_dashboard_header")

        composeRule.onRoot().performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        waitForText("App readiness")
        composeRule.onNodeWithText("App readiness").assertIsDisplayed()
        composeRule.onAllNodesWithText("Save Location").assertCountEquals(0)
    }

    private fun settleHomeAnimations() {
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }

    private fun populatedState(): HomeUiState = buildHomeUiState(
        HomeSnapshot(
            nowMillis = NOW,
            elapsedRealtimeMillis = 60_000L,
            battery = HomeBatterySnapshot(levelPercent = 82, charging = false, available = true),
            batterySparkline = listOf(88, 87, 86, 84, 83, 82),
            model = HomeModelSnapshot(
                agentName = "INSIGHT TERRA",
                ready = true,
                summary = "Local runtime available.",
            ),
            knowledgePackCount = 1,
            installedPackCount = 3,
            vaultDocumentCount = 1,
        ),
    )

    companion object {
        private const val NOW = 1_777_777_700_000L
    }
}
