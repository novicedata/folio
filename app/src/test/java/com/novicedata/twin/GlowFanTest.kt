package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The corner fan's arithmetic (27.b.8.7.15): the (position, value) tables read with straight runs
 * and clamped ends, the top curve cut for a band, and the bottom fractions read back as the
 * distance curve the fan wants — the same curve the band drew.
 */
class GlowFanTest {

    @Test fun `folder top ends meet brighter corners without changing the fan limits`() {
        val fan = GlassLab.BAKED_PANEL_FAN_STRENGTH
        assertTrue(panelTopFanStrength(fan) > fan)
        assertTrue(panelTopFanStrength(fan) < 1f)
        assertEquals(0f, panelTopFanStrength(0f), 0f)
        assertEquals(1f, panelTopFanStrength(1f), 0f)
    }

    @Test fun `lower folder rim keeps the peak and width and falls faster inside`() {
        val top = TWIN_PANEL_CORE_STOPS
        val bottom = TWIN_PANEL_BOTTOM_CORE_STOPS
        assertEquals(top.map { it.first }, bottom.map { it.first })
        assertEquals(0f to 1f, bottom.first())
        assertEquals(FolderBackdrop.PANEL_TRIM_CORE_LENGTH_DP to 0f, bottom.last())
        assertTrue(bottom.zipWithNext().all { (a, b) -> a.second > b.second })
        for (i in 1 until bottom.lastIndex) assertTrue(bottom[i].second < top[i].second)
    }

    @Test fun `a table reads its own points`() {
        val table = listOf(0f to 1f, 10f to .5f, 20f to 0f)
        assertEquals(1f, glowTableAt(table, 0f), .0001f)
        assertEquals(.5f, glowTableAt(table, 10f), .0001f)
        assertEquals(0f, glowTableAt(table, 20f), .0001f)
    }

    @Test fun `a table interpolates between points and clamps outside`() {
        val table = listOf(0f to 1f, 10f to .5f, 20f to 0f)
        assertEquals(.75f, glowTableAt(table, 5f), .0001f)
        assertEquals(.25f, glowTableAt(table, 15f), .0001f)
        assertEquals(1f, glowTableAt(table, -3f), .0001f)
        assertEquals(0f, glowTableAt(table, 45f), .0001f)
    }

    @Test fun `an empty table reads nothing`() {
        assertEquals(0f, glowTableAt(emptyList(), 5f), .0001f)
    }

    @Test fun `the top curve at unit reach is the measured curve`() {
        val curve = glowTopCurve(7f, 1f)
        assertEquals(0f to 1f, curve.first())
        assertEquals(7f to 0f, curve.last())
        assertTrue(curve.zipWithNext().all { (a, b) -> a.first < b.first })
    }

    @Test fun `the top curve stretches with the reach multiplier`() {
        val curve = glowTopCurve(10.5f, 1.5f)
        assertEquals(10.5f, curve.last().first, .0001f)
        assertEquals(0f, curve.last().second, .0001f)
        // The measured head (0.75 dp at .75) stands at 1.125 dp under the stretch.
        assertEquals(.75f, glowTableAt(curve, 1.125f), .0001f)
    }

    @Test fun `the top curve truncates for a shorter band`() {
        val curve = glowTopCurve(6.5f, 1f)
        assertEquals(6.5f to 0f, curve.last())
        assertTrue(curve.all { it.first <= 6.5f })
        assertEquals(.42f, glowTableAt(curve, 1.5f), .0001f)
    }

    @Test fun `the bottom fractions read back as their distance curve`() {
        val fractions = listOf(0f to 0f, .5f to .32f, 1f to 1f)
        val curve = glowDistanceCurve(fractions, 9.5f)
        assertEquals(0f to 1f, curve.first())
        assertEquals(9.5f to 0f, curve.last())
        assertEquals(.32f, glowTableAt(curve, 4.75f), .0001f)
    }
}
