package com.vasyl.survivalai.core.common.model

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

fun Long.toReadableSize(): String {
    if (this <= 0L) return "Pending"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroup = (ln(toDouble()) / ln(1024.0)).toInt().coerceAtMost(units.lastIndex)
    val value = this / 1024.0.pow(digitGroup.toDouble())
    return String.format(Locale.US, "%.1f %s", value, units[digitGroup])
}

fun Double.toReadableStat(suffix: String = "GB"): String = String.format(Locale.US, "%.1f %s", this, suffix)
