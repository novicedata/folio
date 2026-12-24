package com.novicedata.twin

/**
 * Which page a Home button press lands on. Pressed while Twin is already in front with nothing open on top, it goes to
 * the first Home page, like other launchers (a Focus with its own Home page, [focusPage], wins). Pressed from an app, or
 * with a sheet, menu, Spotlight or edit mode open, it keeps today's behavior: the Focus page, else the page you were on,
 * else [lastHomePage]. Closing what is open is the whole job of that press.
 */
internal fun homePressPage(
    alreadyInFront: Boolean, somethingOpen: Boolean, focusPage: Int?, currentPage: Int, homePages: Int, lastHomePage: Int,
): Int {
    if (homePages <= 0) return 0
    if (focusPage != null) return focusPage
    if (alreadyInFront && !somethingOpen) return 0
    return currentPage.takeIf { it in -1 until homePages } ?: lastHomePage.coerceIn(0, homePages - 1)
}

/** One selection during the handoff back to Home. Only completed icon clicks enter here.
 * Focus can precede resume, or arrive later as the system finishes the Home gesture. */
internal class HomeReturnLaunch {
    private var returning = false
    private var resumed = false
    private var pending: (() -> Unit)? = null

    fun begin() {
        returning = true
        resumed = false
    }

    fun select(launch: () -> Unit) {
        if (!returning) launch()
        else if (pending == null) pending = launch
    }

    fun resumed(hasFocus: Boolean) {
        resumed = true
        if (hasFocus) focused()
    }

    fun focused() {
        if (!returning || !resumed) return
        val launch = pending
        cancel()
        launch?.invoke()
    }

    fun cancel() {
        pending = null
        returning = false
        resumed = false
    }
}
