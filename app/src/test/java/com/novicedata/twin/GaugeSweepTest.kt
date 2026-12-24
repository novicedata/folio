package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Gauge's ring: the left half fills first, climbing from the break's left end up to the top, then the right half from the top down to the break's right end — so a falling charge empties it from the right end. */
class GaugeSweepTest {
    private val side = gaugeSweeps(1f).first  // one half's full sweep, whatever the angle is set to

    @Test fun `an empty battery fills neither half`() {
        assertEquals(0f to 0f, gaugeSweeps(0f))
    }

    @Test fun `half a charge is exactly the left half`() {
        assertEquals(side to 0f, gaugeSweeps(.5f))
    }

    @Test fun `a full charge fills both halves`() {
        assertEquals(side to side, gaugeSweeps(1f))
    }

    @Test fun `a quarter fills half of the left half`() {
        assertEquals(side / 2f, gaugeSweeps(.25f).first, .001f)
        assertEquals(0f, gaugeSweeps(.25f).second, .001f)
    }

    @Test fun `three quarters fills the left half and half of the right`() {
        assertEquals(side, gaugeSweeps(.75f).first, .001f)
        assertEquals(side / 2f, gaugeSweeps(.75f).second, .001f)
    }

    @Test fun `a level outside 0 to 1 is held at the ends, never drawn past the ring`() {
        assertEquals(0f to 0f, gaugeSweeps(-.5f))
        assertEquals(side to side, gaugeSweeps(1.4f))
    }
}

/** The Duo ring runs unbroken over the top — the percentage stands over the band and cuts its own opening through it — and broken at the bottom, where its dots ride. */
class DuoRingTest {
    @Test fun `the band runs unbroken over the top, its halves meeting at 12 o'clock`() {
        val ring = duoRing()
        assertEquals(DUO_RING_TOP_GAP, ring.topGap, .001f)
        assertEquals(0f, ring.topGap, .001f)
        // The two halves meet exactly at the top: the left half's end is the right half's start.
        assertEquals(270f, (ring.leftStart + ring.side + ring.rightStart) / 2f, .001f)
        assertEquals(ring.leftStart + ring.side, ring.rightStart, .001f)
    }

    @Test fun `the two arcs and the breaks make up the whole circle`() {
        val ring = duoRing()
        assertEquals(360f, ring.side * 2f + DUO_RING_TOP_GAP + DUO_RING_BOTTOM_GAP, .001f)
        // The break is centred on 6 o'clock.
        assertEquals(90f, ring.leftStart - DUO_RING_BOTTOM_GAP / 2f, .001f)
    }

    @Test fun `the dots ride the track inside the break, the outer ones higher`() {
        assertEquals(4, DUO_RING_DOT_ANGLES.size)
        for (angle in DUO_RING_DOT_ANGLES) org.junit.Assert.assertTrue(angle in 30f..150f)
        // Symmetric about the bottom: the first and last dots mirror each other.
        assertEquals(DUO_RING_DOT_ANGLES.first(), 180f - DUO_RING_DOT_ANGLES.last(), .001f)
    }
}
