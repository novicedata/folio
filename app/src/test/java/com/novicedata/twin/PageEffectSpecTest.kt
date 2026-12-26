package com.novicedata.twin

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.abs

/** The transforms used by Flipbook's four effects. */
class PageEffectSpecTest {
    private val positions = listOf(-2f, -1f, -.6f, -.25f, 0f, .25f, .6f, 1f, 2f)

    @Test fun `the built-in effects as specs match the enum at every position`() {
        for (effect in PageEffect.CHOICES) {
            val spec = effect.spec!!
            positions.forEach { p ->
                assertEquals("$effect rotation at $p", effect.rotationY(p), spec.rotationY(p), 1e-4f)
                assertEquals("$effect scale at $p", effect.scale(p), spec.scale(p), 1e-4f)
                assertEquals("$effect pivot at $p", effect.pivotX(p), spec.pivotX(p), 1e-4f)
            }
            assertEquals(effect.cameraWidths, spec.cameraWidths, 1e-4f)
        }
        assertNull("None adds no layer", PageEffect.NONE.spec)
    }

    /** Positions across three pages either side, including small offsets near the ends of a swipe. */
    private val layerPositions: List<Float> = (-192..192).map { it / 64f } +
        listOf(-1e-6f, 1e-6f, .001f, -.37f, .37f, .999f, -.999f, 1.0001f, -1.0001f, 5f, -5f)

    /** Cover, inner, and the widths in between that Twin's panes and the Mockup Lab use, in pixels. */
    private val widths = listOf(720f, 984f, 1080f, 1248f, 1768f, 1968f, 2176f)

    /** The original layer transform, kept independent of the implementation for comparison. */
    private fun GraphicsLayerScope.original(spec: PageEffectSpec, position: Float, widthPx: Float) {
        val pivotX = when (spec.pivot) {
            PageEffectSpec.Pivot.CENTER -> .5f
            PageEffectSpec.Pivot.SEAM -> if (position > 0f) 0f else 1f
        }
        transformOrigin = TransformOrigin(pivotX, .5f)
        rotationY = spec.maxRotation * position.coerceIn(-1f, 1f)
        scaleX = 1f - spec.shrink * abs(position).coerceAtMost(1f)
        scaleY = scaleX
        cameraDistance = spec.cameraWidths * widthPx / 72f
    }

    /** Everything a layer can carry, as raw bits, so 0 and -0 or a last-digit difference would show. */
    private fun GraphicsLayerScope.snapshot(): List<Any?> = listOf(
        scaleX.toRawBits(), scaleY.toRawBits(), alpha.toRawBits(), translationX.toRawBits(), translationY.toRawBits(),
        shadowElevation.toRawBits(), rotationX.toRawBits(), rotationY.toRawBits(), rotationZ.toRawBits(),
        cameraDistance.toRawBits(), transformOrigin, shape, clip, renderEffect, compositingStrategy,
        ambientShadowColor, spotShadowColor,
    )

    private fun layer(block: GraphicsLayerScope.() -> Unit) = GraphicsLayerScope().apply(block).snapshot()

    @Test fun `every effect draws as before at every position and width`() {
        for (effect in PageEffect.CHOICES) {
            val spec = effect.spec!!
            for (width in widths) for (position in layerPositions) {
                val before = layer { original(spec, position, width) }
                val after = layer { applyPageEffect(spec, position, width) }
                assertEquals("$effect at $position on a $width px page", before, after)
            }
        }
    }

    // Skia puts the camera at cameraDistance x 72 pixels (Sk3DView::setCameraLocation), so a camera of N page widths
    // is N x width / 72, on any screen density. Dividing by the dpi instead put it 72/420 as far on the Fold8.
    @Test fun `the camera sits cameraWidths page widths away on any screen`() {
        val cube = PageEffect.CUBE.spec!!
        for (widthPx in listOf(1248f, 2176f, 1080f)) {
            assertEquals(cube.cameraWidths * widthPx, cube.cameraDistance(widthPx) * PageEffectSpec.POINTS_PER_INCH, .01f)
        }
        assertEquals(2 * 1248f / 72f, cube.cameraDistance(1248f), .001f)
    }
}
