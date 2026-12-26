package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryWallpaperTest {
    @Test fun libraryFadesInEvenWhenExpandedWorkspaceDisablesTodayFade() {
        for (lastHome in listOf(0, 3)) {
            for (callerFade in listOf(0f, 1f)) {
                assertEquals(0f, wallpaperFrostAlpha(lastHome + .015f, lastHome, callerFade), .0001f)
                assertEquals(.5f, wallpaperFrostAlpha(lastHome + .515f, lastHome, callerFade), .0001f)
                assertEquals(1f, wallpaperFrostAlpha(lastHome + 1f, lastHome, callerFade), .0001f)
            }
        }
    }

    @Test fun homeStaysSharpAndTodayKeepsItsOwnFade() {
        assertEquals(0f, wallpaperFrostAlpha(3f, 3, 0f), 0f)
        assertEquals(.7f, wallpaperFrostAlpha(.3f, 3, .7f), 0f)
        assertEquals(0f, wallpaperFrostAlpha(.3f, 3, 0f), 0f)
    }
}
