@file:Suppress("MagicNumber")

package com.vasyl.survivalai.app.home

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

/** Upper bound on drawn points, so the per-frame work stays a few hundred pair checks. */
internal const val MESH_NODE_COUNT = 28

private const val MAX_AMPLITUDE = 0.09

/**
 * Normalised (0..1) positions of the mesh points at [timeSeconds], as interleaved x, y pairs.
 *
 * Every point orbits its own centre on a slow Lissajous path, so the result is a pure function of
 * time: the same input always gives the same output, nothing drifts out of bounds however large the
 * time value gets, and a resize only rescales the picture instead of moving the points.
 */
internal fun meshPositions(timeSeconds: Double, count: Int = MESH_NODE_COUNT): FloatArray {
    val positions = FloatArray(count * 2)
    for (index in 0 until count) {
        val ampX = MAX_AMPLITUDE * (0.4 + 0.6 * unit(index, 1))
        val ampY = MAX_AMPLITUDE * (0.4 + 0.6 * unit(index, 2))
        val centreX = ampX + (1.0 - 2.0 * ampX) * unit(index, 3)
        val centreY = ampY + (1.0 - 2.0 * ampY) * unit(index, 4)
        // 0.003 to 0.008 cycles per second: one lap takes between two and five minutes.
        val speedX = 0.003 + 0.005 * unit(index, 5)
        val speedY = 0.003 + 0.005 * unit(index, 6)
        val phaseX = 2.0 * PI * unit(index, 7)
        val phaseY = 2.0 * PI * unit(index, 8)
        positions[index * 2] = (centreX + ampX * sin(2.0 * PI * speedX * timeSeconds + phaseX))
            .coerceIn(0.0, 1.0).toFloat()
        positions[index * 2 + 1] = (centreY + ampY * sin(2.0 * PI * speedY * timeSeconds + phaseY))
            .coerceIn(0.0, 1.0).toFloat()
    }
    return positions
}

/**
 * Calls [onLink] for every pair of points closer than [maxDistancePx] on a canvas of the given size.
 * The pair is reported once with a < b, and a pair exactly at the threshold is not linked.
 */
internal inline fun forEachMeshLink(
    positions: FloatArray,
    widthPx: Float,
    heightPx: Float,
    maxDistancePx: Float,
    onLink: (a: Int, b: Int, distancePx: Float) -> Unit,
) {
    val count = positions.size / 2
    for (a in 0 until count) {
        for (b in a + 1 until count) {
            val distance = hypot(
                (positions[a * 2] - positions[b * 2]) * widthPx,
                (positions[a * 2 + 1] - positions[b * 2 + 1]) * heightPx,
            )
            if (distance < maxDistancePx) onLink(a, b, distance)
        }
    }
}

/** 1 for touching points, fading to 0 at [maxDistancePx]. */
internal fun meshLinkStrength(distancePx: Float, maxDistancePx: Float): Float =
    if (maxDistancePx <= 0f) 0f else (1f - distancePx / maxDistancePx).coerceIn(0f, 1f)

/** Deterministic pseudo-random value in 0..1 for a node and a purpose. */
private fun unit(index: Int, salt: Int): Double {
    var h = (index * 0x9E3779B1L + salt * 0x85EBCA6BL) and 0xFFFFFFFFL
    h = (h xor (h ushr 15)) * 0x2C1B3C6DL and 0xFFFFFFFFL
    h = (h xor (h ushr 12)) * 0x297A2D39L and 0xFFFFFFFFL
    h = h xor (h ushr 15)
    return (h and 0xFFFFFFL).toDouble() / 0x1000000.toDouble()
}
