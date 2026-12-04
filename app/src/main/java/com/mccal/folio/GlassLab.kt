package com.mccal.folio

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Temporary on-device tuning for the liquid-glass recipe (floating-rail patch, glass tuning):
 * sliders on the Status settings page drive the dock and status capsule live, so a recipe can be
 * settled by eye on the device instead of one beta per knob. When the lab is off, the baked
 * recipe below is what runs. Once the values are settled they get baked in and this lab goes
 * away with the rest of the tuning scaffolding.
 */
object GlassLab {
    const val BAKED_BLUR_DP = 1.2f
    const val BAKED_BAND_DP = 8f
    const val BAKED_STRENGTH_DP = 80f
    const val BAKED_TINT_ALPHA = .06f

    private const val PREFS = "glass_lab"
    private var loaded = false
    private var appContext: Context? = null

    var enabled by mutableStateOf(false)
        private set
    var blurDp by mutableStateOf(BAKED_BLUR_DP)
        private set
    var bandDp by mutableStateOf(BAKED_BAND_DP)
        private set
    var strengthDp by mutableStateOf(BAKED_STRENGTH_DP)
        private set
    /** Tint veil strength while the lab is on; null in the recipe means "use the status style's own". */
    var tintAlpha by mutableStateOf(BAKED_TINT_ALPHA)
        private set
    /** The corner fan's share of the edge glow (27.b.8.7.15): 1 is the design state, 0 turns the fan
     *  off and the glow stands as the straight band it was before the fan. */
    var fanStrength by mutableStateOf(1f)
        private set
    /** A plain multiplier on the edge glow's alpha while the lab is on (27.b.8.7.15). */
    var glowStrength by mutableStateOf(1f)
        private set
    /** A plain multiplier on the edge glow's reach while the lab is on (27.b.8.7.15). */
    var glowSize by mutableStateOf(1f)
        private set

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = prefs.getBoolean("enabled", false)
        blurDp = prefs.getFloat("blur", BAKED_BLUR_DP)
        bandDp = prefs.getFloat("band", BAKED_BAND_DP)
        strengthDp = prefs.getFloat("strength", BAKED_STRENGTH_DP)
        tintAlpha = prefs.getFloat("tint", BAKED_TINT_ALPHA)
        fanStrength = prefs.getFloat("fan", 1f)
        glowStrength = prefs.getFloat("glow_strength", 1f)
        glowSize = prefs.getFloat("glow_size", 1f)
    }

    private fun save(key: String, value: Any) {
        val context = appContext ?: return
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        when (value) {
            is Boolean -> editor.putBoolean(key, value)
            is Float -> editor.putFloat(key, value)
        }
        editor.apply()
    }

    fun applyEnabled(on: Boolean) { enabled = on; save("enabled", on) }
    fun setBlur(value: Float) { blurDp = value; save("blur", value) }
    fun setBand(value: Float) { bandDp = value; save("band", value) }
    fun setStrength(value: Float) { strengthDp = value; save("strength", value) }
    fun setTint(value: Float) { tintAlpha = value; save("tint", value) }
    fun applyFan(value: Float) { fanStrength = value; save("fan", value) }
    fun applyGlowStrength(value: Float) { glowStrength = value; save("glow_strength", value) }
    fun applyGlowSize(value: Float) { glowSize = value; save("glow_size", value) }

    fun reset() {
        applyEnabled(enabled)
        setBlur(BAKED_BLUR_DP)
        setBand(BAKED_BAND_DP)
        setStrength(BAKED_STRENGTH_DP)
        setTint(BAKED_TINT_ALPHA)
        applyFan(1f)
        applyGlowStrength(1f)
        applyGlowSize(1f)
    }
}

/** The glass numbers in force: the lab's while it is on, the baked recipe otherwise. The glow
 *  multipliers (27.b.8.7.15) stand at 1 whenever the lab is off, so the trim's fan and bands run
 *  at their design state. */
internal class GlassRecipe(val blurDp: Float, val bandDp: Float, val strengthDp: Float, val tintAlpha: Float?,
    val fanStrength: Float = 1f, val glowStrength: Float = 1f, val glowSize: Float = 1f)

@Composable
internal fun rememberGlassRecipe(): GlassRecipe {
    GlassLab.load(LocalContext.current)
    return if (GlassLab.enabled) GlassRecipe(GlassLab.blurDp, GlassLab.bandDp, GlassLab.strengthDp, GlassLab.tintAlpha,
        GlassLab.fanStrength, GlassLab.glowStrength, GlassLab.glowSize)
    else GlassRecipe(GlassLab.BAKED_BLUR_DP, GlassLab.BAKED_BAND_DP, GlassLab.BAKED_STRENGTH_DP, null)
}
