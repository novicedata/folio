package com.novicedata.twin

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry
import org.hamcrest.CoreMatchers.containsString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Public AppWidgetManager coverage backed by providers installed in the instrumentation APK. */
class WidgetPickerE2ETest {
    val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val rules = org.junit.rules.RuleChain.outerRule(WithoutNativeFeed()).around(compose)

    private fun model() = ViewModelProvider(compose.activity)[LauncherModel::class.java]
    private fun controller() = MainActivity::class.java.getDeclaredField("widgets").apply { isAccessible = true }
        .get(compose.activity) as WidgetController
    private fun ready() = compose.waitUntil(15_000) { !model().state.value.loading }
    private fun provider(simpleName: String) = controller().personalProviders().single {
        it.provider.packageName == TwinTestPackages.test && it.provider.className.endsWith(simpleName)
    }
    private fun providerTag(simpleName: String) = widgetAppTag(provider(simpleName))

    private fun clickExternalActivity(text: String) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        var target: android.view.accessibility.AccessibilityNodeInfo? = null
        compose.waitUntil(10_000) {
            fun find(node: android.view.accessibility.AccessibilityNodeInfo?): android.view.accessibility.AccessibilityNodeInfo? {
                if (node == null) return null
                if (node.text?.toString() == text || node.contentDescription?.toString() == text) return node
                for (index in 0 until node.childCount) find(node.getChild(index))?.let { return it }
                return null
            }
            target = automation.windows.firstNotNullOfOrNull { find(it.root) }
            target?.isVisibleToUser == true
        }
        var clickable = target
        while (clickable != null && !clickable!!.isClickable) clickable = clickable!!.parent
        assertTrue("Could not click external activity action $text",
            requireNotNull(clickable).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
    }

    private fun prepareEmptySecondPage() {
        val layout = model().state.value.layout
        val app = model().state.value.apps.first { it.id !in layout.dock }
        val lastVisibleCell = HOME_CELLS + visibleHomeRows(model().state.value.homeAppRows) * GRID_COLUMNS - 1
        compose.runOnIdle { assertTrue(model().applyDrop(app.id, DropTarget.Home(lastVisibleCell))) }
        compose.waitForIdle()
        // The resting strip can show Search instead of page dots. Use the ordinary paging gesture.
        compose.onNodeWithTag("app-pager").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) {
            compose.onNodeWithTag("app-pager").fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.StateDescription] == "Home page 2 of 2"
        }
        compose.waitForIdle()
        assertNull(model().state.value.homeSlots[HOME_CELLS])
    }

    private fun openCatalogAt(index: Int = HOME_CELLS) {
        if (compose.onAllNodesWithTag("jiggle-bar").fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag("home-cell-$index").performTouchInput { longClick() }
        }
        compose.onNodeWithTag("jiggle-customize").performClick()
        compose.onNodeWithTag("empty-space-widgets").performClick()
        compose.onNodeWithTag("visual-widget-picker").assertIsDisplayed()
        compose.onNodeWithTag("widget-catalog-search").performClick()
    }

    private fun placeByTap(simpleName: String) {
        compose.onNodeWithTag("widget-catalog-search").performTextClearance()
        compose.onNodeWithTag("widget-catalog-search").performTextInput(
            provider(simpleName).loadLabel(compose.activity.packageManager).toString())
        compose.onNodeWithTag(providerTag(simpleName), useUnmergedTree = true).performScrollTo().performClick()
        compose.continueToPlacement()
        compose.onNodeWithTag("widget-placement-preview")
            .assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "Ready to place"))
        compose.onNodeWithTag("widget-placement-apply").assertIsEnabled().performClick()
    }

    private fun cleanup(before: HomeLayout, idsBefore: Set<Int>) {
        compose.runOnIdle { model().restoreLayout(before) }
        controller().host.appWidgetIds.filter { it !in idsBefore }.forEach(controller().host::deleteAppWidgetId)
        assertEquals("The exact baseline widget bindings must survive", idsBefore, controller().host.appWidgetIds.toSet())
    }

    @Test fun catalogUsesAppAndWidgetNamesAndPreviewOrCanceledPlacementNeverBinds() {
        ready()
        val before = model().state.value.layout
        val idsBefore = controller().host.appWidgetIds.toSet()
        try {
            prepareEmptySecondPage()
            openCatalogAt()

            assertEquals("Widget Fixture Application", widgetCatalog(
                compose.activity,
                listOf(provider("ModernTargetWidgetProvider")),
                model().state.value.profiles.single { it.isPersonal }).single().appLabel)
            compose.onNodeWithTag("widget-catalog-search").performTextInput("Widget Fixture Application")
            compose.onNodeWithTag("widget-catalog-list")
                .performScrollToNode(hasTestTag(providerTag("ModernTargetWidgetProvider")))
            compose.onNodeWithTag(providerTag("ModernTargetWidgetProvider"), useUnmergedTree = true)
                .assertIsDisplayed()
            assertEquals("Rendering catalog previews must not allocate a host ID",
                idsBefore, controller().host.appWidgetIds.toSet())

            compose.onNodeWithTag("widget-catalog-search").performTextClearance()
            compose.onNodeWithTag("widget-catalog-search").performTextInput("Forecast Canvas")
            closeSoftKeyboard()
            compose.onNodeWithTag(providerTag("ModernTargetWidgetProvider"), useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithTag(providerTag("ModernTargetWidgetProvider")).performClick()
            compose.onNodeWithTag("today-variants").assertIsDisplayed()
            compose.onNodeWithTag("widget-detail-add").assertIsDisplayed()
            assertEquals(idsBefore, controller().host.appWidgetIds.toSet())
            compose.continueToPlacement()
            compose.onNodeWithTag("widget-placement-preview").assertIsDisplayed()
            compose.onNodeWithTag("widget-placement-cancel").performClick()
            assertEquals("Canceling before drop must not bind or allocate",
                idsBefore, controller().host.appWidgetIds.toSet())

            openCatalogAt()
            compose.onNodeWithTag("widget-catalog-search").performTextInput("Flexible Legacy Strip")
            compose.onNodeWithTag("widget-catalog-list", useUnmergedTree = true)
                .performScrollToNode(hasTestTag(providerTag("LegacyResizableWidgetProvider")))
            compose.onNodeWithTag(providerTag("LegacyResizableWidgetProvider"), useUnmergedTree = true)
                .assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithText("Doesn’t fit this layout").assertDoesNotExist()
        } finally { cleanup(before, idsBefore) }
    }

    @Test fun requiredConfigurationCancelDeletesPendingAndSuccessCommitsRenderedWidget() {
        ready()
        val before = model().state.value.layout
        val idsBefore = controller().host.appWidgetIds.toSet()
        val manager = AppWidgetManager.getInstance(compose.activity)
        var primaryFailure: Throwable? = null
        try {
            prepareEmptySecondPage()
            val slot = model().nextWidgetSlot()
            openCatalogAt()
            placeByTap("RequiredConfigWidgetProvider")
            compose.waitUntil(5_000) { controller().pendingPlacement?.slot == slot }
            val canceledId = requireNotNull(controller().pendingPlacement).id
            assertTrue(canceledId in controller().host.appWidgetIds)
            clickExternalActivity("Cancel fixture configuration")
            compose.waitUntil(5_000) { controller().pendingPlacement == null }
            assertNull(model().placement(slot))
            assertFalse("Canceled configuration must delete its allocated ID", canceledId in controller().host.appWidgetIds)

            openCatalogAt()
            placeByTap("RequiredConfigWidgetProvider")
            compose.waitUntil(5_000) { controller().pendingPlacement?.slot == slot }
            val committedId = requireNotNull(controller().pendingPlacement).id
            clickExternalActivity("Use configured widget")
            compose.waitUntil(10_000) { model().placement(slot)?.id == committedId }
            val placed = requireNotNull(model().placement(slot))
            assertEquals(provider("RequiredConfigWidgetProvider").provider,
                manager.getAppWidgetInfo(committedId)?.provider)
            assertNull(controller().pendingPlacement)
            onView(withText(containsString("Configured fixture is live"))).check(matches(isDisplayed()))
            val options = manager.getAppWidgetOptions(committedId)
            assertTrue(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) > 0)
            assertTrue(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) > 0)

            compose.activityRule.scenario.recreate(); ready()
            assertEquals(placed, model().placement(slot))
            assertEquals(provider("RequiredConfigWidgetProvider").provider,
                manager.getAppWidgetInfo(committedId)?.provider)
            onView(withText(containsString("Configured fixture is live"))).check(matches(isDisplayed()))
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try { cleanup(before, idsBefore) }
            catch (cleanupFailure: Throwable) {
                primaryFailure?.addSuppressed(cleanupFailure) ?: throw cleanupFailure
            }
        }
    }

    @Test fun optionalReconfigurableProviderSkipsConfigurationAndCommitsAtExactAnchor() {
        ready()
        val before = model().state.value.layout
        val idsBefore = controller().host.appWidgetIds.toSet()
        try {
            prepareEmptySecondPage()
            val slot = model().nextWidgetSlot()
            openCatalogAt()
            placeByTap("OptionalConfigWidgetProvider")
            compose.waitUntil(10_000) { model().placement(slot)?.id?.let { it >= 0 } == true }
            val placed = requireNotNull(model().placement(slot))
            assertEquals(HOME_CELLS, placed.page * HOME_CELLS + placed.row * GRID_COLUMNS + placed.column)
            assertNull("Optional + reconfigurable must not leave a configuration transaction", controller().pendingPlacement)
            assertEquals(provider("OptionalConfigWidgetProvider").provider,
                controller().manager.getAppWidgetInfo(placed.id)?.provider)
            compose.onNodeWithText("Configure fixture widget").assertDoesNotExist()

            compose.runOnIdle { assertTrue(controller().reconfigure(placed.id)) }
            clickExternalActivity("Cancel fixture configuration")
            compose.waitUntil(5_000) { controller().reconfigureWidgetId == null }
            assertEquals(placed, model().placement(slot))
            assertTrue(placed.id in controller().host.appWidgetIds)

            compose.runOnIdle { assertTrue(controller().reconfigure(placed.id)) }
            clickExternalActivity("Use configured widget")
            compose.waitUntil(5_000) { controller().reconfigureWidgetId == null }
            assertEquals(placed, model().placement(slot))
            assertTrue(placed.id in controller().host.appWidgetIds)
        } finally { cleanup(before, idsBefore) }
    }

    @Test fun todayWidgetReopensItsProviderEditorWithoutChangingHomeOrReplacingTheBinding() {
        ready()
        val before = model().state.value
        val fixture = provider("OptionalConfigWidgetProvider")
        try {
            compose.runOnIdle { controller().addToToday(fixture, WidgetSpan(2, 2)) }
            compose.waitUntil(10_000) { model().state.value.todayWidgets.size > before.todayWidgets.size }
            val placed = model().state.value.todayWidgets.last()
            assertEquals(fixture.provider, controller().manager.getAppWidgetInfo(placed.id)?.provider)
            compose.runOnIdle { assertTrue(controller().reconfigure(placed.id)) }
            clickExternalActivity("Use configured widget")
            compose.waitUntil(5_000) { controller().reconfigureWidgetId == null }
            assertEquals(before.todayWidgets + placed, model().state.value.todayWidgets)
            assertEquals(before.widgetPlacements, model().state.value.widgetPlacements)
            assertTrue(placed.id in controller().host.appWidgetIds)
        } finally {
            compose.runOnIdle { model().setTodayWidgets(before.todayWidgets) }
        }
    }

    @Test fun cancelingPlacementOnTemporaryPageReturnsToLastPersistedHome() {
        ready()
        val before = model().state.value.layout
        val idsBefore = controller().host.appWidgetIds.toSet()
        try {
            prepareEmptySecondPage()
            val fixture = model().state.value.layout
            openCatalogAt()
            compose.onNodeWithTag("widget-catalog-search").performTextInput("Instant Conditions")
            compose.onNodeWithTag(providerTag("OptionalConfigWidgetProvider"), useUnmergedTree = true)
                .performScrollTo().performClick()
            compose.continueToPlacement()
            compose.onNodeWithContentDescription("Next home page").performClick()
            compose.waitUntil(5_000) {
                runCatching { compose.onNode(SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
                    "Home page 3 of 3")).fetchSemanticsNode() }.isSuccess
            }
            compose.onNodeWithTag("widget-placement-cancel").performClick()
            compose.onNode(SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
                "Home page 2 of 2")).assertExists()
            assertEquals(fixture, model().state.value.layout)
            assertEquals(idsBefore, controller().host.appWidgetIds.toSet())
        } finally { cleanup(before, idsBefore) }
    }

    @Test fun chosenProviderCanBePlacedOnANewBlankPage() {
        ready()
        val before = model().state.value.layout
        val idsBefore = controller().host.appWidgetIds.toSet()
        try {
            prepareEmptySecondPage()
            openCatalogAt()
            compose.onNodeWithTag("widget-catalog-search").performTextInput("Instant Conditions")
            val slot = model().nextWidgetSlot()
            compose.onNodeWithTag(providerTag("OptionalConfigWidgetProvider")).performScrollTo().performClick()
            compose.continueToPlacement()
            compose.onNodeWithContentDescription("Next home page").performClick()
            compose.waitForIdle()
            val target = compose.onNodeWithTag("home-cell-${2 * HOME_CELLS}").fetchSemanticsNode().boundsInRoot.center
            compose.onNodeWithTag("launcher-root").performTouchInput { click(target) }
            compose.onNodeWithTag("widget-placement-apply").assertIsEnabled().performClick()
            compose.waitUntil(10_000) { model().placement(slot)?.id?.let { it >= 0 } == true }
            val placed = requireNotNull(model().placement(slot))
            assertEquals("The selected provider must use the selected blank-page anchor", 2 * HOME_CELLS,
                placed.page * HOME_CELLS + placed.row * GRID_COLUMNS + placed.column)
        } finally { cleanup(before, idsBefore) }
    }
}
