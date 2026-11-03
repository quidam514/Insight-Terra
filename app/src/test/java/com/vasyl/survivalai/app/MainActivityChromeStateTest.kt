package com.vasyl.survivalai.app

import com.vasyl.survivalai.app.home.homeRoute
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.feature.chat.chatRoute
import com.vasyl.survivalai.feature.meshchat.meshChatConversationRoute
import com.vasyl.survivalai.feature.meshchat.meshChatNearbyRoute
import com.vasyl.survivalai.feature.meshchat.meshChatRoute
import com.vasyl.survivalai.feature.meshchat.meshChatSettingsRoute
import com.vasyl.survivalai.feature.packs.insightStoreRoute
import com.vasyl.survivalai.feature.packs.packsRoute
import com.vasyl.survivalai.feature.maps.mapsFullscreenRoute
import com.vasyl.survivalai.feature.maps.mapsRoute
import com.vasyl.survivalai.feature.settings.SETTINGS_AGENT_ROUTE
import com.vasyl.survivalai.feature.settings.SETTINGS_MAPS_ROUTE
import com.vasyl.survivalai.feature.settings.SETTINGS_PACKAGE_STORE_ROUTE
import com.vasyl.survivalai.feature.settings.settingsRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun secondaryRoutesStackOnTheCurrentTabSoBackReturnsToTheCaller() {
        listOf(
            packsRoute,
            insightStoreRoute,
            SETTINGS_PACKAGE_STORE_ROUTE,
            meshChatNearbyRoute,
            meshChatSettingsRoute,
        ).forEach { route ->
            assertEquals(route, NavigationRouteMode.Stack, navigationModeForRoute(route))
        }
    }

    @Test
    fun everyBottomTabUsesRootNavigation() {
        listOf(homeRoute, chatRoute, meshChatRoute, mapsRoute, settingsRoute).forEach { route ->
            assertEquals(route, NavigationRouteMode.Root, navigationModeForRoute(route))
        }
    }

    @Test
    fun selectedTabFollowsTheRouteFamily() {
        assertEquals(settingsRoute, selectedTabForRoute(SETTINGS_PACKAGE_STORE_ROUTE, homeRoute))
        assertEquals(meshChatRoute, selectedTabForRoute(meshChatNearbyRoute, homeRoute))
        assertEquals(mapsRoute, selectedTabForRoute(mapsFullscreenRoute, homeRoute))
    }

    @Test
    fun sharedRoutesKeepTheTabTheyWereOpenedFrom() {
        assertEquals(mapsRoute, selectedTabForRoute(packsRoute, mapsRoute))
        assertEquals(homeRoute, selectedTabForRoute(insightStoreRoute, homeRoute))
        assertEquals(chatRoute, selectedTabForRoute(null, chatRoute))
    }

    @Test
    fun tappingTheOpenTabRootDoesNothing() {
        assertEquals(
            TabTapAction.None,
            tabTapActionFor(tab = homeRoute, currentRoute = homeRoute, selectedTab = homeRoute),
        )
    }

    @Test
    fun tappingTheSelectedTabFromANestedScreenReturnsToItsRoot() {
        assertEquals(
            TabTapAction.PopToRoot,
            tabTapActionFor(tab = meshChatRoute, currentRoute = meshChatNearbyRoute, selectedTab = meshChatRoute),
        )
        assertEquals(
            TabTapAction.PopToRoot,
            tabTapActionFor(tab = homeRoute, currentRoute = packsRoute, selectedTab = homeRoute),
        )
    }

    @Test
    fun tappingAnotherTabSwitchesToIt() {
        assertEquals(
            TabTapAction.Switch,
            tabTapActionFor(tab = chatRoute, currentRoute = meshChatNearbyRoute, selectedTab = meshChatRoute),
        )
    }

    @Test
    fun backArrowOnlyAppearsOnNestedScreens() {
        listOf(homeRoute, chatRoute, meshChatRoute, settingsRoute).forEach { route ->
            assertFalse(route, routeShowsBackArrow(route))
        }
        listOf(packsRoute, insightStoreRoute, SETTINGS_PACKAGE_STORE_ROUTE, meshChatNearbyRoute).forEach { route ->
            assertTrue(route, routeShowsBackArrow(route))
        }
    }

    @Test
    fun conversationRouteEncodesIdsThatContainRouteCharacters() {
        assertEquals("meshchat/conversation/conv-7", meshChatConversationRoute("conv-7"))
        assertEquals("meshchat/conversation/a%2Fb%20%23c", meshChatConversationRoute("a/b #c"))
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
    fun routeStatusOnlyAppearsWhileSetupIsIncomplete() {
        assertEquals("Needs setup", routeStatusLabel(setupReady = false))
        assertNull(routeStatusLabel(setupReady = true))
    }

    @Test
    fun routeLabelUsesUpdatedPackageNaming() {
        assertEquals("Library", routeLabel(packsRoute))
        assertEquals("Store", routeLabel(insightStoreRoute))
        assertEquals("Downloads", routeLabel(SETTINGS_PACKAGE_STORE_ROUTE))
    }

    @Test
    fun settingsSubpagesSelectTheSettingsTabAndShowTheBackArrow() {
        listOf(SETTINGS_AGENT_ROUTE, SETTINGS_MAPS_ROUTE).forEach { route ->
            assertEquals(route, settingsRoute, selectedTabForRoute(route, homeRoute))
            assertEquals(route, NavigationRouteMode.Stack, navigationModeForRoute(route))
            assertTrue(route, routeShowsBackArrow(route))
        }
    }

    @Test
    fun settingsSubpagesHaveTheirOwnTitles() {
        assertEquals("My Agent", routeLabel(SETTINGS_AGENT_ROUTE))
        assertEquals("Map settings", routeLabel(SETTINGS_MAPS_ROUTE))
    }

    @Test
    fun tappingSettingsFromASubpageReturnsToItsRoot() {
        assertEquals(
            TabTapAction.PopToRoot,
            tabTapActionFor(tab = settingsRoute, currentRoute = SETTINGS_MAPS_ROUTE, selectedTab = settingsRoute),
        )
    }

    @Test
    fun chatRouteUsesAssistantTitle() {
        assertEquals("Assistant", routeLabel(chatRoute))
        assertEquals("Home", routeLabel(homeRoute))
    }

    @Test
    fun logoShowsOnTabRoutesAndHomeDropsTheRedundantTitle() {
        listOf(homeRoute, chatRoute, meshChatRoute, mapsRoute, settingsRoute).forEach { route ->
            assertTrue(route, routeShowsLogo(route))
        }
        listOf(packsRoute, insightStoreRoute, SETTINGS_PACKAGE_STORE_ROUTE, meshChatNearbyRoute).forEach { route ->
            assertFalse(route, routeShowsLogo(route))
        }
        assertEquals("", topBarTitleFor(homeRoute))
        assertEquals("Assistant", topBarTitleFor(chatRoute))
        assertEquals("Library", topBarTitleFor(packsRoute))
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
