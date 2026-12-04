package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The path-following glow's stroke steps (27.b.8.7.10, held again in 27.b.8.7.12): the strokes
 * centred on an edge's path sum, at any distance from the boundary, to the measured curve's own
 * value at the inner edge of the step that distance stands in — so the band the strokes lay has
 * the curve's reach and falloff, on the corner arcs as on the straight run.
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

    @Test fun `a curve cut short pins its widest reach to the cut`() {
        val cut = listOf(0f to 1f, .75f to .75f, 6.5f to 0f)
        val steps = glowStrokeSteps(.13f, cut)
        assertEquals(6.5f, steps.maxOf { it.first }, 1e-4f)
        assertEquals(.13f, steps.sumOf { it.second.toDouble() }.toFloat(), 1e-4f)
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

/**
 * The tapers the path glow rides its arcs on (27.b.8.7.12, rim spec §12 and §14): the boxes'
 * light eases down the Duo's measured decay as it turns a corner, and the rail cap's light holds
 * its flat run instead. The two curves are different tables and must never be laid for each other.
 */
class GlowTaperTest {

    @Test fun `the box taper stands whole at the tangent point`() {
        assertEquals(1f, glowTaperAt(FOLIO_GLOW_ARC_TAPER_STOPS, 0f), 1e-4f)
    }

    @Test fun `the box taper follows the measured decay down the arc`() {
        assertEquals(.76f, glowTaperAt(FOLIO_GLOW_ARC_TAPER_STOPS, 14.5f), 1e-4f)
        assertEquals(.45f, glowTaperAt(FOLIO_GLOW_ARC_TAPER_STOPS, 29.5f), 1e-4f)
        assertEquals(.70f, glowTaperAt(FOLIO_GLOW_ARC_TAPER_STOPS, 17f), 1e-3f)
    }

    @Test fun `the box taper holds its tail past the measured arc`() {
        assertEquals(.40f, glowTaperAt(FOLIO_GLOW_ARC_TAPER_STOPS, 60f), 1e-4f)
    }

    @Test fun `the rail taper never leaves its flat band`() {
        var s = 0f
        while (s <= 80f) {
            val v = glowTaperAt(FOLIO_GLOW_RAIL_TAPER_STOPS, s)
            assertTrue("rail taper at $s was $v", v >= .85f && v <= 1f)
            s += 2.5f
        }
        assertEquals(1f, glowTaperAt(FOLIO_GLOW_RAIL_TAPER_STOPS, 0f), 1e-4f)
        assertEquals(.87f, glowTaperAt(FOLIO_GLOW_RAIL_TAPER_STOPS, 40f), 1e-4f)
    }

    @Test fun `the two tapers are not the same curve`() {
        assertTrue(
            glowTaperAt(FOLIO_GLOW_ARC_TAPER_STOPS, 29.5f) <
                glowTaperAt(FOLIO_GLOW_RAIL_TAPER_STOPS, 29.5f) - .3f,
        )
    }
}
