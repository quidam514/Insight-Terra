@file:Suppress("MatchingDeclarationName")

package com.vasyl.survivalai.feature.settings

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel

internal data class SettingsPackageActions(
    val mainPackages: () -> Unit,
    val agentPackageStore: () -> Unit,
)

internal fun settingsPackageActions(
    onOpenPackageStore: () -> Unit,
): SettingsPackageActions = SettingsPackageActions(
    mainPackages = onOpenPackageStore,
    agentPackageStore = onOpenPackageStore,
)

const val SETTINGS_PACKAGE_STORE_ROUTE = "settings/package-store"
const val SETTINGS_AGENT_ROUTE = "settings/agent"
const val SETTINGS_MAPS_ROUTE = "settings/maps"

/**
 * The Settings tab root. My Agent and Map settings are real routes (see [SETTINGS_AGENT_ROUTE] and
 * [SETTINGS_MAPS_ROUTE]), so back and a tab re-tap are handled by the navigation stack.
 */
@Composable
fun SettingsScreen(
    onOpenAgent: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenPackageStore: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenStore: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    MainSettingsScreen(
        viewModel = viewModel,
        onOpenAgent = onOpenAgent,
        onOpenMaps = onOpenMaps,
        onOpenPackageStore = settingsPackageActions(onOpenPackageStore).mainPackages,
        onOpenLibrary = onOpenLibrary,
        onOpenStore = onOpenStore,
    )
}
