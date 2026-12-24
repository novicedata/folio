package com.novicedata.twin

import kotlin.math.abs

/**
 * Maps the native full-width pager position to the scroll distance shown by the
 * expanded workspace. Home pages advance by one pane; the page before Home
 * still enters and leaves across the full pager width while it is Discover,
 * while the widget page past the last Home page advances by the same
 * one pane — it is a page of the spread like any other, so the last Home page
 * stays in the left pane instead of panning a full window away (27.b.8.6.2). When the page before Home is the widget page it
 * stands in the spread like any other page too (27.b.8.11.10): its turn
 * advances by the one pane as well, struck by [leftPageStride] — the pane
 * stride for the widget page, the full pager width for Discover, which is
 * the default every other stand keeps.
 */
internal data class WorkspacePageMotion(
    val firstHome: Int,
    val homePages: Int,
    val pageWidth: Float,
    val homeStride: Float,
    /** The visual distance one turn to the page before Home travels: see the note above. */
    val leftPageStride: Float = pageWidth,
) {
    init {
        require(homePages > 0)
        require(pageWidth.isFinite() && pageWidth > 0f)
        require(homeStride.isFinite() && homeStride > 0f)
        require(leftPageStride.isFinite() && leftPageStride > 0f)
    }

    private val lastHome = homePages - 1
    private val lastHomeOffset = lastHome * homeStride

    /** Visual scroll offset for a physical (and possibly fractional) pager position. */
    fun offset(position: Float): Float {
        val logical = position - firstHome
        return when {
            logical < 0f -> logical * leftPageStride
            logical <= lastHome -> logical * homeStride
            else -> lastHomeOffset + (logical - lastHome) * homeStride
        }
    }

    /** Physical pager position for a visual scroll offset. */
    fun position(offset: Float): Float {
        val logical = when {
            offset < 0f -> offset / leftPageStride
            offset <= lastHomeOffset && lastHome > 0 -> offset / homeStride
            else -> lastHome + (offset - lastHomeOffset) / homeStride
        }
        return logical + firstHome
    }

    fun positionAfterVisualDelta(position: Float, delta: Float): Float =
        position(offset(position) + delta)

    fun stride(fromPosition: Int, towardPosition: Int): Float =
        abs(offset(towardPosition.toFloat()) - offset(fromPosition.toFloat()))
}

// Compose both endpoint windows throughout a turn, including a cancelled turn back
// to its origin. An exact seat can arrive before the pager reports idle.
internal fun workspacePaneRange(position: Float, held: IntRange): IntRange {
    val low = kotlin.math.floor(position).toInt()
    val high = kotlin.math.ceil(position).toInt()
    return if (low == high && low in held) held else low..high
}
