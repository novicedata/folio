package com.novicedata.twin

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherIntegrationTest {
    val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules = org.junit.rules.RuleChain.outerRule(WithoutNativeFeed()).around(compose)
    private fun model() = ViewModelProvider(compose.activity)[LauncherModel::class.java]
    private fun ready() { compose.waitUntil(15000) { !model().state.value.loading } }
    private fun restoreLayout(before: HomeLayout) {
        compose.runOnIdle { model().restoreLayout(before) }
    }
    private fun assertPage(value: String) = compose.onNodeWithTag("app-pager")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value))

    @Test fun catalogRefreshReusesUnchangedIconsAndReloadsAnUpdatedPackage() {
        ready()
        val before = model().state.value.apps
        var revision = model().completedRefreshes
        compose.runOnIdle { model().refresh() }
        compose.waitUntil(15000) { model().completedRefreshes > revision }
        before.forEach { old -> org.junit.Assert.assertSame(old.icon, model().state.value.apps.first { it.id == old.id }.icon) }
        val target = before.first()
        val pkg = android.content.ComponentName.unflattenFromString(target.id)!!.packageName
        revision = model().completedRefreshes
        compose.runOnIdle { model().refresh(pkg) }
        compose.waitUntil(15000) { model().completedRefreshes > revision }
        org.junit.Assert.assertNotSame(target.icon, model().state.value.apps.first { it.id == target.id }.icon)
        val other = before.first { !it.id.startsWith("$pkg/") }
        org.junit.Assert.assertSame(other.icon, model().state.value.apps.first { it.id == other.id }.icon)
    }

    @Test fun dockRemainsFixedDuringPagingAndRecreation() {
        ready()
        val pages = homePageCount(model().state.value.order.size)
        val before = compose.onNodeWithTag("dock").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("app-pager").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        // One Home page has nowhere to page to but the far-right widget page: the pull past it
        // opens the widget page.
        if (pages == 1) {
            assertPage("Widgets")
            compose.onNodeWithTag("search").assertDoesNotExist()
            compose.onNodeWithTag("settings").assertDoesNotExist()
        } else assertPage("Home page 2 of $pages")
        org.junit.Assert.assertEquals(before, compose.onNodeWithTag("dock").fetchSemanticsNode().boundsInRoot)
        compose.activityRule.scenario.recreate()
        ready()
        if (pages == 1) {
            // The widget page is past the saved range, so recreation clamps back to Home's page.
            assertPage("Home page 1 of 1")
        } else assertPage("Home page 2 of $pages")
        // The rail's Search button is gone (27.b.8.7.1): no "search" node stands on Home either.
        compose.onNodeWithTag("search").assertDoesNotExist()
    }

    @Test fun defaultHomeActionRemainsAvailableAfterVisitingHomeLayout() {
        compose.openHomeCustomization()
        compose.onNodeWithTag("default-home-settings").assertIsDisplayed()
        compose.onNodeWithTag("customization-home").performClick()
        compose.onNodeWithText("Choose Home apps").assertIsDisplayed()
        compose.onNodeWithText("Add widget to this page").performScrollTo()
        compose.onNodeWithTag("customization-back").performClick()
        compose.onNodeWithTag("default-home-settings").assertIsDisplayed()
    }

    @Test fun dockAssignmentSurvivesActivityRecreation() {
        ready()
        val before = model().state.value.layout
        try {
            val clock = model().state.value.apps.first { it.label == "Clock" }
            val fillers = model().state.value.apps.filter { it.id != clock.id }.take(4)
            org.junit.Assert.assertEquals("Fixture needs four non-Clock apps", 4, fillers.size)
            compose.runOnIdle { fillers.forEachIndexed { index, app -> model().setDock(index, app.id) } }
            val full = model().state.value.layout
            val preferences = compose.activity.getSharedPreferences("launcher", 0).getString("state", null)
            val revision = model().state.value.editRevision
            compose.onNodeWithTag("dock-slot-0").performTouchInput { longClick() }
            compose.onNodeWithTag("search-field").performTextInput(clock.label)
            compose.onNodeWithTag("dock-full-guidance").assertIsDisplayed()
            compose.onNodeWithTag("picker-app-${clock.id}").assertIsNotEnabled().performTouchInput { click() }
            compose.onNodeWithContentDescription("Choose Clock").assertDoesNotExist()
            org.junit.Assert.assertEquals(full, model().state.value.layout)
            org.junit.Assert.assertEquals(revision, model().state.value.editRevision)
            org.junit.Assert.assertEquals(preferences, compose.activity.getSharedPreferences("launcher", 0).getString("state", null))

            compose.onNodeWithText("Leave this position empty").performClick()
            compose.onNodeWithTag("dock-full-guidance").assertDoesNotExist()
            compose.onNodeWithTag("picker-app-${clock.id}").assertIsEnabled()
            compose.onNodeWithContentDescription("Choose Clock").performClick()
            compose.onNodeWithTag("dock-slot-0").assertContentDescriptionEquals("Clock")
            compose.activityRule.scenario.recreate()
            ready()
            compose.onNodeWithTag("dock-slot-0").assertContentDescriptionEquals("Clock")
        } finally { restoreLayout(before) }
    }

    @Test fun pinEditorStaysOpenAcrossPageBoundaryAndUnpinningKeepsApp() {
        ready()
        val apps = model().state.value.apps
        org.junit.Assert.assertTrue("Google emulator needs at least 17 launchable activities", apps.size >= 17)
        val before = model().state.value.layout
        try {
            compose.runOnIdle {
                model().state.value.order.toList().forEach { model().setPinned(it, false) }
                apps.take(16).forEach { model().setPinned(it.id, true) }
            }
            val target = apps[16]
            compose.openHomeCustomization()
            compose.onNodeWithTag("customization-home").performClick()
            compose.onNodeWithText("Choose Home apps").performClick()
            compose.onNodeWithTag("pin-search").performTextInput(target.label)
            compose.onNodeWithTag("pin-${target.id}").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Choose home apps").assertIsDisplayed()
            org.junit.Assert.assertEquals(2, model().state.value.homePages)
            compose.activityRule.scenario.recreate()
            ready()
            compose.onNodeWithText("Choose home apps").assertIsDisplayed()
            compose.onNodeWithTag("pin-${target.id}").performClick()
            compose.waitForIdle()
            org.junit.Assert.assertEquals(1, model().state.value.homePages)
            compose.onNodeWithTag("pin-app-${target.id}").assertIsDisplayed()
        } finally { compose.runOnIdle { model().restoreLayout(before) } }
    }

    @Test fun emptyHomeAndPinChoicesSurviveRefresh() {
        ready()
        val prior = model().state.value.order
        try {
            compose.runOnIdle { prior.forEach { model().setPinned(it, false) }; model().refresh() }
            ready()
            org.junit.Assert.assertTrue(model().state.value.order.isEmpty())
            compose.activityRule.scenario.recreate()
            ready()
            compose.onNodeWithTag("add-home-apps").assertDoesNotExist()
            compose.onNodeWithTag("app-pager").performTouchInput { swipeLeft() }
            compose.waitForIdle()
            assertPage("Widgets")
        } finally { compose.runOnIdle { prior.forEach { model().setPinned(it, true) } } }
    }

    @Test fun statusRailCanBeDisabledAndRestored() {
        ready()
        compose.onNodeWithTag("status-rail").assertIsDisplayed()
        compose.openHomeCustomization()
        compose.onNodeWithTag("customization-gestures").performClick()
        compose.onNodeWithTag("status-switch").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Close customization").performClick()
        compose.onNodeWithTag("status-rail").assertDoesNotExist()
        compose.activityRule.scenario.recreate()
        ready()
        compose.onNodeWithTag("status-rail").assertDoesNotExist()
        compose.runOnIdle { model().setVerticalStatus(true) }
        compose.onNodeWithTag("status-rail").assertIsDisplayed()
    }
}
