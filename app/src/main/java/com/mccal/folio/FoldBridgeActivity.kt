package com.mccal.folio

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.lang.ref.WeakReference

/**
 * Keeps the phone awake when folding from Home.
 *
 * One UI's folding policy sends the phone to sleep when the top task is Home/Recents, even with
 * "Continue apps on cover screen: Always". While the hinge starts closing, Folio puts this invisible,
 * ordinary activity on top; the fold then counts as an app continuing to the cover screen. As soon
 * as the cover display takes over, it finishes and Home shows on the cover, still awake. It also
 * finishes if the fold is abandoned.
 */
class FoldBridgeActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val giveUp = Runnable { finishQuietly("timeout") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Invisible and edge to edge with the status bar hidden, like Home underneath, so the cover
        // screen doesn't flash a status bar (or hide the island) while this helper is on top.
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        }
        instance = WeakReference(this)
        if (!wanted) { finishQuietly("cancelled before start"); return }
        handler.postDelayed(giveUp, TIMEOUT_MS)
        applySnapshot()
    }

    private var shotView: android.widget.ImageView? = null

    /**
     * Shows the still of Home captured as closing started, full-bleed, so this window crosses to the cover
     * carrying a picture — the way an ordinary app's window crosses with its last frame in it — instead of
     * crossing empty, which the cover showed as a black field (worst at the bottom) for the length of the
     * crossing. The wallpaper painted into the window background stays as the fallback underneath for the
     * folds where no still was captured.
     */
    private fun applySnapshot() {
        val bitmap = FoldBridgeShot.bitmap?.takeUnless { it.isRecycled } ?: return
        val view = shotView ?: android.widget.ImageView(this).apply {
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            shotView = this
            setContentView(this)
        }
        view.setImageBitmap(bitmap)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!newConfig.fitsRegularHomeLayout()) {
            // On the cover now: hand back to Home after the switch settles.
            applySnapshot()
            paintCoverWallpaper()
            handler.removeCallbacks(giveUp)
            handler.postDelayed({ finishQuietly("cover") }, HANDOFF_MS)
        }
    }

    /**
     * While this helper holds the top spot on the cover, its window is transparent, so what shows is the
     * switch's own black field wherever Home's first cover frame has not landed yet — seen on device as a
     * black band, last at the bottom, for the length of the handoff hold. Painting the cover's kept
     * wallpaper copy into the window background makes the hold show the same picture Home is about to
     * draw, so the handover has no visible seam. The copy is already decoded in memory for Home; when no
     * copy is kept at all, the real wallpaper shows through instead.
     */
    private fun paintCoverWallpaper() {
        if (!wallpaperCopyKept(this)) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            return
        }
        SystemWallpaperCache.bitmapFor(WallpaperDisplay.COVER)?.let {
            window.setBackgroundDrawable(CoverWallpaperDrawable(it))
            return
        }
        Thread {
            val loaded = runCatching { loadSystemWallpaperCopy(this, WallpaperDisplay.COVER) }.getOrNull()
            if (loaded != null) handler.post {
                if (!isFinishing && !isDestroyed) window.setBackgroundDrawable(CoverWallpaperDrawable(loaded))
            }
        }.start()
    }

    // Any touch means the person is using the phone half-open: get out of the way.
    override fun onResume() { super.onResume(); if (!wanted) finishQuietly("cancelled") }

    override fun onUserInteraction() = finishQuietly("touch")

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (instance.get() === this) instance.clear()
        // The still was for this crossing only; the next fold captures a fresh one.
        FoldBridgeShot.bitmap = null
        super.onDestroy()
    }

    private fun finishQuietly(reason: String) {
        wanted = false
        if (isFinishing) return
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    companion object {
        private const val TAG = "FolioFold"
        private const val TIMEOUT_MS = 2_500L
        private const val HANDOFF_MS = 220L
        private var instance = WeakReference<FoldBridgeActivity>(null)
        /** Set by start(), cleared by cancel(): an activity created after cancel finishes at once. */
        @Volatile private var wanted = false

        fun start(context: Context) {
            wanted = true
            if (instance.get()?.isFinishing == false) return
            val options = ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle()
            runCatching {
                context.startActivity(Intent(context, FoldBridgeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION), options)
            }.onFailure { Log.w(TAG, "bridge failed", it) }
        }

        fun cancel() { wanted = false; instance.get()?.finishQuietly("reopened") }

        /** Called by the capture when a still of Home lands while this helper is already up. */
        fun onSnapshotReady() { instance.get()?.let { it.handler.post { it.applySnapshot() } } }
    }
}

/** The still picture of Home the bridge carries across the fold, captured as closing starts (see FoldTransitionHost). Memory only, never saved, dropped when the bridge goes away. */
internal object FoldBridgeShot {
    @Volatile var bitmap: android.graphics.Bitmap? = null
}

/** The kept wallpaper copy as a window background, placed exactly as Home places it (see drawLauncherBackground): cover, centred vertically, across the spare width at the parallax position. */
private class CoverWallpaperDrawable(private val bitmap: android.graphics.Bitmap) : android.graphics.drawable.Drawable() {
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    override fun draw(canvas: android.graphics.Canvas) {
        if (bitmap.isRecycled || bounds.width() <= 0 || bounds.height() <= 0) return
        val sourceAspect = bitmap.width.toFloat() / bitmap.height
        val destinationAspect = bounds.width().toFloat() / bounds.height()
        val sourceWidth: Int
        val sourceHeight: Int
        if (sourceAspect > destinationAspect) {
            sourceHeight = bitmap.height
            sourceWidth = (sourceHeight * destinationAspect).toInt().coerceIn(1, bitmap.width)
        } else {
            sourceWidth = bitmap.width
            sourceHeight = (sourceWidth / destinationAspect).toInt().coerceIn(1, bitmap.height)
        }
        val fraction = WallpaperPlacement.fraction
        val src = android.graphics.Rect(
            ((bitmap.width - sourceWidth) * fraction).toInt(), (bitmap.height - sourceHeight) / 2,
            ((bitmap.width - sourceWidth) * fraction).toInt() + sourceWidth, (bitmap.height - sourceHeight) / 2 + sourceHeight)
        canvas.drawBitmap(bitmap, src, bounds, paint)
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { paint.colorFilter = filter }
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
}
