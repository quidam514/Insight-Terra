@file:Suppress("LongMethod", "CyclomaticComplexMethod", "LongParameterList", "MaxLineLength")

package com.vasyl.survivalai.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle
import com.vasyl.survivalai.core.ui.components.AppContentColumn
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.components.AppSwitchRow
import com.vasyl.survivalai.core.ui.components.inputs.AppTextField
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

private data class RolePresetOption(
    val label: String,
    val preset: AgentPersonaPreset,
    val details: String,
)

private val rolePresetOptions = listOf(
    RolePresetOption("General", AgentPersonaPreset.Survivalist, "Balanced guidance with practical, grounded advice."),
    RolePresetOption("Explorer", AgentPersonaPreset.Scout, "Fast navigation and observation-focused responses."),
    RolePresetOption("Medical", AgentPersonaPreset.Medic, "Safety-first health and first-aid guidance."),
    RolePresetOption("Navigator", AgentPersonaPreset.Engineer, "Structured troubleshooting, repair, and route planning guidance."),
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

    LaunchedEffect(state.selectedAgentId) {
        val selected = state.agents.firstOrNull { it.id == state.selectedAgentId } ?: return@LaunchedEffect
        agentName = selected.name
    }

    val nativeVision = state.agents.firstOrNull { it.id == state.selectedAgentId }?.nativeVisionSupport == true
    val knowledgePacks = state.allPacks.filter { it.category.name == "KnowledgeVault" }

    AppContentColumn {
        item {
            AppSection(title = "Model") {
                Box {
                    AppRow(
                        title = state.selectedPackFileName.ifBlank { "No model selected" },
                        summary = localAgentModels.firstOrNull { it.fileName == state.selectedPackFileName }
                            ?.let { "${estimateParamsLabel(it.fileName)} | ${it.sizeBytes.toReadableSize()}" }
                            ?: "Choose a local GGUF model",
                        onClick = { showModels = true },
                        trailing = if (state.selectedPackFileName.isNotBlank()) {
                            { AppBadge(text = "Active") }
                        } else {
                            null
                        },
                    )
                    DropdownMenu(expanded = showModels, onDismissRequest = { showModels = false }) {
                        localAgentModels.forEach { modelPack ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(modelPack.fileName)
                                        Text(
                                            text = "${estimateParamsLabel(modelPack.fileName)} | ${modelPack.sizeBytes.toReadableSize()}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AppTextSecondary,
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
                SettingsRowDivider()
                AppRow(
                    title = "Import local model",
                    summary = "Add a GGUF file from this device.",
                    onClick = { modelImportLauncher.launch("*/*") },
                )
            }
        }

        item {
            AppSection(title = "Identity") {
                Column(modifier = Modifier.padding(16.dp)) {
                    AppTextField(
                        value = agentName,
                        onValueChange = { agentName = it },
                        label = "Name",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SettingsRowDivider()
                AppRow(
                    title = "Role preset",
                    onClick = { showRoleSheet = true },
                    trailing = {
                        Text(
                            text = selectedRoleLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTextSecondary,
                        )
                    },
                )
            }
        }

        item {
            AppSection(title = "Vision replacement") {
                if (state.visionSupportPacks.isEmpty()) {
                    AppRow(
                        title = if (nativeVision) {
                            "Native vision stays with the active Assistant model."
                        } else {
                            "No replacement model"
                        },
                        summary = if (nativeVision) null else "Add one in Store.",
                        onClick = onOpenPackageStore,
                    )
                } else {
                    Box {
                        AppRow(
                            title = "Replacement model",
                            onClick = { showVision = true },
                            trailing = {
                                Text(
                                    text = state.selectedVisionSupportPackFileName.ifBlank {
                                        if (nativeVision) "Use native vision" else "Select"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppTextSecondary,
                                )
                            },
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
            }
        }

        item {
            AppSection(title = "Knowledge") {
                AppSwitchRow(
                    title = "Use Knowledge in Assistant",
                    summary = null,
                    checked = state.preferences.retrievalContextEnabled,
                    onCheckedChange = viewModel::setRetrievalContextEnabled,
                )
                if (knowledgePacks.isEmpty() && state.vaultDocuments.isEmpty()) {
                    SettingsRowDivider()
                    AppRow(
                        title = "No knowledge packs",
                        summary = "Add one in Store.",
                        onClick = onOpenPackageStore,
                    )
                }
                knowledgePacks.forEach { pack ->
                    SettingsRowDivider()
                    KnowledgeRow(
                        name = pack.fileName,
                        sizeLabel = pack.sizeBytes.toReadableSize(),
                        onDelete = { viewModel.removePack(pack.id) },
                    )
                }
                state.vaultDocuments.forEach { doc ->
                    SettingsRowDivider()
                    KnowledgeRow(
                        name = doc.name,
                        sizeLabel = doc.sizeBytes.toReadableSize(),
                        onDelete = { viewModel.removeKnowledgeDocument(doc.id) },
                    )
                }
                SettingsRowDivider()
                AppRow(
                    title = "Add knowledge",
                    summary = "Import documents or packs from Downloads.",
                    onClick = onOpenPackageStore,
                )
            }
        }

        item {
            AppSection(title = "Advanced") {
                AppRow(
                    title = "Runtime settings",
                    summary = "Sampling, context window and threads.",
                    onClick = { showAdvanced = !showAdvanced },
                    modifier = Modifier.semantics { stateDescription = if (showAdvanced) "Expanded" else "Collapsed" },
                    trailing = {
                        Text(
                            text = if (showAdvanced) "Hide" else "Show",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppTextSecondary,
                        )
                    },
                )
                if (showAdvanced) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                    }
                    SettingsRowDivider()
                    AppSwitchRow(
                        title = "mmap",
                        summary = null,
                        checked = useMmap,
                        onCheckedChange = { useMmap = it },
                    )
                    SettingsRowDivider()
                    AppSwitchRow(
                        title = "mlock",
                        summary = null,
                        checked = useMlock,
                        onCheckedChange = { useMlock = it },
                    )
                    SettingsRowDivider()
                    Column(modifier = Modifier.padding(16.dp)) {
                        AppButton(
                            text = "Reset runtime defaults",
                            style = AppButtonStyle.Secondary,
                            modifier = Modifier.fillMaxWidth(),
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
                        )
                    }
                }
            }
        }

        item {
            AppSection(title = "Instructions") {
                Column(modifier = Modifier.padding(16.dp)) {
                    AppTextField(
                        value = additionalInstructions,
                        onValueChange = { additionalInstructions = it },
                        label = "Additional instructions",
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            AppButton(
                text = "Save Assistant",
                modifier = Modifier.fillMaxWidth(),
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
            )
        }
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

@Composable
private fun KnowledgeRow(
    name: String,
    sizeLabel: String,
    onDelete: () -> Unit,
) {
    AppRow(
        title = name,
        summary = sizeLabel,
        trailing = {
            AppButton(text = "Remove", style = AppButtonStyle.Text, onClick = onDelete)
        },
    )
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
            Text(title, style = MaterialTheme.typography.bodyMedium, color = AppText)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = AppTextSecondary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}
