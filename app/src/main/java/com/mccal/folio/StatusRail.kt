package com.mccal.folio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.SignalCellularAlt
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.text.TextStyle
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
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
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

/**
 * The rail status's saved look, carried whole. The status stack is the Duo's own now and is
 * struck in code — its mark, its spacing and the capsule it no longer wears are not chosen
 * anywhere, and nothing in this style can move it: the one value a surface still reads is
 * [railGlass], the dock capsule's frost. The rest is data, not settings — theme files carry
 * the whole look (the shared themes in the repo are written with it) and saves from before
 * the fixing hold it too, so every field is parsed and written back whole: a load and a save
 * lose none of it, even though the stack itself never reads it.
 */
data class StatusStyle(
    val showTime: Boolean = true,
    val showDate: Boolean = true,
    val showBatteryPercent: Boolean = true,
    val glyph: StatusGlyph = StatusGlyph.GAUGE,
    val colorfulBattery: Boolean = true,
    /** A small bolt beside the percentage while charging. Off leaves the green colour and the moving light to say it. */
    val chargingBolt: Boolean = true,
    /** Frost strength of the dock capsule (0 = clear, 1 = solid). .33 is iOS's Dock glass token strength. */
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
 * How far each half of the Duo ring is filled, in degrees, for a battery level from 0 to 1. The left half fills
 * first, climbing from the bottom break's left end up the left side to the top, where the halves meet, so half
 * a charge is the left half dark; the right then fills from the top down the right side to the bottom break's
 * right end — the fill runs from the one end of the bottom break around to the other, so a falling charge
 * empties the ring from its right end first (27.b.8.7.66).
 */
internal fun gaugeSweeps(level: Float, side: Float = duoRing().side): Pair<Float, Float> {
    val halves = level.coerceIn(0f, 1f) * 2f
    return minOf(halves, 1f) * side to (halves - 1f).coerceIn(0f, 1f) * side
}

/** The break at the bottom of the Duo's ring, where the signal's dots ride the track. */
internal const val DUO_RING_BOTTOM_GAP = 108f

/**
 * The break over the top of the Duo's ring: there is none (27.b.8.11.25). The stills read in
 * 27.b.8.11.20 seemed to show an 83° opening where the percentage stands, and the ring was
 * struck open to match — but set beside the Duo on the device, a full "100" still crowded the
 * opening's ends, and the owner's reading of his own close-ups struck the true account: the
 * Duo's band runs unbroken over the top, and the opening the percentage seems to stand in is
 * the percentage's own work — the digits are laid over the band with a thick halo cleared
 * around them, so the band shows as two ends flanking the figures (see the seat in [DuoRing]).
 * The constant stands at zero so the angle arithmetic and its tests keep their shape; the two
 * halves of the band meet exactly at the top now.
 */
internal const val DUO_RING_TOP_GAP = 0f

/**
 * The Duo's ring, as angles: the band unbroken over the top, where the percentage stands over
 * it, and open at the bottom, where the dots ride. Angles are Compose's: 0 is 3 o'clock and
 * they grow clockwise.
 */
internal fun duoRing(): GaugeRing {
    val side = (360f - DUO_RING_TOP_GAP - DUO_RING_BOTTOM_GAP) / 2f
    val leftStart = 90f + DUO_RING_BOTTOM_GAP / 2f
    return GaugeRing(DUO_RING_TOP_GAP, side, leftStart, leftStart + side + DUO_RING_TOP_GAP)
}

/** Where the ring's two arcs begin and how long they are, in degrees (0 is 3 o'clock, growing clockwise). */
internal data class GaugeRing(val topGap: Float, val side: Float, val leftStart: Float, val rightStart: Float)

/**
 * The Duo ring's own measures, struck off its captures: a 41 pt circle, its stroke 3.3 pt of
 * it — worn 1.1 times larger here (27.b.8.11.30, restruck from 1.2 times in 27.b.8.11.29, the
 * owner's strike: every element of the stack grows by that much, the stack's top edge
 * standing where it stood).
 */
internal val DUO_RING_DIAMETER = 45.1.dp
internal const val DUO_RING_STROKE_DP = 3.63f
/**
 * The box the connection mark inside stands in, as a share of the circle: 62% (restruck off the
 * Duo's captures in 27.b.8.7.65, where the box had stood at 46% and the mark came out a quarter
 * small). The seat is unchanged in 27.b.8.7.66; only the mark inside it changed, to the control
 * centre's own Wi-Fi and cellular marks.
 */
internal const val DUO_RING_GLYPH_FRACTION = .62f
/** The four dots' places on the track inside the bottom break, left to right: the outer dots ride higher, as the circle carries them. */
internal val DUO_RING_DOT_ANGLES = listOf(120.5f, 100.2f, 79.8f, 59.5f)
/**
 * The halo the seat's figures clear around themselves in the band (27.b.8.11.25): the width of
 * the clearing stroke, centred on the figures' own outline, so the band falls back half of it —
 * 2.64 dp — from the ink on every side, the clearance the owner's Duo stills read between the
 * "100" and the band standing beside it (5.28 dp at the stack's 1.1 times in 27.b.8.11.30).
 */
internal const val DUO_SEAT_HALO_DP = 5.28f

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
 * the rail's surfaces — the status capsule and the dock in its rail form —
 * take 1.9 dp: 1.2 struck up by the measured widths' own ratio, 3.0 over 1.9. The folder tile
 * reads it with them since 27.b.8.7.94, its glass struck to the rail's measures whole at the
 * owner's word. The lens band, the
 * rim, the trim and the glow stand as they were, and the library's ground blur and the boxes' and
 * pill's lens blur keep the shared recipe. Provisional in the standing way of these knobs: the
 * next rail captures re-measure the ridge width and the texture ratio, and only this number moves
 * if it misses.
 */
internal const val FOLIO_RAIL_BLUR_DP = 1.9f

/**
 * The rail form's own tint strength, fixed (27.b.8.7.93, the owner's word): the rail's surfaces
 * read this share of [DockGlassTint] over their glass, where they read the shared recipe's tint
 * before — the lab's tint knob or the status style's own share, which the bottom bar keeps.
 * The folder tile takes the same tint at the same share (see FolderTile), so the two stand at
 * one colour; nothing else reads this constant.
 */
internal const val FOLIO_RAIL_TINT_ALPHA = .17f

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
    railKnobs: Boolean = false,
    /** A folder panel's own edge (27.b.8.7.79, restruck 27.b.8.7.81, the light restruck as a smear
     *  27.b.8.7.83): the panels alone take [FolderBackdrop]'s own trim measures, struck off the Duo's
     *  edge profile direction by direction — a dark line just inside the boundary, strong down the
     *  sides, faint at the foot and none at the head; a bright smear easing in off the top and bottom
     *  edges, strong at the head and middling at the foot, carried around the corners unbroken; and
     *  the soft bands shrunk under that structure where the .79 strike's stronger band and heavier
     *  uniform line read as one grey mush against it. The plain branch below is the only one a panel
     *  can take, and no other caller passes this, so every other surface's trim stands as it did. */
    panel: Boolean = false): Modifier {
    // The lab's glow knobs (27.b.8.7.15) ride in on the shared recipe: all three stand at 1 while
    // the lab is off, so the trim below runs at its design state — the fan on, the glow's strength
    // and reach unscaled. Since 27.b.8.7.16 the recipe carries the rail group's own three beside
    // the library group's, and a surface reads its own group's set.
    val recipe = rememberGlassRecipe()
    // The foot light's blend stands at the head's own Plus again (27.b.8.8.1): .95 set it
    // to SrcOver on the reading that the blend was the silence, but the audit the owner
    // ordered next (panel-fan-boxcurve-audit-880) struck the true account in pixels — the
    // foot's corner fans were spent whole offsetting the dark line the foot's corners
    // carried wrapped at the sides' .85, and SrcOver only halved what little was left of
    // them. With the line tapered at the foot's corners as at the head's (see
    // drawPanelBoundaryLinesSuper), the foot's light takes the head's blend whole, the two
    // calls below read the calls' own Plus default, and the bench's blend-comparison
    // switch is gone with the question it was built to ask.
    val fanK = if (railKnobs) recipe.railFanStrength else recipe.fanStrength
    // A panel's band fans read the panel group's own fan strength (27.b.8.8.1): the shared
    // fanK above is the library group's .09, which the same audit found leaking into the
    // panel's bands — at .09 the bands' corner light stands at a hundredth of its struck
    // strength at both edges. The panel's smear fans already read recipe.panelFanStrength;
    // its bands read it now too, at the head and the foot alike.
    val bandFanK = if (panel) recipe.panelFanStrength else fanK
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
    // The library box's light and depth pins (27.b.8.11.55, diagnostic): read here, in
    // composition, so flipping one recomposes the caller and the trim below stands at the
    // pinned values. The `box` guard keeps every other surface from subscribing to them —
    // only the library box passes box = true — so the rail, the dock, the pill and the
    // panels stand exactly as they stood.
    val boxLightFixed = box && GlassLab.libraryBoxLightFixed
    val boxDepthFixed = box && GlassLab.libraryBoxDepthFixed
    return drawWithContent {
        drawContent()
        val outline = trimCache.outline(shape, size, layoutDirection, density, fontScale)
        val path = trimCache.path
        // A folder panel's corners on its own superellipse (27.b.8.7.99): struck once per draw
        // from the shape the caller handed over, and read by the panel's dark line, its bands
        // and its smears below — the outline is a free path now, which the circle's corner
        // reader cannot follow. A panel shape that is not the superellipse (none stands in
        // the tree) keeps every road it had, the turned frame among them.
        val seShape = if (panel) shape as? SuperellipsePanelShape else null
        val seCorners = seShape?.let { panelFanCorners(size, it.exponent, it.tangent.toPx()) }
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
                // The box's dark line follows its ground — unless the depth pin stands
                // (27.b.8.11.55, diagnostic), in which case the line falls to the fixed
                // .30 single pass below, the baked depth, and stands still through a scroll.
                val boxTrim = if (box && !boxDepthFixed) boxGlowLuma?.let { folioBoxTrim(it) } else null
                if (boxTrim != null) {
                    repeat(boxTrim.passes) {
                        drawPath(path, Color.Black, alpha = boxTrim.alpha, style = Stroke(width = 1.25.dp.toPx()))
                    }
                } else if (panel && seCorners != null) {
                    // The panel's dark line on its own curve (27.b.8.7.99): the same struck
                    // shares, struck from the superellipse's walked runs.
                    drawPanelBoundaryLinesSuper(size, seShape!!.exponent, seShape.tangent.toPx(),
                        FolderBackdrop.PANEL_TRIM_LINE_WIDTH_DP.dp.toPx())
                } else if (panel) {
                    // A folder panel's dark line is not one strength all round (27.b.8.7.81, see
                    // [panel]): it is drawn edge by edge at FolderBackdrop's struck shares.
                    drawPanelBoundaryLines(outline, FolderBackdrop.PANEL_TRIM_LINE_WIDTH_DP.dp.toPx(), path)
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
                // A folder panel's soft bands take their own struck, shrunk measures (27.b.8.7.79,
                // restruck 27.b.8.7.81, see [panel]): they stand under the line structure below,
                // where the shared .14 over 7 dp and .09 over 9.5 dp stand on their own elsewhere.
                val topAlpha = if (panel) FolderBackdrop.PANEL_TRIM_TOP_ALPHA else .14f
                val topLength = if (panel) FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP else 7f
                folioEdgeGlowFan(alpha0 = topAlpha * glowK, lengthDp = topLength * sizeK,
                    curve = glowTopCurve(topLength * sizeK, sizeK), outline = outline, top = true,
                    taper = FOLIO_GLOW_ARC_TAPER, fanK = bandFanK, walkedFan = panel,
                    fanCorners = seCorners?.let { it[0] to it[1] })
                // The bright smear inside the panel's head (27.b.8.7.81, restruck 27.b.8.7.83,
                // see FolderBackdrop's PANEL_TRIM_CORE measures): white easing from its peak at the
                // boundary to nothing over two points inside it, over the shrunk band — the Duo's
                // head peak stands inside its edge, not on it. It is drawn by its own hand since
                // 27.b.8.7.85 (drawPanelCoreSmear): along the straight run the light pools at the
                // edge's middle and fades toward its ends, where the even band stood on the panel
                // as a cap, and each corner takes its own radial fan at the faded end's strength,
                // the boxes' corner light brought to the panels; nothing of it runs down the sides.
                // Its peak and its fans are the lab's panel knobs since 27.b.8.7.86, struck at the
                // library recipe's values (the head's peak at the boxes' own .14, read through the
                // panel glow strength), where constants of the panels' own stood before.
                if (panel) drawPanelCoreSmear(alpha0 = recipe.panelTopLight * recipe.panelGlowStrength,
                    outline = outline, top = true, fanK = recipe.panelFanStrength,
                    fanCorners = seCorners?.let { it[0] to it[1] })
                // A folder panel's foot band stands at its head's own measures since
                // 27.b.8.7.89 — the owner's word: at the foot's own struck values (its band at
                // .10 over the shared bottom's long 9.5 dp reach) the foot's light never stood
                // on the device, so the panel's foot reads the head's alpha, reach and curve
                // whole, the distance curve being the same table either edge reads. The box
                // and every other surface keep the shared bottom measures exactly as they
                // stood: the box's own ground-struck alpha over the bottom fractions.
                // 27.b.8.7.91: the audit the owner ordered next found the values whole but one
                // road still split — the bands' corner fans above and below both read the
                // shared fan's arc-struck sectors, the construction the panel's own smear
                // fans left in 27.b.8.7.88 for the foot's sake. The panel's bands walk their
                // corner sectors by hand now (walkedFan), both edges the same hand, so no
                // road on the panel's light runs one way at the head and another at the foot.
                // The box's bottom glow follows its ground — unless the light pin stands
                // (27.b.8.11.55, diagnostic), in which case the glow stands at the baked
                // .14, and the bottom corner fans with it, so the whole foot light stands
                // still through a scroll; the head's .14 was fixed already.
                val bottomAlpha = if (box && boxLightFixed) .14f
                    else if (box) boxGlowLuma?.let { folioBoxBottomGlowAlpha(it) } ?: .14f
                    else if (panel) FolderBackdrop.PANEL_TRIM_TOP_ALPHA else .09f
                val bottomLength = if (panel) FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP else 9.5f
                val bottomCurve = if (panel) glowTopCurve(bottomLength * sizeK, sizeK)
                    else glowDistanceCurve(FOLIO_GLOW_BOTTOM_FRACTIONS, bottomLength * sizeK)
                folioEdgeGlowFan(alpha0 = bottomAlpha * glowK, lengthDp = bottomLength * sizeK,
                    curve = bottomCurve, outline = outline, top = false,
                    taper = FOLIO_GLOW_ARC_TAPER, fanK = bandFanK, walkedFan = panel,
                    fanCorners = seCorners?.let { it[3] to it[2] })
                // The foot's inside smear (27.b.8.7.81, restruck 27.b.8.7.83): the same falloff
                // as the head's — and the head's own peak since 27.b.8.7.89, the foot's own
                // struck peak gone at the owner's word, so the one knob drives both edges —
                // and the head's own pooled run and corner fans since 27.b.8.7.85, the foot's
                // corners fanned by the same hand: all four corners take the fan, driven by
                // the one fan knob.
                // The foot's smear is drawn by the head's own call in a flipped frame since
                // 27.b.8.7.97: through every mirroring — .89's values, .91's walked band fans,
                // .95's plain blend — the head's bright ridge stood on the device and the
                // foot's never did, though the two calls audit as exact mirrors in every
                // value, stop, brush coordinate and corner between them; the one road the two
                // never shared was the mirrored construction itself, the foot's gradient
                // struck running the other way and its corners struck off the foot's own
                // angles. So where the outline's head and foot corners stand alike, the
                // foot's smear is the head's call turned over the panel's middle — the same
                // stops running the same way, the same fans off the same angles, landing on
                // the foot by the turn, at the foot's own blend as it stood. An outline
                // whose corners differ head from foot keeps the mirrored call it had.
                // 27.b.8.7.99: the panel's outline is the superellipse now, whose corners the
                // turned frame cannot read either — the foot's smear is struck directly off
                // the curve's own corners there (the first branch below), and the turned
                // frame stands only for an outline that is not the panel's shape.
                if (panel && seCorners != null) {
                    // On the superellipse the foot's smear is struck by the head's own hand
                    // directly (27.b.8.7.99): its corner fans come from the one parametric
                    // run, mirrored only by the corners' signs — no turned frame, no mirrored
                    // gradient — so the road the .97 frame was built to close stands closed
                    // by construction, and the frame goes back to the fallback below.
                    drawPanelCoreSmear(alpha0 = recipe.panelTopLight * recipe.panelGlowStrength,
                        outline = outline, top = false, fanK = recipe.panelFanStrength,
                        fanCorners = seCorners[3] to seCorners[2])
                } else if (panel) {
                    val rr = (outline as? Outline.Rounded)?.roundRect
                    if (rr != null && rr.topLeftCornerRadius == rr.bottomLeftCornerRadius &&
                        rr.topRightCornerRadius == rr.bottomRightCornerRadius) {
                        withTransform({ scale(1f, -1f, Offset(0f, size.height / 2f)) }) {
                            drawPanelCoreSmear(alpha0 = recipe.panelTopLight * recipe.panelGlowStrength,
                                outline = outline, top = true, fanK = recipe.panelFanStrength)
                        }
                    } else {
                        drawPanelCoreSmear(alpha0 = recipe.panelTopLight * recipe.panelGlowStrength,
                            outline = outline, top = false, fanK = recipe.panelFanStrength)
                    }
                }
            }
        }
    }
}

/**
 * A folder panel's dark line, edge by edge (27.b.8.7.81, restruck 27.b.8.7.83): strokes seated just
 * inside the boundary — the Duo's valley stands inside its edge, where the .81 line centred on the
 * boundary lost its outer half to the caller's clip and read thin against it (the owner's re-measure:
 * the width is the Duo's own ~1 px on both, the depth is the difference, Folio's floor at 50 against
 * the Duo's 21). The outline is inset by half the stroke, so the stroke's whole weight stands inside,
 * its outer edge on the boundary itself. The sides take [FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA] —
 * and the foot's corners with them, the line wrapping as it turns — the foot takes
 * [FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA], and the head takes none at all: the Duo's measured
 * profile, direction by direction. The head's two corners tapered since 27.b.8.7.84: the .83 wrap
 * carried the sides' full strength around them, and with no bright light standing on that stretch
 * the dark line read as a rim climbing onto the head — so along the head's arcs the line eases from
 * the sides' strength at the side's tangent to nothing at the head's. An outline that is not a
 * rounded rect keeps the standing uniform line on the caller's own path.
 */
private fun DrawScope.drawPanelBoundaryLines(outline: Outline, widthPx: Float, fallbackPath: Path) {
    if (outline !is Outline.Rounded) {
        drawPath(fallbackPath, Color.Black, alpha = .30f, style = Stroke(width = widthPx))
        return
    }
    val inset = widthPx / 2f
    val rr0 = outline.roundRect
    fun rad(c: androidx.compose.ui.geometry.CornerRadius) = androidx.compose.ui.geometry.CornerRadius(
        (c.x - inset).coerceAtLeast(0f), (c.y - inset).coerceAtLeast(0f))
    val rr = androidx.compose.ui.geometry.RoundRect(
        rr0.left + inset, rr0.top + inset, rr0.right - inset, rr0.bottom - inset,
        rad(rr0.topLeftCornerRadius), rad(rr0.topRightCornerRadius),
        rad(rr0.bottomRightCornerRadius), rad(rr0.bottomLeftCornerRadius))
    val l = rr.left; val t = rr.top; val r = rr.right; val b = rr.bottom
    val side = FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA
    val foot = FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA
    fun stroke(alpha: Float, build: Path.() -> Unit) {
        if (alpha > 0f) drawPath(Path().apply(build), Color.Black, alpha = alpha, style = Stroke(width = widthPx))
    }
    // The straight runs, between the corners' tangent points: the two sides and the foot.
    stroke(side) { moveTo(l, b - rr.bottomLeftCornerRadius.y); lineTo(l, t + rr.topLeftCornerRadius.y) }
    stroke(side) { moveTo(r, t + rr.topRightCornerRadius.y); lineTo(r, b - rr.bottomRightCornerRadius.y) }
    stroke(foot) { moveTo(l + rr.bottomLeftCornerRadius.x, b); lineTo(r - rr.bottomRightCornerRadius.x, b) }
    // The foot's corners, at the sides' strength: the line wraps its turns there whole.
    fun arc(cx: Float, cy: Float, radius: androidx.compose.ui.geometry.CornerRadius, start: Float) {
        if (radius.x <= 0f || radius.y <= 0f) return
        val oval = Rect(cx - radius.x, cy - radius.y, cx + radius.x, cy + radius.y)
        val rad = Math.toRadians(start.toDouble())
        stroke(side) {
            moveTo(cx + (radius.x * kotlin.math.cos(rad)).toFloat(), cy + (radius.y * kotlin.math.sin(rad)).toFloat())
            arcTo(oval, start, 90f, false)
        }
    }
    // The head's corners, tapered (27.b.8.7.84): the quarter cut into twelve runs, each at the
    // share of the sides' strength its own place along the arc stands from the head's direction
    // (270°) — the whole of it at the side's tangent, nothing at the head's, so the line leaves
    // the sides at full depth and is gone where the head's own run begins. Twelve runs keep the
    // easing's steps at a few hundredths, the fan's own count for the same reason.
    fun headArc(cx: Float, cy: Float, radius: androidx.compose.ui.geometry.CornerRadius, start: Float) {
        if (radius.x <= 0f || radius.y <= 0f) return
        val oval = Rect(cx - radius.x, cy - radius.y, cx + radius.x, cy + radius.y)
        val runs = 12
        for (j in 0 until runs) {
            val a0 = start + 90f * j / runs
            val mid = a0 + 45f / runs
            val share = (kotlin.math.abs(mid - 270f) / 90f).coerceIn(0f, 1f)
            val rad = Math.toRadians(a0.toDouble())
            stroke(side * share) {
                moveTo(cx + (radius.x * kotlin.math.cos(rad)).toFloat(), cy + (radius.y * kotlin.math.sin(rad)).toFloat())
                arcTo(oval, a0, 90f / runs, false)
            }
        }
    }
    headArc(l + rr.topLeftCornerRadius.x, t + rr.topLeftCornerRadius.y, rr.topLeftCornerRadius, 180f)
    headArc(r - rr.topRightCornerRadius.x, t + rr.topRightCornerRadius.y, rr.topRightCornerRadius, 270f)
    arc(r - rr.bottomRightCornerRadius.x, b - rr.bottomRightCornerRadius.y, rr.bottomRightCornerRadius, 0f)
    arc(l + rr.bottomLeftCornerRadius.x, b - rr.bottomLeftCornerRadius.y, rr.bottomLeftCornerRadius, 90f)
}

/**
 * The panel's dark line on its superellipse (27.b.8.7.99), the same struck profile
 * [drawPanelBoundaryLines] lays on the arc: the line seated just inside the boundary (the
 * outline inset by half the stroke, struck again from the curve's own run at the inset size),
 * the sides at [FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA], the head at none on its
 * straight — and the foot at none on its since 27.b.8.8.2 — and every corner eased from
 * the sides' whole strength at the side's tangent to nothing at its own edge's, each
 * run's share read off its own direction
 * from its corner's centre against its edge's direction (270° the head's, 90° the foot's),
 * the share the arc version reads off its angle. The foot's corners wrapped whole at the
 * sides' strength until 27.b.8.8.1: the audit (panel-fan-boxcurve-audit-880) struck that
 * wrap as the foot light's silence — the corner fans' whole strength spent offsetting the
 * near-black line seated where their peaks land, and never enough of it to stand — so the
 * foot's corners take the head's taper now. The foot's straight run kept its own fainter
 * .3 until 27.b.8.8.2: struck then — the last asymmetry the straights carried, the head's
 * straight taking no line while the foot's .3 lay dark under the foot light's own run, and
 * on the device the foot's light read unlike the head's for it — so the foot's straight
 * takes none now either. The runs are the fan corners' own walked points, so the line and
 * the light turn the one curve.
 */
private fun DrawScope.drawPanelBoundaryLinesSuper(size: Size, exponent: Float, tangentPx: Float, widthPx: Float) {
    val inset = widthPx / 2f
    val w = size.width - 2f * inset
    val h = size.height - 2f * inset
    val a = tangentPx - inset
    if (w <= 0f || h <= 0f || a <= 0f) return
    val corners = panelFanCorners(Size(w, h), exponent, a).map { it.translated(inset, inset) }
    val tl = corners[0]; val tr = corners[1]; val br = corners[2]; val bl = corners[3]
    val side = FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA
    fun stroke(pts: List<Offset>, alpha: Float) {
        if (alpha <= 0f || pts.size < 2) return
        val p = Path()
        p.moveTo(pts[0].x, pts[0].y)
        for (k in 1 until pts.size) p.lineTo(pts[k].x, pts[k].y)
        drawPath(p, Color.Black, alpha = alpha, style = Stroke(width = widthPx))
    }
    // The straight runs, between the corners' tangent points: the two sides alone — the
    // head's straight takes no line, and the foot's takes none since 27.b.8.8.2.
    stroke(listOf(tl.points.last(), bl.points.last()), side)
    stroke(listOf(tr.points.last(), br.points.last()), side)
    // The corners, tapered: each run's share is its direction's distance from its own
    // edge's direction (270° the head's, 90° the foot's), the whole of it at the side's
    // tangent, nothing at the edge's — the arc version's measure, read off the walked
    // points instead of an angle. The foot's two corners took the sides' whole strength
    // wrapped whole until 27.b.8.8.1, and that wrap is what the audit struck as the foot
    // light's silence; they taper by the head's own measure now.
    for ((corner, edgeDir) in listOf(tl to 270f, tr to 270f, br to 90f, bl to 90f)) {
        val pts = corner.points
        for (k in 0 until pts.size - 1) {
            val mx = (pts[k].x + pts[k + 1].x) / 2f - corner.center.x
            val my = (pts[k].y + pts[k + 1].y) / 2f - corner.center.y
            var dir = Math.toDegrees(kotlin.math.atan2(my.toDouble(), mx.toDouble())).toFloat()
            if (dir < 0f) dir += 360f
            val diff = minOf(kotlin.math.abs(dir - edgeDir), 360f - kotlin.math.abs(dir - edgeDir))
            stroke(listOf(pts[k], pts[k + 1]), side * (diff / 90f).coerceIn(0f, 1f))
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
 * The folder panels' inside-smear curve (27.b.8.7.81, restruck 27.b.8.7.83): the bright light that
 * stands inside the panels' boundary — the whole strength at the edge, easing through the smear's
 * two points and gone at its end, where the .81 strike held most of its strength through a single
 * point and read on the device as a plain white line. The reach is struck off the Duo's own edge,
 * re-measured by the owner: the Duo's ridge is two to three pixels thick, its peak some 3 px inside
 * the boundary, so the smear holds near its peak through the first point and is gone by the second.
 * The .84 strike stretched the distances by half again at the same ratios, and the stretched light
 * stood on the panel as a cap; the .83 distances stand again since 27.b.8.7.85. The fan reads the
 * same curve by radial distance in the corners, so the smear runs the whole outline unbroken, the
 * way the Duo's panel light does: a peak just inside the boundary, softening inward to the panel's
 * plain inside.
 */
private val FOLIO_PANEL_CORE_STOPS = listOf(
    0f to 1f, .5f to .88f, 1f to .6f, 1.5f to .25f, 2f to 0f,
)
/**
 * How the panels' inside light eases as it rides the corner arc (27.b.8.7.83): the shared arc taper
 * falls to .40 by 40 dp around the turn, and on the device the panels' light died before the corner
 * turned — the owner's re-measure has the Duo's ridge fading 219 to 195 along the arc, about .86 to
 * .77 of its head peak, so the panels' light holds most of its strength all the way around its turn
 * and only then meets the sides, which take no bright light of their own. The soft bands keep the
 * shared taper; only the bright smear takes this one.
 */
private val FOLIO_PANEL_CORE_ARC_TAPER = listOf(
    0f to 1f, 10f to .94f, 20f to .87f, 30f to .81f, 40f to .78f, 60f to .75f,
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

/**
 * One corner of a folder panel's superellipse outline, ready for its fan (27.b.8.7.99): the arc's
 * centre (inset by the tangent length from both edges), the square the corner stands in, the
 * walked points of the curve itself from the horizontal edge's tangent point to the vertical
 * edge's, the arc length standing at each point, and each point's distance from the centre. The
 * fan built on it reads the same parametric run the silhouette is drawn from
 * ([superellipseCornerOffsets]), so the light turns the corner the panel turns — where the
 * circle's fan above reads an arc the panel no longer wears.
 */
private class FanCorner(val center: Offset, val quarter: Rect, val points: List<Offset>,
    val arcPx: List<Float>, val radii: List<Float>) {
    fun translated(dx: Float, dy: Float): FanCorner = FanCorner(
        Offset(center.x + dx, center.y + dy),
        Rect(quarter.left + dx, quarter.top + dy, quarter.right + dx, quarter.bottom + dy),
        points.map { Offset(it.x + dx, it.y + dy) }, arcPx, radii)
}

/**
 * The four corners of a panel of [size] whose outline is the icons' superellipse at
 * [tangentPx] (27.b.8.7.99), in the outline's own walking order — top-left, top-right,
 * bottom-right, bottom-left. Each corner's points run from its horizontal edge's tangent point
 * to its vertical edge's, the order the fans' taper reads its arc length in, and the points are
 * the curve's own samples: [superellipseCornerOffsets] at 36 steps, so the fans' twelve sectors
 * stand three samples apiece.
 */
private fun panelFanCorners(size: Size, exponent: Float, tangentPx: Float): Array<FanCorner> {
    val w = size.width; val h = size.height
    val a = minOf(tangentPx, w / 2f, h / 2f).coerceAtLeast(0f)
    val offsets = superellipseCornerOffsets(exponent, a, 36)
    fun corner(cx: Float, cy: Float, sx: Float, sy: Float, quarter: Rect): FanCorner {
        // The offsets run from (a, 0) to (0, a): struck with the corner's signs, the first
        // sample stands on the vertical edge and the last on the horizontal edge, at every
        // corner alike. The fans read their arc length from the horizontal edge's tangent
        // point — the circle fans' own convention — so the run is reversed and the
        // horizontal tangent stands first.
        val points = (36 downTo 0).map { i ->
            Offset(cx + sx * offsets[2 * i], cy + sy * offsets[2 * i + 1])
        }
        val arc = ArrayList<Float>(points.size)
        var acc = 0f
        for (i in points.indices) {
            if (i > 0) acc += (points[i] - points[i - 1]).getDistance()
            arc += acc
        }
        return FanCorner(Offset(cx, cy), quarter, points, arc,
            points.map { (it - Offset(cx, cy)).getDistance() })
    }
    return arrayOf(
        corner(a, a, -1f, -1f, Rect(0f, 0f, a, a)),
        corner(w - a, a, 1f, -1f, Rect(w - a, 0f, w, a)),
        corner(w - a, h - a, 1f, 1f, Rect(w - a, h - a, w, h)),
        corner(a, h - a, -1f, 1f, Rect(0f, h - a, a, h)),
    )
}

/**
 * One panel corner's fan on the superellipse itself (27.b.8.7.99): the quarter turn cut into
 * twelve sectors, each a polygon walked point by point along the curve — the walked hand the
 * panel's fans have taken since 27.b.8.7.88 — and each filled with the radial light off the
 * corner's centre at the sector's own curve distance, so the stop curve's peak lands on the
 * curve at every sector though the curve's distance from its centre runs from the tangent
 * length at the edges to some five percent more at the diagonal. The easing along the arc
 * reads the walked arc length, as the circle's fans read theirs. One hand serves all four
 * corners and both edges: the points come from the one parametric run, mirrored only by the
 * corner's signs, so no corner's fan is struck by a road another corner does not take.
 */
private fun DrawScope.drawSuperellipseFan(corner: FanCorner, curve: List<Pair<Float, Float>>, alpha0: Float,
    taper: List<Pair<Float, Float>>, fanK: Float, blendMode: BlendMode = BlendMode.Plus,
    tint: Color = Color.White) {
    val sectors = 12
    val c = corner.center
    val last = corner.points.size - 1
    for (j in 0 until sectors) {
        val i0 = last * j / sectors
        val i1 = last * (j + 1) / sectors
        val sDp = (corner.arcPx[i0] + corner.arcPx[i1]) / 2f / density
        val mult = fanK * glowTableAt(taper, sDp)
        if (mult <= 0f) continue
        val sector = Path().apply {
            moveTo(c.x, c.y)
            for (k in i0..i1) lineTo(corner.points[k].x, corner.points[k].y)
            close()
        }
        val rMid = (corner.radii[i0 + 1] + corner.radii[i0 + 2]) / 2f
        clipPath(sector) {
            drawRect(glowFanBrush(curve, rMid, c, alpha0, mult, tint),
                topLeft = Offset(corner.quarter.left, corner.quarter.top),
                size = Size(corner.quarter.width, corner.quarter.height), blendMode = blendMode)
        }
    }
}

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
 * silhouette clip: a white light at the caller's blend (Plus for every standing caller but a
 * folder panel's foot, 27.b.8.7.95) easing through [curve] (dp from the edge, fraction of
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
    outline: Outline, top: Boolean, taper: List<Pair<Float, Float>>, fanK: Float,
    /** A folder panel's bands (27.b.8.7.91): their corner fans are walked point by point along
     *  the arc, the construction the panel's own smear fans took in 27.b.8.7.88 — the shared
     *  fan's arc-struck sectors are the one road the panel's foot corners were still read
     *  through, and the foot's light stood the fainter for it on the device however the values
     *  above were mirrored. Every other caller keeps the shared fan exactly as it stood. */
    walkedFan: Boolean = false,
    /** The blend the band and its fans are drawn at: Plus for every standing caller but a
     *  folder panel's foot, which stands at the plain SrcOver since 27.b.8.7.95 (see
     *  folioGlassTrim's panel branch) — or at Plus again while the bench's blend-comparison
     *  switch stands on, the one build carrying both. */
    blendMode: BlendMode = BlendMode.Plus,
    /** A folder panel's corners on its own superellipse (27.b.8.7.99): the panel's outline is
     *  a free path now, which [glowCorners] cannot read, so the caller hands the edge's two
     *  corners struck from the curve itself. The band's straight run and its share under the
     *  corners stand exactly as the circle's branch below strikes them; only the fans change
     *  hands, to [drawSuperellipseFan]. Null — every other caller — keeps the road below. */
    fanCorners: Pair<FanCorner?, FanCorner?>? = null) {
    if (alpha0 <= 0f) return
    val length = lengthDp.dp.toPx()
    val bandBlend = blendMode
    // The band's gradient stops off the distance curve: the top's gradient runs from the edge
    // (fraction 0) inward, the bottom's from the band's inner end (fraction 0) to the edge —
    // the same stops the pre-fan glow drew, so the straight run is unchanged.
    val bandStops = normalizeGlowStops(curve.map { (d, r) ->
        (if (top) d / lengthDp else 1f - d / lengthDp) to
            Color.White.copy(alpha = (alpha0 * r).coerceIn(0f, 1f))
    })
    if (fanCorners != null) {
        val (left, right) = fanCorners
        if (fanK <= 0f) {
            drawGlowBand(top = top, length = length, stops = bandStops, blendMode = bandBlend)
            return
        }
        drawGlowBand(top = top, length = length, stops = bandStops,
            fromX = left?.center?.x ?: 0f, toX = right?.center?.x ?: size.width, blendMode = bandBlend)
        for (corner in listOfNotNull(left, right)) {
            if (fanK < 1f) drawGlowBand(top = top, length = length,
                stops = normalizeGlowStops(bandStops.map { (f, c) -> f to c.copy(alpha = c.alpha * (1f - fanK)) }),
                fromX = corner.quarter.left, toX = corner.quarter.right, blendMode = bandBlend)
            drawSuperellipseFan(corner, curve, alpha0, taper, fanK, blendMode)
        }
        return
    }
    val corners = if (fanK > 0f) glowCorners(outline, top) else null
    if (corners == null) {
        drawGlowBand(top = top, length = length, stops = bandStops, blendMode = bandBlend)
        return
    }
    val (left, right) = corners
    drawGlowBand(top = top, length = length, stops = bandStops,
        fromX = left?.center?.x ?: 0f, toX = right?.center?.x ?: size.width, blendMode = bandBlend)
    for (corner in listOfNotNull(left, right)) {
        if (fanK < 1f) drawGlowBand(top = top, length = length,
            stops = normalizeGlowStops(bandStops.map { (f, c) -> f to c.copy(alpha = c.alpha * (1f - fanK)) }),
            fromX = corner.quarter.left, toX = corner.quarter.right, blendMode = bandBlend)
        if (walkedFan) drawCornerFanWalked(corner, curve, alpha0, taper, fanK, blendMode)
        else drawCornerFan(corner, curve, alpha0, taper, fanK, blendMode)
    }
}

/**
 * One corner's fan with its sectors walked by hand (27.b.8.7.91): the same radial light as
 * [drawCornerFan] — the same sectors, the same stop curve read by radial distance, the same
 * easing along the arc — but each sector is a polygon walked point by point along the arc
 * where the shared hand builds its slices with the path's own arc stroke, the construction
 * [drawPanelCornerFan] was struck for in 27.b.8.7.88. A walked polygon stands by construction
 * the same at every corner, whichever way its arc turns. Only the folder panels' bands read
 * this hand; the boxes and the rail keep the shared fan exactly as they stood.
 */
private fun DrawScope.drawCornerFanWalked(corner: GlowCorner, curve: List<Pair<Float, Float>>, alpha0: Float,
    taper: List<Pair<Float, Float>>, fanK: Float, blendMode: BlendMode = BlendMode.Plus) {
    val sectors = 12
    val c = corner.center
    val r = corner.radiusPx
    for (j in 0 until sectors) {
        val a0 = corner.startAngle + (corner.endAngle - corner.startAngle) * j / sectors
        val a1 = corner.startAngle + (corner.endAngle - corner.startAngle) * (j + 1) / sectors
        val sDp = (r * abs((a0 + a1) / 2f - corner.startAngle) * (Math.PI / 180.0).toFloat()) / density
        val mult = fanK * glowTableAt(taper, sDp)
        if (mult <= 0f) continue
        val sector = Path().apply {
            moveTo(c.x, c.y)
            val steps = 3
            for (k in 0..steps) {
                val rad = (a0 + (a1 - a0) * k / steps) * (Math.PI / 180.0)
                lineTo(c.x + (r * kotlin.math.cos(rad)).toFloat(),
                    c.y + (r * kotlin.math.sin(rad)).toFloat())
            }
            close()
        }
        clipPath(sector) {
            drawRect(glowFanBrush(curve, r, c, alpha0, mult),
                topLeft = Offset(corner.quarter.left, corner.quarter.top),
                size = Size(corner.quarter.width, corner.quarter.height), blendMode = blendMode)
        }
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
    taper: List<Pair<Float, Float>>, fanK: Float, blendMode: BlendMode = BlendMode.Plus) {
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
                size = Size(corner.quarter.width, corner.quarter.height), blendMode = blendMode)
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
    alpha0: Float, mult: Float, tint: Color = Color.White): Brush {
    val raw = ArrayList<Pair<Float, Color>>(curve.size + 1)
    for ((dDp, ratio) in curve) {
        val rho = radiusPx - dDp.dp.toPx()
        if (rho >= 0f) raw += (rho / radiusPx) to tint.copy(alpha = (alpha0 * ratio * mult).coerceIn(0f, 1f))
    }
    raw += 0f to tint.copy(alpha = (alpha0 * glowTableAt(curve, radiusPx / density) * mult).coerceIn(0f, 1f))
    return Brush.radialGradient(colorStops = normalizeGlowStops(raw), center = center, radius = radiusPx)
}

/** The glow band itself, shared by both edges: a rect of [length] seated on the chosen
 *  edge, over the span [fromX, toX) — the whole width unless a corner fan takes the ends. The
 *  blend stands at Plus for every standing caller but a folder panel's foot, which hands
 *  SrcOver since 27.b.8.7.95 — or Plus again while the bench's blend-comparison switch
 *  stands on. */
private fun DrawScope.drawGlowBand(top: Boolean, length: Float, stops: Array<Pair<Float, Color>>,
    fromX: Float = 0f, toX: Float = size.width, blendMode: BlendMode = BlendMode.Plus) {
    if (toX <= fromX) return
    if (top) {
        drawRect(Brush.verticalGradient(colorStops = stops, startY = 0f, endY = length),
            topLeft = Offset(fromX, 0f), size = Size(toX - fromX, length), blendMode = blendMode)
    } else {
        drawRect(Brush.verticalGradient(colorStops = stops, startY = size.height - length, endY = size.height),
            topLeft = Offset(fromX, size.height - length), size = Size(toX - fromX, length), blendMode = blendMode)
    }
}

/**
 * A folder panel's bright inside light (27.b.8.7.85), drawn by its own hand: not one band laid
 * even along the edge — the even band stood on the panel as a cap on the device, its peak running
 * unbroken from corner to corner, a bright rim seated on the panel like a hat. Along the straight
 * run the light pools instead: the whole of [alpha0] at the edge's middle, easing through
 * [FOLIO_PANEL_EDGE_PROFILE] to a faded end at each corner's tangent, the inward falloff the
 * smear's own curve as it stood — the run is cut into slices so the profile can ride it, each
 * slice the band at its own place's share. The corners are not the band stretched around the
 * turn: each takes its own radial fan off its arc's centre — the boxes' and the rail's corner
 * light, brought to the panels — at [fanK], the share the run fades to at its ends, so the dead
 * end and the fan meet at the tangent with no step and no second peak, and the fan eases away
 * along the arc on the smear's own taper. All four corners take the fan, the head's and the
 * foot's alike — this hand is called for both edges at the one peak (the foot's own peak is
 * gone since 27.b.8.7.89, the foot reading the head's), and [fanK] drives every corner of
 * the four. The fans are struck by the panel's own hand since 27.b.8.7.88
 * ([drawPanelCornerFan]): the shared fan's arc-built sectors never stood at the foot.
 * An outline whose corners the fan cannot follow keeps the plain band, as the glow's
 * other readers do.
 */
private fun DrawScope.drawPanelCoreSmear(alpha0: Float, outline: Outline, top: Boolean, fanK: Float,
    /** The blend the smear and its corner fans are drawn at: Plus at the head, and at the
     *  foot the plain SrcOver since 27.b.8.7.95 — or Plus again while the bench's
     *  blend-comparison switch stands on (see folioGlassTrim's panel branch). Only the
     *  foot's smear is ever handed another blend; the head's keeps the default. */
    blendMode: BlendMode = BlendMode.Plus,
    /** The edge's two corners on the panel's own superellipse (27.b.8.7.99), handed by the
     *  caller as [folioEdgeGlowFan] takes them: the pooled run stands as it stood, and the
     *  corner fans are struck by [drawSuperellipseFan] off the curve itself. Null keeps the
     *  circle's corners and [drawPanelCornerFan] below. */
    fanCorners: Pair<FanCorner?, FanCorner?>? = null) {
    if (alpha0 <= 0f) return
    val lengthDp = FolderBackdrop.PANEL_TRIM_CORE_LENGTH_DP
    val length = lengthDp.dp.toPx()
    val curve = FOLIO_PANEL_CORE_STOPS
    val bandBlend = blendMode
    val bandStops = normalizeGlowStops(curve.map { (d, r) ->
        (if (top) d / lengthDp else 1f - d / lengthDp) to
            Color.White.copy(alpha = (alpha0 * r).coerceIn(0f, 1f))
    })
    fun slices(fromX: Float, toX: Float) {
        val half = (toX - fromX) / 2f
        if (half <= 0f) return
        val slices = 24
        val midX = (fromX + toX) / 2f
        for (i in 0 until slices) {
            val x0 = fromX + (toX - fromX) * i / slices
            val x1 = fromX + (toX - fromX) * (i + 1) / slices
            // The table was struck with its faded end at the fan's own share (.35 then); the end
            // rides the fan knob now (27.b.8.7.86), so the table's fall is re-based onto it —
            // the middle keeps the whole of the peak, the tangent lands exactly on fanK, and the
            // shape between them is the struck one. At the struck share the re-base is identity.
            val tableShare = glowTableAt(FOLIO_PANEL_EDGE_PROFILE,
                (abs((x0 + x1) / 2f - midX) / half).coerceIn(0f, 1f))
            val share = fanK + (1f - fanK) * ((tableShare - .35f) / .65f)
            if (share <= 0f) continue
            drawGlowBand(top = top, length = length,
                stops = normalizeGlowStops(bandStops.map { (f, c) -> f to c.copy(alpha = (c.alpha * share).coerceIn(0f, 1f)) }),
                fromX = x0, toX = x1, blendMode = bandBlend)
        }
    }
    if (fanCorners != null) {
        val (left, right) = fanCorners
        slices(left?.center?.x ?: 0f, right?.center?.x ?: size.width)
        for (corner in listOfNotNull(left, right)) {
            drawSuperellipseFan(corner, curve, alpha0, FOLIO_PANEL_CORE_ARC_TAPER, fanK, blendMode)
        }
        return
    }
    val corners = glowCorners(outline, top)
    if (corners == null) {
        drawGlowBand(top = top, length = length, stops = bandStops, blendMode = bandBlend)
        return
    }
    val (left, right) = corners
    slices(left?.center?.x ?: 0f, right?.center?.x ?: size.width)
    for (corner in listOfNotNull(left, right)) {
        drawPanelCornerFan(corner, alpha0, fanK, blendMode)
    }
}

/**
 * A folder panel's own corner fan (27.b.8.7.88): the same radial light off the arc's centre as
 * the shared [drawCornerFan] — the smear's own stop curve read by radial distance, eased along
 * the arc by the smear's own taper — but its sectors are struck by hand, each a polygon walked
 * point by point along the arc, where the shared hand builds its slices with the path's own
 * arc stroke. That stroke is where the foot's fans died: the calls and the corners stand
 * symmetric in the code, head and foot alike, yet on the device the foot's two corners stood
 * dark at every strength the owner gave them (27.b.8.7.85, and again at the struck values of
 * 27.b.8.7.87, the foot's fan at a peak past the head's), while the panel's own boundary lines
 * — whose arcs are walked point by point in this same file — wrap all four corners whole. A
 * walked polygon stands by construction the same at every corner, whichever way its arc turns,
 * so the foot takes the fan the head takes. The boxes and the rail keep the shared hand and
 * its fans exactly as they stood.
 */
private fun DrawScope.drawPanelCornerFan(corner: GlowCorner, alpha0: Float, fanK: Float,
    blendMode: BlendMode = BlendMode.Plus) {
    val sectors = 12
    val c = corner.center
    val r = corner.radiusPx
    val curve = FOLIO_PANEL_CORE_STOPS
    for (j in 0 until sectors) {
        val a0 = corner.startAngle + (corner.endAngle - corner.startAngle) * j / sectors
        val a1 = corner.startAngle + (corner.endAngle - corner.startAngle) * (j + 1) / sectors
        val sDp = (r * abs((a0 + a1) / 2f - corner.startAngle) * (Math.PI / 180.0).toFloat()) / density
        val mult = fanK * glowTableAt(FOLIO_PANEL_CORE_ARC_TAPER, sDp)
        if (mult <= 0f) continue
        val sector = Path().apply {
            moveTo(c.x, c.y)
            val steps = 3
            for (k in 0..steps) {
                val rad = (a0 + (a1 - a0) * k / steps) * (Math.PI / 180.0)
                lineTo(c.x + (r * kotlin.math.cos(rad)).toFloat(),
                    c.y + (r * kotlin.math.sin(rad)).toFloat())
            }
            close()
        }
        clipPath(sector) {
            drawRect(glowFanBrush(curve, r, c, alpha0, mult),
                topLeft = Offset(corner.quarter.left, corner.quarter.top),
                size = Size(corner.quarter.width, corner.quarter.height), blendMode = blendMode)
        }
    }
}

/**
 * How a folder panel's inside light stands along its edge's straight run (27.b.8.7.85): the share
 * of the edge's peak at each share of the half-run out from the middle — the whole of it at the
 * middle, easing away to the faded end (.35 as struck) that the corner fan meets at the tangent.
 * The end is re-based onto the lab's fan knob where the run is drawn (27.b.8.7.86); the table
 * itself keeps the struck shape.
 */
private val FOLIO_PANEL_EDGE_PROFILE = listOf(
    0f to 1f, .35f to .97f, .55f to .88f, .7f to .74f, .82f to .58f, .92f to .44f, 1f to .35f,
)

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
    /** The library index strip's top in the window's frame, published by the library while it stands: the rising stack caps itself against it (27.b.8.7.66). Zero while no strip stands. */
    var stripTopPx: Float by mutableFloatStateOf(0f)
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
    island: (@Composable (Color) -> Unit)? = null,
    /** The Focus that's on: its icon sits above the mode icon, as iPhone shows it beside the clock. */
    focus: FocusMode? = null,
    /** A tap on the rail, as on the iPhone Duo's status control: Home passes the one that opens the system shade. Null leaves the rail plain. */
    onOpen: (() -> Unit)? = null,
    openLabel: String? = null,
) {
    // With the capsule gone the text sits straight on the wallpaper, so its colour follows the
    // wallpaper's own tone alone. An explicit Light or Dark "Text on Home" still wins — and the
    // rail's own colour choice (27.b.8.7.67) wins over both: the rail stands on its own strip
    // of the wallpaper, whose tone need not be the whole picture's.
    val tone = LocalWallpaperTone.current
    val homeInk = LocalRailInk.current ?: LocalHomeInk.current.let { base ->
        if (!base.automatic) base else {
            val wallpaperLum = tone.primary?.let { Color(it).luminance() } ?: if (tone.prefersDarkText) .75f else .25f
            HomeInk(dark = wallpaperLum.coerceIn(0f, 1f) > .5f, automatic = true)
        }
    }
    val ink = homeInk.primary
    // Over light wallpapers (dark text) the dim parts and colours need more weight to read.
    val onLight = homeInk.dark
    val charging = if (onLight) BatteryChargingOnLight else BatteryCharging
    val low = if (onLight) BatteryLowOnLight else BatteryLow
    // Ticker, not a loop of its own: one clock for the whole app, stopped while nothing is watching (DYN-14).
    val now = displayNow(rememberMinuteTick().value)
    // The stack's clock is 24-hour, zero-padded (27.b.8.11.29, the owner's strike): "08:10",
    // never "8:10" — whatever the phone's own 12/24-hour setting says.
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val longDate = stringResource(R.string.eeee_mmmm_d)
    val longDateFormatter = remember(longDate) { DateTimeFormatter.ofPattern(longDate) }
    val description = listOfNotNull(
        focus?.let { stringResource(R.string.text_1_s_is_on, it.name) },
        when (status.ringerMode) {
            android.media.AudioManager.RINGER_MODE_SILENT -> stringResource(R.string.silent_mode)
            android.media.AudioManager.RINGER_MODE_VIBRATE -> stringResource(R.string.ringer_vibrate)
            else -> null
        },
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
    // The battery's colour, in the Duo's own order: charging first (its green stands whatever the
    // level or mode), then Low Power Mode's orange, then the low battery's red at a fifth and
    // under; the plain ink otherwise. The percentage in the ring reads the same colour.
    val batteryColor = when {
        status.charging -> charging
        status.powerSave -> BatteryPowerSave
        (status.battery ?: 100) <= 20 -> low
        else -> ink
    }
    // The press shows as a soft shade over the stack itself, now there is no capsule to take it:
    // the rail's empty seat above the stack used to light as a faint second pill behind it.
    val stackShape = RoundedCornerShape(18.dp)
    val press = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val pressShade by animateFloatAsState(if (pressed && onOpen != null) .14f else 0f, androidx.compose.animation.core.tween(120), label = "rail press") // english-only
    val still = LocalReduceMotion.current
    // Android 15+ files a layer with no motion hint as "normal", which many phones run at 60 Hz. The ring's one-off moves (the glide, the digit
    // roll) ask for the display's top rate for the second or so they take, then hand the choice back. The slow breath
    // doesn't: at three seconds a turn it looks the same at 60 Hz and costs far less.
    var burst by remember { mutableStateOf(false) }
    LaunchedEffect(status.battery, status.charging) {
        if (!still) {
            burst = true
            delay(1_400)
            burst = false
        }
    }
    RequestFastFrames(burst)
    // The rail's own window rect, and the rise it makes while the library's search is focused:
    // the drawing glides up until the rail's top nears the window's top, and the published
    // bottom follows the drawing (the layout slot itself stays, so nothing that hangs off the
    // rail's measured height — the dock above all — is disturbed).
    var railRect by remember { mutableStateOf(Rect.Zero) }
    // The rise is capped by the library's index strip (27.b.8.7.66): the stack climbs only until
    // its foot stands a breath (8 px) above the strip's published top, never the whole way to
    // the window's top — that full climb carried the stack off the screen and left its
    // percentage peeking at the edge. The old bound, the stack's top held 10 dp off the
    // window's top, stands as the outer limit the cap can never pass.
    val riseTarget = if (LibrarySearchSignal.active && railRect != Rect.Zero) {
        val topBound = (-(railRect.top - with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() })).coerceAtMost(0f)
        val stripTop = RailWindowPosition.stripTopPx
        if (stripTop > 0f) maxOf(topBound, stripTop - 8f - railRect.bottom).coerceAtMost(0f) else topBound
    } else 0f
    val risePx by animateFloatAsState(riseTarget, FolioMotion.spring(FolioMotion.Settle), label = "rail rise")
    LaunchedEffect(railRect, risePx) {
        if (railRect != Rect.Zero) {
            RailWindowPosition.bottomPx = railRect.bottom + risePx
            RailWindowPosition.centerPx = railRect.center.x
        }
    }
    // The rounded clip rides on the column, inside its rise layer — never on this box
    // (27.b.8.7.67): seated on the box it stood fast while the drawing glided up under it, and
    // sheared off everything that rose past the box's top edge — the mode mark and the time in
    // every library search, the ring's crown on the cover. The rise cap itself had landed the
    // stack's foot true, a breath above the strip; the clip was the cut the captures showed.
    BoxWithConstraints(modifier.onGloballyPositioned { railRect = Rect(it.positionInWindow(), Size(it.size.width.toFloat(), it.size.height.toFloat())) }.testTag("status-rail")
        .then(if (onOpen != null) Modifier.clickable(interactionSource = press, indication = null, onClickLabel = openLabel, role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen) else Modifier)
        .semantics(mergeDescendants = true) { contentDescription = description }) {
        val availableWidth = (maxWidth - 16.dp).coerceAtLeast(28.dp)
        // The clock at 1.1 times (27.b.8.11.30): 17.6 sp, and the width it is capped by is
        // struck off the five figures of a 24-hour reading — "08:10" spans 2.644 em in the
        // shipped face, so the divisor stands at 2.65 (the 2.5 before it was struck off "8:10").
        val timeSize = minOf(17.6f, availableWidth.value / (2.65f * fontScale)).sp
        Column(Modifier.fillMaxWidth()
            .then(if (pressShade > 0f) Modifier.background(ink.copy(alpha = pressShade), stackShape) else Modifier)
            .graphicsLayer { translationY = risePx }.clip(stackShape), horizontalAlignment = Alignment.CenterHorizontally) {
            focus?.let {
                Icon(it.icon(), stringResource(R.string.focus_on_named, it.name), tint = androidx.compose.ui.graphics.Color(it.color).let { c ->
                    if (homeInk.dark) c else androidx.compose.ui.graphics.lerp(c, androidx.compose.ui.graphics.Color.White, .35f) },
                    modifier = Modifier.size(17.6.dp).testTag("status-focus"))
                Spacer(Modifier.height(4.4.dp))
            }
            // The Duo's top seat — where its location arrow stands — holds the ringer's mode
            // icon instead, in every mode: the speaker and its waves for sound, the speaker
            // under a slash for silent, the same speaker slashed with its zigzag beside it
            // for vibrate — One UI's own three, traced off the owner's captures. The
            // seat keeps its height; the mark stood enlarged to 22.5 dp from 27.b.8.7.66 (the
            // owner's strike then, 1.8 times the arrow's own measure), and his clean stills
            // restrike it in 27.b.8.11.20 at the Duo's own 12.5 dp again. 27.b.8.11.24, on the
            // owner's word: the mark grows by half again, to 18.75 dp, inside the same seat —
            // and the cover's stack top in the table is struck against this size, so the
            // mark's top edge stands on the first row's top edge there. 27.b.8.11.29, on the
            // owner's strike, the whole stack grows 1.2 times; 27.b.8.11.30 restrikes it at
            // 1.1 times: the mark to 20.625 dp inside a 22 dp seat, the clock to 17.6 sp,
            // the ring to 45.1 dp — the column's top never moves (the table's [statusTopDy]
            // stands), so the stack grows downward only.
            // A change of mode is never a hard swap — the old mark fades and shrinks as the
            // new one grows in.
            Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(targetState = status.ringerMode, transitionSpec = { statusGlyphTransition(still) },
                    contentAlignment = Alignment.Center, label = "ringer mode") { mode -> // english-only
                    RingerModeIcon(mode, ink, Modifier.size(20.625.dp))
                }
            }
            Spacer(Modifier.height(3.3.dp))
            Text(now.format(timeFormatter), color = ink, fontSize = timeSize, fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFamily = FolioFonts.Rounded, fontFeatureSettings = "tnum"),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
            Spacer(Modifier.height(6.05.dp))
            DuoRing(status = status, wifiVisual = wifiVisual, cellularVisual = cellularVisual,
                ink = ink, onLight = onLight, batteryColor = batteryColor, still = still)
            // The island is handed the stack's ink: only the rail knows what the ink is on this
    // background, and the island's marks are tinted in it.
    island?.let { Spacer(Modifier.height(8.8.dp)); it(ink) }
        }
    }
}

/**
 * The ringer's mode, in One UI's own family as the owner struck it off his captures
 * (27.b.8.7.67): one speaker for all three — its body a rounded block at the left, its cone
 * flaring in a smooth bulge to a flat right edge — with two wide waves for sound, a bold
 * slash laid corner to corner for silent, and the same slash, ending at the cone, with the
 * vertical zigzag standing beside it for vibrate. The outlines are traced from the
 * captures' own silhouettes onto the 24-unit grid, so the three marks share one speaker,
 * one ink and one measure; their strokes keep the heavier weights 27.b.8.7.66 struck.
 */
@Composable
private fun RingerModeIcon(mode: Int, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.width / 24f
        val speaker = Path().apply {
            moveTo(3.5f * u, 8.75f * u)
            lineTo(7f * u, 8.7f * u)
            cubicTo(9.2f * u, 7.6f * u, 11.2f * u, 4.6f * u, 12.7f * u, 4.05f * u)
            quadraticTo(13.38f * u, 4.15f * u, 13.42f * u, 5.4f * u)
            lineTo(13.42f * u, 18.6f * u)
            quadraticTo(13.38f * u, 19.85f * u, 12.7f * u, 19.95f * u)
            cubicTo(11.2f * u, 19.4f * u, 9.2f * u, 16.4f * u, 7f * u, 15.3f * u)
            lineTo(3.5f * u, 15.25f * u)
            quadraticTo(2.6f * u, 15.05f * u, 2.6f * u, 14.1f * u)
            lineTo(2.6f * u, 9.9f * u)
            quadraticTo(2.6f * u, 8.95f * u, 3.5f * u, 8.75f * u)
            close()
        }
        when (mode) {
            android.media.AudioManager.RINGER_MODE_SILENT -> {
                drawPath(speaker, tint)
                drawLine(tint, Offset(2.4f * u, 3.8f * u), Offset(18.4f * u, 20.1f * u), strokeWidth = 2.5f * u, cap = StrokeCap.Round)
            }
            android.media.AudioManager.RINGER_MODE_VIBRATE -> {
                drawPath(speaker, tint)
                drawLine(tint, Offset(2.4f * u, 3.8f * u), Offset(14.2f * u, 19.9f * u), strokeWidth = 2.5f * u, cap = StrokeCap.Round)
                val zigzag = Path().apply {
                    moveTo(17.9f * u, 4f * u)
                    lineTo(15.9f * u, 7.6f * u)
                    lineTo(17.5f * u, 9.3f * u)
                    lineTo(15.8f * u, 12f * u)
                    lineTo(17.6f * u, 14.7f * u)
                    lineTo(15.8f * u, 17.3f * u)
                    lineTo(17.9f * u, 20f * u)
                }
                drawPath(zigzag, tint, style = Stroke(2.1f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            else -> {
                drawPath(speaker, tint)
                val c = Offset(13.2f * u, 12f * u)
                for (r in listOf(5.6f, 9.2f)) {
                    val rr = r * u
                    drawArc(tint, -56f, 112f, false, Offset(c.x - rr, c.y - rr), Size(rr * 2, rr * 2), style = Stroke(2.25f * u, cap = StrokeCap.Round))
                }
            }
        }
    }
}

/**
 * The Duo's ring: a 41 pt circle unbroken over the top, worn 1.1 times larger here (45.1 dp,
 * 27.b.8.11.30), where the percentage stands over the band in a halo of its own clearing, and broken at the bottom, where four dots ride the track
 * and read the cellular strength. The
 * battery fills it from the bottom break's left end, up the left half and down the right, so a
 * falling charge empties it from the right end; inside stands the connection — the control
 * centre's own Wi-Fi and cellular marks, or the airplane while Airplane Mode is on — in a box
 * at 62% of the circle. Charging wears no light of its own now (27.b.8.7.65): no comet rides
 * the fill and nothing swells — the fill stands in its plain colour, and the colour itself
 * says the charge. The slow breath under a tenth stands: it is a low battery's pulse, not a
 * charge effect, and it never runs on the cable.
 */
@Composable
private fun DuoRing(
    status: DeviceStatus,
    wifiVisual: WifiSignalVisual,
    cellularVisual: CellularSignalVisual,
    ink: Color,
    onLight: Boolean,
    batteryColor: Color,
    still: Boolean,
) {
    val look = RingLook.of(false, androidx.compose.ui.platform.LocalConfiguration.current.fontWeightAdjustment)
    fun faint(alpha: Float) = if (onLight) (alpha * 1.6f).coerceAtMost(.6f) else alpha
    val ring = duoRing()
    // The charge as the ring draws it: it glides to a new reading instead of jumping.
    val rawLevel = ((status.battery ?: 0).coerceIn(0, 100)) / 100f
    val level by animateFloatAsState(rawLevel,
        if (still) snap() else FolioMotion.spring<Float>(FolioMotion.Glide),
        label = "ring level") // english-only
    val arcColor by animateColorAsState(batteryColor,
        if (still) snap() else tween(FolioMotion.GAUGE_MS), label = "ring color") // english-only
    val breath = rememberRingBreath(status.charging, status.battery, still)
    val searching = !status.wifiConnected && cellularVisual !is CellularSignalVisual.Available && !status.airplane
    val sweep = if (searching && !still) rememberInfiniteTransition(label = "no connection") // english-only
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing)), label = "sweep") else null // english-only
    val showsDots = !status.airplane && cellularVisual is CellularSignalVisual.Available
    val litDots = (status.cellularLevel ?: 0).coerceIn(0, 4)
    // The connection the ring's centre carries, in the owner's order (27.b.8.7.66): the
    // airplane over everything while Airplane Mode is on — before, a rejoined Wi-Fi hid it —
    // then Wi-Fi, then the cellular mark, then the searching fan while there is no
    // connection at all.
    val glyph = when {
        status.airplane -> RingGlyph.Airplane
        wifiVisual is WifiSignalVisual.Connected -> RingGlyph.Wifi
        cellularVisual is CellularSignalVisual.Available -> RingGlyph.Cellular
        searching -> RingGlyph.Searching
        else -> RingGlyph.None
    }
    // The seat's figures carry their own halo now (27.b.8.11.27): each figure clears its
    // own path as it rolls, inside RollingNumber — a clearing struck once at the seat's
    // rest position stays behind while a figure slides, which is the dot the last build
    // wore inside the 9. The figures' own outline is struck from the platform's text path
    // (27.b.8.11.26): the layout's getPathForRange is the selection's bounds — a rectangle
    // — never the glyphs, which is the black box the last build wore on the device. The
    // platform's Paint, standing on the same face at the same size with the same tabular
    // figures, draws the glyphs themselves. Null until the faces are installed: then the
    // seat draws its figures with no halo rather than a rectangle's.
    val seatMarks = status.charging || status.powerSave
    // The ring's own layer (27.b.8.11.26): the empty graphicsLayer that stood here never
    // opened one — a layer only stands when a property asks for it — so the seat's Clear
    // cut straight through to the window and read black on the device. The saveLayer below
    // is the layer, struck by hand: the band and the seat draw into it, the seat's Clear
    // cuts the band inside it, and the layer then stands over the ground uncoloured.
    // The layer stands 6.05 dp past the ring box's top (27.b.8.11.27, restruck 1.1 times in
    // 27.b.8.11.30): the seat's figures hang 1.98 dp past that top, and the charging bolt's
    // halo 5.06 dp — the box alone cut both off at its edge — while the clock above ends
    // 4.0 dp higher still (its ink bottom 32.6 dp above the ring's centre), so the layer
    // never reaches the time.
    Box(Modifier.size(DUO_RING_DIAMETER).drawWithContent {
        drawIntoCanvas { canvas ->
            val layerTop = -6.05.dp.toPx()
            canvas.saveLayer(Rect(Offset(0f, layerTop), Size(size.width, size.height - layerTop)), Paint())
            drawContent()
            canvas.restore()
        }
    }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val strokePx = DUO_RING_STROKE_DP.dp.toPx() * (if (look === RingLook.STRONG) RingLook.GAUGE_SCALE else 1f)
            val radius = (w - strokePx) / 2f
            val center = Offset(w / 2, w / 2)
            val corner = Offset(center.x - radius, center.y - radius)
            val box = Size(radius * 2, radius * 2)
            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val track = ink.copy(alpha = faint(look.trackAlpha))
            drawArc(track, ring.leftStart, ring.side, false, corner, box, style = stroke)
            drawArc(track, ring.rightStart, ring.side, false, corner, box, style = stroke)
            if (status.battery != null) {
                val (left, right) = gaugeSweeps(level, ring.side)
                val breathAlpha = breath?.value ?: 1f
                // The fill runs from the break's left end around to its right: the left half
                // climbs from its start at the break up to the top, the right half descends
                // from the top to its own end — so as the charge falls the ring empties from
                // the right end first, never from the middle where the halves meet
                // (27.b.8.7.66; both halves were anchored at the top before, and the top
                // emptied first, which read as the middle going bare).
                if (left > 0f) drawArc(arcColor.copy(alpha = breathAlpha), ring.leftStart, left, false, corner, box, style = stroke)
                if (right > 0f) drawArc(arcColor.copy(alpha = breathAlpha), ring.rightStart, right, false, corner, box, style = stroke)
            }
            // Cellular strength as four dots on the track, in the break at the bottom.
            if (showsDots) {
                val dotRadius = 2.2.dp.toPx()
                for (i in 0 until 4) {
                    val angle = Math.toRadians(DUO_RING_DOT_ANGLES[i].toDouble())
                    drawCircle(ink.copy(alpha = if (i < litDots) 1f else faint(.28f)), dotRadius,
                        Offset(center.x + radius * kotlin.math.cos(angle).toFloat(), center.y + radius * kotlin.math.sin(angle).toFloat()))
                }
            }
        }
        // The mark itself, in its box at 62% of the circle: the control centre's own Wi-Fi
        // and cellular marks (27.b.8.7.66 — the hand-drawn fan and bars read as the other
        // platform's beside them), the airplane at the seat it always held, and the drawn
        // searching fan while there is no connection. A change of mark crossfades: the old
        // one shrinks away as the new one grows in, never a hard swap.
        AnimatedContent(targetState = glyph, transitionSpec = { statusGlyphTransition(still) },
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(DUO_RING_DIAMETER * DUO_RING_GLYPH_FRACTION), label = "ring glyph") { kind -> // english-only
            when (kind) {
                RingGlyph.Airplane -> Icon(Icons.Rounded.AirplanemodeActive, null, tint = ink,
                    modifier = Modifier.size(DUO_RING_DIAMETER * .38f))
                // The fan itself is narrower than its box (27.b.8.11.20, off the owner's
                // stills): the Duo's fan spans 18.1 pt where the box stands at 62% of the
                // circle (28.0 dp), so the mark takes its own measured width, centred on
                // the ring as it stood. The other marks keep the box.
                RingGlyph.Wifi -> Icon(Icons.Rounded.Wifi, null, tint = ink, modifier = Modifier.size(19.91.dp))
                RingGlyph.Cellular -> Icon(Icons.Rounded.SignalCellularAlt, null,
                    tint = ink.copy(alpha = if (litDots > 0) 1f else .3f), modifier = Modifier.fillMaxSize())
                RingGlyph.Searching -> Canvas(Modifier.fillMaxSize()) {
                    drawDuoSearchingFan(size.width, center, sweep?.value ?: -1f, ink, onLight)
                }
                RingGlyph.None -> Box(Modifier.fillMaxSize())
            }
        }
        // The seat over the ring's top (27.b.8.11.20, off the owner's clean stills): the
        // percentage stands there — digits alone, no % sign, at 13.2 sp semibold — where until
        // that restrike it stood in a row under the ring. While charging, a bolt stands in
        // its place (the mark 27.b.8.7.67 took away from beside the old row, restored where
        // the Duo wears it), and in Low Power Mode a battery-saver leaf stands there instead
        // — the battery's own order, charging over power save, the order its colour already
        // keeps. The bolt reads the stack's ink, as the Duo's does — its bolt is white
        // because its stack's foreground is white, not because the charge is green — while
        // the leaf keeps the battery's colour.
        //
        // The seat is struck off the Duo stills again in 27.b.8.11.25: the percentage's ink
        // centre stands 17.05 dp above the ring's centre, which lays the figures' top on the
        // band's own centreline (20.74 dp) — they hang from the band's crown into the ring —
        // and the marks' centre stands at 19.58 dp, a breath inside that centreline. (The
        // figures' box stands 0.88 dp further out than their ink: the ink rides that much
        // below its box's centre in the shipped face, the relation 27.b.8.11.24 measured, and
        // the rounded face keeps the same vertical measures.) All of it 1.1 times the Duo's
        // own measures in 27.b.8.11.30, the owner's strike. The band runs unbroken under
        // them all (see DUO_RING_TOP_GAP), so what keeps the figures readable is the halo:
        // the ring box stands in its own layer (the saveLayer at its head), and each figure
        // first clears the band in its own silhouette, fattened by the halo stroke, then
        // draws itself into the clearing — the hole shows the ground through the layer,
        // uncoloured, exactly as the Duo's figures cut the band, and it fits "1" and "100"
        // alike because it is struck from the figures' own glyphs. The marks clear their
        // own paths the same way, inside BatterySeatGlyph. (27.b.8.11.26: the last build's
        // halo cut a black box, not the figures — two faults, both struck here: the layout's
        // getPathForRange is the selection's bounds, a rectangle, never the glyphs, and the
        // empty graphicsLayer that stood at the ring's head never opened a layer, so the
        // Clear cut straight through to the window. The path now comes from the platform's
        // Paint over the same face, and the layer is a saveLayer. 27.b.8.11.27: the clearing
        // rides on each figure itself, inside RollingNumber — the figures roll when the
        // charge changes, and a clearing struck once at the seat's rest position stays
        // behind while a figure slides, thirteen dp of slide against a stroke that reaches
        // 2.64, which is the dot the last build wore inside the 9, a frame of the roll
        // caught still. A figure's clearing is struck from the same layout its Text draws
        // from, digit by digit, so it lands where the ink stands and travels with it.)
        Box(Modifier.align(Alignment.Center)
            .offset(y = if (seatMarks) (-19.58).dp else (-17.93).dp),
            contentAlignment = Alignment.Center) {
            when {
                status.charging -> BatterySeatGlyph(bolt = true, tint = ink)
                status.powerSave -> BatterySeatGlyph(bolt = false, tint = batteryColor)
                else -> RollingNumber(status.battery, batteryColor, 13.2.sp, still, FontWeight.SemiBold, lineHeight = 13.2.sp, halo = true)
            }
        }
    }
}

/**
 * The bolt's figure on its ten-by-twenty grid, struck off the owner's Duo still of the charging
 * stack (27.b.8.11.25, re-struck: the figure 27.b.8.11.24 laid read as a kite on the device —
 * its left point too low, its notch too shallow, the whole upper body one straight slant). The
 * still's own outline, read row by row: the tip high at the right (7.3 across), the right edge
 * falling to a step at two-fifths of the height, the step running out to the figure's widest
 * point, its right corner (10 across, 8.8 down); the step's underside falling to the tail's
 * right edge (7.7, 12.6) and the long slant to the tail's point (3.1, 20); the notch cut back
 * to (4.2, 12.4), and the underside running out to the left point at the figure's very edge,
 * a breath past halfway down (0, 10.6) — from where the long top edge climbs back to the tip.
 */
/**
 * Fills the counter holes of a glyph outline with Clear (27.b.8.11.27): a "0", "6", "8" or
 * "9" carries its bowl as a contour inside its outline, and neither the fill — the winding
 * leaves the bowl a hole — nor the halo stroke, which reaches only 2.64 dp in from the outline,
 * clears a bowl wider than that. Each contour whose bounds sit inside another's is a bowl;
 * it is filled out of its own sampled outline, so the band can never show through a digit's
 * middle whatever the figure reads. The stroke still covers the bowl's rim, where the
 * sampled polygon's chords fall a hair inside the true curve.
 */
private fun DrawScope.clearGlyphHoles(androidPath: android.graphics.Path) {
    val measure = android.graphics.PathMeasure(androidPath, false)
    val contours = mutableListOf<Pair<android.graphics.RectF, android.graphics.Path>>()
    do {
        val length = measure.length
        if (length > 0f) {
            val poly = android.graphics.Path()
            val pos = FloatArray(2); val tan = FloatArray(2)
            var d = 0f
            var first = true
            while (d < length) {
                measure.getPosTan(d, pos, tan)
                if (first) { poly.moveTo(pos[0], pos[1]); first = false } else poly.lineTo(pos[0], pos[1])
                d += 1f
            }
            measure.getPosTan(0f, pos, tan)
            poly.lineTo(pos[0], pos[1])
            poly.close()
            val bounds = android.graphics.RectF()
            poly.computeBounds(bounds, true)
            contours += bounds to poly
        }
    } while (measure.nextContour())
    for ((bounds, poly) in contours) {
        val isHole = contours.any { (other, _) -> other !== bounds && other.contains(bounds) }
        if (isHole) drawPath(poly.asComposePath(), Color.Black, blendMode = BlendMode.Clear)
    }
}

/**
 * The notifications' own marks under the ring (27.b.8.11.27): the small icons of the apps
 * with something in the shade, two across, tinted in the stack's ink the way the status bar
 * tints its own — the marks are white templates — four at most, and a "+N" cell in the
 * fourth place when more than four apps have something. A tap anywhere on the 2-by-2
 * block opens the phone's Notification Center; the marks themselves open nothing.
 * Nothing shows when the shade is empty, and nothing taps then either. The population is
 * the badge's own (see [IslandListenerService.currentNotifications]) with the running
 * kind cut out (27.b.8.11.30): an ongoing one — charging, a call, a download, media
 * playing in the background — is not an app's alert, and neither is a media or system
 * notice, so the charging bolt and the music play mark the owner saw never reach the
 * grid. The cut is here, in the grid, not in the listener's shared filter: an ongoing
 * one still draws its badge dot, so the badges keep reading the list whole.
 */
@Composable
internal fun NotificationIconGrid(items: List<NotificationItem>, ink: Color, onOpen: () -> Unit) {
    // App alerts only: ongoing, media and system notices never reach the grid (see the
    // doc above). The distinct apps are counted after the cut, so a running app's icon
    // never takes a cell from an app with a real alert.
    val apps = remember(items) {
        items.filter { !it.ongoing && it.category != android.app.Notification.CATEGORY_TRANSPORT &&
            it.category != android.app.Notification.CATEGORY_SYSTEM }.distinctBy { it.packageName }
    }
    if (apps.isEmpty()) return
    val cell = 19.8.dp
    val gap = 6.6.dp
    val shown = if (apps.size > 4) apps.take(3) else apps.take(4)
    val overflow = apps.size - shown.size
    val cells: List<@Composable () -> Unit> = buildList {
        shown.forEach { item -> add { NotificationAppMark(item, ink) } }
        if (overflow > 0) add {
            Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
                Text("+$overflow", color = ink, fontSize = if (overflow < 10) 13.2.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold, fontFamily = FolioFonts.Rounded,
                    textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        while (size < 4) add { Spacer(Modifier.size(cell)) }
    }
    // The tap is the whole 2-by-2 block, filled or not, so a lone icon is as easy to hit
    // as four: the blank cells are spacers, but the clickable rides on the column, which
    // stands at the block's full size whatever the cells hold.
    Column(Modifier.size(cell * 2 + gap).clickable(onClickLabel = stringResource(R.string.notifications_title), role = Role.Button, onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(gap)) {
        cells.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                row.forEach { it() }
            }
        }
    }
}

/** One app's small icon, tinted in the stack's ink; a blank 19.8 dp cell while it loads, or when the notification carries no icon. */
@Composable
private fun NotificationAppMark(item: NotificationItem, ink: Color) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, item.smallIcon) {
        value = withContext(Dispatchers.IO) {
            runCatching { item.smallIcon?.loadDrawable(context)?.toBitmap(53, 53)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(Modifier.size(19.8.dp), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, contentDescription = null, colorFilter = ColorFilter.tint(ink), modifier = Modifier.fillMaxSize()) }
    }
}

private fun duoBoltPath(ux: Float, uy: Float): Path = Path().apply {
    moveTo(7.3f * ux, 0f)
    lineTo(4.6f * ux, 8.2f * uy)
    lineTo(10f * ux, 8.8f * uy)
    lineTo(7.7f * ux, 12.6f * uy)
    lineTo(3.1f * ux, 20f * uy)
    lineTo(4.2f * ux, 12.4f * uy)
    lineTo(0f, 10.6f * uy)
    close()
}

/** The battery-saver leaf's blade on the same grid: its outline, which its vein then crosses. */
private fun duoLeafBladePath(ux: Float, uy: Float): Path = Path().apply {
    moveTo(1f * ux, 19f * uy)
    cubicTo(.5f * ux, 9f * uy, 3.5f * ux, 3f * uy, 9f * ux, 1f * uy)
    cubicTo(9.5f * ux, 11f * uy, 6.5f * ux, 17f * uy, 1f * ux, 19f * uy)
    close()
}

/**
 * The mark that stands in the percentage's seat while the battery is not simply standing
 * (27.b.8.11.20): the bolt while charging, the battery-saver leaf in Low Power Mode, at the
 * seat's measured 7.15 by 10.78 dp (the Duo's 6.5 by 9.8 at the stack's 1.1 times, 27.b.8.11.30),
 * traced on the bolt's own ten-by-twenty grid — the flash mark's figure for the one, a blade
 * and its vein for the other. Each mark first clears its own halo in the band, the percentage's
 * treatment (27.b.8.11.25, see the seat in [DuoRing]): the silhouette and its fattened outline
 * struck out of the ring's layer before the mark itself is drawn into the clearing.
 */
@Composable
private fun BatterySeatGlyph(bolt: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 7.15.dp, height = 10.78.dp)) {
        val ux = size.width / 10f
        val uy = size.height / 20f
        fun halo(path: Path) {
            drawPath(path, Color.Black, blendMode = BlendMode.Clear)
            drawPath(path, Color.Black, style = Stroke(width = DUO_SEAT_HALO_DP.dp.toPx(),
                cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
        }
        if (bolt) {
            val figure = duoBoltPath(ux, uy)
            halo(figure)
            drawPath(figure, tint)
        } else {
            val blade = duoLeafBladePath(ux, uy)
            halo(blade)
            drawPath(blade, tint, style = Stroke(1.4f * ux, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(tint, Offset(2.2f * ux, 16.8f * uy), Offset(7.2f * ux, 4.2f * uy),
                strokeWidth = 1.2f * ux, cap = StrokeCap.Round)
        }
    }
}

/** The connection mark the ring's centre carries; a change of mark crossfades (27.b.8.7.66). */
private enum class RingGlyph { Wifi, Cellular, Airplane, Searching, None }

/**
 * A status mark's change (27.b.8.7.66): never a hard swap — the old mark fades and shrinks
 * away as the new one fades and grows into its place, briefly and softly. A plain crossfade
 * at once when motion is reduced.
 */
private fun statusGlyphTransition(still: Boolean): ContentTransform =
    if (still) fadeIn(snap()) togetherWith fadeOut(snap())
    else (fadeIn(tween(160)) + scaleIn(initialScale = .72f, animationSpec = tween(160))) togetherWith
        (fadeOut(tween(110)) + scaleOut(targetScale = .72f, animationSpec = tween(110)))

/** The battery's state colours, in the system's own values: charging green, Low Power Mode orange, low red. */
private val BatteryCharging = FolioColors.GreenLight
/** Low Power Mode's orange, the system's own (#FF9500): one value on either ground. */
private val BatteryPowerSave = Color(0xFFFF9500)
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
private val BatteryLow = FolioColors.RedLight
/** The state colours stand in both appearances: the system's own values read on either ground. */
private val BatteryChargingOnLight = FolioColors.GreenLight
private val BatteryLowOnLight = FolioColors.RedLight

/** No connection: the fan's arcs light one after another, like it's looking; with a slash when still ([phase] < 0). */
private fun DrawScope.drawDuoSearchingFan(box: Float, center: Offset, phase: Float, ink: Color, onLight: Boolean) {
    val apex = Offset(center.x, center.y + box * .22f)
    for ((i, fraction) in listOf(.16f, .293f, .445f).withIndex()) {
        val r = box * fraction
        val lit = if (phase < 0f) 0f else (1f - kotlin.math.abs(phase * 4f - (i + 1))).coerceIn(0f, 1f)
        drawArc(ink.copy(alpha = (if (onLight) .36f else .22f) + .5f * lit), 225f, 90f, false,
            Offset(apex.x - r, apex.y - r), Size(r * 2, r * 2), style = Stroke(box * .088f, cap = StrokeCap.Round))
    }
    drawCircle(ink.copy(alpha = .3f), box * .05f, apex)
    if (phase < 0f) drawLine(ink.copy(alpha = .7f), Offset(apex.x - box * .27f, apex.y - box * .44f), Offset(apex.x + box * .27f, apex.y + box * .03f), box * .08f, StrokeCap.Round)
}

/**
 * One figure's own halo (27.b.8.11.27): the figure clears the band in its own silhouette —
 * the fill, then the halo stroke fattening it, then the bowls of 0, 6, 8 and 9 filled out
 * of their own outlines — before it draws itself into the clearing, all in the figure's
 * own draw, so the clearing travels with the figure while it rolls. The path is struck
 * from the same layout the Text draws from (its own measurement, its own baseline), so it
 * lands where the ink stands. It cuts the ring box's own layer (the saveLayer at the
 * ring's head), never the window: a Clear outside that layer would read black.
 */
@Composable
private fun seatDigitHalo(digit: String, measurer: androidx.compose.ui.text.TextMeasurer,
    paint: android.graphics.Paint, style: TextStyle): Modifier {
    val androidPath = remember(digit, style, paint) {
        val layout = measurer.measure(digit, style)
        android.graphics.Path().also { paint.getTextPath(digit, 0, digit.length, 0f, layout.firstBaseline, it) }
    }
    return Modifier.drawWithContent {
        val figures = androidPath.asComposePath()
        drawPath(figures, Color.Black, style = Stroke(width = DUO_SEAT_HALO_DP.dp.toPx(),
            cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
        drawPath(figures, Color.Black, blendMode = BlendMode.Clear)
        // The bowls are holes the fill never clears: the stroke alone leaves their centres
        // standing when the hole is wider than the stroke reaches. Each hole is filled out
        // of its own outline below.
        clearGlyphHoles(androidPath)
        drawContent()
    }
}

/**
 * The ring's number, with each digit rolling on its own: only the digits that changed move, upward when the charge rises and
 * downward when it falls, clipped to the number's own box. Stands still when motion is reduced.
 *
 * The face is the rounded one (27.b.8.11.25): the owner's Duo stills, set against renders of the two faces,
 * read rounded in the stack's figures — the 7's corner and the 4's apex rounded off, the 0 plump, every
 * terminal soft — where the plain face the rest of the app wears reads angular beside them. The stack's
 * clock wears the same face for the same reason (see [FolioFonts.Rounded]).
 */
@Composable
private fun RollingNumber(value: Int?, color: Color, fontSize: androidx.compose.ui.unit.TextUnit, still: Boolean, weight: FontWeight = FontWeight.SemiBold,
    lineHeight: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified, halo: Boolean = false) {
    val textStyle = TextStyle(fontFamily = FolioFonts.Rounded, fontFeatureSettings = "tnum", lineHeight = lineHeight)
    // The halo, when the seat asks for it (27.b.8.11.27): each figure clears its own path
    // before it draws itself, struck from the same style its Text draws from, so the
    // clearing lands where the ink stands — and it rides the figure's own draw, so it
    // travels with it while it rolls. The paint stands on the same face at the same size
    // with the same tabular figures; null until the faces are installed, and then the
    // figures draw with no halo rather than a rectangle's. The row is drawn twice when the
    // halo is on (27.b.8.11.29, see below): the clearing pass, then the ink pass over it.
    val haloMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val haloDensity = LocalDensity.current
    val haloTypeface = if (halo) FolioFonts.roundedTypeface(weight) else null
    val haloPaint = remember(haloTypeface, fontSize, haloDensity) {
        haloTypeface?.let {
            android.graphics.Paint().apply {
                typeface = it
                textSize = with(haloDensity) { fontSize.toPx() }
                fontFeatureSettings = "tnum"
                isAntiAlias = true
            }
        }
    }
    val haloStyle = TextStyle(fontFamily = FolioFonts.Rounded, fontSize = fontSize, fontWeight = weight,
        fontFeatureSettings = "tnum", lineHeight = lineHeight)
    if (value == null) {
        Text("—", color = color, fontSize = fontSize, fontWeight = weight, style = textStyle, maxLines = 1, softWrap = false,
            modifier = if (halo && haloPaint != null) seatDigitHalo("—", haloMeasurer, haloPaint, haloStyle) else Modifier)
        return
    }
    var previous by remember { mutableIntStateOf(value) }
    val rising = value >= previous
    SideEffect { previous = value }
    val text = value.toString()
    // One row of figures, as a function of whether it clears its own halo: the seat draws
    // the row twice (see below), so the row is struck once here and called for both passes.
    @Composable
    fun digitRow(withHalo: Boolean) {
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
                        Text(d.toString(), color = color, fontSize = fontSize, fontWeight = weight, style = textStyle, maxLines = 1, softWrap = false,
                            modifier = if (withHalo && haloPaint != null) seatDigitHalo(d.toString(), haloMeasurer, haloPaint, haloStyle) else Modifier)
                    }
                }
            }
        }
    }
    // Digits always read left to right, even in a right-to-left layout.
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
        if (halo && haloPaint != null) {
            // The seat's two passes (27.b.8.11.29): the clearing pass first, the ink pass on
            // top. Each figure clears its own path as it rolls, so the clearing travels with
            // it — but a later figure's clearing is drawn after its neighbour's ink, and where
            // the two fattened halos overlap it eats the neighbour (the 8 eating the 9 on the
            // device). The ink pass redraws every figure over the clearings, so the band stays
            // cut and no figure loses ink to its neighbour. Both passes share the one rising
            // state and the one transition, so they roll together.
            Box {
                digitRow(withHalo = true)
                digitRow(withHalo = false)
            }
        } else {
            digitRow(withHalo = false)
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
 * The ring's one slow loop, as a state to be read while drawing (so nothing recomposes each frame): a breath
 * under 10% unplugged, one slow fade about three seconds a cycle. Null when it isn't running or motion is
 * reduced. The drift the charge used to ride is gone with the comet (27.b.8.7.65): charging draws plain now.
 */
@Composable
private fun rememberRingBreath(charging: Boolean, level: Int?, still: Boolean): State<Float>? =
    if (!charging && (level ?: 100) < 10 && !still) rememberInfiniteTransition(label = "low breath")
        .animateFloat(.5f, 1f, infiniteRepeatable(tween(1_600, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "breath") else null // english-only

