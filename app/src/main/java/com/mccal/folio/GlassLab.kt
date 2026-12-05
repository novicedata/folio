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

    /** The glow multipliers settled on the comparison bench and baked as the shipped defaults
     *  (27.b.8.7.21): the library group's fan, glow strength and glow size first, then the rail
     *  group's own three. The lab's sliders start and reset at these, and the recipe carries
     *  them whether the lab is on or off. */
    const val BAKED_FAN_STRENGTH = .09f
    const val BAKED_GLOW_STRENGTH = .88f
    const val BAKED_GLOW_SIZE = 1.5f
    const val BAKED_RAIL_FAN_STRENGTH = .07f
    const val BAKED_RAIL_GLOW_STRENGTH = .92f
    const val BAKED_RAIL_GLOW_SIZE = 1.5f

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
    /** The corner fan's share of the edge glow (27.b.8.7.15): 0 turns the fan off and the glow
     *  stands as the straight band it was before the fan. Stands at the value settled on the
     *  bench and baked in 27.b.8.7.21 until the lab says otherwise. */
    var fanStrength by mutableStateOf(BAKED_FAN_STRENGTH)
        private set
    /** A plain multiplier on the edge glow's alpha (27.b.8.7.15), baked at the settled value. */
    var glowStrength by mutableStateOf(BAKED_GLOW_STRENGTH)
        private set
    /** A plain multiplier on the edge glow's reach (27.b.8.7.15), baked at the settled value. */
    var glowSize by mutableStateOf(BAKED_GLOW_SIZE)
        private set
    /** The rail group's own three knobs (27.b.8.7.16): the rail's surfaces — its caps, the status
     *  capsule, the dock in its rail form — tune apart from the library group above (the category
     *  boxes, the search pill, the clear button), whose knobs the first three remain. All three
     *  stand at their baked values until the lab says otherwise, exactly as the library set does. */
    var railFanStrength by mutableStateOf(BAKED_RAIL_FAN_STRENGTH)
        private set
    var railGlowStrength by mutableStateOf(BAKED_RAIL_GLOW_STRENGTH)
        private set
    var railGlowSize by mutableStateOf(BAKED_RAIL_GLOW_SIZE)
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
        fanStrength = prefs.getFloat("fan", BAKED_FAN_STRENGTH)
        glowStrength = prefs.getFloat("glow_strength", BAKED_GLOW_STRENGTH)
        glowSize = prefs.getFloat("glow_size", BAKED_GLOW_SIZE)
        railFanStrength = prefs.getFloat("rail_fan", BAKED_RAIL_FAN_STRENGTH)
        railGlowStrength = prefs.getFloat("rail_glow_strength", BAKED_RAIL_GLOW_STRENGTH)
        railGlowSize = prefs.getFloat("rail_glow_size", BAKED_RAIL_GLOW_SIZE)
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
        applyFan(BAKED_FAN_STRENGTH)
        applyGlowStrength(BAKED_GLOW_STRENGTH)
        applyGlowSize(BAKED_GLOW_SIZE)
        applyRailFan(BAKED_RAIL_FAN_STRENGTH)
        applyRailGlowStrength(BAKED_RAIL_GLOW_STRENGTH)
        applyRailGlowSize(BAKED_RAIL_GLOW_SIZE)
        applyFanMode(true)
    }
}

/** The glass numbers in force: the lab's while it is on, the baked recipe otherwise. The glow
 *  multipliers (27.b.8.7.15) stand at the values settled on the comparison bench and baked in
 *  27.b.8.7.21 whenever the lab is off, so the trim's fan and bands run at the settled state.
 *  The rail group's three (27.b.8.7.16) ride beside the library group's: a surface takes its
 *  own group's set through the trim, and the lab's mechanism switch stands both fan values at
 *  0 while it is off, which is the straight band exactly. */
internal class GlassRecipe(val blurDp: Float, val bandDp: Float, val strengthDp: Float, val tintAlpha: Float?,
    val fanStrength: Float = GlassLab.BAKED_FAN_STRENGTH, val glowStrength: Float = GlassLab.BAKED_GLOW_STRENGTH,
    val glowSize: Float = GlassLab.BAKED_GLOW_SIZE, val railFanStrength: Float = GlassLab.BAKED_RAIL_FAN_STRENGTH,
    val railGlowStrength: Float = GlassLab.BAKED_RAIL_GLOW_STRENGTH, val railGlowSize: Float = GlassLab.BAKED_RAIL_GLOW_SIZE)

@Composable
internal fun rememberGlassRecipe(): GlassRecipe {
    GlassLab.load(LocalContext.current)
    return if (GlassLab.enabled) GlassRecipe(GlassLab.blurDp, GlassLab.bandDp, GlassLab.strengthDp, GlassLab.tintAlpha,
        if (GlassLab.fanMode) GlassLab.fanStrength else 0f, GlassLab.glowStrength, GlassLab.glowSize,
        if (GlassLab.fanMode) GlassLab.railFanStrength else 0f, GlassLab.railGlowStrength, GlassLab.railGlowSize)
    else GlassRecipe(GlassLab.BAKED_BLUR_DP, GlassLab.BAKED_BAND_DP, GlassLab.BAKED_STRENGTH_DP, null)
}
