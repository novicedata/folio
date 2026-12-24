package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspacePageMotionTest {
    @Test fun `pane membership holds through rounding landing and cancellation until released`() {
        val turn = workspacePaneRange(1.01f, IntRange.EMPTY)
        assertEquals(1..2, turn)
        for (position in listOf(1.49f, 1.5f, 1.99f, 2f, 1.01f, 1f)) {
            assertEquals(turn, workspacePaneRange(position, turn))
        }
        assertEquals(2..2, workspacePaneRange(2f, IntRange.EMPTY))
    }

    @Test fun `reverse swipes and jumps retain only the current segment`() {
        assertEquals(0..1, workspacePaneRange(.99f, 1..2))
        assertEquals(4..4, workspacePaneRange(4f, 0..1))
        assertEquals(3..4, workspacePaneRange(3.99f, 0..1))
    }

    private val motion = WorkspacePageMotion(
        firstHome = 1,
        homePages = 3,
        pageWidth = 1000f,
        homeStride = 500f,
    )

    @Test fun `discover homes and library have the intended endpoints`() {
        assertEquals(-1000f, motion.offset(0f), 0f)
        assertEquals(0f, motion.offset(1f), 0f)
        assertEquals(500f, motion.offset(2f), 0f)
        assertEquals(1000f, motion.offset(3f), 0f)
        // The library's page advances one pane stride past the last Home page, not a
        // full window width: it is a page of the spread like any other (27.b.8.6.2).
        assertEquals(1500f, motion.offset(4f), 0f)

        assertEquals(0f, motion.position(-1000f), 0f)
        assertEquals(1f, motion.position(0f), 0f)
        assertEquals(2f, motion.position(500f), 0f)
        assertEquals(3f, motion.position(1000f), 0f)
        assertEquals(4f, motion.position(1500f), 0f)
    }

    @Test fun `mapping and inverse stay continuous through every boundary`() {
        for (step in -1000..4000) {
            val position = step / 1000f
            assertEquals(position, motion.position(motion.offset(position)), .00001f)
        }

        val epsilon = .0001f
        for (boundary in listOf(1f, 3f)) {
            assertTrue(motion.offset(boundary) - motion.offset(boundary - epsilon) < .11f)
            assertTrue(motion.offset(boundary + epsilon) - motion.offset(boundary) < .11f)
        }
    }

    @Test fun `one home page keeps the discover transition full width and the library step a pane stride`() {
        val single = WorkspacePageMotion(1, 1, 1000f, 500f)
        for (position in listOf(-.5f, 0f, .25f, 1f, 1.75f, 2f, 2.5f)) {
            // Before Home the step is the full pager width; from Home to the library's
            // page it is the one pane stride, as with any number of Home pages.
            val expected = if (position <= 1f) (position - 1f) * 1000f else (position - 1f) * 500f
            assertEquals(expected, single.offset(position), 0f)
            assertEquals(position, single.position(single.offset(position)), 0f)
        }
    }

    @Test fun `the widget page advances by the one pane stride like every other page`() {
        // Struck with the pane stride for its left page (27.b.8.11.10): the widget page
        // stands in the spread, so its turn is one pane, and the mapping stays its own
        // inverse through the boundary at Home.
        val widget = WorkspacePageMotion(1, 3, 1000f, 500f, leftPageStride = 500f)
        assertEquals(-500f, widget.offset(0f), 0f)
        assertEquals(0f, widget.offset(1f), 0f)
        assertEquals(500f, widget.offset(2f), 0f)
        assertEquals(0f, widget.position(-500f), 0f)
        assertEquals(1f, widget.position(0f), 0f)
        for (step in -1000..4000) {
            val position = step / 1000f
            assertEquals(position, widget.position(widget.offset(position)), .00001f)
        }
        assertEquals(500f, widget.stride(0, 1), 0f)
    }

    @Test fun `workspace without discover starts at physical page zero`() {
        val noDiscover = WorkspacePageMotion(0, 3, 1000f, 500f)
        assertEquals(0f, noDiscover.offset(0f), 0f)
        assertEquals(500f, noDiscover.offset(1f), 0f)
        assertEquals(1000f, noDiscover.offset(2f), 0f)
        assertEquals(1500f, noDiscover.offset(3f), 0f)
        assertEquals(3f, noDiscover.position(1500f), 0f)
    }

    @Test fun `half width home panes preserve one to one visual input`() {
        val startingPositions = listOf(.25f, 1f, 1.5f, 2.75f, 3.25f)
        val deltas = listOf(-120f, -10f, 0f, 35f, 140f)
        for (start in startingPositions) for (delta in deltas) {
            val moved = motion.positionAfterVisualDelta(start, delta)
            // Two Float conversions can accumulate a tiny subpixel rounding error.
            assertEquals(delta, motion.offset(moved) - motion.offset(start), .001f)
        }
        assertEquals(1000f, motion.stride(0, 1), 0f)
        assertEquals(500f, motion.stride(1, 2), 0f)
        assertEquals(500f, motion.stride(2, 3), 0f)
        assertEquals(500f, motion.stride(3, 4), 0f)
    }
}
