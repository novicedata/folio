package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The profiles are named bundles of existing settings, and today's defaults are the Twin one. */
class ExperienceProfileTest {
    @Test fun `a fresh state is the Twin profile, so skipping setup changes nothing`() {
        assertEquals(ExperienceProfile.TWIN, LauncherState().profile())
        assertEquals(LauncherState(), LauncherState().withProfile(ExperienceProfile.TWIN))
    }

    @Test fun `Android style turns off Twin's panels and sends a swipe down to the shade`() {
        val android = LauncherState().withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(false, android.twinPanels)
        assertEquals("NOTIFICATIONS", android.swipeDownHome)
        assertEquals(ExperienceProfile.ANDROID_STYLE, android.profile())
    }

    @Test fun `choosing a profile leaves every other setting alone`() {
        val mine = LauncherState(haptics = false, minPages = 3, searchEngine = "DUCKDUCKGO")
        val after = mine.withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(mine.copy(twinPanels = false, swipeDownHome = "NOTIFICATIONS"), after)
    }

    @Test fun `giving up Twin's panels leaves the rail's status standing`() {
        // The ring answers to no panel setting: a state that shows it keeps showing it when
        // the panels go (the Android-style profile is the panels-off bundle). Since
        // 27.b.8.7.66 its showing and its lane answer to no switch at all — the next test
        // reads the sources to pin that separation.
        val mine = LauncherState(verticalStatus = true)
        val after = mine.withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(false, after.twinPanels)
        assertEquals(true, after.verticalStatus)
        assertEquals(mine.copy(twinPanels = false, swipeDownHome = "NOTIFICATIONS"), after)
    }

    @Test fun `the status stack and its lane stand with the switch off`() {
        // 27.b.8.7.66: the status switch keeps one job — the window's status mode, the swipe
        // it holds back from the system's shade. The stack's showing and every lane Home
        // keeps for it read no switch at all, so turning it off to let a swipe down reach
        // the shade at once costs the stack nothing and moves no icon.
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .first { java.io.File(it, "CHANGELOG.md").exists() }
        fun source(name: String) = java.io.File(root, "app/src/main/java/com/novicedata/twin/$name").readText()
        val screen = source("LauncherScreen.kt")
        assertTrue("the stack is composed on Home unconditionally", "StatusRail(deviceStatus," in screen)
        assertTrue("no switch stands before the stack", "if (state.verticalStatus) StatusRail" !in screen)
        assertTrue("the switch keeps the window's status mode", "onStatusMode(state.verticalStatus)" in screen)
        assertTrue("the geometry always counts the rail's height",
            "statusHeight = statusHeight + 22f" in source("HomeGeometry.kt"))
        for (name in listOf("HomeGeometry.kt", "PagerSection.kt", "HomePageStrip.kt",
            "JiggleBar.kt")) {
            assertTrue("$name lays the rail's lane out without reading the switch",
                "verticalStatus" !in source(name))
        }
    }

    @Test fun `any other mix is Custom, and Custom is never applied`() {
        val mixed = LauncherState(twinPanels = false)
        assertEquals(ExperienceProfile.CUSTOM, mixed.profile())
        assertEquals(mixed, mixed.withProfile(ExperienceProfile.CUSTOM))
    }

    @Test fun `Simple is reported only while its Home is on, so Android style stays Android style`() {
        val android = LauncherState().withProfile(ExperienceProfile.ANDROID_STYLE)
        assertEquals(ExperienceProfile.ANDROID_STYLE, android.profile())
        val simple = android.withProfile(ExperienceProfile.SIMPLE)
        assertEquals(ExperienceProfile.SIMPLE, simple.profile())
        assertEquals(SimpleStyle.LIST, simple.simple?.style)
        val back = simple.withProfile(ExperienceProfile.TWIN)
        assertEquals(null, back.simple)
        assertEquals(ExperienceProfile.TWIN, back.profile())
    }

    @Test fun `switching there and back is lossless`() {
        val there = LauncherState().withProfile(ExperienceProfile.ANDROID_STYLE)
        assertNotEquals(LauncherState(), there)
        assertEquals(LauncherState(), there.withProfile(ExperienceProfile.TWIN))
    }
}
