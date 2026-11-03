package com.vasyl.survivalai.app.home

import kotlin.math.hypot
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMeshGeometryTest {

    @Test
    fun nodeCountIsBounded() {
        assertTrue(MESH_NODE_COUNT in 1..32)
        assertEquals(MESH_NODE_COUNT * 2, meshPositions(0.0).size)
    }

    @Test
    fun nodesStayInsideTheUnitSquareOverLongTimes() {
        val times = listOf(0.0, 0.016, 1.0, 59.9, 3_600.0, 86_400.0, 86_400.0 * 365, 1.0e9)
        times.forEach { time ->
            meshPositions(time).forEachIndexed { index, value ->
                assertTrue("t=$time index=$index value=$value", value in 0f..1f)
            }
        }
    }

    @Test
    fun sameInputsGiveTheSameOutput() {
        assertArrayEquals(meshPositions(123.456), meshPositions(123.456), 0f)
    }

    @Test
    fun nodesDriftButOnlySlowly() {
        val before = meshPositions(10.0)
        val after = meshPositions(11.0)
        assertFalse(before.contentEquals(after))
        // Calm drift: over one second no node moves more than about a third of a percent of the screen.
        before.indices.forEach { assertTrue(kotlin.math.abs(before[it] - after[it]) < 0.004f) }
        assertNotEquals(meshPositions(0.0).toList(), meshPositions(60.0).toList())
    }

    @Test
    fun positionsDoNotDependOnTheCanvasSize() {
        // Positions are normalised, so a resize only rescales them when drawing.
        val positions = meshPositions(5.0)
        assertTrue(positions.all { it in 0f..1f })
    }

    @Test
    fun linksExistOnlyBelowTheDistanceThreshold() {
        val width = 400f
        val height = 800f
        val max = 120f
        val positions = meshPositions(7.0)
        val links = mutableListOf<Triple<Int, Int, Float>>()
        forEachMeshLink(positions, width, height, max) { a, b, distance -> links += Triple(a, b, distance) }

        links.forEach { (a, b, distance) ->
            assertTrue(a < b)
            assertTrue(distance < max)
            val expected = hypot(
                (positions[a * 2] - positions[b * 2]) * width,
                (positions[a * 2 + 1] - positions[b * 2 + 1]) * height,
            )
            assertEquals(expected, distance, 0.01f)
        }
        var brute = 0
        for (a in 0 until positions.size / 2) {
            for (b in a + 1 until positions.size / 2) {
                val d = hypot(
                    (positions[a * 2] - positions[b * 2]) * width,
                    (positions[a * 2 + 1] - positions[b * 2 + 1]) * height,
                )
                if (d < max) brute++
            }
        }
        assertEquals(brute, links.size)
    }

    @Test
    fun aPairExactlyAtTheThresholdIsNotLinked() {
        val positions = floatArrayOf(0f, 0f, 0.5f, 0f)
        var count = 0
        forEachMeshLink(positions, widthPx = 200f, heightPx = 100f, maxDistancePx = 100f) { _, _, _ -> count++ }
        assertEquals(0, count)
        forEachMeshLink(positions, widthPx = 200f, heightPx = 100f, maxDistancePx = 100.5f) { _, _, _ -> count++ }
        assertEquals(1, count)
    }

    @Test
    fun linkStrengthFadesWithDistance() {
        assertEquals(1f, meshLinkStrength(0f, 100f), 0f)
        assertEquals(0.5f, meshLinkStrength(50f, 100f), 0.001f)
        assertEquals(0f, meshLinkStrength(100f, 100f), 0f)
        assertEquals(0f, meshLinkStrength(250f, 100f), 0f)
    }
}
