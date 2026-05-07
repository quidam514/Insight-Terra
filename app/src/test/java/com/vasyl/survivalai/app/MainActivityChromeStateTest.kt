package com.vasyl.survivalai.app

import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.feature.chat.chatRoute
import com.vasyl.survivalai.feature.meshchat.meshChatConversationRoute
import com.vasyl.survivalai.feature.meshchat.meshChatRoute
import com.vasyl.survivalai.feature.packs.insightStoreRoute
import com.vasyl.survivalai.feature.packs.packsRoute
import com.vasyl.survivalai.feature.maps.mapsFullscreenRoute
import com.vasyl.survivalai.feature.maps.mapsRoute
import com.vasyl.survivalai.feature.settings.SETTINGS_PACKAGE_STORE_ROUTE
import com.vasyl.survivalai.feature.settings.settingsRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityChromeStateTest {

    @Test
    fun fullscreenMapsRouteHidesAllChrome() {
        assertEquals(
            ShellChromeState(
                showTopBar = false,
                showBottomBar = false,
            ),
            shellChromeStateForRoute(mapsFullscreenRoute),
        )
    }

    @Test
    fun standardMapsRouteKeepsBottomNavigationAvailable() {
        assertEquals(
            ShellChromeState(
                showTopBar = false,
                showBottomBar = true,
            ),
            shellChromeStateForRoute(mapsRoute),
        )
    }

    @Test
    fun nonMapsRoutesKeepStandardChrome() {
        assertEquals(
            ShellChromeState(
                showTopBar = true,
                showBottomBar = true,
            ),
            shellChromeStateForRoute("home"),
        )
    }

    @Test
    fun fullscreenMapsRouteUsesStackNavigation() {
        assertEquals(
            NavigationRouteMode.Stack,
            navigationModeForRoute(mapsFullscreenRoute),
        )
    }

    @Test
    fun standardRoutesUseRootNavigation() {
        assertEquals(
            NavigationRouteMode.Root,
            navigationModeForRoute(mapsRoute),
        )
        assertEquals(
            NavigationRouteMode.Root,
            navigationModeForRoute(settingsRoute),
        )
    }

    @Test
    fun onboardingGateDependsOnCompletionFlagOnly() {
        assertTrue(
            !AppPreferences(onboardingComplete = false).onboardingComplete,
        )
        assertFalse(
            !AppPreferences(onboardingComplete = true).onboardingComplete,
        )
    }

    @Test
    fun onboardingGateWaitsForPersistedPreferencesBeforeRendering() {
        assertFalse(shouldShowOnboarding(preferencesLoaded = false, onboardingComplete = false))
        assertTrue(shouldShowOnboarding(preferencesLoaded = true, onboardingComplete = false))
        assertFalse(shouldShowOnboarding(preferencesLoaded = true, onboardingComplete = true))
    }

    @Test
    fun startupLoadingOnlyShowsBeforePreferencesAreLoaded() {
        assertTrue(shouldShowStartupLoading(preferencesLoaded = false))
        assertFalse(shouldShowStartupLoading(preferencesLoaded = true))
    }

    @Test
    fun setupReadinessRequiresModelAndRenderableMapPack() {
        assertTrue(
            isSetupReady(
                modelRequirementSatisfied = true,
                mapRequirementSatisfied = true,
            ),
        )
        assertFalse(
            isSetupReady(
                modelRequirementSatisfied = false,
                mapRequirementSatisfied = true,
            ),
        )
        assertFalse(
            isSetupReady(
                modelRequirementSatisfied = true,
                mapRequirementSatisfied = false,
            ),
        )
    }

    @Test
    fun routeStatusSurfacesSetupRecoveryBeforeRouteMode() {
        assertEquals(
            "SETUP",
            routeStatusLabel(currentRoute = "home", setupReady = false),
        )
        assertEquals(
            "READY",
            routeStatusLabel(currentRoute = "home", setupReady = true),
        )
        assertEquals(
            "Open",
            routeStatusLabel(currentRoute = settingsRoute, setupReady = true),
        )
    }

    @Test
    fun routeLabelUsesUpdatedPackageNaming() {
        assertEquals("Packages", routeLabel(packsRoute))
        assertEquals("Store", routeLabel(insightStoreRoute))
        assertEquals("Package Store", routeLabel(SETTINGS_PACKAGE_STORE_ROUTE))
    }

    @Test
    fun chatRouteUsesAgentTitle() {
        assertEquals("Agent", routeLabel(chatRoute))
    }

    @Test
    fun meshRoutesUseMeshTitle() {
        assertEquals("Insight Mesh", routeLabel(meshChatRoute))
        assertEquals("Insight Mesh", routeLabel(meshChatConversationRoute(conversationId = "conv-7")))
    }

    @Test
    fun meshConversationBelongsToMeshRootFamily() {
        assertTrue(routeBelongsToRootFamily(meshChatConversationRoute("conv-7"), meshChatRoute))
    }
}
