@file:Suppress("MagicNumber")

package com.vasyl.survivalai.app.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubble
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PlantAssetStatus
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.toLocationSnapshotOrNull
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity
import com.vasyl.survivalai.core.data.plant.PlantIdAssetManager
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.ChatEntryAction
import com.vasyl.survivalai.core.data.repository.ChatEntryRequestRepository
import com.vasyl.survivalai.core.data.repository.ChatRepository
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.MapsRepository
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.data.repository.VaultRepository
import com.vasyl.survivalai.core.llm.ModelPreflightService
import com.vasyl.survivalai.core.storage.StorageMonitor
import com.vasyl.survivalai.core.ui.components.TerraScreenBackground
import com.vasyl.survivalai.core.ui.theme.AccentAmber
import com.vasyl.survivalai.core.ui.theme.AccentGreen
import com.vasyl.survivalai.core.ui.theme.AccentRed
import com.vasyl.survivalai.core.ui.theme.AccentTeal
import com.vasyl.survivalai.core.ui.theme.BgCardAccent
import com.vasyl.survivalai.core.ui.theme.BorderSubtle
import com.vasyl.survivalai.core.ui.theme.DmMonoFamily
import com.vasyl.survivalai.core.ui.theme.OutfitFamily
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraAccentRing
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraBorderSubtle
import com.vasyl.survivalai.core.ui.theme.TerraDangerDim
import com.vasyl.survivalai.core.ui.theme.TerraDangerRing
import com.vasyl.survivalai.core.ui.theme.TerraInfo
import com.vasyl.survivalai.core.ui.theme.TerraInfoDim
import com.vasyl.survivalai.core.ui.theme.TerraInfoRing
import com.vasyl.survivalai.core.ui.theme.TerraOnAccent
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraWarnDim
import com.vasyl.survivalai.core.ui.theme.TerraWarnRing
import com.vasyl.survivalai.core.ui.theme.TextMuted
import com.vasyl.survivalai.core.ui.theme.TextPrimary
import com.vasyl.survivalai.core.ui.theme.TextSecondary
import com.vasyl.survivalai.core.ui.theme.AppTheme
import com.vasyl.survivalai.feature.maps.OfflineGpsTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val HomeSurface = TerraSurface
private val HomeSurfaceElevated = TerraSurface2
private val HomeBackground = TerraBase
private val HomeHeaderSurface = TerraSurface
private val HomeTeal = AccentTeal
private val HomeAmberBg = TerraWarnDim
private val HomeAmberText = AccentAmber
private val HomeGreenBg = TerraAccentDim
private val HomeGreenText = AccentTeal
private val HomeNeutralChip = TerraInfoDim
private val HomeDivider = TerraBorderSubtle
private val HomeBorder = TerraBorder
private val HomeSecondaryBorder = TerraBorder
private val PillChipStyle = CompactChipStyle(
    cornerRadius = 99.dp,
    horizontalPadding = 10.dp,
    verticalPadding = 5.dp,
)

@Singleton
class BatteryStatusMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    internal fun observeBattery(): Flow<HomeBatterySnapshot> = callbackFlow {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        trySend(resolveBatterySnapshot(context.registerReceiver(null, filter)))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                trySend(resolveBatterySnapshot(intent))
            }
        }
        context.registerReceiver(receiver, filter)
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    private fun resolveBatterySnapshot(intent: Intent?): HomeBatterySnapshot {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        if (level < 0 || scale <= 0) {
            return HomeBatterySnapshot()
        }
        val percent = ((level / scale.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return HomeBatterySnapshot(
            levelPercent = percent,
            charging = charging,
            available = true,
        )
    }
}

private fun thirtySecondTickerFlow(): Flow<Long> = flow {
    while (true) {
        val now = System.currentTimeMillis()
        emit(now)
        val nextDelayMillis = 30_000L - (now % 30_000L)
        delay(nextDelayMillis.coerceAtLeast(500L))
    }
}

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
    private val preferencesRepository: AppPreferencesRepository,
    private val gpsTracker: OfflineGpsTracker,
    private val plantIdAssetManager: PlantIdAssetManager,
    private val batteryStatusMonitor: BatteryStatusMonitor,
    private val storageMonitor: StorageMonitor,
    private val modelPreflightService: ModelPreflightService,
) : ViewModel() {
    private val storageAvailableBytes = MutableStateFlow<Long?>(null)
    private val storageTotalBytes = MutableStateFlow<Long?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    private data class DashboardContentState(
        val mapCatalog: OfflineMapCatalogState,
        val installedPacks: List<PackSummary>,
        val knowledgePacks: List<PackSummary>,
        val vaultDocuments: List<VaultDocumentEntity>,
        val sessions: List<ChatSessionHistoryItem>,
        val savedLocations: List<SavedLocationSummary>,
        val plantAssetStatus: PlantAssetStatus,
        val preferences: AppPreferences,
        val freeStorageBytes: Long?,
        val totalStorageBytes: Long?,
        val transientStatus: String?,
    )

    private data class CatalogState(
        val mapCatalog: OfflineMapCatalogState,
        val installedPacks: List<PackSummary>,
        val knowledgePacks: List<PackSummary>,
        val vaultDocuments: List<VaultDocumentEntity>,
        val sessions: List<ChatSessionHistoryItem>,
    )

    private data class DeviceContextState(
        val savedLocations: List<SavedLocationSummary>,
        val plantAssetStatus: PlantAssetStatus,
        val preferences: AppPreferences,
        val freeStorageBytes: Long?,
        val totalStorageBytes: Long?,
        val transientStatus: String?,
    )

    private val nowMillis = thirtySecondTickerFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    private val batteryEvents = batteryStatusMonitor.observeBattery()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val battery = batteryEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeBatterySnapshot())

    private val batterySparkline = batteryEvents
        .runningFold(emptyList<Int>()) { history, snapshot ->
            val level = snapshot.levelPercent ?: return@runningFold history
            (history + level).takeLast(6)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val batteryState = combine(
        battery,
        batterySparkline,
    ) { snapshot, sparkline ->
        snapshot to sparkline
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HomeBatterySnapshot() to emptyList(),
    )

    private val storageState = combine(
        storageAvailableBytes,
        storageTotalBytes,
    ) { free, total ->
        free to total
    }

    private val modelRuntimeState = agentRepository.observeActiveAgent()
        .transformLatest { activeAgent ->
            if (activeAgent == null) {
                emit(
                    HomeModelSnapshot(
                        summary = "No AI model selected.",
                    ),
                )
                return@transformLatest
            }

            val report = modelPreflightService.inspect(
                modelPath = activeAgent.packLocalPath,
                modelFileName = activeAgent.packFileName,
            )
            emit(
                HomeModelSnapshot(
                    agentName = activeAgent.name,
                    packFileName = activeAgent.packFileName,
                    supportModelName = activeAgent.supportModelFileName.ifBlank { activeAgent.supportModelName },
                    supportsVision = activeAgent.supportsVision,
                    ready = report.ready,
                    summary = report.summary,
                    checking = false,
                ),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeModelSnapshot())

    private val catalogState = combine(
        mapPackLifecycleManager.observeCatalogState(),
        packsRepository.observePacks(),
        packsRepository.observeKnowledgeVaultPacks(),
        vaultRepository.observeDocuments(),
        chatRepository.observeSessions(),
    ) { mapCatalog,
        installedPacks,
        knowledgePacks,
        vaultDocuments,
        sessions,
        ->
        CatalogState(
            mapCatalog = mapCatalog,
            installedPacks = installedPacks,
            knowledgePacks = knowledgePacks,
            vaultDocuments = vaultDocuments,
            sessions = sessions,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CatalogState(
            mapCatalog = OfflineMapCatalogState(),
            installedPacks = emptyList(),
            knowledgePacks = emptyList(),
            vaultDocuments = emptyList(),
            sessions = emptyList(),
        ),
    )

    private val deviceContextState = combine(
        mapsRepository.observeSavedLocations(),
        plantIdAssetManager.observeStatus(),
        preferencesRepository.observePreferences(),
        storageState,
        statusMessage,
    ) { savedLocations,
        plantAssetStatus,
        preferences,
        storage,
        transientStatus,
        ->
        DeviceContextState(
            savedLocations = savedLocations,
            plantAssetStatus = plantAssetStatus,
            preferences = preferences,
            freeStorageBytes = storage.first,
            totalStorageBytes = storage.second,
            transientStatus = transientStatus,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DeviceContextState(
            savedLocations = emptyList(),
            plantAssetStatus = PlantAssetStatus(
                enabled = false,
                toolEnabled = false,
                installState = com.vasyl.survivalai.core.common.model.PlantAssetInstallState.NotInstalled,
                assetVersion = "",
                checksum = "",
                sourceChannel = "",
                installedAt = null,
                lastVerifiedAt = null,
            ),
            preferences = AppPreferences(),
            freeStorageBytes = null,
            totalStorageBytes = null,
            transientStatus = null,
        ),
    )

    private val dashboardContentState = combine(
        catalogState,
        deviceContextState,
    ) { catalog, device ->
        DashboardContentState(
            mapCatalog = catalog.mapCatalog,
            installedPacks = catalog.installedPacks,
            knowledgePacks = catalog.knowledgePacks,
            vaultDocuments = catalog.vaultDocuments,
            sessions = catalog.sessions,
            savedLocations = device.savedLocations,
            plantAssetStatus = device.plantAssetStatus,
            preferences = device.preferences,
            freeStorageBytes = device.freeStorageBytes,
            totalStorageBytes = device.totalStorageBytes,
            transientStatus = device.transientStatus,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DashboardContentState(
            mapCatalog = OfflineMapCatalogState(),
            installedPacks = emptyList(),
            knowledgePacks = emptyList(),
            vaultDocuments = emptyList(),
            sessions = emptyList(),
            savedLocations = emptyList(),
            plantAssetStatus = PlantAssetStatus(
                enabled = false,
                toolEnabled = false,
                installState = com.vasyl.survivalai.core.common.model.PlantAssetInstallState.NotInstalled,
                assetVersion = "",
                checksum = "",
                sourceChannel = "",
                installedAt = null,
                lastVerifiedAt = null,
            ),
            preferences = AppPreferences(),
            freeStorageBytes = null,
            totalStorageBytes = null,
            transientStatus = null,
        ),
    )

    val uiState: StateFlow<HomeUiState> = combine(
        nowMillis,
        batteryState,
        gpsTracker.telemetry,
        modelRuntimeState,
        dashboardContentState,
    ) { now, batteryStateValue, telemetry, model, content ->
        val (batterySnapshot, sparkline) = batteryStateValue
        buildHomeUiState(
            HomeSnapshot(
                nowMillis = now,
                elapsedRealtimeMillis = SystemClock.elapsedRealtime(),
                battery = batterySnapshot,
                batterySparkline = sparkline,
                telemetry = telemetry,
                currentLocation = resolveCurrentLocation(telemetry),
                model = model,
                mapCatalog = content.mapCatalog,
                knowledgePackCount = content.knowledgePacks.size,
                latestKnowledgePackTitle = content.knowledgePacks.firstOrNull()?.title,
                installedPackCount = content.installedPacks.size,
                vaultDocumentCount = content.vaultDocuments.size,
                latestVaultDocumentName = content.vaultDocuments.firstOrNull()?.name,
                sessions = content.sessions,
                savedLocations = content.savedLocations,
                plantAssetStatus = content.plantAssetStatus,
                visionSupportConfigured = model.supportsVision || content.preferences.selectedVisionSupportPackId.isNotBlank(),
                visionSupportName = model.supportModelName,
                freeStorageBytes = content.freeStorageBytes,
                totalStorageBytes = content.totalStorageBytes,
                statusMessage = content.transientStatus,
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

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
                note = "Saved from Home dashboard.",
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
            val telemetry = withContext(Dispatchers.IO) {
                storageMonitor.availableAppBytes() to storageMonitor.totalAppBytes()
            }
            storageAvailableBytes.value = telemetry.first
            storageTotalBytes.value = telemetry.second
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
            delay(3_500L)
            viewModel.dismissStatusMessage()
        }
    }

    HomeScreenContent(
        uiState = uiState,
        onAction = { action ->
            when (action) {
                HomeAction.NewChat -> {
                    viewModel.queueChatEntry(ChatEntryAction.NewSession)
                    onOpenChat()
                }

                HomeAction.OpenMaps -> onOpenMaps()
                HomeAction.OpenMyFiles,
                HomeAction.OpenVault,
                -> {
                    viewModel.queueChatEntry(ChatEntryAction.AttachFiles)
                    onOpenChat()
                }

                HomeAction.ScanIdentify -> {
                    viewModel.queueChatEntry(ChatEntryAction.AttachImages)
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
) {
    val sections = remember(
        uiState.agentSetupRequired,
        uiState.activeMapName,
        uiState.recentSession,
        uiState.quickActions,
    ) {
        buildList {
            add(HomeSection.Status)
            add(HomeSection.Continue)
            if (uiState.quickActions.isNotEmpty()) {
                add(HomeSection.QuickActions)
            }
            add(HomeSection.Assistant)
            add(HomeSection.Readiness)
            if (uiState.recentSession != null && uiState.activeMapName != null) {
                add(HomeSection.RecentActivity)
            }
        }
    }

    TerraScreenBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = sections, key = { it.name }) { section ->
                val index = sections.indexOf(section)
                AnimatedSection(index = index) {
                    when (section) {
                        HomeSection.Status -> StatusBarCard(uiState = uiState)
                        HomeSection.Continue -> ContinueContextCard(uiState = uiState, onAction = onAction)
                        HomeSection.QuickActions -> QuickActionsCard(
                            actions = uiState.quickActions,
                            onAction = onAction,
                        )
                        HomeSection.Assistant -> AssistantStatusCard(uiState = uiState, onAction = onAction)
                        HomeSection.Readiness -> AppReadinessCard(uiState = uiState, onAction = onAction)
                        HomeSection.RecentActivity -> RecentActivityCard(
                            session = uiState.recentSession,
                            onAction = onAction,
                        )
                    }
                }
            }
        }
    }
}

private enum class HomeSection {
    Status,
    Continue,
    QuickActions,
    Assistant,
    Readiness,
    RecentActivity,
}

@Composable
private fun AnimatedSection(
    index: Int,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 40L)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = LinearOutSlowInEasing),
        label = "home_section_alpha_$index",
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 12.dp,
        animationSpec = tween(durationMillis = 160, easing = LinearOutSlowInEasing),
        label = "home_section_offset_$index",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .offset(y = offsetY),
    ) {
        content()
    }
}

@Composable
private fun DashboardCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = HomeSurface,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    accentStrip: Boolean = false,
    glossy: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (glossy) {
                        Brush.linearGradient(
                            colors = listOf(Color(0xC21E2632), Color(0xC2141A24)),
                        )
                    } else {
                        Brush.linearGradient(listOf(backgroundColor, backgroundColor))
                    },
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        if (glossy) {
                            listOf(Color(0x24FFFFFF), Color(0x08FFFFFF), TerraAccentRing.copy(alpha = 0.25f))
                        } else {
                            listOf(HomeBorder, HomeBorder)
                        },
                    ),
                    shape = RoundedCornerShape(16.dp),
                ),
        ) {
            if (glossy) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x20FFFFFF), Color.Transparent),
                            ),
                        ),
                )
            }
            if (accentStrip) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(HomeTeal),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun StatusBarCard(uiState: HomeUiState) {
    val batteryColor = batteryToneColor(uiState.batteryPct)
    val gpsColors = pillColorsForTone(uiState.gpsState.lockTone)
    val coordinateLines = remember(uiState.gpsState.latitude, uiState.gpsState.longitude) {
        formatSummaryCoordinateLines(uiState.gpsState.latitude, uiState.gpsState.longitude)
    }
    DashboardCard(
        modifier = Modifier
            .heightIn(min = 132.dp)
            .testTag("home_dashboard_header"),
        backgroundColor = HomeHeaderSurface,
        contentPadding = PaddingValues(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 12.dp),
        glossy = true,
    ) {
        val setupRequired = uiState.readinessSummary.status == ReadinessStatus.MISSING || uiState.agentSetupRequired
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "INSIGHT TERRA",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = OutfitFamily,
                    maxLines = 1,
                )
                Text(
                    text = "Dashboard",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = OutfitFamily,
                    maxLines = 1,
                )
            }
            CompactChip(
                text = if (setupRequired) "Needs setup" else "READY",
                background = if (setupRequired) HomeAmberBg else HomeGreenBg,
                contentColor = if (setupRequired) HomeAmberText else HomeGreenText,
                style = PillChipStyle.copy(
                    fontSize = 9.sp,
                    horizontalPadding = 10.dp,
                    verticalPadding = 4.dp,
                    borderColor = if (setupRequired) TerraWarnRing else TerraAccentRing,
                ),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = uiState.time,
                    color = TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = DmMonoFamily,
                )
                Text(
                    text = uiState.uptimeFormatted,
                    color = TextMuted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Normal,
                    fontFamily = DmMonoFamily,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(1.dp)
                        .background(HomeDivider),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactChip(
                        text = uiState.gpsState.lockLabel,
                        background = gpsColors.background,
                        contentColor = gpsColors.content,
                        style = PillChipStyle.copy(
                            fontSize = 8.sp,
                            horizontalPadding = 8.dp,
                            verticalPadding = 3.dp,
                            borderColor = gpsColors.border,
                        ),
                    )
                    Text(
                        text = "${coordinateLines.first}  ${coordinateLines.second}",
                        color = HomeTeal,
                        fontSize = 10.sp,
                        fontFamily = DmMonoFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = uiState.gpsState.fixAgeLabel,
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontFamily = DmMonoFamily,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier.widthIn(min = 54.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BatteryIcon(levelPercent = uiState.batteryPct, color = batteryColor)
                    Text(
                        text = "${uiState.batteryPct}%",
                        color = batteryColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = DmMonoFamily,
                    )
                }
                StorageMiniBar(
                    usedRatio = uiState.batteryPct / 100f,
                    modifier = Modifier.width(36.dp),
                    fillColorOverride = batteryColor,
                )
                SignalBarsIcon(
                    bars = uiState.gpsState.bars,
                    color = gpsColors.content,
                )
                Text(
                    text = "GPS",
                    color = TextMuted,
                    fontSize = 7.sp,
                    fontFamily = DmMonoFamily,
                )
            }
        }
    }
}

@Composable
private fun QuickActionsCard(
    actions: List<QuickActionChip>,
    onAction: (HomeAction) -> Unit,
) {
    DashboardCard(
        backgroundColor = HomeSurface,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions.forEach { action ->
                QuickActionButton(
                    action = action,
                    onClick = { onAction(action.action) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    action: QuickActionChip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = if (action.active) {
        pillColorsForTone(HomeTone.Ready)
    } else {
        PillColors(HomeNeutralChip, TerraInfoRing, TextSecondary)
    }
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("home_chip_${action.action.name}"),
        color = colors.background,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = iconForGlyph(action.icon),
                contentDescription = null,
                tint = colors.content,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = action.label,
                color = colors.content,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = OutfitFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AssistantStatusCard(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
) {
    val summary = when {
        uiState.agentSetupRequired -> "Needs setup"
        uiState.agentSummary.isNullOrBlank() -> "Ready"
        else -> uiState.agentSummary
    }
    val modelDisplay = uiState.agentModel ?: "Model not selected"
    DashboardCard(
        modifier = Modifier.heightIn(min = 120.dp),
        backgroundColor = HomeSurface,
        contentPadding = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(HomeTeal.copy(alpha = 0.72f)),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(0.6f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Assistant",
                        color = TextMuted,
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = OutfitFamily,
                    )
                    CompactChip(
                        icon = if (uiState.agentSetupRequired) {
                            HomeGlyph.Warning
                        } else {
                            HomeGlyph.Robot
                        },
                        text = summary,
                        background = if (uiState.agentSetupRequired) HomeAmberBg else HomeGreenBg,
                        contentColor = if (uiState.agentSetupRequired) HomeAmberText else HomeGreenText,
                        style = PillChipStyle.copy(
                            fontSize = 9.sp,
                            verticalPadding = 3.dp,
                            borderColor = if (uiState.agentSetupRequired) TerraWarnRing else TerraAccentRing,
                        ),
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AgentInfoLine(
                            label = "Name",
                            value = uiState.agentName ?: "Assistant",
                        )
                        AgentInfoLine(
                            label = "Model",
                            value = modelDisplay,
                            valueFont = DmMonoFamily,
                            valueSize = 10.sp,
                        )
                    }

                    CompactGhostButton(
                        text = if (uiState.agentSetupRequired) "Open setup" else "View details",
                        onClick = { onAction(HomeAction.OpenSettings) },
                        style = CompactGhostButtonStyle(
                            fontSize = 11.sp,
                            height = 32.dp,
                            cornerRadius = 10.dp,
                            borderColor = HomeTeal.copy(alpha = 0.65f),
                            contentColor = HomeTeal,
                            iconTint = HomeTeal,
                        ),
                        icon = Icons.Outlined.Visibility,
                    )
                }

                Column(
                    modifier = Modifier.weight(0.4f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularReadinessView(
                        percent = uiState.fieldReadinessPct,
                        modifier = Modifier.size(78.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AgentInfoLine(
    label: String,
    value: String,
    valueFont: FontFamily = OutfitFamily,
    valueSize: androidx.compose.ui.unit.TextUnit = 12.sp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(HomeSurfaceElevated.copy(alpha = 0.52f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 8.sp,
            fontFamily = OutfitFamily,
            maxLines = 1,
        )
        Text(
            text = value,
            color = TextPrimary,
            fontSize = valueSize,
            fontWeight = FontWeight.Medium,
            fontFamily = valueFont,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AppReadinessCard(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
) {
    DashboardCard(
        modifier = Modifier.heightIn(min = 200.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "App readiness",
                color = TextMuted,
                fontSize = 8.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = OutfitFamily,
            )
            StatusSummaryChip(summary = uiState.readinessSummary)
        }

        Column {
            uiState.fieldReadinessItems.forEachIndexed { index, item ->
                ReadinessRow(
                    item = item,
                    onClick = { onAction(item.action) },
                )
                if (item.id == "storage") {
                    StorageMiniBar(
                        usedRatio = uiState.storageUsedRatio,
                        modifier = Modifier.padding(start = 42.dp, end = 6.dp, bottom = 8.dp),
                    )
                }
                if (index != uiState.fieldReadinessItems.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(TerraBorderSubtle),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadinessRow(
    item: ReadinessItem,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) HomeSurfaceElevated else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 0.dp, vertical = 7.dp)
            .testTag("home_readiness_${item.id}"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(HomeSurfaceElevated, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconForGlyph(item.icon),
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(14.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.label,
                color = TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = OutfitFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.detail.isNullOrBlank()) {
                Text(
                    text = item.detail,
                    color = TextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = OutfitFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        StatusBadge(status = item.status)
    }
}

@Composable
private fun CurrentLocationCard(
    location: HomeLocationUi,
    onAction: (HomeAction) -> Unit,
) {
    DashboardCard(
        modifier = Modifier.heightIn(min = 128.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = AccentTeal,
                    modifier = Modifier.size(18.dp),
                )
                CompactChip(
                    icon = null,
                    text = location.lockLabel,
                    background = Color.Transparent,
                    contentColor = HomeTeal,
                    style = PillChipStyle.copy(borderColor = HomeTeal.copy(alpha = 0.7f)),
                )
            }

            Text(
                text = location.fixMetaLabel,
                color = TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = location.coordinateLabel,
                color = TextPrimary,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactFilledButton(
                    text = "Save Location",
                    onClick = { onAction(HomeAction.SaveLocation) },
                    enabled = location.saveEnabled,
                    modifier = Modifier.weight(1f),
                    style = CompactFilledButtonStyle(
                        fontSize = 14.sp,
                        height = 40.dp,
                        cornerRadius = 12.dp,
                        backgroundColor = HomeTeal,
                        contentColor = HomeBackground,
                    ),
                )
                CompactGhostButton(
                    text = "Navigate",
                    icon = Icons.Outlined.Navigation,
                    onClick = { onAction(HomeAction.OpenMaps) },
                    modifier = Modifier.weight(1f),
                    style = CompactGhostButtonStyle(
                        fontSize = 14.sp,
                        height = 40.dp,
                        cornerRadius = 12.dp,
                        borderColor = HomeTeal.copy(alpha = 0.8f),
                        contentColor = HomeTeal,
                        iconTint = HomeTeal,
                    ),
                )
            }

            location.message?.let { message ->
                Text(
                    text = message,
                    color = HomeTeal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun KnowledgeCard(
    knowledge: HomeKnowledgeUi,
    onAction: (HomeAction) -> Unit,
) {
    DashboardCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "KNOWLEDGE",
                color = TextMuted,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Medium,
            )
            CompactChip(
                icon = null,
                text = knowledge.totalBadgeLabel,
                background = HomeNeutralChip,
                contentColor = TextSecondary,
                style = PillChipStyle,
            )
        }

        knowledge.rows.firstOrNull()?.let { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onAction(row.action) },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = iconForGlyph(HomeGlyph.Folder),
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Library",
                    color = TextPrimary,
                    fontSize = 14.sp,
                )
                Box(modifier = Modifier.weight(1f))
                Text(
                    text = row.valueLabel,
                    color = TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (knowledge.totalBadgeLabel.startsWith("0 ")) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = TextMuted.copy(alpha = 0.3f),
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

@Composable
private fun ContinueContextCard(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
) {
    val title = uiState.activeMapName ?: uiState.recentSession?.label ?: "Offline content"
    val summary = when {
        uiState.activeMapName != null -> "Current map is available offline."
        uiState.recentSession != null -> "Pick up your latest assistant chat."
        else -> "Downloads and maps you add will appear here."
    }
    val action = when {
        uiState.activeMapName != null -> HomeAction.OpenMaps
        uiState.recentSession != null -> HomeAction.ResumeChat
        else -> HomeAction.OpenCatalog
    }
    DashboardCard(
        backgroundColor = BgCardAccent,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Layers,
                contentDescription = null,
                tint = AccentTeal,
                modifier = Modifier.size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Continue",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontFamily = OutfitFamily,
                )
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = OutfitFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = summary,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = OutfitFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CompactFilledButton(
                text = if (action == HomeAction.OpenCatalog) "Open" else "Continue",
                onClick = { onAction(action) },
                modifier = Modifier.width(94.dp),
            )
        }
    }
}

@Composable
private fun RecentActivityCard(
    session: SessionSummary?,
    onAction: (HomeAction) -> Unit,
) {
    DashboardCard(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recent activity",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = OutfitFamily,
                )
                Text(
                    text = session?.label ?: "Nothing recent yet",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontFamily = OutfitFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (session != null) {
                CompactGhostButton(
                    text = "Open",
                    onClick = { onAction(HomeAction.ResumeChat) },
                    modifier = Modifier.width(74.dp),
                )
            }
        }
    }
}

@Composable
private fun ContinueSessionCard(
    session: SessionSummary,
    onAction: (HomeAction) -> Unit,
) {
    DashboardCard(
        modifier = Modifier.heightIn(max = 72.dp),
        backgroundColor = BgCardAccent,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubble,
                    contentDescription = null,
                    tint = AccentTeal,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = session.label,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            CompactFilledButton(
                text = "Resume",
                onClick = { onAction(HomeAction.ResumeChat) },
                modifier = Modifier.width(90.dp),
            )
        }
    }
}

private data class CompactGhostButtonStyle(
    val fontSize: androidx.compose.ui.unit.TextUnit = 13.sp,
    val height: Dp = 36.dp,
    val cornerRadius: Dp = 8.dp,
    val borderColor: Color = BorderSubtle,
    val contentColor: Color = TextSecondary,
    val iconTint: Color = contentColor,
)

private data class CompactFilledButtonStyle(
    val fontSize: androidx.compose.ui.unit.TextUnit = 13.sp,
    val height: Dp = 36.dp,
    val cornerRadius: Dp = 8.dp,
    val backgroundColor: Color = AccentTeal,
    val contentColor: Color = TerraOnAccent,
)

private data class CompactChipStyle(
    val fontSize: androidx.compose.ui.unit.TextUnit = 11.sp,
    val cornerRadius: Dp = 6.dp,
    val horizontalPadding: Dp = 8.dp,
    val verticalPadding: Dp = 4.dp,
    val iconSize: Dp = 14.dp,
    val borderColor: Color? = null,
)

@Composable
private fun CompactGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: CompactGhostButtonStyle = CompactGhostButtonStyle(),
) {
    Surface(
        modifier = modifier
            .height(style.height)
            .clip(RoundedCornerShape(style.cornerRadius))
            .clickable(onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(style.cornerRadius),
        border = BorderStroke(1.dp, style.borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = style.iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (icon != null) {
                Box(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                color = style.contentColor,
                fontSize = style.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactFilledButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: CompactFilledButtonStyle = CompactFilledButtonStyle(),
) {
    Surface(
        modifier = modifier
            .height(style.height)
            .clip(RoundedCornerShape(style.cornerRadius))
            .clickable(enabled = enabled, onClick = onClick),
        color = if (enabled) style.backgroundColor else style.backgroundColor.copy(alpha = 0.4f),
        shape = RoundedCornerShape(style.cornerRadius),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = style.contentColor,
                fontSize = style.fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusSummaryChip(summary: ReadinessSummary) {
    val colors = pillColorsForStatus(summary.status)
    CompactChip(
        icon = null,
        text = summary.label,
        background = colors.background,
        contentColor = colors.content,
        style = PillChipStyle.copy(borderColor = colors.border),
    )
}

@Composable
private fun StatusBadge(status: ReadinessStatus) {
    val label = when (status) {
        ReadinessStatus.MISSING -> "Missing"
        ReadinessStatus.PARTIAL -> "Partial"
        ReadinessStatus.READY -> "Ready"
        ReadinessStatus.NEEDS_SETUP -> "Needs setup"
    }
    val colors = pillColorsForStatus(status)
    CompactChip(
        icon = null,
        text = label,
        background = colors.background,
        contentColor = colors.content,
        style = PillChipStyle.copy(fontSize = 9.sp, verticalPadding = 3.dp, borderColor = colors.border),
    )
}

private data class PillColors(
    val background: Color,
    val border: Color,
    val content: Color,
)

private fun pillColorsForStatus(status: ReadinessStatus): PillColors = when (status) {
    ReadinessStatus.MISSING -> PillColors(TerraDangerDim, TerraDangerRing, AccentRed)
    ReadinessStatus.PARTIAL -> PillColors(TerraWarnDim, TerraWarnRing, AccentAmber)
    ReadinessStatus.READY -> PillColors(TerraAccentDim, TerraAccentRing, AccentTeal)
    ReadinessStatus.NEEDS_SETUP -> PillColors(TerraInfoDim, TerraInfoRing, TerraInfo)
}

private fun pillColorsForTone(tone: HomeTone): PillColors = when (tone) {
    HomeTone.Ready -> PillColors(TerraAccentDim, TerraAccentRing, AccentTeal)
    HomeTone.Attention -> PillColors(TerraWarnDim, TerraWarnRing, AccentAmber)
    HomeTone.Critical -> PillColors(TerraDangerDim, TerraDangerRing, AccentRed)
    HomeTone.Neutral -> PillColors(TerraInfoDim, TerraInfoRing, TerraInfo)
}

@Composable
private fun CompactChip(
    text: String,
    background: Color,
    contentColor: Color,
    icon: HomeGlyph? = null,
    style: CompactChipStyle = CompactChipStyle(),
) {
    Surface(
        color = background,
        shape = RoundedCornerShape(style.cornerRadius),
        border = style.borderColor?.let { BorderStroke(1.dp, it) },
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = style.horizontalPadding,
                vertical = style.verticalPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = iconForGlyph(icon),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(style.iconSize),
                )
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = style.fontSize,
                fontWeight = FontWeight.Medium,
                fontFamily = OutfitFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SignalBarsIcon(
    bars: Int,
    color: Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((6 + (index * 3)).dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (index < bars) color else BorderSubtle),
            )
        }
    }
}

@Composable
private fun BatteryIcon(
    levelPercent: Int,
    color: Color,
) {
    Canvas(modifier = Modifier.size(width = 20.dp, height = 12.dp)) {
        val bodyWidth = size.width * 0.86f
        val bodyHeight = size.height
        val tipWidth = size.width - bodyWidth
        drawRoundRect(
            color = BorderSubtle,
            topLeft = Offset.Zero,
            size = androidx.compose.ui.geometry.Size(bodyWidth, bodyHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f),
            style = Stroke(width = 1.5f),
        )
        val fillWidth = ((bodyWidth - 3f) * (levelPercent.coerceIn(0, 100) / 100f)).coerceAtLeast(0f)
        drawRoundRect(
            color = color,
            topLeft = Offset(1.5f, 1.5f),
            size = androidx.compose.ui.geometry.Size(fillWidth, bodyHeight - 3f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f, 1.5f),
        )
        drawRoundRect(
            color = BorderSubtle,
            topLeft = Offset(bodyWidth, bodyHeight * 0.25f),
            size = androidx.compose.ui.geometry.Size(tipWidth, bodyHeight * 0.5f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f, 1.5f),
        )
    }
}

private fun formatSummaryCoordinateLines(latitude: Double?, longitude: Double?): Pair<String, String> {
    if (latitude == null || longitude == null) {
        return "--" to "--"
    }
    val latHemisphere = if (latitude >= 0) "N" else "S"
    val lonHemisphere = if (longitude >= 0) "E" else "W"
    return String.format(Locale.US, "%.4f° %s", kotlin.math.abs(latitude), latHemisphere) to
        String.format(Locale.US, "%.4f° %s", kotlin.math.abs(longitude), lonHemisphere)
}

@Composable
private fun CircularReadinessView(
    percent: Int,
    modifier: Modifier = Modifier,
) {
    val clamped = percent.coerceIn(0, 100)
    val sweep = remember { Animatable(0f) }
    var animatedOnce by rememberSaveable { mutableStateOf(false) }
    val targetSweep = (clamped / 100f) * 360f

    LaunchedEffect(clamped) {
        if (!animatedOnce) {
            sweep.snapTo(0f)
            sweep.animateTo(
                targetValue = targetSweep,
                animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
            )
            animatedOnce = true
        } else {
            sweep.snapTo(targetSweep)
        }
    }

    val color = readinessRingColor(clamped)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = HomeSecondaryBorder,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = sweep.value,
                useCenter = false,
                style = stroke,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = DmMonoFamily,
            )
            Text(
                text = "ready",
                color = TextMuted,
                fontSize = 7.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 0.4.sp,
                fontFamily = OutfitFamily,
            )
        }
    }
}

@Composable
private fun StorageMiniBar(
    usedRatio: Float,
    modifier: Modifier = Modifier,
    fillColorOverride: Color? = null,
) {
    val clamped = usedRatio.coerceIn(0f, 1f)
    val fillColor = fillColorOverride ?: when {
        clamped > 0.8f -> AccentRed
        clamped > 0.6f -> AccentAmber
        else -> AccentTeal
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(HomeSurfaceElevated),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(clamped)
                .clip(RoundedCornerShape(2.dp))
                .background(fillColor),
        )
    }
}

private fun iconForGlyph(glyph: HomeGlyph): ImageVector = when (glyph) {
    HomeGlyph.Chat -> Icons.Outlined.ChatBubbleOutline
    HomeGlyph.Map -> Icons.Outlined.Map
    HomeGlyph.Folder -> Icons.Outlined.FolderOpen
    HomeGlyph.Camera -> Icons.Outlined.CameraAlt
    HomeGlyph.Refresh -> Icons.Outlined.Refresh
    HomeGlyph.Timer -> Icons.Outlined.Timer
    HomeGlyph.Robot -> Icons.Outlined.SmartToy
    HomeGlyph.Layers -> Icons.Outlined.Layers
    HomeGlyph.Book -> Icons.AutoMirrored.Outlined.MenuBook
    HomeGlyph.Inventory -> Icons.Outlined.Inventory2
    HomeGlyph.Vision -> Icons.Outlined.Visibility
    HomeGlyph.Storage -> Icons.Outlined.Storage
    HomeGlyph.Navigation -> Icons.Outlined.Navigation
    HomeGlyph.Location -> Icons.Outlined.LocationOn
    HomeGlyph.Warning -> Icons.Outlined.WarningAmber
}

private fun batteryToneColor(level: Int): Color = when {
    level > 50 -> AccentGreen
    level >= 20 -> AccentAmber
    else -> AccentRed
}

private fun readinessRingColor(percent: Int): Color = when {
    percent < 40 -> AccentRed
    percent < 70 -> AccentAmber
    else -> AccentTeal
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F18)
@Composable
private fun HomeScreenReadyPreview() {
    AppTheme {
        HomeScreenContent(
            uiState = previewReadyHomeState(),
            onAction = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F18)
@Composable
private fun HomeScreenSetupPreview() {
    AppTheme {
        HomeScreenContent(
            uiState = previewNoModelHomeState(),
            onAction = {},
        )
    }
}

private fun previewReadyHomeState(): HomeUiState = buildHomeUiState(
    HomeSnapshot(
        nowMillis = 1_777_777_700_000L,
        elapsedRealtimeMillis = 21_600_000L,
        battery = HomeBatterySnapshot(levelPercent = 84, charging = false, available = true),
        batterySparkline = listOf(88, 87, 86, 86, 85, 84),
        telemetry = GpsTelemetry(
            permissionGranted = true,
            precisePermissionGranted = true,
            providerEnabled = true,
            trackingActive = true,
            satellitesInView = 11,
            satellitesUsed = 6,
            latitude = 45.5017,
            longitude = -73.5673,
            accuracyMeters = 8f,
            lastFixEpochMillis = 1_777_777_690_000L,
            statusLabel = "GNSS lock acquired",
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
            supportModelName = "SmolVLM-256M",
            supportsVision = true,
            ready = true,
            summary = "Local runtime available.",
        ),
        mapCatalog = OfflineMapCatalogState(
            activePackId = "ontario",
            packs = emptyList(),
        ),
        knowledgePackCount = 2,
        installedPackCount = 6,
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
        savedLocations = listOf(
            SavedLocationSummary(
                id = 9L,
                title = "Camp Alpha",
                note = "Primary staging area",
                latitude = 45.50,
                longitude = -73.56,
                capturedAtEpochMillis = 1_777_777_000_000L,
            ),
        ),
        plantAssetStatus = PlantAssetStatus(
            enabled = true,
            toolEnabled = true,
            installState = com.vasyl.survivalai.core.common.model.PlantAssetInstallState.Ready,
            assetVersion = "1",
            checksum = "abc",
            sourceChannel = "bundled",
            installedAt = 1_777_776_000_000L,
            lastVerifiedAt = 1_777_777_000_000L,
        ),
        visionSupportConfigured = true,
        visionSupportName = "SmolVLM-256M",
        freeStorageBytes = 12_000_000_000L,
        totalStorageBytes = 24_000_000_000L,
    ),
)

private fun previewNoModelHomeState(): HomeUiState = buildHomeUiState(
    HomeSnapshot(
        nowMillis = 1_777_777_700_000L,
        elapsedRealtimeMillis = 4_200_000L,
        battery = HomeBatterySnapshot(levelPercent = 28, charging = false, available = true),
        batterySparkline = listOf(40, 36, 34, 32, 30, 28),
        telemetry = GpsTelemetry(
            permissionGranted = false,
            precisePermissionGranted = false,
            providerEnabled = false,
            trackingActive = false,
            statusLabel = "Location permission required",
        ),
        knowledgePackCount = 0,
        installedPackCount = 0,
        freeStorageBytes = 1_400_000_000L,
        totalStorageBytes = 8_000_000_000L,
    ),
)
