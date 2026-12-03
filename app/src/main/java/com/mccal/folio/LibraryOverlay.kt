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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.isRenderEffectSupported

/** The library ground's clip (27.b.8.6.5 unfolded; every posture 27.b.8.6.6): the span of
 *  the window the library's body stands in, handed in as the span's left and right edges
 *  in dp from the window's left, at the window's full height. The ground draws only
 *  inside the span; outside it, what stands there blurs itself, live, at the ground's
 *  own strength (LauncherScreen's live blur), so the whole field under the library is
 *  one blur by one measure — the recorded field's blur gave out within a kernel's width
 *  of the recorded layer's left edge, which is where the cover's and the upright
 *  screen's left rim stayed sharp under the library and where the recorded field met
 *  the rest at a visible step. The clip stands outside the ground's recording, so the
 *  recorded layer the body's glass samples keeps the whole field exactly as before;
 *  only the screen draw is kept to the span. */
private class LibraryBodyClip(private val leftDp: Float, private val rightDp: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: Density): androidx.compose.ui.graphics.Outline {
        val left = with(density) { leftDp.dp.toPx() }.coerceIn(0f, size.width)
        val right = with(density) { rightDp.dp.toPx() }.coerceIn(left, size.width)
        return androidx.compose.ui.graphics.Outline.Rectangle(androidx.compose.ui.geometry.Rect(left, 0f, right, size.height))
    }
}

// The App Library overlay, cut out of LauncherScreen's one large composition (section split S3): the blurred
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
    // Home itself blurs: the recorded layer the rail and the dock already sample, at the panel blur
    // the other overlays use. The library's own elements — its search pill and category cards —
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
    if (libraryOpen || libraryPulling) {
        // While the overlay stands, its tiles are the only sources a hold can pick up: Home's
        // cells lie exactly under them and outrank a library tile in the root's hit test, so a
        // hold on a library icon picked the Home app beneath it — or nothing, over an empty
        // cell. FolderPanel's scope discipline, applied to the overlay and restored after it.
        DisposableEffect(drag) {
            drag.activeSourceScope = LIBRARY_OVERLAY_SCOPE
            onDispose { if (drag.activeSourceScope == LIBRARY_OVERLAY_SCOPE) drag.activeSourceScope = null }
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
            // The blurred ground, recorded as a layer so the library's own glass elements
            // (the category boxes, the search pill) refract this field — already blurred,
            // as the Duo's do — instead of the sharp Home underneath it.
            val libraryBackdrop = rememberLayerBackdrop()
            // The postures the Duo's library was swept in (2026-12-01): the cover's column
            // keeps to the left with the status ring's strip left empty on the right, the
            // wide layouts gather right, and the upright inner screen centres its column.
            val libraryCoverPosture = !geometry.expanded && !geometry.splitColumns && windowWidth < 600.dp
            // The span of the window the ground draws in (27.b.8.6.6): the library body's
            // own span in every posture — unfolded, the end column the body's CenterEnd
            // alignment takes; on the cover, from the window's left edge over the body's
            // column (its inset, the 16 dp edge margin, the 4 dp the Duo's column starts
            // in by, its 337 dp, the far margin, and a breath of field past it); upright,
            // the centred column of four app columns with its two edge margins and the
            // same breath on both sides, centred where the body centres — in the inset
            // container, under the one upright shift. Split columns take the whole
            // window as their body and keep the whole ground, and on a runtime without
            // render effects there is no live blur outside the span to meet, so the
            // ground covers the window as it always has.
            val groundClip = if (isRenderEffectSupported() && !geometry.splitColumns) Modifier.clip(when {
                geometry.expanded -> LibraryBodyClip(
                    windowWidth.value * (1f - EXPANDED_LIBRARY_COLUMN_FRACTION), windowWidth.value)
                libraryCoverPosture -> LibraryBodyClip(0f,
                    libraryPadStart.value + 16f + 4f + 337f + 16f + 12f)
                else -> {
                    val bodySpan = 4f * geometry.cellWidth + 32f
                    val bodyLeft = libraryPadStart.value +
                        (windowWidth.value - libraryPadStart.value - libraryPadEnd.value - bodySpan) / 2f +
                        screenCenterShift.value
                    LibraryBodyClip((bodyLeft - 12f).coerceAtLeast(0f),
                        (bodyLeft + bodySpan + 12f).coerceAtMost(windowWidth.value))
                }
            }) else Modifier
            // A tap on the blur, anywhere the library's elements are not, goes nowhere:
            // the library is a page of the pager now, and a page does not dismiss itself
            // when its empty ground is tapped — the page swipe back is how it closes
            // (27.b.8.6.3: Back no longer closes it either). The tap is still taken here,
            // so it cannot land on the Home beneath the blur, and it still puts the
            // search's focus down, as a tap outside a field does.
            // The Duo's ground never brightens: the slight darkening measured there is
            // what the blur itself does to a bright scene, so the ground takes no vibrancy
            // — that lift belongs to the glass elements — and no added shade (2026-12-01).
            Box(Modifier.fillMaxSize()
                // The ground keeps to the span the library's body stands in, in every
                // posture (27.b.8.6.5 unfolded; 27.b.8.6.6 all — the span is struck
                // above, with the postures). What stands outside the span used to be this
                // ground's recorded sample: unfolded, drawn stretched a twentieth past
                // its live size, so at the moment the travel landed and the recording
                // took the live page's place, the page's icons stepped larger and
                // outward; and on the cover and the upright screen the recording's blur
                // gave out within a kernel's width of its left edge, so the screen's
                // left rim stayed sharp under the library and a step stood where the
                // recorded field met the rest. What stands there now stays live and
                // blurs itself (LauncherScreen's live blur, at this ground's own
                // strength), and the ground draws only where the library's body stands,
                // where its recorded field is still what the body's glass refracts. The
                // clip stands outside the recording, so the recorded layer keeps the
                // whole field and the glass samples it exactly as before; only the
                // screen draw is kept to the span. On runtimes without render effects
                // the ground still covers the window as it always has.
                .then(groundClip)
                // Overscanned past the window's edges: the recorded Home backdrop falls a
                // few dp short of the physical edges on some sides, and where the blur has
                // nothing to draw, the sharp Home shows through as a rim.
                .layout { measurable, constraints ->
                    val rim = with(libraryDensity) { 16.dp.roundToPx() }
                    val placeable = measurable.measure(constraints.copy(
                        minWidth = constraints.maxWidth + rim * 2, maxWidth = constraints.maxWidth + rim * 2,
                        minHeight = constraints.maxHeight + rim * 2, maxHeight = constraints.maxHeight + rim * 2))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-rim, -rim) }
                }
                .layerBackdrop(libraryBackdrop)
                // Stretched a touch past the window once it covers it: the backdrop blur
                // loses strength within a kernel's width of the recorded layer's edge,
                // which read as a sharp rim of wallpaper at the screen's edges; the
                // stretch pushes that falloff off-screen and pulls fully blurred field
                // in behind it. The layer has to wrap the backdrop draw itself (inside
                // the recording, outside the draw): after the draw it scaled only the
                // empty content and the rim survived a whole build (27.b.2.3.3, measured
                // on device). While the page is still travelling the stretch is off and
                // fades back in over the last tenth of the travel (27.b.8.6.3).
                // The ground itself no longer rides the pager's travel (27.b.8.6.4): it
                // used to slide in as a bounded slab, one stride out while the pager
                // rested on the last Home page, and its leading edge — the backdrop
                // layer's own edge, which draws a bright fringe a couple of pixels wide
                // that stands clear of the field on both sides of it in the device
                // frames — swept across the window with it and read as a band between
                // the pages. The overscan above only ever parked that edge off-screen
                // once the ground had arrived. Pinned to the window instead, the
                // ground's edges stay where the overscan put them, outside the screen,
                // for the whole travel; what changes as the pager turns is the blur
                // itself, deepening from nothing to its full strength with the entry,
                // and the ground's alpha with it, so at the travel's start the ground
                // is a clear copy of the Home beneath it and no seam can stand
                // anywhere. The settled strength is the same constant it always was —
                // only the travel ramps it. The library's elements keep their shared
                // glass recipe (the pill, the boxes, the clear button); the ground
                // never took it — no lens, no highlight, no edge, only this blur.
                .graphicsLayer { val entry = entryProgressNow(110.dp.toPx())
                    val stretch = 1f + .05f * ((entry - .9f) / .1f).coerceIn(0f, 1f)
                    scaleX = stretch; scaleY = stretch
                    alpha = entry }
                .then(if (isRenderEffectSupported()) Modifier.drawBackdrop(homeBackdrop, shape = { androidx.compose.ui.graphics.RectangleShape },
                effects = { blur(with(density) { (state.panelBlur * 20 * entryProgressNow(110.dp.toPx())).dp.toPx() }) })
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
            // (The cover posture is struck above, with the ground's span.)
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
                backdrop = libraryBackdrop,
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
