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
    /** The library entry's frost (27.b.8.11.58): the alpha the wallpaper's blurred copy stands
     *  at, read in the draw phase — the share of the entry's travel, struck by the caller,
     *  which keeps it at nothing wherever the pager is not travelling into the library's
     *  page. The copy is a still picture, so its blurred layer is struck once — when the
     *  layer is first drawn as the travel begins, and again only when the wallpaper or the
     *  window's size changes — and the fade is the travel's own share: no frame of the
     *  travel strikes the blur again. The four home layers' live blur is gone with it.
     *  Null on a runtime without render effects. */
    libraryEntryBlurAlpha: (() -> Float)? = null,
    /** The entry frost's fixed radius in pixels (27.b.8.11.58): the live blur's settled
     *  13.5 dp, struck by the caller from the panel blur, read once where the copy is
     *  composed. */
    libraryEntryBlurRadiusPx: Float = 0f,
    /** The widget page's frost (27.b.8.11.14): the alpha the wallpaper's blurred copy stands
     *  at, read in the draw phase — the share of the turn toward the widget page, struck by
     *  the caller, which keeps it at nothing wherever the page does not stand as a page of
     *  the folded pager (unfolded above all, where the page stands in the spread beside
     *  Home and the ground stays sharp). Null on a runtime without render effects. */
    todayBlurAlpha: (() -> Float)? = null
): HomeBackdrops {
    // Android's wallpaper is the background: drawn from Folio's kept copy of it, or showing through the
    // window itself. A see-through window with nothing behind it shows every earlier frame (#12, #35), so
    // the worst case is a plain surface, never a smear. Only the original drifts, and the system is what
    // moves it (DYN-11: Reduce Motion leaves it still); the copy is a picture with no spare width to slide,
    // so it stays where it is.
    val backgroundMoves = !LocalReduceMotion.current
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
            // The wallpaper's recorded layer (27.b.8.11.54, diagnostic): the switch stands
            // off in this build so the trace can say whether that layer is the full-window
            // texture uploaded once a frame through a library scroll; flip it on to record
            // the layer again. The glass that samples the home backdrop loses the wallpaper
            // from its field while the switch is off, and the library still scrolls.
            Box(if (GlassLab.wallpaperLayer) Modifier.layerBackdrop(wallpaperBackdrop) else Modifier) {
                DuneWallpaper(Modifier.foldMotionWallpaper())
                // The widget page's frost (27.b.8.11.14): a second copy of the wallpaper
                // over the sharp one, blurred at the folder panel's struck radius
                // (FOLDER_PANEL_BLUR_DP — the owner's word: the page's frost at the
                // folder's own strength) and faded in by the turn toward the page, the
                // Duo's Today View ground. The copy is a still picture, so its blurred
                // layer is struck once — when the layer is first drawn as the turn
                // begins, and again only when the wallpaper or the window's size changes
                // — and the fade is a draw-phase read of the pager's place: no frame of
                // the turn, and no frame of the column's scroll over it, strikes the blur
                // again; a frame pays only the compositing of a struck layer. It is
                // composed only while the pager stands in the page's segment at all, so
                // Home at rest carries none of it.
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
                if (todayBlurAlpha != null) {
                    val todayBlurRadiusPx = with(LocalDensity.current) { FOLDER_PANEL_BLUR_DP.dp.toPx() }
                    val todayBlurShown by remember(nativePager, todayBlurAlpha) {
                        derivedStateOf { todayBlurAlpha() > 0f }
                    }
                    if (todayBlurShown) Box(Modifier.graphicsLayer {
                        alpha = todayBlurAlpha()
                        renderEffect = BlurEffect(todayBlurRadiusPx, todayBlurRadiusPx, TileMode.Clamp)
                    }) { DuneWallpaper(Modifier.foldMotionWallpaper()) }
                }
                // The library entry's frost (27.b.8.11.58): the same still-copy shape as the
                // widget page's frost above — a second copy of the wallpaper, blurred once at
                // the live blur's settled radius and faded in by the entry's own travel — in
                // place of the four home layers' live blur, which re-blurred itself on every
                // frame of the travel because the home it blurred kept moving. The copy is a
                // still picture, so its blurred layer is struck once and the travel pays only
                // the compositing of the struck layer, exactly as the widget page's does.
                // The pages, the dock and the strip stand sharp over it as they ride out,
                // the way the widget page's pages stand sharp over its frost; the plate's
                // own alpha ramp still covers the window as the entry lands.
                if (libraryEntryBlurAlpha != null && libraryEntryBlurRadiusPx > .5f) {
                    // The key is the pager alone (27.b.8.11.59): the alpha lambda is a fresh
                    // instance on every recomposition of the caller, so keying on it recreated
                    // this derived state on every frame of the travel — the very cost this
                    // frost exists to take out. The lambda reads only the pager's own state
                    // and the lab switch, both tracked by the derived state itself, so the
                    // first instance stays correct for the travel.
                    val entryBlurShown by remember(nativePager) {
                        derivedStateOf { libraryEntryBlurAlpha() > 0f }
                    }
                    if (entryBlurShown) Box(Modifier.graphicsLayer {
                        alpha = libraryEntryBlurAlpha()
                        renderEffect = BlurEffect(libraryEntryBlurRadiusPx, libraryEntryBlurRadiusPx, TileMode.Clamp)
                    }) { DuneWallpaper(Modifier.foldMotionWallpaper()) }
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
