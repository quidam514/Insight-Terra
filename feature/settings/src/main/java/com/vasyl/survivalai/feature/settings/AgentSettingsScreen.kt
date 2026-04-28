package com.vasyl.survivalai.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.ui.components.terraScreenBrush
import com.vasyl.survivalai.core.ui.theme.TerraAccent
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraOnAccent
import com.vasyl.survivalai.core.ui.theme.TerraSurface2

private data class RolePresetOption(
    val label: String,
    val preset: AgentPersonaPreset,
    val details: String,
)

private val rolePresetOptions = listOf(
    RolePresetOption("General", AgentPersonaPreset.Survivalist, "Balanced field guidance with practical, grounded advice."),
    RolePresetOption("Field Analyst", AgentPersonaPreset.Scout, "Fast reconnaissance, navigation, and observation-focused responses."),
    RolePresetOption("Medical", AgentPersonaPreset.Medic, "Safety-first triage, health, and stabilization framing."),
    RolePresetOption("Navigator", AgentPersonaPreset.Engineer, "Structured troubleshooting, systems thinking, and route planning guidance."),
    RolePresetOption("Researcher", AgentPersonaPreset.Strategist, "Planning-oriented analysis with evidence-focused explanations."),
)

internal fun agentRolePresetLabels(): List<String> = rolePresetOptions.map(RolePresetOption::label)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenPackageStore: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val spacing = 12.dp
    var showModels by remember { mutableStateOf(false) }
    var showVision by remember { mutableStateOf(false) }
    var showRoleSheet by rememberSaveable { mutableStateOf(false) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }

    val localAgentModels = remember(state.allPacks) {
        state.allPacks
            .filter { it.category == PackCategory.Llm }
            .filter { it.fileName.endsWith(".gguf", ignoreCase = true) }
            .filter { it.localPath.isNotBlank() }
            .filterNot { pack ->
                pack.fileName.contains("vision", ignoreCase = true) ||
                    pack.fileName.contains("vlm", ignoreCase = true) ||
                    pack.tags.any { tag -> tag.contains("vision", ignoreCase = true) }
            }
    }

    var agentName by rememberSaveable(state.agentName) { mutableStateOf(state.agentName) }
    var personaDetails by rememberSaveable(state.personaDetails) { mutableStateOf(state.personaDetails) }
    var additionalInstructions by rememberSaveable(state.customInstructions) { mutableStateOf(state.customInstructions) }
    var selectedRoleLabel by rememberSaveable(state.personaPreset) {
        mutableStateOf(
            rolePresetOptions.firstOrNull { it.preset == state.personaPreset }
                ?.label
                ?: rolePresetOptions.first().label,
        )
    }
    var temperatureInput by rememberSaveable(state.preferences.llmRuntime.temperature) {
        mutableStateOf(formatRuntimeFloat(state.preferences.llmRuntime.temperature))
    }
    var topKInput by rememberSaveable(state.preferences.llmRuntime.topK) {
        mutableStateOf(state.preferences.llmRuntime.topK.toString())
    }
    var topPInput by rememberSaveable(state.preferences.llmRuntime.topP) {
        mutableStateOf(formatRuntimeFloat(state.preferences.llmRuntime.topP))
    }
    var minPInput by rememberSaveable(state.preferences.llmRuntime.minP) {
        mutableStateOf(formatRuntimeFloat(state.preferences.llmRuntime.minP))
    }
    var repetitionPenaltyInput by rememberSaveable(state.preferences.llmRuntime.repetitionPenalty) {
        mutableStateOf(formatRuntimeFloat(state.preferences.llmRuntime.repetitionPenalty))
    }
    var maxOutputTokensInput by rememberSaveable(state.preferences.llmRuntime.maxOutputTokens) {
        mutableStateOf(state.preferences.llmRuntime.maxOutputTokens.toString())
    }
    var contextInput by rememberSaveable(state.preferences.llmRuntime.contextSizeOverride) {
        mutableStateOf(state.preferences.llmRuntime.contextSizeOverride?.toString().orEmpty())
    }
    var threadsInput by rememberSaveable(state.preferences.llmRuntime.threadCount) {
        mutableStateOf(state.preferences.llmRuntime.threadCount?.toString().orEmpty())
    }
    var temperatureValue by rememberSaveable(state.preferences.llmRuntime.temperature) {
        mutableFloatStateOf(state.preferences.llmRuntime.temperature.coerceIn(0f, 2f))
    }
    var topKValue by rememberSaveable(state.preferences.llmRuntime.topK) {
        mutableFloatStateOf(state.preferences.llmRuntime.topK.coerceIn(1, 512).toFloat())
    }
    var topPValue by rememberSaveable(state.preferences.llmRuntime.topP) {
        mutableFloatStateOf(state.preferences.llmRuntime.topP.coerceIn(0f, 1f))
    }
    var minPValue by rememberSaveable(state.preferences.llmRuntime.minP) {
        mutableFloatStateOf(state.preferences.llmRuntime.minP.coerceIn(0f, 1f))
    }
    var repetitionPenaltyValue by rememberSaveable(state.preferences.llmRuntime.repetitionPenalty) {
        mutableFloatStateOf(state.preferences.llmRuntime.repetitionPenalty.coerceIn(1f, 2f))
    }
    var maxOutputTokensValue by rememberSaveable(state.preferences.llmRuntime.maxOutputTokens) {
        mutableFloatStateOf(state.preferences.llmRuntime.maxOutputTokens.coerceIn(32, 4096).toFloat())
    }
    var contextValue by rememberSaveable(state.preferences.llmRuntime.contextSizeOverride) {
        mutableFloatStateOf((state.preferences.llmRuntime.contextSizeOverride ?: 4096).coerceIn(1024, 16384).toFloat())
    }
    var threadsValue by rememberSaveable(state.preferences.llmRuntime.threadCount) {
        mutableFloatStateOf((state.preferences.llmRuntime.threadCount ?: 4).coerceIn(1, 16).toFloat())
    }
    var useMmap by rememberSaveable(state.preferences.llmRuntime.useMmap) {
        mutableStateOf(state.preferences.llmRuntime.useMmap)
    }
    var useMlock by rememberSaveable(state.preferences.llmRuntime.useMlock) {
        mutableStateOf(state.preferences.llmRuntime.useMlock)
    }

    val modelImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(viewModel::importAgentModel)
    }
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        focusedBorderColor = SettingsAccentTeal,
        unfocusedBorderColor = Color.Transparent,
        disabledBorderColor = Color.Transparent,
        focusedTextColor = SettingsTextPrimary,
        unfocusedTextColor = SettingsTextPrimary,
        disabledTextColor = SettingsTextDisabled,
        focusedLabelColor = SettingsTextMuted,
        unfocusedLabelColor = SettingsTextMuted,
        focusedPlaceholderColor = SettingsTextMuted,
        unfocusedPlaceholderColor = SettingsTextMuted,
        cursorColor = SettingsAccentTeal,
    )

    LaunchedEffect(state.selectedAgentId) {
        val selected = state.agents.firstOrNull { it.id == state.selectedAgentId } ?: return@LaunchedEffect
        agentName = selected.name
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush())
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        HeaderRow(title = "My Agent", onBack = onBack)

        SettingRowContainer {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = state.selectedPackFileName.ifBlank { "No model selected" },
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 12.sp,
                        )
                        if (state.selectedPackFileName.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .background(TerraAccentDim, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = TerraAccent,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    "Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TerraAccent,
                                )
                            }
                        }
                    }
                    Text(
                        text = localAgentModels.firstOrNull { it.fileName == state.selectedPackFileName }
                            ?.let { "${estimateParamsLabel(it.fileName)} | ${it.sizeBytes.toReadableSize()}" }
                            ?: "Choose a local GGUF model",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = SettingsTextSecondary,
                    )
                }
                IconButton(onClick = { showModels = true }) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Select model", tint = SettingsTextMuted)
                }
                IconButton(onClick = { modelImportLauncher.launch("*/*") }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Import local GGUF model", tint = SettingsAccentTeal)
                }
            }
            DropdownMenu(expanded = showModels, onDismissRequest = { showModels = false }) {
                localAgentModels.forEach { modelPack ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(modelPack.fileName)
                                Text(
                                    "${estimateParamsLabel(modelPack.fileName)} | ${modelPack.sizeBytes.toReadableSize()}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        },
                        onClick = {
                            showModels = false
                            viewModel.setActiveModel(modelPack.id)
                        },
                    )
                }
            }
        }

        SettingRowContainer {
            OutlinedTextField(
                value = agentName,
                onValueChange = { agentName = it },
                label = { Text("Name") },
                placeholder = { Text("Name", color = SettingsTextMuted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = textFieldColors,
            )
            SimpleDropdownRow(
                title = "Role preset",
                value = selectedRoleLabel,
                onClick = { showRoleSheet = true },
            )

        }

        SettingRowContainer {
            Text(
                "VISION REPLACEMENT",
                color = SettingsTextSecondary,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium,
            )
            if (state.visionSupportPacks.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (state.agents.firstOrNull { it.id == state.selectedAgentId }?.nativeVisionSupport == true) {
                            "Native vision stays with the active agent model."
                        } else {
                            "No replacement model - add in Package Store"
                        },
                        color = SettingsTextSecondary,
                    )
                    IconButton(onClick = onOpenPackageStore) {
                        Icon(
                            Icons.Outlined.ChevronRight,
                            contentDescription = "Open package store",
                            tint = SettingsTextMuted,
                        )
                    }
                }
            } else {
                SimpleDropdownRow(
                    title = "Replacement model",
                    value = state.selectedVisionSupportPackFileName.ifBlank {
                        if (state.agents.firstOrNull { it.id == state.selectedAgentId }?.nativeVisionSupport == true) {
                            "Use native vision"
                        } else {
                            "Select"
                        }
                    },
                    onClick = { showVision = true },
                )
                DropdownMenu(expanded = showVision, onDismissRequest = { showVision = false }) {
                    DropdownMenuItem(
                        text = { Text("Use bundled/native vision") },
                        onClick = {
                            showVision = false
                            viewModel.clearVisionSupportModel()
                        },
                    )
                    state.visionSupportPacks.forEach { pack ->
                        DropdownMenuItem(
                            text = { Text(pack.fileName) },
                            onClick = {
                                showVision = false
                                viewModel.selectVisionSupportModel(pack.id)
                            },
                        )
                    }
                }
            }
        }

        SettingRowContainer {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
            Text(
                "KNOWLEDGE",
                color = SettingsTextSecondary,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium,
            )
                IconButton(onClick = onOpenPackageStore) {
                    Icon(Icons.Outlined.Add, contentDescription = "Import knowledge", tint = SettingsAccentEmerald)
                }
            }

            if (state.allPacks.none { it.category.name == "KnowledgeVault" } && state.vaultDocuments.isEmpty()) {
                Text("No knowledge packs - add in Package Store", color = SettingsTextSecondary)
            }

            ToggleRow(
                label = "Use Knowledge Vault in Agent",
                checked = state.preferences.retrievalContextEnabled,
                onCheckedChange = viewModel::setRetrievalContextEnabled,
            )

            state.allPacks.filter { it.category.name == "KnowledgeVault" }.forEach { pack ->
                KnowledgeRow(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    name = pack.fileName,
                    sizeLabel = pack.sizeBytes.toReadableSize(),
                    onDelete = { viewModel.removePack(pack.id) },
                )
            }

            state.vaultDocuments.forEach { doc ->
                KnowledgeRow(
                    icon = Icons.Outlined.Description,
                    name = doc.name,
                    sizeLabel = doc.sizeBytes.toReadableSize(),
                    onDelete = { viewModel.removeKnowledgeDocument(doc.id) },
                )
            }
        }

        SettingRowContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvanced = !showAdvanced }
                    .animateContentSize(animationSpec = tween(durationMillis = 250))
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Advanced", style = MaterialTheme.typography.titleMedium)
                Icon(if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
            }

            if (showAdvanced) {
                LabeledSlider(
                    title = "Temperature",
                    valueLabel = formatRuntimeFloat(temperatureValue),
                    value = temperatureValue,
                    valueRange = 0f..2f,
                    onValueChange = {
                        temperatureValue = it
                        temperatureInput = formatRuntimeFloat(it)
                    },
                )
                LabeledSlider(
                    title = "top-k",
                    valueLabel = topKValue.toInt().toString(),
                    value = topKValue,
                    valueRange = 1f..512f,
                    onValueChange = {
                        topKValue = it
                        topKInput = it.toInt().coerceAtLeast(1).toString()
                    },
                )
                LabeledSlider(
                    title = "top-p",
                    valueLabel = formatRuntimeFloat(topPValue),
                    value = topPValue,
                    valueRange = 0f..1f,
                    onValueChange = {
                        topPValue = it
                        topPInput = formatRuntimeFloat(it)
                    },
                )
                LabeledSlider(
                    title = "min-p",
                    valueLabel = formatRuntimeFloat(minPValue),
                    value = minPValue,
                    valueRange = 0f..1f,
                    onValueChange = {
                        minPValue = it
                        minPInput = formatRuntimeFloat(it)
                    },
                )
                LabeledSlider(
                    title = "Repetition penalty",
                    valueLabel = formatRuntimeFloat(repetitionPenaltyValue),
                    value = repetitionPenaltyValue,
                    valueRange = 1f..2f,
                    onValueChange = {
                        repetitionPenaltyValue = it
                        repetitionPenaltyInput = formatRuntimeFloat(it)
                    },
                )
                LabeledSlider(
                    title = "Max output",
                    valueLabel = "${maxOutputTokensValue.toInt()} tokens",
                    value = maxOutputTokensValue,
                    valueRange = 32f..4096f,
                    onValueChange = {
                        maxOutputTokensValue = it
                        maxOutputTokensInput = (((it / 32f).toInt()) * 32).coerceAtLeast(32).toString()
                    },
                )
                LabeledSlider(
                    title = "Context Window Override",
                    valueLabel = "${contextValue.toInt()} tokens",
                    value = contextValue,
                    valueRange = 1024f..16384f,
                    onValueChange = {
                        contextValue = it
                        contextInput = (((it / 256f).toInt()) * 256).coerceAtLeast(1024).toString()
                    },
                )
                LabeledSlider(
                    title = "Threads",
                    valueLabel = threadsValue.toInt().toString(),
                    value = threadsValue,
                    valueRange = 1f..16f,
                    onValueChange = {
                        threadsValue = it
                        threadsInput = it.toInt().coerceAtLeast(1).toString()
                    },
                )
                ToggleRow(
                    label = "mmap",
                    checked = useMmap,
                    onCheckedChange = { useMmap = it },
                )
                ToggleRow(
                    label = "mlock",
                    checked = useMlock,
                    onCheckedChange = { useMlock = it },
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = TerraSurface2),
                    onClick = {
                        val defaults = LlmRuntimeSettings()
                        temperatureValue = defaults.temperature
                        temperatureInput = formatRuntimeFloat(defaults.temperature)
                        topKValue = defaults.topK.toFloat()
                        topKInput = defaults.topK.toString()
                        topPValue = defaults.topP
                        topPInput = formatRuntimeFloat(defaults.topP)
                        minPValue = defaults.minP
                        minPInput = formatRuntimeFloat(defaults.minP)
                        repetitionPenaltyValue = defaults.repetitionPenalty
                        repetitionPenaltyInput = formatRuntimeFloat(defaults.repetitionPenalty)
                        maxOutputTokensValue = defaults.maxOutputTokens.toFloat()
                        maxOutputTokensInput = defaults.maxOutputTokens.toString()
                        contextValue = 4096f
                        contextInput = ""
                        threadsValue = 4f
                        threadsInput = ""
                        useMmap = defaults.useMmap
                        useMlock = defaults.useMlock
                        viewModel.resetLlmRuntimeSettings()
                    },
                ) {
                    Text("Reset runtime defaults")
                }
            }
        }

        SettingRowContainer {
            OutlinedTextField(
                value = additionalInstructions,
                onValueChange = { additionalInstructions = it },
                label = { Text("Additional instructions") },
                placeholder = { Text("Additional instructions", color = SettingsTextMuted) },
                minLines = 4,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                colors = textFieldColors,
            )
        }

        Button(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TerraAccent, contentColor = TerraOnAccent),
            onClick = {
                val currentAgentId = state.selectedAgentId
                if (currentAgentId != null) {
                    viewModel.saveAgentConfiguration(
                        targetAgentId = currentAgentId,
                        updatedName = agentName,
                        updatedPersonaDetails = personaDetails,
                        updatedInstructions = additionalInstructions,
                        temperatureInput = temperatureInput,
                        topKInput = topKInput,
                        topPInput = topPInput,
                        minPInput = minPInput,
                        repetitionPenaltyInput = repetitionPenaltyInput,
                        maxOutputTokensInput = maxOutputTokensInput,
                        contextSizeOverrideInput = contextInput,
                        threadCountInput = threadsInput,
                        chatTemplateOverride = state.preferences.llmRuntime.chatTemplateOverride,
                        useMmap = useMmap,
                        useMlock = useMlock,
                        onSaved = onBack,
                    )
                }
            },
        ) {
            Text("Save agent")
        }

        if (showRoleSheet) {
            ModalBottomSheet(onDismissRequest = { showRoleSheet = false }) {
                rolePresetOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            selectedRoleLabel = option.label
                            showRoleSheet = false
                            viewModel.selectPersonaPreset(option.preset)
                            personaDetails = option.details
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(title: String, onBack: () -> Unit) {
    SettingsHeaderBar(title = title, onBack = onBack)
}

@Composable
private fun SettingRowContainer(content: @Composable ColumnScope.() -> Unit) {
    SettingsCard(
        padding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        content = content,
    )
}

@Composable
private fun SimpleDropdownRow(title: String, value: String, onClick: () -> Unit) {
    SettingsValueRow(title = title, value = value, onClick = onClick)
}

@Composable
private fun KnowledgeRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    name: String,
    sizeLabel: String,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = SettingsTextSecondary)
            Column {
                Text(name, style = MaterialTheme.typography.bodyMedium, color = SettingsTextPrimary)
                Text(sizeLabel, style = MaterialTheme.typography.labelSmall, color = SettingsTextSecondary)
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = SettingsAccentCoral)
        }
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = SettingsTextSecondary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = SettingsTextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
