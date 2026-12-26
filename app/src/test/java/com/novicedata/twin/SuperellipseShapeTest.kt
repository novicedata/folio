package com.novicedata.twin

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The measured corner (duo-liquid-rim-spec §8): the outline points the shared shape and the icon
 * bake both draw from [superellipseRectPoints] must sit on the fitted superellipse, meet the edges
 * at the fitted tangent length, and hug the edges longer than the circular arc they replace.
 */
class SuperellipseShapeTest {

    private fun points(width: Float, height: Float, exponent: Float, fraction: Float): List<Pair<Float, Float>> {
        val flat = superellipseRectPoints(width, height, exponent, fraction * width)
        return (0 until flat.size step 2).map { flat[it] to flat[it + 1] }
    }

    /** Every sampled point inside the top-left corner's square lies on |x-a|^n + |y-a|^n = a^n. */
    private fun assertCornerOnCurve(width: Float, exponent: Float, fraction: Float) {
        val a = fraction * width
        val onCurve = points(width, width, exponent, fraction).filter { (x, y) -> x <= a + .01f && y <= a + .01f }
        assertTrue("the corner arc has samples", onCurve.size > 10)
        for ((x, y) in onCurve) {
            val sum = ((a - x) / a).pow(exponent) + ((a - y) / a).pow(exponent)
            assertEquals("point ($x, $y) on the superellipse", 1f, sum, .01f)
        }
    }

    @Test fun `tile outline lies on the fitted superellipse`() =
        assertCornerOnCurve(288f, TILE_ICON_EXPONENT, TILE_ICON_TANGENT_FRACTION)

    @Test fun `the panel glass shape declares its corner size to the lens`() {
        // The standing panel glass of 27.b.8.8.5 handed the lens the panel's plain shape and
        // died on its first draw (27.b.8.8.7): the glass's twin must be corner-based, and —
        // the panel's corner being an absolute length where the box's is a share of its
        // width — declare that length itself at all four corners, reading back as the same
        // length against any size, the way a Dp corner size resolves.
        val shape = SuperellipsePanelGlassShape(TILE_ICON_EXPONENT, 38.dp)
        assertTrue(shape is CornerBasedShape)
        val density = Density(2f)
        for (size in listOf(Size(296.9f, 353.5f), Size(200f, 200f))) {
            for (corner in listOf(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart)) {
                assertEquals(76f, corner.toPx(size, density), .01f)
            }
        }
        assertEquals(TILE_ICON_EXPONENT, shape.exponent, .001f)
        assertEquals(38.dp, shape.tangent)
        // The outline's points are the panel's own: struck from the resolved tangent the
        // contract hands the shape, they are superellipseRectPoints' at that length, held
        // to the fitted curve by the shared points tests above.
    }

    @Test fun `the arc meets the edges at the tangent length`() {
        val width = 288f
        val a = TILE_ICON_TANGENT_FRACTION * width
        val pts = points(width, width, TILE_ICON_EXPONENT, TILE_ICON_TANGENT_FRACTION)
        assertTrue(pts.any { (x, y) -> kotlin.math.abs(x - a) < .01f && y == 0f })
        assertTrue(pts.any { (x, y) -> x == 0f && kotlin.math.abs(y - a) < .01f })
        // The top edge between the two tangent points is straight.
        assertTrue(pts.filter { it.second == 0f }.all { (x, _) -> x >= a - .01f && x <= width - a + .01f })
    }

    @Test fun `the diagonal point stands at the fitted inset`() {
        val width = 288f
        val a = TILE_ICON_TANGENT_FRACTION * width
        val pts = points(width, width, TILE_ICON_EXPONENT, TILE_ICON_TANGENT_FRACTION)
        val nearest = pts.filter { (x, y) -> x <= a && y <= a }.minByOrNull { (x, y) -> kotlin.math.abs(x - y) }!!
        val expected = a - a * 2f.pow(-1f / TILE_ICON_EXPONENT)
        assertEquals(expected, nearest.first, .5f)
        assertEquals(expected, nearest.second, .5f)
    }

    @Test fun `exponent 2 is the circular arc`() {
        val width = 200f
        val a = .25f * width
        val corner = points(width, width, 2f, .25f).filter { (x, y) -> x <= a + .01f && y <= a + .01f }
        assertTrue(corner.size > 10)
        for ((x, y) in corner) {
            val distance = sqrt((a - x) * (a - x) + (a - y) * (a - y))
            assertEquals(a, distance, .05f)
        }
    }

    @Test fun `the superellipse hugs the edge longer than the arc of the same tangent`() {
        val width = 288f
        val a = TILE_ICON_TANGENT_FRACTION * width
        val corner = points(width, width, TILE_ICON_EXPONENT, TILE_ICON_TANGENT_FRACTION)
            .filter { (x, y) -> x <= a && y <= a }
        // Halfway along the tangent run, the curve still stands closer to the top edge than the
        // circular arc of the same tangent length does — the late turn the fit measured.
        val halfway = corner.minByOrNull { (x, _) -> kotlin.math.abs(x - a / 2) }!!
        val circleY = a - sqrt(a * a - (a / 2) * (a / 2))
        assertTrue("superellipse y ${halfway.second} inside circle y $circleY", halfway.second < circleY - 1f)
    }

    @Test fun `the fused lens measures its corner on the caller's curve`() {
        // The lens's distance is struck in AGSL, which this suite cannot run; what the JVM
        // can hold is the wiring — that the fused shader declares the exponent uniform and
        // that its main measures distance and gradient through the superellipse helpers,
        // so the tile's exponent (pinned above to the fitted curve) reaches a corner measured
        // on the tile's own curve rather than the stock arc.
        assertTrue(TWIN_FUSED_LENS_SHADER.contains("uniform float superellipseExponent"))
        assertTrue(TWIN_FUSED_LENS_SHADER.contains(
            "sdSuperellipseRect(centeredCoord, halfSize, radius, superellipseExponent)"))
        assertTrue(TWIN_FUSED_LENS_SHADER.contains(
            "gradSdSuperellipseRect(centeredCoord, halfSize, gradRadius, superellipseExponent)"))
    }
}
