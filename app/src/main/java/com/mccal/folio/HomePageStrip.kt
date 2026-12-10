package com.mccal.folio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.maxOf
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Home's page strip, cut out of LauncherScreen's one large composition (section split S5): the Preview bar
// and the page dots with their sideways scrub. The height it takes is reported back
// (onBottomControlsHeightChange), as the geometry was struck from it, and the scrubber's bounds go back
// too, as the page gestures read them to leave the strip out of a page scrub.
@Composable
internal fun BoxScope.HomePageStrip(
    geometry: HomeGeometry,
    preset: LayoutPreset,
    state: LauncherState,
    pager: LauncherPager,
    nativePager: PagerState,
    homePages: Int,
    visibleHomePages: Int,
    firstHome: Int,
    discoverMode: Boolean,
    inLibrary: Boolean,
    isDefaultHome: Boolean,
    homeEdit: HomeEditMode,
    drag: HomeDragState,
    scope: CoroutineScope,
    haptic: HapticFeedback,
    density: Density,
    pagerWidth: Dp,
    panelWidth: Dp,
    screenCenterShift: Dp,
    dockUnderControls: Boolean,
    dockAwayForToday: Boolean,
    onBottomControlsHeightChange: (Dp) -> Unit,
    onScrubberBoundsChange: (Rect) -> Unit,
    onUseAsHome: () -> Unit,
    onExitPreview: () -> Unit,
    openDiscover: () -> Unit,
    openLibrary: () -> Unit,
    openPageOverview: () -> Unit,
    onGoogleSearch: (android.graphics.Rect?) -> Boolean,
    entryProgressNow: (Float) -> Float,
    focusLock: FocusLock?,
    launcherActivity: MainActivity,
    /** The library's live blur (27.b.8.6.5 unfolded; every posture 27.b.8.6.6): the blur radius in pixels the strip
     *  draws itself at, read in the draw phase, or null where the recorded ground still
     *  covers the whole window. The strip stands in the open beside the unfolded library,
     *  over the page that now blurs live, so it takes the same blur or it would stay sharp
     *  over a blurred page. */
    liveBlurRadius: (() -> Float)? = null
) {
    // Unfolded, the pager carries the extra left page beside Home, so a row centred on the whole pager lands
    // over that page's widgets rather than under the Home it belongs to (reported 20 Sep 2026). The extra
    // page's width is held out of the row, leaving it centred on Home on both screens.
    val besideHome = if (geometry.expanded) panelWidth.coerceAtLeast(0.dp) else 0.dp
    // Under the Duo stack the column carries the dock bar's room below it. When the bar steps
    // aside for Today View it takes the room with it and the controls drop to the very bottom
    // (step 13e, as on iPhone); the recorded height subtracts whatever room is currently
    // carried, so the controls space the geometry was laid out for — and the page resting on
    // it — stays exactly what it was in every state.
    val stripDockRoom by animateDpAsState(if (dockUnderControls && !dockAwayForToday) (geometry.dockBarHeight + 29f).dp else 0.dp, label = "strip dock room")
    // On a window with a Side Bar the strip centres over the app grid rather than the whole window (step 5):
    // the rail's lane (the same dockWidth + 28 the App Library keeps) comes off the strip's width.
    val stripRailLane = if (!geometry.horizontalDock) (preset.dockWidth + 28f).dp else 0.dp
    // The strip shares the grid's axis, not its own box's centre: a railed window's pane grid sits
    // 16 dp in from the leading edge and an unfolded grid sits in the spread at the panel's origin,
    // so the strip's centre — besideHome in from the start of a lane-shortened box — lands off the
    // grid by a few dp on the cover and a dozen unfolded. The delta below is the grid's centre
    // minus the strip box's centre, from the same numbers the pages are placed by.
    // The grid's centre is struck from the window's centre (27.b.8.7.49): the box is padded by the
    // window's side bars, so its centre reads (pagerWidth - left + right) / 2 plus contentCenterDx,
    // the same reading homeCenterShift places the grid by — the bars here are the same max of the
    // safe drawing and the hidden camera's keep-out that HomeGeometry reads them by.
    val layoutDirection = LocalLayoutDirection.current
    val sideBars = safeDrawingWithoutIme()
    val cameraBars = rememberHiddenCameraInsets()
    val sideInsetLeft = with(density) {
        maxOf(sideBars.getLeft(density, layoutDirection), cameraBars.getLeft(density, layoutDirection)).toDp().value
    }
    val sideInsetRight = with(density) {
        maxOf(sideBars.getRight(density, layoutDirection), cameraBars.getRight(density, layoutDirection)).toDp().value
    }
    // The bars sit on the handed side, so the bias they lend the centre flips with the hand: the
    // strip's own offset flips too, and the two flips land the dots on the grid either way.
    val sideInsetBias = if (state.leftHanded) sideInsetLeft - sideInsetRight else sideInsetRight - sideInsetLeft
    val stripAxisDelta = when {
        geometry.expanded -> panelWidth.value + 16f + geometry.gridWidth / 2f -
            (besideHome.value + (pagerWidth.value - stripRailLane.value - besideHome.value) / 2f)
        // The stacked grid's centre is the struck coordinate: the strip follows the grid's centre,
        // not the screen's — the upright grid stands at contentCenterDx, and the strip's 0 put the
        // dots a dp left of the columns' centre (measured 27.b.8.11.47). Off the struck table the
        // centre is 0, so this reads exactly as the 0 it replaces.
        geometry.horizontalDock -> geometry.contentCenterDx
        // Every other window carries the rail beside its grid, in every state (27.b.8.7.66). On a
        // measured window the grid's centre is struck too, so the delta is read off contentCenterDx
        // the way the pages place it, not off the 16 dp the grid was fitted at: the fitted figure
        // left the cover dots 2 dp left of the columns' centre (measured 27.b.8.11.47). Windows
        // without struck coordinates keep the fitted figure exactly as it stood.
        else -> if (geometry.coordinateMode) geometry.contentCenterDx + (stripRailLane.value + sideInsetBias) / 2f
        else 16f + geometry.gridWidth / 2f - (pagerWidth.value - stripRailLane.value) / 2f
    }
    // The Duo's widget page carries no page controls at all (27.b.8.11.1): as the pager travels to
    // the page left of Home the strip rides down out of the window and fades with the swipe itself,
    // gone while the widget page stands and back by the time Home is. The travel is read in the draw
    // phase off the pager's own position, so the strip's composition never turns for it. Its laid-out
    // height never changes — the height reported back is struck from the layout, not the layer — so
    // the controls space the geometry was laid out for stands in every state, the same keeping the
    // dock's step-aside (dockAwayForToday) strikes. The unfolded widget page is the leftmost page
    // since 27.b.8.11.9, so the strip steps aside there too, its travel read off the same pager
    // position the workspace rides; a Discover page keeps it.
    val onWidgetPage = firstHome > 0 && state.leftPage == "TODAY"
    val todayTravel = remember(nativePager, firstHome, onWidgetPage) {
        derivedStateOf {
            if (!onWidgetPage) 0f
            else (firstHome - (nativePager.currentPage + nativePager.currentPageOffsetFraction)).coerceIn(0f, 1f)
        }
    }
    // The unfolded landscape dots sit at the cover's centre-relative height (27.b.8.11.35): at rest the
    // strip drops by the Duo-struck [DUO_UNFOLDED_DOTS_DROP_DP], so the dots centre reads the cover's
    // +329.5 from the screen centre there too. In edit mode the controls drop below takes over instead —
    // the two never stack, or the dots would ride off the bottom of the screen.
    val dotsDropAtRest = if (geometry.expanded && geometry.coordinateMode && kotlin.math.abs(pagerWidth.value - 932f) <= 2f) DUO_UNFOLDED_DOTS_DROP_DP.dp else 0.dp
    Column(Modifier.align(if (state.leftHanded) Alignment.BottomEnd else Alignment.BottomStart).width(pagerWidth - stripRailLane)
        .offset(x = screenCenterShift + (if (state.leftHanded) -stripAxisDelta else stripAxisDelta).dp)
        .onSizeChanged { onBottomControlsHeightChange(with(density) { it.height.toDp() } - stripDockRoom) }
        // In edit mode the page is pushed down for the bar, so these controls drop a little to stay clear of the last row.
        // Not on a window whose page scrolls: the last row is reached by scrolling, and a dropped shelf would run into the
        // system gesture bar and sit under a widget's remove badge.
        .offset(y = animateDpAsState(if (!homeEdit.active || geometry.controlShelf) dotsDropAtRest else if (geometry.expanded) JIGGLE_BAR_CONTROLS_DROP else JIGGLE_BAR_CONTROLS_DROP_FOLDED, label = "strip drop").value)
        // The controls ride down with the dock bar on the library's entry (upright), and ride out
        // altogether as the pager travels to the widget page (27.b.8.11.1): a full height down and
        // faded away at the page itself, so nothing of the strip stands over Today's widgets or
        // takes their touches.
        .graphicsLayer {
            var ty = if (geometry.horizontalDock) entryProgressNow(110.dp.toPx()) * (geometry.dockBarHeight + 60f).dp.toPx() else 0f
            val travel = todayTravel.value
            if (travel > 0f) ty += travel * size.height
            translationY = ty
            alpha = 1f - travel
        }
        .then(if (liveBlurRadius != null) Modifier.graphicsLayer {
            val radius = liveBlurRadius()
            renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Decal) else null
        } else Modifier)
        .padding(start = if (state.leftHanded) 0.dp else besideHome,
            end = if (state.leftHanded) besideHome else 0.dp,
            bottom = FolioSpace.SNUG.dp + stripDockRoom), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!isDefaultHome && !homeEdit.active && !drag.active) PreviewBar(onUseAsHome = onUseAsHome,
            onExit = onExitPreview)
        // A page that scrolls runs under these controls, so on such a window they rest on a glass shelf tinted against Home's
        // ink (a dark tint under white icons, a light one under dark icons): they stay readable over any widget or wallpaper
        // without a blur, and the shelf's strength follows the Glass setting.
        val shelfInk = LocalHomeInk.current
        val shelfGlass = LocalGlassLook.current
        Row(if (!geometry.controlShelf) Modifier else Modifier.testTag("control-shelf")
            .background(if (shelfInk.dark) Color.White.copy(alpha = (shelfGlass.widget * 2.4f).coerceAtMost(.68f))
                else Color.Black.copy(alpha = (shelfGlass.widget * 2.6f).coerceAtMost(.68f)), CircleShape)
            .border(1.dp, shelfGlass.outlineColor, CircleShape).padding(horizontal = FolioSpace.SMALL.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            // iOS: a "Search" capsule where the page dots are; the dots come back while paging or editing.
            // iOS: drag sideways along the Search pill or the dots to scrub through Home pages, a tick per page.
            var scrubbing by remember { mutableStateOf(false) }
            val scrubStep = with(density) { 34.dp.toPx() }
            // Home is at rest on a page: the strip shows the Search button, nothing, or the dots, as chosen. Away from
            // rest the dots always show, so there is always a way to tell where you are.
            val atRest = !homeEdit.active && !drag.active && !scrubbing &&
                !nativePager.isScrollInProgress && pager.currentPage in 0 until homePages
            val nothingOpen = rememberGateOpen(FeatureGate.HOME_STRIP_NOTHING)
            val stripNow = stripView(state.homeStrip, atRest, nothingOpen)
            // Duo shows dots only on an icon page: the widget page and the library have none. The strip rides away
            // on the widget page already; the library is a pager page of its own, so it needs the same cut here. A
            // page being dragged in keeps its dot: it is inside the home range while it exists.
            val onHomePage = pager.currentPage in 0 until visibleHomePages
            val shownStrip = if (onHomePage) stripNow else StripView.EMPTY
            androidx.compose.animation.AnimatedContent(shownStrip, label = "search pill",
                // Cover screen only: unfolded, Home already shows two pages side by side.
                modifier = if (geometry.expanded || homePages < 2 || !state.pageScrub) Modifier else Modifier.onGloballyPositioned { onScrubberBoundsChange(it.boundsInRoot()) }.pointerInput(homePages) {
                    var startPage = 0
                    var travel = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { scrubbing = true; travel = 0f; startPage = pager.currentPage.coerceIn(0, homePages - 1) },
                        onDragEnd = { scrubbing = false }, onDragCancel = { scrubbing = false },
                    ) { change, amount ->
                        change.consume()
                        travel += amount
                        val page = (startPage + (travel / scrubStep).roundToInt()).coerceIn(0, homePages - 1)
                        if (page != pager.currentPage) {
                            haptic.perform(FolioHaptic.Step)
                            scope.launch { pager.scrollToPage(page) }
                        }
                    }
                }.description(R.string.page_scrubber),
                transitionSpec = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) togetherWith
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                contentAlignment = Alignment.Center) { view ->
                if (view == StripView.PILL) HomeSearchPill { if (!state.googleSearch || !onGoogleSearch(null)) launcherActivity.openSpotlight() }
                // Nothing at rest, but the strip keeps its height and width so Home never shifts and dragging
                // along it still moves between pages.
                else if (view == StripView.EMPTY) Box(Modifier.height(FolioTouch.MIN.dp).widthIn(min = 120.dp))
                // iOS's page control: the dots stay small and the strip around them takes the tap, so a
                // finger has 48 dp of height without the dots spacing apart (A11Y-1).
                else Box(Modifier.height(FolioTouch.MIN.dp).then(if (visibleHomePages <= 6) Modifier.width((28 + 17 * (visibleHomePages - 1)).dp) else Modifier), contentAlignment = Alignment.Center) {
                    // With the new motion on, the active dot is a worm drawn over the resting dots: it stretches toward the next
                    // page as the finger moves, read when drawing so a swipe recomposes nothing. Off, or with Reduce Motion, it is the dot it was.
                    val dotWorm = FolioMotion.v2 && !LocalReduceMotion.current && visibleHomePages <= 6
                    val dotDensity = LocalDensity.current
                    val dotInk = LocalHomeInk.current
                    Row(Modifier.heightIn(min = 30.dp).background(if (scrubbing) Color.White.copy(alpha = .18f) else Color.Transparent, CircleShape)
                        .then(if (dotWorm) Modifier.dotWorm({ pager.position }, homePages, dotInk.primary, with(dotDensity) { 17.dp.toPx() },
                            with(dotDensity) { (if (scrubbing) FolioSpace.SNUG.dp else 0.dp).toPx() }, with(dotDensity) { 4.dp.toPx() }) else Modifier)
                        .padding(horizontal = if (scrubbing) FolioSpace.SNUG.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (visibleHomePages <= 6) repeat(visibleHomePages) { index ->
                        Box(Modifier.size(17.dp), contentAlignment = Alignment.Center) {
                            if (index == homePages) Icon(Icons.Rounded.Add, null, tint = dotInk.primary, modifier = Modifier.size(14.dp))
                            else if (dotWorm) Box(Modifier.size(8.dp).background(dotInk.faint, CircleShape))
                            else Box(Modifier.size(8.dp).background(if (index == pager.currentPage) LocalHomeInk.current.primary else LocalHomeInk.current.faint, CircleShape))
                        }
                    } else {
                        // Seven pages or more show "3 / 8" instead of dots, with no slice to press: the counter opens the Page overview
                        // on a tap (the way to find a page among many) and, like the dots, starts editing or opens it on a long press.
                        val counterLabel = stringResource(R.string.page_overview)
                        Box(Modifier.heightIn(min = FolioTouch.MIN.dp).padding(horizontal = FolioSpace.SMALL.dp)
                            .combinedClickable(role = Role.Button, onClickLabel = counterLabel, onClick = { haptic.perform(FolioHaptic.Step); openPageOverview() },
                                onLongClickLabel = counterLabel, onLongClick = {
                                    haptic.perform(FolioHaptic.PickedUp)
                                    if (homeEdit.active || focusLock?.mode != null) openPageOverview() else homeEdit.start()
                                })
                            .testTag("home-page-counter"), contentAlignment = Alignment.Center) {
                            Text("${minOf(pager.currentPage + 1, homePages)} / $homePages", color = dotInk.primary, fontSize = FolioType.GROUP_LABEL.sp)
                        }
                    }
                    }
                    // The taps live here, a slice per dot, the full height of the strip. Each slice keeps its
                    // own name, so TalkBack still reads and activates one page at a time. The dots sit 17 dp apart (step 5),
                    // so each 28 dp slice is centred on its dot and reaches into the cells either side of it.
                    if (visibleHomePages <= 6) Box(Modifier.matchParentSize()) {
                        repeat(visibleHomePages) { index ->
                            val dotLabel = if (index == homePages) stringResource(R.string.new_home_page) else stringResource(R.string.home_page, index + 1)
                            Box(Modifier.width(28.dp).fillMaxHeight().offset(x = (17 * index).dp)
                                .combinedClickable(
                                    role = Role.Button,
                                    onClickLabel = dotLabel,
                                    onClick = {
                                        if (index == pager.currentPage && index > 0) {
                                            haptic.perform(FolioHaptic.Step)
                                            scope.launch { pager.animateScrollToPage(0) }
                                        } else {
                                            scope.launch { pager.animateScrollToPage(index) }
                                        }
                                    },
                                    onLongClickLabel = stringResource(R.string.page_overview),
                                    onLongClick = {
                                        // Already jiggling, a long press here did nothing; now it opens the Page overview.
                                        haptic.perform(FolioHaptic.PickedUp)
                                        if (homeEdit.active || focusLock?.mode != null) openPageOverview() else homeEdit.start()
                                    }
                                )
                                .semantics { contentDescription = dotLabel }.testTag("home-page-dot-$index"))
                        }
                    }
                }
            }
        }
    }
}
