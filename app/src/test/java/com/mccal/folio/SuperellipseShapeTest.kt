package com.mccal.folio

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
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

    @Test fun `box outline lies on the fitted superellipse`() =
        assertCornerOnCurve(145f, LIBRARY_BOX_EXPONENT, LIBRARY_BOX_TANGENT_FRACTION)

    @Test fun `the box turns the icons exponent at the corner they wear`() {
        // The box and the panel turn the icons' fitted exponent (27.b.8.7.99, the owner's
        // word: every surface reads alike). The box's tangent leaves the tiles' fitted
        // .287 in 27.b.8.8.1: the audit (panel-fan-boxcurve-audit-880) measured the icons
        // the device actually shows — the pack art's own baked corners, which the .287
        // tile clip never reaches — at .185 of their width on two surfaces alike, and the
        // box at .287 stood visibly rounder beside them. The panel keeps the icons'
        // exponent at its own absolute corner size, as it stood.
        assertEquals(TILE_ICON_EXPONENT, LIBRARY_BOX_EXPONENT, .001f)
        assertEquals(.185f, LIBRARY_BOX_TANGENT_FRACTION, .001f)
        assertEquals(TILE_ICON_EXPONENT, SuperellipsePanelShape(TILE_ICON_EXPONENT, 36.dp).exponent, .001f)
    }

    @Test fun `the box shape declares its tangent length to the lens`() {
        // The backdrop lens reads a shape by type alone and spends its declared corner sizes
        // as arc radii (27.b.8.7.5 died of the plain shape it used to be): the box's shape
        // must be corner-based, declare the tangent length itself at all four corners, and
        // carry the fitted curve's own parameters, the ones its outline is struck from.
        // The declaration itself is a whole percent — CornerSize(Int) is the only form that
        // carries a share of the shape (27.b.8.7.43) — so the box's tangent, the measured
        // .185 the shown icons wear since 27.b.8.8.1, stands declared as its nearest whole
        // percent, 19, and reads back as that share of the shorter side; the outline below
        // keeps the fraction whole.
        assertTrue(LibraryBoxShape is CornerBasedShape)
        val size = Size(200f, 200f)
        val density = Density(1f)
        val tangent = (LIBRARY_BOX_TANGENT_FRACTION * 100f).roundToInt() / 100f *
            min(size.width, size.height)
        for (corner in listOf(LibraryBoxShape.topStart, LibraryBoxShape.topEnd,
            LibraryBoxShape.bottomEnd, LibraryBoxShape.bottomStart)) {
            assertEquals(tangent, corner.toPx(size, density), .01f)
        }
        assertEquals(LIBRARY_BOX_EXPONENT, LibraryBoxShape.exponent, .001f)
        assertEquals(LIBRARY_BOX_TANGENT_FRACTION, LibraryBoxShape.tangentFraction, .001f)
        // createOutline itself is not called here: it builds an Android Path, whose host-side
        // stub throws on the JVM this suite runs on. The points are struck from the shape
        // instance's own parameters instead and held to the fitted curve's equation.
        assertCornerOnCurve(145f, LibraryBoxShape.exponent, LibraryBoxShape.tangentFraction)
    }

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
        // so the box's exponent (pinned above to the fitted curve) reaches a corner measured
        // on the box's own curve rather than the stock arc.
        assertTrue(FOLIO_FUSED_LENS_SHADER.contains("uniform float superellipseExponent"))
        assertTrue(FOLIO_FUSED_LENS_SHADER.contains(
            "sdSuperellipseRect(centeredCoord, halfSize, radius, superellipseExponent)"))
        assertTrue(FOLIO_FUSED_LENS_SHADER.contains(
            "gradSdSuperellipseRect(centeredCoord, halfSize, gradRadius, superellipseExponent)"))
    }
}
