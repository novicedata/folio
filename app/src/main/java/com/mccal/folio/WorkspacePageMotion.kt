package com.mccal.folio

import kotlin.math.abs

/**
 * Maps the native full-width pager position to the scroll distance shown by the
 * expanded workspace. Home pages advance by one pane; the page before Home
 * (Discover) still enters and leaves across the full pager width, while the
 * App Library's page past the last Home page advances by the same one pane —
 * it is a page of the spread like any other, so the last Home page stays in
 * the left pane, under the library's blur, instead of panning a full window
 * away (27.b.8.6.2).
 */
internal data class WorkspacePageMotion(
    val firstHome: Int,
    val homePages: Int,
    val pageWidth: Float,
    val homeStride: Float,
) {
    init {
        require(homePages > 0)
        require(pageWidth.isFinite() && pageWidth > 0f)
        require(homeStride.isFinite() && homeStride > 0f)
    }

    private val lastHome = homePages - 1
    private val lastHomeOffset = lastHome * homeStride

    /** Visual scroll offset for a physical (and possibly fractional) pager position. */
    fun offset(position: Float): Float {
        val logical = position - firstHome
        return when {
            logical < 0f -> logical * pageWidth
            logical <= lastHome -> logical * homeStride
            else -> lastHomeOffset + (logical - lastHome) * homeStride
        }
    }

    /** Physical pager position for a visual scroll offset. */
    fun position(offset: Float): Float {
        val logical = when {
            offset < 0f -> offset / pageWidth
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
