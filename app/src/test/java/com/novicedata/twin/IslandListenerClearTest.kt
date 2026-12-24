package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * When notification access goes (or the service ends), the badge material another app's notifications left in
 * Twin may not stay: the published notification list is emptied (27.b.8.7.53 kept the listener for badges only).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IslandListenerClearTest {
    private fun fill() {
        IslandListenerService.notificationsMutable.value = listOf(
            NotificationItem("key", "com.example.chat", unread = 2),
        )
    }

    private fun assertAllEmpty() {
        assertTrue(IslandListenerService.notificationsMutable.value.isEmpty())
    }

    @Test fun `clearPublished empties the notifications`() {
        fill()
        IslandListenerService.clearPublished()
        assertAllEmpty()
    }

    @Test fun `losing notification access empties the notifications`() {
        fill()
        val service = Robolectric.buildService(IslandListenerService::class.java).create().get()
        service.onListenerDisconnected()
        assertAllEmpty()
        assertEquals(false, IslandListenerService.connected.value)
    }

    @Test fun `destroying the service empties the notifications`() {
        fill()
        val service = Robolectric.buildService(IslandListenerService::class.java).create().get()
        service.onDestroy()
        assertAllEmpty()
    }
}
