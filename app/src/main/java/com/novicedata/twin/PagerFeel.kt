package com.novicedata.twin

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * How Home's pages feel under the finger with New motion on (beta 4): a rubber band at the true first and last page,
 * and a page that is still settling caught by the next touch. The math lives here so it is unit tested;
 * PageGestures.kt does the moving. With New motion off none of this runs.
 */
internal object PagerFeel {
    /** iOS's rubber band constant: UIScrollView gives this much of the finger's travel past an end, less and less. */
    const val RESISTANCE = .55f

    /**
     * The one spring every page settle runs on. Its shape was measured on the Duo across all three postures
     * (27.b.8.1) as a single damped spring, damping .87 on stiffness 185, settling (2%) in about 0.33 s; that
     * spring's tail, though, still breathes about a percent and a half past the page before it comes back —
     * a small bounce the Duo's own landings do not show (its pages come to rest dead on), and while the page
     * is still travelling back a touch on it reads as a catch instead of a tap. Since 27.b.8.7.3 the spring
     * is critically damped instead (damping 1), so a landing approaches its page from one side only and never
     * passes it, and its stiffness is chosen to keep the measured settle time: a critical spring reaches 2%
     * at (1 + ωt)e^(−ωt) = .02, ωt ≈ 5.83, so ω ≈ 17.9 for the same 0.33 s — stiffness about 320, against
     * the old spring's ln(50)/(ζω) ≈ 0.331 s. The mid-travel pace matches too: nine tenths of the way lands
     * at about 0.22 s on both. The release velocity still carries in as the spring's start.
     */
    val PageSpring = 1f to 320f

    /** A settle closer than this to its page (a share of a page) has visibly stopped, so a touch is an ordinary tap. */
    const val CATCH_SLACK = .02f

    /** The first page a swipe can ever reach (Today View beside Home moves it), and the last (the far-right widget page). */
    fun firstPage(count: Int, minPage: Int) = minPage.coerceIn(0, lastPage(count))
    fun lastPage(count: Int) = (count - 1).coerceAtLeast(0)

    /**
     * The widget page entry's pull share (2.3.7): how far the pager has travelled from the last Home page
     * toward the widget page's slot, as a share of that one page. Zero on the last Home page, one on the slot.
     */
    fun entryProgress(position: Float, lastHomePage: Int): Float = (position - lastHomePage).coerceIn(0f, 1f)

    /**
     * The share of the slot's page at the start of the entry that does not count as entering (27.b.8.6.3).
     * A page settle's raw travel can run a breath past the last Home page — a flick's velocity rides into
     * the spring, and the measured spring of 27.b.8.1 breathed about 1.5% past — and the library's ground
     * is a full-screen layer whose leading edge sits a whole stride in from the screen's edge the moment
     * any share of it shows, so that breath read on the unfolded screen as the library half opening during
     * an ordinary page turn. The shown position is clamped at the page since 27.b.8.7.3; the guard stays
     * over the raw travel the entry's share is read from.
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
     *
     * [bandPage] is the spread's left end where that end is not the pager's first page (27.b.8.11.14):
     * unfolded, the widget page stands in the spread beside Home, so the end a pull past it bands at
     * is Home's own seat — but only for a pull anchored there. A pull anchored on a later page meets
     * that seat as an ordinary page on its road, and the one-page bound there stays the hard stop it
     * has always been; the anchor is what tells the two apart. -1 (and an anchor that is not the
     * band page) keeps the band at the first page, as everywhere else.
     */
    fun stretchSide(requested: Float, clamped: Float, count: Int, minPage: Int, leading: Boolean, trailing: Boolean = true,
        bandPage: Int = -1, anchor: Int = -1): Int = when {
        requested < clamped && leading && bandPage >= 0 && anchor == bandPage && clamped <= bandPage.toFloat() -> -1
        requested < clamped && leading && clamped <= firstPage(count, minPage) -> -1
        requested > clamped && trailing && clamped >= lastPage(count) -> 1
        else -> 0
    }

    /**
     * Where a settling page is drawn for the spring's raw [position], on its way from [start] to [target]. The
     * critically damped spring never passes its page on its own, but a hard flick's release velocity rides into
     * the spring as its start and can carry the raw value a breath past a page in the middle — so there the
     * shown position simply stops at the page (until 27.b.8.7.3 a tanh guard eased that pass to at most a
     * hundredth of a page, the small bounce this pass removes). Past a true end the value is left alone,
     * because there the rubber band takes it.
     */
    fun settlePosition(position: Float, start: Float, target: Int, count: Int, minPage: Int): Float {
        val over = position - target
        if (over == 0f) return position
        val travel = if (start != target.toFloat()) sign(target - start) else sign(over)
        if (sign(over) != travel) return position
        val end = if (travel > 0f) lastPage(count) else firstPage(count, minPage)
        if (target == end) return position
        return target.toFloat()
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
