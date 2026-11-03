package com.vasyl.survivalai.app.home

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

const val homeRoute = "home"

private const val LEGACY_HOME_AGENT_NAME = "INSIGHT TERRA"
private const val DEFAULT_HOME_AGENT_NAME = "INSIGHT TERRA Companion"

enum class HomeAction {
    OpenMaps,
    OpenLibrary,
    OpenVault,
    OpenCatalog,
    OpenSettings,
    ResumeChat,
    SaveLocation,
}

enum class HomeContentState {
    Loading,
    Ready,
    Failed,
}

internal const val HomeLoadTimeoutMillis = 10_000L

/**
 * Home never shows readiness until real data has arrived: [hasEmitted] is only true once the data
 * sources have produced content, never for default values, clocks, battery or GPS ticks.
 */
internal fun homeContentStateFor(hasEmitted: Boolean, failed: Boolean, elapsedMillis: Long): HomeContentState = when {
    failed -> HomeContentState.Failed
    hasEmitted -> HomeContentState.Ready
    elapsedMillis >= HomeLoadTimeoutMillis -> HomeContentState.Failed
    else -> HomeContentState.Loading
}

/**
 * Wraps [upstream] so the first value is always Loading, a failing upstream becomes Failed instead of
 * crashing, and a source that never emits becomes Failed after [timeoutMillis].
 */
internal fun homeLoadFlow(
    upstream: Flow<HomeUiState>,
    timeoutMillis: Long = HomeLoadTimeoutMillis,
    previous: HomeUiState? = null,
): Flow<HomeUiState> = channelFlow {
    // With content already on screen, keep it: no spinner flash and no timeout failure on a restart.
    if (previous != null) send(previous) else send(HomeUiState(contentState = HomeContentState.Loading))
    val timeout = if (previous == null) {
        launch {
            delay(timeoutMillis)
            send(HomeUiState(contentState = HomeContentState.Failed))
        }
    } else {
        null
    }
    var settled = previous != null
    upstream
        .catch {
            timeout?.cancel()
            settled = true
            send(HomeUiState(contentState = HomeContentState.Failed))
        }
        .collect { content ->
            timeout?.cancel()
            settled = true
            send(content)
        }
    timeout?.cancel()
    // The source ended without ever producing anything: report it instead of loading forever.
    if (!settled) send(HomeUiState(contentState = HomeContentState.Failed))
}

enum class ReadinessStatus {
    MISSING,
    PARTIAL,
    READY,
    NEEDS_SETUP,
    CHECKING,
}

enum class GpsSignalStrength {
    NONE,
    WEAK,
    STRONG,
}

data class HomeUiState(
    val contentState: HomeContentState = HomeContentState.Loading,
    val agentName: String? = null,
    val agentModel: String? = null,
    val agentSummary: String? = null,
    val activeMapName: String? = null,
    val knowledgeSourceCount: Int = 0,
    val libraryPackCount: Int = 0,
    val fieldReadinessItems: List<ReadinessItem> = emptyList(),
    val recentSession: SessionSummary? = null,
    val agentSetupRequired: Boolean = true,
    val location: HomeLocationUi = HomeLocationUi(),
    val readinessSummary: ReadinessSummary = ReadinessSummary(),
    val attention: HomeAttention? = null,
    /** Free space on the device, or null until it has been measured. */
    val freeStorageLabel: String? = null,
    /** Share of storage in use (0..1), or null unless both free and total space were measured. */
    val storageUsedFraction: Float? = null,
)

/** The one thing Home asks the user to fix first, naming the item and linking to it. */
data class HomeAttention(
    val text: String,
    val actionLabel: String,
    val action: HomeAction,
)

data class GpsState(
    val signalStrength: GpsSignalStrength = GpsSignalStrength.NONE,
    val bars: Int = 0,
    val coordinateLabel: String = "--",
    val fixAgeLabel: String = "Updated -- ago",
    val lockLabel: String = "No location",
    val latitude: Double? = null,
    val longitude: Double? = null,
)

data class ReadinessItem(
    val id: String,
    val label: String,
    val status: ReadinessStatus,
    val detail: String? = null,
    val action: HomeAction,
    /** Overrides the status word on the badge when the generic one would mislead. */
    val badgeLabel: String? = null,
)

data class SessionSummary(
    val id: Long,
    val label: String,
)

data class HomeLocationUi(
    val coordinateLabel: String? = null,
    val saveEnabled: Boolean = false,
    val message: String? = null,
    /** Coordinates when known, otherwise "Location off" or "Searching". */
    val summary: String = "",
)

data class ReadinessSummary(
    val label: String = "Ready",
    val status: ReadinessStatus = ReadinessStatus.READY,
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
    val telemetry: GpsTelemetry = GpsTelemetry(),
    val currentLocation: LocationSnapshot? = null,
    val model: HomeModelSnapshot = HomeModelSnapshot(),
    val mapCatalog: OfflineMapCatalogState = OfflineMapCatalogState(),
    val knowledgePackCount: Int = 0,
    val vaultDocumentCount: Int = 0,
    val sessions: List<ChatSessionHistoryItem> = emptyList(),
    val freeStorageBytes: Long? = null,
    val totalStorageBytes: Long? = null,
    val statusMessage: String? = null,
)

internal fun buildHomeUiState(snapshot: HomeSnapshot): HomeUiState {
    val gpsState = deriveGpsState(snapshot)
    val readinessItems = buildReadinessItems(snapshot)
    val readinessSummary = buildReadinessSummary(readinessItems)
    return HomeUiState(
        contentState = HomeContentState.Ready,
        agentName = normalizeHomeAgentName(snapshot.model.agentName),
        agentModel = selectAgentModel(snapshot),
        agentSummary = resolveAgentSummary(snapshot),
        activeMapName = snapshot.mapCatalog.activePack?.pack?.title,
        knowledgeSourceCount = snapshot.knowledgePackCount + snapshot.vaultDocumentCount,
        libraryPackCount = snapshot.knowledgePackCount,
        fieldReadinessItems = readinessItems,
        recentSession = buildRecentSession(snapshot),
        agentSetupRequired = snapshot.model.agentName.isBlank(),
        location = buildLocationUi(snapshot, gpsState),
        readinessSummary = readinessSummary,
        attention = buildHomeAttention(readinessItems, readinessSummary),
        freeStorageLabel = snapshot.freeStorageBytes?.toReadableSize(),
        storageUsedFraction = if (snapshot.freeStorageBytes != null && (snapshot.totalStorageBytes ?: 0L) > 0L) {
            deriveStorageUsedRatio(snapshot.freeStorageBytes, snapshot.totalStorageBytes)
        } else {
            null
        },
    )
}

/** Names the first item that is missing or needs setup and links to it, or null when nothing does. */
internal fun buildHomeAttention(items: List<ReadinessItem>, summary: ReadinessSummary): HomeAttention? {
    if (summary.status != ReadinessStatus.MISSING && summary.status != ReadinessStatus.NEEDS_SETUP) return null
    val pending = items.filter { it.status == ReadinessStatus.MISSING || it.status == ReadinessStatus.NEEDS_SETUP }
    val first = pending.firstOrNull() ?: return null
    val problem = when {
        first.id == "storage" -> "Storage is almost full"
        first.status == ReadinessStatus.NEEDS_SETUP -> "${first.label} needs setup"
        else -> "${first.label} is missing"
    }
    val more = pending.size - 1
    val text = when {
        more <= 0 -> problem
        more == 1 -> "$problem, and 1 more item needs attention"
        else -> "$problem, and $more more items need attention"
    }
    val actionLabel = when (first.action) {
        HomeAction.OpenSettings -> "Open settings"
        HomeAction.OpenCatalog -> "Open Store"
        HomeAction.OpenLibrary -> "Open Library"
        HomeAction.OpenMaps -> "Open Maps"
        else -> "Fix"
    }
    return HomeAttention(text = text, actionLabel = actionLabel, action = first.action)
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
        // The badge already says "Checking", so no second line repeating it.
        snapshot.model.checking -> null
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
            coordinateLabel = "--",
            fixAgeLabel = "Updated -- ago",
            lockLabel = "No location",
            latitude = null,
            longitude = null,
        )
    }

    val ageMillis = (snapshot.nowMillis - currentLocation.capturedAtEpochMillis).coerceAtLeast(0L)
    val accuracy = currentLocation.accuracyMeters?.roundToInt()
    val signalStrength = when {
        ageMillis <= 120_000L && (accuracy ?: Int.MAX_VALUE) <= 12 -> GpsSignalStrength.STRONG
        ageMillis <= 600_000L && (accuracy ?: Int.MAX_VALUE) <= 40 -> GpsSignalStrength.WEAK
        else -> GpsSignalStrength.NONE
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
        coordinateLabel = formatCoordinatePair(currentLocation.latitude, currentLocation.longitude),
        fixAgeLabel = formatFixAgeLabel(ageMillis),
        lockLabel = lockLabel,
        latitude = currentLocation.latitude,
        longitude = currentLocation.longitude,
    )
}

internal fun buildReadinessItems(snapshot: HomeSnapshot): List<ReadinessItem> {
    val mapReady = snapshot.mapCatalog.activePack != null
    val mapAvailable = snapshot.mapCatalog.renderReadyPacks.isNotEmpty()
    val libraryReady = snapshot.knowledgePackCount > 0
    val vaultReady = snapshot.vaultDocumentCount > 0 || snapshot.knowledgePackCount > 0

    val modelStatus = when {
        snapshot.model.checking -> ReadinessStatus.CHECKING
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
    val storageAlmostFull = snapshot.freeStorageBytes != null && snapshot.totalStorageBytes != null &&
        isStorageAlmostFull(storageUsedRatio)
    val storageStatus = when {
        snapshot.freeStorageBytes == null || snapshot.totalStorageBytes == null -> ReadinessStatus.PARTIAL
        isStorageAlmostFull(storageUsedRatio) -> ReadinessStatus.PARTIAL
        storageUsedRatio > 0.6f -> ReadinessStatus.PARTIAL
        else -> ReadinessStatus.READY
    }

    return listOf(
        ReadinessItem(
            id = "ai_model",
            label = "Assistant",
            status = modelStatus,
            action = HomeAction.OpenSettings,
        ),
        ReadinessItem(
            id = "offline_stack",
            label = "Offline content",
            status = offlineStackStatus,
            action = HomeAction.OpenCatalog,
        ),
        ReadinessItem(
            id = "maps",
            label = "Maps",
            status = mapsStatus,
            action = if (mapReady || mapAvailable) HomeAction.OpenMaps else HomeAction.OpenCatalog,
        ),
        ReadinessItem(
            id = "library",
            label = "Library",
            status = if (libraryReady) ReadinessStatus.READY else ReadinessStatus.MISSING,
            action = HomeAction.OpenLibrary,
        ),
        ReadinessItem(
            id = "vault",
            label = "Knowledge",
            status = if (vaultReady) ReadinessStatus.READY else ReadinessStatus.MISSING,
            action = HomeAction.OpenVault,
        ),
        ReadinessItem(
            id = "storage",
            label = "Storage",
            status = storageStatus,
            detail = snapshot.freeStorageBytes?.toReadableSize(),
            action = if (storageAlmostFull) HomeAction.OpenLibrary else HomeAction.OpenCatalog,
            badgeLabel = if (storageAlmostFull) "Almost full" else null,
        ),
    )
}

internal fun buildReadinessSummary(items: List<ReadinessItem>): ReadinessSummary {
    val missingCount = items.count { it.status == ReadinessStatus.MISSING }
    val setupCount = items.count { it.status == ReadinessStatus.NEEDS_SETUP }
    val partialCount = items.count { it.status == ReadinessStatus.PARTIAL }
    return when {
        missingCount > 0 -> ReadinessSummary(
            label = if (missingCount == 1) "1 item missing" else "$missingCount items missing",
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
    val hasFix = gpsState.latitude != null && gpsState.longitude != null
    return HomeLocationUi(
        coordinateLabel = if (hasFix) gpsState.coordinateLabel else null,
        saveEnabled = hasFix,
        message = snapshot.statusMessage,
        summary = when {
            hasFix -> gpsState.coordinateLabel
            !snapshot.telemetry.permissionGranted || !snapshot.telemetry.providerEnabled -> "Location off"
            else -> "Searching"
        },
    )
}

/** One threshold for the Home storage bar colour and the Storage readiness item. */
internal const val STORAGE_ALMOST_FULL_RATIO = 0.8f

internal fun isStorageAlmostFull(usedRatio: Float?): Boolean =
    usedRatio != null && usedRatio > STORAGE_ALMOST_FULL_RATIO

internal fun deriveStorageUsedRatio(freeBytes: Long?, totalBytes: Long?): Float {
    if (freeBytes == null || totalBytes == null || totalBytes <= 0L) {
        return 0f
    }
    val used = 1f - (freeBytes.toFloat() / totalBytes.toFloat())
    return used.coerceIn(0f, 1f)
}

internal fun formatHomeTime(nowMillis: Long): String = Instant.ofEpochMilli(nowMillis)
    .atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("HH:mm"))

internal fun formatCoordinatePair(latitude: Double, longitude: Double): String {
    val latHemisphere = if (latitude >= 0.0) "N" else "S"
    val lonHemisphere = if (longitude >= 0.0) "E" else "W"
    val latLabel = String.format(Locale.US, "%.4f", abs(latitude))
    val lonLabel = String.format(Locale.US, "%.4f", abs(longitude))
    return "${latLabel}\u00B0 $latHemisphere  ${lonLabel}\u00B0 $lonHemisphere"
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

private fun normalizeHomeAgentName(agentName: String): String? {
    val normalized = agentName.trim()
    return when {
        normalized.isBlank() -> null
        normalized.equals(LEGACY_HOME_AGENT_NAME, ignoreCase = true) -> DEFAULT_HOME_AGENT_NAME
        else -> normalized
    }
}
