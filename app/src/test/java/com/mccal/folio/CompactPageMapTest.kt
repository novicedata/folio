package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Expanded compaction: a page's items are dealt onto its first free cells for drawing; the stored layout never moves. */
class CompactPageMapTest {
    private fun cells(vararg placed: Pair<Int, String>): List<String?> =
        MutableList<String?>(HOME_CELLS) { null }.apply { placed.forEach { (index, id) -> this[index] = id } }

    @Test fun `apps fill the free cells beside a part-width widget`() {
        // A 2×2 widget covers locals 0, 1, 4, 5; the apps sit under the band, in row 2.
        val widget = WidgetPlacement(0, 101, 0, 0, 0, 2, 2)
        val map = compactPageMap(cells(8 to "a", 9 to "b", 10 to "c", 11 to "d", 12 to "e"), listOf(widget), bandFillable = true)
        // The first four apps take the band's free cells (2, 3, 6, 7); the fifth takes the first cell of row 2.
        assertEquals(mapOf(8 to 2, 9 to 3, 10 to 6, 11 to 7, 12 to 8), map.displayOf)
        assertEquals(listOf(0, 1, 2), map.keptRows)
        assertEquals(mapOf(0 to 0, 1 to 1, 2 to 2), map.displayRowOf)
        // Nothing is ever dealt onto a cell the widget covers.
        assertTrue(map.displayOf.values.none { it in widget.coveredIndices().map(::homeCellLocal) })
    }

    @Test fun `empty rows drop out and a lower widget rises with the rows above it gone`() {
        // One app in row 2, a widget in row 4, rows 1 and 3 empty.
        val widget = WidgetPlacement(0, 101, 0, 0, 4, 2, 1)
        val map = compactPageMap(cells(8 to "a"), listOf(widget), bandFillable = true)
        assertEquals(mapOf(8 to 0), map.displayOf)
        // The widget's row is kept, but it draws second: rows 1–3 hold nothing and drop out.
        assertEquals(listOf(0, 4), map.keptRows)
        assertEquals(mapOf(0 to 0, 4 to 1), map.displayRowOf)
    }

    @Test fun `apps stored low on a page with no widget draw from the top`() {
        val map = compactPageMap(cells(16 to "a", 17 to "b", 18 to "c", 19 to "d"), emptyList(), bandFillable = true)
        assertEquals(mapOf(16 to 0, 17 to 1, 18 to 2, 19 to 3), map.displayOf)
        assertEquals(listOf(0), map.keptRows)
        assertEquals(mapOf(0 to 0), map.displayRowOf)
    }

    @Test fun `band cells are dealt last when the band is too short for an app row`() {
        // The widget covers 0, 1, 4, 5; one app is stored in the band beside it, one below it.
        val widget = WidgetPlacement(0, 101, 0, 0, 0, 2, 2)
        val map = compactPageMap(cells(2 to "a", 8 to "b"), listOf(widget), bandFillable = false)
        // Neither app draws in the band: the band app moves below it and the other follows.
        assertEquals(mapOf(2 to 8, 8 to 9), map.displayOf)
        assertTrue(map.displayOf.values.all { it >= 2 * GRID_COLUMNS })
        // The widget's own rows are still kept, and the dealt row follows them.
        assertEquals(listOf(0, 1, 2), map.keptRows)
    }

    @Test fun `a page with no gaps maps every item to itself`() {
        val widget = WidgetPlacement(0, 101, 0, 0, 0, 2, 2)
        val placed = listOf(2, 3, 6, 7, 8, 9)
        val map = compactPageMap(cells(*placed.map { it to "app$it" }.toTypedArray()), listOf(widget), bandFillable = true)
        assertEquals(placed.associateWith { it }, map.displayOf)
        assertEquals(listOf(0, 1, 2), map.keptRows)
        assertEquals(mapOf(0 to 0, 1 to 1, 2 to 2), map.displayRowOf)
    }

    @Test fun `a widget row is kept even when the page holds no apps`() {
        val widget = WidgetPlacement(0, 101, 0, 1, 5, 2, 1)
        val map = compactPageMap(cells(), listOf(widget), bandFillable = true)
        assertEquals(emptyMap<Int, Int>(), map.displayOf)
        assertEquals(listOf(5), map.keptRows)
        assertEquals(mapOf(5 to 0), map.displayRowOf)
        // The retained overflow widget lives under the grid: it keeps no row and covers no cell.
        val overflow = compactPageMap(cells(), listOf(WidgetPlacement(5, 101, 0, 0, GRID_ROWS, 4, 4)), bandFillable = true)
        assertEquals(emptyList<Int>(), overflow.keptRows)
        assertEquals(emptyMap<Int, Int>(), overflow.displayOf)
    }

    @Test fun `a page whose apps outnumber its free cells keeps its stored drawing`() {
        // An app stored under a full-page widget (a state the editors refuse, but a save could hold): no item is lost.
        val widget = WidgetPlacement(0, 101, 0, 0, 0, 4, GRID_ROWS)
        val map = compactPageMap(cells(10 to "a"), listOf(widget), bandFillable = true)
        assertEquals(mapOf(10 to 10), map.displayOf)
        assertEquals((0 until GRID_ROWS).toList(), map.keptRows)
    }
}
