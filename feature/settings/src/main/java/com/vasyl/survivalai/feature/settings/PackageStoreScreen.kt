@file:Suppress("MagicNumber", "TooManyFunctions", "MaxLineLength", "LongParameterList")

package com.vasyl.survivalai.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.vasyl.survivalai.core.common.model.CompatibleModelSummary
import com.vasyl.survivalai.core.common.model.GeneratedMapDownloadJob
import com.vasyl.survivalai.core.common.model.KnowledgeVaultSourceOptionSummary
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.ModelFitTier
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PackUploadType
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.ui.components.terraScreenBrush
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraInfoDim
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraWarnDim
import com.vasyl.survivalai.feature.packs.KnowledgeVaultSourceSelectorState
import com.vasyl.survivalai.feature.packs.MapSourceSelectorState
import com.vasyl.survivalai.feature.packs.PacksViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal enum class SettingsPackageUploadTarget {
    AgentModel,
    KnowledgeAsset,
    MapPack,
}

internal data class SettingsPackageUploadAction(
    val type: PackUploadType,
    val target: SettingsPackageUploadTarget,
)

internal fun settingsPackageUploadActions(): List<SettingsPackageUploadAction> = listOf(
    SettingsPackageUploadAction(PackUploadType.Llm, SettingsPackageUploadTarget.AgentModel),
    SettingsPackageUploadAction(PackUploadType.KnowledgeVault, SettingsPackageUploadTarget.KnowledgeAsset),
    SettingsPackageUploadAction(PackUploadType.Maps, SettingsPackageUploadTarget.MapPack),
)

internal enum class SettingsStorePackAction {
    DownloadDirect,
    OpenMapSourceSelector,
    OpenKnowledgeVaultSourceSelector,
    Disabled,
}

internal fun settingsStorePackActionFor(pack: PackStoreSummary): SettingsStorePackAction = when (pack.deliveryMode) {
    PackStoreDeliveryMode.DirectDownload -> SettingsStorePackAction.DownloadDirect
    PackStoreDeliveryMode.ExternalCatalog -> when (pack.category) {
        PackCategory.Maps -> SettingsStorePackAction.OpenMapSourceSelector
        PackCategory.KnowledgeVault -> SettingsStorePackAction.OpenKnowledgeVaultSourceSelector
        PackCategory.Llm -> SettingsStorePackAction.Disabled
    }
    PackStoreDeliveryMode.Placeholder -> SettingsStorePackAction.Disabled
}

private fun settingsStorePackActionLabel(action: SettingsStorePackAction): String = when (action) {
    SettingsStorePackAction.DownloadDirect -> "Download"
    SettingsStorePackAction.OpenMapSourceSelector -> "Build Job"
    SettingsStorePackAction.OpenKnowledgeVaultSourceSelector -> "Browse"
    SettingsStorePackAction.Disabled -> "Coming Soon"
}

internal fun settingsMapStorePackTypeLabel(pack: PackStoreSummary): String = when (pack.deliveryMode) {
    PackStoreDeliveryMode.ExternalCatalog -> "Overlay catalog"
    PackStoreDeliveryMode.DirectDownload -> "Base map"
    PackStoreDeliveryMode.Placeholder -> "Coming soon"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod")
fun PackageStoreScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit,
    packsViewModel: PacksViewModel = hiltViewModel(),
) {
    val uiState by packsViewModel.uiState.collectAsState()
    val settingsState by settingsViewModel.uiState.collectAsState()
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var uploadSheetOpen by remember { mutableStateOf(false) }
    var pendingUploadAction by remember { mutableStateOf(settingsPackageUploadActions().first()) }

    val localPackageImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
        }
        when (pendingUploadAction.target) {
            SettingsPackageUploadTarget.AgentModel -> settingsViewModel.importAgentModel(uri)
            SettingsPackageUploadTarget.KnowledgeAsset -> settingsViewModel.importKnowledgeAsset(uri)
            SettingsPackageUploadTarget.MapPack -> settingsViewModel.importMapPack(uri)
        }
    }

    if (uploadSheetOpen) {
        ModalBottomSheet(onDismissRequest = { uploadSheetOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Select upload target", color = SettingsTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                settingsPackageUploadActions().forEach { action ->
                    SettingsUploadTargetRow(
                        action = action,
                        onClick = {
                            pendingUploadAction = action
                            uploadSheetOpen = false
                            localPackageImportLauncher.launch(arrayOf("*/*"))
                        },
                    )
                }
            }
        }
    }

    uiState.mapSourceSelector?.let { selector ->
        SettingsMapSourceSelectorSheet(
            selector = selector,
            onDismiss = packsViewModel::dismissMapSourceSelector,
            onCreateJob = { optionId ->
                packsViewModel.selectMapSourceOption(optionId)
                packsViewModel.createMapDownloadJob()
            },
        )
    }

    uiState.knowledgeVaultSourceSelector?.let { selector ->
        SettingsKnowledgeVaultSourceSelectorSheet(
            selector = selector,
            onDismiss = packsViewModel::dismissKnowledgeVaultSourceSelector,
            onDownload = { optionId ->
                packsViewModel.selectKnowledgeVaultSourceOption(optionId)
                packsViewModel.downloadSelectedKnowledgeVaultSource()
            },
        )
    }

    val filteredAgentModels = remember(uiState.compatibleModels, query) {
        uiState.compatibleModels
            .filter { it.modality == ModelModality.Text }
            .filter { matchesQuery(it.displayName, it.summary, query) }
    }
    val filteredStoreAgentModels = remember(uiState.storePacks, query) {
        packageStoreAgentModelPacks(uiState.storePacks)
            .filter { matchesQuery(it.title, it.description, query) }
    }
    val filteredVisionModels = remember(uiState.compatibleModels, query) {
        uiState.compatibleModels
            .filter { it.modality == ModelModality.Vision }
            .filter { matchesQuery(it.displayName, it.summary, query) }
    }
    val filteredStoreVisionModels = remember(uiState.storePacks, query) {
        packageStoreVisionModelPacks(uiState.storePacks)
            .filter { matchesQuery(it.title, it.description, query) }
    }
    val filteredMapPacks = remember(uiState.storePacks, query) {
        uiState.storePacks
            .filter { it.category == PackCategory.Maps }
            .filter { matchesQuery(it.title, it.description, query) }
    }
    val filteredKnowledgePacks = remember(uiState.storePacks, query) {
        uiState.storePacks
            .filter { it.category == PackCategory.KnowledgeVault }
            .filter { matchesQuery(it.title, it.description, query) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush()),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SettingsHeaderBar(title = "Package Store", onBack = onBack)
            }
            item {
                PackageStoreOverviewCard(
                    modelCount = filteredAgentModels.size + filteredStoreAgentModels.size +
                        filteredVisionModels.size + filteredStoreVisionModels.size,
                    mapCount = filteredMapPacks.size,
                    knowledgeCount = filteredKnowledgePacks.size,
                )
            }
            item {
                SearchBar(
                    query = query,
                    onQueryChange = { query = it },
                )
            }
            item {
                PackageSectionHeader(
                    title = "Agent Models",
                    subtitle = "GGUF language models for on-device inference",
                    countLabel = "${filteredAgentModels.size + filteredStoreAgentModels.size} available",
                    accent = SettingsAccentBlue,
                    icon = Icons.Outlined.Memory,
                    iconBg = TerraInfoDim,
                )
            }
            item {
                AgentMemoryCard(uiState = uiState, accent = SettingsAccentBlue)
            }
            item {
                Text(
                    text = "Model Library",
                    color = SettingsTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (settingsState.allPacks.any { it.category == PackCategory.Llm && !isVisionPack(it) }) {
                item { LocalLabel() }
                items(settingsState.allPacks.filter { it.category == PackCategory.Llm && !isVisionPack(it) }, key = { localPackListKey(it.id) }) { pack ->
                    LocalPackCard(
                        pack = pack,
                        accent = SettingsAccentBlue,
                        icon = Icons.Outlined.Memory,
                        onDelete = { settingsViewModel.removePack(pack.id) },
                    )
                }
            }
            if (filteredAgentModels.isEmpty() && filteredStoreAgentModels.isEmpty()) {
                item { SectionEmptyState() }
            } else {
                items(filteredStoreAgentModels, key = { storePackListKey(it.id) }) { pack ->
                    StorePackCard(
                        pack = pack,
                        accent = SettingsAccentBlue,
                        accentBg = TerraInfoDim,
                        installedLabel = "Installed",
                        progress = uiState.downloadProgressByPackId[pack.id],
                        installed = settingsState.allPacks.any { it.id == pack.id },
                        onDownload = { packsViewModel.downloadStorePack(pack.id) },
                    )
                }
                items(filteredAgentModels, key = { it.repoId }) { model ->
                    RemoteModelCard(
                        model = model,
                        accent = SettingsAccentBlue,
                        accentBg = TerraInfoDim,
                        progress = uiState.downloadProgressByPackId[model.compatibleFiles.firstOrNull()?.generatedPackId.orEmpty()],
                        installed = settingsState.allPacks.any { pack -> model.compatibleFiles.any { it.generatedPackId == pack.id } },
                        onDownload = {
                            packsViewModel.openCompatibleModelDetail(model.repoId)
                            packsViewModel.downloadCompatibleModelSelectedFile()
                        },
                    )
                }
            }
            item { HorizontalDivider(color = SettingsDivider) }
            item {
                PackageSectionHeader(
                    title = "Vision Models",
                    subtitle = "Multimodal image understanding models",
                    countLabel = "${filteredVisionModels.size + filteredStoreVisionModels.size} available",
                    accent = SettingsAccentViolet,
                    icon = Icons.Outlined.Visibility,
                    iconBg = TerraSurface2,
                    indent = true,
                )
            }
            if (settingsState.allPacks.any { it.category == PackCategory.Llm && isVisionPack(it) }) {
                item { LocalLabel() }
                items(settingsState.allPacks.filter { it.category == PackCategory.Llm && isVisionPack(it) }, key = { localPackListKey(it.id) }) { pack ->
                    LocalPackCard(
                        pack = pack,
                        accent = SettingsAccentViolet,
                        icon = Icons.Outlined.Visibility,
                        onDelete = { settingsViewModel.removePack(pack.id) },
                    )
                }
            }
            if (filteredVisionModels.isEmpty() && filteredStoreVisionModels.isEmpty()) {
                item { SectionEmptyState() }
            } else {
                items(filteredStoreVisionModels, key = { storePackListKey(it.id) }) { pack ->
                    StorePackCard(
                        pack = pack,
                        accent = SettingsAccentViolet,
                        accentBg = TerraSurface2,
                        installedLabel = "Installed",
                        progress = uiState.downloadProgressByPackId[pack.id],
                        installed = settingsState.allPacks.any { it.id == pack.id },
                        onDownload = { packsViewModel.downloadStorePack(pack.id) },
                    )
                }
                items(filteredVisionModels, key = { it.repoId }) { model ->
                    RemoteModelCard(
                        model = model,
                        accent = SettingsAccentViolet,
                        accentBg = TerraSurface2,
                        progress = uiState.downloadProgressByPackId[model.compatibleFiles.firstOrNull()?.generatedPackId.orEmpty()],
                        installed = settingsState.allPacks.any { pack -> model.compatibleFiles.any { it.generatedPackId == pack.id } },
                        onDownload = {
                            packsViewModel.openCompatibleModelDetail(model.repoId)
                            packsViewModel.downloadCompatibleModelSelectedFile()
                        },
                    )
                }
            }
            item {
                PackageSectionHeader(
                    title = "Map Packages",
                    subtitle = "Offline vector and raster map bundles",
                    countLabel = "${filteredMapPacks.size} available",
                    accent = SettingsAccentEmerald,
                    icon = Icons.Outlined.Map,
                    iconBg = TerraAccentDim,
                )
            }
            if (settingsState.allPacks.any { it.category == PackCategory.Maps }) {
                item { LocalLabel() }
                items(settingsState.allPacks.filter { it.category == PackCategory.Maps }, key = { localPackListKey(it.id) }) { pack ->
                    LocalPackCard(
                        pack = pack,
                        accent = SettingsAccentEmerald,
                        icon = Icons.Outlined.Map,
                        onDelete = { settingsViewModel.removePack(pack.id) },
                    )
                }
            }
            if (filteredMapPacks.isEmpty()) {
                item { SectionEmptyState() }
            } else {
                items(filteredMapPacks, key = { storePackListKey(it.id) }) { pack ->
                    val action = settingsStorePackActionFor(pack)
                    StorePackCard(
                        pack = pack,
                        accent = SettingsAccentEmerald,
                        accentBg = TerraAccentDim,
                        installedLabel = if (settingsState.mapCatalog.activePackId == pack.id) "Active" else "Installed",
                        actionText = settingsStorePackActionLabel(action),
                        progress = uiState.downloadProgressByPackId[pack.id],
                        installed = action == SettingsStorePackAction.DownloadDirect &&
                            settingsState.allPacks.any { it.id == pack.id },
                        onDownload = {
                            when (action) {
                                SettingsStorePackAction.DownloadDirect -> packsViewModel.downloadStorePack(pack.id)
                                SettingsStorePackAction.OpenMapSourceSelector -> packsViewModel.openMapSourceSelector(pack.id)
                                SettingsStorePackAction.OpenKnowledgeVaultSourceSelector,
                                SettingsStorePackAction.Disabled,
                                -> Unit
                            }
                        },
                    )
                }
            }
            if (uiState.generatedMapJobs.isNotEmpty()) {
                item {
                    Text(
                        text = "Generated Map Jobs",
                        color = SettingsTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(uiState.generatedMapJobs, key = { generatedMapJobListKey(it.packId) }) { job ->
                    SettingsGeneratedMapJobCard(
                        job = job,
                        installed = settingsState.allPacks.any { it.id == job.packId },
                        downloading = job.packId in uiState.downloadingPackIds,
                        progress = uiState.downloadProgressByPackId[job.packId],
                        onDownload = { packsViewModel.downloadGeneratedMapJob(job.packId) },
                        onDismiss = { packsViewModel.dismissGeneratedMapJob(job.packId) },
                    )
                }
            }
            item {
                PackageSectionHeader(
                    title = "Knowledge Packs",
                    subtitle = "Domain knowledge and reference libraries",
                    countLabel = "${filteredKnowledgePacks.size} available",
                    accent = SettingsAccentAmber,
                    icon = Icons.Outlined.Public,
                    iconBg = TerraWarnDim,
                )
            }
            if (settingsState.allPacks.any { it.category == PackCategory.KnowledgeVault } || settingsState.vaultDocuments.isNotEmpty()) {
                item { LocalLabel() }
                items(settingsState.allPacks.filter { it.category == PackCategory.KnowledgeVault }, key = { localPackListKey(it.id) }) { pack ->
                    LocalPackCard(
                        pack = pack,
                        accent = SettingsAccentAmber,
                        icon = Icons.Outlined.Public,
                        onDelete = { settingsViewModel.removePack(pack.id) },
                    )
                }
                items(settingsState.vaultDocuments, key = { it.id }) { doc ->
                    LocalDocumentCard(
                        title = doc.name,
                        subtitle = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(doc.importedAt)),
                        accent = SettingsAccentAmber,
                        onDelete = { settingsViewModel.removeKnowledgeDocument(doc.id) },
                    )
                }
            }
            if (filteredKnowledgePacks.isEmpty()) {
                item { SectionEmptyState() }
            } else {
                items(filteredKnowledgePacks, key = { storePackListKey(it.id) }) { pack ->
                    val action = settingsStorePackActionFor(pack)
                    StorePackCard(
                        pack = pack,
                        accent = SettingsAccentAmber,
                        accentBg = TerraWarnDim,
                        installedLabel = "Installed",
                        actionText = settingsStorePackActionLabel(action),
                        progress = uiState.downloadProgressByPackId[pack.id],
                        installed = action == SettingsStorePackAction.DownloadDirect &&
                            settingsState.allPacks.any { it.id == pack.id },
                        onDownload = {
                            when (action) {
                                SettingsStorePackAction.DownloadDirect -> packsViewModel.downloadStorePack(pack.id)
                                SettingsStorePackAction.OpenKnowledgeVaultSourceSelector ->
                                    packsViewModel.openKnowledgeVaultSourceSelector(pack.id)
                                SettingsStorePackAction.OpenMapSourceSelector,
                                SettingsStorePackAction.Disabled,
                                -> Unit
                            }
                        },
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .size(56.dp)
                .clickable { uploadSheetOpen = true },
            color = SettingsAccentTeal,
            shape = CircleShape,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = "Import local package",
                    tint = SettingsBg,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsMapSourceSelectorSheet(
    selector: MapSourceSelectorState,
    onDismiss: () -> Unit,
    onCreateJob: (String) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Map Source Selector", color = SettingsTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Text(
                text = "Choose a country, province, or state boundary overlay. The job appears under Generated Map Jobs for download.",
                color = SettingsTextSecondary,
                fontSize = 12.sp,
            )
            when {
                selector.loading -> {
                    SettingsCard(padding = PaddingValues(16.dp)) {
                        Text("Loading source regions", color = SettingsTextPrimary, fontSize = 14.sp)
                        Text("Fetching published map scopes...", color = SettingsTextSecondary, fontSize = 12.sp)
                    }
                }

                selector.options.isEmpty() -> SectionEmptyState()

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 560.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(selector.options, key = { it.id }) { option ->
                            SettingsMapSourceOptionRow(
                                option = option,
                                onClick = { onCreateJob(option.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsKnowledgeVaultSourceSelectorSheet(
    selector: KnowledgeVaultSourceSelectorState,
    onDismiss: () -> Unit,
    onDownload: (String) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Knowledge Source Selector", color = SettingsTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            when {
                selector.loading -> {
                    SettingsCard(padding = PaddingValues(16.dp)) {
                        Text("Loading knowledge sources", color = SettingsTextPrimary, fontSize = 14.sp)
                    }
                }

                selector.options.isEmpty() -> SectionEmptyState()

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 560.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(selector.options, key = { it.id }) { option ->
                            SettingsKnowledgeSourceOptionRow(
                                option = option,
                                onClick = { onDownload(option.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsMapSourceOptionRow(
    option: MapSourceOptionSummary,
    onClick: () -> Unit,
) {
    SettingsCard(padding = PaddingValues(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(72.dp)
                    .background(SettingsAccentEmerald, RoundedCornerShape(2.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(option.title, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("${option.groupLabel} | ${option.regionLabel}", color = SettingsTextSecondary, fontSize = 11.sp)
                Text(option.formatSpec, color = SettingsTextMuted, fontSize = 11.sp)
            }
            DownloadButton(
                accent = SettingsAccentEmerald,
                textColor = SettingsBg,
                text = "Build Job",
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun SettingsKnowledgeSourceOptionRow(
    option: KnowledgeVaultSourceOptionSummary,
    onClick: () -> Unit,
) {
    SettingsCard(padding = PaddingValues(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(72.dp)
                    .background(SettingsAccentAmber, RoundedCornerShape(2.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(option.title, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("${option.groupLabel} | ${option.fileName}", color = SettingsTextSecondary, fontSize = 11.sp)
                Text(option.sizeBytes.toReadableSize(), color = SettingsTextMuted, fontSize = 11.sp)
            }
            DownloadButton(
                accent = SettingsAccentAmber,
                textColor = SettingsBg,
                text = "Download",
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun SettingsUploadTargetRow(
    action: SettingsPackageUploadAction,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = SettingsElevated,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccentIconCircle(
                accent = SettingsAccentTeal,
                background = TerraAccentDim,
                icon = uploadIconFor(action.type),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(action.type.label, color = SettingsTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(action.type.description, color = SettingsTextSecondary, fontSize = 12.sp)
            }
        }
    }
}

private fun uploadIconFor(type: PackUploadType): ImageVector = when (type) {
    PackUploadType.Llm -> Icons.Outlined.Memory
    PackUploadType.KnowledgeVault -> Icons.Outlined.Public
    PackUploadType.Maps -> Icons.Outlined.Map
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        placeholder = { Text("Search models, maps, packs...", color = SettingsTextMuted, fontSize = 14.sp) },
        leadingIcon = {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = SettingsTextSecondary)
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = SettingsTextSecondary)
                }
            }
        },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SettingsSurface,
            unfocusedContainerColor = SettingsSurface,
            focusedBorderColor = SettingsBorder,
            unfocusedBorderColor = SettingsBorder,
            focusedTextColor = SettingsTextPrimary,
            unfocusedTextColor = SettingsTextPrimary,
            cursorColor = SettingsAccentTeal,
        ),
        shape = RoundedCornerShape(12.dp),
    )
}

@Composable
private fun PackageStoreOverviewCard(
    modelCount: Int,
    mapCount: Int,
    knowledgeCount: Int,
) {
    SettingsCard(padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            text = "Offline catalog",
            color = SettingsAccentTeal,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
        )
        Text(
            text = "Install only supported local assets. Models, maps, and knowledge packs below reflect the current repo-backed flows.",
            color = SettingsTextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetaChip(label = "$modelCount models", background = TerraInfoDim, content = SettingsAccentBlue)
            MetaChip(label = "$mapCount maps", background = TerraAccentDim, content = SettingsAccentEmerald)
            MetaChip(label = "$knowledgeCount knowledge", background = TerraWarnDim, content = SettingsAccentAmber)
        }
    }
}

@Composable
private fun PackageSectionHeader(
    title: String,
    subtitle: String,
    countLabel: String,
    accent: Color,
    icon: ImageVector,
    iconBg: Color,
    indent: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indent) 16.dp else 0.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(title, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = SettingsTextSecondary, fontSize = 11.sp)
            }
        }
        Surface(
            color = iconBg,
            shape = RoundedCornerShape(6.dp),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Text(
                text = countLabel,
                color = accent,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun AgentMemoryCard(
    uiState: com.vasyl.survivalai.feature.packs.PacksUiState,
    accent: Color,
) {
    val profile = uiState.hardwareProfile
    SettingsCard(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = "RAM  ${profile?.availableRamGb?.let { String.format(Locale.US, "%.1f GB", it) } ?: "--"}",
            color = SettingsTextSecondary,
            fontSize = 12.sp,
        )
        Text(
            text = "Free  ${profile?.freeStorageGb?.let { String.format(Locale.US, "%.1f GB", it) } ?: "--"}",
            color = SettingsTextSecondary,
            fontSize = 12.sp,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(4.dp)
                .background(SettingsElevated, RoundedCornerShape(2.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(
                        if (profile != null && profile.totalRamGb > 0.0) {
                            (profile.availableRamGb / profile.totalRamGb).toFloat().coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                    )
                    .height(4.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun LocalLabel() {
    Text(
        text = "LOCAL",
        color = SettingsTextSecondary,
        fontSize = 11.sp,
        letterSpacing = 1.4.sp,
    )
}

@Composable
private fun LocalPackCard(
    pack: PackSummary,
    accent: Color,
    icon: ImageVector,
    onDelete: () -> Unit,
) {
    SettingsCard(padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(56.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
            Icon(icon, contentDescription = null, tint = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(pack.title, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(pack.sizeBytes.toReadableSize(), color = SettingsTextSecondary, fontSize = 11.sp)
            }
            Surface(
                color = SettingsElevated,
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = "Loaded",
                    color = SettingsTextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = SettingsAccentCoral)
            }
        }
    }
}

@Composable
private fun LocalDocumentCard(
    title: String,
    subtitle: String,
    accent: Color,
    onDelete: () -> Unit,
) {
    SettingsCard(padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(56.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
            Icon(Icons.Outlined.Public, contentDescription = null, tint = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = SettingsTextSecondary, fontSize = 11.sp)
            }
            Surface(color = SettingsElevated, shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = "Loaded",
                    color = SettingsTextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = SettingsAccentCoral)
            }
        }
    }
}

@Composable
private fun RemoteModelCard(
    model: CompatibleModelSummary,
    accent: Color,
    accentBg: Color,
    progress: Float?,
    installed: Boolean,
    onDownload: () -> Unit,
) {
    val tags = buildList {
        add(estimateParamsLabel(model.displayName))
        model.compatibleFiles.firstOrNull()?.quantization?.takeIf { it.isNotBlank() }?.let(::add)
        model.license.takeIf { it.isNotBlank() }?.let(::add)
        model.modality.label.takeIf { it.isNotBlank() }?.let(::add)
    }
    SettingsCard(padding = PaddingValues(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(92.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(model.displayName, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MetaChip(tags.firstOrNull().orEmpty(), accentBg, accent)
                    if (tags.size > 1) {
                        MetaChip(tags[1], SettingsElevated, SettingsTextSecondary)
                    }
                    Text(
                        text = model.compatibleFiles.firstOrNull()?.totalDownloadSizeBytes?.toReadableSize() ?: "",
                        color = SettingsTextSecondary,
                        fontSize = 11.sp,
                    )
                }
                if (model.fitTier == ModelFitTier.HeavySupported) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = SettingsAccentAmber, modifier = Modifier.size(14.dp))
                        Text("Heavy hardware fit", color = SettingsAccentAmber, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.drop(2).forEachIndexed { index, label ->
                        MetaChip(
                            label = label,
                            background = if (index == 0) TerraAccentDim else TerraSurface2,
                            content = if (index == 0) SettingsAccentEmerald else SettingsAccentViolet,
                        )
                    }
                }
            }
            if (installed) {
                InstalledChip(label = "Installed", accent = accent)
            } else if (progress != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(progress = { progress }, color = accent, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                    Text("${(progress * 100).toInt()}%", color = accent, fontSize = 11.sp)
                }
            } else {
                DownloadButton(accent = accent, textColor = if (accent == SettingsAccentViolet) SettingsBg else SettingsTextPrimary, onClick = onDownload)
            }
        }
    }
}

@Composable
private fun StorePackCard(
    pack: PackStoreSummary,
    accent: Color,
    accentBg: Color,
    installedLabel: String,
    actionText: String = "Download",
    progress: Float?,
    installed: Boolean,
    onDownload: () -> Unit,
) {
    SettingsCard(padding = PaddingValues(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(88.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pack.title, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MetaChip(storePackSizeLaneLabel(pack), accentBg, accent)
                    MetaChip(pack.title.substringBefore(" ").ifBlank { pack.category.name }, SettingsElevated, SettingsTextSecondary)
                    Text(pack.sizeBytes.toReadableSize(), color = SettingsTextSecondary, fontSize = 11.sp)
                }
                if (pack.category == PackCategory.Maps) {
                    MetaChip(settingsMapStorePackTypeLabel(pack), TerraAccentDim, SettingsAccentEmerald)
                }
            }
            if (installed) {
                InstalledChip(label = installedLabel, accent = accent)
            } else if (progress != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(progress = { progress }, color = accent, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                    Text("${(progress * 100).toInt()}%", color = accent, fontSize = 11.sp)
                }
            } else {
                DownloadButton(accent = accent, textColor = SettingsBg, text = actionText, onClick = onDownload)
            }
        }
    }
}

@Composable
private fun SettingsGeneratedMapJobCard(
    job: GeneratedMapDownloadJob,
    installed: Boolean,
    downloading: Boolean,
    progress: Float?,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsCard(padding = PaddingValues(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(88.dp)
                    .background(SettingsAccentEmerald, RoundedCornerShape(2.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(job.title, color = SettingsTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(job.providerLabel, color = SettingsTextSecondary, fontSize = 11.sp)
                Text(job.formatSpec, color = SettingsTextMuted, fontSize = 11.sp)
                if (!installed && !downloading) {
                    Text(
                        text = "Dismiss Job",
                        color = SettingsTextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable(onClick = onDismiss),
                    )
                }
            }
            if (installed) {
                InstalledChip(label = "Installed", accent = SettingsAccentEmerald)
            } else if (downloading || progress != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        progress = { progress ?: 0f },
                        color = SettingsAccentEmerald,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                    )
                    Text("${((progress ?: 0f) * 100).toInt()}%", color = SettingsAccentEmerald, fontSize = 11.sp)
                }
            } else {
                DownloadButton(
                    accent = SettingsAccentEmerald,
                    textColor = SettingsBg,
                    text = "Download",
                    onClick = onDownload,
                )
            }
        }
    }
}

@Composable
private fun DownloadButton(
    accent: Color,
    textColor: Color,
    text: String = "Download",
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .height(36.dp)
            .clickable(onClick = onClick),
        color = accent,
        shape = RoundedCornerShape(10.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = textColor, fontSize = 12.sp)
        }
    }
}

@Composable
private fun InstalledChip(
    label: String,
    accent: Color,
) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun MetaChip(
    label: String,
    background: Color,
    content: Color,
) {
    if (label.isBlank()) return
    Surface(color = background, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            color = content,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SectionEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.FolderOpen,
            contentDescription = null,
            tint = SettingsTextSecondary.copy(alpha = 0.3f),
            modifier = Modifier.size(40.dp),
        )
        Text("No packages available", color = SettingsTextMuted, fontSize = 13.sp)
    }
}

private fun matchesQuery(primary: String, secondary: String, query: String): Boolean {
    if (query.isBlank()) return true
    return primary.contains(query, ignoreCase = true) || secondary.contains(query, ignoreCase = true)
}

internal fun packageStoreAgentModelPacks(packs: List<PackStoreSummary>): List<PackStoreSummary> =
    packs.filter { it.category == PackCategory.Llm && !isVisionPack(it) }

internal fun packageStoreVisionModelPacks(packs: List<PackStoreSummary>): List<PackStoreSummary> =
    packs.filter { it.category == PackCategory.Llm && isVisionPack(it) }

internal fun localPackListKey(id: String): String = "local:$id"

internal fun storePackListKey(id: String): String = "store:$id"

internal fun generatedMapJobListKey(id: String): String = "generated-map-job:$id"

private fun isVisionPack(pack: PackSummary): Boolean =
    pack.modality == ModelModality.Vision || visionSupportText(pack.title, pack.fileName, pack.tags)

private fun isVisionPack(pack: PackStoreSummary): Boolean =
    visionSupportText(pack.title, pack.fileName, pack.tags)

private fun visionSupportText(title: String, fileName: String, tags: List<String>): Boolean {
    val searchable = buildString {
        append(title)
        append(' ')
        append(fileName)
        append(' ')
        append(tags.joinToString(" "))
    }
    return listOf("smolvlm", "vision", "vlm", "multimodal", "mmproj").any { keyword ->
        searchable.contains(keyword, ignoreCase = true)
    }
}
