package com.novicedata.twin

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ko-rKR-w375dp-h667dp")
class WidgetContextMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test fun sharedMenuOpensEditWidgetAndKeepsTodaysRowsAndInlineSizes() {
        val events = mutableListOf<String>()
        val small = WidgetSpan(2, 2)
        val medium = WidgetSpan(4, 2)
        compose.setContent {
            WidgetContextMenu(null, small, listOf(small, medium),
                onClose = { events.add("close") }, onConfigure = { events.add("configure") },
                onRemove = { events.add("remove") }, onEditHome = { events.add("home") },
                onResize = { events.add("resize ${it.width}x${it.height}") })
        }
        val edit = compose.onNodeWithTag("widget-menu-edit").assertTextEquals("위젯 편집")
        val remove = compose.onNodeWithTag("widget-menu-remove").assertTextEquals("위젯 제거")
        val home = compose.onNodeWithTag("widget-menu-edit-home").assertTextEquals("홈 화면 편집")
        val current = compose.onNodeWithContentDescription("2 × 2").assertIsSelected()
        val next = compose.onNodeWithContentDescription("4 × 2").assertIsNotSelected()
        val tops = listOf(edit, remove, home, current).map { it.getUnclippedBoundsInRoot().top }
        assertTrue(tops.zipWithNext().all { (a, b) -> a < b })
        for (old in listOf("크기", "위젯 교체", "스택 만들기", "더 보기")) {
            compose.onNodeWithText(old).assertDoesNotExist()
        }
        edit.performClick()
        remove.performClick()
        home.performClick()
        next.performClick()
        compose.runOnIdle {
            assertEquals(listOf("close", "configure", "remove", "close", "home", "close", "resize 4x2"), events)
        }
    }

    @Test fun fixedWidgetWithoutAnEditorKeepsRemoveAndEditHome() {
        compose.setContent {
            WidgetContextMenu(null, WidgetSpan(2, 2), emptyList(), onClose = {}, onConfigure = null,
                onRemove = {}, onEditHome = {}, onResize = {})
        }
        compose.onNodeWithTag("widget-menu-edit").assertDoesNotExist()
        compose.onNodeWithTag("widget-menu-remove").assertIsDisplayed()
        compose.onNodeWithTag("widget-menu-edit-home").assertIsDisplayed()
        compose.onNodeWithContentDescription("2 × 2").assertDoesNotExist()
    }
}

class WidgetMenuSizesTest {
    @Test fun onlySizesThatFitTheProviderAndPageAreOffered() {
        val small = WidgetSpan(2, 2)
        val medium = WidgetSpan(4, 2)
        val large = WidgetSpan(4, 4)
        val limits = WidgetSpanConstraints(small, small, large, true, true)
        assertEquals(listOf(small, medium, large), widgetMenuSizes(small, limits))
        assertEquals(listOf(small, medium), widgetMenuSizes(small, limits) { it == medium })
        assertTrue(widgetMenuSizes(small, limits) { false }.isEmpty())
        assertTrue(widgetMenuSizes(small, null).isEmpty())
    }

    private val everything: (Int, Int) -> Boolean = { _, _ -> true }

    @Test fun `the checkmark sits on the size the widget has now`() {
        val medium = widgetSizeChoices(4, 2, constraintsKnown = true, fits = everything)
        assertEquals(listOf(WidgetShape.MEDIUM), medium.filter { it.selected }.map { it.shape })
        val small = widgetSizeChoices(2, 2, constraintsKnown = true, fits = everything)
        assertEquals(listOf(WidgetShape.SMALL), small.filter { it.selected }.map { it.shape })
        val large = widgetSizeChoices(4, 4, constraintsKnown = true, fits = everything)
        assertEquals(listOf(WidgetShape.LARGE), large.filter { it.selected }.map { it.shape })
    }

    @Test fun `Small Medium and Large always show, dimmed when the widget cannot take them`() {
        val choices = widgetSizeChoices(2, 2, constraintsKnown = true) { w, h -> w == 2 && h == 2 }
        assertEquals(listOf(WidgetShape.SMALL, WidgetShape.MEDIUM, WidgetShape.LARGE), choices.take(3).map { it.shape })
        assertEquals(listOf(true, false, false), choices.take(3).map { it.enabled })
    }

    @Test fun `the current size is never dimmed even when it no longer fits`() {
        val choices = widgetSizeChoices(4, 4, constraintsKnown = true) { _, _ -> false }
        val large = choices.first { it.shape == WidgetShape.LARGE }
        assertTrue(large.selected)
        assertTrue(large.enabled)
    }

    @Test fun `the one-cell, row and column shapes show only where the limits allow them`() {
        val none = widgetSizeChoices(2, 2, constraintsKnown = true) { w, h -> w >= 2 && h in 2..4 }
        assertEquals(listOf(WidgetShape.SMALL, WidgetShape.MEDIUM, WidgetShape.LARGE), none.map { it.shape })
        val all = widgetSizeChoices(2, 2, constraintsKnown = true, fits = everything)
        assertEquals(listOf(WidgetShape.EXTRA_LARGE, WidgetShape.TINY, WidgetShape.ROW, WidgetShape.COLUMN), all.drop(3).map { it.shape })
        assertEquals(listOf(GRID_COLUMNS to 1), all.filter { it.shape == WidgetShape.ROW }.map { it.width to it.height })
    }

    @Test fun `Extra Large is 4 by 6, offered only where the widget and the page allow it`() {
        val tall = widgetSizeChoices(4, 4, constraintsKnown = true, fits = everything)
        assertEquals(listOf(4 to 6), tall.filter { it.shape == WidgetShape.EXTRA_LARGE }.map { it.width to it.height })
        val capped = widgetSizeChoices(4, 4, constraintsKnown = true) { _, h -> h <= 4 }
        assertFalse(capped.any { it.shape == WidgetShape.EXTRA_LARGE })
    }

    @Test fun `an Extra Large widget gets the checkmark even when it no longer fits`() {
        val choices = widgetSizeChoices(4, 6, constraintsKnown = true) { _, _ -> false }
        assertEquals(listOf(WidgetShape.EXTRA_LARGE), choices.filter { it.selected }.map { it.shape })
    }

    @Test fun `with no known limits the extra shapes stay hidden`() {
        val choices = widgetSizeChoices(2, 2, constraintsKnown = false, fits = everything)
        assertEquals(3, choices.size)
    }

    @Test fun `a size set by hand gets a checked row of its own`() {
        val choices = widgetSizeChoices(3, 2, constraintsKnown = true, fits = everything)
        val checked = choices.filter { it.selected }
        assertEquals(1, checked.size)
        assertEquals(WidgetShape.CURRENT, checked.single().shape)
        assertEquals(3 to 2, checked.single().width to checked.single().height)
    }

    @Test fun `a named size never gets a duplicate custom row`() {
        assertNull(widgetSizeChoices(2, 2, constraintsKnown = true, fits = everything).firstOrNull { it.shape == WidgetShape.CURRENT })
    }
}
