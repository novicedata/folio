package com.mccal.folio

import kotlin.math.ceil

data class WidgetSpan(val width: Int, val height: Int)

data class WidgetGridSizing(
    val columns: Int,
    val rows: Int,
    /** Distance between adjacent grid lines. A widget's content is span * pitch - gap. */
    val cellWidthDp: Float,
    /** Conservative pitch when the UI has rows of different heights. */
    val cellHeightDp: Float,
    /** Largest row pitch, used to keep a provider maximum valid across mixed-height rows. */
    val maximumCellHeightDp: Float = cellHeightDp,
    val horizontalGapDp: Float = 0f,
    val verticalGapDp: Float = 0f,
    /** Exact pitches used to publish the content rectangle for an anchored placement. */
    val topRowHeightDp: Float = cellHeightDp,
    val appRowHeightDp: Float = cellHeightDp,
)

data class WidgetContentSize(val widthDp: Float, val heightDp: Float)

/**
 * The size of the card a Today View widget of [span] actually stands in, in the geometry's own dp:
 * across, the slot the page's four columns give the span — [WidgetSpan.width] of them — less the
 * card's rest inside its slot (5 dp a side, Home's widget measure); down, the height Home itself
 * gives a widget of the same span standing at the grid's head, by the very row reckoning
 * [WidgetGridSizing.contentSize] keeps: the first two rows at the widget rows' pitch (struck from
 * [widgetHeightDp], Home's two-row widget height, the very number a bind on Home is told for a
 * 4 x 2), every row past them at the app rows' pitch ([rowHeightDp]), less the vertical gap the
 * rows keep between them. So a 2 x 2 stands at [widgetHeightDp] and a 4 x 4 at Home's four-row
 * height, as they did when the page folded spans into three grades; the span is the page's own
 * now (27.b.8.11.6), and any span the grid holds is struck by this one measure. The tile draws by
 * exactly this (see TodayWidgetTile), and the widget's name stands under the card, outside it —
 * nothing of the card is given to the name.
 *
 * The card itself has to stand at this height, not merely be told it (27.b.8.11.5): the page
 * once carved the name's rest and line out of the slot, leaving the card some 22 dp short of
 * the height a provider draws for — 156 against Home's 178 on the cover — and 27.b.8.11.4 told
 * the bind that shorter truth exactly, yet a provider that draws one fixed layout and never
 * redraws on an options change (the store widget is one) drew the same tall drawing against
 * both tellings and lost its lowest row to the card's edge either way. The row now carries the
 * name's measure on top of the card instead of inside it, so the card a provider stands in is
 * the card Home gives its span, and the telling and the standing agree again.
 */
internal fun todayCardSize(cellWidthDp: Float, widgetHeightDp: Float, rowHeightDp: Float, span: WidgetSpan): WidgetContentSize {
    val slotWidth = cellWidthDp * span.width
    // Home's row reckoning (see contentSize): a span's height is the rows' tops differenced,
    // the first two rows at the widget pitch, the rest at the app pitch, less the rows' gap.
    val topPitch = (widgetHeightDp + 18f) / 2f
    fun rowTop(rows: Int) = if (rows <= 2) rows * topPitch else 2f * topPitch + (rows - 2) * rowHeightDp
    val cardHeight = rowTop(span.height) - 18f
    return WidgetContentSize((slotWidth - 10f).coerceAtLeast(1f), cardHeight.coerceAtLeast(1f))
}

fun WidgetGridSizing.contentSize(column: Int, row: Int, spanX: Int, spanY: Int): WidgetContentSize {
    require(column >= 0 && row >= 0 && spanX > 0 && spanY > 0)
    fun rowTop(value: Int) = if (value <= 2) value * topRowHeightDp
        else 2 * topRowHeightDp + (value - 2) * appRowHeightDp
    return WidgetContentSize(
        (spanX * cellWidthDp - horizontalGapDp).coerceAtLeast(1f),
        (rowTop(row + spanY) - rowTop(row) - verticalGapDp).coerceAtLeast(1f),
    )
}

data class WidgetProviderSizing(
    val minWidthDp: Float,
    val minHeightDp: Float,
    val minResizeWidthDp: Float = 0f,
    val minResizeHeightDp: Float = 0f,
    val maxResizeWidthDp: Float = 0f,
    val maxResizeHeightDp: Float = 0f,
    val targetCellWidth: Int = 0,
    val targetCellHeight: Int = 0,
    val horizontalPaddingDp: Float = 0f,
    val verticalPaddingDp: Float = 0f,
    val resizeMode: Int = RESIZE_NONE,
) {
    val canResizeHorizontally get() = resizeMode and RESIZE_HORIZONTAL != 0
    val canResizeVertically get() = resizeMode and RESIZE_VERTICAL != 0

    companion object {
        const val RESIZE_NONE = 0
        const val RESIZE_HORIZONTAL = 1
        const val RESIZE_VERTICAL = 2
    }
}

data class WidgetSpanConstraints(
    val preferred: WidgetSpan,
    val minimum: WidgetSpan,
    val maximum: WidgetSpan,
    val canResizeHorizontally: Boolean,
    val canResizeVertically: Boolean,
    val minimumFitsGrid: Boolean = true,
)

/** True when [span] is within these limits, so an existing footprint can be kept when a different widget replaces the one in it. */
fun WidgetSpanConstraints.accepts(span: WidgetSpan): Boolean =
    span.width in minimum.width..maximum.width && span.height in minimum.height..maximum.height

/** Derives bounded spans; minimumFitsGrid reports when provider minima exceed the grid. */
fun widgetSpanConstraints(provider: WidgetProviderSizing, grid: WidgetGridSizing): WidgetSpanConstraints? {
    require(grid.columns > 0 && grid.rows > 0)
    require(grid.cellWidthDp > 0f && grid.cellHeightDp > 0f && grid.maximumCellHeightDp > 0f)
    require(grid.horizontalGapDp >= 0f && grid.verticalGapDp >= 0f)

    require(provider.horizontalPaddingDp >= 0f && provider.verticalPaddingDp >= 0f)
    fun widthSpan(size: Float) = spanForSize(size + provider.horizontalPaddingDp, grid.cellWidthDp, grid.horizontalGapDp)
    fun heightSpan(size: Float, pitch: Float = grid.cellHeightDp) =
        spanForSize(size + provider.verticalPaddingDp, pitch, grid.verticalGapDp)
    val legacyWidth = widthSpan(provider.minWidthDp)
    val legacyHeight = heightSpan(provider.minHeightDp)

    val resizeMinWidth = widthSpan(provider.minResizeWidthDp)
    val resizeMinHeight = heightSpan(provider.minResizeHeightDp)
    val declaredMaxWidth = widthSpan(provider.maxResizeWidthDp)
    val declaredMaxHeight = heightSpan(provider.maxResizeHeightDp, grid.maximumCellHeightDp)
    val maxWidth = (if (provider.maxResizeWidthDp > 0f) declaredMaxWidth else grid.columns)
        .coerceAtLeast(resizeMinWidth)
    val maxHeight = (if (provider.maxResizeHeightDp > 0f) declaredMaxHeight else grid.rows)
        .coerceAtLeast(resizeMinHeight)
    val targetPairValid = provider.targetCellWidth in resizeMinWidth..maxWidth &&
        provider.targetCellHeight in resizeMinHeight..maxHeight
    val preferredWidth = if (targetPairValid) provider.targetCellWidth else legacyWidth
    val preferredHeight = if (targetPairValid) provider.targetCellHeight else legacyHeight
    val minWidth = minOf(preferredWidth, resizeMinWidth)
    val minHeight = minOf(preferredHeight, resizeMinHeight)
    val effectiveMinWidth = if (provider.canResizeHorizontally) minWidth else preferredWidth
    val effectiveMinHeight = if (provider.canResizeVertically) minHeight else preferredHeight
    val effectiveMaxWidth = if (provider.canResizeHorizontally) maxWidth else preferredWidth
    val effectiveMaxHeight = if (provider.canResizeVertically) maxHeight else preferredHeight
    val boundedMinWidth = effectiveMinWidth.coerceIn(1, grid.columns)
    val boundedMinHeight = effectiveMinHeight.coerceIn(1, grid.rows)
    val boundedMaxWidth = effectiveMaxWidth.coerceIn(boundedMinWidth, grid.columns)
    val boundedMaxHeight = effectiveMaxHeight.coerceIn(boundedMinHeight, grid.rows)

    return WidgetSpanConstraints(
        preferred = WidgetSpan(
            preferredWidth.coerceIn(boundedMinWidth, boundedMaxWidth),
            preferredHeight.coerceIn(boundedMinHeight, boundedMaxHeight),
        ),
        minimum = WidgetSpan(boundedMinWidth, boundedMinHeight),
        maximum = WidgetSpan(boundedMaxWidth, boundedMaxHeight),
        canResizeHorizontally = provider.canResizeHorizontally,
        canResizeVertically = provider.canResizeVertically,
        minimumFitsGrid = effectiveMinWidth <= grid.columns && effectiveMinHeight <= grid.rows,
    )
}

private fun spanForSize(sizeDp: Float, cellDp: Float, gapDp: Float): Int =
    ceil(((sizeDp.coerceAtLeast(0f) + gapDp) / cellDp).toDouble()).toInt().coerceAtLeast(1)

/** The fewest columns the Music widget can be placed at: the Strip needs 230 dp to show its art, title and both controls, and two columns of a phone are about 165. */
internal const val MUSIC_MIN_COLUMNS = 3

/**
 * Size limits for Folio's own widgets, which have no provider to ask. Suggestions resizes freely, from one cell to the
 * whole 4 x 4 grid. Music is short enough for the Strip at its minimum (3 x 1: two columns of a phone leave no room for a title beside the controls) and square at its maximum for the Poster; the
 * others keep the defaults (null).
 */
fun builtinWidgetConstraints(id: Int): WidgetSpanConstraints? = when (id) {
    SUGGESTIONS_WIDGET -> WidgetSpanConstraints(
        preferred = WidgetSpan(2, 2), minimum = WidgetSpan(1, 1), maximum = WidgetSpan(GRID_COLUMNS, 4),
        canResizeHorizontally = true, canResizeVertically = true)
    MUSIC_WIDGET -> WidgetSpanConstraints(
        preferred = WidgetSpan(4, 2), minimum = WidgetSpan(MUSIC_MIN_COLUMNS, 1), maximum = WidgetSpan(GRID_COLUMNS, 4),
        canResizeHorizontally = true, canResizeVertically = true)
    // Photos: tall card for the unfolded left pane (2 x 3) by default, square (2 x 2) or a wide strip (4 x 1) when resized.
    PHOTO_WIDGET -> WidgetSpanConstraints(
        preferred = WidgetSpan(2, 3), minimum = WidgetSpan(2, 1), maximum = WidgetSpan(GRID_COLUMNS, 4),
        canResizeHorizontally = true, canResizeVertically = true)
    // Search: a strip (4 x 1) by default, a card with settings shortcuts from two rows up.
    SEARCH_WIDGET -> WidgetSpanConstraints(
        preferred = WidgetSpan(GRID_COLUMNS, 1), minimum = WidgetSpan(3, 1), maximum = WidgetSpan(GRID_COLUMNS, 2),
        canResizeHorizontally = true, canResizeVertically = true)
    else -> null
}

/** The size a built-in widget starts at: its own preferred size, or the Clock's and Date's 2 × 2 (the Big Clock is as wide as the page). */
fun builtinDefaultSpan(id: Int): WidgetSpan =
    builtinWidgetConstraints(id)?.preferred ?: WidgetSpan(if (id == BIG_CLOCK_WIDGET) GRID_COLUMNS else 2, 2)
