package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.RecentMapPlaceSummary
import com.vasyl.survivalai.core.common.model.SavedMapTrack
import com.vasyl.survivalai.core.common.model.SavedMapTrackSummary
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.haversineDistanceMeters
import com.vasyl.survivalai.core.common.model.isValidLatitude
import com.vasyl.survivalai.core.common.model.isValidLocationSnapshot
import com.vasyl.survivalai.core.common.model.isValidLongitude
import com.vasyl.survivalai.core.common.model.totalTrailDistanceMeters
import com.vasyl.survivalai.core.data.db.dao.MapsDao
import com.vasyl.survivalai.core.data.db.entity.SavedLocationEntity
import com.vasyl.survivalai.core.storage.StorageManager
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class MapsRepository @Inject constructor(
    private val mapsDao: MapsDao,
    private val storageManager: StorageManager,
) {
    private val backtrackMutex = Mutex()
    private val backtrackFile: File by lazy {
        File(storageManager.mapsDirectory(), "backtrack_trail.csv").apply {
            parentFile?.mkdirs()
            if (!exists()) {
                createNewFile()
            }
        }
    }
    private val recentSearchMutex = Mutex()
    private val recentSearchFile: File by lazy {
        File(storageManager.mapsDirectory(), "recent_map_searches.json").apply {
            parentFile?.mkdirs()
            if (!exists()) {
                writeText("[]")
            }
        }
    }
    private val navigationOverrideMutex = Mutex()
    private val navigationOverrideFile: File by lazy {
        File(storageManager.mapsDirectory(), "navigation_override.json").apply {
            parentFile?.mkdirs()
            if (!exists()) {
                writeText("{}")
            }
        }
    }
    private val savedTracksMutex = Mutex()
    private val savedTracksFile: File by lazy {
        File(storageManager.mapsDirectory(), "saved_tracks.json").apply {
            parentFile?.mkdirs()
            if (!exists()) {
                writeText("[]")
            }
        }
    }
    private val backtrackTrail = MutableStateFlow(emptyList<LocationSnapshot>())
    private val recentSearches = MutableStateFlow(emptyList<RecentMapPlaceSummary>())
    private val navigationOverride = MutableStateFlow<RecentMapPlaceSummary?>(null)
    private val savedTracks = MutableStateFlow(emptyList<SavedMapTrack>())
    private val seedsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startupSeed = CompletableDeferred<Unit>()

    init {
        seedsScope.launch {
            backtrackTrail.value = loadBacktrackTrail()
            recentSearches.value = loadRecentSearches()
            navigationOverride.value = loadNavigationOverride()
            savedTracks.value = loadSavedTracks()
            startupSeed.complete(Unit)
        }
    }

    /**
     * Completes once the file-backed state flows hold their persisted values.
     * Mutators await this gate so they never write back from unseeded state.
     */
    internal suspend fun awaitStartupSeed() = startupSeed.await()

    fun observeSavedLocations(): Flow<List<SavedLocationSummary>> = mapsDao.observeAll().map { locations ->
        locations.filter(::isValidSavedLocationEntity).map {
            SavedLocationSummary(
                id = it.id,
                title = it.title,
                note = it.note,
                category = it.category,
                latitude = it.latitude,
                longitude = it.longitude,
                capturedAtEpochMillis = it.capturedAt,
            )
        }
    }

    fun observeBacktrackTrail(): StateFlow<List<LocationSnapshot>> = backtrackTrail

    fun observeRecentSearches(): StateFlow<List<RecentMapPlaceSummary>> = recentSearches

    fun observeNavigationOverride(): StateFlow<RecentMapPlaceSummary?> = navigationOverride

    fun observeSavedTracks(): Flow<List<SavedMapTrackSummary>> = savedTracks.map { tracks ->
        tracks.map(SavedMapTrack::summary)
            .sortedByDescending(SavedMapTrackSummary::savedAtEpochMillis)
    }

    suspend fun saveLocation(
        title: String,
        note: String,
        snapshot: LocationSnapshot,
        category: String = "",
    ) {
        saveLocation(
            title = title,
            note = note,
            category = category,
            latitude = snapshot.latitude,
            longitude = snapshot.longitude,
            capturedAtEpochMillis = snapshot.capturedAtEpochMillis,
        )
    }

    suspend fun saveLocation(
        title: String,
        note: String,
        category: String = "",
        latitude: Double,
        longitude: Double,
        capturedAtEpochMillis: Long = System.currentTimeMillis(),
    ) {
        require(isValidLatitude(latitude)) { "Latitude must be between -90 and 90 degrees." }
        require(isValidLongitude(longitude)) { "Longitude must be between -180 and 180 degrees." }
        require(capturedAtEpochMillis > 0L) { "Location capture time must be valid." }
        val existingTitles = mapsDao.observeAll().first()
            .filter(::isValidSavedLocationEntity)
            .map(SavedLocationEntity::title)
        mapsDao.insert(
            SavedLocationEntity(
                title = uniqueSavedLocationTitle(title, existingTitles),
                note = note.trim(),
                category = category.trim(),
                latitude = latitude,
                longitude = longitude,
                capturedAt = capturedAtEpochMillis,
            ),
        )
    }

    suspend fun deleteLocation(locationId: Long) {
        mapsDao.deleteById(locationId)
    }

    suspend fun updateLocation(
        locationId: Long,
        title: String,
        note: String,
        category: String,
    ) {
        val existingTitles = mapsDao.observeAll().first()
            .filterNot { it.id == locationId }
            .filter(::isValidSavedLocationEntity)
            .map(SavedLocationEntity::title)
        mapsDao.updateLocation(
            locationId = locationId,
            title = uniqueSavedLocationTitle(title, existingTitles),
            note = note.trim(),
            category = category.trim(),
        )
    }

    suspend fun recordRecentSearch(place: RecentMapPlaceSummary) = withContext(Dispatchers.IO) {
        startupSeed.await()
        recentSearchMutex.withLock {
            val updated = updateRecentMapSearches(
                existing = recentSearches.value,
                candidate = place.copy(recordedAtEpochMillis = System.currentTimeMillis()),
            )
            recentSearchFile.writeText(serializeRecentSearches(updated))
            recentSearches.value = updated
        }
    }

    suspend fun clearRecentSearches() = withContext(Dispatchers.IO) {
        startupSeed.await()
        recentSearchMutex.withLock {
            recentSearchFile.writeText("[]")
            recentSearches.value = emptyList()
        }
    }

    suspend fun setNavigationOverride(target: RecentMapPlaceSummary?) = withContext(Dispatchers.IO) {
        startupSeed.await()
        navigationOverrideMutex.withLock {
            navigationOverrideFile.writeText(serializeNavigationOverride(target))
            navigationOverride.value = target
        }
    }

    suspend fun saveTrack(
        title: String,
        points: List<LocationSnapshot>,
        sourceLabel: String = "",
    ): SavedMapTrackSummary = withContext(Dispatchers.IO) {
        require(points.isNotEmpty()) { "Cannot save an empty track." }
        startupSeed.await()
        savedTracksMutex.withLock {
            val normalizedPoints = points.sortedBy(LocationSnapshot::capturedAtEpochMillis)
            val savedAt = System.currentTimeMillis()
            val track = SavedMapTrack(
                summary = SavedMapTrackSummary(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    pointCount = normalizedPoints.size,
                    distanceMeters = totalTrailDistanceMeters(normalizedPoints),
                    startedAtEpochMillis = normalizedPoints.firstOrNull()?.capturedAtEpochMillis,
                    endedAtEpochMillis = normalizedPoints.lastOrNull()?.capturedAtEpochMillis,
                    savedAtEpochMillis = savedAt,
                    sourceLabel = sourceLabel,
                ),
                points = normalizedPoints,
            )
            val updated = listOf(track) + savedTracks.value.filterNot { current ->
                current.summary.id == track.summary.id
            }
            savedTracksFile.writeText(serializeSavedTracks(updated))
            savedTracks.value = updated
            track.summary
        }
    }

    suspend fun loadSavedTrack(trackId: String): SavedMapTrack? = withContext(Dispatchers.IO) {
        startupSeed.await()
        savedTracksMutex.withLock {
            savedTracks.value.firstOrNull { track -> track.summary.id == trackId }
        }
    }

    suspend fun updateSavedTrackTitle(
        trackId: String,
        title: String,
    ): SavedMapTrackSummary? = withContext(Dispatchers.IO) {
        startupSeed.await()
        savedTracksMutex.withLock {
            val updated = savedTracks.value.map { track ->
                if (track.summary.id == trackId) {
                    track.copy(
                        summary = track.summary.copy(title = title),
                    )
                } else {
                    track
                }
            }
            if (updated == savedTracks.value) {
                null
            } else {
                savedTracksFile.writeText(serializeSavedTracks(updated))
                savedTracks.value = updated
                updated.firstNotNullOfOrNull { track ->
                    track.summary.takeIf { summary -> summary.id == trackId }
                }
            }
        }
    }

    suspend fun deleteSavedTrack(trackId: String): Boolean = withContext(Dispatchers.IO) {
        startupSeed.await()
        savedTracksMutex.withLock {
            val updated = savedTracks.value.filterNot { track -> track.summary.id == trackId }
            if (updated.size == savedTracks.value.size) {
                false
            } else {
                savedTracksFile.writeText(serializeSavedTracks(updated))
                savedTracks.value = updated
                true
            }
        }
    }

    suspend fun recordBacktrackPoint(snapshot: LocationSnapshot): Boolean = withContext(Dispatchers.IO) {
        startupSeed.await()
        backtrackMutex.withLock {
            val current = backtrackTrail.value
            val last = current.lastOrNull()
            if (!shouldRecordBacktrackPoint(last, snapshot)) {
                return@withLock false
            }

            val updated = (current + snapshot).takeLast(MAX_BACKTRACK_POINTS)
            if (updated.size == current.size + 1 && updated.size < MAX_BACKTRACK_POINTS) {
                backtrackFile.appendText(snapshot.toCsvLine() + "\n")
            } else {
                backtrackFile.writeText(updated.joinToString(separator = "\n") { it.toCsvLine() })
            }
            backtrackTrail.value = updated
            true
        }
    }

    suspend fun clearBacktrackTrail() = withContext(Dispatchers.IO) {
        startupSeed.await()
        backtrackMutex.withLock {
            backtrackFile.writeText("")
            backtrackTrail.value = emptyList()
        }
    }

    suspend fun replaceBacktrackTrail(points: List<LocationSnapshot>) = withContext(Dispatchers.IO) {
        startupSeed.await()
        backtrackMutex.withLock {
            val normalized = points
                .sortedBy(LocationSnapshot::capturedAtEpochMillis)
                .takeLast(MAX_BACKTRACK_POINTS)
            backtrackFile.writeText(normalized.joinToString(separator = "\n") { it.toCsvLine() })
            backtrackTrail.value = normalized
        }
    }

    private fun shouldRecordBacktrackPoint(
        last: LocationSnapshot?,
        candidate: LocationSnapshot,
    ): Boolean {
        if (last == null) return true
        if (candidate.capturedAtEpochMillis <= last.capturedAtEpochMillis) return false
        val elapsed = candidate.capturedAtEpochMillis - last.capturedAtEpochMillis
        val distance = haversineDistanceMeters(
            latitudeA = last.latitude,
            longitudeA = last.longitude,
            latitudeB = candidate.latitude,
            longitudeB = candidate.longitude,
        )
        return distance >= MIN_BACKTRACK_DISTANCE_METERS || elapsed >= MIN_BACKTRACK_INTERVAL_MS
    }

    private fun loadBacktrackTrail(): List<LocationSnapshot> = runCatching {
        backtrackFile.takeIf(File::exists)
            ?.readLines()
            ?.mapNotNull(::parseBacktrackPoint)
            ?.takeLast(MAX_BACKTRACK_POINTS)
            .orEmpty()
    }.getOrDefault(emptyList())

    private fun loadRecentSearches(): List<RecentMapPlaceSummary> = runCatching {
        val payload = recentSearchFile.takeIf(File::exists)?.readText().orEmpty()
        if (payload.isBlank()) {
            emptyList()
        } else {
            parseRecentSearches(payload)
        }
    }.getOrDefault(emptyList())

    private fun loadNavigationOverride(): RecentMapPlaceSummary? = runCatching {
        val payload = navigationOverrideFile.takeIf(File::exists)?.readText().orEmpty()
        if (payload.isBlank()) {
            null
        } else {
            parseNavigationOverride(payload)
        }
    }.getOrNull()

    private fun loadSavedTracks(): List<SavedMapTrack> = runCatching {
        val payload = savedTracksFile.takeIf(File::exists)?.readText().orEmpty()
        if (payload.isBlank()) {
            emptyList()
        } else {
            parseSavedTracks(payload)
        }
    }.getOrDefault(emptyList())

    private fun parseBacktrackPoint(line: String): LocationSnapshot? {
        val parts = line.split(',')
        if (parts.size < 5) return null
        return runCatching {
            LocationSnapshot(
                latitude = parts[1].toDouble(),
                longitude = parts[2].toDouble(),
                accuracyMeters = parts[3].takeIf(String::isNotBlank)?.toFloat(),
                capturedAtEpochMillis = parts[0].toLong(),
                altitudeMeters = parts[4].takeIf(String::isNotBlank)?.toDouble(),
            )
        }.getOrNull()
    }

    private fun LocationSnapshot.toCsvLine(): String = listOf(
        capturedAtEpochMillis.toString(),
        latitude.toString(),
        longitude.toString(),
        accuracyMeters?.toString().orEmpty(),
        altitudeMeters?.toString().orEmpty(),
    ).joinToString(separator = ",")

    private companion object {
        const val MIN_BACKTRACK_DISTANCE_METERS = 12.0
        const val MIN_BACKTRACK_INTERVAL_MS = 60_000L
        const val MAX_BACKTRACK_POINTS = 2_000
    }
}

private const val MAX_RECENT_SEARCHES = 8

internal fun updateRecentMapSearches(
    existing: List<RecentMapPlaceSummary>,
    candidate: RecentMapPlaceSummary,
): List<RecentMapPlaceSummary> = buildList {
    add(candidate)
    addAll(
        existing.filterNot { current ->
            current.id != null && current.id == candidate.id ||
                (
                    current.title == candidate.title &&
                        current.latitude == candidate.latitude &&
                        current.longitude == candidate.longitude
                    )
        },
    )
}.take(MAX_RECENT_SEARCHES)

private fun serializeRecentSearches(searches: List<RecentMapPlaceSummary>): String = JSONArray().apply {
    searches.forEach { search ->
        put(serializeRecentMapPlace(search))
    }
}.toString(2)

private fun parseRecentSearches(payload: String): List<RecentMapPlaceSummary> {
    val root = JSONArray(payload)
    return buildList {
        for (index in 0 until root.length()) {
            val item = root.optJSONObject(index) ?: continue
            parseRecentMapPlace(item)?.let(::add)
        }
    }
}

private fun serializeNavigationOverride(target: RecentMapPlaceSummary?): String = target
    ?.let(::serializeRecentMapPlace)
    ?.toString(2)
    ?: "{}"

private fun parseNavigationOverride(payload: String): RecentMapPlaceSummary? {
    val root = JSONObject(payload)
    if (!root.has("title")) return null
    return parseRecentMapPlace(root)
}

private fun serializeSavedTracks(tracks: List<SavedMapTrack>): String = JSONArray().apply {
    tracks.forEach { track ->
        put(
            JSONObject().apply {
                put(
                    "summary",
                    JSONObject().apply {
                        put("id", track.summary.id)
                        put("title", track.summary.title)
                        put("pointCount", track.summary.pointCount)
                        put("distanceMeters", track.summary.distanceMeters)
                        put("startedAtEpochMillis", track.summary.startedAtEpochMillis)
                        put("endedAtEpochMillis", track.summary.endedAtEpochMillis)
                        put("savedAtEpochMillis", track.summary.savedAtEpochMillis)
                        put("sourceLabel", track.summary.sourceLabel)
                    },
                )
                put(
                    "points",
                    JSONArray().apply {
                        track.points.forEach { point ->
                            put(serializeLocationSnapshot(point))
                        }
                    },
                )
            },
        )
    }
}.toString(2)

private fun parseSavedTracks(payload: String): List<SavedMapTrack> {
    val root = JSONArray(payload)
    return buildList {
        for (index in 0 until root.length()) {
            val item = root.optJSONObject(index) ?: continue
            val summary = item.optJSONObject("summary")?.let(::parseSavedTrackSummary) ?: continue
            val points = item.optJSONArray("points")?.let(::parseLocationSnapshots).orEmpty()
            if (points.isNotEmpty()) {
                add(SavedMapTrack(summary = summary, points = points))
            }
        }
    }
}

private fun parseSavedTrackSummary(item: JSONObject): SavedMapTrackSummary? {
    val id = item.optString("id")
    val title = item.optString("title")
    if (id.isBlank() || title.isBlank()) return null
    return SavedMapTrackSummary(
        id = id,
        title = title,
        pointCount = item.optInt("pointCount"),
        distanceMeters = item.optDouble("distanceMeters"),
        startedAtEpochMillis = item.takeIf { !it.isNull("startedAtEpochMillis") }
            ?.optLong("startedAtEpochMillis"),
        endedAtEpochMillis = item.takeIf { !it.isNull("endedAtEpochMillis") }
            ?.optLong("endedAtEpochMillis"),
        savedAtEpochMillis = item.optLong("savedAtEpochMillis", System.currentTimeMillis()),
        sourceLabel = item.optString("sourceLabel"),
    )
}

private fun serializeLocationSnapshot(snapshot: LocationSnapshot): JSONObject = JSONObject().apply {
    put("latitude", snapshot.latitude)
    put("longitude", snapshot.longitude)
    put("accuracyMeters", snapshot.accuracyMeters)
    put("capturedAtEpochMillis", snapshot.capturedAtEpochMillis)
    put("altitudeMeters", snapshot.altitudeMeters)
}

private fun parseLocationSnapshots(items: JSONArray): List<LocationSnapshot> = buildList {
    for (index in 0 until items.length()) {
        val item = items.optJSONObject(index) ?: continue
        if (!item.has("latitude") || !item.has("longitude") || !item.has("capturedAtEpochMillis")) continue
        add(
            LocationSnapshot(
                latitude = item.optDouble("latitude"),
                longitude = item.optDouble("longitude"),
                accuracyMeters = item.takeIf { !it.isNull("accuracyMeters") }
                    ?.optDouble("accuracyMeters")
                    ?.toFloat(),
                capturedAtEpochMillis = item.optLong("capturedAtEpochMillis"),
                altitudeMeters = item.takeIf { !it.isNull("altitudeMeters") }
                    ?.optDouble("altitudeMeters"),
            ),
        )
    }
}

private fun serializeRecentMapPlace(search: RecentMapPlaceSummary): JSONObject = JSONObject().apply {
    put("id", search.id)
    put("title", search.title)
    put("subtitle", search.subtitle)
    put("note", search.note)
    put("category", search.category)
    put("latitude", search.latitude)
    put("longitude", search.longitude)
    put("source", search.source)
    put("capturedAtEpochMillis", search.capturedAtEpochMillis)
    put("recordedAtEpochMillis", search.recordedAtEpochMillis)
}

private fun parseRecentMapPlace(item: JSONObject): RecentMapPlaceSummary? {
    if (!item.has("latitude") || !item.has("longitude")) return null
    return RecentMapPlaceSummary(
        id = item.takeIf { !it.isNull("id") }?.optLong("id"),
        title = item.optString("title"),
        subtitle = item.optString("subtitle"),
        note = item.optString("note"),
        category = item.optString("category"),
        latitude = item.optDouble("latitude"),
        longitude = item.optDouble("longitude"),
        source = item.optString("source"),
        capturedAtEpochMillis = item.takeIf { !it.isNull("capturedAtEpochMillis") }
            ?.optLong("capturedAtEpochMillis"),
        recordedAtEpochMillis = item.optLong(
            "recordedAtEpochMillis",
            System.currentTimeMillis(),
        ),
    )
}

private const val DEFAULT_SAVED_LOCATION_TITLE = "Untitled place"

private fun isValidSavedLocationEntity(location: SavedLocationEntity): Boolean =
    LocationSnapshot(
        latitude = location.latitude,
        longitude = location.longitude,
        accuracyMeters = null,
        capturedAtEpochMillis = location.capturedAt,
    ).isValidLocationSnapshot()

private fun uniqueSavedLocationTitle(
    requestedTitle: String,
    existingTitles: List<String>,
): String {
    val baseTitle = requestedTitle.trim().ifBlank { DEFAULT_SAVED_LOCATION_TITLE }
    val existing = existingTitles.map { it.trim().lowercase() }.toSet()
    if (baseTitle.lowercase() !in existing) return baseTitle

    var index = 2
    while (true) {
        val candidate = "$baseTitle ($index)"
        if (candidate.lowercase() !in existing) return candidate
        index += 1
    }
}
