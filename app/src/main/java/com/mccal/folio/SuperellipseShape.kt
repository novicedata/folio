package com.mccal.folio

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The corner the Duo's icons and library boxes actually carry (27.b.8.7.4, measured in
 * hidden_files/duo-liquid-rim-spec.md §8 by fitting the captures' corner contours): not a circular arc
 * but a superellipse arc, |x/a|^n + |y/a|^n = 1 about a centre inset by the tangent length a from each
 * corner, so the curve hugs the straight edges for most of its run and turns late, near the diagonal.
 * A circular arc of the same diagonal gap leaves the edge too early — the difference the eye reads as
 * "the rounding is different". The same parametric family as the clock ring's polar superellipse and
 * the SQUIRCLE icon look, applied to a rectangle's corners instead of a whole outline.
 *
 * The pack's tiles fit n ≈ 2.33 with a at 28.7% of the tile's width; the Duo's library boxes fit
 * n ≈ 2.5 with a at 22% of the box's width (the tangent length is the box's own, not the icons' —
 * the two are the same curve family at different sizes).
 */
internal const val TILE_ICON_EXPONENT = 2.33f
internal const val TILE_ICON_TANGENT_FRACTION = .287f
internal const val LIBRARY_BOX_EXPONENT = 2.5f
internal const val LIBRARY_BOX_TANGENT_FRACTION = .22f

/** Every app icon tile's outline: the pack's own measured corner, so Folio-drawn tiles match the swapped-in ones. */
internal val TileIconShape = SuperellipseCornerShape(TILE_ICON_EXPONENT, TILE_ICON_TANGENT_FRACTION)

/** The App Library category box's outline, at the Duo's own tangent length for a box of its size. */
internal val LibraryBoxShape = SuperellipseBoxShape(LIBRARY_BOX_EXPONENT, LIBRARY_BOX_TANGENT_FRACTION)

/**
 * A rectangle whose corners are superellipse arcs of [exponent], each arc's tangent length
 * [tangentFraction] of the width (clamped to half the shorter side), meeting the straight edges
 * tangentially. At exponent 2 this is exactly [androidx.compose.foundation.shape.RoundedCornerShape]
 * with that tangent length as its radius.
 */
internal class SuperellipseCornerShape(val exponent: Float, val tangentFraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val points = superellipseRectPoints(size.width, size.height, exponent, tangentFraction * size.width)
        if (points.size >= 4) {
            path.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
            path.close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is SuperellipseCornerShape && exponent == other.exponent && tangentFraction == other.tangentFraction

    override fun hashCode(): Int = 31 * exponent.hashCode() + tangentFraction.hashCode()
}

/**
 * The library box's corner, declared in the one form the backdrop lens will read. The lens
 * (kyant's stock one and Folio's fused copy alike) accepts a shape by type alone — kyant's own
 * rounded shape or a [CornerBasedShape] — and reads nothing from it but the four declared
 * corner sizes, which its shader spends as circular-arc radii; the outline itself it never
 * reads. 27.b.8.7.5's box died on exactly that: this curve drawn by the plain
 * [SuperellipseCornerShape] threw the lens's unsupported-shape exception the moment the
 * library opened. So the box's shape declares itself corner-based, its declared size the
 * tangent length itself — an arc of that radius and this curve agree at the tangent points
 * and hug the edges alike, parting only toward the diagonal, where the shader's arc stands
 * inside the silhouette by at most some 3 dp inside the refraction band — while
 * [createOutline] returns the same superellipse polyline [SuperellipseCornerShape] draws,
 * so the silhouette everything clips and trims by is the measured curve itself.
 *
 * The declared size is a percentage, and a percentage corner size is read off the shorter
 * side: exact here because the box is square (its aspect is fixed at 1), and a trap anywhere
 * else — this class is the box's alone and must not be reused on a surface that is not
 * square. The tiles keep the plain [SuperellipseCornerShape]: no lens reads them, and they
 * gain nothing by declaring a corner size.
 */
internal class SuperellipseBoxShape(val exponent: Float, val tangentFraction: Float) :
    CornerBasedShape(
        CornerSize((tangentFraction * 100f).roundToInt()),
        CornerSize((tangentFraction * 100f).roundToInt()),
        CornerSize((tangentFraction * 100f).roundToInt()),
        CornerSize((tangentFraction * 100f).roundToInt())) {
    /**
     * The contract's own outline method: the base holds the shape interface's method final,
     * resolves the four declared sizes to pixels there and hands them here (27.b.8.7.41 put
     * the outline on the interface's method instead, and the build refused it). The four
     * resolved sizes are the one tangent length in four places, so the polyline is struck
     * from the size exactly as [SuperellipseCornerShape] strikes it.
     */
    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection
    ): Outline {
        val path = Path()
        val points = superellipseRectPoints(size.width, size.height, exponent, tangentFraction * size.width)
        if (points.size >= 4) {
            path.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
            path.close()
        }
        return Outline.Generic(path)
    }

    /**
     * The contract's copy, held to this shape's own parameters: the four declared sizes are
     * one tangent length in four places, so a copy struck from different sizes could only
     * come back as a silently different curve — it returns this shape's own measure instead.
     * Nothing in Folio copies the box's shape.
     */
    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        SuperellipseBoxShape(exponent, tangentFraction)

    override fun equals(other: Any?): Boolean =
        other is SuperellipseBoxShape && exponent == other.exponent && tangentFraction == other.tangentFraction

    override fun hashCode(): Int = 31 * exponent.hashCode() + tangentFraction.hashCode()
}

/**
 * The outline points (x, y pairs, clockwise from the top edge's first tangent point) of a
 * [width] × [height] rectangle whose corners are superellipse arcs of [exponent] with tangent
 * length [tangent] (an absolute length, clamped to half the shorter side). Pure math, no UI
 * types, so the bake's bitmap path and the Compose shape draw the one curve from the one source,
 * and the unit tests can hold the points to the fitted equation.
 */
internal fun superellipseRectPoints(width: Float, height: Float, exponent: Float, tangent: Float, stepsPerCorner: Int = 28): FloatArray {
    if (width <= 0f || height <= 0f) return floatArrayOf(0f, 0f, width, 0f, width, height, 0f, height)
    val a = minOf(tangent, width / 2f, height / 2f)
    if (a <= 0f) return floatArrayOf(0f, 0f, width, 0f, width, height, 0f, height)
    val power = 2f / exponent
    // One corner's arc offsets from its centre toward the corner: (u, v) runs from (a, 0) to (0, a).
    val us = FloatArray(stepsPerCorner + 1)
    val vs = FloatArray(stepsPerCorner + 1)
    for (i in 0..stepsPerCorner) {
        val theta = (i.toFloat() / stepsPerCorner) * (Math.PI / 2.0)
        us[i] = a * cos(theta).toFloat().pow(power)
        vs[i] = a * sin(theta).toFloat().pow(power)
    }
    val out = ArrayList<Float>((stepsPerCorner + 1) * 8 + 8)
    fun add(x: Float, y: Float) { out.add(x); out.add(y) }
    add(a, 0f)
    add(width - a, 0f)
    for (i in stepsPerCorner downTo 0) add(width - a + us[i], a - vs[i])          // top-right, to (width, a)
    add(width, height - a)
    for (i in 0..stepsPerCorner) add(width - a + us[i], height - a + vs[i])       // bottom-right, to (width - a, height)
    add(a, height)
    for (i in stepsPerCorner downTo 0) add(a - us[i], height - a + vs[i])         // bottom-left, to (0, height - a)
    add(0f, a)
    for (i in 0..stepsPerCorner) add(a - us[i], a - vs[i])                        // top-left, back to (a, 0)
    return FloatArray(out.size) { out[it] }
}

/** The same outline as an Android path, for the icon bake's bitmap work, at an absolute [tangent]. */
internal fun superellipseAndroidPath(left: Float, top: Float, width: Float, height: Float, exponent: Float, tangent: Float): android.graphics.Path {
    val points = superellipseRectPoints(width, height, exponent, tangent)
    return android.graphics.Path().apply {
        if (points.size >= 4) {
            moveTo(left + points[0], top + points[1])
            for (i in 2 until points.size step 2) lineTo(left + points[i], top + points[i + 1])
            close()
        }
    }
}
