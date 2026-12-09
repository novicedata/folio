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
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

internal val Ink: Color
    @Composable get() = LocalDuoPalette.current.ink
internal val Glass: Color
    @Composable get() = LocalDuoPalette.current.glass

@Composable
fun DuoTheme(dark: Boolean = false, accent: AccentChoice = DuoAppearanceRuntime.accent, content: @Composable () -> Unit) {
    val palette = if (dark) DarkDuoPalette else LightDuoPalette
    // Every Folio surface reads its accent from here, so Settings › Accent reaches Home, the sheets and the Market
    // in one place rather than each screen naming a color.
    // The app's face stands at the same root (27.b.8.11.22): the typography carries it for every call that
    // names a style, and the default text style carries it for every call that names none, so the two agree.
    CompositionLocalProvider(LocalDuoPalette provides palette, LocalAccent provides FolioAccents.of(accent),
        androidx.compose.material3.LocalTextStyle provides androidx.compose.ui.text.TextStyle(fontFamily = FolioFonts.Text)) {
        MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF9BC5D7), onPrimary = Color(0xFF12303D),
            surface = Color(0xFF17272E), onSurface = palette.ink, secondary = Color(0xFFD1BE98),
            secondaryContainer = Color(0xFF314852), onSecondaryContainer = palette.ink)
        else lightColorScheme(primary = Color(0xFF30596D), onPrimary = Color.White,
            surface = Color(0xFFF4F7F8), onSurface = palette.ink, secondary = Color(0xFF84775F),
            secondaryContainer = Color(0xFFDCE8ED), onSecondaryContainer = palette.ink),
            typography = folioTypography(), content = content)
    }
}


@Composable
internal fun LauncherScreen(
    state: LauncherState, model: LauncherModel, widgets: WidgetController, homeRequests: Int,
    homeFromFront: Boolean = false,
    onLaunch: (AppEntry) -> Unit, onMakeDefault: () -> Unit, onAppInfo: (AppEntry) -> Unit,
    isDefaultHome: Boolean, deviceStatus: DeviceStatus, onStatusMode: (Boolean) -> Unit,
    onDiscover: () -> Unit = {}, searchRequests: Int = 0, settingsRequests: Int = 0,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit = { app, _ -> onLaunch(app) },
    onGoogleSearch: (android.graphics.Rect?) -> Boolean = { false },
    appearance: AppearanceState = AppearanceState(),
    onAppearanceMode: (AppearanceMode) -> Unit = {},
    onAppearanceAccent: (AccentChoice) -> Unit = {},
    onAppearanceManual: (String, Double, Double) -> Unit = { _, _, _ -> },
    onAppearanceDeviceLocation: () -> Unit = {},
    onAppearanceClear: () -> Unit = {},
    onShadeSetup: () -> Unit = {},
    onShowWhatsNew: () -> Unit = {},
    // The drag, the overlay stands and the edit mode are the activity's since 27.b.8.10.0: the
    // folder panel stands in the activity's stack now, outside this screen, and reads the same
    // three lives the screen works by — the activity holds them and hands them down.
    drag: HomeDragState,
    overlays: HomeOverlays,
    homeEdit: HomeEditMode,
) {
    if (simpleHomeShown(state, model, homeRequests, onLaunch)) return // Simple Mode draws its own Home (SimpleHome.kt)
    val cancelLabel = stringResource(R.string.cancel)
    val swappedApps = LocalSwappedApps.current
    var sheet by rememberSaveable { mutableStateOf("") }
    // Customize (icon looks over Home), opened from the Edit menu.
    var customizeHome by rememberSaveable { mutableStateOf(false) }
    var dockSlot by rememberSaveable { mutableIntStateOf(0) }
    var widgetSession by remember { mutableStateOf<WidgetPickerSession?>(null) }
    var widgetPlacementMessage by remember { mutableStateOf<String?>(null) }
    val picker = rememberWidgetRequest()
    val resize = rememberWidgetResize()
    // The Performance log times Home's swipe and a widget's resize on their own, so a slow one shows up by name.
    LaunchedEffect(resize.active) {
        if (!resize.active) return@LaunchedEffect
        PerfLog.begin(PerfScenario.WIDGET_RESIZE)
        try { kotlinx.coroutines.awaitCancellation() } finally { PerfLog.end(PerfScenario.WIDGET_RESIZE) }
    }
    // The Big Clock being edited right on Home (Customize on its menu): Looks, color, Fine tune, Done.
    var clockEditSlot by remember { mutableStateOf<Int?>(null) }
    var placeSlot by remember { mutableStateOf<Int?>(null) }
    // Held back for the beta until 0.6.9 (FeatureGate): the new ways to shape a folder, and the Big Clock's own menu rows.
    val homeView = androidx.compose.ui.platform.LocalView.current
    val folderEditing = rememberGateOpen(FeatureGate.FOLDER_EDITING)
    val newFolderTitle = stringResource(R.string.new_folder_name) // in the phone's language, not always English
    val clockCustomize = rememberGateOpen(FeatureGate.CLOCK_CUSTOMIZE)
    var customizationPage by rememberSaveable { mutableStateOf(CustomizationPage.OVERVIEW) }
    LaunchedEffect(sheet) {
        if (sheet != "widgets") { picker.stackSlot = null; picker.toToday = false }
    }
    var savedPage by rememberSaveable { mutableIntStateOf(0) }
    var lastHomePage by rememberSaveable { mutableIntStateOf(0) }
    // Each screen's own resting Home page, and the App Library's place: a fold or an unfold goes back to what that screen had.
    var homeMemory by rememberSaveable(stateSaver = HomePageMemory.Saver) { mutableStateOf(HomePageMemory()) }
    val libraryPlace = remember { LibraryPlace() }
    // The App Library open over Home (overlay stage 2): its open state, on either screen — no longer a
    // pager page anywhere, so a fold or an unfold keeps it open over the new screen's Home.
    var libraryOpen by remember { mutableStateOf(false) }
    var revealFolderPage by remember { mutableStateOf<Int?>(null) }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    var pinQuery by rememberSaveable { mutableStateOf("") }
    val launcherActivity = androidx.activity.compose.LocalActivity.current as MainActivity
    // Delete App: Android's own confirmation, then a notice that says what happened. A delete can't be undone, so no Undo;
    // Folio's Home and folders let go of the app when Android says the package is gone, as for any uninstall.
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingPackage by rememberSaveable { mutableStateOf<String?>(null) }
    val uninstall = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        val label = deleting ?: return@rememberLauncherForActivityResult
        val pkg = deletingPackage
        deleting = null; deletingPackage = null
        when (deleteOutcome(result.resultCode, installResultOf(result.data), pkg == null || isInstalled(launcherActivity, pkg))) {
            DeleteOutcome.DELETED -> FolioNotice.show(launcherActivity, launcherActivity.getString(R.string.app_deleted, label))
            DeleteOutcome.CANCELED -> Unit
            DeleteOutcome.FAILED -> FolioNotice.show(launcherActivity, launcherActivity.getString(R.string.app_not_deleted, label))
        }
    }
    val deleteApp: (AppEntry) -> Unit = { app ->
        deleting = app.label
        deletingPackage = app.packageName
        runCatching { uninstall.launch(uninstallIntent(app.packageName)) }.onFailure {
            deleting = null; deletingPackage = null
            FolioNotice.show(launcherActivity, launcherActivity.getString(R.string.app_not_deleted, app.label))
        }
    }
    // A kept copy of Android's wallpaper is Home's background in either mode (SystemWallpaperCopy.kt): while one
    // is in hand, the original must not show through the window as well, or the two would double.
    val copyInHand = rememberWallpaperCopyInHand()
    // The copy arriving is what turns the original off: the window is covered where it stands, with no restart,
    // and nothing turns it back within the process (a copy in hand is never let go of), so the flag cannot
    // flap. If a copy is ever not kept at a later start, the theme choice brings the original back then. No
    // repair pass is needed any more: there is no setting left that could disagree with the window, which is
    // built from the copy's standing at every start (MainActivity's theme choice).
    LaunchedEffect(copyInHand) {
        if (copyInHand && launcherActivity.showsWallpaper) launcherActivity.hideWallpaperForCopy()
    }
    val launcherRootView = LocalView.current.rootView
    val marketSession = remember(model) { MarketSession(launcherActivity, ModelLauncher(model)) }
    // Package recovery, as Home starts. First, an install the last process died in the middle of is put back. Then
    // Package Safe Mode: a package that was applied just before Folio crashed twice is turned off, so a bad one cannot
    // keep Home from opening. It counts only when the last run really crashed, never for a fold or an unfold. Last, a
    // package whose source has pulled the version on the phone is turned off, its settings kept.
    val recoveryContext = LocalContext.current
    LaunchedEffect(marketSession) {
        var pulled = emptyList<com.mccal.folio.market.InstalledPackage>()
        val interrupted = withContext(Dispatchers.IO) {
            marketSession.recoverInterrupted().also {
                if (SafeMode.takeCrashedLastRun()) marketSession.noteCrash()
                pulled = marketSession.turnOffPulled()
            }
        }
        interrupted?.let { FolioNotice.show(recoveryContext, recoveryContext.getString(R.string.market_install_put_back, it.name)) }
        pulled.forEach { FolioNotice.show(recoveryContext, recoveryContext.getString(R.string.text_1_s_was_pulled_so_it_s_off, it.name)) }
    }
    // Keyd's source, offered once to anyone with the Market open. Apart from recovery above so Home never waits on the network.
    LaunchedEffect(marketSession) {
        if (MarketAccess.isOpen(recoveryContext)) withContext(Dispatchers.IO) { MarketAccess.offerKeydSource(marketSession.sources, marketSession.prefs) }
    }
    DisposableEffect(sheet == "widgets") {
        val active = sheet == "widgets"
        if (active) LiveDiscover.setExternalResultPending(launcherActivity, "main", "widget-picker", true)
        onDispose { if (active) LiveDiscover.setExternalResultPending(launcherActivity, "main", "widget-picker", false) }
    }
    val appsById = remember(state.apps) { state.apps.associateBy { it.id } }
    val folderOwnsInput = overlays.folder != null || drag.source?.folderId != null
    DisposableEffect(folderOwnsInput) {
        if (folderOwnsInput) LiveDiscover.setExternalResultPending(launcherActivity, "main", "folder-panel", true)
        onDispose { if (folderOwnsInput) LiveDiscover.setExternalResultPending(launcherActivity, "main", "folder-panel", false) }
    }
    val haptic = LocalHapticFeedback.current
    homeEdit.onRemove = { target -> if (target is DropTarget.Widget) widgets.remove(target.index) else model.removePlacement(target) }
    // While a Focus limits Home's pages, editing is locked; trying explains why instead. Pages the person hid are not a lock:
    // editing shows them again (FocusPages.revealHidden) so every cell being edited is a real one.
    val focusLock = LocalFocusLock.current
    var lockNotice by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusLock) { if (focusLock != null) homeEdit.stop() }
    // The Page overview: every Home page as a small picture, to add, hide, show and move them. Asked for from the page dots (a second
    // long press, once Home is jiggling), the page counter, or the Home menu.
    var pageOverview by rememberSaveable { mutableStateOf(false) }
    // The real page Home was on when the overview opened, kept on the same page as it moves; Done goes back to it.
    var overviewReal by remember { mutableIntStateOf(0) }
    // Long-press on empty Home starts jiggle mode (iPhone); a second long-press opens the Home options.
    val onEmptyLongPress: (Int) -> Unit = { index ->
        if (focusLock?.mode != null) { haptic.perform(FolioHaptic.Refuse); lockNotice++ }
        else if (homeEdit.active) overlays.emptyCell = index
        else { homeEdit.lastEmptyIndex = index; haptic.perform(FolioHaptic.PickedUp); homeEdit.start() }
    }
    val homePages = state.homePages
    val pendingNewPage = widgets.pendingPlacement?.page == homePages
    val visibleHomePages = homePages + if (drag.active || widgetSession != null || pendingNewPage) 1 else 0
    val screenConfig = androidx.compose.ui.platform.LocalConfiguration.current
    var expandedWorkspace by remember(screenConfig) { mutableStateOf(screenConfig.fitsRegularHomeLayout()) }
    /** Where the jiggle bar's Edit button is, so its menu opens right under it. */
    var editPillBounds by remember { mutableStateOf<androidx.compose.ui.unit.IntRect?>(null) }
    // Where the edit bar's box starts in the window: the strip above it is all the unfolded bar can be lifted into.
    var barBoxTopPx by remember { mutableFloatStateOf(-1f) }
    // The page left of Home is Folio's Today View, Google Discover when chosen and available, or nothing at all.
    // When the Google app refuses to serve Discover (see DiscoverAvailability) the choice shows Today View instead of an error page.
    val discoverContext = androidx.compose.ui.platform.LocalContext.current
    remember { DiscoverAvailability.load(discoverContext) }
    val discoverRefused by DiscoverAvailability.refused.collectAsStateWithLifecycle()
    LaunchedEffect(state.leftPage) { if (state.leftPage == "DISCOVER") DiscoverAvailability.refresh(discoverContext) }
    val todayMode = state.leftPage == "TODAY" || (state.leftPage == "DISCOVER" && discoverRefused)
    val discoverMode = state.leftPage == "DISCOVER" && !discoverRefused
    // Only Discover hosted beside Home reads the recorded Home layer.
    val hostedDiscover = discoverMode && DiscoverBounds.available
    val currentTodayMode by rememberUpdatedState(todayMode)
    val firstHome = if (todayMode || (discoverMode && DiscoverBounds.available)) 1 else 0
    DisposableEffect(discoverMode) {
        // Only Discover mode starts Google's hidden feed window (any other choice closes one that's running).
        if (!discoverMode) LiveDiscover.setExternalResultPending(launcherActivity, "main", "today-view", true)
        onDispose { if (!discoverMode) LiveDiscover.setExternalResultPending(launcherActivity, "main", "today-view", false) }
    }
    // The pager is Home's pages only, on both screens: the library is an overlay now, not a page.
    val homePager = rememberHomePager(firstHome, visibleHomePages, savedPage)
    val pageCount = homePager.pageCount
    val nativePager = homePager.native
    val pager = homePager.pager
    // The App Library is showing: the overlay is open, on either screen.
    val libraryShown = libraryOpen
    // Opens the overview, unless a Focus is limiting the pages (turn it off first, like every other edit).
    val openPageOverview: () -> Unit = {
        if (focusLock?.mode != null) { haptic.perform(FolioHaptic.Refuse); lockNotice++ }
        else {
            val shown = focusLock?.shown ?: List(homePages) { it }
            overviewReal = shown.getOrNull(pager.currentPage.coerceIn(0, maxOf(0, shown.size - 1))) ?: 0
            homeEdit.stop(); overlays.emptyCell = null; pageOverview = true
        }
    }
    // Editing shows the pages the person hid and ending it hides them again, so the pages Home draws change with it: the page Home was
    // on, and the ones remembered, follow it, and the pager lands on it once it has its new count.
    var revealJump by remember { mutableStateOf<Int?>(null) }
    homeEdit.around = { change ->
        val before = FocusPages.shown(model.state.value)
        val onPage = pager.currentPage
        change()
        val after = FocusPages.shown(model.state.value)
        if (before != after) {
            fun follow(index: Int) = if (index < 0) index else HomePages.followShownIndex(index, before, null, after)
            savedPage = follow(savedPage); lastHomePage = follow(lastHomePage)
            homeMemory = HomePageMemory(follow(homeMemory.cover), follow(homeMemory.inner))
            // Past the last Home page is the temporary page a drop opens, which stays past the end however
            // many pages show before it (the Library is an overlay now, not a page, on either screen).
            revealJump = if (onPage >= before.size) after.size else follow(onPage)
        }
    }
    LaunchedEffect(revealJump) { revealJump?.let { pager.scrollToPage(it); revealJump = null } }
    DisposableEffect(Unit) { onDispose { FocusPages.revealHidden = false } }
    // firstHome can change after launch (the Google app's answer about Discover, or the Left of Home choice): keep the same logical page.
    val previousFirstHome = remember { intArrayOf(firstHome) }
    LaunchedEffect(firstHome) {
        val before = previousFirstHome[0]
        previousFirstHome[0] = firstHome
        if (before != firstHome) nativePager.scrollToPage(nativePageAfterFirstHomeChange(nativePager.currentPage, before, firstHome, nativePager.pageCount))
    }
    LaunchedEffect(pager) {
        var swiping = false
        try { snapshotFlow { pager.state.isScrollInProgress }.collect { now ->
            if (now && !swiping) { PerfLog.begin(PerfScenario.HOME_SWIPE); swiping = true }
            else if (!now && swiping) { PerfLog.end(PerfScenario.HOME_SWIPE); swiping = false }
        } } finally { if (swiping) PerfLog.end(PerfScenario.HOME_SWIPE) }
    }
    // Moving an icon, for the Performance log: from the first move of a carried app until its landing has finished, so the
    // carry, the others making room, a folder plate and the landing all count. The same window with the motion pass off,
    // so old and new compare like for like.
    LaunchedEffect(drag) {
        var moving = false
        try { snapshotFlow { (drag.active && drag.moved && drag.source?.appId != null) || drag.landing.flyingId != null }.collect { now ->
            if (now && !moving) { PerfLog.begin(PerfScenario.ICON_MOVE); moving = true }
            else if (!now && moving) { PerfLog.end(PerfScenario.ICON_MOVE); moving = false }
        } } finally { if (moving) PerfLog.end(PerfScenario.ICON_MOVE) }
    }
    fun leaveTemporaryWidgetPage() {
        val persistedPages = model.state.value.homePages
        if (pager.currentPage >= persistedPages)
            pager.requestScrollToPage((persistedPages - 1).coerceAtLeast(0))
    }
    var priorPendingPlacement by remember { mutableStateOf<WidgetPlacement?>(null) }
    LaunchedEffect(widgets.pendingPlacement, state.layout) {
        val pending = widgets.pendingPlacement
        if (pending != null) priorPendingPlacement = pending
        else priorPendingPlacement?.let { prior ->
            if (model.placement(prior.slot) == null && prior.page >= homePages) leaveTemporaryWidgetPage()
            priorPendingPlacement = null
        }
    }
    val pageGestures = remember(nativePager) { PageGestureLimits(nativePager) }
    SideEffect { pageGestures.editing = drag.active || widgetSession != null || resize.active; LiveDiscover.allowNativeOpen = pager.currentPage == 0 && !drag.active && widgetSession == null && !resize.active }
    // The pager's own turns — a release the gesture layer does not own, a tap on a page dot, the
    // library's walk in and out — land on the one measured page spring, the same spring a release
    // settles on (PagerFeel.PageSpring, 27.b.8.6.2): the Duo makes no distinction either.
    val pageFling = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(nativePager, pagerSnapDistance = pageGestures,
        snapAnimationSpec = FolioMotion.spring(PagerFeel.PageSpring))
    // Page Effects, resolved once here so nothing about the feature is consulted where it doesn't apply (REL-4a):
    // NONE adds no layer, no pager read and no per-frame work at all. Gated until 0.6.8, off with Reduce Motion
    // (DYN-11, A11Y-14), and off while an icon or widget is being moved, because a drop lands by coordinates and a
    // layer transform would move the coordinates under the finger.
    val pageEffectsOpen = rememberGateOpen(FeatureGate.PAGE_EFFECTS)
    val pageEffect = if (pageEffectsOpen && !LocalReduceMotion.current && !drag.active && !resize.active && widgetSession == null)
        state.pageEffectSpec() else PageEffect.NONE.spec
    var nativeMotion by remember { mutableStateOf(false) }
    DisposableEffect(nativePager) {
        val callback: (Float) -> Unit = { progress ->
            val scrolling = nativePager.isScrollInProgress
            if (DuoMotionTrace.enabled) DuoMotionTrace.event("native_callback_received",
                "progress=$progress scrolling=$scrolling nativeMotion=$nativeMotion current=${nativePager.currentPage} offset=${nativePager.currentPageOffsetFraction}")
            if (!scrolling || nativeMotion) {
                val priorNativeMotion = nativeMotion
                nativeMotion = progress > 0f && progress < 1f
                val position = 1f - progress
                val page = position.roundToInt()
                if (DuoMotionTrace.enabled) DuoMotionTrace.event("native_callback_accepted",
                    "progress=$progress nativeMotion=$priorNativeMotion->$nativeMotion requestPage=$page requestOffset=${position - page}")
                nativePager.requestScrollToPage(page, position - page)
            } else if (DuoMotionTrace.enabled) DuoMotionTrace.event("native_callback_rejected",
                "progress=$progress reason=compose_scrolling nativeMotion=$nativeMotion")
        }
        LiveDiscover.onNativeProgress = callback
        onDispose { if (LiveDiscover.onNativeProgress === callback) LiveDiscover.onNativeProgress = null }
    }
    LaunchedEffect(nativePager) {
        snapshotFlow { Triple((1f - nativePager.currentPage - nativePager.currentPageOffsetFraction).coerceIn(0f, 1f), nativePager.isScrollInProgress, nativeMotion) to (nativePager.targetPage < firstHome) }
            .collect { (motion, towardFeed) ->
                val (progress, scrolling, native) = motion
                if (firstHome > 0 && !currentTodayMode) {
                    if (DuoMotionTrace.enabled) DuoMotionTrace.event("pager_observer",
                        "progress=$progress scrolling=$scrolling nativeMotion=$native towardFeed=$towardFeed")
                    if (scrolling) {
                        if (nativeMotion && DuoMotionTrace.enabled) DuoMotionTrace.event("native_owner_cleared",
                            "reason=compose_scrolling progress=$progress")
                        nativeMotion = false
                        LiveDiscover.page(progress, true, towardFeed)
                    } else if (!native) LiveDiscover.page(progress, false)
                }
            }
    }
    val scope = rememberCoroutineScope()
    DisposableEffect(pager) {
        val callback = { scope.launch { pager.animateScrollToPage(0) }; Unit }
        LiveDiscover.onHomeRequest = callback
        onDispose { if (LiveDiscover.onHomeRequest === callback) LiveDiscover.onHomeRequest = null }
    }
    var previousHomePages by remember { mutableIntStateOf(homePages) }
    var previousEditRevision by remember { mutableIntStateOf(state.editRevision) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Folding or unfolding is a change of screen. A split screen only shrinks the window, so it never counts as one.
    val inSplitScreen = launcherActivity.isInMultiWindowMode
    val windowScreen = screenFor(screenConfig.fitsRegularHomeLayout())
    val screenHolder = remember { arrayOf(windowScreen) }
    if (!inSplitScreen) screenHolder[0] = windowScreen
    val homeScreen = screenHolder[0]
    val recordScreen by rememberUpdatedState(homeScreen)
    val recordSplit by rememberUpdatedState(inSplitScreen)
    LaunchedEffect(pager, homePages) {
        snapshotFlow { pager.settledPage to drag.active }.distinctUntilChanged().collect { (page, moving) ->
            if (!moving) {
                // The slot is a resting place too, but never the page Home reopens on.
                savedPage = page.coerceAtMost(homePages - 1)
                if (page in 0 until homePages) {
                    lastHomePage = page
                    if (!recordSplit) homeMemory = homeMemory.with(recordScreen, page)
                }
            }
        }
    }
    // Back on a screen used before, Home shows the page that screen was on, not the page the other one was on. A screen not
    // used yet keeps the page it is on, the App Library stays open, and nothing moves under an icon or widget being carried.
    val screenBefore = remember { arrayOf(homeScreen) }
    LaunchedEffect(homeScreen) {
        val before = screenBefore[0]
        screenBefore[0] = homeScreen
        if (before == homeScreen || drag.active || widgetSession != null || resize.active) return@LaunchedEffect
        pageAfterScreenChange(pager.settledPage, homePages, homeMemory.page(homeScreen))?.let { pager.scrollToPage(it) }
    }
    // A bug report says where Home is (screen, page, hidden pages, what each screen rested on, Focus). Read only when a report is made.
    val homeStatusNow = rememberUpdatedState<() -> HomeStateInfo?> {
        val real = model.state.value
        HomeStateInfo(homeScreen, pager.currentPage, FocusPages.shown(real).size, real.layout.pageCount, real.hiddenPages,
            homeMemory.cover.takeIf { it >= 0 }, homeMemory.inner.takeIf { it >= 0 },
            focusOn = real.activeFocus != null, focusLimitsPages = FocusPages.lockingFocus(real) != null, profile = real.profile().name.lowercase())
    }
    DisposableEffect(Unit) { Diagnostics.homeStatus = { homeStatusNow.value() }; onDispose { Diagnostics.homeStatus = null } }
    LaunchedEffect(homePages, state.editRevision) {
        if (homePages != previousHomePages && !drag.active) {
            // Pin edits in the library keep the library open (it is the overlay on both screens); a completed
            // drop stays on home, and only an out-of-range page is pulled back. While the library is open
            // its seat is the pager's own page, so the pager is re-seated on the (possibly new) library
            // page instead of being pulled home from under it (27.b.8.6.2).
            if (state.editRevision == previousEditRevision) {
                if (pager.currentPage >= pageCount) pager.scrollToPage(if (libraryOpen) homePages else homePages - 1)
                else if (libraryOpen && pager.currentPage != homePages) pager.scrollToPage(homePages)
            } else if (pager.currentPage >= homePages && !libraryOpen) pager.scrollToPage(homePages - 1)
        }
        previousHomePages = homePages
        previousEditRevision = state.editRevision
    }
    // The library folds when the pager settles off its page (27.b.8.6.3): Back no longer closes
    // it, so the page swipe back is the way out, and settling on a Home page is what puts the
    // overlay away — after which the search is left behind below, as it always was. A carry is
    // exempt while it is active: it walks the pager to the last Home page itself and, for a
    // category carry, keeps the library standing over the drag until the app lands.
    LaunchedEffect(pager.settledPage, libraryOpen) {
        if (libraryOpen && !drag.active && pager.settledPage != homePages) libraryOpen = false
        else if (pager.settledPage != homePages && !libraryOpen) focus.clearFocus()
    }
    // Paging away from the App Library, closing its overlay, or the Home button taking you back, leaves its
    // search behind like iOS does.
    LaunchedEffect(pager.settledPage, visibleHomePages, libraryOpen) {
        if (!libraryOpen && pager.settledPage != visibleHomePages) { libraryPlace.clear(); if (libraryQuery.isNotEmpty()) libraryQuery = "" }
    }
    LaunchedEffect(pager.settledPage, visibleHomePages, libraryOpen) {
        if (pager.settledPage !in 0 until visibleHomePages || libraryOpen) homeEdit.stop()
    }
    LaunchedEffect(state.verticalStatus) { onStatusMode(state.verticalStatus) }
    LaunchedEffect(homeRequests) { if (homeRequests > 0) {
        // An app can pause Home after the destination is visible but before its settle completes.
        // A Focus with its own Home page brings Home back there, like iOS Focus pages.
        val active = state.focusModes.firstOrNull { it.id == state.activeFocus }
        val focusPage = focusLock?.let { FocusPages.openPage(active, it.realPages, it.shown) } ?: FocusModes.homePage(active, homePages)
        // Something open on Home (a sheet, a menu, a folder, edit mode, the library overlay) is closed by this press and nothing more.
        val somethingOpen = sheet.isNotEmpty() || homeEdit.active || widgetSession != null || resize.active || picker.packageName != null || overlays.anyOpen || pageOverview || libraryOpen
        val page = homePressPage(homeFromFront, somethingOpen, focusPage, pager.currentPage, homePages, lastHomePage)
        drag.clear(); widgetSession = null; resize.stop(); sheet = ""; picker.packageName = null; pageOverview = false; libraryOpen = false
        picker.exactTarget = false; widgetPlacementMessage = null; overlays.closeAll(); homeEdit.stop()
        focus.clearFocus(); keyboard?.hide()
        pager.animateScrollToPage(page)
    } }
    // Given half of a split screen, show a Home page (one cover-sized page beside the app) rather than where Folio was left.
    val splitScreen = inSplitScreen
    LaunchedEffect(splitScreen) { splitViewHomePage(splitScreen, pager.currentPage, homePages, lastHomePage)?.let { pager.scrollToPage(it) } }
    // Turning on a Focus with a Home page goes straight there.
    LaunchedEffect(state.activeFocus) {
        val active = state.focusModes.firstOrNull { it.id == state.activeFocus }
        (focusLock?.let { FocusPages.openPage(active, it.realPages, it.shown) } ?: FocusModes.homePage(active, homePages))?.let { pager.animateScrollToPage(it) }
    }
    LaunchedEffect(settingsRequests) { if (launcherActivity.settingsRequestsSeen.take(settingsRequests)) {
        drag.clear(); widgetSession = null; resize.stop(); overlays.menu = null; homeEdit.stop()
        if (SoftwareUpdate.openRequested) { SoftwareUpdate.openRequested = false; customizationPage = CustomizationPage.SOFTWARE_UPDATE }
        val linked = SettingsLink.page?.also { customizationPage = it; SettingsLink.page = null }
        sheet = if (MarketLink.pending != null || MarketImport.pending != null) "market"
            else sheetForAppIcon(linked, customizationPage, MarketAccess.isOpen(launcherActivity))
    } }
    // An opened .foliopkg waits in MarketImport.pending until it's installed or cancelled (MarketScreen). Leaving the
    // Market is cancelling it, so it can't come back the next time Settings opens. Only a move away from the Market
    // counts: on a cold start the import itself is what opens Folio, and the first sheet value must not clear it.
    var sheetBefore by remember { mutableStateOf(sheet) }
    LaunchedEffect(sheet) {
        if (sheetBefore == "market" && sheet != "market") MarketImport.pending = null
        sheetBefore = sheet
    }
    // Saved layout damaged, or apps failed to load: say so instead of quietly showing an empty Home.
    var problemDismissed by rememberSaveable(state.error) { mutableStateOf(false) }
    state.error?.takeIf { !problemDismissed && sheet.isEmpty() }?.let {
        if (model.layoutDamaged) DamagedLayoutDialog(newerFolio = model.layoutFromNewerFolio,
            onRestore = { SettingsLink.page = CustomizationPage.BACKUP; customizationPage = CustomizationPage.BACKUP; sheet = "settings" },
            onNotNow = { problemDismissed = true }, onStartFresh = { model.resetDamagedLayout() })
        else AlertDialog(onDismissRequest = { problemDismissed = true },
            title = { Text(stringResource(R.string.apps_couldn_t_be_loaded)) },
            text = { Text(stringResource(R.string.apps_could_not_be_loaded)) },
            confirmButton = { TextButton(onClick = { problemDismissed = true; model.refresh() }) { Text(stringResource(R.string.try_again)) } },
            dismissButton = { TextButton(onClick = { problemDismissed = true }) { Text(stringResource(R.string.not_now)) } })
    }
    // The wallpaper copy (SystemWallpaperCopy.kt) needs All files access; without it the glass quietly has no
    // wallpaper to bend, and nothing anywhere said so. Say it once per process, only while Home itself is up (not
    // over a sheet), and offer the system's own screen for it: granting it there is picked up
    // on resume by rememberWallpaperAccess, so the prompt never has to come back.
    val copyAccess = rememberWallpaperAccess()
    var copyPromptDone by remember { mutableStateOf(false) }
    if (!copyAccess && !copyPromptDone && sheet.isEmpty() && (state.error == null || problemDismissed)) {
        AlertDialog(onDismissRequest = { copyPromptDone = true },
            title = { Text(stringResource(R.string.wallpaper_copy)) },
            text = { Text(stringResource(R.string.wallpaper_copy_prompt)) },
            confirmButton = { TextButton(onClick = { copyPromptDone = true
                runCatching { launcherActivity.startActivity(wallpaperAccessIntent(launcherActivity)) } }) { Text(stringResource(R.string.wallpaper_copy_open_settings)) } },
            dismissButton = { TextButton(onClick = { copyPromptDone = true }) { Text(stringResource(R.string.not_now)) } })
    }
    // Home keeps the message under its grid after Not Now. A tap on it tries again; a damaged layout is something
    // trying again can't mend, so there it brings back the choices above.
    val onProblem = { if (model.layoutDamaged) problemDismissed = false else model.refresh() }
    LaunchedEffect(searchRequests) { if (searchRequests > 0) { drag.clear(); widgetSession = null; resize.stop(); sheet = ""; picker.packageName = null; picker.exactTarget = false; overlays.menu = null
        if (!state.googleSearch || !onGoogleSearch(null)) {
            // The library is a page of the pager: opening it turns the pager to its page,
            // on the pager's own spring, like any other way in (27.b.8.6.2).
            libraryOpen = true; librarySearchFocusRequests.intValue++
            pager.animateScrollToPage(homePages)
        }
    } }
    val widgetPickerBack = {
        if (widgetSession != null) {
            leaveTemporaryWidgetPage(); widgetSession = null; widgetPlacementMessage = null
        } else {
            sheet = ""; picker.packageName = null; picker.exactTarget = false; widgetPlacementMessage = null
        }
    }
    BackHandler(enabled = sheet == "widgets") { widgetPickerBack() }
    // Off while Spotlight or a top panel is open, so Back always closes those first, whatever order the handlers registered in.
    // A pull into the library's slot is under way: derived, so the flag flips once when the pull
    // starts and once when it ends instead of recomposing Home on every position frame. The gate
    // keeps a drag session's temporary page — which also sits one past the last Home page — from
    // reading as a pull.
    val libraryPulling by remember(homePages) {
        derivedStateOf {
            !libraryOpen && !drag.active && widgetSession == null && widgets.pendingPlacement?.page != homePages &&
                PagerFeel.guardedEntryProgress(pager.position, homePages - 1) > 0f
        }
    }
    // The entry's progress, read where motion belongs — inside a graphics layer's draw block, the
    // way the dock reads the pager when it steps aside for Today — never in composition. It is the
    // pager's own travel from the last Home page toward the slot (2.3.7) and nothing else: the drag,
    // the settle onto the slot, a programmatic turn to the page and the walk back all read by the
    // one measure, so the library's coming and going are the pager's page turn itself, on the
    // pager's own spring (27.b.8.6.2 — the overlay's separate settling spring is gone). The gates
    // keep a drag session and a widget placement — whose temporary page also sits one past the
    // last Home page — from reading as the library's entry. The progress drives only travel, never
    // an effect's radius: the ground's blur keeps its one constant strength (27.b.6.9.2 fed the
    // blur a moving value and would not run on device; every other backdrop here works from
    // constant recipes). The run the callers pass measured the old rubber-band pull and measures
    // nothing now. The share is the guarded one (PagerFeel.ENTRY_GUARD, 27.b.8.6.3): a settle that
    // lands a breath past the last Home page is not an entry, so the ground never flashes over an
    // ordinary page turn on the unfolded screen, where a breath of share already puts the ground's
    // edge mid-window.
    val entryProgressNow: (Float) -> Float = { _ ->
        if (!drag.active && widgetSession == null && widgets.pendingPlacement?.page != homePages)
            PagerFeel.guardedEntryProgress(pager.position, homePages - 1) else 0f
    }
    // Every posture (27.b.8.6.6; the unfolded screen only in 27.b.8.6.5; the whole
    // window since 27.b.8.6.7, whose ground is a frost tint and blurs nothing):
    // everything of Home under the library — the wallpaper copy, the pages, the page
    // strip, the dock — blurs itself, live, at the ground's own settled strength (the
    // panel blur over 13.5 dp since 27.b.8.7.7: the 20 dp it was drawn at first measured
    // about half again the Duo's own frost, a sigma near 10 dp against its 6.5–7 — rim
    // spec 10.1), rising with
    // the entry exactly as the ground's tint and alpha rise over the body. A layer blurring its own
    // rendering is the one live blur there is; blurring a neighbour takes a recording,
    // and the recording is what made the page beside the library a sample that could
    // step larger as it took the live page's place — and its blur gave out within a
    // kernel's width of the recorded layer's left edge, where the cover's and the
    // upright screen's left rim stayed sharp under the library and the recorded field
    // met the live page at a visible step. Read in the draw phase by the layers that
    // take it, never in composition; zero whenever the pager is not travelling into the
    // library's page, so Home at rest is untouched, and null (the parameter is simply
    // not handed over) on a runtime without render effects, where the ground still
    // covers the whole window with its plain dim as before.
    val liveBlurDensity = LocalDensity.current
    // The gate narrows to the travel itself (27.b.8.7.33, the pager survey's loose end): the
    // four layers used to keep the full settled radius for as long as the library stood, so
    // through the whole scroll the window's field was struck again on every frame the layers
    // redrew — though once the pager seats on the library's page the frost plate covers the
    // whole window at its full alpha and nothing under it can be seen at all. Seated, the
    // radius is nothing; the walk back reopens it the moment the pager stirs, so the layers
    // take the blur up again exactly as the plate's own cover lifts, and the boundary
    // cannot show.
    // The seat's reading is struck again in 27.b.8.7.40 (optimisation pass nine): of
    // 27.b.8.7.39's three terms, two still read the pager's bookkeeping — the share spent
    // at .99, and the settled page standing at the slot — and a browsing scroll broke
    // both. A flick's drift holds the share a breath under spent for seconds at a time,
    // so the first term alone kept the gate open; and the settled page is a landing
    // record, struck only when a turn lands, so a scroll that moves only the list never
    // strikes it again and whatever the last landing left stands for the whole scroll.
    // On the upright and cover screens the gate stood open through the scroll as before,
    // and flickered at its edge besides — each opening striking the two window-sized
    // layers' blur at its full price, and the price itself rising the longer the strikes
    // ran together. The gate reads the travel itself now, off the one state the entry's
    // own driver publishes: the pager's scroll in progress, struck by the pager's scroll
    // machinery — the machinery whose turns the entry's share is read from — when a turn
    // begins, and struck once when the turn ends, holding through a catch, a reversal
    // and a pull held still alike, since none of those ends the turn. No position is
    // recomputed at the read and no landing is consulted: the share still sets the
    // radius's size, never its gate, and the moment a turn ends the radius is nothing,
    // however the library came to stand.
    val libraryLiveBlurRadius: () -> Float = {
        if (isRenderEffectSupported()) {
            val entry = entryProgressNow(0f)
            if (entry > 0f && pager.state.isScrollInProgress) with(liveBlurDensity) { (state.panelBlur * 13.5f * entry).dp.toPx() } else 0f
        } else 0f
    }
    val libraryLiveBlur: (() -> Float)? =
        if (isRenderEffectSupported()) libraryLiveBlurRadius else null
    // The widget page's frost (27.b.8.11.14): how far the pager stands turned toward the
    // widget page, read in the draw phase by the blurred copy in HomeBackground. The
    // folded stands only — unfolded, the page stands in the spread beside Home and the
    // ground stays sharp — and only where the page is the pager's own left page. The
    // word is a share of the one turn, so the frost rises with the swipe and stands full
    // on the page, over the column's scroll too, which never moves the pager.
    val todayBlurAlpha: () -> Float = {
        if (todayMode && firstHome > 0 && !expandedWorkspace)
            (firstHome - (nativePager.currentPage + nativePager.currentPageOffsetFraction)).coerceIn(0f, 1f)
        else 0f
    }
    val todayBlur: (() -> Float)? =
        if (isRenderEffectSupported()) todayBlurAlpha else null
    // Back never closes the App Library (27.b.8.6.3, Yeonwoo's call): the library is a page of the
    // pager, and the way back is the page swipe that brought it in — the edge-swipe Back that used to
    // close it (a predictive-back handler of its own until this build) is gone, share state and all.
    // The handler below still hears Back while the library stands and simply drops the search's
    // focus, the way a tap on the ground does, so the press is spent there and cannot walk the
    // pager home underneath the open library either.
    // 27.b.8.6.4: the handler's last branch used to walk the pager back to the first page — a
    // Home shortcut of its own, not a library close, but it was the branch Back fell through to
    // whenever the library stood without its open flag set: the pulling window of a drag entry
    // (the flag is only set on the release that lands there), when the branches above all pass.
    // The press then still closed the library — to the first page, not the page before it, the
    // giveaway on device — and the settle fold below finished the close. The shortcut is
    // deleted outright (Yeonwoo's call): Back at the root now only ever drops the focus, and
    // nothing in this handler scrolls the pager at all.
    // The folder stands in the activity's stack since 27.b.8.10.0, in this same window: its own
    // predictive-back registration closes it first, and this root handler stands down while a
    // folder is open, so the press is never spent twice — in the folder's own window it was the
    // Dialog's dispatcher that kept the two apart.
    BackHandler(enabled = sheet.isEmpty() && overlays.folder == null && !launcherActivity.spotlightVisible.value && launcherActivity.topPanel.value == null) { if (resize.active) resize.stop() else if (drag.active) {
        // Cancelling a carry out of the library goes back to the library: the overlay reopens (or simply
        // stays, if the app never moved and it never closed), and the pager turns back to the library's
        // own page — the seat it was pulled from — on the pager's own spring (27.b.8.6.2).
        val fromLibrary = drag.source?.target is DropTarget.Library
        val destination = if (fromLibrary) homePages else drag.originPage.coerceAtMost(homePages - 1)
        drag.clear(); if (fromLibrary) libraryOpen = true
        scope.launch { if (fromLibrary) pager.animateScrollToPage(destination) else pager.scrollToPage(destination) }
    } else if (overlays.menu != null) overlays.menu = null else if (homeEdit.active) homeEdit.stop()
        else if (libraryOpen) { focus.clearFocus() }
        // Previewing (Folio isn't the Home app yet): Back on the first page leaves, like any other app.
        else if (!isDefaultHome && pager.currentPage == 0) launcherActivity.moveTaskToBack(true)
        else { focus.clearFocus() } }
    val openDiscover = { if (firstHome > 0) scope.launch { pager.animateScrollToPage(-1) } else if (discoverMode) onDiscover(); Unit }
    // Opening the library turns the pager to its page, on the pager's own spring, as a pull does.
    val openLibrary = { libraryOpen = true; scope.launch { pager.animateScrollToPage(homePages) }; Unit }
    // The page controls under Home (and the Preview bar before Folio is the Home app), measured: the old guess
    // of 44dp, 88dp with the Preview bar, left the App Library's panel under the Preview bar sideways.
    // Declared here, above the pages, so Today View can stop its last widget above them too.
    var bottomControlsHeight by remember { mutableStateOf(0.dp) }
    // A Today page spans the whole pager now that the rail floats, so it takes the bar's lane as an argument
    // (the dockWidth + 28 the App Library keeps) and stops its column at it; beside Home it keeps the full pane.
    val todayContent: @Composable (Dp, Dp, Modifier) -> Unit = { railLane, topStart, pageModifier ->
        TodayView(state, widgets, pageModifier,
            onAddWidget = { picker.toToday = true; picker.anyApp(); sheet = "widgets" },
            onRemove = model::removeTodayWidget, onMove = model::moveTodayWidget,
            bottomPadding = todayBottomPadding(isDefaultHome, bottomControlsHeight.value).dp,
            topPadding = topStart,
            railLane = railLane)
    }
    // Unfolded, the widget page stands as the leftmost page like it does upright (27.b.8.11.9): the stored
    // todayUnfolded word is no longer read here, so a page saved as BESIDE or OFF stands as a page too.
    val leftPageContent: @Composable (Dp, Dp, Modifier) -> Unit = { railLane, topStart, pageModifier ->
        when {
            !todayMode -> DiscoverContent(pageModifier.padding(start = FolioSpace.LARGE.dp, top = FolioSpace.LARGE.dp, bottom = FolioSpace.LARGE.dp))
            else -> todayContent(railLane, topStart, pageModifier)
        }
    }

    val dragWindowPage = if (expandedWorkspace && (drag.active || widgetSession != null)) pager.settledPage else pager.currentPage
    val eligibleDragPages = remember(expandedWorkspace, dragWindowPage, visibleHomePages) {
        if (expandedWorkspace && dragWindowPage in 0 until visibleHomePages) {
            setOfNotNull((dragWindowPage - 1).takeIf { it >= -1 }, dragWindowPage)
        } else setOf(dragWindowPage)
    }
    val rawTarget = if (drag.active) drag.destination(drag.pointer, eligibleDragPages)?.target else null
    val target = if (rawTarget is DropTarget.Home && drag.source?.target is DropTarget.Widget) {
        val slot = (drag.source!!.target as DropTarget.Widget).index
        model.placement(slot)?.let {
            DropTarget.Home(adjustedWidgetDropIndex(rawTarget.index, it, drag.source!!.bounds, drag.origin))
        } ?: rawTarget
    } else rawTarget
    val blockedDock = drag.moved && target is DropTarget.Dock &&
        if (drag.source?.folderId != null) state.dock.none { it == null }
        else drag.source?.appId?.let { !canPlaceInDock(state.layout, it, model.dockCapacity) } == true
    val insertionTarget = target.takeIf { drag.moved && !blockedDock }
    LaunchedEffect(drag.active, drag.moved) {
        val source = drag.source
        val id = source?.appId
        if (focusLock != null && drag.active && drag.moved) { drag.clear(); overlays.menu = null; lockNotice++; return@LaunchedEffect }
        if (drag.active && drag.moved && id != null && overlays.menu == id) { overlays.menu = null; homeEdit.start() }
        // Dragging out of the App Library heads to Home only once the app actually moves (holding just shows the menu).
        // (An app carried out of an open folder has a Library target too, but it is already on Home: it must not move the page.)
        // The overlay closes over the Home pages already underneath it, on either screen, so there is no
        // page to turn to and the gap is smaller than the turn ever was.
        // A carry out of an open category (LIBRARY_CATEGORY_SCOPE) is the one exception: its folder is a
        // Dialog hosted by the overlay, so the overlay must not close here — it fades instead and only
        // closes when the carry lands (see the overlay's own block below). Every other library source
        // closes it, the overlay's own tiles included: they register under LIBRARY_OVERLAY_SCOPE, so a
        // condition that only let an unscoped source through left the overlay standing over the drag.
        if (drag.active && drag.moved && source?.target is DropTarget.Library && source.folderId == null) {
            if (source.scope != LIBRARY_CATEGORY_SCOPE) {
                withFrameNanos { }
                libraryOpen = false
            }
            // The carry's targets register against the page under the library — the last Home page —
            // but the pager is seated on the slot one past it, so walk it back before the targets
            // are read, or every Home region filters out of the drag and nothing can be dropped.
            if (pager.currentPage > homePages - 1) pager.scrollToPage(homePages - 1)
        }
    }
    // The App Library's menu, on iOS's arbitration: the hold picked the app up in onStart without a
    // menu, and the menu only follows if the finger is still in place after a further still hold —
    // moving first makes it a drag (the effect above then closes the library), and the menu never
    // interrupts one. A carry out of an open category is excluded: that window runs its own hold.
    LaunchedEffect(drag.active, drag.moved, drag.source) {
        val source = drag.source
        if (drag.active && !drag.moved && !homeEdit.active && overlays.menu == null &&
            source?.target is DropTarget.Library && source.folderId == null && source.scope != LIBRARY_CATEGORY_SCOPE &&
            source.appId != null) {
            delay(LIBRARY_MENU_HOLD_MS)
            if (drag.active && !drag.moved && overlays.menu == null) source?.let { src ->
                // The menu lifts the app's icon where it stands, from IconBounds — a map only Home's
                // tiles record in, so a library app was lifted at its Home tile's place, or at the
                // map's fallback near the top of the screen when it has no Home tile. The source is
                // the tile the finger is on: record its bounds, shifted from Home's root coordinates
                // into the window coordinates the map keeps (FolderOrRoom's shift above, reversed).
                src.appId?.let { IconBounds.update(it, src.bounds.translate(drag.landing.rootInWindow).toAndroidBounds()) }
                overlays.menu = src.appId
            }
        }
    }
    // A light tick each time the dragged item snaps to a new spot.
    LaunchedEffect(insertionTarget) { if (insertionTarget != null && drag.moved) haptic.perform(FolioHaptic.Step) }
    // A full dock turns an app away out loud: a refusal tick, and the dock shakes its head. Reduce Motion keeps the tick.
    val dockShake = remember { Animatable(0f) }
    val dockReduceMotion = LocalReduceMotion.current
    LaunchedEffect(blockedDock) {
        if (!blockedDock) return@LaunchedEffect
        haptic.perform(FolioHaptic.Refuse)
        if (!dockReduceMotion) listOf(-8f, 8f, -5f, 5f, 0f).forEach { dockShake.animateTo(it, tween(55)) }
    }
    val widgetRawTarget = widgetSession?.let { session -> drag.regions.values.firstOrNull {
        it.target is DropTarget.Home && it.page in eligibleDragPages && it.bounds.contains(session.pointer)
    }?.target as? DropTarget.Home }
    // More rows: automatic placement uses the rows every page shows; a page already drawn taller (apps placed lower
    // on the other screen) also takes drops in those rows.
    // The screen class from the current window metrics, recomputed on every configuration change (folding, unfolding
    // and rotating), so the rows follow the screen Home is on (#13).
    val windowConfig = androidx.compose.ui.platform.LocalConfiguration.current
    val currentScreen = remember(windowConfig, launcherActivity) {
        val bounds = androidx.window.layout.WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(launcherActivity).bounds
        val d = launcherActivity.resources.displayMetrics.density
        layoutScreenFor(bounds.width() / d, bounds.height() / d, windowConfig.classScale)
    }
    val homeAppRows = state.homeAppRowsFor(currentScreen)
    val visibleRows = visibleHomeRows(homeAppRows)
    fun pageRows(page: Int) = shownHomeRows(homeAppRows, state.layout.slotsForPage(page), state.widgetPlacements.filter { it.page == page })
    fun draftAt(index: Int, span: WidgetSpan, slot: Int) = widgetCandidate(state.layout, slot, index, span.width, span.height, pageRows(homeCellPage(index)))
    val widgetDraft = widgetSession?.let { session -> session.candidate ?: widgetRawTarget?.let { cell ->
        draftAt(session.targetIndex ?: cell.index, session.span, session.slot)
    } ?: session.targetIndex?.let { draftAt(it, session.span, session.slot) } }
    val dropHomePage = if (libraryShown)
        lastHomePage.coerceIn(0, homePages - 1) else pager.currentPage.coerceIn(0, homePages)
    // Dropping one app onto another creates a folder with both (like iOS/Android), not a reorder - a drag out of
    // a folder is unaffected, that already goes through removeAppFromFolder in finishDrag regardless of target.
    fun folderMergeTarget(sourceAppId: String?, index: Int): String? {
        // A folder being carried never becomes part of another one (folders do not nest), so it falls through to a move.
        if (!folderEditing || sourceAppId == null || isFolderId(sourceAppId) || drag.source?.folderId != null) return null
        val occupant = state.layout.slotAt(index) ?: return null
        return occupant.takeIf { it != sourceAppId && state.layout.folder(it) == null }
    }
    // An app held over a folder's cell goes into the folder. The cell has to stay put while it is held there: the live
    // preview below would otherwise slide the folder out from under the finger, the folder's own drop target would move
    // with it, and the release would land on the empty cell as a swap instead of a drop into the folder.
    fun folderDropTarget(sourceAppId: String?, index: Int): String? {
        if (sourceAppId == null || isFolderId(sourceAppId)) return null
        val occupant = state.layout.slotAt(index) ?: return null
        return occupant.takeIf { state.layout.folder(it) != null && drag.source?.folderId != it }
    }
    // Folder or make room (FolderOrRoom), with the motion pass and folders on drop: only the middle of an app, held, makes a
    // folder; its edge or a gap, held a moment, makes room; passing over an app does nothing. Without the pass, any app under
    // the finger means a folder, as before.
    val folderOrRoom = FolioMotion.v2 && folderEditing
    val heldCenter = if (!folderOrRoom || !drag.active || !drag.moved) null
        else if (drag.landing.lifted) drag.landing.heldAt(drag.pointer - drag.rootOrigin) + Offset(drag.landing.size / 2f, drag.landing.size / 2f)
        else drag.pointer - drag.rootOrigin
    val hoverIndex = (insertionTarget as? DropTarget.Home)?.index
    val hoverApp = if (folderOrRoom && hoverIndex != null) folderMergeTarget(drag.source?.appId, hoverIndex) else null
    val heldOverMiddle = hoverApp != null && FolderOrRoom.inMiddle(heldCenter, IconBounds.of(hoverApp)?.let {
        androidx.compose.ui.geometry.Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()).translate(-drag.landing.rootInWindow)
    })
    val middleIndex = hoverIndex.takeIf { heldOverMiddle }
    var armedMerge by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(middleIndex, folderOrRoom) {
        armedMerge = null
        if (folderOrRoom && middleIndex != null) { delay(FolderOrRoom.FOLDER_WAIT_MS); armedMerge = middleIndex }
    }
    var roomTarget by remember { mutableStateOf<DropTarget?>(null) }
    LaunchedEffect(insertionTarget, heldOverMiddle, folderOrRoom) {
        if (!folderOrRoom || insertionTarget == null) { roomTarget = null; return@LaunchedEffect }
        // Over the middle the others stay where they are; anywhere else they make room after a moment.
        if (heldOverMiddle) return@LaunchedEffect
        if (insertionTarget is DropTarget.Home) delay(FolderOrRoom.ROOM_WAIT_MS)
        roomTarget = insertionTarget
    }
    SideEffect { drag.mergePreview = if (folderOrRoom && drag.active) armedMerge?.let { folderMergeTarget(drag.source?.appId, it) } else null }
    /** The app a drop on [index] makes a folder with: with FolderOrRoom only once its middle was held long enough. */
    fun mergesAt(sourceAppId: String?, index: Int): String? = folderMergeTarget(sourceAppId, index)?.takeIf { !folderOrRoom || armedMerge == index }
    val resizeSlot = resize.slot.takeIf { resize.active }
    val previewLayout = remember(state.layout, drag.source, insertionTarget, drag.moved, homeAppRows, folderOrRoom, armedMerge, roomTarget,
        resizeSlot, resize.width, resize.height) {
        val id = drag.source?.appId
        when {
            folderOrRoom && id != null && drag.moved -> when {
                armedMerge != null -> state.layout
                insertionTarget is DropTarget.Home && folderDropTarget(id, insertionTarget.index) != null -> state.layout
                // A carried folder never merges or enters another folder, so the dock makes room
                // for it at once, without the wait an app making a folder gets.
                insertionTarget is DropTarget.Dock && isFolderId(id) -> dropApp(state.layout, id, insertionTarget, homeAppRows, model.dockCapacity)
                roomTarget is DropTarget.Home || roomTarget is DropTarget.Dock -> dropApp(state.layout, id, roomTarget!!, homeAppRows, model.dockCapacity)
                else -> state.layout
            }
            // The live preview should not ghost-shift neighbors out of the way for a move that will not happen -
            // the target cell's own hover highlight is the only feedback until release, same as a real platform.
            id != null && insertionTarget is DropTarget.Home &&
                (folderMergeTarget(id, insertionTarget.index) != null || folderDropTarget(id, insertionTarget.index) != null) -> state.layout
            id != null && insertionTarget is DropTarget.Home -> dropApp(state.layout, id, insertionTarget, homeAppRows, model.dockCapacity)
            id != null && insertionTarget is DropTarget.Dock -> dropApp(state.layout, id, insertionTarget, homeAppRows, model.dockCapacity)
            drag.source?.target is DropTarget.Widget && insertionTarget is DropTarget.Home ->
                moveWidgetMakingRoom(state.layout, (drag.source!!.target as DropTarget.Widget).index, insertionTarget.index, homeAppRows)
            // Resizing a widget: the apps in the way slide along as the handle moves, like they do while one is dragged.
            resizeSlot != null -> resizeWidgetMakingRoom(state.layout, resizeSlot, resize.width, resize.height, homeAppRows)
            else -> state.layout
        }
    }
    val edgeWidth = with(LocalDensity.current) { 30.dp.toPx() }
    val edgePointer = widgetSession?.takeIf { it.dragging }?.pointer ?: drag.pointer
    val edgeActive = (drag.active && drag.moved) || widgetSession?.dragging == true
    val edge = if (!edgeActive) 0 else dragEdgeDirection(edgePointer, drag.rootBounds, edgeWidth)
    LaunchedEffect(edgeActive, edge) {
        if (edge != 0) while (drag.active || widgetSession?.dragging == true) {
            delay(650)
            val next = (pager.currentPage + edge).coerceIn(0, homePages)
            if ((!drag.active && widgetSession?.dragging != true) || next == pager.currentPage) break
            // Do not key this effect on currentPage: it changes halfway through the
            // animation and would cancel the turn before the inner grid is visible.
            // Once the hold commits a turn, finish its animation while the finger moves
            // into the incoming page. Leaving the edge cancels only the next hold timer.
            scope.launch { pager.animateScrollToPage(next) }.join()
        }
    }
    fun finishDrag(cancelled: Boolean) {
        val source = drag.source ?: return
        val moved = drag.moved
        val rawDestination = drag.dropTarget(cancelled, eligibleDragPages)
        val destination = if (rawDestination is DropTarget.Home && source.target is DropTarget.Widget) {
            model.placement(source.target.index)?.let {
                DropTarget.Home(adjustedWidgetDropIndex(rawDestination.index, it, source.bounds, drag.origin))
            }
                ?: rawDestination
        } else rawDestination
        // With the motion pass, an app that moved flies to its place (or back to it, for a drop that did nothing), unless it
        // went into a folder, made one, or was removed: those keep the copy's old exit.
        val lands = drag.landing.lifted && moved && source.appId != null && destination != DropTarget.Remove && destination !is DropTarget.Folder &&
            !(destination is DropTarget.Home && (folderDropTarget(source.appId, destination.index) != null || mergesAt(source.appId, destination.index) != null))
        val releasedAt = drag.pointer - drag.rootOrigin
        val releaseSpeed = drag.releaseVelocity()
        val changed = when {
            source.folderId != null && destination is DropTarget.Folder ->
                model.addAppToFolder(destination.id, source.appId ?: "")
            source.folderId != null && destination != null && source.appId != null ->
                model.removeAppFromFolder(source.folderId, source.appId, destination)
            destination == DropTarget.Remove -> model.removePlacement(source.target)
            destination is DropTarget.Home && source.target is DropTarget.Widget -> model.moveWidgetTo(source.target.index, destination.index)
            destination is DropTarget.Home && folderDropTarget(source.appId, destination.index) != null ->
                model.addAppToFolder(folderDropTarget(source.appId, destination.index)!!, source.appId!!)
            // Drop an app on another app, like iOS and Android: the two become a new folder instead of swapping
            // places. Dropping on an existing folder already goes through DropTarget.Folder above.
            destination is DropTarget.Home && mergesAt(source.appId, destination.index) != null ->
                model.createFolder(source.appId!!, mergesAt(source.appId, destination.index)!!, destination.index, newFolderTitle) != null
            destination != null && source.appId != null -> model.applyDrop(source.appId, destination)
            else -> false
        }
        if (moved && !cancelled && changed) haptic.perform(FolioHaptic.GestureDone)
        // Like iPhone, dragging something on Home leaves Home in jiggle mode.
        if (moved && !cancelled && source.target !is DropTarget.Library && source.folderId == null) homeEdit.start()
        val returnToLibrary = source.target is DropTarget.Library && source.folderId == null && !changed
        val destinationHomePage = (destination as? DropTarget.Home)?.index?.let(::homeCellPage)
        val currentWindow = pager.settledPage.coerceIn(0, visibleHomePages - 1)
        val page = when (destination) {
            is DropTarget.Home -> if (expandedWorkspace && homeCellPage(destination.index) in eligibleDragPages) currentWindow else destinationHomePage!!
            is DropTarget.Dock -> dropHomePage
            is DropTarget.Widget -> 0
            else -> if (source.target is DropTarget.Library) pager.currentPage else drag.originPage
        }
        if (lands) drag.landing.land(scope, source.appId!!, releasedAt, releaseSpeed)
        scope.launch {
            // Let a new home page compose before removing the temporary drop page.
            withFrameNanos { }
            drag.clear()
            // Cleared only now, so a drop without a landing never shows the old copy for a frame.
            if (!lands) drag.landing.drop()
            withFrameNanos { }
            // Back to the library the app came from: the pager turns back to the library's own
            // page and the overlay rides it in, as a page coming back (27.b.8.6.2).
            if (returnToLibrary) libraryOpen = true
            if (returnToLibrary) pager.animateScrollToPage(homePages)
            else pager.scrollToPage(page.coerceIn(0, model.state.value.homePages - 1))
            if (!moved && !cancelled) {
                // A library hold let go before the still-hold timer fired opens its menu below instead
                // of from the timer; record the pressed tile's bounds first, the same as the timer
                // does, so the menu lifts the icon where it stands.
                if (source.target is DropTarget.Library && source.folderId == null && source.scope != LIBRARY_CATEGORY_SCOPE)
                    source.appId?.let { IconBounds.update(it, source.bounds.translate(drag.landing.rootInWindow).toAndroidBounds()) }
                // A held dock app already shows its menu; only an empty slot opens the app chooser,
                // and a held dock folder opens its panel, like a Home folder.
                if (source.target is DropTarget.Dock) { if (source.appId == null) { dockSlot = source.target.index; sheet = "dock" } else if (source.appId?.let(::isFolderId) == true) overlays.folder = source.appId else overlays.menu = source.appId }
                else if (source.target is DropTarget.Widget) { if (focusLock != null) lockNotice++ else { picker.slot = source.target.index; sheet = "widgetActions" } }
                else if (source.appId?.let(::isFolderId) == true) overlays.folder = source.appId
                else if (source.folderId == null) overlays.menu = source.appId
            }
        }
    }

    val homeLayer = rememberGraphicsLayer()
    DisposableEffect(homeLayer) {
        homeLayer.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
        LiveDiscover.homeLayer = homeLayer
        onDispose { if (LiveDiscover.homeLayer === homeLayer) LiveDiscover.homeLayer = null }
    }
    // The hold delay covers all of Home, including the root detector that picks icons up, which is built here.
    WithHoldDelay(state.holdDelay) {
    Box(Modifier.fillMaxSize().graphicsLayer {
        // The feed frame reuses the pager's render nodes in another window. Give Main
        // a complete render target so cross-window damage cannot erase stationary controls.
        // Only Google Discover's hosted feed needs it; with Today View an extra offscreen pass just costs frames.
        compositingStrategy = if (!hostedDiscover) androidx.compose.ui.graphics.CompositingStrategy.Auto
            else androidx.compose.ui.graphics.CompositingStrategy.Offscreen
        // The 0.6.9 motion pass (MO5): Home steps back a little while a folder is open; not under Reduce Motion.
        if (FolioMotion.v2 && !dockReduceMotion && FolderOpening.id != null) {
            val s = FolderOpening.homeScale(FolderOpening.progress); scaleX = s; scaleY = s
        }
    }.onSizeChanged { LiveDiscover.fullSize = androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) }.testTag("launcher-root").onGloballyPositioned { drag.landing.rootInWindow = it.boundsInWindow().topLeft }.homeDragInput(drag,
        enabled = sheet.isEmpty() && overlays.menu == null && !resize.active && pager.currentPage >= 0,
        page = pager.currentPage,
        // The library's tiles register against the last Home page beneath the library, while the
        // pager sits on the library's own page one past it — so while the library stands, that
        // page is admitted for the pick-up, or a hold there presses and picks nothing up
        // (27.b.8.6.2). The set is only read at the pick-up, before the carry closes the library
        // and walks the pager back; the drop reads its own set at the end of the drag.
        // The standing the page is admitted on is the overlay's own (27.b.8.7.39, drag
        // diagnosis six): the same open-or-pulling the overlay's scope discipline stands on,
        // not the open flag alone. The flag is struck only by an explicit open — a search, a
        // carry's return — and never by the pager's own arrival on the slot, so a session
        // entered by the swipe admitted nothing: every tile fell to the hit test's page
        // filter and the press died before the wait, with no line to say so.
        eligiblePages = if (libraryOpen || libraryPulling) eligibleDragPages + (homePages - 1).coerceAtLeast(0) else eligibleDragPages, onStart = {
            focus.clearFocus(); keyboard?.hide(); haptic.perform(FolioHaptic.PickedUp)
            // The 0.6.9 motion pass: an app carried from Home or the dock lifts where it is and later lands (DragLanding).
            val carried = drag.source?.takeIf { (it.target is DropTarget.Home || it.target is DropTarget.Dock) && it.folderId == null }
                ?.appId?.takeUnless(::isFolderId)
            drag.landing.begin(scope, carried, drag.pointer - drag.rootOrigin, FolioMotion.v2, dockReduceMotion)
            // iPhone: holding an app shows its menu right away (no Android-style pick-up). Moving while still
            // holding dismisses the menu, picks the app up and starts jiggle mode (see the effect below).
            // The App Library is the exception: its menu waits for a further still hold (the effect
            // below), so a hold there picks the app up first and moving makes it a drag, uninterrupted.
            drag.source?.let { src ->
                if (!homeEdit.active && src.appId != null && !isFolderId(src.appId) && src.folderId == null && src.target !is DropTarget.Widget
                    && src.target !is DropTarget.Library)
                    overlays.menu = src.appId
            }
            if (drag.source?.folderId != null) overlays.folder = null
        },
        onFinish = { cancelled -> finishDrag(cancelled) }, immediate = homeEdit.active)
        .twoFingerSwipeDown(FolioAction.entries.firstOrNull { it.name == state.triggerActions[FolioTrigger.TWO_FINGER_DOWN.name] }
            ?.takeIf { it != FolioAction.NONE && sheet.isEmpty() && !homeEdit.active }) { FolioActions.run(launcherActivity, it) }) { ProvideJiggle(homeEdit) {
        val panelWide = androidx.compose.ui.platform.LocalConfiguration.current.fitsRegularHomeLayout()
        val tone = LocalWallpaperTone.current
        val homeInk = homeInkFor(state.homeInk, tone.prefersDarkText)
        val basePalette = LocalDuoPalette.current
        val tintAmount = state.glassTintAmount
        val tinted = if (tintAmount > 0f) remember(basePalette, tone.primary, tintAmount) { basePalette.copy(glass = tintedGlass(basePalette.glass, tone.primary, tintAmount)) } else basePalette
        // Reduce Transparency: nearly solid glass must still contrast with the text on it, so it's dark under white text
        // and light under dark text (whatever the appearance), keeping a little of the wallpaper tint.
        val palette = if (LocalSolidGlass.current) tinted.copy(glass = tintedGlass(
            if (homeInk.dark) FolioColors.LightBackground else FolioColors.SecondaryBackground, tone.primary, tintAmount * .5f)) else tinted
        val homeApps = remember(state.apps, state.hiddenApps) { HomeApps(state.apps.filter { it.id !in state.hiddenApps && it.available }) { onLaunchFrom(it, null) } }
        val removedIcons = remember { RemovedIcons() }
        val bigClockStyles = remember(state.bigClockStyles) { BigClockStyles(state.bigClockStyles, model::setBigClockStyle) }
        // iOS "dark appearance dims wallpaper" and its legibility gradient over the background. They are worked out here, above
        // everything that draws on the wallpaper, so the Big Clock can measure its picture as it really looks (LocalHomeDarkening).
        val dim by androidx.compose.animation.core.animateFloatAsState(if (state.dimWallpaperDark && appearance.dark) .3f else 0f, label = "wallpaper dim")
        CompositionLocalProvider(LocalOpenMenuId provides overlays.menu, LocalWidgetStacks provides state.widgetStacks, LocalHomeDarkening provides HomeDarkening(dim), LocalStackRotate provides state.stackRotate, LocalHomeApps provides homeApps,
            LocalBigClockStyles provides bigClockStyles,
            LocalHomeInk provides homeInk, LocalRailInk provides railInkFor(state.railInk), LocalDuoPalette provides palette,
            // Remembered so every icon isn't recomposed each time Home recomposes (a new lambda changes the local).
            LocalStackedApps provides state.iconStacks.keys,
            LocalRemovedIcons provides removedIcons,
            // Icon Actions: an icon's saved swipes and double tap, while the gate is open, Home is not being edited and Safe Mode is off
            // (in Safe Mode icons keep their normal gestures, rather than a swipe being taken and then refused).
            LocalIconActions provides remember(state.iconActions, homeEdit.active, haptic, launcherActivity) {
                if (!iconActionsAvailable(homeEdit.active, SafeMode.active, state.iconActions.isNotEmpty(), FeatureGate.ICON_ACTIONS.isOpen(launcherActivity))) null
                else IconActionHost(actionsFor = { state.iconActions[it] }, run = { ref ->
                    haptic.perform(FolioHaptic.Step)
                    ActionRunner.run(launcherActivity, ref, ActionSource.ICON)
                })
            },
            LocalIconStack provides remember(homeEdit.active, haptic) {
                if (homeEdit.active) null else { app: AppEntry -> haptic.perform(FolioHaptic.Open); overlays.stackFan = app.id }
            },
            LocalAppPanel provides remember(state.appPanels, state.featureScopes, homeEdit.active, haptic, panelWide) {
                val panelsOn = FeatureScopes.on(state.featureScopes, "appPanels", state.appPanels, screenFor(panelWide))
                if (panelsOn && !homeEdit.active) { app: AppEntry -> haptic.perform(FolioHaptic.Open); overlays.panel = app.id } else null
            }) {
        val backdrops = HomeBackground(copyInHand, launcherActivity.showsWallpaper, nativePager, dim, removedIcons,
            liveBlurRadius = libraryLiveBlur, todayBlurAlpha = todayBlur)
        val pagerBackdrop = backdrops.pager
        val homeBackdrop = backdrops.home
        // The dock's own recorded layer, and the library ground's backdrop over Home's
        // (27.b.8.7.37): the dock is recorded nowhere else — Home's backdrop never held
        // it, so no glass could feed back on it — and the ground is the one consumer that
        // must see it, standing over the dock as the library stands, its frost blurring
        // the dock into itself the way the Duo's library does. The record hook rides the
        // FolioRec counters while they stand (FolioRec.kt).
        val dockBackdrop = rememberLayerBackdrop(onDraw = FolioRecDockOnDraw)
        val groundBackdrop = rememberCombinedBackdrop(homeBackdrop, dockBackdrop)
        // The panel glass's ground (27.b.8.8.5): the folder panel's true glass — and Spotlight's —
        // samples the one struck here, Home and the dock in one recording, the very ground the
        // library stands on. Until 27.b.8.10.0 the panel stood in its own window and a split layer
        // in the activity laid the glass at its posted place; the panel stands in the activity's
        // stack now and lays its own glass, so only the ground is posted, for as long as this
        // screen stands.
        androidx.compose.runtime.SideEffect { PanelGlass.postBackdrop(launcherActivity, PanelGlass.Kind.HOME, groundBackdrop) }
        androidx.compose.runtime.DisposableEffect(launcherActivity) { onDispose { PanelGlass.clearBackdrop(launcherActivity) } }
        // Home never moves for the keyboard: including IME insets here re-measured the whole grid on every
        // frame of the keyboard animation (Spotlight/search jank). Sheets that need it use imePadding themselves.
        var homeBoxTop by remember { mutableFloatStateOf(0f) }
        val hinge = LocalHinge.current
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { homeBoxTop = it.positionInWindow().y }
            .windowInsetsPadding(safeDrawingWithoutIme().union(rememberHiddenCameraInsets()))) {
            // Tier C: a tiny cover screen gets the focused Home instead of a full page shrunk past tappable sizes.
            // Settings still opens over the regular screen below.
            if (isMicroWindow(maxWidth.value, maxHeight.value) && sheet.isEmpty()) {
                val microApps = remember(state.dock, state.homeSlots, appsById) {
                    (state.dock + state.homeSlots).filterNotNull().distinct().mapNotNull(appsById::get)
                }
                MicroHome(microApps, deviceStatus, maxWidth, maxHeight, onLaunch = onLaunch,
                    onNotifications = { launcherActivity.openSystemShade(ShadePanel.NOTIFICATIONS) },
                    onSearch = { launcherActivity.openSpotlight() }, onSettings = { sheet = "settings" })
                return@BoxWithConstraints
            }
            var statusHeight by remember { mutableFloatStateOf(0f) }
            val homeGeometryResult = rememberHomeGeometry(maxWidth, maxHeight, state, model, drag, statusHeight,
                isDefaultHome, bottomControlsHeight, pager, homePages, homeAppRows, hinge, homeBoxTop,
                launcherActivity, resize, libraryShown)
            val classScale = homeGeometryResult.classScale
            val wide = homeGeometryResult.wide
            val layoutScreen = homeGeometryResult.layoutScreen
            val boxHeightDp = homeGeometryResult.boxHeightDp
            val preset = homeGeometryResult.preset
            val density = homeGeometryResult.density
            val inLibrary = homeGeometryResult.inLibrary
            val shownDock = homeGeometryResult.shownDock
            val caseFitInset = homeGeometryResult.caseFitInset
            val windowHeightDp = homeGeometryResult.windowHeightDp
            val leftInset = homeGeometryResult.leftInset
            val rightInset = homeGeometryResult.rightInset
            val geometry = homeGeometryResult.geometry
            val statusTopShown = homeGeometryResult.statusTopShown
            val statusXOffsetShown = homeGeometryResult.statusXOffsetShown
            val dockTopShown = homeGeometryResult.dockTopShown
            val dockHeightShown = homeGeometryResult.dockHeightShown
            SideEffect { expandedWorkspace = geometry.expanded }
            // Unfolded, the widget page stands as the leftmost page now (27.b.8.11.9), whatever the stored
            // todayUnfolded word says, so there is always a page left of Home to swipe to: the gesture floor
            // and the spring-back that stood here while Today could sit beside Home (or off) are gone, and
            // pageGestures.minPage keeps the 0 it starts with.
            LaunchedEffect(geometry.expanded) {
                if (!geometry.expanded) {
                    val sessionTargetsLeading = widgetSession?.let { session ->
                        session.candidate?.page == -1 || session.targetIndex?.let(::homeCellPage) == -1
                    } == true
                    val savedTargetLeading = picker.targetIndex != Int.MIN_VALUE && homeCellPage(picker.targetIndex) == -1
                    if (sessionTargetsLeading || savedTargetLeading) {
                        widgetSession = null
                        picker.targetIndex = Int.MIN_VALUE
                        picker.anyApp()
                        picker.profileSerial = null
                        widgetPlacementMessage = null
                        sheet = ""
                    }
                    val dragTouchesLeading = drag.source?.page == -1 ||
                        ((target as? DropTarget.Home)?.index?.let(::homeCellPage) == -1)
                    if (dragTouchesLeading) {
                        drag.clear()
                    }
                }
            }
            var scrubberBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
            val pagerLayout = PagerSection(maxWidth = maxWidth, maxHeight = maxHeight, geometry = geometry, state = state,
                preset = preset, density = density, hinge = hinge, isDefaultHome = isDefaultHome,
                bottomControlsHeight = bottomControlsHeight, leftInset = leftInset, rightInset = rightInset,
                homeEdit = homeEdit, firstHome = firstHome, visibleHomePages = visibleHomePages, homePages = homePages,
                librarySlotPage = homePager.librarySlotPage,
                pager = pager, nativePager = nativePager, drag = drag, pageGestures = pageGestures, pageFling = pageFling,
                pageEffect = pageEffect, inLibrary = inLibrary,
                onOpenLibrary = { libraryOpen = true; scope.launch { pager.animateScrollToPage(homePages) } },
                eligibleDragPages = eligibleDragPages, launcherRootView = launcherRootView, wide = wide,
                launcherActivity = launcherActivity, sheet = sheet, overlays = overlays, widgets = widgets,
                widgetSessionActive = widgetSession != null, resize = resize, hostedDiscover = hostedDiscover,
                homeLayer = homeLayer, pagerBackdrop = pagerBackdrop, wallpaperBackdrop = backdrops.wallpaper, discoverMode = discoverMode, todayMode = todayMode,
                onDiscover = onDiscover, previewLayout = previewLayout, appsById = appsById, target = target,
                insertionTarget = insertionTarget, onLaunchFrom = onLaunchFrom, focusLock = focusLock,
                onLockNotice = { lockNotice++ }, picker = picker, onSheetChange = { sheet = it },
                onEmptyLongPress = onEmptyLongPress, onProblem = onProblem, model = model,
                leftPageContent = leftPageContent, todayContent = todayContent, scrubberBounds = scrubberBounds,
                liveBlurRadius = libraryLiveBlur)
            val contentWidth = pagerLayout.contentWidth
            val contentHeight = pagerLayout.contentHeight
            val windowWidth = pagerLayout.windowWidth
            val pagerWidth = pagerLayout.pagerWidth
            val panelWidth = pagerLayout.panelWidth
            val controlsSpace = pagerLayout.controlsSpace
            val bottomSpace = pagerLayout.bottomSpace
            val screenCenterShift = pagerLayout.screenCenterShift
            val dockUnderControls = pagerLayout.dockUnderControls
            val dockScroll = pagerLayout.dockScroll
            // Like iPhone, the dock bar steps aside for Today View: it follows the swipe out, then leaves altogether so
            // it can't sit over Today's widgets and Edit button (#25). Only the bar; the Side Bar dock is beside Today.
            val dockStepsAsideForToday = todayMode && firstHome > 0 && geometry.horizontalDock
            val dockAwayForToday by remember(dockStepsAsideForToday, nativePager) {
                derivedStateOf { dockStepsAsideForToday && nativePager.currentPage + nativePager.currentPageOffsetFraction <= .02f }
            }
            // The dock stands under the library's ground (its place before 27.b.8.7.35,
            // struck back in 27.b.8.7.37): the ground ramps over the whole window as the
            // library comes in, and on the Duo the dock is under that ground, seen through
            // its frost — so the ground's plate samples the dock's own recorded layer
            // (groundBackdrop above), and the dock shows through the blur, deepening with
            // the ground's own alpha ramp as the entry travels. While the entry travels
            // the dock also blurs its own layer, as the layers beside it do — the gated
            // radius, the travel's companion only; seated, the ground's cover stands at
            // its full alpha over it and the plate's strike is what the eye meets. Its
            // glass still samples Home's recorded backdrop, so what it refracts is
            // unchanged, and it is recorded into no backdrop but its own.
            DockSection(geometry = geometry, preset = preset, state = state, shownDock = shownDock,
                previewDock = previewLayout.dock, appsById = appsById, drag = drag, insertionTarget = insertionTarget,
                onLaunchFrom = onLaunchFrom, onChooseDockSlot = { dockSlot = it; sheet = "dock" },
                onFolder = { overlays.folder = it }, homeBackdrop = homeBackdrop, liveBlurRadius = libraryLiveBlur,
                dockBackdrop = dockBackdrop, caseFitInset = caseFitInset,
                hinge = hinge, contentWidth = contentWidth, pagerWidth = pagerWidth, controlsSpace = controlsSpace,
                dockUnderControls = dockUnderControls, screenCenterShift = screenCenterShift,
                nativePager = nativePager, entryProgressNow = entryProgressNow, dockScroll = dockScroll,
                dockShake = dockShake, dockReduceMotion = dockReduceMotion, wide = wide,
                dockAwayForToday = dockAwayForToday, dockStepsAsideForToday = dockStepsAsideForToday,
                dockTopShown = dockTopShown, dockHeightShown = dockHeightShown)
            HomePageStrip(geometry = geometry, preset = preset, state = state, pager = pager,
                nativePager = nativePager, homePages = homePages, visibleHomePages = visibleHomePages,
                firstHome = firstHome, discoverMode = discoverMode, inLibrary = inLibrary,
                isDefaultHome = isDefaultHome, homeEdit = homeEdit, drag = drag, scope = scope, haptic = haptic,
                density = density, pagerWidth = pagerWidth, panelWidth = panelWidth,
                screenCenterShift = screenCenterShift, dockUnderControls = dockUnderControls,
                dockAwayForToday = dockAwayForToday,
                onBottomControlsHeightChange = { bottomControlsHeight = it },
                onScrubberBoundsChange = { scrubberBounds = it },
                onUseAsHome = { sheet = ""; onMakeDefault() },
                onExitPreview = { launcherActivity.moveTaskToBack(true) },
                openDiscover = openDiscover, openLibrary = openLibrary, openPageOverview = openPageOverview,
                onGoogleSearch = onGoogleSearch, entryProgressNow = entryProgressNow, focusLock = focusLock, launcherActivity = launcherActivity,
                liveBlurRadius = libraryLiveBlur)
            // The Undo pill is a passing offer: it fades after a few seconds. Undo stays in the edit bar, the rail and Home's menu.
            UndoPill(
                editRevision = state.editRevision,
                canUndoEdit = state.canUndoEdit,
                sheetEmpty = sheet.isEmpty(),
                dragActive = drag.active,
                // Above the dock when it runs along the bottom, not on top of its icons.
                bottomPadding = bottomControlsHeight + FolioSpace.COMFY.dp +
                    (if (geometry.horizontalDock && !geometry.dockBesideRail) (geometry.dockBarHeight + 8f).dp else 0.dp),
                onUndo = {
                    haptic.perform(FolioHaptic.Commit)
                    model.undoEdit()
                }
            )
            // Unfolded, a camera off the middle puts the island pill over the far page's edit pills: Done then sits to the right of the pill and
            // the other pills to its left. Judged from where the pill is and where the bar's pills run, not from the layout that results.
            val editControlsOnRail = JiggleBar(density = density, pagerWidth = pagerWidth, geometry = geometry, state = state,
                homeEdit = homeEdit, windowHeightDp = windowHeightDp, barBoxTopPx = barBoxTopPx,
                onBarBoxTopChange = { barBoxTopPx = it }, sheet = sheet, onSheetChange = { sheet = it }, pager = pager,
                homePages = homePages, model = model, picker = picker, haptic = haptic, overlays = overlays,
                onEditPillBoundsChange = { editPillBounds = it })
            if (!inLibrary && !drag.active) OwnMethod {
                RailControls(state = state, caseFitInset = caseFitInset, preset = preset, geometry = geometry,
                    homeEdit = homeEdit, editControlsOnRail = editControlsOnRail, pager = pager, homePages = homePages,
                    scope = scope, model = model, picker = picker, haptic = haptic, onSheetChange = { sheet = it })
            }
            SheetHost(sheet = sheet, onSheetChange = { sheet = it }, picker = picker, dockSlot = dockSlot,
                state = state, model = model, pinQuery = pinQuery, onPinQueryChange = { pinQuery = it },
                onLaunch = onLaunch, overlays = overlays, customizationPage = customizationPage,
                onCustomizationPageChange = { customizationPage = it }, pager = pager, homePages = homePages,
                wide = wide, layoutScreen = layoutScreen, isDefaultHome = isDefaultHome,
                deviceStatus = deviceStatus, appearance = appearance, onAppearanceMode = onAppearanceMode,
                onAppearanceAccent = onAppearanceAccent, onAppearanceManual = onAppearanceManual,
                onAppearanceDeviceLocation = onAppearanceDeviceLocation, onAppearanceClear = onAppearanceClear,
                onShadeSetup = onShadeSetup, onShowWhatsNew = onShowWhatsNew, onMakeDefault = onMakeDefault,
                marketSession = marketSession, widgets = widgets, launcherActivity = launcherActivity)
            // The widget's hold menu: a popover beside the widget, not a sheet (WidgetContextMenu).
            if (sheet == "widgetActions") OwnMethod {
                WidgetActions(model = model, picker = picker, geometry = geometry, pageRows = ::pageRows, visibleRows = visibleRows,
                    widgets = widgets, state = state, homeAppRows = homeAppRows, launcherActivity = launcherActivity,
                    swappedApps = swappedApps, resize = resize, haptic = haptic, homeEdit = homeEdit, homePages = homePages,
                    clockCustomize = clockCustomize, hinge = hinge, onSheetChange = { sheet = it },
                    onClockEditSlotChange = { clockEditSlot = it }, onPlaceSlotChange = { placeSlot = it })
            }
            // One-time hints (FirstUseHints): the first Home after setup, and the first unfolded one. Doing the thing counts as having seen it.
            LaunchedEffect(homeEdit.active, overlays.menu) {
                if (homeEdit.active || overlays.menu != null) FirstUseHints.done(launcherActivity, FirstUseHint.HOLD)
                else if (sheet.isEmpty()) { kotlinx.coroutines.delay(2_500); FirstUseHints.show(launcherActivity, FirstUseHint.HOLD) }
            }
            LaunchedEffect(wide) {
                if (wide && FirstUseHints.pending(launcherActivity, FirstUseHint.UNFOLD)) {
                    kotlinx.coroutines.delay(2_500)
                    // The island holds one notice, so the unfold hint waits out the hold hint instead of replacing it.
                    if (FirstUseHints.pending(launcherActivity, FirstUseHint.HOLD)) kotlinx.coroutines.delay(FolioNotice.NOTICE_SHOW_MS + 1_000)
                    FirstUseHints.show(launcherActivity, FirstUseHint.UNFOLD)
                }
            }
            // iOS-style notice when editing is locked by a Focus.
            FocusLockNotice(lockNotice, focusLock, Modifier.align(Alignment.TopCenter))
            if (sheet == "widgets") OwnMethod {
                val pickerContext = WidgetPicker(state = state, picker = picker, widgets = widgets, model = model,
                    geometry = geometry, visibleRows = visibleRows, pageRows = ::pageRows, draftAt = ::draftAt,
                    widgetDraft = widgetDraft,
                    expandedWorkspace = expandedWorkspace, homePages = homePages, launcherActivity = launcherActivity,
                    sheetSlot = StateSlot({ sheet }, { sheet = it }),
                    widgetSessionSlot = StateSlot({ widgetSession }, { widgetSession = it }),
                    widgetPlacementMessageSlot = StateSlot({ widgetPlacementMessage }, { widgetPlacementMessage = it }),
                    scope = scope, pager = pager, lastHomePage = { lastHomePage },
                    onLeaveTemporaryWidgetPage = ::leaveTemporaryWidgetPage, onBack = widgetPickerBack)
                WidgetPlacementOverlay(context = pickerContext, widgetDraft = widgetDraft, widgetRawTarget = widgetRawTarget,
                    drag = drag, eligibleDragPages = eligibleDragPages, geometry = geometry, widgets = widgets, picker = picker,
                    launcherActivity = launcherActivity, expandedWorkspace = expandedWorkspace, homePages = homePages,
                    scope = scope, pager = pager, onBack = widgetPickerBack,
                    onLeaveTemporaryWidgetPage = ::leaveTemporaryWidgetPage,
                    sheetSlot = StateSlot({ sheet }, { sheet = it }),
                    widgetSessionSlot = StateSlot({ widgetSession }, { widgetSession = it }),
                    widgetPlacementMessageSlot = StateSlot({ widgetPlacementMessage }, { widgetPlacementMessage = it }))
            }
            LibraryOverlay(state = state, model = model, libraryOpen = libraryOpen,
                homePages = homePages,
                libraryPulling = libraryPulling,
                entryStride = if (geometry.expanded) pagerLayout.homeStride else windowWidth,
                libraryQuery = libraryQuery, onLibraryQueryChange = { libraryQuery = it },
                onLaunch = onLaunch, onLaunchFrom = onLaunchFrom,
                onActions = { overlays.menu = it.id }, drag = drag, pager = pager,
                pageGestures = pageGestures, pagerInputEnabled = pagerLayout.pagerInputEnabled,
                workspaceMotion = pagerLayout.workspaceMotion,
                canStartGesture = pagerLayout.canStartPagerGesture,
                onDownwardSwipe = pagerLayout.onPagerDownwardSwipe,
                onOpenLibrary = openLibrary,
                libraryPlace = libraryPlace,
                onCarryStart = {
                    focus.clearFocus(); keyboard?.hide(); haptic.perform(FolioHaptic.PickedUp)
                    homeEdit.start()
                },
                onCarryFinish = { cancelled ->
                    finishDrag(cancelled)
                    libraryPlace.category = null
                    if (!cancelled) libraryOpen = false
                },
                homeView = homeView, geometry = geometry, preset = preset, windowWidth = windowWidth,
                bottomSpace = bottomSpace, screenCenterShift = screenCenterShift,
                homeBackdrop = homeBackdrop, groundBackdrop = groundBackdrop,
                entryProgressNow = entryProgressNow, liveBlurRadius = libraryLiveBlur, density = density,
                launcherActivity = launcherActivity)
            // The status rail is composed after the library (the owner's layer order, restruck
            // 2026-12-06 in 27.b.8.7.65): on the Duo the ring stands over the open library
            // exactly as it stands over Home — never covered by its ground, never seen through
            // its blur — where the order struck earlier the same day let the ground swallow it
            // whole. The rail still publishes its own window position as it lays out, so the
            // library's index strip reads where it stands without this composition passing
            // anything down. Its showing answers to no switch at all (27.b.8.7.66): the stack
            // stands on Home exactly as it stands here whatever the status switch says — the
            // switch keeps only the window's status mode (onStatusMode above), the swipe it
            // holds back for the system's shade — so turning it off to let a swipe down reach
            // the shade at once no longer takes the stack, or the lane Home reserves for it,
            // away with it.
            // The notifications' own marks under the ring: the shade's small icons, two across,
            // a tap anywhere on them opening the phone's Notification Center.
            val railNotifications = IslandListenerService.notifications.collectAsStateWithLifecycle().value
            StatusRail(deviceStatus,
                Modifier.align(railTop(state.leftHanded)).railEdge(state.leftHanded, 12.dp + caseFitInset)
                    .offset(x = statusXOffsetShown.dp, y = statusTopShown.dp)
                    .width(preset.dockWidth.dp).onSizeChanged {
                        // The whole rail, mode seat included: the dock goes below all of it.
                        statusHeight = with(density) { it.height.toDp().value }
                    },
                compact = contentHeight < COMPACT_DOCK_MAX_HEIGHT_DP.dp, iconSize = dockIconSize(geometry.iconSize).dp,
                focus = state.focusModes.firstOrNull { it.id == state.activeFocus },
                island = if (homeEdit.active || drag.active) null else ({ ink ->
                    NotificationIconGrid(railNotifications, ink) { launcherActivity.openAndroidShade(ShadePanel.NOTIFICATIONS) }
                }),
                // A tap opens the system's Quick Settings, always: Folio's own panels never
                // stand in for it here, whatever their setting says (and not while Home is
                // being edited or an icon is dragged).
                onOpen = if (homeEdit.active || drag.active) null else ({ launcherActivity.openAndroidShade(ShadePanel.QUICK_SETTINGS) }),
                openLabel = stringResource(R.string.control_center))
        DragGhostOverlay(drag = drag, appsById = appsById, state = state, widgets = widgets, swappedApps = swappedApps,
            launcherActivity = launcherActivity, pager = pager, homePages = homePages, edge = edge, blockedDock = blockedDock,
            target = target, expandedWorkspace = expandedWorkspace, caseFitInset = caseFitInset)
        ClockEditOverlay(clockEditSlotSlot = StateSlot({ clockEditSlot }, { clockEditSlot = it }), model = model, state = state)
        PlaceSlotOverlay(placeSlotSlot = StateSlot({ placeSlot }, { placeSlot = it }), model = model, state = state,
            drag = drag, resize = resize)
        WidgetResizeOverlay(resize = resize, model = model, drag = drag, state = state, pageRows = ::pageRows, homeAppRows = homeAppRows)
        StackOverlays(overlays = overlays, appsById = appsById, state = state, model = model, onLaunchFrom = onLaunchFrom)
        AppPanelOverlay(overlays = overlays, appsById = appsById, onLaunchFrom = onLaunchFrom)
        AppMenuOverlays(overlays = overlays, appsById = appsById, state = state, model = model, widgets = widgets,
            focusLock = focusLock, launcherActivity = launcherActivity, haptic = haptic, homeEdit = homeEdit, picker = picker,
            onSheetChange = { sheet = it }, deleteApp = deleteApp, onAppInfo = onAppInfo, lastHomePage = { lastHomePage },
            homePages = homePages)
        CustomizeHomeOverlay(customizeHome = customizeHome, state = state, model = model,
            onCustomizeHomeChange = { customizeHome = it })
        EmptyCellMenuOverlay(overlays = overlays, editPillBounds = editPillBounds, homeEdit = homeEdit, picker = picker,
            model = model, state = state, onSheetChange = { sheet = it }, onCustomizeHomeChange = { customizeHome = it },
            openPageOverview = openPageOverview, focusLock = focusLock, scope = scope, pager = pager, homePages = homePages)
        PageOverviewOverlay(pageOverviewSlot = StateSlot({ pageOverview }, { pageOverview = it }),
            savedPageSlot = StateSlot({ savedPage }, { savedPage = it }),
            lastHomePageSlot = StateSlot({ lastHomePage }, { lastHomePage = it }),
            homeMemorySlot = StateSlot({ homeMemory }, { homeMemory = it }),
            overviewRealSlot = StateSlot({ overviewReal }, { overviewReal = it }),
            model = model, scope = scope, pager = pager)
        // What the folder panel reads from this screen, published for as long as it stands
        // (27.b.8.10.0): the panel stands in the activity's stack now, outside this screen, so
        // the pager's page and the workspace's standing go through FolderOpening — read here, in
        // composition, so a turn re-publishes them — and a carry out of the panel finishes
        // through this screen's own drag finish, registered the same way.
        val folderHostPage = pager.currentPage
        val folderHostExpanded = expandedWorkspace
        androidx.compose.runtime.SideEffect {
            FolderOpening.page = folderHostPage
            FolderOpening.expanded = folderHostExpanded
            FolderOpening.homeRows = homeAppRows
            FolderOpening.carryFinish = ::finishDrag
        }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { FolderOpening.carryFinish = null } }
        FolderOverlays(revealFolderPageSlot = StateSlot({ revealFolderPage }, { revealFolderPage = it }),
            pager = pager, homePages = homePages, overlays = overlays, appsById = appsById, state = state, model = model,
            expandedWorkspace = expandedWorkspace, lastHomePage = { lastHomePage }, homeAppRows = homeAppRows,
            newFolderTitle = newFolderTitle)
        HomeDialogs(launcherActivity = launcherActivity, widgets = widgets, onSheetChange = { sheet = it },
            onLeaveTemporaryWidgetPage = ::leaveTemporaryWidgetPage, cancelLabel = cancelLabel, shortConfirmation = SHORT_CONFIRMATION)
        }
    } } }
    }
}

// Keeps a block in its own compiled method. Home's content lambda outgrew 256 registers, and R8 then wrote a
// register into an 8-bit slot, so optimized builds failed ART verification at launch (24 and 27 Oct 2026). It was
// back at 253 of 256 before the pager, dock and page strip moved into their own methods; it is about 190 now.
// tools/check-dex-registers.py fails if any Folio method crosses 256 again.
@Composable
private fun BoxScope.OwnMethod(content: @Composable BoxScope.() -> Unit) = content()

/** The unfolded App Library overlay's column: the right-hand share of the window its content gathers in
 *  (the iPhone's unfolded library keeps its groups on the right half and leaves the rest as blur). */
internal const val EXPANDED_LIBRARY_COLUMN_FRACTION = .48f

/**
 * App Library side margins: Home's 16dp, plus room for the Side Bar's status capsule on whichever side it sits. When the
 * page spans the window (dock at the bottom, nothing beside it) the far side gets the same 16dp, so the library is centered.
 */
internal fun libraryEdges(statusInCorner: Boolean, dockWidth: Float, leftHanded: Boolean, spansWindow: Boolean = false): PaddingValues {
    val rail = if (statusInCorner) (dockWidth + 28f).dp else if (spansWindow) 16.dp else 0.dp
    return if (leftHanded) PaddingValues(start = rail.coerceAtLeast(16.dp), end = if (statusInCorner || spansWindow) 16.dp else 0.dp)
    else PaddingValues(start = 16.dp, end = rail)
}

/** Shown while Folio is open as an app, before it's the Home app: says so, and offers both ways forward. */
@Composable
internal fun PreviewBar(onUseAsHome: () -> Unit, onExit: () -> Unit) {
    val ink = LocalHomeInk.current
    Row(Modifier.padding(bottom = FolioSpace.SNUG.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(FolioRadius.PANEL.dp))
        .background(Glass.copy(alpha = LocalGlassLook.current.widget)).border(1.dp, LocalGlassLook.current.outlineColor, RoundedCornerShape(FolioRadius.PANEL.dp))
        .padding(start = FolioSpace.LARGE.dp, end = FolioSpace.TINY.dp).testTag("home-setup"), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.preview), color = ink.secondary, fontSize = FolioType.SUBHEAD.sp, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.width(12.dp))
        // The close button is measured first (the label takes the rest, over two lines if it must), so large text never pushes it off the bar.
        Text(stringResource(R.string.use_as_home), color = LocalAccent.current.ink, fontSize = FolioType.SUBHEAD.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).clip(RoundedCornerShape(FolioRadius.ROW.dp)).clickable(onClick = onUseAsHome)
                .heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = FolioSpace.SMALL.dp).testTag("preview-use-as-home"))
        IconButton(onClick = onExit, Modifier.size(48.dp).testTag("preview-exit")) {
            Icon(Icons.Rounded.Close, stringResource(R.string.exit_preview), tint = ink.secondary, modifier = Modifier.size(18.dp))
        }
    }
}

/** A backup message this short is shown as an island notice; longer ones stay a dialog, because they have to be read. */
private const val SHORT_CONFIRMATION = 48

/**
 * The notice for a saved Home layout Folio couldn't read. One saved by a newer Folio (a downgrade) isn't damaged:
 * updating Folio reads it again, so it says that and offers no Start Fresh.
 */
@Composable
internal fun DamagedLayoutDialog(newerFolio: Boolean, onRestore: () -> Unit, onNotNow: () -> Unit, onStartFresh: () -> Unit) {
    AlertDialog(onDismissRequest = onNotNow,
        title = { Text(stringResource(if (newerFolio) R.string.home_layout_saved_by_newer_folio else R.string.your_home_layout_couldn_t_be_loaded)) },
        text = { Text(stringResource(if (newerFolio) R.string.home_layout_saved_by_newer_folio_detail else R.string.folio_kept_your_saved_layout_untouched)) },
        confirmButton = { TextButton(onClick = onRestore) { Text(stringResource(R.string.restore_2)) } },
        dismissButton = { Row {
            TextButton(onClick = onNotNow) { Text(stringResource(R.string.not_now)) }
            if (!newerFolio) TextButton(onClick = onStartFresh) { Text(stringResource(R.string.start_fresh), color = FolioColors.Red) }
        } })
}
