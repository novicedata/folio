package com.mccal.folio

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.kyant.backdrop.isRenderEffectSupported
import kotlinx.coroutines.launch

@Composable
internal fun FolderPanel(
    folder: FolderEntry, apps: Map<String, AppEntry>, drag: HomeDragState, page: Int,
    homeDestinations: List<Int>, dockVacancies: List<Int>, onDismiss: () -> Unit,
    onRename: (String) -> Unit, onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onMoveOut: (String, DropTarget) -> Unit,
    color: Long? = null, onColor: (Long?) -> Unit = {}, onAddApps: (() -> Unit)? = null,
    size: FolderSize? = null, onSize: (FolderSize?) -> Unit = {},
    onReorder: (String, Int) -> Unit = { _, _ -> }, onSortAlphabetically: (() -> Unit)? = null,
    /** Resize, reorder by drag, drag out past the edge and Sort A to Z: [FeatureGate.FOLDER_EDITING]. */
    editing: Boolean = true,
    /**
     * Carrying an app out of the folder, like iPhone: once it crosses the card's edge the folder steps aside and Home's own
     * drag takes over, so the icon can be put on any cell, page or dock slot, with the others making room. [homeRootOnScreen]
     * is where Home's coordinates start on the screen, since this panel is its own window. Null turns the hand-over off and
     * the app lands on the first free cell instead.
     */
    onCarryStart: ((AppEntry) -> Unit)? = null, onCarryFinish: (cancelled: Boolean) -> Unit = {},
    homeRootOnScreen: () -> androidx.compose.ui.geometry.Offset = { androidx.compose.ui.geometry.Offset.Zero },
) {
    // The Performance log counts the frames while the folder opens (its entrance runs well inside this).
    LaunchedEffect(Unit) {
        PerfLog.begin(PerfScenario.FOLDER)
        try { kotlinx.coroutines.delay(700) } finally { PerfLog.end(PerfScenario.FOLDER) }
    }
    var title by rememberSaveable(folder.id) { mutableStateOf(folder.title) }
    // Zoom in from the folder's tile on Home and back into it on close, like iPhone folders.
    val appear = remember(folder.id) { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember(folder.id) { mutableStateOf(false) }
    // True from the moment an app is carried past the card's edge: the panel is drawn at zero opacity but stays, because
    // it is the window that has the finger and has to keep receiving it until the app is let go.
    var carrying by remember(folder.id) { mutableStateOf(false) }
    // A predictive-back swipe is on the panel (27.b.8.8.5): DialogPredictiveBack hands its caller no
    // standing of its own, so the folder keeps the flag itself — the split glass's gate reads it, since a
    // finger holding the panel short of its seat (the swipe's snapTo leaves the entrance not running,
    // only short) must keep the glass down exactly as the travel does.
    var backGesture by remember(folder.id) { mutableStateOf(false) }
    // The split glass's gate (27.b.8.8.5), struck per frame where the card's bounds stand below: the
    // panel stands settled — its grow done and its seat still — and Home's window may lay the true glass
    // under it. The panel's own fill reads it too, lifting off the glass as it stands.
    var panelGlassSettled by remember(folder.id) { mutableStateOf(false) }
    // Home has been told the carried app was let go. A drag that ends can still be followed by its own cancel callback when the
    // panel is torn down, and Home must hear about the end once, not twice.
    val carryHandled = remember(folder.id) { booleanArrayOf(false) }
    val carryFade by androidx.compose.animation.core.animateFloatAsState(if (carrying) 0f else 1f,
        FolioMotion.spring(FolioMotion.Quick), label = "folder carry fade")
    // The 0.6.9 motion pass (MO5, the Lab's "Grow from the icon"): the apps arrive together with the
    // panel and leave with it — the one-after-another settle the pass first struck is gone (27.b.8.7.71).
    val pass = FolioMotion.v2
    val still = pass && LocalReduceMotion.current
    val close: () -> Unit = {
        if (!closing) { closing = true; scope.launch {
            appear.animateTo(0f, FolioMotion.spring(FolioMotion.Firm)); onDismiss()
        } }
    }
    val tile = remember(folder.id) { IconBounds.of(folder.id) }
    var panelBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    DisposableEffect(folder.id) { onDispose { if (title.isNotBlank() && title != folder.title) onRename(title) } }
    DisposableEffect(drag, folder.id) {
        drag.activeSourceScope = folder.id
        onDispose { if (drag.activeSourceScope == folder.id) drag.activeSourceScope = null }
    }
    // The folder's own opening runs at full damping (27.b.8.8.3, the owner's word): the shared
    // Appear token's .78 overshot the panel's standing size by a percent or two at the end of
    // the grow, so the panel swelled once more before it settled. Appear's stiffness, no bounce.
    LaunchedEffect(folder.id) { appear.animateTo(1f, FolioMotion.spring(1f to 400f)) }
    // Home reads how far this folder has opened: its tile hands over to the panel (FolderOpening).
    DisposableEffect(folder.id) {
        FolderOpening.id = folder.id
        onDispose { if (FolderOpening.id == folder.id) { FolderOpening.id = null; FolderOpening.progress = 0f } }
    }
    LaunchedEffect(folder.id) { snapshotFlow { appear.value }.collect { FolderOpening.progress = it } }
    val folderLook = LocalFolderLook.current
    val solidGlass = LocalSolidGlass.current
    // The activity the split glass's postings are keyed by (27.b.8.8.5): the same owner the folder's
    // field is registered under (RegisterFolderBlur reads it the same way), so Home's window finds this
    // panel's entry under the key it reads its field by.
    val glassOwner = LocalContext.current.asActivity()
    // Home's field follows the folder's own opening (FolderBlur): Home's window draws the dim at this level and switches
    // its shared blur by it, so the field arrives with the card rather than after it, and it fades out with the folder or
    // while an app is carried out onto Home. Reduce Transparency has no blur: the stronger dim and a solid card do the work.
    RegisterFolderBlur { appear.value * carryFade }
    // Mirrors Configuration.fitsRegularHomeLayout() (SizeClass.kt): the same signal every other screen already
    // uses to tell the cover screen apart from the unfolded inner screen, so a resized folder stays hinge-safe -
    // never past the inner screen's own ceiling, and never past the cover screen's narrower one.
    val config = LocalConfiguration.current
    val regular = remember(config) { config.fitsRegularHomeLayout() }
    val minFolderW = 280f; val minFolderH = 220f
    val maxFolderW = if (regular) 640f else 520f
    val maxFolderH = if (regular) 620f else 560f
    // -1 means "not sized yet": the real auto height depends on the title/swatches/Add Apps header's own measured
    // height (it can wrap, grow with text scale, etc.) plus the real inset-adjusted window below, not a flat
    // fraction of the screen - a flat fraction is what used to leave the card with almost no bottom margin, its
    // rounded corners reading as hard edges because there was no visible gap left to round into.
    var folderW by remember(folder.id) { mutableFloatStateOf(size?.width?.coerceIn(minFolderW, maxFolderW) ?: -1f) }
    var folderH by remember(folder.id) { mutableFloatStateOf(size?.height?.coerceIn(minFolderH, maxFolderH) ?: -1f) }
    val density = LocalDensity.current.density
    // A real Dialog (its own window), not an inline overlay in MainActivity's shared window: measured directly
    // (Compose onGloballyPositioned on this scrim), the shared window's content stopped 104 dp short of the true
    // top and 39 dp short of the bottom here specifically - a genuine measure constraint, immune to
    // enableEdgeToEdge, setDecorFitsSystemWindows, layoutInDisplayCutoutMode and even the legacy
    // FLAG_LAYOUT_NO_LIMITS, all tried and measured with zero effect. AppContextMenu.kt and WidgetContextMenu.kt
    // already sidestep this the same way, with their own window and their own decorFitsSystemWindows = false.
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnBackPress = false)) {
        // Predictive back: the folder shrinks toward its icon as you swipe, and closes (or springs back) when you let go.
        // Inside the Dialog, on its own window's dispatcher: Back goes to the folder's window while it is open.
        // The spring back runs at full damping too (27.b.8.8.3): Quick's .8 bounced the panel past its size on the way back.
        DialogPredictiveBack(enabled = !closing, onProgress = { p -> backGesture = true; scope.launch { appear.snapTo(1f - .35f * p) } },
            onCancel = { backGesture = false; scope.launch { appear.animateTo(1f, FolioMotion.spring(1f to 700f)) } },
            onBack = { backGesture = false; close() })
        val view = LocalView.current
        LaunchedEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                w.setDimAmount(0f)
                // The window itself has to reach the ground the system keeps for itself — the camera's
                // strip at the top of the cover screen, the swipe bar's strip at the foot of every
                // screen — or its ground has no window to stand in there (27.b.8.7.72, the owner's
                // captures in all three postures). The windows Folio adds itself take these same two
                // calls to paint there (EverywhereOverlay, PullStrip, FoldBridgeActivity); a Dialog's
                // window never had them. The dim itself stands in Home's window since 27.b.8.7.73 —
                // these calls alone left the swipe bar's strip raw — and the flags stay for the
                // window's own ground and the measures struck in it.
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                // The keyboard changes nothing here (27.b.8.7.78): no resize and no pan for the
                // rename field, so the panel keeps its seat while the keyboard stands over the
                // screen's foot. The Duo's folder panel does the same — it never travels.
                w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
                w.attributes = w.attributes.apply {
                    layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
                androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).apply {
                    systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                }
            }
        }
    // No dim is drawn here any more (27.b.8.7.73): the dim stands in Home's window, which reaches the strips this
    // window is kept out of; this box keeps the taps that close the folder and the ground the panel centres on.
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value.coerceIn(0f, 1f) * carryFade }
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = stringResource(R.string.close_folder),
            onClick = close,
        )
        .testTag("folder-panel"),
        contentAlignment = Alignment.Center) {
        // The ground above stays full-bleed under the island/camera; only the centered content needs to clear it -
        // same split TopPanels.kt uses. Without this, a short folder centers high enough to land under the island.
        // No imePadding any more (27.b.8.7.78): renaming the folder raised the keyboard and the padding
        // carried the whole panel up the screen with it, the Duo's panel never moving. The panel stands
        // where it stood now — the window itself is told to do nothing for the keyboard (below), and
        // the title field rides high above the card, so the keyboard never reaches it.
        BoxWithConstraints(Modifier.windowInsetsPadding(WindowInsets.folioSafeTop).navigationBarsPadding(), contentAlignment = Alignment.Center) {
        var headerHeightPx by remember { mutableFloatStateOf(0f) }
        val marginDp = FolioSpace.XL.dp
        // The header (title, swatches, Add Apps) can wrap or grow with text scale, so its real measured height,
        // not a guess, is what the card's own height budgets around - the same margin above and below either side.
        val availableH = (maxHeight - with(LocalDensity.current) { headerHeightPx.toDp() } - marginDp * 2)
            .coerceAtLeast(minFolderH.dp)
        val effectiveMaxFolderH = minOf(maxFolderH.dp, availableH).value
        // A folder nobody has sized by hand opens at the Duo's own card measure —
        // 293 × 348 pt on the inner screens (the re-audit, 27.b.8.4.7) — instead
        // of a share of the window, which made the card a different size on every
        // screen. On the cover the slot sweep (27.b.8.7.46) struck the panel's pixels
        // at two scales (its edges at 2.63 px/pt, its icons at 2.56), and the card
        // takes the mean scale, 2.595: about 296.9 × 353.5 pt. A size set by dragging
        // keeps its own values, as before.
        if (folderW < 0f) folderW = if (regular) 293f else 296.9f
        if (folderH < 0f) folderH = (if (regular) 348f else 353.5f).coerceIn(minFolderH, effectiveMaxFolderH)
        // A fold/unfold while open moves the ceiling live, and so does the header's own height (e.g. Reduce
        // Motion toggling text scale); follow both instead of leaving the card sitting where it no longer fits.
        LaunchedEffect(minFolderW, maxFolderW, minFolderH, effectiveMaxFolderH) {
            folderW = folderW.coerceIn(minFolderW, maxFolderW); folderH = folderH.coerceIn(minFolderH, effectiveMaxFolderH)
        }
        val hinge = LocalHinge.current?.takeIf { it.active && it.vertical }
        val targetDisplacementPx = remember(hinge, regular, tile, config.screenWidthDp, density) {
            val screenWidthPx = config.screenWidthDp * density
            // The half-page rule below is the wide layout's only (27.b.8.4.7): upright,
            // the Duo's card stands at the screen's own centre, and this rule used to
            // catch the upright window too — its wide card only clamped the push to
            // a few dp, where the Duo-measured card would have run the full quarter.
            if (hinge != null && hinge.vertical) {
                val leftHalfCenter = hinge.startPx / 2f
                val rightHalfCenter = (hinge.endPx + screenWidthPx) / 2f
                val isLeft = (tile?.exactCenterX() ?: (screenWidthPx / 2f)) < (hinge.startPx + hinge.endPx) / 2f
                val center = if (isLeft) leftHalfCenter else rightHalfCenter
                center - (screenWidthPx / 2f)
            } else if (regular && config.screenWidthDp >= 600 && config.screenWidthDp > config.screenHeightDp && tile != null) {
                val isLeft = tile.exactCenterX() < screenWidthPx / 2f
                val center = if (isLeft) screenWidthPx / 4f else screenWidthPx * 3f / 4f
                center - (screenWidthPx / 2f)
            } else {
                0f
            }
        }
        // The card still sagged below the window's own centre on device (the check
        // of 27.b.8.4.8): the box the column below centres in is padded by the
        // safe-area insets, whose top outweighs their bottom, so the centre it
        // offers sits low — by 23.2 dp on the cover, 20.6 wide and 2.6 upright,
        // struck off the captures against the window's centre. The column rises
        // by that much, so the card's centre lands on the window's centre; the
        // sideways half-page rule above is untouched.
        val centreLiftDp = when {
            !regular -> 23.2f
            config.screenWidthDp > config.screenHeightDp -> 20.6f
            else -> 2.6f
        }
        val animatedDisplacementDp by animateDpAsState(
            // Never so far that the card leaves the screen: a 640 dp card does not fit in a 375 dp half, so it sits as close to the half as fits.
            targetValue = folderDisplacementDp(targetDisplacementPx / density, config.screenWidthDp.toFloat(), folderW).dp,
            animationSpec = FolioMotion.spring(FolioMotion.Settle),
            label = "folder fold displacement" // english-only
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier
            .offset(x = animatedDisplacementDp)
            // The card, not the title-and-card column, is what centres (27.b.8.4.7):
            // the column rises by half the header's measured height (its bottom
            // rest included), so the card's own centre lands where the column's
            // centre is — the Duo's card stands at the screen's centre, title above.
            .offset(y = (-(headerHeightPx / density / 2f) - centreLiftDp).dp)
            .onGloballyPositioned { panelBounds = it.boundsInWindow() }
            .graphicsLayer {
                val p = appear.value
                if (still) {
                    // Reduce Motion with the pass: the folder fades in where it opens; nothing scales or moves.
                    alpha = p.coerceIn(0f, 1f)
                } else if (tile != null && panelBounds.width > 0f) {
                    val start = (tile.width() / panelBounds.width).coerceIn(.08f, 1f)
                    val s = start + (1f - start) * p; scaleX = s; scaleY = s
                    translationX = (tile.exactCenterX() - panelBounds.center.x) * (1f - p)
                    translationY = (tile.exactCenterY() - panelBounds.center.y) * (1f - p)
                    // With the pass the tile cross-fades into the panel over the first fifth, then only the contents fade.
                    alpha = if (pass) (p / FolderOpening.HANDOVER).coerceIn(0f, 1f) else (p * 1.8f).coerceIn(0f, 1f)
                } else { val s = .86f + .14f * p; scaleX = s; scaleY = s }
            }) {
        // Just the title now (27.b.8.7.78): the options button that kept the row's right end — and
        // the popup under it, with the folder's colour swatches, Sort A to Z and Add Apps — is gone
        // at the owner's word, button and menu together; the Duo's folder carries no such button.
        // The callbacks stay on the panel's signature, simply uninvoked from here.
        // The title stands at the card's own left, the Duo's way (27.b.8.4.7): the
        // row spans the card's width, the name starts about 26 dp in from the
        // card's edge, left-aligned, and the rest between the name's foot and the
        // card's top is about 30 dp. Its size is the Duo's own (27.b.8.7.78): the
        // original's title ink measures 30.2 pt tall against Folio's 24.4 dp at
        // 28 sp — the same font's ink runs .87 of its size — so the field takes
        // 35 sp to stand the Duo's height.
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.width(folderW.dp).padding(bottom = FolioSpace.XL.dp)
                .onGloballyPositioned { headerHeightPx = it.size.height.toFloat() }
                .graphicsLayer { if (pass) alpha = FolderOpening.contentAlpha(appear.value) }) {
            androidx.compose.foundation.text.BasicTextField(title, { title = it },
                Modifier.padding(start = 26.dp).weight(1f, fill = false).widthIn(max = 320.dp).testTag("folder-name"), singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 35.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { if (title.isNotBlank()) onRename(title) }))
        }
        Box {
        // A small, self-contained drag system, separate from Home's own: a drag that starts here never has to
        // leave this window (this panel is its own Dialog, see the comment above), so it doesn't need
        // HomeDragState's cross-page, cross-window machinery - just a live local order, each child's and the
        // card's own last-measured window bounds, and one commit when the finger lifts. Dragging past the
        // card's own edge (not off into Home - that's a different window, see onReorder's call site comment)
        // pops the app out to the nearest free Home slot, the one-gesture equivalent of the "..." menu's Move
        // to page entries, the way carrying an icon out of an open iOS folder does.
        val order = remember(folder.id) { mutableStateListOf<String>().apply { addAll(folder.appIds) } }
        var draggingAppId by remember(folder.id) { mutableStateOf<String?>(null) }
        var dragOffset by remember(folder.id) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        // Where the dragged app's cell was centered when it was picked up. The finger is that plus how far it has moved; the
        // icon is drawn at the finger whatever cell it now belongs to, so a swap that moves its cell does not move the icon.
        var dragStart by remember(folder.id) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        var pulledOut by remember(folder.id) { mutableStateOf(false) }
        var cardBounds by remember(folder.id) { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
        // The split glass's gate and posting (27.b.8.8.5, panel-split-glass-design.md): this panel stands
        // in its own window, where no backdrop can be sampled, so while it stands settled its fill alone
        // is laid in Home's window as true glass (PanelGlassLayer), struck off the ground Home records,
        // and this panel's own fill lifts off it (the fill stack below). The gate is struck per frame:
        // the entrance finished and standing at its exact seat (the spring's own running and its value —
        // at full damping since 27.b.8.8.3 the value never passes its seat, so the two together are the
        // one still moment), no carry standing and its fade whole, no back swipe on the panel, the card's
        // seat still for two frames (a fold carrying the panel keeps the glass down until it rests), a
        // glass card with the blur standing, and the ground in hand in Home's window. While any of it
        // fails, the panel keeps the fill it always kept — the grow, the shrink, the carry and the swipe
        // never pay for the glass, and the glass never chases the panel. The posting carries the card's
        // own bounds (never the title's column) in screen coordinates, struck with the same window delta
        // toHome converts by below; an unsettled posting carries no rectangle.
        DisposableEffect(glassOwner, folder.id) { onDispose { glassOwner?.let { PanelGlass.clear(it) } } }
        LaunchedEffect(glassOwner, folder.id) {
            var lastRect = androidx.compose.ui.geometry.Rect.Zero
            var stillFrames = 0
            var posted: PanelGlass.Entry? = null
            while (true) {
                androidx.compose.runtime.withFrameNanos { }
                val rect = cardBounds
                stillFrames = if (rect == lastRect && rect != androidx.compose.ui.geometry.Rect.Zero) stillFrames + 1 else 0
                lastRect = rect
                val settled = !closing && !appear.isRunning && appear.value == 1f && !carrying && carryFade == 1f &&
                    !backGesture && stillFrames >= 2 &&
                    folderLook.background == FolderBackground.GLASS && !solidGlass &&
                    isRenderEffectSupported() && PanelGlass.backdrop(glassOwner, PanelGlass.Kind.HOME) != null
                if (settled != panelGlassSettled) panelGlassSettled = settled
                val want = if (settled) {
                    val onScreen = IntArray(2); val inWindow = IntArray(2)
                    view.getLocationOnScreen(onScreen); view.getLocationInWindow(inWindow)
                    val delta = androidx.compose.ui.geometry.Offset(
                        (onScreen[0] - inWindow[0]).toFloat(), (onScreen[1] - inWindow[1]).toFloat())
                    PanelGlass.Entry(PanelGlass.Kind.HOME, rect.translate(delta), 38f, true)
                } else PanelGlass.Entry(PanelGlass.Kind.HOME, androidx.compose.ui.geometry.Rect.Zero, 38f, false)
                if (want != posted) { posted = want; glassOwner?.let { PanelGlass.post(it, want) } }
            }
        }
        val childBounds = remember(folder.id) { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
        LaunchedEffect(folder.appIds) { if (draggingAppId == null) { order.clear(); order.addAll(folder.appIds) } }
        val haptic = LocalHapticFeedback.current
        // The drag gesture below is started once per app, so what it reads at the end of a drag has to be what is true
        // then, not what was true when it began: after one reorder commits, the same app dragged again must compare
        // against the new order, and a pull-out must pick a Home cell that is still free.
        val latestFolder by rememberUpdatedState(folder)
        val latestDestinations by rememberUpdatedState(homeDestinations)
        val latestOnReorder by rememberUpdatedState(onReorder)
        val latestOnMoveOut by rememberUpdatedState(onMoveOut)
        val latestCarryStart by rememberUpdatedState(onCarryStart)
        val latestCarryFinish by rememberUpdatedState(onCarryFinish)
        val latestHomeOrigin by rememberUpdatedState(homeRootOnScreen)
        // A point in this window, in Home's coordinates (both windows are full screen, but not necessarily at the same origin).
        fun toHome(windowPoint: androidx.compose.ui.geometry.Offset): androidx.compose.ui.geometry.Offset {
            val onScreen = IntArray(2); val inWindow = IntArray(2)
            view.getLocationOnScreen(onScreen); view.getLocationInWindow(inWindow)
            return androidx.compose.ui.geometry.Offset((onScreen[0] - inWindow[0]).toFloat(), (onScreen[1] - inWindow[1]).toFloat()) +
                windowPoint - latestHomeOrigin()
        }
        // The shared edge light in place of the hairline (27.b.8.7.70): the trim the boxes and
        // the rail wear — the dark line on the boundary and the bright bands easing in off the
        // top and bottom edges. The lens and the blur stay out of it: the panel samples
        // nothing, so the light costs no recording. A clear card has no fill to carry a line,
        // so it keeps neither, as its border stood before. The panel takes the trim's own
        // stronger measures now (27.b.8.7.79, FolderBackdrop's PANEL_TRIM constants): the Duo's
        // panel edge reads near white where the shared band stood grey. Over the glass fill a
        // thin white sheen stands at the card's head (FolderBackdrop.cardSheen), the Duo's head
        // reading a shade brighter than its foot; the solid and clear cards take neither.
        // The panel's outline is the icons' own superellipse corner at the panel's corner
        // size since 27.b.8.7.99, where a plain arc stood before: the fill, the clips and
        // the trim's light all read this one shape, so they turn the one corner together.
        val panelShape = SuperellipsePanelShape(TILE_ICON_EXPONENT, 38.dp)
        Surface(Modifier.width(folderW.dp).height(folderH.dp)
            .onGloballyPositioned { cardBounds = it.boundsInWindow() }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .testTag("folder-panel-content")
            .then(if (folderLook.background == FolderBackground.CLEAR) Modifier else Modifier.folioGlassTrim(panelShape, panel = true)),
            color = when (folderLook.background) {
                // A glass card's fill is laid by the boxes inside now (27.b.8.7.83): the
                // gradient frost, or the picture under its lighter veil — the Surface's own
                // colour stands only under the solid card, opaque as it was.
                FolderBackground.GLASS -> if (solidGlass) FolderBackdrop.card(solid = true) else Color.Transparent
                FolderBackground.SOLID -> FolioColors.SecondaryBackground
                FolderBackground.CLEAR -> Color.Transparent
            }, contentColor = Color.White, shape = panelShape,
            border = null) {
            // The card's inside is derived from the Duo's own folder measures (27.b.8.7.76, restruck
            // from the owner's Duo captures; the .4.7 strike stood near these and never exact):
            // the first icon's left edge stands 28 in from the card's edge, and its top 28.4 below
            // the card's top. Across: the side padding is struck so the icon, centred in its cell,
            // lands at the 28 — padding = 28 − (width − 56 − 3 icons) / 4 — and what the width
            // leaves between the margins and the three icons falls evenly into the two gaps.
            // Down (restruck 27.b.8.7.78): the top margin stands at the struck 28.4 and the bottom
            // margin takes the same, measured to the last row's label foot — a row stands at its
            // own struck height (the icon, the SNUG rest under it and the label's one line), and
            // the two gaps between the three rows split what the card's height
            // leaves between the margins and the rows. The .76 split stood each cell at a third
            // of the whole instead, so the label floated high in its zone and the foot margin read
            // 28.4 plus whatever the zone left under the label — visibly deeper than the top.
            // A card dragged wider than the Duo's, or a chosen column count, keeps the adaptive
            // grid it always had.
            val duoCells = folderLook.columns <= 0 && folderW <= 400f
            val folderIconDp = if (regular) DUO_INNER_ICON_DP else DUO_PHONE_ICON_DP
            val gridPadH = (28f - (folderW - 56f - 3f * folderIconDp) / 4f).dp
            // The label's line is Home's own label line (27.b.8.7.79): the folder's names take the
            // same LabelSize measure as Home's tiles, so the row counts the line the way
            // HomeGeometry counts it — the struck line height, turned to dp.
            val folderLabelLine = with(LocalDensity.current) { (LocalLabelSize.current.lineSp * glanceFontFactor(fontScale)).sp.toDp().value }
            val folderRowHeight = (folderIconDp + FolioSpace.SNUG + folderLabelLine).dp
            val folderRowGap = ((folderH - 56.8f - 3f * (folderIconDp + FolioSpace.SNUG + folderLabelLine)) / 2f).dp
            // The card's fill (27.b.8.7.86): the gradient frost and the sheen over it, one stack.
            // The picture of the scene the panel laid inside itself from 27.b.8.7.81 is gone, at
            // the owner's word — the fill is the plain state the panels kept before the picture
            // came, the gradient struck in 27.b.8.7.84 (.22 of white at the head easing to .12 at
            // the foot), and the sheen rides over it as it did. The stack stands in one layer so
            // the lab's panel knobs read it whole: the stack's master alpha (how far the field
            // behind shows through) and its brightness ride the layer, and the veil's own tint
            // multiplier rides the brush — three knobs at three places, none of them touching the
            // apps above the fill. A solid or clear card takes neither fill, as it takes no sheen.
            val panelRecipe = rememberGlassRecipe()
            // The split glass's handover (27.b.8.8.5): once the true glass stands in Home's window under
            // this panel, the panel's own fill lifts off it over the struck fade, so the standing glass
            // is what the panel's light stands on; the moment the gate falls — a close, a carry, a back
            // swipe, a fold — the fill is back whole in the same frame, under the motion that covers
            // the step. Until the gate first stands, the fill is the panel's face exactly as it was.
            val glassLift by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (panelGlassSettled) 0f else 1f,
                animationSpec = if (panelGlassSettled) androidx.compose.animation.core.tween(PANEL_GLASS_FADE_MS)
                    else androidx.compose.animation.core.snap(),
                label = "panel glass lift") // english-only
            if (folderLook.background == FolderBackground.GLASS && !solidGlass) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = panelRecipe.panelOpacity * glassLift
                    renderEffect = panelBrightnessEffect(panelRecipe.panelBrightness)
                }) {
                    Box(Modifier.fillMaxSize().clip(panelShape)
                        .background(FolderBackdrop.cardBrush(solid = false, tintK = panelRecipe.panelTint)))
                    // The sheen over the frost (27.b.8.7.79): under the apps, over the fill, glass cards only.
                    Box(Modifier.fillMaxSize().background(FolderBackdrop.cardSheen()))
                }
            }
            // The one cell, struck once for both arrangements below: a page of the pager and a
            // row of the scrolling grid draw the same child, the same drag struck on it.
            @Composable
            fun FolderCell(appId: String) {
                        apps[appId]?.let { app ->
                          Box(Modifier.then(if (duoCells) Modifier.height(folderRowHeight) else Modifier).fillMaxWidth().graphicsLayer {
                              if (!pass) return@graphicsLayer
                              // Every app arrives together, on the panel's own content measure — the
                              // title's measure, and the one Reduce Motion always took (27.b.8.7.71).
                              alpha = FolderOpening.contentAlpha(appear.value).coerceIn(0f, 1f)
                          }) {
                            val isDragging = appId == draggingAppId
                            FolderChild(app, folder.id, drag, page,
                                onLaunch = onLaunch,
                                iconSize = folderIconDp,
                                // The cell's place carried into Home's window frame, the
                                // conversion the category folder's launch makes: toHome puts
                                // it in Home's root coordinates, and the root's place in its
                                // window is the last shift into the frame launchApp reads.
                                launchBounds = { childBounds[appId]?.let { cell ->
                                    androidx.compose.ui.geometry.Rect(toHome(cell.topLeft) + drag.landing.rootInWindow, cell.size).toAndroidBounds() } },
                                reorderModifier = Modifier
                                    .onGloballyPositioned { childBounds[appId] = it.boundsInWindow() }
                                    // The gesture is measured in the cell's own, untransformed space: if it came after the graphicsLayer below, the icon
                                    // moving to follow the finger would move the gesture's coordinates with it and swallow part of every move.
                                    .pointerInput(appId, editing) {
                                        if (!editing) return@pointerInput
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { draggingAppId = appId; dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                                dragStart = childBounds[appId]?.center ?: androidx.compose.ui.geometry.Offset.Zero
                                                pulledOut = false; haptic.perform(FolioHaptic.PickedUp) },
                                            onDragEnd = {
                                                val wasCarrying = carrying
                                                if (wasCarrying) { carryHandled[0] = true; latestCarryFinish(false) }
                                                val wasOut = pulledOut
                                                val finalIndex = order.indexOf(appId)
                                                draggingAppId = null; dragOffset = androidx.compose.ui.geometry.Offset.Zero; pulledOut = false
                                                if (wasCarrying) { /* Home already took the drop */ } else if (wasOut) {
                                                    val destination = latestDestinations.firstOrNull()
                                                    if (destination != null) {
                                                        latestOnMoveOut(appId, DropTarget.Home(destination)); haptic.perform(FolioHaptic.Commit)
                                                    } else haptic.perform(FolioHaptic.Refuse)
                                                } else if (finalIndex >= 0 && finalIndex != latestFolder.appIds.indexOf(appId)) {
                                                    latestOnReorder(appId, finalIndex); haptic.perform(FolioHaptic.Commit)
                                                }
                                            },
                                            // A successful onDragEnd that removes this app from the folder (or any
                                            // other state change) can tear down this item's composable before its
                                            // own coroutine scope unwinds, which fires onDragCancel right after -
                                            // only clear state here if nothing newer has already claimed it.
                                            onDragCancel = { if (carrying) { if (!carryHandled[0]) { carryHandled[0] = true; latestCarryFinish(true) } } else if (draggingAppId == appId) {
                                                // A cancelled drag saves nothing, so the grid goes back to the saved order.
                                                order.clear(); order.addAll(latestFolder.appIds)
                                                draggingAppId = null; dragOffset = androidx.compose.ui.geometry.Offset.Zero; pulledOut = false } },
                                        ) { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                            val anchor = childBounds[appId] ?: return@detectDragGesturesAfterLongPress
                                            val point = dragStart + dragOffset
                                            val nowOut = cardBounds != androidx.compose.ui.geometry.Rect.Zero && !cardBounds.contains(point)
                                            if (carrying) { drag.pointer = toHome(point); return@detectDragGesturesAfterLongPress }
                                            if (nowOut != pulledOut) { pulledOut = nowOut; haptic.perform(FolioHaptic.Step) }
                                            val carry = latestCarryStart
                                            if (nowOut && carry != null) {
                                                // Over the edge: hand the drag to Home, which draws the icon under the finger.
                                                val root = toHome(point)
                                                val chip = toHome(anchor.topLeft)
                                                drag.source = DragRegion(DropTarget.Library(appId), androidx.compose.ui.geometry.Rect(chip, anchor.size),
                                                    appId, page, folderId = latestFolder.id, scope = latestFolder.id)
                                                drag.origin = root; drag.pointer = root; drag.originPage = page; drag.moved = true
                                                carrying = true
                                                apps[appId]?.let(carry)
                                                return@detectDragGesturesAfterLongPress
                                            }
                                            if (!nowOut) {
                                                val target = childBounds.entries.firstOrNull { (id, bounds) -> id != appId && bounds.contains(point) }?.key
                                                if (target != null) {
                                                    val from = order.indexOf(appId); val to = order.indexOf(target)
                                                    if (from >= 0 && to >= 0 && from != to) {
                                                        order.removeAt(from); order.add(to, appId); haptic.perform(FolioHaptic.Step)
                                                    }
                                                }
                                            }
                                        }
                                    }                                    .graphicsLayer {
                                        if (isDragging) {
                                            val cell = childBounds[appId]?.center ?: dragStart
                                            translationX = dragStart.x + dragOffset.x - cell.x; translationY = dragStart.y + dragOffset.y - cell.y
                                            val s = if (pulledOut) .78f else 1.06f
                                            scaleX = s; scaleY = s; alpha = if (pulledOut) .7f else 1f
                                            shadowElevation = 12f
                                        }
                                    }
                                    .zIndex(if (isDragging) 1f else 0f)
)
                          }
                        }
            }
            if (duoCells) {
                // Pages, the iPhone's way (27.b.8.7.80, the owner's word): past nine the folder
                // turns sideways — pages of the same derived 3 × 3, the margins and the rows
                // struck above and none of them moved, sliding inside the card where the grid
                // scrolled down. The dots standing in the foot margin's own zone, centred in
                // it, tell the page when there is more than one. A picked-up app stills the
                // turning, so a reorder or a carry is never raced by a page sliding away
                // under the finger.
                val pages = order.chunked(9)
                val pagerState = rememberPagerState(pageCount = { pages.size })
                Box(Modifier.fillMaxSize()) {
                    HorizontalPager(pagerState, Modifier.fillMaxSize(),
                        userScrollEnabled = draggingAppId == null) { pageIndex ->
                        Column(Modifier.fillMaxSize().padding(start = gridPadH, end = gridPadH, top = 28.4.dp, bottom = 28.4.dp)) {
                            for (row in 0 until 3) {
                                if (row > 0) Spacer(Modifier.height(folderRowGap))
                                Row(Modifier.fillMaxWidth().height(folderRowHeight)) {
                                    for (col in 0 until 3) {
                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                            pages.getOrNull(pageIndex)?.getOrNull(row * 3 + col)?.let { FolderCell(it) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (pages.size > 1) {
                        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(pages.size) { index ->
                                Box(Modifier.size(6.dp).clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (index == pagerState.currentPage) .9f else .35f)))
                            }
                        }
                    }
                }
            } else {
                // A card sized by hand, or a chosen column count, keeps the scrolling grid it
                // always had — the derived 3 × 3, and its pages, belong to the Duo's own card
                // measure alone.
                Column(Modifier.padding(start = 15.dp, end = 15.dp, top = 23.dp, bottom = 15.dp)) {
                    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                    LazyVerticalGrid(if (folderLook.columns > 0) FolderColumns(folderLook.columns) else GridCells.Adaptive(84.dp), Modifier.fillMaxWidth().weight(1f).edgeFade(gridState), state = gridState,
                        contentPadding = PaddingValues(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp),
                        verticalArrangement = Arrangement.spacedBy(FolioSpace.COMPACT.dp)) {
                        items(order, key = { it }) { appId -> FolderCell(appId) }
                    }
                }
            }
        }
        // No resize handle any more (27.b.8.7.78): the corner arrow and its drag are gone at the
        // owner's word — the Duo's folder is the measure it is. A size already struck by hand is
        // still honoured where the card's measures are struck above; nothing here sets a new one,
        // and the onSize callback stands uninvoked on the panel's signature.
        }
        }
        }
    }
    }
}

/** The chosen number of columns, but never cells too narrow for an icon and its name (small cover screens). */
private data class FolderColumns(val columns: Int) : GridCells {
    override fun androidx.compose.ui.unit.Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = columns.coerceAtMost(((availableSize + spacing) / (76.dp.roundToPx() + spacing)).coerceAtLeast(1))
        val cells = availableSize - spacing * (count - 1)
        return List(count) { cells / count + if (it < cells % count) 1 else 0 }
    }
}

@Composable
private fun FolderChild(
    app: AppEntry, folderId: String, drag: HomeDragState, page: Int,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    /** The folder's icons are Home's icons (27.b.8.7.46): the screen's Duo measure, passed in
     *  from the panel — the folder keeps no icon size of its own. */
    iconSize: Float,
    /** Where this child stands for a launch (27.b.8.7.70), in the frame launchApp reads: the
     *  panel keeps the bounds record, so the child asks for its own at the tap. Until this
     *  build the tap launched with null, and nothing could open out of the tile. */
    launchBounds: () -> android.graphics.Rect?,
    reorderModifier: Modifier = Modifier,
) {
    // No "..." button on the child any more (27.b.8.7.78): the button and its menu — move to a
    // page, move to the dock, remove — are gone at the owner's word, as the Duo's folder apps
    // carry none. Carrying an app out over the card's edge still moves it, on the panel's drag.
    // And no Surface: a Material3 Surface clips its content to its shape, and the cell's rounded
    // clip was shearing the notification badge where it hangs past the icon's corner — the top
    // of the pill cut flat at the cell's top edge, its upper side bitten by the corner's arc
    // (the owner's captures, 27.b.8.7.78). The surface carried nothing but the white content
    // colour, which the provider below keeps.
    CompositionLocalProvider(LocalContentColor provides Color.White) {
    Box(reorderModifier.fillMaxWidth().testTag("folder-child-${app.id}")) {
        androidx.compose.foundation.layout.BoxWithConstraints {
            val badgePlacement = FolderBadge.placement(maxWidth.value, iconSize)
            Column(Modifier.fillMaxWidth().dropRegion(drag, DropTarget.Library(app.id), app.id, page,
                folderId = folderId, scope = folderId).clickable { onLaunch(app, launchBounds()) }
                // No vertical padding of the child's own (27.b.8.7.76): in the panel's derived
                // grid the cell's height is the row's own struck height, and the icon stands at its top.
                .padding(horizontal = FolioSpace.SNUG.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // The badge goes where FolderBadge.CORNER says (#362): the top end now
                // (27.b.8.7.80), the corner Home's own tiles stand theirs at.
                AppIcon(app, null, Modifier.size(iconSize.dp), shape = TileIconShape,
                    badgePlacement = badgePlacement, dotBadges = false)
                // The label takes Home's own label measure (27.b.8.7.79): the same LabelSize size
                // and line as a Home tile's name, struck the way HomeTiles strikes it — and the
                // panel's row derivation counts this very line, so the last row's foot lands
                // where it is struck. Home's label shadow came with it in 27.b.8.7.80, but its
                // thirty-wide blur merges behind a long name into a grey band on the panel's
                // flat frost (the owner's reading, 27.b.8.7.87), so the folder's names take
                // the tighter folder shadow instead (27.b.8.7.88) — the same colour, hugging
                // the glyphs. Home's own names keep the wide shadow as they stood.
                val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
                Text(app.label, Modifier.padding(top = FolioSpace.SNUG.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontSize = (LocalLabelSize.current.sp * labelFactor).sp,
                    lineHeight = (LocalLabelSize.current.lineSp * labelFactor).sp,
                    style = androidx.compose.ui.text.TextStyle(shadow = LocalHomeInk.current.folderLabelShadow))
                if (app.isWork || !app.available) Text(if (app.available) profileName(app) else stringResource(R.string.text_1_s_unavailable, profileName(app)),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    }
}

/**
 * An app's badge inside an open folder (#362). The app's "..." button used to own the cell's top-right
 * square, so the badge stood at the top start with a limit struck to stop short of the button; the button
 * is gone (27.b.8.7.78), and the badge takes the top end now (27.b.8.7.80), with the cell's own edge as
 * its limit on both sides.
 */
internal object FolderBadge {
    /**
     * The top end corner (27.b.8.7.80, the owner's word): top-right, mirroring to top-left in
     * right-to-left languages (Alignment and offset both follow the layout direction) — the corner
     * Home's own tiles and the folder's tile itself stand their badges at. It stood at the top start
     * by McCal's pick (12 Oct) while the "..." button owned the top end.
     */
    val CORNER = BadgeCorner.TOP_END

    /** How far right, in dp from the icon's left edge, a badge may reach in a cell [cellWidth] dp wide (icon centered):
     *  the icon's own right edge plus the room before the cell's edge — the mirror of [startLimit].
     *  The icon measure is the caller's — the folder's icons are Home's icons (the Duo constants), so the
     *  badge's limits are struck from the same measure the icon is drawn at, never a size of the badge's own. */
    fun endLimit(cellWidth: Float, icon: Float) = icon + (cellWidth - icon) / 2f

    /** How far left, in dp past the icon's left edge, a badge may hang in a cell [cellWidth] dp wide: the room before the cell's edge. */
    fun startLimit(cellWidth: Float, icon: Float) = (cellWidth - icon) / 2f

    /** The badge's placement for a cell [cellWidth] dp wide, its icon [icon] dp wide. */
    fun placement(cellWidth: Float, icon: Float, corner: BadgeCorner = CORNER) = BadgePlacement(corner, endLimit(cellWidth, icon), startLimit(cellWidth, icon))
}

/**
 * Which folder is open and how far its panel has grown, 0 to 1, for the 0.6.9 motion pass (MO5): Home's tile for that folder
 * fades out as the panel fades in over the first [HANDOVER] of the growth. The apps inside arrive together, on the panel's
 * own content measure — the staggered settle the pass first struck is gone (27.b.8.7.71). Starting values from the Lab,
 * to tune on the phone.
 */
internal object FolderOpening {
    var id by mutableStateOf<String?>(null)
    var progress by mutableFloatStateOf(0f)
    const val HANDOVER = .2f

    /** How visible the folder's tile on Home is while [folderId] opens: it hands over to the panel. */
    fun tileAlpha(folderId: String, openId: String?, progress: Float) =
        if (folderId != openId) 1f else 1f - (progress / HANDOVER).coerceIn(0f, 1f)

    /** The panel's title and contents come in after the panel itself has mostly grown. */
    fun contentAlpha(progress: Float) = ((progress - .35f) / .5f).coerceIn(0f, 1f)

    /**
     * Home's scale while a folder is open: it stands still (27.b.8.7.71). The step back it used to take — six
     * percent — shrank Home's recorded picture with it, and that picture is the one the folder's blur is struck
     * from (FolderBlur), so a rim stood at every edge of the screen that neither the blur nor Folio's own
     * wallpaper reached, its boundary plain against the dimmed, blurred field inside it. The Duo's folder
     * backdrop runs blurred and dimmed to the very edge of the screen; with Home standing still, Folio's does too.
     */
    fun homeScale(progress: Float) = 1f
}

/**
 * How far a folder card may be pushed toward its half of the screen: the room left on each side after a 16 dp margin, so the
 * card never leaves the screen (a 640 dp card does not fit in a 375 dp half). A card wider than the screen minus margins stays centered.
 */
internal fun folderDisplacementDp(wantedDp: Float, screenWidthDp: Float, folderWidthDp: Float, marginDp: Float = 16f): Float {
    val slack = ((screenWidthDp - folderWidthDp) / 2f - marginDp).coerceAtLeast(0f)
    return wantedDp.coerceIn(-slack, slack)
}
