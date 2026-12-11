package com.mccal.folio

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlin.math.roundToInt

// The App Library overlay, cut out of LauncherScreen's one large composition (section split S3): the frost
// ground over Home and the library body standing in it, in every posture. Its coming and going are the
// pager's own: the caller hands it the open flag, the pulling flag and the stride one page turn travels,
// and the body rides the pager's travel into the library's page and back out of it — no settling spring,
// fade or slide of its own (27.b.8.6.2). The ground is pinned to the window and only deepens with the
// travel (27.b.8.6.4, at the ground itself).
@Composable
internal fun LibraryOverlay(
    state: LauncherState,
    model: LauncherModel,
    libraryOpen: Boolean,
    homePages: Int,
    libraryPulling: Boolean,
    entryStride: Dp,
    libraryQuery: String,
    onLibraryQueryChange: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit,
    onActions: (AppEntry) -> Unit,
    drag: HomeDragState,
    pager: LauncherPager,
    /** The pager's gesture limits, shared with the pager section's own claim: this overlay is a
     *  sibling of the pager's box in the root, not a child of it, so a touch on the library is
     *  never on that box's hit path and its claim never hears the touch at all — until this
     *  build the library could not be paged out of by swipe, only by the rail's chevron or a
     *  carry. The overlay therefore runs the same claim over its own root, on the same pager
     *  and the same limits, with the pager section's own enablement and start test handed in
     *  below; the two claims can never drive at once, as a pointer lands on one path or the
     *  other, never both (27.b.8.6.4). */
    pageGestures: PageGestureLimits,
    pagerInputEnabled: Boolean,
    workspaceMotion: WorkspacePageMotion?,
    canStartGesture: (androidx.compose.ui.geometry.Offset) -> Boolean,
    onDownwardSwipe: (ShadePanel) -> Unit,
    onOpenLibrary: () -> Unit,
    libraryPlace: LibraryPlace,
    onCarryStart: ((AppEntry) -> Unit)?,
    onCarryFinish: (Boolean) -> Unit,
    homeView: android.view.View,
    geometry: HomeGeometry,
    preset: LayoutPreset,
    windowWidth: Dp,
    bottomSpace: Dp,
    screenCenterShift: Dp,
    homeBackdrop: Backdrop,
    /** Home's backdrop with the dock's own layer laid over it (27.b.8.7.37): what the
     *  library's ground — the frost plate — samples, so the dock, which stands under the
     *  ground again, shows through its frost blurred by the ground's own field, the way
     *  the Duo keeps it. Home's backdrop itself is untouched, so the elements that sample
     *  it directly never refract the dock and the dock can never feed back on itself. */
    groundBackdrop: Backdrop,
    entryProgressNow: (Float) -> Float,
    /** Home's live blur radius, read by the recording counters' probe (27.b.8.7.39): the
     *  gate's own return, so a slow second in the FolioRec line names the radius it stood
     *  at instead of the inputs the radius is read from. Null where the runtime has no
     *  render effects, as at the layers that take it. */
    liveBlurRadius: (() -> Float)?,
    density: Density,
    launcherActivity: MainActivity
) {
    // The App Library over Home (overlay stage 2, every posture): it covers Home's pages and
    // the page controls — nothing of the pages stays sharp above the blur, and the status
    // capsule can no longer collide with the library the way the centred page did. The dock
    // stands under this ground, as it did before 27.b.8.7.35's crossing was struck back in
    // 27.b.8.7.37: on the Duo the dock is under the library, seen through its frost — so
    // the ground's plate samples the dock's own layer too (the groundBackdrop above), and
    // the dock shows through the blur instead of standing over it; the status capsule
    // floats above both.
    // Home itself blurs, live: every layer under the library blurs its own rendering at the
    // panel blur (LauncherScreen's live blur), and the ground over it is a frost tint only
    // (27.b.8.6.7). The library's own elements — its search pill and category cards —
    // carry the glass and float on the blur, as in iOS's App Library. Unfolded, the library is no
    // longer a pane of the workspace: the same overlay stands over both Home pages, its content
    // kept to a column on the right half of the screen, two categories across, the left half left
    // as empty blur — the iPhone's unfolded skeleton. Folded and upright keep a centered body
    // as wide as Home's four app columns, the blur empty on either side of it.
    // Full bleed: this box lives inside Home's window-inset padding (status, the hidden camera's
    // keep-out, the island's strip), so an overlay that merely fills it stops that far short of the
    // screen's edges — on the real device the blur sat visibly inset on the camera side and at the
    // bottom. The overlay's ground is the whole screen: its root measures itself out by the very
    // insets Home's padding is made of and sits on the window's own edges, while the library's
    // elements keep the padding (below) and rest where they rested. The recorded backdrop is
    // sampled by window position, so the blur still lines up with the Home it covers.
    val libraryInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
        .union(rememberHiddenCameraInsets())
    val libraryDensity = density
    val libraryLayoutDirection = LocalLayoutDirection.current
    // The same union read as plain values, the way the full-bleed root below reads it:
    // start and end pad portrait's container, top and bottom become AppLibrary's frame.
    val libraryPadStart = with(libraryDensity) { libraryInsets.getLeft(libraryDensity, libraryLayoutDirection).toDp() }
    val libraryPadEnd = with(libraryDensity) { libraryInsets.getRight(libraryDensity, libraryLayoutDirection).toDp() }
    val libraryPadTop = with(libraryDensity) { libraryInsets.getTop(libraryDensity).toDp() }
    val libraryPadBottom = with(libraryDensity) { libraryInsets.getBottom(libraryDensity).toDp() }
    // An app carried out of a category folder: the folder's window holds the finger and Home's
    // drag has the app, so the overlay only steps aside — faded out, but composed, because the
    // folder is hosted here and closing the overlay would tear its window down mid-carry. It
    // fades back if the carry is cancelled, and closes for real when the app lands.
    val libraryCarrying = drag.active && drag.source?.scope == LIBRARY_CATEGORY_SCOPE
    val libraryCarryAlpha by animateFloatAsState(if (libraryCarrying) 0f else 1f,
        FolioMotion.spring(FolioMotion.Quick), label = "library carry fade")
    // The entry tied to the pull itself: the overlay stands from the pull's first frame
    // (libraryPulling) and its layers draw by entryProgressNow — the pager's own travel —
    // so the library rides in as the pager's next page instead of springing in over a Home
    // left frozen mid-stretch.
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    // The browsing categories, struck at Home's idle and handed to the library as its seed
    // (27.b.8.7.27): the classification used to run only once the library stood, so its
    // boxes arrived a beat after the entry and landed as a second wave of composition over
    // the settling page. Struck here — off the same visible list the library itself strikes,
    // by the same strike — the seed is ready before the first pull, and the library's own
    // computation still settles the same map over it.
    val libraryContext = androidx.compose.ui.platform.LocalContext.current
    val seedVisibleApps = remember(state.apps, state.loading, libraryQuery, libraryPlace.work,
        state.hiddenApps, state.libraryWork, state.profiles) {
        libraryVisibleApps(state, libraryQuery, libraryPlace.work, editing = false)
    }
    val seedCleared by SuggestionsHistory.generation.collectAsStateWithLifecycle()
    val seedBrowsing = state.libraryCategories && libraryQuery.isBlank()
    val seedCategories by produceState<Map<LibraryCategory, List<AppEntry>>?>(null,
        seedVisibleApps, seedBrowsing, seedCleared) {
        value = if (seedBrowsing) categorizeLibraryApps(libraryContext, seedVisibleApps) else null
    }
    if (libraryOpen || libraryPulling) {
        // While the overlay stands, its tiles are the only sources a hold can pick up: Home's
        // cells lie exactly under them and outrank a library tile in the root's hit test, so a
        // hold on a library icon picked the Home app beneath it — or nothing, over an empty
        // cell. FolderPanel's scope discipline, applied to the overlay and restored after it.
        DisposableEffect(drag) {
            drag.activeSourceScope = LIBRARY_OVERLAY_SCOPE
            onDispose { if (drag.activeSourceScope == LIBRARY_OVERLAY_SCOPE) drag.activeSourceScope = null }
        }
        // TEMPORARY (27.b.8.7.35): the backdrop recording counters' probe and their
        // once-a-second line (see FolioRec.kt) — the probe reads the inputs a recording's
        // re-arm could hang on, struck through updated states so it never reads a stale
        // standing. Both go when the re-arm's trigger is struck.
        val recGeometry by rememberUpdatedState(geometry)
        val recOpen by rememberUpdatedState(libraryOpen)
        val recEntry by rememberUpdatedState(entryProgressNow)
        val recRadius by rememberUpdatedState(liveBlurRadius)
        DisposableEffect(Unit) {
            FolioRecCounters.inputProbe = {
                "page=${pager.currentPage} pos=${"%.2f".format(java.util.Locale.US, pager.position)} " +
                    "scrolling=${pager.state.isScrollInProgress} expanded=${recGeometry.expanded} " +
                    "split=${recGeometry.splitColumns} wallRev=${SystemWallpaperCache.revision.intValue} " +
                    "entry=${"%.2f".format(java.util.Locale.US, recEntry(0f))} open=$recOpen " +
                    "radius=${recRadius?.let { "%.1f".format(java.util.Locale.US, it()) } ?: "off"}"
            }
            onDispose { FolioRecCounters.inputProbe = null }
        }
        LaunchedEffect(Unit) {
            FolioRecCounters.stands(libraryOpen, libraryPulling)
            while (true) {
                kotlinx.coroutines.delay(1_000)
                FolioRecCounters.flush()
            }
        }
        // The body's own recorded layer, and the field the header's glass samples
        // (27.b.8.7.1): the library's list records itself into the layer as it draws —
        // its rows and category boxes, never the header, which stands outside the
        // recording, so nothing here samples itself — and the header's pill and round
        // clear button sample Home's backdrop with that layer laid over it, so what
        // scrolls under the pill bends in its lens as it passes. The category boxes
        // stay on Home's backdrop alone: they stand inside the recording, and a box
        // sampling the layer would be sampling itself.
        // TEMPORARY (27.b.8.7.35): the onDraw counts this layer's recordings (FolioRec.kt).
        val libraryBodyBackdrop = rememberLayerBackdrop(onDraw = FolioRecBodyOnDraw)
        val libraryHeaderBackdrop = rememberCombinedBackdrop(homeBackdrop, libraryBodyBackdrop)
        // The frost plate (27.b.8.7.28, optimisation pass two): the field the category boxes
        // refract, with the field blur already struck into it once for the whole window. While
        // the library rides, the field under a box is Home's own backdrop — the wallpaper copy
        // and the pager, nothing that moves as the list scrolls — and the blur's radius is
        // fixed once the entry lands, so the blurred field is one still picture for the whole
        // scroll; the boxes used to strike that same blur again inside every box, every
        // frame (six to eight times over, the first optimisation survey's leading cost). The
        // plate node below draws Home's backdrop through the field blur once and records the
        // drawing into this layer; the boxes sample the layer and strike no field blur of
        // their own. The plate re-records only when Home's backdrop or the radius moves —
        // through the entry's ramp — and stands frozen for the whole scroll after.
        // The frozen half of that sentence is enforced, not hoped for, since 27.b.8.7.33: the
        // plate's recording node is Folio's own (see FrostPlateBackdrop below), and it strikes
        // a recording only when the recording's key — everything the recording is struck from,
        // read in the draw phase — or the plate's size has moved since the last one. The
        // backdrop library's own layer node carries no such gate: it records on every draw,
        // and the draws kept coming through the settled scroll (the pass-five trace's
        // recording frames, alternating one-for-one with the screen's), each one striking the
        // whole window's field and its bake again and uploading the texture anew.
        // The recipe in force, kept standing for the recording below: a recording runs in
        // the draw phase, off composition, so it reads the recipe through this updated
        // state, the way the drag arbiter reads its own standing values.
        val plateRecipe = rememberGlassRecipe()
        val plateRecipeState = rememberUpdatedState(plateRecipe)
        val plateRecipeNow by plateRecipeState
        // The recording's key (27.b.8.7.33): the entry's progress (the field blur's own
        // drive), the panel blur, the recipe's baked blur and the wallpaper copy's revision.
        // The entry and the panel blur are read through their own updated states — the state
        // itself is a copy struck per change, so a lambda that captured it would read a
        // standing from before the change forever — and the rest are read where the key is
        // struck, in the plate node's draw, so a change to any of them redraws the plate and
        // re-strikes the recording. Nothing the list's scroll moves is among them.
        val entryProgressState = rememberUpdatedState(entryProgressNow)
        val panelBlurState = rememberUpdatedState(state.panelBlur)
        val plateRecordKey: () -> PlateRecordKey = remember {
            {
                PlateRecordKey(plateKeyEntry(entryProgressState.value(0f)), panelBlurState.value,
                    plateRecipeState.value.blurDp, SystemWallpaperCache.revision.intValue)
            }
        }
        // The plate's baking layer (27.b.8.7.29, optimisation pass three): the recording
        // carries the recipe's blur struck into it — the blur the boxes used to strike inside
        // their own chains on every frame (the trace's leading cost: not the strike's
        // arithmetic but the offscreen target each pass struck fresh, sixty to eighty
        // allocations a frame with none handed back). The blur is linear, so it commutes
        // with the field blur the drawing wears, and struck here, once per recording, it
        // leaves a box's own chain with its lens alone. The recipe's vibrancy rode in the
        // bake too until 27.b.8.7.33: it rides at the tail of the boxes' fused lens now,
        // and the bake strikes it only on a runtime without runtime shaders, where no fused
        // lens runs (the bake reads the same support test, so the two never part). The
        // split is clean because the layer node's draw is two passes, not one:
        // the content goes to the screen as it always did, and the recording is struck
        // afterwards, through the backdrop's own draw — so the bake stands in the recording
        // alone, through this scratch layer, and the plate's drawing on the screen, the
        // ground the eye meets under the frost, is 27.b.8.7.28's strike for strike. On a
        // runtime without render effects there is nothing to bake with, and the recording
        // is the plain drawing, as it was.
        val plateBakeLayer = rememberGraphicsLayer()
        // The plate's screen layer (27.b.8.7.37): the plate's node strikes the field into
        // it under the same gate as the sampling recording, and composites it on every
        // other frame — the screen's own draw of the field blur no longer runs per frame
        // (see FrostPlateNode).
        val plateScreenLayer = rememberGraphicsLayer()
        val libraryFrostPlate = rememberFrostPlateBackdrop(onDraw = plateBake@{
            if (!isRenderEffectSupported()) { drawContent(); return@plateBake }
            val layerWidth = size.width.roundToInt()
            val layerHeight = size.height.roundToInt()
            if (layerWidth <= 0 || layerHeight <= 0) { drawContent(); return@plateBake }
            val nodeDensity = drawContext.density
            plateBakeLayer.renderEffect = folioPlateBakeEffect(plateRecipeNow.blurDp.dp.toPx(),
                bakeVibrancy = !isRuntimeShaderSupported())
            plateBakeLayer.record(IntSize(layerWidth, layerHeight)) {
                drawContext.density = nodeDensity
                this@plateBake.drawContent()
            }
            drawLayer(plateBakeLayer)
        })
        // The field blur's radius, in pixels, read in the draw phase: the ground's own old
        // strength, the settled radius the live blur wears everywhere else — the plate
        // strikes it into the field, and the header's glass (which keeps its own prepend,
        // sampling the combined field instead) reads the same strike. It stands at the
        // settled value whenever the library stands or travels (27.b.8.11.56): a radius
        // that followed the entry would strike the plate's one recording nearly sharp
        // at the travel's start and the frozen plate would wear it for the whole stand.
        val libraryFieldBlurRadius: () -> Float = {
            if (entryProgressNow(0f) > 0f) with(density) { (state.panelBlur * 13.5f).dp.toPx() } else 0f
        }
        Box(Modifier.fillMaxSize()
            .layout { measurable, constraints ->
                val left = libraryInsets.getLeft(libraryDensity, libraryLayoutDirection)
                val right = libraryInsets.getRight(libraryDensity, libraryLayoutDirection)
                val top = libraryInsets.getTop(libraryDensity)
                val bottom = libraryInsets.getBottom(libraryDensity)
                val width = constraints.maxWidth + left + right
                val height = constraints.maxHeight + top + bottom
                val placeable = measurable.measure(constraints.copy(
                    minWidth = width, maxWidth = width, minHeight = height, maxHeight = height))
                // Report Home's size, so nothing around the overlay moves; the content itself is
                // the full window, placed back over the window's own top-left corner.
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-left, -top) }
            }
            .graphicsLayer { alpha = libraryCarryAlpha }
            .semantics { stateDescription = launcherActivity.getString(R.string.all_apps)
                // Polite: TalkBack says the library is showing, without cutting off what it was reading.
                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }
            .testTag("library-page")
            // The pager's own gesture claim, run over the overlay's root (see pageGestures
            // above): a horizontal swipe anywhere on the library — ground, boxes, list —
            // turns the pager back to the last Home page on the pager's own spring, the way
            // the same swipe turns any page. The claim only hears the touch in the initial
            // pass and consumes nothing before the axis is struck, so taps still land on the
            // tiles, a vertical drag still scrolls the list, and a hold still picks an app
            // up; a downward pull is the shade's only from the window's top strip, as the
            // pager section's own in-library arbitration has it, and lower down it is the
            // list's. A release that lands on the library's own page is an entry completed,
            // however the finger arrived there.
            .onePageGestures(pager.state, pageGestures, motion = workspaceMotion,
                enabled = pagerInputEnabled,
                canStartDownwardSwipe = { point -> point.y < with(density) { 40.dp.toPx() } },
                canStartGesture = canStartGesture,
                onDownwardSwipe = onDownwardSwipe,
                onTrailingOverscroll = onOpenLibrary,
                // The library's claim arbitrates patiently (27.b.8.6.5): a return swipe here
                // begins on the library's own list — on the inner screens the list is nearly
                // the whole window — and the single-sample arbitration gave those swipes to
                // the list or dropped them as taken, so only a swipe begun on the empty
                // ground (the cover's wide margin) ever turned the page back.
                patientAxis = true)) {
            // The postures the Duo's library was swept in (2026-12-01): the cover's column
            // keeps to the left with the status ring's strip left empty on the right, the
            // wide layouts gather right, and the upright inner screen centres its column.
            val libraryCoverPosture = !geometry.expanded && !geometry.splitColumns && windowWidth < 600.dp
            // The ground's tint is the ground's own (27.b.8.7.33): a fixed measure, the
            // shipped tint the recipe itself bakes at, and not the Glass Lab's tint knob —
            // the knob settles the glass elements (the boxes, the pill, the dock, the
            // capsule, the search field), and the ground under them is not an element: on
            // the device, raising the lab's tint washed the library's whole ground with it,
            // the background's frost deepening behind the very glass being settled. The
            // ground keeps the value it shipped at, whatever the knob does.
            val libraryGroundTint = Glass
            // A tap on the blur, anywhere the library's elements are not, goes nowhere:
            // the library is a page of the pager now, and a page does not dismiss itself
            // when its empty ground is tapped — the page swipe back is how it closes
            // (27.b.8.6.3: Back no longer closes it either). The tap is still taken here,
            // so it cannot land on the Home beneath the blur, and it still puts the
            // search's focus down, as a tap outside a field does.
            // The ground (27.b.8.6.7): a frost tint and nothing else, over the whole
            // window. The recorded ground is gone from the screen altogether — it drew
            // Home's recorded field blurred inside the body's span while everything
            // outside the span blurred itself live, and the two blurs never matched:
            // a step stood where they met beside the unfolded library's page, beside
            // the cover's rail dock and at the upright body's edges, and the recorded
            // draw's settled stretch (a twentieth past its size, kept after landing to
            // push the blur's weak rim off the screen) pulled the field below the
            // window's centre down with it, so the background sat lower than the
            // wallpaper it copied. Now every span of the field under the library is
            // the one live blur (LauncherScreen's, at the panel strength over 13.5 dp
            // since 27.b.8.7.7), and this ground only lays the library's frost over it — the
            // palette glass at the ground's own fixed tint (27.b.8.7.33: the tint knob is the
            // elements', not the ground's) — deepening with the entry on the alpha ramp the ground
            // has always had. A uniform tint has no span, no scale and no edge, so
            // there is no boundary left for a step to stand on and nothing that can
            // pull the field out of place. The Duo's ground never brightens: the
            // slight darkening measured there is what the blur itself does to a bright
            // scene, so the ground takes no vibrancy — that lift belongs to the glass
            // elements — and no added shade past this frost (2026-12-01). The library's
            // elements keep their shared glass recipe (the pill, the boxes, the clear
            // button); they sample Home's own backdrop now and lay this ground's old
            // blur under the recipe themselves (AppLibrary's backdropBlurRadius), so
            // what they refract is the field they always showed.
            // The frost plate, drawn where the ground stands (27.b.8.7.28): Home's backdrop
            // through the field blur, recorded into the plate layer on its way to the screen —
            // the recording rides outside the sampling draw, so the layer holds the struck
            // field itself. The recording carries the recipe's vibrancy and blur with it
            // since 27.b.8.7.29 (the backdrop's own draw, above); this drawing does not —
            // what stands on the screen here is the field, blurred once, as it was. The plate is drawn, never hidden behind an alpha: it stands in
            // the ground's own place, on the ground's own alpha ramp, and the ground's frost
            // (the box below) lays over it, so the stack the eye meets is the field, blurred
            // once, under the frost — where before it was the same field blurred inside
            // every element that sampled it. It takes no rim and no shadow: it is a field,
            // not a surface. On a runtime without render effects there is no struck field
            // to record, and the plate draws nothing — the elements fall back to their flat
            // fills there, as they always have, and never sample it.
            // What the plate samples is the ground's backdrop (27.b.8.7.37): Home's field
            // with the dock's own layer over it, so the dock standing under the ground
            // shows through this frost — and since this build the plate's node strikes
            // that drawing into its own screen layer under the recording's gate and only
            // composites it afterwards: the FolioRec counters cleared every layer's
            // recording through a settled scroll, yet the trace's per-frame full-window
            // work stood — it was this backdrop draw itself, running the field blur live
            // on every frame the scrolling body redrew, outside the gate. The drawing
            // below is now the node's recorded content, not its per-frame work.
            Box(Modifier.fillMaxSize()
                .graphicsLayer { alpha = entryProgressNow(110.dp.toPx()) }
                .frostPlate(libraryFrostPlate, plateRecordKey, plateScreenLayer)
                .then(if (isRenderEffectSupported() && GlassLab.plateDrawBackdrop) Modifier.drawBackdrop(groundBackdrop,
                    shape = { androidx.compose.ui.graphics.RectangleShape },
                    effects = { val radius = libraryFieldBlurRadius(); if (radius > .5f) blur(radius) },
                    highlight = { com.kyant.backdrop.highlight.Highlight(width = .5.dp, blurRadius = .5.dp, alpha = 0f,
                        style = com.kyant.backdrop.highlight.HighlightStyle.Default(color = Color.White,
                            blendMode = androidx.compose.ui.graphics.BlendMode.Plus, angle = 90f, falloff = 3f)) },
                    shadow = null)
                else Modifier))
            Box(Modifier.fillMaxSize()
                .graphicsLayer { alpha = entryProgressNow(110.dp.toPx()) }
                .then(if (isRenderEffectSupported()) Modifier.background(
                    libraryGroundTint.copy(alpha = GlassLab.BAKED_TINT_ALPHA))
                // No render effects on this runtime: a plain dim stands in for the blur.
                else Modifier.background(Color.Black.copy(alpha = .45f)))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    focus.clearFocus()
                })
            // Portrait's body sits in a container padded sideways by the very insets
            // Home's box is padded by, so the body centers in the same box Home's page
            // centers in and the one upright shift Home applies then lands it on the
            // screen's center. The padding is struck from the union's raw values (above),
            // not the windowInsetsPadding form: Home's box has already consumed those
            // insets for this subtree, so the form would apply nothing. Top and bottom are
            // NOT padded here any more: the library's list runs the window's full height,
            // and the vertical frame is AppLibrary's own (frameTop / frameBottom below).
            // Unfolded and split keep the full-bleed root itself as their frame.
            Box(Modifier.fillMaxSize().then(if (!geometry.expanded && !geometry.splitColumns)
                Modifier.padding(start = libraryPadStart, end = libraryPadEnd) else Modifier)) {
            // (The cover posture is struck above, with the ground's frost.)
            val libraryWidePosture = geometry.expanded || geometry.splitColumns
            AppLibrary(state, libraryQuery, onLibraryQueryChange, onLaunch, model::setPinned,
                onActions = onActions, modifier = (if (geometry.expanded)
                    // Unfolded, the body keeps to a column on the right of the screen: the blur
                    // ground still covers the whole window, only the content gathers right. Its
                    // width is the Duo's struck column, set at the end of the chain below like
                    // the other postures' — no longer a share of the window (27.b.8.7.46).
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                    else if (geometry.splitColumns) Modifier.fillMaxSize()
                    // Portrait: the body gathers in the middle (its width is set at the end of
                    // the chain, inside the edge margins), centered in the container above —
                    // the same inset-padded box Home's page centers in — with the same single
                    // upright shift Home applies on top of that centering. The two cancel the
                    // same way they cancel for the grid and the dock bar, in either rotation:
                    // the per-side insets and the shift struck from them flip together.
                    else if (libraryCoverPosture) Modifier.align(Alignment.CenterStart).fillMaxHeight()
                    else Modifier.align(Alignment.Center).fillMaxHeight().offset(x = screenCenterShift))
                    .graphicsLayer {
                        // The body rides the pager's travel exactly as the next page does:
                        // one stride out while the pager rests on the last Home page, in
                        // place when it seats on the library's page — the drag, the settle
                        // and the walk back all read by the pager's own position, so the
                        // entry and the exit are the page turn itself, forward and back.
                        // No fade and no scale of its own: a page neither fades nor swells
                        // as it lands (the old .96 → 1 read on device as the library — and
                        // the ground's home with it — swelling as it landed).
                        translationX = (1f - entryProgressNow(110.dp.toPx())) * entryStride.toPx()
                    }
                    // Unfolded and split keep the elements padded sideways by Home's
                    // insets here in the chain, as they always have. Portrait does not: its
                    // container above already wears those insets, the way Home's box wears
                    // them, and a second helping here would move the body off the center
                    // the container struck. The vertical insets are nobody's padding now:
                    // they reach AppLibrary as its frame (frameTop / frameBottom below).
                    .then(if (!geometry.expanded && !geometry.splitColumns) Modifier
                        else Modifier.windowInsetsPadding(libraryInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal)))
                    // The same margin on both sides in every posture, like Home (the spans-window
                    // form): the capsule needs no lane kept clear of an overlay that covers it.
                    .padding(libraryEdges(false, preset.dockWidth, state.leftHanded, spansWindow = true))
                    // On the cover the Duo's column starts about 4.3% of the width in — the
                    // edge margin plus this brings the body's left edge to that measure.
                    .then(if (libraryCoverPosture) Modifier.padding(start = 4.dp) else Modifier)
                    // Unfolded with the rail down the end edge, the column also stops short of
                    // the rail's lane (its dock width plus the edge gap — together with the
                    // margin above, libraryEdges' own rail measure), so no card slides under it.
                    .then(if (geometry.expanded && !state.leftHanded)
                        Modifier.padding(end = (preset.dockWidth + 12f).dp) else Modifier)
                    // Portrait: inside the insets and the edge margins, the body is exactly as
                    // wide as Home's four app columns (four column pitches). The search field,
                    // the category cards and the A–Z list all live in this one body, so they
                    // narrow together and the blur stands empty on both sides.
                    .then(if (libraryCoverPosture) Modifier.width(333.2.dp) // the Duo's cover column, restruck by the slot sweep (27.b.8.7.46): 333.2 pt, a fixed measure
                        else if (geometry.expanded) Modifier.width(334.1.dp) // the Duo's unfolded column, the same sweep: 334.1 pt, a fixed measure
                        else if (!geometry.splitColumns)
                        Modifier.width((4f * geometry.cellWidth).dp) else Modifier),
                // Its tiles register against the Home page underneath, the page a drag out of the
                // library lands on when the overlay closes — the last Home page, never the
                // library's slot the pager may be seated on.
                drag = drag, page = pager.currentPage.coerceAtMost(homePages - 1), onLaunchFrom = onLaunchFrom,
                onTurnOnWork = { model.turnOnWork(it) }, place = libraryPlace, overlay = true,
                // The same pick-up as carrying an app out of a Home folder, and the same end:
                // Home takes the drop, the category closes either way, and the overlay itself
                // only closes once the app has landed (on a cancel it fades back instead).
                onCarryStart = onCarryStart,
                onCarryFinish = onCarryFinish,
                homeRootOnScreen = { val at = IntArray(2); homeView.getLocationOnScreen(at)
                    androidx.compose.ui.geometry.Offset(at[0].toFloat(), at[1].toFloat()) },
                dragScope = LIBRARY_OVERLAY_SCOPE,
                // Home's own backdrop, sharp: the elements lay the ground's old blur
                // under their recipe themselves now (27.b.8.6.7), at the ground's own
                // strength, read in their draw phase as the ground read it in its own.
                backdrop = homeBackdrop,
                backdropBlurRadius = libraryFieldBlurRadius,
                bodyBackdrop = libraryBodyBackdrop,
                headerBackdrop = libraryHeaderBackdrop,
                // The frost plate (above): the field with its blur already struck, which
                // the category boxes sample in place of Home's sharp backdrop.
                boxBackdrop = libraryFrostPlate,
                // The categories struck at Home's idle (above).
                categoriesSeed = seedCategories,
                // Two categories across in every posture, however wide the window measures
                // (the Duo's upright library runs two across too, not the width's own count).
                columnCount = 2,
                // The vertical frame the rows rest inside: the window's own insets, the
                // breathing room the body used to take as top padding, and at the bottom
                // the room Home's controls (the strip and the dock bar) take. The per-posture
                // term lands the search pill where the Duo's rests — about 88 dp from the top
                // upright, 56 across, 59 on the cover — against this device's insets, and the
                // header gap leaves the Duo's rest between the pill and the first row
                // (about 29 dp upright, 35 on the cover; device sweep, 2026-12-01).
                frameTop = libraryPadTop + FolioSpace.LARGE.dp + when {
                    libraryCoverPosture -> (-27).dp
                    libraryWidePosture -> (-25).dp
                    else -> 42.dp
                },
                headerGap = if (libraryCoverPosture) 23.dp else 17.dp,
                frameBottom = libraryPadBottom + bottomSpace)
            }
        }
    }
}

/**
 * Everything the frost plate's recording is struck from (27.b.8.7.33): the entry's progress,
 * which drives the field blur's radius; the panel blur behind that radius; the recipe's blur,
 * which the bake strikes; and the wallpaper copy's revision, which stands for the field itself
 * changing hands. The plate's node reads the key in its draw (see [plateRecordKey]'s striking
 * in the overlay) and re-strikes the recording only when the key — or the plate's size — has
 * moved since the last recording. Nothing the library list's scroll moves is in the key, so
 * through a settled scroll the recording stands.
 */
private data class PlateRecordKey(val entry: Float, val panelBlur: Float,
    val recipeBlurDp: Float, val wallpaperRevision: Int)

/**
 * The key's entry, struck in tenths (27.b.8.7.39, the entry-travel survey): of everything
 * the plate strikes, only the field blur's radius followed the entry, and the entry moves
 * on every frame of the travel — so an unstepped key re-struck the whole window's field
 * twice a frame (the screen strike and the bake's) and set every box's lens running after
 * it, for a radius that moves by less than a tenth of itself between frames. Stepped, a
 * travel struck about eleven times instead of once a frame, and each strike still read
 * the moment's own radius and backdrop, so the field between strikes was at most a tenth
 * stale — a lag the field already wears, its pager half re-recording but a few times a
 * second under its blur. The last step is the seat itself: the share reaches exactly one
 * on the slot, the step to one strikes, and the settled field is the field it always was.
 * Since 27.b.8.11.56 the radius no longer follows the entry — it stands at its settled
 * value through the travel — so nothing the recording strikes from moves through the
 * travel, and the key stands at the seat's own step for the whole travel: the plate
 * strikes once, reading the settled radius, and the plate's own alpha ramp carries the
 * travel's fade. At the seat and at rest the stepped key stands as it did.
 */
private fun plateKeyEntry(entry: Float): Float =
    if (entry > 0f && entry < 1f) 1f else (entry * 10f).roundToInt() / 10f

/**
 * The frost plate's backdrop (27.b.8.7.33): the backdrop library's layer backdrop, kept by
 * Folio — the same recorded layer, the same window-coordinates keeping, the same sampling
 * draw — because the library's node records on every draw with no gate of its own, and the
 * gate is the whole point here (see [FrostPlateNode]). The one liberty: the library applies
 * the inverse of a consumer's layer block when sampling, and the plate's only consumers —
 * the category boxes — composite plainly and pass no block, so no inverse is struck here;
 * a future consumer that transforms itself as it samples would need that piece back.
 */
@Stable
private class FrostPlateBackdrop(
    val graphicsLayer: GraphicsLayer,
    val onDraw: ContentDrawScope.() -> Unit,
    /** The standing's density, read where the backdrop is remembered (the panel picture's
     *  way in MainActivity): a node cannot read the composition's density as it draws, so the
     *  recording strikes at this one. */
    val density: Density,
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true
    var layerCoordinates: LayoutCoordinates? by mutableStateOf(null)

    override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?) {
        val coordinates = coordinates ?: return
        val layerCoordinates = layerCoordinates ?: return
        withTransform({
            val offset = try {
                layerCoordinates.localPositionOf(coordinates)
            } catch (_: Exception) {
                coordinates.positionInWindow() - layerCoordinates.positionInWindow()
            }
            translate(-offset.x, -offset.y)
        }) {
            drawLayer(graphicsLayer)
        }
    }
}

/** The plate's backdrop, remembered the way the library's own is: a fresh layer per standing. */
@Composable
private fun rememberFrostPlateBackdrop(onDraw: ContentDrawScope.() -> Unit): FrostPlateBackdrop {
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    return remember(layer, onDraw, density) { FrostPlateBackdrop(layer, onDraw, density) }
}

/** Stands the plate's recording node on a box (see [FrostPlateNode]). */
private fun Modifier.frostPlate(backdrop: FrostPlateBackdrop, recordKey: () -> PlateRecordKey,
    screenLayer: GraphicsLayer): Modifier =
    this then FrostPlateElement(backdrop, recordKey, screenLayer)

private class FrostPlateElement(
    val backdrop: FrostPlateBackdrop,
    val recordKey: () -> PlateRecordKey,
    val screenLayer: GraphicsLayer,
) : ModifierNodeElement<FrostPlateNode>() {
    override fun create(): FrostPlateNode = FrostPlateNode(backdrop, recordKey, screenLayer)

    override fun update(node: FrostPlateNode) {
        if (node.backdrop != backdrop) {
            node.backdrop.layerCoordinates = null
            node.backdrop = backdrop
        }
        node.recordKey = recordKey
        node.screenLayer = screenLayer
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "frostPlate"
        properties["backdrop"] = backdrop
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FrostPlateElement) return false
        if (backdrop != other.backdrop) return false
        if (recordKey != other.recordKey) return false
        if (screenLayer != other.screenLayer) return false
        return true
    }

    override fun hashCode(): Int {
        var result = backdrop.hashCode()
        result = 31 * result + recordKey.hashCode()
        result = 31 * result + screenLayer.hashCode()
        return result
    }
}

/**
 * The plate's recording node: the recording is struck only when the recording's key or the
 * plate's size has moved since the last strike. The library's node records unconditionally,
 * and through a settled scroll its draws kept coming (the pass-five trace's recording
 * frames), each re-striking the whole window's field and its bake and uploading the texture
 * anew beside the screen's own frame. Gated, the entry's ramp still re-strikes every
 * frame — the key rides the entry's progress — and the settled scroll strikes none.
 *
 * Since 27.b.8.7.37 the screen's own drawing stands under the same gate. The FolioRec
 * counters cleared every layer's recording through a settled scroll, yet the traces kept a
 * per-frame full-window cost: it was the plate box's backdrop draw itself — the field blur
 * struck live on every frame the scrolling body redrew, outside any gate, because a
 * backdrop draw runs whenever its node draws. So on a strike the content is recorded into
 * the plate's own screen layer first, and every other draw only composites that layer:
 * the scrolling body's redraws reach this node and cost a layer composite, nothing more.
 * The layer is the plate's own, struck at the plate's size, so the body's redraws can
 * never invalidate it — only the key or the size can. On a runtime without render effects
 * there is no struck field to freeze, and the node draws its (empty) content as it always
 * did, the recording behind the same gate.
 */
private class FrostPlateNode(
    var backdrop: FrostPlateBackdrop,
    var recordKey: () -> PlateRecordKey,
    var screenLayer: GraphicsLayer,
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {
    private var lastKey: PlateRecordKey? = null
    private var lastSize: IntSize = IntSize.Zero

    override fun ContentDrawScope.draw() {
        // TEMPORARY (27.b.8.7.37): every draw of this node, struck or composited, for the
        // FolioRec lines — plateDraw against plate is the freeze's own evidence.
        FolioRecCounters.notePlateDraw()
        val key = recordKey()
        val sizeNow = size.toIntSize()
        val moved = key != lastKey || sizeNow != lastSize
        if (!isRenderEffectSupported()) {
            drawContent()
            if (moved) strikeRecording(key, sizeNow)
            return
        }
        if (moved) {
            // The screen's strike: the content — the ground backdrop's draw behind this
            // node — recorded into the plate's screen layer at the plate's size.
            screenLayer.record(sizeNow) { this@draw.drawContent() }
            strikeRecording(key, sizeNow)
        }
        // The plate's screen layer (27.b.8.11.54, diagnostic): the switch stands on in
        // this build; flip it off to test whether that layer is the full-window texture
        // uploaded once a frame through a library scroll, once the wallpaper's and the
        // pager's own tests have run. The recording above still strikes when the key or
        // the size moves; only the compositing is skipped.
        if (GlassLab.plateScreenLayer) drawLayer(screenLayer)
    }

    /** The sampling recording the category boxes read, struck as it always was: the
     *  backdrop's own draw (the bake) at the standing's density, behind the key's gate. */
    private fun ContentDrawScope.strikeRecording(key: PlateRecordKey, sizeNow: IntSize) {
        // TEMPORARY (27.b.8.7.35): the plate's own count for the FolioRec lines, with
        // the key fields that moved (see FolioRec.kt).
        FolioRecCounters.notePlate(plateKeyChanges(lastKey, key, sizeNow != lastSize))
        val layer = backdrop.graphicsLayer
        val nodeDensity = backdrop.density
        layer.record(sizeNow) {
            val previousDensity = drawContext.density
            drawContext.density = nodeDensity
            try {
                backdrop.onDraw(this@strikeRecording)
            } finally {
                drawContext.density = previousDensity
            }
        }
        lastKey = key
        lastSize = sizeNow
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) backdrop.layerCoordinates = coordinates
    }

    override fun onDetach() {
        backdrop.layerCoordinates = null
    }
}

/** TEMPORARY (27.b.8.7.35): the names of a plate key's fields that moved between two
 *  recordings — the FolioRec ARM line's evidence for what re-struck the plate. */
private fun plateKeyChanges(previous: PlateRecordKey?, key: PlateRecordKey, sizeMoved: Boolean): String {
    if (previous == null) return if (sizeMoved) "first+size" else "first"
    val parts = mutableListOf<String>()
    if (previous.entry != key.entry) parts += "entry"
    if (previous.panelBlur != key.panelBlur) parts += "panelBlur"
    if (previous.recipeBlurDp != key.recipeBlurDp) parts += "recipeBlur"
    if (previous.wallpaperRevision != key.wallpaperRevision) parts += "wallpaperRevision"
    if (sizeMoved) parts += "size"
    return parts.joinToString("+")
}
