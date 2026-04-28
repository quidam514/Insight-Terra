package com.vasyl.survivalai.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.ui.components.terraScreenBrush
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.OfflineMapPackState

@Composable
fun MapsSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val selectableMapPacks = remember(state.mapCatalog) { selectablePrimaryMapPacks(state.mapCatalog) }
    var selectedMapId by rememberSaveable(state.mapCatalog.selectedPackId) { mutableStateOf(state.mapCatalog.selectedPackId) }
    var locationContextEnabled by rememberSaveable(state.preferences.locationContextEnabled) { mutableStateOf(state.preferences.locationContextEnabled) }
    var backtrackingEnabled by rememberSaveable(state.preferences.backtrackEnabled) { mutableStateOf(state.preferences.backtrackEnabled) }
    var menuExpanded by remember { mutableStateOf(false) }
    val selectedMapState = selectableMapPacks.firstOrNull { it.pack.id == selectedMapId }
    val selectedMapIsValid = isValidSelectedPrimaryMapPack(selectedMapId, selectableMapPacks)
    val unavailableMapCount = (state.mapCatalog.packs.size - selectableMapPacks.size).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush())
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsHeaderBar(title = "Maps", onBack = onBack)

        SettingsCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .background(SettingsAccentEmerald, RoundedCornerShape(2.dp))
                        .height(48.dp)
                        .size(width = 3.dp, height = 48.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { menuExpanded = true },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "ACTIVE MAP",
                        color = SettingsTextSecondary,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedMapState?.pack?.title ?: "Built-in tactical grid",
                                color = SettingsTextPrimary,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = selectedMapState?.pack?.localPath
                                    ?.takeIf { it.isNotBlank() }
                                    ?: if (selectedMapIsValid) "No custom base map selected" else "Selected map is no longer render-ready",
                                color = SettingsTextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = SettingsTextMuted,
                        )
                    }
                    if (unavailableMapCount > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = SettingsAccentAmber,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "$unavailableMapCount map package(s) are overlay-only or invalid and cannot be selected as the active base map.",
                                color = SettingsAccentAmber,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }

            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Built-in tactical grid", color = SettingsTextPrimary) },
                    onClick = {
                        selectedMapId = ""
                        menuExpanded = false
                    },
                )
                selectableMapPacks.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(item.pack.title, color = SettingsTextPrimary)
                                Text(item.pack.localPath, color = SettingsTextSecondary, fontSize = 10.sp)
                            }
                        },
                        onClick = {
                            selectedMapId = item.pack.id
                            menuExpanded = false
                        },
                    )
                }
            }
        }

        SettingsCard {
            Text(
                text = "MAP BEHAVIOR SETTINGS",
                color = SettingsTextSecondary,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            SettingsToggleRow(
                title = "Location context for maps",
                checked = locationContextEnabled,
                subtitle = "Allow maps to pass live fixes and saved coordinates into chat.",
                onToggle = { locationContextEnabled = !locationContextEnabled },
            )
            SettingsDivider()
            SettingsToggleRow(
                title = "Tactical grid backtracking",
                checked = backtrackingEnabled,
                subtitle = "Store breadcrumb points during movement for recovery and export.",
                onToggle = { backtrackingEnabled = !backtrackingEnabled },
            )
        }

        PressablePrimaryButton(
            text = "Save maps",
            enabled = selectedMapIsValid,
            onClick = {
                viewModel.saveMapsSettings(
                    locationContextEnabled = locationContextEnabled,
                    backtrackingEnabled = backtrackingEnabled,
                    selectedMapPackId = selectedMapId.ifBlank { null },
                )
                onBack()
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun selectablePrimaryMapPacks(mapCatalog: OfflineMapCatalogState): List<OfflineMapPackState> =
    mapCatalog.packs.filter { it.descriptor.isPrimaryMapRenderable }

internal fun isValidSelectedPrimaryMapPack(
    selectedMapPackId: String,
    selectableMapPacks: List<OfflineMapPackState>,
): Boolean = selectedMapPackId.isBlank() || selectableMapPacks.any { it.pack.id == selectedMapPackId }
