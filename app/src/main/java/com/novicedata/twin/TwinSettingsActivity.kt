package com.novicedata.twin

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Entry point Android's own screens use to open Twin's settings: the gear on Twin's Accessibility page,
 * long-pressing a Twin Quick Settings tile, and the live wallpaper's Settings button. It hands off to
 * Home, which opens the settings sheet, and closes itself.
 */
class TwinSettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_APPLICATION_PREFERENCES)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }
}
