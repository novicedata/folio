package com.mccal.folio

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset

internal class ZeroPaddingWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(context: Context, appWidgetId: Int,
        appWidget: AppWidgetProviderInfo): AppWidgetHostView =
        ZeroPaddingWidgetHostView(context)

    /** An app that provides widgets was updated or removed: its widgets go blank and come back, or stay "unavailable". */
    override fun onProvidersChanged() {
        super.onProvidersChanged()
        Diagnostics.event("Widget providers changed") // english-only
        WidgetShapeRefresh.noteProvidersChanged()
    }
}

internal class ZeroPaddingWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private var providerOwnsVerticalGesture = false
    /**
     * Held while the stand this view is in is still travelling (the unfolded workspace's word,
     * 27.b.8.11.12): a size struck mid-travel is an in-between measure, and a provider handed
     * one redraws for a size the widget never rests at — the gallery's story frame the owner
     * saw on the move, where the settled size draws its plain rectangle. While held, a size
     * change is only remembered; the release publishes the size the view rests at, once.
     * Nothing holds a view the word never reaches — Home's tiles and the folded page never
     * hear it — so their sizes are published the moment they are struck, as they always were.
     */
    private var sizePublishHeld = false
    private var sizePublishPending = false

    internal fun setSizePublishHeld(held: Boolean) {
        if (sizePublishHeld == held) return
        sizePublishHeld = held
        if (!held && sizePublishPending) scheduleSizePublication()
    }

    // TEMPORARY (27.b.8.11.14): the frame inquiry's measure — the last size word this host
    // put in the trail, so a run of identical readings is noted once (see reportSize).
    private var lastSizeReport: String? = null

    private val publishCurrentSize = Runnable {
        if (!isAttachedToWindow || appWidgetId < 0 || width <= 0 || height <= 0) return@Runnable
        val density = resources.displayMetrics.density
        val published = publishExactWidgetSize(this, width / density, height / density)
        reportSize(published)
    }

    /**
     * TEMPORARY (27.b.8.11.14): the frame inquiry's measure. Every size this host is about
     * to stand at is noted once per change — the window it stands in, the view's own measure,
     * the hold's word as the publication ran (a held word on a published line is the race
     * the inquiry is watching for), and whether the options were sent or already stood — so
     * one reading on the device in each stand settles what a provider is told here against
     * what the folded page tells it. Removed, with the strike measure in TodayView, when
     * the frame's cause is struck. (english-only trail)
     */
    private fun reportSize(published: Boolean) {
        val density = resources.displayMetrics.density
        val w = width / density
        val h = height / density
        if (w <= 0f || h <= 0f) return
        val config = resources.configuration
        val line = "Widget size: id=$appWidgetId win=${config.screenWidthDp}x${config.screenHeightDp}" +
            (if (config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) "L" else "P") +
            " view=${diagDp(w)}x${diagDp(h)} held=$sizePublishHeld published=$published" +
            " opts=${w.toInt()}x${h.toInt()} sizes=${diagDp(w)}x${diagDp(h)}"
        if (line == lastSizeReport) return
        lastSizeReport = line
        Diagnostics.event(line)
    }

    init {
        addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left > 0 && bottom - top > 0 && (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop)) {
                scheduleSizePublication()
            }
        }
    }

    /**
     * The view Android shows when a widget's content cannot be drawn (the provider's views failed to inflate, or its process was gone): the
     * "can't load widget" a person sees. Noted in the trail with the providing app and the widget's size, so a report says which widget and when.
     */
    override fun getErrorView(): android.view.View {
        Diagnostics.event("Widget ${appWidgetId} (${appWidgetInfo?.provider?.packageName ?: "not bound"}) could not be drawn at " + // english-only
            "${(width / resources.displayMetrics.density).toInt()}×${(height / resources.displayMetrics.density).toInt()} dp")
        return super.getErrorView()
    }

    override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(appWidgetId, info)
        setPadding(0, 0, 0, 0)
        scheduleSizePublication()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scheduleSizePublication()
    }

    override fun onSizeChanged(widthPx: Int, heightPx: Int, oldWidthPx: Int, oldHeightPx: Int) {
        super.onSizeChanged(widthPx, heightPx, oldWidthPx, oldHeightPx)
        if (appWidgetId < 0 || widthPx <= 0 || heightPx <= 0) return
        // Avoid provider IPC inside a View/Compose layout callback. Coalesce size publication
        // until after the current layout pass finishes.
        scheduleSizePublication()
    }

    override fun onDetachedFromWindow() {
        if (providerOwnsVerticalGesture) parent?.requestDisallowInterceptTouchEvent(false)
        providerOwnsVerticalGesture = false
        removeCallbacks(publishCurrentSize)
        super.onDetachedFromWindow()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Compose's Home column is vertically scrollable too. Give a provider's
                // ListView/ScrollView the uninterrupted native stream when DOWN hit that
                // content. The common pager observes Initial events before AndroidView, so
                // a horizontal swipe can still claim its axis and cancel this stream.
                providerOwnsVerticalGesture = nativeWidgetConsumesVerticalGesture(
                    this,
                    Offset(event.rawX, event.rawY),
                )
                if (providerOwnsVerticalGesture) parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (providerOwnsVerticalGesture) parent?.requestDisallowInterceptTouchEvent(false)
                providerOwnsVerticalGesture = false
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun scheduleSizePublication() {
        if (sizePublishHeld) {
            sizePublishPending = true
            return
        }
        sizePublishPending = false
        removeCallbacks(publishCurrentSize)
        post(publishCurrentSize)
    }
}

internal fun exactWidgetSizeOptions(widthDp: Float, heightDp: Float) = Bundle().apply {
    val width = widthDp.coerceAtLeast(1f)
    val height = heightDp.coerceAtLeast(1f)
    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width.toInt())
    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, width.toInt())
    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height.toInt())
    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height.toInt())
    putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(width, height)))
}

/** Whether the options were sent (false when they already stood as struck, or could not be read). */
private fun publishExactWidgetSize(view: AppWidgetHostView, widthDp: Float, heightDp: Float): Boolean {
    if (view.appWidgetId < 0) return false
    val options = exactWidgetSizeOptions(widthDp, heightDp)
    val current = runCatching { AppWidgetManager.getInstance(view.context).getAppWidgetOptions(view.appWidgetId) }.getOrNull() ?: return false
    val sameBounds = listOf(
        AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
        AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
        AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
        AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
    ).all { current.getInt(it) == options.getInt(it) }
    val currentSizes = current.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
    val nextSizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
    if (sameBounds && currentSizes == nextSizes) return false
    runCatching { view.updateAppWidgetOptions(options) }
    return true
}

/** One decimal place for the frame inquiry's measures (27.b.8.11.14); temporary, like them. */
internal fun diagDp(value: Float): String = String.format(java.util.Locale.US, "%.1f", value)
