package com.novicedata.twin

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast

/**
 * Twin's own brief feedback ("App deleted", "Calendar is unavailable"). It used to ride the Dynamic Island, shown
 * there when the island was on screen and as a toast otherwise; the island is gone, so every notice is now
 * Android's own small pop-up, shown through this one function so the call sites stay one line each.
 *
 * A toast carries no picture, so [appIcon] draws nothing. [toastFallback] remains for existing callers.
 */
internal object TwinNotice {
    /** How long a notice stays up, for a caller that waits one out before showing the next. */
    const val NOTICE_SHOW_MS = 3_500L

    /** Shows [text] as a toast; false when Simple Mode's quiet swallowed it, as the island notice did. */
    fun show(context: Context, text: String, appIcon: Bitmap? = null, toastFallback: Boolean = true): Boolean {
        // Simple Mode shows no notices or toasts of its own accord, except to a helper in All Settings.
        if (SimpleQuiet.active && !SimpleQuiet.allSettings.value) return false
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        return true
    }
}
