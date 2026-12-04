package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The path-following glow's stroke steps (27.b.8.7.10): the strokes centred on an edge's path sum,
 * at any distance from the boundary, to the measured curve's own value at the inner edge of the
 * step that distance stands in — so the band the strokes lay has the curve's reach and falloff,
 * on the corner arcs as on the straight run.
 */
class GlowStrokeStepsTest {

    private fun cumulativeAt(steps: List<Pair<Float, Float>>, distance: Float): Float =
        steps.filter { it.first > distance }.sumOf { it.second.toDouble() }.toFloat()

    @Test fun `steps telescope to the full edge alpha`() {
        val steps = glowStrokeSteps(.2f, listOf(0f to 1f, 1f to .5f, 2f to 0f))
        assertEquals(.2f, steps.sumOf { it.second.toDouble() }.toFloat(), 1e-4f)
    }

    @Test fun `the widest reach is the table length`() {
        val steps = glowStrokeSteps(.2f, listOf(0f to 1f, 3f to .4f, 7f to 0f))
        assertEquals(7f, steps.maxOf { it.first }, 1e-4f)
    }

    @Test fun `cumulative alpha past a stop matches the curve at its inner edge`() {
        val stops = listOf(0f to 1f, .75f to .75f, 1.5f to .42f, 7f to 0f)
        val steps = glowStrokeSteps(.14f, stops)
        assertEquals(.14f * .75f, cumulativeAt(steps, .75f), 1e-4f)
        assertEquals(.14f * .42f, cumulativeAt(steps, 1.5f), 1e-4f)
        assertEquals(0f, cumulativeAt(steps, 7f), 1e-4f)
    }

    @Test fun `the measured top curve takes nine strokes over its seven points`() {
        val top = listOf(
            0f to 1f, .75f to .75f, 1.5f to .42f, 2.3f to .29f, 3f to .18f,
            3.8f to .13f, 4.6f to .10f, 5.4f to .055f, 6.2f to .02f, 7f to 0f,
        )
        val steps = glowStrokeSteps(.14f, top)
        assertEquals(9, steps.size)
        assertEquals(7f, steps.maxOf { it.first }, 1e-4f)
        assertEquals(.14f, steps.sumOf { it.second.toDouble() }.toFloat(), 1e-4f)
    }

    @Test fun `stops in any order lay the same steps`() {
        val sorted = glowStrokeSteps(.2f, listOf(0f to 1f, 1f to .5f, 2f to 0f))
        val shuffled = glowStrokeSteps(.2f, listOf(2f to 0f, 0f to 1f, 1f to .5f))
        assertEquals(sorted, shuffled)
    }

    @Test fun `a spent alpha lays no strokes`() {
        assertTrue(glowStrokeSteps(0f, listOf(0f to 1f, 2f to 0f)).isEmpty())
    }

    @Test fun `an empty table lays no strokes`() {
        assertTrue(glowStrokeSteps(.2f, emptyList()).isEmpty())
    }
}
