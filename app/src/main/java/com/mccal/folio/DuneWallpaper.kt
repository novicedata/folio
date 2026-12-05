package com.mccal.folio

import kotlinx.coroutines.flow.conflate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Home's background: the kept copy of Android's wallpaper (see [SystemWallpaperCopyKeeper]). Folio has no
 * background picture of its own any more: while a copy is kept, this draws it; while none is kept, Android's
 * wallpaper itself shows through Home's window and LauncherScreen composes this only for the window that
 * cannot show it, where the flat surface below is the guard against a smeared frame (#12, #35).
 *
 * Pass [scrim] to darken the top and bottom for the text above (the Home scrim setting): it is drawn into the
 * same cached layer as the background, so it costs nothing per frame.
 *
 * **There is no drift here any more.** A picture cannot be drawn at any width the way a scene drawn in code
 * could: the extra width had to come out of the picture's own pixels, and on the Fold8's inner screen that
 * scaled the picture up by 1.60x and showed less than a third of it. Android's own wallpaper still drifts,
 * because the system moves that one and can size it accordingly. See [SystemWallpaperParallax].
 */
@Composable
internal fun DuneWallpaper(modifier: Modifier = Modifier) {
    val palette = LocalDuoPalette.current
    val context = LocalContext.current.applicationContext
    // The copy of Android's wallpaper is the only material: a copy arriving, or a wallpaper change replacing
    // it, fades in through the machinery below.
    val revision = SystemWallpaperCache.revision.intValue
    // Each of the fold's screens draws its own copy of the wallpaper (see WallpaperDisplay).
    val display = wallpaperDisplayFor(LocalConfiguration.current)
    val initial = remember(revision, display) {
        SystemWallpaperCache.bitmapFor(display)
    }
    val photo = produceState(initialValue = initial, key1 = context, key2 = revision, key3 = display) {
        value = withContext(Dispatchers.IO) { loadSystemWallpaperCopy(context, display) }
    }.value
    // A new picture arriving after this one was first drawn fades in over the old one (iOS does the same when the wallpaper is set).
    // The first picture of a cold start, found while the screen is already up, just appears: nothing was there to fade from.
    // A fold is neither of those: it hands over to the other screen's standing picture, which must simply be
    // there, and a re-read of the same kept file is the same picture again — so the fade is only for a picture
    // whose content changed on the screen already showing it. Until this was keyed on the file rather than the
    // bitmap instance, every fold faded (and sprang) between the two screens' pictures (found on device, 2026-12-01).
    val reduceMotion = LocalReduceMotion.current
    val firstRevision = remember { revision }
    var settled by remember { mutableStateOf(photo) }
    var settledDisplay by remember { mutableStateOf(display) }
    var settledIdentity by remember { mutableStateOf(SystemWallpaperCache.identityFor(display)) }
    val identity = SystemWallpaperCache.identityFor(display)
    // A picture still fading in when the next one arrives stays under it at the strength it had reached, so a second change continues
    // from what is on screen instead of dropping back to the last settled picture. Plain fields: the fade's own value redraws the layer.
    val layers = remember { BackgroundLayers<android.graphics.Bitmap>() }
    // Made anew for each picture, so the first frame of a change already has the new one at zero and never flashes it at full.
    val fade = remember(photo) {
        val newContent = settledDisplay == display && settledIdentity != identity
        val fades = backgroundFades(revision != firstRevision, reduceMotion, newContent)
        layers.change(photo, fades)
        Animatable(if (fades) 0f else 1f).also { layers.fade = it }
    }
    LaunchedEffect(fade) {
        if (fade.value < 1f) fade.animateTo(1f, FolioMotion.spring(FolioMotion.Glide))
        settled = photo
        settledDisplay = display
        settledIdentity = identity
        layers.under.clear()
    }
    // Drawn once into its own layer and reused: the background never redraws itself, but during a swipe everything
    // above it does, so it was redrawn every frame (a gradient, three dunes and 29 strokes, full screen) and the GPU
    // missed frames. A cached layer is one texture copy a frame instead.
    Canvas(Modifier.fillMaxSize().then(modifier)
        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
        // Read here, in the draw phase, so the fade redraws this layer and nothing else (DYN-16).
        val progress = fade.value.coerceIn(0f, 1f)
        // The copy is placed where Android places its wallpaper: cover, centred vertically, and across the
        // spare width at the parallax position (drawPhoneWallpaper's formula, through drawLauncherBackground's
        // fraction). The layers under a fade share the incoming picture's placement for the fade's length.
        val horizontalFraction = WallpaperPlacement.fraction
        if (progress < 1f) {
            drawLauncherBackground(settled?.takeUnless { it.isRecycled }?.asImageBitmap(), palette.dark, horizontalFraction = horizontalFraction)
            layers.under.forEach { (bitmap, strength) -> if (!bitmap.isRecycled) drawLauncherBackground(bitmap.asImageBitmap(), palette.dark, alpha = strength, horizontalFraction = horizontalFraction) }
        }
        drawLauncherBackground(photo?.asImageBitmap(), palette.dark, alpha = progress, horizontalFraction = horizontalFraction)
    }
}

/** A new background fades in over the old one only when it arrives after the screen was up, motion is on, and it really is a different picture. */
internal fun backgroundFades(arrivedLate: Boolean, reduceMotion: Boolean, changed: Boolean) = arrivedLate && !reduceMotion && changed

/**
 * The pictures a change leaves under the new one: each earlier picture that was still fading in, with how visible it had got, lowest first.
 * Drawn in order they are exactly what was on screen when the change came, so the next fade starts from it (DYN-9, nothing jumps).
 */
internal class BackgroundLayers<T : Any> {
    val under = mutableListOf<Pair<T, Float>>()
    private var top: T? = null
    var fade: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>? = null

    /** [next] is arriving; [fades] says whether it fades in (otherwise it simply replaces everything). */
    fun change(next: T?, fades: Boolean) {
        val shown = top
        val reached = fade?.value ?: 1f
        if (!fades) under.clear() else if (shown != null && reached < 1f) under += shown to reached
        top = next
    }
}

/** The flat surface drawn when there is no picture at all, in dark and in light appearance. */
internal val FLAT_BACKGROUND_DARK = Color(0xFF0B0B0C)
internal val FLAT_BACKGROUND_LIGHT = Color(0xFFE9E9EC)

internal fun DrawScope.drawLauncherBackground(photo: ImageBitmap?, dark: Boolean = false, alpha: Float = 1f, horizontalFraction: Float = .5f) {
    if (photo == null || photo.width <= 0 || photo.height <= 0) {
        // No picture. A flat surface rather than a scene: DES-2a says Folio does not draw backgrounds, and
        // this is the absence of one. It still has to be opaque, because a see-through window with nothing
        // behind it keeps showing the frame before (#12, #35).
        drawRect(if (dark) FLAT_BACKGROUND_DARK else FLAT_BACKGROUND_LIGHT, alpha = alpha)
        return
    }
    val destinationWidth = size.width.toInt().coerceAtLeast(1)
    val destinationHeight = size.height.toInt().coerceAtLeast(1)
    val sourceAspect = photo.width.toFloat() / photo.height
    val destinationAspect = destinationWidth.toFloat() / destinationHeight
    val sourceWidth: Int
    val sourceHeight: Int
    if (sourceAspect > destinationAspect) {
        sourceHeight = photo.height
        sourceWidth = (sourceHeight * destinationAspect).toInt().coerceIn(1, photo.width)
    } else {
        sourceWidth = photo.width
        sourceHeight = (sourceWidth / destinationAspect).toInt().coerceIn(1, photo.height)
    }
    drawImage(
        image = photo,
        // Across the spare width the crop sits at horizontalFraction of the way over (the middle by default,
        // which is the centred crop this has always been); down it is always centred.
        srcOffset = IntOffset(((photo.width - sourceWidth) * horizontalFraction.coerceIn(0f, 1f)).toInt(), (photo.height - sourceHeight) / 2),
        srcSize = IntSize(sourceWidth, sourceHeight),
        dstSize = IntSize(destinationWidth, destinationHeight),
        alpha = alpha,
    )
}

/**
 * With Android's wallpaper behind Home, tell the wallpaper which page is showing so it can shift a little
 * as pages change (the parallax iPhone and most launchers have). Draws nothing.
 *
 * **Why a still picture is moved less than the pages it follows.** A live wallpaper draws itself as wide as it
 * likes, so it can afford the full travel. A still one is a fixed image the system has cropped to the screen, and
 * there is no spare width to slide: asking for the whole travel across two pages slides it twice as far as the
 * picture can go, which the system absorbs by squashing the movement into whatever margin it happens to have.
 * AOSP's answer, in `WallpaperOffsetInterpolator`, is [MIN_PARALLAX_SPAN]: spread a still wallpaper's parallax over
 * at least four pages however few there really are, and use the true count only when the wallpaper is live. Folio
 * asked for the true count either way, so on a two page Home it moved Android's wallpaper twice as far as Android's
 * own launcher would.
 */
@Composable
internal fun SystemWallpaperParallax(pager: androidx.compose.foundation.pager.PagerState) {
    val view = androidx.compose.ui.platform.LocalView.current
    val manager = androidx.compose.runtime.remember(view) { android.app.WallpaperManager.getInstance(view.context) }
    androidx.compose.runtime.LaunchedEffect(pager, view) {
        // getWallpaperInfo() is a binder call, so it is read once here rather than on every page of every swipe.
        // A wallpaper swapped while Home is open keeps the old span until Home is next composed, which costs a
        // slightly wrong drift and nothing else.
        val live = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { manager.wallpaperInfo }.getOrNull() != null
        }
        // The offset call is a binder round-trip: keep it off the UI thread and drop stale positions.
        androidx.compose.runtime.snapshotFlow { pager.currentPage + pager.currentPageOffsetFraction to pager.pageCount }
            .conflate()
            .collect { (position, count) ->
                val token = view.windowToken ?: return@collect
                val pages = if (live) count else maxOf(MIN_PARALLAX_SPAN, count)
                val steps = (pages - 1).coerceAtLeast(1)
                // The fold's copy of the wallpaper (PhoneWallpaperCopy.kt) sits where this puts Android's.
                WallpaperPlacement.fraction = (position / steps).coerceIn(0f, 1f)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    runCatching {
                        // yStep is 1f, not 0f: a wallpaper that works out its vertical pixel offset from the step
                        // divides by it, and Folio was handing it a zero to divide by while still asking for the
                        // middle of the vertical range below. AOSP passes 1f here for the same pair of values.
                        manager.setWallpaperOffsetSteps(1f / steps, 1f)
                        manager.setWallpaperOffsets(token, (position / steps).coerceIn(0f, 1f), .5f)
                    }
                }
            }
    }
}

/**
 * The fewest pages a still wallpaper's parallax is spread over, matching `MIN_PARALLAX_PAGE_SPAN` in AOSP's
 * `WallpaperOffsetInterpolator`. See [SystemWallpaperParallax] for why a still picture gets less travel.
 */
private const val MIN_PARALLAX_SPAN = 4

/**
 * The activity behind a context. Compose inside a sheet or dialog hands out a wrapper rather than the activity, so
 * `context as? Activity` there is null and whatever it guarded silently never happens.
 */
internal tailrec fun android.content.Context.asActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.asActivity()
    else -> null
}

/**
 * Covers the window so Android's wallpaper no longer shows through it: a kept copy of that wallpaper has
 * arrived (SystemWallpaperCopy.kt) and Home draws the copy itself, so the original showing through as well
 * would double the picture. An opaque background over the window hides the wallpaper where it stands, with
 * no restart. Nothing in a process turns this back: a copy in hand is never let go of, so the flag cannot
 * flap. If a copy is ever not kept at a later start, the theme choice brings the original back then
 * (MainActivity reads [wallpaperCopyKept]).
 */
internal fun android.app.Activity.hideWallpaperForCopy() {
    val background = obtainStyledAttributes(R.style.Theme_Duo, intArrayOf(android.R.attr.windowBackground)).let { it.getDrawable(0).also { _ -> it.recycle() } }
    window.setBackgroundDrawable(background)
    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
}

/**
 * Whether this window actually shows Android's wallpaper behind it.
 */
internal val android.app.Activity.showsWallpaper: Boolean
    get() = window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER != 0

/**
 * Whether Android's wallpaper itself is what shows behind Folio's windows: no copy of it is kept, so Folio
 * draws no background of its own and the original shows through. Asked before Home composes (MainActivity's
 * theme choice, the Discover windows), so it reads the copy's standing, disk included, through
 * [wallpaperCopyKept].
 */
internal fun usesSystemWallpaper(context: android.content.Context): Boolean = !wallpaperCopyKept(context)
