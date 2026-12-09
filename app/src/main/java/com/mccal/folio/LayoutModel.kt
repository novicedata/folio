package com.mccal.folio

/**
 * Jake's reference measures 76px dock artwork against 106px home artwork. With [legible] (a Tier B window, which scrolls: see
 * [TIER_A_MIN_HEIGHT]) a small Home icon does not drag the dock's down with it (23 dp under a 32 dp icon): it keeps [MIN_DOCK_ICON],
 * never past [DUO_DOCK_RATIO] of Home's icon.
 */
fun dockIconSize(homeIconSize: Float, legible: Boolean = false): Float {
    val ratio = homeIconSize * (76f / 106f)
    return if (legible) maxOf(ratio, minOf(MIN_DOCK_ICON, homeIconSize * DUO_DOCK_RATIO)) else ratio
}

/**
 * DUO_SPACING (see FeatureGate): measured on the Fold8 against an iPhone Duo, the dock's apps are about 80% of Home's
 * icons (Folio's 71.7% reads 14% small on the cover), and the cover's rows sit about 17% closer than the Duo's.
 * The dock ratio is a ceiling that never drops below [dockIconSize]; the row gain is capped and only spends free height.
 */
const val DUO_DOCK_RATIO = 0.80f
/** The cover's own share, re-measured off the Duo's own captures (27.b.8.4.14): dock apps of 144 px against 180 px Home apps. Inner rails keep [DUO_DOCK_RATIO]. */
const val DUO_PHONE_DOCK_RATIO = 0.80f
const val DUO_ROW_GAIN_CAP = 0.20f
/**
 * The most a row's pitch grows to, in dp: the Duo's measured 16.4 mm row pitch (tape photos, plus or minus 5 percent, so 17.2 mm
 * at most) over Android's nominal 0.15875 mm per dp (1 dp is 1/160 inch). On the Fold8 that is about 16.9 mm on the cover
 * (0.1558 mm per dp) and 17.9 mm on the inner screen (0.1651), the pitch's own 5 percent being wider than the density's error.
 * A window with more room than this gets another row (Automatic), or margins (a row count picked by hand), not taller rows.
 */
const val DUO_ROW_PITCH_MAX_DP = 108.5f
/**
 * Where a capped page's pitch gain stops, in dp: the Duo's own row pitch on the cover and the unfolded
 * landscape screen (296 px and 295 px of tape measurements, about 98.7 pt and 98.3 pt). A capped page's
 * rows were fitted to the window, so its free height is shared into the pitch up to here and no further;
 * the rest still goes to the margins. The measurement slots (27.b.8.7.46) struck the cover's filled
 * pitch at 97.8 pt, and the cap takes that measure.
 */
const val DUO_CAPPED_PITCH_MAX_DP = 97.8f
/**
 * How far a capped page sits below the balance the centering alone strikes, in dp: measured on the cover
 * (27.b.8.4.13), where the capped grid's first row centre, extrapolated at the page's own pitch, stood at
 * −256.0 from the screen's centre against the Duo's −254.9. The whole page moves — rows, dock and status
 * with it — so the origin the Duo's grid keeps is the one every capped page here keeps too. The drop is
 * struck on the centering term only: the line the page was fitted against (the bottom space) still caps
 * it, so on a window whose balance is already spent against that line the drop gives way instead of
 * pushing the page under its controls.
 */
const val DUO_CAPPED_ORIGIN_DROP_DP = 1f

/**
 * The Duo's Home grid on one measured window, struck as centre-based coordinates (27.b.8.7.49): every
 * value is a displacement from the window's own centre, in dp, from the owner's own measured
 * coordinates (the measurement slots, restored in the centre-anchor survey §2 — those are the canon).
 * [firstRowDy] is the centre of the first app row's icon — the tool strikes icon centres, not slot
 * centres (the slot reading stood every icon half the pitch-minus-icon difference above its struck
 * place, 27.b.8.7.51); the app rows follow at [rowPitch] a row from it. [centreDx] is where the
 * grid's centre sits: the stacked
 * grid's own centre on the cover and the upright screen, the whole two-page spread's centre unfolded.
 * The rail furniture keeps struck places of its own, independent of the grid's origin (27.b.8.7.52):
 * [dockCentreDy] is the centre of the dock the home slots struck — the side rail's bar on the cover
 * and unfolded, the bottom bar upright. [statusTopDy] is the top the rail column is placed by: both
 * restruck in 27.b.8.7.65 off fresh pixel scans of the Duo's own captures against Folio's, the
 * table's earlier rail values having stood a whole island's height too high (they were struck when
 * the column still opened with the capsule's furniture) with the stack stretched by its old spacing.
 * The values carry the column's top as the R4 stack now stands — its mode seat, its spacing and its
 * ring — and the stack above and below it follows at the stack's own struck spacing.
 * [statusDx] is the ring's own sideways centre. The table carried such a figure until 27.b.8.11.18
 * struck it out on the reading that the ring centred on the rail bar's lane by construction; the
 * clean Duo captures the owner brought in 27.b.8.11.20 (stills, not recordings) measure the ring
 * off that lane — a breath inside it on the cover, a breath outside it unfolded — so the figure
 * stands in the table again and the column shifts by the difference (see statusXOffsetShown in
 * HomeGeometry), while the dock keeps its lane untouched. The same stills restruck [statusTopDy]:
 * the .65 values were read off screen recordings, whose recording mark stands in the Duo's own
 * status area and pushed every reading down by its height — the stills put the stack some
 * 37 dp (cover) to 54 dp (unfolded) higher, and the tops below are the old ones raised by exactly
 * the stills' differences, the stack's own inside spacing untouched.
 * 27.b.8.11.24, on the owner's judgement of the stack on his own device: the upright and unfolded
 * tops go back to the .65 figures the stills had replaced, the cover's top is struck anew — so
 * the mode mark's top edge, at the size that build enlarges it to, stands on the first row's top
 * edge (firstRowDy less the icon's half, less the mark's seat allowance) — and the ring goes back
 * onto the rail lane's own centre on the cover and unfolded, so [statusDx] holds on the upright
 * screen alone now; its cover and unfolded figures stand in the table as the stills' record,
 * unread on those two windows (see statusXOffsetShown in HomeGeometry).
 * 27.b.8.11.29, on the owner's strike, the whole stack grows 1.2 times — the mode mark to
 * 22.5 dp in a 24 dp seat, the clock to 19.2 sp, the ring to 49.2 dp — and the tops above stand:
 * the column's top never moves, so the stack grows downward only. 27.b.8.11.30 restrikes it
 * at 1.1 times: the mark to 20.625 dp in a 22 dp seat, the clock to 17.6 sp, the ring to
 * 45.1 dp.
 */
internal data class DuoGridCoordinates(val rowPitch: Float, val firstRowDy: Float, val columnPitch: Float, val centreDx: Float,
    val statusTopDy: Float, val dockCentreDy: Float, val statusDx: Float)

/**
 * The measured windows whose Home grid is placed by [DuoGridCoordinates] instead of by the fit: the
 * Fold8's three postures, judged on the whole window (the box plus its bars), with 2 dp of slack for
 * the bars' reporting. Any other window keeps the fit untouched.
 */
internal fun duoGridCoordinates(windowWidth: Float, windowHeight: Float): DuoGridCoordinates? = when {
    kotlin.math.abs(windowWidth - 475f) <= 2f && kotlin.math.abs(windowHeight - 751f) <= 2f ->
        DuoGridCoordinates(98.1f, -253.2f, 87.7f, -44.1f, -283.8f, 44.4f, 185.0f) // the cover (the Duo at 466 x 678); the stack raised 5 px (1.9 dp) in 27.b.8.7.67 at the owner's strike, restruck off his clean stills in 27.b.8.11.20, and struck again in 27.b.8.11.24 (see the note on [statusTopDy] above)
    kotlin.math.abs(windowWidth - 704f) <= 2f && kotlin.math.abs(windowHeight - 932f) <= 2f ->
        DuoGridCoordinates(116.9f, -376.1f, 105.2f, 0.6f, -404.1f, 417.8f, 286.5f) // the inner screen upright (the Duo at 669 x 951); 27.b.8.11.33: the first row stands a swipe bar higher, on the owner's word — the Duo's own measure gives way here, the rail and the paddle standing exactly where they stood
    kotlin.math.abs(windowWidth - 932f) <= 2f && kotlin.math.abs(windowHeight - 704f) <= 2f ->
        DuoGridCoordinates(98.1f, -253.2f, 87.7f, -41.9f, -283.8f, 45.8f, 428.1f) // the inner screen unfolded (the Duo at 951 x 669); 27.b.8.11.33: the cover's own figures — the pitch, the first row and the rail top — so the opened screen reads as the cover
    else -> null
}

/**
 * How far the unfolded landscape page dots sit below the cover's centre-relative height (27.b.8.11.35):
 * the dots stand 30 dp above the box foot on every window (6 dp SNUG + half the 48 dp row), so the cover's
 * dots centre reads +329.5 from the screen centre (735 − 30 − 375.5) and the unfolded's +306 (688 − 30 − 352);
 * the difference is half the screens' height difference, (751 − 704) / 2. The strip drops by this much at
 * rest on the unfolded window only, so the dots centre reads the cover's +329.5 there too.
 */
const val DUO_UNFOLDED_DOTS_DROP_DP = 23.5f

/**
 * The measured unfolded window alone (932 x 704, the same key [duoGridCoordinates] judges it by):
 * the one window whose capped flag the re-layout pass at the foot of [homeGeometry] drops, so the
 * one window the capped verdict is carried into that pass for (27.b.8.11.18).
 */
internal fun isDuoUnfoldedWindow(windowWidth: Float, windowHeight: Float): Boolean =
    kotlin.math.abs(windowWidth - 932f) <= 2f && kotlin.math.abs(windowHeight - 704f) <= 2f

/**
 * The measured upright window alone (704 x 932, the same key [duoGridCoordinates] judges it by):
 * the one window whose ring keeps the table's own sideways figure — on the cover and unfolded
 * the owner's 27.b.8.11.24 strike puts the ring back on the rail lane's centre instead.
 */
internal fun isDuoUprightWindow(windowWidth: Float, windowHeight: Float): Boolean =
    kotlin.math.abs(windowWidth - 704f) <= 2f && kotlin.math.abs(windowHeight - 932f) <= 2f

/**
 * The card strike the widget page keeps in the unfolded pane (27.b.8.11.16): the page's card
 * heights — the widget height and the row pitch [todayCardSize] reads them by — struck off the
 * measured table's folded stand of the same cell, never off the pane's own window. The pane's
 * handed geometry is Home's strike for the unfolded window, whose asking is the fit's (its
 * capped flag is the thinnest of the three windows, and a tall controls space drops it in the
 * re-layout pass), so its widget height and row pitch came out of the fit's arithmetic — close
 * to the folded page's, never equal, and unsteady between two strikes of the same stand
 * (174.4 against 175.0 on the owner's trail, the pitch 96.2 against 96.5, where the cover
 * strikes 178.2 and 98.1 every time). A provider told the pane's measure draws the pane's
 * frame — the gallery's cloud against the folded page's rectangle — so where the page's cell
 * is a measured cell, its heights are the folded stand's own: the cover's row where the cell
 * is the cover's (87.7: the widget 178.2, the pitch 98.1), the upright screen's where the
 * cell is its (105.2: 215.8 and 116.9, its own page's strike). The widget height follows the
 * struck rows' own rule, two pitches less the rows' rest (2 * pitch − 18, see filledWidget).
 * Null where the cell is no measured cell: the pane keeps the handed strike untouched.
 */
internal fun duoWidgetCardStrike(cellWidth: Float): Pair<Float, Float>? {
    // The folded stands of the page on the measured windows, read off the table itself: the
    // cover and the upright inner screen. The unfolded row is the pane's own stand — the one
    // stand this strike is never read from.
    val foldedRows = listOf(duoGridCoordinates(475f, 751f), duoGridCoordinates(704f, 932f))
    val row = foldedRows.filterNotNull().firstOrNull { kotlin.math.abs(it.columnPitch - cellWidth) <= .01f } ?: return null
    return (2f * row.rowPitch - 18f) to row.rowPitch
}

/** The last home geometry's balance inputs, kept so the settings banner can show them while the Duo balance is tuned. */
internal object DuoBalanceDebug {
    @Volatile var line: String = ""
}
/**
 * The same for the unfolded screen held upright (the bottom dock bar): one Duo owner's inner screen measured 19.6 mm rows (plus
 * or minus 0.3 mm) there, with the icon still 9.9 mm, so the room goes to spacing. PROVISIONAL (one owner's setup): 19.9 mm over
 * 0.15875 mm per dp, and a gain of up to 30 percent over Folio's own pitch, which lands the rows on the iOS 27 UI Kit's
 * upright pitch (118 pt on a 951 pt screen) at the re-measured icon size. A design choice between the two measurements.
 */
const val DUO_PORTRAIT_ROW_PITCH_MAX_DP = 125.4f
const val DUO_PORTRAIT_ROW_GAIN_CAP = 0.30f

/**
 * The upright screen's column pitch, from the iOS 27 UI Kit's upright Duo screen: 105.2 pt (re-struck
 * off the measuring tool's slots in 27.b.8.7.58; 106.11 stood here before), kept as the fixed measure
 * it is on the Duo, the way its columns keep their rhythm whatever the screen. The upright grid takes
 * its width from the pitch, instead of from the dock's width, which the upright screen's bottom bar
 * does not use.
 */
const val DUO_PORTRAIT_COLUMN_PITCH_DP = 105.2f

/**
 * The phone-sized screen's column pitch, struck from the measurement slots (27.b.8.7.46): 87.7 pt.
 * The cover's grid width is four of these, pinned — it no longer falls out of the window's width
 * and the rail's width, so the rail can take its own struck measure (72 pt) without the columns
 * breathing with it; whatever window width is left over goes to the side margins.
 */
const val DUO_PHONE_COLUMN_PITCH_DP = 87.7f

/**
 * The unfolded screen's column pitch inside one group, the same slot sweep: 87.7 pt. An unfolded
 * page's grid is four of these, pinned the same way; with [DUO_FLAT_PANE_GAP_DP] between the two
 * groups, the pitch across the group boundary lands on the struck 132.6 pt.
 */
const val DUO_EXPANDED_COLUMN_PITCH_DP = 87.7f

/**
 * DUO_PANE_GAP (see FeatureGate): on the unfolded screen, how close the left page's grid sits to the right one's when the phone is
 * flat (44.9 dp between the two grids, so the column pitch across the group boundary lands on the Duo's struck 132.6 against its 87.7 inside a group), and the closest either grid may come to the
 * window's left edge. Partly folded ([bookFolded] true), the left page returns to the middle of the left half, so the two halves
 * separate across the crease. Returns the left pane box's origin in dp (the grid inside it starts 16 dp further in).
 */
const val DUO_FLAT_PANE_GAP_DP = 44.9f

/** The gap the upright bottom bar's foot keeps above the system's gesture bar zone: 3 px at the Fold8's density (27.b.8.7.62). */
const val DOCK_BAR_GESTURE_CLEARANCE_DP = 1.1f

/** The bottom dock bar packs its apps closer than the Side Bar does: the Duo's upright bar sits its apps 15 dp apart, so the bar lands on the Duo's measured length instead of stretching past it. */
const val DUO_BOTTOM_DOCK_GAP_DP = 15f

/** Corner of the upright bottom bar, as a share of the bar's height (the Duo's is about a third of it). */
const val DUO_BOTTOM_DOCK_RADIUS_FRACTION = 0.34f

/** Corner of the Side Bar dock, as a share of its width (the Duo's is about a third of it, like every Duo bar). */
const val DUO_RAIL_RADIUS_FRACTION = 0.33f

fun expandedLeftPaneOrigin(windowWidthDp: Float, homeWidthDp: Float, gridWidthDp: Float, duoPaneGap: Boolean = false, bookFolded: Boolean = false): Float {
    val centeredInLeftHalf = (windowWidthDp / 2f - gridWidthDp) / 2f - 16f
    if (!duoPaneGap || bookFolded) return centeredInLeftHalf
    val rightGridStart = windowWidthDp - homeWidthDp + 16f
    val duoGridStart = (rightGridStart - DUO_FLAT_PANE_GAP_DP - gridWidthDp).coerceAtLeast(16f)
    return maxOf(centeredInLeftHalf, duoGridStart - 16f)
}

data class LayoutPreset(
    val iconSize: Float = 66f,
    val rowGap: Float = 8f,
    val dockWidth: Float = 68f,
    val dockPosition: Float = 0.56f,
    val dockAlignToGrid: Boolean = true,
    /** Home Screen & Dock › Dock: per screen, like the other values here. */
    val dockPlacement: DockPlacement = DockPlacement.AUTOMATIC,
    /** Home Screen & Dock › Status: level with the first row of apps, or at [statusPosition]. */
    val statusAlignToGrid: Boolean = true,
    /** 0 = the top of the screen, 1 = as low as it goes while the dock still fits under it. */
    val statusPosition: Float = 0f,
    /**
     * Space between columns. [DEFAULT_COLUMN_GAP] is Folio's own spacing for each screen; every dp more shrinks the icons
     * by that much (the grid can't grow past the window), every dp less narrows the columns so apps sit closer.
     */
    val columnGap: Float = DEFAULT_COLUMN_GAP,
    /** Extra space between dock apps, on the Side Bar and in the bottom bar. */
    val dockSpacing: Float = 0f,
    /** Height of the widget rows, as a share of Folio's own for the screen. */
    val widgetScale: Float = 1f,
    /** Home Screen & Dock › Position › Apps › Top: the page starts at the top instead of centered in the free space. */
    val pageTop: Boolean = false,
    /**
     * Home Screen & Dock › Dock › Size: how big the dock's apps are, as a share of Folio's own for the screen (1 = as before).
     * Larger sizes grow only as far as the dock's room allows, so a small window never overflows and a tablet gets the most.
     */
    val dockSize: Float = 1f,
    /** Home Screen & Dock › Dock › Center on the side: the Side Bar dock sits in the middle of the free height beside the page. */
    val dockCentered: Boolean = false,
    /**
     * Home Screen & Dock › Dock › Fit more dock apps. Off by default: a Side Bar dock place is never shorter than 48 dp, the
     * smallest comfortable touch target, so a short screen shows fewer places. On, a place may shrink to [COMPACT_DOCK_PITCH] and
     * the icons shrink with it, so more places fit.
     */
    val dockCompact: Boolean = false,
) {
    fun sanitized() = copy(
        iconSize = iconSize.coerceIn(40f, 68f),
        rowGap = rowGap.coerceIn(0f, 28f),
        dockWidth = dockWidth.coerceIn(56f, MAX_DOCK_WIDTH),
        dockPosition = dockPosition.coerceIn(0f, 1f),
        statusPosition = statusPosition.coerceIn(0f, 1f),
        columnGap = columnGap.takeIf { it.isFinite() }?.coerceIn(8f, 40f) ?: DEFAULT_COLUMN_GAP,
        dockSpacing = dockSpacing.takeIf { it.isFinite() }?.coerceIn(0f, 24f) ?: 0f,
        widgetScale = widgetScale.takeIf { it.isFinite() }?.coerceIn(.8f, 1.25f) ?: 1f,
        dockSize = dockSize.takeIf { it.isFinite() }?.coerceIn(MIN_DOCK_SIZE, MAX_DOCK_SIZE) ?: 1f,
    )
}

/** The Side Bar dock is 56 to this wide; the Size setting widens it with its apps (see [dockWidthForSize]). */
/** The least a Side Bar dock place may measure: 48 dp is the comfortable touch target, 40 dp is what Fit more dock apps allows. */
const val STANDARD_DOCK_PITCH = 48f
const val COMPACT_DOCK_PITCH = 40f
const val MAX_DOCK_WIDTH = 104f
const val MIN_DOCK_SIZE = .8f
const val MAX_DOCK_SIZE = 1.6f

/** The dock's width for a Size: Folio's 68 dp at 100%, then as much wider or narrower as the dock's apps (about 47 dp) are. */
fun dockWidthForSize(size: Float): Float = (68f + 47.3f * (size - 1f)).coerceIn(56f, MAX_DOCK_WIDTH)

const val DEFAULT_COLUMN_GAP = 16f
/** Narrowest column (dp) when app names show, so common names fit on one line. */
const val MIN_LABELED_COLUMN = 64f
/** Rows picked by hand (Rows › 5, 6 or 7) shrink icons to fit, but never below this, so labels stay readable. */
const val MIN_ROWS_ICON = 48f
/** The smallest widget row, and the smallest icon Home shrinks to before it gives up and last-resorts to [LAST_RESORT_ICON]. */
const val MIN_WIDGET_HEIGHT = 88f
const val MIN_ROW_ICON = 40f
/** Only when four rows cannot fit any other way (a window of Tier A height under its page controls): rows stay at least 48 dp tall. */
const val LAST_RESORT_ICON = 32f
/**
 * On a Tier B window the dock's icons keep at least this (see [dockIconSize]): 0.717 of a small Home icon is a speck
 * (23 dp under a 32 dp icon), and the places they sit in are 48 dp or more anyway.
 */
const val MIN_DOCK_ICON = 35f
/**
 * A window shorter than this is Tier B (ADP-5): its page scrolls rather than fit. A stacked page there stops shrinking its icons at
 * [MIN_ROW_ICON] (a flip's cover screen had 32 dp icons and a 23 dp dock) and lets the last row scroll. Tier A must fit without scrolling.
 */
const val TIER_A_MIN_HEIGHT = 480f
/** Narrowest column of a short window's two-column Home: an icon at [MIN_ROW_ICON] with its 8 dp each side. */
const val MIN_SPLIT_CELL = 56f

/** The page controls under Home: the 48 dp touch targets of the strip plus the 6 dp under them (FolioTouch.MIN + FolioSpace.SNUG). */
const val HOME_STRIP_RESERVE_DP = 54f
/** The same with the Preview bar above it (measured 114 dp on the emulator, plus the 12 dp gap kept above it). */
const val HOME_PREVIEW_RESERVE_DP = 126f

/**
 * The space the page controls take under Home: the strip, and the Preview bar until Folio is the Home app; more if measured so.
 * The Preview bar's space is kept while Home is edited or an icon is dragged (when the bar is hidden) on purpose: freeing it would
 * resize every icon under the finger the moment a drag starts. The cost is smaller icons before Folio is the Home app.
 */
fun homeControlsSpace(isDefaultHome: Boolean, measuredDp: Float): Float =
    if (isDefaultHome) maxOf(HOME_STRIP_RESERVE_DP, measuredDp) else maxOf(HOME_PREVIEW_RESERVE_DP, measuredDp + 12f)

/** What Today View keeps clear under its last widget at least: the room that has always been enough above the page dots. */
const val TODAY_BOTTOM_PADDING_DP = 96f
/** The breathing room kept between Today View's last widget and the page controls when the controls need more than that. */
const val TODAY_CONTROLS_GAP_DP = 16f

/**
 * How far above the window's bottom edge Today View's last widget stops when scrolled to the end. Today View scrolls under the page
 * controls (its bottom edge fades), but its end must rest above them: a fixed 96 dp cleared the strip, not the Preview bar (126 dp,
 * more at large text) that sits above it until Folio is the Home app, so at a short window and a large font the last widget ran
 * under "Use as Home". Never less than 96 dp, so Home that is already the default looks exactly as before.
 */
fun todayBottomPadding(isDefaultHome: Boolean, measuredDp: Float): Float =
    maxOf(TODAY_BOTTOM_PADDING_DP, homeControlsSpace(isDefaultHome, measuredDp) + TODAY_CONTROLS_GAP_DP)

/**
 * How far the edit bar's + and Edit pills reach from the window's edge at the default text size, in dp (measured on the fold
 * AVD's inner display: the Edit pill ends 122 dp in). Grows with the text size, because the pills hold text.
 */
const val JIGGLE_BAR_CLUSTER_DP = 124f

/** How long the Undo pill stays after a change to Home, in ms. */
const val UNDO_PILL_MS = 5000L

/**
 * Whether the edit bar sits beside the page rather than above its first row: the upright unfolded window keeps its grid centered
 * with the dock as a bottom bar, so the grid starts further from the window's edge than the bar's pills reach. Judged from
 * window width, grid width and text size only.
 */
fun jiggleBarBesideGrid(horizontalDock: Boolean, dockBesideRail: Boolean, windowWidth: Float, gridWidth: Float, fontScale: Float): Boolean =
    horizontalDock && !dockBesideRail && (windowWidth - gridWidth) / 2f >= JIGGLE_BAR_CLUSTER_DP * fontScale.coerceAtLeast(1f)

/**
 * The room Home keeps under the + / Edit / Done bar in edit mode: only what the bar needs above the first row, none when the bar
 * sits in the strip beside the page. The bar is at the top in every posture; an unfolded window passes the smaller JIGGLE_BAR_BOTTOM_UNFOLDED. Pushing a grid down that has no spare height
 * (F01, 27 Oct sweep) leaves its last row under the dock.
 */
fun jiggleBarRoom(barBottom: Float, contentTop: Float, besideGrid: Boolean): Float =
    if (besideGrid) 0f else (barBottom - contentTop).coerceAtLeast(0f)

enum class DockPlacement {
    /** Side Bar, or a bar along the bottom when a regular-size screen is upright (iPhone Duo). */
    AUTOMATIC,
    SIDE,
    /** Along the bottom wherever it fits: short landscape phone screens keep the Side Bar so every row stays full size. */
    BOTTOM;
    companion object { fun parse(name: String?) = entries.firstOrNull { it.name == name } ?: AUTOMATIC }
}

data class HomeGeometry(
    val expanded: Boolean,
    val homeWidth: Float,
    val gridWidth: Float,
    val iconSize: Float,
    val rowHeight: Float,
    val widgetHeight: Float,
    val contentTop: Float,
    val dockTop: Float,
    val dockHeight: Float,
    val dockRowHeight: Float,
    /** Short, wide windows: the page's rows are laid out as two 4-column halves side by side. */
    val splitColumns: Boolean = false,
    val cellWidth: Float = gridWidth / 4f,
    val zoneGap: Float = 0f,
    /** Tall, roomy windows (the unfolded screen in portrait): one centered page with the dock as a bar along the bottom. */
    val horizontalDock: Boolean = false,
    /** The bottom dock was chosen on a phone-sized screen: it sits under the grid, beside the status Side Bar. */
    val dockBesideRail: Boolean = false,
    val dockBarHeight: Float = 0f,
    /** Where the status Side Bar starts. */
    val statusTop: Float = contentTop,
    /** App rows this layout was made for (see [visibleHomeRows]), and how many would fit this window. */
    val appRows: Int = BASE_APP_ROWS,
    val fitAppRows: Int = BASE_APP_ROWS,
    /** The space under each row's label, after any tightening for extra rows. */
    val rowGap: Float = 8f,
    /** Columns narrower than the grid (a smaller Space between columns): where the first one starts. */
    val columnsInset: Float = 0f,
    /** The bottom dock bar's distance between apps. */
    val dockPitch: Float = 0f,
    /** The most width the bottom dock bar can have in this window; a bar with more apps than fit scrolls. 0 = not measured. */
    val dockBarRoom: Float = 0f,
    /** The size of the apps in the dock (and the bar). Equal to [dockIconSize] unless DUO_SPACING made them larger. */
    val dockIcon: Float = dockIconSize(iconSize),
    /**
     * How many of the dock's places the Side Bar shows whole: as many as stack at 48 dp in the room it has (never fewer than four).
     * A dock holding more shows its first places and keeps the rest saved, like the iPhone's dock, which never shows half an icon.
     */
    val dockShownSlots: Int = MAX_DOCK_SLOTS,
    /** The drawn size of the Discover and All Apps glyphs beside the page dots: see [pageControlGlyph]. */
    val controlGlyph: Float = PAGE_CONTROL_GLYPH,
    /** The page scrolls under the controls at its foot (Tier B), so they sit on a glass shelf instead of floating over its content. */
    val controlShelf: Boolean = false,
    /**
     * The rest between an icon and its name on this window, the Duo's own per screen (see [duoLabelGap]).
     * The default is the 9 dp every screen stood at before the per-screen strike (27.b.8.4.10), so a
     * geometry built without the strike keeps it.
     */
    val labelGap: Float = 9f,
    /**
     * Centre-based placement (27.b.8.7.49): on a measured Duo window the grid is placed by the struck
     * coordinates ([DuoGridCoordinates]) — the row pitch and the page's top are the coordinates
     * themselves, not what the fit makes of the window's height. Off everywhere else.
     */
    val coordinateMode: Boolean = false,
    /**
     * Where the grid's centre sits in dp from the window's centre, struck by the coordinates: the
     * stacked grid's own centre, or the unfolded spread's. Only read when [coordinateMode] is on;
     * the pager section moves the pages so the centre lands here.
     */
    val contentCenterDx: Float = 0f,
)

/** The quiet glyph size beside the page dots on a window with room, as it has always been. */
const val PAGE_CONTROL_GLYPH = 17f

/**
 * A window that scrolls (Tier B, a flip's cover) draws its small icons larger too, so the glyphs beside the page dots stay readable
 * when the rest of Home is reflowed. The touch target stays [FolioTouch.MIN] either way; only the drawing grows, and never past it.
 */
const val PAGE_CONTROL_GLYPH_LEGIBLE = 22f

fun pageControlGlyph(legible: Boolean): Float = if (legible) PAGE_CONTROL_GLYPH_LEGIBLE else PAGE_CONTROL_GLYPH

/**
 * Where Home's cells (4 columns, [GRID_ROWS] rows) draw on a page. Stacked: one 4-column grid whose first two rows are the
 * half-height widget rows. Two columns (short, wide windows): rows before [splitRow] on the left and the
 * rest on the right, like a stacked iOS layout rearranging into two columns when there's width for it.
 */
data class HomeCellLayout(val cellWidth: Float, val topPitch: Float, val rowHeight: Float, val splitRow: Int?, val zoneGap: Float,
    val widgetsOnTop: Boolean = true, val inset: Float = 0f) {
    /** Rows 0–1 are widget-height halves, except on a page with no widgets up there (then they're app rows). */
    fun pitch(row: Int) = if (row < 2 && (splitRow == null || widgetsOnTop)) topPitch else rowHeight
    private fun onRight(row: Int) = splitRow != null && row >= splitRow
    fun x(column: Int, row: Int) = inset + (if (onRight(row)) 4f * cellWidth + zoneGap else 0f) + column * cellWidth
    fun y(row: Int) = ((if (onRight(row)) splitRow!! else 0) until row).fold(0f) { sum, r -> sum + pitch(r) }
    fun spanHeight(row: Int, rows: Int) = (row until row + rows).fold(0f) { sum, r -> sum + pitch(r) }
    fun height(rows: Int) = if (splitRow == null) spanHeight(0, rows) else maxOf(spanHeight(0, splitRow), spanHeight(splitRow, rows - splitRow))

    companion object {
        /**
         * [widgets] are (row, spanY) of the page's widgets; a widget is never cut across the two halves. Two columns keep
         * four app rows split between the halves; extra rows (More rows) continue in the right half after its rows.
         */
        fun forPage(geometry: HomeGeometry, widgets: List<Pair<Int, Int>>): HomeCellLayout {
            // A page with no widgets has no widget rows for its first two rows to halve: they are app
            // rows like the rest, so the row pitch itself rules them. Left to the widget height, a
            // capped cover page without widgets split its rows — the first two gaps at the widget
            // height's frozen, un-gained pitch (92.7) and the rest at the gained pitch (99) — where a
            // page with widgets, whose first app rows hang under the widget, showed no split
            // (27.b.8.4.11, the device check of 27.b.8.4.10). Pages with widgets are untouched.
            val topPitch = if (widgets.isEmpty()) geometry.rowHeight else (geometry.widgetHeight + 18f) / 2f
            val split = if (!geometry.splitColumns) null else
                // Like iPhone Duo's Home: widgets top-left with two app rows under them, the other app rows on the right.
                (if (widgets.any { it.first < 2 }) listOf(4, 2, 3) else listOf(3, 4, 2))
                    .firstOrNull { s -> widgets.none { (row, span) -> row < s && row + span > s } }
            return HomeCellLayout(geometry.cellWidth, topPitch, geometry.rowHeight, split, geometry.zoneGap,
                widgetsOnTop = widgets.any { it.first < 2 }, inset = geometry.columnsInset)
        }
    }
}

/** Advance old defaults without changing individually tuned values. */
fun upgradePreset(preset: LayoutPreset, schema: Int, expanded: Boolean): LayoutPreset = when {
    schema < 2 -> preset.copy(
        iconSize = if (preset.iconSize == if (expanded) 58f else 54f) 66f else preset.iconSize,
        rowGap = if (preset.rowGap == 12f) 8f else preset.rowGap,
        dockWidth = if (preset.dockWidth == 64f) 68f else preset.dockWidth,
    )
    schema == 2 && preset.iconSize == 60f -> preset.copy(iconSize = 66f)
    else -> preset
}

/** Android's medium window width class starts here (window size classes: 600, 840, 1200, 1600 dp). */
const val ANDROID_MEDIUM_WIDTH_DP = 600f

/**
 * Folio's own fit rules beside Android's classes (ADP-3): each is the number a layout was measured against, named
 * so a change is made once. Compared after multiplying by `classScale` where the call site already does.
 */
/** Wide enough for two Home panels side by side: the expanded Home, Discover's expanded dock. */
const val EXPANDED_HOME_MIN_WIDTH_DP = 650f
/** Below this height the dock and status rail draw their compact form. */
const val COMPACT_DOCK_MAX_HEIGHT_DP = 500f
/** Today View puts its widgets in two columns from this width. */
const val TODAY_TWO_COLUMN_MIN_WIDTH_DP = 560f

/**
 * Folio's own height for the regular Home layout, not an Android size class (Android's medium height starts at
 * 480 dp): Home's widget row, four app rows, status and dock need about this much. The unfolded screen clears it in
 * either rotation; the cover in landscape (~475 dp) doesn't.
 */
const val HOME_REGULAR_MIN_HEIGHT_DP = 560f

/**
 * Whether a window gets Folio's regular Home layout (like an iOS regular size class in both dimensions): Android's
 * medium width and Folio's own [HOME_REGULAR_MIN_HEIGHT_DP]. Never a device, display or orientation check.
 * [classScale] converts to dp at the phone's own density (see [classScale]), so a changed display size can't turn a
 * phone-sized screen into a tablet one.
 */
/**
 * Which of Home's saved layouts a window uses. The cover and any window too small to be "expanded" use the cover's
 * ([COVER]); an expanded window uses the inner screen's, and an upright one ([INNER_UPRIGHT], taller than wide) uses its
 * own only if the person made one (see [LauncherState.portrait]), else the inner screen's, as it always has.
 */
enum class LayoutScreen { COVER, INNER, INNER_UPRIGHT }

/**
 * What a new Folio starts with for a screen (McCal 25 Oct 2026, after the iPhone and iPad pictures: they pack apps from the top and leave
 * the free space at the bottom). A phone-size window starts with the page at the top; the open screens keep the page centered. A saved
 * layout keeps what it has, and Reset this layout goes back to this.
 */
fun defaultPreset(screen: LayoutScreen): LayoutPreset = if (screen == LayoutScreen.COVER) LayoutPreset(pageTop = true) else LayoutPreset()

/** The one rule for which layout a window of this size gets; Home, Discover and Settings all ask it. */
fun layoutScreenFor(widthDp: Float, heightDp: Float, classScale: Float = 1f): LayoutScreen =
    if (widthDp * classScale >= EXPANDED_HOME_MIN_WIDTH_DP && heightDp * classScale >= HOME_REGULAR_MIN_HEIGHT_DP)
        (if (heightDp > widthDp) LayoutScreen.INNER_UPRIGHT else LayoutScreen.INNER) else LayoutScreen.COVER

/**
 * The Duo sizes, measured from the iPhone Duo references (step 11 of the floating-rail plan) and re-measured
 * against the 2026-11-30 Duo device recordings, kept as the fixed measures they are on the Duo itself:
 * on an inner screen the app icon is 60.5 pt and the Side Bar dock 72.9 pt wide; on a phone-sized screen
 * the icon is 60 pt and the dock 72.0 pt. (The dock widths were restruck by the measurement slots in
 * 27.b.8.7.46 — the earlier 74.6/74.7 had read the rail's glass edge into the measure.) The sizes never follow the window — a larger screen only
 * leaves more of the wallpaper around the same layout. The icon sizes were restruck in 27.b.8.4.14: the
 * first report had read the light band and shadow into the tile (194 px wide where the hard edge is 180),
 * which stood as 64.7 on the cover and 62 inside; the Duo's own captures give 180 px of 1398 on the cover
 * (60.0, the owner's own measure of his Duo agreeing) and tiles of 179–189 px inside (about 60.5). The
 * pitches, struck from centres, were never off.
 */
const val DUO_INNER_ICON_DP = 60.5f
const val DUO_INNER_DOCK_WIDTH_DP = 72.9f
const val DUO_PHONE_ICON_DP = 60f
const val DUO_PHONE_DOCK_WIDTH_DP = 72.0f

/**
 * The Duo's rest between a Home icon and its name, per screen, re-measured posture by posture off the
 * Duo's own captures (27.b.8.4.10): about 5 pt on the cover and the wide inner screen, about 11 upright,
 * where the Duo leaves its names a longer rest. The 27.b.8.4.7 strike had taken one figure for every
 * posture (the re-audit's 10.5–11.8, which matched none of them) and padded every tile by the same 9 dp,
 * which left the cover and the wide screen about 4 dp too wide and the upright screen still short.
 * The padding is the whole of the lever: a tile's column starts at its cell's top, so the padding lands
 * in the ink gap one for one, in every posture alike.
 */
fun duoLabelGap(screen: LayoutScreen): Float = if (screen == LayoutScreen.INNER_UPRIGHT) 11f else 5f

/**
 * The seam for the Duo sizing work (steps 10-12 of the floating-rail plan): when the rail floats, a size
 * field still at Folio's default takes the Duo's fixed measure (see the DUO_ sizes above) — the layout is
 * laid over the screen at the Duo's own size, and whatever screen is left over stays wallpaper. A size
 * the user has set keeps their value, and functional settings (rows, labels, slots, placement) keep
 * coming from the preset either way. With floating off the preset is returned untouched.
 */
internal fun duoSizedPreset(p: LayoutPreset, floating: Boolean, width: Float, height: Float, classScale: Float = 1f): LayoutPreset {
    if (!floating) return p
    val defaults = LayoutPreset()
    if (p.iconSize != defaults.iconSize && p.dockWidth != defaults.dockWidth) return p
    val inner = fitsRegularHomeLayout(width, height, classScale)
    // 27.b.8.11.33: the unfolded window wears the cover's icon. Its window is regular, but its grid,
    // its ring and its row pitch are struck off the cover's table now, so the icon is the cover's 60,
    // not the inner 60.5 — the upright window keeps the inner figure, and a wide window that is not
    // regular was the phone figure already. The dock keeps its own width either way (see below).
    val innerLandscape = inner && width > height
    var out = p
    if (p.iconSize == defaults.iconSize) out = out.copy(iconSize =
        (if (innerLandscape) DUO_PHONE_ICON_DP else if (inner) DUO_INNER_ICON_DP else DUO_PHONE_ICON_DP).coerceIn(40f, 68f))
    if (p.dockWidth == defaults.dockWidth) out = out.copy(dockWidth =
        (if (inner) DUO_INNER_DOCK_WIDTH_DP else DUO_PHONE_DOCK_WIDTH_DP).coerceIn(56f, MAX_DOCK_WIDTH))
    return out
}

/**
 * The preset Home and Discover actually run with: the icon size and the dock width always come from the Duo
 * fractions for the window, never from a stored value. A settings slider writes those fields into the saved
 * preset the moment it is touched, and [duoSizedPreset] then keeps them as "the user's own size" forever —
 * on the Duo path the sizes are fixed values, so the stored ones are first reset to the defaults the seam
 * derives from. Every other field keeps its saved value.
 */
internal fun duoRuntimePreset(p: LayoutPreset, width: Float, height: Float, classScale: Float = 1f): LayoutPreset =
    duoSizedPreset(p.copy(iconSize = LayoutPreset().iconSize, dockWidth = LayoutPreset().dockWidth), true, width, height, classScale)

fun fitsRegularHomeLayout(widthDp: Float, heightDp: Float, classScale: Float = 1f) =
    widthDp * classScale >= ANDROID_MEDIUM_WIDTH_DP && heightDp * classScale >= HOME_REGULAR_MIN_HEIGHT_DP

/**
 * Whether a configuration change actually moved the walls: a fold, an unfold, a rotation or a resize, rather than
 * something like a font-scale or theme change that leaves the window where it was. A few dp of difference is the
 * system bars coming and going, not a new screen.
 */
fun windowChangedShape(was: Pair<Int, Int>?, now: Pair<Int, Int>, slack: Int = 8): Boolean =
    was != null && (kotlin.math.abs(was.first - now.first) > slack || kotlin.math.abs(was.second - now.second) > slack)

/** Current density over the device's own ([stableDpi]); 1 when either is unknown. */
fun classScale(densityDpi: Int, stableDpi: Int): Float =
    if (densityDpi <= 0 || stableDpi <= 0) 1f else densityDpi.toFloat() / stableDpi

/**
 * The space Home keeps under the Side Bar dock for [count] round controls at the bottom of the rail, drawn in
 * LauncherScreen as a column of dock-sized circles with [FolioSpace.SMALL] between them and [FolioSpace.SNUG] under
 * them, plus a 10 dp gap above (the same gap the dock keeps under the status). Never less than the 28 dp kept with none.
 */
fun railControlsReserve(count: Int, homeIconSize: Float): Float {
    if (count <= 0) return 28f
    // Each circle is drawn at the dock icon's size but takes a whole touch target (CircleControl enlarges it to 48 dp), so the
    // stack is that tall: reserving only the drawn size left the Today View's arrow over the dock's last app on a short window.
    val stack = count * maxOf(dockIconSize(homeIconSize), FolioTouch.MIN.toFloat()) + (count - 1) * FolioSpace.SMALL
    return maxOf(28f, FolioSpace.SNUG + stack + 10f)
}

/**
 * How many apps the dock holds: four, or more if the person asks. Up to [STANDARD_DOCK_SLOTS] on any window; a tall one has
 * room for more, up to [MAX_DOCK_SLOTS] (see [dockCapacity]). [MAX_DOCK_SLOTS] is also what is saved, restored and imported.
 */
const val MIN_DOCK_SLOTS = 4
const val STANDARD_DOCK_SLOTS = 6
const val MAX_DOCK_SLOTS = 9

/**
 * How many places the dock may have in a window [heightDp] tall: what the Side Bar can stack under the status rail and above
 * the page controls (about 250 dp together, and 16 dp of padding) at one dock app's pitch (its icon and 8 dp, never under the 48 dp a place needs), never fewer than [STANDARD_DOCK_SLOTS] so no window
 * loses what it had, never more than [MAX_DOCK_SLOTS]. A 780 dp window takes nine, a 740 dp one eight, a 700 dp one seven.
 */
fun dockCapacity(heightDp: Float, homeIconSize: Float, dockSize: Float = 1f): Int =
    ((heightDp - 266f) / (dockIconSize(homeIconSize) * dockSize + 8f).coerceAtLeast(STANDARD_DOCK_PITCH)).toInt().coerceIn(STANDARD_DOCK_SLOTS, MAX_DOCK_SLOTS)

fun homeGeometry(width: Float, height: Float, preset: LayoutPreset, labels: Boolean, statusHeight: Float = 0f, labelHeight: Float = 20f, inLibrary: Boolean = false, homeBottomSpace: Float = 44f,
    /** How many round controls (back to Home) sit at the bottom of the rail on the page shown now: 0 or 1. */
    railControls: Int = 1,
    /** The same on the Home pages. They anchor the dock, so swiping to a page with one more control moves it only to fit. */
    homeRailControls: Int = railControls,
    /** See [fitsRegularHomeLayout]: size classes are judged at the phone's own density. */
    classScale: Float = 1f,
    /** App rows to lay out (More rows); the result's [HomeGeometry.fitAppRows] says how many fit this window. */
    appRows: Int = BASE_APP_ROWS,
    /** A book-style fold down the middle of the window: the Home half stays on its side of it. */
    foldAtCenter: Boolean = false,
    /** Rows › Automatic: space left under the last row that fits is shared between the rows (up to 12 dp each). */
    fillSpace: Boolean = false,
    /** Dock apps (see [MIN_DOCK_SLOTS]); the dock gets as many touch targets as it has slots. */
    dockSlots: Int = MIN_DOCK_SLOTS,
    /**
     * A widget fills exactly two app rows (`2 * row - 18`), so the top rows have the same pitch as every other row on a
     * page with a widget or without one, and the dock, which starts where row 2 does, lines up on every page. Widget
     * Size has no job then (the widget is as tall as two rows). Off: the widget keeps the height Widget Size gives it.
     */
    widgetsFillRows: Boolean = false,
    /**
     * Rows were picked by hand (Rows › 5, 6 or 7): when the rows don't fit even with the space under labels tightened, the icons
     * get smaller (down to [MIN_ROWS_ICON]) instead of the page scrolling. Automatic and Rows › 4 never shrink icons for rows.
     */
    shrinkIconsForRows: Boolean = false,
    /**
     * DUO_SPACING: dock apps up to [DUO_DOCK_RATIO] of Home's icons where the dock has the room, and on a phone-sized
     * window (not the unfolded screen, not split columns) with the usual four rows, rows spaced out by up to
     * [DUO_ROW_GAIN_CAP] when the window has free height. Off: exactly today's geometry.
     */
    duoSpacing: Boolean = false,
    /**
     * The space the page controls really take under Home (see [homeControlsSpace]); [homeBottomSpace] is only the base the layout
     * is measured for. When the usual four app rows would end under the controls at the base, the window is laid out again for
     * this space, so a short window never clips its last row. Windows that already clear the controls are laid out as before.
     */
    controlsSpace: Float = 0f,
    /**
     * The window's own bars above and below the box this geometry fills (the box is padded by them, so they are
     * outside [height]): a Duo-balanced page is centered on the screen the person sees, bars included. Zero when
     * the caller has no screen to speak of (previews, tests).
     */
    topInset: Float = 0f,
    /** See [topInset]: the bar below the box. */
    bottomInset: Float = 0f,
    /** See [topInset]: the bars beside the box. The whole window is the box plus all four bars, which
     *  is the measure the struck coordinates are judged on. */
    leftInset: Float = 0f,
    /** See [leftInset]. */
    rightInset: Float = 0f,
    /**
     * The capped verdict struck on the measured unfolded window by the pass that laid it out at its base
     * bottom space, handed down to the re-layout pass at the foot of this function (27.b.8.11.18): that
     * pass reads the fit off the controls' real space, where the unfolded window's fit no longer clears
     * five rows, so its capped flag — the thinnest of the three windows — falls there and takes the
     * struck coordinates with it. Only that pass is ever handed the verdict, and only for that window;
     * every other call leaves it down and the flag is judged on the fit alone, exactly as before.
     */
    cappedHeld: Boolean = false): HomeGeometry {
    val bottomSpaceIn = homeBottomSpace
    val baseBottomSpace = bottomSpaceIn
    val p = duoSizedPreset(preset.sanitized(), true, width, height, classScale)
    val slots = dockSlots.coerceIn(MIN_DOCK_SLOTS, MAX_DOCK_SLOTS).toFloat()
    // Unfolded Duo layout only with regular size both ways; the cover in landscape is still compact.
    // Two Duo panels side by side need a window wider than tall. Taller than wide (portrait), iPhone Duo keeps one
    // centered Home page with the dock as a horizontal bar: the only pose where Apple keeps horizontal bars.
    val regular = fitsRegularHomeLayout(width, height, classScale)
    val tallRegular = regular && height > width
    // Landscape phone screens keep the Side Bar dock: a bottom bar would take too much of a short screen.
    val horizontalDock = when (p.dockPlacement) {
        DockPlacement.AUTOMATIC -> tallRegular
        DockPlacement.SIDE -> false
        // Short windows (split screen, pop-up windows) keep the Side Bar too, so the page still fits above the bar.
        DockPlacement.BOTTOM -> regular || (height > width && height >= HOME_REGULAR_MIN_HEIGHT_DP)
    }
    // The status Side Bar floats over the page and never reserves its strip: a bottom dock has nothing to sit
    // beside, so the page and the bar use the whole width (less its margins) — the geometry Full-width Home
    // always had, now the only geometry. The app grid still keeps its own lane clear of the bar (below).
    val dockBesideRail = false
    val fullWidth = horizontalDock && !tallRegular
    val expanded = width * classScale >= 650f && height * classScale >= HOME_REGULAR_MIN_HEIGHT_DP && !tallRegular
    val homeWidth = if (expanded) minOf(460f, width * 0.56f, if (foldAtCenter) width / 2f else Float.MAX_VALUE) else width
    // The upright screen's bar holds the Home apps at their own size (the Duo's upright bar does; its rail
    // and the cover's bar hold them at the usual share), so the bar is as tall as that takes.
    // The upright bar's own height past its apps: the slot sweep (27.b.8.7.46) struck the Duo's
    // upright bar at 89.8 pt overall, 29.3 of it past the 60.5 pt icon; the other bottom bars
    // keep their 28.
    val dockBarHeight = if (horizontalDock) (if (tallRegular) p.iconSize else dockIconSize(p.iconSize)) * p.dockSize + (if (tallRegular) 29.3f else 28f) else 0f
    val homeBottomSpace = bottomSpaceIn + if (horizontalDock) dockBarHeight + 16f else 0f
    // Columns about as wide as an icon and its breathing room, centered, instead of stretching across a big screen.
    // Status sits in the top-right corner, so the same margin is kept on both sides and the grid stays centered.
    // Portrait (horizontal dock): the four columns sit at the Duo's fixed upright pitch between equal
    // margins — a wider window (Display size / Screen zoom, issue #10) widens the margins, never the rhythm.
    // Upright with a Side Bar dock: the same centered spread, beside the dock.
    // The grid keeps its lane even when the rail floats: icons never sit under the bar, where they could not be
    // tapped — the same split the iPhone dock makes, where pages and wallpaper flow under the glass but the app
    // grid keeps its own territory. Only the pager went full width (LauncherScreen), so these reservations stand
    // exactly as they do with the bar shown; a Side Bar dock keeps its column with or without the bar, too.
    var gridWidth = if (tallRegular && horizontalDock) minOf(4f * DUO_PORTRAIT_COLUMN_PITCH_DP, width - 112f, 4f * p.iconSize * 2.6f).coerceAtLeast(4f * (p.iconSize + 16f))
        else if (tallRegular) minOf(width - p.dockWidth - 44f, 4f * p.iconSize * 2.6f).coerceAtLeast(192f)
        else if (fullWidth) (homeWidth - 32f).coerceAtLeast(192f)
        // Unfolded and phone-sized: the grid is four struck column pitches wide (27.b.8.7.46),
        // pinned, so the rail's own struck width no longer breathes into the columns — the
        // window's leftover goes to the margins. The page width itself keeps its cap; only
        // the pitch is the binding term, and a pane narrower than four pitches still caps it.
        // An unfolded window narrower than the struck one gives the page less than the pinned
        // grid plus the Side Bar's room beside it — the bar's width and the 28 dp rest, less
        // the 16 dp the page itself keeps — and there the grid is capped at that room
        // (27.b.8.7.48). Wider unfolded windows, the Fold8's own among them (its page is
        // 460 dp, so the cap sits at 375.1 dp), never reach it: the struck pitch stands.
        else if (expanded) minOf(4f * DUO_EXPANDED_COLUMN_PITCH_DP, homeWidth, homeWidth - p.dockWidth - 12f).coerceAtLeast(192f)
        else minOf(4f * DUO_PHONE_COLUMN_PITCH_DP, homeWidth - p.dockWidth - 48f).coerceAtLeast(192f)
    // Keep the same icon rhythm when labels are hidden; allow larger system text to fit.
    val labelSpace = if (labels) maxOf(20f, labelHeight) else 20f
    fun rowFor(iconSize: Float, gap: Float) = maxOf(48f, iconSize + labelSpace) + gap
    // With widgetsFillRows the widget block is two rows high whatever the gap and icon end up as (never under 88 dp).
    fun filledWidget(iconSize: Float, gap: Float) = (2f * rowFor(iconSize, gap) - 18f).coerceAtLeast(88f)
    // Icons take at most 80% of their column, so the space between apps grows with the screen instead of
    // shrinking to a sliver on narrow phones.
    var icon = minOf(p.iconSize, (gridWidth / 4f * .8f).coerceAtLeast(32f))
    var gap = p.rowGap
    val fitHeight = height - 16f - homeBottomSpace
    // DUO_SPACING spaces and centers the page for the controls' real space, not only the base it was fitted to; the last row's
    // own space under its label may sit over the controls' padding, so the visible bands above and below come out alike.
    val realExtra = if (duoSpacing) (controlsSpace - baseBottomSpace).coerceAtLeast(0f) else 0f
    // Space between columns, relative to Folio's own for this window: more shrinks icons (not below 40 dp), less
    // narrows the columns (never so far that apps are closer than the 8 dp / fifth-of-a-column rule).
    val columnExtra = p.columnGap - DEFAULT_COLUMN_GAP
    // With app names showing, columns stay wide enough for a typical name ("Calculator", "Play Store") on one line.
    val minLabeledCell = if (labels) MIN_LABELED_COLUMN else 0f
    fun narrowed(cell: Float) = if (columnExtra >= 0f) cell else minOf(cell, maxOf(cell + columnExtra, icon + 8f, icon / .8f, minLabeledCell))
    fun spacedIcon(value: Float) = if (columnExtra <= 0f) value else minOf(value, maxOf(40f, value - columnExtra))
    val rows = appRows.coerceIn(BASE_APP_ROWS, MAX_APP_ROWS)
    // Rows the page is spaced and centered for: the rows it shows (Rows › 4 keeps today's layout).
    var layoutRows = rows
    // More rows never tighten the space under labels below 4 dp.
    val tightGap = minOf(p.rowGap, 4f)
    var fitRows = BASE_APP_ROWS
    // Tier B (under 480 dp high) scrolls its page (HomeWorkspace) rather than shrink its icons past [MIN_ROW_ICON] to fit; Tier A, which
    // must fit, goes on to [LAST_RESORT_ICON]. Only the stacked page: the two-column page of a short, wide window keeps fitting.
    val scrolls = height * classScale < TIER_A_MIN_HEIGHT
    // Short, wide windows (the cover in landscape): two 4-column halves side by side instead of one tall,
    // squashed grid, so icons stay full size (iPad likewise keeps widgets in a column beside its apps).
    val zoneGap = 28f
    // Whether the page splits is judged on the grid the window itself would give, not on the
    // pinned grid: the pin (27.b.8.7.46) struck the columns at a phone's pitch in every window,
    // and a split judged off that width (40.35 dp a cell) never opens in the short, wide windows
    // the two halves exist for. This derivation feeds the judgement only — it is not an exception
    // to the struck measures: a page that splits is laid out from it exactly as it was before the
    // pin, and a page that does not split never sees it. (Full-width pages were never pinned, so
    // their own grid already is the window's.)
    val splitGridWidth = if (fullWidth) gridWidth else (homeWidth - p.dockWidth - 48f).coerceAtLeast(192f)
    var splitCell = (splitGridWidth - zoneGap) / 8f
    // A short window whose four rows cannot stack even at the smallest sizes also splits with narrower columns (down to
    // [MIN_SPLIT_CELL]): one tall grid would run under the controls, with no way to reach its last rows.
    val stackedFloor = MIN_WIDGET_HEIGHT + 18f + BASE_APP_ROWS * maxOf(48f, MIN_ROW_ICON + labelSpace)
    val splitColumns = !expanded && width > height * 1.15f && (splitCell >= 64f || (splitCell >= MIN_SPLIT_CELL && stackedFloor > fitHeight))
    var cell = gridWidth / 4f
    var widget: Float
    if (splitColumns) {
        icon = spacedIcon(minOf(p.iconSize, splitCell - 16f))
        splitCell = narrowed(splitCell)
        if (4f * rowFor(icon, gap) > fitHeight) gap = 0f
        if (4f * rowFor(icon, gap) > fitHeight) icon = minOf(icon, (fitHeight / 4f - labelSpace).coerceAtLeast(40f))
        widget = (minOf(176f, 2f * splitCell - 10f) * p.widgetScale).coerceAtLeast(88f)
        if (widgetsFillRows) widget = filledWidget(icon, gap)
        // The left half holds the widget row over two app rows; shorten the widget before it runs under the controls.
        else if (widget + 18f + 2f * rowFor(icon, gap) > fitHeight) widget = (fitHeight - 18f - 2f * rowFor(icon, gap)).coerceAtLeast(88f)
        // Still under the controls (a very short window): icons go below their usual floor before any row is cut off.
        val leftHalf = (if (widgetsFillRows) filledWidget(icon, gap) else widget) + 18f + 2f * rowFor(icon, gap)
        if (leftHalf > fitHeight) icon = minOf(icon, (if (widgetsFillRows) fitHeight / 4f - labelSpace - gap
            else (fitHeight - widget - 18f) / 2f - labelSpace - gap).coerceAtLeast(LAST_RESORT_ICON))
        // Narrower columns keep the two halves together, centered like the page itself.
        gridWidth = 8f * splitCell + zoneGap
    } else {
        icon = spacedIcon(icon)
        cell = narrowed(cell)
        // The widget row is as wide as the four columns.
        widget = (minOf(176f, 2f * cell - 5f) * p.widgetScale).coerceAtLeast(88f)
        fun needed(n: Int = BASE_APP_ROWS, g: Float = gap) = (if (widgetsFillRows) filledWidget(icon, g) else widget) + 18f + n * rowFor(icon, g)
        // More rows: as many app rows as fit at full size, plus one if a tighter space under the labels makes room.
        val fitting = (BASE_APP_ROWS..MAX_APP_ROWS).lastOrNull { needed(it) <= fitHeight } ?: (BASE_APP_ROWS - 1)
        fitRows = (if (fitting < MAX_APP_ROWS && needed(fitting + 1, tightGap) <= fitHeight) fitting + 1 else fitting)
            .coerceAtLeast(BASE_APP_ROWS)
        // Other short windows: tighten row spacing, then icons, then the widget row, so the four app rows fit the
        // height instead of running under the controls. Rows stay at least 48dp tall.
        if (needed() > fitHeight) gap = 0f
        // Filled widgets are two rows tall whatever Widget Size says, so the page is six rows and the old scale is left out of the fit.
        if (needed() > fitHeight) icon = minOf(icon, (if (widgetsFillRows) fitHeight / (BASE_APP_ROWS + 2f) - labelSpace
            else (fitHeight - widget - 18f) / 4f - labelSpace).coerceAtLeast(40f))
        if (!widgetsFillRows && needed() > fitHeight) widget = minOf(widget, (fitHeight - 18f - 4f * rowFor(icon, gap)).coerceAtLeast(88f))
        // Four rows still do not fit (a short window too narrow to split): the same last resort as the two-column page.
        if (needed() > fitHeight) icon = minOf(icon, (if (widgetsFillRows) fitHeight / (BASE_APP_ROWS + 2f) - labelSpace - gap
            else (fitHeight - widget - 18f) / 4f - labelSpace - gap).coerceAtLeast(if (scrolls) MIN_ROW_ICON else LAST_RESORT_ICON))
        // Laid out for the rows shown, so Rows › 4 looks exactly like before; switching the setting re-centers the page.
        layoutRows = rows
        // Extra rows tighten the spacing only when that's what makes them fit; otherwise the page scrolls.
        if (layoutRows > BASE_APP_ROWS && needed(layoutRows) > fitHeight) {
            val tight = minOf(gap, tightGap)
            if (needed(layoutRows, tight) <= fitHeight) gap = tight
            else if (shrinkIconsForRows) {
                // Both ways of spending the height: a filled widget is two rows tall, so everything shares (rows + 2) pitches.
                val pitch = if (widgetsFillRows) fitHeight / (layoutRows + 2f) else (fitHeight - widget - 18f) / layoutRows
                gap = tight
                icon = minOf(icon, (pitch - labelSpace - tight).coerceAtLeast(MIN_ROWS_ICON))
            }
        }
    }
    // Duo rows (step 12b): Automatic is held to the Duo's four app rows (see duoRowCap in LauncherModel), and on a
    // window that could fit more than the four it shows, the freed height is spent the Duo's way: first the row
    // pitch gain below (never Automatic's fill, which would stretch the rows to the window), then equal margins
    // above and below the page. fillSpace is Automatic's flag: a hand-picked four keeps today's spacing, and the
    // upright inner screen (tallRegular) keeps its tape-measured portrait pitch. A capped page follows the Duo
    // balance over a pinned page top: the cover's own default preset pins its page to the top, and leaving the
    // pin in charge would leave every Duo rule below unapplied on exactly the screen it was measured on.
    // cappedHeld is the re-layout pass's share of this verdict (see its word at the signature): on the
    // measured unfolded window the flag struck at the base space is held through that pass, whose own
    // fit — read off the controls' real space — would let it fall.
    val duoCapped = fillSpace && !splitColumns && !tallRegular && layoutRows == BASE_APP_ROWS &&
        (fitRows > BASE_APP_ROWS || cappedHeld)
    // The upright inner screen's counterpart: its Automatic page is not capped (the tall window spends its free
    // height on the portrait pitch below, not on margins alone), but a pinned page top would leave the fill and
    // the pitch gain unapplied and the page stuck to the top with the free height empty below it, so an upright
    // Automatic page follows the Duo portrait spacing over the pin, the way a capped page follows the Duo
    // balance over its own.
    val duoUpright = fillSpace && !splitColumns && tallRegular && layoutRows == BASE_APP_ROWS && fitRows > BASE_APP_ROWS
    val rowBeforeFill = rowFor(icon, gap)
    // Centre-based placement (27.b.8.7.49): on a measured Duo window an Automatic Duo page is placed by
    // the struck coordinates instead of by the fit. The window is judged whole (the box plus its bars).
    // The coordinates hold only while the row's own contents — the icon and its label at the person's
    // text size — still fit inside the struck pitch; past that the fit takes the page back, so a larger
    // label tightens the rows instead of running them together.
    // The asking was widened in 27.b.8.7.50 (the flags struck out of it, the window and the filling
    // rows left to qualify a page) and is struck back in 27.b.8.7.51: the widening stood on a 26 dp
    // label the device never hands over — at the 20 the caller builds, the box's own fit still clears
    // five rows on all three windows and the flags stand, so the coordinates fired all along — and
    // without the flags' row count the coordinates also fired on pages whose rows were not the struck
    // four, leaving those pages' top and bottom bands in disarray. The flags also carry the split
    // defence: a page in two columns is never capped or upright, so the struck table never reaches it.
    val coordinates = (if (duoSpacing && widgetsFillRows && (duoCapped || duoUpright))
        duoGridCoordinates(width + leftInset + rightInset, height + topInset + bottomInset) else null)
        ?.takeIf { rowBeforeFill <= it.rowPitch + 0.01f }
    val duoPitchMax = if (tallRegular) DUO_PORTRAIT_ROW_PITCH_MAX_DP else DUO_ROW_PITCH_MAX_DP
    // Automatic rows fill the height: leftover space (less than a row) is shared out as even space between rows
    // instead of a wide empty margin, capped so pages never look stretched; the rest stays as the centering margin.
    // (Not in windows so short the spacing was already squeezed to fit.)
    if (fillSpace && !duoCapped && !splitColumns && (!p.pageTop || duoUpright) && gap >= tightGap) {
        // Filled widgets grow with the gap too (two rows each), so the share is over the rows the page really has.
        val taken = if (widgetsFillRows) (layoutRows + 2) * rowFor(icon, gap) else widget + 18f + layoutRows * rowFor(icon, gap)
        val leftover = fitHeight - realExtra - taken
        // With Duo spacing the pitch ceiling holds here too (the spacing the person set may already be past it, and stays).
        val room = if (duoSpacing) (maxOf(rowBeforeFill, duoPitchMax) - rowFor(icon, gap)).coerceAtLeast(0f) else Float.MAX_VALUE
        if (leftover > 0f) gap += minOf(leftover / (layoutRows + if (widgetsFillRows) 3 else 1), 12f, room)
    }
    // The fitted page, measured before the gain below: the gain's own arithmetic (its taken height) is struck
    // against the page as fitted, not the grown one. The widget itself no longer keeps this height — it takes
    // the gained spacing's two rows where it is set below (27.b.8.4.13).
    val cappedWidget = if (widgetsFillRows) filledWidget(icon, gap) else widget
    // DUO_SPACING: the Duo's rows are about 17% further apart than Folio's on the cover (an iPhone's, about 16 mm). Any window
    // and any row count, whose spacing was not squeezed to fit, and only out of height that is really free, never past
    // [DUO_ROW_GAIN_CAP]: a bigger window gets more rows (Automatic) rather than stretched ones.
    if (duoSpacing && !splitColumns && (!p.pageTop || duoCapped || duoUpright) && gap >= p.rowGap) {
        val taken = if (duoCapped) cappedWidget + 18f + layoutRows * rowFor(icon, gap)
            else if (widgetsFillRows) (layoutRows + 2) * rowFor(icon, gap) else widget + 18f + layoutRows * rowFor(icon, gap)
        val leftover = fitHeight - realExtra - taken
        val gainCap = if (tallRegular) DUO_PORTRAIT_ROW_GAIN_CAP else DUO_ROW_GAIN_CAP
        val allowed = minOf(rowBeforeFill * (1f + gainCap), maxOf(rowBeforeFill, duoPitchMax)) - rowFor(icon, gap)
        val units = layoutRows + if (widgetsFillRows && !duoCapped) 2 else 0
        // A capped page gains toward the Duo's measured pitch and no further: its rows were fitted to the
        // window, so the freed height is shared between them up to that pitch instead of going to the
        // margins alone — the arrangement is enlarged into the room, but only as far as the Duo's own rows go.
        val effectiveAllowed = if (duoCapped) minOf(allowed, (DUO_CAPPED_PITCH_MAX_DP - rowFor(icon, gap)).coerceAtLeast(0f)) else allowed
        if (leftover > 0f && effectiveAllowed > 0f) gap += minOf(leftover / units, effectiveAllowed)
    }
    // A filled widget is two rows tall at the spacing the page ends with, on a capped page too (27.b.8.4.13):
    // its zone is exactly two row pitches (197.7 dp on the cover, the card 180 of it), so the top pitch is the
    // row pitch and a page with a widget and a page without one lay their rows on the same grid. A capped page
    // used to keep the un-gained height (167.1 dp, a 185.1 zone) — the square the widget is at the fitted
    // spacing — and its pages without widgets, whose first rows take the row pitch itself (27.b.8.4.11), sat
    // the whole 12.6 dp difference lower than its pages with them.
    if (widgetsFillRows) widget = filledWidget(icon, gap)
    if (coordinates != null) {
        // The struck pitch is the row: the space under the label is whatever the pitch leaves the icon
        // and its label, and the widget keeps the page's own rule — two rows at that pitch (its zone is
        // not struck separately; it follows the grid). The columns take the struck pitch the same way,
        // so the grid is exactly as wide as the coordinates say.
        gap = coordinates.rowPitch - maxOf(48f, icon + labelSpace)
        if (widgetsFillRows) widget = filledWidget(icon, gap)
        gridWidth = 4f * coordinates.columnPitch
        cell = coordinates.columnPitch
    }
    val row = rowFor(icon, gap)
    // Center the page vertically. Two columns: the left half (widget row plus two app rows) is the taller one; extra
    // rows continue in the right half and scroll, so they don't move the page either.
    val pageHeight = if (splitColumns) maxOf(widget + 18f + 2f * row, 3f * row) else widget + 18f + layoutRows * row
    // Centered in the free space; tall phones may sit lower (up to 18% of the height) instead of leaving the bottom empty.
    // DUO_SPACING: what is left after the rows are spaced is shared evenly above and below, so neither band looks large.
    // Duo rows (step 12b): a capped page centers in the whole window, so the band above it and the band below it
    // come out equal — the Duo's own balance, with the page controls floating in the lower band like its search
    // pill. The centering is struck on the screen the person sees: the window's own bars sit outside this box
    // (above it on the cover, below it inside), so half their difference shifts the page, or the bands the eye
    // measures come out unequal by exactly that difference. The line it must not cross is the bottom space it was
    // fitted against, not the controls' full measured height: the last row's own space under its label may sit
    // over the controls' padding, as everywhere else in this geometry, and on a tight window (the cover) the
    // controls' whole stack is tall enough to eat the entire balance and pin the page where it already sat.
    val duoContentTop = if (duoCapped) minOf((height - (pageHeight - gap) + bottomInset - topInset) / 2f + DUO_CAPPED_ORIGIN_DROP_DP, height - homeBottomSpace - (pageHeight - gap))
        else (height - (pageHeight - gap) - homeBottomSpace - realExtra) / 2f
    // Centre-based placement: the page's top is struck from the screen's centre so the first row's icon
    // centre sits on firstRowDy — the tile lays its icon at the slot's top edge, so that edge stands
    // the icon's own half above the struck centre (27.b.8.7.51; the pitch's half stood here before,
    // reading the struck figure as the slot's centre, and every row stood that half-difference high).
    // The one translation the coordinates need, since they are read off the whole screen and
    // contentTop is measured from the box's top (the bars sit outside the box, half their difference
    // moves the centre, the same translation the Duo balance above already makes).
    val contentTop = if (coordinates != null) (height - topInset + bottomInset) / 2f + coordinates.firstRowDy - icon / 2f
        else if (p.pageTop && !((duoCapped || duoUpright) && duoSpacing)) 16f else if (duoSpacing && !splitColumns) duoContentTop.coerceAtLeast(16f)
        else ((height - pageHeight - homeBottomSpace) / 2f).coerceIn(16f, maxOf(72f, height * .18f))
    // Search reclaims the redundant bottom controls' space for all four dock apps.
    // Extremely short windows still scroll rather than reduce touch targets below 48dp.
    // The status rail sits at the content top; in two columns the dock shares its edge with it, so it starts below.
    // Under the dock: the controls' real stack, not a fixed 124 dp sized for two at one icon size (#256: one Search button
    // took 124 dp, and the dock's spacing was squeezed to fit what was left).
    val homeReserve = railControlsReserve(homeRailControls, icon)
    val bottomReserve = if (inLibrary) 12f else railControlsReserve(railControls, icon)
    // A custom status position runs from the top down to where the status still leaves room for four dock targets
    // under it (or, with the dock at the bottom, until it would reach the dock bar). Before the status is measured it
    // sits level with the apps.
    val statusSpan = (statusHeight - 22f).coerceAtLeast(0f)
    val statusTop = if (p.statusAlignToGrid || statusHeight <= 0f) contentTop else {
        val lowest = if (horizontalDock) height - homeBottomSpace - statusSpan
            else height - homeReserve - slots * 48f - 16f - 10f - statusSpan
        16f + p.statusPosition * (lowest - 16f).coerceAtLeast(0f)
    }
    // [statusHeight] is the rail's full height (its location slot included) plus a 22dp margin, and the rail sits at
    // [contentTop], so the dock starts 10dp under the status capsule whatever the capsule holds (Focus, Silent, Rings…).
    // In very short windows the gap gives way first, never the capsule itself.
    val statusBottom = if (statusHeight > 0f) statusTop + statusHeight - 22f else 0f
    val belowStatus = if (statusHeight > 0f) maxOf(statusBottom, minOf(statusBottom + 10f, height - homeReserve - 76f)) else 0f
    val topLimit = maxOf(8f, belowStatus)
    // Outer dock edges span the first through third icon images, excluding the last label.
    // Never shorter than four 48dp dock targets, even when a short window has shrunk the rows.
    // Space between dock apps makes the dock taller; aligned with the rows, it grows evenly above and below them.
    val dockSpace = p.dockSpacing
    val dockRoom = (height - topLimit - bottomReserve).coerceAtLeast(76f)
    val pitchFloor = if (p.dockCompact) COMPACT_DOCK_PITCH else STANDARD_DOCK_PITCH
    // The Side Bar shows only the places that fit whole; the bottom bar scrolls sideways as before.
    val shownSlots = if (horizontalDock) slots else minOf(slots, maxOf(MIN_DOCK_SLOTS.toFloat(), kotlin.math.floor((dockRoom - 16f) / pitchFloor)))
    val desiredHeight = maxOf(shownSlots * pitchFloor + 16f, (if (p.dockAlignToGrid) 2f * row + icon else 256f) + shownSlots * dockSpace)
    // A Side Bar too short for even the four places it always holds ends on a whole place and scrolls to the rest,
    // instead of cutting the last icon in half at its edge (a landscape phone or a small window).
    val wholePlaces = kotlin.math.floor((dockRoom - 16f) / pitchFloor + .001f).coerceAtLeast(1f)
    val dockHeight = if (!horizontalDock && wholePlaces < shownSlots) wholePlaces * pitchFloor + 12f else minOf(desiredHeight, dockRoom)
    // The Side Bar keeps 6 dp at each end (12 in all, the padding its column draws): the Duo's ends sit
    // tighter than the gaps between its apps, so the reserve is smaller than the room the rows divide.
    val dockRowHeight = ((dockHeight - 12f) / shownSlots).coerceAtLeast(pitchFloor)
    // Use the home position as the anchor, so removing library buttons does not
    // move a low-positioned dock on ordinary page swipes. Move up only to fit.
    val homeDockHeight = minOf(desiredHeight, (height - topLimit - homeReserve).coerceAtLeast(76f))
    // Aligned with the app rows: below the widget row when stacked; in two columns the app rows start at the
    // top, so the dock starts below the status rail instead of running into it.
    // Two columns (iPhone Duo): status pinned to the top of the rail, the dock to the bottom, open space between.
    val homeDockTop = (if (splitColumns) height - homeReserve - homeDockHeight
        // Centered: the same space above the dock (under the status) as below it (over the page controls), whatever the screen's height.
        else if (p.dockCentered) topLimit + (height - homeReserve - topLimit - homeDockHeight).coerceAtLeast(0f) / 2f
        else if (p.dockAlignToGrid) contentTop + widget + 18f - 2f * dockSpace else height * p.dockPosition - homeDockHeight / 2f)
        .coerceIn(topLimit, maxOf(topLimit, height - homeDockHeight - homeReserve))
    val dockTop = homeDockTop.coerceIn(topLimit, maxOf(topLimit, height - dockHeight - bottomReserve))
    // 27.b.8.7.52: in coordinate mode the placed status and dock answer to their own struck centre
    // offsets, not to the grid's origin — .51's origin repair dragged both along by the
    // pitch-minus-icon difference because they hung off the page's top. The chains above keep their
    // chained values (they size the dock and bound the page); only the placed fields move. The status
    // pin needs a measured status (statusHeight > 0); the dock is centred on the height of the form
    // its offset was struck on — the rail's own height, or the bottom bar's on the bottom-bar form.
    // 27.b.8.7.62: the rail's furniture answers to the table on a measured window even when the
    // grid itself falls back to the fit. The unfolded window's grid asking is the thinnest of the
    // three — a tall controls space drops its capped flag in the re-layout pass at the foot of
    // this function — and the capsule and the rail dock then stood at the fit's places on exactly
    // the window the table was struck on, while the cover's and the upright screen's stood struck.
    // The grid keeps its own asking (and its row-fit guard, which is the rows' concern); the
    // rail's asking is the table and the two feature gates alone. The bottom bar is not rail
    // furniture: its placed top keeps following the grid's coordinates, as 27.b.8.7.61 set it.
    val railCoordinates = if (duoSpacing && widgetsFillRows)
        duoGridCoordinates(width + leftInset + rightInset, height + topInset + bottomInset) else null
    val placedStatusTop = if (railCoordinates != null && statusHeight > 0f)
        (height - topInset + bottomInset) / 2f + railCoordinates.statusTopDy else statusTop
    val dockCoordinates = if (horizontalDock) coordinates else railCoordinates
    val struckDockTop = if (dockCoordinates != null)
        (height - topInset + bottomInset) / 2f + dockCoordinates.dockCentreDy -
            (if (horizontalDock) dockBarHeight else dockHeight) / 2f else dockTop
    // The bottom bar clears the system's gesture bar (27.b.8.7.62): struck on its centre, the
    // upright bar's foot stands only some 3 dp above the window's foot, inside the gesture bar's
    // own zone — the box's foot, the safe drawing area's bottom the bar must clear — so the
    // system's swipe bar showed through its glass. The placed top is therefore held far enough
    // up that the bar's foot keeps a 3 px gap (1.1 dp at the Fold8's density) above the box's
    // foot. A bar already clear stands where it was struck; the rail form and the cover, whose
    // feet never reach the zone, are untouched, and a bar beside the rail keeps its own place.
    val placedDockTop = if (coordinates != null && horizontalDock && !dockBesideRail)
        minOf(struckDockTop, (height - DOCK_BAR_GESTURE_CLEARANCE_DP - dockBarHeight).coerceAtLeast(0f))
        else struckDockTop
    // Bottom bar: the spacing widens each app's slot, but the bar still fits its window (beside the Side Bar, or the whole width).
    val barRoom = (if (dockBesideRail) width - p.dockWidth - 12f else width) - 32f
    // DUO_SPACING dock apps: never smaller than today's, larger only while the pill, the row (or the bar, and its room)
    // still holds them with margin, so every fit rule keeps working.
    val oldDockIcon = dockIconSize(icon, legible = scrolls)
    val dockIconRoom = if (horizontalDock) minOf(dockBarHeight - 22f, (barRoom - 16f) / slots - 22f) else minOf(p.dockWidth - 12f, dockRowHeight - 4f)
    // The upright bar's apps are the Home apps at full size (see dockBarHeight); a phone-sized screen's dock
    // keeps the cover's measured 76% share, and every other dock the 80% share.
    val duoDockRatio = if (tallRegular && horizontalDock) 1f else if (!regular) DUO_PHONE_DOCK_RATIO else DUO_DOCK_RATIO
    val roomyDockIcon = if (!duoSpacing) oldDockIcon else maxOf(oldDockIcon, minOf(icon * duoDockRatio, dockIconRoom))
    // Dock › Size: smaller is smaller; larger grows only as far as the dock has room (never below what it had), so it always fits.
    val sizedDockIcon = if (p.dockSize <= 1f) roomyDockIcon * p.dockSize
        else minOf(roomyDockIcon * p.dockSize, maxOf(roomyDockIcon, dockIconRoom))
    // Fit more dock apps: the icon gives way to the room a place has, so a tighter place never crowds it.
    val fittedDockIcon = if (p.dockCompact) minOf(sizedDockIcon, maxOf(dockIconRoom, 24f)) else sizedDockIcon
    // A Side Bar holding more than the standard six packs its places at the 48 dp a touch target needs, so its icons give way to leave
    // 8 dp between them (never under 28 dp) instead of touching. Six or fewer keep the icon they always had.
    val dockIcon = if (!horizontalDock && shownSlots > STANDARD_DOCK_SLOTS) minOf(fittedDockIcon, maxOf(dockRowHeight - 8f, 28f)) else fittedDockIcon
    val basePitch = dockIcon + if (horizontalDock && duoSpacing) DUO_BOTTOM_DOCK_GAP_DP else 22f
    val dockPitch = if (dockSpace <= 0f) basePitch else minOf(basePitch + dockSpace, maxOf(basePitch, (barRoom - 16f) / slots))
    // With the dock at the bottom and no Side Bar beside the page (upright unfolded, or Full-width Home), the page is
    // centered in the window, so narrower columns stay centered too instead of hugging the left edge.
    val columnsInset = if (!splitColumns && horizontalDock && !dockBesideRail) (gridWidth - 4f * cell) / 2f else 0f
    val laidOut = HomeGeometry(expanded, homeWidth, gridWidth, icon, row, widget, contentTop, placedDockTop, dockHeight, dockRowHeight,
        splitColumns = splitColumns, cellWidth = if (splitColumns) splitCell else cell, zoneGap = if (splitColumns) zoneGap else 0f,
        horizontalDock = horizontalDock, dockBarHeight = dockBarHeight, dockBesideRail = dockBesideRail, statusTop = placedStatusTop,
        appRows = rows, fitAppRows = if (splitColumns) BASE_APP_ROWS else fitRows, rowGap = gap, columnsInset = columnsInset, dockPitch = dockPitch,
        // barRoom keeps a 32 dp margin for spacing the apps out; the bar itself may use the whole room beside the Side Bar.
        dockBarRoom = (barRoom + 32f).coerceAtLeast(0f), dockIcon = dockIcon, dockShownSlots = shownSlots.toInt(),
        controlGlyph = pageControlGlyph(legible = scrolls), controlShelf = scrolls,
        labelGap = duoLabelGap(layoutScreenFor(width, height, classScale)),
        coordinateMode = coordinates != null, contentCenterDx = coordinates?.centreDx ?: 0f)
    // The page controls take more than the space this was measured for, and the usual four rows would end under them:
    // lay the window out again for the real space (once), so no row of a short window is clipped.
    // The visible page ends before the last row's own space under its label.
    val shownEnd = contentTop - gap + if (splitColumns) pageHeight else widget + 18f + minOf(layoutRows, BASE_APP_ROWS) * row
    val dockExtra = homeBottomSpace - baseBottomSpace
    if (controlsSpace > baseBottomSpace && shownEnd > height - controlsSpace - dockExtra + 0.5f) {
        return homeGeometry(width, height, preset, labels, statusHeight, labelHeight, inLibrary, controlsSpace, railControls, homeRailControls,
            classScale, appRows, foldAtCenter, fillSpace, dockSlots, widgetsFillRows, shrinkIconsForRows, duoSpacing, controlsSpace = 0f,
            topInset = topInset, bottomInset = bottomInset, leftInset = leftInset, rightInset = rightInset,
            // The unfolded window's capped verdict is handed down with the call (27.b.8.11.18): this
            // pass's fit is read off the space just claimed by the controls, where the thinnest of the
            // three windows' flags falls — the cover's and the upright screen's fits clear it, and no
            // other window is handed anything.
            cappedHeld = duoCapped && isDuoUnfoldedWindow(width + leftInset + rightInset, height + topInset + bottomInset))
    }
    return laidOut
}

/** Keep stored order stable across installs, removals and configuration changes. */
fun reconcileOrder(saved: List<String>, installed: List<String>): List<String> {
    val present = installed.toSet()
    return (saved.filter { it in present } + installed).distinct()
}

/** Installing an app must never create a home-screen pin. */
fun reconcilePins(saved: List<String>, installed: List<String>): List<String> {
    val available = installed.toSet()
    return saved.filter { it in available }.distinct()
}

fun migrateHomePins(legacy: List<String>, installed: List<String>, suggested: List<String>): List<String> {
    val surviving = reconcilePins(legacy, installed)
    val oldSet = surviving.toSet()
    val wasReordered = surviving.isNotEmpty() && surviving != installed.filter { it in oldSet }
    return if (wasReordered) surviving.take(16) else reconcilePins(suggested, installed).take(16)
}

fun homePageCount(cellCount: Int) = maxOf(1, (cellCount + HOME_CELLS - 1) / HOME_CELLS)

fun moveApp(order: List<String>, id: String, offset: Int): List<String> {
    val from = order.indexOf(id)
    if (from < 0) return order
    val to = (from + offset).coerceIn(0, order.lastIndex)
    return order.toMutableList().apply { add(to, removeAt(from)) }
}

/**
 * A Home page's own look (after Atria's per-page layouts): icon size and labels. It only changes how icons draw inside
 * their cells, never the grid, so widgets, dragging and the dock stay lined up on every page.
 */
data class PageStyle(val iconScale: Float = 1f, val labels: Boolean? = null) {
    val isDefault get() = iconScale == 1f && labels == null

    /** Icon size and label visibility on this page, given the Home-wide values and the cell the icon lives in. */
    fun apply(geometry: HomeGeometry, labelsHome: Boolean): Pair<Float, Boolean> {
        val labels = labels ?: labelsHome
        // Without labels an icon may use the label's room too; it never outgrows its cell.
        val room = minOf(geometry.cellWidth - 8f, geometry.rowHeight - (if (labels) 22f else 8f))
        return (geometry.iconSize * iconScale).coerceIn(32f, maxOf(32f, room)) to labels
    }

    companion object {
        val SIZES = listOf("Small" to .82f, "Default" to 1f, "Large" to 1.14f)
    }
}

/** A folder's own width and height (dp), set by dragging its resize handle; a folder without one sizes itself
 * automatically. Free-form rather than grid-snapped, since a folder doesn't live on Home's app grid. */
data class FolderSize(val width: Float, val height: Float)

/**
 * iPhone Duo-style displacement around a horizontal fold (a half-open phone held upright): instead of leaving a row of
 * icons in the curve, that row and every row after it move down past the fold. A widget is never split: if one spans
 * the fold, the move starts at its first row. All values in dp; [gridTop] and the hinge are in window coordinates.
 * Returns the first moved row and how far rows move, or null when nothing is in the fold (or the page is two columns).
 */
fun foldDisplacement(cells: HomeCellLayout, rows: Int, gridTop: Float, hingeTop: Float, hingeBottom: Float,
    widgets: List<Pair<Int, Int>>, margin: Float = 12f): Pair<Int, Float>? {
    if (cells.splitRow != null || hingeBottom <= hingeTop - 1f) return null
    val hit = (0 until rows).firstOrNull { row ->
        val top = gridTop + cells.y(row)
        val bottom = top + cells.spanHeight(row, 1)
        bottom > hingeTop - margin && top < hingeBottom + margin
    } ?: return null
    val start = widgets.filter { (row, span) -> row < hit && row + span > hit }.minOfOrNull { it.first } ?: hit
    val shift = hingeBottom + margin - (gridTop + cells.y(start))
    return if (shift > 0f) start to shift else null
}

/**
 * App Library category columns for a library [widthDp] wide: as many tiles as fit at about the size they are on a
 * phone (~150dp with 14dp gaps, to the nearest count), so the unfolded screen shows more categories rather than bigger
 * ones. The library panel isn't centered on the fold, so an even column count wouldn't keep tiles off the crease.
 */
fun libraryColumns(widthDp: Float): Int =
    kotlin.math.round((widthDp + LIBRARY_GAP_DP) / (LIBRARY_TILE_DP + LIBRARY_GAP_DP)).toInt().coerceIn(2, 6)

private const val LIBRARY_TILE_DP = 150f
private const val LIBRARY_GAP_DP = 14f

/**
 * How much larger Folio draws on big screens (tablets, desktop windows, large foldables), so Home, the dock, panels
 * and sheets fill the space like iPad does instead of looking like a phone layout floating in a big window.
 * Exactly 1 on phones, flip phones and the Galaxy Z Fold's inner screen; grows with the smaller of the two sides.
 */
fun uiScale(widthDp: Float, heightDp: Float, classScale: Float = 1f): Float {
    if (!fitsRegularHomeLayout(widthDp, heightDp, classScale)) return 1f
    // Judged at the device's own density: a phone set to a larger Smallest width / smaller Screen zoom has more dp,
    // not a bigger screen, and scaling it up would undo that choice (and shrink Home below the unfolded layout).
    val long = maxOf(widthDp, heightDp) * classScale
    val short = minOf(widthDp, heightDp) * classScale
    return minOf(long / 960f, short / 700f).coerceIn(1f, 1.45f)
}

/**
 * Edit-mode grabbers: the saved dock position that puts the dock's middle at [centerY] dp in a window [height] dp tall.
 * [homeGeometry] clamps whatever is saved to the safe edges, so any drag ends somewhere safe and the grabber can't lose
 * the dock off screen. Inverse of `height * dockPosition - dockHeight / 2` there.
 */
fun dockPositionForCenter(centerY: Float, height: Float): Float =
    if (height <= 0f) LayoutPreset().dockPosition else (centerY / height).coerceIn(0f, 1f)

/**
 * A keyboard or TalkBack step: the position that puts the dock [steps] of 5% of the window height above (negative) or
 * below where it is drawn now ([visibleCenter]). It starts from the drawn place, not the saved one, because a drag to an
 * edge saves 0 or 1 while the dock stops at the safe edge: stepping from the saved value would do nothing visible for
 * several steps.
 */
fun dockPositionStepFrom(visibleCenter: Float, height: Float, steps: Int): Float =
    dockPositionForCenter(visibleCenter + steps * 0.05f * height, height)
