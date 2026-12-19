package com.mccal.folio

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

internal data class DragRegion(val target: DropTarget, val bounds: Rect, val appId: String?, val page: Int?,
    val widgetId: Int? = null, val folderId: String? = null, val scope: String? = null) {
    val movable get() = appId != null || (widgetId != null && widgetId != EMPTY_WIDGET)
}

@Stable
internal class HomeDragState {
    val regions = mutableStateMapOf<DropTarget, DragRegion>()
    private val regionOwners = mutableMapOf<DropTarget, Any>()
    /** A library app tiled twice at once (a Suggestion and its own category) cannot share the one
     *  region a target holds in [regions], so the second tile parks here: [hit] looks in both, and a
     *  parked tile is promoted when the tile in [regions] leaves. Only library targets ever park —
     *  everywhere else a target has exactly one tile by construction. */
    private val parkedRegions = mutableStateMapOf<DropTarget, List<Pair<Any, DragRegion>>>()
    var source by mutableStateOf<DragRegion?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var origin by mutableStateOf(Offset.Zero)
    var rootBounds by mutableStateOf(Rect.Zero)
    val rootOrigin get() = rootBounds.topLeft
    var originPage = 0
    var moved by mutableStateOf(false)
    var activeSourceScope by mutableStateOf<String?>(null)
    /** A library tile has been picked up (27.b.8.7.35): while the carry stands, the library's
     *  columns do not scroll, so the list cannot run out from under the carried tile. Struck
     *  by the arbiter at the pick-up itself — never while a hold's wait stands, so a scroll
     *  begun on the column answers the finger at once — and cleared when the session ends,
     *  however it ends. Through 27.b.8.7.34 the lock stood for the wait's length instead
     *  (27.b.8.7.33), part of the arbitration the window-coordinate wait replaced. */
    var libraryScrollLock by mutableStateOf(false)
    val active get() = source != null
    /** The 0.6.9 motion pass's lift and landing for the app being carried ([DragLanding]). */
    val landing = DragLanding()
    /** The app whose folder plate is showing because the carried app is held over its middle (FolderOrRoom). */
    var mergePreview by mutableStateOf<String?>(null)
    /** The finger's last moments, for the speed it lets go with ([releaseVelocity]). Not state: only read on release. */
    private val trail = ArrayDeque<Pair<Long, Offset>>()
    fun track(timeMillis: Long, point: Offset) {
        trail.addLast(timeMillis to point)
        while (trail.size > 2 && timeMillis - trail.first().first > TRAIL_MS) trail.removeFirst()
    }
    /** Pixels per second over the last [TRAIL_MS] of the drag; zero if the finger was still. */
    fun releaseVelocity(): Offset = releaseVelocity(trail.toList())
    fun hit(point: Offset, pages: Set<Int>) = (regions.values + parkedRegions.values.flatMap { parked -> parked.map { it.second } })
        .filter { (it.page == null || it.page in pages) && it.bounds.contains(point) &&
            (source != null || it.target !is DropTarget.Folder) && it.scope == activeSourceScope }
        .maxByOrNull(::dragRegionPriority)
    /** TEMPORARY (27.b.8.7.39): how many standing regions each of [hit]'s own filters lets
     *  through alone — the front gate's account of a miss, struck for the FolioDrag log, so
     *  the filter that killed a press names itself instead of the press dying in silence
     *  (drag diagnosis six: a hit miss in a swipe-entered library read pageOk=0 throughout). */
    fun hitFilterCounts(point: Offset, pages: Set<Int>): Triple<Int, Int, Int> {
        val all = regions.values + parkedRegions.values.flatMap { parked -> parked.map { it.second } }
        return Triple(all.count { it.bounds.contains(point) }, all.count { it.scope == activeSourceScope },
            all.count { it.page == null || it.page in pages })
    }
    val mayRemove get() = source?.let { it.target !is DropTarget.Library || it.folderId != null } == true

    fun destination(point: Offset, pages: Set<Int>): DragRegion? {
        regions[DropTarget.Remove]?.takeIf { mayRemove && it.bounds.contains(point) }?.let { return it }
        return regions.values.filter {
            (it.page == null || it.page in pages) && it.bounds.contains(point) && when (it.target) {
                // A moving widget is rendered at its preview footprint and registers the
                // same Widget target again. Never let that preview shadow the Home cells
                // beneath it. Widgets always move through the cell grid.
                is DropTarget.Widget -> false
                is DropTarget.Home -> source?.appId != null || source?.target is DropTarget.Widget
                is DropTarget.Dock -> source?.appId != null
                // An app dropped on a folder goes into it, from Home, the dock or the Library alike, as on the Duo.
                // A dragged folder is drawn under the finger with its own drop target and folders don't nest, so it
                // only ever lands on Home cells, and an app never drops on the folder it is leaving.
                is DropTarget.Folder -> source?.let { region ->
                    (region.target is DropTarget.Library || region.target is DropTarget.Home || region.target is DropTarget.Dock) &&
                        region.folderId != it.target.id &&
                        region.appId?.let { id -> !isFolderId(id) } == true
                } == true
                DropTarget.Remove -> mayRemove
                is DropTarget.Library -> false
            }
        }.maxByOrNull(::dragRegionPriority)
    }
    /** Where the drag drops when it ends: nowhere if nothing moved or it was cancelled, so a cancel never lands, not even on Remove. */
    fun dropTarget(cancelled: Boolean, pages: Set<Int>): DropTarget? =
        if (moved && !cancelled) destination(pointer, pages)?.target else null
    fun clear() { source = null; moved = false; trail.clear(); mergePreview = null }

    fun register(owner: Any, region: DragRegion) {
        if (regionOwners[region.target] == null || regionOwners[region.target] === owner) {
            regionOwners[region.target] = owner
            regions[region.target] = region
            return
        }
        // Another live tile already holds this target: a library app shown twice parks instead of
        // overwriting the other tile's bounds (the overwrite left one of the two icons hit-testing
        // at the other's place, or nowhere). Anything else keeps the plain overwrite it always had.
        if (region.target is DropTarget.Library) {
            val parked = parkedRegions[region.target].orEmpty().filterNot { it.first === owner }
            parkedRegions[region.target] = parked + (owner to region)
            return
        }
        regionOwners[region.target] = owner
        regions[region.target] = region
    }

    fun update(owner: Any, target: DropTarget, appId: String?, page: Int?, widgetId: Int?, folderId: String?, scope: String?) {
        regions[target]?.takeIf { regionOwners[target] === owner }?.let {
            if (it.appId != appId || it.widgetId != widgetId || it.page != page || it.folderId != folderId || it.scope != scope) {
                regions[target] = it.copy(appId = appId, widgetId = widgetId, page = page, folderId = folderId, scope = scope)
            }
            return
        }
        val parked = parkedRegions[target] ?: return
        val index = parked.indexOfFirst { it.first === owner }
        if (index < 0) return
        val region = parked[index].second
        if (region.appId != appId || region.widgetId != widgetId || region.page != page || region.folderId != folderId || region.scope != scope) {
            parkedRegions[target] = parked.toMutableList().also {
                it[index] = owner to region.copy(appId = appId, widgetId = widgetId, page = page, folderId = folderId, scope = scope)
            }
        }
    }

    fun unregister(owner: Any, target: DropTarget) {
        if (regionOwners[target] === owner) {
            regionOwners.remove(target)
            regions.remove(target)
            // A parked tile for the same target takes the place the leaving tile held.
            val parked = parkedRegions[target].orEmpty()
            if (parked.isNotEmpty()) {
                if (parked.size == 1) parkedRegions.remove(target) else parkedRegions[target] = parked.drop(1)
                regionOwners[target] = parked.first().first
                regions[target] = parked.first().second
            }
            return
        }
        val parked = parkedRegions[target] ?: return
        val kept = parked.filterNot { it.first === owner }
        if (kept.isEmpty()) parkedRegions.remove(target) else parkedRegions[target] = kept
    }
}

private const val TRAIL_MS = 90L

/** The speed between the oldest and newest point of a short trail, in pixels per second; zero without movement or time. */
internal fun releaseVelocity(trail: List<Pair<Long, Offset>>): Offset {
    if (trail.size < 2) return Offset.Zero
    val (t0, p0) = trail.first(); val (t1, p1) = trail.last()
    val seconds = (t1 - t0) / 1000f
    return if (seconds <= 0f) Offset.Zero else (p1 - p0) / seconds
}

/**
 * How the carried pointer's latest change ends a drag: null while the finger is still down, false when it lifts (a drop),
 * true for a cancel. Compose hands a system cancel (the power button, a call, unfolding, a system gesture taking the
 * pointer) to the gesture as a release that is already consumed, so only an unconsumed release is a real lift.
 */
internal fun dragEnding(change: PointerInputChange?, otherPointerDown: Boolean): Boolean? = when {
    change == null || otherPointerDown -> true
    change.pressed -> null
    else -> change.isConsumed
}

/** Page turning follows the window edges, including the space beside the fixed dock. */
internal fun dragEdgeDirection(point: Offset, window: Rect, edgeWidth: Float): Int = when {
    window.isEmpty || !window.contains(point) -> 0
    point.x < window.left + edgeWidth -> -1
    point.x > window.right - edgeWidth -> 1
    else -> 0
}

@Composable
internal fun Modifier.dropRegion(drag: HomeDragState, target: DropTarget, appId: String? = null, page: Int? = null,
    widgetId: Int? = null, folderId: String? = null, scope: String? = null): Modifier {
    val owner = remember { Any() }
    DisposableEffect(drag, target, owner) { onDispose { drag.unregister(owner, target) } }
    SideEffect { drag.update(owner, target, appId, page, widgetId, folderId, scope) }
    return onGloballyPositioned { coordinates ->
        drag.register(owner, DragRegion(target, coordinates.boundsInRoot(), appId, page, widgetId, folderId, scope))
    }
}

internal fun dragRegionPriority(region: DragRegion): Int = when (region.target) {
    is DropTarget.Folder -> 3
    is DropTarget.Widget -> 2
    is DropTarget.Library -> if (region.scope != null) 2 else 0
    else -> 1
}

/** Keeps the grabbed point over the pointer while resolving the widget's top-left cell. */
internal fun adjustedWidgetDropIndex(
    rawIndex: Int,
    placement: WidgetPlacement,
    sourceBounds: Rect,
    grabPoint: Offset,
): Int {
    val columnOffset = (((grabPoint.x - sourceBounds.left) / sourceBounds.width.coerceAtLeast(1f)) * placement.spanX)
        .toInt().coerceIn(0, placement.spanX - 1)
    val rowOffset = (((grabPoint.y - sourceBounds.top) / sourceBounds.height.coerceAtLeast(1f)) * placement.spanY)
        .toInt().coerceIn(0, placement.spanY - 1)
    val page = homeCellPage(rawIndex)
    val rawLocal = homeCellLocal(rawIndex)
    val column = (rawLocal % GRID_COLUMNS - columnOffset).coerceIn(0, GRID_COLUMNS - placement.spanX)
    val row = (rawLocal / GRID_COLUMNS - rowOffset)
        .coerceIn(0, GRID_ROWS - placement.spanY.coerceAtMost(GRID_ROWS))
    return homeCellIndex(page, row * GRID_COLUMNS + column)
}

/**
 * Some surfaces standing between a tile and this root arbiter consume MOVE events in the Main
 * pass while the finger has only jittered: a native collection widget scrolling its own
 * content. Compose's stock long-press helper
 * treats any such consumption as cancellation, so a Calendar-style widget could scroll but
 * could no longer be picked up. The root observes the
 * Initial pass and arbitrates intent from geometry instead: jitter keeps waiting, while a real
 * move past the cancelling radius, a release or a second pointer cancels the wait, and another
 * consumer's claim on a change is simply not read.
 *
 * The cancelling radius is [slopMultiplier] times the touch slop. A [logTag] asks for one
 * FolioDrag line when the wait ends (see [logFolioDragWaitEnd]). The open folder's grid rode
 * this wait through 27.b.8.7.34 — at a doubled radius,
 * measured against the tile, under its scroller's lock — and rides its own
 * window-coordinate timer now ([awaitWindowHoldOrCancellation], 27.b.8.7.35): what a
 * scroller does under the finger is no longer a hold's business at all.
 */
internal suspend fun AwaitPointerEventScope.awaitGeometricLongPressOrCancellation(
    down: PointerInputChange,
    slopMultiplier: Float = 1f,
    logTag: String? = null,
): PointerInputChange? {
    var current = down
    var canceled = false
    var reason = "TIMEOUT"
    var maxDrift = 0f
    var lastMs = down.uptimeMillis
    val slop = viewConfiguration.touchSlop * slopMultiplier
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (!canceled) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change != null) {
                lastMs = change.uptimeMillis
                val drift = (change.position - down.position).getDistance()
                if (drift > maxDrift) maxDrift = drift
            }
            canceled = when {
                change == null -> { reason = "GONE"; true }
                !change.pressed -> { reason = "UP"; true }
                event.changes.any { it.id != down.id && it.pressed } -> { reason = "SECOND"; true }
                (change.position - down.position).getDistance() > slop -> { reason = "SLOP"; true }
                else -> false
            }
            if (!canceled) current = change!!
        }
    }
    if (logTag != null) {
        val atMs = if (reason == "TIMEOUT") viewConfiguration.longPressTimeoutMillis
            else lastMs - down.uptimeMillis
        logFolioDragWaitEnd(logTag, if (canceled) "CANCEL" else "HELD", reason, maxDrift / density, atMs)
    }
    return current.takeUnless { canceled }
}

/**
 * TEMPORARY (27.b.8.7.33, kept through 27.b.8.7.35): one FolioDrag line per library or
 * folder wait — its verdict, its cause, the drift it saw and how long it stood — read with
 * adb logcat -d -s FolioDrag:*. Remove once the hold is confirmed on the device; the
 * arbiter is silent again after. A pick-up reads result=PICKUP since 27.b.8.7.35, its
 * drift is the window measure, and a pick-up struck at a resting place that finds nothing
 * movable — or a different target — reads reason=REHIT_MISS.
 */
internal fun logFolioDragWaitEnd(tag: String, result: String, reason: String, maxDriftDp: Float, atMs: Long) {
    android.util.Log.i("FolioDrag", "WAIT_END tag=$tag result=$result reason=$reason " +
        "maxDriftDp=${"%.1f".format(java.util.Locale.US, maxDriftDp)} atMs=$atMs")
}

/** TEMPORARY (27.b.8.7.37): a hold wait's entry — the down it began on, so a wait that never
 *  ends still has a beginning in the log (see FolioRec.kt for the counters' story). The line
 *  is developer log text, struck where the wait is struck and shown to no one: english-only. */
internal fun logFolioDragWaitBegin(tag: String) { // english-only
    android.util.Log.i("FolioDrag", "WAIT_BEGIN tag=$tag")
}

/** TEMPORARY (27.b.8.7.37): a hold wait torn by its coroutine's cancellation — the end the
 *  wait itself could never strike, struck by the waiter's finally instead, so no press can
 *  die in silence (see FolioRec.kt for the counters' story). Developer log text: english-only. */
internal fun logFolioDragWaitCancelled(tag: String) { // english-only
    android.util.Log.i("FolioDrag", "WAIT_CANCELLED tag=$tag")
}

/** TEMPORARY (27.b.8.7.37): a folder press's entry — the down the grid-level detector
 *  received and the tile it struck there, or the miss that ended the press before any wait
 *  stood (see FolioRec.kt for the counters' story). Developer log text: english-only. */
internal fun logFolioDragFolderDown(appId: String?, hit: Boolean) { // english-only
    android.util.Log.i("FolioDrag", "DOWN tag=folder hit=$hit app=$appId")
}

/** TEMPORARY (27.b.8.7.39): a folder press's arming — struck as the grid detector's block
 *  opens, before its first down is awaited, so a press torn out of that very await still
 *  has a beginning in the log (see FolioRec.kt for the counters' story). Developer log
 *  text: english-only. */
internal fun logFolioDragFolderArm() { // english-only
    android.util.Log.i("FolioDrag", "ARM tag=folder")
}

/** TEMPORARY (27.b.8.7.39): the root arbiter's entry — every down it receives, struck
 *  before either front gate can drop the press, so a browsing press that dies at the gate
 *  still has a beginning in the log (see FolioRec.kt for the counters' story). Developer
 *  log text: english-only. */
internal fun logFolioDragRootDown(point: Offset) { // english-only
    android.util.Log.i("FolioDrag", "DOWN tag=root point=${"%.0f".format(java.util.Locale.US, point.x)},${"%.0f".format(java.util.Locale.US, point.y)}")
}

/** TEMPORARY (27.b.8.7.39): a root press dropped at the arbiter's enabled gate, before
 *  any hit was read. Developer log text: english-only. */
internal fun logFolioDragRootDropEnabled() { // english-only
    android.util.Log.i("FolioDrag", "DROP tag=root gate=enabled")
}

/** TEMPORARY (27.b.8.7.39): a root press the hit test let fall — what each of its filters
 *  let through alone, the scope it read and the pages it admitted, so the filter that
 *  killed the press names itself. Developer log text: english-only. */
internal fun logFolioDragRootDropHit(counts: Triple<Int, Int, Int>, scope: String?, pages: Set<Int>, point: Offset) { // english-only
    android.util.Log.i("FolioDrag", "DROP tag=root gate=hit boundsHit=${counts.first} scopeOk=${counts.second} pageOk=${counts.third} scope=$scope pages=$pages point=${"%.0f".format(java.util.Locale.US, point.x)},${"%.0f".format(java.util.Locale.US, point.y)}")
}

/** A library hold's cancelling radius (27.b.8.7.35): a fixed 30 dp of the finger's travel in
 *  window coordinates. Deliberately generous and deliberately a constant, not a knob: the
 *  radius is no longer what a hold's success turns on — the window measure is — and the
 *  number only has to stand clear of a resting finger's settle drift. */
internal const val LIBRARY_HOLD_RADIUS_DP = 30f

/** How a window-coordinate hold's wait ended (27.b.8.7.35): see [awaitWindowHoldOrCancellation]. */
internal class HoldWaitResult(
    /** The pointer's change as the timeout landed; null when the wait cancelled. */
    val held: PointerInputChange?,
    /** TIMEOUT when the wait stood its length; else UP, SLOP, SECOND or GONE. */
    val reason: String,
    /** The farthest the finger stood from where it landed, in dp, in window coordinates. */
    val maxDriftDp: Float,
    /** How long the wait stood, in milliseconds. */
    val atMs: Long
)

/**
 * The library hold's own wait (27.b.8.7.35): a pure timer. It reads the Initial pass —
 * upstream of any scroller's claim, and it never reads a claim at all — and it measures the
 * finger in WINDOW coordinates alone: [toWindow] carries a change's local position into
 * the window, and the drift is the finger's own travel there, against the fixed
 * [LIBRARY_HOLD_RADIUS_DP]. Nothing the surface under the finger does — the column's
 * settle after a flick, its answer to the press itself — can enter the measure, which is
 * the whole point: three rounds of arbitration (the stock wait, then the geometric wait
 * against the tile, then that wait widened under a scroll lock) all read some part of the
 * column's motion as the finger's drift and cancelled holds the finger never moved in.
 * The wait ends only on the timeout standing, a release (UP), a second pointer (SECOND),
 * the pointer gone (GONE), or travel past the radius (SLOP) — and it locks nothing while
 * it stands, so a scroll begun on the column answers the finger at once and simply
 * cancels the wait on its way past the radius.
 */
internal suspend fun AwaitPointerEventScope.awaitWindowHoldOrCancellation(
    down: PointerInputChange,
    toWindow: (Offset) -> Offset,
): HoldWaitResult {
    val radiusPx = LIBRARY_HOLD_RADIUS_DP * density
    val downWindow = toWindow(down.position)
    var current = down
    var canceled = false
    var reason = "TIMEOUT"
    var maxDrift = 0f
    var lastMs = down.uptimeMillis
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (!canceled) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            val drift = if (change == null) 0f
                else (toWindow(change.position) - downWindow).getDistance()
            if (change != null) {
                lastMs = change.uptimeMillis
                if (drift > maxDrift) maxDrift = drift
            }
            canceled = when {
                change == null -> { reason = "GONE"; true }
                !change.pressed -> { reason = "UP"; true }
                event.changes.any { it.id != down.id && it.pressed } -> { reason = "SECOND"; true }
                drift > radiusPx -> { reason = "SLOP"; true }
                else -> false
            }
            if (!canceled) current = change!!
        }
    }
    val atMs = if (reason == "TIMEOUT") viewConfiguration.longPressTimeoutMillis
        else lastMs - down.uptimeMillis
    return HoldWaitResult(if (canceled) null else current, reason, maxDrift / density, atMs)
}

/** The root owns the pointer so paging cannot dispose the active gesture. */
@Composable
internal fun Modifier.homeDragInput(
    drag: HomeDragState, enabled: Boolean, page: Int, eligiblePages: Set<Int> = setOf(page),
    onStart: () -> Unit, onFinish: (Boolean) -> Unit,
    /** Jiggle mode: moving a finger past touch slop picks the item up without a long-press. */
    immediate: Boolean = false,
): Modifier {
    val currentImmediate by rememberUpdatedState(immediate)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentPage by rememberUpdatedState(page)
    val currentEligiblePages by rememberUpdatedState(eligiblePages)
    val start by rememberUpdatedState(onStart)
    val finish by rememberUpdatedState(onFinish)
    return onGloballyPositioned { drag.rootBounds = it.boundsInRoot() }.pointerInput(drag) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val point = down.position + drag.rootOrigin
            // TEMPORARY (27.b.8.7.39): the press is struck before either front gate can
            // drop it, and a drop names its gate — through 27.b.8.7.38 a browsing press
            // that died here (the arbiter disabled, or the hit test's page filter reading
            // the library's tiles out of the admitted set in a swipe-entered session) left
            // no line at all, and the empty log read as the detector never running (drag
            // diagnosis six).
            logFolioDragRootDown(point)
            if (!currentEnabled) {
                logFolioDragRootDropEnabled()
                return@awaitEachGesture
            }
            var region = drag.hit(point, currentEligiblePages)?.takeIf { it.movable }
            if (region == null) {
                logFolioDragRootDropHit(drag.hitFilterCounts(point, currentEligiblePages),
                    drag.activeSourceScope, currentEligiblePages, point)
                return@awaitEachGesture
            }
            var movedAlready = false
            var startPoint = point
            // A library pick-up stops its column for the carry's length (see
            // HomeDragState.libraryScrollLock): struck in the library branch below, at
            // the pick-up, and cleared as the session ends, however it ends.
            var libraryScrollStopped = false
            if (currentImmediate) {
                val (moved, pos) = awaitSlopOrLongPress(down) ?: return@awaitEachGesture
                movedAlready = moved
                // The slop-crossing finger is past the touch-down point by now; start the
                // drag there, not at the down point, or the first lifted frame centres the
                // ghost on the stale down position — below the finger by downY − currentY
                // on an upward pickup — until the next pointer event corrects it.
                startPoint = pos + drag.rootOrigin
            } else if (region.target is DropTarget.Library) {
                // The library's hold rides its own wait now (27.b.8.7.35): a pure timer
                // that measures the finger in window coordinates and nothing else. The
                // rounds before it died the same way — the drift read against the tile
                // (the geometric wait) or against the scroller's claim (the stock wait
                // before that), and a library tile stands in the column that scrolls it,
                // so the column's own motion — its settle after a flick, its answer to
                // the press itself — was read as the finger's drift and cancelled holds
                // the finger never moved in (27.b.8.7.34's FolioDrag lines: cancellations
                // at 24–31 dp inside 21–53 ms, too fast and too far for a resting
                // finger). In window coordinates the column cannot speak at all: only
                // the finger's own travel counts, against the fixed 30 dp. The column
                // is NOT locked while the wait stands — a scroll begun on it answers at
                // once, and the wait simply cancels as the finger travels past the
                // radius — and stops only at the pick-up, for the carry. What is picked
                // up is struck again where the finger rests at the timeout: a hold that
                // drifted onto a neighbour picks the neighbour up, or nothing — never
                // the tile the finger left — and a rest that finds nothing movable, or
                // a different target, ends the hold and says so (REHIT_MISS).
                // TEMPORARY (27.b.8.7.37): the wait's entry is struck, and its end is
                // struck in a finally, so a wait torn by cancellation — the arbiter's
                // coroutine dying with its node, say — leaves a line too instead of the
                // silence the last build's empty FolioDrag log was made of. The verdict
                // lines below stand as they were; the finally only adds the cancelled
                // end the wait itself could never reach.
                logFolioDragWaitBegin("library")
                var waitEnded = false
                val wait = try {
                    val struck = awaitWindowHoldOrCancellation(down) { it + drag.rootOrigin }
                    waitEnded = true
                    struck
                } finally {
                    if (!waitEnded) logFolioDragWaitCancelled("library")
                }
                val held = wait.held
                if (held == null) {
                    logFolioDragWaitEnd("library", "CANCEL", wait.reason, wait.maxDriftDp, wait.atMs)
                    return@awaitEachGesture
                }
                val rehit = drag.hit(held.position + drag.rootOrigin, currentEligiblePages)
                    ?.takeIf { it.movable }
                if (rehit == null || rehit.target != region.target) {
                    logFolioDragWaitEnd("library", "CANCEL", "REHIT_MISS", wait.maxDriftDp, wait.atMs)
                    return@awaitEachGesture
                }
                region = rehit
                logFolioDragWaitEnd("library", "PICKUP", wait.reason, wait.maxDriftDp, wait.atMs)
                drag.libraryScrollLock = true
                libraryScrollStopped = true
            } else if (region.target is DropTarget.Widget && (region.widgetId ?: EMPTY_WIDGET) >= 0) {
                // The library's tiles stand inside the column that scrolls them, and the column
                // claims a holding finger's drift in the Main pass — which the stock helper
                // reads as cancellation, so a library hold died there however long it stood.
                // The geometric wait reads the Initial pass, upstream of that claim, and
                // cancels on geometry alone; a widget with a provider of its own rides it for
                // the reason it always did. Home's and the dock's targets keep the stock wait.
                awaitGeometricLongPressOrCancellation(down) ?: return@awaitEachGesture
            } else {
                awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            }
            try {
                drag.source = region
                drag.pointer = startPoint
                drag.origin = point
                drag.originPage = currentPage
                drag.moved = movedAlready
                drag.track(down.uptimeMillis, startPoint)
                start()
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        val ending = dragEnding(change, event.changes.any { it.id != down.id && it.pressed })
                        if (ending == true) {
                            event.changes.forEach { it.consume() }
                            finish(true)
                            break
                        }
                        drag.pointer = change!!.position + drag.rootOrigin
                        drag.track(change.uptimeMillis, drag.pointer)
                        if ((drag.pointer - drag.origin).getDistance() > viewConfiguration.touchSlop) drag.moved = true
                        change.consume()
                        if (ending == false) {
                            finish(false)
                            break
                        }
                        if (!drag.active) break
                    }
                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    drag.clear()
                    throw cancel
                }
            } finally {
                // The library column's stop ends with the session it was struck for.
                if (libraryScrollStopped) drag.libraryScrollLock = false
            }
        }
    }
}

/** true once the finger moves past slop, false after a long-press without moving, null on release or cancel.
 *  The position is the finger where the wait ended — the slop-crossing point when it moved, the
 *  touch-down point when it did not — so the drag can start there instead of at the stale down
 *  point (which left the first lifted frame below the finger on an upward pickup). */
private suspend fun AwaitPointerEventScope.awaitSlopOrLongPress(down: PointerInputChange): Pair<Boolean, Offset>? {
    var result: Boolean? = false
    var endPosition = down.position
    val finished = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed || change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) {
                result = null; break
            }
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                change.consume(); result = true; endPosition = change.position; break
            }
        }
        Unit
    }
    if (finished == null) return false to down.position
    val moved = result ?: return null
    return moved to endPosition
}
