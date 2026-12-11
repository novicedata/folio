@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mccal.folio

import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import android.appwidget.AppWidgetProviderInfo
import android.os.UserManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
internal fun ExpandedWorkspace(
    nativePager: androidx.compose.foundation.pager.PagerState,
    motion: WorkspacePageMotion,
    /** The pager's gesture word (see [PageGestureLimits]): its rubber band's stretch, which the
     *  panes are drawn riding where the widget page stands (27.b.8.11.13, see spreadScroll). */
    gestures: PageGestureLimits,
    firstHome: Int,
    leftPageContent: @Composable (Dp, Dp, Modifier) -> Unit,
    /** The far-right page's Library content (8.11.65): takes the grid's centre (anchorX)
     *  and the screen centre (centreY), both struck by this workspace for the trailing
     *  pane's stand, and [visible] — whether the page is (entering) the viewport. The
     *  trailing pane is only composed when showTrailing holds (the pane stands in the
     *  visible window), so the pane passes true; the folded page's own gate lives in
     *  PagerSection (8.11.67). */
    libraryContent: @Composable (Dp, Dp, Modifier, Boolean) -> Unit,
    /** The posture the window stands in, for the Library's per-posture spec. */
    layoutScreen: LayoutScreen,
    /** Whether the page before Home is the widget page (Today), as against Discover: the
     *  widget page stands in the spread in the leading pane's seat (27.b.8.11.10), where
     *  Discover keeps its full-width pane before Home. */
    leftPageIsToday: Boolean = false,
    /** iPad-style Today View kept beside Home in place of the unfolded-only page. */
    besideContent: (@Composable (Modifier) -> Unit)? = null,
    visibleHomePages: Int,
    panelWidth: Dp,
    /** Width of the floating Side Bar's lane at the end edge; zero when the bar is at the start edge or absent. */
    railLaneWidth: Dp = 0.dp,
    contentHeight: Dp,
    bottomSpace: Dp,
    geometry: HomeGeometry,
    state: LauncherState,
    previewSlots: List<String?>,
    previewLeadingSlots: List<String?>,
    previewWidgetPlacements: List<WidgetPlacement>,
    appsById: Map<String, AppEntry>,
    widgets: WidgetController,
    drag: HomeDragState,
    target: DropTarget?,
    insertionTarget: DropTarget?,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit,
    onActions: (AppEntry) -> Unit,
    onWidget: (Int) -> Unit,
    onFolder: (String) -> Unit,
    onEmptyWidget: (Int) -> Unit,
    onMove: (String, Int) -> Unit = { _, _ -> },
    /** A tap on the message Home shows when apps or the layout couldn't be loaded. */
    onProblem: () -> Unit,
    /** The backdrop a folder tile's glass strikes over (27.b.8.7.90): the wallpaper's own recorded
     *  layer, handed down from the pager section. Null keeps the tile's flat plate. */
    tileBackdrop: Backdrop? = null,
) {
    val density = LocalDensity.current
    val viewportWidth = motion.pageWidth
    val stride = motion.homeStride
    val initialHomeOrigin = with(density) { panelWidth.toPx() }
    val homePaneWidth = with(density) { (geometry.gridWidth + 16f).dp.toPx() }
    // The gap past the spread's right-hand page is wider than the gap between the two pages
    // (27.b.8.7.62): the pair keeps the struck spacing (the stride itself), while a page standing
    // past the right-hand one parks further out by this much again, so at rest its first column
    // stands off the window altogether instead of showing through the Side Bar's glass in its
    // lane. The extra rides the pager's own position — a page travelling in covers it as it
    // comes, a page travelling out gains it as it goes — so the pair's own spacing never
    // changes, and nothing is faded, hidden or clipped to do it; the lane's treatment below
    // only ever reads the place a page truly stands. Struck off the fit road's parking, the
    // wider of the two: the parked pane's edge at 817.7, plus the 29.6 its first column stands
    // inside it (the 16 dp margin and the icon centred in its 87.7 cell), puts the first icon
    // at 847.3 against the window's 932 edge — 84.7 to clear it, and the rest is margin for
    // the bars' own rounding of the window they report.
    val outerGapPx = with(density) { 88.dp.toPx() }
    fun parkingExtraPx(page: Int, physicalPosition: Float): Float {
        if (railLaneWidth <= 0.dp) return 0f
        // The widget page's segment (27.b.8.11.14): the spread's left end is where that
        // segment rests — the widget page beside Home 1, with no page past it — so through
        // the whole of it the parking is read at Home's rest. A pane travelling into the
        // segment no longer gains the outer gap as it goes (the first pull at the end used
        // to slide Home's first pane out by the gap and leave it standing there, a fix the
        // owner had to drag back), and the spread's picture is one picture whether Home or
        // the widget page is the pager's current page. Discover's crossing, whose segment
        // is a true crossing, keeps the travel it has always had.
        val logical = (physicalPosition - firstHome).let { if (leftPageIsToday) it.coerceAtLeast(0f) else it }
        val travel = page - logical
        // The overshoot's two sides (27.b.8.11.17): the reading above is the right side's —
        // a pane standing out to the right covers the extra as it comes and gains it as it
        // goes, across the whole of the turn, as it has since 27.b.8.7.62. 27.b.8.11.16
        // compressed that ramp into the turn's first share, so every pane in the window
        // rode stuck to its neighbours at the stride's spacing; the owner's word is that
        // this is not the spacing he struck — the spacing is the overshoot itself, the one
        // the turn one way has always kept, and the turn the other way is to keep it too.
        // The ramp runs the whole turn again. And the left side takes its share of the
        // same rule at last: it never had one — a pane standing out to the left kept the
        // plain stride however far out it stood, so the widget page rode stuck to Home
        // through the whole of the turn that carries it off the window's left edge, where
        // a pane going off the right edge draws away from its neighbour by the whole gap
        // as it goes. A pane a full page or more out at the left now gains the same extra
        // on its own side, read off how far past the one page out it stands — so the pane
        // beside the seat keeps the stride at the seat itself — and the widget page, no
        // exception, covers the gap as it comes back and gains it as it goes out: far
        // past the screen while it stands out, attached as it arrives, the mirror of the
        // right side's pane. At a whole page the seat and every pane standing in the
        // window keep the rests they always had; a pane a full page out at the left
        // stands the extra further out, wholly off the window as it stood, and the
        // margin's and the lane's rest-only clearing reads the same rests it always did.
        val outLeft = (logical - page - 1f).coerceIn(0f, 1f)
        return outerGapPx * travel.coerceIn(0f, 1f) - outerGapPx * outLeft
    }
    val stateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    // The widget page's size word (27.b.8.11.12): true while the pager is still turning — a
    // drag or the settle that follows it — and handed to the page where it stands in the
    // leading pane below, so its hosted views publish their sizes only at the rest. Since
    // 27.b.8.11.13 the word also stands while the stand itself is still settling: the pane's
    // first frames as it is composed, and the frames after a posture change, where the size
    // the page strikes can still change under it. A size published in those frames is an
    // in-between measure, and a provider that draws once for a size it is told and keeps the
    // drawing (the store widget of 27.b.8.11.4) would keep the in-between drawing — the
    // gallery's cloud frame, where the settled size draws the folded page's rectangle. The
    // word stands until the struck measures below have stood unchanged for two frames, so
    // the first size a host in the pane publishes is the size it rests at.
    var todayStrikeSteady by remember { mutableStateOf(false) }
    val todayStrikeKey = listOf(viewportWidth, geometry.cellWidth, geometry.widgetHeight,
        geometry.rowHeight, geometry.labelGap, geometry.rowGap)
    LaunchedEffect(todayStrikeKey) {
        todayStrikeSteady = false
        withFrameNanos { }
        withFrameNanos { }
        todayStrikeSteady = true
    }
    val todaySizePublishHeld = remember(nativePager) {
        derivedStateOf { nativePager.isScrollInProgress || !todayStrikeSteady }
    }
    // The widget pane's lift past the window's bars (27.b.8.11.14): the bars read the way
    // Home's geometry and the folded pager's lift read them — the safe drawing area against
    // the hidden camera's keep-out, the greater on each side, which is also the measure the
    // launcher's root pads this whole stand by. The pane is measured past the workspace's
    // box by that much and stood above it by the top's share (see its stand below), so its
    // frame is the window's own: its column runs to the screen's top and bottom edges and
    // is cut only where the screen itself ends, the folded page's picture since 27.b.8.11.4.
    // The lift is the pane's alone — the box and every Home pane in it keep their frame and
    // their struck seats exactly as they stood.
    val paneBarInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    val paneCameraInsets = rememberHiddenCameraInsets()
    val paneLiftTopPx = with(density) { maxOf(paneBarInsets.getTop(density), paneCameraInsets.getTop(density)) }
    val paneLiftBottomPx = with(density) { maxOf(paneBarInsets.getBottom(density), paneCameraInsets.getBottom(density)) }
    val paneLift = PagerWindowLift(with(density) { paneLiftTopPx.toDp() }, with(density) { paneLiftBottomPx.toDp() })
    // The pane's card strike (27.b.8.11.16, see duoWidgetCardStrike in LayoutModel): the
    // geometry handed to the page in the pane carries the folded page's own widget height
    // and row pitch where the page's cell is a measured one, so the sizes its hosts publish
    // are the folded page's sizes to the decimal — the frame a provider draws for the page
    // is then the one frame in every stand. Home's own panes keep the handed geometry
    // exactly as it was struck; only the copy the page is given changes, and only in the
    // two heights the card strike reads.
    val paneGeometry = duoWidgetCardStrike(geometry.cellWidth)?.let { strike ->
        geometry.copy(widgetHeight = strike.first, rowHeight = strike.second)
    } ?: geometry
    // The spread's scroll at the seat a position rests at. The widget page stands in the
    // leading pane beside Home at rest — a page of the spread, already there — so its turn
    // travels nothing (27.b.8.11.12): the pager's word still turns (the page becomes current,
    // the strip steps aside, the focus moves), but through the whole of the page's segment
    // the panes rest at the scroll Home rests at, and the page's seat is the spread's left
    // end, with no seat and no state past it. The mapping itself keeps the stride struck in
    // 27.b.8.11.10: the gesture's own road — its drag conversion, its release measure and
    // the rubber band past this end — runs on it untouched, and only the drawing is held.
    // Discover's segment is never floored: its pane still crosses the full width.
    fun seatScroll(physicalPosition: Float): Float =
        if (leftPageIsToday) motion.offset(physicalPosition).coerceAtLeast(0f) else motion.offset(physicalPosition)
    // The scroll the panes are DRAWN at: the seat, plus the rubber band's share where the
    // widget page stands (27.b.8.11.13). Past the spread's left end the pager's position is
    // clamped at the page, so the band's travel past it lives only in the gesture layer's
    // stretch — which the folded pages draw as their layer's slide. Folding it into the
    // drawing here lets the widget pane ride the band the way a folded page does, beside
    // the Home panes it stands with, its seat travelling with the finger's excess and back
    // with the settle, instead of the whole layer sliding under a spread that stands still.
    // The band's curve and measure are the gesture layer's own, untouched; the rest
    // judgments — the margin's and the lane's clearing, the panes kept composed — keep
    // reading the seat alone, exactly as they did.
    fun spreadScroll(physicalPosition: Float): Float =
        seatScroll(physicalPosition) + if (leftPageIsToday) gestures.stretch else 0f
    val visibleHomes by remember(nativePager, motion, firstHome, visibleHomePages, initialHomeOrigin, homePaneWidth, leftPageIsToday) {
        derivedStateOf(structuralEqualityPolicy()) {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            val scroll = seatScroll(physicalPosition)
            val intersectingHomes = (0 until visibleHomePages).filter { page ->
                val start = initialHomeOrigin + page * stride
                start + homePaneWidth > scroll && start < scroll + viewportWidth
            }
            val nearestLogicalPage = nativePager.currentPage - firstHome
            // While Discover is current, keep the initial Home pair cached. Otherwise Home 2
            // is recreated midway through the first native exit and provider inflation can
            // block the gesture frame even though that pane began offscreen.
            val retentionAnchor = nearestLogicalPage.coerceAtLeast(0)
            (intersectingHomes + (retentionAnchor - 1..retentionAnchor + 1))
                .filter { it in 0 until visibleHomePages }.distinct().sorted()
        }
    }
    val place: Modifier.(Int, Float) -> Modifier = { page, x ->
        offset {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            IntOffset((x + parkingExtraPx(page, physicalPosition) - spreadScroll(physicalPosition)).roundToInt(), 0)
        }
    }
    // The widget pane's place at its lifted stand (27.b.8.11.14): the pane is measured past
    // the box by the bars' measure and stood above the box by the top's share — the folded
    // pager's full-bleed measure (27.b.8.11.4) struck on the one pane — while the size
    // reported out is the box's own, so the spread around it stands exactly as it stood.
    // Sideways it is the lane's own place, read from the same scroll the panes are drawn at.
    val placeWidgetPane: Modifier.(Int, Float) -> Modifier = { page, x ->
        layout { measurable, constraints ->
            val fullHeight = constraints.maxHeight + paneLiftTopPx + paneLiftBottomPx
            val placeable = measurable.measure(constraints.copy(minHeight = fullHeight, maxHeight = fullHeight))
            layout(placeable.width, constraints.maxHeight) {
                val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
                placeable.placeRelative(
                    (x + parkingExtraPx(page, physicalPosition) - spreadScroll(physicalPosition)).roundToInt(),
                    -paneLiftTopPx)
            }
        }
    }
    // A pane that has slid off to the left leaves its last stretch in the margin before the first grid column (the panes
    // start 259 px in, so the one before is not gone when the next arrives). That edge is not a page to look at: once only
    // the margin holds it, it is moved out of reach so a touch there cannot land on it.
    val marginPx = (initialHomeOrigin - stride).coerceAtLeast(0f)
    // The Side Bar's lane at the end edge gets the same treatment as the start margin. A pane the pager keeps
    // composed beside the visible pair parks its first column in that lane, where it shows through the floating
    // bar's glass even at rest: once the lane holds it, it is moved out of reach.
    val lanePx = with(density) { railLaneWidth.toPx() }
    val laneStartPx = viewportWidth - lanePx
    // The moving out of reach is a rest-only affair, and there is no fade any more (27.b.8.7.64):
    // a travelling pane rides out whole, the Duo's way — under the bar's lane and out of the
    // window at the end edge, off the start edge the same — drawn exactly as it stands until it
    // is gone. The throws above stand guard over the settled spread alone, at the very places
    // they always stood, so a parked pane's rest is what 27.b.8.7.62 struck: its first column
    // off the window (935.3 on the fit road, 943.8 on the struck one, against the 932 edge),
    // and the margin's pane wholly past the margin. The moment a swipe begins, every pane is
    // simply where it stands.
    val clearOfMargin: Modifier.(Int, Float) -> Modifier = { page, x ->
        graphicsLayer {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            val scroll = seatScroll(physicalPosition)
            val extra = parkingExtraPx(page, physicalPosition)
            val right = x + extra - scroll + homePaneWidth
            val left = x + extra - scroll
            val atRest = nativePager.currentPageOffsetFraction == 0f
            val hidden = atRest && right <= marginPx
            val inLane = atRest && lanePx > 0f && left >= laneStartPx
            translationX = if (hidden) -2f * homePaneWidth else if (inLane) 2f * homePaneWidth else 0f
        }
    }
    val showDiscover by remember(nativePager, firstHome) {
        derivedStateOf(structuralEqualityPolicy()) {
            firstHome > 0 && nativePager.currentPage + nativePager.currentPageOffsetFraction <= firstHome + .25f
        }
    }
    val leadingX = initialHomeOrigin - stride
    val showLeading by remember(nativePager, motion, firstHome, panelWidth, leadingX, homePaneWidth, leftPageIsToday) {
        derivedStateOf(structuralEqualityPolicy()) {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            val scroll = seatScroll(physicalPosition)
            panelWidth.value > 0f && physicalPosition - firstHome < 2.25f &&
                leadingX - scroll + homePaneWidth > -24f
        }
    }
    // The trailing pane's seat, the leading pane's mirror: one stride past the last Home
    // pane, where the far-right widget page stands. Its showing mirrors showLeading — within
    // the same 2.25-page window of the spread's right end, and with its left edge inside the
    // window's right edge (plus the same 24 px grace). No left-page gate: the right page is
    // always the widget page, whatever the left page is.
    val trailingX = initialHomeOrigin + visibleHomePages * stride
    val showTrailing by remember(nativePager, motion, firstHome, panelWidth, trailingX, homePaneWidth) {
        derivedStateOf(structuralEqualityPolicy()) {
            val physicalPosition = nativePager.currentPage + nativePager.currentPageOffsetFraction
            val scroll = seatScroll(physicalPosition)
            panelWidth.value > 0f && physicalPosition - firstHome > visibleHomePages - 1 - 2.25f &&
                trailingX - scroll < viewportWidth + 24f
        }
    }
    Box(Modifier.fillMaxSize().testTag("expanded-workspace")) {
        // The widget pane stands in a layer of its own, under the clipped box (27.b.8.11.14):
        // lifted past the bars, it must not be cut by the box's bounds, which stand at the
        // bars' own lines — the wall its column broke on at the top and the bottom alike,
        // where the folded page runs to the screen's edges. It is composed first, so the
        // panes keep the order they have always drawn in — the leading pane under Home's
        // panes, its touches taken last — and its state keeping keeps the seat's own key.
        // A beside stand keeps its pane in the box below, as it always has: the lift is the
        // pager's widget page's, and that page is never the beside stand.
        if (showLeading && leftPageIsToday && besideContent == null) {
            key("expanded-leading-home") {
                stateHolder.SaveableStateProvider("expanded-leading-home") {
                    Box(Modifier.placeWidgetPane(-1, leadingX).clearOfMargin(-1, leadingX).width((geometry.gridWidth + 16f).dp).fillMaxHeight()
                        .testTag("expanded-leading-home")) {
                        CompositionLocalProvider(LocalTodayGeometryWidth provides with(density) { viewportWidth.toDp() }, LocalWidgetSizePublishHold provides todaySizePublishHeld, LocalTodayHomeGeometry provides paneGeometry, LocalPagerWindowLift provides paneLift) {
                            // The widget page in the leading pane's seat (27.b.8.11.10): the
                            // pane is a Home pane in every measure the lane keeps — its width,
                            // its place, its clearing and its state keeping — and the page
                            // stands in it the way a Home page stands in its pane, its column
                            // on the pane's own margin. The lane word is the pane's own width:
                            // the page reads it only as the sign that its column stands in a
                            // pane, never centred on the screen, and the window's width goes
                            // with it so the grid is struck for the window it belongs to, not
                            // for the pane. And Home's own geometry for the window goes with
                            // it (27.b.8.11.13): the page lays its cards out from that, not
                            // from a strike of its own — see LocalTodayHomeGeometry. Down its
                            // height the pane now stands lifted past the bars (27.b.8.11.14,
                            // see placeWidgetPane), and the page reads the lift the way the
                            // folded page reads the pager's (see LocalPagerWindowLift): its
                            // first widget's rest keeps the seat it always kept, and its
                            // column's run is the window's whole height, cut only where the
                            // screen itself ends — no fence at either bar.
                            leftPageContent((geometry.gridWidth + 16f).dp, geometry.contentTop.dp, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        // The far-right Library page in the trailing pane's seat (8.11.65): the leading
        // pane's mirror in measures — the same pane width, the same lift past the bars,
        // the same state keeping under its own key — standing one stride past the last
        // Home pane, outside the clipped box like the leading pane, under Home's panes.
        // It takes libraryContent: the right page is the Library now, not the mirrored
        // Today widgets. Its parking, clearing and showing are the spread's own
        // machinery for a pane one stride past the last Home page (see placeWidgetPane,
        // clearOfMargin, showTrailing above): at rest on the last Home
        // page it parks out with the outer gap like any page past the pair, and the turn
        // to the far-right page covers the gap as it comes in, the pager's own turn.
        if (showTrailing) {
            key("expanded-trailing-home") {
                stateHolder.SaveableStateProvider("expanded-trailing-home") {
                    Box(Modifier.placeWidgetPane(visibleHomePages, trailingX).clearOfMargin(visibleHomePages, trailingX).width((geometry.gridWidth + 16f).dp).fillMaxHeight()
                        .testTag("expanded-trailing-home")) {
                        CompositionLocalProvider(LocalTodayGeometryWidth provides with(density) { viewportWidth.toDp() }, LocalWidgetSizePublishHold provides todaySizePublishHeld, LocalTodayHomeGeometry provides paneGeometry, LocalPagerWindowLift provides paneLift) {
                            // The Library's grid centres on the pane (the pane is the
                            // Library's page here), and the screen centre is struck from
                            // the pane's geometry the way the folded page strikes it from
                            // the window's. The pane's posture is the window's posture.
                            // showTrailing already gates this pane on the visible window,
                            // so the Library is visible when it is composed here.
                            val paneAnchorX = ((geometry.gridWidth + 16f) / 2f).dp
                            val paneCentreY = paneGeometry.contentTop.dp + paneGeometry.iconSize.dp / 2f - libraryFirstRowDy(layoutScreen).dp + paneLift.top
                            libraryContent(paneAnchorX, paneCentreY, Modifier.fillMaxSize(), true)
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().clipToBounds()) {
        if (showDiscover && !leftPageIsToday) {
            key("discover-pane") {
                Box(Modifier.place(-1, -viewportWidth).fillMaxSize()) { leftPageContent(
                    // No lane for the floating bar: the widget page's column centres on the whole screen,
                    // the same as the pager postures (step 13d), and starts where Home's apps start (13f).
                    0.dp, geometry.contentTop.dp, Modifier.fillMaxSize()) }
            }
        }

        if (showLeading && (!leftPageIsToday || besideContent != null)) {
            key("expanded-leading-home") {
                stateHolder.SaveableStateProvider("expanded-leading-home") {
                    Box(Modifier.place(-1, leadingX).clearOfMargin(-1, leadingX).width((geometry.gridWidth + 16f).dp).fillMaxHeight()
                        .testTag("expanded-leading-home")) {
                        if (besideContent != null) besideContent(Modifier.fillMaxSize())
                        else HomePagePane(
                            -1, state, previewSlots, previewLeadingSlots, previewWidgetPlacements, appsById, geometry, contentHeight, bottomSpace,
                            widgets, drag, target, insertionTarget, showLargeWidget = true,
                            onLaunch = onLaunchFrom, onActions = onActions, onWidget = onWidget,
                            onFolder = onFolder, onEmptyWidget = onEmptyWidget, onMove = onMove, onProblem = onProblem,
                            modifier = Modifier, tileBackdrop = tileBackdrop,
                        )
                    }
                }
            }
        }

        visibleHomes.forEach { page ->
            key("expanded-home-$page") {
                stateHolder.SaveableStateProvider("expanded-home-$page") {
                    Box(Modifier.place(page, initialHomeOrigin + page * stride).clearOfMargin(page, initialHomeOrigin + page * stride)
                        .width((geometry.gridWidth + 16f).dp).fillMaxHeight()) {
                        HomePagePane(
                            page, state, previewSlots, previewLeadingSlots, previewWidgetPlacements, appsById, geometry, contentHeight, bottomSpace,
                            widgets, drag, target, insertionTarget, showLargeWidget = page > 0,
                            onLaunch = onLaunchFrom, onActions = onActions, onWidget = onWidget,
                            onFolder = onFolder,
                            onEmptyWidget = onEmptyWidget,
                            onMove = onMove,
                            onProblem = onProblem,
                            tileBackdrop = tileBackdrop,
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
internal fun HomePagePane(
    page: Int,
    state: LauncherState,
    previewSlots: List<String?>,
    previewLeadingSlots: List<String?>,
    previewWidgetPlacements: List<WidgetPlacement>,
    appsById: Map<String, AppEntry>,
    geometry: HomeGeometry,
    contentHeight: Dp,
    bottomSpace: Dp,
    widgets: WidgetController,
    drag: HomeDragState,
    target: DropTarget?,
    insertionTarget: DropTarget?,
    showLargeWidget: Boolean,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onActions: (AppEntry) -> Unit,
    onWidget: (Int) -> Unit,
    onFolder: (String) -> Unit,
    onEmptyWidget: (Int) -> Unit = {},
    /** Moves an app or folder by a number of cells (TalkBack actions and Alt+arrow keys; no dragging needed). */
    onMove: (String, Int) -> Unit = { _, _ -> },
    /** A tap on the message Home shows when apps or the layout couldn't be loaded. */
    onProblem: () -> Unit,
    modifier: Modifier = Modifier,
    /** The backdrop a folder tile's glass strikes over (27.b.8.7.90), handed to the grid. */
    tileBackdrop: Backdrop? = null,
) {
    val homeOptionsLabel = stringResource(R.string.home_options)
    val density = LocalDensity.current
    val homeScroll = rememberScrollState()
    var paneBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val pageStart = homeCellIndex(page, 0)
    val backgroundTarget = (pageStart until pageStart + HOME_CELLS).firstOrNull { index ->
        homeCellShown(index, geometry.appRows) && state.layout.slotAt(index) == null && state.widgetPlacements.none { index in it.coveredIndices() }
    } ?: pageStart
    val verticalEdge = with(LocalDensity.current) { 42.dp.toPx() }
    val edit = LocalHomeEdit.current
    val context = LocalContext.current
    val doubleTapAction = FolioAction.entries.firstOrNull { it.name == state.triggerActions[FolioTrigger.DOUBLE_TAP.name] } ?: FolioAction.NONE
    Box(modifier.testTag("home-page-$page")
        // Jiggle mode: a tap on empty space (not on an icon, which handles its own taps) finishes editing.
        .pointerInput(edit.active, doubleTapAction, backgroundTarget, drag.active) {
            // Like iPhone, a long-press anywhere on empty Home (below the grid too) starts jiggle mode,
            // and a second one opens the Home options.
            val longPress: (Offset) -> Unit = { if (!drag.active) onEmptyWidget(backgroundTarget) }
            when {
                edit.active -> detectTapGestures(onTap = { edit.stop() }, onLongPress = longPress)
                // Activator-style double-tap on empty Home.
                doubleTapAction != FolioAction.NONE -> detectTapGestures(onDoubleTap = { FolioActions.run(context, doubleTapAction) }, onLongPress = longPress)
                else -> detectTapGestures(onLongPress = longPress)
            }
        }
        .semantics {
            onLongClick(homeOptionsLabel) {
                if (!drag.active) onEmptyWidget(backgroundTarget)
                !drag.active
            }
        }
        .onGloballyPositioned { paneBounds = it.boundsInRoot() }
        .width((geometry.gridWidth + 16f).dp)
        .height((contentHeight - bottomSpace).coerceAtLeast(0.dp))) {
        Box(Modifier.width(16.dp).fillMaxHeight().testTag("home-options-margin-$page")
            .pointerInput(backgroundTarget, drag.active) {
                detectTapGestures(onLongPress = {
                    if (!drag.active) onEmptyWidget(backgroundTarget)
                })
            })
        // Jiggle mode: room under the + / Edit / Done bar so the top row's remove buttons never crowd it.
        // Frozen while something is held: sliding the grid under a finger would change where it drops.
        var roomWanted by remember { mutableStateOf(edit.active) }
        if (!drag.active) roomWanted = edit.active
        // Only as much room as the Edit bar actually needs above this page's first row; pushing the whole grid down by a
        // fixed amount cut off the bottom row's labels on screens that already had space at the top.
        // Unfolded, the bar is at the top too and the grid gives way by the little the pills need beyond the free strip.
        // The upright unfolded window keeps its grid clear of the bar's corners, so there the bar needs no room at all.
        val besideGrid = jiggleBarBesideGrid(geometry.horizontalDock, geometry.dockBesideRail, geometry.homeWidth, geometry.gridWidth, LocalDensity.current.fontScale)
        val editRoom by animateDpAsState(if (roomWanted) jiggleBarRoom(((if (geometry.expanded) JIGGLE_BAR_BOTTOM_UNFOLDED + (JIGGLE_BAR_LIFT - edit.barLift) else JIGGLE_BAR_BOTTOM) + edit.barExtra).value, geometry.contentTop, besideGrid).dp else 0.dp, label = "jiggle room")
        // The page scrolls only when its visible rows really run past the pane. A page that merely ends in its own
        // trailing gap — a capped Duo page, whose last row's label space may sit over the controls' padding — would
        // otherwise drift a few dp under a swipe and fade at both edges for nothing.
        // The last row's label space is that trailing gap, so the page's end for this gate is the last row's icon
        // foot, not its label foot: the label space is the row's height less its gap and its icon (20 dp on every
        // Duo window — the row stands an icon plus its label, never less than 48). A page that merely ends in it
        // no longer scrolls for it (27.b.8.11.33: the unfolded page, whose Duo-placed end runs some 5 dp past the
        // viewport's foot, stands inside it now).
        val trailingLabelSpace = (geometry.rowHeight - geometry.rowGap - geometry.iconSize).coerceAtLeast(0f)
        val pageVisibleEnd = geometry.contentTop + editRoom.value +
            (if (geometry.splitColumns) maxOf(geometry.widgetHeight + 18f + 2f * geometry.rowHeight, 3f * geometry.rowHeight)
            else geometry.widgetHeight + 18f + geometry.appRows * geometry.rowHeight) - geometry.rowGap - trailingLabelSpace
        val pageScrolls = pageVisibleEnd > (contentHeight - bottomSpace).value + 0.5f
        // The drag auto-scroll only runs on a page that scrolls (27.b.8.11.36): a ScrollState with no scroll
        // modifier attached reads as able to scroll forward (its maximum is unbounded), so without this gate
        // a drag with the finger in the bottom zone would pile up a stale offset that jumps the page if it
        // ever starts scrolling in the same pane. The effect restarts on pageScrolls so it always reads the
        // current gate, not the one it launched with.
        LaunchedEffect(drag.active, page, paneBounds, pageScrolls) {
            while (drag.active) {
                val pointer = drag.pointer
                val amount = when {
                    !paneBounds.contains(pointer) -> 0f
                    pointer.y < paneBounds.top + verticalEdge && pageScrolls && homeScroll.canScrollBackward -> -18f
                    pointer.y > paneBounds.bottom - verticalEdge && pageScrolls && homeScroll.canScrollForward -> 18f
                    else -> 0f
                }
                if (amount != 0f) homeScroll.scrollBy(amount)
                delay(16)
            }
        }
        // The page was pushed down by the edit room, so its last row would sit under the page controls at rest. The page gets that much
        // more height (the controls below are small in edit mode), instead of a bottom row cut off until you scroll.
        Column(Modifier.layout { measurable, constraints ->
                val extra = if (constraints.hasBoundedHeight) editRoom.roundToPx() else 0
                val placeable = measurable.measure(constraints.copy(minHeight = constraints.minHeight + extra, maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight + extra else constraints.maxHeight))
                // Report the size the parent allows: a taller one is clamped, and Compose then re-centers the content on the clamp, which
                // lifted the whole grid by half the room (the edit bar kept overlapping the first row). The page still draws its extra height.
                layout(placeable.width, placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)) { placeable.placeRelative(0, 0) }
            }.offset(x = 16.dp).width(geometry.gridWidth.dp).fillMaxHeight()
            // A page taller than its window (a flip's cover) fades at the edge it scrolls toward, instead of ending in a hard cut.
            // The scroll modifier clips the page to its pane, so a page that does not scroll must not carry it: the last
            // row's label space — which the gate lets sit over the controls' padding — would be cut at the pane's foot
            // instead of drawing over that padding (27.b.8.11.35: 5.3 dp on the unfolded page).
            .then(if (pageScrolls) Modifier.edgeFade(homeScroll).verticalScroll(homeScroll) else Modifier).padding(top = geometry.contentTop.dp + editRoom, bottom = FolioSpace.SMALL.dp)) {
            val (pageIcon, pageLabels) = (state.pageStyles[page] ?: PageStyle()).apply(geometry, state.labels)
            SharedHomeGrid(page, state.homeSlots, state.leadingSlots, previewSlots, previewLeadingSlots, previewWidgetPlacements,
                appsById, geometry.copy(iconSize = pageIcon), pageLabels, widgets, drag, target,
                folders = state.folders, onLaunch = onLaunch, onActions = onActions, onWidget = onWidget,
                onFolder = onFolder, onEmptyWidget = onEmptyWidget, onMove = onMove,
                onEmptyDoubleTap = if (doubleTapAction == FolioAction.NONE) null else ({ FolioActions.run(context, doubleTapAction) }),
                tabletop = TweakOptions.on(state.tweakOptions, DUET_ID, "tabletop"), tileBackdrop = tileBackdrop)
            if (!state.homeReady) LinearProgressIndicator(Modifier.fillMaxWidth().padding(FolioSpace.LARGE.dp))
            if (state.error != null) Text(state.error, color = Color.White,
                modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.fix_saved_layout), onClick = onProblem)
                    .heightIn(min = FolioTouch.MIN.dp).padding(FolioSpace.MEDIUM.dp))
        }
    }
}

@Composable
internal fun CircleControl(icon: ImageVector, label: String, tag: String, visualSize: Dp, action: () -> Unit) {
    IconButton(onClick = action, modifier = Modifier.size(visualSize.coerceAtLeast(48.dp)).testTag(tag)) {
        Box(Modifier.size(visualSize).testTag("$tag-visual").background(Glass.copy(alpha = .22f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) {
            // Home's ink, not fixed white: on a light surface a white icon on light glass vanished (27 Oct sweep, F03 follow-up).
            Icon(icon, label, tint = LocalHomeInk.current.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
internal fun SharedHomeGrid(
    page: Int,
    savedSlots: List<String?>,
    savedLeadingSlots: List<String?>,
    previewSlots: List<String?>,
    previewLeadingSlots: List<String?>,
    widgetPlacements: List<WidgetPlacement>,
    appsById: Map<String, AppEntry>,
    geometry: HomeGeometry,
    labels: Boolean,
    widgets: WidgetController,
    drag: HomeDragState,
    target: DropTarget?,
    folders: List<FolderEntry>,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onActions: (AppEntry) -> Unit,
    onWidget: (Int) -> Unit,
    onFolder: (String) -> Unit,
    onEmptyWidget: (Int) -> Unit,
    onMove: (String, Int) -> Unit = { _, _ -> },
    /** The Double Tap action, for empty cells: each cell takes its own taps, so the page behind never sees them. */
    onEmptyDoubleTap: (() -> Unit)? = null,
    tabletop: Boolean = false,
    /** The backdrop a folder tile's glass strikes over (27.b.8.7.90): the wallpaper's own recorded
     *  layer. Null keeps the tile's flat plate. */
    tileBackdrop: Backdrop? = null,
) {
    val rowHeight = geometry.rowHeight
    val edit = LocalHomeEdit.current
    val pageStart = homeCellIndex(page, 0)
    val pageRange = pageStart until pageStart + HOME_CELLS
    fun savedAt(index: Int) = if (page == -1) savedLeadingSlots.getOrNull(homeCellLocal(index)) else savedSlots.getOrNull(index)
    fun previewAt(index: Int) = if (page == -1) previewLeadingSlots.getOrNull(homeCellLocal(index)) else previewSlots.getOrNull(index)
    fun savedIndexOf(id: String) = if (page == -1) savedLeadingSlots.indexOf(id).takeIf { it >= 0 }?.let { homeCellIndex(-1, it) }
        else savedSlots.indexOf(id).takeIf { it >= 0 }
    fun previewIndexOf(id: String) = if (page == -1) previewLeadingSlots.indexOf(id).takeIf { it >= 0 }?.let { homeCellIndex(-1, it) }
        else previewSlots.indexOf(id).takeIf { it >= 0 }
    val draggedId = drag.source?.appId
    val homeTarget = (target as? DropTarget.Home)?.index
    val source = drag.source?.target as? DropTarget.Home
    // Positions are null when absent: on the unfolded-only page (-1) real indices are negative, so -1 is a real cell.
    val draggedPreviewIndex = draggedId?.let(::previewIndexOf)
    val hiddenIndex = when {
        !drag.active || !drag.moved -> null
        homeTarget != null -> draggedPreviewIndex
        source != null && target !is DropTarget.Dock -> draggedPreviewIndex
        else -> null
    }
    val dimDragged = drag.active && !drag.moved && source != null
    val pending = widgets.pendingPlacement?.takeIf { it.page == page }
    val pendingIsReplacement = pending != null && widgetPlacements.any { it.slot == pending.slot }
    val pageWidgets = widgetPlacements.filter { it.page == page } + listOfNotNull(pending?.takeUnless { pendingIsReplacement })
    // Cells under a widget take no app, so they get no empty-cell hint during a drag (it showed through the widget).
    val widgetCells = remember(pageWidgets) { pageWidgets.flatMapTo(mutableSetOf()) { it.coveredIndices() } }
    // More rows: the rows Home shows, or more where apps or widgets already sit lower; cells past them aren't drawn.
    val shownRows = shownHomeRows(geometry.appRows, pageRange.map { previewAt(it) ?: savedAt(it) }, pageWidgets)
    // The retained overflow widget (stored under the grid) draws right after the shown rows.
    fun displayRow(row: Int) = if (row >= GRID_ROWS) shownRows + row - GRID_ROWS else row
    val widgetRows = pageWidgets.map { displayRow(it.row) to it.spanY }
    val renderedRows = maxOf(shownRows, widgetRows.maxOfOrNull { it.first + it.second } ?: 0)
    // Stacked, or two columns side by side in a short, wide window (see HomeCellLayout).
    val cells = remember(geometry, widgetRows) { HomeCellLayout.forPage(geometry, widgetRows) }
    // Half folded like a laptop (phone upright): rows that would sit in the fold spring down past it, like iPhone Duo.
    val hinge = LocalHinge.current?.takeIf { it.active && !it.vertical }
    val density = LocalDensity.current
    // A widget move or resize that pushes apps along is committed as the gesture ends, when no drag or editing is on any more, and Undo
    // puts them back the same way: apps slide for a moment after the slots change. Folding changes the geometry, not the slots, so it
    // still places icons at once.
    // A new Rows setting does the same: with Settings open beside Home (the unfolded screens), the rows and icons settle to the new size
    // instead of jumping. Both screens use the same row count, so folding never starts this.
    val currentSlots = if (page == -1) savedLeadingSlots else savedSlots
    val currentPreview = if (page == -1) previewLeadingSlots else previewSlots
    var layoutSettling by remember { mutableStateOf(false) }
    var seenSlots by remember { mutableStateOf(currentSlots) }
    var seenPreview by remember { mutableStateOf(currentPreview) }
    var seenRows by remember { mutableIntStateOf(geometry.appRows) }
    // The preview counts too: apps that slide along while a widget is resized slide back if it is cancelled, instead of snapping.
    LaunchedEffect(currentSlots, currentPreview, geometry.appRows) {
        if (currentSlots != seenSlots || currentPreview != seenPreview || geometry.appRows != seenRows) {
            seenSlots = currentSlots; seenPreview = currentPreview; seenRows = geometry.appRows
            layoutSettling = true; kotlinx.coroutines.delay(700); layoutSettling = false
        }
    }
    val iconSize by animateFloatAsState(geometry.iconSize,
        if (layoutSettling) FolioMotion.spring<Float>(FolioMotion.Snap) else androidx.compose.animation.core.snap<Float>(), label = "home icon size")
    var gridTopDp by remember { mutableFloatStateOf(0f) }
    val fold = hinge?.let { h -> with(density) {
        foldDisplacement(cells, renderedRows, gridTopDp, h.startPx.toDp().value, h.endPx.toDp().value, widgetRows)
    } }
    val tabletopOn = hinge != null && !hinge.vertical && tabletop
    val tabletopExtra = if (tabletopOn && fold != null) 24f else 0f
    val foldShift by animateFloatAsState((fold?.second ?: 0f) + tabletopExtra, FolioMotion.spring(.85f to 380f), label = "fold shift")
    val foldRow = fold?.first ?: Int.MAX_VALUE
    fun rowTop(row: Int) = cells.y(row) + if (row >= foldRow) foldShift else 0f
    Box(Modifier.fillMaxWidth().height((cells.height(renderedRows) + foldShift).dp)
        .onGloballyPositioned { gridTopDp = with(density) { it.boundsInWindow().top.toDp().value } }) {
        val cellWidth = cells.cellWidth.dp
        fun cellX(column: Int, row: Int) = cells.x(column, row).dp

        repeat(shownRows * GRID_COLUMNS) { localIndex ->
            val globalIndex = pageStart + localIndex
            val cell = DropTarget.Home(globalIndex)
            val savedId = savedAt(globalIndex)
            val savedApp = appsById[savedId]
            val savedFolder = folders.firstOrNull { it.id == savedId }
            val previewId = previewAt(globalIndex)
            // With a folder plate showing (FolderOrRoom), the plate is the feedback; the cell outline would double it.
            val highlighted = drag.active && target == cell && (drag.mergePreview == null || savedId != drag.mergePreview)
            val gap = hiddenIndex == globalIndex
            val row = localIndex / GRID_COLUMNS
            val cellHeight = cells.spanHeight(row, 1)
            Box(Modifier.offset(x = cellX(localIndex % GRID_COLUMNS, row), y = rowTop(row).dp)
                .width(cellWidth).height(cellHeight.dp).testTag("home-cell-$globalIndex")
                .dropRegion(drag, cell, savedApp?.id ?: savedFolder?.id, page)
                // Keyboard and switch focus goes to the app or folder itself, not the empty cell behind it.
                .focusProperties { canFocus = false }
                .combinedClickable(onClick = { if (savedFolder != null) onFolder(savedFolder.id) else if (edit.active) edit.stop() },
                    onLongClick = { if (savedId == null && !drag.active) onEmptyWidget(globalIndex) },
                    // Only on an empty cell outside jiggle mode, so a tap on an app or folder isn't held back waiting
                    // for a second one.
                    onDoubleClick = onEmptyDoubleTap?.takeIf { savedId == null && !edit.active && !drag.active })
                .background(if (highlighted) Glass.copy(alpha = .25f) else Color.Transparent, RoundedCornerShape(FolioRadius.GROUP.dp))
                .border(if (highlighted) 2.dp else 0.dp,
                    if (highlighted) Color.White.copy(alpha = .8f) else Color.Transparent, RoundedCornerShape(FolioRadius.GROUP.dp)),
                contentAlignment = Alignment.TopCenter) {
                if (showsDropHint(drag.active, drag.source?.appId != null, gap, previewId, globalIndex in widgetCells)) Box(
                    Modifier.size(iconSize.dp).testTag(if (gap) "drag-gap-home-$globalIndex" else "empty-home-slot-$globalIndex")
                        .background(Glass.copy(alpha = if (gap) .16f else .08f), RoundedCornerShape(18.dp))
                        .border(if (gap) 2.dp else 1.dp, Color.White.copy(alpha = if (gap) .55f else .3f), RoundedCornerShape(18.dp)))
            }
        }

        val ids = (if (page == -1) savedLeadingSlots + previewLeadingSlots
            else savedSlots.slicePage(pageRange) + previewSlots.slicePage(pageRange)).filterNotNull().distinct()
        ids.forEach { id ->
            val savedIndex = savedIndexOf(id)
            val previewIndex = previewIndexOf(id)
            val renderIndex = previewIndex?.takeIf { it in pageRange } ?: savedIndex?.takeIf { it in pageRange } ?: return@forEach
            val app = appsById[id] ?: return@forEach
            key(id) {
                val localIndex = renderIndex - pageStart
                val row = localIndex / GRID_COLUMNS
                // Slide only while rearranging; a new screen size (folding) must place icons immediately.
                val animatedOffset by animateIntOffsetAsState(
                    with(density) { IntOffset(cellX(localIndex % GRID_COLUMNS, row).toPx().roundToInt(), rowTop(row).dp.toPx().roundToInt()) },
                    animationSpec = if (drag.active || edit.active || layoutSettling) FolioMotion.spring(FolioMotion.Snap, IntOffset(1, 1))
                        else androidx.compose.animation.core.snap(),
                    label = "home insertion $id", // english-only
                )
                val visible = previewIndex != null && previewIndex in pageRange && renderIndex != hiddenIndex
                val opacity by animateFloatAsState(
                    if (dimDragged && id == draggedId) .28f else 1f,
                    label = "home insertion visibility $id", // english-only
                )
                val plateOn = drag.mergePreview == id
                val plateGrowth by animateFloatAsState(if (plateOn) 1f else 0f,
                    FolioMotion.spring(if (plateOn) FolioMotion.Quick else FolioMotion.Firm), label = "folderPlate $id")
                Box(Modifier.offset { animatedOffset }.width(cellWidth).height(rowHeight.dp)
                    .graphicsLayer { alpha = opacity * drag.landing.cellAlpha(id) }.moveActions(id, page, onMove).testTag("home-app-$id"), contentAlignment = Alignment.TopCenter) {
                    if (visible) AppTile(app, iconSize, labels,
                        onClick = { if (!edit.active) onLaunch(app, it) }, onLongClick = { onActions(app) },
                        onRemove = if (edit.active && savedIndex != null) {{ edit.onRemove(DropTarget.Home(savedIndex)) }} else null,
                        plate = if (plateOn || plateGrowth > .001f) ({ plateGrowth }) else null,
                        labelGap = geometry.labelGap.dp)
                }
            }
        }
        folders.forEach { folder ->
            val savedIndex = savedIndexOf(folder.id)
            val previewIndex = previewIndexOf(folder.id)
            val renderIndex = previewIndex?.takeIf { it in pageRange } ?: savedIndex?.takeIf { it in pageRange } ?: return@forEach
            key(folder.id) {
                val localIndex = renderIndex - pageStart
                val row = localIndex / GRID_COLUMNS
                val place = with(density) { IntOffset(cellX(localIndex % GRID_COLUMNS, row).toPx().roundToInt(), rowTop(row).dp.toPx().roundToInt()) }
                // With the motion pass, a folder pushed along by a drag slides with the apps around it, on the same stiff spring;
                // without it, it jumps as it always did. Only while rearranging: a new screen size (folding) places it at once.
                val slides = FolioMotion.v2 && (drag.active || edit.active || layoutSettling)
                val placed by animateIntOffsetAsState(place,
                    animationSpec = if (slides) FolioMotion.spring<IntOffset>(FolioMotion.Snap) else androidx.compose.animation.core.snap(),
                    label = "folderSlide ${folder.id}")
                FolderTile(folder, appsById, iconSize, labels, drag, page,
                    Modifier.offset { placed }.width(cellWidth).height(rowHeight.dp)
                        .moveActions(folder.id, page, onMove).testTag("home-folder-${folder.id}"),
                    onLaunchApp = { onLaunch(it, null) },
                    onRemove = if (edit.active && savedIndex != null) {{ edit.onRemove(DropTarget.Home(savedIndex)) }} else null,
                    onClick = { onFolder(folder.id) },
                    labelGap = geometry.labelGap.dp,
                    backdrop = tileBackdrop)
            }
        }
        pageWidgets.forEach { placement ->
            key("widget-${placement.slot}") {
                val width = (cellWidth * placement.spanX - 10.dp).coerceAtLeast(1.dp)
                val row = displayRow(placement.row)
                // A freely placed widget drifts part of a cell from the cells it keeps; the two-column and half-folded
                // layouts move rows around, so there it stays on its cells.
                val free = !geometry.splitColumns && hinge == null
                // The distance a whole row is on the side the offset goes: a clock nudged up from row 2 sits in the half-height rows above it.
                val rowPitch = if (placement.offsetY < 0f && row > 0) rowTop(row) - rowTop(row - 1)
                    else if (row + 1 < GRID_ROWS) rowTop(row + 1) - rowTop(row) else rowTop(row) - rowTop(row - 1)
                val x = cellX(placement.column, row) + 5.dp + if (free) cellWidth * placement.offsetX else 0.dp
                val y = rowTop(row) + if (free) rowPitch * placement.offsetY else 0f
                val height = (cells.spanHeight(row, placement.spanY) - 18f).coerceAtLeast(48f)
                if (placement == pending) {
                    // TalkBack names the widget by what its app calls it, not by the class behind it.
                    val name = remember(widgets.pendingProvider) { widgets.pendingLabel() } ?: stringResource(R.string.widget)
                    val waiting = stringResource(R.string.widget_waiting_for_setup, name)
                    Surface(Modifier.offset(x = x, y = y.dp).width(width).height(height.dp)
                        .testTag("widget-pending-${placement.slot}").semantics(mergeDescendants = true) { contentDescription = waiting },
                        color = Glass.copy(alpha = .72f),
                        shape = RoundedCornerShape(FolioRadius.PANEL.dp), border = androidx.compose.foundation.BorderStroke(2.dp, Color.White)) {
                        Column(Modifier.padding(FolioSpace.COMFY.dp), verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            SnapLoader(size = 28.dp)
                            Spacer(Modifier.height(8.dp)); Text(stringResource(R.string.finish_widget_setup), color = Ink)
                        }
                    }
                } else MovableWidget(placement.id, placement.slot, widgets, drag, target,
                    Modifier.offset(x = x, y = y.dp).width(width).height(height.dp), page = page) { onWidget(placement.slot) }
            }
        }
    }
}

/** One way to move a Home item without dragging: what TalkBack offers, what it says after, and the cell offset. */
internal data class HomeMove(@androidx.annotation.StringRes val label: Int, @androidx.annotation.StringRes val moved: Int, val offset: Int)

/** Left, right, up, down, and the same cell on the next or previous page. */
internal fun homeMoveOffsets(page: Int): List<HomeMove> = buildList {
    add(HomeMove(R.string.move_left, R.string.moved_left, -1)); add(HomeMove(R.string.move_right, R.string.moved_right, 1))
    add(HomeMove(R.string.move_up, R.string.moved_up, -GRID_COLUMNS)); add(HomeMove(R.string.move_down, R.string.moved_down, GRID_COLUMNS))
    // The unfolded-only page has no neighbors to move to.
    if (page >= 0) {
        add(HomeMove(R.string.move_to_next_page, R.string.moved_to_next_page, HOME_CELLS))
        if (page > 0) add(HomeMove(R.string.move_to_previous_page, R.string.moved_to_previous_page, -HOME_CELLS))
    }
}

/**
 * Lets TalkBack and keyboard users rearrange Home: custom accessibility actions, and Alt+arrow keys (Alt+Page Up/Down
 * for pages) on the focused icon. Folio says where the item went.
 */
@Composable
private fun Modifier.moveActions(id: String, page: Int, onMove: (String, Int) -> Unit): Modifier {
    val view = androidx.compose.ui.platform.LocalView.current
    val context = androidx.compose.ui.platform.LocalContext.current
    fun perform(move: HomeMove) { onMove(id, move.offset); view.announceForAccessibility(context.getString(move.moved)) }
    val offsets = homeMoveOffsets(page)
    val labels = offsets.map { stringResource(it.label) }
    return semantics {
        customActions = offsets.mapIndexed { i, move -> androidx.compose.ui.semantics.CustomAccessibilityAction(labels[i]) { perform(move); true } }
    }.onPreviewKeyEvent { event ->
        if (event.type != androidx.compose.ui.input.key.KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
        val action = when (event.key) {
            androidx.compose.ui.input.key.Key.DirectionLeft -> offsets.firstOrNull { it.offset == -1 }
            androidx.compose.ui.input.key.Key.DirectionRight -> offsets.firstOrNull { it.offset == 1 }
            androidx.compose.ui.input.key.Key.DirectionUp -> offsets.firstOrNull { it.offset == -GRID_COLUMNS }
            androidx.compose.ui.input.key.Key.DirectionDown -> offsets.firstOrNull { it.offset == GRID_COLUMNS }
            androidx.compose.ui.input.key.Key.PageDown -> offsets.firstOrNull { it.offset == HOME_CELLS }
            androidx.compose.ui.input.key.Key.PageUp -> offsets.firstOrNull { it.offset == -HOME_CELLS }
            else -> null
        } ?: return@onPreviewKeyEvent false
        perform(action); true
    }
}

/**
 * Whether a Home cell shows its hint while an app is carried: the outlined gap where the app will go, or a faint outline on
 * an empty cell it could go to. Never on a cell under a widget, which takes no app.
 */
internal fun showsDropHint(dragging: Boolean, carryingApp: Boolean, gap: Boolean, previewId: String?, underWidget: Boolean) =
    dragging && carryingApp && !underWidget && (gap || previewId == null)
