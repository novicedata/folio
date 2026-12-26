package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayResizeTest {
    private val small = WidgetSpan(2, 2)
    private val grid = WidgetGridSizing(4, 6, 80f, 70f, 100f, 10f, 18f, 70f, 100f)
    private val limits = WidgetSpanConstraints(small, small, WidgetSpan(4, 5), true, true)

    @Test fun fixedOrMissingProvidersHaveNoControls() {
        assertTrue(todaySpans(small, null).isEmpty())
        assertTrue(todaySpans(small, limits.copy(minimumFitsGrid = false)).isEmpty())
        assertTrue(todaySpans(small, limits.copy(maximum = small)).isEmpty())
        assertTrue(todaySpans(small, limits.copy(canResizeHorizontally = false, canResizeVertically = false)).isEmpty())
    }

    @Test fun lockedAxisAndProviderCeilingAreRespected() {
        val spans = todaySpans(small, limits.copy(canResizeHorizontally = false))
        assertEquals(WidgetSpan(2, 5), todaySnap(small, spans, grid, 999f, 999f))
        assertEquals(small, todaySnap(WidgetSpan(2, 5), spans, grid, 999f, -999f))
    }

    @Test fun snapUsesMeasuredRowPitchAfterFirstTwoRows() {
        val spans = todaySpans(small, limits)
        assertEquals(small, todaySnap(small, spans, grid, 39f, 49f))
        assertEquals(WidgetSpan(3, 3), todaySnap(small, spans, grid, 41f, 51f))
    }
}
