package com.mccal.folio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter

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
 */
internal fun BackdropEffectScope.folioGlassEffects(blurDp: Float = GlassLab.BAKED_BLUR_DP,
    bandDp: Float = GlassLab.BAKED_BAND_DP, strengthDp: Float = GlassLab.BAKED_STRENGTH_DP) {
    vibrancy()
    blur(blurDp.dp.toPx())
    // The refraction runs in a runtime shader (API 33+); without one the frosted glass above is the fallback.
    if (isRuntimeShaderSupported()) lens(bandDp.dp.toPx(), strengthDp.dp.toPx(), depthEffect = false, chromaticAberration = false)
}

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

/**
 * The edge the Duo's glass wears, drawn on the glass itself (27.b.8.7.3; light retuned in 27.b.8.7.5),
 * clipped to the element's own silhouette so nothing of it can ever stand outside the shape: a dark line
 * seated on the boundary — about three fifths of a point of it inside, at .30 of black (.28 on the rail)
 * since 8.7.8, aimed at the measured dip core of −40 to −45% on a bright ground — and, over
 * it on the top and bottom edges, the bright band's light spreading inward on the measured stop curves of
 * [folioEdgeGlow]: asymmetric, the top weaker and shorter than the bottom.
 *
 * The rail's ends are not the bar's edges, though (the rim spec's rail re-measure): the long sides take the
 * dark line alone, and each short end takes an edge glow seated on the boundary itself — the elliptical
 * pools of 8.7.3, centred two and a half points in, read as dots on the device and are gone in 8.7.5.
 * [rail] asks for that cut; the bottom bar keeps the straight top-and-bottom glow.
 *
 * Since 27.b.8.7.12 the glows are stroked along the edge's own path rather than laid as straight bands
 * (see [folioEdgeGlowPath]): on the plain surfaces the light eases down the Duo's measured decay as it
 * rides a corner arc, and on the rail's ends it holds the flat run the Duo's cap light keeps. A surface
 * whose outline is a free path has no edge to follow and keeps the straight band of [folioEdgeGlow].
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
     *  box, 27.b.8.7.9): the box's bottom glow follows it through [folioBoxBottomGlowAlpha]. Null —
     *  every other caller, and a box with no ground in hand — keeps 27.b.8.7.8's fixed .14. */
    boxGlowLuma: Float? = null): Modifier {
    return drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = when (outline) {
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
            is Outline.Generic -> outline.path
        }
        clipPath(path) {
            // The dark line, centred on the boundary so the clip keeps its inside half: three quarters of
            // a point of it, the stroke a point and a quarter wide. The .30 alpha is provisional in
            // 27.b.8.7.8: 8.7.3's .38 rendered a −70% dip against the −40 to −45% target, so the alpha
            // does not interpolate linearly to the dip, and this step from .24 is to be confirmed by
            // re-measuring the dip core on the next same-ground capture before it is treated as final.
            drawPath(path, Color.Black, alpha = if (rail) .28f else .30f, style = Stroke(width = 1.25.dp.toPx()))
            if (rail) {
                // 27.b.8.7.5 (rim spec 9.1, main plan): the elliptical apex pools are gone. Each short end
                // takes the box's edge glow instead, seated on the boundary itself (no 2.5 dp inset), so
                // the silhouette's own arc makes the horizontal falloff the Duo shows (about 31 pt wide,
                // gone by about 21 pt either side). Top: alpha .13 over 6.5 dp on the box-top stop curve.
                // Bottom: alpha .17 over 8 dp on a ^1.9 falloff. The kyant rim highlight still lays its
                // spike over this; the two together must not pass the Duo core's +74 over the interior.
                // 27.b.8.7.12 (rim spec §14): the ends are stroked along the cap's own path now, on the
                // rail's own flat taper — the Duo's rail light holds between .85 and the whole of its
                // apex strength all the way around the cap, where the straight band's light died a
                // fifth of the way around it. The knobs and the curves off the boundary stand exactly
                // as 9.1 struck them; a free-path outline has no cap to follow and keeps the band.
                if (outline is Outline.Generic) {
                    folioEdgeGlow(alpha0 = .13f, lengthDp = 6.5f, stops = FOLIO_GLOW_TOP_STOPS)
                    folioEdgeGlowBottom(alpha0 = .17f, lengthDp = 8f, fractions = FOLIO_GLOW_RAIL_BOTTOM_FRACTIONS)
                } else {
                    folioEdgeGlowPath(top = true, outline = outline, alpha0 = .13f, stops = FOLIO_GLOW_RAIL_TOP_STOPS, railCap = true)
                    folioEdgeGlowPath(top = false, outline = outline, alpha0 = .17f, stops = FOLIO_GLOW_RAIL_BOTTOM_STOPS, railCap = true)
                }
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
                // 27.b.8.7.12 (rim spec §12–§13): the glow is stroked along the edge's own path, as
                // 27.b.8.7.10 first laid it, but tapered along the corner arcs now — full strength on
                // the straight run, easing down the Duo's measured decay (.76 at 17 dp of arc, .45
                // at 30) around the turn, where the untapered path read about twice that curve in
                // screen space and every box wore a bright cap. The curves off the boundary, the
                // knobs and the box's ground-reading stand exactly as they were; only how far the
                // light rides around the corner changes. A free-path outline keeps the straight band.
                val bottomGlowAlpha = if (box) boxGlowLuma?.let { folioBoxBottomGlowAlpha(it) } ?: .14f else .09f
                if (outline is Outline.Generic) {
                    folioEdgeGlow(alpha0 = .14f, lengthDp = 7f, stops = FOLIO_GLOW_TOP_STOPS)
                    folioEdgeGlowBottom(alpha0 = bottomGlowAlpha, lengthDp = 9.5f, fractions = FOLIO_GLOW_BOTTOM_FRACTIONS)
                } else {
                    folioEdgeGlowPath(top = true, outline = outline, alpha0 = .14f, stops = FOLIO_GLOW_TOP_STOPS, railCap = false)
                    folioEdgeGlowPath(top = false, outline = outline, alpha0 = bottomGlowAlpha, stops = FOLIO_GLOW_BOTTOM_STOPS, railCap = false)
                }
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

/** The rail's bottom end (rim spec 9.1) in gradient fractions: the alpha ratio is the fraction ^1.9. */
private val FOLIO_GLOW_RAIL_BOTTOM_FRACTIONS: List<Pair<Float, Float>> =
    (0..8).map { k -> (k / 8f) to Math.pow(k / 8.0, 1.9).toFloat() }

/** [FOLIO_GLOW_BOTTOM_FRACTIONS] read the other way, as (dp from the edge, ratio) over its 9.5 dp
 *  length — the form the path-following glow ([folioEdgeGlowPath]) takes its curve in. */
private val FOLIO_GLOW_BOTTOM_STOPS: List<Pair<Float, Float>> =
    FOLIO_GLOW_BOTTOM_FRACTIONS.map { (f, r) -> (1f - f) * 9.5f to r }

/** The rail's top end (rim spec 9.1) in the path glow's (dp from the edge, ratio) form: the shared
 *  top curve cut at the rail's own 6.5 dp length, its last stop pinned to nothing there, exactly as
 *  the straight band it replaces cut it in [folioEdgeGlow]. */
private val FOLIO_GLOW_RAIL_TOP_STOPS: List<Pair<Float, Float>> =
    FOLIO_GLOW_TOP_STOPS.filter { it.first < 6.5f } + (6.5f to 0f)

/** The rail's bottom end (rim spec 9.1) in the path glow's form: [FOLIO_GLOW_RAIL_BOTTOM_FRACTIONS]
 *  read as (dp from the edge, ratio) over its 8 dp length. */
private val FOLIO_GLOW_RAIL_BOTTOM_STOPS: List<Pair<Float, Float>> =
    FOLIO_GLOW_RAIL_BOTTOM_FRACTIONS.map { (f, r) -> (1f - f) * 8f to r }

/**
 * How the glow's strength fades as it rides a corner arc (27.b.8.7.12, rim spec §12): the fraction
 * of the straight run's light standing at arc distance s (dp from the tangent point), read off the
 * Duo's boxes — the whole of it at the tangent, .76 at 17 dp of arc, .64 at 19.5, .45 at 29.5, and
 * a held tail past the measured run, the captures' arc ending near 35 dp. 27.b.8.7.10 laid the
 * path glow at full strength all the way around and the turned band read about twice this curve in
 * screen space, three times in single columns (§13); this taper is what the path returns with.
 * The straight run itself always takes the whole of the light: the taper is reckoned from the
 * tangent point, never from the edge's middle.
 */
internal val FOLIO_GLOW_ARC_TAPER_STOPS = listOf(
    0f to 1f, 6f to .95f, 10f to .88f, 14.5f to .76f, 19.5f to .64f,
    24.5f to .56f, 29.5f to .45f, 38f to .40f,
)

/**
 * The rail cap's own taper (27.b.8.7.12, rim spec §14): the Duo's rail light does not decay around
 * its cap the way a box's light decays around its corner — it holds between .85 and the whole of
 * its apex strength all the way around the arc and past it, to 40 dp and beyond. s here is the
 * distance from the cap's apex along the outline. This table is the rail's alone and is never
 * shared with the boxes: their decay laid on the rail would over-fade it, and this flat run laid
 * on a box would rebuild 27.b.8.7.10's caps.
 */
internal val FOLIO_GLOW_RAIL_TAPER_STOPS = listOf(
    0f to 1f, 13f to .97f, 25f to .92f, 40f to .87f,
)

/** Where a turning glow is re-struck along its arc: the taper is laid in runs between these arc
 *  distances (dp), each run at the taper's value in its middle — the boxes' runs over their decay,
 *  the rail's over its flat hold. */
private val GLOW_ARC_TAPER_RUNS = listOf(10f, 20f, 30f)
private val GLOW_RAIL_TAPER_RUNS = listOf(13f, 25f, 40f)

/** A taper table's value at arc distance [sDp]: interpolated between its stops, held at its ends. Pure. */
internal fun glowTaperAt(stops: List<Pair<Float, Float>>, sDp: Float): Float {
    if (stops.isEmpty()) return 1f
    val s = maxOf(0f, sDp)
    if (s <= stops.first().first) return stops.first().second
    for (k in 1 until stops.size) {
        val (s1, v1) = stops[k]
        if (s <= s1) {
            val (s0, v0) = stops[k - 1]
            return if (s1 > s0) v0 + (v1 - v0) * ((s - s0) / (s1 - s0)) else v1
        }
    }
    return stops.last().second
}

/**
 * One top edge's inward glow (27.b.8.7.5), drawn inside the caller's silhouette clip: a white Plus
 * band seated on the edge itself, easing through [stops] (dp from the edge, fraction of [alpha0])
 * and gone by [lengthDp]. Stops past the length are dropped and the last stop is pinned to the
 * length, so the rail's shorter top glow reuses the box's top curve shape.
 */
private fun DrawScope.folioEdgeGlow(alpha0: Float, lengthDp: Float, stops: List<Pair<Float, Float>>) {
    if (alpha0 <= 0f) return
    val length = lengthDp.dp.toPx()
    val within = stops.filter { it.first < lengthDp }
    val fractions = (within + (lengthDp to 0f)).map { (d, r) ->
        (d / lengthDp) to Color.White.copy(alpha = alpha0 * r)
    }
    drawGlowBand(top = true, length, normalizeGlowStops(fractions))
}

/**
 * One bottom edge's inward glow, the mirror image of [folioEdgeGlow] in position only: its stops
 * arrive as gradient fractions ([FOLIO_GLOW_BOTTOM_FRACTIONS]), 0 at the band's inner end and 1 at
 * the edge, and are used as they stand — no mirroring arithmetic at draw time (27.b.8.7.6).
 */
private fun DrawScope.folioEdgeGlowBottom(alpha0: Float, lengthDp: Float, fractions: List<Pair<Float, Float>>) {
    if (alpha0 <= 0f) return
    val length = lengthDp.dp.toPx()
    val stops = fractions.map { (f, r) -> f to Color.White.copy(alpha = alpha0 * r) }
    drawGlowBand(top = false, length, normalizeGlowStops(stops))
}

/** The glow band itself, shared by both edges: a Plus rect of [length] seated on the chosen edge. */
private fun DrawScope.drawGlowBand(top: Boolean, length: Float, stops: Array<Pair<Float, Color>>) {
    if (top) {
        drawRect(Brush.verticalGradient(colorStops = stops, startY = 0f, endY = length),
            topLeft = Offset.Zero, size = Size(size.width, length), blendMode = BlendMode.Plus)
    } else {
        drawRect(Brush.verticalGradient(colorStops = stops, startY = size.height - length, endY = size.height),
            topLeft = Offset(0f, size.height - length), size = Size(size.width, length), blendMode = BlendMode.Plus)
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

/**
 * The stroke steps that lay a measured glow curve along an edge's path (27.b.8.7.10, held again in
 * 27.b.8.7.12): [stops] are (dp from the edge, fraction of [alpha0] standing there), the measured
 * curve as [FOLIO_GLOW_TOP_STOPS] and [FOLIO_GLOW_BOTTOM_STOPS] hold it, and what comes back is
 * (reach in dp, alpha to lay) per stroke — a stroke centred on the edge's path at twice its reach
 * wide, clipped by the caller's silhouette to its inside half, so a point at distance d from the
 * boundary is covered by exactly the strokes whose reach passes d, and their alphas sum to the
 * curve's own value at the inner edge of the step d stands in. The steps are the table's own
 * distances, nine or ten of them: thinning them toward fewer, wider steps moved the measured
 * curve's tail and reach, and more strokes only smooth the stair the steps approximate. Pure, so
 * the unit tests can hold it.
 */
internal fun glowStrokeSteps(alpha0: Float, stops: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
    if (alpha0 <= 0f) return emptyList()
    val cleaned = stops.filter { it.first.isFinite() && it.second.isFinite() }
        .map { maxOf(0f, it.first) to it.second.coerceIn(0f, 1f) }
        .sortedBy { it.first }
    if (cleaned.isEmpty()) return emptyList()
    val table = ArrayList<Pair<Float, Float>>(cleaned.size + 1)
    for (stop in cleaned) {
        if (table.isNotEmpty() && table[table.lastIndex].first == stop.first) table[table.lastIndex] = stop
        else table.add(stop)
    }
    if (table.first().first > 0f) table.add(0, 0f to table.first().second)
    val steps = ArrayList<Pair<Float, Float>>(table.size)
    for (k in 1 until table.size) {
        val increment = alpha0 * (table[k - 1].second - table[k].second)
        if (increment > 0f && table[k].first > 0f) steps.add(table[k].first to increment)
    }
    return steps
}

/**
 * One edge's inward glow laid along the edge's own path (27.b.8.7.10's strokes, 27.b.8.7.12's
 * taper), inside the caller's silhouette clip: strokes of the path itself, each twice its reach
 * wide and centred on the boundary, so the clip keeps the inside half and the band's reach off the
 * boundary is the measured curve's own. What the taper changes is only how the strength travels
 * along the edge. On a plain surface ([railCap] false) it is reckoned from the corner's tangent
 * point on [FOLIO_GLOW_ARC_TAPER_STOPS]: the straight run takes the whole of the light and each arc
 * eases down the Duo's decay as it turns. On the rail's end ([railCap] true) it is reckoned from
 * the cap's apex on [FOLIO_GLOW_RAIL_TAPER_STOPS], the flat hold the Duo's rail light keeps around
 * its cap. At the reckoning point itself (s = 0) the strokes sum to exactly the stop table's own
 * values, so the straight run and the apex stand precisely as the straight band laid them.
 */
private fun DrawScope.folioEdgeGlowPath(top: Boolean, outline: Outline, alpha0: Float, stops: List<Pair<Float, Float>>, railCap: Boolean) {
    if (alpha0 <= 0f) return
    val pieces = edgeGlowPieces(outline, top) ?: return
    val steps = glowStrokeSteps(alpha0, stops)
    if (steps.isEmpty()) return
    val taperStops = if (railCap) FOLIO_GLOW_RAIL_TAPER_STOPS else FOLIO_GLOW_ARC_TAPER_STOPS
    val runEdges = if (railCap) GLOW_RAIL_TAPER_RUNS else GLOW_ARC_TAPER_RUNS
    val nearLen = pieces.nearArc?.let { glowPathLengthDp(it) } ?: 0f
    val straightLen = glowPathLengthDp(pieces.straight)
    val farLen = pieces.farArc?.let { glowPathLengthDp(it) } ?: 0f
    // The near arc runs from its foot up to the tangent point, so its taper distance counts back
    // from its own length; the far arc runs from its tangent point down, so its distance is its own.
    pieces.nearArc?.let { arc ->
        val splits = runEdges.mapNotNull { e ->
            val u = if (railCap) straightLen / 2f + nearLen - e else nearLen - e
            u.takeIf { it > 0f && it < nearLen }
        }
        strokeGlowRuns(arc, steps, splits) { u ->
            glowTaperAt(taperStops, if (railCap) straightLen / 2f + nearLen - u else nearLen - u)
        }
    }
    run {
        val splits = if (railCap) runEdges.flatMap { e ->
            listOf(straightLen / 2f - e, straightLen / 2f + e)
        }.filter { it > 0f && it < straightLen } else emptyList()
        strokeGlowRuns(pieces.straight, steps, splits) { u ->
            if (railCap) glowTaperAt(taperStops, Math.abs(u - straightLen / 2f)) else 1f
        }
    }
    pieces.farArc?.let { arc ->
        val splits = runEdges.mapNotNull { e ->
            val u = if (railCap) e - straightLen / 2f else e
            u.takeIf { it > 0f && it < farLen }
        }
        strokeGlowRuns(arc, steps, splits) { u ->
            glowTaperAt(taperStops, if (railCap) straightLen / 2f + u else u)
        }
    }
}

/** [path]'s length in dp, in this scope's density. */
private fun DrawScope.glowPathLengthDp(path: Path): Float {
    val measure = PathMeasure()
    measure.setPath(path, false)
    return measure.length / density
}

/**
 * Lays [steps] along one piece of an edge's path, re-struck at [splitsDp] (dp along the piece):
 * each run between two splits is stroked at the steps' alphas scaled by [factorAt] at the run's
 * middle, so the light's strength travels along the piece as the taper says while its reach off
 * the boundary never changes. Runs too short to hold a stroke are skipped.
 */
private fun DrawScope.strokeGlowRuns(path: Path, steps: List<Pair<Float, Float>>, splitsDp: List<Float>, factorAt: (Float) -> Float) {
    val measure = PathMeasure()
    measure.setPath(path, false)
    val lengthPx = measure.length
    if (lengthPx <= 0f) return
    val lengthDp = lengthPx / density
    val bounds = (listOf(0f) + splitsDp + listOf(lengthDp))
        .filter { it.isFinite() }.map { it.coerceIn(0f, lengthDp) }.distinct().sorted()
    for (k in 1 until bounds.size) {
        val from = bounds[k - 1]
        val to = bounds[k]
        if (to - from < .25f) continue
        val factor = factorAt((from + to) / 2f)
        if (factor <= 0f) continue
        val segment = Path()
        if (!measure.getSegment(from * density, to * density, segment, true)) continue
        for ((reachDp, alpha) in steps) {
            drawPath(segment, Color.White, alpha = alpha * factor,
                style = Stroke(width = (2f * reachDp).dp.toPx()), blendMode = BlendMode.Plus)
        }
    }
}

/** One horizontal edge of an outline in three pieces, in path order: the near arc (its foot to the
 *  tangent point), the straight run, and the far arc (its tangent point to its foot). */
private class EdgeGlowPieces(val nearArc: Path?, val straight: Path, val farArc: Path?)

/**
 * The pieces of one horizontal edge of [outline] — the straight run and the corner arc at each end
 * of it, which is the run the edge's glow has to follow. A rectangle's edge is the straight piece
 * alone. A generic outline has no such pieces to read off and answers null; its surface keeps the
 * straight band.
 */
private fun edgeGlowPieces(outline: Outline, top: Boolean): EdgeGlowPieces? = when (outline) {
    is Outline.Rounded -> edgeGlowRoundRectPieces(outline.roundRect, top)
    is Outline.Rectangle -> {
        val rect = outline.rect
        EdgeGlowPieces(null, Path().apply {
            if (top) {
                moveTo(rect.left, rect.top)
                lineTo(rect.right, rect.top)
            } else {
                moveTo(rect.right, rect.bottom)
                lineTo(rect.left, rect.bottom)
            }
        }, null)
    }
    is Outline.Generic -> null
}

/** [edgeGlowPieces] for a rounded rect: the top edge runs from the foot of one top corner's arc,
 *  over that arc and along the straight run, and down the far arc to its foot; the bottom mirrors
 *  it, starting at the right corner's foot as the band it replaces was seated. */
private fun edgeGlowRoundRectPieces(rect: RoundRect, top: Boolean): EdgeGlowPieces {
    if (top) {
        val left = rect.topLeftCornerRadius
        val right = rect.topRightCornerRadius
        val nearArc = if (left.x > 0f && left.y > 0f) Path().apply {
            moveTo(rect.left, rect.top + left.y)
            arcTo(Rect(rect.left, rect.top, rect.left + 2f * left.x, rect.top + 2f * left.y),
                180f, 90f, false)
        } else null
        val straight = Path().apply {
            moveTo(rect.left + left.x, rect.top)
            lineTo(rect.right - right.x, rect.top)
        }
        val farArc = if (right.x > 0f && right.y > 0f) Path().apply {
            moveTo(rect.right - right.x, rect.top)
            arcTo(Rect(rect.right - 2f * right.x, rect.top, rect.right, rect.top + 2f * right.y),
                270f, 90f, false)
        } else null
        return EdgeGlowPieces(nearArc, straight, farArc)
    }
    val right = rect.bottomRightCornerRadius
    val left = rect.bottomLeftCornerRadius
    val nearArc = if (right.x > 0f && right.y > 0f) Path().apply {
        moveTo(rect.right, rect.bottom - right.y)
        arcTo(Rect(rect.right - 2f * right.x, rect.bottom - 2f * right.y, rect.right, rect.bottom),
            0f, 90f, false)
    } else null
    val straight = Path().apply {
        moveTo(rect.right - right.x, rect.bottom)
        lineTo(rect.left + left.x, rect.bottom)
    }
    val farArc = if (left.x > 0f && left.y > 0f) Path().apply {
        moveTo(rect.left + left.x, rect.bottom)
        arcTo(Rect(rect.left, rect.bottom - 2f * left.y, rect.left + 2f * left.x, rect.bottom),
            90f, 90f, false)
    } else null
    return EdgeGlowPieces(nearArc, straight, farArc)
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
                        effects = { folioGlassEffects(glassRecipe.blurDp, glassRecipe.bandDp, glassRecipe.strengthDp) },
                        highlight = { rimHighlight },
                        shadow = null,
                        // The flat frost stays as the surface colour, at the user's own strength, blended by
                        // luminosity so the backdrop's colours survive inside the capsule (Dock glass token).
                        onDrawSurface = { drawRect(glassColor.copy(alpha = capsuleGlassAlpha), blendMode = BlendMode.Luminosity) })
                    else Modifier.background(glassColor.copy(alpha = capsuleGlassAlpha), capsule))
                    .folioGlassTrim(capsule) else Modifier)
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

