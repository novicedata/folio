package com.novicedata.twin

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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.roundToInt
import com.kyant.backdrop.isRenderEffectSupported

internal fun PagerState.libraryTravel() = PagerFeel.guardedEntryProgress(
    currentPage + currentPageOffsetFraction, lastHomePage = pageCount - 2)

// Ignore the initial sliver as before. Observe the discrete step so continuous
// pager motion does not invalidate the same replay on every frame.
internal fun libraryBlurStep(travel: Float): Int =
    if (travel < .08f) -1 else (travel * 5f).roundToInt().coerceIn(0, 3)

/**
 * Soften the side dock and neighbouring Home pane without changing placement,
 * hit testing or gesture owners. HomeBackground handles wallpaper separately.
 * Record once at the original measure, then filter a quarter-size replay. No
 * readback, animated kernel, or full-window render target.
 */
@Composable
internal fun Modifier.libraryDefocus(pager: PagerState, padEdges: Boolean = false): Modifier {
    val step by remember(pager) { derivedStateOf { libraryBlurStep(pager.libraryTravel()) } }
    val entering by remember(pager) { derivedStateOf { step >= 0 } }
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
    // Allow the side dock's icon blur to fade into transparent pixels beyond
    // its bounds. Keep the much larger Home pane at its original buffer size.
    val pad = if (padEdges) ceil(radius * 3f).toInt() else 0
    return drawWithContent {
        val index = step
        if (index < 0 || size.width < 1f || size.height < 1f) {
            drawContent()
            return@drawWithContent
        }
        source.record { this@drawWithContent.drawContent() }
        val quarter = IntSize((size.width.toInt() + 3) / 4 + 2 * pad, (size.height.toInt() + 3) / 4 + 2 * pad)
        small.renderEffect = steps[index]
        small.record(this, layoutDirection, quarter) {
            translate(pad.toFloat(), pad.toFloat()) {
                scale(.25f, pivot = Offset.Zero) { drawLayer(source) }
            }
        }
        scale(4f, pivot = Offset.Zero) {
            translate(-pad.toFloat(), -pad.toFloat()) { drawLayer(small) }
        }
    }
}
