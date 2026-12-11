package com.mccal.folio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft

/** Opens customization through the same narrow background margin used on a packed Home page. */
internal fun ComposeTestRule.openHomeCustomization(page: Int? = null) {
    val margin = page?.let { onNodeWithTag("home-options-margin-$it") }
        ?: (-1..20).firstNotNullOfOrNull { candidate ->
            onNodeWithTag("home-options-margin-$candidate").takeIf {
                runCatching { it.assertIsDisplayed() }.isSuccess
            }
        }
        ?: error("No visible Home options margin")
    margin.performTouchInput {
        down(Offset(center.x, center.y))
        advanceEventTime(750)
        up()
    }
    waitForIdle()
    onNodeWithTag("empty-space-customize").performClick()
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
