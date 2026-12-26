package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a badge sits on an icon, and how an app inside an open folder keeps its badge inside its own cell (#362). */
class BadgePlacementTest {
    // The folder's icons are Home's icons (27.b.8.7.46): the inner screen's Duo measure stands
    // for them here, where the test used to keep a 62 dp size of the folder's own.
    private val icon = DUO_INNER_ICON_DP
    private val count = icon * .34f // a count badge on a folder icon (IconBadge's height)
    private val dot = icon * .22f

    @Test fun defaultIsTheOldTopRightOverhang() {
        val p = BadgePlacement.DEFAULT
        assertEquals(BadgeCorner.TOP_END, p.corner)
        assertEquals(.32f * count, p.offsetX(58f, count), 1e-4f)
        assertEquals(-.32f * count, p.offsetY(count), 1e-4f)
    }

    @Test fun topStartHangsOutToTheLeft() {
        val p = BadgePlacement(BadgeCorner.TOP_START)
        assertEquals(-.32f * count, p.offsetX(58f, count), 1e-4f)
        assertEquals(-.32f * count, p.offsetY(count), 1e-4f)
    }

    @Test fun topEndStopsAtTheLimit() {
        val p = BadgePlacement(BadgeCorner.TOP_END, endLimit = 35f)
        val right = 58f + p.offsetX(58f, count)
        assertEquals(35f, right, 1e-4f)
    }

    @Test fun aFarLimitChangesNothing() {
        val p = BadgePlacement(BadgeCorner.TOP_END, endLimit = 200f)
        assertEquals(.32f * dot, p.offsetX(58f, dot), 1e-4f)
    }

    @Test fun folderLimitIsTheCellsOwnEdge() {
        // An 84 dp cell: the icon starts at 11.75 and its right edge stands at 72.25 — the icon's
        // own edge plus the room before the cell's edge, the farthest a top-right badge may reach,
        // measured from the icon's left. The "..." button's reserve stood here until the button
        // went (27.b.8.7.78) and the badge took the corner (27.b.8.7.80).
        assertEquals(72.25f, FolderBadge.endLimit(84f, icon), 1e-4f)
        // Wider cells leave more room: 120 dp puts the icon's right edge at 90.25.
        assertEquals(90.25f, FolderBadge.endLimit(120f, icon), 1e-4f)
    }

    @Test fun folderBadgeStandsAtTheTopEnd() {
        // The owner's word (27.b.8.7.80): a folder app's badge stands at the top right, where
        // Home's own tiles stand theirs — it stood at the top left while the "..." button
        // owned the top end, and the button is gone (27.b.8.7.78).
        assertEquals(BadgeCorner.TOP_END, FolderBadge.CORNER)
        assertEquals(BadgeCorner.TOP_END, FolderBadge.placement(96f, icon).corner)
    }

    @Test fun aTopRightFolderBadgeNeverPassesTheCellsEdge() {
        for (cell in listOf(76f, 84f, 96f, 120f, 160f)) {
            val p = FolderBadge.placement(cell, icon)
            for (h in listOf(dot, count, count * 1.3f)) {
                val iconLeft = (cell - icon) / 2f
                val badgeRight = iconLeft + icon + p.offsetX(icon, h)
                assertTrue("cell $cell, badge $h", badgeRight <= cell + 1e-3f)
            }
        }
    }

    @Test fun aTopLeftFolderBadgeStaysInsideTheCell() {
        for (cell in listOf(76f, 84f, 120f)) {
            val p = FolderBadge.placement(cell, icon, BadgeCorner.TOP_START)
            val iconLeft = (cell - icon) / 2f
            assertTrue("cell $cell", iconLeft + p.offsetX(icon, count * 1.3f) >= 0f)
        }
    }
}
