package com.mccal.folio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** The recorded layers Home's glass samples, made by [HomeBackground]: the wallpaper's own layer, the pager's,
 *  and the two combined. The rail, the dock and the library read the combined one; the pager writes its own. */
internal class HomeBackdrops(
    val wallpaper: LayerBackdrop,
    val pager: LayerBackdrop,
    val home: Backdrop
)

// The caller suppresses Today View's fade on expanded layouts. Library travel
// still applies there, with the same landing guard as the dock and Home pane.
internal fun wallpaperFrostAlpha(position: Float, lastHomePage: Int, todayAlpha: Float): Float =
    if (position > lastHomePage) PagerFeel.guardedEntryProgress(position, lastHomePage)
    else todayAlpha

// Home's background, cut out of LauncherScreen's one large composition (section split S2): the kept copy of
// Android's wallpaper (or the window showing through), its dim, and a removed icon's copy playing out. It makes
// the backdrops the rest of Home samples and hands them back; what it draws and when is unchanged.
@Composable
internal fun HomeBackground(
    copyInHand: Boolean,
    showsWallpaper: Boolean,
    nativePager: PagerState,
    dim: Float,
    removedIcons: RemovedIcons,
    /** Caller fade for Today View. Null on a runtime without render effects. */
    todayBlurAlpha: (() -> Float)? = null
): HomeBackdrops {
    // Android's wallpaper is the background: drawn from Folio's kept copy of it, or showing through the
    // window itself. A see-through window with nothing behind it shows every earlier frame (#12, #35), so
    // the worst case is a plain surface, never a smear. Only the original drifts, and the system is what
    // moves it (DYN-11: Reduce Motion leaves it still); the copy is a picture with no spare width to slide,
    // so it stays where it is.
    val backgroundMoves = !LocalReduceMotion.current
    // The widget page frost's brightness (27.b.8.11.74): read off the recipe,
    // so the lab's slider recomposes this with the new share — the lab's word
    // while the lab is on, its baked measure otherwise. The low-res divisor
    // (27.b.8.11.73) is not read here in Experiment B (27.b.8.11.76) either:
    // the frost is a fixed quarter-scale blur, not the divisor's low-res, so
    // the divisor slider stays temporarily inactive and the preference stands
    // untouched in GlassLab. The brightness slider works again since
    // 27.b.8.11.78 (it stood inactive in .77, when the frost was gone).
    val recipe = rememberGlassRecipe()
    val frostBrightness = recipe.todayFrostBrightness
    // Floating-rail patch, step 5: the live backdrop the Side Bar's glass samples. The wallpaper and the
    // pager are recorded into separate layers and combined; the rail and the dock are never recorded, so
    // the glass cannot feed back on itself (MainActivity's homeLayer records the whole screen, rail
    // included, and would). Only when Android's wallpaper itself shows through is there nothing of Folio's
    // to record, and the pager's layer carries the backdrop on its own; a kept copy of that wallpaper is
    // Folio's to draw, so it is recorded like any background of Folio's, which is what lets the glass bend it.
    // TEMPORARY (27.b.8.7.35): each layer's onDraw counts its recordings for the FolioRec
    // lines (see FolioRec.kt) — the hooks are the library's default onDraw plus the count.
    val wallpaperBackdrop = rememberLayerBackdrop(onDraw = FolioRecWallpaperOnDraw)
    val pagerBackdrop = rememberLayerBackdrop(onDraw = FolioRecPagerOnDraw)
    val homeBackdrop = rememberCombinedBackdrop(wallpaperBackdrop, pagerBackdrop)
    // Keeps the copy of Android's wallpaper (SystemWallpaperCopy.kt) current, so the layer above can hold the
    // wallpaper itself and not only the pages over it. Draws nothing.
    SystemWallpaperCopyKeeper()
    if (copyInHand || !showsWallpaper) {
        // The blur samples clamped, not decal (27.b.8.7.7, rim spec 10.2): this layer is exactly the
        // window's size, so a decal kernel starved within a radius of every edge, its alpha fell, and
        // the live wallpaper behind the window — framed differently, so a different colour — mixed in
        // as a dark, cool band some 17–25 dp wide. Clamping repeats the edge pixel instead, and the
        // frost reaches the window's edge uniform, the way the Duo's does. The part-window layers
        // (the page strip, the dock) keep their decal: their edge fade is inside their own design.
        // Record the fade with the wallpaper so glass also samples the blurred background.
        val wallpaperLayer: @Composable () -> Unit = {
            Box(Modifier.layerBackdrop(wallpaperBackdrop)) {
                DuneWallpaper(Modifier.foldMotionWallpaper())
                // Share one quarter-scale blur between Today View and App Library.
                // Only crossing the visibility threshold changes composition. Read the
                // continuous swipe progress on the layer and keep the blur radius fixed.
                if (todayBlurAlpha != null) {
                    val frostAlpha = remember(nativePager, todayBlurAlpha) {
                        {
                            wallpaperFrostAlpha(
                                nativePager.currentPage + nativePager.currentPageOffsetFraction,
                                nativePager.pageCount - 2,
                                todayBlurAlpha()
                            )
                        }
                    }
                    val frostShown by remember(frostAlpha) { derivedStateOf { frostAlpha() > 0f } }
                    if (frostShown) Box(
                        Modifier
                            .fillMaxSize()
                            .foldMotionWallpaper()
                            .graphicsLayer { alpha = frostAlpha() }
                    ) {
                        // The quarter-scale blur frost (Experiment B, 27.b.8.11.76):
                        // the wallpaper laid out at 1/4 of each dimension and the
                        // blur applied on that small layer — 17dp/4, the folder
                        // panel's radius scaled to the small layer's own pixels —
                        // then scaled back up 4x around the top-left corner by a
                        // separate outer graphicsLayer, the same layout-and-scale
                        // shape the low-res frost used (27.b.8.11.70–.74). The
                        // small layer is 1/16 of the pixels, so the blur's sampling
                        // is struck there, not over the full window; the upscale is
                        // a bilinear stretch of an already-blurred picture, so it
                        // carries the blur's smooth spread instead of the low-res's
                        // squares. The effect is remembered on its radius, so it is
                        // struck once per density, and it is not animated. The fold
                        // motion rides the outer box, at full scale, so the frost
                        // keeps the sharp copy's place.
                        val radiusPx = with(LocalDensity.current) { FOLDER_PANEL_BLUR_DP.dp.toPx() / 4f }
                        val frostEffect = remember(radiusPx) {
                            BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
                        }
                        Box(
                            Modifier
                                .fillMaxSize(1f / 4f)
                                .graphicsLayer {
                                    scaleX = 4f
                                    scaleY = 4f
                                    transformOrigin = TransformOrigin(0f, 0f)
                                }
                        ) {
                            Box(
                                Modifier.fillMaxSize().graphicsLayer {
                                    renderEffect = frostEffect
                                }
                            ) { DuneWallpaper() }
                        }
                        // The frost's brightness (27.b.8.11.74): a flat white veil
                        // over the blurred copy, so the frost stands as bright as
                        // the folder panel's ground. A solid colour only, never a
                        // blur — one flat draw, no texture read — and it rides
                        // inside the frost's own Box, so it fades with the turn
                        // and is recorded into the layer the glass samples.
                        // Drawn only above none: at 0 the frost stands exactly
                        // as the blur leaves it.
                        if (frostBrightness > 0f) Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = frostBrightness))
                        )
                    }
                }
            }
        }
        wallpaperLayer()
    }
    else {
        if (backgroundMoves) SystemWallpaperParallax(nativePager)
    }
    if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    // Behind the grid: a removed icon's copy plays out in the cell that was just emptied.
    RemovedIconsHost(removedIcons)
    return HomeBackdrops(wallpaperBackdrop, pagerBackdrop, homeBackdrop)
}
