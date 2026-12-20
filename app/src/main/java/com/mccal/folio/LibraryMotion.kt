package com.mccal.folio

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.kyant.backdrop.isRenderEffectSupported

internal fun PagerState.libraryTravel() = PagerFeel.guardedEntryProgress(
    currentPage + currentPageOffsetFraction, lastHomePage = pageCount - 2)

/**
 * Only the side dock and the neighbouring Home pane go soft. Keep their original
 * placement, hit testing and gesture owners. The shared wallpaper stays sharp.
 * Record once at the original measure, then filter a quarter-size replay. No
 * readback, animated kernel, or full-window render target.
 */
@Composable
internal fun Modifier.libraryDefocus(pager: PagerState): Modifier {
    val entering by remember(pager) { derivedStateOf { pager.libraryTravel() > 0f } }
    if (!entering || !isRenderEffectSupported() || SafeMode.active) return this
    val source = rememberGraphicsLayer()
    val small = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { 9.dp.toPx() / 4f }
    val steps = remember(radius) {
        List(4) { i ->
            val r = radius * (i + 1) / 4f
            BlurEffect(r, r, TileMode.Decal)
        }
    }
    return drawWithContent {
        val travel = pager.libraryTravel()
        if (travel < .08f || size.width < 1f || size.height < 1f) {
            drawContent()
            return@drawWithContent
        }
        source.record { this@drawWithContent.drawContent() }
        val quarter = IntSize((size.width.toInt() + 3) / 4, (size.height.toInt() + 3) / 4)
        small.renderEffect = steps[(travel * 5f).roundToInt().coerceIn(0, steps.lastIndex)]
        small.record(this, layoutDirection, quarter) {
            scale(.25f, pivot = Offset.Zero) { drawLayer(source) }
        }
        scale(4f, pivot = Offset.Zero) { drawLayer(small) }
    }
}
