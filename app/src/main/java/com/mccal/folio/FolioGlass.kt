package com.mccal.folio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported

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
 * tint at .55 and read inverted against it. Since 27.b.8.7.83 the card's frost falls as a gradient — white
 * at its head easing to less at its foot, about the struck measure between them — where the flat .27 read dull against
 * the Duo's own fall. The fall stands lower since 27.b.8.7.84, at the owner's word that
 * the Duo's panel stands more transparent than Folio's: the gradient at .22 easing to .12. (A panel once held a
 * picture of its scene inside itself, 27.b.8.7.81, under a lighter veil of its own; the picture and its veil are
 * gone in 27.b.8.7.86, at the owner's word — the gradient frost is the panels' only fill again, as it was before
 * the picture came.) The scene's tones show through the frost, blurred by the field standing in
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
     * The fall itself goes in 27.b.8.7.92, at the same word that took the foot's light in
     * 27.b.8.7.89 — the head's every value stands at the foot whole — so the foot's stop reads
     * the head's .22 and the frost stands flat end to end; the two stops stay two, so the
     * gradient's shape stands for the next strike to read.
     */
    const val CARD_TOP = .22f
    /** The foot's share of the plain card's gradient frost: the head's own [CARD_TOP] since 27.b.8.7.92. */
    const val CARD_BOTTOM = .22f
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
     * that structure: the head's band at .15 over 6 dp, where .30 over 8 stood — and the foot's
     * band stands at the head's own measure since 27.b.8.7.89, its own .10 gone with it.
     */
    const val PANEL_TRIM_TOP_ALPHA = .15f
    /** The reach of the folder panels' top band, against the shared 7 dp. */
    const val PANEL_TRIM_TOP_LENGTH_DP = 6f
    /** The folder panels' boundary line's weight, against the shared 1.25 dp. Halved in
     *  27.b.8.10.11 at the owner's word: the struck point rendered a dark core near two
     *  pixels wide (≈.76 dp on the owner's captures) where the Duo's own groove reads a
     *  single pixel (≈.37 pt), so the weight stands at half a point now and the core at
     *  the Duo's measure; the line's shares — the sides' .85, the foot's .3, the head's
     *  none — do not move. */
    const val PANEL_TRIM_LINE_WIDTH_DP = .5f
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
     * drawn through the corner fans so the whole outline carries it unbroken, and nothing down the
     * sides worth the name. The reach is
     * struck off the Duo's own edge (27.b.8.7.83, the owner's re-measure): the Duo's ridge is two to
     * three pixels thick, its peak some 3 px inside the boundary, and it rides the corner arc to its
     * end, fading 219 to 195 along the turn, where Folio's line died before the corner turned. Two
     * restrikes since, both at the owner's word on the device: the reach widened to three points in
     * 27.b.8.7.84 and stands at two again in 27.b.8.7.85, and the light no longer runs even along
     * the edge — an even band stood on the panel as a cap, so along the straight run it pools at
     * the edge's middle and fades toward its ends, and the corners take their own radial fan off
     * their arc's centre, the two meeting at the tangent with no step.
     * The smear's strengths are the lab's now (27.b.8.7.86): the head's and the foot's peaks, the
     * corner fans' strength and the glow strength the peaks are read through are the Glass Lab's
     * panel knobs, struck at the library recipe's baked values — the boxes' own .14 peaks, the
     * library fan's share, the library glow's .88 — where the panels' own .55/.35/.35 stood as
     * constants here until this build. The owner tunes them on the bench from that start; what
     * stands here is only the smear's reach, its own struck geometry. The two peaks are one
     * since 27.b.8.7.89: the foot reads the head's knob, at the owner's word that the foot's
     * light never stood at its own values.
     */
    /** The bright inside smear's reach: two dp of falloff inside the boundary (27.b.8.7.83), widened to three in 27.b.8.7.84 and back to two in 27.b.8.7.85 — at three the pooled light stood on the panel as a cap. */
    const val PANEL_TRIM_CORE_LENGTH_DP = 2f
    /** How much of the shared overlay blur's radius an open folder's field takes when the folder stands alone.
     *  Struck at .6 until 27.b.8.10.3, where the share rose to five eighths at the owner's word — the folder's
     *  backgrounds at the search's own low resolution — so the field's whole radius stands at 20 dp, the search
     *  panel's own depth, when the shared radius stands whole (32 dp at the struck panel blur of 1). The rise
     *  and fall by the folder's level are untouched: only the whole level's measure moved. */
    const val FIELD_BLUR_FRACTION = .625f

    /** The folder's field is fully in once the folder has opened this far, so it leads the card instead of arriving after it. */
    const val BLUR_FULL_AT = .6f

    fun scrimAlpha(solid: Boolean): Float = if (solid) SCRIM_SOLID else SCRIM
    /** The radius the folder's field blurs at, in pixels, out of the shared overlay radius it is given. */
    fun fieldBlurPx(sharedPx: Float): Float = sharedPx * FIELD_BLUR_FRACTION
    /**
     * The folder field's radius at a folder's own level, whichever way the level is travelling: its struck field
     * radius thinned by the level, so the blur falls with the panel as it leaves and is nothing in the frame the
     * panel is (27.b.8.7.96), and rises with the panel as it enters instead of standing whole from the first
     * frame (27.b.8.7.97). At the whole level the share is [fieldBlurPx] itself, so a standing folder's field
     * stands exactly as it stood.
     */
    fun fieldBlurPxAt(level: Float, sharedPx: Float): Float = fieldBlurPx(sharedPx) * level.coerceIn(0f, 1f)
    /**
     * The share of the struck field radius Home's own folder's field stands at (27.b.8.10.7):
     * the field thins with the panel's own blur, 17 of its 20, so where the shared radius
     * stands whole the home folder's field stands at 17 dp in place of 20. The category
     * folder's field keeps the whole share at every level, as it always has.
     */
    const val HOME_FIELD_SHARE = .85f
    /** The radius Home's own folder's field blurs at, in pixels: its struck field radius at [HOME_FIELD_SHARE]. */
    fun homeFieldBlurPx(sharedPx: Float): Float = fieldBlurPx(sharedPx) * HOME_FIELD_SHARE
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
     * in glass, the gradient frost of [CARD_TOP] easing to [CARD_BOTTOM]. (27.b.8.7.81 laid a
     * second glass path under a picture of the scene the panel held, at a lighter veil of its own;
     * the picture and its veil are gone in 27.b.8.7.86, and the gradient is the only glass fill
     * again.) The gradient alone takes [tintK], the lab's tint multiplier over the veil
     * (27.b.8.7.86): 1 leaves the struck fall as it stands — the stack's own alpha and brightness
     * are separate knobs, read at their own places.
     */
    fun cardBrush(solid: Boolean, tintK: Float = 1f): Brush =
        if (solid) Brush.verticalGradient(listOf(card(solid = true), card(solid = true)))
        else Brush.verticalGradient(
            listOf(Color.White.copy(alpha = (CARD_TOP * tintK).coerceIn(0f, 1f)),
                Color.White.copy(alpha = (CARD_BOTTOM * tintK).coerceIn(0f, 1f))))
    /** The category folder's fill, the same two ways as [cardBrush] on its own surface. */
    fun sheetBrush(solid: Boolean, tintK: Float = 1f): Brush =
        if (solid) Brush.verticalGradient(listOf(sheetCard(solid = true), sheetCard(solid = true)))
        else Brush.verticalGradient(
            listOf(Color.White.copy(alpha = (CARD_TOP * tintK).coerceIn(0f, 1f)),
                Color.White.copy(alpha = (CARD_BOTTOM * tintK).coerceIn(0f, 1f))))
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
    private val homeMarks = androidx.compose.runtime.mutableStateMapOf<Any, Boolean>()
    fun level(owner: Any?): Float = owner?.let { sources[it] }?.invoke()?.coerceIn(0f, 1f) ?: 0f
    /** A folder is standing over this activity's Home: read in composition, so Home mounts the folder's field with it. */
    fun isOpen(owner: Any?): Boolean = owner != null && sources.containsKey(owner)
    /** The folder standing over this activity's Home is Home's own folder (27.b.8.10.6): its field stands at the
     *  struck radius whole from the opening's first frame, where the category folder's field climbs by its level. */
    fun isHome(owner: Any?): Boolean = owner != null && homeMarks[owner] == true
    internal fun register(owner: Any, source: () -> Float): () -> Unit = register(owner, homeFolder = false, source = source)
    internal fun register(owner: Any, homeFolder: Boolean, source: () -> Float): () -> Unit {
        sources[owner] = source
        homeMarks[owner] = homeFolder
        return { if (sources[owner] === source) { sources.remove(owner); homeMarks.remove(owner) } }
    }
}

/** Gives the activity showing this composition [level] as an open folder's field progress, for as long as the caller is on screen. [homeFolder] marks Home's own folder, whose field stands whole (see [FolderBlur.isHome]). */
@androidx.compose.runtime.Composable
internal fun RegisterFolderBlur(homeFolder: Boolean = false, level: () -> Float) {
    val owner = androidx.compose.ui.platform.LocalContext.current.asActivity() ?: return
    val latest = androidx.compose.runtime.rememberUpdatedState(level)
    androidx.compose.runtime.DisposableEffect(owner, homeFolder) { onDispose(FolderBlur.register(owner, homeFolder) { latest.value() }) }
}

/**
 * Which blur the folder's field stands at while its share is the only one over Home. The radius is the folder's
 * own level's share of the field radius in both directions (the fall since 27.b.8.7.96, the rise since
 * 27.b.8.7.97), struck per whole pixel so the effect is not remade for every hair of the travel, and nothing at
 * no level. Until this build the rise kept the struck fixed effect whole: the level's first tick stood the
 * field's whole blur in a single frame while the panel was still growing and the dim — which fades by the level
 * as it is drawn — had barely begun, so the entrance snapped its blur on ahead of everything it belongs with.
 * The fall had the same shape before .96: the share stood at its whole radius until the level crossed .02 and
 * then went at once, and a level that stalls in its tail — its window's frames stopped, the owner's recording
 * holding the panel, the dim and the blur frozen together for a third of a second before the spring finished
 * in a single frame — stalled at the whole blur, where it now stalls at its own share of it. At the whole level
 * the struck [fixed] effect itself stands, so a folder standing open blurs exactly as it always did. One drive
 * per activity window, held by MainActivity and read where its layer is drawn, off the level itself rather
 * than a state of it. Since 27.b.8.10.6 this drive serves the category folder's share alone: Home's own
 * folder's field stands at the struck [fixed] effect whole whenever its level stands at all, because the
 * climbing radius remade the whole-screen blur at every pixel step of the rise — the stutter the owner's
 * device read named — and the dim, which fades by the level over the field, hides the switch.
 */
internal class FolderFieldBlur {
    private var stepPx = -1f
    private var stepEffect: androidx.compose.ui.graphics.BlurEffect? = null

    /** The folder share's effect at [level]: the level's own share of the field radius, [fixed] itself once the share stands whole, and nothing at no level. [sharedPx] is the shared overlay radius the field's share is struck from. */
    fun effect(level: Float, sharedPx: Float, fixed: androidx.compose.ui.graphics.BlurEffect): androidx.compose.ui.graphics.BlurEffect? {
        val now = level.coerceIn(0f, 1f)
        if (now <= 0f) { stepPx = -1f; stepEffect = null; return null }
        val step = kotlin.math.round(FolderBackdrop.fieldBlurPxAt(now, sharedPx))
        if (step >= kotlin.math.round(FolderBackdrop.fieldBlurPx(sharedPx))) return fixed
        if (step != stepPx) {
            stepPx = step
            stepEffect = if (step < .5f) null else androidx.compose.ui.graphics.BlurEffect(step, step, androidx.compose.ui.graphics.TileMode.Clamp)
        }
        return stepEffect
    }
}

/**
 * How far the blurred copy of Home stands over the sharp one while Home's own folder is up
 * (27.b.8.10.7). The home folder's field is laid as a copy of Home's recorded layer, blurred
 * at its struck fixed radius, over the sharp Home itself — so as the folder leaves, the copy
 * can fade by alpha over the level's last span and the field's sharpness leaves with the dim
 * instead of standing whole until the level reaches nothing and clearing in a single frame,
 * the step the owner read on the device. The rise kept 27.b.8.10.6's struck entrance whole
 * until 27.b.8.10.17 — a folder that had not yet stood open in this standing read the copy
 * at its whole alpha from the first frame its level stands, the dim hiding the switch as
 * it always has — and climbs a ramp of its own from that build (see the last paragraph).
 * Once the folder has stood at the span's head the copy follows the span both ways — a
 * back swipe that drags the level into the span and lets go fades and returns on the one
 * curve, with no step at the turn — and a level that reaches nothing resets the standing,
 * so the next opening climbs from nothing again. One drive per activity window, held by
 * MainActivity and read where its layer is drawn, off the level itself rather than a
 * state of it, as [FolderFieldBlur] is.
 *
 * The span's shape is struck again in 27.b.8.10.10, at the owner's device read and the frame
 * stepping that followed it. The first shape ran the fade linearly over the level's whole
 * last span, which tied the film to the close spring's slow tail: the spring spends some
 * hundred milliseconds crawling from a tenth of its level to a hundredth, so a pale blur
 * stood over Home long after the panel itself had left, and cleared in the single frame the
 * spring ended and the copy stood down — the step the owner read, the field's icons standing
 * a few pixels high through the tail and settling in that one frame. The fade now runs out
 * early, while the panel and the dim still stand: whole at the span's head, squared down
 * through it, and nothing at all from a tenth of the level down, so the tail crawls with no
 * film on it and the copy's standing down at no level takes nothing visible with it.
 *
 * The rise takes a ramp in 27.b.8.10.17, at the owner's word: until this build the copy
 * stood whole from the first frame of the rise, so the field snapped from sharp to fully
 * blurred behind the dim while the panel was still small. The copy's alpha is the product
 * of two shares now — the close's fade above and an opening ramp: the level's own share
 * of [RAMP_FULL], linear, climbed while the folder has not yet stood at the ramp's head
 * in this standing, and whole ever after until the level reaches nothing and resets it.
 * The sharp Home shows through the climbing copy, so the field reads as the blur sinking
 * in over the rise's first half and stands whole before the panel settles; the close
 * never sees the ramp, its share standing whole the whole way down, and the predictive
 * swipe — the same level under the finger — climbs and falls on the same product. The
 * ramp moves the copy's alpha alone, on the wrapper that already carries it: the blurred
 * layer under the wrapper reads nothing that moves and is restruck no more than it ever
 * was, the isolation 27.b.8.10.15 struck holding whole.
 */
internal class HomeFolderFieldFade {
    private var armed = false
    private var risen = false

    /** The blurred copy's alpha at [level]: the opening ramp's share times the close
     *  fade's — the ramp linear over the level's first [RAMP_FULL] until the folder has
     *  stood at its head in this standing, the fade whole above its span, squared down
     *  through it, and nothing from [FADE_GONE] down. */
    fun alpha(level: Float): Float {
        val now = level.coerceIn(0f, 1f)
        if (now <= 0f) { armed = false; risen = false; return 0f }
        if (now >= FADE_FULL) armed = true
        if (now >= RAMP_FULL) risen = true
        val ramp = if (risen) 1f else now / RAMP_FULL
        if (!armed) return ramp
        if (now <= FADE_GONE) return 0f
        val share = (now - FADE_GONE) / (FADE_FULL - FADE_GONE)
        return ramp * share * share
    }

    companion object {
        /** The head of the folder level's fade span: at and above it the close's fade stands whole. */
        const val FADE_FULL = .3f

        /** The foot of the fade span: at and below it the copy is already gone, while the panel and the dim still stand. */
        const val FADE_GONE = .1f

        /** The head of the opening ramp (27.b.8.10.17): the level by which the rising copy's alpha stands whole — and, both shares standing whole there, the level from which the copy covers the sharp Home entirely in either direction. */
        const val RAMP_FULL = .5f
    }
}

/**
 * How much harder the folder panel's glass bends the scene at its edge than the shared recipe
 * strikes it (27.b.8.8.10, the owner's word: with the box's face restored, the rim still bent the
 * icons around it less than the Duo's panel does). In the chain the recipe's strength is the
 * fused lens's refraction amount and nothing else — the band keeps its reach and no light moves
 * with it — so this multiplier, laid on the panel glass's own calls alone, moves only how far
 * the edge's sample is displaced. Every other surface keeps the recipe's own strength. The
 * panel makes the call itself since 27.b.8.10.0; until then the split layer in Home's window
 * made it, at the settled panel's posted place.
 */
internal const val PANEL_GLASS_REFRACTION_BOOST = 1.5f

/**
 * The folder panel's own glass blur, in dp (27.b.8.10.3, the owner's word: the folder's
 * backgrounds at the search's own low resolution). Until this build the panel's chain took
 * the field's share of the shared radius with the recipe's blur over it, so its frost stood
 * or fell with the panel blur setting and the recipe both. The panel's blur is its own now,
 * struck at the search panel's own depth — the measure Spotlight's panel took as its own
 * constant in 27.b.8.9.5 — and read at the panel's calls alone: the panel itself and the
 * lab's panel bench. The recipe, the band, the strength and every other surface keep theirs.
 * The depth eases a touch in 27.b.8.10.7, at the owner's device read of the standing folder:
 * 17 in place of the search's 20, the field behind the panel thinning by the same share
 * (see [FolderBackdrop.HOME_FIELD_SHARE]).
 */
internal const val FOLDER_PANEL_BLUR_DP = 17f

/**
 * The folder panel's own tint colour (27.b.8.10.8, the owner's word and the survey's
 * measure). Until this build the panel took the palette glass — the near-white colour
 * every surface shares (0xFFE8EFF2, luminance .93) — in Luminosity at the recipe's
 * alpha, with the lab's stored tint riding in over the recipe's word besides. A
 * near-white tint hauls the ground's luminance toward its own, and the darker the
 * ground the harder the haul: the survey read the panel's inside standing at 1.48 of
 * its ground where the Duo's own panel stands at 1.03. The panel's tint is its own
 * now, struck apart from the palette and the lab both: a middle grey, whose pull runs
 * toward the ground's own middle instead of toward white, at the light alpha struck
 * beside it. On the survey's model — the inside stands at (1 − a)·L + a·Lt of its
 * ground's luminance L, the tint's own luminance Lt beside it — the struck pair reads
 * ≈1.03–1.06 of the ground across the dark band the survey measured (L 59–81), ≈1.04
 * at its middle: the Duo's own measure. Every other surface keeps the palette tint
 * exactly as it stood, and no veil or second layer is laid to compensate — the word
 * itself is what changed. The alpha is the lab's folder word since 27.b.8.10.11
 * (GlassLab's BAKED_FOLDER_PANEL_TINT_ALPHA, read through the recipe): the .05 struck
 * here read too clear on the device, and the strength is the owner's to settle now,
 * at its baked .18 until the lab says otherwise.
 */
internal val FOLDER_PANEL_TINT = Color(0xFF808080)

/**
 * The ground a panel reads for its true glass, posted by the screen that records it
 * (27.b.8.8.5; the panel's own reading since 27.b.8.10.0).
 *
 * The screens that stand in the activity's own stack, outside the recording screen — the home
 * folder's panel and Spotlight — sample no backdrop of their own there, so the ground the
 * recording screen strikes (the sharp scene Home's layers record) is posted here, keyed by the
 * activity every life in the window hangs on, and read back by kind. The folder panel stood in
 * its own Dialog window until 27.b.8.10.0, where no backdrop can be sampled at all, and this
 * registry also carried the panel's posted place then: Home's window laid the true glass at
 * that place under the settled panel (the split glass, panel-split-glass-design.md), while the
 * panel's own fill lifted off it. The panel stands in this window now and lays its own glass,
 * so the place, the gate that read it, the lift and the layer are gone; the ground posting
 * stays. The library category's panel keeps its kind here still — it stands in its own window
 * with its painted fill, and follows only when its turn comes.
 */
internal object PanelGlass {
    enum class Kind { HOME, CATEGORY }

    private val backdrops = androidx.compose.runtime.mutableStateMapOf<Any, Pair<Kind, Backdrop>>()

    fun postBackdrop(owner: Any, kind: Kind, backdrop: Backdrop) {
        val post = kind to backdrop
        if (backdrops[owner] != post) backdrops[owner] = post
    }
    fun clearBackdrop(owner: Any) { backdrops.remove(owner) }
    /** The ground a panel of [kind] over [owner] samples, when the screen that strikes it stands. */
    fun backdrop(owner: Any?, kind: Kind): Backdrop? =
        owner?.let { backdrops[it] }?.takeIf { it.first == kind }?.second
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
