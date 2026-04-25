package com.vasyl.survivalai.app.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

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

        composeRule.onNodeWithTag("home_header_logo").assertIsDisplayed()
        composeRule.onAllNodesWithText("INSIGHT TERRA").assertCountEquals(0)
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

        composeRule.onNodeWithText("Setup required").assertIsDisplayed()
        composeRule.onNodeWithText("0 sources").assertIsDisplayed()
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

        composeRule.onRoot().performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("FIELD READINESS").assertIsDisplayed()
        composeRule.onAllNodesWithText("Save Location").assertCountEquals(0)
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
