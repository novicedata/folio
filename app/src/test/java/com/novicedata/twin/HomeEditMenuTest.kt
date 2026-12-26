package com.novicedata.twin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import org.junit.Assert.assertTrue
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

    @Test
    @Config(qualifiers = "w375dp-h667dp-xhdpi")
    fun wallpaperPetalsShareOneCenterAndLeaveTheLabelGapClear() {
        compose.setContent {
            Box(Modifier.width(EditMenuWidth).background(Color.Black)) {
                EditMenuRows({}, {}, {}, {}, {})
            }
        }
        val pixels = compose.onNodeWithTag("empty-space-wallpaper").captureToImage().toPixelMap()
        val scale = pixels.width / 252f
        fun ink(x: Int, y: Int) = pixels[(x * scale).toInt(), (y * scale).toInt()].red > .2f
        // The 22 dp glyph starts at x=30, with the label at x=64.
        for (x in listOf(32..36, 46..50)) {
            for (y in listOf(12..16, 26..30)) {
                assertTrue("Missing diagonal petal at $x, $y", x.any { i -> y.any { j -> ink(i, j) } })
            }
        }
        for (x in 53..62) for (y in 0 until 42) {
            assertTrue("Petal outside icon at $x, $y", !ink(x, y))
        }
    }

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
