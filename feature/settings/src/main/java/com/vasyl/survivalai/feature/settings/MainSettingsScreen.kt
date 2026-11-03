@file:Suppress("MatchingDeclarationName", "LongMethod", "CyclomaticComplexMethod", "MaxLineLength")

package com.vasyl.survivalai.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppBanner
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle
import com.vasyl.survivalai.core.ui.components.AppContentColumn
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.components.AppSwitchRow
import com.vasyl.survivalai.core.ui.components.inputs.AppTextField
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

internal data class PlantIdActionModel(
    val label: String,
    val enabled: Boolean,
    val destructive: Boolean,
)

private fun hasAnyMeshLocationPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

internal fun plantIdActionModel(
    preferences: AppPreferences,
): PlantIdActionModel = when (preferences.plantIdInstallState) {
    PlantAssetInstallState.Ready -> PlantIdActionModel("Remove offline data", true, true)
    PlantAssetInstallState.Installing -> PlantIdActionModel("Installing offline data", false, false)
    PlantAssetInstallState.NotInstalled,
    PlantAssetInstallState.Failed,
    -> PlantIdActionModel("Install offline data", true, false)
}

/** One hairline between rows of the same section. */
@Composable
internal fun SettingsRowDivider() {
    HorizontalDivider(color = AppBorder, thickness = 1.dp)
}

@Composable
fun MainSettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAgent: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenPackageStore: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenStore: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val summary by viewModel.summaryState.collectAsState()
    var showModeMenu by remember { mutableStateOf(false) }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    var meshUsername by remember(state.preferences.meshDisplayName) { mutableStateOf(state.preferences.meshDisplayName) }
    var pendingMeshLocationToggle by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val meshLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            when (pendingMeshLocationToggle) {
                "location" -> viewModel.toggleMeshLocationSharingEnabled()
                "path" -> viewModel.toggleMeshPathTrackingEnabled()
            }
        }
        pendingMeshLocationToggle = null
    }
    fun requestMeshLocationPermissionThen(setting: String, action: () -> Unit) {
        if (hasAnyMeshLocationPermission(context)) {
            action()
        } else {
            pendingMeshLocationToggle = setting
            meshLocationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
    val selectedChatMode = ChatMode.entries.firstOrNull { it.label == state.preferences.lastChatMode } ?: ChatMode.Auto
    val plantAction = plantIdActionModel(state.preferences)

    AppContentColumn {
        state.message?.let { message ->
            item { AppBanner(text = message, tone = AppBadgeTone.Neutral) }
        }

        item {
            AppSection(title = "Configure") {
                AppRow(
                    title = "My Agent",
                    summary = "${summary.activeModelName} | ${summary.activeVisionModel ?: "native/default vision"}",
                    onClick = onOpenAgent,
                    modifier = Modifier.testTag("settings_configure_My Agent"),
                )
                SettingsRowDivider()
                AppRow(
                    title = "Maps",
                    summary = summary.activeMapName,
                    onClick = onOpenMaps,
                    modifier = Modifier.testTag("settings_configure_Maps"),
                )
                SettingsRowDivider()
                AppRow(
                    title = "Downloads",
                    summary = "${summary.packageCounts.models} models | ${summary.packageCounts.maps} maps | " +
                        "${summary.packageCounts.knowledgePacks} knowledge packs",
                    onClick = onOpenPackageStore,
                    modifier = Modifier.testTag("settings_configure_Downloads"),
                )
                SettingsRowDivider()
                AppRow(
                    title = "Library",
                    summary = "Models, maps and knowledge packs on this device.",
                    onClick = onOpenLibrary,
                    modifier = Modifier.testTag("settings_configure_Library"),
                )
                SettingsRowDivider()
                AppRow(
                    title = "Store",
                    summary = "Find models that fit this device.",
                    onClick = onOpenStore,
                    modifier = Modifier.testTag("settings_configure_Store"),
                )
            }
        }

        item {
            AppSection(title = "General") {
                AppSwitchRow(
                    title = "Location context",
                    summary = "GPS and saved places available to chat and maps flows.",
                    checked = state.preferences.locationContextEnabled,
                    onCheckedChange = { viewModel.toggleLocationContextEnabled() },
                )
                SettingsRowDivider()
                AppSwitchRow(
                    title = "Return path backtracking",
                    summary = "Keep a local breadcrumb trail for route recall and export.",
                    checked = state.preferences.backtrackEnabled,
                    onCheckedChange = { viewModel.toggleBacktrackEnabled() },
                )
                SettingsRowDivider()
                Box {
                    AppRow(
                        title = "Default chat mode",
                        summary = "Choose how the assistant answers by default.",
                        onClick = { showModeMenu = true },
                        trailing = {
                            Text(
                                text = selectedChatMode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppTextSecondary,
                            )
                        },
                    )
                    DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }) {
                        ChatMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label) },
                                onClick = {
                                    showModeMenu = false
                                    viewModel.selectLastChatMode(mode)
                                },
                            )
                        }
                    }
                }
                SettingsRowDivider()
                AppSwitchRow(
                    title = "Plant ID auto-route",
                    summary = "Send image-based flora requests through the offline plant workflow.",
                    checked = state.preferences.plantIdToolEnabled,
                    onCheckedChange = { viewModel.togglePlantIdToolEnabled() },
                )
                SettingsRowDivider()
                AppRow(
                    title = "Plant ID offline data",
                    summary = state.preferences.plantIdInstallState.label,
                    trailing = {
                        AppButton(
                            text = plantAction.label,
                            style = AppButtonStyle.Secondary,
                            enabled = plantAction.enabled,
                            onClick = {
                                if (state.preferences.plantIdInstallState == PlantAssetInstallState.Ready) {
                                    viewModel.removePlantIdAssets()
                                } else {
                                    viewModel.installPlantIdAssets()
                                }
                            },
                        )
                    },
                )
            }
        }

        item {
            AppSection(title = "Insight Mesh") {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppTextField(
                        value = meshUsername,
                        onValueChange = { meshUsername = it },
                        label = "Username",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.updateMeshUsername(meshUsername) }),
                    )
                    Text(
                        text = "Used for messages, discovery, QR exchange, contacts, and map labels.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Local ID ${state.preferences.meshLocalPeerId.takeLast(12).ifBlank { "pending" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = AppTextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            text = "Save",
                            style = AppButtonStyle.Secondary,
                            onClick = { viewModel.updateMeshUsername(meshUsername) },
                        )
                    }
                }
                SettingsRowDivider()
                AppSwitchRow(
                    title = "Location sharing",
                    summary = if (state.preferences.meshLocationSharingEnabled) {
                        "Broadcasts location only to saved reachable contacts."
                    } else {
                        "Off. Contacts cannot see your mesh location."
                    },
                    checked = state.preferences.meshLocationSharingEnabled,
                    onCheckedChange = {
                        if (state.preferences.meshLocationSharingEnabled) {
                            viewModel.toggleMeshLocationSharingEnabled()
                        } else {
                            requestMeshLocationPermissionThen("location", viewModel::toggleMeshLocationSharingEnabled)
                        }
                    },
                )
                SettingsRowDivider()
                AppSwitchRow(
                    title = "Path tracking",
                    summary = "Stores a local dashed path from activation and shares path points only when location sharing is also on.",
                    checked = state.preferences.meshPathTrackingEnabled,
                    onCheckedChange = {
                        if (state.preferences.meshPathTrackingEnabled) {
                            viewModel.toggleMeshPathTrackingEnabled()
                        } else {
                            requestMeshLocationPermissionThen("path", viewModel::toggleMeshPathTrackingEnabled)
                        }
                    },
                )
                SettingsRowDivider()
                AppRow(
                    title = "Refresh current path",
                    summary = if (state.preferences.meshPathTrackingEnabled) {
                        "Clears local active path history and continues tracking."
                    } else {
                        "Clears local active path history."
                    },
                    trailing = {
                        AppButton(
                            text = "Reset",
                            style = AppButtonStyle.Secondary,
                            onClick = viewModel::resetMeshCurrentPath,
                        )
                    },
                )
            }
        }

        item {
            AppSection(title = "About") {
                AppRow(
                    title = "Details",
                    summary = "Version, device and download source.",
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.semantics { stateDescription = if (showDetails) "Expanded" else "Collapsed" },
                    trailing = {
                        Text(
                            text = if (showDetails) "Hide" else "Show",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTextSecondary,
                        )
                    },
                )
                if (showDetails) {
                    SettingsDetailRows(viewModel = viewModel, version = state.releaseVersion)
                }
            }
        }
    }
}

@Composable
private fun SettingsDetailRows(viewModel: SettingsViewModel, version: String) {
    // Collected only while the row is open, so the capability check never runs for people who do not look.
    val details by viewModel.deviceDetails.collectAsState()
    val rows = buildList {
        if (version.isNotBlank()) add("Version" to version)
        addAll(settingsDetailRows(details))
    }
    rows.forEach { (label, value) ->
        SettingsRowDivider()
        AppRow(title = label, summary = value)
    }
}
