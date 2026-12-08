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
import androidx.compose.ui.unit.Density

// Section split S12: the per-frame geometry derivation, out of LauncherScreen's giant lambda.

/** What [rememberHomeGeometry] works out for one frame: the Duo geometry for this window plus the
 *  values the rest of Home lays out from. Section split S12. */
internal class HomeGeometryResult(
    val classScale: Float,
    val wide: Boolean,
    val layoutScreen: LayoutScreen,
    val boxHeightDp: Float,
    val preset: LayoutPreset,
    val density: Density,
    val inLibrary: Boolean,
    val shownDock: List<String?>,
    val caseFitInset: Dp,
    val windowHeightDp: Float,
    val leftInset: Float,
    val rightInset: Float,
    val geometry: HomeGeometry,
    val statusTopShown: Float,
    /** The rail column's sideways shift off its struck lane, so the ring's centre lands on the Duo's
     *  measured centre (27.b.8.7.65); 0 wherever the coordinate table does not hold. */
    val statusXOffsetShown: Float,
    val dockTopShown: Float,
    val dockHeightShown: Float
)

@Composable
internal fun rememberHomeGeometry(
    maxWidth: Dp,
    maxHeight: Dp,
    state: LauncherState,
    model: LauncherModel,
    drag: HomeDragState,
    statusHeight: Float,
    isDefaultHome: Boolean,
    bottomControlsHeight: Dp,
    pager: LauncherPager,
    homePages: Int,
    homeAppRows: Int,
    hinge: Hinge?,
    homeBoxTop: Float,
    launcherActivity: MainActivity,
    resize: WidgetResize,
    libraryShown: Boolean
): HomeGeometryResult {
val classScale = androidx.compose.ui.platform.LocalConfiguration.current.classScale
val density = LocalDensity.current
// The keyboard's freeze (27.b.8.11.16): the window is set to resize, so while the keyboard
// stands the box this strike reads stands shorter by the keyboard's own height, and a strike
// read off the shortened box falls out of the Duo's measured windows into the fit — the grid
// re-centres on the shorter screen and every icon and widget steps down and across, while
// the wallpaper, the rail and the capsule, which never read this strike, stand where they
// stood (the owner's captures: the icons down some 21 dp and across some 8 with the keyboard
// up, the rest unmoved, and all of it back the moment the keyboard closes). So while the
// keyboard is truly up — judged on the keyboard's own word alone, so a window made small
// any other way, split screen above all, still strikes as small as it is — the strike is
// read off the box's height with the keyboard's height added back: the height the box stood
// at before the keyboard rose, held for exactly as long as the keyboard stands. The window's
// soft-input mode and the screen's own composition are untouched, and the keyboard still
// draws over the page's foot as it always did; what changes is only that the page no longer
// lays itself out again underneath it. The height added back is the keyboard's own, read the
// sheet's way (keyboardDpOverSheet, 27.b.8.11.17): the raw IME inset counts the navigation
// bar's height over the same ground, and the first stand of the freeze read it raw — so the
// strike was read off a box taller than the one the keyboard rose over by the bar's whole
// height, and the grid, struck off the taller box, sank by some half of it (some 5 to 12 dp)
// in every posture for as long as the keyboard stood, the owner's word on 27.b.8.11.16. The
// bar is left out now, and the frozen strike is the height the box truly stood at; while no
// keyboard stands the addition is never taken, and the strike is the box's own height,
// exactly as it was struck before the freeze.
val imeBottomDp = keyboardDpOverSheet()
val imeUp = WindowInsets.isImeVisible || WindowInsets.imeAnimationTarget.getBottom(density) > 0
val struckHeightDp = if (imeUp) maxHeight.value + imeBottomDp else maxHeight.value
val wide = maxWidth.value * classScale >= EXPANDED_HOME_MIN_WIDTH_DP && struckHeightDp * classScale >= HOME_REGULAR_MIN_HEIGHT_DP
val layoutScreen = layoutScreenFor(maxWidth.value, struckHeightDp, classScale)
val boxHeightDp = struckHeightDp
val preset = duoRuntimePreset(state.presetFor(layoutScreen), maxWidth.value, struckHeightDp, classScale)
val inLibrary = libraryShown
// While an app is dragged toward a full dock that can still grow, it shows one open place at the end: drop there
// and the dock becomes a place bigger. Gone again as soon as the drag ends.
// A tall window has room for more dock places than a short one (see dockCapacity).
val dockPlaces = dockCapacity(struckHeightDp, preset.iconSize, preset.dockSize)
SideEffect { model.dockCapacity = dockPlaces }
val dockOpenPlace = drag.active && drag.source?.appId != null && drag.source?.target !is DropTarget.Dock &&
    state.dock.size < dockPlaces && state.dock.none { it == null }
val shownDock = if (dockOpenPlace) state.dock + null else state.dock
val fillRows = rememberGateOpen(FeatureGate.WIDGETS_FILL_ROWS)
val duoSpacing = rememberGateOpen(FeatureGate.DUO_SPACING)
val caseFit = TweakOptions.value(state.tweakOptions, DUET_ID, "caseFit")
val caseFitInset = when (caseFit) {
    "compact" -> 4.dp
    "generous" -> 8.dp
    else -> 0.dp
}
val windowHeightDp = struckHeightDp
// The window's own bars above and below this box (the box is padded by them, so they sit outside its
// height): a Duo-balanced page centers on the screen the person sees, bars included. The box's
// padding is the safe drawing area union the hidden camera's keep-out, so the balance hears about
// both — on the unfolded screen the camera's keep-out pads the top by some 37dp the system bars
// never report, and a balance struck without it lands that much low.
val safeDrawing = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
val cameraInsets = rememberHiddenCameraInsets()
val topInset = with(density) { maxOf(safeDrawing.getTop(density), cameraInsets.getTop(density)).toDp().value }
val bottomInset = with(density) { maxOf(safeDrawing.getBottom(density), cameraInsets.getBottom(density)).toDp().value }
val layoutDirection = LocalLayoutDirection.current
val leftInset = with(density) { maxOf(safeDrawing.getLeft(density, layoutDirection), cameraInsets.getLeft(density, layoutDirection)).toDp().value }
val rightInset = with(density) { maxOf(safeDrawing.getRight(density, layoutDirection), cameraInsets.getRight(density, layoutDirection)).toDp().value }
// Liquid glass: the status Side Bar floats over the page — the pager runs the whole width
// under it, while the app grid keeps its own lane clear of the bar (see homeGeometry's gridWidth).
// The bar stands in every state (27.b.8.7.66), so its height is always counted here: the switch
// that used to zero it keeps the window's status mode only, never the layout.
val geometry = homeGeometry(maxWidth.value, struckHeightDp, preset, state.labels, dockSlots = shownDock.size,
    statusHeight = statusHeight + 22f,
    labelHeight = with(density) { (LocalLabelSize.current.lineSp * glanceFontFactor(fontScale)).sp.toDp().value } + 6f, inLibrary = inLibrary,
    homeBottomSpace = if (isDefaultHome) 44f else 88f,
    // What the controls really take: a window whose four rows would end under them is laid out again for it.
    controlsSpace = homeControlsSpace(isDefaultHome, bottomControlsHeight.value),
    // The rail's round control, counted as the column at its bottom draws it: Back to Home on
    // Discover alone — the rail's Search button left in 27.b.8.7.1. Home's own count anchors the dock.
    railControls = if (pager.currentPage == -1) 1 else 0,
    homeRailControls = 0, classScale = classScale, appRows = homeAppRows,
    widgetsFillRows = fillRows,
    foldAtCenter = hinge?.vertical == true, fillSpace = state.homeRows == 0, shrinkIconsForRows = state.homeRows > BASE_APP_ROWS,
    duoSpacing = duoSpacing, topInset = topInset, bottomInset = bottomInset, leftInset = leftInset, rightInset = rightInset)
DuoBalanceDebug.line = "geo=${maxWidth.value.toInt()}x${struckHeightDp.toInt()} in=${topInset.toInt()}/${bottomInset.toInt()}" +
    " top=${geometry.contentTop.toInt()} span=${(geometry.widgetHeight + 18f + homeAppRows * geometry.rowHeight - geometry.rowGap).toInt()}" +
    " clamp=${(struckHeightDp - (if (isDefaultHome) 44f else 88f) - (geometry.widgetHeight + 18f + homeAppRows * geometry.rowHeight - geometry.rowGap)).toInt()} fit=${geometry.fitAppRows}"
// Half folded like a laptop: the status (information) stays above the hinge and the dock (controls) goes
// below it, like Folio's other fold-aware panels; the dock scrolls if the lower half is short.
val tableHinge = hinge?.takeIf { it.active && !it.vertical }
val hingeTop = tableHinge?.let { with(density) { (it.startPx - homeBoxTop).toDp().value } }
val hingeBottom = tableHinge?.let { with(density) { (it.endPx - homeBoxTop).toDp().value } }
val statusTopShown = if (hingeTop != null && geometry.statusTop + statusHeight > hingeTop - 8f)
    maxOf(16f, hingeTop - 8f - statusHeight) else geometry.statusTop
// The ring's sideways place: the column stands in its lane — the 12 dp edge and the preset's
// width, the very seat the dock's rail stands in below it — and centres on that lane, with no
// sideways shift at all (27.b.8.7.66). The measured sideways centre the coordinate table
// carried for the ring stood off the rail's own centre on the device, and the owner's strike
// settles it the other way: the ring centres on the rail, so the shift is struck at zero and
// the table's sideways figure for the stack goes unread.
val statusXOffsetShown = 0f
val dockTopShown = if (hingeBottom != null && !geometry.horizontalDock && geometry.dockTop < hingeBottom + 8f)
    hingeBottom + 8f else geometry.dockTop
val dockHeightShown = if (dockTopShown != geometry.dockTop)
    minOf(geometry.dockHeight, (struckHeightDp - dockTopShown - 12f).coerceAtLeast(56f)) else geometry.dockHeight
// More rows (Automatic): remember how many rows fit this screen, so both screens can show the same number.
// Only the full-screen Home counts: not split-screen or pop-up windows, short windows, or two-column pages
// (micro covers never get here).
val measuresRows = !geometry.splitColumns && struckHeightDp * classScale >= HOME_REGULAR_MIN_HEIGHT_DP &&
    !launcherActivity.isInMultiWindowMode
LaunchedEffect(measuresRows, layoutScreen, geometry.fitAppRows) { if (measuresRows) model.recordHomeFit(layoutScreen, geometry.fitAppRows) }
SideEffect {
    resize.pitchX = with(density) { geometry.cellWidth.dp.toPx() }
    resize.pitchY = with(density) { minOf((geometry.widgetHeight + 18f) / 2f, geometry.rowHeight).dp.toPx() }
    resize.topPitch = with(density) { ((geometry.widgetHeight + 18f) / 2f).dp.toPx() }
    resize.appPitch = with(density) { geometry.rowHeight.dp.toPx() }
}
LaunchedEffect(geometry.gridWidth, geometry.widgetHeight, geometry.rowHeight) { resize.stop() }
    return HomeGeometryResult(classScale = classScale, wide = wide, layoutScreen = layoutScreen,
        boxHeightDp = boxHeightDp, preset = preset, density = density, inLibrary = inLibrary,
        shownDock = shownDock, caseFitInset = caseFitInset, windowHeightDp = windowHeightDp,
        leftInset = leftInset, rightInset = rightInset, geometry = geometry,
        statusTopShown = statusTopShown, statusXOffsetShown = statusXOffsetShown,
        dockTopShown = dockTopShown, dockHeightShown = dockHeightShown)
}
