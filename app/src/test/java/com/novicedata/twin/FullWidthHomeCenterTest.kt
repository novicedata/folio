package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Misalignments in Full-Width Home" (Discord, 9 Oct 2026): with the dock at the bottom and no status Side Bar, the page
 * spans the window, so the grid and its columns are centered in it, not 8 or 16 dp to one side.
 */
class FullWidthHomeCenterTest {
    // The cover screen with the dock at the bottom and no Side Bar: Full-width Home.
    private fun fullWidth(columnGap: Float) = homeGeometry(475f, 751f,
        LayoutPreset(dockPlacement = DockPlacement.BOTTOM, columnGap = columnGap), true)

    @Test fun `the setup really is Full-width Home`() {
        val g = fullWidth(DEFAULT_COLUMN_GAP)
        assertTrue(g.horizontalDock)
        assertTrue(!g.dockBesideRail)
        assertEquals(475f - 32f, g.gridWidth, .01f)
    }

    @Test fun `narrowed columns stay centered in a full-width page`() {
        val g = fullWidth(8f) // less space between columns than Twin's own narrows them
        val used = 4f * g.cellWidth
        assertTrue("the columns are narrower than the grid here", used < g.gridWidth - 1f)
        assertEquals("the same space on both sides of the columns", (g.gridWidth - used) / 2f, g.columnsInset, .01f)
    }

    @Test fun `a page beside the Side Bar keeps its columns where they were`() {
        val g = homeGeometry(475f, 751f, LayoutPreset(dockPlacement = DockPlacement.SIDE, columnGap = 8f), true)
        assertEquals(0f, g.columnsInset, 0f)
    }
}
