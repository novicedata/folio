package com.mccal.folio

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w375dp-h667dp")
class HomeEditMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fourRowsDismissBeforeOpeningTheirDestination() {
        val events = mutableListOf<String>()
        compose.setContent {
            HomeEditMenu(null, onDismiss = { events.add("dismiss") }, onWidgets = { events.add("widgets") },
                onWallpaper = { events.add("wallpaper") }, onLook = { events.add("look") },
                onPageOverview = { events.add("page-overview") })
        }
        val rows = listOf("widgets", "look", "wallpaper", "page-overview")
        compose.onAllNodes(hasClickAction()).assertCountEquals(4)
        rows.forEach { compose.onNodeWithTag("empty-space-$it").assertIsDisplayed().performClick() }
        compose.runOnIdle { assertEquals(rows.flatMap { listOf("dismiss", it) }, events) }
    }
}
