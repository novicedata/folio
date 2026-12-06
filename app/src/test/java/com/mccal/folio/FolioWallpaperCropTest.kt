package com.mccal.folio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bake's crop (FolioWallpaper.kt) is the one piece of arithmetic between a chosen picture and the copy
 * the glass samples: it must fill the window's aspect out of the picture — centred across, and down the
 * height anchored at the picture's very bottom, the framing Galaxy's own fill settles on — and never
 * reach outside the picture.
 */
class FolioWallpaperCropTest {

    @Test fun `a wider picture is cropped at the sides, centred`() {
        assertArrayEquals(intArrayOf(500, 0, 1000, 1000), folioCoverCrop(2000, 1000, 1f))
    }

    @Test fun `a taller picture is cropped at the top only, its foot on the picture's bottom`() {
        assertArrayEquals(intArrayOf(0, 1000, 1000, 1000), folioCoverCrop(1000, 2000, 1f))
    }

    @Test fun `the vertical anchor takes everything from the top and nothing from the bottom`() {
        val crop = folioCoverCrop(1000, 2000, 1f)
        val croppedFromTop = crop[1]
        val croppedFromBottom = 2000 - (crop[1] + crop[3])
        assertTrue(croppedFromTop > croppedFromBottom)
        assertEquals(1000, croppedFromTop)
        assertEquals(0, croppedFromBottom)
    }

    @Test fun `a picture already at the aspect is kept whole`() {
        assertArrayEquals(intArrayOf(0, 0, 1200, 800), folioCoverCrop(1200, 800, 1.5f))
    }

    @Test fun `the landscape master into the cover aspect keeps the height and centres the width`() {
        val crop = folioCoverCrop(2048, 1546, 475f / 751f)
        assertEquals(1546, crop[3])
        assertTrue(crop[2] in 977..978)
        assertEquals((2048 - crop[2]) / 2, crop[0])
        assertEquals(0, crop[1])
    }

    @Test fun `the crop never reaches outside the picture`() {
        for ((w, h, aspect) in listOf(
            Triple(3000, 2000, 475f / 751f), Triple(1200, 3000, 932f / 704f),
            Triple(800, 800, 704f / 932f), Triple(4000, 1000, 1f), Triple(1000, 4000, 1f)
        )) {
            val crop = folioCoverCrop(w, h, aspect)
            assertTrue(crop[0] >= 0 && crop[1] >= 0)
            assertTrue(crop[0] + crop[2] <= w && crop[1] + crop[3] <= h)
            assertTrue(crop[2] > 0 && crop[3] > 0)
        }
    }

    @Test fun `a degenerate source or aspect keeps the whole picture`() {
        assertArrayEquals(intArrayOf(0, 0, 800, 600), folioCoverCrop(800, 600, 0f))
        assertArrayEquals(intArrayOf(0, 0, 800, 600), folioCoverCrop(800, 600, Float.NaN))
        assertArrayEquals(intArrayOf(0, 0, 0, 0), folioCoverCrop(0, 0, 1f))
    }
}
