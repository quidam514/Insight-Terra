package com.vasyl.survivalai.app.home

/** Live device values the screen reads itself (clock and battery), null while unknown. */
private const val PERCENT_MAX = 100

internal data class HomeDeviceStatus(
    val timeLabel: String? = null,
    val dateLabel: String? = null,
    val batteryPercent: Int? = null,
)

internal data class DeviceSummaryItem(val id: String, val label: String, val value: String)

/** Time, battery, location and free storage in that order, leaving out anything unknown. */
internal fun deviceSummaryItems(status: HomeDeviceStatus, state: HomeUiState): List<DeviceSummaryItem> = buildList {
    status.timeLabel?.takeIf { it.isNotBlank() }?.let { add(DeviceSummaryItem("time", "Time", it)) }
    status.batteryPercent?.takeIf { it in 0..PERCENT_MAX }?.let { add(DeviceSummaryItem("battery", "Battery", "$it%")) }
    state.location.summary.takeIf { it.isNotBlank() }?.let { add(DeviceSummaryItem("location", "Location", it)) }
    state.freeStorageLabel?.takeIf { it.isNotBlank() }?.let { add(DeviceSummaryItem("storage", "Storage", "$it free")) }
}

/** Battery level as a whole percent, or null when the system reports no usable level. */
internal fun batteryPercentOf(level: Int, scale: Int): Int? =
    if (level < 0 || scale <= 0) null else (level * PERCENT_MAX / scale).coerceIn(0, PERCENT_MAX)

internal fun formatHomeDate(nowMillis: Long): String = java.time.Instant.ofEpochMilli(nowMillis)
    .atZone(java.time.ZoneId.systemDefault())
    .format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM", java.util.Locale.getDefault()))
