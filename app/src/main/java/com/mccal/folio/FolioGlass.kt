package com.mccal.folio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt

/**
 * One glass language for every Folio overlay (Control Center, Notification Center, Spotlight,
 * pickers): a darker, more solid frost than the Home rail, so busy blurred icons behind never
 * compete with the content, plus a hairline light edge like iOS materials.
 */
internal object FolioGlass {
    /** Dim over the blurred Home behind an overlay. */
    val scrim = Color.Black.copy(alpha = .42f)
    /** Large tiles (Control Center modules). */
    val module = FolioColors.SecondaryBackground.copy(alpha = .76f)
    /** Cards and rows (notifications, Spotlight sections, search field). */
    val card = FolioColors.SurfaceCard.copy(alpha = .82f)
    /** Controls sitting on a card (inactive toggles, pills, chips). */
    val raised = Color.White.copy(alpha = .14f)
    /** Control Center, Frosted: smoky dark tiles that carry their own contrast, with no plate behind them (McCal 25 Oct 2026: "remove that darker background"). */
    val frostedTile = Color.Black.copy(alpha = .38f)
    /** Hairline edge that separates glass from glass. */
    val edge = BorderStroke(1.dp, Color.White.copy(alpha = .08f))
    /** Secondary text on glass. */
    val secondary = FolioColors.SecondaryLabel
}

/**
 * What sits behind an open folder (Home's folder panel and the App Library's category folder), and what the card itself is
 * made of. The dim is a light veil — a tenth, struck by hand against the Duo (27.b.8.7.74): the blurred field behind does
 * the hiding, and the veil only takes the edge off it, where until this build a .55 dim stood over the blur and the field
 * read as a gray plate. The card is a white frost over the same field (27.b.8.7.76, restruck to the one measure in
 * 27.b.8.7.79): measured off the Duo's own folder, its panel stands BRIGHTER than the field behind it — .27 of white
 * over the blur, struck evenly off the panel's own readings (.25 at its foot, .29 at its head) — where Folio's card was a dark
 * tint at .55 and read inverted against it. Since 27.b.8.7.83 the plain card's frost falls as a gradient — white
 * at its head easing to less at its foot, about the struck measure between them — where the flat .27 read dull against
 * the Duo's own fall, and a panel holding the picture of its scene (27.b.8.7.81) takes a lighter veil over the
 * picture instead, the two paths kept apart. Both falls stand lower since 27.b.8.7.84, at the owner's word that
 * the Duo's panel stands more transparent than Folio's: the gradient at .22 easing to .12, the picture's veil at .06. The scene's tones show through the frost, blurred by the field standing in
 * Home's window behind the folder's own, and the shared trim (.70) rides its edge — the panel itself samples and records
 * nothing, so the glass costs no recording. Home is blurred behind by the shared overlay blur, the one the app menu and
 * Spotlight stand on, with the folder counting toward it (27.b.8.7.73) — at the folder's own softer share of the radius
 * when the folder stands alone (see [FIELD_BLUR_FRACTION]). Reduce Transparency, and a missing window blur, get the
 * stronger dim and a solid card.
 */
internal object FolderBackdrop {
    /** Dim behind an open folder: a light veil over the blurred field. */
    const val SCRIM = .10f
    /** Dim when there is no blur to help: Reduce Transparency, or the system has window blur off. */
    const val SCRIM_SOLID = .78f
    /** Opacity of the folder card's white frost: .27 of white over the field, the Duo's struck measure. */
    const val CARD = .27f
    /**
     * The plain card's frost as a fall of light (27.b.8.7.83, lowered 27.b.8.7.84): a card with no picture of its own no
     * longer stands at the flat [CARD] — the owner's word is that the flat panel reads duller than
     * the Duo's, whose panel stands brighter at its head than at its foot. The fill is a vertical
     * gradient now, [CARD_TOP] of white at the head easing to [CARD_BOTTOM] at the foot. The .83
     * strike stood the two about the flat measure between them; the .84 strike lowers the whole
     * fall — .22 to .12, some .17 between them — at the owner's word that the Duo's panel stands
     * more transparent than Folio's, the head still brighter than the foot as the Duo's stands.
     */
    const val CARD_TOP = .22f
    /** The foot's share of the plain card's gradient frost, against the head's [CARD_TOP]. */
    const val CARD_BOTTOM = .12f
    /**
     * The veil over the panel's own picture (27.b.8.7.83, lowered 27.b.8.7.84): where a picture stands inside the panel,
     * the frost over it drops to this alone — the .81 strike laid the card's whole measure over the
     * picture and its colours died under it, the panel reading as grey mush. A panel with no picture
     * takes the gradient above instead; the two paths never share a fill.
     */
    const val CARD_OVER_SNAPSHOT = .06f
    /**
     * The white sheen laid over the card's frost (27.b.8.7.79): the Duo's panel reads a shade brighter at its head
     * than at its foot — .29 of white against .25 on the same capture the frost was struck from — so a breath of
     * white stands at the card's top and is gone by [SHEEN_END] of its height, over the frost and under the apps.
     */
    const val SHEEN_TOP = .07f
    /** The share of the card's height the sheen has faded over, top to nothing. */
    const val SHEEN_END = .55f
    /**
     * The folder panels' own trim measures (27.b.8.7.79, restruck 27.b.8.7.81): the panels alone take these,
     * struck as constants the lab way — values, not structure — and every other surface keeps the shared
     * trim as it stands. The .81 strike reads the Duo's edge direction by direction (see the line and core
     * measures below), and what is left of the soft bands the .79 strike stood here stands shrunk under
     * that structure: the head's band at .15 over 6 dp, where .30 over 8 stood, and the foot's at .10.
     */
    const val PANEL_TRIM_TOP_ALPHA = .15f
    /** The reach of the folder panels' top band, against the shared 7 dp. */
    const val PANEL_TRIM_TOP_LENGTH_DP = 6f
    /** The folder panels' boundary line's weight, against the shared 1.25 dp. */
    const val PANEL_TRIM_LINE_WIDTH_DP = 1f
    /**
     * The panels' dark line (27.b.8.7.81, restruck 27.b.8.7.83), struck off the Duo's edge profile
     * direction by direction: the line sits just inside the boundary — the Duo's valley stands
     * inside its edge, where the .81 line centred on the boundary lost its outer half to the clip
     * and on the device the groove barely stood at all — and is not one strength all round: down
     * the sides it reads near black (a valley at 29 and 36 against grounds of 82 and 88), so the
     * sides take .85 of black; at the foot it barely stands (a valley at 101 against 102), so the
     * foot takes .3; at the head there is none at all, and the corners take the sides' strength as
     * the line wraps them — save the head's two corners since 27.b.8.7.84, where the wrap eases
     * from the sides' strength at the side's tangent to nothing at the head's, so no dark rim
     * climbs onto the head where no bright light stands against it.
     */
    const val PANEL_TRIM_LINE_SIDE_ALPHA = .85f
    /** The foot's share of the panels' dark line, against the sides' .85 and the head's none. */
    const val PANEL_TRIM_LINE_BOTTOM_ALPHA = .3f
    /**
     * The bright light inside the panels' boundary (27.b.8.7.81, restruck as a smear 27.b.8.7.83):
     * the Duo's light does not sit on the boundary but a breath inside it — a peak at 251 some 3 px
     * in at the head, over an inside of 216. The .81 strike stood it as a hard band a point wide and
     * on the device it read as a plain white line, gone before the corners turned; it is a smear
     * now — white easing from its peak at the boundary to nothing over [PANEL_TRIM_CORE_LENGTH_DP],
     * drawn through the corner fans so the whole outline carries it unbroken: .55 at the head, .35
     * at the foot (its peak 193 over 159), and nothing down the sides worth the name. The reach is
     * struck off the Duo's own edge (27.b.8.7.83, the owner's re-measure): the Duo's ridge is two to
     * three pixels thick, its peak some 3 px inside the boundary, and it rides the corner arc to its
     * end, fading 219 to 195 along the turn, where Folio's line died before the corner turned. Two
     * restrikes since, both at the owner's word on the device: the reach widened to three points in
     * 27.b.8.7.84 and stands at two again in 27.b.8.7.85, and the light no longer runs even along
     * the edge — an even band stood on the panel as a cap, so along the straight run it pools at
     * the edge's middle and fades toward its ends, and the corners take their own radial fan at
     * the faded end's own strength ([PANEL_TRIM_CORE_FAN_STRENGTH]), the two meeting at the
     * tangent with no step.
     */
    const val PANEL_TRIM_CORE_ALPHA = .55f
    /** The foot's share of the bright inside smear, against the head's .55. */
    const val PANEL_TRIM_CORE_BOTTOM_ALPHA = .35f
    /** The bright inside smear's reach: two dp of falloff inside the boundary (27.b.8.7.83), widened to three in 27.b.8.7.84 and back to two in 27.b.8.7.85 — at three the pooled light stood on the panel as a cap. */
    const val PANEL_TRIM_CORE_LENGTH_DP = 2f
    /**
     * The strength of the panels' own corner fans (27.b.8.7.85): the corners are not the straight
     * band stretched around the turn — each takes its own radial fan off its arc's centre, the
     * boxes' and the rail's corner light brought to the panels and eased along the arc by the
     * smear's own taper. The strength is struck at the share the straight run fades to at its
     * ends, so the band's dead end and the fan meet at the tangent with no step and no second
     * peak. Twice struck wrong before: the lab's shared fan knob (.09 baked) left the corners at
     * a few hundredths in 27.b.8.7.83, and the whole strength in 27.b.8.7.84 stood them as a
     * bright cap of their own, its peak bumping where the fan took over.
     */
    const val PANEL_TRIM_CORE_FAN_STRENGTH = .35f
    /** The panels' soft bottom band, shrunk under the line structure (27.b.8.7.81), against the shared .09. */
    const val PANEL_TRIM_BOTTOM_ALPHA = .10f
    /**
     * How much of its capture the folder's own picture keeps (27.b.8.7.81): the picture a folder
     * takes of Home when it opens (PNL-8's machinery, see MainActivity) is struck at this share of
     * the quarter-scale capture's own long side, and in FrostBlur's making the side is the blur's
     * strength — so inside the panel the scene stands softer than the field behind the panel, the
     * Duo's own step from the field to the panel's inside. Restruck to .90 in 27.b.8.7.83: at .55
     * the shrink blurred the picture flat — the panel's inside read a standard deviation of 0.9
     * against the Duo's 23.8. The base itself is restruck in 27.b.8.7.84, the audit's finding: the
     * .83 side was struck off the shade panels' formula (360 − 240 × panelBlur, 120 at the struck
     * blur), so the picture was made at 108 px and stretched some ninefold to the panel — the
     * fraction never had the chance to show. Off the capture's own long side (483 px on the cover)
     * the share makes some 435 px, and the panel's inside stands at the Duo's own softness.
     */
    const val SNAPSHOT_SIDE_FRACTION = .90f
    /** The longest side of the folder's picture, off the long side of the quarter-scale capture it is made from. */
    fun snapshotSide(captureSide: Int): Int = (captureSide * SNAPSHOT_SIDE_FRACTION).toInt().coerceAtLeast(1)
    /** How much of the shared overlay blur's radius an open folder's field takes when the folder stands alone. */
    const val FIELD_BLUR_FRACTION = .6f

    /** The folder's field is fully in once the folder has opened this far, so it leads the card instead of arriving after it. */
    const val BLUR_FULL_AT = .6f

    fun scrimAlpha(solid: Boolean): Float = if (solid) SCRIM_SOLID else SCRIM
    /** The radius the folder's field blurs at, in pixels, out of the shared overlay radius it is given. */
    fun fieldBlurPx(sharedPx: Float): Float = sharedPx * FIELD_BLUR_FRACTION
    /**
     * The struck curve from a folder's openness to the level its field used to be read at: fully in by [BLUR_FULL_AT],
     * none without blur. Until 27.b.8.7.73 the folders registered this as their level and Home's window crossfaded a
     * blurred copy of itself by it; the field's halves are split now — the shared blur is switched by the standing and
     * the dim is faded by the raw progress — and the curve stands as the record of the struck lead, under its tests.
     */
    fun blurLevel(open: Float, solid: Boolean): Float = if (solid) 0f else (open / BLUR_FULL_AT).coerceIn(0f, 1f)
    fun cardAlpha(solid: Boolean): Float = if (solid) 1f else CARD
    fun scrim(solid: Boolean): Color = Color.Black.copy(alpha = scrimAlpha(solid))
    /** Home's folder card: the white frost over the field, or the solid card colour when there is no blur to frost. */
    fun card(solid: Boolean): Color =
        if (solid) FolioColors.SurfaceCard.copy(alpha = cardAlpha(solid)) else Color.White.copy(alpha = CARD)
    /** The category folder's card: the same white frost, standing on the sheet surface when solid. */
    fun sheetCard(solid: Boolean): Color =
        if (solid) FolioColors.SheetSurface.copy(alpha = cardAlpha(solid)) else Color.White.copy(alpha = CARD)
    /**
     * Home folder card's fill as it is laid (27.b.8.7.83): the solid card's own colour end to end;
     * over a standing picture, the light veil of [CARD_OVER_SNAPSHOT] alone; with no picture, the
     * gradient frost of [CARD_TOP] easing to [CARD_BOTTOM]. The two glass paths are kept apart, so
     * a picture never takes the gradient and a plain panel never takes the picture's veil.
     */
    fun cardBrush(solid: Boolean, overSnapshot: Boolean = false): Brush =
        if (solid) Brush.verticalGradient(listOf(card(solid = true), card(solid = true)))
        else if (overSnapshot) Brush.verticalGradient(
            listOf(Color.White.copy(alpha = CARD_OVER_SNAPSHOT), Color.White.copy(alpha = CARD_OVER_SNAPSHOT)))
        else Brush.verticalGradient(
            listOf(Color.White.copy(alpha = CARD_TOP), Color.White.copy(alpha = CARD_BOTTOM)))
    /** The category folder's fill, the same three ways as [cardBrush] on its own surface. */
    fun sheetBrush(solid: Boolean, overSnapshot: Boolean = false): Brush =
        if (solid) Brush.verticalGradient(listOf(sheetCard(solid = true), sheetCard(solid = true)))
        else if (overSnapshot) Brush.verticalGradient(
            listOf(Color.White.copy(alpha = CARD_OVER_SNAPSHOT), Color.White.copy(alpha = CARD_OVER_SNAPSHOT)))
        else Brush.verticalGradient(
            listOf(Color.White.copy(alpha = CARD_TOP), Color.White.copy(alpha = CARD_BOTTOM)))
    /** The sheen over a folder card's frost: white at [SHEEN_TOP] at the card's head, gone by [SHEEN_END]. */
    fun cardSheen(): Brush = Brush.verticalGradient(
        colorStops = arrayOf(0f to Color.White.copy(alpha = SHEEN_TOP), SHEEN_END to Color.Transparent,
            1f to Color.Transparent))
}

/** Dark, iOS-like colors for Folio's sheets (settings, app options, setup). */
internal val FolioSheetColors = androidx.compose.material3.darkColorScheme(
    primary = FolioColors.BlueOnDark, onPrimary = Color.White,
    primaryContainer = FolioColors.BlueOnDark, onPrimaryContainer = Color.White,
    secondary = FolioColors.Cyan, onSecondary = Color.Black,
    secondaryContainer = FolioColors.MenuSurface, onSecondaryContainer = Color.White,
    surface = FolioColors.SecondaryBackground, onSurface = Color.White, onSurfaceVariant = FolioColors.LabelVariant,
    surfaceContainerLowest = FolioColors.SurfaceLowest, surfaceContainerLow = FolioColors.SecondaryBackground,
    surfaceContainer = FolioColors.SurfaceCard, surfaceContainerHigh = FolioColors.SheetSurface, surfaceContainerHighest = FolioColors.MenuSurface,
    outline = FolioColors.Outline, outlineVariant = FolioColors.OutlineVariant, error = FolioColors.Red,
)

/**
 * The sheets, menus or pages one Home screen has open. Each one holds its own entry for as long as it is on screen, so
 * Home can tell which are its own: a hand-counted number shared by every Home instance in the process let one instance's
 * sheet (stopped behind another) keep the other one blurred with nothing in front, until Folio was force-stopped.
 * Closing an entry twice does nothing, and [closeAllOf] clears whatever an instance leaves when it goes.
 */
internal class OpenWindows {
    class Entry internal constructor(internal val owner: Any?)

    private val entries = androidx.compose.runtime.mutableStateListOf<Entry>()

    /** Something belonging to [owner] (the activity showing it) is now open; hand the result to [close] when it is not. */
    fun open(owner: Any?): Entry = Entry(owner).also { entries.add(it) }
    fun close(entry: Entry) { entries.remove(entry) }
    fun closeAllOf(owner: Any?) { entries.removeAll { it.owner === owner } }
    fun isOpen(owner: Any?): Boolean = entries.any { it.owner === owner }
    fun anyOpen(): Boolean = entries.isNotEmpty()
}

/**
 * How far an open folder's field stands (0 to 1), per activity: the folder hands over a function that reads its own open
 * progress — the panel's entrance, eased by the carry fade and the exit where a folder has them — and Home's window draws
 * the folder's field at it, the dim faded by this level in the frame it is read, so the field moves with the folder's card
 * instead of a frame after a state change and a spring of its own. The field stands in Home's window, not the folder's
 * (27.b.8.7.73): the folder's own window is kept out of the strips the system keeps for itself, however it is flagged,
 * while Home's window reaches them. The blur half of the field is the shared overlay blur, switched by the folder's
 * standing through this same level (see MainActivity); until this build the blur was a second copy of Home recorded and
 * blurred on every draw the folder's opening moved, and the dim stood in the folder's window.
 */
internal object FolderBlur {
    private val sources = androidx.compose.runtime.mutableStateMapOf<Any, () -> Float>()
    fun level(owner: Any?): Float = owner?.let { sources[it] }?.invoke()?.coerceIn(0f, 1f) ?: 0f
    /** A folder is standing over this activity's Home: read in composition, so Home mounts the folder's field with it. */
    fun isOpen(owner: Any?): Boolean = owner != null && sources.containsKey(owner)
    internal fun register(owner: Any, source: () -> Float): () -> Unit {
        sources[owner] = source
        return { if (sources[owner] === source) sources.remove(owner) }
    }
}

/** Gives the activity showing this composition [level] as an open folder's field progress, for as long as the caller is on screen. */
@androidx.compose.runtime.Composable
internal fun RegisterFolderBlur(level: () -> Float) {
    val owner = androidx.compose.ui.platform.LocalContext.current.asActivity() ?: return
    val latest = androidx.compose.runtime.rememberUpdatedState(level)
    androidx.compose.runtime.DisposableEffect(owner) { onDispose(FolderBlur.register(owner) { latest.value() }) }
}

/**
 * A folder panel's picture of Home, with the size of the layer it was taken from (27.b.8.7.85): the
 * picture is struck at its own size off the capture (see [FolderBackdrop.snapshotSide]), so the slice
 * a panel draws is read off the picture's size against the capture's — never off a struck share of
 * the window the picture no longer stands at.
 */
internal class FolderSnapshotPicture(
    val image: androidx.compose.ui.graphics.ImageBitmap,
    val captureSize: androidx.compose.ui.unit.IntSize)

/**
 * The blurred picture of Home an open folder's panel lays inside itself (27.b.8.7.81): taken once when the
 * folder opens, by the activity, on PNL-8's machinery — Home's recorded layer at a quarter, blurred off the
 * main thread harder than the folder's field (see [FolderBackdrop.SNAPSHOT_SIDE_FRACTION]) — and dropped
 * when the folder has gone. Null while no picture stands: the panel's plain fill holds those frames, and
 * the whole of a session in which the picture cannot be made.
 */
internal val LocalFolderSnapshot = androidx.compose.runtime.staticCompositionLocalOf<FolderSnapshotPicture?> { null }

/**
 * The slice of the folder's picture that stands inside a panel (27.b.8.7.85): the picture's own size
 * against the size of the layer it was taken from gives the scale, axis by axis, and the panel's seat
 * and size in the window read through it. Until this build the slice was struck divided by four —
 * true while the picture stood at the capture's own quarter size, and wrong once 27.b.8.7.84 struck
 * the picture at .90 of the capture's long side instead: the slice was read too large and too far
 * out, and the scene inside the panel stood shifted and stretched against the scene behind it.
 * Pure, so the unit tests can hold it.
 */
internal fun folderSnapshotSlice(pictureW: Int, pictureH: Int, captureW: Int, captureH: Int,
    originX: Float, originY: Float, panelW: Float, panelH: Float):
    Pair<androidx.compose.ui.unit.IntOffset, androidx.compose.ui.unit.IntSize> {
    val scaleX = if (captureW > 0) pictureW.toFloat() / captureW else 0f
    val scaleY = if (captureH > 0) pictureH.toFloat() / captureH else 0f
    val srcX = (originX * scaleX).roundToInt().coerceIn(0, (pictureW - 1).coerceAtLeast(0))
    val srcY = (originY * scaleY).roundToInt().coerceIn(0, (pictureH - 1).coerceAtLeast(0))
    val srcW = (panelW * scaleX).roundToInt().coerceIn(1, (pictureW - srcX).coerceAtLeast(1))
    val srcH = (panelH * scaleY).roundToInt().coerceIn(1, (pictureH - srcY).coerceAtLeast(1))
    return androidx.compose.ui.unit.IntOffset(srcX, srcY) to androidx.compose.ui.unit.IntSize(srcW, srcH)
}

/**
 * Draws this panel's slice of the folder's picture: the slice stands at the panel's seat in Home's
 * window — [homeTopLeft], the panel's top-left carried into Home's frame by the folder's own toHome
 * conversion and the root's place in its window — read off the picture against its capture by
 * [folderSnapshotSlice], and is drawn back at the panel's own size, so the scene inside the panel
 * stands where the scene behind it stands, only softer. The caller clips to the panel's shape.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFolderSnapshot(
    picture: FolderSnapshotPicture,
    homeTopLeft: androidx.compose.ui.geometry.Offset, alpha: Float) {
    if (alpha <= 0f) return
    val (srcOffset, srcSize) = folderSnapshotSlice(picture.image.width, picture.image.height,
        picture.captureSize.width, picture.captureSize.height,
        homeTopLeft.x, homeTopLeft.y, size.width, size.height)
    drawImage(picture.image,
        srcOffset = srcOffset,
        srcSize = srcSize,
        dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
        dstSize = androidx.compose.ui.unit.IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = alpha, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
}

/** Open while any launcher sheet is up, so Home blurs behind it like the other overlays. */
internal val LauncherSheets = OpenWindows()

/** Full-screen pages (Setup, Settings pages): nothing behind them is visible, so Home skips its blur while one is up. */
internal val LauncherPages = OpenWindows()

/** Holds an entry in [windows] for the activity showing this composition while the caller is on screen. */
@androidx.compose.runtime.Composable
internal fun RegisterOpenWindow(windows: OpenWindows, active: Boolean = true) {
    val owner = androidx.compose.ui.platform.LocalContext.current.asActivity()
    androidx.compose.runtime.DisposableEffect(owner, active) {
        val entry = if (active) windows.open(owner) else null
        onDispose { entry?.let(windows::close) }
    }
}

/** How far a back swipe has gone over the full-screen Settings page (0–1), for predictive back. */
internal val SheetBackProgress = androidx.compose.runtime.mutableFloatStateOf(0f)

/** A Home layout slider being dragged in Settings, with its bounds in the Settings window (see [SettingsPeek]). */
internal data class PeekSlider(val label: String, val valueLabel: String, val fraction: Float, val bounds: androidx.compose.ui.geometry.Rect)

/** Set while a Home layout slider is dragged: Settings fades so the real Home shows the change, like iOS. */
internal val SettingsPeek = androidx.compose.runtime.mutableStateOf<PeekSlider?>(null)

/**
 * Top-safe insets that respect the real camera cutout. Folio hides the status bar on Home, which
 * makes `statusBarsPadding()` zero, so content slid under the camera; the display cutout is still
 * reported while bars are hidden, so union both.
 */
internal val WindowInsets.Companion.folioSafeTop: WindowInsets
    @androidx.compose.runtime.Composable get() = WindowInsets.statusBars.union(WindowInsets.displayCutout).union(rememberHiddenCameraInsets())

/** Per-folder tint colors, provided from saved settings. */
internal val LocalFolderColors = androidx.compose.runtime.compositionLocalOf { emptyMap<String, Long>() }

/** Velvet/ColorFlow tint options, provided from settings. */
@androidx.compose.runtime.Immutable
internal data class TintOptions(
    val notifications: Boolean = false,
    val media: Boolean = true,
    val notificationAppRow: Boolean = true,
    val appMenu: Boolean = true,
)
internal val LocalTintOptions = androidx.compose.runtime.staticCompositionLocalOf { TintOptions() }

/** The tint choices for the screen a window of this size is: Home and the panels drawn over other apps read them the same way. */
internal fun tintOptionsFor(state: LauncherState, wide: Boolean): TintOptions {
    val screen = screenFor(wide)
    val paletteOn = FeatureScopes.on(state.featureScopes, "tintNotifications", state.tintNotifications, screen)
    return TintOptions(
        notifications = paletteOn,
        media = FeatureScopes.on(state.featureScopes, "tintMedia", state.tintMedia, screen) && TweakOptions.on(state.tweakOptions, "tintMedia", "card"),
        notificationAppRow = FeatureScopes.on(state.featureScopes, "notificationAppRow", state.notificationAppRow, screen),
        appMenu = paletteOn && TweakOptions.on(state.tweakOptions, "tintNotifications", "appMenu"),
    )
}

/** How strong Home's glass is: widget frost and the outline around widgets and Side Bar capsules (Settings › Glass). */
internal data class GlassLook(val widget: Float = .26f, val outline: Float = .16f) {
    val outlineColor get() = androidx.compose.ui.graphics.Color.White.copy(alpha = outline)
}
internal val LocalGlassLook = androidx.compose.runtime.staticCompositionLocalOf { GlassLook() }

/** Settings › Home Screen & Dock › Folders. */
enum class FolderBackground(@androidx.annotation.StringRes val label: Int) { GLASS(R.string.glass), SOLID(R.string.solid), CLEAR(R.string.clear) }
internal data class FolderLook(val columns: Int = 0, val background: FolderBackground = FolderBackground.GLASS)
internal val LocalFolderLook = androidx.compose.runtime.staticCompositionLocalOf { FolderLook() }

/** App name size on Home (Settings › Icons & Side Bar). */
enum class LabelSize(@androidx.annotation.StringRes val label: Int, val sp: Float, val lineSp: Float) { SMALL(R.string.small, 10f, 13f), STANDARD(R.string.standard, 11f, 14f), LARGE(R.string.large, 13f, 16f) }
internal val LocalLabelSize = androidx.compose.runtime.staticCompositionLocalOf { LabelSize.STANDARD }

/**
 * Animation Speed (Settings › Gestures & Actions): scales the stiffness of Folio's springs, so panels, folders, menus
 * and page snaps all move faster or slower together. Android's Remove animations still turns motion off.
 */
enum class MotionSpeed(@androidx.annotation.StringRes val label: Int, val factor: Float) {
    RELAXED(R.string.relaxed, .55f), STANDARD(R.string.standard, 1f), SNAPPY(R.string.snappy, 1.8f);
    companion object {
        @Volatile var current: MotionSpeed = STANDARD
        fun <T> spring(dampingRatio: Float, stiffness: Float, visibilityThreshold: T? = null) =
            androidx.compose.animation.core.spring(dampingRatio = dampingRatio, stiffness = stiffness * current.factor, visibilityThreshold = visibilityThreshold)
    }
}

/**
 * Soft edges on scrolling content, like iOS: rows fade out toward an edge where there's more to scroll. The fade
 * follows an eased curve rather than a straight ramp, and grows in over the first [size] of scrolling instead of
 * popping in, so a list at rest (or barely nudged) keeps crisp first and last rows. [top] and [bottom] return how much
 * of each fade to show, from 0 to 1, given the fade depth in pixels.
 */
internal fun androidx.compose.ui.Modifier.edgeFade(top: (Float) -> Float, bottom: (Float) -> Float,
    size: androidx.compose.ui.unit.Dp = 28.dp): androidx.compose.ui.Modifier =
    // An offscreen layer only while an edge is actually fading, so a list at rest draws normally.
    graphicsLayer {
        val px = size.toPx()
        compositingStrategy = if (top(px) > 0f || bottom(px) > 0f) androidx.compose.ui.graphics.CompositingStrategy.Offscreen
            else androidx.compose.ui.graphics.CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        val px = size.toPx().coerceAtMost(this.size.height / 3f)
        val t = top(px).coerceIn(0f, 1f)
        val b = bottom(px).coerceIn(0f, 1f)
        if (t > 0f) drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(*fadeStops(t, towardEnd = false), startY = 0f, endY = px),
            size = androidx.compose.ui.geometry.Size(this.size.width, px), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
        if (b > 0f) drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(*fadeStops(b, towardEnd = true),
            startY = this.size.height - px, endY = this.size.height),
            topLeft = androidx.compose.ui.geometry.Offset(0f, this.size.height - px),
            size = androidx.compose.ui.geometry.Size(this.size.width, px), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
    }

/** Mask stops for one fade: fully kept away from the edge, easing (smoothstep) down to 1 − [amount] at the edge. */
private fun fadeStops(amount: Float, towardEnd: Boolean): Array<Pair<Float, Color>> = Array(FADE_STEPS + 1) { i ->
    val s = i / FADE_STEPS.toFloat()
    val fromEdge = if (towardEnd) 1f - s else s
    val eased = fromEdge * fromEdge * (3f - 2f * fromEdge)
    s to Color.Black.copy(alpha = (1f - amount) + amount * eased)
}

private const val FADE_STEPS = 6

internal fun androidx.compose.ui.Modifier.edgeFade(state: androidx.compose.foundation.ScrollState) =
    edgeFade({ px -> state.value / px }, { px -> if (state.maxValue == Int.MAX_VALUE) 0f else (state.maxValue - state.value) / px })

internal fun androidx.compose.ui.Modifier.edgeFade(state: androidx.compose.foundation.lazy.LazyListState) =
    edgeFade({ px -> if (state.firstVisibleItemIndex > 0) 1f else state.firstVisibleItemScrollOffset / px }, { px ->
        val info = state.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return@edgeFade 0f
        if (last.index < info.totalItemsCount - 1) 1f
        else (last.offset + last.size + info.afterContentPadding - info.viewportEndOffset) / px
    })

internal fun androidx.compose.ui.Modifier.edgeFade(state: androidx.compose.foundation.lazy.grid.LazyGridState) =
    edgeFade({ px -> if (state.firstVisibleItemIndex > 0) 1f else state.firstVisibleItemScrollOffset / px }, { px ->
        val info = state.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return@edgeFade 0f
        if (last.index < info.totalItemsCount - 1) 1f
        else (last.offset.y + last.size.height + info.afterContentPadding - info.viewportEndOffset) / px
    })

/** Horizontal edge fade for scrollable rows or docks. */
internal fun androidx.compose.ui.Modifier.horizontalEdgeFade(
    state: androidx.compose.foundation.ScrollState,
    size: androidx.compose.ui.unit.Dp = 20.dp,
): androidx.compose.ui.Modifier =
    graphicsLayer {
        val px = size.toPx()
        val left = if (state.value > 0) (state.value / px).coerceIn(0f, 1f) else 0f
        val right = if (state.maxValue > state.value) ((state.maxValue - state.value) / px).coerceIn(0f, 1f) else 0f
        compositingStrategy = if (left > 0f || right > 0f) androidx.compose.ui.graphics.CompositingStrategy.Offscreen
            else androidx.compose.ui.graphics.CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        val px = size.toPx().coerceAtMost(this.size.width / 4f)
        val l = (state.value / px).coerceIn(0f, 1f)
        val r = (if (state.maxValue == Int.MAX_VALUE) 0f else (state.maxValue - state.value) / px).coerceIn(0f, 1f)
        if (l > 0f) drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(*fadeStops(l, towardEnd = false), startX = 0f, endX = px),
            size = androidx.compose.ui.geometry.Size(px, this.size.height), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
        if (r > 0f) drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(*fadeStops(r, towardEnd = true),
            startX = this.size.width - px, endX = this.size.width),
            topLeft = androidx.compose.ui.geometry.Offset(this.size.width - px, 0f),
            size = androidx.compose.ui.geometry.Size(px, this.size.height), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
    }

/** verticalScroll with soft edges (see edgeFade). */
internal fun androidx.compose.ui.Modifier.fadingVerticalScroll() = composed {
    val state = androidx.compose.foundation.rememberScrollState()
    edgeFade(state).verticalScroll(state)
}

/** The same on a scroll state the caller owns, for a page that has to scroll itself (a held control near its edge, Control Center's editor). */
internal fun androidx.compose.ui.Modifier.fadingVerticalScroll(state: androidx.compose.foundation.ScrollState) = edgeFade(state).verticalScroll(state)

/** Reduce Transparency is in effect (the setting, or Android's high contrast): glass controls show as nearly solid. */
internal val LocalSolidGlass = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Android 14+ high contrast (Settings › Accessibility › Contrast). Earlier versions don't expose it, so it's off. */
@androidx.compose.runtime.Composable
internal fun rememberSystemHighContrast(): Boolean {
    if (android.os.Build.VERSION.SDK_INT < 34) return false
    val context = androidx.compose.ui.platform.LocalContext.current
    val ui = androidx.compose.runtime.remember { context.getSystemService(android.app.UiModeManager::class.java) }
    val contrast = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(ui?.contrast ?: 0f) }
    androidx.compose.runtime.DisposableEffect(ui) {
        val listener = android.app.UiModeManager.ContrastChangeListener { contrast.floatValue = it }
        ui?.addContrastChangeListener(context.mainExecutor, listener)
        onDispose { ui?.removeContrastChangeListener(listener) }
    }
    // Android's levels are 0 (standard), 0.5 (medium) and 1 (high).
    return contrast.floatValue >= .5f
}
