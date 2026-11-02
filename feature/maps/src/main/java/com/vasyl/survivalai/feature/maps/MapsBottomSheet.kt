package com.vasyl.survivalai.feature.maps

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assistant
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.common.model.NavigationVector
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.ui.theme.TerraAccent
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraDanger
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
import kotlin.math.abs

internal data class MapsBottomSheetUi(
    val title: String,
    val subtitle: String,
    val supportingText: String,
    val facts: List<MapsSheetFactUi>,
    val statusLabel: String,
    val gridEnabled: Boolean,
    val pendingOfflineCount: Int,
    val hasSelectedPlace: Boolean,
    val hasNavigationTarget: Boolean,
    val attachmentLabel: String,
    val navigation: MapsBottomSheetNavigationUi? = null,
)

internal data class MapsSheetFactUi(
    val label: String,
    val value: String,
    val accent: Boolean = false,
)

internal data class MapsBottomSheetNavigationUi(
    val title: String,
    val subtitle: String,
    val supportingText: String,
    val secondaryText: String? = null,
    val facts: List<MapsSheetFactUi> = emptyList(),
    val routeModes: List<MapsBottomSheetRouteModeUi> = emptyList(),
    val alternatives: List<NativeRouteAlternativeUi> = emptyList(),
    val maneuvers: List<NativeRouteManeuverUi> = emptyList(),
    val replayLabel: String? = null,
    val replayProgress: Float? = null,
    val clearLabel: String = "Clear",
    val canAddStop: Boolean = false,
    val canSimulate: Boolean = false,
    val simulationActive: Boolean = false,
    val stopCount: Int = 0,
    val isError: Boolean = false,
)

internal data class MapsBottomSheetRouteModeUi(
    val mode: MapRouteMode,
    val selected: Boolean,
)

internal fun buildMapsBottomSheetUi(
    state: MapsUiState,
    pipelineStatus: MapPipelineStatusUi,
    activeMapLabel: String = resolveActiveMapLabel(
        activePack = state.activePack,
        supportingOverlayPacks = state.supportingOverlayPacks,
    ),
    navigationVector: NavigationVector? = null,
): MapsBottomSheetUi {
    val pendingOfflineCount = state.mapPacks.count { pack ->
        pack.category == PackCategory.Maps &&
            pack.id != state.activeMapPackId &&
            pack.status !in setOf(PackStatus.Installed, PackStatus.Imported)
    }
    val title = state.activeNavigationPlace?.title ?: state.selectedPlace?.title ?: "Map overview"
    val subtitle = when {
        state.nativeRouteGuidance?.headline?.isNotBlank() == true -> state.nativeRouteGuidance.headline
        state.activeNavigationPlace != null -> state.activeNavigationPlace.subtitle.ifBlank { "Active navigation target" }
        state.selectedPlace != null -> state.selectedPlace.subtitle.ifBlank { resolvePlaceSourceLabel(state.selectedPlace) }
        else -> "Live map, location, and package status"
    }
    val supportingText = when {
        state.nativeRouteGuidance?.detail?.isNotBlank() == true -> state.nativeRouteGuidance.detail
        state.routePreview != null -> buildString {
            append(formatCompactDistance(state.routePreview.distanceMeters))
            state.routePreview.bearingDegrees?.let { bearing ->
                append(" at ")
                append(formatCompactBearing(bearing))
            }
        }
        else -> "${state.telemetry.statusLabel} | ${pipelineStatus.renderLabel}"
    }
    val facts = buildList {
        add(MapsSheetFactUi(label = "Map", value = activeMapLabel))
        add(MapsSheetFactUi(label = "Labels", value = state.mapLabelLocale.label))
        add(
            MapsSheetFactUi(
                label = "View",
                value = if (state.followGps) "Follow" else "Manual",
                accent = state.followGps,
            ),
        )
        if (state.backtrackTrail.isNotEmpty()) {
            add(MapsSheetFactUi(label = "Trail", value = "${state.backtrackTrail.size} pts"))
        }
    }
    val navigationFacts = buildList {
        state.routePreview?.let { preview ->
            add(MapsSheetFactUi(label = "Mode", value = preview.mode.label, accent = true))
            add(
                MapsSheetFactUi(
                    label = "Range",
                    value = formatCompactDistance(preview.distanceMeters),
                    accent = state.activeNavigationPlace != null || navigationVector != null,
                ),
            )
            add(MapsSheetFactUi(label = "ETA", value = "${preview.etaMinutes} min"))
            preview.bearingDegrees?.let { bearing ->
                add(MapsSheetFactUi(label = "Bearing", value = formatCompactBearing(bearing)))
            }
        }
        if (state.navigationWaypoints.isNotEmpty()) {
            add(MapsSheetFactUi(label = "Stops", value = state.navigationWaypoints.size.toString()))
        }
        state.nativeRouteGuidance?.facts
            ?.take(3)
            ?.forEach { fact -> add(MapsSheetFactUi(label = fact.label, value = fact.value)) }
    }
    val navigationUi = if (
        state.selectedPlace != null ||
        state.activeNavigationPlace != null ||
        state.routePreview != null ||
        state.nativeRouteGuidance != null ||
        state.navigationReplayUi != null
    ) {
        MapsBottomSheetNavigationUi(
            title = title,
            subtitle = subtitle,
            supportingText = supportingText,
            secondaryText = state.nativeRouteGuidance?.secondaryDetail?.takeIf(String::isNotBlank),
            facts = navigationFacts,
            routeModes = MapRouteMode.entries.map { mode ->
                MapsBottomSheetRouteModeUi(
                    mode = mode,
                    selected = mode == state.selectedRouteMode,
                )
            },
            alternatives = state.nativeRouteGuidance?.alternatives.orEmpty(),
            maneuvers = state.nativeRouteGuidance?.maneuvers.orEmpty().take(3),
            replayLabel = state.navigationReplayUi?.detailLabel,
            replayProgress = state.navigationReplayUi?.progressFraction,
            clearLabel = if (
                state.activeNavigationPlace != null ||
                state.navigationWaypoints.isNotEmpty() ||
                state.navigationReplayUi != null
            ) {
                "Clear route"
            } else {
                "Clear place"
            },
            canAddStop = state.selectedPlace != null &&
                !samePlaceSelection(state.selectedPlace, state.activeNavigationPlace),
            canSimulate = state.activeNavigationPlace != null,
            simulationActive = state.navigationReplayUi != null,
            stopCount = state.navigationWaypoints.size,
            isError = state.nativeRouteGuidance?.isError == true,
        )
    } else {
        null
    }
    val statusLabel = buildString {
        when {
            state.navigationReplayUi != null -> {
                append("Simulating")
                append(" | ")
                append(state.navigationReplayUi.label)
            }

            state.activeNavigationPlace != null && state.routePreview != null -> {
                append("Navigating")
                append(" | ")
                append(formatCompactDistance(state.routePreview.distanceMeters))
                append(" | ")
                append("${state.routePreview.etaMinutes} min")
            }

            state.selectedPlace != null && state.routePreview != null -> {
                append("Route ready")
                append(" | ")
                append(formatCompactDistance(state.routePreview.distanceMeters))
                append(" | ")
                append("${state.routePreview.etaMinutes} min")
            }

            else -> {
                append(if (state.followGps) "Following" else "Manual")
                append(" | ")
                append(pipelineStatus.renderLabel)
            }
        }
    }
    return MapsBottomSheetUi(
        title = title,
        subtitle = subtitle,
        supportingText = supportingText,
        facts = facts,
        statusLabel = statusLabel,
        gridEnabled = state.showGrid,
        pendingOfflineCount = pendingOfflineCount,
        hasSelectedPlace = state.selectedPlace != null,
        hasNavigationTarget = state.activeNavigationPlace != null,
        attachmentLabel = when {
            state.activeNavigationPlace != null -> "Attach route"
            state.selectedPlace != null -> "Attach place"
            else -> "Attach fix"
        },
        navigation = navigationUi,
    )
}

internal data class MapsCompassUi(
    val visible: Boolean,
    val enabled: Boolean,
    val rotationDegrees: Float,
    val caption: String,
)

internal fun buildMapsCompassUi(
    renderState: MapRenderState,
    diagnostics: MapDiagnosticsUi?,
): MapsCompassUi {
    val parsedBearing = diagnostics?.bearingDegrees ?: diagnostics?.bearingLabel?.let(::parseBearingLabelDegrees) ?: 0.0
    return MapsCompassUi(
        visible = diagnostics != null && renderState !is MapRenderState.Uninitialized,
        enabled = renderState is MapRenderState.Ready || diagnostics != null,
        rotationDegrees = -parsedBearing.toFloat(),
        caption = if (abs(parsedBearing) < 1.0) "North up" else "${parsedBearing.toInt()} deg",
    )
}

private fun parseBearingLabelDegrees(label: String): Double? {
    val normalized = label
        .lowercase()
        .replace("degrees", "")
        .replace("deg", "")
        .filter { character ->
            character.isDigit() || character == '.' || character == '-'
        }
    return normalized.takeIf(String::isNotBlank)?.toDoubleOrNull()
}

@Composable
internal fun MapsBottomSheet(
    ui: MapsBottomSheetUi,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onNavigate: () -> Unit,
    onSaveLocation: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onAttachToChat: () -> Unit,
    onToggleGrid: () -> Unit,
    onOpenPackages: () -> Unit,
    onSetRouteMode: (MapRouteMode) -> Unit,
    onSelectRouteAlternative: (Int) -> Unit,
    onAddStop: () -> Unit,
    onToggleSimulation: () -> Unit,
    onClearNavigation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = SheetSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(SheetHandleColor)
                        .padding(horizontal = 22.dp, vertical = 3.dp),
                )
                Text(
                    text = ui.statusLabel,
                    color = SheetTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }

            if (expanded) {
                ui.navigation?.let { navigation ->
                    NavigationSummaryCard(
                        navigation = navigation,
                        onSetRouteMode = onSetRouteMode,
                        onSelectRouteAlternative = onSelectRouteAlternative,
                        onAddStop = onAddStop,
                        onToggleSimulation = onToggleSimulation,
                        onClearNavigation = onClearNavigation,
                    )
                }

                if (ui.facts.isNotEmpty()) {
                    SheetFactsGrid(facts = ui.facts)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    BottomSheetIconAction(
                        label = "Navigate",
                        highlighted = ui.hasNavigationTarget || ui.hasSelectedPlace,
                        enabled = ui.hasSelectedPlace,
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Navigation,
                                contentDescription = "Navigate",
                                tint = if (ui.hasNavigationTarget || ui.hasSelectedPlace) AccentColor else SheetTextPrimary,
                            )
                        },
                        onClick = onNavigate,
                    )
                    BottomSheetIconAction(
                        label = "Save",
                        highlighted = ui.hasSelectedPlace,
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = "Save location",
                                tint = SheetTextPrimary,
                            )
                        },
                        onClick = onSaveLocation,
                    )
                    BottomSheetIconAction(
                        label = ui.attachmentLabel,
                        highlighted = ui.hasNavigationTarget || ui.hasSelectedPlace,
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Assistant,
                                contentDescription = "Attach map context to Agent",
                                tint = if (ui.hasNavigationTarget || ui.hasSelectedPlace) AccentColor else SheetTextPrimary,
                            )
                        },
                        onClick = onAttachToChat,
                    )
                    BottomSheetIconAction(
                        label = "Offline",
                        badgeCount = ui.pendingOfflineCount,
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.DownloadForOffline,
                                contentDescription = "Offline maps",
                                tint = SheetTextPrimary,
                            )
                        },
                        onClick = onOpenOfflineMaps,
                    )
                    BottomSheetIconAction(
                        label = "Grid",
                        highlighted = ui.gridEnabled,
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.GridOn,
                                contentDescription = "Grid overlay",
                                tint = if (ui.gridEnabled) AccentColor else SheetTextPrimary,
                            )
                        },
                        onClick = onToggleGrid,
                    )
                    BottomSheetIconAction(
                        label = "Store",
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = "Store",
                                tint = SheetTextPrimary,
                            )
                        },
                        onClick = onOpenPackages,
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomSheetIconAction(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    badgeCount: Int = 0,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            contentAlignment = Alignment.TopEnd,
        ) {
            Surface(
                color = ActionSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .size(48.dp)
                    .semantics(mergeDescendants = true) { contentDescription = label }
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (highlighted) AccentColor.copy(alpha = 0.72f) else ActionBorder,
                ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    icon()
                }
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp, end = 2.dp)
                        .clip(CircleShape)
                        .background(BadgeColor)
                        .border(width = 1.dp, color = ActionBorder, shape = CircleShape)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = SheetTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Text(
            text = label,
            color = if (enabled) SheetTextSecondary else SheetTextDisabled,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NavigationSummaryCard(
    navigation: MapsBottomSheetNavigationUi,
    onSetRouteMode: (MapRouteMode) -> Unit,
    onSelectRouteAlternative: (Int) -> Unit,
    onAddStop: () -> Unit,
    onToggleSimulation: () -> Unit,
    onClearNavigation: () -> Unit,
) {
    Surface(
        color = ActionSurface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ActionBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = navigation.title,
                color = SheetTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = navigation.subtitle,
                color = if (navigation.isError) ErrorColor else SheetTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = navigation.supportingText,
                color = SheetTextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
            navigation.secondaryText?.let { secondaryText ->
                Text(
                    text = secondaryText,
                    color = SheetTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
            if (navigation.facts.isNotEmpty()) {
                SheetFactsGrid(facts = navigation.facts)
            }
            if (navigation.replayLabel != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = navigation.replayLabel,
                        color = AccentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    LinearProgressIndicator(
                        progress = { navigation.replayProgress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentColor,
                        trackColor = AccentColor.copy(alpha = 0.18f),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                navigation.routeModes.forEach { routeMode ->
                    SheetChoiceTab(
                        label = routeMode.mode.label,
                        selected = routeMode.selected,
                        onClick = { onSetRouteMode(routeMode.mode) },
                    )
                }
            }
            if (navigation.alternatives.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Route alternatives",
                        color = SheetTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        navigation.alternatives.forEach { alternative ->
                            SheetChoiceTab(
                                label = alternative.label,
                                supportingText = alternative.detail,
                                selected = alternative.isSelected,
                                onClick = { onSelectRouteAlternative(alternative.index) },
                            )
                        }
                    }
                }
            }
            if (navigation.maneuvers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Upcoming",
                        color = SheetTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    navigation.maneuvers.forEach { maneuver ->
                        Text(
                            text = listOfNotNull(
                                maneuver.distanceLabel.takeIf(String::isNotBlank),
                                maneuver.instruction,
                                maneuver.laneGuidance.takeIf(String::isNotBlank)?.let { "Lanes: $it" },
                            ).joinToString(" | "),
                            color = SheetTextPrimary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (navigation.canAddStop) {
                    SheetSecondaryButton(
                        label = if (navigation.stopCount > 0) "Add stop (${navigation.stopCount})" else "Add stop",
                        onClick = onAddStop,
                    )
                }
                if (navigation.canSimulate) {
                    SheetSecondaryButton(
                        label = if (navigation.simulationActive) "Stop sim" else "Simulate",
                        onClick = onToggleSimulation,
                    )
                }
                SheetSecondaryButton(
                    label = navigation.clearLabel,
                    onClick = onClearNavigation,
                )
            }
        }
    }
}

@Composable
private fun SheetFactsGrid(
    facts: List<MapsSheetFactUi>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        facts.chunked(3).forEach { rowFacts ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowFacts.forEach { fact ->
                    Surface(
                        color = ActionSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = if (fact.accent) AccentColor.copy(alpha = 0.6f) else ActionBorder,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = fact.label,
                                color = SheetTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = fact.value,
                                color = if (fact.accent) AccentColor else SheetTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                repeat(3 - rowFacts.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SheetChoiceTab(
    label: String,
    selected: Boolean,
    supportingText: String? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = if (selected) AccentColor else SheetTextPrimary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        supportingText?.let {
            Text(
                text = it,
                color = SheetTextSecondary,
                fontSize = 12.sp,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) AccentColor else Color.Transparent),
        )
    }
}

@Composable
private fun SheetSecondaryButton(
    label: String,
    onClick: () -> Unit,
) {
    AppButton(
        text = label,
        onClick = onClick,
        style = AppButtonStyle.Secondary,
    )
}

private val SheetSurface = TerraSurface
private val ActionSurface = TerraSurface2
private val ActionBorder = TerraBorder
private val SheetHandleColor = TerraTextPrimary.copy(alpha = 0.32f)
private val SheetTextPrimary = TerraTextPrimary
private val SheetTextSecondary = TerraTextSecondary
private val SheetTextDisabled = TerraTextMuted
private val AccentColor = TerraAccent
private val BadgeColor = TerraDanger
private val ErrorColor = TerraDanger

private fun resolvePlaceSourceLabel(place: MapPlaceSelection): String = when (place.source) {
    MapPlaceSource.CurrentFix -> "Current fix"
    MapPlaceSource.SavedLocation -> "Saved place"
    MapPlaceSource.DroppedPin -> "Dropped pin"
    MapPlaceSource.SearchResult -> "Search result"
}

private fun formatCompactDistance(distanceMeters: Double): String = when {
    distanceMeters >= 1_000.0 -> String.format(java.util.Locale.US, "%.1f km", distanceMeters / 1_000.0)
    else -> String.format(java.util.Locale.US, "%.0f m", distanceMeters)
}

private fun formatCompactBearing(bearingDegrees: Double): String =
    String.format(java.util.Locale.US, "%.0f°", bearingDegrees)

private fun samePlaceSelection(
    first: MapPlaceSelection?,
    second: MapPlaceSelection?,
): Boolean {
    if (first == null || second == null) return false
    return first.id != null && first.id == second.id ||
        (
            kotlin.math.abs(first.latitude - second.latitude) < 0.0001 &&
                kotlin.math.abs(first.longitude - second.longitude) < 0.0001
            )
}
