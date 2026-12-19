package com.mccal.folio

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpotlightSettingsWindowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun interruptedSpotlightFadeCannotCoverHomeOnReturn() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        val visible = mutableStateOf(true)
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                SpotlightOverlay(visible.value, { .5f }, LauncherState(), {}, {}, {})
            }
        }
        compose.runOnIdle { visible.value = false }
        compose.onNodeWithTag("spotlight-field").assertExists()
        compose.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.CREATED
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
        }
        compose.onNodeWithTag("spotlight-field").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "w411dp-h891dp")
    fun tappingResultLabelDimsOnlyItsIconAndLaunchesOnce() {
        val artwork = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.WHITE)
        }
        val apps = listOf("Test Alpha", "Test Beta").mapIndexed { index, name ->
            AppEntry("example.app$index/.Main", name, artwork)
        }
        val launches = mutableListOf<String>()
        compose.setContent {
            SpotlightOverlay(true, { 1f }, LauncherState(apps = apps), {}, { launches.add(it.label) }, {})
        }
        compose.onNodeWithTag("spotlight-field").performTextInput("Test")
        val label = compose.onNodeWithText("Test Beta", useUnmergedTree = true)
        fun brightness(name: String): Float {
            val icon = compose.onNodeWithContentDescription(name, useUnmergedTree = true)
            val pixels = icon.captureToImage().toPixelMap()
            return pixels[pixels.width / 2, pixels.height / 2].red
        }
        label.performTouchInput { down(center) }
        assertEquals(.75f, brightness("Test Beta"), .02f)
        assertEquals(1f, brightness("Test Alpha"), .02f)
        label.performTouchInput { up() }
        assertEquals(.75f, brightness("Test Beta"), .02f)
        compose.runOnIdle { assertEquals(listOf("Test Beta"), launches) }
    }

    private fun checkWindow(query: String, title: Int, imageName: String) {
        var host: View? = null
        compose.setContent {
            val view = LocalView.current
            SideEffect { host = view }
            SpotlightOverlay(true, { 1f }, LauncherState(spotlightHidden = setOf("SUGGESTIONS", "CONTACTS", "CALCULATOR", "WEB")), {}, {}, {})
        }
        compose.onNodeWithTag("spotlight-field").performTextInput(query)
        val application = ApplicationProvider.getApplicationContext<Application>()
        compose.onNodeWithText(application.getString(title)).assertIsDisplayed()
        System.getenv("FOLIO_UI_CAPTURE_DIR")?.let { directory ->
            val output = File(directory, imageName)
            output.parentFile.mkdirs()
            // Draw the view directly: Robolectric has no real Surface for Android's asynchronous PixelCopy API.
            compose.runOnIdle {
                val view = checkNotNull(host).rootView
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test @Config(qualifiers = "w360dp-h800dp")
    fun phoneSettingsFitCoverWindow() = checkWindow("display settings", R.string.display_brightness, "finder-cover.png")

    @Test @Config(qualifiers = "w820dp-h900dp")
    fun phoneSettingsFitInnerWindow() = checkWindow("notification settings", R.string.notifications_title, "finder-inner.png")
}
