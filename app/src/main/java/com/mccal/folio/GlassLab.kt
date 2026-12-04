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
    /** The rail group's own three knobs (27.b.8.7.16): the rail's surfaces — its caps, the status
     *  capsule, the dock in its rail form — tune apart from the library group above (the category
     *  boxes, the search pill, the clear button), whose knobs the first three remain. All three
     *  stand at 1 until the lab says otherwise, exactly as the library set does. */
    var railFanStrength by mutableStateOf(1f)
        private set
    var railGlowStrength by mutableStateOf(1f)
        private set
    var railGlowSize by mutableStateOf(1f)
        private set
    /** The corner light's mechanism, chosen in the lab (27.b.8.7.16): true runs the fan of
     *  27.b.8.7.15, false stands both groups' fan strengths at 0, which is the straight band the
     *  glass wore before the fan — the same state the fan slider at 0 gives, struck as one switch
     *  so the two mechanisms can be compared without disturbing the settled fan values. */
    var fanMode by mutableStateOf(true)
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
        railFanStrength = prefs.getFloat("rail_fan", 1f)
        railGlowStrength = prefs.getFloat("rail_glow_strength", 1f)
        railGlowSize = prefs.getFloat("rail_glow_size", 1f)
        fanMode = prefs.getBoolean("fan_mode", true)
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
    fun applyRailFan(value: Float) { railFanStrength = value; save("rail_fan", value) }
    fun applyRailGlowStrength(value: Float) { railGlowStrength = value; save("rail_glow_strength", value) }
    fun applyRailGlowSize(value: Float) { railGlowSize = value; save("rail_glow_size", value) }
    fun applyFanMode(on: Boolean) { fanMode = on; save("fan_mode", on) }

    fun reset() {
        applyEnabled(enabled)
        setBlur(BAKED_BLUR_DP)
        setBand(BAKED_BAND_DP)
        setStrength(BAKED_STRENGTH_DP)
        setTint(BAKED_TINT_ALPHA)
        applyFan(1f)
        applyGlowStrength(1f)
        applyGlowSize(1f)
        applyRailFan(1f)
        applyRailGlowStrength(1f)
        applyRailGlowSize(1f)
        applyFanMode(true)
    }
}

/** The glass numbers in force: the lab's while it is on, the baked recipe otherwise. The glow
 *  multipliers (27.b.8.7.15) stand at 1 whenever the lab is off, so the trim's fan and bands run
 *  at their design state. The rail group's three (27.b.8.7.16) ride beside the library group's:
 *  a surface takes its own group's set through the trim, and the lab's mechanism switch stands
 *  both fan values at 0 while it is off, which is the straight band exactly. */
internal class GlassRecipe(val blurDp: Float, val bandDp: Float, val strengthDp: Float, val tintAlpha: Float?,
    val fanStrength: Float = 1f, val glowStrength: Float = 1f, val glowSize: Float = 1f,
    val railFanStrength: Float = 1f, val railGlowStrength: Float = 1f, val railGlowSize: Float = 1f)

@Composable
internal fun rememberGlassRecipe(): GlassRecipe {
    GlassLab.load(LocalContext.current)
    return if (GlassLab.enabled) GlassRecipe(GlassLab.blurDp, GlassLab.bandDp, GlassLab.strengthDp, GlassLab.tintAlpha,
        if (GlassLab.fanMode) GlassLab.fanStrength else 0f, GlassLab.glowStrength, GlassLab.glowSize,
        if (GlassLab.fanMode) GlassLab.railFanStrength else 0f, GlassLab.railGlowStrength, GlassLab.railGlowSize)
    else GlassRecipe(GlassLab.BAKED_BLUR_DP, GlassLab.BAKED_BAND_DP, GlassLab.BAKED_STRENGTH_DP, null)
}
