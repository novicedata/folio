package com.mccal.folio

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.tanh

/**
 * How Home's pages feel under the finger with New motion on (beta 4): a rubber band at the true first and last page,
 * a page that is still settling caught by the next touch, and a small overshoot when a flick lands. The math lives here
 * so it is unit tested; PageGestures.kt does the moving. With New motion off none of this runs.
 */
internal object PagerFeel {
    /** iOS's rubber band constant: UIScrollView gives this much of the finger's travel past an end, less and less. */
    const val RESISTANCE = .55f

    /**
     * How far a flick's landing may pass a page in the middle of Home, as a share of a page. Measured on the Duo
     * (27.b.8.1): its landings pass the page by at most 1.5% and usually not at all, so the shaping is only a guard
     * now — the spring below does the settling.
     */
    const val OVERSHOOT = .01f

    /**
     * The one spring every page settle runs on, measured on the Duo across all three postures (27.b.8.1): damping
     * .87, stiffness 185 — a response of about 0.46 s, settling in about 0.32 s with the release velocity carried
     * in as the spring's start. A cubic-bezier easing fits the same landings about ten times worse.
     */
    val PageSpring = .87f to 185f

    /** A settle closer than this to its page (a share of a page) has visibly stopped, so a touch is an ordinary tap. */
    const val CATCH_SLACK = .02f

    /** The first page a swipe can ever reach (Today View beside Home moves it), and the last (the App Library). */
    fun firstPage(count: Int, minPage: Int) = minPage.coerceIn(0, lastPage(count))
    fun lastPage(count: Int) = (count - 1).coerceAtLeast(0)

    /**
     * The App Library entry's pull share (2.3.7): how far the pager has travelled from the last Home page
     * toward the library's slot, as a share of that one page. Zero on the last Home page, one on the slot.
     */
    fun entryProgress(position: Float, lastHomePage: Int): Float = (position - lastHomePage).coerceIn(0f, 1f)

    /**
     * The share of the slot's page at the start of the entry that does not count as entering (27.b.8.6.3).
     * A page settle on the measured spring can land a breath past the last Home page — the Duo's own
     * landings pass a page by up to about 1.5% — and the library's ground is a full-screen layer whose
     * leading edge sits a whole stride in from the screen's edge the moment any share of it shows, so
     * that breath read on the unfolded screen as the library half opening during an ordinary page turn.
     * The first [ENTRY_GUARD] of the travel is therefore not the entry yet; the rest is rescaled so the
     * share still reaches one exactly on the slot. Three percent of a page is about 14 dp of finger
     * travel — nothing a pull can feel — and twice the largest landing pass the Duo was measured with.
     */
    const val ENTRY_GUARD = .03f

    /** [entryProgress] with the landing guard struck out: zero until the pull is past [ENTRY_GUARD] of the slot's page. */
    fun guardedEntryProgress(position: Float, lastHomePage: Int): Float {
        val raw = entryProgress(position, lastHomePage)
        return if (raw <= ENTRY_GUARD) 0f else (raw - ENTRY_GUARD) / (1f - ENTRY_GUARD)
    }

    /**
     * How far the pages move for [excess] pixels of finger travel past an end: iOS's curve, which gives less and less
     * and never reaches [dimension] (the page width). The sign follows [excess].
     */
    fun rubberBand(excess: Float, dimension: Float): Float {
        if (dimension <= 0f || excess == 0f) return 0f
        return sign(excess) * (1f - 1f / (abs(excess) * RESISTANCE / dimension + 1f)) * dimension
    }

    /** The finger travel that gives [stretch]: [rubberBand] backwards, so a caught stretch carries on without a jump. */
    fun excessFor(stretch: Float, dimension: Float): Float {
        if (dimension <= 0f || stretch == 0f) return 0f
        val share = (abs(stretch) / dimension).coerceAtMost(.99f)
        return sign(stretch) * dimension / RESISTANCE * (1f / (1f - share) - 1f)
    }

    /**
     * Which way a [requested] position spills past a true end, given where it was [clamped]: -1 before the first page,
     * 1 past the last, 0 when it is inside or only meets the one-page-per-swipe bound (that one stays a hard stop).
     * [leading] is off while Discover owns the pull from the first page.
     */
    fun stretchSide(requested: Float, clamped: Float, count: Int, minPage: Int, leading: Boolean, trailing: Boolean = true): Int = when {
        requested < clamped && leading && clamped <= firstPage(count, minPage) -> -1
        requested > clamped && trailing && clamped >= lastPage(count) -> 1
        else -> 0
    }

    /**
     * Where a settling page is drawn for the spring's raw [position], on its way from [start] to [target]. Past a page in
     * the middle the overshoot is eased so even a hard flick passes by at most [OVERSHOOT]; past a true end it is left
     * alone, because there the rubber band takes it.
     */
    fun settlePosition(position: Float, start: Float, target: Int, count: Int, minPage: Int): Float {
        val over = position - target
        if (over == 0f) return position
        val travel = if (start != target.toFloat()) sign(target - start) else sign(over)
        if (sign(over) != travel) return position
        val end = if (travel > 0f) lastPage(count) else firstPage(count, minPage)
        if (target == end) return position
        return target + travel * OVERSHOOT * tanh(abs(over) / OVERSHOOT)
    }

    /**
     * The spring a release settles on, or null to keep the one Home uses today. Since 27.b.8.1 every release —
     * flick, slow let-go or the way back out of a stretch — lands on the same measured [PageSpring]; the Duo makes
     * no distinction either, it only carries the release velocity into the spring. The rubber band's drag curve is
     * untouched: no Duo recording of an edge pull exists to measure it against. Reduce Motion (and New motion off,
     * which arrives here as [reduce]) keeps today's settle.
     */
    fun settleSpring(velocity: Float, flick: Float, stretched: Boolean, reduce: Boolean): Pair<Float, Float>? =
        if (reduce) null else PageSpring

    /** Whether a touch-down catches the pages: they are still visibly moving toward their page or out of a stretch. */
    fun catches(settling: Boolean, position: Float, target: Int, stretch: Float, stretchSlack: Float): Boolean =
        settling && (abs(position - target) > CATCH_SLACK || abs(stretch) > stretchSlack)

    /** Where a caught page goes when the finger lifts without a swipe: the nearest page, like iOS. */
    fun caughtPage(position: Float, count: Int, minPage: Int) =
        position.roundToInt().coerceIn(firstPage(count, minPage), lastPage(count))
}
