package com.vasyl.survivalai.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vasyl.survivalai.app.testing.prepareConnectedDeviceForUiTest
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppTopBar
import com.vasyl.survivalai.core.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun prepareDevice() {
        prepareConnectedDeviceForUiTest()
    }

    @Test
    fun longTitleKeepsTrailingActionVisible() {
        composeRule.setContent {
            AppTheme {
                AppTopBar(
                    title = "A".repeat(500),
                    onBack = {},
                    trailing = { Text("Action", modifier = Modifier.testTag("trailing")) },
                )
            }
        }
        composeRule.onNodeWithTag("trailing").assertIsDisplayed()
    }

    @Test
    fun rowGrowsAtDoubleFontSize() {
        var fontScale by mutableFloatStateOf(1f)
        composeRule.setContent {
            AppTheme {
                val base = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                    Box(Modifier.fillMaxWidth()) {
                        AppRow(
                            title = "Offline maps",
                            summary = "Download regions to use without a connection",
                            modifier = Modifier.testTag("row"),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val normalHeight = composeRule.onNodeWithTag("row").fetchSemanticsNode().size.height
        composeRule.runOnIdle { fontScale = 2f }
        composeRule.waitForIdle()
        val largeHeight = composeRule.onNodeWithTag("row").fetchSemanticsNode().size.height
        assertTrue("Row should grow at 200% font ($normalHeight -> $largeHeight)", largeHeight > normalHeight)
        composeRule.onNodeWithText("Download regions to use without a connection").assertIsDisplayed()
    }

    @Test
    fun iconOnlyBackHasLabel() {
        composeRule.setContent {
            AppTheme { AppTopBar(title = "Settings", onBack = {}) }
        }
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
    }

    @Test
    fun rowTouchTargetIsAtLeast48dp() {
        composeRule.setContent {
            AppTheme {
                AppRow(title = "Maps", onClick = {}, modifier = Modifier.testTag("row"))
            }
        }
        composeRule.onNodeWithTag("row").assertHeightIsAtLeast(48.dp)
    }
}
