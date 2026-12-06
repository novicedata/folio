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
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.hapticfeedback.HapticFeedback

// Section split S11 (bundle 1): the drag ghosts and the widget edit overlays at the end of Home.

/** Everything drawn for an in-flight drag: the lifted ghost, the edge bars, the folder and widget
 *  ghosts, the full-dock notice and the remove target. */
@Composable
internal fun BoxScope.DragGhostOverlay(
    drag: HomeDragState,
    appsById: Map<String, AppEntry>,
    state: LauncherState,
    widgets: WidgetController,
    swappedApps: Map<String, AppEntry>,
    launcherActivity: MainActivity,
    pager: LauncherPager,
    homePages: Int,
    edge: Int,
    blockedDock: Boolean,
    target: DropTarget?,
    expandedWorkspace: Boolean,
    caseFitInset: Dp
) {
    // The launch growth's clock (27.b.8.7.70): this overlay stands in Home's root at every
    // launch, wherever the tap came from — a tile, the dock, a folder, the library — so it
    // runs the shared record's two runs. The growth runs on the frame clock, which stops
    // while Folio is not drawing (behind the app it just opened, most of all), so a guard on
    // time alone lands it anyway — the entrances' own bargain (FolioSheet.kt). The return
    // snaps the growth away first: snapping the one Animatable cancels any run of it still
    // standing, so the two never fight over the same value.
    LaunchedEffect(AppLaunchMotion.generation) {
        if (AppLaunchMotion.generation <= 0) return@LaunchedEffect
        AppLaunchMotion.settle.snapTo(1f)
        val guard = launch {
            delay(AppLaunchMotion.GROW_MS + 600L)
            if (AppLaunchMotion.progress.value < 1f) AppLaunchMotion.progress.snapTo(1f)
        }
        AppLaunchMotion.progress.animateTo(1f, tween(AppLaunchMotion.GROW_MS, easing = FastOutSlowInEasing))
        guard.cancel()
    }
    LaunchedEffect(AppLaunchMotion.returnGeneration) {
        if (AppLaunchMotion.returnGeneration <= 0) return@LaunchedEffect
        AppLaunchMotion.progress.snapTo(0f)
        AppLaunchMotion.settle.snapTo(0f)
        AppLaunchMotion.settle.animateTo(1f, tween(AppLaunchMotion.SETTLE_MS, easing = FastOutSlowInEasing))
    }
    // The launched icon's own copy, growing out of its seat toward the window while the
    // system's scale-up runs from the same seat alongside (backlog 18's fake morph). It is
    // drawn only while the growth is in flight — at rest the seat holds the real tile, and
    // a copy standing at the growth's start or end would double it. The seat is the launch's
    // bounds in the window, carried into this root's coordinates by the root's own place in
    // the window, the same shift every ghost here makes.
    val launchProgress = AppLaunchMotion.progress.value
    if (launchProgress > 0f && launchProgress < 1f) AppLaunchMotion.app?.let { app ->
        AppLaunchMotion.bounds?.takeUnless { it.isEmpty }?.let { bounds ->
            val origin = drag.landing.rootInWindow
            val windowHeight = LocalWindowInfo.current.containerSize.height
            val factor = (windowHeight.toFloat() / bounds.height().coerceAtLeast(1)).coerceIn(1f, 16f)
            AppIcon(app, null, Modifier
                .offset { IntOffset((bounds.left - origin.x).roundToInt(), (bounds.top - origin.y).roundToInt()) }
                .size(with(LocalDensity.current) { bounds.width().toDp() }, with(LocalDensity.current) { bounds.height().toDp() })
                .graphicsLayer {
                    val p = AppLaunchMotion.progress.value
                    val s = AppLaunchMotion.cloneScale(p, factor); scaleX = s; scaleY = s
                    alpha = AppLaunchMotion.cloneAlpha(p)
                }
                .clip(TileIconShape)
                .testTag("launch-clone"), shape = TileIconShape)
        }
    }
    val landing = drag.landing
    (if (drag.active && landing.lifted) drag.source?.appId else landing.flyingId)?.let { appsById[it] }?.let { app ->
        val side = with(LocalDensity.current) { landing.size.toDp() }
        val shape = TileIconShape
        AppIcon(app, stringResource(R.string.moving_named, app.label), Modifier
            .offset {
                val p = if (drag.active) landing.heldAt(drag.pointer - drag.rootOrigin) else landing.position.value
                IntOffset(p.x.roundToInt(), p.y.roundToInt())
            }
            .size(side)
            .graphicsLayer {
                scaleX = landing.scale.value; scaleY = scaleX; alpha = landing.fade.value
                shadowElevation = PressFeedback.LIFT_SHADOW_DP.dp.toPx() * landing.liftProgress(); this.shape = shape; clip = true
            }
            .testTag("drag-ghost"))
    }
    if (drag.active) {
        if (drag.moved) {
            if (pager.currentPage > 0) Box(Modifier.align(Alignment.CenterStart).width(6.dp).height(112.dp)
                .background(Color.White.copy(alpha = if (edge < 0) .9f else .3f), RoundedCornerShape(6.dp)).testTag("drag-edge-left"))
            if (pager.currentPage < homePages) Box(Modifier.align(Alignment.CenterEnd).width(6.dp).height(112.dp)
                .background(Color.White.copy(alpha = if (edge > 0) .9f else .3f), RoundedCornerShape(6.dp)).testTag("drag-edge-right"))
        }
        appsById[drag.source?.appId]?.takeUnless { drag.landing.lifted }?.let { app ->
            val size = 66.dp
            val px = with(LocalDensity.current) { size.toPx() }
            AppIcon(app, stringResource(R.string.moving_named, app.label), Modifier
                .offset { IntOffset((drag.pointer.x - drag.rootOrigin.x - px / 2).roundToInt(), (drag.pointer.y - drag.rootOrigin.y - px * .65f).roundToInt()) }
                .size(size).shadow(16.dp, TileIconShape).clip(TileIconShape).testTag("drag-ghost"))
        }
        drag.source?.appId?.let { state.layout.folder(it) }?.let { folder ->
            Surface(Modifier.offset { IntOffset((drag.pointer.x - drag.rootOrigin.x - 42.dp.toPx()).roundToInt(),
                (drag.pointer.y - drag.rootOrigin.y - 52.dp.toPx()).roundToInt()) }.size(84.dp)
                .shadow(16.dp, RoundedCornerShape(FolioRadius.GROUPED_CARD.dp)).testTag("folder-drag-ghost"),
                color = Glass.copy(alpha = .96f), shape = RoundedCornerShape(FolioRadius.GROUPED_CARD.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(folder.title, color = Ink, textAlign = TextAlign.Center) }
            }
        }
        drag.source?.widgetId?.let { id ->
            val width = 144.dp; val height = 108.dp
            val x = with(LocalDensity.current) { width.toPx() }
            val y = with(LocalDensity.current) { height.toPx() }
            Surface(Modifier.offset { IntOffset((drag.pointer.x - x / 2).roundToInt(), (drag.pointer.y - y * .65f).roundToInt()) }
                .size(width, height).shadow(16.dp, RoundedCornerShape(FolioRadius.PANEL.dp)).testTag("drag-ghost"),
                color = Glass.copy(alpha = .95f), shape = RoundedCornerShape(FolioRadius.PANEL.dp)) {
                Column(Modifier.padding(FolioSpace.LARGE.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Widgets, null, tint = Ink)
                    Spacer(Modifier.height(8.dp))
                    Text(remember(id, widgets, swappedApps) { widgetLabel(launcherActivity, id, widgets, swappedApps) }, color = Ink, maxLines = 2, textAlign = TextAlign.Center)
                }
            }
        }
        if (blockedDock) Surface(
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.folioSafeTop)
                .padding(top = FolioSpace.COMPACT.dp, start = FolioSpace.XL.dp, end = 100.dp),
            color = Glass.copy(alpha = .96f), shape = RoundedCornerShape(FolioRadius.FLOATING.dp)
        ) {
            Text(stringResource(R.string.dock_full_move_an_app_out_first),
                Modifier.padding(horizontal = FolioSpace.LARGE.dp, vertical = FolioSpace.MEDIUM.dp), color = Ink, fontSize = FolioType.FOOTNOTE.sp)
        }
        if (drag.moved && drag.source?.target !is DropTarget.Library &&
            drag.source?.appId?.let(::isFolderId) != true) Surface(
            // Keep removal in the right-side control area that is vacated during a drag.
            // A centered target overlaps the expanded workspace's right-hand first cell.
            Modifier.align(railBottom(state.leftHanded)).navigationBarsPadding().railEdge(state.leftHanded, 12.dp + caseFitInset).padding(bottom = FolioSpace.MEDIUM.dp)
                .width((if (expandedWorkspace) state.expanded else state.compact).dockWidth.dp).height(64.dp)
                .dropRegion(drag, DropTarget.Remove).testTag("remove-drop-target"),
            color = if (target == DropTarget.Remove) Color(0xFFB33B3B) else Glass.copy(alpha = .96f), shape = RoundedCornerShape(FolioRadius.PANEL.dp)) {
            Column(Modifier.fillMaxSize().padding(vertical = FolioSpace.SNUG.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.DeleteOutline, null)
                Text(stringResource(R.string.remove), fontSize = FolioType.CAPTION.sp, maxLines = 1)
            }
        }
    }
}

/** The big clock's style bar, shown in the half of the screen the clock is not in. */
@Composable
internal fun ClockEditOverlay(
    clockEditSlotSlot: StateSlot<Int?>,
    model: LauncherModel,
    state: LauncherState
) {
    var clockEditSlot by clockEditSlotSlot
    clockEditSlot?.let { slot ->
        if (model.placement(slot) == null) clockEditSlot = null
        else {
            BackHandler { clockEditSlot = null }
            val windowHeight = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
            // In the half of the screen the clock is not in, so the real clock stays in view.
            val clockLow = (BigClockBounds.bySlot[slot]?.center?.y ?: 0f) > windowHeight / 2f
            Box(Modifier.fillMaxSize(), contentAlignment = if (clockLow) Alignment.TopCenter else Alignment.BottomCenter) {
                ClockEditBar(slot, state.bigClockStyles[slot], { model.setBigClockStyle(slot, it) },
                    onDone = { clockEditSlot = null }, enterFromTop = clockLow,
                    modifier = if (clockLow) Modifier.windowInsetsPadding(WindowInsets.folioSafeTop).padding(top = FolioSpace.SMALL.dp)
                        else Modifier.navigationBarsPadding().padding(bottom = FolioSpace.LARGE.dp))
            }
        }
    }
}

/** The free-placement overlay for a widget being placed by hand. */
@Composable
internal fun PlaceSlotOverlay(
    placeSlotSlot: StateSlot<Int?>,
    model: LauncherModel,
    state: LauncherState,
    drag: HomeDragState,
    resize: WidgetResize
) {
    var placeSlot by placeSlotSlot
    placeSlot?.let { slot ->
        val placement = model.placement(slot)
        val bounds = drag.regions[DropTarget.Widget(slot)]?.bounds
        if (placement == null || bounds == null) LaunchedEffect(slot) { placeSlot = null }
        else WidgetPlaceOverlay(placement, bounds, state.layout, resize.pitchX, resize.topPitch, resize.appPitch,
            onApply = { column, row -> model.placeWidgetFreely(slot, column, row); placeSlot = null }, onClose = { placeSlot = null })
    }
}

/** The resize preview and handle for the widget being resized. */
@Composable
internal fun BoxScope.WidgetResizeOverlay(
    resize: WidgetResize,
    model: LauncherModel,
    drag: HomeDragState,
    state: LauncherState,
    pageRows: (Int) -> Int,
    homeAppRows: Int
) {
    resize.slot?.let { slot ->
        val placement = model.placement(slot)
        val bounds = drag.regions[DropTarget.Widget(slot)]?.bounds
        if (placement != null && bounds != null) {
            val minW = resize.constraints?.minimum?.width ?: 2
            val minH = resize.constraints?.minimum?.height ?: 2
            val maxW = minOf(GRID_COLUMNS - placement.column, resize.constraints?.maximum?.width ?: GRID_COLUMNS)
            val maxH = minOf(pageRows(placement.page) - placement.row, resize.constraints?.maximum?.height ?: GRID_ROWS)
            val feasible = placement.page >= -1 && placement.row in 0 until GRID_ROWS &&
                !(placement.id >= 0 && resize.constraints == null) && minW <= maxW && minH <= maxH
            val candidate = resizeWidgetMakingRoom(state.layout, slot, resize.width, resize.height, homeAppRows)
            val valid = feasible && ((resize.width == placement.spanX && resize.height == placement.spanY) || candidate != state.layout)
            val widthPx = (bounds.width + (resize.width - placement.spanX) * resize.pitchX).coerceAtLeast(resize.pitchX)
            val density = LocalDensity.current
            fun resizeRowTop(row: Int) = if (row <= 2) row * resize.topPitch else 2 * resize.topPitch + (row - 2) * resize.appPitch
            val heightPx = (resizeRowTop(placement.row + resize.height) - resizeRowTop(placement.row) -
                with(density) { 18.dp.toPx() }).coerceAtLeast(resize.pitchY)
            Box(Modifier.offset { IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()) }
                .size(with(density) { widthPx.toDp() }, with(density) { heightPx.toDp() })
                .border(3.dp, if (valid) Color.White else FolioColors.InvalidDrop, RoundedCornerShape(FolioRadius.PANEL.dp))
                .testTag("widget-resize-preview-$slot")) {
                Box(Modifier.align(Alignment.BottomEnd).offset(12.dp, 12.dp).size(44.dp)
                    .background(if (valid) Color.White else FolioColors.InvalidDrop, CircleShape)
                    .testTag("widget-resize-handle-$slot")
                    .pointerInput(slot, resize.constraints) {
                        var dx = 0f; var dy = 0f; var startWidth = resize.width; var startHeight = resize.height
                        detectDragGestures(onDragStart = {
                            dx = 0f; dy = 0f; startWidth = resize.width; startHeight = resize.height
                        }, onDrag = { change, amount ->
                            change.consume(); dx += amount.x; dy += amount.y
                            if (feasible && resize.constraints?.canResizeHorizontally != false)
                                resize.width = (startWidth + (dx / resize.pitchX).roundToInt()).coerceIn(minW, maxW)
                            if (feasible && resize.constraints?.canResizeVertically != false)
                                resize.height = (startHeight + (dy / resize.pitchY).roundToInt()).coerceIn(minH, maxH)
                        })
                    }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.OpenInFull, stringResource(R.string.drag_to_resize_widget), tint = Ink, modifier = Modifier.size(22.dp))
                }
                Row(Modifier.align(Alignment.TopCenter).padding(top = FolioSpace.SMALL.dp)
                    .background(Glass.copy(alpha = .96f), RoundedCornerShape(FolioRadius.GROUPED_CARD.dp))) {
                    TextButton(onClick = { resize.stop() }) { Text(stringResource(R.string.cancel)) }
                    TextButton(enabled = valid, onClick = {
                        model.resizeWidget(slot, resize.width, resize.height); resize.stop()
                    }) { Text(stringResource(R.string.apply)) }
                }
                if (!feasible) Text(stringResource(R.string.move_this_widget_into_the_six_row_grid_b),
                    color = Color.White, modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(FolioRadius.CARD.dp)).background(Color.Black.copy(alpha = .65f)).padding(horizontal = FolioSpace.COMFY.dp, vertical = FolioSpace.COMPACT.dp))
            }
        }
    }
}
