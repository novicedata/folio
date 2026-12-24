package com.novicedata.twin

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightCapsuleTest {
    private val spring = spotlightOpenSpring().vectorize(Float.VectorConverter)
    private val zero = AnimationVector1D(0f)
    private val one = AnimationVector1D(1f)
    private fun progressAt(ms: Long) = spring.getValueFromNanos(ms * 1_000_000L, zero, one, zero).value

    @Test
    fun `both axes start at the droplet and settle at the field bounds`() {
        assertEquals(-176f, spotlightOffsetY(0f, 176f), 0f)
        assertEquals(0f, spotlightWidthGrowth(0f), 0f)
        assertEquals(0f, spotlightHeightGrowth(0f), 0f)
        assertEquals(1f, spotlightWidthGrowth(1f), 0f)
        assertEquals(1f, spotlightHeightGrowth(1f), 0f)
        assertEquals(1f, spotlightPanelScale(1f), 0f)
        assertEquals(0f, spotlightOffsetY(1f, 176f), 0f)
    }

    @Test
    fun `first Duo drop from the top edge through separation`() {
        // 720 px recording, first dark edge at 0.550 s. The 24 dp dot
        // projects to 36 px. Allow for sampling between video frames.
        fun frame(ms: Long, width: Float, bottom: Float, panelWidth: Float) {
            val p = progressAt(ms)
            assertEquals(width, 36f + (544f - 36f) * spotlightWidthGrowth(p), 10f)
            assertEquals(bottom, 176f + spotlightOffsetY(p, 176f), 8f)
            assertEquals(panelWidth, 544f * spotlightPanelScale(p), 10f)
        }
        frame(50, 212f, 47f, 402f)
        frame(100, 363f, 121f, 468f)
        frame(150, 464f, 158f, 506f)
        val height = 36f + (139f - 36f) * spotlightHeightGrowth(progressAt(150))
        assertEquals(151f, height, 4f)
    }

    @Test
    fun `both surfaces pass their final width and return on the same spring`() {
        val approach = progressAt(200)
        val peak = progressAt(290)
        val end = progressAt(460)
        assertTrue(spotlightWidthGrowth(approach) < 1f && spotlightPanelScale(approach) < 1f)
        assertTrue(spotlightWidthGrowth(peak) in 1.01f..1.03f)
        assertTrue(spotlightPanelScale(peak) in 1.005f..1.01f)
        assertEquals(1f, spotlightWidthGrowth(end), .004f)
        assertEquals(1f, spotlightPanelScale(end), .004f)
        assertEquals(0f, spotlightOffsetY(end, 176f), 1f)
    }
}
