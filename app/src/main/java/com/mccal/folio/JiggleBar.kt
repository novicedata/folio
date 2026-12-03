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
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.hapticfeedback.HapticFeedback

// Section split S6 (first half): the edit-mode bar at the top of Home, out of LauncherScreen's giant lambda.

/** The jiggle bar: Add, Edit, Undo, Redo and Done while Home is being edited. Returns whether the
 *  rail at the foot of the Side Bar carries the edit controls instead, which the rail controls
 *  below it need to know. */
@Composable
internal fun BoxScope.JiggleBar(
    density: Density,
    pagerWidth: Dp,
    geometry: HomeGeometry,
    state: LauncherState,
    homeEdit: HomeEditMode,
    windowHeightDp: Float,
    barBoxTopPx: Float,
    onBarBoxTopChange: (Float) -> Unit,
    sheet: String,
    onSheetChange: (String) -> Unit,
    pager: LauncherPager,
    homePages: Int,
    model: LauncherModel,
    picker: WidgetRequest,
    haptic: HapticFeedback,
    overlays: HomeOverlays,
    onEditPillBoundsChange: (IntRect) -> Unit
): Boolean {
    val barRightPx = with(density) { pagerWidth.toPx() - FolioSpace.COMFY.dp.toPx() }
    val barSpanPx = with(density) { JIGGLE_BAR_SPAN.toPx() * LocalDensity.current.fontScale.coerceAtLeast(1f) }
    val barAroundIsland = geometry.expanded && state.island && homeEdit.active && !state.leftHanded && IslandFootprint.shown &&
        IslandFootprint.rightPx > barRightPx - barSpanPx && IslandFootprint.leftPx < barRightPx
    // The lift is as much as the strip above the bar allows, up to JIGGLE_BAR_LIFT: the pills' drawn top sits ~10 dp inside the bar's
    // box, and keeps 4 dp from the window's top edge. A short, wide window has no strip, so its bar stays on screen and Home gives
    // way for what the lift falls short by (HomePagePane reads it from here).
    // Folded, the Side Bar carries Add and Done in edit mode, but only where its column has the room under the dock for two round
    // controls: a short window (a phone held sideways) has none, and the controls then sat on the dock's last apps, so the bar
    // at the top carries them there as it does unfolded. Judged from where the dock ends, not from a size class.
    val editControlsOnRail = state.verticalStatus && !geometry.expanded &&
        windowHeightDp - (geometry.dockTop + geometry.dockHeight) >= 2 * (dockIconSize(geometry.iconSize).coerceAtLeast(FolioTouch.MIN.toFloat()) + FolioSpace.SMALL) + 24f
    val barStripDp = if (barBoxTopPx < 0f) JIGGLE_BAR_LIFT else with(density) { barBoxTopPx.toDp() } + 6.dp
    SideEffect { homeEdit.barLift = barStripDp.coerceIn(0.dp, JIGGLE_BAR_LIFT) }
    androidx.compose.animation.AnimatedVisibility(homeEdit.active && sheet.isEmpty(),
        // At the top in every posture, as on iOS, clear of the Dynamic Island. Unfolded it used to sit at the bottom beside
        // the page dots and the Library button, where Edit, Undo and Redo crowded them. Unfolded, the pills gather at the
        // pager's far end, away from the island at the middle of the top edge.
        Modifier.align(if (state.leftHanded) Alignment.TopEnd else Alignment.TopStart).then(if (barAroundIsland) Modifier.fillMaxWidth() else Modifier.width(pagerWidth))
            .onGloballyPositioned { onBarBoxTopChange(it.positionInWindow().y) }
            .then(if (geometry.expanded) Modifier.offset(y = -homeEdit.barLift) else Modifier),
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { -it / 2 },
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { -it / 2 }) {
        val barTop = if (state.island && !geometry.expanded) JIGGLE_BAR_ISLAND_GAP else FolioSpace.HAIR.dp
        // A narrow window (a flip's cover screen is about 360 dp wide, less the Side Bar) cannot hold Add, Edit, Undo, Redo and Done in
        // one row: Done was squeezed into a column of single letters. The pills wrap to a second row there instead, and Home gives
        // way for the height (the bar's own height beyond one row of pills, measured here and read by HomeWorkspace).
        val barModifier = Modifier.fillMaxWidth().padding(start = FolioSpace.COMFY.dp, end = FolioSpace.COMFY.dp, top = barTop)
            .onGloballyPositioned { homeEdit.barExtra = (with(density) { it.size.height.toDp() } - barTop - JIGGLE_BAR_ROW).coerceAtLeast(0.dp) }
            .testTag("jiggle-bar")
        run {
            val editPage = pager.currentPage.coerceIn(0, homePages - 1)
            // Folded, the Side Bar carries Add and Done in edit mode (whenever the status rail is on), so the bar keeps only Edit
            // rather than showing each of them twice. Unfolded the rail is tall with the dock and its drag handle, so Add and Done
            // join Edit in the bar at the top and the rail keeps nothing at its foot to overlap.
            val railHasControls = editControlsOnRail
            val addPill: @Composable () -> Unit = {
                if (!railHasControls) JigglePill("", Icons.Rounded.Add, description = stringResource(R.string.add_widget)) {
                    picker.slot = model.nextWidgetSlot(); picker.targetIndex = homeCellIndex(editPage, 0); picker.anyApp(); picker.profileSerial = null; onSheetChange("widgets")
                }
            }
            // Back and forward beside Edit, as on Apple's: take the last change back, or put it back again. Dimmed when there is nothing to do.
            // In the narrow strip beside the page there is no width for them in the row, so they stand under Edit instead.
            val stepsBesideEdit = !jiggleBarBesideGrid(geometry.horizontalDock, geometry.dockBesideRail, geometry.homeWidth, geometry.gridWidth, LocalDensity.current.fontScale)
            val editPill: @Composable () -> Unit = {
                JigglePill(stringResource(R.string.edit), modifier = Modifier.onGloballyPositioned { onEditPillBoundsChange(it.boundsInWindow().roundToIntRect()) }) {
                    overlays.emptyCell = homeEdit.lastEmptyIndex?.takeIf { homeCellPage(it) == editPage } ?: homeCellIndex(editPage, 0)
                }
            }
            val stepPills: @Composable () -> Unit = {
                JigglePill("", Icons.AutoMirrored.Rounded.Undo, description = stringResource(R.string.undo), enabled = state.canUndoEdit) {
                    haptic.perform(FolioHaptic.Commit); model.undoEdit()
                }
                JigglePill("", Icons.AutoMirrored.Rounded.Redo, description = stringResource(R.string.redo), enabled = model.canRedoEdit(state.layout)) {
                    haptic.perform(FolioHaptic.Commit); model.redoEdit()
                }
            }
            val donePill: @Composable () -> Unit = {
                if (!railHasControls) JigglePill(stringResource(R.string.done), emphasized = true) { haptic.perform(FolioHaptic.Commit); homeEdit.stop() }
            }
            if (barAroundIsland) Row(barModifier, verticalAlignment = Alignment.CenterVertically) {
                // The pills to the left of the island end beside it, and Done starts beside its far edge.
                val gap = JIGGLE_BAR_ISLAND_SIDE_GAP
                val leftRoom = with(density) { (IslandFootprint.leftPx - FolioSpace.COMFY.dp.toPx()).toDp() } - gap
                Box(Modifier.width(leftRoom.coerceAtLeast(0.dp)), contentAlignment = Alignment.CenterEnd) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
                        addPill()
                        if (stepsBesideEdit) { editPill(); stepPills() }
                        else Column { editPill(); Row { stepPills() } }
                    }
                }
                Spacer(Modifier.width(with(density) { (IslandFootprint.rightPx - IslandFootprint.leftPx).toDp() } + gap * 2))
                donePill()
            } else FlowRow(barModifier,
                horizontalArrangement = if (geometry.expanded) Arrangement.spacedBy(FolioSpace.SMALL.dp, Alignment.End) else Arrangement.Start,
                itemVerticalAlignment = Alignment.CenterVertically) {
                addPill()
                if (stepsBesideEdit) { editPill(); stepPills() }
                else Column { editPill(); Row { stepPills() } }
                // Unfolded, keep all three together at the top right instead of spread across two pages.
                if (!geometry.expanded) Spacer(Modifier.weight(1f))
                donePill()
            }
        }
    }
    return editControlsOnRail
}
