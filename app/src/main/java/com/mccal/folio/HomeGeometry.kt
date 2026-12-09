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
import androidx.compose.ui.geometry.Rect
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
val wide = maxWidth.value * classScale >= EXPANDED_HOME_MIN_WIDTH_DP && maxHeight.value * classScale >= HOME_REGULAR_MIN_HEIGHT_DP
val layoutScreen = layoutScreenFor(maxWidth.value, maxHeight.value, classScale)
val boxHeightDp = maxHeight.value
val preset = duoRuntimePreset(state.presetFor(layoutScreen), maxWidth.value, maxHeight.value, classScale)
val density = LocalDensity.current
val inLibrary = libraryShown
// While an app is dragged toward a full dock that can still grow, it shows one open place at the end: drop there
// and the dock becomes a place bigger. Gone again as soon as the drag ends.
// A tall window has room for more dock places than a short one (see dockCapacity).
val dockPlaces = dockCapacity(maxHeight.value, preset.iconSize, preset.dockSize)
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
DuoBalanceDebug.line = "geo=${maxWidth.value.toInt()}x${maxHeight.value.toInt()} in=${topInset.toInt()}/${bottomInset.toInt()}" +
    " top=${geometry.contentTop.toInt()} span=${(geometry.widgetHeight + 18f + homeAppRows * geometry.rowHeight - geometry.rowGap).toInt()}" +
    " clamp=${(maxHeight.value - (if (isDefaultHome) 44f else 88f) - (geometry.widgetHeight + 18f + homeAppRows * geometry.rowHeight - geometry.rowGap)).toInt()} fit=${geometry.fitAppRows}"
// Half folded like a laptop: the status (information) stays above the hinge and the dock (controls) goes
// below it, like Folio's other fold-aware panels; the dock scrolls if the lower half is short.
val tableHinge = hinge?.takeIf { it.active && !it.vertical }
val hingeTop = tableHinge?.let { with(density) { (it.startPx - homeBoxTop).toDp().value } }
val hingeBottom = tableHinge?.let { with(density) { (it.endPx - homeBoxTop).toDp().value } }
val statusTopShown = if (hingeTop != null && geometry.statusTop + statusHeight > hingeTop - 8f)
    maxOf(16f, hingeTop - 8f - statusHeight) else geometry.statusTop
// The ring's sideways place: the column stands in its lane — the 12 dp edge and the preset's
// width, the very seat the dock's rail stands in below it — and centres on that lane, with no
// sideways shift at all (27.b.8.7.66). The coordinate table carried a sideways figure of its
// own for the ring until 27.b.8.11.18; the owner's strike takes the figure out of the table
// altogether, so the ring's centre is the rail bar's centre by the lane the two columns share
// — the same parent, the same alignment, the same edge and the same width, the ring centred
// in its column and the rail's glass filling its own — and the two cannot drift apart again.
val statusXOffsetShown = 0f
val dockTopShown = if (hingeBottom != null && !geometry.horizontalDock && geometry.dockTop < hingeBottom + 8f)
    hingeBottom + 8f else geometry.dockTop
val dockHeightShown = if (dockTopShown != geometry.dockTop)
    minOf(geometry.dockHeight, (maxHeight.value - dockTopShown - 12f).coerceAtLeast(56f)) else geometry.dockHeight
// Verification measures (27.b.8.11.18, this build only — they come out in the next): one trail
// line, written only when its values change, carrying everything the keyboard's two failed
// repairs guessed at and the unfolded table's hit besides. imeUp is the keyboard's own word
// (visible, or on its way to its target); imeRaw the IME inset whole, navigation bar and all;
// imeOverSheet the same height read the sheet's way, the bar left out; navBottom the bar
// itself; box the height this strike was handed and struck the height it read — one figure
// twice since the freeze came out, the pair kept so the trail of the frozen builds reads
// against this one; top and bottom the bars outside the box; key the whole window the table
// is judged on; 표 whether the grid struck the table (its coordinate mode) and 레일표 whether
// the rail's own asking found its row. With the keyboard opened and closed once in each
// posture the resting line and the keyboard line read side by side, and the next repair is
// struck off the device's own figures instead of a third guess.
val kbImeUp = WindowInsets.isImeVisible || WindowInsets.imeAnimationTarget.getBottom(density) > 0
val kbImeRawDp = with(density) { WindowInsets.ime.getBottom(this).toDp().value }
val kbNavBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp().value }
val kbTableRow = duoGridCoordinates(maxWidth.value + leftInset + rightInset, maxHeight.value + topInset + bottomInset)
val kbGeoLine = "KbGeo: imeUp=${if (kbImeUp) 1 else 0} imeRaw=${kbImeRawDp.toInt()} imeOverSheet=${keyboardDpOverSheet().toInt()}" +
    " navBottom=${kbNavBottomDp.toInt()} box=${maxHeight.value.toInt()} struck=${maxHeight.value.toInt()}" +
    " top=${topInset.toInt()} bottom=${bottomInset.toInt()}" +
    " key=${(maxWidth.value + leftInset + rightInset).toInt()}x${(maxHeight.value + topInset + bottomInset).toInt()}" +
    " 표=${if (geometry.coordinateMode) 1 else 0} 레일표=${if (duoSpacing && fillRows && kbTableRow != null) 1 else 0}" +
    " contentTop=${geometry.contentTop.toInt()} statusTop=${statusTopShown.toInt()} cell=${geometry.cellWidth.toInt()}"
val kbGeoLast = remember { mutableStateOf("") }
SideEffect { if (kbGeoLine != kbGeoLast.value) { kbGeoLast.value = kbGeoLine; Diagnostics.event(kbGeoLine) } }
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
        boxHeightDp = boxHeightDp, preset = preset, density = density, inLibrary = inLibrary,
        shownDock = shownDock, caseFitInset = caseFitInset, windowHeightDp = windowHeightDp,
        leftInset = leftInset, rightInset = rightInset, geometry = geometry,
        statusTopShown = statusTopShown, statusXOffsetShown = statusXOffsetShown,
        dockTopShown = dockTopShown, dockHeightShown = dockHeightShown)
}

/**
 * Verification measures (27.b.8.11.19, this build only — they come out with the repair they
 * strike): the seats the keyboard's remaining travel could still hide in, kept the way
 * [DuoBalanceDebug] keeps its line. The pager section writes the asking's inputs as it strikes
 * them (the side bars, the controls' measured height and the spaces struck off it, the content
 * height and the pane's width); the workspace's box, the widget pane, the first Home pane and
 * its first cell write their window seats as they are laid out. [emit] puts one trail line
 * together out of the two halves and writes it only when it changes, so a keyboard opened and
 * closed once in each posture shows which layer's seat moved and which input moved with it —
 * the repair after this one is struck off those figures, not guessed at. The widget pane's
 * seat is the unfolded spread's; a folded stand never writes it and the field keeps its dash.
 */
internal object KbGeoBounds {
    @Volatile var inputs: String = "-"
    @Volatile var workspaceBox: String = "-"
    @Volatile var widgetPane: String = "-"
    @Volatile var homePane: String = "-"
    @Volatile var firstCell: String = "-"
    private var lastLine: String = ""

    @Synchronized fun emit() {
        val line = "KbGeo2: $inputs box=$workspaceBox widget=$widgetPane home=$homePane cell=$firstCell"
        if (line != lastLine) { lastLine = line; Diagnostics.event(line) }
    }

    /** A laid-out seat read as the whole dp it stands at: across, then down. */
    fun seat(bounds: Rect, density: Density): String =
        with(density) { "${bounds.left.toDp().value.toInt()},${bounds.top.toDp().value.toInt()}" }
}
