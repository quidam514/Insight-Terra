@file:Suppress("MatchingDeclarationName")

package com.vasyl.survivalai.app.home

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.toLocationSnapshotOrNull
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.ChatEntryAction
import com.vasyl.survivalai.core.data.repository.ChatEntryRequestRepository
import com.vasyl.survivalai.core.data.repository.ChatRepository
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.MapsRepository
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.data.repository.VaultRepository
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.llm.ModelPreflightService
import com.vasyl.survivalai.core.storage.StorageMonitor
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppBanner
import com.vasyl.survivalai.core.ui.components.AppContentColumn
import com.vasyl.survivalai.core.ui.components.AppErrorState
import com.vasyl.survivalai.core.ui.components.AppLoadingState
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppTheme
import com.vasyl.survivalai.feature.maps.OfflineGpsTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val UI_STATE_STOP_TIMEOUT_MILLIS = 5_000L
private const val STATUS_MESSAGE_VISIBLE_MILLIS = 3_500L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val chatEntryRequestRepository: ChatEntryRequestRepository,
    private val chatRepository: ChatRepository,
    private val agentRepository: AgentRepository,
    private val vaultRepository: VaultRepository,
    private val packsRepository: PacksRepository,
    private val mapPackLifecycleManager: MapPackLifecycleManager,
    private val mapsRepository: MapsRepository,
    private val gpsTracker: OfflineGpsTracker,
    private val storageMonitor: StorageMonitor,
    private val modelPreflightService: ModelPreflightService,
) : ViewModel() {
    /** Null until the first storage reading, so Home waits for it instead of guessing. */
    private val storage = MutableStateFlow<Pair<Long?, Long?>?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val loadAttempt = MutableStateFlow(0)

    private data class CatalogContent(
        val mapCatalog: OfflineMapCatalogState,
        val knowledgePacks: List<PackSummary>,
        val vaultDocuments: List<VaultDocumentEntity>,
        val sessions: List<ChatSessionHistoryItem>,
    )

    /**
     * Cold flow built from real sources only. There are no initial values here: it emits once every
     * data source has produced something, so default values can never reach the screen as content.
     * Battery, clock and GPS are not part of it.
     */
    private fun contentFlow(): Flow<HomeUiState> {
        val model = agentRepository.observeActiveAgent().transformLatest { activeAgent ->
            if (activeAgent == null) {
                emit(HomeModelSnapshot(summary = "No AI model selected."))
                return@transformLatest
            }
            val base = HomeModelSnapshot(
                agentName = activeAgent.name,
                packFileName = activeAgent.packFileName,
                supportModelName = activeAgent.supportModelFileName.ifBlank { activeAgent.supportModelName },
                supportsVision = activeAgent.supportsVision,
            )
            // Show everything else straight away; the model item stays pending until the check ends.
            emit(base.copy(checking = true))
            val report = try {
                modelPreflightService.inspect(
                    modelPath = activeAgent.packLocalPath,
                    modelFileName = activeAgent.packFileName,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            emit(base.copy(ready = report?.ready == true, summary = report?.summary.orEmpty()))
        }
        val catalog = combine(
            mapPackLifecycleManager.observeCatalogState(),
            packsRepository.observeKnowledgeVaultPacks(),
            vaultRepository.observeDocuments(),
            chatRepository.observeSessions(),
        ) { mapCatalog, knowledgePacks, vaultDocuments, sessions ->
            CatalogContent(mapCatalog, knowledgePacks, vaultDocuments, sessions)
        }
        return combine(
            catalog,
            model,
            storage.filterNotNull(),
            statusMessage,
            gpsTracker.telemetry,
        ) { content, modelSnapshot, storageReading, transientStatus, telemetry ->
            buildHomeUiState(
                HomeSnapshot(
                    nowMillis = System.currentTimeMillis(),
                    telemetry = telemetry,
                    currentLocation = resolveCurrentLocation(telemetry),
                    model = modelSnapshot,
                    mapCatalog = content.mapCatalog,
                    knowledgePackCount = content.knowledgePacks.size,
                    vaultDocumentCount = content.vaultDocuments.size,
                    sessions = content.sessions,
                    freeStorageBytes = storageReading.first,
                    totalStorageBytes = storageReading.second,
                    statusMessage = transientStatus,
                ),
            )
        }
    }

    /** Last good content, kept across resubscribes so returning to Home never flashes a spinner. */
    private var lastReady: HomeUiState? = null

    val uiState: StateFlow<HomeUiState> = loadAttempt
        .flatMapLatest { homeLoadFlow(contentFlow(), previous = lastReady) }
        .onEach { if (it.contentState == HomeContentState.Ready) lastReady = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(UI_STATE_STOP_TIMEOUT_MILLIS), HomeUiState())

    init {
        refreshStorageTelemetry()
    }

    fun onScreenStart() {
        gpsTracker.startTracking()
        refreshStorageTelemetry()
    }

    fun onScreenStop() {
        gpsTracker.stopTracking()
    }

    /** Starts the load again from the sources, showing the loading state until real data arrives. */
    fun retry() {
        lastReady = null
        refreshStorageTelemetry()
        loadAttempt.update { it + 1 }
    }

    fun queueChatEntry(action: ChatEntryAction) {
        chatEntryRequestRepository.request(action)
    }

    fun saveCurrentLocation() {
        viewModelScope.launch {
            val snapshot = gpsTracker.currentSnapshotOrLastKnown()
            if (snapshot == null) {
                statusMessage.value = null
                return@launch
            }
            val title = "Pinned ${formatHomeTime(System.currentTimeMillis())}"
            mapsRepository.saveLocation(
                title = title,
                note = "Saved from Home.",
                snapshot = snapshot,
            )
            statusMessage.value = "$title saved"
        }
    }

    fun dismissStatusMessage() {
        statusMessage.value = null
    }

    private fun refreshStorageTelemetry() {
        viewModelScope.launch {
            val reading = try {
                withContext(Dispatchers.IO) {
                    storageMonitor.availableAppBytes() to storageMonitor.totalAppBytes()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null to null
            }
            storage.value = reading
        }
    }

    private fun resolveCurrentLocation(telemetry: GpsTelemetry): LocationSnapshot? =
        telemetry.toLocationSnapshotOrNull() ?: gpsTracker.currentSnapshotOrLastKnown()
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onOpenChat: () -> Unit = {},
    onOpenMaps: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenCatalog: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                viewModel.onScreenStart()
            }

            override fun onStop(owner: LifecycleOwner) {
                viewModel.onScreenStop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onScreenStop()
        }
    }

    LaunchedEffect(uiState.location.message) {
        if (uiState.location.message != null) {
            delay(STATUS_MESSAGE_VISIBLE_MILLIS)
            viewModel.dismissStatusMessage()
        }
    }

    HomeScreenContent(
        uiState = uiState,
        onRetry = viewModel::retry,
        onAction = { action ->
            when (action) {
                HomeAction.OpenMaps -> onOpenMaps()
                HomeAction.OpenVault -> {
                    viewModel.queueChatEntry(ChatEntryAction.AttachFiles)
                    onOpenChat()
                }

                HomeAction.OpenLibrary -> onOpenLibrary()
                HomeAction.OpenCatalog -> onOpenCatalog()
                HomeAction.OpenSettings -> onOpenSettings()
                HomeAction.ResumeChat -> onOpenChat()
                HomeAction.SaveLocation -> viewModel.saveCurrentLocation()
            }
        },
    )
}

@Composable
internal fun HomeScreenContent(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
    onRetry: () -> Unit = {},
) {
    AppContentColumn {
        when (uiState.contentState) {
            HomeContentState.Loading -> item(key = "loading") {
                AppLoadingState(modifier = Modifier.testTag("home_loading"))
            }

            HomeContentState.Failed -> item(key = "failed") {
                AppErrorState(
                    message = "Home could not load your setup.",
                    onRetry = onRetry,
                    modifier = Modifier.testTag("home_error"),
                )
            }

            HomeContentState.Ready -> readyContent(uiState, onAction)
        }
    }
}

private fun LazyListScope.readyContent(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
) {
    uiState.attention?.let { attention ->
        item(key = "attention") {
            AppBanner(
                text = attention.text,
                tone = if (uiState.readinessSummary.status == ReadinessStatus.MISSING) {
                    AppBadgeTone.Danger
                } else {
                    AppBadgeTone.Warning
                },
                actionLabel = attention.actionLabel,
                onAction = { onAction(attention.action) },
                modifier = Modifier.testTag("home_attention"),
            )
        }
    }

    item(key = "continue") {
        val title = uiState.activeMapName ?: uiState.recentSession?.label ?: "Add offline content"
        val summary = when {
            uiState.activeMapName != null -> "Continue with your offline map"
            uiState.recentSession != null -> "Continue your latest chat"
            else -> "Downloads and maps you add will appear here"
        }
        val action = when {
            uiState.activeMapName != null -> HomeAction.OpenMaps
            uiState.recentSession != null -> HomeAction.ResumeChat
            else -> HomeAction.OpenCatalog
        }
        AppSection(title = "Continue") {
            AppRow(
                title = title,
                summary = summary,
                onClick = { onAction(action) },
                modifier = Modifier.testTag("home_continue"),
            )
        }
    }

    item(key = "browse") {
        AppSection {
            AppRow(
                title = "Library",
                summary = if (uiState.libraryPackCount > 0) {
                    "${uiState.libraryPackCount} ${if (uiState.libraryPackCount == 1) "pack" else "packs"} installed"
                } else {
                    "No packages installed yet"
                },
                onClick = { onAction(HomeAction.OpenLibrary) },
                modifier = Modifier.testTag("home_chip_OpenLibrary"),
            )
            RowDivider()
            AppRow(
                title = "Store",
                summary = "Find maps, models and knowledge packs",
                onClick = { onAction(HomeAction.OpenCatalog) },
                modifier = Modifier.testTag("home_chip_OpenCatalog"),
            )
        }
    }

    item(key = "readiness") {
        AppSection(title = "Setup status") {
            uiState.fieldReadinessItems.forEachIndexed { index, item ->
                if (index > 0) RowDivider()
                AppRow(
                    title = item.label,
                    summary = item.detail,
                    onClick = { onAction(item.action) },
                    modifier = Modifier.testTag("home_readiness_${item.id}"),
                    trailing = {
                        AppBadge(text = statusLabel(item.status), tone = statusTone(item.status))
                    },
                )
            }
        }
    }

    if (uiState.recentSession != null && uiState.activeMapName != null) {
        item(key = "recent") {
            AppSection(title = "Recent chat") {
                AppRow(
                    title = uiState.recentSession.label,
                    summary = "Open this conversation",
                    onClick = { onAction(HomeAction.ResumeChat) },
                    modifier = Modifier.testTag("home_recent_chat"),
                )
            }
        }
    }

    // Saving the current position is a feature of Home, so it stays reachable as a plain row.
    item(key = "save_location") {
        val location = uiState.location
        AppSection {
            AppRow(
                title = "Save current location",
                summary = location.message
                    ?: location.coordinateLabel
                    ?: "Location is not available yet",
                onClick = if (location.saveEnabled) {
                    { onAction(HomeAction.SaveLocation) }
                } else {
                    null
                },
                modifier = Modifier.testTag("home_save_location"),
            )
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = AppBorder)
}

private fun statusLabel(status: ReadinessStatus): String = when (status) {
    ReadinessStatus.MISSING -> "Missing"
    ReadinessStatus.PARTIAL -> "Partial"
    ReadinessStatus.READY -> "Ready"
    ReadinessStatus.NEEDS_SETUP -> "Needs setup"
    ReadinessStatus.CHECKING -> "Checking"
}

private fun statusTone(status: ReadinessStatus): AppBadgeTone = when (status) {
    ReadinessStatus.MISSING -> AppBadgeTone.Danger
    ReadinessStatus.PARTIAL,
    ReadinessStatus.NEEDS_SETUP,
    -> AppBadgeTone.Warning

    ReadinessStatus.READY,
    ReadinessStatus.CHECKING,
    -> AppBadgeTone.Neutral
}

@Preview(showBackground = true, backgroundColor = 0xFF121315)
@Composable
@Suppress("UnusedPrivateMember")
private fun HomeScreenReadyPreview() {
    AppTheme {
        HomeScreenContent(uiState = previewReadyHomeState(), onAction = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121315)
@Composable
@Suppress("UnusedPrivateMember")
private fun HomeScreenSetupPreview() {
    AppTheme {
        HomeScreenContent(uiState = buildHomeUiState(HomeSnapshot(nowMillis = 1_777_777_700_000L)), onAction = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121315)
@Composable
@Suppress("UnusedPrivateMember")
private fun HomeScreenLoadingPreview() {
    AppTheme {
        HomeScreenContent(uiState = HomeUiState(), onAction = {})
    }
}

private fun previewReadyHomeState(): HomeUiState = buildHomeUiState(
    HomeSnapshot(
        nowMillis = 1_777_777_700_000L,
        telemetry = GpsTelemetry(
            permissionGranted = true,
            precisePermissionGranted = true,
            providerEnabled = true,
            trackingActive = true,
            latitude = 45.5017,
            longitude = -73.5673,
            accuracyMeters = 8f,
            lastFixEpochMillis = 1_777_777_690_000L,
        ),
        currentLocation = LocationSnapshot(
            latitude = 45.5017,
            longitude = -73.5673,
            accuracyMeters = 8f,
            capturedAtEpochMillis = 1_777_777_690_000L,
        ),
        model = HomeModelSnapshot(
            agentName = "INSIGHT TERRA",
            packFileName = "Insight_Terra_Companion_Q4.gguf",
            ready = true,
            summary = "Local runtime available.",
        ),
        mapCatalog = OfflineMapCatalogState(activePackId = "ontario", packs = emptyList()),
        knowledgePackCount = 2,
        vaultDocumentCount = 5,
        sessions = listOf(
            ChatSessionHistoryItem(
                id = 336L,
                title = "Northern route check",
                createdAt = 1_777_777_000_000L,
                updatedAt = 1_777_777_640_000L,
                lastMessagePreview = "Summarize weather and terrain risks.",
                lastMessageTimestamp = 1_777_777_640_000L,
                messageCount = 18,
            ),
        ),
        freeStorageBytes = 12_000_000_000L,
        totalStorageBytes = 24_000_000_000L,
    ),
)
