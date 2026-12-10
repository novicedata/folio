package com.mccal.folio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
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
 * Opens the App Library by swiping left past the last Home page, the way a finger does since
 * 27.b.8.11.46 took the strip's library button out: a pull past the last page opens the overlay,
 * and the pager underneath stays on that page. Swipes until the library's search field shows, so
 * it works from any Home page and from the widget page or Discover either side of Home; the bound
 * keeps a stuck pager from swiping forever. Callers that need the library open from a known last
 * page can swipe once themselves instead.
 */
internal fun ComposeTestRule.openLibraryBySwipe() {
    for (attempt in 0 until 8) {
        if (runCatching { onNodeWithTag("library-search").assertIsDisplayed() }.isSuccess) return
        onNodeWithTag("app-pager").performTouchInput { swipeLeft() }
        waitForIdle()
    }
    onNodeWithTag("library-search").assertIsDisplayed()
}
