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
import androidx.compose.ui.hapticfeedback.HapticFeedback

// Section split S8: the widget context menu (long-press actions on a placed widget).

/** The actions popover for the widget in the picker's slot: resize, move, replace, stack, remove. */
@Composable
internal fun WidgetActions(
    model: LauncherModel,
    picker: WidgetRequest,
    geometry: HomeGeometry,
    pageRows: (Int) -> Int,
    visibleRows: Int,
    widgets: WidgetController,
    state: LauncherState,
    homeAppRows: Int,
    launcherActivity: MainActivity,
    swappedApps: Map<String, AppEntry>,
    resize: WidgetResize,
    haptic: HapticFeedback,
    homeEdit: HomeEditMode,
    homePages: Int,
    clockCustomize: Boolean,
    hinge: Hinge?,
    onSheetChange: (String) -> Unit,
    onClockEditSlotChange: (Int?) -> Unit,
    onPlaceSlotChange: (Int?) -> Unit
) {
    model.placement(picker.slot)?.let { placement ->
        val topPitch = (geometry.widgetHeight + 18f) / 2f
        val gridSizing = WidgetGridSizing(GRID_COLUMNS, pageRows(placement.page).coerceAtLeast(visibleRows), geometry.cellWidth,
            minOf(topPitch, geometry.rowHeight), maxOf(topPitch, geometry.rowHeight), 10f, 18f,
            topRowHeightDp = topPitch, appRowHeightDp = geometry.rowHeight)
        val constraints = widgets.manager.getAppWidgetInfo(placement.id)?.let { widgets.sizing(it, gridSizing) } ?: builtinWidgetConstraints(placement.id)
        WidgetContextMenu(placement, constraints, rows = pageRows(placement.page),
            stackCards = model.stackCards(placement.slot), stackLabel = { widgetLabel(launcherActivity, it, widgets, swappedApps) },
            stackRotate = state.stackRotate, onStackRotate = model::setStackRotate,
            onAddToStack = {
                picker.stackSlot = placement.slot; picker.slot = placement.slot
                picker.anyApp(); onSheetChange("widgets")
            },
            onRemoveFromStack = { model.removeFromStack(placement.slot, it) },
            onShowFirstInStack = { model.showFirstInStack(placement.slot, it) },
            canConfigure = widgets.canReconfigure(placement.id),
            onConfigure = { widgets.reconfigure(placement.id); onSheetChange("") },
            isValid = { x, y -> (x == placement.spanX && y == placement.spanY) || resizeWidgetMakingRoom(state.layout, picker.slot, x, y, homeAppRows) != state.layout },
            onResize = { x, y -> model.resizeWidget(picker.slot, x, y) },
            onStartResize = { x, y ->
                resize.start(picker.slot, x, y, constraints)
                onSheetChange("")
            },
            onMoveToPage = { page ->
                (0 until HOME_CELLS).firstOrNull { local ->
                    widgetCandidate(state.layout, placement.slot, page * HOME_CELLS + local,
                        placement.spanX, placement.spanY, visibleRows) != null
                }?.let { model.moveWidgetTo(placement.slot, page * HOME_CELLS + it) } == true
            }, homePages = homePages,
            onReplace = {
                picker.packageName = null
                picker.profileSerial = widgets.manager.getAppWidgetInfo(placement.id)?.profile?.let {
                    launcherActivity.getSystemService(UserManager::class.java).getSerialNumberForUser(it)
                }?.takeIf { it >= 0 }
                picker.exactTarget = false; onSheetChange("widgets")
            },
            onRemove = { widgets.remove(picker.slot); onSheetChange("") },
            onClose = { onSheetChange("") },
            onEditHome = { onSheetChange(""); haptic.perform(FolioHaptic.PickedUp); homeEdit.start() },
            onCustomize = if (placement.id == BIG_CLOCK_WIDGET && clockCustomize) {{ onClockEditSlotChange(placement.slot); onSheetChange("") }}
                else if (placement.id == PHOTO_WIDGET) {{ PhotoWidgetBus.requestOptions(); onSheetChange("") }} else null,
            onRemovePhoto = if (placement.id == PHOTO_WIDGET && PhotoWidgetStore.load(launcherActivity).uris.isNotEmpty()) {{ PhotoWidgetBus.removeCurrent(launcherActivity); onSheetChange("") }} else null,
            onPlace = if (placement.id == BIG_CLOCK_WIDGET && clockCustomize && !geometry.splitColumns && !(hinge?.let { it.active && !it.vertical } ?: false)) {{ onPlaceSlotChange(placement.slot); onSheetChange("") }} else null,
            onExpand = if (placement.id in BACKUP_BUILTIN_WIDGETS || placement.id < 0) {{ onSheetChange("expandedWidget") }} else null)
    }
}
