package com.vasyl.survivalai.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppBanner
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppContentColumn
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.components.AppSwitchRow
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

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

    AppContentColumn {
        item {
            AppSection(title = "Active map") {
                Box {
                    AppRow(
                        title = selectedMapState?.pack?.title ?: "Built-in basic map",
                        summary = selectedMapState?.pack?.localPath
                            ?.takeIf { it.isNotBlank() }
                            ?: if (selectedMapIsValid) "No custom base map selected" else "Selected map is no longer render-ready",
                        onClick = { menuExpanded = true },
                        trailing = {
                            Text(
                                text = "Change",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppTextSecondary,
                            )
                        },
                    )
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Built-in basic map") },
                            onClick = {
                                selectedMapId = ""
                                menuExpanded = false
                            },
                        )
                        selectableMapPacks.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(item.pack.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = item.pack.localPath,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = AppTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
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
            }
        }

        if (unavailableMapCount > 0) {
            item {
                AppBanner(
                    text = "$unavailableMapCount map package(s) are overlay-only or invalid and cannot be selected as the active base map.",
                    tone = AppBadgeTone.Warning,
                )
            }
        }

        item {
            AppSection(title = "Map behavior") {
                AppSwitchRow(
                    title = "Location context for maps",
                    summary = "Allow maps to pass live fixes and saved coordinates into chat.",
                    checked = locationContextEnabled,
                    onCheckedChange = { locationContextEnabled = it },
                )
                SettingsRowDivider()
                AppSwitchRow(
                    title = "Return-path backtracking",
                    summary = "Store breadcrumb points during movement for recovery and export.",
                    checked = backtrackingEnabled,
                    onCheckedChange = { backtrackingEnabled = it },
                )
            }
        }

        item {
            AppButton(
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
}

internal fun selectablePrimaryMapPacks(mapCatalog: OfflineMapCatalogState): List<OfflineMapPackState> =
    mapCatalog.packs.filter { it.descriptor.isPrimaryMapRenderable }

internal fun isValidSelectedPrimaryMapPack(
    selectedMapPackId: String,
    selectableMapPacks: List<OfflineMapPackState>,
): Boolean = selectedMapPackId.isBlank() || selectableMapPacks.any { it.pack.id == selectedMapPackId }
