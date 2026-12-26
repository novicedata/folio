package com.novicedata.twin

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * iOS-style legibility for things drawn straight on the wallpaper (labels, status, page dots, cards' text):
 * dark ink over light wallpapers, white ink over dark ones.
 */
@Immutable
internal data class HomeInk(val dark: Boolean, /** Chosen from the wallpaper (Automatic) rather than set by hand. */ val automatic: Boolean = false) {
    val primary get() = if (dark) TwinColors.SecondaryBackground else Color.White
    val secondary get() = primary.copy(alpha = if (dark) .65f else .75f)
    val faint get() = primary.copy(alpha = if (dark) .3f else .4f)
    /** Soft shadow for labels: dark under white text, light under dark text. */
    val labelShadow get() = if (dark) Shadow(Color.White.copy(alpha = .55f), Offset(0f, 2f), 30f)
        else Shadow(Color.Black.copy(alpha = .65f), Offset(0f, 2f), 30f)
    /** The folder labels' own tighter shadow (27.b.8.7.88): the label shadow above blurred
     *  thirty wide is a halo on the wallpaper, but on a panel's flat frost a long name's
     *  silhouette merges into one grey band standing behind the text — a highlight the eye
     *  reads, not a shadow. Inside a folder the shadow hugs the glyphs instead: the same
     *  colour at three fifths of its alpha, a point of offset and six of blur. Home's labels
     *  keep the wide shadow as they stood. */
    val folderLabelShadow: Shadow get() {
        val base = labelShadow
        return Shadow(base.color.copy(alpha = base.color.alpha * .6f), Offset(0f, 1f), 6f)
    }
}

internal val LocalHomeInk = staticCompositionLocalOf { HomeInk(dark = false) }

/** The WCAG contrast ratio between two luminances (0..1). */
internal fun contrastRatio(a: Float, b: Float) = (max(a, b) + .05f) / (min(a, b) + .05f)

/** "AUTO", "LIGHT" (white text) or "DARK" (dark text). */
internal fun homeInkFor(setting: String, wallpaperPrefersDarkText: Boolean) = HomeInk(when (setting) {
    "DARK" -> true
    "LIGHT" -> false
    else -> wallpaperPrefersDarkText
}, automatic = setting != "DARK" && setting != "LIGHT")

/**
 * The status rail's own ink choice (27.b.8.7.67), read by the rail alone: the rail stands on
 * its own strip of the wallpaper, so its owner can strike it black or white to match that
 * strip without turning every label on Home with it. Null stands for Automatic — the rail
 * then follows Home's ink as it always has. The battery's state colours are not the ink and
 * never follow this choice.
 */
internal val LocalRailInk = staticCompositionLocalOf<HomeInk?> { null }

/** "LIGHT" (white) or "DARK" (dark) stand as chosen; anything else is Automatic (null). */
internal fun railInkFor(setting: String): HomeInk? = when (setting) {
    "DARK" -> HomeInk(dark = true)
    "LIGHT" -> HomeInk(dark = false)
    else -> null
}

internal fun WallpaperColors?.prefersDarkText(): Boolean =
    this != null && colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0

/**
 * What Twin knows about the wallpaper behind Home, without reading its pixels. [fromAndroid] is true for the tone
 * [rememberWallpaperTone] reads, which is always Android's wallpaper now: the colors are then the ones Android
 * shares for it, and all null when it shares none.
 *
 * [palette] is the phone's theme colors (Android's system palette), kept only with Android's wallpaper and only for the
 * colors a person picks as the wallpaper's (tinted icons' "Wallpaper color" through [choiceColor]),
 * as their second source when Android shares no wallpaper colors (One UI on the Fold8 shares none). It stays out of
 * [primary]: the status rail and the glass read [primary] as the wallpaper's own color, which the palette is not.
 */
@Immutable
internal data class WallpaperTone(val prefersDarkText: Boolean = false, val primary: Int? = null, val secondary: Int? = null,
    val tertiary: Int? = null, val fromAndroid: Boolean = false, val palette: SystemPalette? = null)

internal val LocalWallpaperTone = staticCompositionLocalOf { WallpaperTone() }

/**
 * The tone of the flat surface Home draws when there is no picture ([FLAT_BACKGROUND_LIGHT], [FLAT_BACKGROUND_DARK]): dark ink on
 * the light one, white on the dark one. Automatic ink follows it, as it follows a picture's tone (27 Oct sweep, F03: white labels
 * on the near-white surface of a fresh install).
 */
internal fun flatBackgroundTone(darkAppearance: Boolean) = WallpaperTone(prefersDarkText = !darkAppearance)

internal fun WallpaperColors?.tone(fromAndroid: Boolean = false, palette: SystemPalette? = null) = WallpaperTone(prefersDarkText(),
    this?.primaryColor?.toArgb(), this?.secondaryColor?.toArgb(), this?.tertiaryColor?.toArgb(), fromAndroid, palette)

/**
 * The middle shade (500, tone 50) of the three accent ranges of Android's system palette (API 31+). Android, or One UI
 * when its Color palette is on, makes these from the wallpaper or from a color the user picked; an app can't always tell which.
 * The middle shade keeps each range's hue without the lightening or darkening of the light and dark theme roles.
 */
@Immutable
internal data class SystemPalette(val accent1: Int, val accent2: Int, val accent3: Int) {
    val colors get() = listOf(accent1, accent2, accent3)
}

internal fun systemPalette(context: android.content.Context): SystemPalette? = runCatching {
    SystemPalette(context.getColor(android.R.color.system_accent1_500), context.getColor(android.R.color.system_accent2_500),
        context.getColor(android.R.color.system_accent3_500))
}.getOrNull()

/** Where a "Wallpaper color" choice's colors come from, in the order they are tried. */
internal enum class WallpaperColorSource { ANDROID_COLORS, SYSTEM_PALETTE, NONE }

internal fun WallpaperTone.colorSource(): WallpaperColorSource = when {
    !fromAndroid -> WallpaperColorSource.NONE
    primary != null -> WallpaperColorSource.ANDROID_COLORS
    palette != null -> WallpaperColorSource.SYSTEM_PALETTE
    else -> WallpaperColorSource.NONE
}

/**
 * The color a "Wallpaper color" choice stands for, from the same sources in the same order as [colorSource]:
 * the wallpaper's own main color, else with Android's wallpaper the phone's theme color (the palette's
 * first accent), else null. Unlike [WallpaperTone.primary], which the status rail and the glass read as the wallpaper's
 * own color, this can be the palette's, so it is only for things a person picks as "the wallpaper's color".
 */
internal fun WallpaperTone.choiceColor(): Int? = primary ?: palette?.accent1?.takeIf { fromAndroid }

/** What tinted icons draw with "Wallpaper color" picked, and what its dot in Home customization shows: one source for both. */
internal fun wallpaperIconTint(tone: WallpaperTone): Int? = tone.choiceColor()?.let(::vividTint)

/**
 * Android's colors for the home screen's wallpaper, or a tone with no colors when it shares none (or the call fails).
 * The system palette rides along for the clock's second source; it is read only when the wallpaper colors are missing.
 */
internal fun WallpaperManager.androidWallpaperTone(context: android.content.Context): WallpaperTone {
    val colors = runCatching { getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
    return colors.tone(fromAndroid = true, palette = if (colors == null) systemPalette(context) else null)
}

/**
 * The wallpaper's tone: the system's own colors and hints for Android's wallpaper (no permission needed,
 * updates when the wallpaper changes). That wallpaper is always what is behind Home now — drawn from Twin's
 * kept copy of it, or showing through the window itself — so it is the only source there is.
 */
@Composable
internal fun rememberWallpaperTone(): WallpaperTone {
    val context = LocalContext.current
    val manager = remember(context) { WallpaperManager.getInstance(context) }
    // Read once where it is composed, so the first frame already has the colors; later reads go off the main thread.
    var tone by remember { mutableStateOf(manager.androidWallpaperTone(context)) }
    val scope = rememberCoroutineScope()
    val refresh = { scope.launch { tone = withContext(Dispatchers.IO) { manager.androidWallpaperTone(context) } }; Unit }
    DisposableEffect(manager) {
        // Any change reads the home screen's colors again rather than trusting the ones handed over: One UI reports
        // `which` with its own display bits added (5 is home on the main screen), and the colors in a callback can
        // be the lock screen's or the other screen's.
        val listener = WallpaperManager.OnColorsChangedListener { _, _ -> refresh() }
        runCatching { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { manager.removeOnColorsChangedListener(listener) } }
    }
    // The listener only hears changes. Android can have no colors yet right after boot or while a live wallpaper
    // starts, so Home asks again each time it comes back rather than keeping a first empty answer for good.
    androidx.lifecycle.compose.LifecycleResumeEffect(manager) { refresh(); onPauseOrDispose { } }
    return tone
}

/** Blends [base] toward the wallpaper's main color, keeping [base]'s alpha (iOS-style tinted material). */
internal fun tintedGlass(base: Color, wallpaper: Int?, amount: Float = .28f): Color {
    if (wallpaper == null) return base
    val w = Color(wallpaper)
    return Color(base.red + (w.red - base.red) * amount, base.green + (w.green - base.green) * amount,
        base.blue + (w.blue - base.blue) * amount, base.alpha)
}

/** A clear, bright version of a wallpaper color for tinted icons (saturation ≥ 45%, brightness ≥ 85%). */
internal fun vividTint(argb: Int): Int {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    hsv[1] = hsv[1].coerceAtLeast(.45f)
    hsv[2] = hsv[2].coerceAtLeast(.85f)
    return android.graphics.Color.HSVToColor(hsv)
}
