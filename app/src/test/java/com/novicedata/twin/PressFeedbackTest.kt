package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PressFeedbackTest {
    @Test fun `an icon is full size and fully opaque at rest`() {
        assertEquals(1f, PressFeedback.scale(pressed = false, lifted = false, reduceMotion = false), 0f)
        assertEquals(1f, PressFeedback.alpha(pressed = false, lifted = false), 0f)
        assertEquals(0f, PressFeedback.shadowDp(pressed = false, lifted = false, reduceMotion = false), 0f)
    }

    @Test fun `a held finger grows it and greys it, slowly (Duo)`() {
        assertEquals(PressFeedback.GROW, PressFeedback.scale(true, false, false), 0f)
        assertEquals(PressFeedback.GROW_ALPHA, PressFeedback.alpha(true, false), 0f)
        assertEquals(PressFeedback.GROW_SHADOW_DP, PressFeedback.shadowDp(pressed = true, lifted = false, reduceMotion = false), 0f)
        assertTrue(PressFeedback.GROW in 1.1f..1.2f && PressFeedback.GROW_ALPHA in .65f..0.75f)
    }

    @Test fun `a tap still dips it briefly while the app starts`() {
        assertEquals(PressFeedback.DIP, PressFeedback.scale(pressed = false, lifted = false, reduceMotion = false, launching = true), 0f)
        assertEquals(PressFeedback.DIP_ALPHA, PressFeedback.alpha(pressed = false, lifted = false, launching = true), 0f)
        assertTrue(PressFeedback.DIP in .85f..0.95f && PressFeedback.DIP_ALPHA in .7f..0.8f)
    }

    @Test fun `an open menu leaves the icon at its own size, with no shadow and no dim`() {
        assertEquals(1f, PressFeedback.scale(pressed = true, lifted = true, reduceMotion = false), 0f)
        assertEquals(1f, PressFeedback.alpha(pressed = true, lifted = true), 0f)
        assertEquals(0f, PressFeedback.shadowDp(pressed = true, lifted = true, reduceMotion = false), 0f)
    }

    @Test fun `Reduce Motion keeps the dim and drops the scale and the shadow`() {
        assertEquals(1f, PressFeedback.scale(true, false, true), 0f)
        assertEquals(1f, PressFeedback.scale(true, true, true), 0f)
        assertEquals(PressFeedback.GROW_ALPHA, PressFeedback.alpha(true, false), 0f)
        assertEquals(0f, PressFeedback.shadowDp(pressed = true, lifted = true, reduceMotion = true), 0f)
    }

    @Test fun `the hold after a tap is short, so a failed launch never leaves an icon dipped`() {
        assertTrue(PressFeedback.HOLD_MS in 300L..1_000L)
    }

    @Test fun `the long-press grow is slow, about half a second to peak`() {
        val (damping, stiffness) = PressFeedback.GROW_SPRING
        assertTrue("no overshoot on the grow", damping >= 1f)
        // Critically damped: about 0.55 s to settle, the Duo's own grow time.
        val settleMs = 4500 / kotlin.math.sqrt(stiffness)
        assertTrue("grow settles near 0.55 s, was ${settleMs.toInt()} ms", settleMs in 450f..700f)
    }

    @Test fun `with the motion pass off every icon keeps exactly the feel it had before`() {
        // App: dip to .88 and dim to .82. Dock: dip to .92. Folder: nothing. No grow, no lift, no shadow, any kind.
        assertEquals(.88f, PressFeedback.scale(true, false, false, PressFeedback.Kind.APP, v2 = false), 0f)
        assertEquals(.82f, PressFeedback.alpha(true, false, PressFeedback.Kind.APP, v2 = false), 0f)
        assertEquals(.92f, PressFeedback.scale(true, false, false, PressFeedback.Kind.DOCK, v2 = false), 0f)
        assertEquals(1f, PressFeedback.alpha(true, false, PressFeedback.Kind.DOCK, v2 = false), 0f)
        assertEquals(1f, PressFeedback.scale(true, false, false, PressFeedback.Kind.FOLDER, v2 = false), 0f)
        assertEquals(1f, PressFeedback.alpha(true, false, PressFeedback.Kind.FOLDER, v2 = false), 0f)
        PressFeedback.Kind.entries.forEach { k ->
            assertEquals("no lift without the pass", 1f, PressFeedback.scale(false, true, false, k, v2 = false), 0f)
            assertEquals(0f, PressFeedback.shadowDp(pressed = true, lifted = false, reduceMotion = false, v2 = false), 0f)
            assertEquals("at rest", 1f, PressFeedback.scale(false, false, false, k, v2 = false), 0f)
        }
    }

    @Test fun `the old springs are kept with the pass off and the new one follows the finger`() {
        assertEquals(.55f to 1500f, PressFeedback.springFor(PressFeedback.Kind.APP, v2 = false))
        assertEquals(TwinMotion.Snap, PressFeedback.springFor(PressFeedback.Kind.DOCK, v2 = false))
        PressFeedback.Kind.entries.forEach { assertEquals(TwinMotion.Quick, PressFeedback.springFor(it, v2 = true)) }
    }
}
