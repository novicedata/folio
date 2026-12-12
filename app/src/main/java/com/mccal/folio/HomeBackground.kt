package com.mccal.folio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

// Panel-only frost (27.b.8.11.77): the background frost is gone — the widget
// page's blurred copy, its fade and its white veil, Experiment A and B with
// them. The wallpaper stands sharp and only the Library's plates blur now
// (LibraryPage's libraryGlassPlate), so the blur's area is the plates, not
// the whole window. The device verdict on B was scroll fixed but heat after
// a few scrolls, and the frost was the full-screen cost; the owner approved
// the mockup (sharp ground, frosted plates, no refraction) and this build
// strikes it. GlassLab keeps the divisor and brightness preferences and
// their sliders, but nothing reads them now — both stand inactive until a
// rendering path needs them again. The frost's history — the low-res divisors
// (16 too sharp, 64 soft but greyish, 48 the compromise), the full-res 17dp
// blur of A, the quarter-scale blur of B — stands at the baked constants'
// own notes and the changelog.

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
    /** The widget page's frost alpha (27.b.8.11.14–.76, removed in 27.b.8.11.77):
     *  retained so the caller (LauncherScreen) keeps passing it — the parameter
     *  is read nowhere now. The frost it drove is gone: the wallpaper stands
     *  sharp and only the Library's plates blur (panel-only frost). Null on a
     *  runtime without render effects. */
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
        // Panel-only frost (27.b.8.11.77): the layer records the sharp wallpaper
        // and nothing else — the widget page's blurred copy (27.b.8.11.14–.76)
        // is gone, so the ground the glass samples is the sharp wallpaper
        // exactly as it was, and the Library's plates blur their own sample
        // (LibraryPage's libraryGlassPlate). The layer is struck once here, in
        // the one shape both stands of it share; the rail, the dock and the
        // folder's tiles sample the same sharp ground.
        val wallpaperLayer: @Composable () -> Unit = {
            Box(Modifier.layerBackdrop(wallpaperBackdrop)) {
                DuneWallpaper(Modifier.foldMotionWallpaper())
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
