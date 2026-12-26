package com.novicedata.twin

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The glow stops' normalization (27.b.8.7.6): whatever a stop table's arithmetic produced, what
 * reaches the gradient is clamped into [0, 1], sorted ascending, free of duplicate fractions and
 * at least two stops long.
 */
class GlowStopsTest {

    private fun fractions(stops: Array<Pair<Float, Color>>): List<Float> = stops.map { it.first }

    @Test fun `stops come out sorted ascending`() {
        val out = normalizeGlowStops(listOf(.5f to Color.White, .1f to Color.Black, .9f to Color.White))
        assertEquals(listOf(.1f, .5f, .9f), fractions(out))
    }

    @Test fun `fractions are clamped into the unit range`() {
        val out = normalizeGlowStops(listOf(-.4f to Color.White, 1.6f to Color.Black))
        assertEquals(listOf(0f, 1f), fractions(out))
    }

    @Test fun `a duplicate fraction keeps the later stop`() {
        val out = normalizeGlowStops(listOf(.5f to Color.Black, .5f to Color.White))
        assertEquals(2, out.size)
        assertEquals(listOf(0f, 1f), fractions(out))
        assertEquals(Color.White, out[0].second)
        assertEquals(Color.White, out[1].second)
    }

    @Test fun `a non-finite fraction is dropped`() {
        val out = normalizeGlowStops(listOf(Float.NaN to Color.Black, .25f to Color.White, .75f to Color.White))
        assertEquals(listOf(.25f, .75f), fractions(out))
    }

    @Test fun `a single stop is spread to both ends`() {
        val out = normalizeGlowStops(listOf(.3f to Color.White))
        assertEquals(listOf(0f, 1f), fractions(out))
        assertTrue(out.all { it.second == Color.White })
    }

    @Test fun `an empty list becomes a clear band`() {
        val out = normalizeGlowStops(emptyList())
        assertEquals(listOf(0f, 1f), fractions(out))
        assertTrue(out.all { it.second == Color.Transparent })
    }
}
