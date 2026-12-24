package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Test

class HomePressTest {
    @Test fun `already in front on page 3 goes to the first page`() {
        assertEquals(0, homePressPage(alreadyInFront = true, somethingOpen = false, focusPage = null, currentPage = 3, homePages = 5, lastHomePage = 3))
    }

    @Test fun `already in front on the right library page goes to the first page`() {
        assertEquals(0, homePressPage(true, false, null, currentPage = 5, homePages = 5, lastHomePage = 2))
    }

    @Test fun `coming back from an app stays on page 3`() {
        assertEquals(3, homePressPage(alreadyInFront = false, somethingOpen = false, focusPage = null, currentPage = 3, homePages = 5, lastHomePage = 1))
    }

    @Test fun `coming back from an app stays on the widget page`() {
        assertEquals(-1, homePressPage(alreadyInFront = false, somethingOpen = false, focusPage = null, currentPage = -1, homePages = 5, lastHomePage = 1))
    }

    @Test fun `from an app while on the right library page returns to the last Home page`() {
        assertEquals(2, homePressPage(false, false, null, currentPage = 5, homePages = 5, lastHomePage = 2))
    }

    @Test fun `a Focus Home page wins either way`() {
        assertEquals(1, homePressPage(true, false, focusPage = 1, currentPage = 3, homePages = 5, lastHomePage = 3))
        assertEquals(1, homePressPage(false, false, focusPage = 1, currentPage = 3, homePages = 5, lastHomePage = 3))
    }

    @Test fun `with a sheet or edit mode open the press only closes it`() {
        assertEquals(3, homePressPage(alreadyInFront = true, somethingOpen = true, focusPage = null, currentPage = 3, homePages = 5, lastHomePage = 3))
    }

    @Test fun `no Home pages is page 0`() {
        assertEquals(0, homePressPage(true, false, null, currentPage = 0, homePages = 0, lastHomePage = 0))
    }

    @Test fun firstSelectionWaitsForFocusAndRunsOnlyOnce() {
        val home = HomeReturnLaunch()
        val launches = mutableListOf<String>()
        home.begin()
        home.resumed(hasFocus = false)
        home.select { launches.add("first") }
        home.select { launches.add("second") }
        assertEquals(emptyList<String>(), launches)
        home.focused()
        home.focused()
        assertEquals(listOf("first"), launches)
        home.select { launches.add("next") }
        assertEquals(listOf("first", "next"), launches)
    }

    @Test fun focusBeforeResumeStillWaitsForResume() {
        val home = HomeReturnLaunch()
        var launched = 0
        home.begin()
        home.focused()
        home.select { launched++ }
        assertEquals(0, launched)
        home.resumed(hasFocus = true)
        assertEquals(1, launched)
    }

    @Test fun leavingHomeDiscardsAnInterruptedReturn() {
        val home = HomeReturnLaunch()
        var launched = 0
        home.begin()
        home.select { launched++ }
        home.cancel()
        home.begin()
        home.resumed(hasFocus = true)
        assertEquals(0, launched)
    }
}
