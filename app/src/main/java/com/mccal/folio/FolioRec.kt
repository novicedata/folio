package com.mccal.folio

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.drawscope.ContentDrawScope

/**
 * TEMPORARY (27.b.8.7.35): recording counters for the optimisation pass-seven follow-up —
 * read them with adb logcat -d -s FolioRec:*. Remove this whole file and its hooks (the
 * three onDraw lambdas below, the plate node's note, the library overlay's probe and loop)
 * once the re-arm's trigger is struck.
 *
 * The pass-seven trace put the slow library state's bill on a full-window backdrop
 * recording struck about once a frame inside prepareTree, but a trace cannot say WHICH
 * window-sized layer is being recorded: Home's backdrop is a combination (the wallpaper
 * copy's layer and the pager's layer, joined by rememberCombinedBackdrop), the frost
 * plate is a third window-sized layer of Folio's own, and a consumer sampling the
 * combination re-strikes its work whichever half moved. The survey before it counted the
 * pager's layer alone and found no recordings in scroll frames — a different layer of
 * the same combination, so the two readings never contradicted each other; they just
 * never separated the candidates. These counters do: each is struck exactly where its
 * layer's recording is struck (the backdrop's onDraw for the library-made layers, the
 * plate node's own record branch for the plate), so the device log names the layer.
 *
 * The cost is one counter and one clock read per recording — nothing against the
 * recording itself — and one log line a second, struck by the library overlay's loop
 * while the library stands. A layer that stands quiet for [ARM_GAP_MS] or more and then
 * records again is a re-arm: the moment is struck as an ARM line at once, carrying the
 * overlay's reading of the inputs at that moment (the pager's page and travel, the
 * posture, the wallpaper copy's revision, the entry's progress), so what re-arms a
 * recording can be read off the device instead of guessed at.
 *
 * Two more counters ride along since 27.b.8.7.37: the dock's own layer (which the
 * library's ground samples since that build, so its recordings are the ground's business
 * too), counted the same way, and the frost plate's screen draws — every draw of the
 * plate's node, struck or composited — so the plate's freeze can be read off the same
 * line: plateDraw against plate separates "the node still draws" from "the node still
 * re-strikes the whole window's field".
 */
internal object FolioRecCounters {
    /** The library overlay's reading of the standing inputs, set while the library stands. */
    @Volatile var inputProbe: (() -> String)? = null

    private class Counter {
        @Volatile var count = 0L
        @Volatile var lastMs = 0L
        /** The count the last flush read; only the overlay's loop touches it. */
        var flushedCount = 0L
    }

    private val wallpaper = Counter()
    private val pager = Counter()
    private val plate = Counter()
    private val body = Counter()
    private val dock = Counter()
    /** The plate node's draws, struck or composited alike (27.b.8.7.37): a plain count,
     *  never an ARM — a draw is not a recording. */
    private val plateDraw = Counter()

    private val armEvents = ArrayDeque<String>()

    private fun note(counter: Counter, name: String, extra: String) {
        val now = SystemClock.uptimeMillis()
        val last = counter.lastMs
        counter.count++
        counter.lastMs = now
        if (last != 0L && now - last >= ARM_GAP_MS) {
            val probe = try { inputProbe?.invoke() ?: "no probe" } catch (t: Throwable) { "probe failed" }
            synchronized(armEvents) {
                armEvents.addLast("ARM $name gap=${now - last}ms $extra| $probe")  // english-only
                while (armEvents.size > 16) armEvents.removeFirst()
            }
        }
    }

    fun noteWallpaper() = note(wallpaper, "wallpaper", "")
    fun notePager() = note(pager, "pager", "")
    fun noteBody() = note(body, "body", "")
    fun noteDock() = note(dock, "dock", "")

    /** One draw of the frost plate's node (27.b.8.7.37): counted, never armed on. */
    fun notePlateDraw() { plateDraw.count++; plateDraw.lastMs = SystemClock.uptimeMillis() }

    /** [changed] names the plate key's fields that moved (see plateKeyChanges), or "size". */
    fun notePlate(changed: String) =
        note(plate, "plate", if (changed.isEmpty()) "" else "changed=$changed ")

    /** The library started standing: rebase the per-second deltas and say so. */
    fun stands(open: Boolean, pulling: Boolean) {
        wallpaper.flushedCount = wallpaper.count
        pager.flushedCount = pager.count
        plate.flushedCount = plate.count
        body.flushedCount = body.count
        dock.flushedCount = dock.count
        plateDraw.flushedCount = plateDraw.count
        Log.i(TAG, "LIBRARY STANDS open=$open pulling=$pulling")
    }

    /** One line for the second just past: each layer's recordings in it, then the ARM lines. */
    fun flush() {
        fun delta(counter: Counter): Long {
            val struck = counter.count - counter.flushedCount
            counter.flushedCount = counter.count
            return struck
        }
        val probe = try { inputProbe?.invoke() ?: "no probe" } catch (t: Throwable) { "probe failed" }
        Log.i(TAG, "SUMMARY wallpaper=${delta(wallpaper)} pager=${delta(pager)} " +
            "plate=${delta(plate)} plateDraw=${delta(plateDraw)} body=${delta(body)} " +
            "dock=${delta(dock)} | $probe")
        val events = synchronized(armEvents) { val copy = armEvents.toList(); armEvents.clear(); copy }
        events.forEach { Log.i(TAG, it) }
    }

    private const val TAG = "FolioRec"
    private const val ARM_GAP_MS = 1000L
}

/** The wallpaper layer's record hook (27.b.8.7.35): the backdrop library's default onDraw — draw the
 *  content — with the count struck first. A stable top-level value, so the remembered backdrop
 *  never changes hands. */
internal val FolioRecWallpaperOnDraw: ContentDrawScope.() -> Unit =
    { FolioRecCounters.noteWallpaper(); drawContent() }

/** The pager layer's record hook (27.b.8.7.35): see [FolioRecWallpaperOnDraw]. */
internal val FolioRecPagerOnDraw: ContentDrawScope.() -> Unit =
    { FolioRecCounters.notePager(); drawContent() }

/** The library body's record hook (27.b.8.7.35): see [FolioRecWallpaperOnDraw]. */
internal val FolioRecBodyOnDraw: ContentDrawScope.() -> Unit =
    { FolioRecCounters.noteBody(); drawContent() }

/** The dock layer's record hook (27.b.8.7.37): see [FolioRecWallpaperOnDraw]. */
internal val FolioRecDockOnDraw: ContentDrawScope.() -> Unit =
    { FolioRecCounters.noteDock(); drawContent() }
