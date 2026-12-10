package com.mccal.folio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * A widget's name is dressed as an app's name is (27.b.8.11.2): the page once kept its own measure
 * for the label — its own size, a bold weight, no shadow, its own rest under the card — and the
 * owner's eye read every one of them as off Home's. The tile now takes the label's size and line
 * from [LocalLabelSize] at the glance factor, its shadow from the home ink, its plain weight, and
 * its rest from the geometry's own label gap for this window — Home's recipe whole, nothing of
 * the page's own left in it.
 */

/**
 * The rows keep Home's downward rhythm too, and the scroll's run is the screen's whole height in
 * fact (27.b.8.11.3). A widget row once stood directly on the next, its name resting straight on
 * the card below, where an app's name on Home keeps the geometry's own space under it first —
 * the rows are spaced by that space now ([HomeGeometry.rowGap]), struck by the very derivation
 * Home's rows are struck by, so the asking below takes the inputs Home's takes whole. And the
 * list stands in a box the window's bars pad — the safe drawing area and the hidden camera's
 * keep-out — so a list that merely filled the box was still cut where the bars end, at the
 * camera's height above and the gesture area below, however clean the cut: the list is laid out
 * past the box by the bars' own measure instead, its viewport the window itself, with the same
 * measure added to the first widget's rest so its seat never moves and the padding is a rest,
 * never a wall. The run is the pager's page on an upright window: the unfolded workspace clips
 * its panes to the box it fills, and the landscape windows keep the run they have.
 *
 * The pager's own bounds were the run's last fence (27.b.8.11.4): a page of the pager is drawn
 * only so far past the pager's edge — some 30 dp of grace — and the bars' measure above the box
 * runs past it, so a wall of that excess stood at the page's head however far the list itself
 * reached. The measure moved to the pager (see [PagerWindowLift]): on an upright window whose
 * left page is this one, the pager is measured past the box by the bars' measure and stood on
 * the window's own edges, so the page — and with it this list's viewport — is the window itself
 * and no grace is ever spent. The list's own laying past the box stands down there (the
 * overflows are struck at nothing and its layout is the identity), its geometry is struck for
 * the box as before, and its first widget's rest carries the lift's share, so the seat is the
 * seat 27.b.8.11.3 kept. Where the pager is not lifted the list keeps its own laying past, whole.
 *
 * A card stands at Home's own height for its span at last (27.b.8.11.5): a row once measured
 * two columns down and the card took what the name's rest and line left of it, so the card
 * stood some 22 dp short of the height its provider draws for on the cover — and a provider
 * that draws one fixed layout and never redraws on an options change (the store widget) lost
 * its lowest row to the card's edge whatever it was told, the true telling of 27.b.8.11.4
 * included. The card is Home's two-row widget height now for one row, Home's four-row height
 * for a large one, and the name's measure rides on top of the card in the row instead of
 * inside it: the rows stand taller by that measure, fewer widgets stand in a screen and the
 * scroll runs longer, at the owner's word — any widget drawn whole is worth more than the
 * room. The rows' spacing, the columns, the seat and the run stand as they were.
 *
 * A widget's size is its own span at last, and the page is laid like brickwork (27.b.8.11.6):
 * the page folded every widget into one of three grades once, struck from the span its
 * provider preferred — and a provider's preference is its starting size, not its reach, so a
 * widget that starts at 2 x 2 and can grow to 4 x 4 stood at 2 x 2 for good, the page having
 * neither a picker step nor a menu that could grow it, where Home keeps any span and grows a
 * widget after the fact. A widget here keeps its provider's preferred span whole now, stands
 * at the card [todayCardSize] strikes for it, and can be re-sized from its hold menu by Home's
 * own size list, within its provider's own limits; a page saved by an older build reads its
 * size words as the spans they always drew at, so nothing saved moves. The rows of matched
 * heights are gone with the grades: the tiles are packed as masonry instead (see
 * [todayMasonry]), each in list order at the highest, then leftmost, ground it fits, so a
 * short tile backfills beside a tall one and no two overlap. And editing carries a widget the
 * iPhone way: hold and drag it, and the rest flow through the masonry out of its way as it
 * travels, settling into the order the drop leaves — the drag, once begun, owns the finger
 * against the page's scroll and the pager's turn, as a carry on Home does.
 *
 * The tiles flow to their seats, and the size list is honest about a size it cannot give
 * (27.b.8.11.7). A re-pack once moved every tile in the very frame it was struck: the ground
 * a carry travelled over rearranged itself in jumps, and a size chosen in a menu landed the
 * whole page at once. A tile's drawn place runs on a spring now, from wherever it was drawn
 * last to the seat the masonry gives it — struck calm, its speed a word in the glass lab
 * beside the folder's — while a carried tile stays at the finger, its spring taking it up
 * only from the place the finger let go. And where the size list never named Extra Large,
 * the stop was never the page's: the page caps no count of widgets anywhere, a saved span
 * can name nine rows, and the list's own naming stops at six rows, which a 4 x 6 is — what
 * stopped it was the widget's own declared limit (its provider's largest height, read in
 * this grid's rows, or a built-in card's own). The size stands in the list now, dimmed,
 * with that reason on it, instead of vanishing and leaving the page looking capped.
 *
 * Unfolded, the page stands in a pane of the spread (27.b.8.11.10): the pane is one grid
 * wide, so a grid struck for the pane's own width would be struck as a small screen's —
 * another screen class, another preset, another cell — and stand at measures no Home page
 * keeps. The workspace hands the window's own width down ([LocalTodayGeometryWidth]) and
 * the page strikes its grid for the window exactly as it did when it filled the window,
 * while its column stands in the pane the workspace seats it in. Nowhere else is the word
 * given, and there the page strikes for the box it fills, as it always has. Since
 * 27.b.8.11.13 the workspace hands Home's own geometry for the window down with the width
 * ([LocalTodayHomeGeometry]) and the page lays out from that instead: its own asking, from
 * its abridged inputs, struck widget and row heights on the unfolded window that were not
 * Home's, and a tall widget's provider was told a size the folded page never tells it.
 */

/**
 * The width this page strikes its grid's geometry for, where the box it stands in is not
 * the window it belongs to (see the note at the head of this file): the unfolded
 * workspace's pane. Null everywhere else — the page strikes for its own box there.
 */
internal val LocalTodayGeometryWidth = compositionLocalOf<Dp?> { null }

/**
 * Whether this page's hosted views hold their size word back until the stand they are in
 * settles (27.b.8.11.12): the unfolded workspace's word, handed down where it hands the
 * window's width — true while its pager is still turning, drag or settle. Null everywhere
 * else: no hold, and a hosted view publishes its size the moment it is struck, as it
 * always has.
 */
internal val LocalWidgetSizePublishHold = compositionLocalOf<State<Boolean>?> { null }

/**
 * Home's own geometry for this window, handed down where the page stands in a pane of the
 * unfolded spread (27.b.8.11.13): there the page lays out from it instead of striking a
 * geometry of its own. The page's own asking takes an abridged set of inputs — no status
 * height, no controls space, the saved rows raw where Home takes its fitted ones — so on
 * the unfolded window the widget and row heights it strikes are not the heights Home
 * gives the same span on the same window, and the size a tall widget's provider is told
 * there is not the size the folded page tells it. A provider that chooses its drawing by
 * the size it is told — the Galaxy gallery chooses its frame so — chooses differently in
 * the pane: the cloud, where the folded stands draw its rectangle. Struck from Home's
 * geometry, the card in the pane is Home's own card for the span, as it is on Home and as
 * the folded page strikes it. Null everywhere else: the page strikes for its own box
 * there, as it always has.
 */
internal val LocalTodayHomeGeometry = compositionLocalOf<HomeGeometry?> { null }

/**
 * The room the last widget keeps above the screen's bottom edge when the list rests at its end
 * (27.b.8.11.1): the page controls step aside on this page now (see HomePageStrip), so the list
 * runs to the edge as the App Library's does and only this breathing room remains. The Add / Done
 * bar keeps the caller's [TODAY_BOTTOM_PADDING_DP] clearance — that reserve is the bar's, not the
 * list's end any more. Since 27.b.8.11.3 the edge this names is the screen's own where the list
 * runs past the box (see the note at the head of this file); where it does not, the room is kept
 * above the box's foot as it was.
 */
private val TODAY_SCROLL_END_ROOM = FolioSpace.XXL.dp

/** The tallest size the page's own menu names, in grid rows: Home's largest named shape is
 *  4 x 6, and the page's list runs on past it however tall a widget stands. */
private const val TODAY_MENU_MAX_ROWS = 6

/** Home's pane margin: the rest between a page's leading edge and its grid (see HomePagePane). */
private val TODAY_PANE_MARGIN = 16.dp

/**
 * The widget page left of Home, the Duo's Today View: widgets alone, on Home's own four-column grid,
 * standing where Home's grid stands, each with its name under it, scrolling freely over the screen's
 * whole height — the scroll runs from the screen's top edge to its bottom edge, and what has not been
 * scrolled to simply continues from what has. Search, the date and the suggestions row stood here
 * once; they are gone (27.b.8.11.0). Editing is reached by holding: empty ground starts it, a widget
 * opens its own small menu (Edit, or Remove), and the Add / Done bar stands only while editing lasts.
 */
@Composable
internal fun TodayView(state: LauncherState, widgets: WidgetController, modifier: Modifier = Modifier,
    onAddWidget: () -> Unit,
    onRemove: (Int) -> Unit, onMove: (Int, Int) -> Unit, bottomPadding: Dp = TODAY_BOTTOM_PADDING_DP.dp,
    /** Where the column starts: Home's content top, so the page begins where Home's apps begin (step 13f). */
    topPadding: Dp = FolioSpace.MEDIUM.dp,
    /** Width of the floating Side Bar's lane to keep clear on the bar's side, as Home's grid and the App Library
     * keep it (0 = the column centres in the whole width, as before). */
    railLane: Dp = 0.dp) {
    val edit = remember { HomeEditMode() }
    androidx.activity.compose.BackHandler(edit.active) { edit.stop() }
    var menuFor by remember { mutableStateOf<Int?>(null) }
    // A carry in editing (27.b.8.11.6): the widget being dragged, the masonry seat it was lifted
    // from (in the ground's own dp), and how far the finger has taken it since, in pixels. The
    // rest of the page is packed without the carried widget while this stands, so the ground it
    // travels over is the ground the drop will settle into.
    var dragId by remember { mutableStateOf<Int?>(null) }
    var dragSeat by remember { mutableStateOf<TodayMasonryTile?>(null) }
    var dragTravel by remember { mutableStateOf(Offset.Zero) }
    // Where the finger last let a carried widget go, in the ground's own dp (27.b.8.11.7):
    // the dropped tile's spring starts there, not at the seat it was lifted from. The tile
    // itself reads and clears it as its spring takes it up.
    var droppedFrom by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    // The flow's speed, the glass lab's word beside the folder's (27.b.8.11.7): a multiplier
    // on the stiffness of the springs that carry the tiles to their seats. Read through an
    // updated state so a tile's spring takes the word as it stands when its run starts,
    // without the word's changing restarting every run on the page.
    val flowSpeedState = rememberUpdatedState(rememberGlassRecipe().todayFlowSpeed)
    val tileBounds = remember { mutableStateMapOf<Int, Rect>() }
    val openMenu: (Int) -> Unit = { menuFor = it }
    // The pager's full-bleed measure, where this page stands in the lifted pager (27.b.8.11.4):
    // there the page itself is the window's whole height and the bars' measure is the pager's
    // business, not this list's — the list fills its page and is cut by the screen's edges as the
    // pager's own bounds are the screen's. Everywhere else (the unfolded panes, the landscape
    // windows, a pager that stands in its box) this is null and the page keeps 27.b.8.11.3's own
    // laying past the box below.
    val pagerLift = LocalPagerWindowLift.current

    ProvideJiggle(edit) {
        BoxWithConstraints(modifier.testTag("today-view")) {
            // The window's own bars, read the way Home's geometry reads them (see
            // rememberHomeGeometry): the box this page stands in is padded by them, so they are
            // the measure of how far the screen's own edges stand outside the box on every side.
            val density = LocalDensity.current
            val layoutDirection = LocalLayoutDirection.current
            val safeDrawing = safeDrawingWithoutIme()
            val cameraInsets = rememberHiddenCameraInsets()
            val windowTop = with(density) { maxOf(safeDrawing.getTop(density), cameraInsets.getTop(density)).toDp() }
            val windowBottom = with(density) { maxOf(safeDrawing.getBottom(density), cameraInsets.getBottom(density)).toDp() }
            val windowLeft = with(density) { maxOf(safeDrawing.getLeft(density, layoutDirection), cameraInsets.getLeft(density, layoutDirection)).toDp() }
            val windowRight = with(density) { maxOf(safeDrawing.getRight(density, layoutDirection), cameraInsets.getRight(density, layoutDirection)).toDp() }
            // Home's own grid for this window, struck by the very derivation Home lays out from, so a
            // widget here stands at the measure of a widget there: four columns at Home's cell width.
            // The asking takes the inputs Home's own takes — the label's height at the person's text
            // size, the two gates, the window's bars — because the space under a row's label is
            // struck inside it (on a measured window from the struck coordinates themselves), and
            // an abridged asking would strike a different space than the one Home's rows keep.
            // In the lifted pager this page stands the window's whole height, but the geometry
            // is struck for the box the bars leave, exactly as when the page filled that box:
            // the derivation judges the window whole from the box plus the bars handed to it
            // below, so a page that handed it the window's height would be judged against a
            // window taller than the one there is — its fit, its capped balance and its struck
            // coordinates all read off a screen that does not exist.
            val boxHeight = if (pagerLift != null) (maxHeight - pagerLift.top - pagerLift.bottom).coerceAtLeast(0.dp) else maxHeight
            // The width the grid is struck for: this box's own, or the window's where the
            // workspace seats the page in a pane of the spread (see LocalTodayGeometryWidth).
            // The height is the box's either way — a pane stands the box's whole height.
            val strikeWidth = LocalTodayGeometryWidth.current ?: maxWidth
            val configuration = LocalConfiguration.current
            val classScale = configuration.classScale
            val preset = duoRuntimePreset(state.presetFor(layoutScreenFor(strikeWidth.value, boxHeight.value, classScale)),
                strikeWidth.value, boxHeight.value, classScale)
            val fillRowsGate = rememberGateOpen(FeatureGate.WIDGETS_FILL_ROWS)
            val duoSpacingGate = rememberGateOpen(FeatureGate.DUO_SPACING)
            // Home's own geometry where the workspace hands it down (the unfolded pane,
            // see LocalTodayHomeGeometry); the page's own strike everywhere else.
            val handedGeometry = LocalTodayHomeGeometry.current
            val geometry = handedGeometry ?: homeGeometry(strikeWidth.value, boxHeight.value, preset, state.labels,
                dockSlots = state.dock.size, classScale = classScale, appRows = state.homeRows,
                fillSpace = state.homeRows == 0, shrinkIconsForRows = state.homeRows > BASE_APP_ROWS,
                labelHeight = with(density) { (LocalLabelSize.current.lineSp * glanceFontFactor(density.fontScale)).sp.toDp().value } + 6f,
                widgetsFillRows = fillRowsGate,
                duoSpacing = duoSpacingGate,
                topInset = windowTop.value, bottomInset = windowBottom.value,
                leftInset = windowLeft.value, rightInset = windowRight.value)
            // TEMPORARY (27.b.8.11.14): the frame inquiry's second measure — the strike this
            // page lays its cards from, noted as it changes, so one reading on the device in
            // each stand can be set against the sizes the hosts publish (the measure in
            // ZeroPaddingWidgetHost). Both go when the frame's cause is struck. (english-only)
            LaunchedEffect(geometry.cellWidth, geometry.widgetHeight, geometry.rowHeight) {
                Diagnostics.event("Today strike: expanded=${geometry.expanded} pane=${handedGeometry != null}" +
                    " cell=${diagDp(geometry.cellWidth)} widgetH=${diagDp(geometry.widgetHeight)} rowH=${diagDp(geometry.rowHeight)}")
            }
            val cell = geometry.cellWidth.dp
            val gridWidth = cell * GRID_COLUMNS
            // The name's line in dp, the measure the masonry counts under every card (the tile
            // strikes the same line for its own drawing, from the same label size and factor).
            val labelLineDp = with(density) { (LocalLabelSize.current.lineSp * glanceFontFactor(density.fontScale)).sp.toDp().value }
            // The grid sizing the picker strikes from this window's geometry, so a widget's size
            // limits are read here the way they were read where it was added: the picker counts
            // the visible Home rows where this counts the grid's whole nine — the limits are
            // read against cell measures, and no size the page's menu names passes six rows.
            val todayTopPitch = (geometry.widgetHeight + 18f) / 2f
            val todayGridSizing = WidgetGridSizing(GRID_COLUMNS, GRID_ROWS, geometry.cellWidth,
                minOf(todayTopPitch, geometry.rowHeight), maxOf(todayTopPitch, geometry.rowHeight),
                10f, 18f, topRowHeightDp = todayTopPitch, appRowHeightDp = geometry.rowHeight)
            // A card stands at the height Home gives its span (27.b.8.11.5): the very height
            // todayCardSize strikes for the bind from this geometry, so the card a provider
            // stands in and the size it is told are the one measure. The name's rest and line
            // ride under the card on top of this, inside the tile (see TodayWidgetTile).
            val todayScroll = rememberScrollState()
            // The column's seat (27.b.8.11.1): beside a Side Bar the column stands where a Home page's
            // grid stands — the pane's margin, then the grid, at the edge away from the bar, mirrored
            // for a left-handed bar — not centred in the width the lane leaves, which left it some
            // 4 dp off the grid's seat on the cover (the owner's captures: the column's left rest
            // 12 dp against the grid's 16, its right rest to the bar 29 against the grid's 24). The
            // Duo's two pages share one grid the same way: its widget column stands on the icon
            // grid's own edges. With no side lane (a bottom dock, the unfolded panes) the column
            // centres on the page, as Home's grid centres there.
            val besideRail = railLane > 0.dp
            // The list's run past the box to the screen's own edges: the bars' measure above and
            // below, or nothing where the page does not stand as a page of the pager on an upright
            // window — beside Home in the unfolded workspace, whose panes are clipped to the box
            // they fill, and in the landscape windows, whose left panel is the next stage's work.
            // In the lifted pager the run is the pager's own (27.b.8.11.4): the page already
            // stands past the box by the same measure, so the list lays out past nothing here —
            // the two measures are the one measure, and striking both would lift the page's
            // contents by the bars twice over.
            val edgeToEdge = pagerLift == null && configuration.screenHeightDp > configuration.screenWidthDp &&
                state.todayUnfolded != "BESIDE" && !geometry.expanded
            val topOverflow = if (edgeToEdge) windowTop else 0.dp
            val bottomOverflow = if (edgeToEdge) windowBottom else 0.dp
            Box(Modifier.fillMaxSize()) {
                // The scroll fills the whole height, as the App Library's list does: the first widget
                // starts at Home's content top, and the last runs to the screen's bottom edge with
                // only the end room to spare — the controls' reserve that fenced it in is gone, the
                // page controls themselves stepping aside on this page (27.b.8.11.1). And the cut is
                // the screen's own (27.b.8.11.2): the soft edge this column wore since 27.b.8.11.0
                // dissolved a widget over the last 28 dp before either edge, a band of fog the
                // owner's eye read as a wall standing in the page — the library's own fade sits on
                // its panelled list, under its header, and reads as the panel's edge, but on this
                // open page a widget is cut by the screen's edge itself, whole until it is gone.
                // The height it fills is the window's, not the box's. Since 27.b.8.11.4 the
                // measure is the pager's where this page stands in the lifted pager: the page
                // itself is the window's height there, the column merely fills it, and the
                // first widget's rest at the top carries the bars' measure out of the lift —
                // its seat is the seat it always kept. Where the pager stands in its box the
                // layout below still measures the column taller than the box by the bars'
                // measure and stands it that far above the box's top (27.b.8.11.3), with the
                // same measure in the same rest; the two roads are never both taken, as the
                // overflows above are struck at nothing under the lift.
                Column(Modifier.fillMaxSize()
                    .layout { measurable, constraints ->
                        val fullHeight = constraints.maxHeight + topOverflow.roundToPx() + bottomOverflow.roundToPx()
                        val placeable = measurable.measure(constraints.copy(minHeight = fullHeight, maxHeight = fullHeight))
                        layout(constraints.maxWidth, constraints.maxHeight) { placeable.placeRelative(0, -topOverflow.roundToPx()) }
                    }
                    // A carry owns the finger while it stands (27.b.8.11.6): the scroll stands
                    // down, so the page cannot drift under a dragged widget.
                    .verticalScroll(todayScroll, enabled = dragId == null)
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { if (!edit.active) edit.start() }) }
                    .padding(start = if (besideRail && !state.leftHanded) TODAY_PANE_MARGIN else 0.dp,
                        top = topPadding + topOverflow + (pagerLift?.top ?: 0.dp), bottom = TODAY_SCROLL_END_ROOM),
                    horizontalAlignment = if (!besideRail) Alignment.CenterHorizontally
                        else if (state.leftHanded) Alignment.End else Alignment.Start) {
                    // The masonry (27.b.8.11.6): the tiles packed as brickwork in list order,
                    // each at the highest, then leftmost, ground its span fits (see
                    // todayMasonry), on the page's own columns, at the gaps the page has always
                    // kept — the grid's pitch across, the geometry's row gap (27.b.8.11.3) down.
                    // While a widget is carried, the rest are packed without it, so they flow
                    // out of its way as it travels, and the carried one rides over them from
                    // the seat it was lifted from, taken by the finger; the ground keeps the
                    // whole list's height throughout, so the page never jumps under a carry.
                    val fullMasonry = todayMasonry(state.todayWidgets, geometry.cellWidth, geometry.widgetHeight,
                        geometry.rowHeight, geometry.labelGap, labelLineDp, geometry.rowGap)
                    val carriedWidget = state.todayWidgets.firstOrNull { it.id == dragId }
                    // The standing tiles' packing while a carry stands: the list without the
                    // carried widget. Where a drop would leave it is read off this ground:
                    // before the first standing tile whose centre its own centre has not
                    // passed, in reading order.
                    val othersMasonry = if (carriedWidget == null) fullMasonry else todayMasonry(
                        state.todayWidgets.filter { it.id != dragId }, geometry.cellWidth, geometry.widgetHeight,
                        geometry.rowHeight, geometry.labelGap, labelLineDp, geometry.rowGap)
                    val dragTarget = if (carriedWidget != null && dragSeat != null) todayInsertionIndex(othersMasonry.tiles,
                        dragSeat!!.xDp + dragSeat!!.slotWidthDp / 2f + with(density) { dragTravel.x.toDp().value },
                        dragSeat!!.yDp + dragSeat!!.tileHeightDp / 2f + with(density) { dragTravel.y.toDp().value }) else -1
                    // The ground as it is drawn: while a carry stands, the carried widget is
                    // packed back in at the drop's place, so the standing tiles flow out of
                    // its way as it travels and the ground it will fill travels with it; the
                    // carried tile itself is drawn at the finger, not at that seat.
                    val shownMasonry = if (carriedWidget == null || dragSeat == null) fullMasonry else {
                        val order = state.todayWidgets.filter { it.id != dragId }.toMutableList()
                        order.add(dragTarget.coerceIn(0, order.size), carriedWidget)
                        todayMasonry(order, geometry.cellWidth, geometry.widgetHeight,
                            geometry.rowHeight, geometry.labelGap, labelLineDp, geometry.rowGap)
                    }
                    val seatOf = shownMasonry.tiles.associateBy { it.widget.id }
                    Box(Modifier.width(gridWidth).height(maxOf(fullMasonry.heightDp, shownMasonry.heightDp).dp)) {
                        state.todayWidgets.forEach { widget ->
                            val carried = widget.id == dragId
                            val seat = if (carried) dragSeat else seatOf[widget.id]
                            // The place the finger leaves this widget at, in the ground's own
                            // dp: kept as the drop (or the cancel) lands, so the tile's spring
                            // starts from the very place it was drawn last (27.b.8.11.7).
                            val letGo: () -> Unit = {
                                dragSeat?.let { from ->
                                    droppedFrom = widget.id to Offset(from.xDp + with(density) { dragTravel.x.toDp().value },
                                        from.yDp + with(density) { dragTravel.y.toDp().value })
                                }
                            }
                            if (seat != null) key(widget.id) {
                                // The tile's drawn place (27.b.8.11.7): the seat is where the
                                // masonry stands it, and a calm spring carries the tile there
                                // from wherever it was drawn last, so a re-pack — the ground
                                // flowing round a carry, a size chosen in a menu, a widget
                                // added or taken away — reads as the page flowing, never as
                                // tiles jumping. A carried tile is not on its spring: it is
                                // drawn at the finger below, and its spring takes it up only
                                // from the place the finger let go (droppedFrom). The place
                                // is read in the layout's own pass, so a run of the spring
                                // re-lays the ground out without re-drawing the tiles' cards.
                                val flow = remember { Animatable(Offset(seat.xDp, seat.yDp), Offset.VectorConverter) }
                                LaunchedEffect(carried, seat.xDp, seat.yDp, droppedFrom) {
                                    if (carried) flow.stop()
                                    else {
                                        droppedFrom?.takeIf { it.first == widget.id }?.let {
                                            flow.snapTo(it.second)
                                            droppedFrom = null
                                        }
                                        flow.animateTo(Offset(seat.xDp, seat.yDp),
                                            FolioMotion.spring(FolioMotion.Settle.first to
                                                FolioMotion.Settle.second * flowSpeedState.value, Offset(0.5f, 0.5f)))
                                    }
                                }
                                TodayWidgetTile(widget, widgets, seat.slotWidthDp.dp, seat.cardHeightDp.dp, geometry.labelGap.dp, edit,
                                    canMoveUp = state.todayWidgets.first() != widget, canMoveDown = state.todayWidgets.last() != widget,
                                    onRemove = { onRemove(widget.id) }, onMove = { onMove(widget.id, it) },
                                    onHoldMenu = openMenu,
                                    onBounds = { tileBounds[widget.id] = it },
                                    onDragStart = {
                                        dragId = widget.id
                                        dragSeat = fullMasonry.tiles.firstOrNull { it.widget.id == widget.id }
                                        dragTravel = Offset.Zero
                                        droppedFrom = null
                                    },
                                    onDrag = { dragTravel += it },
                                    onDragEnd = {
                                        letGo()
                                        val order = state.todayWidgets.filter { it.id != widget.id }.toMutableList()
                                        order.add(dragTarget.coerceIn(0, order.size), widget)
                                        if (order != state.todayWidgets) widgets.setTodayWidgets(order)
                                        dragId = null; dragSeat = null; dragTravel = Offset.Zero
                                    },
                                    onDragCancel = { letGo(); dragId = null; dragSeat = null; dragTravel = Offset.Zero },
                                    modifier = Modifier.absoluteOffset {
                                            if (carried) IntOffset(seat.xDp.dp.roundToPx() + dragTravel.x.roundToInt(),
                                                seat.yDp.dp.roundToPx() + dragTravel.y.roundToInt())
                                            else IntOffset(flow.value.x.dp.roundToPx(), flow.value.y.dp.roundToPx())
                                        }
                                        .zIndex(if (carried) 2f else 0f))
                            }
                        }
                        if (state.todayWidgets.isEmpty()) Text(stringResource(R.string.add_widgets_for_the_things_you_check_mos), color = LocalHomeInk.current.secondary,
                            fontSize = FolioType.SUBHEAD.sp, modifier = Modifier.padding(FolioSpace.TINY.dp))
                    }
                }
                // Editing's bar, floating at the page's foot where the last widget stops: the only
                // furniture the page keeps, and only while editing lasts.
                if (edit.active) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    JigglePill(stringResource(R.string.add_widget_2), Icons.Rounded.Add, description = stringResource(R.string.add_widget)) { onAddWidget() }
                    Spacer(Modifier.width(12.dp))
                    JigglePill(stringResource(R.string.done), emphasized = true) { edit.stop() }
                }
            }
            val held = menuFor?.let { id -> state.todayWidgets.firstOrNull { it.id == id } }
            val heldInfo = rememberWidgetInfo(widgets.manager, held?.id ?: -1)
            if (held != null) {
                // The held widget's own size limits, read the way the picker read them (or the
                // built-in's own, for one of Folio's): the size menu offers Home's list within
                // them, Home's defaults standing in where a provider declares none.
                val heldConstraints = if (held.id < 0) builtinWidgetConstraints(held.id)
                    else heldInfo?.let { widgets.sizing(it, todayGridSizing) }
                TodayWidgetMenu(tileBounds[held.id], held.span, heldConstraints != null,
                    fits = { w, h ->
                        w in (heldConstraints?.minimum?.width ?: 2)..minOf(GRID_COLUMNS, heldConstraints?.maximum?.width ?: GRID_COLUMNS) &&
                            h in (heldConstraints?.minimum?.height ?: 2)..minOf(TODAY_MENU_MAX_ROWS, heldConstraints?.maximum?.height ?: TODAY_MENU_MAX_ROWS)
                    },
                    onEdit = { menuFor = null; edit.start() },
                    onResize = { menuFor = null; widgets.resizeTodayWidget(held.id, it) },
                    onRemove = { menuFor = null; onRemove(held.id) },
                    onClose = { menuFor = null })
            }
        }
    }
}

/** One tile's seat in the masonry: its ground in dp from the ground's own top-left, the slot it
 *  spans across, and the heights of its card and of the whole tile (card, the name's rest and
 *  the name's line). */
internal data class TodayMasonryTile(val widget: TodayWidget, val xDp: Float, val yDp: Float,
    val slotWidthDp: Float, val cardHeightDp: Float, val tileHeightDp: Float)

/** The packed ground: every tile's seat, and the ground's whole height in dp. */
internal data class TodayMasonry(val tiles: List<TodayMasonryTile>, val heightDp: Float)

/**
 * Packs Today widgets as masonry (27.b.8.11.6), in list order: each tile stands at the highest
 * ground it fits — the topmost first, the leftmost of those — on the page's four columns, with
 * [rowGapDp] of the rows' own space under every tile, so a short tile backfills the ground a
 * tall one leaves beside it and no two tiles ever overlap. The packing is a pure function of
 * the list and the measures, so the same list always stands the same way. A tile's height is
 * its card's — struck by [todayCardSize] for its span — with the name's rest ([labelGapDp])
 * and line ([labelLineDp]) riding under it, as the tile draws them.
 */
internal fun todayMasonry(list: List<TodayWidget>, cellWidthDp: Float, widgetHeightDp: Float, rowHeightDp: Float,
    labelGapDp: Float, labelLineDp: Float, rowGapDp: Float): TodayMasonry {
    // A placed tile's exclusion: its column ground, its head, and its height with the rows'
    // space under it, which the next tile's head must clear.
    data class Placed(val col: Int, val y: Float, val w: Int, val h: Float)
    val placed = mutableListOf<Placed>()
    val tiles = mutableListOf<TodayMasonryTile>()
    for (widget in list) {
        val span = widget.span
        val card = todayCardSize(cellWidthDp, widgetHeightDp, rowHeightDp, span)
        val tileHeight = card.heightDp + labelGapDp + labelLineDp
        val width = span.width.coerceIn(1, GRID_COLUMNS)
        // The heads worth trying: the ground's head, and the foot of every placed tile with
        // the rows' space under it — a tile pushed down the ground comes to rest on one of
        // these, never between two of them.
        val heads = sortedSetOf(0f).apply { placed.forEach { add(it.y + it.h + rowGapDp) } }
        var seat: Placed? = null
        outer@ for (y in heads) {
            for (col in 0..(GRID_COLUMNS - width)) {
                val blocked = placed.any { p ->
                    col < p.col + p.w && p.col < col + width &&
                        y < p.y + p.h + rowGapDp && p.y < y + tileHeight + rowGapDp
                }
                if (!blocked) { seat = Placed(col, y, width, tileHeight); break@outer }
            }
        }
        // The last head tried is past every placed tile's foot, so a seat always stands there.
        val at = seat ?: Placed(0, heads.last(), width, tileHeight)
        placed += at
        tiles += TodayMasonryTile(widget, at.col * cellWidthDp, at.y, cellWidthDp * width, card.heightDp, tileHeight)
    }
    return TodayMasonry(tiles, placed.maxOfOrNull { it.y + it.h } ?: 0f)
}

/**
 * Where a carried widget lands among the standing [tiles] (the page packed without it): before
 * the first tile whose centre its own centre — at ([centreXDp], [centreYDp]) in the ground's
 * dp — has not passed in reading order, or at the end when it has passed them all. A centre has
 * passed a tile's when it stands clearly below the tile's centre band, or within the band and
 * to the right of the tile's centre.
 */
internal fun todayInsertionIndex(tiles: List<TodayMasonryTile>, centreXDp: Float, centreYDp: Float): Int {
    for ((index, tile) in tiles.withIndex()) {
        val centreX = tile.xDp + tile.slotWidthDp / 2f
        val centreY = tile.yDp + tile.tileHeightDp / 2f
        val before = centreYDp < centreY - tile.tileHeightDp / 4f ||
            (centreYDp <= centreY + tile.tileHeightDp / 4f && centreXDp < centreX)
        if (before) return index
    }
    return tiles.size
}

/**
 * The Today page's size list (27.b.8.11.7): Home's own list ([widgetSizeChoices]) with one
 * stand of the page's own. Home's list names Extra Large (4 x 6) only where a widget can
 * stand it, so where the widget's own limit — its provider's declared largest height, read
 * in this grid's rows the way the picker reads it, or a built-in card's own declared reach —
 * stops short of six rows, the size never appeared at all, and the page read as if it kept
 * a cap of its own. It keeps none that stops a 4 x 6: no count of widgets is capped anywhere
 * on the page, a saved span can name nine rows ([GRID_ROWS], see [parseTodaySpan]), and the
 * list's own naming stops at six ([TODAY_MENU_MAX_ROWS]), which a 4 x 6 is. The size stands
 * in the list now where the widget's own limit is what stops it, dimmed and unchoosable,
 * with its reason on its row in the menu, so the stop is seen to be the widget's, not the
 * page's. Where the widget can stand it, Home's list stands exactly as it stood.
 */
internal fun todaySizeChoices(span: WidgetSpan, constraintsKnown: Boolean, fits: (Int, Int) -> Boolean): List<WidgetSizeChoice> {
    val choices = widgetSizeChoices(span.width, span.height, constraintsKnown, fits)
    if (choices.any { it.shape == WidgetShape.EXTRA_LARGE }) return choices
    val named = choices.takeWhile {
        it.shape == WidgetShape.SMALL || it.shape == WidgetShape.MEDIUM || it.shape == WidgetShape.LARGE
    }
    return choices.toMutableList().apply {
        add(named.size, WidgetSizeChoice(WidgetShape.EXTRA_LARGE, GRID_COLUMNS, TODAY_MENU_MAX_ROWS, enabled = false, selected = false))
    }
}

/**
 * A held widget's small menu, in the widget menu's own surface and rows ([MenuRow] on
 * [FolioColors.PopoverSurface]): Edit goes into editing, Size opens the page's size list
 * ([todaySizeChoices], within the widget's own limits — 27.b.8.11.6, 27.b.8.11.7), Remove takes the widget
 * off the page. The rest of the full widget menu belongs to Home's placements — its pages and
 * stacks have no Today counterparts — so the page keeps this form of it.
 */
@Composable
private fun TodayWidgetMenu(bounds: Rect?, span: WidgetSpan, constraintsKnown: Boolean, fits: (Int, Int) -> Boolean,
    onEdit: () -> Unit, onResize: (WidgetSpan) -> Unit, onRemove: () -> Unit, onClose: () -> Unit) {
    var showSizes by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        LaunchedEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                w.setDimAmount(0f)
                androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).apply {
                    systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                }
            }
        }
        var origin by remember { mutableStateOf(Offset.Zero) }
        var menuH by remember { mutableIntStateOf(0) }
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }
            .background(Color.Black.copy(alpha = .28f))
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = stringResource(R.string.close_widget_options), onClick = onClose)) {
            val screenW = with(density) { maxWidth.toPx() }
            val screenH = with(density) { maxHeight.toPx() }
            val menuW = with(density) { 260.dp.toPx() }
            val gap = with(density) { 10.dp.toPx() }
            val wLeft = (bounds?.left ?: (screenW - menuW) / 2f) - origin.x
            val wTop = (bounds?.top ?: screenH / 3f) - origin.y
            val wRight = (bounds?.right ?: (screenW + menuW) / 2f) - origin.x
            val wBottom = (bounds?.bottom ?: screenH / 3f + menuH) - origin.y
            val safeTop = with(density) { 56.dp.toPx() }
            val safeBottom = with(density) { 32.dp.toPx() }
            val placeBelow = wBottom + gap + menuH <= screenH - safeBottom || screenH - safeBottom - (wBottom + gap) >= wTop - gap - menuH - safeTop
            val menuLeft = popupLeft((wLeft + wRight) / 2f, menuW, screenW, gap)
            Column(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset {
                    IntOffset(menuLeft.roundToInt(), if (placeBelow) (wBottom + gap).roundToInt() else (wTop - gap - menuH).roundToInt())
                }
                .onGloballyPositioned { menuH = it.size.height }
                .width(260.dp)
                .clip(RoundedCornerShape(FolioRadius.FLOATING.dp))
                .background(FolioColors.PopoverSurface)
                .border(FolioGlass.edge, RoundedCornerShape(FolioRadius.FLOATING.dp))
                .clickable(remember { MutableInteractionSource() }, null) {}) {
                if (!showSizes) {
                    MenuRow(stringResource(R.string.edit), Icons.Rounded.Edit, maxLines = Int.MAX_VALUE,
                        tag = "today-widget-menu-edit") { onEdit() }
                    MenuDivider()
                    MenuRow(stringResource(R.string.size), Icons.AutoMirrored.Rounded.KeyboardArrowRight, maxLines = Int.MAX_VALUE,
                        tag = "today-widget-menu-size") { showSizes = true }
                    MenuDivider()
                    MenuRow(stringResource(R.string.remove_widget_2), Icons.Rounded.RemoveCircleOutline,
                        destructive = true, maxLines = Int.MAX_VALUE, tag = "today-widget-menu-remove") { onRemove() }
                } else {
                    MenuRow(stringResource(R.string.size), Icons.AutoMirrored.Rounded.KeyboardArrowLeft, maxLines = Int.MAX_VALUE,
                        tag = "today-widget-menu-size-back") { showSizes = false }
                    MenuDivider()
                    todaySizeChoices(span, constraintsKnown, fits).forEach { choice ->
                        val label = when (choice.shape) {
                            WidgetShape.SMALL -> stringResource(R.string.small)
                            WidgetShape.MEDIUM -> stringResource(R.string.medium)
                            WidgetShape.LARGE -> stringResource(R.string.large)
                            // A dimmed Extra Large is the page's own stand (see
                            // todaySizeChoices): the size the widget's own limit stops,
                            // named with its reason instead of vanishing.
                            WidgetShape.EXTRA_LARGE -> stringResource(
                                if (choice.enabled) R.string.widget_size_extra_large else R.string.widget_size_extra_large_blocked)
                            WidgetShape.TINY -> stringResource(R.string.widget_shape_tiny)
                            WidgetShape.ROW -> stringResource(R.string.widget_shape_row)
                            WidgetShape.COLUMN -> stringResource(R.string.widget_shape_column)
                            WidgetShape.CURRENT -> stringResource(R.string.widget_size_dimensions, choice.width, choice.height)
                        }
                        MenuRow(label, checked = choice.selected, enabled = choice.enabled, maxLines = Int.MAX_VALUE,
                            tag = "today-widget-size-${choice.shape.name.lowercase()}") {
                            if (!choice.selected) onResize(WidgetSpan(choice.width, choice.height))
                            onClose()
                        }
                        MenuDivider()
                    }
                }
            }
        }
    }
}

/**
 * The two looks a Today tile takes at its hosted widget's shape — shortly after the first draw, then a later one
 * for a slow provider — the same two looks WidgetSlot takes (HomeWidgets.kt). The delays are spelled out here
 * because WidgetSlot's are private to its file.
 */
private const val TODAY_RECT_FILL_FIRST_DELAY_MS = 300L
private const val TODAY_RECT_FILL_SECOND_DELAY_MS = 1500L

/** The host view of one tile, held outside snapshot state: the AndroidView factory runs while the node is created, and writing state there would reschedule composition. */
private class TodayHostViewRef { var view: android.view.View? = null }

@Composable
private fun TodayWidgetTile(widget: TodayWidget, widgets: WidgetController, slotWidth: Dp, cardHeight: Dp, labelGap: Dp, edit: HomeEditMode,
    canMoveUp: Boolean, canMoveDown: Boolean, onRemove: () -> Unit, onMove: (Int) -> Unit,
    onHoldMenu: (Int) -> Unit, onBounds: (Rect) -> Unit,
    onDragStart: () -> Unit = {}, onDrag: (Offset) -> Unit = {}, onDragEnd: () -> Unit = {}, onDragCancel: () -> Unit = {},
    modifier: Modifier = Modifier) {
    // The name's line at Home's measure (see the note at the head of this file): the label size's
    // own line height at the glance factor, the same strike the folder panel reads. The name
    // stands under the card, outside it (27.b.8.11.5): the tile stands the card's whole height
    // first and the name's rest and line on top of it, where the name's measure once came out
    // of the card itself and left it short of the height its provider draws for.
    // The workspace's hold word (27.b.8.11.12): read here so the tile re-reads its hosted
    // view's word the moment the stand settles or sets off. The word is given only in the
    // unfolded widget pane; everywhere else there is nothing to tell the view.
    val sizePublishHold = LocalWidgetSizePublishHold.current
    val sizePublishHeld = sizePublishHold?.value ?: false
    val density = LocalDensity.current
    val labelFactor = glanceFontFactor(density.fontScale)
    val labelLine = with(density) { (LocalLabelSize.current.lineSp * labelFactor).sp.toDp() }
    // Home's widget measure: the card stands 5 dp in from its slot on every side, so two cards side
    // by side stand 10 dp apart, as two widgets on Home do.
    val cardWidth = (slotWidth - 10.dp).coerceAtLeast(0.dp)
    // The shape of the widget in this tile, read from its own pixels when it is bound; Folio's own cards always
    // fill it. A rebind or a resize clears the read and it is taken again; a provider change (an app update
    // redrawing the widget) does the same — the same read WidgetSlot takes on Home.
    val rectFill = remember(widget.id) { WidgetRectFill() }
    val hostViewRef = remember(widget.id) { TodayHostViewRef() }
    LaunchedEffect(widget.id, WidgetContentSize(cardWidth.value, cardHeight.value), WidgetShapeRefresh.version) {
        if (widget.id < 0) return@LaunchedEffect
        rectFill.clear(widget.id)
        delay(TODAY_RECT_FILL_FIRST_DELAY_MS)
        sampleWidgetRectFill(hostViewRef.view)?.let { rectFill.record(widget.id, it) }
        delay(TODAY_RECT_FILL_SECOND_DELAY_MS - TODAY_RECT_FILL_FIRST_DELAY_MS)
        sampleWidgetRectFill(hostViewRef.view)?.let { rectFill.record(widget.id, it) }
    }
    Column(modifier.width(slotWidth).height(cardHeight + labelGap + labelLine), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(cardWidth).height(cardHeight)
            .onGloballyPositioned { val at = it.positionOnScreen(); onBounds(Rect(at, Size(it.size.width.toFloat(), it.size.height.toFloat()))) }
            .then(if (widget.id < 0) Modifier.jiggle("today-${widget.id}", .5f) else Modifier)
            // A hold anywhere on the card opens the widget's menu. A built-in card takes the hold
            // itself (below) and consumes it, so this never fires twice; a hosted view's hold lands
            // here, the card's parent, as the finger's press is offered to the page first.
            .then(if (!edit.active) Modifier.pointerInput(widget.id) {
                detectTapGestures(onLongPress = { onHoldMenu(widget.id) })
            } else Modifier)
            // In editing, a hold and a drag carries the widget (27.b.8.11.6): the drag waits for
            // the hold, so a plain swipe still scrolls the page, and once it begins it consumes
            // the finger whole — the page's scroll stands down for it (see TodayView) and the
            // pager's turn never takes it. A built-in card's own taps land inside the card; a
            // hosted view's press is offered to this parent first, as the hold's was.
            .then(if (edit.active) Modifier.pointerInput(widget.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart() },
                    onDrag = { change, amount -> change.consume(); onDrag(amount) },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragCancel() })
            } else Modifier)
            // The soft shadow under a rectangular card, outside the clip — the same shadow Home's slots carry.
            .widgetDropShadow(rectFill.fillsRect(widget.id))) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(FolioRadius.PANEL.dp))) {
                // A tap on a clock or a date opens its app, as on Home; holding a card opens its menu.
                if (widget.id < 0) {
                    CompositionLocalProvider(LocalWidgetHold provides { onHoldMenu(widget.id) }) {
                        BuiltinWidgetCard(widget.id, -1, opensApp = true) { if (!edit.active) edit.start() }
                    }
                } else {
                    val info = rememberWidgetInfo(widgets.manager, widget.id)
                    if (info == null) Box(Modifier.fillMaxSize().background(Glass.copy(alpha = .2f)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.widget_unavailable), color = Color.White.copy(alpha = .8f), fontSize = FolioType.FOOTNOTE.sp)
                            TextButton(onClick = onRemove) { Text(stringResource(R.string.remove), color = Color.White, fontSize = FolioType.FOOTNOTE.sp) }
                        }
                    } else {
                        key(widget.id) {
                            AndroidView(factory = { widgets.host.createView(it, widget.id, info).also { hostViewRef.view = it } },
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(FolioRadius.PANEL.dp)),
                                update = { view -> if (sizePublishHold != null) (view as? ZeroPaddingWidgetHostView)?.setSizePublishHeld(sizePublishHeld) })
                        }
                        // Only a rectangle gets the light: a circle or a custom shape keeps its own silhouette.
                        // A built-in card never reaches here — its light comes from GlassCard itself.
                        if (rectFill.fillsRect(widget.id)) Box(Modifier.matchParentSize().widgetLightDepth())
                    }
                }
            }
            if (edit.active) {
                JiggleRemoveButton(stringResource(R.string.remove_widget), inset = (-6).dp, onRemove = onRemove)
                Row(Modifier.align(Alignment.BottomEnd).padding(FolioSpace.SMALL.dp).clip(CircleShape).background(Color.Black.copy(alpha = .45f))) {
                    if (canMoveUp) TodayArrow(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.move_up)) { onMove(-1) }
                    if (canMoveDown) TodayArrow(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.move_down)) { onMove(1) }
                }
            }
        }
        // The widget's name under its card, as the Duo's Today page names every widget — dressed
        // as an app's name on Home (27.b.8.11.2): the label size at the glance factor, the ink's
        // own shadow under it, no weight of its own.
        val ink = LocalHomeInk.current
        Text(widgetLabel(LocalContext.current, widget.id, widgets), color = ink.primary,
            fontSize = (LocalLabelSize.current.sp * labelFactor).sp,
            lineHeight = (LocalLabelSize.current.lineSp * labelFactor).sp,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = androidx.compose.ui.text.TextStyle(fontFamily = FolioFonts.Text, shadow = ink.labelShadow),
            modifier = Modifier.fillMaxWidth().padding(top = labelGap).height(labelLine))
    }
}

@Composable
private fun TodayArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(FolioTouch.MIN.dp).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}
