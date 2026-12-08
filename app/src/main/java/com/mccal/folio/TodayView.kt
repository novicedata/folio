package com.mccal.folio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.roundToInt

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
 */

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
            val safeDrawing = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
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
            val configuration = LocalConfiguration.current
            val classScale = configuration.classScale
            val preset = duoRuntimePreset(state.presetFor(layoutScreenFor(maxWidth.value, boxHeight.value, classScale)),
                maxWidth.value, boxHeight.value, classScale)
            val geometry = homeGeometry(maxWidth.value, boxHeight.value, preset, state.labels,
                dockSlots = state.dock.size, classScale = classScale, appRows = state.homeRows,
                fillSpace = state.homeRows == 0, shrinkIconsForRows = state.homeRows > BASE_APP_ROWS,
                labelHeight = with(density) { (LocalLabelSize.current.lineSp * glanceFontFactor(density.fontScale)).sp.toDp().value } + 6f,
                widgetsFillRows = rememberGateOpen(FeatureGate.WIDGETS_FILL_ROWS),
                duoSpacing = rememberGateOpen(FeatureGate.DUO_SPACING),
                topInset = windowTop.value, bottomInset = windowBottom.value,
                leftInset = windowLeft.value, rightInset = windowRight.value)
            val cell = geometry.cellWidth.dp
            val gridWidth = cell * GRID_COLUMNS
            // A card stands at the height Home gives its span (27.b.8.11.5): the geometry's own
            // two-row widget height for one Today row, and two app rows more for a large one's
            // second — the very heights todayCardSize strikes for the bind, so the card a
            // provider stands in and the size it is told are the one measure. The name's rest
            // and line ride under the card on top of this, inside the tile (see TodayWidgetTile).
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
                    .verticalScroll(todayScroll)
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { if (!edit.active) edit.start() }) }
                    .padding(start = if (besideRail && !state.leftHanded) TODAY_PANE_MARGIN else 0.dp,
                        top = topPadding + topOverflow + (pagerLift?.top ?: 0.dp), bottom = TODAY_SCROLL_END_ROOM),
                    horizontalAlignment = if (!besideRail) Alignment.CenterHorizontally
                        else if (state.leftHanded) Alignment.End else Alignment.Start) {
                    // The rows keep the space Home's rows keep under a name (27.b.8.11.3): the
                    // geometry's own row gap between one row and the next, where the rows once
                    // stood directly on one another. The columns already share the grid's pitch
                    // and the card's rest inside its slot, and stand as they were.
                    Column(Modifier.width(gridWidth), verticalArrangement = Arrangement.spacedBy(geometry.rowGap.dp)) {
                        todayRows(state.todayWidgets).forEach { row ->
                            Row {
                                row.forEach { widget ->
                                    // TodaySize counts in half-grid columns (small 1, medium 2), the count
                                    // its stored name has always carried: on the four-column grid a card
                                    // spans twice that in columns, and its rows in the card measure above.
                                    val slotWidth = cell * (widget.size.columns * 2)
                                    val cardHeight = (geometry.widgetHeight + (widget.size.rows - 1) * 2f * geometry.rowHeight).dp
                                    TodayWidgetTile(widget, widgets, slotWidth, cardHeight, geometry.labelGap.dp, edit,
                                        canMoveUp = state.todayWidgets.first() != widget, canMoveDown = state.todayWidgets.last() != widget,
                                        onRemove = { onRemove(widget.id) }, onMove = { onMove(widget.id, it) },
                                        onHoldMenu = openMenu,
                                        onBounds = { tileBounds[widget.id] = it })
                                }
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
            if (held != null) TodayWidgetMenu(tileBounds[held.id],
                onEdit = { menuFor = null; edit.start() },
                onRemove = { menuFor = null; onRemove(held.id) },
                onClose = { menuFor = null })
        }
    }
}

/** Packs Today widgets into rows of up to two columns, in order. */
internal fun todayRows(list: List<TodayWidget>): List<List<TodayWidget>> {
    val rows = mutableListOf<MutableList<TodayWidget>>()
    list.forEach { widget ->
        val last = rows.lastOrNull()
        val used = last?.sumOf { it.size.columns } ?: 2
        if (last != null && used + widget.size.columns <= 2 && last.all { it.size.rows == widget.size.rows }) last += widget
        else rows += mutableListOf(widget)
    }
    return rows
}

/**
 * A held widget's small menu, in the widget menu's own surface and rows ([MenuRow] on
 * [FolioColors.PopoverSurface]): Edit goes into editing, Remove takes the widget off the page.
 * The full widget menu belongs to Home's placements — its sizes, pages and stacks have no Today
 * counterparts — so the page keeps this two-row form of it.
 */
@Composable
private fun TodayWidgetMenu(bounds: Rect?, onEdit: () -> Unit, onRemove: () -> Unit, onClose: () -> Unit) {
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
                MenuRow(stringResource(R.string.edit), Icons.Rounded.Edit, maxLines = Int.MAX_VALUE,
                    tag = "today-widget-menu-edit") { onEdit() }
                MenuDivider()
                MenuRow(stringResource(R.string.remove_widget_2), Icons.Rounded.RemoveCircleOutline,
                    destructive = true, maxLines = Int.MAX_VALUE, tag = "today-widget-menu-remove") { onRemove() }
            }
        }
    }
}

@Composable
private fun TodayWidgetTile(widget: TodayWidget, widgets: WidgetController, slotWidth: Dp, cardHeight: Dp, labelGap: Dp, edit: HomeEditMode,
    canMoveUp: Boolean, canMoveDown: Boolean, onRemove: () -> Unit, onMove: (Int) -> Unit,
    onHoldMenu: (Int) -> Unit, onBounds: (Rect) -> Unit) {
    // The name's line at Home's measure (see the note at the head of this file): the label size's
    // own line height at the glance factor, the same strike the folder panel reads. The name
    // stands under the card, outside it (27.b.8.11.5): the tile stands the card's whole height
    // first and the name's rest and line on top of it, where the name's measure once came out
    // of the card itself and left it short of the height its provider draws for.
    val density = LocalDensity.current
    val labelFactor = glanceFontFactor(density.fontScale)
    val labelLine = with(density) { (LocalLabelSize.current.lineSp * labelFactor).sp.toDp() }
    // Home's widget measure: the card stands 5 dp in from its slot on every side, so two cards side
    // by side stand 10 dp apart, as two widgets on Home do.
    val cardWidth = (slotWidth - 10.dp).coerceAtLeast(0.dp)
    Column(Modifier.width(slotWidth).height(cardHeight + labelGap + labelLine), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(cardWidth).height(cardHeight)
            .onGloballyPositioned { val at = it.positionOnScreen(); onBounds(Rect(at, Size(it.size.width.toFloat(), it.size.height.toFloat()))) }
            .then(if (widget.id < 0) Modifier.jiggle("today-${widget.id}", .5f) else Modifier)
            // A hold anywhere on the card opens the widget's menu. A built-in card takes the hold
            // itself (below) and consumes it, so this never fires twice; a hosted view's hold lands
            // here, the card's parent, as the finger's press is offered to the page first.
            .then(if (!edit.active) Modifier.pointerInput(widget.id) {
                detectTapGestures(onLongPress = { onHoldMenu(widget.id) })
            } else Modifier)) {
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
                    } else key(widget.id) {
                        AndroidView(factory = { widgets.host.createView(it, widget.id, info) },
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(FolioRadius.PANEL.dp)))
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
            style = androidx.compose.ui.text.TextStyle(shadow = ink.labelShadow),
            modifier = Modifier.fillMaxWidth().padding(top = labelGap).height(labelLine))
    }
}

@Composable
private fun TodayArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(FolioTouch.MIN.dp).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}
