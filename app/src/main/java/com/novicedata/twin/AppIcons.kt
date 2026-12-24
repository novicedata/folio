package com.novicedata.twin

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Alternate app icons, like iOS's setAlternateIconName: each icon is its own launcher entry (an activity-alias of
 * MainActivity), and exactly one is enabled. Only Twin's app entry changes; the Home app itself isn't touched.
 */
/** Twin's Kotlin package: class names stay the same in the Twin Dev build, whose app ID ends in ".dev". */
internal const val TWIN_CLASSES = "com.novicedata.twin"

internal enum class AppIconChoice(@androidx.annotation.StringRes val label: Int, val alias: String, private val background: Int, private val foreground: Int) {
    TEAL(R.string.teal, "TwinSettingsApp", R.drawable.twin_icon_teal_background, R.drawable.ic_launcher_foreground), // english-only
    SOFT(R.string.soft, "TwinSettingsAppSoft", R.drawable.twin_icon_soft_background, R.drawable.ic_launcher_soft_foreground), // english-only
    OLIVE(R.string.olive, "TwinSettingsAppOlive", R.drawable.ic_launcher_olive_background, R.drawable.ic_launcher_olive_foreground); // english-only

    /**
     * The icon as Twin draws it in its own screens: the real artwork (never Twin Dev's launcher tint) as an iOS
     * rounded square, drawn from the adaptive layers rather than through the device's icon mask.
     */
    fun artwork(context: Context, size: Int): androidx.compose.ui.graphics.ImageBitmap? = runCatching<androidx.compose.ui.graphics.ImageBitmap> {
        android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = android.graphics.Canvas(bitmap)
            listOf(background, foreground).mapNotNull(context::getDrawable).forEach { layer ->
                // Adaptive layers are 108dp with the visible icon in the middle 72dp.
                layer.setBounds(-size / 4, -size / 4, size * 5 / 4, size * 5 / 4); layer.draw(canvas)
            }
        }.asImageBitmap()
    }.getOrNull()

    companion object {
        /** Every alias class name starts with this, so Twin can recognize its own app entry. */
        const val ALIAS_PREFIX = "TwinSettingsApp"

        fun current(context: Context): AppIconChoice = entries.firstOrNull { choice ->
            val state = context.packageManager.getComponentEnabledSetting(ComponentName(context, "$TWIN_CLASSES.${choice.alias}"))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && choice == TEAL)
        } ?: TEAL

        fun set(context: Context, choice: AppIconChoice) {
            val pm = context.packageManager
            // Enable the new entry before disabling the old one, so there's never a moment with no app icon.
            pm.setComponentEnabledSetting(ComponentName(context, "$TWIN_CLASSES.${choice.alias}"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            entries.filter { it != choice }.forEach {
                pm.setComponentEnabledSetting(ComponentName(context, "$TWIN_CLASSES.${it.alias}"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
