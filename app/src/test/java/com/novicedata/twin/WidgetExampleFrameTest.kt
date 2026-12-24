package com.novicedata.twin

import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetExampleFrameTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun layout(frame: WidgetExampleFrame) {
        frame.measure(View.MeasureSpec.makeMeasureSpec(384, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(288, View.MeasureSpec.EXACTLY))
        frame.layout(0, 0, 384, 288)
    }

    @Test fun centresVisibleContentInsideAFullSizeRoot() {
        val frame = WidgetExampleFrame(context) { error("Missing preview") }
        val root = FrameLayout(context)
        root.addView(View(context).apply { setBackgroundColor(Color.BLACK) }, 192, 96)
        frame.addView(root)
        layout(frame)
        assertEquals(96f, root.translationX, 1f)
        assertEquals(96f, root.translationY, 1f)
        assertEquals(384, root.width)
        assertEquals(288, root.height)
    }

    @Test fun transparentLayoutRequestsFallback() {
        var missing = false
        val frame = WidgetExampleFrame(context) { missing = true }
        frame.addView(View(context))
        layout(frame)
        assertTrue(missing)
    }

    @Test fun brokenLayoutRequestsFallbackWithoutAddingLabel() {
        var missing = false
        val frame = WidgetExampleFrame(context) { missing = true }
        frame.bind(RemoteViews(context.packageName, 0))
        assertTrue(missing)
        assertEquals(0, frame.childCount)
    }
}
