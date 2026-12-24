package com.novicedata.twin

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeWallpaperEditorTest {
    @Test fun solidAndGradientUseTheSameStartingColor() {
        val solid = wallpaperFill(315f, false)
        val gradient = wallpaperFill(315f, true)
        assertEquals(solid.getPixel(0, 0), solid.getPixel(511, 511))
        assertEquals(solid.getPixel(0, 0), gradient.getPixel(0, 0))
        assertNotEquals(gradient.getPixel(0, 0), gradient.getPixel(0, 511))
    }
}
