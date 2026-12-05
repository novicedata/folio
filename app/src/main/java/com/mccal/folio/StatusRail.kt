package com.mccal.folio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.graphics.graphicsLayer
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.isRuntimeShaderSupported
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import androidx.compose.animation.togetherWith
import androidx.compose.ui.text.TextStyle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.sqrt

/** How the side-rail status capsule looks. Saved with the launcher state. */
data class StatusStyle(
    val showTime: Boolean = true,
    val showDate: Boolean = true,
    val showBatteryPercent: Boolean = true,
    val glyph: StatusGlyph = StatusGlyph.GAUGE,
    val colorfulBattery: Boolean = true,
    /** A small bolt beside the percentage while charging. Off leaves the green colour and the moving light to say it. */
    val chargingBolt: Boolean = true,
    /** Frost strength shared by the status, dock and island capsules (0 = clear, 1 = solid). .33 is iOS's Dock glass token strength. */
    val railGlass: Float = .33f,
    /** A bell with a slash while the ringer is on silent or vibrate, like iPhone's status bar. */
    val showSilent: Boolean = true,
    /** The frosted capsule behind the status (the dock keeps its own). */
    val background: Boolean = true,
    /** Space between the status items (time, date, icons) in dp: [STANDARD_SPACING], or [COMPACT_SPACING] packed tight. */
    val spacing: Float = STANDARD_SPACING,
    /** Thicker rings with a clearer track (also on while Android's Bold text is on, see [RingLook]). */
    val strongRings: Boolean = false,
) {
    /** At or near Compact, text lines pack tight too, as the old Compact choice did. */
    val tight get() = spacing < (COMPACT_SPACING + STANDARD_SPACING) / 2f
    fun toJson(): org.json.JSONObject = org.json.JSONObject().put("showTime", showTime).put("showDate", showDate)
        .put("showBatteryPercent", showBatteryPercent).put("glyph", glyph.name).put("colorfulBattery", colorfulBattery).put("chargingBolt", chargingBolt)
        .put("railGlass", railGlass.toDouble()).put("showSilent", showSilent)
        .put("background", background).put("spacing", spacing.toDouble()).put("strongRings", strongRings)

    companion object {
        const val STANDARD_SPACING = 4f
        const val COMPACT_SPACING = 0f
        fun fromJson(j: org.json.JSONObject?): StatusStyle = if (j == null) StatusStyle() else StatusStyle(
            showTime = j.optBoolean("showTime", true), showDate = j.optBoolean("showDate", true),
            showBatteryPercent = j.optBoolean("showBatteryPercent", true),
            glyph = runCatching { StatusGlyph.valueOf(j.optString("glyph")) }.getOrDefault(StatusGlyph.GAUGE),
            colorfulBattery = j.optBoolean("colorfulBattery", true),
            chargingBolt = j.optBoolean("chargingBolt", true),
            railGlass = j.optDouble("railGlass", .33).toFloat().coerceIn(0f, 1f),
            showSilent = j.optBoolean("showSilent", true),
            background = j.optBoolean("background", true),
            strongRings = j.optBoolean("strongRings", false),
            // Before the slider, spacing was Standard or Compact.
            spacing = if (j.has("spacing")) j.optDouble("spacing", STANDARD_SPACING.toDouble()).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 16f) ?: STANDARD_SPACING
                else if (j.optBoolean("compactSpacing", false)) COMPACT_SPACING else STANDARD_SPACING)
    }
}

enum class StatusGlyph(@androidx.annotation.StringRes val label: Int) {
    RING(R.string.ring),
    /** Apple Watch Activity-style: battery, Wi-Fi and cellular as three nested rings. */
    RINGS(R.string.rings),
    /** The battery ring with the percentage inside, like iPhone's Batteries widget. */
    PERCENT(R.string.ring_with_percentage),
    /** The Duo's stack: the ring with the percentage inside, then the Wi-Fi and cellular marks under it, with SOS when there is no signal. */
    STACK(R.string.status_stack),
    /** One mark: the connection inside a battery arc, with the percentage above the arc's opening. */
    GAUGE(R.string.gauge),
    ICONS(R.string.icons), MINIMAL(R.string.battery_only), NONE(R.string.hidden),
}

/**
 * The Gauge's ring, split in two: gaps at the top for the percentage and at the bottom for the signal's dots.
 * Angles are Compose's: 0 is 3 o'clock and they grow clockwise.
 */
/**
 * How far each half of the Gauge's ring is filled, in degrees, for a battery level from 0 to 1. The left half fills
 * first, from the top down, so half a charge is the left half dark; the right then fills from the bottom up.
 */
internal fun gaugeSweeps(level: Float, side: Float = gaugeRing(2, showsReading = true).side): Pair<Float, Float> {
    val halves = level.coerceIn(0f, 1f) * 2f
    return minOf(halves, 1f) * side to (halves - 1f).coerceIn(0f, 1f) * side
}

/**
 * The Gauge's ring, as angles: the break at the top is opened just wide enough for the reading plus a margin either
 * side, so 100 has the same air around it as 9 does, and closes altogether when the percentage is off. The break at
 * the bottom is fixed, for the dots.
 */
internal fun gaugeRing(digits: Int, showsReading: Boolean): GaugeRing {
    val topGap = if (!showsReading) 0f else {
        val needed = gaugeReadingWidth(digits) + 2f * GAUGE_READING_PAD
        val half = Math.toDegrees(kotlin.math.asin((needed / (2f * GAUGE_RADIUS)).coerceIn(0f, 1f).toDouble())).toFloat()
        (half * 2f).coerceIn(60f, 130f)
    }
    val side = (360f - topGap - GAUGE_BOTTOM_GAP) / 2f
    val leftStart = 90f + GAUGE_BOTTOM_GAP / 2f
    return GaugeRing(topGap, side, leftStart, leftStart + side + topGap)
}

/** Where the Gauge's two arcs begin and how long they are, in degrees (0 is 3 o'clock, growing clockwise). */
internal data class GaugeRing(val topGap: Float, val side: Float, val leftStart: Float, val rightStart: Float)

/**
 * How tall the Gauge's reading is, as a fraction of the glyph's width. A full charge is three digits and takes a
 * smaller size so it still fits across the ring; 1 and 10 keep the larger one, since they have room.
 */
internal fun gaugeReadingSize(digits: Int): Float = if (digits > 2) .245f else .28f

/** Roughly how wide a reading of this many digits comes out, in the same fractions, for keeping it inside the mark. */
internal fun gaugeReadingWidth(digits: Int): Float = digits * gaugeReadingSize(digits) * .62f

/** Everything below is a fraction of the glyph's width: the mark is taller than it is wide, like the one it copies. */
private const val GAUGE_CENTER = .70f
private const val GAUGE_RADIUS = .36f
private const val GAUGE_DOT_GAP = .10f
private const val GAUGE_DOT_RADIUS = .045f
private const val GAUGE_DOT_PITCH = .15f
private const val GAUGE_BOTTOM_GAP = 66f
/** Air either side of the reading inside the break. */
private const val GAUGE_READING_PAD = .055f
/** Where drawWifiFan puts its apex and drawCellBars its middle, and where drawSearchingFan puts its apex. */
private const val GAUGE_FAN_ORIGIN = .56f
private const val GAUGE_SEARCH_ORIGIN = .60f

/** The status gauge never draws smaller than this (or the rail's own width, if narrower); compact windows are short, so a little less. */
internal val STATUS_GLYPH_MIN = 40.dp
internal val STATUS_GLYPH_MIN_COMPACT = 36.dp
internal val STATUS_GLYPH_MAX_COMPACT = 36.dp

/**
 * The liquid-glass recipe shared by the rail's capsule and the dock (floating-rail patch, step 6): a
 * saturation lift, a light frost, and the edge refraction that makes it glass rather than a translucent
 * panel. This library takes effect radii in pixels, so dp values convert against the scope's own density.
 *
 * Since 27.b.8.7.33 the chain is folded: the lift and the refraction are one strike, not two —
 * [folioFusedLens] runs the library's own refraction shader with the saturation folded into its
 * tail (see there), so the chain is the frost and the fused lens, two effect nodes where three
 * stood. The platform does not run a chain as one pass — it unfolds the chain into a graph and
 * strikes an intermediate target per node (the optimisation industry survey), so every node
 * folded away is a target a frame no longer allocates. On a runtime without runtime shaders
 * (below API 33) the refraction never ran either, and the chain is the lift and the frost
 * exactly as it was — the fold changes nothing there.
 */
internal fun BackdropEffectScope.folioGlassEffects(blurDp: Float = GlassLab.BAKED_BLUR_DP,
    bandDp: Float = GlassLab.BAKED_BAND_DP, strengthDp: Float = GlassLab.BAKED_STRENGTH_DP,
    exponent: Float = 2f) {
    if (isRuntimeShaderSupported()) {
        val blurPx = blurDp.dp.toPx()
        blur(blurPx)
        // The padding the old chain arrived at, struck by hand: the library's blur only raises
        // the scope's padding when an effect already stands in the chain (the lift used to be
        // that effect), so with the lift folded into the lens the raise is laid here instead,
        // and the fused lens takes its band back out of it exactly as the stock lens did —
        // the surface's layer stands the size it always stood.
        if (blurPx > padding) padding = blurPx
        folioFusedLens(bandDp.dp.toPx(), strengthDp.dp.toPx(), exponent)
    } else {
        vibrancy()
        blur(blurDp.dp.toPx())
    }
}

/**
 * The shared recipe over the frost plate, for a surface whose field already stands struck into
 * the recording it samples — the library boxes over the plate. The recipe's blur stands in the
 * recording (the plate's bake, [folioPlateBakeEffect]); its lift does not — since 27.b.8.7.33
 * the lift rides at the tail of the surface's own fused lens instead, so the box's chain is
 * the one fused strike and nothing else. The split is invisible in the result: the lift is a
 * per-pixel linear map and the refraction only chooses which pixel of the field to read, so
 * the two commute — the pixel the lens lands on carries the same colour lifted before the
 * landing or after it. On a runtime without runtime shaders the fused lens cannot run, and
 * there the plate's bake keeps the lift struck into the recording as it always did (the bake
 * reads the same support test), so the box wears it either way.
 */
internal fun BackdropEffectScope.folioGlassLens(bandDp: Float = GlassLab.BAKED_BAND_DP,
    strengthDp: Float = GlassLab.BAKED_STRENGTH_DP, exponent: Float = 2f) {
    if (isRuntimeShaderSupported()) folioFusedLens(bandDp.dp.toPx(), strengthDp.dp.toPx(), exponent)
}

/**
 * The library lens's own refraction shader, carried in Folio since 27.b.8.7.33 with the
 * recipe's saturation lift folded into its tail: the shader is the backdrop library's plain
 * refraction (its text stands in the library's AAR in the open), struck here through the
 * library's public runtimeShaderEffect with the same uniforms the stock lens sets — size,
 * offset, cornerRadii, refractionHeight, refractionAmount (negated, as the stock lens passes
 * it), depthEffect — and the same padding the stock lens leaves. The one change is at the
 * shader's two exits: the sampled colour runs through the shader's folioVibrant helper — the
 * saturation
 * of [FolioVibrantColorFilter] written in the shader (the luma weights 0.213 / 0.715 / 0.072,
 * mixed at 1.5) — before it stands. Folding the lift into the lens's tail takes one effect
 * node (and its intermediate target) out of every glass chain in the app, every frame.
 *
 * Since 27.b.8.7.45 the corner distance is struck on the caller's own curve: the shader
 * carries a superellipse exponent uniform, and the distance and gradient helpers measure
 * the corner as that superellipse (the p-norm first-order form, exact at the boundary and
 * within a twentieth of a point across the refraction band) instead of the stock circular
 * arc. At an exponent of 2 the form is the arc itself, figure for figure, so every surface
 * but the library boxes — the one caller that passes its measured 2.5 — refracts exactly
 * as it did; the stock arc helpers stand beside the new ones, unused by main, for the
 * comparison and for a gradient-only fallback should the fuller form ever cost too much.
 */
internal const val FOLIO_FUSED_LENS_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float superellipseExponent;


float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float sdSuperellipseCorner(float2 q, float radius, float n) {
    // q: the corner-local point, first quadrant (the caller clamps it to 0 and up).
    float2 a = q / radius;
    float u = pow(a.x, n) + pow(a.y, n);
    if (u <= 0.0) return -radius;
    float f = pow(u, 1.0 / n) - 1.0;
    float2 g = float2(pow(a.x, n - 1.0), pow(a.y, n - 1.0))
               * pow(u, (1.0 - n) / n) / radius;
    return f / length(g);
}

float sdSuperellipseRect(float2 coord, float2 halfSize, float radius, float n) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = sdSuperellipseCorner(max(cornerCoord, 0.0), radius, n);
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdSuperellipseRect(float2 coord, float2 halfSize, float radius, float n) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        float2 q = max(cornerCoord, 0.0);
        float2 a = q / radius;
        float u = max(pow(a.x, n) + pow(a.y, n), 1e-6);
        float2 g = float2(pow(a.x, n - 1.0), pow(a.y, n - 1.0)) * pow(u, (1.0 - n) / n);
        return sign(coord) * normalize(g);
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 folioVibrant(half4 color) {
    float luma = dot(float3(color.rgb), float3(0.213, 0.715, 0.072));
    color.rgb = half3(mix(float3(luma), float3(color.rgb), 1.5));
    return color;
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(coord, cornerRadii);

    float sd = sdSuperellipseRect(centeredCoord, halfSize, radius, superellipseExponent);
    if (-sd >= refractionHeight) {
        return folioVibrant(content.eval(coord));
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdSuperellipseRect(centeredCoord, halfSize, gradRadius, superellipseExponent) + depthEffect * normalize(centeredCoord));

    float2 refractedCoord = coord + d * grad;
    return folioVibrant(content.eval(refractedCoord));
}
"""

/**
 * The fused lens: the stock lens's own bookkeeping — its guard, its padding taken back by the
 * band, its corner radii struck off the scope's shape, its uniforms — with Folio's fused
 * shader standing where the stock refraction stood, under a cache key of Folio's own so the
 * library's shader cache never confuses the two. A shape the stock lens cannot read (anything
 * but a corner-based one) throws the stock lens's own exception, word for word: the fold does
 * not widen what the glass accepts. (In the shader the lift is the folioVibrant helper at its
 * two exits.)
 */
private fun BackdropEffectScope.folioFusedLens(refractionHeightPx: Float, refractionAmountPx: Float,
    exponent: Float = 2f) {
    if (refractionHeightPx <= 0f || refractionAmountPx <= 0f) return
    if (padding > 0f) padding = (padding - refractionHeightPx).coerceAtLeast(0f)
    val radii = folioCornerRadii()
        ?: throw UnsupportedOperationException("Only RoundedRectangularShape or CornerBasedShape is supported in lens effects.")
    // The library's shader cache is keyed on the key alone — the text is not part of the
    // key (its bytecode reads the map by key and only builds on a miss) — so the key
    // carries the shader's own version: FolioRefractionVibrant2 is the superellipse text.
    runtimeShaderEffect("FolioRefractionVibrant2", FOLIO_FUSED_LENS_SHADER, "content") {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("offset", -padding, -padding)
        setFloatUniform("cornerRadii", radii)
        setFloatUniform("refractionHeight", refractionHeightPx)
        setFloatUniform("refractionAmount", -refractionAmountPx)
        setFloatUniform("depthEffect", 0f)
        setFloatUniform("superellipseExponent", exponent)
    }
}

/**
 * A scope shape's corner radii in the stock lens's own order (top-left, top-right,
 * bottom-right, bottom-left), each capped at half the shape's smaller side — the extraction
 * the library's lens runs privately, restruck here for the fused lens off the same two shape
 * families Folio's glass wears. (The library's third family, its own rounded-rectangle shape,
 * no Folio surface wears, and it falls to the exception above as an unread shape would.)
 */
private fun BackdropEffectScope.folioCornerRadii(): FloatArray? = when (val shape = shape) {
    is AbsoluteRoundedCornerShape -> {
        val maxRadius = size.minDimension / 2f
        floatArrayOf(
            shape.topStart.toPx(size, this).coerceAtMost(maxRadius),
            shape.topEnd.toPx(size, this).coerceAtMost(maxRadius),
            shape.bottomEnd.toPx(size, this).coerceAtMost(maxRadius),
            shape.bottomStart.toPx(size, this).coerceAtMost(maxRadius))
    }
    is CornerBasedShape -> {
        val maxRadius = size.minDimension / 2f
        val isLtr = layoutDirection == LayoutDirection.Ltr
        val topLeft = if (isLtr) shape.topStart.toPx(size, this) else shape.topEnd.toPx(size, this)
        val topRight = if (isLtr) shape.topEnd.toPx(size, this) else shape.topStart.toPx(size, this)
        val bottomRight = if (isLtr) shape.bottomEnd.toPx(size, this) else shape.bottomStart.toPx(size, this)
        val bottomLeft = if (isLtr) shape.bottomStart.toPx(size, this) else shape.bottomEnd.toPx(size, this)
        floatArrayOf(
            topLeft.coerceAtMost(maxRadius),
            topRight.coerceAtMost(maxRadius),
            bottomRight.coerceAtMost(maxRadius),
            bottomLeft.coerceAtMost(maxRadius))
    }
    else -> null
}

/**
 * The shared recipe's vibrancy as a plain colour filter: the library's own saturation lift —
 * a saturation of 1.5 through the 0.213 / 0.715 / 0.072 luma weights, with no brightness and
 * no contrast laid on — which is exactly the matrix [ColorMatrix.setToSaturation] builds, the
 * same strike the backdrop library's vibrancy() lays through its own colour-controls matrix.
 * The fused lens carries the same lift in its shader (see [folioFusedLens]); this filter form
 * stands for the plate's bake on a runtime without runtime shaders, where the lift is struck
 * into the recording through [folioPlateBakeEffect] because no fused lens runs there.
 */
internal val FolioVibrantColorFilter: ColorFilter =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })

/**
 * The strikes the frost plate bakes into its recording for the boxes (27.b.8.7.29): the recipe's
 * blur at [blurPx], and — only where the boxes cannot strike the lift themselves — its vibrancy
 * ahead of it. The blur is linear, so it commutes with the field blur the plate's own drawing
 * already wears: a field struck at R and then at r is the field struck at √(R² + r²), so the
 * recording is the very field the boxes' old chain read, with the blur already in it. The lift
 * stood here too until 27.b.8.7.33: it rides at the tail of the boxes' fused lens now (see
 * [folioGlassLens]), one strike nearer the eye for the same colour — the lift and the
 * refraction commute, so which side of the landing it stands on cannot be seen — and the bake
 * keeps it only on a runtime without runtime shaders, where no fused lens runs and the box
 * would otherwise lose the lift altogether ([bakeVibrancy], struck off the same support test
 * the lens reads, so the two never part). Built fresh at each recording, off the recipe in
 * force, so the Glass Lab's blur still settles the boxes live while the lab runs. Null when
 * there is nothing to bake: no lift owed and no blur worth the name.
 */
internal fun folioPlateBakeEffect(blurPx: Float, bakeVibrancy: Boolean): RenderEffect? {
    val vibrant = if (bakeVibrancy) android.graphics.RenderEffect
        .createColorFilterEffect(FolioVibrantColorFilter.asAndroidColorFilter())
        .asComposeRenderEffect() else null
    return if (blurPx > .5f) {
        if (vibrant != null) BlurEffect(vibrant, blurPx, blurPx, TileMode.Clamp)
        else BlurEffect(null, blurPx, blurPx, TileMode.Clamp)
    } else vibrant
}

/**
 * The rail's own frost weight (27.b.8.7.14, rim spec §14): the shared recipe's 1.2 dp leaves the
 * ground's texture standing inside the rail almost unblurred — the texture's gradient energy read
 * 1.15 of the outside's against the Duo rail's .36, and a wallpaper ridge crossing the rail
 * stepped over 1.9 pt where the Duo's takes 3.0. The ridge's width scales with this radius, so
 * the rail's surfaces — the status capsule and the dock in its rail form, and no other surface —
 * take 1.9 dp: 1.2 struck up by the measured widths' own ratio, 3.0 over 1.9. The lens band, the
 * rim, the trim and the glow stand as they were, and the library's ground blur and the boxes' and
 * pill's lens blur keep the shared recipe. Provisional in the standing way of these knobs: the
 * next rail captures re-measure the ridge width and the texture ratio, and only this number moves
 * if it misses.
 */
internal const val FOLIO_RAIL_BLUR_DP = 1.9f

/**
 * How strong the rim light stands over a ground of this luma (0 to 1, in the weights the Duo's captures were
 * read in). The Duo's bright edge is not a fixed line laid over the glass: its peak follows the ground it
 * stands on, fitted off the Duo's and the SE3's libraries as peak ≈ min(253, .62 × luma + 122) on the 0–255
 * scale. What the highlight has to add over the element's own interior is the gap between that peak and the
 * interior, handed back as an alpha.
 */
internal fun folioRimAlpha(backdropLuma: Float): Float {
    val luma = backdropLuma.coerceIn(0f, 1f) * 255f
    val peak = minOf(253f, .62f * luma + 122f)
    return ((peak - luma) / 255f).coerceIn(0f, 1f)
}

/**
 * The luma of the ground the shared glass stands over, from the wallpaper copy's own measure when one is in
 * hand (see [SystemWallpaperCache.toneFor]) and the tone Android shares otherwise. The rim's strength and the
 * trim's apex light both read it; nothing is sampled per frame for it.
 */
@Composable
internal fun rememberBackdropLuma(): Float {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val aspect = configuration.screenWidthDp.toFloat() / configuration.screenHeightDp.coerceAtLeast(1)
    val tone = LocalWallpaperTone.current
    return SystemWallpaperCache.toneFor(aspect) ?: tone.primary?.let { argb ->
        (.299f * ((argb shr 16) and 0xFF) + .587f * ((argb shr 8) and 0xFF) + .114f * (argb and 0xFF)) / 255f
    } ?: if (tone.prefersDarkText) .75f else .25f
}

/**
 * The shared rim for Folio's glass (27.b.8.7.2): a bright line on the top and bottom edges only — the kyant
 * highlight's light turned to face straight down, so the side edges take none of it. Its strength is not
 * fixed: it is set from the tone of the wallpaper copy the glass stands over, measured once when that copy
 * lands, so a dark ground gets a dimmer line than a bright one, the way the Duo's own glass behaves. The
 * falloff is tightened in 27.b.8.7.3: sampled around a Duo pill's cap, the light's excess over the interior
 * falls to about two fifths by 45 degrees and nearly nothing by 75 — a cubic falloff (3) against the stock
 * linear one (1), whose shader spread (one and a half times the corner radius) otherwise carries the line
 * halfway down the sides. The stroke narrows in 27.b.8.7.7 from 1.5 dp to .5 (rim spec 10.3): the library
 * draws it centred on the boundary, so the outer half of the old width stood outside the silhouette and,
 * blurred, lit the ground beyond the edge — an excess of +22–27 a point out, where the Duo's edge dips
 * dark instead. The narrower stroke's outer half is gone, its light seated inside the edge; the spike's
 * own strength, the alpha above, stands exactly as measured.
 *
 * A caller standing on a ground it has measured for itself hands that luma over as [lumaOverride]
 * (27.b.8.7.9): the library box reads the ground under its own bounds, because the Duo's spike rides
 * on the ground under each element — the whole-picture tone this otherwise reads leaves a box on the
 * dark ridge lit like one under the sky. The relation the alpha is set by does not change, only the
 * ground it is set from; no override keeps the shared tone, as every other surface takes.
 */
@Composable
internal fun rememberFolioRimHighlight(lumaOverride: Float? = null): Highlight {
    val groundLuma = rememberBackdropLuma()
    return Highlight(
        width = .5.dp,
        blurRadius = .5.dp,
        alpha = folioRimAlpha(lumaOverride ?: groundLuma),
        style = HighlightStyle.Default(color = Color.White, blendMode = BlendMode.Plus, angle = 90f, falloff = 3f),
    )
}

/**
 * The library box's bottom-glow knob over a ground of this luma (0 to 1): a function of the ground,
 * not a fixed alpha (27.b.8.7.9, rim spec §11). The sweep of the whole Duo library, box by box
 * against the ground each stands on, read the bottom glow's excess at 1.7 pt as a line in that
 * ground — about 19 over an interior of 132, about 46 over one of 176, on the 0–255 scale — where
 * Folio's fixed band laid the same 48–66 over every ground alike, three times the Duo's over the
 * darkest boxes. A Plus band on this curve renders its excess at about 204 × its alpha, the mild
 * rise of the render with the ground folded in (the .28 knob's 48–66 across the sweep), so the
 * alpha that lands the Duo's line is the line through the two rendered anchors, about
 * .0023 × luma − .213 on the 0–255 scale: floored at .01 where the Duo's glow is spent, capped at
 * .20 just past its brightest measured ground. Provisional in this knob's standing way: the next
 * same-ground capture re-measures the total curve ground by ground, and only this line moves if
 * it misses.
 */
internal fun folioBoxBottomGlowAlpha(localLuma: Float): Float {
    val luma = localLuma.coerceIn(0f, 1f) * 255f
    return (.00228f * luma - .213f).coerceIn(.01f, .20f)
}

/** How the library box's dark line is struck: a black [alpha] laid [passes] times at the standing
 *  1.25 dp width. Two passes deepen the line without widening it, so the band's width distribution
 *  (rim spec §9.3) never moves — only its depth does. */
internal class FolioBoxTrim(val alpha: Float, val passes: Int)

/**
 * The library box's dark line over a ground of this luma (0 to 1), struck off rim spec §16
 * (27.b.8.7.24). The Duo's dip is an absolute drop — 73 to 83 of luma off the box's interior,
 * whatever the interior stands at — where a fixed black alpha takes a fraction of the interior and
 * so falls short exactly where the interior is dark: at the standing .30 the re-measure read drops
 * of 43 over an interior of 164, 22 over 107 and 19 over 97, and no single alpha reaches the dark
 * boxes (the bright one alone lands, at about .54). So the line follows each box's own ground
 * reading — the same reading the box's bottom glow and spike already take — as the inverse of the
 * interior it stands over. The dip the .30 line renders is the interior times a coverage the three
 * measured boxes put at about .87, .69 and .65 of the alpha, fitted as .30 + .0035 × luma on the
 * 0–255 scale; the alpha that lands a drop of 78 is that fraction turned back through the fit. Past
 * an alpha of 1 the stroke is laid twice instead, the second pass deepening the same 1.25 dp line
 * — compositing's own arithmetic, 1 − (1 − cα)² — so the darkest boxes approach the drop without
 * the band growing wider. A box with no ground in hand never reaches this function: it keeps the
 * standing .30, as every other surface does.
 *
 * The first device still (rim spec §16.6, 27.b.8.7.25) read the fit deep everywhere: drops of
 * 100–102 over the sky grounds, 123 over the ridge and 90–104 over the sand, against the Duo's
 * 73–83 — the coverage had been fitted off a recording, whose compression blurs a dip this narrow
 * shallow, so the alphas it solved ran deep on a still. The solved alpha is scaled back by
 * [folioBoxTrimCorrection], the still's own ratios per ground — about .77 over the sky, .64 over
 * the ridge, .80 over the sand — and the pass count is decided on the corrected alpha, so a ground
 * the correction pulls back under an alpha of 1 takes the single pass again.
 *
 * The still verification of that scale (§16.7, 27.b.8.7.26) read close but not in the band
 * everywhere: 76 over the sky, 70 and 69.5 just under it, 63.5 well under over the upper sand,
 * 92 still over it over the ridge — and the misses key on the ground behind the box, not the
 * interior over it, two boxes sharing an interior of 140 reading at opposite ends of the band
 * over a dark ground and a bright one. So the solved alpha takes one last scale,
 * [folioBoxTrimFinalScale], a curve over the ground struck off those five readings, and the pass
 * count is decided on the twice-scaled alpha as it was on the once-scaled. Provisional in this
 * knob's standing way: the next same-ground capture re-measures the dip box by box, and only this
 * fit moves if it misses.
 */
internal fun folioBoxTrim(localLuma: Float): FolioBoxTrim {
    val luma = (localLuma.coerceIn(0f, 1f) * 255f).coerceAtLeast(24f)
    val coverage = (.30f + .0035f * luma).coerceAtMost(1f)
    val fraction = (78f / luma).coerceAtMost(.92f)
    val corrected = fraction / coverage * folioBoxTrimCorrection(luma) * folioBoxTrimFinalScale(luma)
    return if (corrected <= 1f) {
        FolioBoxTrim(corrected.coerceAtLeast(.30f), 1)
    } else {
        FolioBoxTrim(((1f - sqrt(1f - corrected * coverage)) / coverage).coerceIn(.30f, 1f), 2)
    }
}

/**
 * The still-scale correction on the box trim's solved alpha (rim spec §16.6, 27.b.8.7.25), as a
 * curve over the ground's luma on the 0–255 scale, anchored where §16's fit was struck: .80 over
 * the sand's 97, .64 over the ridge's 107, .77 over the sky's 164, eased between the anchors and
 * held flat past them. The dip's width never moves — only the alpha this scales, and with it the
 * pass count [folioBoxTrim] decides.
 */
private fun folioBoxTrimCorrection(luma: Float): Float = when {
    luma <= 97f -> .80f
    luma < 107f -> .80f - .16f * (luma - 97f) / 10f
    luma < 164f -> .64f + .13f * (luma - 107f) / 57f
    else -> .77f
}

/**
 * The last scale on the box trim's solved alpha (rim spec §16.7, 27.b.8.7.26), a curve over the
 * ground's luma on the 0–255 scale, struck off the five boxes the still verification read once
 * the §16.6 correction was in. The ridge box still stood over the band — a drop of 92 against
 * the Duo's 73–83 — so the ridge's grounds take .85, held flat up to a ground of 110. The sand
 * boxes stood under it (69.5 and 63.5), so the scale rises over the sand's grounds: to 1.12 at
 * the lower sand's 131 and 1.20 at the upper sand's 150. From that peak it eases back to 1 at a
 * ground of 174 — the productivity box, over a sky ground of about 160 and reading 70, lands on
 * the ease at about 1.13, and the bright sky's own box, over a ground past 174 and reading 76,
 * already in the band, keeps 1. The scale keys on the ground behind the box alone: the ridge
 * and upper-sand boxes share an interior of 140 yet read at opposite ends of the band, and only
 * their grounds tell them apart. Eased between the anchors and held flat past them, as the
 * correction it multiplies is.
 */
private fun folioBoxTrimFinalScale(luma: Float): Float = when {
    luma <= 110f -> .85f
    luma < 135f -> .85f + .27f * (luma - 110f) / 25f
    luma < 152f -> 1.12f + .08f * (luma - 135f) / 17f
    luma < 174f -> 1.20f - .20f * (luma - 152f) / 22f
    else -> 1f
}

/**
 * The rail's dark line strength over a ground of this luma (0 to 1), struck off rim spec §14.1 and
 * §14.3 (27.b.8.7.22). The line every glass surface wears read two ways off the rail's captures: on
 * a bright ground Folio's dip stood at .43–.50 of the ground against the Duo's .35–.38, and on a
 * dark ground Folio's edge kept no notch at all — a smooth ramp where the Duo's boundary dips in a
 * narrow V to .46–.48 of the ground beside it, the same dip its bottom end carries at .5–.7 of the
 * ground outside. So the rail's line is drawn unclipped, centred on the boundary, its outer half
 * darkening the ground itself — the notch then stands whatever the glass interior does — and its
 * alpha follows the ground: .52 over a dark ground (the outer half lands at .48 of it), easing to
 * .42 over a bright one, whose inside core the deeper stroke pulls down toward the Duo's band. The
 * other surfaces keep the clipped line they have always worn. Provisional in the standing way of
 * these knobs: the next rail captures re-measure the dip on both grounds, and only this line moves
 * if it misses.
 */
internal fun folioRailTrimAlpha(backdropLuma: Float): Float {
    val t = ((backdropLuma.coerceIn(0f, 1f) - .35f) / .35f).coerceIn(0f, 1f)
    return .52f - .10f * t
}

/**
 * One trim site's struck outline and path, kept between draws (27.b.8.7.27): both are pure
 * functions of the shape, the element's size, the layout direction and the density, so the cache
 * holds the pair for the key last drawn and restrikes it only when the key moves. What it hands
 * back is the very outline and path the uncached strike produced — the cache holds results,
 * never approximations — and a surface that changes size (a box mid-scroll never does; a rail
 * across a fold does) simply restrikes on its first frame at the new size.
 */
private class FolioTrimDrawCache {
    private var keyShape: Shape? = null
    private var keySize: Size = Size.Zero
    private var keyLayoutDirection: LayoutDirection? = null
    private var keyDensity: Float = 0f
    private var keyFontScale: Float = 0f
    private var struckOutline: Outline? = null

    /** The path struck from [outline]'s return, valid until the next restrike. */
    var path: Path = Path()
        private set

    fun outline(shape: Shape, size: Size, layoutDirection: LayoutDirection,
        density: Float, fontScale: Float): Outline {
        struckOutline?.let {
            if (keyShape == shape && keySize == size && keyLayoutDirection == layoutDirection &&
                keyDensity == density && keyFontScale == fontScale) return it
        }
        val struck = shape.createOutline(size, layoutDirection,
            androidx.compose.ui.unit.Density(density, fontScale))
        keyShape = shape; keySize = size; keyLayoutDirection = layoutDirection
        keyDensity = density; keyFontScale = fontScale
        struckOutline = struck
        path = when (struck) {
            is Outline.Rounded -> Path().apply { addRoundRect(struck.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(struck.rect) }
            is Outline.Generic -> struck.path
        }
        return struck
    }
}

/**
 * The edge the Duo's glass wears, drawn on the glass itself (27.b.8.7.3; light retuned in 27.b.8.7.5),
 * clipped to the element's own silhouette so nothing of it can ever stand outside the shape: a dark line
 * seated on the boundary — about three fifths of a point of it inside, at .30 of black
 * since 8.7.8, aimed at the measured dip core of −40 to −45% on a bright ground (the rail's surfaces
 * leave that cut in 27.b.8.7.22 for an unclipped line whose strength follows the ground, the one
 * deliberate exception to the clip — see [folioRailTrimAlpha]; the library box keeps the clip but
 * follows its own ground since 27.b.8.7.24 — see [folioBoxTrim]) — and, over
 * it on the top and bottom edges, the bright band's light spreading inward on the measured stop curves of
 * [folioEdgeGlowFan]: asymmetric, the top weaker and shorter than the bottom.
 *
 * The rail's ends are not the bar's edges, though (the rim spec's rail re-measure): the long sides take the
 * dark line alone, and each short end takes an edge glow seated on the boundary itself — the elliptical
 * pools of 8.7.3, centred two and a half points in, read as dots on the device and are gone in 8.7.5.
 * [rail] asks for that cut; the bottom bar keeps the straight top-and-bottom glow.
 *
 * This replaces two stock pieces the glass used to take. The library's drop shadow (Shadow.Default: a 24 dp
 * blur at a tenth of black, offset down) is not the Duo's at all — the Duo drops no shadow — and it is drawn
 * outside the silhouette, so at a corner the two edges' haloes met and the glass read as squared off in a
 * dark patch (the mark at the rail's top corner). And the inner shadow that was meant to lay the side dip
 * never drew at all: the library's node fills the shape and clears a copy shifted by its offset, so at a
 * zero offset the two cancel exactly. Both are gone from every glass site; this trim is the edge now.
 */
@Composable
internal fun Modifier.folioGlassTrim(shape: Shape, rail: Boolean = false, box: Boolean = false,
    /** The luma of the ground this box itself stands on, when its caller has measured it (the library
     *  box, 27.b.8.7.9): the box's bottom glow follows it through [folioBoxBottomGlowAlpha], and its
     *  dark line through [folioBoxTrim] since 27.b.8.7.24. Null — every other caller, and a box with
     *  no ground in hand — keeps 27.b.8.7.8's fixed .14 glow and the standing .30 line. */
    boxGlowLuma: Float? = null,
    /** Whose lab knobs tune this surface's glow (27.b.8.7.16): the rail group's — the rail dock and
     *  the status capsule — or the library group's, which is every other caller and the default.
     *  The drawing branches below are untouched by the choice: the capsule still takes the plain
     *  branch it always took, only the multipliers it reads are its own group's. */
    railKnobs: Boolean = false): Modifier {
    // The lab's glow knobs (27.b.8.7.15) ride in on the shared recipe: all three stand at 1 while
    // the lab is off, so the trim below runs at its design state — the fan on, the glow's strength
    // and reach unscaled. Since 27.b.8.7.16 the recipe carries the rail group's own three beside
    // the library group's, and a surface reads its own group's set.
    val recipe = rememberGlassRecipe()
    val fanK = if (railKnobs) recipe.railFanStrength else recipe.fanStrength
    val glowK = if (railKnobs) recipe.railGlowStrength else recipe.glowStrength
    val sizeK = if (railKnobs) recipe.railGlowSize else recipe.glowSize
    // The rail's line and its bottom band follow the ground the surface stands on (27.b.8.7.22, rim
    // spec §14): read once here, the same reading the rim's own strength takes at these sites.
    val groundLuma = rememberBackdropLuma()
    // The drawn geometry is kept between draws (27.b.8.7.27): a scroll redraws these surfaces every
    // frame at sizes that stand still for pages at a time, and the outline and its path are pure
    // functions of the shape, the size, the layout direction and the density — so the pair is struck
    // once per such key and re-read, never rebuilt per frame. The drawing itself is untouched.
    val trimCache = remember { FolioTrimDrawCache() }
    return drawWithContent {
        drawContent()
        val outline = trimCache.outline(shape, size, layoutDirection, density, fontScale)
        val path = trimCache.path
        if (railKnobs) {
            // The rail's dark line, unclipped (27.b.8.7.22, rim spec §14.1/§14.3): centred on the
            // boundary, so its outer half stands on the ground itself and the Duo's notch — a dip
            // below the ground beside the edge — stands on dark grounds too, where the clipped
            // line below kept only the inside half and the edge read as a smooth ramp. Its alpha
            // follows the ground through folioRailTrimAlpha.
            drawPath(path, Color.Black, alpha = folioRailTrimAlpha(groundLuma), style = Stroke(width = 1.25.dp.toPx()))
        }
        clipPath(path) {
            // The dark line, centred on the boundary so the clip keeps its inside half: three quarters of
            // a point of it, the stroke a point and a quarter wide. The .30 alpha is provisional in
            // 27.b.8.7.8: 8.7.3's .38 rendered a −70% dip against the −40 to −45% target, so the alpha
            // does not interpolate linearly to the dip, and this step from .24 is to be confirmed by
            // re-measuring the dip core on the next same-ground capture before it is treated as final.
            // The rail's surfaces (railKnobs) draw their line unclipped above and skip this one.
            // The library box alone leaves the fixed alpha in 27.b.8.7.24 (rim spec §16): a box that
            // hands its ground's luma over takes folioBoxTrim of it — the inverse function that lands
            // the Duo's absolute dip drop on bright and dark boxes alike — while a box with no ground
            // measured keeps the standing .30, as the pill, the clear button and the bar dock do.
            if (!railKnobs) {
                val boxTrim = if (box) boxGlowLuma?.let { folioBoxTrim(it) } else null
                if (boxTrim != null) {
                    repeat(boxTrim.passes) {
                        drawPath(path, Color.Black, alpha = boxTrim.alpha, style = Stroke(width = 1.25.dp.toPx()))
                    }
                } else {
                    drawPath(path, Color.Black, alpha = if (rail) .28f else .30f, style = Stroke(width = 1.25.dp.toPx()))
                }
            }
            if (rail) {
                // 27.b.8.7.5 (rim spec 9.1, main plan): the elliptical apex pools are gone. Each short end
                // takes the box's edge glow instead, seated on the boundary itself (no 2.5 dp inset), so
                // the silhouette's own arc makes the horizontal falloff the Duo shows (about 31 pt wide,
                // gone by about 21 pt either side). Top: alpha .13 over 6.5 dp on the box-top stop curve.
                // Bottom: alpha .17 over 8 dp on a ^1.9 falloff. The kyant rim highlight still lays its
                // spike over this; the two together must not pass the Duo core's +74 over the interior.
                // 27.b.8.7.15 (rim spec §14): the cap's light is a fan off the cap's own centre now, on
                // the rail's flat taper — the Duo's rail light holds .85 to the whole of its apex
                // strength all the way around the cap, where the boxes' light decays.
                // 27.b.8.7.22 (rim spec §14.3): the bottom end's band rises from .17 to .22 — on a
                // bright ground the band never stood at all (an excess of +5 at most) where the Duo's
                // reads +35 to +65 over the interior, seated half a point to a point inside the
                // boundary — and its falloff follows the ground through folioRailBottomFractions, so
                // over a dark ground the band climbs wide the way the Duo's does. The dip the Duo
                // pairs with the band is the unclipped line drawn above.
                folioEdgeGlowFan(alpha0 = .13f * glowK, lengthDp = 6.5f * sizeK,
                    curve = glowTopCurve(6.5f * sizeK, sizeK), outline = outline, top = true,
                    taper = FOLIO_GLOW_RAIL_TAPER, fanK = fanK)
                folioEdgeGlowFan(alpha0 = .22f * glowK, lengthDp = 8f * sizeK,
                    curve = glowDistanceCurve(folioRailBottomFractions(groundLuma), 8f * sizeK),
                    outline = outline, top = false, taper = FOLIO_GLOW_RAIL_TAPER, fanK = fanK)
            } else {
                // 27.b.8.7.5 (rim spec 9.2): asymmetric stop curves, not the old symmetric linear fade.
                // Top alpha .14 over 7 dp. The bottom's knob splits by surface since 27.b.8.7.7 (rim
                // spec 10.3): every surface but the box (the pill, the clear button, the bar dock, the
                // capsule) renders its bottom glow unattenuated, so the shared .28 stood three to four
                // times the Duo's there; those take .09 on the same 9.5 dp curve. The box's own knob
                // halved to .14 in 27.b.8.7.8 and is a function of the box's own ground since
                // 27.b.8.7.9 (rim spec §11): the sweep found the Duo's glow riding on the ground
                // under each box, so a box that hands its ground's luma over takes
                // folioBoxBottomGlowAlpha of it, and only a box with no ground measured keeps .14.
                // 27.b.8.7.15 (rim spec §12): in each corner the band hands over to a fan — a radial
                // gradient off the corner arc's own centre, the stop curve read by radial distance
                // from the arc and eased down the Duo's measured decay along it. No stroke rides the
                // outline and no band edge stands inside the corner for the eye to read as a rim:
                // the two path attempts (27.b.8.7.10, 27.b.8.7.12) died of exactly that (§15).
                folioEdgeGlowFan(alpha0 = .14f * glowK, lengthDp = 7f * sizeK,
                    curve = glowTopCurve(7f * sizeK, sizeK), outline = outline, top = true,
                    taper = FOLIO_GLOW_ARC_TAPER, fanK = fanK)
                folioEdgeGlowFan(alpha0 = (if (box) boxGlowLuma?.let { folioBoxBottomGlowAlpha(it) } ?: .14f else .09f) * glowK,
                    lengthDp = 9.5f * sizeK, curve = glowDistanceCurve(FOLIO_GLOW_BOTTOM_FRACTIONS, 9.5f * sizeK),
                    outline = outline, top = false, taper = FOLIO_GLOW_ARC_TAPER, fanK = fanK)
            }
        }
    }
}

/**
 * Measured glow stops (rim spec 9.2): distance in dp from the edge paired with the fraction of the
 * edge alpha still standing there. The Duo's glow is not an exponential or a straight fade: it drops
 * fast at the head and keeps a long tail, so the table is used as measured.
 */
private val FOLIO_GLOW_TOP_STOPS = listOf(
    0f to 1f, .75f to .75f, 1.5f to .42f, 2.3f to .29f, 3f to .18f,
    3.8f to .13f, 4.6f to .10f, 5.4f to .055f, 6.2f to .02f, 7f to 0f,
)
/**
 * The bottom edges' stops, struck directly as gradient fractions (27.b.8.7.6): the fraction along
 * the gradient — 0 at the band's inner end, 1 at the edge itself — paired with the fraction of the
 * edge alpha standing there. The values are the measured bottom curve (rim spec 9.2: at distance d
 * over 9.5 dp the ratios 1, .80, .60, .48, .40, .32, .21, .14, .09, .05, 0) read in gradient order,
 * the measure at distance d standing at fraction 1 − d/9.5. Nothing is flipped or reversed at draw
 * time any more: 27.b.8.7.5 built its bottom stops by mirroring the distance table on every draw,
 * and that mirroring was the one piece of new arithmetic in the build that died entering the
 * library, so the table is now written exactly as the gradient takes it.
 */
private val FOLIO_GLOW_BOTTOM_FRACTIONS = listOf(
    0f to 0f, .1684f to .05f, .2632f to .09f, .3474f to .14f, .4316f to .21f,
    .5158f to .32f, .5895f to .40f, .6632f to .48f, .7368f to .60f, .8211f to .80f, 1f to 1f,
)

/**
 * The rail's bottom end (rim spec 9.1) in gradient fractions: the alpha ratio is the fraction
 * raised to an exponent the ground sets (27.b.8.7.22, rim spec §14.3). At 1.9 the rise crowds
 * against the edge — the shape struck on a bright ground — but the Duo's dark-ground band climbs
 * wide, spread over points of the end, where Folio's stood in one thin sample at the centre; so
 * over a dark ground the exponent eases to 1.25 and the same alpha stands further in, and over a
 * bright ground it keeps 1.9.
 */
private fun folioRailBottomFractions(backdropLuma: Float): List<Pair<Float, Float>> =
    cachedCurve(railBottomFractionsCache, backdropLuma) {
        val t = ((backdropLuma.coerceIn(0f, 1f) - .35f) / .35f).coerceIn(0f, 1f)
        val exponent = 1.25 + .65 * t
        (0..8).map { k -> (k / 8f) to Math.pow(k / 8.0, exponent).toFloat() }
    }

/**
 * The struck stop curves, kept (27.b.8.7.27): the curves below are pure functions of their
 * measures, and the trim had been restriking them — list mappings, a sort, a run of powers —
 * on every draw of every glass surface, which in a scroll is every frame. The strikes are kept
 * in small bounded caches keyed by the measures themselves, so a frame re-reads the list the
 * first strike made. The lists handed back are the very ones the uncached functions compute,
 * and no caller mutates them — the fan and the band only read.
 */
private fun <K> glowCurveCache(): MutableMap<K, List<Pair<Float, Float>>> =
    java.util.Collections.synchronizedMap(
        object : java.util.LinkedHashMap<K, List<Pair<Float, Float>>>(16, .75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<K, List<Pair<Float, Float>>>?) = size > 64
        })

private val glowTopCurveCache = glowCurveCache<Pair<Float, Float>>()
private val glowDistanceCurveCache = glowCurveCache<Pair<List<Pair<Float, Float>>, Float>>()
private val railBottomFractionsCache = glowCurveCache<Float>()

private fun <K> cachedCurve(cache: MutableMap<K, List<Pair<Float, Float>>>, key: K,
    strike: () -> List<Pair<Float, Float>>): List<Pair<Float, Float>> {
    synchronized(cache) { cache[key]?.let { return it } }
    val struck = strike()
    synchronized(cache) { cache[key] = struck }
    return struck
}

/**
 * The top glow's stop curve cut for a band of [lengthDp] under the lab's reach multiplier [sizeK]
 * (27.b.8.7.15): the measured curve's distances stretch by the multiplier, stops past the band's
 * length are dropped and the last stop is pinned to the length — the same cut 27.b.8.7.5's glow
 * made, so the rail's shorter top band reuses the box curve's head exactly as it did.
 */
internal fun glowTopCurve(lengthDp: Float, sizeK: Float): List<Pair<Float, Float>> =
    cachedCurve(glowTopCurveCache, lengthDp to sizeK) {
        val scaled = FOLIO_GLOW_TOP_STOPS.map { (d, r) -> (d * sizeK) to r }
        scaled.filter { it.first < lengthDp } + (lengthDp to 0f)
    }

/**
 * A bottom curve struck as gradient fractions ([FOLIO_GLOW_BOTTOM_FRACTIONS]: 0 at the band's
 * inner end, 1 at the edge) read back as a distance curve over a band of [lengthDp] — the fan
 * below wants every curve as distance-from-the-edge. The conversion is the gradient's own
 * geometry (a point d in from the edge stands at fraction 1 − d/length), so the band the
 * fractions used to draw and the fan draw the same curve.
 */
internal fun glowDistanceCurve(fractions: List<Pair<Float, Float>>, lengthDp: Float): List<Pair<Float, Float>> =
    cachedCurve(glowDistanceCurveCache, fractions to lengthDp) {
        fractions.map { (f, r) -> ((1f - f) * lengthDp) to r }.sortedBy { it.first }
    }

/**
 * How the corner light eases as it rides the arc (27.b.8.7.15, rim spec §12): arc distance in dp
 * from the tangent point paired with the share of the edge's strength still standing there — the
 * Duo's own decay, whole at the tangent, about .76 at 17 dp around the turn, .45 at 30, with a
 * held tail past the measured run.
 */
private val FOLIO_GLOW_ARC_TAPER = listOf(
    0f to 1f, 6f to .95f, 10f to .88f, 14.5f to .76f, 19.5f to .64f, 24.5f to .56f, 29.5f to .45f, 40f to .40f,
)

/**
 * The rail cap's own easing (rim spec §14): the Duo's rail light does not decay around its cap
 * but holds between .85 and the whole of its apex strength all the way around, so the cap's fan
 * rides this flat run rather than the boxes' decay — the two tables are separate and never
 * shared, the same separation 27.b.8.7.12 kept for its tapers.
 */
private val FOLIO_GLOW_RAIL_TAPER = listOf(
    0f to 1f, 13f to .97f, 25f to .92f, 40f to .87f, 64f to .85f,
)

/** A (position, value) table read at [x] with straight runs between its points, clamped at both
 *  ends. Pure, so the unit tests can hold it. */
internal fun glowTableAt(table: List<Pair<Float, Float>>, x: Float): Float {
    if (table.isEmpty()) return 0f
    if (x <= table.first().first) return table.first().second
    if (x >= table.last().first) return table.last().second
    for (i in 1 until table.size) {
        if (x <= table[i].first) {
            val (x0, y0) = table[i - 1]
            val (x1, y1) = table[i]
            return if (x1 > x0) y0 + (y1 - y0) * (x - x0) / (x1 - x0) else y1
        }
    }
    return table.last().second
}

/** One corner of a rounded outline, ready for its fan: the arc's centre, its radius, the square
 *  of element the quarter arc stands in, and the boundary's angles at the horizontal edge's
 *  tangent point and the vertical edge's (degrees, the canvas's own measure). */
private class GlowCorner(val center: Offset, val radiusPx: Float, val quarter: Rect,
    val startAngle: Float, val endAngle: Float)

/**
 * The two corners of one horizontal edge of [outline], or null when the outline is not a rounded
 * rect at all (a free path keeps the straight band it has always worn). A corner whose arc is
 * not circular — an ellipse the radial fan cannot follow — comes back null on its own side and
 * that side keeps the band.
 */
private fun glowCorners(outline: Outline, top: Boolean): Pair<GlowCorner?, GlowCorner?>? {
    if (outline !is Outline.Rounded) return null
    val rr = outline.roundRect
    fun corner(cx: Float, cy: Float, radius: CornerRadius, left: Boolean, start: Float, end: Float): GlowCorner? {
        if (radius.x <= 0f || abs(radius.x - radius.y) > 1f) return null
        val r = radius.x
        val qLeft = if (left) cx - r else cx
        val qTop = if (top) cy - r else cy
        return GlowCorner(Offset(cx, cy), r, Rect(qLeft, qTop, qLeft + r, qTop + r), start, end)
    }
    return if (top) {
        corner(rr.left + rr.topLeftCornerRadius.x, rr.top + rr.topLeftCornerRadius.y,
            rr.topLeftCornerRadius, left = true, start = -90f, end = -180f) to
        corner(rr.right - rr.topRightCornerRadius.x, rr.top + rr.topRightCornerRadius.y,
            rr.topRightCornerRadius, left = false, start = -90f, end = 0f)
    } else {
        corner(rr.left + rr.bottomLeftCornerRadius.x, rr.bottom - rr.bottomLeftCornerRadius.y,
            rr.bottomLeftCornerRadius, left = true, start = 90f, end = 180f) to
        corner(rr.right - rr.bottomRightCornerRadius.x, rr.bottom - rr.bottomRightCornerRadius.y,
            rr.bottomRightCornerRadius, left = false, start = 90f, end = 0f)
    }
}

/**
 * One edge's inward glow (27.b.8.7.5's band, 27.b.8.7.15's fan), drawn inside the caller's
 * silhouette clip: a white Plus light easing through [curve] (dp from the edge, fraction of
 * [alpha0]) and gone by [lengthDp]. The straight run between the corners keeps the band exactly
 * as it was; in each corner the light is a fan instead — a radial gradient centred on the corner
 * arc's own centre, the same curve read by radial distance from the arc, eased along the arc by
 * [taper]. The fan draws no stroke and seats no band on the outline, so no inner edge stands in
 * the corner for the eye to read as a rim — the fault both path attempts died of (rim spec §15).
 * At the tangent line the two agree exactly: below the arc's centre the fan's radial distance is
 * the band's depth, so the light is continuous across the seam. [fanK] is the lab's fan knob:
 * at 0 the corners keep the plain band and the glow stands as it did before the fan; between 0
 * and 1 the band's share of the corner hands over to the fan; past 1 the fan stands stronger.
 */
private fun DrawScope.folioEdgeGlowFan(alpha0: Float, lengthDp: Float, curve: List<Pair<Float, Float>>,
    outline: Outline, top: Boolean, taper: List<Pair<Float, Float>>, fanK: Float) {
    if (alpha0 <= 0f) return
    val length = lengthDp.dp.toPx()
    // The band's gradient stops off the distance curve: the top's gradient runs from the edge
    // (fraction 0) inward, the bottom's from the band's inner end (fraction 0) to the edge —
    // the same stops the pre-fan glow drew, so the straight run is unchanged.
    val bandStops = normalizeGlowStops(curve.map { (d, r) ->
        (if (top) d / lengthDp else 1f - d / lengthDp) to
            Color.White.copy(alpha = (alpha0 * r).coerceIn(0f, 1f))
    })
    val corners = if (fanK > 0f) glowCorners(outline, top) else null
    if (corners == null) {
        drawGlowBand(top = top, length = length, stops = bandStops)
        return
    }
    val (left, right) = corners
    drawGlowBand(top = top, length = length, stops = bandStops,
        fromX = left?.center?.x ?: 0f, toX = right?.center?.x ?: size.width)
    for (corner in listOfNotNull(left, right)) {
        if (fanK < 1f) drawGlowBand(top = top, length = length,
            stops = normalizeGlowStops(bandStops.map { (f, c) -> f to c.copy(alpha = c.alpha * (1f - fanK)) }),
            fromX = corner.quarter.left, toX = corner.quarter.right)
        drawCornerFan(corner, curve, alpha0, taper, fanK)
    }
}

/**
 * One corner's fan: the quarter arc cut into sectors, each sector a radial gradient off the
 * arc's centre with the stop curve read by radial distance, its strength eased by the sector's
 * own place along the arc. Twelve sectors keep the easing's steps at a few hundredths of the
 * edge alpha — under the light's own noise on a real ground — and every sector is clipped to
 * its slice of the corner's square, so nothing of the fan stands outside the arc's quarter.
 */
private fun DrawScope.drawCornerFan(corner: GlowCorner, curve: List<Pair<Float, Float>>, alpha0: Float,
    taper: List<Pair<Float, Float>>, fanK: Float) {
    val sectors = 12
    val c = corner.center
    val r = corner.radiusPx
    val oval = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
    for (j in 0 until sectors) {
        val a0 = corner.startAngle + (corner.endAngle - corner.startAngle) * j / sectors
        val a1 = corner.startAngle + (corner.endAngle - corner.startAngle) * (j + 1) / sectors
        val sDp = (r * abs((a0 + a1) / 2f - corner.startAngle) * (Math.PI / 180.0).toFloat()) / density
        val mult = fanK * glowTableAt(taper, sDp)
        if (mult <= 0f) continue
        val sector = Path().apply {
            moveTo(c.x, c.y)
            arcTo(oval, a0, a1 - a0, false)
            close()
        }
        clipPath(sector) {
            drawRect(glowFanBrush(curve, r, c, alpha0, mult),
                topLeft = Offset(corner.quarter.left, corner.quarter.top),
                size = Size(corner.quarter.width, corner.quarter.height), blendMode = BlendMode.Plus)
        }
    }
}

/**
 * The fan's radial brush for one sector: the stop curve turned inside out — each measured
 * distance from the edge becomes a radius in from the arc, its colour the curve's share of
 * [alpha0] at the sector's own strength [mult]. The centre stop reads the curve a radius deep,
 * which is nothing at all past the glow's reach, so the fan dies before the corner's heart.
 */
private fun DrawScope.glowFanBrush(curve: List<Pair<Float, Float>>, radiusPx: Float, center: Offset,
    alpha0: Float, mult: Float): Brush {
    val raw = ArrayList<Pair<Float, Color>>(curve.size + 1)
    for ((dDp, ratio) in curve) {
        val rho = radiusPx - dDp.dp.toPx()
        if (rho >= 0f) raw += (rho / radiusPx) to Color.White.copy(alpha = (alpha0 * ratio * mult).coerceIn(0f, 1f))
    }
    raw += 0f to Color.White.copy(alpha = (alpha0 * glowTableAt(curve, radiusPx / density) * mult).coerceIn(0f, 1f))
    return Brush.radialGradient(colorStops = normalizeGlowStops(raw), center = center, radius = radiusPx)
}

/** The glow band itself, shared by both edges: a Plus rect of [length] seated on the chosen
 *  edge, over the span [fromX, toX) — the whole width unless a corner fan takes the ends. */
private fun DrawScope.drawGlowBand(top: Boolean, length: Float, stops: Array<Pair<Float, Color>>,
    fromX: Float = 0f, toX: Float = size.width) {
    if (toX <= fromX) return
    if (top) {
        drawRect(Brush.verticalGradient(colorStops = stops, startY = 0f, endY = length),
            topLeft = Offset(fromX, 0f), size = Size(toX - fromX, length), blendMode = BlendMode.Plus)
    } else {
        drawRect(Brush.verticalGradient(colorStops = stops, startY = size.height - length, endY = size.height),
            topLeft = Offset(fromX, size.height - length), size = Size(toX - fromX, length), blendMode = BlendMode.Plus)
    }
}

/**
 * Makes a gradient's stops safe for the shader whatever a table's arithmetic produced (27.b.8.7.6):
 * non-finite fractions are dropped, the rest are clamped into [0, 1] and sorted ascending, duplicate
 * fractions collapse keeping the later stop, and at least two stops are guaranteed — a single
 * surviving stop is spread to both ends, and an empty list becomes a clear band. Pure, so the unit
 * tests can hold it.
 */
internal fun normalizeGlowStops(stops: List<Pair<Float, Color>>): Array<Pair<Float, Color>> {
    val cleaned = stops.filter { it.first.isFinite() }
        .map { it.first.coerceIn(0f, 1f) to it.second }
        .sortedBy { it.first }
    val deduped = ArrayList<Pair<Float, Color>>(cleaned.size)
    for (stop in cleaned) {
        if (deduped.isNotEmpty() && deduped[deduped.lastIndex].first == stop.first) deduped[deduped.lastIndex] = stop
        else deduped.add(stop)
    }
    return when {
        deduped.size >= 2 -> deduped.toTypedArray()
        deduped.size == 1 -> arrayOf(0f to deduped[0].second, 1f to deduped[0].second)
        else -> arrayOf(0f to Color.Transparent, 1f to Color.Transparent)
    }
}

/** Shared capsule look for the side rail (status, dock, island). */

/**
 * The rail's bottom edge in window coordinates, published by the rail itself as it lays out.
 * Surfaces that must clear the ring — the library's index strip — read it from here instead of
 * the launcher's composition passing it down: the strip then follows the ring wherever a later
 * pass resizes or moves it, and the launcher's own composition stays untouched.
 */
internal object RailWindowPosition {
    var bottomPx: Float by mutableFloatStateOf(0f)
    var centerPx: Float by mutableFloatStateOf(0f)
}

/**
 * Whether the library's search is focused, published by the library itself. While it is, the
 * rail glides up toward the top of the window the way the Duo's ring does, so the index strip
 * below it gains the height it needs; the strip reads the rail's published position, so it
 * follows the rise on its own.
 */
internal object LibrarySearchSignal {
    var active: Boolean by mutableStateOf(false)
}

@Composable
fun StatusRail(
    status: DeviceStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    iconSize: Dp = 40.dp,
    locationInUse: Boolean = false,
    island: (@Composable () -> Unit)? = null,
    style: StatusStyle = StatusStyle(),
    /** The Focus that's on: its icon sits above the time, as iPhone shows it beside the clock. */
    focus: FocusMode? = null,
    /** A tap on the rail, as on the iPhone Duo's status control: Home passes the one that opens Control Center. Null leaves the rail plain. */
    onOpen: (() -> Unit)? = null,
    openLabel: String? = null,
    /** The live backdrop of the wallpaper + pager under the rail, for the capsule's glass. Null keeps the flat frost. */
    backdrop: Backdrop? = null,
) {
    // Text sits on the frosted capsule, not straight on the wallpaper, so pick its color from how light the capsule
    // looks: the wallpaper's main color seen through the glass. An explicit Light or Dark "Text on Home" still wins.
    val tone = LocalWallpaperTone.current
    val glassColor = DockGlassTint
    val homeInk = LocalHomeInk.current.let { base ->
        if (!base.automatic) base else {
            val wallpaperLum = tone.primary?.let { Color(it).luminance() } ?: if (tone.prefersDarkText) .75f else .25f
            // Without the capsule the text sits right on the wallpaper.
            val capsuleLum = if (!style.background) wallpaperLum
                else wallpaperLum + (glassColor.luminance() - wallpaperLum) * style.railGlass.coerceIn(0f, 1f) * 1.6f
            HomeInk(dark = capsuleLum.coerceIn(0f, 1f) > .5f, automatic = true)
        }
    }
    val ink = homeInk.primary
    // Over light wallpapers (dark text) the frosted capsule is light too, so dim parts and colors need more weight to read.
    val onLight = homeInk.dark
    fun faint(alpha: Float) = if (onLight) (alpha * 1.6f).coerceAtMost(.6f) else alpha
    val look = RingLook.of(style.strongRings, androidx.compose.ui.platform.LocalConfiguration.current.fontWeightAdjustment)
    val charging = if (onLight) BatteryChargingOnLight else BatteryCharging
    val low = if (onLight) BatteryLowOnLight else BatteryLow
    // Ticker, not a loop of its own: one clock for the whole app, stopped while nothing is watching (DYN-14).
    val now = displayNow(rememberMinuteTick().value)
    val format = if (android.text.format.DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm"
    val timeFormatter = remember(format) { DateTimeFormatter.ofPattern(format) }
    // Each language's own order for the date (strings.xml), for the rail and for what TalkBack reads.
    val shortDate = stringResource(R.string.mmm_d)
    val dateFormatter = remember(shortDate) { DateTimeFormatter.ofPattern(shortDate) }
    val longDate = stringResource(R.string.eeee_mmmm_d)
    val longDateFormatter = remember(longDate) { DateTimeFormatter.ofPattern(longDate) }
    val description = listOfNotNull(
        if (locationInUse) stringResource(R.string.location_in_use) else null,
        focus?.let { stringResource(R.string.text_1_s_is_on, it.name) },
        if (status.silent && style.showSilent) stringResource(R.string.silent_mode) else null,
        "${now.format(longDateFormatter)}, ${now.format(timeFormatter)}",
        status.battery?.let { stringResource(if (status.charging) R.string.battery_1_d_percent_charging else R.string.battery_1_d_percent, it) }
            ?: stringResource(R.string.battery_unavailable),
        if (!status.wifiConnected) stringResource(R.string.wi_fi_disconnected)
        else status.wifiLevel?.let { stringResource(R.string.wi_fi_connected_signal_1_d_of_4, it) } ?: stringResource(R.string.wi_fi_connected),
        if (status.airplane) stringResource(R.string.airplane_mode)
        else status.cellularLevel?.let { stringResource(R.string.cellular_signal_1_d_of_4, it) } ?: stringResource(R.string.cellular_signal_unavailable),
    ).joinToString(". ")
    val fontScale = LocalDensity.current.fontScale
    val wifiVisual = wifiSignalVisual(status.wifiConnected, status.wifiLevel)
    val cellularVisual = cellularSignalVisual(status.cellularLevel, status.airplane)
    val activeDots = (cellularVisual as? CellularSignalVisual.Available)?.activeDots ?: 0
    val batteryColor = when {
        !style.colorfulBattery -> ink
        status.charging -> charging
        (status.battery ?: 100) <= 20 -> low
        else -> ink
    }
    val capsule = RoundedCornerShape(percent = 33)
    // The press shows on the visible capsule, not as the default ripple over the whole rail: the rail also holds the empty location slot above the capsule,
    // and the ripple lit that as a faint second pill behind it.
    val press = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val pressShade by animateFloatAsState(if (pressed && onOpen != null) .14f else 0f, androidx.compose.animation.core.tween(120), label = "rail press") // english-only
    val still = LocalReduceMotion.current
    val chargingSurge = remember { Animatable(0f) }
    LaunchedEffect(status.charging) {
        if (status.charging && !still) {
            chargingSurge.snapTo(0f)
            chargingSurge.animateTo(1f, tween(400, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            chargingSurge.animateTo(0f, tween(600, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
        }
    }
    val surgeVal = chargingSurge.value
    // Reaching a full charge on the cable: one swell round the ring, and a check where the number is for a moment.
    val fullSwell = remember { Animatable(0f) }
    var fullCheck by remember { mutableStateOf(false) }
    val isFull = status.charging && (status.battery ?: 0) >= 100
    // Android 15+ files a layer with no motion hint as "normal", which many phones run at 60 Hz. The ring's one-off moves (the glide, the digit
    // roll, the swell, the check) ask for the display's top rate for the second or so they take, then hand the choice back. The slow loops
    // (the comet, the breathing) don't: at five and three seconds a turn they look the same at 60 Hz and cost far less.
    var burst by remember { mutableStateOf(false) }
    LaunchedEffect(status.battery, status.charging, fullCheck) {
        if (!still) {
            burst = true
            delay(1_400)
            burst = false
        }
    }
    RequestFastFrames(burst)
    // The charge as the styles draw it: it glides to a new reading instead of jumping, the same spring in every style.
    val glidingLevel by animateFloatAsState((status.battery ?: 0).coerceIn(0, 100) / 100f,
        if (still) snap() else FolioMotion.spring<Float>(FolioMotion.Glide), label = "battery glide") // english-only
    LaunchedEffect(isFull) {
        if (isFull) {
            fullCheck = true
            if (!still) {
                fullSwell.animateTo(1f, tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                fullSwell.animateTo(0f, tween(900, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
            }
            delay(2_200)
            fullCheck = false
        } else fullCheck = false
    }
    // The rail's own window rect, and the rise it makes while the library's search is focused:
    // the drawing glides up until the rail's top nears the window's top, and the published
    // bottom follows the drawing (the layout slot itself stays, so nothing that hangs off the
    // rail's measured height — the dock above all — is disturbed).
    var railRect by remember { mutableStateOf(Rect.Zero) }
    val riseTarget = if (LibrarySearchSignal.active && railRect != Rect.Zero)
        (-(railRect.top - with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() })).coerceAtMost(0f)
    else 0f
    val risePx by animateFloatAsState(riseTarget, FolioMotion.spring(FolioMotion.Settle), label = "rail rise")
    LaunchedEffect(railRect, risePx) {
        if (railRect != Rect.Zero) {
            RailWindowPosition.bottomPx = railRect.bottom + risePx
            RailWindowPosition.centerPx = railRect.center.x
        }
    }
    BoxWithConstraints(modifier.onGloballyPositioned { railRect = Rect(it.positionInWindow(), Size(it.size.width.toFloat(), it.size.height.toFloat())) }.testTag("status-rail")
        .then(if (onOpen != null) Modifier.clip(capsule).clickable(interactionSource = press, indication = null, onClickLabel = openLabel, role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen) else Modifier)
        .semantics(mergeDescendants = true) { contentDescription = description }) {
        val availableWidth = (maxWidth - 16.dp).coerceAtLeast(28.dp)
        // The gauge is a glanceable readout (battery number, signal rings, dots inside it), so it follows the rail's width and keeps a floor
        // of its own instead of shrinking with a small Home icon: a flip's cover had a 26 dp gauge with a reading too small to read.
        val visualSize = minOf(maxOf(iconSize * .9f, if (compact) STATUS_GLYPH_MIN_COMPACT else STATUS_GLYPH_MIN), availableWidth, if (compact) STATUS_GLYPH_MAX_COMPACT else 44.dp)
        val timeSize = minOf(17f, availableWidth.value / (2.5f * fontScale)).sp
        val detailSize = minOf(11f, availableWidth.value / (3.3f * fontScale)).sp
        Column(Modifier.fillMaxWidth().graphicsLayer { translationY = risePx }, horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // Compact windows omit the reserve so status stays clear of the fixed dock.
            if (!compact) Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
                // Callers currently leave this false; the slot waits for a truthful activity signal.
                if (locationInUse) Icon(Icons.Rounded.LocationOn, null, tint = ink,
                    modifier = Modifier.size(18.dp))
            }
            val hasContent = style.showTime || (!compact && style.showDate) || style.glyph != StatusGlyph.NONE ||
                (!compact && style.showBatteryPercent)
            // Same frosted capsule as the dock so status and dock read as one side rail.
            val tight = style.tight
            val glassRecipe = rememberGlassRecipe()
            val capsuleGlassAlpha = glassRecipe.tintAlpha ?: style.railGlass
            val rimHighlight = rememberFolioRimHighlight()
            if (hasContent) Column(Modifier.fillMaxWidth()
                .then(if (style.background) (if (backdrop != null) Modifier.drawBackdrop(backdrop, shape = { capsule },
                        effects = { folioGlassEffects(FOLIO_RAIL_BLUR_DP, glassRecipe.bandDp, glassRecipe.strengthDp) },
                        highlight = { rimHighlight },
                        shadow = null,
                        // The flat frost stays as the surface colour, at the user's own strength, blended by
                        // luminosity so the backdrop's colours survive inside the capsule (Dock glass token).
                        onDrawSurface = { drawRect(glassColor.copy(alpha = capsuleGlassAlpha), blendMode = BlendMode.Luminosity) })
                    else Modifier.background(glassColor.copy(alpha = capsuleGlassAlpha), capsule))
                    .folioGlassTrim(capsule, railKnobs = true) else Modifier)
                .then(if (pressShade > 0f) Modifier.background(ink.copy(alpha = pressShade), capsule) else Modifier)
                // Standard (4) and Compact (0) keep their old padding; the slider moves between and past them.
                .padding(vertical = if (compact) FolioSpace.SMALL.dp else (8f + style.spacing).coerceAtMost(12f).dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(style.spacing.dp)) {
                focus?.let { Icon(it.icon(), stringResource(R.string.focus_on_named, it.name), tint = androidx.compose.ui.graphics.Color(it.color).let { c ->
                    if (LocalHomeInk.current.dark) c else androidx.compose.ui.graphics.lerp(c, androidx.compose.ui.graphics.Color.White, .35f) },
                    modifier = Modifier.size(if (compact) 14.dp else 16.dp).testTag("status-focus")) }
                if (status.silent && style.showSilent) Icon(Icons.Rounded.NotificationsOff, null,
                    tint = if (style.colorfulBattery) (if (onLight) SilentOnLight else Silent) else ink,
                    modifier = Modifier.size(if (compact) 14.dp else 16.dp).testTag("status-silent"))
                if (style.showTime) Text(now.format(timeFormatter), color = ink, fontSize = timeSize, fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    lineHeight = if (tight) timeSize * 1.05f else androidx.compose.ui.unit.TextUnit.Unspecified,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                if (!compact && style.showDate) Text(now.format(dateFormatter), color = ink.copy(alpha = if (onLight) .85f else .7f), fontSize = detailSize,
                    lineHeight = if (tight) detailSize * 1.1f else androidx.compose.ui.unit.TextUnit.Unspecified,
                    fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                when (style.glyph) {
                    StatusGlyph.RINGS -> Box(Modifier.padding(top = FolioSpace.HAIR.dp).size(visualSize), contentAlignment = Alignment.Center) {
                        val colorful = style.colorfulBattery
                        val batteryRing = if (!colorful) ink else if (status.charging || (status.battery ?: 100) > 20) (if (onLight) RingGreenOnLight else RingGreen) else low
                        val wifiRing = if (colorful) (if (onLight) RingBlueOnLight else RingBlue) else ink
                        val cellRing = if (colorful) (if (onLight) RingOrangeOnLight else RingOrange) else ink
                        val wifiFraction = if (status.wifiConnected) ((status.wifiLevel ?: 4) / 4f).coerceIn(.08f, 1f) else 0f
                        Canvas(Modifier.fillMaxSize()) {
                            val w = size.width
                            val stroke = w * .075f * look.strokeScale
                            listOf(
                                .44f to (batteryRing to (if (status.battery != null) glidingLevel else 0f)),
                                .30f to (wifiRing to wifiFraction),
                                .16f to (cellRing to activeDots / 5f),
                            ).forEach { (r, ring) ->
                                val (color, fraction) = ring
                                val radius = w * r
                                val topLeft = Offset(w / 2 - radius, w / 2 - radius)
                                drawCircle(color.copy(alpha = faint(look.trackAlpha)), radius, Offset(w / 2, w / 2), style = Stroke(stroke))
                                if (fraction > 0f) drawArc(color, -90f, 360f * fraction, false, topLeft, Size(radius * 2, radius * 2),
                                    style = Stroke(stroke, cap = StrokeCap.Round))
                            }
                        }
                        if (status.airplane) Icon(Icons.Rounded.AirplanemodeActive, stringResource(R.string.airplane_mode_2), tint = ink, modifier = Modifier.size(visualSize * .2f))
                    }
                    StatusGlyph.PERCENT, StatusGlyph.STACK -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(FolioSpace.SNUG.dp)) {
                    Box(Modifier.padding(top = FolioSpace.HAIR.dp).size(visualSize), contentAlignment = Alignment.Center) {
                        // The ring glides to a new level and colour instead of jumping, and plugging in sends one soft swell around it
                        // (the same one the Gauge has). Both stand still when motion is reduced.
                        val ringLevel by animateFloatAsState((status.battery ?: 0).coerceIn(0, 100) / 100f,
                            if (still) snap() else FolioMotion.spring<Float>(FolioMotion.Glide), label = "ring level") // english-only
                        val ringColor by animateColorAsState(batteryColor, if (still) snap() else tween(FolioMotion.GAUGE_MS), label = "ring color") // english-only
                        val motion = rememberRingMotion(status.charging, status.battery, still)
                        Canvas(Modifier.fillMaxSize()) {
                            val swell = maxOf(surgeVal, fullSwell.value)
                            val breath = motion.breath?.value ?: 1f
                            val drift = motion.drift?.value ?: -1f
                            val w = size.width
                            val radius = w * .44f
                            val topLeft = Offset(w / 2 - radius, w / 2 - radius)
                            val ringStroke = w * .07f * look.strokeScale
                            drawCircle(ink.copy(alpha = faint(look.trackAlpha)), radius, Offset(w / 2, w / 2), style = Stroke(ringStroke))
                            if (status.battery != null) {
                                if (swell > 0f) drawArc(ringColor.copy(alpha = .35f * swell), -90f, 360f * ringLevel, false, topLeft,
                                    Size(radius * 2, radius * 2), style = Stroke(width = ringStroke * (1f + .45f * swell), cap = StrokeCap.Round))
                                drawArc(ringColor.copy(alpha = breath), -90f, 360f * ringLevel, false, topLeft,
                                    Size(radius * 2, radius * 2), style = Stroke(width = ringStroke, cap = StrokeCap.Round))
                                val filled = 360f * ringLevel
                                if (drift >= 0f && filled > 40f) {
                                    // A comet: a bright head and a tail of fainter pieces behind it, fading in and out at the ends of the arc.
                                    val head = -90f + filled * drift
                                    val fade = kotlin.math.sin(Math.PI * drift).toFloat()
                                    for (k in 0 until 6) {
                                        val start = head - (k + 1) * 6f
                                        if (start < -90f) break
                                        drawArc(Color.White.copy(alpha = .85f * fade * (1f - k / 6f)), start, 6.6f, false, topLeft,
                                            Size(radius * 2, radius * 2), style = Stroke(width = ringStroke * .8f, cap = StrokeCap.Butt))
                                    }
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            if (status.charging && style.chargingBolt && !fullCheck) {
                                Icon(Icons.Rounded.Bolt, null, tint = if (style.colorfulBattery) charging else ink, modifier = Modifier.size((visualSize.value * .26f / fontScale).dp))
                            }
                            androidx.compose.animation.AnimatedContent(fullCheck, label = "ring check", // english-only
                                transitionSpec = {
                                    if (still) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                    else (androidx.compose.animation.fadeIn(tween(260, delayMillis = 100)) + androidx.compose.animation.scaleIn(tween(360, easing = androidx.compose.animation.core.FastOutSlowInEasing), initialScale = .6f)) togetherWith
                                        androidx.compose.animation.fadeOut(tween(160))
                                }) { showCheck ->
                                if (showCheck) Icon(Icons.Rounded.Check, null, tint = if (style.colorfulBattery) charging else ink, modifier = Modifier.size((visualSize.value * .42f / fontScale).dp))
                                else RollingNumber(status.battery, if (status.charging && style.colorfulBattery) charging else ink,
                                    (visualSize.value * (if (status.charging) .28f else .34f) / fontScale).sp, still)
                            }
                        }
                    }
                    if (style.glyph == StatusGlyph.STACK) {
                        // The connection marks: Wi-Fi when joined (an airplane in Airplane Mode), then the cellular bars, or SOS with no signal at all.
                        if (wifiVisual is WifiSignalVisual.Connected) Canvas(Modifier.size(width = 22.dp, height = 16.dp)) { drawWifiFan(size.width, wifiVisual, centered = true, ink = ink, onLight = onLight) }
                        else if (status.airplane) Icon(Icons.Rounded.AirplanemodeActive, stringResource(R.string.airplane_mode_2), tint = ink, modifier = Modifier.size(16.dp))
                        if (!status.airplane && status.cellularLevel == 0) Text(stringResource(R.string.status_sos), color = ink, fontSize = detailSize, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        else if (cellularVisual is CellularSignalVisual.Available) Canvas(Modifier.size(width = 22.dp, height = 14.dp)) {
                            val bar = size.width / 7
                            for (i in 0 until 5) {
                                val h = size.height * (.3f + .7f * i / 4)
                                drawRoundRect(ink.copy(alpha = if (i < activeDots) 1f else faint(.28f)),
                                    Offset(i * bar * 1.5f, size.height - h), Size(bar, h),
                                    androidx.compose.ui.geometry.CornerRadius(bar / 2))
                            }
                        }
                    }
                    }
                    StatusGlyph.RING, StatusGlyph.MINIMAL -> Box(Modifier.padding(top = FolioSpace.HAIR.dp).size(visualSize), contentAlignment = Alignment.Center) {
                        // Inside the battery ring, like iPhone's status bar: Wi-Fi when joined; otherwise cellular bars,
                        // an airplane in Airplane Mode, or a slowly sweeping fan while there's no connection at all.
                        val offline = !status.wifiConnected && cellularVisual !is CellularSignalVisual.Available && !status.airplane
                        // With Reduce Motion, a still fan with a slash instead.
                        val sweep = if (offline && style.glyph == StatusGlyph.RING && !LocalReduceMotion.current) rememberInfiniteTransition(label = "no connection")
                            .animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing)), label = "sweep") else null
                        Canvas(Modifier.fillMaxSize()) {
                            val w = size.width
                            val center = Offset(w / 2, w / 2)
                            // Battery: one thin full ring, filled clockwise from the top.
                            val radius = w * .44f
                            drawCircle(ink.copy(alpha = faint(look.trackAlpha)), radius, center, style = Stroke(w * .06f * look.strokeScale))
                            status.battery?.let { level ->
                                drawArc(batteryColor, -90f, 360f * glidingLevel, false, Offset(center.x - radius, center.y - radius),
                                    Size(radius * 2, radius * 2), style = Stroke(width = w * .06f * look.strokeScale, cap = StrokeCap.Round))
                            }
                            if (style.glyph == StatusGlyph.RING) when {
                                wifiVisual is WifiSignalVisual.Connected -> {
                                    drawWifiFan(w, wifiVisual, ink = ink, onLight = onLight)
                                    // Cellular: a short row of dots under the fan.
                                    for (i in 0..4) drawCircle(ink.copy(alpha = if (i < activeDots) 1f else faint(.28f)), w * .026f,
                                        Offset(center.x + (i - 2) * w * .085f, w * .74f))
                                }
                                cellularVisual is CellularSignalVisual.Available -> drawCellBars(w, activeDots, ink, onLight)
                                status.airplane -> Unit // the airplane icon draws on top
                                else -> drawSearchingFan(w, sweep?.value ?: -1f, ink, onLight)
                            } else status.battery?.let { level ->
                                // Minimal: nothing inside the ring but a small charge dot when charging.
                                if (status.charging) drawCircle(batteryColor, w * .06f, center)
                            }
                        }
                        if (style.glyph == StatusGlyph.RING && status.airplane && !status.wifiConnected)
                            Icon(Icons.Rounded.AirplanemodeActive, null, tint = ink, modifier = Modifier.size(visualSize * .42f))
                    }
                    StatusGlyph.GAUGE -> {
                        // With the percentage on, the ring breaks at the top to hold it; with it off, the ring closes
                        // over the top and the mark is shorter. The break at the bottom is always there for the dots.
                        val showsReading = style.showBatteryPercent
                        // Dots only when there is cellular strength to show, and the reading only when it's on: the
                        // mark reserves room for what it draws and nothing else, at any rail size.
                        val showsDots = !status.airplane && cellularVisual is CellularSignalVisual.Available
                        val headroom = if (showsReading) GAUGE_CENTER - GAUGE_RADIUS else .06f
                        val ringCenter = headroom + GAUGE_RADIUS
                        val reading = status.battery?.toString() ?: "\u2014"
                        val readingSize = gaugeReadingSize(reading.length)
                        val ring = gaugeRing(reading.length, showsReading)
                        val dotsY = ringCenter + GAUGE_RADIUS + GAUGE_DOT_GAP
                        val markHeight = if (showsDots) dotsY + GAUGE_DOT_RADIUS + .04f else ringCenter + GAUGE_RADIUS + .06f
                        Box(Modifier.padding(top = FolioSpace.HAIR.dp).width(visualSize).height(visualSize * markHeight),
                        contentAlignment = Alignment.TopCenter) {
                        // The mark McCal asked for: a ring broken at top and bottom, the reading overlapping the top
                        // break, the connection filling the ring, and the cellular dots in a row underneath it.
                        val rawLevel = ((status.battery ?: 0).coerceIn(0, 100)) / 100f
                        val effectiveTarget = if (surgeVal > 0f) maxOf(rawLevel, rawLevel + (1f - rawLevel) * .45f * surgeVal) else rawLevel
                        val level by animateFloatAsState(effectiveTarget,
                            if (still) snap() else FolioMotion.spring<Float>(FolioMotion.Glide),
                            label = "gauge level") // english-only
                        val motion = rememberRingMotion(status.charging, status.battery, still)
                        val arcColor by animateColorAsState(batteryColor,
                            if (still) snap() else tween(FolioMotion.GAUGE_MS), label = "gauge color") // english-only
                        val searching = !status.wifiConnected && cellularVisual !is CellularSignalVisual.Available && !status.airplane
                        val sweep = if (searching && !still) rememberInfiniteTransition(label = "no connection") // english-only
                            .animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing)), label = "sweep") else null // english-only
                        Canvas(Modifier.fillMaxSize()) {
                            val w = size.width
                            val center = Offset(w / 2, w * ringCenter)
                            val radius = w * GAUGE_RADIUS
                            val corner = Offset(center.x - radius, center.y - radius)
                            val box = Size(radius * 2, radius * 2)
                            val stroke = Stroke(width = w * .115f * (if (look === RingLook.STRONG) RingLook.GAUGE_SCALE else 1f), cap = StrokeCap.Round)
                            val track = ink.copy(alpha = faint(look.trackAlpha))
                            if (ring.topGap > 0f) {
                                drawArc(track, ring.leftStart, ring.side, false, corner, box, style = stroke)
                                drawArc(track, ring.rightStart, ring.side, false, corner, box, style = stroke)
                            } else drawArc(track, ring.leftStart, ring.side * 2f, false, corner, box, style = stroke)
                            if (status.battery != null) {
                                val (left, right) = gaugeSweeps(level, ring.side)
                                val swell = maxOf(surgeVal, fullSwell.value)
                                val breath = motion.breath?.value ?: 1f
                                val drift = motion.drift?.value ?: -1f
                                if (swell > 0f) {
                                    val glowStroke = Stroke(width = stroke.width * (1f + .45f * swell), cap = StrokeCap.Round)
                                    val glowColor = arcColor.copy(alpha = .35f * swell)
                                    if (left > 0f) drawArc(glowColor, ring.leftStart + ring.side, -left, false, corner, box, style = glowStroke)
                                    if (right > 0f) drawArc(glowColor, ring.rightStart + ring.side, -right, false, corner, box, style = glowStroke)
                                }
                                // Both halves fill towards the top: the left from the top down, the right from the
                                // bottom up, so the ring closes as the battery fills.
                                if (left > 0f) drawArc(arcColor.copy(alpha = breath), ring.leftStart + ring.side, -left, false, corner, box, style = stroke)
                                if (right > 0f) drawArc(arcColor.copy(alpha = breath), ring.rightStart + ring.side, -right, false, corner, box, style = stroke)
                                if (drift >= 0f) {
                                    // The comet runs down each half in step: a bright head with a fading tail, fading in and out at the ends.
                                    val fade = kotlin.math.sin(Math.PI * drift).toFloat()
                                    val cometStroke = Stroke(width = stroke.width * .8f, cap = StrokeCap.Butt)
                                    for ((begin, filled) in listOf(ring.leftStart + ring.side to left, ring.rightStart + ring.side to right)) {
                                        if (filled < 12f) continue
                                        val travelled = filled * drift
                                        for (k in 0 until 5) {
                                            val back = (k + 1) * 5f
                                            if (back > travelled) break
                                            drawArc(Color.White.copy(alpha = .85f * fade * (1f - k / 5f)), begin - travelled + back, -5.6f, false, corner, box, style = cometStroke)
                                        }
                                    }
                                }
                            }
                            // Each of these draws around its own origin: the Wi-Fi fan's apex and the cell bars' middle
                            // both sit at 56% of the width, the searching fan's apex at 60%. Shifting them all by the
                            // same amount left the searching fan low, so each is moved by its own to sit in the ring.
                            fun centred(origin: Float, draw: DrawScope.() -> Unit) =
                                translate(0f, (ringCenter + .07f - origin) * w) { scale(.80f, center) { draw() } }
                            when {
                                wifiVisual is WifiSignalVisual.Connected -> centred(GAUGE_FAN_ORIGIN) { drawWifiFan(w, wifiVisual, ink = ink, onLight = onLight) }
                                cellularVisual is CellularSignalVisual.Available -> centred(GAUGE_FAN_ORIGIN) { drawCellBars(w, activeDots, ink, onLight) }
                                searching -> centred(GAUGE_SEARCH_ORIGIN) { drawSearchingFan(w, sweep?.value ?: -1f, ink, onLight) }
                                else -> Unit
                            }
                            // Cellular strength as a row of dots under the ring, where the lower break opens.
                            if (showsDots) for (i in 0..4) drawCircle(
                                ink.copy(alpha = if (i < activeDots) 1f else faint(.28f)), w * GAUGE_DOT_RADIUS,
                                Offset(center.x + (i - 2) * w * GAUGE_DOT_PITCH, w * dotsY))
                        }
                        if (showsReading) Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(top = visualSize *
                                ((ringCenter - GAUGE_RADIUS) - readingSize * .97f).coerceAtLeast(0f))
                        ) {
                            // The number stays exactly on the ring's centre line; the bolt hangs off its left side instead of sharing the row,
                            // so nothing grows and nothing shifts when it comes and goes.
                            if (status.charging && style.chargingBolt && !fullCheck) {
                                val bolt = (visualSize.value * readingSize * .85f / fontScale).dp
                                Icon(Icons.Rounded.Bolt, null, tint = if (style.colorfulBattery) charging else ink,
                                    modifier = Modifier.align(Alignment.CenterStart).offset(x = -bolt).size(bolt))
                            }
                            androidx.compose.animation.AnimatedContent(fullCheck, label = "gauge check", // english-only
                                transitionSpec = {
                                    if (still) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                                    else (androidx.compose.animation.fadeIn(tween(260, delayMillis = 100)) + androidx.compose.animation.scaleIn(tween(360, easing = androidx.compose.animation.core.FastOutSlowInEasing), initialScale = .6f)) togetherWith
                                        androidx.compose.animation.fadeOut(tween(160))
                                }) { showCheck ->
                                if (showCheck) Icon(Icons.Rounded.Check, null, tint = if (style.colorfulBattery) charging else ink, modifier = Modifier.size((visualSize.value * readingSize * 1.1f / fontScale).dp))
                                else RollingNumber(status.battery, if (status.charging && style.colorfulBattery) charging else ink,
                                    (visualSize.value * readingSize / fontScale).sp, still, FontWeight.Bold)
                            }
                        }
                        if (status.airplane && !status.wifiConnected)
                            Icon(Icons.Rounded.AirplanemodeActive, null, tint = ink,
                                modifier = Modifier.padding(top = visualSize * (ringCenter - .15f)).size(visualSize * .3f))
                        }
                    }
                    StatusGlyph.ICONS -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(FolioSpace.SNUG.dp),
                        modifier = Modifier.padding(top = FolioSpace.HAIR.dp)) {
                        // Wi-Fi when joined (in Home's text color, so it reads on light wallpapers), an airplane in Airplane Mode;
                        // otherwise nothing, and the cellular bars below say how you're connected.
                        if (wifiVisual is WifiSignalVisual.Connected) Canvas(Modifier.size(width = 22.dp, height = 16.dp)) { drawWifiFan(size.width, wifiVisual, centered = true, ink = ink, onLight = onLight) }
                        else if (status.airplane) Icon(Icons.Rounded.AirplanemodeActive, stringResource(R.string.airplane_mode_2), tint = ink, modifier = Modifier.size(16.dp))
                        Canvas(Modifier.size(width = 22.dp, height = 14.dp)) {
                            val bar = size.width / 7
                            for (i in 0 until 5) {
                                val h = size.height * (.3f + .7f * i / 4)
                                drawRoundRect(ink.copy(alpha = if (i < activeDots) 1f else faint(.28f)),
                                    Offset(i * bar * 1.5f, size.height - h), Size(bar, h),
                                    androidx.compose.ui.geometry.CornerRadius(bar / 2))
                            }
                        }
                        Canvas(Modifier.size(width = 26.dp, height = 12.dp)) {
                            val body = Size(size.width * .86f, size.height)
                            drawRoundRect(ink.copy(alpha = if (onLight) .75f else .55f), Offset.Zero, body, androidx.compose.ui.geometry.CornerRadius(size.height * .3f),
                                style = Stroke(size.height * .1f))
                            drawRoundRect(ink.copy(alpha = if (onLight) .75f else .55f), Offset(body.width + size.width * .03f, size.height * .3f),
                                Size(size.width * .08f, size.height * .4f), androidx.compose.ui.geometry.CornerRadius(size.height * .1f))
                            status.battery?.let { level ->
                                val inset = size.height * .18f
                                if (surgeVal > 0f) {
                                    drawRoundRect(batteryColor.copy(alpha = .35f * surgeVal), Offset(inset - 1.5f, inset - 1.5f),
                                        Size((body.width - inset * 2) * maxOf(glidingLevel, surgeVal) + 3f, size.height - inset * 2 + 3f),
                                        androidx.compose.ui.geometry.CornerRadius(size.height * .15f))
                                }
                                drawRoundRect(batteryColor, Offset(inset, inset), Size((body.width - inset * 2) * glidingLevel, size.height - inset * 2),
                                    androidx.compose.ui.geometry.CornerRadius(size.height * .15f))
                            }
                        }
                    }
                    StatusGlyph.NONE -> Unit
                }
                // The percentage is already inside the ring in that style.
                // Glyphs that carry the number themselves don't need it repeated underneath.
                if (!compact && style.showBatteryPercent && style.glyph != StatusGlyph.PERCENT && style.glyph != StatusGlyph.STACK && style.glyph != StatusGlyph.GAUGE) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        if (status.charging && style.chargingBolt) {
                            Icon(Icons.Rounded.Bolt, null, tint = if (style.colorfulBattery) charging else ink, modifier = Modifier.size(10.dp))
                        }
                        val captionColor = if (status.charging && style.colorfulBattery) charging else ink
                        if (!status.airplane && status.battery != null) {
                            RollingNumber(status.battery, captionColor, detailSize, still, FontWeight.Medium)
                            Text("%", color = captionColor, fontSize = detailSize, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        } else Text(if (status.airplane) stringResource(R.string.status_airplane) else "—",
                            color = captionColor,
                            fontSize = detailSize, fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                    }
                }
            }
            if (island != null) { Spacer(Modifier.height(8.dp)); island() }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWifiFan(w: Float, wifiVisual: WifiSignalVisual, centered: Boolean = false, ink: Color = Color.White, onLight: Boolean = false) {
    val cx = size.width / 2
    val fanY = if (centered) size.height * .95f else w * .56f
    val scale = if (centered) size.height / (w * .325f + w * .04f) * .9f else 1f
    if (wifiVisual is WifiSignalVisual.Connected) {
        for (i in 1..3) {
            val r = w * (.07f + i * .075f) * scale
            drawArc(ink.copy(alpha = signalAlpha(wifiVisual.elements[i], onLight)), 225f, 90f, false,
                Offset(cx - r, fanY - r), Size(r * 2, r * 2), style = Stroke(w * .05f * scale, cap = StrokeCap.Round))
        }
        drawCircle(ink.copy(alpha = signalAlpha(wifiVisual.elements[0], onLight)), w * .04f * scale, Offset(cx, fanY))
    } else {
        drawLine(ink.copy(alpha = .7f), Offset(cx - w * .1f, fanY - w * .2f), Offset(cx + w * .1f, fanY), w * .05f, StrokeCap.Round)
    }
}

private val BatteryCharging = Color(0xFF6EE39A)
/** Activity-ring colors (iOS system green, cyan-blue and orange), with darker versions for light capsules. */
private val RingGreen = FolioColors.Green
private val RingGreenOnLight = Color(0xFF248A3D)
private val RingBlue = FolioColors.Cyan
private val RingBlueOnLight = Color(0xFF0071A4)
private val RingOrange = FolioColors.Orange
private val RingOrangeOnLight = Color(0xFFC93400)
/** iOS shows Silent mode's bell in red. */
private val Silent = FolioColors.Red
private val SilentOnLight = Color(0xFFD70015)
private val BatteryLow = Color(0xFFFFB35C)
/** iOS's darker system green and orange, which keep their contrast on light backgrounds. */
private val BatteryChargingOnLight = Color(0xFF248A3D)
private val BatteryLowOnLight = Color(0xFFC93400)

/** Four rising cellular bars centered in the ring, lit up to [activeDots] of 5. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCellBars(w: Float, activeDots: Int, ink: Color, onLight: Boolean = false) {
    val bar = w * .075f
    val gap = w * .045f
    val left = w / 2 - (4 * bar + 3 * gap) / 2
    val bottom = w * .66f
    for (i in 0 until 4) {
        val h = w * (.12f + i * .07f)
        drawRoundRect(ink.copy(alpha = if (i < (activeDots * 4 + 4) / 5) 1f else if (onLight) .45f else .28f), Offset(left + i * (bar + gap), bottom - h), Size(bar, h),
            androidx.compose.ui.geometry.CornerRadius(bar / 2))
    }
}

/** No connection: a dim Wi-Fi fan whose arcs light one after another, like it's looking; with a slash when still ([phase] < 0). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSearchingFan(w: Float, phase: Float, ink: Color, onLight: Boolean = false) {
    val cx = size.width / 2
    val fanY = w * .6f
    for (i in 1..3) {
        val r = w * (.07f + i * .075f)
        val lit = if (phase < 0f) 0f else (1f - kotlin.math.abs(phase * 4f - i)).coerceIn(0f, 1f)
        drawArc(ink.copy(alpha = (if (onLight) .36f else .22f) + .5f * lit), 225f, 90f, false, Offset(cx - r, fanY - r), Size(r * 2, r * 2),
            style = Stroke(w * .05f, cap = StrokeCap.Round))
    }
    drawCircle(ink.copy(alpha = .3f), w * .04f, Offset(cx, fanY))
    if (phase < 0f) drawLine(ink.copy(alpha = .7f), Offset(cx - w * .16f, fanY - w * .26f), Offset(cx + w * .16f, fanY + w * .02f), w * .045f, StrokeCap.Round)
}

private fun signalAlpha(emphasis: SignalElementEmphasis, onLight: Boolean = false): Float = when (emphasis) {
    SignalElementEmphasis.DIM -> if (onLight) .45f else .3f
    SignalElementEmphasis.NEUTRAL -> if (onLight) .75f else .62f
    SignalElementEmphasis.LIT -> 1f
}

/**
 * The ring's number, with each digit rolling on its own: only the digits that changed move, upward when the charge rises and
 * downward when it falls, clipped to the number's own box. Stands still when motion is reduced.
 */
@Composable
private fun RollingNumber(value: Int?, color: Color, fontSize: androidx.compose.ui.unit.TextUnit, still: Boolean, weight: FontWeight = FontWeight.SemiBold) {
    val textStyle = TextStyle(fontFeatureSettings = "tnum")
    if (value == null) {
        Text("—", color = color, fontSize = fontSize, fontWeight = weight, style = textStyle, maxLines = 1, softWrap = false)
        return
    }
    var previous by remember { mutableIntStateOf(value) }
    val rising = value >= previous
    SideEffect { previous = value }
    val text = value.toString()
    // Digits always read left to right, even in a right-to-left layout.
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { index, digit ->
            key(text.length - 1 - index) {
                androidx.compose.animation.AnimatedContent(digit, label = "ring digit", // english-only
                    transitionSpec = {
                        if (still) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                        else {
                            val ease = androidx.compose.animation.core.FastOutSlowInEasing
                            (androidx.compose.animation.slideInVertically(tween(320, easing = ease)) { if (rising) it else -it } + androidx.compose.animation.fadeIn(tween(200))) togetherWith
                                (androidx.compose.animation.slideOutVertically(tween(320, easing = ease)) { if (rising) -it else it } + androidx.compose.animation.fadeOut(tween(140)))
                        }
                    }) { d ->
                    Text(d.toString(), color = color, fontSize = fontSize, fontWeight = weight, style = textStyle, maxLines = 1, softWrap = false)
                }
            }
        }
    }
    }
}

/** Asks the window for the display's top refresh rate while [active] (Android 15+), and hands the choice back when it ends. */
@Composable
private fun RequestFastFrames(active: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view, active) {
        var asked = false
        if (active && android.os.Build.VERSION.SDK_INT >= 35) {
            val fastest = view.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
            if (fastest > 0f) { setFrameRate(view, fastest); asked = true }
        }
        onDispose { if (asked && android.os.Build.VERSION.SDK_INT >= 35) setFrameRate(view, null) }
    }
}

@androidx.annotation.RequiresApi(35)
private fun setFrameRate(view: android.view.View, rate: Float?) {
    view.requestedFrameRate = rate ?: android.view.View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
}

/**
 * The ring's two slow loops, as states to be read while drawing (so nothing recomposes each frame): a breath under 10% unplugged, one slow
 * fade about three seconds a cycle, and a drift while charging, one turn every five seconds. Either is null when it isn't running or motion is reduced.
 */
private class RingMotion(val breath: State<Float>?, val drift: State<Float>?)

@Composable
private fun rememberRingMotion(charging: Boolean, level: Int?, still: Boolean): RingMotion {
    val breath = if (!charging && (level ?: 100) < 10 && !still) rememberInfiniteTransition(label = "low breath")
        .animateFloat(.5f, 1f, infiniteRepeatable(tween(1_600, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "breath") else null // english-only
    val drift = if (charging && !still) rememberInfiniteTransition(label = "charge drift")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(5_000, easing = LinearEasing)), label = "drift") else null // english-only
    return RingMotion(breath, drift)
}

