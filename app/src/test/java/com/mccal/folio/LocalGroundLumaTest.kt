package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The library box's local ground (27.b.8.7.9): the bottom-glow knob struck off the Duo's measured
 * anchors (rim spec §11), and the reading of a window rect's ground off the kept copy's luma grid,
 * which must carry the rect into the picture by the same cover placement that draws the picture.
 */
class LocalGroundLumaTest {

    @Test fun `the box glow knob follows the measured anchors`() {
        // The Duo's anchors on the 0–255 scale: an interior of 132 takes about .088, one of 176 about .188.
        assertEquals(.088f, folioBoxBottomGlowAlpha(132f / 255f), .004f)
        assertEquals(.188f, folioBoxBottomGlowAlpha(176f / 255f), .004f)
    }

    @Test fun `the box glow knob is floored and capped`() {
        assertEquals(.01f, folioBoxBottomGlowAlpha(0f), 0f)
        assertEquals(.20f, folioBoxBottomGlowAlpha(1f), 0f)
    }

    @Test fun `the box glow knob rises with the ground`() {
        var previous = folioBoxBottomGlowAlpha(0f)
        for (step in 1..20) {
            val next = folioBoxBottomGlowAlpha(step / 20f)
            assertTrue(next >= previous)
            previous = next
        }
    }

    @Test fun `a rect over a uniform grid reads that luma`() {
        val grid = FloatArray(LUMA_GRID_CELLS * LUMA_GRID_CELLS) { .5f }
        val luma = wallpaperLumaBehind(grid, 200, 100, 100f, 100f, .5f, 0f, 0f, 100f, 100f)
        assertEquals(.5f, luma!!, 1e-4f)
    }

    @Test fun `the cover crop carries the rect into the picture's middle`() {
        // A 200 × 100 picture in a square window is cropped to its middle 100 × 100 (grid columns
        // 8..23); with the grid's left half dark and its right half bright, a full-window rect
        // straddles the seam evenly and reads the mean of the two.
        val grid = FloatArray(LUMA_GRID_CELLS * LUMA_GRID_CELLS) { index ->
            if (index % LUMA_GRID_CELLS < LUMA_GRID_CELLS / 2) 0f else 1f
        }
        val luma = wallpaperLumaBehind(grid, 200, 100, 100f, 100f, .5f, 0f, 0f, 100f, 100f)
        assertEquals(.5f, luma!!, 1e-3f)
    }

    @Test fun `a rect over the dark half reads dark`() {
        val grid = FloatArray(LUMA_GRID_CELLS * LUMA_GRID_CELLS) { index ->
            if (index % LUMA_GRID_CELLS < LUMA_GRID_CELLS / 2) 0f else 1f
        }
        // The window at the picture's own aspect crops nothing: its left quarter stands over grid
        // columns 0..7, all dark.
        val luma = wallpaperLumaBehind(grid, 200, 100, 200f, 100f, .5f, 0f, 0f, 50f, 100f)
        assertEquals(0f, luma!!, 1e-4f)
    }

    @Test fun `an unusable grid or rect says nothing`() {
        assertNull(wallpaperLumaBehind(FloatArray(0), 200, 100, 100f, 100f, .5f, 0f, 0f, 100f, 100f))
        assertNull(wallpaperLumaBehind(FloatArray(LUMA_GRID_CELLS * LUMA_GRID_CELLS), 200, 100, 100f, 100f, .5f, 0f, 0f, 0f, 100f))
    }
}
