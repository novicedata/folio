package com.novicedata.twin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource

/** Home widget bounds in the same screen coordinates as Today's tiles. */
internal object WidgetBounds {
    private val bounds = HashMap<Int, Rect>()
    fun update(slot: Int, rect: Rect) { if (!rect.isEmpty) bounds[slot] = rect }
    fun of(slot: Int): Rect? = bounds[slot]
}

/** Both surfaces use Today's dialog, rows and inline size controls. */
@Composable
internal fun WidgetContextMenu(
    bounds: Rect?,
    current: WidgetSpan,
    sizes: List<WidgetSpan>,
    onClose: () -> Unit,
    onConfigure: (() -> Unit)?,
    onRemove: () -> Unit,
    onEditHome: () -> Unit,
    onResize: (WidgetSpan) -> Unit,
    stacked: Boolean = false,
) {
    TodayMenu(bounds, onClose) {
        if (onConfigure != null) {
            MenuRow(stringResource(R.string.edit_widget), Icons.Rounded.Settings, maxLines = Int.MAX_VALUE,
                tag = "widget-menu-edit") { onClose(); onConfigure() }
            MenuDivider()
        }
        MenuRow(stringResource(if (stacked) R.string.remove_stack else R.string.remove_widget_2),
            Icons.Rounded.RemoveCircleOutline, destructive = true, tag = "widget-menu-remove", onClick = onRemove)
        MenuDivider()
        MenuRow(stringResource(R.string.edit_home_screen), Icons.Rounded.Edit, maxLines = Int.MAX_VALUE,
            tag = "widget-menu-edit-home") { onClose(); onEditHome() }
        TodaySizeRow(current, sizes) {
            onClose()
            if (it != current) onResize(it)
        }
    }
}

internal enum class WidgetShape { SMALL, MEDIUM, LARGE, EXTRA_LARGE, TINY, ROW, COLUMN, CURRENT }

/** A named size option, including whether the widget can take it and whether it is current. */
internal data class WidgetSizeChoice(val shape: WidgetShape, val width: Int, val height: Int, val enabled: Boolean, val selected: Boolean)

/** The named grid sizes plus the current span if it has no matching name. */
internal fun widgetSizeChoices(spanX: Int, spanY: Int, constraintsKnown: Boolean, fits: (Int, Int) -> Boolean): List<WidgetSizeChoice> {
    fun current(w: Int, h: Int) = spanX == w && spanY == h
    val named = listOf(Triple(WidgetShape.SMALL, 2, 2), Triple(WidgetShape.MEDIUM, 4, 2), Triple(WidgetShape.LARGE, 4, 4))
        .map { (shape, w, h) -> WidgetSizeChoice(shape, w, h, enabled = fits(w, h) || current(w, h), selected = current(w, h)) }
    val extras = listOf(Triple(WidgetShape.EXTRA_LARGE, 4, 6), Triple(WidgetShape.TINY, 1, 1), Triple(WidgetShape.ROW, GRID_COLUMNS, 1), Triple(WidgetShape.COLUMN, 1, 4))
        .filter { (_, w, h) -> constraintsKnown && fits(w, h) || current(w, h) }
        .map { (shape, w, h) -> WidgetSizeChoice(shape, w, h, enabled = true, selected = current(w, h)) }
    val all = named + extras
    return if (all.any { it.selected }) all else all + WidgetSizeChoice(WidgetShape.CURRENT, spanX, spanY, enabled = true, selected = true)
}
