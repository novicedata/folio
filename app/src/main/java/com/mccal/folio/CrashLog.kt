package com.mccal.folio

import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Local crash reports, no analytics: the last few crashes are written to Folio's private storage and nothing
 * leaves the phone unless you share a report yourself (Settings › Help › Crash Reports).
 */
internal object CrashLog {
    private const val DIR = "crashes"
    private const val KEEP = 5

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        SafeMode.onStart(app)
        Diagnostics.onStart(app)
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread, error) }
            runCatching { SafeMode.onCrash(app) }
            previous?.uncaughtException(thread, error)
        }
    }

    internal fun dir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }

    /** Folio version, phone and screen: the lines every report starts with. */
    internal fun environment(context: Context): String {
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val version = info?.versionName
        // The version code and whether this is a release build name the exact build: a crash's obfuscated stack can only be read
        // against that build's mapping, and the Folio Dev chip (build number, branch, commit) names a test build.
        val kind = if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) "debuggable" else "release"
        // Every line here is read while Folio is crashing, so none may be the reason a report is lost: a failed read leaves its part out.
        val dev = runCatching { DevBuild.load(context)?.let { " · ${DevBuild.chip(it)}" } }.getOrNull().orEmpty()
        return "Folio: $version (code ${info?.longVersionCode ?: "?"}, $kind$dev)\n" +
            "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n" +
            "Build: ${Diagnostics.buildDisplay()}\n" +
            "Screen: ${Diagnostics.screenSummary(context)}"
    }

    /** Writes one report file of [kind] and keeps only the newest few. */
    internal fun save(context: Context, kind: String, text: String) {
        val folder = dir(context)
        File(folder, "$kind-${System.currentTimeMillis()}.txt").writeText(text)
        reports(context).drop(KEEP).forEach { it.delete() }
    }

    internal fun report(context: Context, threadName: String, error: Throwable, now: LocalDateTime = LocalDateTime.now()): String =
        buildString {
            appendLine("Folio crash report")
            appendLine("Time: ${now.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)}")
            appendLine(environment(context))
            appendLine("Thread: $threadName")
            runCatching { Diagnostics.processReport() }.getOrNull()?.let { appendLine(it) }
            runCatching { Diagnostics.widgetReport() }.getOrNull()?.let { appendLine(it) }
            appendLine()
            appendLine(error.stackTraceToString())
            Diagnostics.trailText().takeIf { it.isNotBlank() }?.let { appendLine("Before it:"); append(it) }
        }

    private fun write(context: Context, thread: Thread, error: Throwable) = save(context, "crash", report(context, thread.name, error))

    /** Newest first; only report files (not the saved trail). */
    fun reports(context: Context): List<File> = dir(context).listFiles()
        ?.filter { it.name.endsWith(".txt") && it.name.substringBefore('-') in KINDS }
        ?.sortedByDescending { it.name.substringAfter('-') }.orEmpty()

    private val KINDS = setOf("crash", "exit", "restart")

    fun clear(context: Context) { reports(context).forEach { it.delete() } }

    /** Share sheet with the report text, so you choose where it goes. */
    fun shareIntent(file: File): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Folio crash report")
            .putExtra(Intent.EXTRA_TEXT, file.readText().take(60_000)), "Share crash report")
}

/**
 * Jailbreak-style Safe Mode: if Folio crashes twice within 30 seconds of starting, the next start pauses optional
 * features (without changing any settings) and asks whether to continue safely or restart normally.
 */
internal object SafeMode {
    private const val PREFS = "safe_mode"
    private const val QUICK_CRASHES = "quickCrashes"
    private const val WINDOW_MS = 30_000L
    private const val LAST_START = "lastStartWall"
    private const val EXITS_SEEN = "exitsSeenUntil"
    private var startedAt = 0L
    @Volatile var active = false
        private set

    /**
     * [exits] is how earlier processes ended, newest first; the default reads Android's record. A native crash, a freeze
     * or a failed start in the first 30 seconds counts like an uncaught exception does (see [SafeModeExits]).
     */
    fun onStart(context: Context, exits: () -> List<ExitRecord> = { SafeModeExits.read(context) }) {
        startedAt = android.os.SystemClock.elapsedRealtime()
        val prefs = context.getSharedPreferences(PREFS, 0)
        val previousStart = prefs.getLong(LAST_START, 0L)
        val seen = prefs.getLong(EXITS_SEEN, 0L)
        val all = runCatching(exits).getOrDefault(emptyList())
        val extra = SafeModeExits.quick(all, previousStart, seen, WINDOW_MS).size
        val quickCrashes = prefs.getInt(QUICK_CRASHES, 0) + extra
        val edit = prefs.edit().putLong(LAST_START, System.currentTimeMillis())
        if (all.isNotEmpty()) edit.putLong(EXITS_SEEN, maxOf(seen, all.maxOf { it.timestampMs }))
        if (extra > 0) edit.putInt(QUICK_CRASHES, quickCrashes)
        active = quickCrashes >= 2
        // Synchronously: a crash right after this returns must find the start time, the exits seen and the count on disk,
        // or a fast startup loop would never add up to two. A few small values, once per process.
        edit.commit()
    }

    fun onCrash(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, 0)
        val quick = android.os.SystemClock.elapsedRealtime() - startedAt < WINDOW_MS
        // In Safe Mode a crash, even after a long run, keeps the count at the threshold: only Restart Normally leaves it.
        val count = if (active) maxOf(prefs.getInt(QUICK_CRASHES, 0), 2) else if (quick) prefs.getInt(QUICK_CRASHES, 0) + 1 else 1
        prefs.edit().putInt(QUICK_CRASHES, count).commit()
    }

    /** Forget quick crashes after a stable run. While Safe Mode is active, only Restart Normally clears the count. */
    fun markStable(context: Context) {
        if (active) return
        if (android.os.SystemClock.elapsedRealtime() - startedAt < WINDOW_MS) return
        context.getSharedPreferences(PREFS, 0).edit().remove(QUICK_CRASHES).apply()
    }

    fun exit(context: Context) {
        context.getSharedPreferences(PREFS, 0).edit().remove(QUICK_CRASHES).commit()
        active = false
    }

    /** Settings as they apply while in Safe Mode; saved settings are untouched. */
    fun effective(state: LauncherState): LauncherState = if (!active) state else state.copy(
        appPanels = false, dockMagnify = false, tintNotifications = false, tintMedia = false, triggerActions = emptyMap(),
        foldEffect = false, widgetStacks = state.widgetStacks,
        stackRotate = false, notificationAppRow = false, pageEffect = PageEffect.NONE)
}
