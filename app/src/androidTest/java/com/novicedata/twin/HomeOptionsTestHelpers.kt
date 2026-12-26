package com.novicedata.twin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft

/** The four visual rows are for editing. Settings remains a named brush action. */
internal fun ComposeTestRule.openHomeCustomization() {
    if (onAllNodesWithTag("jiggle-customize").fetchSemanticsNodes().isEmpty()) {
        val margin = (-1..20).firstNotNullOfOrNull { candidate ->
            onNodeWithTag("home-options-margin-$candidate").takeIf { runCatching { it.assertIsDisplayed() }.isSuccess }
        } ?: error("No visible Home options margin")
        margin.performTouchInput { longClick() }
    }
    val label = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.twin_settings)
    val actions = onNodeWithTag("jiggle-customize").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
    runOnIdle { check(actions.single { it.label == label }.action()) }
}

/**
 * Opens the far-right widget page by swiping left past the last Home page, the way a finger
 * does: the slot past the last page is the widget page, and the pager itself carries its
 * "Widgets" state once it settles there. Swipes until the pager's state reads "Widgets", so
 * it works from any Home page and from the widget page or Discover either side of Home; the
 * bound keeps a stuck pager from swiping forever.
 */
internal fun ComposeTestRule.openFarRightWidgetPage() {
    for (attempt in 0 until 8) {
        val page = runCatching {
            onNodeWithTag("app-pager").fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        }.getOrNull()
        if (page == "Widgets") return
        onNodeWithTag("app-pager").performTouchInput { swipeLeft() }
        waitForIdle()
    }
    onNodeWithTag("app-pager").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Widgets"))
}

/** Opens the pins sheet (Choose Home apps) through Home's own customization. */
internal fun ComposeTestRule.openPinsSheet() {
    openHomeCustomization()
    onNodeWithTag("customization-home").performClick()
    onNodeWithText("Choose Home apps").performClick()
    waitForIdle()
}
