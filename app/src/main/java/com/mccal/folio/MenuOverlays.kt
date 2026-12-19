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
import androidx.compose.ui.unit.IntRect
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedback

// Section split S11 (bundle 2): the stack, panel, context-menu and edit-menu overlays.

/** The stack fan, the add-to-folder sheet and the stack editor. */
@Composable
internal fun StackOverlays(
    overlays: HomeOverlays,
    appsById: Map<String, AppEntry>,
    state: LauncherState,
    model: LauncherModel,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit
) {
    appsById[overlays.stackFan]?.let { anchor ->
        val stacked = state.iconStacks[anchor.id].orEmpty().mapNotNull(appsById::get)
        if (stacked.isEmpty()) LaunchedEffect(anchor.id) { overlays.stackFan = null }
        else IconStackFan(anchor, stacked, onDismiss = { overlays.stackFan = null }) { overlays.stackFan = null; onLaunchFrom(it, IconBounds.of(anchor.id)) }
    }
    overlays.addToFolder?.let { id ->
        val target = model.folder(id)
        if (target == null) LaunchedEffect(id) { overlays.addToFolder = null }
        else ModalBottomSheet(onDismissRequest = { overlays.addToFolder = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            FolderAppsEditor(target, pickerApps(state), onDone = { picked ->
                if (picked.isNotEmpty()) model.addAppsToFolder(id, picked)
                overlays.addToFolder = null
            })
        }
    }
    appsById[overlays.stackEditor]?.let { anchor ->
        ModalBottomSheet(onDismissRequest = { overlays.stackEditor = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            IconStackEditor(anchor, state.apps.filter { it.id !in state.hiddenApps }, state.iconStacks[anchor.id].orEmpty(),
                onToggle = { model.toggleStackApp(anchor.id, it) }, onDone = { overlays.stackEditor = null })
        }
    }
}

/** The app panel (the large preview card for one app). */
@Composable
internal fun AppPanelOverlay(
    overlays: HomeOverlays,
    appsById: Map<String, AppEntry>,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit
) {
    appsById[overlays.panel]?.let { app ->
        AppPanel(app, onDismiss = { overlays.panel = null }, onOpen = { overlays.panel = null; onLaunchFrom(app, IconBounds.of(app.id)) })
    }
}

/** The app context menu and the remove, icon-editor and rename dialogs that hang off it. */
@Composable
internal fun AppMenuOverlays(
    overlays: HomeOverlays,
    appsById: Map<String, AppEntry>,
    state: LauncherState,
    model: LauncherModel,
    widgets: WidgetController,
    focusLock: FocusLock?,
    launcherActivity: MainActivity,
    haptic: HapticFeedback,
    homeEdit: HomeEditMode,
    picker: WidgetRequest,
    onSheetChange: (String) -> Unit,
    deleteApp: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    lastHomePage: () -> Int,
    homePages: Int
) {
    appsById[overlays.menu]?.let { app ->
        val pinned = state.layout.indexOfShortcut(app.id) != null
        val packageName = app.packageName
        val hasWidgets = packageName.isNotEmpty() && runCatching {
            widgets.providersForPackage(packageName, app.user)
        }.getOrDefault(emptyList()).isNotEmpty()
        val openWidgetsFor: (() -> Unit)? = if (hasWidgets) {{
            val page = lastHomePage().coerceIn(0, homePages - 1)
            picker.targetIndex = homeCellIndex(page, 0); picker.exactTarget = false
            picker.slot = model.nextWidgetSlot(); picker.packageName = packageName
            picker.profileSerial = app.userSerial; overlays.menu = null; onSheetChange("widgets")
        }} else null
        // iPhone-style menu next to the icon; "Edit Home Screen" starts jiggle mode for moving.
        AppContextMenu(app, onHome = pinned, hidden = app.id in state.hiddenApps,
            lockedBy = focusLock?.let { lock -> lock.mode?.let { stringResource(R.string.home_editing_is_off_while_1_is_on, it.name) } ?: stringResource(R.string.home_editing_is_off_while_pages_are_hidden) },
            onDismiss = { overlays.menu = null }, onMove = { overlays.menu = null; haptic.perform(FolioHaptic.PickedUp); homeEdit.start() },
            onAddOrRemove = { if (app.isShortcut) model.deleteShortcut(app) else model.setPinned(app.id, !pinned); overlays.menu = null },
            onCreateFolder = { overlays.newFolder = app.id; overlays.menu = null }, hasFolders = state.folders.any { app.id !in it.appIds },
            onWidgets = openWidgetsFor,
            onToggleHidden = { model.setHidden(app.id, app.id !in state.hiddenApps); overlays.menu = null },
            onInfo = { onAppInfo(app); overlays.menu = null },
            onRename = { overlays.rename = app.id; overlays.menu = null },
            onEditIcon = if (app.isShortcut) null else {{ overlays.iconEditor = app.id; overlays.menu = null }},
            onStack = if (pinned) {{ overlays.stackEditor = app.id; overlays.menu = null }} else null,
            onRemoveApp = { overlays.removeApp = app.id; overlays.menu = null },
            onDeleteApp = if (!app.isShortcut && canDelete(cameWithPhone(launcherActivity, app), app.isWork)) {{
                overlays.menu = null; deleteApp(app) }} else null,
            iconActions = if (!FeatureGate.ICON_ACTIONS.isOpen(launcherActivity) || SafeMode.active) emptyList()
                else iconActionMenuRows(state.iconActions[app.id]) { ref -> ActionRunner.run(launcherActivity, ref, ActionSource.ICON) })
    }
    appsById[overlays.removeApp]?.let { app ->
        val onHome = state.layout.indexOfShortcut(app.id) != null
        val options = remember(app.id, app.iconFrom, onHome) { removeOptions(cameWithPhone(launcherActivity, app), app.isWork, onHome) }
        RemoveAppAlert(app, options, onDismiss = { overlays.removeApp = null }, onChoice = { choice ->
            overlays.removeApp = null
            when (choice) {
                RemoveChoice.DELETE -> deleteApp(app)
                RemoveChoice.REMOVE_FROM_HOME -> model.setPinned(app.id, false)
            }
        })
    }
    appsById[overlays.iconEditor]?.let { app ->
        ModalBottomSheet(onDismissRequest = { overlays.iconEditor = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            AppIconEditor(app, state.appIconStyles[app.id] ?: AppIconOverride(), onChange = { model.setAppIconStyle(app.id, it) }, onDone = { overlays.iconEditor = null },
                actions = if (FeatureGate.ICON_ACTIONS.isOpen(launcherActivity) && !SafeMode.active) state.iconActions[app.id] ?: IconActions() else null,
                // The real apps: while Screenshot Mode swaps them, Home's state carries the stand-ins' names.
                apps = model.state.collectAsStateWithLifecycle().value.apps, onActions = { model.setIconActions(app.id, it) })
        }
    }
    appsById[overlays.rename]?.let { app ->
        RenameAppAlert(app, onDismiss = { overlays.rename = null }, onRename = { model.renameApp(app.id, it); overlays.rename = null })
    }
}

/** The Customize Home sheet (icon style and tint). */
@Composable
internal fun CustomizeHomeOverlay(
    customizeHome: Boolean,
    state: LauncherState,
    model: LauncherModel,
    onCustomizeHomeChange: (Boolean) -> Unit
) {
    if (customizeHome) CustomizeHomeSheet(sample = state.apps.firstOrNull(), style = state.iconStyle, tint = state.iconTint,
        tintFromWallpaper = state.iconTintFromWallpaper, onStyle = { model.setIconStyle(it, state.iconTint) },
        onTintFromWallpaper = { model.setIconTintFromWallpaper(true) },
        onTint = { model.setIconTintFromWallpaper(false); model.setIconStyle(IconStyle.TINTED, it) },
        onDone = { onCustomizeHomeChange(false) })
}

/** The edit menu anchored to the Edit pill: widgets, wallpaper, look, pages. */
@Composable
internal fun EmptyCellMenuOverlay(
    overlays: HomeOverlays,
    editPillBounds: IntRect?,
    homeEdit: HomeEditMode,
    picker: WidgetRequest,
    model: LauncherModel,
    state: LauncherState,
    onSheetChange: (String) -> Unit,
    onCustomizeHomeChange: (Boolean) -> Unit,
    openPageOverview: () -> Unit,
    focusLock: FocusLock?,
    scope: CoroutineScope,
    pager: LauncherPager,
    homePages: Int
) {
    homeEdit.todayAction?.let { action ->
        LaunchedEffect(action) {
            homeEdit.todayAction = null
            when (action) {
                TodayAction.CUSTOMIZE -> onCustomizeHomeChange(true)
                TodayAction.WALLPAPER -> onSheetChange("settings:wallpaper")
                TodayAction.PAGES -> openPageOverview()
            }
        }
    }
    overlays.emptyCell?.let { index ->
        HomeEditMenu(anchor = editPillBounds.takeIf { homeEdit.active }, onDismiss = { overlays.emptyCell = null },
            onWidgets = {
                picker.targetIndex = index; picker.exactTarget = true; picker.slot = model.nextWidgetSlot(); picker.packageName = null; picker.profileSerial = null
                onSheetChange("widgets")
            }, onWallpaper = { onSheetChange("settings:wallpaper") },
            onLook = { onCustomizeHomeChange(true) },
            onCustomize = { onSheetChange("settings") },
            onPageOverview = openPageOverview,
            onAddPage = if (focusLock == null) {{ val page = model.addPage(); if (page >= 0) scope.launch { pager.animateScrollToPage(page) } }} else null,
            onRemovePage = if (focusLock == null && homeCellPage(index) == homePages - 1 && homePages > 1 && state.layout.contentPageCount < homePages) {{
                if (model.removeLastEmptyPage()) scope.launch { pager.animateScrollToPage(homePages - 2) }
            }} else null)
    }
}
