package com.mccal.folio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.mutableIntStateOf
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * A picture of Folio's own, set per screen from Settings, that stands as that screen's wallpaper copy.
 *
 * The standing copy (SystemWallpaperCopy.kt) exists because Android draws its wallpaper where Folio cannot
 * record it, so the glass samples the copy instead. A copy read from the system is framed by the system for
 * the posture live at the read, which is how the inner screen's upright copy came to wear a sideways framing
 * and its picture arrived already cropped once. A picture chosen here is kept whole, as Folio's own file, and
 * baked into the screen's copy cropped to fill that screen — the crop the system's own editor makes — so the
 * copy finally holds the whole picture at the screen's own measure. Nothing downstream changes: the bake
 * lands in the same copy file and cache every backdrop already samples, so Home, the rail, the dock, the
 * library and the fold all stand on the chosen picture, and the keeper's refresh rebakes it from Folio's file
 * instead of reading the system's (see refreshSystemWallpaperCopy), so a system wallpaper change cannot take
 * it back. The system's own screens keep the system wallpaper; only Folio's surfaces wear this one.
 */

/** The largest side of a baked copy, in pixels — the measure the standing copy's own reads are capped at. */
private const val FOLIO_WALLPAPER_MAX_SIDE = 2048

/**
 * Where down a too-tall picture the fill crop's window sits, as a share of the height the crop gives back:
 * 0.5 centres it, 1.0 puts the window's foot on the picture's own. Galaxy's own fill, as the owner reads it
 * on his device, frames from the picture's bottom rather than its middle, and the owner settled the window
 * at the very bottom — everything the crop gives back comes off the top. Across, the crop stays centred.
 */
private const val FOLIO_WALLPAPER_CROP_ANCHOR_Y = 1.0f

private const val FOLIO_WALLPAPER_ORIGINAL_COVER_FILE = "folio-wallpaper-original-cover"
private const val FOLIO_WALLPAPER_ORIGINAL_INNER_PORTRAIT_FILE = "folio-wallpaper-original-inner-portrait"
private const val FOLIO_WALLPAPER_ORIGINAL_INNER_LANDSCAPE_FILE = "folio-wallpaper-original-inner-landscape"

/** The file a screen's own picture is kept whole in, exactly as it was handed over: the bake crops a copy of it, never it. */
internal fun folioWallpaperOriginalFile(context: Context, key: WallpaperCopyKey) = File(context.filesDir,
    when (key) {
        WallpaperCopyKey.COVER -> FOLIO_WALLPAPER_ORIGINAL_COVER_FILE
        WallpaperCopyKey.INNER_PORTRAIT -> FOLIO_WALLPAPER_ORIGINAL_INNER_PORTRAIT_FILE
        WallpaperCopyKey.INNER_LANDSCAPE -> FOLIO_WALLPAPER_ORIGINAL_INNER_LANDSCAPE_FILE
    })

/** Whether a picture of Folio's own stands for [key]: the kept original is the designation, nothing else records it. */
internal fun folioWallpaperDesignated(context: Context, key: WallpaperCopyKey): Boolean =
    folioWallpaperOriginalFile(context, key).isFile

/** The settings card's subscription to designations landing and being cleared, which are rare, deliberate events. */
internal object FolioWallpaperState {
    val revision = mutableIntStateOf(0)
    fun bump() { revision.intValue++ }
}

/** What Settings shows for one screen: whether a picture of Folio's own stands for it, and that picture's size. */
internal data class FolioPictureInfo(val key: WallpaperCopyKey, val designated: Boolean, val width: Int, val height: Int)

/** [key]'s standing for the settings card: the kept original's bounds, read off its header only. Off the main thread. */
internal fun folioPictureInfo(context: Context, key: WallpaperCopyKey): FolioPictureInfo {
    val file = folioWallpaperOriginalFile(context, key)
    if (!file.isFile) return FolioPictureInfo(key, designated = false, width = 0, height = 0)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }
    return FolioPictureInfo(key, designated = true,
        width = maxOf(bounds.outWidth, 0), height = maxOf(bounds.outHeight, 0))
}

/**
 * The crop that fills a window of [aspect] (width over height) out of a picture of
 * [sourceWidth] × [sourceHeight]: the whole of the side the window is relatively longer in, and a window of
 * the other — centred across, and down the height seated at [FOLIO_WALLPAPER_CROP_ANCHOR_Y] of what is given
 * back, at the picture's very bottom, the framing Galaxy's own fill settles on. Returned as
 * [left, top, width, height] in the picture's own pixels. A picture already at the aspect, or a degenerate
 * source or aspect, keeps the whole picture.
 */
internal fun folioCoverCrop(sourceWidth: Int, sourceHeight: Int, aspect: Float): IntArray {
    if (sourceWidth <= 0 || sourceHeight <= 0)
        return intArrayOf(0, 0, maxOf(sourceWidth, 0), maxOf(sourceHeight, 0))
    if (aspect <= 0f || !aspect.isFinite()) return intArrayOf(0, 0, sourceWidth, sourceHeight)
    val sourceAspect = sourceWidth.toFloat() / sourceHeight
    return if (sourceAspect > aspect) {
        val width = (sourceHeight * aspect).toInt().coerceIn(1, sourceWidth)
        intArrayOf((sourceWidth - width) / 2, 0, width, sourceHeight)
    } else {
        val height = (sourceWidth / aspect).toInt().coerceIn(1, sourceHeight)
        val top = ((sourceHeight - height) * FOLIO_WALLPAPER_CROP_ANCHOR_Y).toInt()
            .coerceIn(0, sourceHeight - height)
        intArrayOf(0, top, sourceWidth, height)
    }
}

/**
 * The aspect a bake for [key] fills: the live window's own, when this bake is for the screen now showing
 * (the keeper's refresh always is); a kept copy's, when one is in hand for the other screens — the system
 * framed that copy for its screen, so its shape is that screen's window's; and the picture's own, when
 * neither is in hand, which leaves the drawing's own cover crop to frame it until the screen next goes live
 * and the keeper rebakes it true.
 */
internal fun folioBakeAspect(context: Context, key: WallpaperCopyKey): Float {
    val configuration = context.resources.configuration
    if (configuration.screenWidthDp > 0 && configuration.screenHeightDp > 0 &&
        wallpaperCopyKeyFor(configuration) == key
    ) return configuration.screenWidthDp.toFloat() / configuration.screenHeightDp
    val kept = systemWallpaperCopyFile(context, key)
    if (kept.isFile) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(kept.absolutePath, bounds) }
        if (bounds.outWidth > 0 && bounds.outHeight > 0) return bounds.outWidth.toFloat() / bounds.outHeight
    }
    val info = folioPictureInfo(context, key)
    return if (info.width > 0 && info.height > 0) info.width.toFloat() / info.height else 0f
}

/** Folio's kept original for [key], decoded sampled toward the copy's measure so a very large picture is never held at its own size. */
private fun decodeFolioOriginal(context: Context, key: WallpaperCopyKey): Bitmap? = runCatching {
    val file = folioWallpaperOriginalFile(context, key)
    if (!file.isFile) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= FOLIO_WALLPAPER_MAX_SIDE) sample *= 2
    BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

/**
 * Bakes [key]'s copy from Folio's own picture: cropped to fill a window of [aspect], capped at the copy's
 * measure, and landed through the standing copy's own store and cache, so every backdrop that samples the
 * copy — Home's layers, the library's ground and body, the fold's bridge — stands on the chosen picture and
 * nothing else has to know. The read stage is named for the bake, so the settings status row tells a Folio
 * bake from a system read on a screenshot. Null when the original cannot be read or the copy cannot be kept,
 * in which case the copy already in hand stands. Off the main thread: a decode and a file write.
 */
internal fun bakeFolioWallpaperCopy(context: Context, key: WallpaperCopyKey, aspect: Float): Bitmap? {
    val source = decodeFolioOriginal(context, key) ?: return null
    val crop = folioCoverCrop(source.width, source.height, aspect)
    var baked = if (crop[0] == 0 && crop[1] == 0 && crop[2] == source.width && crop[3] == source.height) source
        else runCatching { Bitmap.createBitmap(source, crop[0], crop[1], crop[2], crop[3]) }.getOrNull() ?: return null
    val longSide = max(baked.width, baked.height)
    if (longSide > FOLIO_WALLPAPER_MAX_SIDE) {
        val scale = FOLIO_WALLPAPER_MAX_SIDE.toFloat() / longSide
        baked = Bitmap.createScaledBitmap(baked,
            (baked.width * scale).roundToInt().coerceAtLeast(1),
            (baked.height * scale).roundToInt().coerceAtLeast(1), true)
    }
    if (!storeSystemWallpaperCopy(context, baked, key)) return null
    lastWallpaperReadStage = "folio ${baked.width}x${baked.height}"
    SystemWallpaperCache.changed(baked, systemWallpaperCopyToken(systemWallpaperCopyFile(context, key)), key)
    return baked
}

/** Keeps the picture at [uri] whole as [key]'s own, beside its final name and moved over, so a bake never meets a half-kept original. */
internal fun storeFolioWallpaperOriginal(context: Context, key: WallpaperCopyKey, uri: Uri): Boolean {
    val target = folioWallpaperOriginalFile(context, key)
    val temporary = File(target.parentFile, "${target.name}.tmp")
    val copied = runCatching {
        val input = context.contentResolver.openInputStream(uri) ?: return@runCatching false
        input.use { stream ->
            FileOutputStream(temporary).use { output ->
                stream.copyTo(output)
                output.fd.sync()
            }
        }
        true
    }.getOrDefault(false)
    if (!copied) {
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
 * Stands [key] down: the original goes, and the screen follows the system wallpaper again — at once, by a
 * refresh, when it is the screen now showing; by leaving it no copy at all when it is not, so no stale bake
 * can be drawn there later: the keeper reads the system's picture for it when it next goes live. The other
 * screens' copies are reloaded from their files after the cache is cleared, so they keep standing. Off the
 * main thread.
 */
internal fun clearFolioWallpaper(context: Context, key: WallpaperCopyKey) {
    folioWallpaperOriginalFile(context, key).delete()
    if (wallpaperCopyKeyFor(context.resources.configuration) == key) {
        refreshSystemWallpaperCopy(context, key)
    } else {
        systemWallpaperCopyFile(context, key).delete()
        SystemWallpaperCache.changed(null)
        for (other in WallpaperCopyKey.values()) if (other != key) loadSystemWallpaperCopy(context, other)
    }
    FolioWallpaperState.bump()
}
