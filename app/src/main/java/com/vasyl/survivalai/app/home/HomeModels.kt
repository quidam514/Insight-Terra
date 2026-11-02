package com.vasyl.survivalai.app.home

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.PlantAssetStatus
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

const val homeRoute = "home"

private const val LEGACY_HOME_AGENT_NAME = "INSIGHT TERRA"
private const val DEFAULT_HOME_AGENT_NAME = "INSIGHT TERRA Companion"

enum class HomeAction {
    NewChat,
    OpenMaps,
    OpenMyFiles,
    ScanIdentify,
    OpenLibrary,
    OpenVault,
    OpenCatalog,
    OpenSettings,
    ResumeChat,
    SaveLocation,
}

enum class HomeTone {
    Ready,
    Attention,
    Critical,
    Neutral,
}

enum class HomeGlyph {
    Chat,
    Map,
    Folder,
    Camera,
    Refresh,
    Timer,
    Robot,
    Layers,
    Book,
    Inventory,
    Vision,
    Storage,
    Navigation,
    Location,
    Warning,
}

enum class ReadinessStatus {
    MISSING,
    PARTIAL,
    READY,
    NEEDS_SETUP,
}

enum class GpsSignalStrength {
    NONE,
    WEAK,
    STRONG,
}

data class HomeUiState(
    val time: String = "--:--",
    val batteryPct: Int = 0,
    val batterySparkline: List<Int> = emptyList(),
    val uptimeFormatted: String = "Up --",
    val gpsState: GpsState = GpsState(),
    val agentName: String? = null,
    val agentModel: String? = null,
    val agentSummary: String? = null,
    val activeMapName: String? = null,
    val knowledgeSourceCount: Int = 0,
    val fieldReadinessItems: List<ReadinessItem> = emptyList(),
    val fieldReadinessPct: Int = 0,
    val recentSession: SessionSummary? = null,
    val agentSetupRequired: Boolean = true,
    val quickActions: List<QuickActionChip> = emptyList(),
    val location: HomeLocationUi = HomeLocationUi(),
    val knowledge: HomeKnowledgeUi = HomeKnowledgeUi(),
    val readinessSummary: ReadinessSummary = ReadinessSummary(),
    val storageUsedRatio: Float = 0f,
)

data class GpsState(
    val signalStrength: GpsSignalStrength = GpsSignalStrength.NONE,
    val bars: Int = 0,
    val tone: HomeTone = HomeTone.Critical,
    val accuracyMeters: Int? = null,
    val coordinateLabel: String = "--",
    val fixAgeMinutes: Long? = null,
    val fixAgeLabel: String = "Updated -- ago",
    val lockLabel: String = "No location",
    val lockTone: HomeTone = HomeTone.Critical,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

data class ReadinessItem(
    val id: String,
    val icon: HomeGlyph,
    val label: String,
    val status: ReadinessStatus,
    val detail: String? = null,
    val action: HomeAction,
)

data class QuickActionChip(
    val label: String,
    val icon: HomeGlyph,
    val action: HomeAction,
    val active: Boolean = false,
)

data class SessionSummary(
    val id: Long,
    val label: String,
)

data class HomeLocationUi(
    val lockLabel: String = "No location",
    val lockTone: HomeTone = HomeTone.Critical,
    val fixMetaLabel: String = "Updated -- ago - -- m",
    val coordinateLabel: String = "--",
    val saveEnabled: Boolean = false,
    val message: String? = null,
)

data class HomeKnowledgeUi(
    val totalBadgeLabel: String = "0 packs",
    val rows: List<KnowledgeRowUi> = emptyList(),
)

data class KnowledgeRowUi(
    val id: String,
    val icon: HomeGlyph,
    val label: String,
    val valueLabel: String,
    val tone: HomeTone,
    val action: HomeAction,
)

data class ReadinessSummary(
    val label: String = "Ready",
    val status: ReadinessStatus = ReadinessStatus.READY,
)

internal data class HomeBatterySnapshot(
    val levelPercent: Int? = null,
    val charging: Boolean = false,
    val available: Boolean = false,
)

internal data class HomeModelSnapshot(
    val agentName: String = "",
    val packFileName: String = "",
    val supportModelName: String = "",
    val supportsVision: Boolean = false,
    val ready: Boolean = false,
    val summary: String = "No AI model selected.",
    val checking: Boolean = false,
)

internal data class HomeSnapshot(
    val nowMillis: Long,
    val elapsedRealtimeMillis: Long,
    val battery: HomeBatterySnapshot = HomeBatterySnapshot(),
    val batterySparkline: List<Int> = emptyList(),
    val telemetry: GpsTelemetry = GpsTelemetry(),
    val currentLocation: LocationSnapshot? = null,
    val model: HomeModelSnapshot = HomeModelSnapshot(),
    val mapCatalog: OfflineMapCatalogState = OfflineMapCatalogState(),
    val knowledgePackCount: Int = 0,
    val latestKnowledgePackTitle: String? = null,
    val installedPackCount: Int = 0,
    val vaultDocumentCount: Int = 0,
    val latestVaultDocumentName: String? = null,
    val sessions: List<ChatSessionHistoryItem> = emptyList(),
    val savedLocations: List<SavedLocationSummary> = emptyList(),
    val plantAssetStatus: PlantAssetStatus = PlantAssetStatus(
        enabled = false,
        toolEnabled = false,
        installState = PlantAssetInstallState.NotInstalled,
        assetVersion = "",
        checksum = "",
        sourceChannel = "",
        installedAt = null,
        lastVerifiedAt = null,
    ),
    val visionSupportConfigured: Boolean = false,
    val visionSupportName: String = "",
    val freeStorageBytes: Long? = null,
    val totalStorageBytes: Long? = null,
    val statusMessage: String? = null,
)

internal fun buildHomeUiState(snapshot: HomeSnapshot): HomeUiState {
    val gpsState = deriveGpsState(snapshot)
    val readinessItems = buildReadinessItems(snapshot)
    val readinessPct = buildReadinessPct(readinessItems)
    val readinessSummary = buildReadinessSummary(readinessItems)
    val recentSession = buildRecentSession(snapshot)
    return HomeUiState(
        time = formatHomeTime(snapshot.nowMillis),
        batteryPct = snapshot.battery.levelPercent ?: 0,
        batterySparkline = snapshot.batterySparkline,
        uptimeFormatted = "Up ${formatCompactDuration(snapshot.elapsedRealtimeMillis)}",
        gpsState = gpsState,
        agentName = normalizeHomeAgentName(snapshot.model.agentName),
        agentModel = selectAgentModel(snapshot),
        agentSummary = resolveAgentSummary(snapshot),
        activeMapName = snapshot.mapCatalog.activePack?.pack?.title,
        knowledgeSourceCount = snapshot.knowledgePackCount + snapshot.vaultDocumentCount,
        fieldReadinessItems = readinessItems,
        fieldReadinessPct = readinessPct,
        recentSession = recentSession,
        agentSetupRequired = snapshot.model.agentName.isBlank(),
        quickActions = buildQuickActions(snapshot),
        location = buildLocationUi(snapshot, gpsState),
        knowledge = buildKnowledgeUi(snapshot),
        readinessSummary = readinessSummary,
        storageUsedRatio = deriveStorageUsedRatio(snapshot.freeStorageBytes, snapshot.totalStorageBytes),
    )
}

private fun selectAgentModel(snapshot: HomeSnapshot): String? {
    val explicitModel = snapshot.model.supportModelName.ifBlank { snapshot.model.packFileName }
    return if (explicitModel.isBlank()) {
        null
    } else {
        explicitModel
    }
}

private fun resolveAgentSummary(snapshot: HomeSnapshot): String? {
    return when {
        snapshot.model.summary.isNotBlank() -> snapshot.model.summary
        snapshot.model.ready -> "Ready"
        snapshot.model.agentName.isNotBlank() -> "Needs setup"
        else -> "Model missing"
    }
}

internal fun deriveGpsState(snapshot: HomeSnapshot): GpsState {
    val telemetry = snapshot.telemetry
    val currentLocation = snapshot.currentLocation

    if (!telemetry.permissionGranted || !telemetry.providerEnabled || currentLocation == null) {
        return GpsState(
            signalStrength = GpsSignalStrength.NONE,
            bars = 0,
            tone = HomeTone.Critical,
            accuracyMeters = null,
            coordinateLabel = "--",
            fixAgeMinutes = null,
            fixAgeLabel = "Updated -- ago",
            lockLabel = "No location",
            lockTone = HomeTone.Critical,
            latitude = null,
            longitude = null,
        )
    }

    val ageMillis = (snapshot.nowMillis - currentLocation.capturedAtEpochMillis).coerceAtLeast(0L)
    val ageMinutes = ageMillis / 60_000L
    val accuracy = currentLocation.accuracyMeters?.roundToInt()
    val signalStrength = when {
        ageMillis <= 120_000L && (accuracy ?: Int.MAX_VALUE) <= 12 -> GpsSignalStrength.STRONG
        ageMillis <= 600_000L && (accuracy ?: Int.MAX_VALUE) <= 40 -> GpsSignalStrength.WEAK
        else -> GpsSignalStrength.NONE
    }

    val signalTone = when (signalStrength) {
        GpsSignalStrength.STRONG -> HomeTone.Ready
        GpsSignalStrength.WEAK -> HomeTone.Attention
        GpsSignalStrength.NONE -> HomeTone.Critical
    }

    val lockLabel = when (signalStrength) {
        GpsSignalStrength.STRONG -> "Strong signal"
        GpsSignalStrength.WEAK -> "Weak signal"
        GpsSignalStrength.NONE -> "No location"
    }

    return GpsState(
        signalStrength = signalStrength,
        bars = when (signalStrength) {
            GpsSignalStrength.STRONG -> 3
            GpsSignalStrength.WEAK -> 2
            GpsSignalStrength.NONE -> 0
        },
        tone = signalTone,
        accuracyMeters = accuracy,
        coordinateLabel = formatCoordinatePair(currentLocation.latitude, currentLocation.longitude),
        fixAgeMinutes = ageMinutes,
        fixAgeLabel = formatFixAgeLabel(ageMillis),
        lockLabel = lockLabel,
        lockTone = signalTone,
        latitude = currentLocation.latitude,
        longitude = currentLocation.longitude,
    )
}

internal fun buildQuickActions(snapshot: HomeSnapshot): List<QuickActionChip> {
    return buildList {
        add(
            QuickActionChip(
                label = "Assistant",
                icon = HomeGlyph.Chat,
                action = HomeAction.NewChat,
            ),
        )
        add(
            QuickActionChip(
                label = "Maps",
                icon = HomeGlyph.Map,
                action = HomeAction.OpenMaps,
                active = snapshot.mapCatalog.activePack != null,
            ),
        )
        add(
            QuickActionChip(
                label = "Store",
                icon = HomeGlyph.Inventory,
                action = HomeAction.OpenCatalog,
            ),
        )
        add(
            QuickActionChip(
                label = "Library",
                icon = HomeGlyph.Folder,
                action = HomeAction.OpenLibrary,
            ),
        )
    }
}

internal fun buildReadinessItems(snapshot: HomeSnapshot): List<ReadinessItem> {
    val mapReady = snapshot.mapCatalog.activePack != null
    val mapAvailable = snapshot.mapCatalog.renderReadyPacks.isNotEmpty()
    val libraryReady = snapshot.knowledgePackCount > 0
    val vaultReady = snapshot.vaultDocumentCount > 0 || snapshot.knowledgePackCount > 0

    val modelStatus = when {
        snapshot.model.ready -> ReadinessStatus.READY
        snapshot.model.agentName.isNotBlank() -> ReadinessStatus.NEEDS_SETUP
        else -> ReadinessStatus.MISSING
    }

    val offlineStackStatus = when {
        snapshot.model.ready && (mapReady || mapAvailable) && (libraryReady || vaultReady) -> ReadinessStatus.READY
        snapshot.model.agentName.isNotBlank() || mapAvailable || libraryReady || vaultReady -> ReadinessStatus.PARTIAL
        else -> ReadinessStatus.MISSING
    }

    val mapsStatus = when {
        mapReady -> ReadinessStatus.READY
        mapAvailable -> ReadinessStatus.PARTIAL
        else -> ReadinessStatus.MISSING
    }

    val storageUsedRatio = deriveStorageUsedRatio(snapshot.freeStorageBytes, snapshot.totalStorageBytes)
    val storageStatus = when {
        snapshot.freeStorageBytes == null || snapshot.totalStorageBytes == null -> ReadinessStatus.PARTIAL
        storageUsedRatio > 0.8f -> ReadinessStatus.MISSING
        storageUsedRatio > 0.6f -> ReadinessStatus.PARTIAL
        else -> ReadinessStatus.READY
    }

    return listOf(
        ReadinessItem(
            id = "ai_model",
            icon = HomeGlyph.Robot,
            label = "Assistant",
            status = modelStatus,
            action = HomeAction.OpenSettings,
        ),
        ReadinessItem(
            id = "offline_stack",
            icon = HomeGlyph.Layers,
            label = "Offline content",
            status = offlineStackStatus,
            action = HomeAction.OpenCatalog,
        ),
        ReadinessItem(
            id = "maps",
            icon = HomeGlyph.Map,
            label = "Maps",
            status = mapsStatus,
            action = if (mapReady || mapAvailable) HomeAction.OpenMaps else HomeAction.OpenCatalog,
        ),
        ReadinessItem(
            id = "library",
            icon = HomeGlyph.Book,
            label = "Library",
            status = if (libraryReady) ReadinessStatus.READY else ReadinessStatus.MISSING,
            action = HomeAction.OpenLibrary,
        ),
        ReadinessItem(
            id = "vault",
            icon = HomeGlyph.Inventory,
            label = "Knowledge",
            status = if (vaultReady) ReadinessStatus.READY else ReadinessStatus.MISSING,
            action = HomeAction.OpenVault,
        ),
        ReadinessItem(
            id = "storage",
            icon = HomeGlyph.Storage,
            label = "Storage",
            status = storageStatus,
            detail = snapshot.freeStorageBytes?.toReadableSize(),
            action = HomeAction.OpenCatalog,
        ),
    )
}

internal fun buildReadinessPct(items: List<ReadinessItem>): Int {
    if (items.isEmpty()) {
        return 0
    }
    val score = items.sumOf { item ->
        when (item.status) {
            ReadinessStatus.READY -> 1.0
            ReadinessStatus.PARTIAL -> 0.55
            ReadinessStatus.NEEDS_SETUP -> 0.35
            ReadinessStatus.MISSING -> 0.0
        }
    }
    return ((score / items.size) * 100.0).roundToInt().coerceIn(0, 100)
}

internal fun buildReadinessSummary(items: List<ReadinessItem>): ReadinessSummary {
    val missingCount = items.count { it.status == ReadinessStatus.MISSING }
    val setupCount = items.count { it.status == ReadinessStatus.NEEDS_SETUP }
    val partialCount = items.count { it.status == ReadinessStatus.PARTIAL }
    return when {
        missingCount > 0 -> ReadinessSummary(
            label = if (missingCount == 1) "1 critical" else "$missingCount critical",
            status = ReadinessStatus.MISSING,
        )

        setupCount > 0 -> ReadinessSummary(
            label = if (setupCount == 1) "Almost ready" else "$setupCount need setup",
            status = ReadinessStatus.NEEDS_SETUP,
        )

        partialCount > 0 -> ReadinessSummary(
            label = "Partial",
            status = ReadinessStatus.PARTIAL,
        )

        else -> ReadinessSummary(
            label = "Ready",
            status = ReadinessStatus.READY,
        )
    }
}

internal fun buildRecentSession(snapshot: HomeSnapshot): SessionSummary? {
    val session = snapshot.sessions.firstOrNull() ?: return null
    val suffix = session.id.toString().takeLast(3).padStart(3, '0')
    return SessionSummary(
        id = session.id,
        label = session.title.ifBlank { "Recent chat ...$suffix" },
    )
}

internal fun buildLocationUi(snapshot: HomeSnapshot, gpsState: GpsState): HomeLocationUi {
    val fixMetaLabel = buildString {
        append(gpsState.fixAgeLabel)
        append(" - ")
        append(gpsState.accuracyMeters?.let { "$it m" } ?: "-- m")
    }
    return HomeLocationUi(
        lockLabel = gpsState.lockLabel,
        lockTone = gpsState.lockTone,
        fixMetaLabel = fixMetaLabel,
        coordinateLabel = gpsState.coordinateLabel,
        saveEnabled = gpsState.latitude != null && gpsState.longitude != null,
        message = snapshot.statusMessage,
    )
}

internal fun buildKnowledgeUi(snapshot: HomeSnapshot): HomeKnowledgeUi {
    val libraryLabel = if (snapshot.knowledgePackCount > 0) {
        "${snapshot.knowledgePackCount} ${pluralize(snapshot.knowledgePackCount, "pack", "packs")}"
    } else {
        "No packages"
    }
    val vaultLabel = if (snapshot.vaultDocumentCount > 0) {
        "${snapshot.vaultDocumentCount} ${pluralize(snapshot.vaultDocumentCount, "file", "files")}"
    } else {
        "No files"
    }
    return HomeKnowledgeUi(
        totalBadgeLabel = "${snapshot.knowledgePackCount} ${pluralize(snapshot.knowledgePackCount, "pack", "packs")}",
        rows = listOf(
            KnowledgeRowUi(
                id = "library",
                icon = HomeGlyph.Book,
                label = "Library",
                valueLabel = libraryLabel,
                tone = if (snapshot.knowledgePackCount > 0) HomeTone.Ready else HomeTone.Attention,
                action = HomeAction.OpenLibrary,
            ),
            KnowledgeRowUi(
                id = "vault",
                icon = HomeGlyph.Inventory,
                label = "Knowledge",
                valueLabel = vaultLabel,
                tone = if (snapshot.vaultDocumentCount > 0) HomeTone.Ready else HomeTone.Attention,
                action = HomeAction.OpenVault,
            ),
            KnowledgeRowUi(
                id = "packs",
                icon = HomeGlyph.Map,
                label = "Packs",
                valueLabel = "${snapshot.installedPackCount} installed",
                tone = HomeTone.Neutral,
                action = HomeAction.OpenCatalog,
            ),
        ),
    )
}

internal fun deriveStorageUsedRatio(freeBytes: Long?, totalBytes: Long?): Float {
    if (freeBytes == null || totalBytes == null || totalBytes <= 0L) {
        return 0f
    }
    val used = 1f - (freeBytes.toFloat() / totalBytes.toFloat())
    return used.coerceIn(0f, 1f)
}

internal fun toneForReadiness(status: ReadinessStatus): HomeTone = when (status) {
    ReadinessStatus.MISSING -> HomeTone.Critical
    ReadinessStatus.PARTIAL -> HomeTone.Attention
    ReadinessStatus.READY -> HomeTone.Ready
    ReadinessStatus.NEEDS_SETUP -> HomeTone.Neutral
}

internal fun formatHomeTime(nowMillis: Long): String = Instant.ofEpochMilli(nowMillis)
    .atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("HH:mm"))

internal fun formatCoordinate(value: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", value)

internal fun formatCoordinatePair(latitude: Double, longitude: Double): String {
    val latHemisphere = if (latitude >= 0.0) "N" else "S"
    val lonHemisphere = if (longitude >= 0.0) "E" else "W"
    val latLabel = String.format(Locale.US, "%.4f", abs(latitude))
    val lonLabel = String.format(Locale.US, "%.4f", abs(longitude))
    return "${latLabel}deg $latHemisphere  ${lonLabel}deg $lonHemisphere"
}

internal fun formatFixAgeLabel(ageMillis: Long): String = "Updated ${formatCompactDuration(ageMillis)} ago"

internal fun formatCompactDuration(durationMillis: Long): String {
    val totalMinutes = (durationMillis / 60_000L).coerceAtLeast(0L)
    val days = totalMinutes / (60L * 24L)
    val hours = (totalMinutes % (60L * 24L)) / 60L
    val minutes = totalMinutes % 60L
    return when {
        days > 0L -> "${days}D ${hours.toString().padStart(2, '0')}H"
        hours > 0L -> "${hours}H ${minutes.toString().padStart(2, '0')}M"
        else -> "${minutes}M"
    }
}

internal fun formatRelativeTimestamp(timestamp: Long, nowMillis: Long): String {
    val delta = (nowMillis - timestamp).coerceAtLeast(0L)
    return when {
        delta < 60_000L -> "just now"
        else -> "${formatCompactDuration(delta)} ago"
    }
}

private fun pluralize(count: Int, singular: String, plural: String): String =
    if (count == 1) singular else plural

private fun normalizeHomeAgentName(agentName: String): String? {
    val normalized = agentName.trim()
    return when {
        normalized.isBlank() -> null
        normalized.equals(LEGACY_HOME_AGENT_NAME, ignoreCase = true) -> DEFAULT_HOME_AGENT_NAME
        else -> normalized
    }
}
