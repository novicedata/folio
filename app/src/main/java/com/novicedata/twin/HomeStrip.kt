package com.novicedata.twin

import androidx.annotation.StringRes

/**
 * What sits above the dock at rest: the Search button (the default, like iOS), the page dots, or nothing. The dots
 * come back for a moment while you swipe, drag the strip or edit Home, whichever is chosen, so no way to reach a page
 * is lost. Before this there was only a switch for the Search button; its old value is still written beside this one,
 * so going back to an older Twin keeps Home as it was.
 */
enum class HomeStrip(val key: String, @StringRes val label: Int) {
    SEARCH("search", R.string.home_strip_search),
    DOTS("dots", R.string.home_strip_dots),
    NOTHING("nothing", R.string.home_strip_nothing);

    companion object {
        /** The saved choice; a state saved before this existed only knew whether the Search button was on. */
        fun read(saved: String?, legacySearchPill: Boolean): HomeStrip =
            entries.firstOrNull { it.key == saved } ?: if (legacySearchPill) SEARCH else DOTS
    }
}

/** Whether the Search button is what sits above the dock (it also decides if the rail shows its own search control). */
val LauncherState.searchPill get() = homeStrip == HomeStrip.SEARCH

/** What the strip draws this moment. */
internal enum class StripView { PILL, DOTS, EMPTY }

/**
 * [idle] is true when Home is at rest on a page: not editing, dragging, scrubbing or mid swipe.
 *
 * This fork bakes the Duo's behaviour in (step 5): the dots are what the strip shows, at rest and away from it,
 * so the [HomeStrip] choice no longer changes the strip. The choice itself stays for now — it is still saved,
 * the settings row still offers it and the rail's own search control still reads it — until the cleanup pass
 * takes the setting out and bakes what it pointed at.
 */
internal fun stripView(strip: HomeStrip, idle: Boolean, nothingOpen: Boolean): StripView = StripView.DOTS
