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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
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
 * Folio's own. There is no setting for this: the copy is read when Home starts, again whenever Android says the
 * wallpaper's colors changed, and again each time Home comes back, and a read that fails (no All files access, a
 * live wallpaper, an unreadable picture) simply leaves the previous copy, or no copy, in place.
 */

private const val SYSTEM_WALLPAPER_COPY_FILE = "system-wallpaper-copy.jpg"

/**
 * The copy as currently kept, shared the way [LauncherBackgroundCache] shares Folio's own background: a decoded
 * bitmap, what it is a picture of, and a revision everything drawing it keys on. Never recycled here either: a
 * canvas may still be drawing it when it is replaced, so letting go of the reference is what frees it.
 */
internal object SystemWallpaperCache {
    @Volatile var bitmap: Bitmap? = null
    @Volatile var identity: String? = null
    val revision = mutableIntStateOf(0)

    fun changed(bitmap: Bitmap?, identity: String? = null) {
        this.bitmap = bitmap
        this.identity = identity
        revision.intValue++
    }
}

/** The one file the copy is kept in, so a cold start has the picture before any binder call is made. */
internal fun systemWallpaperCopyFile(context: Context) = File(context.filesDir, SYSTEM_WALLPAPER_COPY_FILE)

/** What the file on disk currently is, so a stale decode is never mistaken for the copy now kept. */
private fun systemWallpaperCopyToken(context: Context): String? {
    val file = systemWallpaperCopyFile(context)
    if (!file.isFile) return null
    return "${file.lastModified()}-${file.length()}"
}

/**
 * The copy, without asking Android for anything: the one in memory when it is the file's, otherwise the file
 * decoded. A decode that finishes after the file was replaced underneath it is handed back to its caller but not
 * installed as the shared copy, the same guard [loadLauncherBackground] keeps. Null when no copy has been kept yet.
 */
internal fun loadSystemWallpaperCopy(context: Context): Bitmap? {
    val token = systemWallpaperCopyToken(context)
    SystemWallpaperCache.bitmap?.let {
        if (!it.isRecycled && (token == null || SystemWallpaperCache.identity == token)) return it
    }
    if (token == null) return null
    val startingRevision = SystemWallpaperCache.revision.intValue
    val decoded = runCatching { BitmapFactory.decodeFile(systemWallpaperCopyFile(context).absolutePath) }.getOrNull()
        ?: return null
    if (SystemWallpaperCache.revision.intValue == startingRevision &&
        systemWallpaperCopyToken(context) == token
    ) SystemWallpaperCache.changed(decoded, token)
    return decoded
}

private val copyWriteLock = Any()

/**
 * Reads Android's wallpaper again and keeps it, replacing the copy only when the read succeeds: a refused or
 * impossible read (no access, a live wallpaper) leaves what was there, so the background never goes blank because
 * a refresh failed. Off the main thread: [loadPhoneWallpaper] is a binder call and a decode.
 */
internal fun refreshSystemWallpaperCopy(context: Context): Bitmap? = synchronized(copyWriteLock) {
    val bitmap = loadPhoneWallpaper(context)?.asAndroidBitmap()
        ?: return@synchronized SystemWallpaperCache.bitmap
    if (bitmap !== SystemWallpaperCache.bitmap) {
        storeSystemWallpaperCopy(context, bitmap)
        SystemWallpaperCache.changed(bitmap, systemWallpaperCopyToken(context))
    }
    bitmap
}

/** Writes the copy beside its final name and moves it over, so a reader never meets a half-written file. */
private fun storeSystemWallpaperCopy(context: Context, bitmap: Bitmap): Boolean {
    val target = systemWallpaperCopyFile(context)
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
    LaunchedEffect(context, access, version) {
        if (access) withContext(Dispatchers.IO) { refreshSystemWallpaperCopy(context) }
    }
}
