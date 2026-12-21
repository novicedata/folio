@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mccal.folio

import androidx.compose.ui.res.pluralStringResource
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
internal fun DockAppColumn(
    savedDock: List<String?>,
    previewDock: List<String?>,
    appsById: Map<String, AppEntry>,
    rowHeight: Float,
    iconSize: Float,
    drag: HomeDragState,
    target: DropTarget?,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onChoose: (Int) -> Unit,
    /** The folders behind any folder ids in the dock, and opening one (a tap, like a Home folder). */
    folders: Map<String, FolderEntry>,
    onFolder: (String) -> Unit,
    magnify: Boolean = false,
    /** How far the icon under the finger swells at its peak (Harborline's Amount), and whether crossing apps ticks. */
    magnifyAmount: Float = .38f,
    magnifyTick: Boolean = true,
    leftHanded: Boolean = false,
    /** Lay the dock out left to right (the bottom bar) instead of top to bottom (the side rail). */
    horizontal: Boolean = false,
    /** The backdrop a folder tile in the dock strikes its glass over (27.b.8.7.90): Home's combined
     *  backdrop, the one the dock's own glass reads — the dock stands in no layer of it, so a tile
     *  sampling it cannot feed on itself. Null keeps the tile's flat plate. */
    backdrop: Backdrop? = null,
) {
    val chooseDockLabel = stringResource(R.string.choose_dock_app)
    val usedRecentlyLabel = stringResource(R.string.used_recently)
    val draggedId = drag.source?.appId
    // One slot along the dock's axis; rowHeight is the pitch either way.
    fun Modifier.slot(index: Int) = if (horizontal) fillMaxHeight().width(rowHeight.dp).offset(x = (rowHeight * index).dp)
        else fillMaxWidth().height(rowHeight.dp).offset(y = (rowHeight * index).dp)
    val edit = LocalHomeEdit.current
    val dockTarget = (target as? DropTarget.Dock)?.index
    val source = drag.source?.target as? DropTarget.Dock
    val draggedPreviewIndex = previewDock.indexOf(draggedId)
    val hiddenIndex = when {
        !drag.active || !drag.moved -> null
        dockTarget != null -> draggedPreviewIndex.takeIf { it >= 0 }
        source != null && target !is DropTarget.Home -> draggedPreviewIndex.takeIf { it >= 0 }
        else -> null
    }
    // While a long-press holds a dock app whose menu is open, its cell stays at full opacity, like a
    // Home cell (see HomeWorkspace dimDragged): the icon grows in its cell and comes back to its own
    // size when the menu opens. It only dims once the finger moves and the icon is really carried away.
    val dimDragged = drag.active && !drag.moved && source != null && LocalOpenMenuId.current != draggedId
    val launchBounds = remember(savedDock.size) { List(savedDock.size) { android.graphics.Rect() } }
    val interactions = remember(savedDock.size) { List(savedDock.size) { MutableInteractionSource() } }
    val touches = remember(savedDock.size) { List(savedDock.size) { IconTouch() } }
    val menuId = LocalOpenMenuId.current
    val reduceMotion = LocalReduceMotion.current
    // The icon stays dipped for a moment after a tap, until the app is up.
    var launchingSlot by remember { mutableIntStateOf(-1) }
    LaunchedEffect(launchingSlot) { if (launchingSlot >= 0) { delay(PressFeedback.HOLD_MS); launchingSlot = -1 } }
    val slotScales = savedDock.indices.map { index ->
        val pressed by interactions[index].collectIsPressedAsState()
        val launching = launchingSlot == index
        // The long-press grow is slow (Duo takes about 0.55 s to peak); every other move answers on Quick.
        val growing = FolioMotion.v2 && !reduceMotion && pressed && !launching
        animateFloatAsState(PressFeedback.scale(pressed, menuId != null && menuId == savedDock[index], reduceMotion, PressFeedback.Kind.DOCK, FolioMotion.v2, launching), FolioMotion.spring(if (growing) PressFeedback.GROW_SPRING else PressFeedback.springFor(PressFeedback.Kind.DOCK, FolioMotion.v2)), label = "dock press $index")
    }
    val slotAlphas = savedDock.indices.map { index ->
        val pressed by interactions[index].collectIsPressedAsState()
        animateFloatAsState(PressFeedback.alpha(pressed, menuId != null && menuId == savedDock[index], PressFeedback.Kind.DOCK, FolioMotion.v2), FolioMotion.spring(PressFeedback.springFor(PressFeedback.Kind.DOCK, FolioMotion.v2)), label = "dock press alpha")
    }
    val density = LocalDensity.current
    val rowHeightPx = with(density) { rowHeight.dp.toPx() }
    // Harbor-style magnification: icons swell under the finger as it slides along the dock (touches pass through).
    var touchY by remember { mutableStateOf<Float?>(null) }
    val haptic = LocalHapticFeedback.current
    fun along(position: Offset) = if (horizontal) position.x else position.y
    Box((if (horizontal) Modifier.fillMaxHeight().width((rowHeight * savedDock.size).dp) else Modifier.fillMaxWidth().height((rowHeight * savedDock.size).dp))
        .then(if (!magnify) Modifier else Modifier.pointerInput(horizontal, magnifyTick) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            touchY = along(down.position)
            var lastRow = (along(down.position) / rowHeightPx).toInt()
            while (true) {
                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                touchY = along(change.position)
                val row = (along(change.position) / rowHeightPx).toInt()
                if (row != lastRow) { lastRow = row; if (magnifyTick) haptic.perform(FolioHaptic.Scrub) }
            }
            touchY = null
        }
    })) {
        savedDock.indices.forEach { index ->
            val cell = DropTarget.Dock(index)
            val savedApp = appsById[savedDock[index]]
            val savedFolder = savedDock[index]?.let { folders[it] }
            val previewId = previewDock.getOrNull(index)
            Box(Modifier.slot(index), contentAlignment = Alignment.Center) {
                if (previewId == null && hiddenIndex != index)
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            val dockClick = { if (savedApp != null) { if (!edit.active) { launchingSlot = index; onLaunch(savedApp, launchBounds[index]) } } else if (savedFolder != null) { if (!edit.active) onFolder(savedFolder.id) } else onChoose(index) }
            // No ripple: it greyed the whole dock cell, where Duo dims only the icon and its badge (the press
            // alpha above). Home, folder and library icons already pass null.
            val indication: androidx.compose.foundation.Indication? = null
            // A dock icon opens the app panel like a Home icon: a flick up, or the TalkBack action.
            val openPanel = LocalAppPanel.current
            val dockGestures = rememberIconGestures(savedApp, interactions[index], indication, openPanel, null, dockClick,
                plain = Modifier.iconSwipes(savedApp?.let { app -> openPanel?.let { { it(app) } } }, null)
                    .combinedClickable(interactionSource = interactions[index], indication = indication, role = Role.Button, onClick = dockClick, onLongClick = null))
            val dockActions = dockGestures.customActions + rememberPanelActions(savedApp, openPanel)
            Box(Modifier.slot(index)
                .testTag("dock-slot-$index").dropRegion(drag, cell, savedApp?.id ?: savedFolder?.id)
                .semantics(mergeDescendants = true) { contentDescription = savedApp?.label ?: savedFolder?.title ?: "Choose dock app ${index + 1}" }
                .iconTouch(touches[index])
                .then(dockGestures.modifier)
                .semantics {
                    onLongClick(chooseDockLabel) { onChoose(index); true }
                    if (dockActions.isNotEmpty()) customActions = dockActions
                })
        }

        val ids = (savedDock + previewDock).filterNotNull().distinct()
        ids.forEach { id ->
            val savedIndex = savedDock.indexOf(id)
            val previewIndex = previewDock.indexOf(id)
            val renderIndex = previewIndex.takeIf { it >= 0 } ?: savedIndex.takeIf { it >= 0 } ?: return@forEach
            val app = appsById[id] ?: return@forEach
            key(id) {
                val animatedOffset by animateIntOffsetAsState(
                    if (horizontal) IntOffset((renderIndex * rowHeightPx).roundToInt(), 0) else IntOffset(0, (renderIndex * rowHeightPx).roundToInt()),
                    animationSpec = if (drag.active) FolioMotion.spring(FolioMotion.Snap, IntOffset(1, 1))
                        else androidx.compose.animation.core.snap(), label = "dock insertion $id") // english-only
                val visible = previewIndex >= 0 && renderIndex != hiddenIndex
                val opacity by animateFloatAsState(
                    if (!visible) 0f else if (dimDragged && id == draggedId) .28f else 1f,
                    label = "dock insertion visibility $id", // english-only
                )
                Box(Modifier.offset { animatedOffset }.then(if (horizontal) Modifier.fillMaxHeight().width(rowHeight.dp) else Modifier.fillMaxWidth().height(rowHeight.dp)).graphicsLayer { alpha = opacity * drag.landing.cellAlpha(id) }
                    .testTag("dock-app-$id"), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(iconSize.dp).testTag("dock-icon-$id")
                        .onGloballyPositioned { if (savedIndex >= 0) { launchBounds[savedIndex].set(it.boundsInWindow().toAndroidBounds()); IconBounds.update(id, launchBounds[savedIndex]) } }
                        .jiggle(id).foldMotionIcon()) {
                        val removedIcons = LocalRemovedIcons.current
                        val magnification by animateFloatAsState(touchY?.let { y ->
                            val center = (renderIndex + .5f) * rowHeightPx
                            1f + magnifyAmount * (1f - kotlin.math.abs(center - y) / (rowHeightPx * 1.5f)).coerceAtLeast(0f)
                        } ?: 1f, FolioMotion.spring(FolioMotion.Control), label = "dock magnify $id") // english-only
                        AppIcon(app, null, Modifier.fillMaxSize().graphicsLayer {
                            val s = slotScales[renderIndex].value * magnification; scaleX = s; scaleY = s
                            val touch = touches[renderIndex]
                            alpha = if (launchingSlot == renderIndex || menuId == id || (touch.down && !touch.held)) 1f
                                else slotAlphas[renderIndex].value
                            if (!app.available) alpha *= UNAVAILABLE_APP_ALPHA
                            // Grow toward the screen, away from the edge the dock sits on.
                            transformOrigin = if (horizontal) androidx.compose.ui.graphics.TransformOrigin(.5f, 1f)
                                else androidx.compose.ui.graphics.TransformOrigin(if (leftHanded) 0f else 1f, .5f)
                        }.iconDim(touches[renderIndex], launchingSlot == renderIndex, menuId == id, slotAlphas[renderIndex]), shape = TileIconShape)
                        if (edit.active && savedIndex >= 0) JiggleRemoveButton(stringResource(R.string.remove_from_dock, app.label), inset = 6.dp) {
                            removedIcons?.launch(app, launchBounds[savedIndex], iconSize.dp, false)
                            edit.onRemove(DropTarget.Dock(savedIndex))
                        }
                    }
                    // Recent-app dot (Beta): below the icon in a horizontal dock, on the screen side of a side dock.
                    if (!edit.active && app.iconFrom == null && app.packageName in LocalRecentPackages.current) Box(Modifier
                        .align(if (horizontal) Alignment.BottomCenter else if (leftHanded) Alignment.CenterEnd else Alignment.CenterStart)
                        .size(5.dp).background(Color.White.copy(alpha = .8f), CircleShape)
                        .semantics { contentDescription = usedRecentlyLabel })
                }
            }
        }

        // Folders in the dock render like the apps above: they slide to their preview place while
        // the dock rearranges, and the tile itself is the Home one, without its name under it.
        val folderIds = (savedDock + previewDock).filterNotNull().filter(::isFolderId).distinct()
        folderIds.forEach { id ->
            val folder = folders[id] ?: return@forEach
            val savedIndex = savedDock.indexOf(id)
            val previewIndex = previewDock.indexOf(id)
            val renderIndex = previewIndex.takeIf { it >= 0 } ?: savedIndex.takeIf { it >= 0 } ?: return@forEach
            key(id) {
                val animatedOffset by animateIntOffsetAsState(
                    if (horizontal) IntOffset((renderIndex * rowHeightPx).roundToInt(), 0) else IntOffset(0, (renderIndex * rowHeightPx).roundToInt()),
                    animationSpec = if (drag.active) FolioMotion.spring(FolioMotion.Snap, IntOffset(1, 1))
                        else androidx.compose.animation.core.snap(), label = "dock folder insertion $id") // english-only
                val visible = previewIndex >= 0 && renderIndex != hiddenIndex
                val opacity by animateFloatAsState(
                    if (!visible) 0f else if (dimDragged && id == draggedId) .28f else 1f,
                    label = "dock folder visibility $id", // english-only
                )
                Box(Modifier.offset { animatedOffset }.then(if (horizontal) Modifier.fillMaxHeight().width(rowHeight.dp) else Modifier.fillMaxWidth().height(rowHeight.dp)).graphicsLayer { alpha = opacity * drag.landing.cellAlpha(id) }
                    .testTag("dock-folder-$id"), contentAlignment = Alignment.Center) {
                    val bounds = remember { android.graphics.Rect() }
                    val removedIcons = LocalRemovedIcons.current
                    val tint = LocalFolderColors.current[folder.id]?.let { Color(it) }
                    val remove = stringResource(R.string.remove_from_dock, folder.title)
                    Box(Modifier.size(iconSize.dp)
                        .semantics {
                            if (edit.active && savedIndex >= 0) customActions = listOf(CustomAccessibilityAction(remove) {
                                removedIcons?.launchFolder(RemovedFolder(folder.title, tint, folder.appIds.take(9).mapNotNull { appsById[it] }), bounds, iconSize.dp, false)
                                edit.onRemove(DropTarget.Dock(savedIndex))
                                true
                            })
                        }
                        .onGloballyPositioned { bounds.set(it.boundsInWindow().toAndroidBounds()) }) {
                        FolderTile(folder, appsById, iconSize, false, drag, null,
                            onLaunchApp = { app -> onLaunch(app, null) },
                            onClick = { if (!edit.active) onFolder(id) },
                            backdrop = backdrop)
                    }
                }
            }
        }
    }
}

internal fun <T> List<T>.slicePage(range: IntRange): List<T> =
    if (isEmpty() || range.first >= size) emptyList() else subList(range.first, minOf(range.last + 1, size))

@Composable
internal fun FolderTile(folder: FolderEntry, apps: Map<String, AppEntry>, size: Float, labels: Boolean,
    drag: HomeDragState, page: Int?, modifier: Modifier = Modifier,
    onLaunchApp: ((AppEntry) -> Unit)? = null,
    /** The minus in the corner while icons wiggle; null outside edit mode. */
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit,
    /** The rest between the folder's icon and its name: the Duo's own for this window, carried on the
     *  geometry (LayoutModel's duoLabelGap). The default is the 9 dp every screen stood at before the
     *  per-screen strike (27.b.8.4.10). */
    labelGap: Dp = 9.dp,
    /** The backdrop the tile's glass strikes over (27.b.8.7.90): Home's tiles read the wallpaper's
     *  own recorded layer — the pager's layer holds the tiles themselves, so a tile sampling the
     *  combined backdrop would feed on itself — and the dock's tile reads Home's combined backdrop,
     *  the dock standing in no layer of it. Null keeps the tile's flat plate. */
    backdrop: Backdrop? = null) {
    val counts0 = LocalBadgeCounts.current
    val dots0 = LocalBadgeDots.current
    // The folder's count is the sum of the numbers that can be counted (27.b.8.7.81): an app whose
    // tally is not exact — the ones standing in the dots set — contributes nothing to it, where
    // before it lent the total its raw notification size, so a folder of one uncountable app
    // announced one unread over an inside with no numbered badge at all. The spoken label here
    // and the tile's drawn badge below count this same sum, so the two never disagree.
    val unread = folder.appIds.mapNotNull { apps[it]?.let(BadgeKey::of) }.distinct().sumOf { if (it in dots0) 0 else counts0[it] ?: 0 }
    val folderApps = pluralStringResource(R.plurals.folder_apps, folder.appIds.size, folder.title, folder.appIds.size)
    val folderLabel = if (unread > 0) pluralStringResource(R.plurals.folder_unread, unread, folderApps, unread) else folderApps
    // The whole cell takes the drop, not just the icon, so an app held near a folder's label still goes in.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Observe down before the pager delays clickable feedback. Only clickable opens the folder.
    val touch = remember(folder.id) { IconTouch() }
    var opening by remember { mutableStateOf(false) }
    LaunchedEffect(opening) { if (opening) { delay(PressFeedback.HOLD_MS / 2); opening = false } }
    val lifted = LocalOpenMenuId.current == folder.id
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val editActive = LocalHomeEdit.current.active
    var swipeDistY by remember { mutableFloatStateOf(0f) }
    val swipeModifier = if (onLaunchApp != null && !editActive && !drag.active) {
        Modifier.pointerInput(folder.id) {
            detectVerticalDragGestures(
                onDragStart = { swipeDistY = 0f },
                onDragEnd = {
                    if (swipeDistY < -32f) {
                        val first = folder.appIds.firstOrNull()?.let { apps[it] }
                        if (first != null) {
                            haptic.perform(FolioHaptic.Open)
                            onLaunchApp(first)
                        }
                    }
                    swipeDistY = 0f
                },
                onDragCancel = { swipeDistY = 0f }
            ) { change, dragAmount ->
                if (dragAmount < 0) change.consume()
                swipeDistY += dragAmount
            }
        }
    } else Modifier

    val remove = stringResource(R.string.remove_folder_from_home, folder.title)
    val removedIcons = LocalRemovedIcons.current
    val tint = LocalFolderColors.current[folder.id]?.let { Color(it) }
    val bounds = remember { android.graphics.Rect() }
    Column(modifier.then(swipeModifier).iconTouch(touch).clickable(interactionSource = interaction, indication = null, onClick = { if (FolioMotion.v2) opening = true; onClick() }).dropRegion(drag, DropTarget.Folder(folder.id), page = page, folderId = folder.id)
        .semantics(mergeDescendants = true) {
            contentDescription = folderLabel
            if (onRemove != null) customActions = listOf(CustomAccessibilityAction(remove) {
                removedIcons?.launchFolder(RemovedFolder(folder.title, tint, folder.appIds.take(9).mapNotNull { apps[it] }), bounds, size.dp, labels)
                onRemove()
                true
            })
        }, horizontalAlignment = Alignment.CenterHorizontally) {
        // An app held over this folder says so before you let go: the folder lifts a little, and the drop is what adds it.
        // A tile with no page of its own (the dock's) answers for the unpaged regions only:
        // its own folder target is one of them, which is all this check compares against.
        val hovered = drag.moved && drag.source?.appId?.let { !isFolderId(it) } == true &&
            drag.destination(drag.pointer, if (page != null) setOf(page) else emptySet())?.target == DropTarget.Folder(folder.id)
        val lift by animateFloatAsState(if (hovered) 1.12f else 1f, FolioMotion.spring(FolioMotion.Quick), label = "folder hover")
        // Only the active tile observes the handoff. Other folders and their
        // badges keep their recorded glass throughout the animation.
        val tileAlpha by remember(folder.id) {
            derivedStateOf {
                val openId = FolderOpening.id
                if (FolioMotion.v2 && openId == folder.id)
                    FolderOpening.tileAlpha(folder.id, openId, FolderOpening.progress)
                else 1f
            }
        }
        Box(Modifier.size(size.dp).graphicsLayer { scaleX = lift; scaleY = lift
                alpha = tileAlpha }
            .onGloballyPositioned { bounds.set(it.boundsInWindow().toAndroidBounds()); IconBounds.update(folder.id, bounds) }
            .jiggle(folder.id).foldMotionIcon().pressFeedback(pressed, lifted, launching = opening, touch = touch, cornerShape = TileIconShape, kind = PressFeedback.Kind.FOLDER)) {
            // Like iOS: a folder's badge is the total of its apps' badges (each app counted once).
            val look = LocalIconLook.current
            val counts = LocalBadgeCounts.current
            val dots = LocalBadgeDots.current
            val keys = folder.appIds.mapNotNull { apps[it]?.let(BadgeKey::of) }.distinct()
            val total = if (look.badges == BadgeStyle.OFF) 0 else keys.sumOf { if (it in dots) 0 else counts[it] ?: 0 }
            // The total stands as its number (27.b.8.7.80, the owner's word): an app inside whose
            // count cannot be trusted no longer turns the folder's badge into the numberless dot —
            // inside a folder a badge is its number or nothing (27.b.8.7.79), and the tile that
            // opens the folder keeps the same rule. The chosen style still rules the shape: off
            // is off, and a dot chosen as the style stays a dot. And the sum counts only what can
            // be counted (27.b.8.7.81): an untrusted app lends the total nothing at all — before,
            // its tally stood in at its raw notification size, so the tile could show a 1 the
            // folder's inside had no numbered badge to answer for; a total of none draws no
            // badge here, not even the dot.
            val folderBadge = badgeShape(look.badges, dot = false)
            // The tile's plate (27.b.8.7.90, the owner's struck mockup): the Duo's folder tile is
            // frosted glass standing on the scene behind it, so the plate strikes the glass over
            // the backdrop its seat hands it. The lens reads its corners off a round shape of the
            // tile's own tangent length, the way the dock's glass reads its own, and the standing
            // clip keeps the tile's superellipse for its silhouette; the trim is the glass's thin
            // rim where the flat plate's plain border stood. With no backdrop in hand, or on a
            // runtime without render effects, the tile keeps the flat plate it stood at.
            // The tile's glass reads the rail's own measures whole (27.b.8.7.94, the owner's
            // word): the frost is the rail's blur (FOLIO_RAIL_BLUR_DP, where the shared recipe's
            // 1.2 stood), the band and the strength the recipe's as the rail reads them, and
            // the surface is the rail's one wash — DockGlassTint at the rail's fixed share,
            // drawn by luminosity. The white veil the plain tile wore since 27.b.8.7.90 (the
            // folder panels' .27) goes: it was the milk in the tile's colour, and the rail
            // wears no veil over its glass. A folder the owner coloured keeps its colour over
            // the glass at the strength the flat plate stood at (.78), with the rail's tint
            // over it as it stood since 27.b.8.7.93.
            val glassRecipe = rememberGlassRecipe()
            val rimHighlight = rememberFolioRimHighlight()
            val railTint = DockGlassTint
            val tileGlassShape = RoundedCornerShape((size * TILE_ICON_TANGENT_FRACTION).dp)
            val plate = if (backdrop != null && isRenderEffectSupported()) Modifier.drawBackdrop(backdrop, shape = { tileGlassShape },
                effects = { folioGlassEffects(FOLIO_RAIL_BLUR_DP, glassRecipe.bandDp, glassRecipe.strengthDp) },
                highlight = { rimHighlight },
                shadow = null,
                onDrawSurface = { if (tint != null) drawRect(tint.copy(alpha = .78f))
                    drawRect(railTint.copy(alpha = FOLIO_RAIL_TINT_ALPHA), blendMode = BlendMode.Luminosity) })
                .folioGlassTrim(TileIconShape)
            else Modifier.background(tint?.copy(alpha = .78f) ?: Glass.copy(alpha = .72f)).border(1.dp, Color.White.copy(alpha = .55f), TileIconShape)
            Box(Modifier.fillMaxSize().clip(TileIconShape).then(plate)
                .testTag("folder-drop-${folder.id}")) {
            // The minis (27.b.8.7.90, drawn together 27.b.8.7.91): the folder's first nine
            // apps in a three-by-three — a mini .21 of the tile, the gaps between the minis
            // narrowed to .04 at the owner's word (the nine stood too far apart), and the
            // inset taking what is left (.145), so the nine cluster toward the tile's middle
            // — where four large minis stood in a two-by-two before.
            val mini = size * .21f
            val gap = size * .04f
            val inset = (size - mini * 3f - gap * 2f) / 2f
            Column(Modifier.fillMaxSize().padding(inset.dp), verticalArrangement = Arrangement.spacedBy(gap.dp)) {
                for (row in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                    for (column in 0 until 3) {
                        val app = folder.appIds.getOrNull(row * 3 + column)?.let { apps[it] }
                        if (app != null) AppIcon(app, null, Modifier.size(mini.dp).clip(TileIconShape))
                        else Spacer(Modifier.size(mini.dp))
                    }
                }
            }
            }
            val pop = rememberBadgeAppeared(total)
            // The badge is hidden while the tile hands over to the panel, but the handover progress is
            // read only while drawing — reading it in composition (27.b.8.11.50) made every folder tile
            // recompose every frame and re-strike its glass. The gate below reads the same alpha the
            // tile's own layer reads, so the badge leaves with the tile and returns with it, on the same
            // frame. With the motion pass off the tile never fades, so the badge stays as it stood.
            if (total > 0) Box(Modifier.matchParentSize().drawWithContent {
                if (tileAlpha == 1f) drawContent()
            }) {
                IconBadge(total, folderBadge, look.badgeColor.fixed?.let { Color(it) } ?: BadgeRed, look.badgeLook, look.badgeSize.scale, pop = pop)
            }

        }
        // The same line height as an app's label (AppTile), cap and all (A11Y-13): left to the theme's, the folder's name sat lower in its
        // cell the larger the font, under the Search pill at 200%.
        val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
        if (labels) Text(folder.title, color = LocalHomeInk.current.primary, fontSize = (LocalLabelSize.current.sp * labelFactor).sp,
            lineHeight = (LocalLabelSize.current.lineSp * labelFactor).sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = labelGap),
            style = TextStyle(fontFamily = FolioFonts.Text, shadow = LocalHomeInk.current.labelShadow))
    }
}

/** How faint the icon of an app that is turned off or unavailable is drawn, the same .4 as other disabled controls. */
private const val UNAVAILABLE_APP_ALPHA = .4f

@Composable
internal fun AppTile(app: AppEntry, size: Float, labels: Boolean, modifier: Modifier = Modifier, onClick: (android.graphics.Rect) -> Unit, onLongClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
    /** How far a folder plate has grown behind this icon, 0 to 1, while another app is held over its middle (FolderOrRoom). */
    plate: (() -> Float)? = null,
    /** The rest between the icon and its name: the Duo's own for this window, carried on the geometry
     *  (LayoutModel's duoLabelGap). The default is the 9 dp every screen stood at before the per-screen
     *  strike (27.b.8.4.10). */
    labelGap: Dp = 9.dp) {
    val appOptionsLabel = stringResource(R.string.app_options)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // After a tap the icon stays dipped for a moment while the app starts; while this icon's menu is open it is back to its own size.
    var launching by remember { mutableStateOf(false) }
    LaunchedEffect(launching) { if (launching) { delay(PressFeedback.HOLD_MS); launching = false } }
    val lifted = LocalOpenMenuId.current == app.id
    // No size animation: after folding, the cover's icons must appear at their own size on the first frame.
    val iconSize = size.dp
    val bounds = remember { android.graphics.Rect() }
    // Removing leaves a copy of the icon behind to shrink away (RemovedIcons); the layout itself changes at once.
    val removedIcons = LocalRemovedIcons.current
    val removeIcon = onRemove?.let { remove -> { removedIcons?.launch(app, bounds, size.dp, labels); remove() } }
    val openPanel = LocalAppPanel.current
    // Icon Actions: an icon with saved actions gets swipes, a double tap and TalkBack actions for them; any other runs
    // exactly the code it always did (see rememberIconGestures).
    val stack = if (app.id in LocalStackedApps.current) LocalIconStack.current else null
    // A tap holds the icon dipped while the app starts (press feedback), whichever path the tap takes.
    val touch = remember(app.id) { IconTouch() }
    val tap = { if (onRemove == null) launching = true; onClick(bounds) }
    val gestures = rememberIconGestures(app, interaction, null, openPanel, stack, tap,
        plain = Modifier.iconSwipes(openPanel?.let { { it(app) } }, stack?.let { { it(app) } })
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = tap))
    val a11yActions = gestures.customActions + rememberPanelActions(app, openPanel)
    // The drawn badge is not read on its own, so its count joins the icon's name: "Messages, 5 notifications" (or "has notifications" for a dot).
    val badgeLook = LocalIconLook.current
    val badgeKey = BadgeKey.of(app)
    val badgeCount = if (badgeLook.badges == BadgeStyle.OFF || app.iconFrom != null) 0 else LocalBadgeCounts.current[badgeKey] ?: 0
    val spokenLabel = when (badgeSpeech(badgeCount, badgeShape(badgeLook.badges, badgeKey in LocalBadgeDots.current))) {
        BadgeSpeech.COUNT -> pluralStringResource(R.plurals.folder_unread, badgeCount, app.label, badgeCount)
        BadgeSpeech.DOT -> stringResource(R.string.app_has_notifications, app.label)
        BadgeSpeech.NONE -> app.label
    }
    Column(modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = spokenLabel }
        .iconTouch(touch, onScrollTap = tap)
        .then(gestures.modifier)
        .semantics {
            onLongClick(appOptionsLabel) { onLongClick(); true }
            // Every action is also here, so nothing depends on a gesture (TalkBack's Actions list).
            if (a11yActions.isNotEmpty()) customActions = a11yActions
        }.padding(horizontal = FolioSpace.HAIR.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        // Bounds are read outside the wiggle layer so jiggling doesn't report a new position every frame.
        Box(Modifier.size(iconSize).onGloballyPositioned { bounds.set(it.boundsInWindow().toAndroidBounds()); IconBounds.update(app.id, bounds) }
            .jiggle(app.id).foldMotionIcon()) {
            // The folder plate grows behind the icon and the icon shrinks into it; under Reduce Motion the plate only fades in.
            val still = LocalReduceMotion.current
            if (plate != null) Box(Modifier.matchParentSize().graphicsLayer {
                val p = plate()
                alpha = if (still) p else if (p > .001f) 1f else 0f
                val grown = 1f + FolderOrRoom.PLATE_GROWTH * (if (still) 1f else p); scaleX = grown; scaleY = grown
            }.background(Glass.copy(alpha = .72f), TileIconShape).border(1.dp, Color.White.copy(alpha = .55f), TileIconShape))
            if (app.id in LocalStackedApps.current) StackPeek(iconSize)
            AppIcon(app, null, Modifier.fillMaxSize()
                .graphicsLayer {
                    if (plate != null && !still) { val inside = 1f - (1f - FolderOrRoom.ICON_INSIDE) * plate(); scaleX = inside; scaleY = inside }
                    // An app that is turned off keeps its place, dimmed, until it comes back (see keptWhileDisabled).
                    if (!app.available) alpha = UNAVAILABLE_APP_ALPHA
                }
                .pressFeedback(pressed, lifted, touch = touch, launching = launching, cornerShape = TileIconShape, kind = PressFeedback.Kind.APP), shape = TileIconShape)
            if (removeIcon != null) JiggleRemoveButton(stringResource(R.string.remove_from_home_2, app.label), onRemove = removeIcon)
        }
        val ink = LocalHomeInk.current
        // The rest between an icon and its name is the Duo's own for this screen
        // (27.b.8.4.10, re-measured posture by posture): about 5 dp on the cover
        // and the wide screen, about 11 upright. The 8.4.7 strike padded every
        // posture by the same 9 dp off a figure that mixed the postures together,
        // which left two of them about 4 dp too wide and the upright still short.
        // The folder tile's name keeps the same rest.
        if (labels) Row(Modifier.padding(top = labelGap), verticalAlignment = Alignment.CenterVertically) {
            if (app.iconFrom == null) NewAppDot(app.packageName)
            // A11Y-13: an icon's label is glanceable chrome in a cell that cannot grow, as on iOS; it follows the font scale to 130%.
            val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
            Text(app.label, color = ink.primary, fontSize = (LocalLabelSize.current.sp * labelFactor).sp, lineHeight = (LocalLabelSize.current.lineSp * labelFactor).sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = TextStyle(fontFamily = FolioFonts.Text, shadow = ink.labelShadow))
        }
    }
}
