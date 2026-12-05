package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a badge sits on an icon, and how an app inside an open folder keeps its badge clear of the "..." button (#362). */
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

    @Test fun folderLimitIsTheButtonsLeftEdge() {
        // An 84 dp cell (the grid's narrowest adaptive cell): the icon starts at 11.75, the button at 48, so 36.25 from the icon.
        assertEquals(36.25f, FolderBadge.endLimit(84f, icon), 1e-4f)
        // Wider cells leave more room: 120 dp puts the button at 84 and the icon at 29.75.
        assertEquals(54.25f, FolderBadge.endLimit(120f, icon), 1e-4f)
    }

    @Test fun aTopRightFolderBadgeNeverReachesTheButton() {
        for (cell in listOf(76f, 84f, 96f, 120f, 160f)) {
            val p = BadgePlacement(BadgeCorner.TOP_END, FolderBadge.endLimit(cell, icon))
            for (h in listOf(dot, count, count * 1.3f)) {
                val iconLeft = (cell - icon) / 2f
                val badgeRight = iconLeft + icon + p.offsetX(icon, h)
                assertTrue("cell $cell, badge $h", badgeRight <= cell - FolderBadge.BUTTON + 1e-3f)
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
