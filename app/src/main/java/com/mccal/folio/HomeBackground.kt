package com.mccal.folio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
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
    /** The library's live blur (27.b.8.6.5 unfolded; every posture 27.b.8.6.6): the blur radius in pixels the wallpaper
     *  copy draws itself at, read in the draw phase, or null where the recorded ground still
     *  covers the whole window. The layer stands outside the recorded layer, so the recording
     *  the glass samples stays sharp — only the copy on screen blurs, and only while the
     *  library's entry is travelling. */
    liveBlurRadius: (() -> Float)? = null
): HomeBackdrops {
    // Android's wallpaper is the background: drawn from Folio's kept copy of it, or showing through the
    // window itself. A see-through window with nothing behind it shows every earlier frame (#12, #35), so
    // the worst case is a plain surface, never a smear. Only the original drifts, and the system is what
    // moves it (DYN-11: Reduce Motion leaves it still); the copy is a picture with no spare width to slide,
    // so it stays where it is.
    val reduceMotion = LocalReduceMotion.current
    val backgroundMoves = !reduceMotion
    // The launch growth (27.b.8.7.70): while an app opens, Folio's own copy of the wallpaper
    // grows toward the window as Home steps back — the recipe's 1.3 against Home's .85. The
    // growth is struck on the copy itself, inside the recorded layer, so what the rail, the
    // dock and the library refract is the same grown ground the eye sees. The system's own
    // wallpaper showing through the window is not Folio's to grow, and under Reduce Motion,
    // or with the motion pass off, nothing here moves.
    val copyGrowth = if (FolioMotion.v2 && !reduceMotion) Modifier.graphicsLayer {
        val p = AppLaunchMotion.progress.value
        if (p > 0f) { val s = AppLaunchMotion.copyScale(p); scaleX = s; scaleY = s }
    } else Modifier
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
        if (liveBlurRadius != null) Box(Modifier.graphicsLayer {
            val radius = liveBlurRadius()
            renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Clamp) else null
        }) { Box(Modifier.layerBackdrop(wallpaperBackdrop)) { DuneWallpaper(Modifier.foldMotionWallpaper().then(copyGrowth)) } }
        else Box(Modifier.layerBackdrop(wallpaperBackdrop)) { DuneWallpaper(Modifier.foldMotionWallpaper().then(copyGrowth)) }
    }
    else {
        if (backgroundMoves) SystemWallpaperParallax(nativePager)
    }
    if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    // Behind the grid: a removed icon's copy plays out in the cell that was just emptied.
    RemovedIconsHost(removedIcons)
    return HomeBackdrops(wallpaperBackdrop, pagerBackdrop, homeBackdrop)
}
