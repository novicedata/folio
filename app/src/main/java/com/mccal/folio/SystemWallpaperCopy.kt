package com.mccal.folio

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/*
 * A standing copy of Android's wallpaper, kept by Folio itself.
 *
 * Android draws its wallpaper behind Folio's window, in a layer Folio cannot record, so the backdrop the glass
 * samples (LauncherScreen's wallpaperBackdrop) held only the pages: apps sliding under the dock bent, the wallpaper
 * behind it never did. Folio's own picture never had this problem, because Folio draws it into the recorded layer.
 * So Home now reads Android's wallpaper the way the fold's copy already did (PhoneWallpaperCopy.kt), keeps the
 * picture in its own files, and hands it to DuneWallpaper as the background's material, ahead of any picture of
 * Folio's own. Nothing switches this: the copy is read when Home starts, again whenever Android says the
 * wallpaper's colors changed, and again each time Home comes back, and a read that fails (no All files access, a
 * live wallpaper, an unreadable picture) simply leaves the previous copy, or no copy, in place. Settings only
 * reports whether it is working ([SystemWallpaperCopyStatus]), because a working copy is invisible and a failed
 * one used to be silent.
 */

/** The side of the square grid a kept copy's lumas are measured into (see [SystemWallpaperCache]). */
internal const val LUMA_GRID_CELLS = 32

private const val SYSTEM_WALLPAPER_COPY_FILE = "system-wallpaper-copy.jpg"
private const val SYSTEM_WALLPAPER_COPY_COVER_FILE = "system-wallpaper-copy-cover.jpg"
private const val SYSTEM_WALLPAPER_COPY_INNER_FILE = "system-wallpaper-copy-inner.jpg"
private const val SYSTEM_WALLPAPER_COPY_INNER_LANDSCAPE_FILE = "system-wallpaper-copy-inner-landscape.jpg"

/**
 * Which of the fold's two screens a copy belongs to. One UI keeps a separate wallpaper for the cover and for
 * the inner screen, and [WallpaperManager] hands back whichever screen is live when a read happens, so one
 * shared copy kept flipping to the cover's picture and the inner screen ended up wearing it (found on device,
 * 2026-12-01). Copies are therefore kept per screen: a read is filed under the screen that was live for it,
 * and each screen draws its own.
 */
internal enum class WallpaperDisplay { COVER, INNER }

/**
 * The screen a window of the given aspect (width over height) sits on, by its folded aspect (the shorter side
 * over the longer): the cover window measures about 0.63, the inner one about 0.76 in either posture, and 0.70
 * splits them with room on both sides. Null for an aspect that says nothing.
 */
internal fun wallpaperDisplayForAspect(aspect: Float): WallpaperDisplay? {
    if (aspect <= 0f || !aspect.isFinite()) return null
    val folded = if (aspect > 1f) 1f / aspect else aspect
    return if (folded < .70f) WallpaperDisplay.COVER else WallpaperDisplay.INNER
}

/** The screen a window of [configuration]'s size sits on; an unusable configuration reads as the inner screen, the fold's main one. */
internal fun wallpaperDisplayFor(configuration: android.content.res.Configuration): WallpaperDisplay {
    val w = configuration.screenWidthDp
    val h = configuration.screenHeightDp
    if (w <= 0 || h <= 0) return WallpaperDisplay.INNER
    return wallpaperDisplayForAspect(w.toFloat() / h) ?: WallpaperDisplay.INNER
}

/**
 * The mean luma (0 to 1) of the ground a window rect stands on, read off a kept copy's luma [grid]:
 * the copy is placed on the window exactly as [drawLauncherBackground] places it — cropped to cover,
 * centred down it and set across the spare width at [horizontalFraction] — so the rect is carried
 * into the picture by that same placement, and the grid cells it covers are averaged by the area
 * each covers of it. Pure arithmetic over a grid measured when the copy landed: no pixel of the
 * picture is read here, and nothing is sampled per frame for it. Null when the rect or the grid
 * says nothing (an empty grid, a degenerate rect, a rect standing wholly off the picture).
 */
internal fun wallpaperLumaBehind(grid: FloatArray, bitmapWidth: Int, bitmapHeight: Int,
    windowWidth: Float, windowHeight: Float, horizontalFraction: Float,
    rectLeft: Float, rectTop: Float, rectWidth: Float, rectHeight: Float): Float? {
    if (grid.size < LUMA_GRID_CELLS * LUMA_GRID_CELLS || bitmapWidth <= 0 || bitmapHeight <= 0 ||
        windowWidth <= 0f || windowHeight <= 0f || rectWidth <= 0f || rectHeight <= 0f) return null
    val sourceAspect = bitmapWidth.toFloat() / bitmapHeight
    val destinationAspect = windowWidth / windowHeight
    val sourceWidth: Float
    val sourceHeight: Float
    if (sourceAspect > destinationAspect) {
        sourceHeight = bitmapHeight.toFloat()
        sourceWidth = sourceHeight * destinationAspect
    } else {
        sourceWidth = bitmapWidth.toFloat()
        sourceHeight = sourceWidth / destinationAspect
    }
    val sourceX = (bitmapWidth - sourceWidth) * horizontalFraction.coerceIn(0f, 1f)
    val sourceY = (bitmapHeight - sourceHeight) / 2f
    val left = sourceX + rectLeft / windowWidth * sourceWidth
    val top = sourceY + rectTop / windowHeight * sourceHeight
    val right = sourceX + (rectLeft + rectWidth) / windowWidth * sourceWidth
    val bottom = sourceY + (rectTop + rectHeight) / windowHeight * sourceHeight
    val cellWidth = bitmapWidth.toFloat() / LUMA_GRID_CELLS
    val cellHeight = bitmapHeight.toFloat() / LUMA_GRID_CELLS
    val firstColumn = (left / cellWidth).toInt().coerceIn(0, LUMA_GRID_CELLS - 1)
    val lastColumn = ((right - 1e-3f) / cellWidth).toInt().coerceIn(firstColumn, LUMA_GRID_CELLS - 1)
    val firstRow = (top / cellHeight).toInt().coerceIn(0, LUMA_GRID_CELLS - 1)
    val lastRow = ((bottom - 1e-3f) / cellHeight).toInt().coerceIn(firstRow, LUMA_GRID_CELLS - 1)
    var weighted = 0.0
    var total = 0.0
    for (row in firstRow..lastRow) {
        val overlapY = minOf(bottom, (row + 1) * cellHeight) - maxOf(top, row * cellHeight)
        if (overlapY <= 0f) continue
        for (column in firstColumn..lastColumn) {
            val overlapX = minOf(right, (column + 1) * cellWidth) - maxOf(left, column * cellWidth)
            if (overlapX <= 0f) continue
            val area = (overlapX * overlapY).toDouble()
            weighted += grid[row * LUMA_GRID_CELLS + column] * area
            total += area
        }
    }
    return if (total > 0.0) (weighted / total).toFloat() else null
}

/**
 * The copy a read belongs to: the fold's two screens, with the inner screen's two postures kept
 * apart (27.b.8.7.62). The framed read the copy falls back to — wherever the system's own file
 * is not handed over, which on the device is everywhere — is framed for the posture live at the
 * read, so one inner copy wore the other posture's framing and the turned screen ended up
 * cropping a crop. Each posture now keeps its own copy, read while that posture is live; the
 * cover keeps the one posture it has. Everything keyed by the screen alone (a tone, a luma
 * grid) keys by this instead, so no posture's read can stand in for the other's anywhere.
 */
internal enum class WallpaperCopyKey { COVER, INNER_PORTRAIT, INNER_LANDSCAPE }

/** The copy key of the screen and posture a [configuration] describes. */
internal fun wallpaperCopyKeyFor(configuration: android.content.res.Configuration): WallpaperCopyKey =
    when (wallpaperDisplayFor(configuration)) {
        WallpaperDisplay.COVER -> WallpaperCopyKey.COVER
        WallpaperDisplay.INNER ->
            if (configuration.screenWidthDp > configuration.screenHeightDp) WallpaperCopyKey.INNER_LANDSCAPE
            else WallpaperCopyKey.INNER_PORTRAIT
    }

/**
 * The copy key for a window of this aspect (width over height — the raw ratio, not the folded
 * one [wallpaperDisplayForAspect] judges by): the cover's ratio stays under the split whichever
 * way the window turns, an inner window wider than tall is the landscape posture, and the rest
 * of the inner windows are the upright one. Null only where the aspect says nothing at all.
 */
internal fun wallpaperCopyKeyForAspect(aspect: Float): WallpaperCopyKey? {
    if (aspect <= 0f || !aspect.isFinite()) return null
    val folded = if (aspect > 1f) 1f / aspect else aspect
    if (folded < .70f) return WallpaperCopyKey.COVER
    return if (aspect > 1f) WallpaperCopyKey.INNER_LANDSCAPE else WallpaperCopyKey.INNER_PORTRAIT
}

/**
 * The copies as currently kept: one decoded bitmap per copy key, what each is a picture of, and a revision
 * everything drawing them keys on. Both screens' copies stay decoded, so folding or unfolding draws the
 * other screen's picture at once instead of fading through a decode (found on device, 2026-12-01). Never
 * recycled here: a canvas may still be drawing one when it is replaced, so letting go of the reference is
 * what frees it. Plain listeners are for the one non-Compose surface that draws it (the Discover frame),
 * which has no recomposition to key on the revision.
 */
internal object SystemWallpaperCache {
    private val bitmaps = java.util.EnumMap<WallpaperCopyKey, Bitmap>(WallpaperCopyKey::class.java)
    private val identities = java.util.EnumMap<WallpaperCopyKey, String>(WallpaperCopyKey::class.java)

    /**
     * Each screen's copy measured once, when it lands: the mean luma of a 32 × 32 shrink of it, 0 to 1,
     * in the weights the Duo's rim light was fitted in. The shared glass reads it (see
     * [rememberFolioRimHighlight]) to set its rim's strength, so the light follows the ground it stands
     * over instead of holding one brightness over every wallpaper. Measured here, where a new picture
     * is a rare event — never per frame, and the full-resolution copy is never read back for it.
     */
    private val tones = mutableStateMapOf<WallpaperCopyKey, Float>()

    /**
     * Each screen's copy as a grid of lumas, measured with its tone when it lands: the luma of each
     * cell of the same 32 × 32 shrink the tone is read off, row by row, 0 to 1 in the same weights.
     * The tone is the whole picture in one number; the grid is what a single element's own ground
     * reads (see [wallpaperLumaBehind]), so a box standing on the dark ridge is not lit like one
     * standing under the sky. Plain storage like the bitmaps': readers key on [revision].
     */
    private val grids = java.util.EnumMap<WallpaperCopyKey, FloatArray>(WallpaperCopyKey::class.java)
    val revision = mutableIntStateOf(0)
    private val listeners = java.util.concurrent.CopyOnWriteArraySet<() -> Unit>()

    /** The copy kept for [key], or null when that screen-and-posture's copy is not in hand. */
    fun bitmapFor(key: WallpaperCopyKey): Bitmap? = bitmaps[key]?.takeUnless { it.isRecycled }

    /** Any copy in hand, for the callers that only ask whether one is. */
    fun anyBitmap(): Bitmap? = WallpaperCopyKey.values().firstNotNullOfOrNull { bitmapFor(it) }

    /** The copy for the screen and posture a window of this aspect sits in, for surfaces that know their size but not their screen. */
    fun bitmapForAspect(aspect: Float): Bitmap? =
        wallpaperCopyKeyForAspect(aspect)?.let { bitmapFor(it) } ?: anyBitmap()

    /** The measured tone of the copy for the screen and posture a window of this aspect sits in, if one is in hand. */
    fun toneFor(aspect: Float): Float? =
        wallpaperCopyKeyForAspect(aspect)?.let { tones[it] } ?: tones.values.firstOrNull()

    /** The mean luma of a picture, read off a 32 × 32 shrink of it — the downsample the rim fit calls for. */
    private fun meanLuma(bitmap: Bitmap): Float {
        val shrunk = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        val pixels = IntArray(32 * 32)
        shrunk.getPixels(pixels, 0, 32, 0, 0, 32, 32)
        if (shrunk !== bitmap) shrunk.recycle()
        var sum = 0.0
        for (pixel in pixels) {
            sum += .299 * ((pixel shr 16) and 0xFF) + .587 * ((pixel shr 8) and 0xFF) + .114 * (pixel and 0xFF)
        }
        return (sum / pixels.size / 255.0).toFloat()
    }

    /**
     * The copy kept for a window of this aspect with its luma grid, as one pair, so a reader never
     * pairs one screen's picture with the other's measures. Null when either is not in hand.
     */
    fun copyAndGridFor(aspect: Float): Pair<Bitmap, FloatArray>? {
        wallpaperCopyKeyForAspect(aspect)?.let { key ->
            bitmapFor(key)?.let { bitmap -> grids[key]?.let { grid -> return bitmap to grid } }
        }
        for (key in WallpaperCopyKey.values()) {
            bitmapFor(key)?.let { bitmap -> grids[key]?.let { grid -> return bitmap to grid } }
        }
        return null
    }

    /** A picture as a grid of lumas: each cell of a 32 × 32 shrink, row by row, 0 to 1 in [meanLuma]'s weights. */
    private fun lumaGrid(bitmap: Bitmap): FloatArray {
        val shrunk = Bitmap.createScaledBitmap(bitmap, LUMA_GRID_CELLS, LUMA_GRID_CELLS, true)
        val pixels = IntArray(LUMA_GRID_CELLS * LUMA_GRID_CELLS)
        shrunk.getPixels(pixels, 0, LUMA_GRID_CELLS, 0, 0, LUMA_GRID_CELLS, LUMA_GRID_CELLS)
        if (shrunk !== bitmap) shrunk.recycle()
        return FloatArray(pixels.size) { index ->
            val pixel = pixels[index]
            ((.299 * ((pixel shr 16) and 0xFF) + .587 * ((pixel shr 8) and 0xFF) + .114 * (pixel and 0xFF)) / 255.0).toFloat()
        }
    }

    /** The token [key]'s in-memory copy was decoded or read from, for the loader's freshness check. */
    fun identityFor(key: WallpaperCopyKey): String? = identities[key]

    fun listen(listener: () -> Unit) { listeners += listener }
    fun forget(listener: () -> Unit) { listeners -= listener }

    fun changed(bitmap: Bitmap?, identity: String? = null, key: WallpaperCopyKey? = null) {
        if (key != null && bitmap != null) {
            bitmaps[key] = bitmap
            if (identity != null) identities[key] = identity else identities.remove(key)
            tones[key] = meanLuma(bitmap)
            grids[key] = lumaGrid(bitmap)
        } else if (bitmap == null) {
            // A clear (memory pressure) drops every screen's decoded copy, as the single shared copy
            // was dropped before the split.
            bitmaps.clear()
            identities.clear()
            tones.clear()
            grids.clear()
        }
        revision.intValue++
        listeners.forEach { it() }
    }
}

/** Whether the copy is doing its job, as Home last found it. */
internal enum class WallpaperCopyState { NO_ACCESS, ACTIVE, INACTIVE }

/**
 * The copy's standing, for the status row in Settings: whether All files access is missing, whether a copy is
 * actually in hand (and its size), or whether reads are failing, with the last read's ending ([lastWallpaperReadStage])
 * kept beside a failure so it can be named from a screenshot alone. Kept current by [SystemWallpaperCopyKeeper] and
 * by [refreshSystemWallpaperCopy] itself; read as Compose state, so the row follows it live.
 */
internal object SystemWallpaperCopyStatus {
    var state: WallpaperCopyState by mutableStateOf(WallpaperCopyState.INACTIVE)
        private set
    var width: Int by mutableIntStateOf(0)
        private set
    var height: Int by mutableIntStateOf(0)
        private set
    var stage: String? by mutableStateOf(null)
        private set

    /**
     * Recomputes the standing from the access, the cache and the copy kept on disk, so a cold start that has not
     * read yet still reports the file's copy as the one in use. Off the main thread: the disk copy may need decoding.
     */
    fun update(context: Context, key: WallpaperCopyKey? = null) {
        stage = lastWallpaperReadStage
        if (!hasWallpaperAccess()) {
            state = WallpaperCopyState.NO_ACCESS
            return
        }
        val bitmap = (if (key != null) SystemWallpaperCache.bitmapFor(key) else SystemWallpaperCache.anyBitmap())
            ?: loadSystemWallpaperCopy(context, key)
        if (bitmap != null && !bitmap.isRecycled) {
            state = WallpaperCopyState.ACTIVE
            width = bitmap.width
            height = bitmap.height
        } else state = WallpaperCopyState.INACTIVE
    }
}

/**
 * Whether a copy is kept for Home to draw, asked outside composition: the one in memory, or the one on disk
 * when nothing has loaded it yet. This is the display question, apart from the standing above: access can be
 * off while a copy kept earlier is still on disk and still drawn, and the window and theme decisions made
 * before Home composes (MainActivity's theme, the window repair) have only this to go on.
 */
internal fun wallpaperCopyKept(context: Context): Boolean =
    SystemWallpaperCache.anyBitmap() != null ||
        systemWallpaperCopyFile(context, WallpaperCopyKey.COVER).isFile ||
        systemWallpaperCopyFile(context, WallpaperCopyKey.INNER_PORTRAIT).isFile ||
        systemWallpaperCopyFile(context, WallpaperCopyKey.INNER_LANDSCAPE).isFile ||
        legacySystemWallpaperCopyFile(context).isFile

/**
 * The same answer read in composition, for the branches that decide what Home draws and whether Android's
 * wallpaper may show through the window. The cache's revision is the subscription, as in [DuneWallpaper]:
 * a copy arriving, or the disk copy being decoded into the cache, recomposes whoever asked.
 */
@Composable
internal fun rememberWallpaperCopyInHand(): Boolean {
    SystemWallpaperCache.revision.intValue
    val key = wallpaperCopyKeyFor(LocalConfiguration.current)
    return SystemWallpaperCache.bitmapFor(key) != null
}

/** The file one copy key's picture is kept in, so a cold start has the picture before any binder call is made. */
internal fun systemWallpaperCopyFile(context: Context, key: WallpaperCopyKey) = File(context.filesDir,
    when (key) {
        WallpaperCopyKey.COVER -> SYSTEM_WALLPAPER_COPY_COVER_FILE
        // The upright posture keeps the inner file's name, so the copy already kept there stands as its
        // own until its first read under the split replaces it.
        WallpaperCopyKey.INNER_PORTRAIT -> SYSTEM_WALLPAPER_COPY_INNER_FILE
        WallpaperCopyKey.INNER_LANDSCAPE -> SYSTEM_WALLPAPER_COPY_INNER_LANDSCAPE_FILE
    })

/** The single file copies were kept in before they were split per screen; read as a stand-in until a screen's own read replaces it. */
private fun legacySystemWallpaperCopyFile(context: Context) = File(context.filesDir, SYSTEM_WALLPAPER_COPY_FILE)

/** What a file on disk currently is, so a stale decode is never mistaken for the copy now kept. */
internal fun systemWallpaperCopyToken(file: File): String? {
    if (!file.isFile) return null
    return "${file.lastModified()}-${file.length()}"
}

/** The file a read for [key] comes from: its own, or the pre-split single file while its own is not kept yet. */
private fun systemWallpaperCopySource(context: Context, key: WallpaperCopyKey): File? {
    val own = systemWallpaperCopyFile(context, key)
    if (own.isFile) return own
    return legacySystemWallpaperCopyFile(context).takeIf { it.isFile }
}

/**
 * The copy, without asking Android for anything: the one in memory when it is the file's, otherwise the file
 * decoded. A decode that finishes after the file was replaced underneath it is handed back to its caller but not
 * installed as the shared copy. Null when no copy has been kept yet.
 */
internal fun loadSystemWallpaperCopy(context: Context, key: WallpaperCopyKey? = null): Bitmap? {
    // No key named: whichever copy is in memory is the answer, as before the split.
    val wanted = key ?: return SystemWallpaperCache.anyBitmap()
    val source = systemWallpaperCopySource(context, wanted)
    val token = source?.let { systemWallpaperCopyToken(it) }
    SystemWallpaperCache.bitmapFor(wanted)?.let {
        if (token == null || SystemWallpaperCache.identityFor(wanted) == token) return it
    }
    if (source == null || token == null) return null
    val startingRevision = SystemWallpaperCache.revision.intValue
    val decoded = runCatching { BitmapFactory.decodeFile(source.absolutePath) }.getOrNull()
        ?: return null
    if (SystemWallpaperCache.revision.intValue == startingRevision &&
        systemWallpaperCopyToken(source) == token
    ) SystemWallpaperCache.changed(decoded, token, wanted)
    return decoded
}

private val copyWriteLock = Any()

/**
 * Reads Android's wallpaper again and keeps it, replacing the copy only when the read succeeds: a refused or
 * impossible read (no access, a live wallpaper) leaves what was there, so the background never goes blank because
 * a refresh failed. Off the main thread: [loadPhoneWallpaper] is a binder call and a decode.
 */
internal fun refreshSystemWallpaperCopy(context: Context, key: WallpaperCopyKey): Bitmap? = synchronized(copyWriteLock) {
    // A screen with a picture of Folio's own set for it (FolioWallpaper.kt) is never read back from the
    // system: the refresh rebakes its copy from Folio's kept original instead. This head branch is the
    // whole guard — every trigger that reaches a refresh (the colors listener, a return to Home, a fold
    // or a turn landing on the screen) passes through here, so no path remains by which a system read can
    // take a set picture's copy back, and every backdrop the glass samples keeps standing on the set
    // picture. A bake that fails keeps the copy already in hand rather than falling back to a system read.
    if (folioWallpaperDesignated(context, key)) {
        val baked = bakeFolioWallpaperCopy(context, key, folioBakeAspect(context, key))
        if (baked != null) return@synchronized baked.also { SystemWallpaperCopyStatus.update(context, key) }
        return@synchronized SystemWallpaperCache.bitmapFor(key).also { SystemWallpaperCopyStatus.update(context, key) }
    }
    // An inner copy is asked for as the original picture the system keeps (see loadWallpaperOriginal
    // in PhoneWallpaperCopy.kt): the original names no posture, so it serves both of the inner
    // screen's. Where the system does not hand the file over — on the device, everywhere — the
    // framed read stands in, and it is framed for the posture live at the read, which is the very
    // posture this copy is filed under (see WallpaperCopyKey): the framing finally matches the
    // filing, instead of the two postures sharing one read framed for whichever was live. The file
    // names no screen either, so the cover's copy is not asked for it: the cover has the one
    // posture, and the framed read already frames it truly.
    val bitmap = loadPhoneWallpaper(context, originalFile = key != WallpaperCopyKey.COVER)?.asAndroidBitmap()
        ?: return@synchronized SystemWallpaperCache.bitmapFor(key).also { SystemWallpaperCopyStatus.update(context, key) }
    if (bitmap !== SystemWallpaperCache.bitmapFor(key)) {
        storeSystemWallpaperCopy(context, bitmap, key)
        SystemWallpaperCache.changed(bitmap, systemWallpaperCopyToken(systemWallpaperCopyFile(context, key)), key)
    }
    bitmap.also { SystemWallpaperCopyStatus.update(context, key) }
}

/** Writes the copy beside its final name and moves it over, so a reader never meets a half-written file. */
internal fun storeSystemWallpaperCopy(context: Context, bitmap: Bitmap, key: WallpaperCopyKey): Boolean {
    val target = systemWallpaperCopyFile(context, key)
    val temporary = File(target.parentFile, "${target.name}.tmp")
    val written = runCatching {
        FileOutputStream(temporary).use { output ->
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
            if (ok) output.fd.sync()
            ok
        }
    }.getOrDefault(false)
    if (!written) {
        temporary.delete()
        return false
    }
    return runCatching {
        try {
            Files.move(temporary.toPath(), target.toPath(),
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        true
    }.getOrElse { temporary.delete(); false }
}

/**
 * Keeps the copy current while Home is up, drawing nothing. The colors listener is the change signal (it fires for
 * a wallpaper change too, and its `which` is not trusted: One UI mixes its own bits in, so any callback reads the
 * wallpaper again, as [rememberWallpaperTone] treats the same listener). Coming back to Home reads again as well,
 * because the listener only hears changes and one made while Folio was away, or before it started, would otherwise
 * wait for the next change. The read itself is gated on All files access, rechecked on resume by
 * [rememberWallpaperAccess], so granting it on the system's screen starts the copy without restarting Folio.
 */
@Composable
internal fun SystemWallpaperCopyKeeper() {
    val context = LocalContext.current.applicationContext
    // The screen and posture this Home is in: the read below is filed under it, because the manager hands
    // back the live screen's wallpaper, framed for the live posture (see WallpaperCopyKey).
    val key = wallpaperCopyKeyFor(LocalConfiguration.current)
    val access = rememberWallpaperAccess()
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val manager = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        val listener = WallpaperManager.OnColorsChangedListener { _, _ -> version++ }
        if (manager != null) runCatching {
            manager.addOnColorsChangedListener(listener, android.os.Handler(android.os.Looper.getMainLooper()))
        }
        onDispose { if (manager != null) runCatching { manager.removeOnColorsChangedListener(listener) } }
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) { version++; onPauseOrDispose { } }
    var seenKey by remember { mutableStateOf<WallpaperCopyKey?>(null) }
    var keyChangedAt by remember { mutableStateOf(0L) }
    LaunchedEffect(context, access, version, key) {
        // A read taken while a fold is still settling is handed the previous screen's framing by the
        // manager, then filed — and drawn, crossfaded — under the new screen: for a breath the new
        // screen wears a wrongly cropped picture before a settled read puts it right (found on device,
        // 2026-12-01). So a screen change lets the fold land before reading; the copy already in hand
        // for the new screen draws meanwhile, and a wallpaper change of its own still arrives through
        // the colors listener, a moment later at worst. A turn between the inner screen's postures is
        // the same hazard in miniature — the framed read is the posture's own — so it waits the fold
        // out on the same terms.
        if (seenKey != null && seenKey != key) keyChangedAt = android.os.SystemClock.elapsedRealtime()
        seenKey = key
        if (keyChangedAt > 0L) {
            val sinceChange = android.os.SystemClock.elapsedRealtime() - keyChangedAt
            if (sinceChange < 700L) delay(700L - sinceChange)
        }
        // The refresh reports the standing itself; without access there is nothing to read, so report that instead.
        if (access) withContext(Dispatchers.IO) { refreshSystemWallpaperCopy(context, key) }
        else withContext(Dispatchers.IO) { SystemWallpaperCopyStatus.update(context, key) }
        // Warm the other copies from their files (Folio's own files, so no access is needed), so folding,
        // unfolding or turning draws them at once instead of fading through a decode.
        withContext(Dispatchers.IO) {
            for (other in WallpaperCopyKey.values()) if (other != key) loadSystemWallpaperCopy(context, other)
        }
    }
}
