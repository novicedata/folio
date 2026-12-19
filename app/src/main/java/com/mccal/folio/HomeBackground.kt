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

// The frost is left-widget-page-only since 27.b.8.11.78: 27.b.8.11.77
// struck the background frost entire (both sides) and left the Library's
// plates to blur alone, but the owner corrected it — the left widget page
// keeps its background blur as before, and only the right Library page
// stays sharp with panel-only blur. The frost below is the quarter-scale
// blur of Experiment B (27.b.8.11.76) restored, gated here in this file to
// the left side (see the todayBlurShown note): the Library side never
// composes it, so its recorded ground stays the sharp wallpaper and the
// plates blur their own sample. The gate reads the pager's own place
// against its own page count — the Library is always the last page, so
// `right > 0` exactly when `position > pageCount - 2`, and where the gate
// passes the shared alpha is the left turn alone. The brightness slider
// works again for the left frost; the divisor slider stays inactive (the
// frost is a fixed quarter scale, not the divisor's low-res). The frost's
// history — the low-res divisors (16 too sharp, 64 soft but greyish, 48
// the compromise), the full-res 17dp blur of A, the quarter-scale blur of
// B — stands at the baked constants' own notes and the changelog.

// The widget page frost's low-res divisor lives in GlassLab (27.b.8.11.73):
// the recipe's todayFrostDivisor, the lab's word while the lab is on, its baked
// 48 otherwise — the history of the struck values (16 too sharp, 64 soft but
// greyish, 48 the compromise) stands at the baked constant's own note.
// Experiment B (27.b.8.11.76) blurs a quarter-scale copy instead (17dp/4 on
// the small layer, scaled back up), so the divisor slider stays temporarily
// inactive: the lab keeps the preference and the UI, but nothing in this file
// reads it until a rendering path is selected after the device measurement.
// Experiment A (27.b.8.11.75) restored the full-res 17dp blur copy and regressed
// on device (cover scroll stutter + heat), which is what B is testing past.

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
    /** The widget page's frost (27.b.8.11.14): the alpha the wallpaper's blurred copy stands
     *  at, read in the draw phase — the share of the turn toward the widget page, struck by
     *  the caller, which keeps it at nothing wherever the page does not stand as a page of
     *  the folded pager (unfolded above all, where the page stands in the spread beside
     *  Home and the ground stays sharp). Null on a runtime without render effects.
     *  The caller reads both ends (left widget page and far-right Library page,
     *  27.b.8.11.64), but this file gates the frost to the left side only since
     *  27.b.8.11.78 (see todayBlurShown): the Library side stays sharp. */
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
        // The widget page's frost (27.b.8.11.14) stands inside the recorded layer since
        // 27.b.8.11.16 — see its note below — so the wallpaper layer is struck once here,
        // in the one shape both stands of it share, and the library's live blur wraps the
        // whole of it where it runs.
        val wallpaperLayer: @Composable () -> Unit = {
            Box(Modifier.layerBackdrop(wallpaperBackdrop)) {
                DuneWallpaper(Modifier.foldMotionWallpaper())
                // The widget page's frost (27.b.8.11.14): a second copy of the wallpaper
                // over the sharp one, blurred at the folder panel's struck radius
                // (FOLDER_PANEL_BLUR_DP — the owner's word: the page's frost at the
                // folder's own strength) and faded in by the turn toward the page, the
                // Duo's Today View ground. Experiment B (27.b.8.11.76) blurs a
                // quarter-scale copy: the wallpaper laid out at 1/4 of each dimension
                // (1/16 of the pixels), blurred at 17dp/4 on that small layer, then
                // scaled back up 4x around the top-left corner — the blur's smooth
                // spread without the full-res blur's cost. Experiment A (27.b.8.11.75)
                // restored the full-res 17dp blur and regressed on device (cover
                // first-entry scroll stutter + heat after a few scrolls), so B is the
                // test of whether the blur can be cheap and smooth at once; the
                // low-res copy (27.b.8.11.70–.74) read as blocks on device at every
                // divisor, even 4 — a box filter spreads as squares, never like a
                // Gaussian — so the blur itself, not the downscale, has to do the
                // spreading. The copy is a still picture, so its blurred layer is
                // struck once — when the layer is first drawn as the turn begins,
                // and again only when the wallpaper or the window's size changes —
                // and the fade is a draw-phase read of the pager's place: no frame
                // of the turn, and no frame of the column's scroll over it, strikes
                // the blur again; a frame pays only the compositing of a struck
                // layer. It is composed only while the pager stands in the page's
                // segment at all, so Home at rest carries none of it.
                // 27.b.8.11.16: the copy stands inside the recorded wallpaper layer now,
                // not outside it. Outside, the ground the glass samples stayed sharp, so
                // on the folded widget page the whole screen frosted except the ground
                // under the Side Bar — the rail's own strip of wallpaper read clear
                // through its glass while everything around it stood frosted (the owner's
                // word). Recorded with the layer, the frost is the ground the rail, the
                // dock and the folder's tiles all sample, at the fade the page itself
                // shows; the library's blur above keeps its own stand outside, untouched,
                // and where the frost is not composed — Home at rest above all — the
                // recording is the sharp wallpaper exactly as it was, so no glass on Home
                // reads anything new. A folder opened as a turn toward Home runs out
                // samples the fading frost for the turn's own length and no longer: the
                // fade is the turn's, and it is gone by the rest the folder opens into.
                // 27.b.8.11.78: the frost is left-widget-page-only. The shared alpha
                // is maxOf(left, right), so it rises toward the Library too — the
                // gate below is what keeps the Library side sharp. The Library is
                // always the last page (pageCount - 1), so `right > 0` exactly when
                // `position > pageCount - 2`; where the gate passes, `right` is 0
                // and the alpha is the left turn alone, so the existing fade is
                // correct as-is. Where it fails — turning toward or standing on
                // the Library — the frost is not composed at all and the recorded
                // ground stays sharp, and the Library's plates blur their own
                // sample (LibraryPage's libraryGlassPlate, 27.b.8.11.77).
                if (todayBlurAlpha != null) {
                    val todayBlurShown by remember(nativePager, todayBlurAlpha) {
                        derivedStateOf {
                            val position = nativePager.currentPage + nativePager.currentPageOffsetFraction
                            todayBlurAlpha() > 0f && position <= nativePager.pageCount - 2
                        }
                    }
                    if (todayBlurShown) Box(
                        Modifier
                            .fillMaxSize()
                            .foldMotionWallpaper()
                            .graphicsLayer { alpha = todayBlurAlpha() }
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
