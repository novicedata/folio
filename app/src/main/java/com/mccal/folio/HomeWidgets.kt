@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mccal.folio

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun WidgetSlot(id: Int, slot: Int, controller: WidgetController, modifier: Modifier, onAdd: () -> Unit, fallback: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var restoreMessage by remember(slot) { mutableStateOf<String?>(null) }
    BoxWithConstraints(modifier.clip(RoundedCornerShape(FolioRadius.PANEL.dp)).testTag("widget-slot-$slot")) {
        val displayedContentSize = WidgetContentSize(maxWidth.value, maxHeight.value)
        if (id == NEEDS_BINDING_WIDGET) {
            val restore = controller.restoreDescriptor(slot)
            Surface(Modifier.fillMaxSize().testTag("widget-restore-$slot"), color = Glass.copy(alpha = .88f),
                shape = RoundedCornerShape(FolioRadius.PANEL.dp), border = androidx.compose.foundation.BorderStroke(2.dp, Color.White.copy(alpha = .7f))) {
                Column(Modifier.padding(FolioSpace.MEDIUM.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(restore?.title ?: stringResource(R.string.saved_widget), color = Ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Text(restore?.profileLabel ?: stringResource(R.string.unavailable_profile), color = Ink.copy(alpha = .72f),
                        style = MaterialTheme.typography.bodySmall)
                    restoreMessage?.let { Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
                    Row {
                        TextButton(onClick = {
                            if (!controller.rebindRestoredWidget(slot, contentSize = displayedContentSize))
                                restoreMessage = context.getString(R.string.that_provider_or_profile_isn_t_available)
                        },
                            modifier = Modifier.testTag("widget-restore-reconnect-$slot")) { Text(stringResource(R.string.reconnect)) }
                        TextButton(onClick = onAdd, modifier = Modifier.testTag("widget-restore-replace-$slot")) { Text(stringResource(R.string.replace)) }
                    }
                }
            }
            return@BoxWithConstraints
        }
        // Looked up again when the app comes back (see rememberWidgetInfo), so a disabled app's widget recovers.
        val info = rememberWidgetInfo(controller.manager, id)
        // Screenshot Mode: a swapped app's widget would show its real content, so it is a plain card instead.
        val standIn = info?.provider?.packageName?.let { LocalSwappedApps.current[it] }
        if (info == null) fallback()
        else if (standIn != null) Surface(Modifier.fillMaxSize().testTag("widget-swapped-$slot"), color = Glass.copy(alpha = .88f),
            shape = RoundedCornerShape(FolioRadius.PANEL.dp)) {
            Box(contentAlignment = Alignment.Center) { Text(standIn.label, color = Ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
        }
        else {
            key(id) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(FolioRadius.PANEL.dp))) {
                    AndroidView(factory = { context -> controller.host.createView(context, id, info) },
                        modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

internal fun widgetLabel(context: android.content.Context, id: Int, controller: WidgetController, swapped: Map<String, AppEntry> = emptyMap()) = when (id) {
    EMPTY_WIDGET -> context.getString(R.string.add_widget)
    else -> controller.manager.getAppWidgetInfo(id)?.provider?.packageName?.let { swapped[it]?.label } ?: controller.label(id)
}

@Composable
internal fun MovableWidget(id: Int, slot: Int, controller: WidgetController, drag: HomeDragState,
    target: DropTarget?, modifier: Modifier, page: Int, onAdd: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cell = DropTarget.Widget(slot)
    val edit = LocalHomeEdit.current
    val cards = WidgetStacks.cards(id, LocalWidgetStacks.current[slot])
    val isTarget = drag.active && target == cell
    val targetScale by androidx.compose.animation.core.animateFloatAsState(
        if (isTarget) 1.02f else 1f, FolioMotion.spring(FolioMotion.Control), label = "widgetTargetScale"
    )
    Box(modifier.dropRegion(drag, cell, page = page, widgetId = id)
        // Where the widget is, so holding it opens its menu beside it (WidgetContextMenu); measured outside the drop-target scale.
        // On screen, not in the window: the menu's dialog measures itself on screen, and the two differ in split screen.
        .onGloballyPositioned {
            val toScreen = it.positionOnScreen() - it.positionInWindow()
            WidgetBounds.update(slot, it.boundsInWindow().translate(toScreen).toAndroidBounds())
        }
        .then(if (id != EMPTY_WIDGET && !drag.active) Modifier.jiggle("widget-$slot", amount = .4f) else Modifier)
        .graphicsLayer { scaleX = targetScale; scaleY = targetScale }) {
        val chrome = Modifier.fillMaxSize()
            .alpha(if (drag.source?.target == cell) .3f else 1f)
            .then(if (isTarget) Modifier.background(Color.White.copy(alpha = .12f), RoundedCornerShape(FolioRadius.PANEL.dp)) else Modifier)
            .border(if (isTarget) 1.5.dp else 0.dp,
                if (isTarget) Color.White.copy(alpha = .85f) else Color.Transparent, RoundedCornerShape(FolioRadius.PANEL.dp))
            .semantics { onLongClick(context.getString(R.string.move_or_replace_widget)) { onAdd(); true } }
        if (cards.size > 1) SmartStack(cards, slot, controller, chrome, onAdd)
        else WidgetSlot(id, slot, controller, chrome, onAdd, fallback = { UnavailableWidgetCard(id, slot, onAdd = onAdd) })
    if (edit.active && id != EMPTY_WIDGET) JiggleRemoveButton(stringResource(R.string.remove_widget), inset = (-6).dp) { edit.onRemove(cell) }
    }
}

/**
 * The tile for a widget whose provider Android can no longer find: what to do instead of leaving a dead tile.
 * The only card Home draws itself now; everything else on Home is a hosted provider widget.
 */
/** Tile heights, in dp, at which the unavailable-widget tile has room for its icon and for a second 48 dp button. */
private const val RECOVERY_ICON_DP = 112
private const val RECOVERY_TWO_BUTTONS_DP = 168

@Composable
internal fun UnavailableWidgetCard(id: Int, slot: Int, onAdd: () -> Unit) {
    val edit = LocalHomeEdit.current
    Surface(Modifier.fillMaxSize().clickable(onClick = onAdd), color = Glass.copy(alpha = .18f),
        shape = RoundedCornerShape(FolioRadius.PANEL.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .25f))) {
        // A widget slot can be as short as 88 dp; a 48 dp button each for Choose again and Remove, a label and the icon need
        // 160 dp, so the extras drop out as the tile gets shorter and everything that stays is fully inside it.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val recovery = id >= 0 && slot >= 0
            val room = maxHeight
            val tall = room >= RECOVERY_TWO_BUTTONS_DP.dp
            val showIcon = !recovery || room >= RECOVERY_ICON_DP.dp
            Column(Modifier.fillMaxSize().padding(if (room < RECOVERY_ICON_DP.dp) FolioSpace.SMALL.dp else FolioSpace.MEDIUM.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                if (showIcon) Icon(Icons.Rounded.Add, null, tint = Color.White)
                Text(if (id >= 0) stringResource(R.string.widget_unavailable) else stringResource(R.string.add_widget), color = Color.White, fontSize = FolioType.GROUP_LABEL.sp)
                // A widget whose app still can't be found: say what to do instead of leaving a dead tile. Remove is offered
                // for a lone widget on a Home slot with room for it, never for a card inside a stack (that would take the whole
                // stack); edit mode can always remove it.
                if (recovery) {
                    TextButton(onClick = onAdd, modifier = Modifier.testTag("widget-unavailable-choose-$slot")) {
                        Text(stringResource(R.string.choose_again), color = Color.White, fontSize = FolioType.GROUP_LABEL.sp)
                    }
                    if (tall && WidgetStacks.cards(id, LocalWidgetStacks.current[slot]).size <= 1)
                        TextButton(onClick = { edit.onRemove(DropTarget.Widget(slot)) }, modifier = Modifier.testTag("widget-unavailable-remove-$slot")) {
                            Text(stringResource(R.string.remove), color = Color.White, fontSize = FolioType.GROUP_LABEL.sp)
                        }
                }
            }
        }
    }
}

/** Apps and launching for the Smart Stack's relevance read (provided by Home). */
internal class HomeApps(val apps: List<AppEntry>, val launch: (AppEntry) -> Unit)
internal val LocalHomeApps = staticCompositionLocalOf { HomeApps(emptyList()) {} }

/**
 * iOS Smart Stack: swipe up or down between the widgets in one spot. Dots on the side show while flipping;
 * with Smart Rotate on, the stack moves to the most relevant widget while Home is open.
 */
/** When each stack last looked, by slot, for as long as the process lives (a stack's page can leave composition and come back). */
internal object SmartRotateClock {
    private val checks = java.util.concurrent.ConcurrentHashMap<Int, Long>()

    /** The last check for [slot], or [now] when it has none yet (a new stack waits the full time once). */
    fun lastCheck(slot: Int, now: Long): Long = checks.getOrPut(slot) { now }

    fun record(slot: Int, now: Long) { checks[slot] = now }

    fun forget(slot: Int) { checks.remove(slot) }

    internal fun clearForTest() = checks.clear()
}

@Composable
internal fun SmartStack(cards: List<Int>, slot: Int, controller: WidgetController, modifier: Modifier, onAdd: () -> Unit) {
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { cards.size })
    val rotate = LocalStackRotate.current
    val haptic = LocalHapticFeedback.current
    var lastSettled by remember { mutableIntStateOf(0) }
    LaunchedEffect(pager.settledPage) {
        if (pager.settledPage != lastSettled) haptic.perform(FolioHaptic.Step)
        lastSettled = pager.settledPage
    }
    // Smart Rotate, like iOS: every 15 minutes the stack moves to the widget that matters now: an event starting
    // within the hour for Up Next, or an app you usually open around this time for its widget.
    val context = androidx.compose.ui.platform.LocalContext.current
    val homeApps = LocalHomeApps.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    // When the stack last looked, on a clock that keeps running while Home is away, so a resume picks up the wait
    // where it was instead of starting 15 minutes over (W-3: before, opening any app reset it and it rarely fired).
    // Kept per stack outside this composable: swiping several pages away drops the page from the pager, and a remembered
    // value would go with it and start the wait over on return.
    LaunchedEffect(rotate, cards, lifecycleOwner) {
        // Only while Home is in front: a stack that rotates behind another app burns a read of usage stats and the
        // calendar for a screen nobody is looking at (DYN-15).
        if (rotate) lifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { while (true) {
            delay(Suggestions.smartRotateWait(android.os.SystemClock.elapsedRealtime(), SmartRotateClock.lastCheck(slot, android.os.SystemClock.elapsedRealtime())))
            SmartRotateClock.record(slot, android.os.SystemClock.elapsedRealtime())
            val relevance = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val apps = Suggestions.packageRelevance(context, homeApps.apps)
                cards.map { id -> when {
                    id >= 0 -> controller.manager.getAppWidgetInfo(id)?.provider?.packageName?.let { apps[it] } ?: 0.0
                    else -> 0.0
                } }
            }
            val pick = Suggestions.smartStackPick(relevance, pager.currentPage)
            if (pick != null && !pager.isScrollInProgress) pager.animateScrollToPage(pick)
        }
    } }
    var dotsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(pager.isScrollInProgress) { if (pager.isScrollInProgress) dotsVisible = true else { delay(1_200); dotsVisible = false } }
    Box(modifier) {
        androidx.compose.foundation.pager.VerticalPager(pager, Modifier.fillMaxSize().clip(RoundedCornerShape(FolioRadius.PANEL.dp)),
            key = { cards[it] }, beyondViewportPageCount = 0) { page ->
            val card = cards[page]
            WidgetSlot(card, slot, controller, Modifier.fillMaxSize(), onAdd, fallback = { UnavailableWidgetCard(card, slot, onAdd = onAdd) })
        }
        val dotsAlpha by animateFloatAsState(if (dotsVisible) 1f else 0f, label = "stack dots")
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 5.dp).alpha(dotsAlpha)
            .background(Color.Black.copy(alpha = .28f), RoundedCornerShape(50)).padding(horizontal = 3.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(FolioSpace.TINY.dp)) {
            repeat(cards.size) { index ->
                Box(Modifier.size(5.dp).background(Color.White.copy(alpha = if (index == pager.currentPage) 1f else .4f), CircleShape))
            }
        }
    }
}
