package com.novicedata.twin

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sqrt

/** The 0.6.9 motion tokens: what they are, how far they overshoot, and that the old numbers come back when the pass is off. */
class TwinMotionTest {
    @After fun reset() { TwinMotion.use(false) }

    private fun overshootPercent(damping: Float): Double =
        if (damping >= 1f) 0.0 else 100 * exp(-PI * damping / sqrt(1.0 - damping * damping))

    @Test fun `the proposed springs are the ones that were shown and agreed`() {
        assertEquals(.9f to 380f, TwinMotion.Sheet)
        assertEquals(.78f to 650f, TwinMotion.Menu)
        assertEquals(.7f to 480f, TwinMotion.Bounce)
    }

    @Test fun `no spring is livelier than the overshoot rule allows`() {
        // Damping 0.7 is about 4.6% overshoot, the most a settle that starts with the finger's speed should have.
        for ((name, spring) in listOf("Settle" to TwinMotion.Settle, "Quick" to TwinMotion.Quick, "Firm" to TwinMotion.Firm,
            "Sheet" to TwinMotion.Sheet, "Menu" to TwinMotion.Menu, "Bounce" to TwinMotion.Bounce)) {
            assertTrue("$name damps to ${spring.first}", spring.first >= .7f)
            assertTrue("$name overshoots ${overshootPercent(spring.first)}%", overshootPercent(spring.first) <= 4.7)
        }
        assertTrue("a sheet does not visibly overshoot", overshootPercent(TwinMotion.Sheet.first) < .5)
        assertEquals("a dismissal does not overshoot", 0.0, overshootPercent(TwinMotion.Firm.first), 0.0)
    }

    @Test fun `the old numbers are used until the pass is on`() {
        val old = 1f to 500f
        TwinMotion.use(false)
        assertEquals(old, TwinMotion.pick(old, TwinMotion.Sheet))
        TwinMotion.use(true)
        assertEquals(TwinMotion.Sheet, TwinMotion.pick(old, TwinMotion.Sheet))
    }

    @Test fun `the icon fan keeps its old spring until the pass is on`() {
        TwinMotion.use(false)
        assertEquals(.68f to 520f, fanSpring())
        TwinMotion.use(true)
        assertEquals(TwinMotion.Bounce, fanSpring())
    }

    @Test fun `the switch overrides the gate, and with no switch the gate decides`() {
        assertEquals(true, TwinMotion.resolve(override = null, gateOpen = true))
        assertEquals(false, TwinMotion.resolve(override = null, gateOpen = false))
        assertEquals("a tester can turn it off to compare", false, TwinMotion.resolve(override = false, gateOpen = true))
        assertEquals("or on, where the gate is shut", true, TwinMotion.resolve(override = true, gateOpen = false))
    }

    @Test fun `a saved off from a beta is ignored once the gate is open for everyone`() {
        assertEquals("the switch is gone then, so the old motion would have no way back", null, TwinMotion.overrideInEffect(saved = false, gateOpenForEveryone = true))
        assertEquals(false, TwinMotion.overrideInEffect(saved = false, gateOpenForEveryone = false))
        assertEquals(true, TwinMotion.overrideInEffect(saved = true, gateOpenForEveryone = false))
        assertEquals(null, TwinMotion.overrideInEffect(saved = null, gateOpenForEveryone = false))
    }

    @Test fun `the motion pass is a gate that opens in 0_6_9`() {
        assertEquals("0.6.9", FeatureGate.MOTION_V2.opensIn)
    }
}
