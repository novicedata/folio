package com.mccal.folio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.shadow.Shadow as BackdropShadow

// Home's dock, cut out of LauncherScreen's one large composition (section split S4): its measures, its glass
// and the apps in it, for the Side Bar rail and the bottom bar alike. The edit-mode grabber that dragged the
// rail dock up or down does not come with it — the dock stands at the fixed place the geometry gives it, as
// the Duo's does. Whether the bar steps aside for Today View stays the caller's call (dockAwayForToday), as
// the page strip below reads it too.
@Composable
internal fun BoxScope.DockSection(
    geometry: HomeGeometry,
    preset: LayoutPreset,
    state: LauncherState,
    shownDock: List<String?>,
    previewDock: List<String?>,
    appsById: Map<String, AppEntry>,
    drag: HomeDragState,
    insertionTarget: DropTarget?,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit,
    onChooseDockSlot: (Int) -> Unit,
    onFolder: (String) -> Unit,
    homeBackdrop: Backdrop,
    caseFitInset: Dp,
    hinge: Hinge?,
    contentWidth: Dp,
    pagerWidth: Dp,
    controlsSpace: Dp,
    dockUnderControls: Boolean,
    screenCenterShift: Dp,
    nativePager: androidx.compose.foundation.pager.PagerState,
    entryProgressNow: (Float) -> Float,
    dockScroll: ScrollState,
    dockShake: Animatable<Float, AnimationVector1D>,
    dockReduceMotion: Boolean,
    wide: Boolean,
    dockAwayForToday: Boolean,
    dockStepsAsideForToday: Boolean,
    dockTopShown: Float,
    dockHeightShown: Float,
    /** The library's live blur (27.b.8.6.6): the blur radius in pixels the dock's own layer
     *  draws itself at while the library's entry travels, read in the draw phase, or null
     *  where the recorded ground still covers the whole window. The dock is recorded into
     *  no backdrop, so blurring its own layer feeds back into nothing. The bottom bar
     *  steps down out of the library's way as it travels; the rail form beside the cover's
     *  library does not, and this is what keeps it under the library's blur there now that
     *  the ground keeps to the body's span in every posture. */
    liveBlurRadius: (() -> Float)? = null
) {
    // Background and border without clipping, so Harbor-style magnified icons can grow past the rail.
    // Portrait unfolded (iPhone Duo): a horizontal dock bar centered along the bottom, above the page controls.
    val dockPitch = geometry.dockPitch
    val dockBarFull = (dockPitch * shownDock.size + 16f).dp
    // More dock apps than the window has room for: the bar stops at the room it has and scrolls.
    val fromRoom = if (geometry.dockBarRoom > 0f) minOf(dockBarFull, geometry.dockBarRoom.dp) else dockBarFull
    // Half folded like a book, the bar lives on the trailing half and must not reach across the hinge.
    val dockBarWidth = if (geometry.horizontalDock && hinge?.active == true && hinge.vertical) minOf(fromRoom, contentWidth / 2 - 8.dp) else fromRoom
    val dockBarScrolls = dockBarFull > dockBarWidth
    val dockBarScroll = rememberScrollState()
    // A place opening or closing in the dock moves the bar and the icons with a spring; a change of window (fold,
    // rotate) still lands at once, so the dock never lags behind the rest of Home. Reduce Motion lands at once too.
    var settledDockSlots by remember { mutableIntStateOf(shownDock.size) }
    val dockResizes = settledDockSlots != shownDock.size
    SideEffect { settledDockSlots = shownDock.size }
    val dockSpec: AnimationSpec<Float> = if (dockResizes && !dockReduceMotion) FolioMotion.spring(FolioMotion.Settle) else snap()
    val dockPitchShown by animateFloatAsState(if (geometry.horizontalDock) dockPitch else geometry.dockRowHeight, dockSpec, label = "dock pitch")
    val dockRailHeightShown by animateFloatAsState(dockHeightShown, dockSpec, label = "dock height")
    val dockBarWidthShown = animateFloatAsState(dockBarWidth.value, dockSpec, label = "dock width").value.dp
    // The dock's corner follows its own size the Duo's way: a third of the bottom bar's height, just under half the Side Bar's width.
    val dockCorner = if (geometry.horizontalDock) (geometry.dockBarHeight * DUO_BOTTOM_DOCK_RADIUS_FRACTION).dp else (preset.dockWidth * DUO_RAIL_RADIUS_FRACTION).dp
    // The dock's glass tint, read here so the backdrop's surface lambda can use it (step 6).
    val dockGlassTint = DockGlassTint
    // The glass recipe in force (Glass Lab values while the lab is on), read in composition so a
    // slider move rebuilds the dock's backdrop effects at once.
    val glassRecipe = rememberGlassRecipe()
    val dockGlassAlpha = glassRecipe.tintAlpha ?: state.statusStyle.railGlass
    val rimHighlight = rememberFolioRimHighlight()
    if (!dockAwayForToday) { Box((if (geometry.horizontalDock) (if (hinge?.active == true && hinge.vertical)
            // Half folded like a book: the bar sits centered on the trailing half, off the hinge.
            Modifier.align(Alignment.BottomEnd).padding(end = ((contentWidth / 2 - dockBarWidthShown) / 2).coerceAtLeast(0.dp))
        else if (geometry.dockBesideRail)
            // Centered under the grid, which sits beside the status Side Bar.
            Modifier.align(if (state.leftHanded) Alignment.BottomEnd else Alignment.BottomStart)
                .padding(start = if (state.leftHanded) 0.dp else ((pagerWidth + FolioSpace.LARGE.dp - dockBarWidthShown) / 2).coerceAtLeast(0.dp),
                    end = if (state.leftHanded) ((pagerWidth + FolioSpace.LARGE.dp - dockBarWidthShown) / 2).coerceAtLeast(0.dp) else 0.dp)
            else Modifier.align(Alignment.BottomCenter))
            .padding(bottom = if (dockUnderControls) FolioSpace.SNUG.dp + caseFitInset else controlsSpace + FolioSpace.SMALL.dp + caseFitInset)
            .offset(x = screenCenterShift)
            .width(dockBarWidthShown).height(geometry.dockBarHeight.dp)
        else Modifier.align(railTop(state.leftHanded)).railEdge(state.leftHanded, 12.dp + caseFitInset).offset(y = dockTopShown.dp)
            .width(preset.dockWidth.dp).height(dockRailHeightShown.dp)).graphicsLayer {
            translationX = dockShake.value * this.density
            if (dockStepsAsideForToday) {
                // Read here, not in composition, so following the swipe doesn't recompose the screen.
                val towardToday = (1f - nativePager.currentPage - nativePager.currentPageOffsetFraction).coerceIn(0f, 1f)
                alpha = 1f - towardToday
                translationY = towardToday * size.height * .6f
            }
            if (geometry.horizontalDock) {
                // The Duo's upright entry: the bottom bar steps down out of the library's
                // way by the entry's own progress, the page controls below following it.
                translationY += entryProgressNow(110.dp.toPx()) * (geometry.dockBarHeight + 60f).dp.toPx()
            }
            // Composite the stationary dock independently of the shared pager layer (not while magnifying: it would clip).
            compositingStrategy = if (state.dockMagnify) androidx.compose.ui.graphics.CompositingStrategy.Auto
                else androidx.compose.ui.graphics.CompositingStrategy.Offscreen
            // The library's live blur (27.b.8.6.6), on this same layer: the dock's drawn
            // glass and apps blur as one field, the way the library ground's blur used to
            // take them, while the backdrop the glass samples stays sharp in its records.
            if (liveBlurRadius != null) {
                val radius = liveBlurRadius()
                renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Decal) else null
            }
        }.then(if (isRenderEffectSupported()) Modifier.drawBackdrop(homeBackdrop, shape = { RoundedCornerShape(dockCorner) },
            effects = { folioGlassEffects(glassRecipe.blurDp, glassRecipe.bandDp, glassRecipe.strengthDp) },
            highlight = { rimHighlight },
            shadow = { BackdropShadow.Default },
            innerShadow = { folioGlassDip() },
            // The flat frost stays as the surface colour, at the user's own strength, blended by
            // luminosity so the backdrop's colours survive inside the dock (Dock glass token).
            onDrawSurface = { drawRect(dockGlassTint.copy(alpha = dockGlassAlpha), blendMode = BlendMode.Luminosity) })
        // No render effects on this runtime: the dock keeps its flat frost instead of the glass.
        else Modifier.background(dockGlassTint.copy(alpha = dockGlassAlpha), RoundedCornerShape(dockCorner)))
        .border(1.dp, LocalGlassLook.current.outlineColor, RoundedCornerShape(dockCorner)).testTag("dock")) {
        Column(if (geometry.horizontalDock) (if (dockBarScrolls) Modifier.fillMaxHeight().horizontalEdgeFade(dockBarScroll).horizontalScroll(dockBarScroll) else Modifier.fillMaxSize()).padding(horizontal = FolioSpace.SMALL.dp) else Modifier.padding(vertical = FolioSpace.SNUG.dp).edgeFade(dockScroll).verticalScroll(dockScroll)) {
            DockAppColumn(if (geometry.horizontalDock) shownDock else shownDock.take(geometry.dockShownSlots), if (geometry.horizontalDock) previewDock else previewDock.take(geometry.dockShownSlots), appsById, dockPitchShown,
                geometry.dockIcon, drag, insertionTarget,
                onLaunch = onLaunchFrom, onChoose = onChooseDockSlot,
                folders = state.folders.associateBy { it.id }, onFolder = onFolder,
                magnify = FeatureScopes.on(state.featureScopes, "dockMagnify", state.dockMagnify, screenFor(wide)) &&
                    !LocalReduceMotion.current, leftHanded = state.leftHanded, horizontal = geometry.horizontalDock,
                magnifyAmount = TweakOptions.magnifyAmount(state.tweakOptions), magnifyTick = TweakOptions.on(state.tweakOptions, "dockMagnify", "tick"))
        }
    } }
}
