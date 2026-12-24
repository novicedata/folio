package com.novicedata.twin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the island in every app steps aside (Settings › Dynamic Island › In Every App). */
class OverlayStepAsideTest {
    @Test fun `a full-screen film hides the island by default`() {
        assertTrue(overlayStepsAside(hideFullScreen = true, hideLandscape = false, fullScreen = true, landscape = true))
        assertFalse(overlayStepsAside(hideFullScreen = true, hideLandscape = false, fullScreen = false, landscape = true))
    }

    @Test fun `landscape only hides it when you ask`() {
        assertFalse(overlayStepsAside(hideFullScreen = false, hideLandscape = false, fullScreen = false, landscape = true))
        assertTrue(overlayStepsAside(hideFullScreen = false, hideLandscape = true, fullScreen = false, landscape = true))
    }

    @Test fun `turning both off keeps the island where it was`() {
        assertFalse(overlayStepsAside(hideFullScreen = false, hideLandscape = false, fullScreen = true, landscape = true))
    }

    @Test fun `the cover turned sideways hides the island, the unfolded screen does not unless asked`() {
        assertTrue(overlayStepsAside(false, hideLandscape = true, fullScreen = false, landscape = true, onUnfoldedScreen = false, hideLandscapeUnfolded = false))
        assertFalse(overlayStepsAside(false, hideLandscape = true, fullScreen = false, landscape = true, onUnfoldedScreen = true, hideLandscapeUnfolded = false))
        assertTrue(overlayStepsAside(false, hideLandscape = true, fullScreen = false, landscape = true, onUnfoldedScreen = true, hideLandscapeUnfolded = true))
    }

    @Test fun `with Hide in Landscape off the unfolded switch changes nothing`() {
        for (inner in listOf(false, true)) for (unfolded in listOf(false, true))
            assertFalse(overlayStepsAside(false, hideLandscape = false, fullScreen = false, landscape = true, onUnfoldedScreen = unfolded, hideLandscapeUnfolded = inner))
    }

    @Test fun `a full-screen app still hides it on the unfolded screen`() {
        assertTrue(overlayStepsAside(true, hideLandscape = true, fullScreen = true, landscape = true, onUnfoldedScreen = true, hideLandscapeUnfolded = false))
    }
}
