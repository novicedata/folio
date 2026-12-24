package com.novicedata.twin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppIconZoomTest {
    @get:Rule val compose = createComposeRule()

    private val app = AppEntry("com.example.art/.Main", "Artwork",
        Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
            val paint = Paint().apply { color = android.graphics.Color.RED }
            Canvas(this).drawRect(25f, 25f, 75f, 75f, paint)
        })

    @Test fun `a saved icon is not scaled again at draw time`() {
        val override = mutableStateOf(AppIconOverride())
        compose.setContent {
            CompositionLocalProvider(LocalAppIconStyles provides mapOf(app.id to override.value)) {
                Box(Modifier.background(Color.White).testTag("tile")) {
                    AppIcon(app, null, Modifier.size(96.dp), shape = TileIconShape, badge = false)
                }
            }
        }
        val tile = compose.onNodeWithTag("tile")
        val original = tile.captureToImage().toPixelMap()

        // The zoom is baked into the saved bitmap, so drawing it again must not grow the artwork, the
        // squircle or the light: the tile renders exactly as it did at 1.0x.
        compose.runOnIdle { override.value = AppIconOverride(zoom = 1.7f) }
        val enlarged = tile.captureToImage().toPixelMap()
        for (y in 0 until original.height) {
            for (x in 0 until original.width) assertEquals(original[x, y], enlarged[x, y])
        }

        compose.runOnIdle { override.value = AppIconOverride(zoom = .5f) }
        val reduced = tile.captureToImage().toPixelMap()
        for (y in 0 until original.height) {
            for (x in 0 until original.width) assertEquals(original[x, y], reduced[x, y])
        }

        compose.runOnIdle { override.value = AppIconOverride() }
        val reset = tile.captureToImage().toPixelMap()
        for (y in 0 until original.height) {
            for (x in 0 until original.width) assertEquals(original[x, y], reset[x, y])
        }
    }

    @Test fun `scaleArtwork grows and shrinks the artwork around the tile centre`() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
            val paint = Paint().apply { color = android.graphics.Color.RED }
            Canvas(this).drawRect(25f, 25f, 75f, 75f, paint)
        }
        assertTrue(scaleArtwork(bitmap, 1f) === bitmap)
        val enlarged = scaleArtwork(bitmap, 1.7f)
        assertEquals(100, enlarged.width)
        assertEquals(100, enlarged.height)
        assertEquals(android.graphics.Color.RED, enlarged.getPixel(15, 50))
        assertEquals(android.graphics.Color.RED, enlarged.getPixel(50, 50))
        assertEquals(android.graphics.Color.BLUE, enlarged.getPixel(0, 0))
        val reduced = scaleArtwork(bitmap, .5f)
        assertEquals(0, reduced.getPixel(15, 50))
        assertEquals(android.graphics.Color.RED, reduced.getPixel(50, 50))
    }

    @Test fun `dragging the editor slider saves the zoom and reset restores it`() {
        val current = mutableStateOf(AppIconOverride())
        var done = false
        compose.setContent { AppIconEditor(app, current.value, { current.value = it }, onDone = { done = true }) }
        val context = RuntimeEnvironment.getApplication()
        compose.onNodeWithText(context.getString(R.string.icon_zoom_value, 1f)).assertExists()

        val slider = compose.onNodeWithTag("icon-editor-zoom")
        slider.performScrollTo().performTouchInput { swipeRight() }
        compose.runOnIdle { assertTrue(current.value.zoom > 1.5f) }
        compose.onNodeWithText(context.getString(R.string.reset_icon)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(AppIconOverride(), current.value) }

        slider.performScrollTo().performTouchInput { swipeRight() }
        compose.onNodeWithTag("icon-editor-done").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(done)
            assertTrue(current.value.zoom > 1.5f)
        }
    }
}
