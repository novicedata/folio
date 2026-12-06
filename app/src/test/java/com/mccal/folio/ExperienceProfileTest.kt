package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The profiles are named bundles of existing settings, and today's defaults are the Folio one. */
class ExperienceProfileTest {
    @Test fun `a fresh state is the Folio profile, so skipping setup changes nothing`() {
        assertEquals(ExperienceProfile.FOLIO, LauncherState().profile())
        assertEquals(LauncherState(), LauncherState().withProfile(ExperienceProfile.FOLIO))
    }

    @Test fun `Android style turns off Folio's panels and sends a swipe down to the shade`() {
        val android = LauncherState().withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(false, android.folioPanels)
        assertEquals("NOTIFICATIONS", android.swipeDownHome)
        assertEquals(ExperienceProfile.ANDROID_STYLE, android.profile())
    }

    @Test fun `choosing a profile leaves every other setting alone`() {
        val mine = LauncherState(haptics = false, minPages = 3, searchEngine = "DUCKDUCKGO")
        val after = mine.withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(mine.copy(folioPanels = false, swipeDownHome = "NOTIFICATIONS"), after)
    }

    @Test fun `giving up Folio's panels leaves the rail's status standing`() {
        // The ring answers to its own switch alone: a state that shows it keeps showing it when
        // the panels go (the Android-style profile is the panels-off bundle), and the geometry
        // that reserves the rail's lane reads the same switch, so Home does not move either.
        val mine = LauncherState(verticalStatus = true)
        val after = mine.withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(false, after.folioPanels)
        assertEquals(true, after.verticalStatus)
        assertEquals(mine.copy(folioPanels = false, swipeDownHome = "NOTIFICATIONS"), after)
    }

    @Test fun `any other mix is Custom, and Custom is never applied`() {
        val mixed = LauncherState(folioPanels = false)
        assertEquals(ExperienceProfile.CUSTOM, mixed.profile())
        assertEquals(mixed, mixed.withProfile(ExperienceProfile.CUSTOM))
    }

    @Test fun `Simple is reported only while its Home is on, so Android style stays Android style`() {
        val android = LauncherState().withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(ExperienceProfile.ANDROID_STYLE, android.profile())
        val simple = android.withProfile(ExperienceProfile.SIMPLE)
        assertEquals(ExperienceProfile.SIMPLE, simple.profile())
        assertEquals(SimpleStyle.LIST, simple.simple?.style)
        val back = simple.withProfile(ExperienceProfile.FOLIO)
        assertEquals(null, back.simple)
        assertEquals(ExperienceProfile.FOLIO, back.profile())
    }

    @Test fun `switching there and back is lossless`() {
        val there = LauncherState().withProfile(ExperienceProfile.ANDROID_STYLE)
        assertNotEquals(LauncherState(), there)
        assertEquals(LauncherState(), there.withProfile(ExperienceProfile.FOLIO))
    }
}
