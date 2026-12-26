package com.novicedata.twin

/** JSON keys in the saved launcher state that the everywhere overlay (another component) also reads. */
internal object SettingKeys {
    const val PREFS = "launcher"
    const val STATE = "state"
    /** Private While Recording (Settings › General › Advanced), a plain boolean beside the state so no schema changes. */
    const val PRIVATE_WHILE_RECORDING = "privateWhileRecording"
    /** Clear Suggestions History: uses at or before this time are ignored, a plain long beside the state so no schema changes. */
    const val SUGGESTIONS_CLEARED_AT = "suggestionsClearedAt"
    const val DOCK = "dock"
    const val LEFT_HANDED = "leftHanded"
    /** Buttons in Every App: a large Back / Home / Recents bar drawn over other apps. */
    const val BUTTON_BAR = "buttonBar"
    const val BUTTON_BAR_HEIGHT = "buttonBarHeight"
    const val BUTTON_BAR_WIDTH = "buttonBarWidth"
    const val BUTTON_BAR_ANDROID_ORDER = "buttonBarAndroidOrder"
    const val BUTTON_BAR_LIGHT = "buttonBarLight"
    const val BUTTON_BAR_FADE = "buttonBarFade"
}
