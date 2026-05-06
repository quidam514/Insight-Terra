@file:Suppress("MatchingDeclarationName", "MagicNumber", "LongParameterList", "MaxLineLength")

package com.vasyl.survivalai.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vasyl.survivalai.core.ui.components.terraScreenBrush
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraInfoDim
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.data.preferences.AppPreferences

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
    PlantAssetInstallState.Ready -> PlantIdActionModel("Remove offline assets", true, true)
    PlantAssetInstallState.Installing -> PlantIdActionModel("Installing offline assets", false, false)
    PlantAssetInstallState.NotInstalled,
    PlantAssetInstallState.Failed,
    -> PlantIdActionModel("Install offline assets", true, false)
}

@Composable
fun MainSettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAgent: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenPackageStore: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val summary by viewModel.summaryState.collectAsState()
    var showModeMenu by remember { mutableStateOf(false) }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush())
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeaderBar(title = "Settings")

        SettingsSectionLabel("General")

        SettingsCard {
            SettingsToggleRow(
                title = "Location context",
                checked = state.preferences.locationContextEnabled,
                subtitle = "GPS and saved places available to chat and maps flows.",
                onToggle = viewModel::toggleLocationContextEnabled,
            )
            SettingsDivider()
            SettingsToggleRow(
                title = "Return path backtracking",
                checked = state.preferences.backtrackEnabled,
                subtitle = "Keep a local breadcrumb trail for route recall and export.",
                onToggle = viewModel::toggleBacktrackEnabled,
            )
            SettingsDivider()
            SettingsValueRow(
                title = "Default chat mode",
                value = selectedChatMode.label,
                subtitle = "Seed the composer with the preferred field-response posture.",
                onClick = { showModeMenu = true },
            )
            SettingsDivider()
            SettingsToggleRow(
                title = "Plant ID auto-route",
                checked = state.preferences.plantIdToolEnabled,
                subtitle = "Send image-based flora requests through the offline plant workflow.",
                onToggle = viewModel::togglePlantIdToolEnabled,
            )
            SettingsDivider()
            PlantOfflineAssetsRow(
                installStateLabel = state.preferences.plantIdInstallState.label,
                actionLabel = plantAction.label,
                actionEnabled = plantAction.enabled,
                actionAccent = if (plantAction.destructive) SettingsAccentCoral else SettingsAccentTeal,
                onClick = {
                    if (state.preferences.plantIdInstallState == PlantAssetInstallState.Ready) {
                        viewModel.removePlantIdAssets()
                    } else {
                        viewModel.installPlantIdAssets()
                    }
                },
            )
        }

        SettingsSectionLabel("Insight Mesh")

        SettingsCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = meshUsername,
                    onValueChange = { meshUsername = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Username", color = SettingsTextSecondary) },
                    supportingText = {
                        Text(
                            text = "Used for messages, discovery, QR exchange, contacts, and map labels.",
                            color = SettingsTextMuted,
                            fontSize = 10.sp,
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { viewModel.updateMeshUsername(meshUsername) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SettingsElevated,
                        unfocusedContainerColor = SettingsElevated,
                        focusedBorderColor = SettingsBorder,
                        unfocusedBorderColor = SettingsBorder,
                        focusedTextColor = SettingsTextPrimary,
                        unfocusedTextColor = SettingsTextPrimary,
                    ),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Local ID ${state.preferences.meshLocalPeerId.takeLast(12).ifBlank { "pending" }}", color = SettingsTextMuted, fontSize = 11.sp)
                    Text("Save", color = SettingsAccentTeal, fontSize = 12.sp, modifier = Modifier.clickable { viewModel.updateMeshUsername(meshUsername) })
                }
            }
            SettingsDivider()
            SettingsToggleRow(
                title = "Location sharing",
                checked = state.preferences.meshLocationSharingEnabled,
                subtitle = if (state.preferences.meshLocationSharingEnabled) {
                    "Broadcasts location only to saved reachable contacts."
                } else {
                    "Off. Contacts cannot see your mesh location."
                },
                onToggle = {
                    if (state.preferences.meshLocationSharingEnabled) {
                        viewModel.toggleMeshLocationSharingEnabled()
                    } else {
                        requestMeshLocationPermissionThen("location", viewModel::toggleMeshLocationSharingEnabled)
                    }
                },
            )
            SettingsDivider()
            SettingsToggleRow(
                title = "Path tracking",
                checked = state.preferences.meshPathTrackingEnabled,
                subtitle = "Stores a local dashed path from activation and shares path points only when location sharing is also on.",
                onToggle = {
                    if (state.preferences.meshPathTrackingEnabled) {
                        viewModel.toggleMeshPathTrackingEnabled()
                    } else {
                        requestMeshLocationPermissionThen("path", viewModel::toggleMeshPathTrackingEnabled)
                    }
                },
            )
            SettingsDivider()
            MeshPathResetRow(
                enabled = state.preferences.meshPathTrackingEnabled,
                onReset = viewModel::resetMeshCurrentPath,
            )
        }

        DropdownMenu(
            expanded = showModeMenu,
            onDismissRequest = { showModeMenu = false },
        ) {
            ChatMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label, color = SettingsTextPrimary) },
                    onClick = {
                        showModeMenu = false
                        viewModel.selectLastChatMode(mode)
                    },
                )
            }
        }

        SettingsSectionLabel("Configure")

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 110.dp, max = 140.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            userScrollEnabled = false,
        ) {
            item {
                ConfigureCard(
                    icon = Icons.Outlined.SmartToy,
                    accent = SettingsAccentBlue,
                    iconBg = TerraInfoDim,
                    title = "My Agent",
                    subtitle = "${summary.activeModelName} | ${summary.activeVisionModel ?: "native/default vision"}",
                    onClick = onOpenAgent,
                )
            }
            item {
                ConfigureCard(
                    icon = Icons.Outlined.Map,
                    accent = SettingsAccentEmerald,
                    iconBg = TerraAccentDim,
                    title = "Maps",
                    subtitle = summary.activeMapName,
                    onClick = onOpenMaps,
                )
            }
            item {
                ConfigureCard(
                    icon = Icons.Outlined.Inventory2,
                    accent = SettingsAccentViolet,
                    iconBg = TerraSurface2,
                    title = "Packages",
                    subtitle = "M ${summary.packageCounts.models} | Map ${summary.packageCounts.maps} | K ${summary.packageCounts.knowledgePacks}",
                    onClick = onOpenPackageStore,
                )
            }
        }

        state.message?.let {
            SettingsCard(padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = it,
                    color = SettingsAccentTeal,
                    fontSize = 12.sp,
                )
            }
        }

        Text(
            text = state.releaseVersion,
            color = SettingsTextMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun PlantOfflineAssetsRow(
    installStateLabel: String,
    actionLabel: String,
    actionEnabled: Boolean,
    actionAccent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Plant ID offline assets",
                color = SettingsTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = installStateLabel,
                color = if (installStateLabel.equals("Not installed", ignoreCase = true)) {
                    SettingsTextMuted
                } else {
                    SettingsTextSecondary
                },
                fontSize = 11.sp,
            )
        }
        Text(
            text = actionLabel,
            color = if (actionEnabled) actionAccent else SettingsTextDisabled,
            fontSize = 12.sp,
            modifier = Modifier.clickable(enabled = actionEnabled, onClick = onClick),
        )
    }
}

@Composable
private fun MeshPathResetRow(
    enabled: Boolean,
    onReset: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Refresh current path",
                color = SettingsTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (enabled) "Clears local active path history and continues tracking." else "Clears local active path history.",
                color = SettingsTextMuted,
                fontSize = 11.sp,
            )
        }
        Text(
            text = "Reset",
            color = SettingsAccentAmber,
            fontSize = 12.sp,
            modifier = Modifier.clickable(onClick = onReset),
        )
    }
}

@Composable
private fun ConfigureCard(
    icon: ImageVector,
    accent: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    SettingsCard(
        modifier = Modifier.fillMaxWidth(),
        padding = androidx.compose.foundation.layout.PaddingValues(14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 110.dp)
                .testTag("settings_configure_$title")
                .clickable(onClick = onClick),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AccentIconCircle(
                accent = accent,
                background = iconBg,
                icon = icon,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                text = title,
                color = SettingsTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = SettingsTextSecondary,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 14.sp,
            )
        }
    }
}
