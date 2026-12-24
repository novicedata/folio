package com.novicedata.twin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

internal fun todaySpans(current: WidgetSpan, limits: WidgetSpanConstraints?): List<WidgetSpan> {
    if (limits == null || !limits.minimumFitsGrid ||
        (!limits.canResizeHorizontally && !limits.canResizeVertically)) return emptyList()
    return buildList {
        for (h in limits.minimum.height..limits.maximum.height) {
            if (!limits.canResizeVertically && h != current.height) continue
            for (w in limits.minimum.width..limits.maximum.width) {
                if (!limits.canResizeHorizontally && w != current.width) continue
                add(WidgetSpan(w, h))
            }
        }
    }.takeIf { spans -> spans.any { it != current } }.orEmpty()
}

internal fun todaySnap(current: WidgetSpan, spans: List<WidgetSpan>, grid: WidgetGridSizing,
    dxDp: Float, dyDp: Float): WidgetSpan {
    fun card(span: WidgetSpan) = grid.contentSize(0, 0, span.width, span.height)
    val start = card(current)
    return spans.minByOrNull {
        val size = card(it)
        val dx = size.widthDp - start.widthDp - dxDp
        val dy = size.heightDp - start.heightDp - dyDp
        dx * dx + dy * dy
    } ?: current
}

@Composable
internal fun BoxScope.TodayGrip(widget: TodayWidget, limits: WidgetSpanConstraints?, grid: WidgetGridSizing,
    preview: (TodayWidget?) -> Unit, commit: (WidgetSpan) -> Unit) {
    val spans = remember(widget.span, limits) { todaySpans(widget.span, limits) }
    if (spans.isEmpty()) return
    val label = stringResource(R.string.drag_to_resize_widget)
    DisposableEffect(widget, spans, grid) { onDispose { preview(null) } }
    Canvas(Modifier.align(Alignment.BottomEnd).size(TwinTouch.MIN.dp)
        .testTag("today-grip-${widget.id}").semantics { contentDescription = label }
        .pointerInput(widget, spans, grid) {
            var travel = Offset.Zero
            var next = widget.span
            detectDragGestures(
                onDragStart = { travel = Offset.Zero; next = widget.span; preview(widget) },
                onDragCancel = { preview(null) },
                onDragEnd = {
                    if (next != widget.span) commit(next)
                    preview(null)
                }) { change, amount ->
                change.consume()
                travel += amount
                next = todaySnap(widget.span, spans, grid, travel.x / density, travel.y / density)
                preview(widget.copy(span = next))
            }
        }) {
        val diameter = 30.dp.toPx()
        val inset = 6.dp.toPx()
        val corner = Offset(size.width - inset - diameter, size.height - inset - diameter)
        fun grip(color: Color, width: Float) = drawArc(color, 0f, 90f, false, corner,
            Size(diameter, diameter), style = Stroke(width, cap = StrokeCap.Round))
        grip(Color.Black.copy(alpha = .35f), 5.dp.toPx())
        grip(Color.White.copy(alpha = .9f), 3.dp.toPx())
    }
}

/** Home also checks the available grid space, after narrowing the list to the provider's menu sizes. */
internal fun widgetMenuSizes(current: WidgetSpan, limits: WidgetSpanConstraints?,
    fits: (WidgetSpan) -> Boolean = { true }): List<WidgetSpan> {
    val spans = todaySpans(current, limits)
    if (spans.isEmpty()) return emptyList()
    val named = todaySizeChoices(current, true) { w, h -> WidgetSpan(w, h) in spans }
        .filter { it.enabled }.map { WidgetSpan(it.width, it.height) }
    return (named + widgetSizeOptions(limits, current)).distinct()
        .filter { it in spans && (it == current || fits(it)) }.sortedBy { it.width * it.height }
        .takeIf { choices -> choices.any { it != current } }.orEmpty()
}

@Composable
internal fun TodaySizeRow(current: WidgetSpan, choices: List<WidgetSpan>, onSize: (WidgetSpan) -> Unit) {
    if (choices.isEmpty()) return
    MenuDivider()
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center) {
        choices.forEach { span ->
            val label = stringResource(R.string.widget_size_dimensions, span.width, span.height)
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            Box(Modifier.size(TwinTouch.MIN.dp).pressFeedback(pressed, dimOnly = true)
                .background(if (current == span) TwinColors.TertiaryFill else Color.Transparent, CircleShape)
                .semantics { selected = current == span; contentDescription = label }
                .clickable(source, null) { onSize(span) }, contentAlignment = Alignment.Center) {
                Box(Modifier.size((6 * span.width).dp, (5 * span.height).dp)
                    .border(2.dp, Color.Black, RoundedCornerShape(4.dp)))
            }
        }
    }
}
