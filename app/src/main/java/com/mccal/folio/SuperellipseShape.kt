package com.mccal.folio

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.pow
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
internal val LibraryBoxShape = SuperellipseCornerShape(LIBRARY_BOX_EXPONENT, LIBRARY_BOX_TANGENT_FRACTION)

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
