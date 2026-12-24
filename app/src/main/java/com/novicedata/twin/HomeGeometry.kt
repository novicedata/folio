@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.novicedata.twin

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
): HomeGeometryResult {
val classScale = androidx.compose.ui.platform.LocalConfiguration.current.classScale
val wide = maxWidth.value * classScale >= EXPANDED_HOME_MIN_WIDTH_DP && maxHeight.value * classScale >= HOME_REGULAR_MIN_HEIGHT_DP
val layoutScreen = layoutScreenFor(maxWidth.value, maxHeight.value, classScale)
val boxHeightDp = maxHeight.value
val preset = duoRuntimePreset(state.presetFor(layoutScreen), maxWidth.value, maxHeight.value, classScale)
val density = LocalDensity.current
// While an app is dragged toward a full dock that can still grow, it shows one open place at the end: drop there
// and the dock becomes a place bigger. Gone again as soon as the drag ends.
// A tall window has room for more dock places than a short one (see dockCapacity).
// The place only opens once the drag has actually moved: a mere long-press hold also makes the drag
// active (it opens the app's menu), and the extra slot resized the dock with a spring, so the dock
// icons briefly gathered upward and rearranged on every long-press.
val dockPlaces = dockCapacity(maxHeight.value, preset.iconSize, preset.dockSize)
SideEffect { model.dockCapacity = dockPlaces }
val dockOpenPlace = drag.active && drag.moved && drag.source?.appId != null && drag.source?.target !is DropTarget.Dock &&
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
val windowHeightDp = maxHeight.value
// The window's own bars above and below this box (the box is padded by them, so they sit outside its
// height): a Duo-balanced page centers on the screen the person sees, bars included. The box's
// padding is the safe drawing area union the hidden camera's keep-out, so the balance hears about
// both — on the unfolded screen the camera's keep-out pads the top by some 37dp the system bars
// never report, and a balance struck without it lands that much low.
val safeDrawing = safeDrawingWithoutIme()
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
val geometry = homeGeometry(maxWidth.value, maxHeight.value, preset, state.labels, dockSlots = shownDock.size,
    statusHeight = statusHeight + 22f,
    labelHeight = with(density) { (LocalLabelSize.current.lineSp * glanceFontFactor(fontScale)).sp.toDp().value } + 6f,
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
DuoBalanceDebug.line = "geo=${maxWidth.value.toInt()}x${maxHeight.value.toInt()} in=${topInset.toInt()}/${bottomInset.toInt()}" +
    " top=${geometry.contentTop.toInt()} span=${(geometry.widgetHeight + 18f + homeAppRows * geometry.rowHeight - geometry.rowGap).toInt()}" +
    " clamp=${(maxHeight.value - (if (isDefaultHome) 44f else 88f) - (geometry.widgetHeight + 18f + homeAppRows * geometry.rowHeight - geometry.rowGap)).toInt()} fit=${geometry.fitAppRows}"
// Half folded like a laptop: the status (information) stays above the hinge and the dock (controls) goes
// below it, like Twin's other fold-aware panels; the dock scrolls if the lower half is short.
val tableHinge = hinge?.takeIf { it.active && !it.vertical }
val hingeTop = tableHinge?.let { with(density) { (it.startPx - homeBoxTop).toDp().value } }
val hingeBottom = tableHinge?.let { with(density) { (it.endPx - homeBoxTop).toDp().value } }
val statusTopShown = if (hingeTop != null && geometry.statusTop + statusHeight > hingeTop - 8f)
    maxOf(16f, hingeTop - 8f - statusHeight) else geometry.statusTop
// The ring's sideways place: the column stands in its lane — the 12 dp edge and the preset's
// width, the very seat the dock's rail stands in below it — and the column shifts sideways by
// the difference between the lane's centre and the ring's own centre as the table strikes it.
// 27.b.8.7.66 centred the ring on the lane and 27.b.8.11.18 struck the table's figure out on
// that reading; the owner's clean Duo stills (27.b.8.11.20) measure the Duo's ring off the
// lane's centre — inside it on the cover, outside it unfolded — so the figure stands again and
// the shift is struck off it, the dock keeping its lane exactly as it stood. 27.b.8.11.24, on
// the owner's judgement of the ring on his own device: the ring goes back onto the lane's centre
// on the cover and unfolded — the shift holds on the upright screen alone, the one window with
// no rail lane of its own to centre on. The rail's own asking (the two gates and the table, as
// homeGeometry reads them) decides where the figure holds; everywhere else the column keeps
// its lane unshifted.
val statusTableRow = if (duoSpacing && fillRows)
    duoGridCoordinates(maxWidth.value + leftInset + rightInset, maxHeight.value + topInset + bottomInset) else null
val statusXOffsetShown = if (statusTableRow != null &&
    isDuoUprightWindow(maxWidth.value + leftInset + rightInset, maxHeight.value + topInset + bottomInset)) {
    val targetCentre = (maxWidth.value - leftInset + rightInset) / 2f +
        if (state.leftHanded) -statusTableRow.statusDx else statusTableRow.statusDx
    val laneCentre = if (state.leftHanded) 12f + caseFitInset.value + preset.dockWidth / 2f
        else maxWidth.value - 12f - caseFitInset.value - preset.dockWidth / 2f
    targetCentre - laneCentre
} else 0f
val dockTopShown = if (hingeBottom != null && !geometry.horizontalDock && geometry.dockTop < hingeBottom + 8f)
    hingeBottom + 8f else geometry.dockTop
val dockHeightShown = if (dockTopShown != geometry.dockTop)
    minOf(geometry.dockHeight, (maxHeight.value - dockTopShown - 12f).coerceAtLeast(56f)) else geometry.dockHeight
// More rows (Automatic): remember how many rows fit this screen, so both screens can show the same number.
// Only the full-screen Home counts: not split-screen or pop-up windows, short windows, or two-column pages
// (micro covers never get here).
val measuresRows = !geometry.splitColumns && maxHeight.value * classScale >= HOME_REGULAR_MIN_HEIGHT_DP &&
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
        boxHeightDp = boxHeightDp, preset = preset, density = density,
        shownDock = shownDock, caseFitInset = caseFitInset, windowHeightDp = windowHeightDp,
        leftInset = leftInset, rightInset = rightInset, geometry = geometry,
        statusTopShown = statusTopShown, statusXOffsetShown = statusXOffsetShown,
        dockTopShown = dockTopShown, dockHeightShown = dockHeightShown)
}
