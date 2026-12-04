package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The library box's local ground (27.b.8.7.9): the bottom-glow knob struck off the Duo's measured
 * anchors (rim spec §11), the dark line's inverse knob struck off the dip re-measure (rim spec §16,
 * 27.b.8.7.24) and scaled back to the still's scale by the device verification (§16.6, 27.b.8.7.25),
 * and the reading of a window rect's ground off the kept copy's luma grid, which must carry the
 * rect into the picture by the same cover placement that draws the picture.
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

    @Test fun `the box trim follows the measured dip anchors`() {
        // Rim spec §16 as corrected by the still verification (§16.6), on the 0–255 scale: an
        // interior of 164 lands the Duo's drop of 78 in one pass at about .42 (the fit's .54 scaled
        // by the sky's .77); an interior of 107 the correction (.64) pulls back under an alpha of
        // 1, so it takes one pass at about .69; an interior of 97 still saturates, so the line is
        // laid twice at the corrected per-pass alpha, about .63.
        val sky = folioBoxTrim(164f / 255f)
        assertEquals(1, sky.passes)
        assertEquals(.42f, sky.alpha, .01f)
        val ridge = folioBoxTrim(107f / 255f)
        assertEquals(1, ridge.passes)
        assertEquals(.69f, ridge.alpha, .01f)
        val sand = folioBoxTrim(97f / 255f)
        assertEquals(2, sand.passes)
        assertEquals(.63f, sand.alpha, .01f)
    }

    @Test fun `the box trim never stands weaker than the line it replaces`() {
        for (step in 0..20) {
            val trim = folioBoxTrim(step / 20f)
            assertTrue(trim.alpha in .30f..1f)
            assertTrue(trim.passes in 1..2)
        }
        // The brightest ground stands where the fixed .30 stood, near enough.
        val brightest = folioBoxTrim(1f)
        assertEquals(1, brightest.passes)
        assertEquals(.30f, brightest.alpha, .01f)
    }

    @Test fun `the box trim lays its second pass only on dark grounds`() {
        // The corrected single pass solves the drop down to an interior of about 98 on the 0–255
        // scale; below that the corrected alpha passes 1 and the line is laid twice instead.
        assertEquals(1, folioBoxTrim(.6f).passes)
        assertEquals(1, folioBoxTrim(.5f).passes)
        assertEquals(2, folioBoxTrim(.35f).passes)
        assertEquals(2, folioBoxTrim(.2f).passes)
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
