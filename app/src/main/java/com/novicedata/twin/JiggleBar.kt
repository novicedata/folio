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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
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
import androidx.compose.ui.semantics.*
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
    // The lift is as much as the strip above the bar allows, up to JIGGLE_BAR_LIFT: the pills' drawn top sits ~10 dp inside the bar's
    // box, and keeps 4 dp from the window's top edge. A short, wide window has no strip, so its bar stays on screen and Home gives
    // way for what the lift falls short by (HomePagePane reads it from here).
    val barStripDp = if (barBoxTopPx < 0f) JIGGLE_BAR_LIFT else with(density) { barBoxTopPx.toDp() } + 6.dp
    SideEffect { homeEdit.barLift = barStripDp.coerceIn(0.dp, JIGGLE_BAR_LIFT) }
    androidx.compose.animation.AnimatedVisibility(homeEdit.active && sheet.isEmpty(),
        // At the top in every posture, as on iOS, clear of the Dynamic Island. Unfolded it used to sit at the bottom beside
        // the page dots and the Library button, where Edit, Undo and Redo crowded them. Unfolded, the pills gather at the
        // pager's far end, away from the island at the middle of the top edge.
        Modifier.align(if (state.leftHanded) Alignment.TopEnd else Alignment.TopStart).width(pagerWidth)
            .onGloballyPositioned { onBarBoxTopChange(it.positionInWindow().y) }
            .then(if (geometry.expanded) Modifier.offset(y = -homeEdit.barLift) else Modifier),
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { -it / 2 },
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { -it / 2 }) {
        val editPage = pager.currentPage.coerceIn(0, homePages - 1)
        val done = stringResource(R.string.done)
        val settings = stringResource(R.string.twin_settings)
        val undo = stringResource(R.string.undo)
        val redo = stringResource(R.string.redo)
        Box(Modifier.fillMaxWidth().padding(end = 4.dp).testTag("jiggle-bar"), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.size(52.dp, JIGGLE_BAR_ROW)
                .onGloballyPositioned { onEditPillBoundsChange(it.boundsInWindow().roundToIntRect()) }
                .testTag("jiggle-customize")
                .semantics {
                    customActions = buildList {
                        add(CustomAccessibilityAction(done) { homeEdit.stop(); true })
                        add(CustomAccessibilityAction(settings) { homeEdit.stop(); onSheetChange("settings"); true })
                        if (state.canUndoEdit) add(CustomAccessibilityAction(undo) { model.undoEdit(); true })
                        if (model.canRedoEdit(state.layout)) add(CustomAccessibilityAction(redo) { model.redoEdit(); true })
                    }
                }
                .clickable(role = Role.Button, interactionSource = null, indication = null) {
                    haptic.perform(TwinHaptic.Step)
                    overlays.emptyCell = homeEdit.lastEmptyIndex?.takeIf { homeCellPage(it) == editPage } ?: homeCellIndex(editPage, 0)
                }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(50.dp, 26.dp).dialogGlass(Offset.Zero, 13, .32f, Color.Black),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Brush, stringResource(R.string.customize), Modifier.size(18.dp), tint = Color.White)
                }
            }
        }
    }
    return false // Add lives in the menu in every posture.
}
