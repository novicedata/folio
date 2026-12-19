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
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.SoftwareKeyboardController
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedback

// Section split S11 (bundle 3): the page overview, the folder overlays and Home's dialogs.

/** The page overview: reorder, hide, add and remove pages. The page-memory states arrive as
 *  slots because moving or hiding pages renumbers them and the resting pages follow — the
 *  follow logic stays here, writing the caller's states exactly as it did inline. */
@Composable
internal fun PageOverviewOverlay(
    pageOverviewSlot: StateSlot<Boolean>,
    savedPageSlot: StateSlot<Int>,
    lastHomePageSlot: StateSlot<Int>,
    homeMemorySlot: StateSlot<HomePageMemory>,
    overviewRealSlot: StateSlot<Int>,
    model: LauncherModel,
    scope: CoroutineScope,
    pager: LauncherPager
) {
    var pageOverview by pageOverviewSlot
    var savedPage by savedPageSlot
    var lastHomePage by lastHomePageSlot
    var homeMemory by homeMemorySlot
    var overviewReal by overviewRealSlot
    if (pageOverview) {
        val real by model.state.collectAsStateWithLifecycle()
        // Moving or hiding pages renumbers them: the page each screen rested on, and the saved one, follow the page they were on.
        fun pagesChanged(oldShown: List<Int>, order: List<Int>?) {
            val newShown = FocusPages.shown(model.state.value)
            fun follow(index: Int) = if (index < 0) index else HomePages.followShownIndex(index, oldShown, order, newShown)
            savedPage = follow(savedPage); lastHomePage = follow(lastHomePage)
            homeMemory = HomePageMemory(follow(homeMemory.cover), follow(homeMemory.inner))
            if (order != null) overviewReal = HomePages.remapPage(overviewReal, order)
        }
        val finish: (Int?) -> Unit = { open ->
            pageOverview = false
            val shown = FocusPages.shown(model.state.value)
            val goTo = open ?: overviewReal
            val index = shown.indexOf(goTo).takeIf { it >= 0 } ?: shown.indices.minByOrNull { kotlin.math.abs(shown[it] - goTo) } ?: 0
            scope.launch { pager.scrollToPage(index.coerceIn(0, maxOf(0, shown.size - 1))) }
        }
        val standIns = LocalSwappedApps.current
        val icons = remember(real.apps, standIns, real.hiddenApps) {
            real.apps.filter { it.id !in real.hiddenApps && it.available }
                .associate { it.id to (standIns[it.packageName] ?: it).icon.asImageBitmap() }
        }
        PageOverview(icons = icons, layout = real.layout, hidden = real.hiddenPages, appRows = real.homeAppRows, currentPage = overviewReal,
            canUndo = real.canUndoEdit,
            onMove = { from, to ->
                val before = FocusPages.shown(model.state.value)
                model.movePage(from, to)?.let { order -> pagesChanged(before, order) }
            },
            onSetHidden = { page, hide ->
                val before = FocusPages.shown(model.state.value)
                model.setPageHidden(page, hide).also { if (it) pagesChanged(before, null) }
            },
            // Adding and removing a page work on the real pages, so they are allowed while pages are hidden (not while a Focus limits them).
            onAddPage = { model.addPage() },
            onRemoveLast = { model.removeLastEmptyPage() },
            onUndo = {
                val before = FocusPages.shown(model.state.value)
                // An undone move sends the pages back, so the page Home is on goes with it.
                val order = model.undoPageOrder()
                if (model.undoEdit()) pagesChanged(before, order)
            },
            onOpen = { page -> finish(page) },
            onDone = { finish(null) })
    }
}

/** Turning to a newly made folder's page and the new-folder dialog. The folder panel itself
 *  stands in the activity's stack since 27.b.8.10.0 (see [HomeFolderOverlay]). */
@Composable
internal fun FolderOverlays(
    revealFolderPageSlot: StateSlot<Int?>,
    pager: LauncherPager,
    homePages: Int,
    overlays: HomeOverlays,
    appsById: Map<String, AppEntry>,
    state: LauncherState,
    model: LauncherModel,
    expandedWorkspace: Boolean,
    lastHomePage: () -> Int,
    homeAppRows: Int,
    newFolderTitle: String
) {
    var revealFolderPage by revealFolderPageSlot
    revealFolderPage?.let { page ->
        LaunchedEffect(page, homePages) { if (page < homePages) { pager.animateScrollToPage(page); revealFolderPage = null } }
    }
    overlays.newFolder?.let { firstId ->
        val first = appsById[firstId]
        // Existing folders first (the only other way in is dragging onto one), then a new folder with another app.
        val folders = state.folders.filter { firstId !in it.appIds }
        AlertDialog(onDismissRequest = { overlays.newFolder = null },
            title = { Text(when {
                first == null -> stringResource(if (folders.isEmpty()) R.string.create_folder else R.string.add_to_folder)
                folders.isEmpty() -> stringResource(R.string.create_folder_with_1_s, first.label)
                else -> stringResource(R.string.add_1_s_to_a_folder, first.label)
            }) },
            text = { LazyColumn(Modifier.heightIn(max = 420.dp).testTag("folder-app-picker")) {
                items(folders, key = { it.id }) { folder ->
                    TextButton(onClick = { model.addAppToFolder(folder.id, firstId); overlays.newFolder = null },
                        modifier = Modifier.fillMaxWidth().testTag("folder-add-${folder.id}")) {
                        Icon(Icons.Rounded.Folder, null, Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
                        Text("${folder.title} (${folder.appIds.size})", Modifier.weight(1f))
                    }
                }
                if (folders.isNotEmpty()) item("new-folder-header") {
                    Text(stringResource(R.string.new_folder_with), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f),
                        modifier = Modifier.padding(start = FolioSpace.MEDIUM.dp, top = FolioSpace.COMFY.dp, bottom = FolioSpace.TINY.dp))
                }
                items(pickerApps(state).filter { it.id != firstId && it.available && canStartFolderWith(state.layout, it.id) }, key = { it.id }) { second ->
                    TextButton(onClick = {
                        val preferredPage = state.layout.indexOfShortcut(firstId)?.let(::homeCellPage)
                            ?.takeIf { it >= 0 || expandedWorkspace } ?: lastHomePage().coerceIn(0, homePages - 1)
                        val blocked = state.widgetPlacements.flatMapTo(mutableSetOf()) { it.coveredIndices() }
                        val pages = (if (expandedWorkspace) listOf(-1) else emptyList()) + (0 until homePages)
                        val targetIndex = newFolderCell(state.layout, firstId, second.id, preferredPage, pages, blocked) { homeCellShown(it, homeAppRows) }
                        // Another page, or a new one, would leave the folder out of sight, so Home turns to it.
                        if (model.createFolder(firstId, second.id, targetIndex, newFolderTitle) != null && homeCellPage(targetIndex) != preferredPage)
                            revealFolderPage = homeCellPage(targetIndex)
                        overlays.newFolder = null
                    }, modifier = Modifier.fillMaxWidth().testTag("folder-app-${second.id}")) {
                        Text(second.label, Modifier.fillMaxWidth())
                    }
                }
            } }, confirmButton = { TextButton(onClick = { overlays.newFolder = null }) { Text(stringResource(R.string.cancel)) } })
    }
}

/**
 * The open folder's panel, standing in the activity's own stack since 27.b.8.10.0 — over the
 * folder's dim, where the split glass layer stood until this build. The panel stood inside the
 * Home screen's composition before, in its own Dialog window over it; in the activity's stack it
 * samples the ground Home posts itself, the way Spotlight does, and its glass stands from the
 * first frame of the travel. What it read from the screen that held it is published instead: the
 * pager's page, the workspace's standing and the screen's shown rows come through
 * [FolderOpening], struck by the screen that owns the pager, and a carry's drop finishes
 * through the same bridge. [sharedBlurPx] is
 * the shared overlay radius in pixels, the one the folder's field is struck from.
 */
@Composable
internal fun HomeFolderOverlay(
    overlays: HomeOverlays,
    appsById: Map<String, AppEntry>,
    state: LauncherState,
    model: LauncherModel,
    homePages: Int,
    drag: HomeDragState,
    folderEditing: Boolean,
    focusLock: FocusLock?,
    focus: FocusManager,
    keyboard: SoftwareKeyboardController?,
    haptic: HapticFeedback,
    homeEdit: HomeEditMode,
    homeView: android.view.View,
    sharedBlurPx: Float,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit
) {
    overlays.folder?.let { id ->
        state.folders.firstOrNull { it.id == id }?.let { folder ->
            val blocked = state.widgetPlacements.flatMapTo(mutableSetOf()) { it.coveredIndices() }
            val destinationPages = (if (FolderOpening.expanded) listOf(-1) else emptyList()) + (0 until homePages)
            val homeDestinations = destinationPages.mapNotNull { destinationPage ->
                (0 until HOME_CELLS).map { homeCellIndex(destinationPage, it) }
                    .firstOrNull { it !in blocked && homeCellShown(it, FolderOpening.homeRows) && state.layout.slotAt(it) == null }
            }
            FolderPanel(folder, appsById, drag, FolderOpening.page, homeDestinations,
                dockVacancies = state.dock.indices.filter { state.dock[it] == null },
                onDismiss = { overlays.folder = null }, onRename = { model.renameFolder(id, it) },
                color = state.folderColors[id], onColor = { model.setFolderColor(id, it) },
                size = if (folderEditing) state.folderSizes[id] else null, onSize = { model.setFolderSize(id, it) }, editing = folderEditing,
                onReorder = { appId, index -> model.moveFolderApp(id, appId, index) },
                onSortAlphabetically = { model.sortFolderAlphabetically(id) },
                onCarryStart = if (folderEditing && focusLock == null) {{
                    // The same pick-up as holding an app on Home: Home's own drag now has the icon, and Home goes into jiggle mode.
                    focus.clearFocus(); keyboard?.hide(); haptic.perform(FolioHaptic.PickedUp)
                    homeEdit.start()
                }} else null,
                onCarryFinish = { cancelled ->
                    val before = model.state.value.layout
                    val finish = FolderOpening.carryFinish
                    if (finish != null) finish(cancelled) else { drag.clear(); drag.landing.drop() }
                    if (!cancelled && model.state.value.layout != before) overlays.folder = null
                },
                // A Focus that hides Home pages locks editing, so there is nothing for Add Apps to do then.
                onLaunch = onLaunchFrom, onAddApps = if (focusLock == null) {{ overlays.addToFolder = id }} else null,
                onMoveOut = { appId, destination ->
                    if (model.removeAppFromFolder(id, appId, destination)) overlays.folder = model.folder(id)?.id
                },
                sharedBlurPx = sharedBlurPx)
        } ?: LaunchedEffect(id) { overlays.folder = null }
    }
}

/** The layout-backup dialogs and the widget setup dialogs. */
@Composable
internal fun HomeDialogs(
    launcherActivity: MainActivity,
    widgets: WidgetController,
    onSheetChange: (String) -> Unit,
    onLeaveTemporaryWidgetPage: () -> Unit,
    cancelLabel: String,
    shortConfirmation: Int
) {
    launcherActivity.backups.preview?.let { preview ->
        LayoutRestorePreview(preview, onRestore = {
            launcherActivity.backups.applyImport(); onSheetChange("")
        }, onCancel = launcherActivity.backups::cancelImport)
    }
    if (launcherActivity.backups.pickerPending) AlertDialog(onDismissRequest = {}, dismissible = false,
        title = { Text(stringResource(R.string.layout_document)) },
        text = { Text(stringResource(R.string.the_system_document_picker_is_still_open)) },
        confirmButton = { TextButton(onClick = { launcherActivity.backups.resumePendingPicker() },
            modifier = Modifier.testTag("backup-picker-resume")) { Text(stringResource(R.string.resume)) } },
        dismissButton = { TextButton(onClick = launcherActivity.backups::cancelImport,
            modifier = Modifier.testTag("backup-picker-cancel")) { Text(stringResource(R.string.cancel)) } })
    // A short confirmation ("Layout backup saved.") is a notice in Home's island, which nothing has to dismiss; a problem,
    // or a long message the person has to read (what a restore did, which widgets to reconnect), keeps its dialog.
    launcherActivity.backups.successMessage?.takeIf { launcherActivity.backups.errorMessage == null && it.length <= shortConfirmation }?.let { message ->
        LaunchedEffect(message) { FolioNotice.show(launcherActivity, message); launcherActivity.backups.clearMessage() }
    }
    (launcherActivity.backups.errorMessage ?: launcherActivity.backups.successMessage)?.takeIf { it.length > shortConfirmation || launcherActivity.backups.errorMessage != null }?.let { message ->
        AlertDialog(onDismissRequest = launcherActivity.backups::clearMessage,
            title = { Text(if (launcherActivity.backups.errorMessage != null) stringResource(R.string.layout_backup_problem) else stringResource(R.string.layout_backup)) },
            text = { Text(message) }, confirmButton = { TextButton(onClick = launcherActivity.backups::clearMessage) { Text(stringResource(R.string.ok)) } })
    }
    widgets.failureMessage?.let { message ->
        AlertDialog(onDismissRequest = widgets::clearFailure, title = { Text(stringResource(R.string.widget_not_added)) },
            text = { Text(message, Modifier.testTag("widget-bind-error")) },
            confirmButton = { TextButton(onClick = widgets::clearFailure) { Text(stringResource(R.string.ok)) } })
    }
    if (widgets.pendingPlacement != null && widgets.setupStatus != null) {
        AlertDialog(onDismissRequest = {}, dismissible = false, title = { Text(stringResource(R.string.finish_widget_setup)) },
            text = { Text(stringResource(R.string.the_widget_is_waiting_at_its_chosen_spot)) },
            confirmButton = { TextButton(onClick = widgets::finishPendingSetup,
                modifier = Modifier.description(R.string.continue_widget_setup)) { Text(stringResource(R.string.finish_setup)) } },
            dismissButton = { TextButton(onClick = { onLeaveTemporaryWidgetPage(); widgets.cancelPendingSetup() },
                modifier = Modifier.description(R.string.cancel_widget_setup)) { Text(cancelLabel) } })
    }
    widgets.reconfigureWidgetId?.let {
        AlertDialog(onDismissRequest = {}, dismissible = false, title = { Text(stringResource(R.string.widget_settings)) },
            text = { Text(stringResource(R.string.widget_settings_were_interrupted_resume)) },
            confirmButton = { TextButton(onClick = widgets::finishPendingReconfigure,
                modifier = Modifier.testTag("widget-reconfigure-resume")) { Text(stringResource(R.string.resume)) } },
            dismissButton = { TextButton(onClick = widgets::cancelPendingReconfigure,
                modifier = Modifier.testTag("widget-reconfigure-cancel")) { Text(stringResource(R.string.cancel)) } })
    }
}
