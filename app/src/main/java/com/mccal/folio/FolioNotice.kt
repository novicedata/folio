package com.mccal.folio

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast

/** A button on a notice, like Undo. It runs once; the notice then goes. */
class NoticeAction(val label: String, val run: () -> Unit)

/**
 * Folio's own brief feedback ("App deleted", "Calendar is unavailable"). It used to ride the Dynamic Island, shown
 * there when the island was on screen and as a toast otherwise; the island is gone, so every notice is now
 * Android's own small pop-up, shown through this one function so the call sites stay one line each.
 *
 * A toast carries no button and no picture, so a notice's [action] is not offered here and [appIcon] draws
 * nothing: the Market's Undo for an automatic update lives on in its Updated Recently list instead (the loss the
 * owner accepted when the island went). [toastFallback] divided the island from the toast in the same way and is
 * kept only so the old call sites read as they did; there is nothing left to fall back from.
 */
internal object FolioNotice {
    /** How long a notice stays up, for a caller that waits one out before showing the next. */
    const val NOTICE_SHOW_MS = 3_500L

    /** Shows [text] as a toast; false when Simple Mode's quiet swallowed it, as the island notice did. */
    fun show(context: Context, text: String, appIcon: Bitmap? = null, action: NoticeAction? = null, toastFallback: Boolean = true): Boolean {
        // Simple Mode shows no notices or toasts of its own accord, except to a helper in All Settings.
        if (SimpleQuiet.active && !SimpleQuiet.allSettings.value) return false
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        return true
    }
}
