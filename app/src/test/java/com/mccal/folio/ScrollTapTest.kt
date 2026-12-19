package com.mccal.folio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScrollTapTest {
    @get:Rule val compose = createComposeRule()
    private val touch = IconTouch()
    private var recovered = 0
    private var clicks = 0

    @Test fun dimIncludesOverhangingBadgeAndLeavesCellAlone() {
        val launching = mutableStateOf(false)
        val menu = mutableStateOf(false)
        compose.setContent {
            Box(Modifier.size(120.dp).background(Color.White).testTag("cell")
                .iconTouch(touch).clickable(remember { MutableInteractionSource() }, indication = null) { launching.value = true }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(60.dp).pressFeedback(false, lifted = menu.value,
                    launching = launching.value, touch = touch, dimOnly = true).drawBehind {
                    drawRect(Color.White)
                    drawCircle(Color.Red, size.width / 5, Offset(size.width, 0f))
                })
            }
        }
        val cell = compose.onNodeWithTag("cell")
        fun checkPixels(brightness: Float) {
            val pixels = cell.captureToImage().toPixelMap()
            val w = pixels.width
            assertEquals(brightness, pixels[w / 2, w / 2].red, .02f)
            val badge = pixels[w * 4 / 5, w / 4]
            assertEquals(brightness, badge.red, .02f)
            assertEquals(0f, badge.green, .02f)
            assertEquals(Color.White, pixels[2, 2])
        }
        cell.performTouchInput { down(center) }
        checkPixels(.75f)
        cell.performTouchInput { up() }
        checkPixels(.75f)
        compose.runOnIdle { menu.value = true }
        checkPixels(1f)
    }

    private fun scrollingIcon() {
        compose.setContent {
            val scroll = rememberScrollState()
            // Hold a real scroll mutation open at a visually stationary position.
            LaunchedEffect(scroll) { scroll.scroll { awaitCancellation() } }
            Box(Modifier.size(160.dp).verticalScroll(scroll)) {
                Box(Modifier.height(400.dp)) {
                    Box(Modifier.size(120.dp).testTag("icon")
                        .iconTouch(touch) { recovered++ }
                        .clickable { clicks++ })
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun tapStopsScrollAndSelectsOnceThenSettledTapUsesClickable() {
        scrollingIcon()
        val icon = compose.onNodeWithTag("icon")
        icon.performTouchInput { down(center) }
        assertTrue(touch.down)
        icon.performTouchInput { up() }
        compose.runOnIdle {
            assertFalse(touch.down)
            assertEquals(1, recovered)
            assertEquals(0, clicks)
        }
        icon.performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(1, recovered)
            assertEquals(1, clicks)
        }
    }

    @Test fun dragCatchingScrollDoesNotSelect() {
        scrollingIcon()
        compose.onNodeWithTag("icon").performTouchInput {
            down(center)
            moveBy(Offset(0f, -center.y))
            up()
        }
        compose.runOnIdle { assertEquals(0, clicks + recovered) }
    }

    @Test fun holdCatchingScrollDoesNotSelect() {
        scrollingIcon()
        compose.onNodeWithTag("icon").performTouchInput {
            down(center)
            advanceEventTime(1000)
            up()
        }
        compose.runOnIdle { assertEquals(0, clicks + recovered) }
    }
}
