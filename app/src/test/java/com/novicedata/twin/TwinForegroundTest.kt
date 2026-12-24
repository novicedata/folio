package com.novicedata.twin

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TwinForegroundTest {
    @After fun reset() { TwinForeground.visible.value = false; TwinForeground.pausedAt = 0L }

    @Test fun `a shortcut started right after Home paused sees Home underneath`() {
        TwinForeground.visible.value = false
        TwinForeground.pausedAt = 10_000L
        assertTrue(TwinForeground.justPaused(10_400L))
    }

    @Test fun `a shortcut started long after Home paused is over an app`() {
        TwinForeground.visible.value = false
        TwinForeground.pausedAt = 10_000L
        assertFalse(TwinForeground.justPaused(10_000L + TwinForeground.HOME_JUST_PAUSED_MS + 1))
    }

    @Test fun `Home showing is never just paused`() {
        TwinForeground.visible.value = true
        TwinForeground.pausedAt = 10_000L
        assertFalse(TwinForeground.justPaused(10_100L))
    }
}
