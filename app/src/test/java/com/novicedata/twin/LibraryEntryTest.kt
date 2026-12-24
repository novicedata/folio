package com.novicedata.twin

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryEntryTest {
    @Test fun dockUsesOnlyFourBlurStepsAfterInitialSliver() {
        assertEquals(-1, libraryBlurStep(.079f))
        assertEquals(0, libraryBlurStep(.08f))
        assertEquals(listOf(0, 1, 2, 3), (8..100).map { libraryBlurStep(it / 100f) }.distinct())
        assertEquals(3, libraryBlurStep(1f))
    }

    @Test fun prepareOnlyAtRestNextToOrOnLibrary() {
        assertNull(coverLibraryIdleSeat(true, 2, 4))
        assertNull(coverLibraryIdleSeat(true, 1, 4))
        assertEquals(false, coverLibraryIdleSeat(false, 1, 4))
        assertEquals(true, coverLibraryIdleSeat(false, 2, 4))
        assertEquals(true, coverLibraryIdleSeat(false, 3, 4))
        assertEquals(true, coverLibraryIdleSeat(false, 0, 2))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun movementCancelsPendingPreparationAndKeepsPreparedNeighbour() = runTest {
        val seat = MutableStateFlow<Boolean?>(true)
        val changes = mutableListOf<Boolean>()
        backgroundScope.launch { seat.collectCoverPreparation { changes.add(it) } }
        advanceTimeBy(249)
        seat.value = null
        advanceTimeBy(300)
        assertEquals(emptyList<Boolean>(), changes)
        seat.value = true
        advanceTimeBy(251)
        seat.value = null
        runCurrent()
        assertEquals(listOf(true), changes)
        seat.value = false
        runCurrent()
        assertEquals(listOf(true, false), changes)
    }
}
