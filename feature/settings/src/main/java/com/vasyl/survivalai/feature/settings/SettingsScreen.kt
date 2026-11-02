package com.vasyl.survivalai.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel

private enum class SettingsDestination {
    Main,
    Agent,
    Maps,
}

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

@Composable
fun SettingsScreen(
    onOpenPackageStore: () -> Unit = {},
    reselectCount: Int = 0,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    var destination by rememberSaveable { mutableStateOf(SettingsDestination.Main) }
    var handledReselectCount by rememberSaveable { mutableIntStateOf(reselectCount) }
    val packageActions = settingsPackageActions(onOpenPackageStore = onOpenPackageStore)

    LaunchedEffect(reselectCount) {
        if (reselectCount != handledReselectCount) {
            handledReselectCount = reselectCount
            destination = SettingsDestination.Main
        }
    }

    BackHandler(enabled = destination != SettingsDestination.Main) {
        destination = SettingsDestination.Main
    }

    when (destination) {
        SettingsDestination.Main -> MainSettingsScreen(
            viewModel = viewModel,
            onOpenAgent = { destination = SettingsDestination.Agent },
            onOpenMaps = { destination = SettingsDestination.Maps },
            onOpenPackageStore = packageActions.mainPackages,
        )

        SettingsDestination.Agent -> AgentSettingsScreen(
            viewModel = viewModel,
            onBack = { destination = SettingsDestination.Main },
            onOpenPackageStore = packageActions.agentPackageStore,
        )

        SettingsDestination.Maps -> MapsSettingsScreen(
            viewModel = viewModel,
            onBack = { destination = SettingsDestination.Main },
        )
    }
}
