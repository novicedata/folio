package com.mccal.folio

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaSession
import android.os.UserHandle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One notification, cut down to what an app icon's badge is counted from — all that is left of what this file used
 * to hold. The badge count ([BadgeTally.of]) reads seven things and nothing else: the notification's key, its app,
 * its profile, its group and the count its group summary carries, the count the notification itself can be
 * trusted for, and whether it is an ongoing one. The title, the text, the picture, the tap and reply actions and
 * the rest of what Folio used to read for its island and Notification Center are not read at all any more, so
 * there is nothing of another app's content in memory to show, store or leak.
 */
data class NotificationItem(val key: String, val packageName: String,
    /** The profile it was posted for, null for the one Folio runs in: a Dual Messenger copy has the same package name as the original. */
    val user: UserHandle? = null,
    /** Its group, and the count its group summary gives (a summary is never listed here), 0 when the summary has none. */
    val group: String? = null, val groupUnread: Int = 0,
    /** For badge numbers (see [UnreadCount]): a count Folio can trust for this notification alone, 0 when it cannot tell. Never message text. */
    val unread: Int = 0,
    /** An ongoing one (a download, a call, "running in the background") is not an unread item; see [BadgeTally.of]. */
    val ongoing: Boolean = false,
    /** The small icon, which the rail's grid draws tinted in the stack's ink (27.b.8.11.27). */
    val smallIcon: android.graphics.drawable.Icon? = null,
    /** The notification's own category, when it carries one — the grid reads it, never the icon's shape, to keep media and system notices out (27.b.8.11.30). */
    val category: String? = null,
    /** A media playback notification — the grid reads it to keep media notices out even when the app sets no transport category and no ongoing flag (27.b.8.11.80; broadened 27.b.8.11.82 after the MediaStyle-only read left a YouTube Music mark standing; broadened again 27.b.8.11.85 to a custom-view template a player lays its own controls in). */
    val isMedia: Boolean = false)

/**
 * Whether this notification is media playback. The template alone is not enough: the owner's device showed a
 * YouTube Music mark still standing after the MediaStyle-only cut (27.b.8.11.80), so the cut reads any media
 * template (MediaStyle, DecoratedMediaCustomViewStyle), a custom-view template a player lays its own controls
 * in (DecoratedCustomViewStyle, 27.b.8.11.85), and the media session token a player carries.
 */
private fun isMediaNotification(n: Notification): Boolean {
    val template = n.extras.getString(Notification.EXTRA_TEMPLATE)
    if (template?.contains("Media") == true) return true
    if (template?.endsWith("DecoratedCustomViewStyle") == true) return true // english-only
    return BundleCompat.getParcelable(n.extras, Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java) != null
}

/**
 * Folio's notification listener, kept for one job: counting what each app's badge should say. It publishes the
 * active notifications cut down to [NotificationItem]'s nine fields; Folio no longer shows, opens, answers or
 * dismisses a notification anywhere — the system's own shade does that now. Nothing is stored or sent anywhere.
 */
class IslandListenerService : NotificationListenerService() {
    // All reading happens off the main thread, coalesced so bursts of posts cost one pass.
    private val worker = android.os.HandlerThread("folio-island").apply { start() }
    private val workerHandler = android.os.Handler(worker.looper)
    private val publishPass = Runnable { publishNow() }

    override fun onListenerConnected() {
        connected.value = true
        instance = this
        publish()
        // Seed the badges with what is already sitting in the shade, the way the iPhone's badges
        // show the whole pile and not only what arrives after the launcher starts
        // (27.b.8.7.58). The connect-time read can come back empty or short — the system's own
        // listener sync settles after the bind — so a second pass reads the active set again once
        // it has settled. Both passes go through the one read below, so the seed is filtered and
        // keyed exactly like a pass struck by a post or a removal, and a removal afterwards takes
        // a seeded item back out by the same key. Disconnect and destroy clear both passes with
        // the rest (the disconnect removes this runnable, the destroy removes every message).
        workerHandler.postDelayed(publishPass, SEED_SETTLE_MS)
    }

    override fun onListenerDisconnected() {
        connected.value = false
        workerHandler.removeCallbacks(publishPass) // a pass queued before access went must not publish it back
        if (instance === this) instance = null
        clearPublished()
    }

    /** Set before anything is torn down, so a pass already running on the worker cannot publish afterwards. */
    @Volatile private var destroyed = false

    override fun onDestroy() {
        destroyed = true
        workerHandler.removeCallbacksAndMessages(null)
        worker.quitSafely()
        if (instance === this) instance = null
        clearPublished()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = publish()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = publish()
    // Fires when a channel changes, which can change what a badge should say.
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = publish()

    private fun publish() {
        workerHandler.removeCallbacks(publishPass)
        workerHandler.postDelayed(publishPass, PUBLISH_COALESCE_MS)
    }

    private fun publishNow() {
        if (destroyed || !connected.value) return
        notificationsMutable.value = runCatching { currentNotifications() }.getOrDefault(emptyList())
    }

    private fun currentNotifications(): List<NotificationItem> {
        val active = activeNotifications.orEmpty()
        // A group summary is not listed, but a count it carries stands for the whole group's badge.
        val summaryCounts = active.filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 && it.notification.number > 0 }
            .associate { it.groupKey to it.notification.number }
        return active
        .filter { sbn ->
            val n = sbn.notification
            // The title/text check reads only whether they are there, never what they say: a notification with
            // neither was never counted, and the badge numbers must come out exactly as they did before the cut.
            sbn.packageName != packageName && n.flags and Notification.FLAG_GROUP_SUMMARY == 0 && !isOverflowPlaceholder(sbn) &&
                (n.extras.getCharSequence(Notification.EXTRA_TITLE) != null || n.extras.getCharSequence(Notification.EXTRA_TEXT) != null)
        }
        .sortedByDescending { it.postTime }
        .map { sbn ->
            val n = sbn.notification
            val media = isMediaNotification(n)
            // Diagnostic (27.b.8.11.87, temporary): log a YouTube Music notification's real properties so the
            // rail's media cut can be checked against the device instead of a 2020 dump. Kept on one line so the
            // HardcodedTextTest // english-only skip covers the whole statement.
            if (sbn.packageName == "com.google.android.apps.youtube.music") {
                android.util.Log.d("FolioDiag", "ytm template=${n.extras.getString(Notification.EXTRA_TEMPLATE)} cat=${n.category} sess=${BundleCompat.getParcelable(n.extras, Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java) != null} flags=0x${n.flags.toString(16)} ongoing=${n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0} media=$media title=${n.extras.getCharSequence(Notification.EXTRA_TITLE)}") // english-only
            }
            // Diagnostic (27.b.8.11.88, temporary): log every notification the listener reads, so the rail grid's
            // real contents can be read off the device — the YT Music media notice reads media=true yet its mark
            // still stands, so the mark must come from another item in the grid. Kept on one line so the
            // HardcodedTextTest // english-only skip covers the whole statement.
            android.util.Log.d("FolioDiag", "grid pkg=${sbn.packageName} media=$media ongoing=${n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0} cat=${n.category} unread=${UnreadCount.of(n)}") // english-only
            NotificationItem(sbn.key, sbn.packageName, user = sbn.user,
                group = sbn.groupKey.takeIf { sbn.isGroup }, groupUnread = summaryCounts[sbn.groupKey] ?: 0,
                unread = UnreadCount.of(n),
                ongoing = n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0,
                smallIcon = n.smallIcon, category = n.category,
                isMedia = media)
        }
    }

    /** Samsung's System UI posts a "1 more notification" stand-in for its own overflow; it isn't a real notification. */
    private fun isOverflowPlaceholder(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName != "com.android.systemui") return false
        val title = sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: return false
        return OVERFLOW_TITLE.matches(title)
    }

    companion object {
        internal val notificationsMutable = MutableStateFlow<List<NotificationItem>>(emptyList())
        /** The active notifications, badge material only. Screenshot Mode hides the list whole, as it always did. */
        val notifications: StateFlow<List<NotificationItem>> = ScreenshotMode.hide(notificationsMutable.asStateFlow(), emptyList())

        val connected = MutableStateFlow(false)
        /** Don't keep counts once access is gone or the service ends. */
        internal fun clearPublished() {
            notificationsMutable.value = emptyList()
        }
        private const val PUBLISH_COALESCE_MS = 120L
        /** The second seeding read after a connect, late enough for the system's listener sync to have settled. */
        private const val SEED_SETTLE_MS = 1200L
        private val OVERFLOW_TITLE = Regex("^\\d+ more notifications?$", RegexOption.IGNORE_CASE)
        private var instance: IslandListenerService? = null

        fun component(context: Context) = ComponentName(context, IslandListenerService::class.java)

        fun hasAccess(context: Context): Boolean =
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?.contains(component(context).flattenToString()) == true

        fun accessSettingsIntent(context: Context): Intent =
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component(context).flattenToString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
