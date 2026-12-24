package com.novicedata.twin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 27 Oct sweep F07 and F08: nothing in Spotlight is cut off at the edge when its text is longer than the room. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SpotlightLabelsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `the web search chips wrap onto another line instead of running off the edge`() {
        var room by mutableStateOf(900.dp)
        val chips = WebSearchTarget.chips("GOOGLE")
        compose.setContent { Box(Modifier.width(room)) { WebSearchChips(chips) {} } }
        compose.waitForIdle()
        fun bounds() = chips.map { compose.onNodeWithTag("web-chip-${it.name}").getUnclippedBoundsInRoot() }
        val wide = bounds()
        assertEquals("one line when the room is wide", 1, wide.map { it.top }.distinct().size)
        // Room for only the first two chips and a little: the others wrap, and none passes the right edge.
        val need = wide[1].right
        compose.runOnIdle { room = need + 8.dp }
        compose.waitForIdle()
        val tight = bounds()
        assertTrue("the chips take more than one line in a narrow window", tight.map { it.top }.distinct().size > 1)
        tight.forEach { assertTrue("a chip ends at ${it.right}, the room is $room", it.right <= room + 0.5.dp) }
    }
}
