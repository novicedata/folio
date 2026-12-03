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
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedback

// Section split S10: the placement session overlay shown while a picked widget is being placed.

/** The placement ghost, its toolbar and the no-room message, drawn over Home while a widget
 *  session is active. Reads the picker's catalog and sizing through [WidgetPickerContext]. */
@Composable
internal fun BoxScope.WidgetPlacementOverlay(
    context: WidgetPickerContext,
    widgetDraft: WidgetPlacement?,
    widgetRawTarget: DropTarget.Home?,
    drag: HomeDragState,
    eligibleDragPages: Set<Int>,
    geometry: HomeGeometry,
    widgets: WidgetController,
    picker: WidgetRequest,
    launcherActivity: MainActivity,
    expandedWorkspace: Boolean,
    homePages: Int,
    scope: CoroutineScope,
    pager: LauncherPager,
    onBack: () -> Unit,
    onLeaveTemporaryWidgetPage: () -> Unit,
    sheetSlot: StateSlot<String>,
    widgetSessionSlot: StateSlot<WidgetPickerSession?>,
    widgetPlacementMessageSlot: StateSlot<String?>
) {
    var sheet by sheetSlot
    var widgetSession by widgetSessionSlot
    var widgetPlacementMessage by widgetPlacementMessageSlot
    val widgetPickerBack = onBack
    val leaveTemporaryWidgetPage = onLeaveTemporaryWidgetPage
    val catalog = context.catalog
    val pickerSizing = context.sizing
    val topPitch = context.topPitch
    widgetSession?.let { session ->
        val placementDensity = LocalDensity.current
        val sessionEntry = session.provider?.let { selected -> catalog?.firstOrNull {
            it.provider.provider == selected.provider && it.provider.profile == selected.profile } }
        // Legacy overflow replacements are locked to their existing view
        // bounds and may begin below the canonical six-row grid. They have
        // no Home-cell address; specialAnchor below is their visual anchor.
        val candidateIndex = widgetDraft?.takeIf { session.candidate == null }
            ?.let { homeCellIndex(it.page, it.row * GRID_COLUMNS + it.column) }
        val visualIndex = candidateIndex ?: widgetRawTarget?.index ?: session.targetIndex
        val specialAnchor = session.candidate?.let { drag.regions[DropTarget.Widget(session.slot)]?.bounds }
        val anchor = specialAnchor ?: visualIndex?.let { drag.regions[DropTarget.Home(it)]?.bounds }
        Box(Modifier.fillMaxSize().testTag("widget-placement-mode")
            .then(if (!session.dragging && session.candidate == null) Modifier.pointerInput(session.slot, session.span) {
                detectTapGestures { local ->
                    val point = local + drag.rootOrigin
                    val cell = drag.regions.values.firstOrNull {
                        it.target is DropTarget.Home && it.page in eligibleDragPages && it.bounds.contains(point)
                    }?.target as? DropTarget.Home
                    cell?.let { widgetSession = session.copy(pointer = point, targetIndex = it.index) }
                }
            } else Modifier)) {
            if (anchor != null) {
                val density = LocalDensity.current
                val cellWidthPx = with(density) { geometry.cellWidth.dp.toPx() }
                fun pickerRowTop(row: Int): Float = if (row <= 2) row * with(density) { topPitch.dp.toPx() }
                    else with(density) { (geometry.widgetHeight + 18f + (row - 2) * geometry.rowHeight).dp.toPx() }
                val candidateRow = homeCellLocal(visualIndex ?: 0) / GRID_COLUMNS
                val previewWidth = specialAnchor?.let { with(density) { it.width.toDp() } }
                    ?: with(density) { (cellWidthPx * session.span.width - 10.dp.toPx()).toDp() }
                val previewHeight = specialAnchor?.let { with(density) { it.height.toDp() } }
                    ?: with(density) { (pickerRowTop(candidateRow + session.span.height) -
                        pickerRowTop(candidateRow) - 18.dp.toPx()).coerceAtLeast(48.dp.toPx()).toDp() }
                val previewX = if (specialAnchor != null) anchor.left
                    else anchor.left + with(density) { 5.dp.toPx() }
                Surface(Modifier.offset { IntOffset(previewX.roundToInt(), anchor.top.roundToInt()) }
                    .size(previewWidth, previewHeight).testTag("widget-placement-preview")
                    .semantics { stateDescription = if (widgetDraft != null) launcherActivity.getString(R.string.ready_to_place) else launcherActivity.getString(R.string.no_room_here) },
                    color = if (widgetDraft != null) Glass.copy(alpha = .82f) else Color(0xFFE7B6B6).copy(alpha = .9f),
                    shape = RoundedCornerShape(FolioRadius.PANEL.dp), border = androidx.compose.foundation.BorderStroke(3.dp,
                        if (widgetDraft != null) Color.White else FolioColors.InvalidDrop)) {
                    Box(Modifier.fillMaxSize()) {
                        if (sessionEntry != null) WidgetProviderPreview(sessionEntry, session.span,
                            Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(18.dp)))
                        else Column(Modifier.align(Alignment.Center).padding(FolioSpace.MEDIUM.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(session.provider?.loadLabel(launcherActivity.packageManager)?.toString()
                                ?: when (session.builtinId) {
                                    CLOCK_WIDGET -> stringResource(R.string.clock)
                                    DATE_WIDGET -> stringResource(R.string.date)
                                    UP_NEXT_WIDGET -> stringResource(R.string.up_next)
                                    SUGGESTIONS_WIDGET -> stringResource(R.string.suggestions)
                                    BIG_CLOCK_WIDGET -> stringResource(R.string.big_clock)
                                    MUSIC_WIDGET -> stringResource(R.string.music)
                                    PHOTO_WIDGET -> stringResource(R.string.photos_widget)
                                    SEARCH_WIDGET -> stringResource(R.string.search)
                                    else -> stringResource(R.string.widget_panel)
                                }, color = Ink,
                                textAlign = TextAlign.Center)
                            Text("${session.span.width} × ${session.span.height}", color = Ink)
                        }
                        if (widgetDraft == null) Box(Modifier.matchParentSize()
                            .background(Color(0xFFB83B3B).copy(alpha = .34f)), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.no_room_here), color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else if (session.dragging) {
                val noRoomHere = stringResource(R.string.no_room_here)
                Surface(Modifier.offset { IntOffset((session.pointer.x - 90.dp.toPx()).roundToInt(),
                    (session.pointer.y - 60.dp.toPx()).roundToInt()) }.size(180.dp, 120.dp)
                    .testTag("widget-placement-preview").semantics { stateDescription = noRoomHere },
                    color = Color(0xFFE7B6B6).copy(alpha = .9f), shape = RoundedCornerShape(FolioRadius.PANEL.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (sessionEntry != null) WidgetProviderPreview(sessionEntry, session.span,
                            Modifier.fillMaxSize().padding(5.dp).clip(RoundedCornerShape(18.dp)))
                        Box(Modifier.matchParentSize().background(Color(0xFFB83B3B).copy(alpha = .34f)),
                            contentAlignment = Alignment.Center) { Text(stringResource(R.string.no_room_here), color = Color.White) }
                    }
                }
            }
            // Last, so it stays on top of the ghost and Cancel / Place always get the tap.
            Row(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.folioSafeTop).padding(top = FolioSpace.SMALL.dp)
                .background(Glass.copy(alpha = .97f), RoundedCornerShape(22.dp))
                .testTag("widget-placement-toolbar"), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = widgetPickerBack) { Text(stringResource(R.string.back_to_widgets)) }
                if (session.candidate != null) Text(stringResource(R.string.replace_here), color = Ink,
                    modifier = Modifier.testTag("widget-replacement-locked"))
                val targetPage = homeCellPage(session.targetIndex ?: 0)
                if (!session.dragging && session.candidate == null) IconButton(
                    enabled = targetPage > if (expandedWorkspace) -1 else 0, onClick = {
                    val local = homeCellLocal(session.targetIndex ?: 0)
                    val page = targetPage - 1
                    widgetSession = session.copy(targetIndex = homeCellIndex(page, local))
                    scope.launch { pager.animateScrollToPage(page.coerceAtLeast(0)) }
                }) { Icon(Icons.Rounded.ChevronLeft, stringResource(R.string.previous_home_page)) }
                Text("${session.span.width} × ${session.span.height}", color = Ink)
                if (!session.dragging && session.candidate == null) IconButton(enabled = targetPage < homePages, onClick = {
                    val local = homeCellLocal(session.targetIndex ?: 0)
                    val page = (targetPage + 1).coerceAtMost(homePages)
                    widgetSession = session.copy(targetIndex = homeCellIndex(page, local))
                    scope.launch { pager.animateScrollToPage(page.coerceAtLeast(0)) }
                }) { Icon(Icons.Rounded.ChevronRight, stringResource(R.string.next_home_page)) }
                if (!session.dragging) TextButton(enabled = widgetDraft != null, onClick = {
                    widgetDraft?.let { draft ->
                        val contentSize = specialAnchor?.let { bounds -> with(placementDensity) {
                            WidgetContentSize(bounds.width.toDp().value, bounds.height.toDp().value)
                        } }
                        session.provider?.let { widgets.add(draft, it, pickerSizing, contentSize) }
                            ?: session.builtinId?.let { widgets.setBuiltin(draft.copy(id = it)) }
                        widgetSession = null; sheet = ""; picker.packageName = null
                    }
                }, modifier = Modifier.testTag("widget-placement-apply")) { Text(stringResource(R.string.place)) }
                TextButton(onClick = { leaveTemporaryWidgetPage(); widgetSession = null; sheet = ""; picker.packageName = null },
                    modifier = Modifier.testTag("widget-placement-cancel")) { Text(stringResource(R.string.cancel)) }
            }
        }
    }
    widgetPlacementMessage?.let { message ->
        Surface(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(FolioSpace.XL.dp),
            color = Glass, shape = RoundedCornerShape(FolioRadius.FLOATING.dp)) { Text(message, Modifier.padding(FolioSpace.LARGE.dp), color = Ink) }
    }
}
