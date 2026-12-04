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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.isRenderEffectSupported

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
    entryProgressNow: (Float) -> Float,
    density: Density,
    launcherActivity: MainActivity
) {
    // The App Library over Home (overlay stage 2, every posture): the last child of Home's box, so
    // it covers the rail, the dock and the page controls — nothing of Home stays sharp above the blur,
    // and the status capsule can no longer collide with the library the way the centred page did.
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
        .union(rememberSideIslandInsets(state.island &&
            androidx.compose.ui.platform.LocalConfiguration.current.fitsRegularHomeLayout().not()))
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
    // Whether the library stands: open, or riding in on the pager's travel.
    val standing = libraryOpen || libraryPulling
    // The library is struck a page early (27.b.8.7.27): seated on the last Home page — the
    // page the library's own slot follows — the overlay composes, lays out and makes its
    // first recording, placed a full window past the edge where nothing of it can be seen
    // or touched, so the pull that opens it meets a library already built instead of paying
    // the whole first composition, the first layout and the first recording on its first
    // frame. Nothing of the standing library's conduct runs while it only stands by — no
    // gesture claim, no drag scope, no semantics, no folder window — and the two pieces
    // that outlive a composition are put down when the library closes, exactly as its
    // leaving used to put them down: the search's focus (and the keyboard it holds up) and
    // the rail's search signal.
    val standingBy = !standing && homePages >= 1 && pager.currentPage >= homePages - 1
    LaunchedEffect(standing) {
        if (!standing) {
            focus.clearFocus()
            LibrarySearchSignal.active = false
        }
    }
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
    if (standing || standingBy) {
        // While the overlay stands, its tiles are the only sources a hold can pick up: Home's
        // cells lie exactly under them and outrank a library tile in the root's hit test, so a
        // hold on a library icon picked the Home app beneath it — or nothing, over an empty
        // cell. FolderPanel's scope discipline, applied to the overlay and restored after it.
        // It runs only while the library stands: a library standing by on the last Home page
        // leaves Home's own holds exactly as they were.
        if (standing) DisposableEffect(drag) {
            drag.activeSourceScope = LIBRARY_OVERLAY_SCOPE
            onDispose { if (drag.activeSourceScope == LIBRARY_OVERLAY_SCOPE) drag.activeSourceScope = null }
        }
        // The body's own recorded layer, and the field the header's glass samples
        // (27.b.8.7.1): the library's list records itself into the layer as it draws —
        // its rows and category boxes, never the header, which stands outside the
        // recording, so nothing here samples itself — and the header's pill and round
        // clear button sample Home's backdrop with that layer laid over it, so what
        // scrolls under the pill bends in its lens as it passes. The category boxes
        // stay on Home's backdrop alone: they stand inside the recording, and a box
        // sampling the layer would be sampling itself.
        val libraryBodyBackdrop = rememberLayerBackdrop()
        val libraryHeaderBackdrop = rememberCombinedBackdrop(homeBackdrop, libraryBodyBackdrop)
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
                // the full window, placed back over the window's own top-left corner. Standing
                // by, it is placed a full window past the edge instead (27.b.8.7.27): composed,
                // laid out and recorded, and neither seen nor touched.
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(if (standing) -left else width, -top)
                }
            }
            .graphicsLayer { alpha = libraryCarryAlpha }
            .then(if (standing) Modifier.semantics { stateDescription = launcherActivity.getString(R.string.all_apps)
                // Polite: TalkBack says the library is showing, without cutting off what it was reading.
                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }
                .testTag("library-page") else Modifier)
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
            .then(if (standing) Modifier.onePageGestures(pager.state, pageGestures, motion = workspaceMotion,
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
                patientAxis = true) else Modifier)) {
            // The postures the Duo's library was swept in (2026-12-01): the cover's column
            // keeps to the left with the status ring's strip left empty on the right, the
            // wide layouts gather right, and the upright inner screen centres its column.
            val libraryCoverPosture = !geometry.expanded && !geometry.splitColumns && windowWidth < 600.dp
            // The ground's frost (27.b.8.6.7): the palette glass at the recipe's own tint
            // strength — the frost the library's elements themselves wear — read here in
            // the body, the way every composable read in this file is taken.
            val libraryGlassRecipe = rememberGlassRecipe()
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
            // palette glass at the recipe's tint strength, the frost the elements
            // themselves wear — deepening with the entry on the alpha ramp the ground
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
            Box(Modifier.fillMaxSize()
                .graphicsLayer { alpha = entryProgressNow(110.dp.toPx()) }
                .then(if (isRenderEffectSupported()) Modifier.background(
                    libraryGroundTint.copy(alpha = libraryGlassRecipe.tintAlpha ?: GlassLab.BAKED_TINT_ALPHA))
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
                    // Unfolded, the body keeps to a column on the right half of the screen: the
                    // blur ground still covers the whole window, only the content gathers right.
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                        .fillMaxWidth(EXPANDED_LIBRARY_COLUMN_FRACTION)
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
                    .then(if (geometry.expanded && state.verticalStatus && !state.leftHanded)
                        Modifier.padding(end = (preset.dockWidth + 12f).dp) else Modifier)
                    // Portrait: inside the insets and the edge margins, the body is exactly as
                    // wide as Home's four app columns (four column pitches). The search field,
                    // the category cards and the A–Z list all live in this one body, so they
                    // narrow together and the blur stands empty on both sides.
                    .then(if (libraryCoverPosture) Modifier.width(337.dp) // the Duo's cover column: 337 pt, a fixed measure
                        else if (!geometry.expanded && !geometry.splitColumns)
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
                backdropBlurRadius = { with(density) { (state.panelBlur * 13.5f * entryProgressNow(0f)).dp.toPx() } },
                bodyBackdrop = libraryBodyBackdrop,
                headerBackdrop = libraryHeaderBackdrop,
                // The categories struck at Home's idle (above), and whether the library
                // stands: while it only stands by, its folder window stays down.
                categoriesSeed = seedCategories,
                presented = standing,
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
