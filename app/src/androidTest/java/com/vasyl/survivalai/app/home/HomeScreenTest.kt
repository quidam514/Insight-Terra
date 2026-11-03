package com.vasyl.survivalai.app.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vasyl.survivalai.app.testing.prepareConnectedDeviceForUiTest
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.ui.theme.AppTheme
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
    fun libraryRowDispatchesOpenLibrary() {
        val actions = show(populatedState())

        composeRule.onNodeWithTag("home_chip_OpenLibrary").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(listOf(HomeAction.OpenLibrary), actions) }
    }

    @Test
    fun storeRowDispatchesOpenCatalog() {
        val actions = show(populatedState())

        composeRule.onNodeWithTag("home_chip_OpenCatalog").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(listOf(HomeAction.OpenCatalog), actions) }
    }

    @Test
    fun shortcutTilesDispatchTheirActions() {
        val actions = show(populatedState())

        composeRule.onNodeWithTag("home_chip_OpenChat").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("home_chip_OpenMaps").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(listOf(HomeAction.ResumeChat, HomeAction.OpenMaps), actions) }
        listOf("Assistant", "Maps", "Store", "Library").forEach { label ->
            composeRule.onNode(hasTestTag("home_chip_Open" + label.tileKey()) and hasText(label)).assertIsDisplayed()
        }
    }

    @Test
    fun deviceSummaryShowsRealValuesOnly() {
        show(readyState(), HomeDeviceStatus(timeLabel = "09:41", batteryPercent = 87))

        composeRule.onNodeWithTag("home_device_time").assertIsDisplayed()
        composeRule.onNodeWithText("87%").assertIsDisplayed()
        composeRule.onNodeWithTag("home_device_location").assertIsDisplayed()
        composeRule.onNodeWithTag("home_device_storage").assertIsDisplayed()
        composeRule.onAllNodesWithText("--", substring = true).assertCountEquals(0)
    }

    @Test
    fun deviceSummaryLeavesOutWhatIsUnknown() {
        show(readyState())

        composeRule.onAllNodesWithTag("home_device_time").assertCountEquals(0)
        composeRule.onAllNodesWithTag("home_device_battery").assertCountEquals(0)
    }

    @Test
    fun assistantSectionOffersSetupWhenMissingAndOpenWhenReady() {
        val missing = show(buildHomeUiState(HomeSnapshot(nowMillis = NOW)))
        composeRule.onNode(hasScrollAction()).performScrollToKey("assistant")
        composeRule.onNodeWithTag("home_assistant").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(listOf(HomeAction.OpenSettings), missing) }
    }

    @Test
    fun assistantSectionOpensChatWhenReady() {
        val actions = show(readyState())
        composeRule.onNode(hasScrollAction()).performScrollToKey("assistant")
        composeRule.onNodeWithTag("home_assistant").performClick()
        composeRule.onNodeWithText("Open assistant").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf(HomeAction.ResumeChat), actions) }
    }

    @Test
    fun nothingOnScreenUsesTheWordReadiness() {
        show(populatedState())

        composeRule.onAllNodesWithText("readiness", substring = true, ignoreCase = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("critical", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test
    fun loadingShowsNoReadinessOrNumbers() {
        show(HomeUiState())

        composeRule.onNodeWithTag("home_loading").assertIsDisplayed()
        composeRule.onAllNodesWithText("Setup").assertCountEquals(0)
        composeRule.onAllNodesWithText("Device").assertCountEquals(0)
        composeRule.onAllNodesWithTag("home_chip_OpenChat").assertCountEquals(0)
        composeRule.onAllNodesWithText("Offline content").assertCountEquals(0)
        composeRule.onAllNodesWithText("%", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithTag("home_attention").assertCountEquals(0)
    }

    @Test
    fun failedStateOffersRetry() {
        var retries = 0
        composeRule.setContent {
            AppTheme {
                HomeScreenContent(
                    uiState = HomeUiState(contentState = HomeContentState.Failed),
                    onAction = {},
                    onRetry = { retries++ },
                )
            }
        }

        composeRule.onNodeWithTag("home_error").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun bannerNamesTheMissingItemAndLinksToIt() {
        val actions = show(buildHomeUiState(HomeSnapshot(nowMillis = NOW)))

        composeRule.onNodeWithTag("home_attention").assertIsDisplayed()
        composeRule.onNodeWithText("Assistant is missing", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("critical", substring = true, ignoreCase = true).assertCountEquals(0)
        composeRule.onNodeWithText("Open settings").performClick()
        composeRule.runOnIdle { assertEquals(listOf(HomeAction.OpenSettings), actions) }
    }

    @Test
    fun noBannerWhenEverythingIsReady() {
        show(readyState())

        composeRule.onNodeWithText("Setup").assertIsDisplayed()
        composeRule.onAllNodesWithTag("home_attention").assertCountEquals(0)
    }

    @Test
    fun setupRowsShowStatusWordsWithoutPercentages() {
        show(populatedState())

        composeRule.onNodeWithTag("home_setup_ai_model").assertIsDisplayed()
        composeRule.onAllNodesWithText("%", substring = true).assertCountEquals(0)
    }

    @Test
    fun saveLocationStaysReachableAsARow() {
        val actions = show(readyState())

        composeRule.onNode(hasScrollAction()).performScrollToKey("save_location")
        composeRule.onNodeWithTag("home_save_location").performClick()
        composeRule.runOnIdle { assertEquals(listOf(HomeAction.SaveLocation), actions) }
    }

    private fun String.tileKey(): String = if (this == "Assistant") "Chat" else if (this == "Store") "Catalog" else this

    private fun show(state: HomeUiState, deviceStatus: HomeDeviceStatus = HomeDeviceStatus()): MutableList<HomeAction> {
        val actions = mutableListOf<HomeAction>()
        composeRule.setContent {
            AppTheme {
                HomeScreenContent(uiState = state, onAction = { actions += it }, deviceStatus = deviceStatus)
            }
        }
        composeRule.waitForIdle()
        return actions
    }

    private fun populatedState(): HomeUiState = buildHomeUiState(
        HomeSnapshot(
            nowMillis = NOW,
            model = HomeModelSnapshot(
                agentName = "INSIGHT TERRA",
                ready = true,
                summary = "Local runtime available.",
            ),
            knowledgePackCount = 1,
            vaultDocumentCount = 1,
        ),
    )

    private fun readyState(): HomeUiState = buildHomeUiState(
        HomeSnapshot(
            nowMillis = NOW,
            telemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = true,
                providerEnabled = true,
                trackingActive = true,
            ),
            currentLocation = LocationSnapshot(
                latitude = 45.5017,
                longitude = -73.5673,
                accuracyMeters = 8f,
                capturedAtEpochMillis = NOW - 30_000L,
            ),
            model = HomeModelSnapshot(
                agentName = "INSIGHT TERRA",
                ready = true,
                summary = "Local runtime available.",
            ),
            mapCatalog = com.vasyl.survivalai.core.common.model.OfflineMapCatalogState(
                activePackId = "ontario",
                packs = listOf(readyMapPack()),
            ),
            knowledgePackCount = 1,
            vaultDocumentCount = 1,
            freeStorageBytes = 9_000_000_000L,
            totalStorageBytes = 12_000_000_000L,
        ),
    )

    private fun readyMapPack() = com.vasyl.survivalai.core.common.model.OfflineMapPackState(
        pack = com.vasyl.survivalai.core.common.model.PackSummary(
            id = "ontario",
            title = "Ontario",
            fileName = "ontario.mbtiles",
            category = com.vasyl.survivalai.core.common.model.PackCategory.Maps,
            status = com.vasyl.survivalai.core.common.model.PackStatus.Installed,
            sizeBytes = 1_000_000L,
            source = com.vasyl.survivalai.core.common.model.PackSource.PackageStore,
            description = "Ontario offline region",
            formatSpec = "MBTiles",
            hardwareFit = "Storage bound",
            tags = listOf("Canada"),
            localPath = "/packs/ontario.mbtiles",
        ),
        descriptor = com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor(isRenderable = true),
        lifecycleStatus = com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus.Active,
    )

    companion object {
        private const val NOW = 1_777_777_700_000L
    }
}
