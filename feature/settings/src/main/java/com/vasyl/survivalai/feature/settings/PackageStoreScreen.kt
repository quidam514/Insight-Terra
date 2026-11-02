@file:Suppress("MagicNumber", "MaxLineLength")

package com.vasyl.survivalai.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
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
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppBanner
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle
import com.vasyl.survivalai.core.ui.components.AppContentColumn
import com.vasyl.survivalai.core.ui.components.AppEmptyState
import com.vasyl.survivalai.core.ui.components.AppErrorState
import com.vasyl.survivalai.core.ui.components.AppLoadingState
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.components.inputs.AppTextField
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppDanger
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import com.vasyl.survivalai.feature.packs.CatalogContentState
import com.vasyl.survivalai.feature.packs.KnowledgeVaultSourceSelectorState
import com.vasyl.survivalai.feature.packs.MapSourceSelectorState
import com.vasyl.survivalai.feature.packs.PacksUiState
import com.vasyl.survivalai.feature.packs.PacksViewModel
import com.vasyl.survivalai.feature.packs.catalogContentState
import com.vasyl.survivalai.feature.packs.remoteCatalogFailed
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
}

private fun settingsStorePackActionLabel(action: SettingsStorePackAction): String = when (action) {
    SettingsStorePackAction.DownloadDirect -> "Download"
    SettingsStorePackAction.OpenMapSourceSelector -> "Build Job"
    SettingsStorePackAction.OpenKnowledgeVaultSourceSelector -> "Browse"
    SettingsStorePackAction.Disabled -> "Unavailable"
}

internal fun settingsMapStorePackTypeLabel(pack: PackStoreSummary): String = when (pack.deliveryMode) {
    PackStoreDeliveryMode.ExternalCatalog -> "Overlay catalog"
    PackStoreDeliveryMode.DirectDownload -> "Base map"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod", "UNUSED_PARAMETER")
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
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SheetTitle("Select upload target")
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

    // Both catalogs arrive separately, so partial counts (seen as 6 models, then 2) are a loading
    // artefact: hide counts and "nothing here" text until both have finished.
    val catalogLoading = uiState.loadingStoreCatalog || uiState.loadingCompatibleModels
    val installedCount = settingsState.allPacks.size + settingsState.vaultDocuments.size
    val catalogItemCount = filteredAgentModels.size + filteredStoreAgentModels.size +
        filteredVisionModels.size + filteredStoreVisionModels.size +
        filteredMapPacks.size + filteredKnowledgePacks.size + installedCount
    val contentState = catalogContentState(
        loading = catalogLoading,
        error = uiState.catalogError.takeIf { uiState.storePacks.isEmpty() && uiState.compatibleModels.isEmpty() },
        itemCount = catalogItemCount,
    )
    fun countLabel(count: Int): String? = if (catalogLoading) null else "$count available"

    AppContentColumn {
        item {
            SearchRow(
                query = query,
                onQueryChange = { query = it },
                onImport = { uploadSheetOpen = true },
            )
        }
        when (contentState) {
            CatalogContentState.Loading -> item { AppLoadingState() }
            CatalogContentState.Error -> item {
                AppErrorState(
                    message = uiState.catalogError ?: "Could not load the package catalog.",
                    onRetry = {
                        packsViewModel.clearMessage()
                        packsViewModel.refreshStoreCatalog()
                        packsViewModel.refreshCompatibleModelCatalog(forceRefresh = true)
                    },
                )
            }
            CatalogContentState.Empty -> item {
                AppEmptyState(
                    message = if (query.isBlank()) "No packages available" else "Nothing matches your search.",
                )
            }
            CatalogContentState.Ready -> {
                if (remoteCatalogFailed(
                        error = uiState.catalogError,
                        loading = catalogLoading,
                        remoteItemCount = uiState.storePacks.size + uiState.compatibleModels.size,
                    )
                ) {
                    item {
                        AppBanner(
                            text = "Could not load the online catalog. Installed items are still available.",
                            tone = AppBadgeTone.Warning,
                            actionLabel = "Retry",
                            onAction = {
                                packsViewModel.clearMessage()
                                packsViewModel.refreshStoreCatalog()
                                packsViewModel.refreshCompatibleModelCatalog(forceRefresh = true)
                            },
                        )
                    }
                }
                item {
                    PackageSectionHeader(
                        title = "Assistant models",
                        subtitle = "Language models that run on this device",
                        countLabel = countLabel(filteredAgentModels.size + filteredStoreAgentModels.size),
                    )
                }
                item { AgentMemoryCard(uiState = uiState) }
                if (settingsState.allPacks.any { it.category == PackCategory.Llm && !isVisionPack(it) }) {
                    item { LocalLabel() }
                    items(settingsState.allPacks.filter { it.category == PackCategory.Llm && !isVisionPack(it) }, key = { localPackListKey(it.id) }) { pack ->
                        LocalPackCard(
                            pack = pack,
                            onDelete = { settingsViewModel.removePack(pack.id) },
                        )
                    }
                }
                if (filteredAgentModels.isEmpty() && filteredStoreAgentModels.isEmpty()) {
                    if (!catalogLoading) item { SectionEmptyState(query) }
                } else {
                    items(filteredStoreAgentModels, key = { storePackListKey(it.id) }) { pack ->
                        StorePackCard(
                            pack = pack,
                            installedLabel = "Installed",
                            progress = uiState.downloadProgressByPackId[pack.id],
                            installed = settingsState.allPacks.any { it.id == pack.id },
                            onDownload = { packsViewModel.downloadStorePack(pack.id) },
                        )
                    }
                    items(filteredAgentModels, key = { it.repoId }) { model ->
                        RemoteModelCard(
                            model = model,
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
                        title = "Image models",
                        subtitle = "Models that understand photos",
                        countLabel = countLabel(filteredVisionModels.size + filteredStoreVisionModels.size),
                    )
                }
                if (settingsState.allPacks.any { it.category == PackCategory.Llm && isVisionPack(it) }) {
                    item { LocalLabel() }
                    items(settingsState.allPacks.filter { it.category == PackCategory.Llm && isVisionPack(it) }, key = { localPackListKey(it.id) }) { pack ->
                        LocalPackCard(
                            pack = pack,
                            onDelete = { settingsViewModel.removePack(pack.id) },
                        )
                    }
                }
                if (filteredVisionModels.isEmpty() && filteredStoreVisionModels.isEmpty()) {
                    if (!catalogLoading) item { SectionEmptyState(query) }
                } else {
                    items(filteredStoreVisionModels, key = { storePackListKey(it.id) }) { pack ->
                        StorePackCard(
                            pack = pack,
                            installedLabel = "Installed",
                            progress = uiState.downloadProgressByPackId[pack.id],
                            installed = settingsState.allPacks.any { it.id == pack.id },
                            onDownload = { packsViewModel.downloadStorePack(pack.id) },
                        )
                    }
                    items(filteredVisionModels, key = { it.repoId }) { model ->
                        RemoteModelCard(
                            model = model,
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
                        title = "Maps",
                        subtitle = "Offline map downloads",
                        countLabel = countLabel(filteredMapPacks.size),
                    )
                }
                if (settingsState.allPacks.any { it.category == PackCategory.Maps }) {
                    item { LocalLabel() }
                    items(settingsState.allPacks.filter { it.category == PackCategory.Maps }, key = { localPackListKey(it.id) }) { pack ->
                        LocalPackCard(
                            pack = pack,
                            onDelete = { settingsViewModel.removePack(pack.id) },
                        )
                    }
                }
                if (filteredMapPacks.isEmpty()) {
                    if (!catalogLoading) item { SectionEmptyState(query) }
                } else {
                    items(filteredMapPacks, key = { storePackListKey(it.id) }) { pack ->
                        val action = settingsStorePackActionFor(pack)
                        StorePackCard(
                            pack = pack,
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
                            style = MaterialTheme.typography.titleSmall,
                            color = AppTextSecondary,
                            modifier = Modifier.semantics { heading() },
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
                        subtitle = "Reference libraries for offline reading",
                        countLabel = countLabel(filteredKnowledgePacks.size),
                    )
                }
                if (settingsState.allPacks.any { it.category == PackCategory.KnowledgeVault } || settingsState.vaultDocuments.isNotEmpty()) {
                    item { LocalLabel() }
                    items(settingsState.allPacks.filter { it.category == PackCategory.KnowledgeVault }, key = { localPackListKey(it.id) }) { pack ->
                        LocalPackCard(
                            pack = pack,
                            onDelete = { settingsViewModel.removePack(pack.id) },
                        )
                    }
                    items(settingsState.vaultDocuments, key = { it.id }) { doc ->
                        LocalDocumentCard(
                            title = doc.name,
                            subtitle = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(doc.importedAt)),
                            onDelete = { settingsViewModel.removeKnowledgeDocument(doc.id) },
                        )
                    }
                }
                if (filteredKnowledgePacks.isEmpty()) {
                    if (!catalogLoading) item { SectionEmptyState(query) }
                } else {
                    items(filteredKnowledgePacks, key = { storePackListKey(it.id) }) { pack ->
                        val action = settingsStorePackActionFor(pack)
                        StorePackCard(
                            pack = pack,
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
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = AppText,
        modifier = Modifier.semantics { heading() },
    )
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTitle("Map Source Selector")
            Text(
                text = "Choose a country, province, or state boundary overlay. The job appears under Generated Map Jobs for download.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppTextSecondary,
            )
            when {
                selector.loading -> AppLoadingState()

                selector.options.isEmpty() -> AppEmptyState(message = "No packages available")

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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTitle("Knowledge Source Selector")
            when {
                selector.loading -> AppLoadingState()

                selector.options.isEmpty() -> AppEmptyState(message = "No packages available")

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
    AppSection {
        AppRow(
            title = option.title,
            summary = "${option.groupLabel} | ${option.regionLabel}\n${option.formatSpec}",
            trailing = {
                AppButton(text = "Build Job", onClick = onClick, style = AppButtonStyle.Secondary)
            },
        )
    }
}

@Composable
private fun SettingsKnowledgeSourceOptionRow(
    option: KnowledgeVaultSourceOptionSummary,
    onClick: () -> Unit,
) {
    AppSection {
        AppRow(
            title = option.title,
            summary = "${option.groupLabel} | ${option.fileName}\n${option.sizeBytes.toReadableSize()}",
            trailing = {
                AppButton(text = "Download", onClick = onClick, style = AppButtonStyle.Secondary)
            },
        )
    }
}

@Composable
private fun SettingsUploadTargetRow(
    action: SettingsPackageUploadAction,
    onClick: () -> Unit,
) {
    AppSection {
        AppRow(
            title = action.type.label,
            summary = action.type.description,
            onClick = onClick,
            trailing = {
                Icon(
                    imageVector = uploadIconFor(action.type),
                    contentDescription = null,
                    tint = AppTextSecondary,
                )
            },
        )
    }
}

private fun uploadIconFor(type: PackUploadType): ImageVector = when (type) {
    PackUploadType.Llm -> Icons.Outlined.Memory
    PackUploadType.KnowledgeVault -> Icons.Outlined.Public
    PackUploadType.Maps -> Icons.Outlined.Map
}

@Composable
private fun SearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    onImport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppTextField(
            value = query,
            onValueChange = onQueryChange,
            label = "Search",
            placeholder = "Search models, maps, packs...",
            singleLine = true,
            modifier = Modifier.weight(1f),
            trailingIcon = if (query.isNotBlank()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = AppTextSecondary)
                    }
                }
            } else {
                null
            },
        )
        IconButton(onClick = onImport, modifier = Modifier.size(56.dp)) {
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = "Import local package",
                tint = AppAccent,
            )
        }
    }
}

@Composable
private fun PackageSectionHeader(
    title: String,
    subtitle: String,
    countLabel: String?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppText)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AppTextSecondary)
        }
        if (countLabel != null) {
            AppBadge(text = countLabel)
        }
    }
}

@Composable
private fun AgentMemoryCard(uiState: PacksUiState) {
    val profile = uiState.hardwareProfile
    AppSection {
        AppRow(
            title = "This device",
            summary = "Available RAM ${profile?.availableRamGb?.let { String.format(Locale.US, "%.1f GB", it) } ?: "--"}" +
                " | Free storage ${profile?.freeStorageGb?.let { String.format(Locale.US, "%.1f GB", it) } ?: "--"}",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                .height(4.dp)
                .background(AppRaised, MaterialTheme.shapes.small),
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
                    .background(AppAccent, MaterialTheme.shapes.small),
            )
        }
    }
}

@Composable
private fun LocalLabel() {
    Text(
        text = "On this device",
        style = MaterialTheme.typography.labelMedium,
        color = AppTextSecondary,
    )
}

@Composable
private fun DeleteButton(label: String, onDelete: () -> Unit) {
    IconButton(onClick = onDelete) {
        Icon(Icons.Outlined.Delete, contentDescription = label, tint = AppDanger)
    }
}

@Composable
private fun LocalPackCard(
    pack: PackSummary,
    onDelete: () -> Unit,
) {
    AppSection {
        AppRow(
            title = pack.title,
            summary = pack.sizeBytes.toReadableSize(),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppBadge(text = "Loaded")
                    DeleteButton(label = "Delete ${pack.title}", onDelete = onDelete)
                }
            },
        )
    }
}

@Composable
private fun LocalDocumentCard(
    title: String,
    subtitle: String,
    onDelete: () -> Unit,
) {
    AppSection {
        AppRow(
            title = title,
            summary = subtitle,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppBadge(text = "Loaded")
                    DeleteButton(label = "Delete $title", onDelete = onDelete)
                }
            },
        )
    }
}

@Composable
private fun PackTrailing(
    installed: Boolean,
    installedLabel: String,
    progress: Float?,
    actionText: String,
    onAction: () -> Unit,
) {
    when {
        installed -> AppBadge(text = installedLabel)
        progress != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (progress < 0f) {
                CircularProgressIndicator(color = AppAccent, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            } else {
                CircularProgressIndicator(
                    progress = { progress },
                    color = AppAccent,
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppTextSecondary,
                )
            }
        }
        else -> AppButton(text = actionText, onClick = onAction, style = AppButtonStyle.Secondary)
    }
}

@Composable
private fun RemoteModelCard(
    model: CompatibleModelSummary,
    progress: Float?,
    installed: Boolean,
    onDownload: () -> Unit,
) {
    val details = buildList {
        add(estimateParamsLabel(model.displayName))
        model.compatibleFiles.firstOrNull()?.quantization?.takeIf { it.isNotBlank() }?.let(::add)
        model.license.takeIf { it.isNotBlank() }?.let(::add)
        model.modality.label.takeIf { it.isNotBlank() }?.let(::add)
        model.compatibleFiles.firstOrNull()?.totalDownloadSizeBytes?.toReadableSize()?.let(::add)
    }.filter { it.isNotBlank() }
    AppSection {
        AppRow(
            title = model.displayName,
            summary = details.joinToString(" | "),
            trailing = {
                PackTrailing(
                    installed = installed,
                    installedLabel = "Installed",
                    progress = progress,
                    actionText = "Download",
                    onAction = onDownload,
                )
            },
        )
        if (model.fitTier == ModelFitTier.HeavySupported) {
            AppBadge(
                text = "Heavy hardware fit",
                tone = AppBadgeTone.Warning,
                modifier = Modifier.padding(start = 16.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun StorePackCard(
    pack: PackStoreSummary,
    installedLabel: String,
    actionText: String = "Download",
    progress: Float?,
    installed: Boolean,
    onDownload: () -> Unit,
) {
    val details = buildList {
        add(storePackSizeLaneLabel(pack))
        add(pack.title.substringBefore(" ").ifBlank { pack.category.name })
        add(pack.sizeBytes.toReadableSize())
        if (pack.category == PackCategory.Maps) add(settingsMapStorePackTypeLabel(pack))
    }
    AppSection {
        AppRow(
            title = pack.title,
            summary = details.joinToString(" | "),
            trailing = {
                PackTrailing(
                    installed = installed,
                    installedLabel = installedLabel,
                    progress = progress,
                    actionText = actionText,
                    onAction = onDownload,
                )
            },
        )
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
    AppSection {
        AppRow(
            title = job.title,
            summary = "${job.providerLabel}\n${job.formatSpec}",
            trailing = {
                PackTrailing(
                    installed = installed,
                    installedLabel = "Installed",
                    progress = if (downloading || progress != null) progress ?: 0f else null,
                    actionText = "Download",
                    onAction = onDownload,
                )
            },
        )
        if (!installed && !downloading) {
            AppButton(
                text = "Dismiss Job",
                onClick = onDismiss,
                style = AppButtonStyle.Text,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun SectionEmptyState(query: String) {
    AppEmptyState(message = if (query.isBlank()) "No packages available" else "Nothing matches your search.")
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

internal fun estimateParamsLabel(fileName: String): String {
    val normalized = fileName.lowercase()
    val match = Regex("""(\d+(?:\.\d+)?)\s*b""").find(normalized)
    return match?.groupValues?.getOrNull(1)?.let { value ->
        val numeric = value.toDoubleOrNull()
        when {
            numeric == null -> ""
            numeric % 1.0 == 0.0 -> "${numeric.toInt()}B"
            else -> "${value}B"
        }
    }.orEmpty()
}

internal fun storePackSizeLaneLabel(pack: PackStoreSummary): String {
    val normalized = buildString {
        append(pack.title.lowercase())
        append(' ')
        append(pack.fileName.lowercase())
        append(' ')
        append(pack.tags.joinToString(" ").lowercase())
    }
    return when {
        "nano" in normalized || pack.sizeBytes in 1L..900_000_000L -> "Nano"
        "mini" in normalized || pack.sizeBytes in 900_000_001L..2_200_000_000L -> "Mini"
        "small" in normalized || pack.sizeBytes in 2_200_000_001L..4_500_000_000L -> "Small"
        else -> "Expanded"
    }
}
