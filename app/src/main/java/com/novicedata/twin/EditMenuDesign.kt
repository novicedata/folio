package com.novicedata.twin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The SE reference has a 640 px wide screen at 375 points. The card spans 430 px,
// with row centres 72 px apart, glyphs centred at +70 px and labels starting at +110 px.
internal val EditMenuWidth = 252.dp

@Composable
internal fun Modifier.editMenuGlass(origin: Offset) =
    dialogGlass(origin, 34, .34f, TwinColors.FrostBase, vibrantBlurDp = 16f)

private enum class Glyph { ADD, CUSTOMIZE, WALLPAPER, PAGES }

@Composable
internal fun EditMenuRows(onDismiss: () -> Unit, onWidgets: () -> Unit, onLook: () -> Unit,
    onWallpaper: () -> Unit, onPageOverview: () -> Unit) {
    @Composable fun item(tag: String, label: Int, glyph: Glyph, action: () -> Unit) {
        Row(Modifier.fillMaxWidth().heightIn(min = 42.dp).testTag("empty-space-$tag")
            .clickable(role = Role.Button) { onDismiss(); action() }
            .padding(start = 30.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            EditGlyph(glyph)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(label), color = Color.White, fontSize = TwinType.CALLOUT.sp, lineHeight = 21.sp)
        }
    }
    Column(Modifier.padding(vertical = 10.dp)) {
        item("widgets", R.string.add_widget_2, Glyph.ADD, onWidgets)
        item("look", TodayAction.CUSTOMIZE.label, Glyph.CUSTOMIZE, onLook)
        item("wallpaper", TodayAction.WALLPAPER.label, Glyph.WALLPAPER, onWallpaper)
        item("page-overview", TodayAction.PAGES.label, Glyph.PAGES, onPageOverview)
    }
}

@Composable
private fun EditGlyph(glyph: Glyph) {
    Canvas(Modifier.size(22.dp)) {
        val ink = Color.White
        val stroke = Stroke(1.45f, cap = StrokeCap.Round)
        scale(size.width / 24f, pivot = Offset.Zero) {
            fun line(x: Float, y: Float, endX: Float, endY: Float) =
                drawLine(ink, Offset(x, y), Offset(endX, endY), stroke.width, StrokeCap.Round)
            fun apps(x: Float, y: Float, count: Int) {
                repeat(count) { drawCircle(ink, .82f, Offset(x + it % 3 * 2.45f, y + it / 3 * 2.45f)) }
            }
            when (glyph) {
                Glyph.ADD -> {
                    drawPath(Path().apply {
                        moveTo(12.5f, 4f); lineTo(6f, 4f); quadraticTo(3f, 4f, 3f, 7f)
                        lineTo(3f, 17f); quadraticTo(3f, 20f, 6f, 20f)
                        lineTo(16f, 20f); quadraticTo(19f, 20f, 19f, 17f); lineTo(19f, 12f)
                    }, ink, style = stroke)
                    drawRoundRect(ink, Offset(5.5f, 6.5f), Size(4.5f, 4f), CornerRadius(1f))
                    line(6f, 16.5f, 16f, 16.5f)
                    drawPath(Path().apply {
                        fillType = PathFillType.EvenOdd
                        addOval(androidx.compose.ui.geometry.Rect(14.25f, .75f, 23.75f, 10.25f))
                        moveTo(18.3f, 2.5f); lineTo(19.7f, 2.5f); lineTo(19.7f, 4.8f)
                        lineTo(22f, 4.8f); lineTo(22f, 6.2f); lineTo(19.7f, 6.2f)
                        lineTo(19.7f, 8.5f); lineTo(18.3f, 8.5f); lineTo(18.3f, 6.2f)
                        lineTo(16f, 6.2f); lineTo(16f, 4.8f); lineTo(18.3f, 4.8f); close()
                    }, ink)
                }
                Glyph.CUSTOMIZE -> {
                    drawPath(Path().apply {
                        moveTo(6.8f, 13f); lineTo(6.8f, 4f); quadraticTo(6.8f, 2f, 8.8f, 2f)
                        lineTo(15.2f, 2f); quadraticTo(17.2f, 2f, 17.2f, 4f)
                        lineTo(17.2f, 18f); quadraticTo(17.2f, 20f, 15.2f, 20f); lineTo(13.5f, 20f)
                    }, ink, style = stroke)
                    apps(9.55f, 4.8f, 8)
                    rotate(45f, Offset(8f, 18f)) {
                        drawRoundRect(ink, Offset(5f, 12.5f), Size(6f, 4.5f), CornerRadius(.6f))
                        line(4.5f, 18.5f, 11.5f, 18.5f)
                        line(8f, 18.5f, 8f, 20f)
                        drawCircle(ink, 1.45f, Offset(8f, 21.3f), style = stroke)
                    }
                }
                Glyph.WALLPAPER -> repeat(4) {
                    // Use the 24-unit drawing space, since the default pivot is in physical pixels.
                    rotate(it * 45f, pivot = Offset(12f, 12f)) {
                        drawRoundRect(ink, Offset(9f, 1.75f), Size(6f, 20.5f), CornerRadius(3f), style = Stroke(1.2f))
                    }
                }
                Glyph.PAGES -> {
                    drawRoundRect(ink, Offset(4.5f, 1.5f), Size(9.5f, 16f), CornerRadius(1.5f), style = stroke)
                    apps(6.8f, 4.4f, 8)
                    apps(6.8f, 14.5f, 3)
                    drawPath(Path().apply {
                        moveTo(16.5f, 6.5f); lineTo(18f, 6.5f); quadraticTo(19.5f, 6.5f, 19.5f, 8f)
                        lineTo(19.5f, 21f); quadraticTo(19.5f, 22.5f, 18f, 22.5f)
                        lineTo(11.5f, 22.5f); quadraticTo(10f, 22.5f, 10f, 21f)
                    }, ink, style = stroke)
                }
            }
        }
    }
}
