@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mccal.folio

import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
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
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.shadow.Shadow as BackdropShadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import com.kyant.backdrop.backdrops.LayerBackdrop
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.hapticfeedback.HapticFeedback

// Section split S13: the pager and everything laid out around it, out of LauncherScreen's giant lambda.

/** The home pager as one remembered unit: its page count, the raw pager state and Folio's wrapper
 *  over it. Holding the three together is what lets a later step give the pager its own structural
 *  page without unpicking the call sites. That step is 2.3.7: [rightWidgetPage] is the structural
 *  page past the last visible one — the far-right widget page's seat — and [pagerPageCount] is the count the
 *  pager itself runs on, the only count that includes the slot. [pageCount] stays the visible
 *  pages, the count the model, the dots and the saved page all read. */
internal class HomePager(val pageCount: Int, val rightWidgetPage: Int, val pagerPageCount: Int,
    val native: PagerState, val pager: LauncherPager)

@Composable
internal fun rememberHomePager(firstHome: Int, visibleHomePages: Int, savedPage: Int): HomePager {
    val pageCount = visibleHomePages
    // 2.3.7: one structural slot rides past the last visible page — the far-right widget page's seat. Only the
    // pager counts it (pagerPageCount); the model, the dots and the saved page all keep reading
    // pageCount and homePages, so the slot is never a page to them. Settling on it is the widget
    // page's entry, which is what gives the entry the pager's own finger tracking and settle spring.
    val rightWidgetPage = pageCount
    val pagerPageCount = pageCount + 1
    val nativePager = rememberPagerState(initialPage = savedPage.coerceIn(-firstHome, pageCount - 1) + firstHome, pageCount = { pagerPageCount + firstHome })
    val pager = remember(nativePager, firstHome) { LauncherPager(nativePager, firstHome) }
    return HomePager(pageCount, rightWidgetPage, pagerPageCount, nativePager, pager)
}


/** How far the pager stands past the box the window's bars leave it, struck only where the page
 *  left of Home is the widget page on an upright, unfolded window (27.b.8.11.4): the pager is
 *  measured taller than the box by the bars' own measure and stood that far above it, so its top
 *  is the screen's top and its bottom the screen's bottom, and a page's scroll is cut by the
 *  screen's own edges. It is the full-bleed measure struck on the pager itself instead of on a
 *  page lifted out of it, so the widget page stays a page of the pager — its turn, its gestures
 *  and the strip's stepping aside all stand. The pages that keep the box's frame read
 *  it too: Home's pages take the top's share back as a rest at their head, and the widget page
 *  strikes its geometry for the box it used to fill and keeps its first widget's seat with the
 *  same share in its rest. Null wherever the pager stands as it always has: the unfolded
 *  workspace, the landscape windows, and every window whose left page is not the widget page —
 *  Discover's above all, whose frame is measured off this pager's bounds and must not move. */
internal class PagerWindowLift(val top: Dp, val bottom: Dp)

internal val LocalPagerWindowLift = compositionLocalOf<PagerWindowLift?> { null }

/** The pane measures the pager section lays out with, handed back to the call site: the dock and the
 *  page strip read their space from these. [homeStride] is the visual
 *  distance one page turn travels unfolded. */
internal class PagerLayout(
    val contentWidth: Dp,
    val contentHeight: Dp,
    val windowWidth: Dp,
    val pagerWidth: Dp,
    val panelWidth: Dp,
    val homeStride: Dp,
    val controlsSpace: Dp,
    val bottomSpace: Dp,
    val screenCenterShift: Dp,
    val dockUnderControls: Boolean,
    val dockScroll: ScrollState,
)

@Composable
internal fun PagerSection(
    maxWidth: Dp,
    maxHeight: Dp,
    geometry: HomeGeometry,
    state: LauncherState,
    preset: LayoutPreset,
    density: Density,
    hinge: Hinge?,
    isDefaultHome: Boolean,
    bottomControlsHeight: Dp,
    leftInset: Float,
    rightInset: Float,
    homeEdit: HomeEditMode,
    firstHome: Int,
    visibleHomePages: Int,
    homePages: Int,
    rightWidgetPage: Int,
    pager: LauncherPager,
    nativePager: PagerState,
    drag: HomeDragState,
    pageGestures: PageGestureLimits,
    pageFling: TargetedFlingBehavior,
    pageEffect: PageEffectSpec?,
    eligibleDragPages: Set<Int>,
    launcherRootView: android.view.View,
    wide: Boolean,
    launcherActivity: MainActivity,
    sheet: String,
    overlays: HomeOverlays,
    widgets: WidgetController,
    widgetSessionActive: Boolean,
    resize: WidgetResize,
    hostedDiscover: Boolean,
    homeLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    pagerBackdrop: LayerBackdrop,
    /** The wallpaper's own recorded layer (27.b.8.7.90): what a folder tile's glass strikes over.
     *  The pager's layer holds the tiles themselves, so a tile sampling it would feed on itself;
     *  the wallpaper's layer holds only the ground the tile stands on. */
    wallpaperBackdrop: LayerBackdrop,
    discoverMode: Boolean,
    todayMode: Boolean,
    onDiscover: () -> Unit,
    previewLayout: HomeLayout,
    appsById: Map<String, AppEntry>,
    target: DropTarget?,
    insertionTarget: DropTarget?,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit,
    focusLock: FocusLock?,
    onLockNotice: () -> Unit,
    picker: WidgetRequest,
    onSheetChange: (String) -> Unit,
    onEmptyLongPress: (Int) -> Unit,
    onProblem: () -> Unit,
    model: LauncherModel,
    leftPageContent: @Composable (Dp, Dp, Modifier) -> Unit,
    /** The far-right page's Library content (8.11.65): takes the grid's centre (anchorX)
     *  and the screen centre (centreY), both struck by this section for the stand the
     *  page is in (the folded page, or the spread's trailing pane), and [visible] —
     *  whether the page is (entering) the viewport. The Library loads and composes its
     *  content only then (8.11.67), so the pre-composed off-screen page costs nothing
     *  while the user scrolls Home. */
    libraryContent: @Composable (Dp, Dp, Modifier, Boolean) -> Unit,
    /** The posture the window stands in, for the Library's per-posture spec. */
    layoutScreen: LayoutScreen,
    scrubberBounds: androidx.compose.ui.geometry.Rect,
): PagerLayout {
    val contentHeight = maxHeight
    val contentWidth = maxWidth
    // The window's width as a plain value: deep in the overlays the constraints scope is out of
    // implicit reach, so anything there that needs the measure takes this instead.
    val windowWidth = maxWidth
    val rawPanelWidth = maxWidth - geometry.homeWidth.dp
    // The pager always runs the whole width under the floating Side Bar.
    val pagerWidth = maxWidth
    // DUO_PANE_GAP: flat, the left page sits closer to the right one so the two halves read as one Home; partly folded
    // (a vertical book hinge that is active), it springs back to the middle of the left half to clear the crease.
    val duoPaneGap = state.unfoldedSeamlessGap
    val bookFolded = hinge?.let { it.active && it.vertical } == true
    val rawLeftOrigin = expandedLeftPaneOrigin(maxWidth.value, geometry.homeWidth, geometry.gridWidth, duoPaneGap, bookFolded)
    // Duo layout rule: on the unfolded screen the two pages center in the window beside the Side Bar's lane
    // (the same dockWidth + 28 the widget page keeps), not in the whole window — the bar's strip counts as
    // not there. The bar sits at the end edge by default (railTop) and at the start edge left-handed, so the
    // lane comes off whichever side the bar is on. Both pane anchors shift by the same amount, so the gap
    // between the pages and the swipe stride are untouched. Partly folded the fold rule wins and nothing
    // shifts: the halves stay on their own sides of the crease.
    val railLane = if (geometry.expanded && !bookFolded) preset.dockWidth + 28f else 0f
    val spreadCenter = (rawLeftOrigin + 16f + rawPanelWidth.value + 16f + geometry.gridWidth) / 2f
    val usableCenter = if (state.leftHanded) (railLane + maxWidth.value) / 2f else (maxWidth.value - railLane) / 2f
    // Centre-based placement (27.b.8.7.49): on a measured window the spread's centre is the struck
    // coordinate, not the middle of the space beside the rail, so the shift lands it there instead —
    // under the same bound, and struck in the screen's frame (the box is padded by the bars beside it).
    // Partly folded the fold rule still wins: no lane, no shift. The lane itself is kept in every
    // state (27.b.8.7.66): the rail stands whatever the status switch says.
    val spreadCenterTarget = if (geometry.coordinateMode)
        (maxWidth.value - leftInset + rightInset) / 2f + (if (state.leftHanded) -geometry.contentCenterDx else geometry.contentCenterDx)
        else usableCenter
    val spreadShift = if (railLane > 0f) (spreadCenterTarget - spreadCenter).coerceIn(-railLane, railLane) else 0f
    val panelWidth = rawPanelWidth + spreadShift.dp
    val targetLeftOrigin = (rawLeftOrigin + spreadShift).dp
    val leftColumnOrigin by animateDpAsState(targetLeftOrigin,
        if (LocalReduceMotion.current) androidx.compose.animation.core.snap() else FolioMotion.spring(FolioMotion.Settle), label = "duo pane origin")
    // Decouple the gesture motion stride from the animated visual origin so the coordinate space
    // does not shift or reallocate during swipe gestures or settling springs.
    val homeStride = panelWidth - targetLeftOrigin
    // The same space the geometry was laid out for (the measured controls, never below the strip's own 54dp), so the
    // page box and the rows in it agree; the Preview bar gets a clear gap above it.
    val controlsSpace = homeControlsSpace(isDefaultHome, bottomControlsHeight.value).dp
    val bottomSpace = controlsSpace + if (geometry.horizontalDock) (geometry.dockBarHeight + 16f).dp else 0.dp
    // The upright inner screen (step 13b): the Duo centers its page, its bottom bar and its page
    // controls on the whole screen, not on this box. The box is padded by the hidden camera's
    // keep-out on one side (37 dp on the Fold8 upright), so what centers in the box lands that
    // far off the screen's center; half the inset difference moves it back. The status capsule
    // keeps its corner — the centering is struck regardless of where it sits.
    val uprightInner = geometry.horizontalDock && !geometry.expanded && !geometry.splitColumns && contentWidth >= 600.dp
    val screenCenterShift = if (uprightInner) ((rightInset - leftInset) / 2f).dp else 0.dp
    // Centre-based placement (27.b.8.7.49): on a measured window the stacked grid's centre is the struck
    // coordinate too. The shift is struck against where the arrangement below actually leaves the grid —
    // its lane beside the rail, or centred over the bottom bar — in the screen's own frame, since the
    // box is padded by the bars and its centre is not the screen's. Every Duo arrangement takes it: the
    // rail stands beside every page the bar is not under, in every state (27.b.8.7.66).
    val homeCenterShift = if (geometry.coordinateMode && !geometry.expanded) {
        val gridCenter = if (geometry.horizontalDock) maxWidth.value / 2f
            else if (state.leftHanded) maxWidth.value - geometry.gridWidth / 2f
            else 16f + geometry.gridWidth / 2f
        val currentDx = leftInset + gridCenter - (maxWidth.value + leftInset + rightInset) / 2f
        val targetDx = if (!geometry.horizontalDock && state.leftHanded) -geometry.contentCenterDx else geometry.contentCenterDx
        (targetDx - currentDx - screenCenterShift.value).dp
    } else 0.dp
    // The pager's full-bleed measure (27.b.8.11.4, see PagerWindowLift): the bars above and below
    // the box this section stands in, read the way Home's geometry reads them — the safe drawing
    // area against the hidden camera's keep-out, the greater on each side. Struck only where the
    // widget page stands left of Home on an upright, unfolded window: the one page whose scroll
    // must run to the screen's own edges. The unfolded workspace keeps its panes in their box,
    // the landscape windows keep the run they have, and a Discover left page is never under a
    // lifted pager, so the frame measured off the pager's bounds below stands as it stood.
    val pagerBarInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    val pagerCameraInsets = rememberHiddenCameraInsets()
    val pagerLift = if (todayMode && !geometry.expanded && maxHeight > maxWidth && state.todayUnfolded != "BESIDE") {
        PagerWindowLift(
            with(density) { maxOf(pagerBarInsets.getTop(density), pagerCameraInsets.getTop(density)).toDp() },
            with(density) { maxOf(pagerBarInsets.getBottom(density), pagerCameraInsets.getBottom(density)).toDp() })
    } else null
    val pagerLiftTopPx = pagerLift?.let { with(density) { it.top.roundToPx() } } ?: 0
    val pagerLiftBottomPx = pagerLift?.let { with(density) { it.bottom.roundToPx() } } ?: 0
    // At rest the upright screen stacks the Duo's way: the apps, then the page controls, then the
    // dock bar at the very bottom. Editing keeps today's stack: the bar stays over the edit shelf
    // and the dock's drag handle keeps reading the geometry's dock.
    val dockUnderControls = uprightInner && !homeEdit.active
    // The unfolded mapping (27.b.8.11.10): the page before Home crosses the full pager width
    // while it is Discover, but the widget page stands in the spread, so its turn advances by
    // the one pane stride like every other page's — a mapping of its own for that stand, struck
    // here where the mode is known. Discover's mapping is the default the class keeps.
    val workspaceMotion = if (geometry.expanded) remember(firstHome, visibleHomePages, pagerWidth, homeStride, density, todayMode) {
        val pageWidthPx = with(density) { pagerWidth.toPx() }
        val homeStridePx = with(density) { homeStride.toPx() }
        WorkspacePageMotion(firstHome, visibleHomePages, pageWidthPx, homeStridePx,
            leftPageStride = if (todayMode) homeStridePx else pageWidthPx)
    } else null
    val dockScroll = rememberScrollState()
    var gestureOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var gestureOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    // A widget drag owns both axes in edit mode, including grip drags that
    // the pager would otherwise claim before children see the slop crossing.
    val editingToday = homeEdit.todayEditing && (pager.currentPage == -1 ||
        (geometry.expanded && pager.currentPage == 0))
    if (homeEdit.todayEditing && !editingToday) LaunchedEffect(Unit) { homeEdit.todayEditing = false }
    val pagerInputEnabled = !editingToday && pager.currentPage in -firstHome..visibleHomePages && !drag.active &&
        !widgetSessionActive && !resize.active && sheet.isEmpty() && overlays.menu == null &&
        overlays.folder == null && overlays.emptyCell == null && overlays.newFolder == null &&
        launcherActivity.backups.preview == null && !launcherActivity.backups.pickerPending &&
        widgets.setupStatus == null &&
        widgets.reconfigureWidgetId == null
    val pagerCanStartGesture: (Offset) -> Boolean =
        { point -> geometry.expanded || homePages < 2 || !state.pageScrub || !scrubberBounds.contains(point + gestureOriginInRoot) }
    val pagerOnDownwardSwipe: (ShadePanel) -> Unit = { panel ->
        if (panel == ShadePanel.SEARCH) {
            when (state.swipeDownHome) {
                "SPOTLIGHT" -> launcherActivity.openSpotlight()
                // Notification Center, or Android's own shade when Folio's panels are off.
                "NOTIFICATIONS" -> launcherActivity.openSystemShade(ShadePanel.NOTIFICATIONS)
            }
        }
        else launcherActivity.openSystemShade(panel)
    }
    // Where the widget page's pane is drawn in this box, in pixels (27.b.8.11.13): in the
    // unfolded spread the page stands beside Home whether or not the pager calls it current,
    // so the shade's arbitration below has to read the finger's seat, not the pager's word.
    // The seat is struck from the measures this section already keeps: one stride in from
    // Home's origin, a pane wide (the grid and its margin), less the scroll the spread rests
    // at — and panelWidth already carries the left-handed mirror, the spread being centred
    // the other way when the bar stands at the start edge.
    val widgetPaneSeat: (Offset) -> Boolean = { point ->
        val motionNow = workspaceMotion
        if (motionNow == null) false else {
            val position = nativePager.currentPage + nativePager.currentPageOffsetFraction
            val rest = motionNow.offset(position).coerceAtLeast(0f)
            val left = with(density) { (panelWidth - homeStride).toPx() } - rest
            val right = left + with(density) { (geometry.gridWidth + 16f).dp.toPx() }
            point.x >= left && point.x < right
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned {
        gestureOriginInRoot = it.boundsInRoot().topLeft
        gestureOriginInWindow = it.boundsInWindow().topLeft
    }.onePageGestures(
        nativePager,
        pageGestures,
        motion = workspaceMotion,
        enabled = pagerInputEnabled,
        // Positive IDs are provider-owned Android views. Leave their vertical
        // stream untouched so scrollable widgets retain native gesture handling.
        // A dock that is already scrolled, or magnifies under the finger, also gets first use of a downward drag.
        canStartDownwardSwipe = { point ->
            if (pager.currentPage !in 0 until visibleHomePages) false
            // The widget page's own ground in the unfolded spread (27.b.8.11.13): a downward
            // drag that starts on its pane is the page's scroll, not the shade's — the page
            // stands there beside Home even while Home is the pager's current page, and the
            // claim that read only the pager's word took the drag for search.
            else if (geometry.expanded && todayMode && widgetPaneSeat(point)) false
            else {
                val region = drag.hit(point + gestureOriginInRoot, eligibleDragPages)
                val rootOnScreen = IntArray(2).also(launcherRootView::getLocationOnScreen)
                val screenPoint = point + gestureOriginInWindow +
                    Offset(rootOnScreen[0].toFloat(), rootOnScreen[1].toFloat())
                // Sliding along the dock magnifies it (Harbor), so it never opens Spotlight.
                !(region?.target is DropTarget.Dock && (dockScroll.value > 0 ||
                    FeatureScopes.on(state.featureScopes, "dockMagnify", state.dockMagnify, screenFor(wide)))) &&
                    !((region?.target as? DropTarget.Widget)?.index?.let { state.widgetStacks[it]?.isNotEmpty() } == true) &&
                    // A swipe down on a stacked icon opens its stack, not Spotlight.
                    region?.appId?.let { it in state.iconStacks } != true &&
                    !nativeWidgetConsumesVerticalGesture(launcherRootView, screenPoint)
            }
        },
        canStartGesture = pagerCanStartGesture,
        onDownwardSwipe = pagerOnDownwardSwipe,
        onLeadingOverscroll = if (firstHome == 0 && discoverMode) onDiscover else null,
        // Discover opens with a pull from the first page (and is a live window when it is a page), so that
        // edge keeps today's stop.
        leadingStretch = !(firstHome == 0 && discoverMode),
        // The spread's left end (27.b.8.11.14): unfolded with the widget page standing beside
        // Home, a pull past the spread bands at Home's seat, not at the pager's first page a
        // whole turn further on — the page is already in view, so the turn is not the pull's
        // to spend. Every other stand keeps the band at the first page.
        leadingBandPage = if (geometry.expanded && todayMode) firstHome else -1,
    )) {
        val pagerModifier = Modifier.hideDuringLibrarySearch().align(if (state.leftHanded) Alignment.TopEnd else Alignment.TopStart)
            .fillMaxHeight().width(pagerWidth)
            .then(if (pagerLift != null) Modifier.layout { measurable, constraints ->
                // The full-bleed measure itself (27.b.8.11.4): the pager is measured past the
                // box by the bars' measure and stood above the box by the top's share, while
                // the size reported out is the box's own — so the section around the pager, the
                // stride struck from it and every measure the caller took from this section's
                // arguments stand exactly as they stood, and only the pages' own frame grew.
                // Everything inside this measure — the recording for Discover's frame, the
                // layer the rail's glass samples — is measured and placed with the pager, so
                // each still reads the pager's true bounds and samples it by window position.
                val fullHeight = constraints.maxHeight + pagerLiftTopPx + pagerLiftBottomPx
                val placeable = measurable.measure(constraints.copy(minHeight = fullHeight, maxHeight = fullHeight))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.placeRelative(0, -pagerLiftTopPx) }
            } else Modifier)
            .drawWithContent {
                // The recorded Home layer only feeds Google Discover's frame; Today View and None draw directly.
                if (!hostedDiscover) drawContent()
                else {
                    homeLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(homeLayer)
                }
                LiveDiscover.host.get()?.invalidateFrame()
            }.testTag("app-pager")
            .discoverSwipe(discoverMode && firstHome == 0 && pager.currentPage == 0 && !drag.active && sheet.isEmpty() &&
                overlays.menu == null, onDiscover)
            .onGloballyPositioned {
                if (firstHome > 0 && !todayMode) {
                    val bounds = it.boundsInWindow()
                    LiveDiscover.pagerOrigin = bounds.topLeft
                    val padding = 32 * density.density
                    LiveDiscover.prepare(launcherActivity,
                        android.graphics.Rect((bounds.left + padding).toInt(), (bounds.top + padding).toInt(),
                            (bounds.right - 16 * density.density).toInt(), (bounds.bottom - padding).toInt()), bounds.width)
                }
            }
            .semantics { stateDescription = when {
                    pager.currentPage == -1 -> launcherActivity.getString(R.string.discover)
                    pager.currentPage >= rightWidgetPage -> launcherActivity.getString(R.string.widgets)
                    else -> launcherActivity.getString(R.string.home_page_1_d_of_2_d, pager.currentPage + 1, visibleHomePages)
                }
                // Polite: TalkBack says the new page when a swipe lands, without cutting off what it was reading (A11Y-7).
                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }
            // New motion's rubber band at the first and last page: the pages slide as a drawn layer, read only
            // while drawing, so a stretch never relayouts Home. It comes after the bounds Discover's frame is measured from, so
            // a stretch does not move that frame.
            .then(if (FolioMotion.v2) Modifier.graphicsLayer {
                // Where the widget page stands in the spread, its panes draw the band's
                // share themselves (27.b.8.11.13, see ExpandedWorkspace's spreadScroll), so
                // the layer does not slide it a second time under them; every other stand
                // — the folded pages, Discover's pane — keeps the layer's slide as it was.
                translationX = if (geometry.expanded && todayMode) 0f else -pageGestures.stretch
            } else Modifier)
            // Recorded for the rail's glass (step 5): the pager and everything in it, nothing above it.
            .layerBackdrop(pagerBackdrop)
        if (geometry.expanded) {
            Box(pagerModifier) {
                // PagerState remains the source of truth for native Discover progress,
                // snapping, accessibility state, and programmatic page requests.
                HorizontalPager(nativePager, Modifier.fillMaxSize(), userScrollEnabled = false,
                    key = { if (it < firstHome) "discover" else if (it - firstHome == rightWidgetPage) "widgets" else "home-${it - firstHome}" }) { }
                ExpandedWorkspace(
                    nativePager = nativePager, motion = workspaceMotion!!, gestures = pageGestures, firstHome = firstHome,
                    leftPageIsToday = todayMode,
                    visibleHomePages = visibleHomePages, panelWidth = panelWidth,
                    railLaneWidth = if (state.leftHanded) 0.dp else railLane.dp,
                    contentHeight = contentHeight, bottomSpace = bottomSpace, geometry = geometry,
                    state = state, previewSlots = previewLayout.slots, previewLeadingSlots = previewLayout.leadingSlots,
                    previewWidgetPlacements = previewLayout.widgetPlacements, appsById = appsById,
                    widgets = widgets, drag = drag, target = target, insertionTarget = insertionTarget,
                    onLaunchFrom = onLaunchFrom,
                    onActions = { overlays.menu = it.id }, onWidget = { if (focusLock != null) onLockNotice() else { picker.slot = it; onSheetChange("widgetActions") } },
                    onFolder = { overlays.folder = it },
                    onEmptyWidget = onEmptyLongPress,
                    onMove = { id, offset -> if (focusLock != null) onLockNotice() else model.move(id, offset) },
                    onProblem = onProblem,
                    leftPageContent = leftPageContent,
                    libraryContent = libraryContent,
                    layoutScreen = layoutScreen,
                    // No besideContent (27.b.8.11.9): the widget page stands in the pager, so the leading
                    // pane takes the Home page it takes whenever nothing stands beside Home.
                    tileBackdrop = wallpaperBackdrop,
                )
            }
        } else {
            HorizontalPager(nativePager, pagerModifier,
                // Keep adjacent Home panes attached so ordinary back-and-forth paging does
                // not synchronously inflate provider RemoteViews inside the gesture frame.
                // Discover is two physical positions before Home 2. Retain both Home
                // neighbors to avoid reinflating Home 2's RemoteViews during native exit.
                beyondViewportPageCount = if (firstHome > 0) 2 else 1,
                userScrollEnabled = !editingToday && !drag.active && !resize.active, flingBehavior = pageFling,
                key = { if (it < firstHome) "discover" else if (it - firstHome == rightWidgetPage) "widgets" else "home-${it - firstHome}" }) { physicalPage ->
                val page = physicalPage - firstHome
                if (page == -1) {
                    // Every page in this pager turns, not only Home: a cube whose neighbour slides in flat is not
                    // a cube, and this is the page on Home's left.
                    // The widget page centres in the width the Side Bar leaves free where there is one
                    // (the cover, step 13e); with a bottom dock there is no side lane, so it centres on
                    // the whole screen (step 13c). Unfolded landscape centres whole-screen in its pane.
                    // The page takes Home's centre shift as well as the screen's (27.b.8.11.2): Home's
                    // pages ride both, and the shift the struck coordinates give the grid (some 2 dp
                    // on the cover) never reached this page, so its column stood that far off the
                    // grid's seat even after it took the pane's margin — the owner's eye caught the
                    // rests still uneven. With both shifts the column stands where the grid stands.
                    // The widget page reads the pager's full-bleed measure from here (see
                    // PagerWindowLift): it is the one page that stands in the grown frame.
                    CompositionLocalProvider(LocalPagerWindowLift provides pagerLift) {
                        leftPageContent(if (!geometry.horizontalDock) (preset.dockWidth + 28f).dp else 0.dp,
                            geometry.contentTop.dp,
                            Modifier.fillMaxSize().pageEffect(pageEffect, nativePager, physicalPage).offset(x = screenCenterShift + homeCenterShift))
                    }
                } else if (page == rightWidgetPage) {
                    // The far-right page is the App Library now (8.11.65): the search pill and
                    // the seven category boxes, struck from the screen centre the way Home's
                    // grid is — not the mirrored Today widgets that stood there. The rail lane,
                    // the top rest, the centre shifts and the full-bleed lift are the left
                    // page's own. The Library takes its grid centre (anchorX) and the screen
                    // centre (centreY): the box's centre less the insets' half-difference,
                    // less the shifts the page rides, plus the Library's grid dx; vertically,
                    // the first row's centre is contentTop + half an icon, and the screen
                    // centre is one firstRowDy above it, plus the pager's lift where it stands.
                    val libraryCentreX = ((maxWidth.value - leftInset + rightInset) / 2f - screenCenterShift.value - homeCenterShift.value).dp
                    val libraryCentreY = geometry.contentTop.dp + geometry.iconSize.dp / 2f - libraryFirstRowDy(layoutScreen).dp + (pagerLift?.top ?: 0.dp)
                    val libraryAnchorX = libraryCentreX + libraryGridDx(layoutScreen).dp
                    // Cover alone combines the single-page pager's cold composition
                    // with a live side dock. Prepare its existing neighbour after a
                    // quiet landing, never during a Home fling. A fast swipe can
                    // always enter immediately without waiting for preparation.
                    val libraryVisible by remember(nativePager) {
                        derivedStateOf { nativePager.libraryTravel() > 0f }
                    }
                    val prepared = layoutScreen == LayoutScreen.COVER && rememberCoverLibraryReady(nativePager)
                    val pageModifier = Modifier.fillMaxSize().pageEffect(pageEffect, nativePager, physicalPage)
                        .offset(x = screenCenterShift + homeCenterShift)
                        .drawWithContent { if (libraryVisible) drawContent() }
                    CompositionLocalProvider(LocalPagerWindowLift provides pagerLift, LocalPrepareCoverLibrary provides prepared) {
                        libraryContent(libraryAnchorX, libraryCentreY, pageModifier, libraryVisible)
                    }
                } else {
                    // Centered beside the rail when the grid is narrower than the space (short, wide windows).
                    // Page Effects turn the page as it goes by, and only here, where one page fills the window.
                    // Unfolded, Home pans two pages at once past the window (ExpandedWorkspace) and there is no
                    // single page turning to speak of.
                    //
                    // The layer wraps the pane, not this Row: the Row fills the window and centres a narrower
                    // grid beside the rail, so a cube pivoting on the Row would hinge on the window edge, out in
                    // the empty margin, instead of on the seam the pane shares with its neighbour.
                    // Floating rail: the pane keeps to the leading edge, so the grid stays in its lane beside
                    // the bar instead of centering into the width the pager gained. Left-handed mirrors the lane.
                    // With the dock at the bottom there is no lane beside the page, so the page centers in the
                    // window even under a vertical status capsule (the upright inner screen).
                    // Home's pages keep the box's frame under a lifted pager (27.b.8.11.4): the
                    // pane's height is struck from this section's arguments, not from the page it
                    // stands in, and the pane anchors at the Row's head, so the lift's top share
                    // is handed back here as the Row's rest — the grid, the widget row and every
                    // struck coordinate stand where they stood when the page filled the box.
                    Row(Modifier.fillMaxSize().testTag("home-surface").offset(x = screenCenterShift + homeCenterShift)
                        .padding(top = pagerLift?.top ?: 0.dp), horizontalArrangement = if (!geometry.horizontalDock) (if (state.leftHanded) Arrangement.End else Arrangement.Start) else Arrangement.Center) {
                        Box(Modifier.pageEffect(pageEffect, nativePager, physicalPage)) {
                            HomePagePane(page, state, previewLayout.slots, previewLayout.leadingSlots, previewLayout.widgetPlacements, appsById, geometry, contentHeight,
                                bottomSpace, widgets, drag, target, insertionTarget, showLargeWidget = false,
                                onLaunch = onLaunchFrom, onActions = { overlays.menu = it.id },
                                onWidget = { if (focusLock != null) onLockNotice() else { picker.slot = it; onSheetChange("widgetActions") } },
                                onFolder = { overlays.folder = it },
                                onEmptyWidget = onEmptyLongPress,
                                onMove = { id, offset -> if (focusLock != null) onLockNotice() else model.move(id, offset) },
                                onProblem = onProblem, tileBackdrop = wallpaperBackdrop)
                        }
                        // The pane starts with a 16 dp margin before its grid. With nothing beside the page (dock at the
                        // bottom, no Side Bar) the Row centers the page in the window, so the same margin after it keeps
                        // the grid itself centered instead of 8 dp to the right.
                        if (geometry.horizontalDock && !geometry.dockBesideRail) Spacer(Modifier.width(FolioSpace.LARGE.dp))
                    }
                }
            }
        }
    }
    return PagerLayout(contentWidth = contentWidth, contentHeight = contentHeight, windowWidth = windowWidth,
        pagerWidth = pagerWidth, panelWidth = panelWidth, homeStride = homeStride, controlsSpace = controlsSpace, bottomSpace = bottomSpace,
        screenCenterShift = screenCenterShift, dockUnderControls = dockUnderControls, dockScroll = dockScroll)
}

internal val LocalPrepareCoverLibrary = compositionLocalOf { false }

// Keep at most the already attached Library neighbour ready. Drop it when
// the pager settles farther away, and cancel a pending warmup on movement.
@Composable
private fun rememberCoverLibraryReady(pager: androidx.compose.foundation.pager.PagerState): Boolean {
    var ready by remember(pager) { mutableStateOf(false) }
    LaunchedEffect(pager) {
        snapshotFlow {
            coverLibraryIdleSeat(pager.isScrollInProgress, pager.settledPage, pager.pageCount)
        }.collectCoverPreparation { ready = it }
    }
    return ready
}

// null preserves the previous decision during a gesture.
internal fun coverLibraryIdleSeat(moving: Boolean, settledPage: Int, pageCount: Int): Boolean? =
    if (moving) null else settledPage >= pageCount - 2

internal suspend fun Flow<Boolean?>.collectCoverPreparation(setReady: (Boolean) -> Unit) {
    collectLatest { adjacent ->
        if (adjacent == null) return@collectLatest
        if (adjacent) delay(250)
        setReady(adjacent)
    }
}
