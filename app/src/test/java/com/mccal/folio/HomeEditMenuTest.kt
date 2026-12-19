package com.mccal.folio

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w375dp-h667dp")
class HomeEditMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fourRowsDismissBeforeOpeningTheirDestination() = checkMenu()

    @Test
    @Config(qualifiers = "ko-rKR-w375dp-h667dp")
    fun koreanMenuMatchesReference() = checkMenu(listOf("위젯 추가", "사용자화", "배경화면 편집", "페이지 편집"))

    private fun checkMenu(labels: List<String>? = null) {
        val events = mutableListOf<String>()
        compose.setContent {
            HomeEditMenu(null, onDismiss = { events.add("dismiss") }, onWidgets = { events.add("widgets") },
                onWallpaper = { events.add("wallpaper") }, onLook = { events.add("look") },
                onPageOverview = { events.add("page-overview") })
        }
        val rows = listOf("widgets", "look", "wallpaper", "page-overview")
        compose.onAllNodes(hasClickAction()).assertCountEquals(4)
        compose.onNodeWithTag("home-edit-menu").assertWidthIsEqualTo(252.dp).assertHeightIsEqualTo(188.dp)
        rows.forEachIndexed { index, tag ->
            if (labels != null) compose.onNodeWithTag("empty-space-$tag").assertTextEquals(labels[index])
            compose.onNodeWithTag("empty-space-$tag").assertHeightIsEqualTo(42.dp)
                .assertTopPositionInRootIsEqualTo((10 + index * 42).dp)
        }
        rows.forEach { compose.onNodeWithTag("empty-space-$it").assertIsDisplayed().performClick() }
        compose.runOnIdle { assertEquals(rows.flatMap { listOf("dismiss", it) }, events) }
    }
}
