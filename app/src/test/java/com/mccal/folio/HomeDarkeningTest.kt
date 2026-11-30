package com.mccal.folio

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDarkeningTest {
    private val none = HomeDarkening()
    private val dimmed = HomeDarkening(dim = .3f)

    @Test fun nothingDrawnMeansNoDarkening() {
        assertEquals(0f, none.alphaOver(Rect(.1f, .1f, .9f, .3f)), 1e-6f)
    }

    @Test fun theDimIsTheSameEverywhere() {
        assertEquals(.3f, dimmed.alphaOver(Rect(.1f, .1f, .9f, .3f)), 1e-4f)
        assertEquals(.3f, dimmed.alphaOver(Rect(.1f, .5f, .9f, .6f)), 1e-4f)
    }

    @Test fun darkeningAPatchLowersItsLuminanceAndColor() {
        val region = RegionStats(mean = .6f, p15 = .5f, p85 = .7f, r = 200f, g = 180f, b = 160f)
        val sample = ClockInkSample(region, region, emptyList(), estimated = false)
        val darker = sample.darkenedBy(.3f)
        assertTrue(darker.under.p85 < sample.under.p85)
        assertEquals(140f, darker.under.r, 1e-3f)
        assertSame(sample, sample.darkenedBy(0f))
    }

    @Test fun aPaleSkyUnderTheDimNeedsLessShade() {
        // Pale and mixed behind the clock: raw, it needs a strong halo; once Home's dim is over it, a lighter one is enough.
        val raw = clockShade(.8f).alpha
        val dimmedSample = clockShade(.8f * Math.pow(.7, 2.2).toFloat()).alpha
        assertTrue(dimmedSample < raw)
    }

    private fun assertSame(a: Any, b: Any) = org.junit.Assert.assertSame(a, b)
}
