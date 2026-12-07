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
 * n ≈ 2.5 with a at 22% of the box's width when they were first measured. Since 27.b.8.7.99 the
 * three Folio-drawn surfaces — the tiles, the library boxes and the folder panels — carry the
 * one corner at the owner's word: the icons' fitted curve (n ≈ 2.33, the tangent length at
 * 28.7% of the surface's own width, or the panel's own corner size as an absolute length),
 * so an icon, a box and a panel set side by side turn the same corner.
 *
 * The box leaves that shared tangent in 27.b.8.8.1: the audit (panel-fan-boxcurve-audit-880)
 * measured the icons the device actually shows — the pack art's own baked corners, which the
 * .287 tile clip never reaches — at a ≈ 18.5% of their width, on two surfaces alike, so the
 * box set to the tiles' fitted .287 stood visibly rounder than the icons beside it. The box
 * turns the icons' exponent still, at the corner they wear: 18.5% of its own width, declared
 * to the lens by the standing whole-percent rule as 19.
 */
internal const val TILE_ICON_EXPONENT = 2.33f
internal const val TILE_ICON_TANGENT_FRACTION = .287f
internal const val LIBRARY_BOX_EXPONENT = 2.33f
internal const val LIBRARY_BOX_TANGENT_FRACTION = .185f

/** Every app icon tile's outline: the pack's own measured corner, so Folio-drawn tiles match the swapped-in ones. */
internal val TileIconShape = SuperellipseCornerShape(TILE_ICON_EXPONENT, TILE_ICON_TANGENT_FRACTION)

/** The App Library category box's outline: the icons' exponent at the corner the shown icons wear (27.b.8.8.1). */
internal val LibraryBoxShape = SuperellipseBoxShape(LIBRARY_BOX_EXPONENT, LIBRARY_BOX_TANGENT_FRACTION)

/**
 * A folder panel's outline (27.b.8.7.99): the icons' own superellipse corner at the panel's own
 * corner size — the tangent length an absolute [tangent] rather than a share of the width, the
 * panel being far wider than its corner is long. Until this build the panels stood on a plain
 * circular arc (RoundedCornerShape at 36/38 dp) while the icons and boxes turned the measured
 * curve; the panel turns it now too, its fill, its clips and its edge light all struck from the
 * one polyline [superellipseRectPoints] draws. No lens reads the panel (it stands in its own
 * window), so the plain [Shape] form serves, as it does for the tiles.
 */
internal class SuperellipsePanelShape(val exponent: Float, val tangent: androidx.compose.ui.unit.Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val points = superellipseRectPoints(size.width, size.height, exponent,
            with(density) { tangent.toPx() })
        if (points.size >= 4) {
            path.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
            path.close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is SuperellipsePanelShape && exponent == other.exponent && tangent == other.tangent

    override fun hashCode(): Int = 31 * exponent.hashCode() + tangent.hashCode()
}

/**
 * The folder panel's corner in the one form the backdrop lens will read — the glass twin of
 * [SuperellipsePanelShape], struck for the panel's standing glass in Home's window. The lens
 * (kyant's stock one and Folio's fused copy alike) accepts a shape by type alone — kyant's own
 * rounded shape or a [CornerBasedShape] — and reads nothing from it but the four declared
 * corner sizes, which its shader spends as circular-arc radii; the outline itself it never
 * reads. The plain panel shape is none of those, and 27.b.8.8.5's split glass handed it to the
 * lens: the moment a settled panel's glass first drew, the lens threw its unsupported-shape
 * exception and the launcher died on the folder's opening (27.b.8.8.7) — the box's death of
 * 27.b.8.7.5 come back on the panel. So the glass declares itself corner-based, its declared
 * size the panel's own corner size itself — a [CornerSize] struck from the [tangent] Dp, where
 * the box's is a whole percent: the box's tangent is a share of its width, the panel's an
 * absolute length, and no percent of the panel carries it whole. The contract's outline method
 * receives the four declared sizes resolved to pixels — the one tangent length in four
 * places — and strikes the same polyline [SuperellipsePanelShape] strikes from the same
 * [superellipseRectPoints], so the glass's silhouette is the panel's own curve, point for
 * point, and the Dialog's fill and light standing over the glass meet it exactly. The Dialog
 * keeps the plain shape: no lens reads it there, and the trim reads its exponent and tangent
 * off it for the corner fans.
 */
internal class SuperellipsePanelGlassShape(val exponent: Float, val tangent: androidx.compose.ui.unit.Dp) :
    CornerBasedShape(
        CornerSize(tangent),
        CornerSize(tangent),
        CornerSize(tangent),
        CornerSize(tangent)) {
    /**
     * The contract's own outline method, as on the box: the base resolves the four declared
     * sizes to pixels and hands them here, and the four are the one tangent length in four
     * places, so the polyline is struck from [topStart] exactly as [SuperellipsePanelShape]
     * strikes it from the same length — the two outlines are the one curve.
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
        val points = superellipseRectPoints(size.width, size.height, exponent, topStart)
        if (points.size >= 4) {
            path.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
            path.close()
        }
        return Outline.Generic(path)
    }

    /**
     * The contract's copy, held to this shape's own parameters, as the box's is: the four
     * declared sizes are one tangent length in four places, so a copy struck from different
     * sizes could only come back as a silently different curve.
     */
    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        SuperellipsePanelGlassShape(exponent, tangent)

    override fun equals(other: Any?): Boolean =
        other is SuperellipsePanelGlassShape && exponent == other.exponent && tangent == other.tangent

    override fun hashCode(): Int = 31 * exponent.hashCode() + tangent.hashCode()
}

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
    // One corner's arc offsets from its centre toward the corner: (u, v) runs from (a, 0) to (0, a).
    val offsets = superellipseCornerOffsets(exponent, a, stepsPerCorner)
    val us = FloatArray(stepsPerCorner + 1) { offsets[2 * it] }
    val vs = FloatArray(stepsPerCorner + 1) { offsets[2 * it + 1] }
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

/**
 * One corner's arc offsets from its centre toward the corner, as (u, v) pairs running from the
 * horizontal tangent (a, 0) to the vertical (0, a) — the one parametric run every superellipse
 * corner in the tree is struck from: [superellipseRectPoints] walks it into the outlines, and
 * the panels' edge light walks it into its corner fans (StatusRail's panel fan corners), so a
 * fan can never stand on a curve the silhouette does not draw.
 */
internal fun superellipseCornerOffsets(exponent: Float, tangent: Float, steps: Int): FloatArray {
    val power = 2f / exponent
    val out = FloatArray((steps + 1) * 2)
    for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * (Math.PI / 2.0)
        out[2 * i] = tangent * cos(theta).toFloat().pow(power)
        out[2 * i + 1] = tangent * sin(theta).toFloat().pow(power)
    }
    return out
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
