package com.mccal.folio

import androidx.compose.ui.unit.dp

import androidx.compose.animation.core.animate
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput

/** One adjacent page per ordinary pointer gesture, including its release fling. */
internal class PageGestureLimits(private val pager: PagerState) : NestedScrollConnection, PagerSnapDistance {
    var anchor: Int? = null
    var pointerDown = false
    var editing = false
    /** Lowest physical page a swipe may reach (e.g. no Today View page while it's shown beside Home). */
    var minPage = 0
    /**
     * New motion's rubber band: how far the pages are pulled past a true end, in pixels along the pager (positive past
     * the last page). Drawn as a translation by whoever shows the pages, never laid out. Always 0 with New motion off.
     */
    var stretch by androidx.compose.runtime.mutableFloatStateOf(0f)
    /** True while a touch has caught a settling page, so the canceled settle leaves the stretch under the finger. */
    var holdStretch = false
    /** Whether the first page may stretch; off while Discover owns the pull from the first page. */
    var leadingStretch = true
    /**
     * The physical page the leading rubber band engages at, where that page is not the pager's first
     * (27.b.8.11.14): unfolded, the widget page stands in the spread beside Home, so the spread's left
     * end — Home's own seat — is where a pull past it bands, and a drag anchored there is held at the
     * seat while its travel past it becomes the band, instead of spending a whole turn travelling to a
     * page that already stands in view. -1 keeps the band at the first page, as everywhere else.
     * Set by the gesture claim that owns the stand, the way [leadingStretch] is.
     */
    var leadingBandPage = -1
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val start = anchor ?: return Offset.Zero
        if (!pointerDown || editing || source != NestedScrollSource.UserInput || available.x == 0f) return Offset.Zero
        val stride = pager.layoutInfo.pageSize + pager.layoutInfo.pageSpacing
        if (stride <= 0) return Offset.Zero
        val position = pager.currentPage + pager.currentPageOffsetFraction
        val allowed = boundedPagePosition(position - available.x / stride, start, pager.pageCount, minPage)
        return Offset(available.x + (allowed - position) * stride, 0f)
    }
    override fun calculateTargetPage(startPage: Int, suggestedTargetPage: Int, velocity: Float,
        pageSize: Int, pageSpacing: Int): Int =
        if (editing) suggestedTargetPage else bandFloored(boundedPagePosition(suggestedTargetPage.toFloat(), anchor ?: startPage, pager.pageCount, minPage).toInt(),
            this, anchor ?: startPage)
}

/**
 * The band page's floor (27.b.8.11.16): where the spread's left end is a band page (see
 * [PageGestureLimits.leadingBandPage]), a gesture anchored there may band, but it may never
 * commit below the seat — the widget page already stands in view beside Home, so there is no
 * page past the end to land on. 27.b.8.11.14 held the drag itself at the seat but still read
 * the release's commit from the finger's own travel, so a pull past the end landed the pager
 * on the widget page after all: the picture never moved (the spread is one picture), yet the
 * pager's word had turned, and the way back cost a second swipe spent undoing a turn nothing
 * showed. Every road that strikes a release target for such a gesture — the release measure,
 * its fling and the caught settle's nearest page — is floored here at the band page, so the
 * settle home is the seat itself and the band winds down over it (see settleFeel's band
 * floor). Everywhere the band stands at the pager's first page, or nowhere (the folded
 * postures, Discover), the floor is at or under every lawful target and nothing changes.
 */
internal fun bandFloored(target: Int, limits: PageGestureLimits, anchor: Int): Int =
    if (limits.leadingBandPage >= 0 && anchor == limits.leadingBandPage)
        target.coerceAtLeast(limits.leadingBandPage) else target

internal fun boundedPagePosition(position: Float, anchor: Int, count: Int, minPage: Int = 0): Float {
    val low = maxOf(anchor - 1, minPage, 0).coerceAtMost(count - 1).coerceAtLeast(0)
    val high = (anchor + 1).coerceAtMost(count - 1).coerceAtLeast(low)
    return position.coerceIn(low.toFloat(), high.toFloat())
}

internal fun releasePage(position: Float, anchor: Int, count: Int, velocity: Float, threshold: Float,
    distanceThreshold: Float = .2f, minPage: Int = 0, displacement: Float = position - anchor): Int {
    val candidate = when {
        velocity < -threshold -> floor(position + .0001f).toInt() + 1
        velocity > threshold -> ceil(position - .0001f).toInt() - 1
        abs(displacement) >= distanceThreshold -> anchor + sign(displacement).toInt()
        else -> anchor
    }
    return boundedPagePosition(candidate.toFloat(), anchor, count, minPage).toInt()
}

/** iOS-style: pull down from the top-left for notifications, top-right for quick settings;
 * a downward swipe that starts lower on Home opens search. */
internal fun shadePanelForStart(startX: Float, startY: Float, width: Float, topZone: Float): ShadePanel =
    when {
        startY >= topZone -> ShadePanel.SEARCH
        startX < width / 2f -> ShadePanel.NOTIFICATIONS
        else -> ShadePanel.QUICK_SETTINGS
    }

/** Choose an axis before children see the slop-crossing event. A vertical list must not
 * steal a mostly-horizontal swipe simply because one fast sample crossed both thresholds.
 * PagerState still owns scrolling, layout, cancellation, and the settling animation. */
@Composable
internal fun Modifier.onePageGestures(
    pager: PagerState,
    limits: PageGestureLimits,
    motion: WorkspacePageMotion? = null,
    enabled: Boolean = true,
    canStartDownwardSwipe: (Offset) -> Boolean = { true },
    /** False for touches that belong to another control (e.g. the page scrubber) and must not page Home. */
    canStartGesture: (Offset) -> Boolean = { true },
    onDownwardSwipe: ((ShadePanel) -> Unit)? = null,
    onLeadingOverscroll: (() -> Unit)? = null,
    /** The mirror of [onLeadingOverscroll] at the far end: a pull past the last page, for what lives beyond it. */
    onTrailingOverscroll: (() -> Unit)? = null,
    /** New motion: whether the first page stretches past its edge (not while Discover opens from there). */
    leadingStretch: Boolean = true,
    /** The physical page a leading pull bands at where the spread's left end is not the pager's first
     *  page (27.b.8.11.14, see [PageGestureLimits.leadingBandPage]); -1 keeps the band at the first page. */
    leadingBandPage: Int = -1,
    /** The patient claim: the arbitration stays open past the first sample.
     *  A swipe that begins on a scrolling list reaches this claim already contested — the
     *  list's detectors have the stream in the main pass, and a thumb's arc on the wide inner
     *  screens leans vertical at the slop sample before it settles horizontal — so a claim that
     *  drops a taken stream at once, or yields to vertical on one leaning sample, never drives
     *  at all there, while the same swipe begun on the empty ground beside a narrow column turns
     *  the page. With this on, a consumed change no longer cancels the gesture
     *  before the axis is struck (the positions are still reported, so the arbitration reads
     *  them), and the vertical yield waits for a decisive lean — twice the horizontal travel,
     *  or two and a half slops of travel — before the gesture is given to the list. Home's own
     *  claim keeps the single-sample arbitration it has always had. */
    patientAxis: Boolean = false,
) : Modifier {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentCanStartDownwardSwipe by rememberUpdatedState(canStartDownwardSwipe)
    val currentCanStartGesture by rememberUpdatedState(canStartGesture)
    val currentDownwardSwipe by rememberUpdatedState(onDownwardSwipe)
    val currentLeadingOverscroll by rememberUpdatedState(onLeadingOverscroll)
    val currentTrailingOverscroll by rememberUpdatedState(onTrailingOverscroll)
    val currentLeadingStretch by rememberUpdatedState(leadingStretch)
    val currentLeadingBandPage by rememberUpdatedState(leadingBandPage)
    val currentPatientAxis by rememberUpdatedState(patientAxis)
    // New motion's pager feel: catching a settling page is feedback, so it stays under Reduce Motion; the rubber band
    // and the overshoot are spatial, so Reduce Motion keeps today's hard stop.
    val currentCatch by rememberUpdatedState(FolioMotion.v2)
    val currentFeel by rememberUpdatedState(FolioMotion.v2 && !LocalReduceMotion.current)
    val currentMotion by rememberUpdatedState(motion)
    return nestedScroll(limits).pointerInput(pager, limits) {
        coroutineScope {
            var motionJob: Job? = null
            var stretchReturnJob: Job? = null
            // The rubber band's way home when its owner never brings it (27.b.8.11.13). A
            // settle cut short — caught by the next touch, cancelled, or yielded to a
            // downward swipe — could leave the stretch standing on the layer with nothing
            // left that would ever absorb it, so the pages stayed pulled until a reverse
            // swipe happened to take it up. Now a stretch left without an owner is sprung
            // back to nothing on the band's own settle spring, so a residue cannot outlive
            // the gesture that made it. The sweep stands down while a touch holds the band
            // (a catch carries it onward), while a motion job is driving it, or while a
            // sweep is already running; and where the band itself would not run (New motion
            // off, Reduce Motion), the word is simply cleared, as an interrupted settle
            // cleared it before. Called as this layer stands up, at every gesture's end,
            // and wherever a cut-short settle used to clear the word outright.
            fun returnStretch() {
                if (limits.stretch == 0f || limits.holdStretch || limits.pointerDown ||
                    motionJob?.isActive == true || stretchReturnJob?.isActive == true) return
                if (!currentFeel) { limits.stretch = 0f; return }
                val from = limits.stretch
                stretchReturnJob = launch {
                    try {
                        animate(from, 0f, animationSpec = FolioMotion.spring(PagerFeel.PageSpring)) { value, _ ->
                            limits.stretch = value
                        }
                        limits.stretch = 0f
                    } catch (failure: CancellationException) {
                        // A new gesture takes the band over from here; its own finish
                        // answers for the word, as does the next stand of this layer.
                        throw failure
                    }
                }
            }
            returnStretch()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val gestureEnabled = currentEnabled && currentCanStartGesture(down.position)
                val downPosition = pager.currentPage + pager.currentPageOffsetFraction
                // Like iOS, a touch on a page that is still moving stops it there, on touch-down rather than after
                // touch slop, and that touch does not open the app under it.
                val caught = currentCatch && PagerFeel.catches(motionJob?.isActive == true,
                    downPosition, pager.targetPage, limits.stretch, 2f * density)
                // A caught gesture is measured from where the pages were already going, not from the page
                // nearest the touch: currentPage names the page being left until the position crosses the
                // midpoint, so anchoring there capped this gesture's travel at the destination itself —
                // a swipe continuing out of a catch could never carry past it (into the widget page's
                // slot, or one page further either way), and the release's own target was capped the
                // same way. The destination is the anchor; the release below still measures how far
                // the finger travelled from where it caught the pages (27.b.8.6.3).
                val anchor = if (caught) pager.targetPage else pager.currentPage
                val trace = DuoMotionTrace.begin(anchor, downPosition, down.position.x, down.position.y)
                if (!gestureEnabled) {
                    trace?.cancel("disabled", pager.currentPage + pager.currentPageOffsetFraction)
                    return@awaitEachGesture
                }
                val feel = currentFeel
                limits.leadingStretch = currentLeadingStretch
                limits.leadingBandPage = currentLeadingBandPage
                var carried = 0f
                if (caught) {
                    carried = limits.stretch
                    limits.holdStretch = true
                    motionJob?.cancel()
                    stretchReturnJob?.cancel()
                    down.consume()
                }
                limits.anchor = anchor
                limits.pointerDown = true
                val tracker = VelocityTracker().apply { addPointerInputChange(down) }
                var dragPositions: Channel<Float>? = null
                var dragSlopOffset = 0f
                var releaseVelocity = 0f
                var leadingDrag = 0f
                var canceled = false
                var cancelReason: String? = null
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        // The library's claim shadows a stream the list has already taken
                        // (27.b.8.6.5): the change's position is still reported, so the axis
                        // arbitration below can still strike horizontal and take the stream
                        // over — consuming in this pass is what stops the list's own drag.
                        // Editing, a second pointer and a vanished pointer still cancel.
                        if (change == null || (change.isConsumed && !(currentPatientAxis && dragPositions == null)) || limits.editing || event.changes.any { it.id != down.id && it.pressed }) {
                            canceled = true
                            cancelReason = when {
                                change == null -> "pointer_missing"
                                change.isConsumed -> "consumed"
                                limits.editing -> "editing"
                                else -> "multiple_pointers"
                            }
                            break
                        }
                        // Match Compose's drag tracking, including Android's batched historical
                        // samples and its handling of the final finger-up event.
                        tracker.addPointerInputChange(change)
                        leadingDrag = maxOf(leadingDrag, change.position.x - down.position.x)
                        val terminalRelease = event.type == PointerEventType.Release && change.changedToUp()
                        if (dragPositions == null && (change.pressed || terminalRelease)) {
                            val distance = change.position - down.position
                            if (maxOf(abs(distance.x), abs(distance.y)) > viewConfiguration.touchSlop) {
                                trace?.slop(distance.x, distance.y,
                                    pager.currentPage + pager.currentPageOffsetFraction)
                                if (abs(distance.y) >= abs(distance.x)) {
                                    // The library's claim waits for a decisive lean before it
                                    // yields (27.b.8.6.5): a thumb's arc on the wide inner
                                    // screens leans vertical at the first sample past the slop
                                    // and settles horizontal after it, and yielding on that
                                    // sample gave every return swipe that began on the library's
                                    // list to the list. An indecisive sample is tracked through
                                    // instead — nothing below this point in the iteration does
                                    // anything for a pressed move that has not started a drag.
                                    // A terminal release stays decisive, so the rule below
                                    // still fires if the finger leaves while vertical leads.
                                    val decisive = terminalRelease ||
                                        abs(distance.y) >= abs(distance.x) * 2f ||
                                        maxOf(abs(distance.x), abs(distance.y)) > viewConfiguration.touchSlop * 2.5f ||
                                        // A downward action needs a decisive lean too, not a
                                        // coin-flip diagonal (19 Dec 2026): at the first sample
                                        // past the slop a 45-degree swipe leans vertical half
                                        // the time, and opening search on that sample left the
                                        // pager — which had already followed the sideways half
                                        // — scrolling under the search, stuttering. An
                                        // indecisive diagonal is tracked through like the
                                        // library's claim above; a plain vertical swipe clears
                                        // the ratio at once and opens as before.
                                        (!currentPatientAxis && abs(distance.y) >= abs(distance.x) * 1.3f)
                                    if (!decisive) continue
                                    // A terminal release can preserve meaningful travel after a
                                    // blocked frame dropped every MOVE. It can page horizontally,
                                    // but must not trigger a vertical system action on finger-up.
                                    val openDownward = change.pressed && distance.y > 0f && currentDownwardSwipe != null &&
                                        currentCanStartDownwardSwipe(down.position)
                                    cancelReason = if (openDownward) "downward_action" else "vertical_axis"
                                    if (openDownward) {
                                        change.consume()
                                        currentDownwardSwipe?.invoke(shadePanelForStart(down.position.x, down.position.y, size.width.toFloat(),
                                            maxOf(size.height * .18f, 120.dp.toPx())))
                                        // The pager may have followed the diagonal's sideways
                                        // half before the lean decided; put it back on its page
                                        // and keep the rest of the stream, so it does not go
                                        // on scrolling under the search that just opened.
                                        if (pager.currentPage != anchor || pager.currentPageOffsetFraction != 0f)
                                            launch { pager.animateScrollToPage(anchor) }
                                        while (true) {
                                            val rest = awaitPointerEvent(PointerEventPass.Initial)
                                            val held = rest.changes.firstOrNull { it.id == down.id } ?: break
                                            held.consume()
                                            if (!held.pressed) break
                                        }
                                    }
                                    break
                                }
                                motionJob?.cancel()
                                stretchReturnJob?.cancel()
                                // Pointer input can outpace layout on a busy frame. Keep the
                                // latest absolute drag position rather than queueing and replaying
                                // every stale delta after the finger has already moved on.
                                val channel = Channel<Float>(Channel.CONFLATED)
                                dragPositions = channel
                                dragSlopOffset = sign(distance.x) * viewConfiguration.touchSlop
                                motionJob = launch(start = CoroutineStart.UNDISPATCHED) {
                                    fun stride() = (pager.layoutInfo.pageSize + pager.layoutInfo.pageSpacing).toFloat().coerceAtLeast(1f)
                                    fun position() = pager.currentPage + pager.currentPageOffsetFraction
                                    fun visualOffset() = currentMotion?.offset(position()) ?: position() * stride()
                                    limits.holdStretch = false
                                    try {
                                        pager.scroll(MutatePriority.UserInput) {
                                            // Trace only: when the drag's own scroll begins against when the
                                            // finger went down tells a starved scroll (it starts at the
                                            // release) from a live one, and place_clamp below tells whether
                                            // the one-page bound is what holds a pull back (27.b.8.6.3).
                                            if (DuoMotionTrace.enabled) DuoMotionTrace.event("drag_scroll_acquired",
                                                "anchor=$anchor caught=$caught position=${position()}")
                                            with(pager) { updateTargetPage((anchor - sign(distance.x).toInt()).coerceIn(limits.minPage.coerceAtMost(pager.pageCount - 1), pager.pageCount - 1)) }
                                            fun moveBy(pixels: Float) {
                                                val current = position()
                                                val requested = currentMotion?.positionAfterVisualDelta(current, pixels)
                                                    ?: (current + pixels / stride())
                                                val allowed = boundedPagePosition(requested, anchor, pager.pageCount, limits.minPage)
                                                scrollBy((allowed - current) * stride())
                                            }
                                            val dragStartVisualOffset = visualOffset()
                                            // A caught stretch carries on from where it was, without a jump.
                                            val feelStartVisualOffset = dragStartVisualOffset + PagerFeel.excessFor(carried, size.width.toFloat())
                                            var lastDragPosition = 0f
                                            for (dragPosition in channel) {
                                                lastDragPosition = dragPosition
                                                if (dragPosition != 0f) with(pager) { updateTargetPage((anchor - sign(dragPosition).toInt()).coerceIn(limits.minPage.coerceAtMost(pager.pageCount - 1), pager.pageCount - 1)) }
                                                if (feel) placeFeel(pager, currentMotion, limits, feelStartVisualOffset - dragPosition, size.width.toFloat(), stretchy = true) {
                                                    val bounded = boundedPagePosition(it, anchor, pager.pageCount, limits.minPage)
                                                    // The spread's left end (27.b.8.11.14): where the band
                                                    // stands at Home's seat, a pull anchored there is held
                                                    // at the seat — the pager does not travel into the
                                                    // widget page's segment, a page that already stands in
                                                    // view — and the travel past the seat is the band's
                                                    // from the first pull (see placeFeel's stretch side).
                                                    if (limits.leadingBandPage >= 0 && anchor == limits.leadingBandPage)
                                                        bounded.coerceAtLeast(limits.leadingBandPage.toFloat()) else bounded
                                                }
                                                else moveBy(dragStartVisualOffset - dragPosition - visualOffset())
                                            }
                                            val velocity = if (canceled) 0f else releaseVelocity
                                            // The banded pull's own measure (27.b.8.11.14): held at the seat
                                            // through the pull, the pager never shows how far the finger
                                            // travelled, so where a band stood the turn's commit is read
                                            // from the position the finger asked for — the very travel the
                                            // pages would have shown had they followed it into the segment.
                                            val bandRequested = if (feel && !caught && limits.leadingBandPage >= 0 && anchor == limits.leadingBandPage)
                                                currentMotion?.position(feelStartVisualOffset - lastDragPosition) else null
                                            // A relaxed thumb swipe should commit even if the finger
                                            // slows before lifting. Cap the distance on the unfolded
                                            // display so it never requires a half-screen hand stretch.
                                            val releaseDirection = when {
                                                position() > anchor -> 1
                                                position() < anchor -> -1
                                                bandRequested != null && bandRequested < anchor.toFloat() -> -1
                                                bandRequested != null && bandRequested > anchor.toFloat() -> 1
                                                velocity < 0f -> 1
                                                velocity > 0f -> -1
                                                else -> 0
                                            }
                                            val adjacent = (anchor + releaseDirection).coerceIn(limits.minPage.coerceAtMost(pager.pageCount - 1), pager.pageCount - 1)
                                            val releaseStride = currentMotion?.stride(anchor, adjacent)
                                                ?.takeIf { it > 0f } ?: stride()
                                            // The band page's floor (27.b.8.11.16, see bandFloored): a pull
                                            // anchored at the spread's left end bands there and settles back
                                            // onto the seat — its commit is never read as a landing on the
                                            // widget page the finger's travel named, fling included.
                                            val target = bandFloored(if (canceled) position().roundToInt() else releasePage(
                                                position(), anchor, pager.pageCount, velocity, 250f * density,
                                                distanceThreshold = minOf(.2f, 72f * density / releaseStride), minPage = limits.minPage,
                                                // A caught gesture's anchor is the settle's destination, a page
                                                // the finger never rested on: how far the release commits is
                                                // measured from where the finger caught the pages instead.
                                                // A banded pull's pages stood at the seat: its commit is
                                                // measured from the finger's own travel (see bandRequested).
                                                displacement = if (bandRequested != null) bandRequested - anchor
                                                    else position() - if (caught) downPosition else anchor.toFloat()
                                            ), limits, anchor)
                                            trace?.release(position(), velocity, target, canceled)
                                            with(pager) { updateTargetPage(target) }
                                            // What lives past an end opens on the release decision, while the
                                            // pages settle — not after the settle has run its course. Waiting
                                            // for the whole spring below left the page past the end trailing the
                                            // gesture by the settle's full length (plus its own fade-in).
                                            if (!canceled && anchor == 0 && leadingDrag >= 72f * density) {
                                                currentLeadingOverscroll?.invoke()
                                            }
                                            // The last native page is the widget page's structural slot (2.3.7): a
                                            // release that lands there is the entry, however slowly it was dragged
                                            // there — the old shape (anchor on the last page plus a 72 dp pull)
                                            // cannot be told from an ordinary page turn once the slot exists.
                                            if (!canceled && target == pager.pageCount - 1) {
                                                currentTrailingOverscroll?.invoke()
                                            }
                                            if (feel) {
                                                settleFeel(pager, currentMotion, limits, target, velocity, size.width.toFloat(), stretchy = true,
                                                    spring = PagerFeel.settleSpring(velocity, 250f * density, limits.stretch != 0f, reduce = false))
                                                return@scroll
                                            }
                                            val startVisualOffset = visualOffset()
                                            val targetVisualOffset = currentMotion?.offset(target.toFloat()) ?: target * stride()
                                            val distanceToPage = targetVisualOffset - startVisualOffset
                                            animate(0f, distanceToPage, initialVelocity = (-velocity).coerceIn(-stride() * 5f, stride() * 5f)) { value, _ ->
                                                // Springs can overshoot the one-page bound. Base every
                                                // frame on the pager's actual position so a rejected delta
                                                // cannot become a persistent settling offset.
                                                moveBy(startVisualOffset + value - visualOffset())
                                            }
                                            // The final callback normally lands exactly here; resolve any
                                            // subpixel pager rounding before this scroll mutation completes.
                                            moveBy(targetVisualOffset - visualOffset())
                                        }
                                        trace?.motionCompleted(position(), visualOffset())
                                    } catch (failure: CancellationException) {
                                        trace?.motionCanceled(position(), visualOffset())
                                        if (!limits.holdStretch) returnStretch()
                                        throw failure
                                    }
                                }
                                channel.trySend(distance.x - dragSlopOffset)
                            }
                        } else if (dragPositions != null) {
                            dragPositions?.trySend(change.position.x - down.position.x - dragSlopOffset)
                        }
                        if (dragPositions != null || caught) change.consume()
                        if (!change.pressed) {
                            if (trace != null) trace.terminal(event.type.toString(),
                                change.position.x - down.position.x, change.position.y - down.position.y,
                                change.uptimeMillis, android.os.SystemClock.uptimeMillis(),
                                change.historical.size, change.isConsumed,
                                pager.currentPage + pager.currentPageOffsetFraction)
                            releaseVelocity = tracker.calculateVelocity().x
                            break
                        }
                    }
                } finally {
                    limits.pointerDown = false
                    dragPositions?.close()
                    if (caught && dragPositions == null) {
                        // Caught and let go without a swipe: the pages go to the nearest page, as on iOS.
                        motionJob = launch(start = CoroutineStart.UNDISPATCHED) {
                            limits.holdStretch = false
                            // The band page's floor (27.b.8.11.16, see bandFloored): a settle caught
                            // at the spread's seat and let go settles back onto the seat, never onto
                            // the widget page its midway place stood nearest.
                            val target = bandFloored(PagerFeel.caughtPage(pager.currentPage + pager.currentPageOffsetFraction,
                                pager.pageCount, limits.minPage), limits, anchor)
                            // Let go nearest the library's slot, the pages land there: that is an entry, the
                            // same as a release aimed at it, so what lives past the end opens as they settle.
                            if (target == pager.pageCount - 1) currentTrailingOverscroll?.invoke()
                            try {
                                pager.scroll(MutatePriority.UserInput) {
                                    with(pager) { updateTargetPage(target) }
                                    settleFeel(pager, motion, limits, target, 0f, size.width.toFloat(), stretchy = feel,
                                        spring = PagerFeel.settleSpring(0f, 1f, limits.stretch != 0f, reduce = !feel))
                                }
                            } catch (failure: CancellationException) {
                                if (!limits.holdStretch) returnStretch()
                                throw failure
                            }
                        }
                    }
                    // Whatever the gesture left standing: a caught settle launched above
                    // owns the band while it runs (the sweep stands down for it); anything
                    // else left over is swept home here.
                    returnStretch()
                    val finalCancelReason = cancelReason
                    if (finalCancelReason != null) {
                        trace?.cancel(finalCancelReason, pager.currentPage + pager.currentPageOffsetFraction)
                    } else if (dragPositions == null) {
                        trace?.release(pager.currentPage + pager.currentPageOffsetFraction,
                            releaseVelocity, anchor, canceled = false)
                    }
                }
            }
        }
    }
}

/**
 * New motion: puts the pages at the [desired] visual offset. They scroll as far as [clampTo] lets them; past a true end
 * the rest of the finger's travel becomes [PageGestureLimits.stretch] on iOS's rubber band curve, if [stretchy].
 */
private fun ScrollScope.placeFeel(pager: PagerState, motion: WorkspacePageMotion?, limits: PageGestureLimits,
    desired: Float, width: Float, stretchy: Boolean, clampTo: (Float) -> Float) {
    val stride = (pager.layoutInfo.pageSize + pager.layoutInfo.pageSpacing).toFloat().coerceAtLeast(1f)
    val current = pager.currentPage + pager.currentPageOffsetFraction
    val requested = motion?.position(desired) ?: (desired / stride)
    val clamped = clampTo(requested)
    if (clamped != requested && DuoMotionTrace.enabled) DuoMotionTrace.event("place_clamp",
        "requested=$requested clamped=$clamped current=$current")
    val side = if (stretchy) PagerFeel.stretchSide(requested, clamped, pager.pageCount, limits.minPage, limits.leadingStretch,
        bandPage = limits.leadingBandPage, anchor = limits.anchor ?: -1) else 0
    limits.stretch = if (side == 0) 0f else PagerFeel.rubberBand(desired - (motion?.offset(clamped) ?: (clamped * stride)), width)
    scrollBy((clamped - current) * stride)
}

/**
 * New motion: settles the pages on [target] from where they are, a stretch included, on [spring] (or the spring Home
 * settles on today when it is null). A flick passes a middle page by a little and eases back; past a true end the
 * overshoot stretches instead, so the hard clamp never flattens it.
 */
private suspend fun ScrollScope.settleFeel(pager: PagerState, motion: WorkspacePageMotion?, limits: PageGestureLimits,
    target: Int, velocity: Float, width: Float, stretchy: Boolean, spring: Pair<Float, Float>?) {
    fun stride() = (pager.layoutInfo.pageSize + pager.layoutInfo.pageSpacing).toFloat().coerceAtLeast(1f)
    fun visualAt(position: Float) = motion?.offset(position) ?: (position * stride())
    fun positionAt(visual: Float) = motion?.position(visual) ?: (visual / stride())
    val first = PagerFeel.firstPage(pager.pageCount, limits.minPage).toFloat()
    val last = PagerFeel.lastPage(pager.pageCount).toFloat()
    val start = visualAt(pager.currentPage + pager.currentPageOffsetFraction) + PagerFeel.excessFor(limits.stretch, width)
    val startPosition = positionAt(start)
    val targetVisual = visualAt(target.toFloat())
    val initialVelocity = (-velocity).coerceIn(-stride() * 5f, stride() * 5f)
    // The band's two ways home where it stands at the spread's seat (27.b.8.11.14). A settle
    // back onto the band page with a band standing is clamped at that page, not at the
    // pager's first: the band the pull left stands in the segment below the seat, and only a
    // clamp at the seat lets placeFeel take the shown travel up as the band again, frame by
    // frame, so it springs home with the settle instead of standing cut off at its first
    // frame. A settle that commits past the seat to the widget page instead bleeds the band
    // off over the same spring: the shown travel there is inside the pager's own bounds, so
    // no position rule would ever read it as a band, and the word is wound down with the
    // spring's own progress. A settle with no band standing — an ordinary turn onto the
    // seat among them — keeps the pager's own ends and travel, exactly as it always did.
    val entryStretch = limits.stretch
    val bandFloor = limits.leadingBandPage >= 0 && target == limits.leadingBandPage && entryStretch != 0f
    val bandBleed = limits.leadingBandPage >= 0 && target < limits.leadingBandPage && entryStretch != 0f
    val settleClamp: (Float) -> Float = { shown ->
        if (bandFloor) shown.coerceIn(limits.leadingBandPage.toFloat(), last)
        else shown.coerceIn(first, last)
    }
    val frame: (Float, Float) -> Unit = { value, _ ->
        val shown = PagerFeel.settlePosition(positionAt(start + value), startPosition, target, pager.pageCount, limits.minPage)
        placeFeel(pager, motion, limits, visualAt(shown), width, stretchy, settleClamp)
        if (bandBleed) {
            val whole = targetVisual - start
            limits.stretch = if (whole != 0f) entryStretch * (1f - value / whole) else 0f
        }
    }
    if (spring == null) animate(0f, targetVisual - start, initialVelocity = initialVelocity, block = frame)
    else animate(0f, targetVisual - start, initialVelocity = initialVelocity, animationSpec = FolioMotion.spring(spring), block = frame)
    limits.stretch = 0f
    placeFeel(pager, motion, limits, targetVisual, width, stretchy = false, settleClamp)
}
