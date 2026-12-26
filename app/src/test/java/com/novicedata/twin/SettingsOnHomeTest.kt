package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Add Twin Settings to Home" pins through the same path as Add to Home: first free place, and once only. */
class SettingsOnHomeTest {
    private val twin = "com.novicedata.twin/com.novicedata.twin.TwinSettingsApp"

    @Test fun `it takes the first free place on Home`() {
        val slots = pinHomeApp(listOf("a", null, "b"), twin, pinned = true)
        assertEquals(listOf("a", twin, "b"), slots.take(3))
    }

    @Test fun `pinning it again changes nothing`() {
        val once = pinHomeApp(listOf("a", null), twin, pinned = true)
        assertEquals(once, pinHomeApp(once, twin, pinned = true))
    }

    @Test fun `a full page spills to the next one instead of failing`() {
        val full = List(HOME_CELLS) { "app$it" }
        assertTrue(twin in pinHomeApp(full, twin, pinned = true))
    }
}
