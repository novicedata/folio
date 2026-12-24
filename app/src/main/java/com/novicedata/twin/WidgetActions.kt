package com.novicedata.twin

import androidx.compose.runtime.*
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.res.stringResource

/** Keep the LauncherScreen call signature stable while adapting Home to Today's widget menu. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun WidgetActions(
    model: LauncherModel,
    picker: WidgetRequest,
    geometry: HomeGeometry,
    pageRows: (Int) -> Int,
    visibleRows: Int,
    widgets: WidgetController,
    state: LauncherState,
    homeAppRows: Int,
    launcherActivity: MainActivity,
    swappedApps: Map<String, AppEntry>,
    resize: WidgetResize,
    haptic: HapticFeedback,
    homeEdit: HomeEditMode,
    homePages: Int,
    onSheetChange: (String) -> Unit
) {
    val layout = state.layout
    val placement = layout.placement(picker.slot) ?: return
    val slot = placement.slot
    val stacked = model.stackCards(slot).size > 1
    val close = { onSheetChange("") }
    var removing by remember(slot, placement.id) { mutableStateOf(false) }
    if (removing) {
        val name = if (stacked) stringResource(R.string.smart_stack)
            else widgetLabel(launcherActivity, placement.id, widgets, swappedApps)
        RemoveTodayAlert(name, onDismiss = close) {
            close()
            widgets.remove(slot)
        }
        return
    }

    val current = WidgetSpan(placement.spanX, placement.spanY)
    val rows = pageRows(placement.page)
    val topPitch = (geometry.widgetHeight + 18f) / 2f
    val grid = WidgetGridSizing(GRID_COLUMNS, rows.coerceAtLeast(visibleRows), geometry.cellWidth,
        minOf(topPitch, geometry.rowHeight), maxOf(topPitch, geometry.rowHeight), 10f, 18f,
        topRowHeightDp = topPitch, appRowHeightDp = geometry.rowHeight)
    val sizes = remember(layout, slot, grid, rows, homeAppRows) {
        val limits = widgets.manager.getAppWidgetInfo(placement.id)?.let { widgets.sizing(it, grid) }
        widgetMenuSizes(current, limits) { span ->
            placement.row + span.height <= minOf(rows, GRID_ROWS) &&
                placement.column + span.width <= GRID_COLUMNS &&
                resizeWidgetMakingRoom(layout, slot, span.width, span.height, homeAppRows) != layout
        }
    }
    val canEdit = remember(placement.id) { widgets.canReconfigure(placement.id) }
    WidgetContextMenu(WidgetBounds.of(slot), current, sizes, stacked = stacked,
        onClose = close,
        onConfigure = if (canEdit) ({ widgets.reconfigure(placement.id) }) else null,
        onRemove = { removing = true },
        onEditHome = { haptic.perform(TwinHaptic.PickedUp); homeEdit.start() },
        onResize = { model.resizeWidget(slot, it.width, it.height) })
}
