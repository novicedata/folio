package com.novicedata.twin

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Samsung's badge warehouse (27.b.8.11.47): the counts One UI Home draws for an app's icon.
 *
 * Twin's badges used to come only from the notifications still sitting in the shade
 * ([IslandListenerService]), so an app whose unread pile lives inside the app itself — KakaoTalk
 * with 173 unread messages and three notifications in the shade — showed 3, and swiping those
 * three away took the badge with them although nothing had been read. The number One UI shows
 * does not come from the shade at all: Samsung keeps one row per app in its BadgeProvider
 * (`com.sec.android.provider.badge`), and the app itself writes its own total there — KakaoTalk
 * declares both the read and the write permission for it. One UI reads that row and draws it.
 *
 * Whether a third-party launcher may read the warehouse is unproven — the read permission is one
 * any app may declare, and the address and columns are known, but no launcher is on record having
 * read it — so this is a probe with a fallback, not a switch of source: the provider's count
 * replaces the tally where it answers, and where it refuses or says nothing the tally stands
 * exactly as it stood, so a phone the warehouse stays shut on sees no change at all. The probe's
 * answer goes in the diagnostics trail as one line, so the device can say which it was.
 *
 * The provider is package-wide, so a Dual Messenger or work-profile copy cannot be told apart
 * there: its count lands on the bare package key only, and a profile copy keeps its tally.
 * "Clear Badges When Opened" is untouched — it stays off unless the owner turns it on — and
 * Clear Badge (an app's long-press menu) keeps working on a provider count by remembering what
 * was showing, the way it remembers the notifications it cleared.
 *
 * Only counts are kept. No notification's text, sender or anything else is read here.
 */
internal object SamsungBadges {
    /** The warehouse's address, and the alias the provider is also named by: the first is the one
     *  the write path and the device logs show, the second is tried when the first answers nothing. */
    private val badgeUri by lazy { Uri.parse("content://com.sec.badge/apps") }
    private val badgeUriAlias by lazy { Uri.parse("content://com.sec.android.provider.badge/badge") }

    private const val COLUMN_PACKAGE = "package"
    private const val COLUMN_COUNT = "badgecount"
    private const val KAKAO_TALK = "com.kakao.talk"

    /** What the probe found: nothing asked yet, read, refused, or answered with no rows. */
    internal enum class Probe { UNREAD, READ, DENIED, EMPTY }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()

    private val countsMutable = MutableStateFlow(emptyMap<String, Int>())
    /** The provider's counts by package, as last read; empty until the first read lands. */
    val counts: StateFlow<Map<String, Int>> = countsMutable.asStateFlow()

    private val probeMutable = MutableStateFlow(Probe.UNREAD)
    /** What the probe found; read by the diagnostics line, not by the badge drawing. */
    val probe: StateFlow<Probe> = probeMutable.asStateFlow()

    private val clearedMutable = MutableStateFlow(emptyMap<String, Int>())
    /** What Clear Badge saw, by package: a provider count at or below it stays hidden. */
    val cleared: StateFlow<Map<String, Int>> = clearedMutable.asStateFlow()

    private var appContext: Context? = null
    private var started = false

    private val observer by lazy {
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = refreshAsync()
        }
    }

    /** Starts watching the warehouse; safe to call twice, and cheap to call from anywhere. */
    @Synchronized
    fun start(context: Context) {
        if (started) return
        started = true
        appContext = context.applicationContext
        runCatching { appContext?.contentResolver?.registerContentObserver(badgeUri, true, observer) }
        refresh(context)
    }

    /** Stops watching; the last read counts stay until the next start reads them again. */
    @Synchronized
    fun stop(context: Context) {
        if (!started) return
        started = false
        runCatching { context.applicationContext.contentResolver.unregisterContentObserver(observer) }
    }

    /** Reads the warehouse again, off the main thread; safe to call as often as the triggers fire. */
    fun refresh(context: Context) {
        scope.launch { refreshNow(context.applicationContext) }
    }

    private fun refreshAsync() {
        val ctx = appContext ?: return
        scope.launch { refreshNow(ctx) }
    }

    private suspend fun refreshNow(appContext: Context) {
        refreshMutex.withLock {
            val (probe, rows) = query(appContext.contentResolver)
            countsMutable.value = rows
            probeMutable.value = probe
            clearedMutable.value = pruneCleared(clearedMutable.value, rows)
            logProbe(probe, rows)
        }
    }

    /**
     * The warehouse read whole: the first address that answers wins, a refusal is a refusal, and
     * anything else is no rows. A cursor without the two columns is the warehouse answering in a
     * shape this build does not know, which is no rows too — the tally stands either way.
     */
    private fun query(resolver: ContentResolver): Pair<Probe, Map<String, Int>> {
        var sawDenial = false
        for (uri in listOf(badgeUri, badgeUriAlias)) {
            val cursor = try {
                resolver.query(uri, arrayOf(COLUMN_PACKAGE, COLUMN_COUNT), null, null, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                sawDenial = true
                continue
            } catch (e: Exception) {
                Diagnostics.caught("Samsung badges query", e, rethrowCancellation = false)
                continue
            } ?: continue
            cursor.use {
                val pkgCol = it.getColumnIndex(COLUMN_PACKAGE)
                val countCol = it.getColumnIndex(COLUMN_COUNT)
                if (pkgCol < 0 || countCol < 0) return Probe.EMPTY to emptyMap()
                val rows = mutableMapOf<String, Int>()
                while (it.moveToNext()) {
                    val pkg = it.getString(pkgCol) ?: continue
                    rows[pkg] = it.getInt(countCol)
                }
                return if (rows.isEmpty()) Probe.EMPTY to emptyMap() else Probe.READ to rows
            }
        }
        return (if (sawDenial) Probe.DENIED else Probe.EMPTY) to emptyMap()
    }

    /** The probe's answer, one line in the diagnostics trail, once per distinct answer. */
    private var lastProbeLine: String? = null

    private fun logProbe(probe: Probe, rows: Map<String, Int>) {
        val line = when (probe) {
            Probe.UNREAD -> return
            Probe.READ -> "Samsung badges: read ${rows.size} rows, com.kakao.talk ${rows[KAKAO_TALK] ?: "no row"}"
            Probe.DENIED -> "Samsung badges: denied"
            Probe.EMPTY -> "Samsung badges: no rows"
        }
        if (line == lastProbeLine) return
        lastProbeLine = line
        Diagnostics.event(line)
    }

    /**
     * The badge counts Home draws: a Samsung provider count replaces the notification tally for its
     * package — the provider holds the app's own total, the tally only what is still sitting in the
     * shade — and a package the provider says nothing about keeps its tally. A provider count of 0
     * is the app saying it has nothing unread, so it clears the tally too. Profile copies (a key
     * with "@") keep their tally: the provider is package-wide and cannot tell the copies apart.
     * [cleared] is what Clear Badge saw: a provider count at or below it stays hidden until it
     * rises past it, the way a cleared notification stays hidden until a new one arrives.
     */
    fun mergeCounts(posted: Map<String, Int>, provider: Map<String, Int>, cleared: Map<String, Int>): Map<String, Int> {
        if (provider.isEmpty()) return posted
        val out = posted.toMutableMap()
        for ((pkg, count) in provider) {
            val seen = cleared[pkg] ?: 0
            if (count <= 0 || count <= seen) out.remove(pkg) else out[pkg] = count
        }
        return out
    }

    /** A provider count is exact — the app's own total — so its key never shows a dot. */
    fun mergeDots(postedDots: Set<String>, provider: Map<String, Int>): Set<String> =
        if (provider.isEmpty()) postedDots else postedDots.filterNot { (provider[it] ?: 0) > 0 }.toSet()

    /** A cleared entry lives only while the provider still says something unread at or below what was cleared. */
    internal fun pruneCleared(cleared: Map<String, Int>, provider: Map<String, Int>): Map<String, Int> =
        cleared.filter { (pkg, seen) -> (provider[pkg] ?: 0) in 1..seen }

    /**
     * Clear Badge (an app's long-press menu) on a provider count: remember what was showing, so the
     * badge stays away until the count rises past it. A count the provider does not hold needs no
     * remembering — its badge already comes from the tally Clear Badge clears.
     */
    fun noteCleared(packageName: String) {
        val count = counts.value[packageName] ?: return
        if (count <= 0) return
        clearedMutable.value = clearedMutable.value + (packageName to count)
    }
}
