package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightCapsuleTest {
    @Test
    fun `both axes start at the droplet and settle at the field bounds`() {
        assertEquals(0f, spotlightWidthGrowth(0f), 0f)
        assertEquals(0f, spotlightHeightGrowth(0f), 0f)
        assertEquals(1f, spotlightWidthGrowth(1f), 0f)
        assertEquals(1f, spotlightHeightGrowth(1f), 0f)
    }

    @Test
    fun `the drop fills vertically before the final horizontal stretch`() {
        val width = 24f + (362f - 24f) * spotlightWidthGrowth(.56f)
        val height = 24f + (92f - 24f) * spotlightHeightGrowth(.56f)
        assertEquals(2f / 3f, width / 362f, .02f)
        assertTrue(height in 92f..102f)
        assertTrue(spotlightWidthGrowth(.9f) in 1.01f..1.03f)
        assertTrue(spotlightHeightGrowth(.9f) < spotlightHeightGrowth(.56f))
    }
}
