package com.mccal.folio

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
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

    /** The folder panels' own knobs (27.b.8.7.86): the panels' light and fill, tuned apart from
     *  both groups above. They started from the library group's settled recipe — the edge
     *  light's peaks at the boxes' own .14, its corner fans at the library fan's share and its
     *  strength at the library glow's — and stand since 27.b.8.7.88 at the values the owner
     *  settled on the device itself, slider by slider: the glow strength at its full 150, the
     *  corner fans at 38, the head's peak at 21 and the foot's at 54, and the fill's three
     *  multipliers (the veil's tint, the background stack's master alpha, its brightness) at
     *  90, 49 and 133. The knobs stay in the lab, so the owner can move them again; with the
     *  lab off these struck values are what the panels stand at. The foot's own peak is gone
     *  since 27.b.8.7.89: the foot reads the head's peak, at the owner's word that the foot's
     *  light never stood at its own values on the device. Two of the six move in
     *  27.b.8.10.11, at the owner's device read that the panel's light stands near
     *  absent beside the Duo's: the head's peak rises 21 to 35 and the corner fans 38
     *  to 55 — the owner's captures read the Duo's ridge at an effective .39–.70 of
     *  white over its inside, a plateau some five pixels broad, where the panel's
     *  struck peak stood at .315 (the 21 peak read through the 150 strength) — so the
     *  peak product stands at .525 now, inside the Duo's measured band, while the
     *  glow strength keeps its 150, the cap of its own slider. */
    const val BAKED_PANEL_TINT = .9f
    const val BAKED_PANEL_OPACITY = .49f
    const val BAKED_PANEL_BRIGHTNESS = 1.33f
    const val BAKED_PANEL_FAN_STRENGTH = .55f
    const val BAKED_PANEL_TOP_LIGHT = .35f
    const val BAKED_PANEL_GLOW_STRENGTH = 1.5f

    /** The folder grow's path start, struck in 27.b.8.10.8: the share of the grow's own
     *  road the panel has already walked when it appears. The grow is one road — the scale
     *  runs from the tile's own share of the panel to the whole while the centre rides
     *  from the tile's centre to the panel's seat, both on the one measure — and this
     *  word only says where along it the panel steps in: nothing (0) stands it on its
     *  tile for the whole grow, the whole (1) stands it at its seat with no travel at
     *  all. The slider drives the real panel's opening, not a bench stand-in, so the
     *  step-in is settled on the device the way the panels' light was. Until this build
     *  the knob named the grow's starting scale itself (27.b.8.10.7), which mixed the
     *  two motions the road keeps apart: a deep setting stood a near-whole panel on its
     *  tile and let it slide, and at an edge tile the panel began past the screen's
     *  edge, as the owner saw it on device. The step-in stands at 97 in 27.b.8.10.11,
     *  the owner's own device pick: below it the grow reads as a struck picture
     *  swelling — the plate is one recorded frame, and a long travel stretches it —
     *  where at 97 the panel steps in near whole and only settles the road's last
     *  stretch. */
    const val BAKED_FOLDER_GROW_PATH_START = .97f

    /** The folder panel's own tint strength, a lab word since 27.b.8.10.11 (the colour
     *  it lays is [FOLDER_PANEL_TINT] in FolioGlass.kt): the panel's tint has been its
     *  own since 27.b.8.10.8, struck apart from the palette and the recipe both, but it
     *  stood as a constant at .05 there — which the owner read on the device as too
     *  clear, the panel wanting some of its old brightness back. It is a knob now,
     *  driving the real panel the way the grow's word does. Its baked stand was
     *  struck at .18 in 27.b.8.10.11 off the 27.b.8.10.8 survey's model — the
     *  panel's inside at (1 − a)·L + a·Lt of its ground's luminance L, the tint's
     *  own luminance at 128 — and the owner then ran the knob on the device and
     *  settled it at 32, so the baked stand follows his settled word in
     *  27.b.8.10.12: at .32 the inside reads ≈1.27 of the ground at the dark
     *  band's middle (L 70), ≈1.37 at its dark end (L 59) and ≈1.19 at its light
     *  end (L 81), where the .05 of 27.b.8.10.8 read ≈1.04 and the palette stack
     *  the panel left read 1.48. The slider's span covers both: nothing stands at
     *  the Duo's own 1.03, and its head (.6) reads ≈1.50 at the band's middle,
     *  the old stack's measure. The owner ran the knob again on the device and
     *  settled it at 47, so the baked stand follows his settled word again in
     *  27.b.8.10.21; the knob and its span do not move. */
    const val BAKED_FOLDER_PANEL_TINT_ALPHA = .47f

    /** The folder opening's speed, a lab word since 27.b.8.10.16: a plain multiplier
     *  on the stiffness of the panel's own springs — the opening's and the close's
     *  alike, so the pair move as one — in the house's own measure, the same word
     *  Animation Speed speaks to every spring through MotionSpeed (stiffness scaled
     *  by the factor, the damping left whole). One is the springs exactly as struck;
     *  the span runs from half that stiffness to twice. The predictive swipe takes
     *  no part: its frames are the finger's, not the spring's. The baked stand
     *  stood at one until the owner ran the knob on the device and settled it at
     *  a half, so it follows his settled word in 27.b.8.10.21; the knob and its
     *  span do not move. */
    const val BAKED_FOLDER_SPEED = 0.5f

    /** The folder panel glass's strike interval, a lab word since 27.b.8.10.20: the
     *  lens is struck once in this many frames while one of the panel's springs rolls
     *  the travel (the glass gate of 27.b.8.10.4), the frames between replaying the
     *  strike. Two is the stand the gate was struck at — every other frame; one
     *  strikes every frame, the sample never stale; a greater word spends less on
     *  the lens and leaves the sample staler under its frost 17. The gate's other
     *  words stand untouched: a finger's frames never raise it, and the spring's
     *  end lowers it for one last live strike at the seat. */
    const val BAKED_FOLDER_LENS_STRIKE_INTERVAL = 2

    /** The Today page's flow speed, a lab word since 27.b.8.11.7: a plain multiplier
     *  on the stiffness of the springs that carry the page's tiles to their new seats
     *  when the masonry re-packs — a widget carried over them, a size chosen, one
     *  added or taken away — in the house's own measure, the same word the folder's
     *  speed speaks (stiffness scaled by the factor, the damping left whole). The
     *  spring it scales is struck calm on purpose, at the owner's word that the flow
     *  must not be quick: one is that spring exactly as struck, and the span runs
     *  from half its stiffness to twice. A carried tile takes no part: it is at the
     *  finger, and the spring only takes it up where the finger lets go. */
    const val BAKED_TODAY_FLOW_SPEED = 1.0f

    /** The library plate's backdrop draw, a diagnostic word since 27.b.8.11.53: whether the plate
     *  Box draws the ground's backdrop (Home's field, blurred live) as its background. It stands
     *  OFF in this build so the trace can say whether that draw is the full-window texture
     *  uploaded once a frame through a library scroll; flip it on to bring the old look back. */
    const val BAKED_PLATE_DRAW_BACKDROP = false

    /** The wallpaper's recorded layer, a diagnostic word since 27.b.8.11.54: whether the
     *  wallpaper Box records its backdrop layer. It stands OFF in this build so the trace
     *  can say whether that layer is the full-window texture uploaded once a frame
     *  through a library scroll; flip it on to bring the old look back. */
    const val BAKED_WALLPAPER_LAYER = false

    /** The pager's recorded layer, a diagnostic word since 27.b.8.11.54: whether the
     *  pager records its backdrop layer. It stands ON in this build; flip it off to test
     *  whether that layer is the full-window texture, once the wallpaper's own test has
     *  run. */
    const val BAKED_PAGER_LAYER = true

    /** The plate's screen layer, a diagnostic word since 27.b.8.11.54: whether the plate
     *  node composites its recorded screen layer. It stands ON in this build; flip it off
     *  to test whether that layer is the full-window texture, once the wallpaper's and
     *  the pager's own tests have run. */
    const val BAKED_PLATE_SCREEN_LAYER = true

    /** The library boxes' glass, a diagnostic word since 27.b.8.11.55: whether the
     *  category boxes draw their liquid glass (lens + blur + tint + rim). It stands ON
     *  in this build; flip it off to test whether the boxes' glass forces the texture
     *  re-uploads through a library scroll. */
    const val BAKED_LIBRARY_BOX_GLASS = true

    /** The library boxes' refraction, a diagnostic word since 27.b.8.11.60: whether
     *  the boxes' shared glass bends the frost plate at the body's edges. It stands
     *  ON in this build; flip it off to feel the boxes transparent over the plate —
     *  the rim, the trim and the tint stand, only the bend goes — and test whether
     *  the refraction is what forces the texture re-uploads through a scroll. */
    const val BAKED_LIBRARY_BOX_REFRACTION = true

    /** The library boxes' light, a diagnostic word since 27.b.8.11.55: whether the
     *  boxes' edge light follows the ground under each box. It stands OFF in this build
     *  (the light follows the ground as before: the bottom glow and the rim through
     *  [folioBoxBottomGlowAlpha] and [folioRimAlpha] of the box's own luma); flip it on
     *  to pin the light to its baked fixed values — the bottom glow at .14, the rim
     *  through the shared once-measured tone — corners included, the corner fans
     *  reading the pinned glow — and test whether the varying light forces
     *  re-uploads. */
    const val BAKED_LIBRARY_BOX_LIGHT_FIXED = false

    /** The library boxes' dark-line depth, a diagnostic word since 27.b.8.11.55:
     *  whether the boxes' dark line follows the ground under each box. It stands OFF
     *  in this build (the line follows the ground as before, through [folioBoxTrim]);
     *  flip it on to pin the line to its baked fixed depth (.30 alpha, one pass) and
     *  test whether the varying depth forces re-uploads. */
    const val BAKED_LIBRARY_BOX_DEPTH_FIXED = false

    /** The search pill's glass, a diagnostic word since 27.b.8.11.55: whether the
     *  library search pill draws its liquid glass. It stands ON in this build; flip
     *  it off to test whether the pill's glass forces the texture re-uploads through
     *  a library scroll. (The pill's own light and depth need no pin: its rim reads
     *  the shared once-measured tone and its trim stands at fixed literals, so
     *  neither varies through a scroll.) */
    const val BAKED_LIBRARY_PILL_GLASS = true

    /** The library entry's live blur, a diagnostic word since 27.b.8.11.57: whether
     *  the four home layers wear the live blur through the library's entry travel.
     *  It stands ON in this build; flip it off to feel the entry with the live blur
     *  out of the way — the entry still stutters with the radius fixed and the plate
     *  struck once, so the blur's own share of the stutter is what this switch
     *  names. (The plate, the pill's glass and the boxes stand untouched, and the
     *  field blur the plate strikes reads its own radius.) */
    const val BAKED_LIBRARY_ENTRY_LIVE_BLUR = true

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
    /** The folder panels' six (27.b.8.7.86, one fewer since 27.b.8.7.89): three multipliers
     *  on the fill — the frost veil's own alpha, the whole background stack's alpha over it,
     *  and the stack's brightness — and three on the edge light: the corner fans' strength,
     *  the one straight peak the head and the foot share, and the glow strength the peak is
     *  read through, the library recipe's own word for the light's press, apart from its
     *  brightness. All six stand at their baked values until the lab says otherwise, exactly
     *  as the groups above do. */
    var panelTint by mutableStateOf(BAKED_PANEL_TINT)
        private set
    var panelOpacity by mutableStateOf(BAKED_PANEL_OPACITY)
        private set
    var panelBrightness by mutableStateOf(BAKED_PANEL_BRIGHTNESS)
        private set
    var panelFanStrength by mutableStateOf(BAKED_PANEL_FAN_STRENGTH)
        private set
    var panelTopLight by mutableStateOf(BAKED_PANEL_TOP_LIGHT)
        private set
    var panelGlowStrength by mutableStateOf(BAKED_PANEL_GLOW_STRENGTH)
        private set
    /** Where along its grow's road the home folder's panel steps in (27.b.8.10.8):
     *  stands at its baked measure until the lab says otherwise, exactly as the panels'
     *  six do. */
    var folderGrowPathStart by mutableStateOf(BAKED_FOLDER_GROW_PATH_START)
        private set
    /** The folder panel's own tint strength (27.b.8.10.11): stands at its baked
     *  measure until the lab says otherwise, exactly as the grow's word does. */
    var folderPanelTintAlpha by mutableStateOf(BAKED_FOLDER_PANEL_TINT_ALPHA)
        private set
    /** The folder opening's speed multiplier (27.b.8.10.16): stands at its baked
     *  measure until the lab says otherwise, exactly as the grow's word does. */
    var folderSpeed by mutableStateOf(BAKED_FOLDER_SPEED)
        private set
    /** The lens strike interval (27.b.8.10.20): stands at its baked measure until
     *  the lab says otherwise, exactly as the speed's word does. */
    var folderLensStrikeInterval by mutableStateOf(BAKED_FOLDER_LENS_STRIKE_INTERVAL)
        private set
    /** The Today page's flow speed multiplier (27.b.8.11.7): stands at its baked
     *  measure until the lab says otherwise, exactly as the folder speed's word does. */
    var todayFlowSpeed by mutableStateOf(BAKED_TODAY_FLOW_SPEED)
        private set
    /** The library plate's backdrop draw (27.b.8.11.53, diagnostic): false stands the plate
     *  without its backdrop draw, true draws it as before. Stands at its baked measure until
     *  the lab says otherwise, exactly as the other words do. */
    var plateDrawBackdrop by mutableStateOf(BAKED_PLATE_DRAW_BACKDROP)
        private set
    /** The wallpaper's recorded layer (27.b.8.11.54, diagnostic): false draws the
     *  wallpaper with no recorded layer, true records it as before. Stands at its baked
     *  measure until the lab says otherwise, exactly as the other words do. */
    var wallpaperLayer by mutableStateOf(BAKED_WALLPAPER_LAYER)
        private set
    /** The pager's recorded layer (27.b.8.11.54, diagnostic): false draws the pager
     *  with no recorded layer, true records it as before. Stands at its baked measure
     *  until the lab says otherwise, exactly as the other words do. */
    var pagerLayer by mutableStateOf(BAKED_PAGER_LAYER)
        private set
    /** The plate's screen layer (27.b.8.11.54, diagnostic): false skips compositing
     *  the plate's recorded screen layer, true composites it as before. Stands at its
     *  baked measure until the lab says otherwise, exactly as the other words do. */
    var plateScreenLayer by mutableStateOf(BAKED_PLATE_SCREEN_LAYER)
        private set
    /** The library boxes' glass (27.b.8.11.55, diagnostic): false stands the boxes
     *  on the flat card, true draws their glass as before. Stands at its baked
     *  measure until the lab says otherwise, exactly as the other words do. */
    var libraryBoxGlass by mutableStateOf(BAKED_LIBRARY_BOX_GLASS)
        private set
    /** The library boxes' refraction (27.b.8.11.60, diagnostic): false strikes no
     *  lens on the body's shared glass — the boxes stand transparent over the plate,
     *  rim, trim and tint kept — true bends the plate as before. Stands at its baked
     *  measure until the lab says otherwise, exactly as the other words do. */
    var libraryBoxRefraction by mutableStateOf(BAKED_LIBRARY_BOX_REFRACTION)
        private set
    /** The library boxes' light pinned (27.b.8.11.55, diagnostic): true pins the
     *  boxes' edge light to its baked fixed values, false lets it follow the ground
     *  as before. Stands at its baked measure until the lab says otherwise, exactly
     *  as the other words do. */
    var libraryBoxLightFixed by mutableStateOf(BAKED_LIBRARY_BOX_LIGHT_FIXED)
        private set
    /** The library boxes' dark-line depth pinned (27.b.8.11.55, diagnostic): true
     *  pins the boxes' dark line to its baked fixed depth, false lets it follow the
     *  ground as before. Stands at its baked measure until the lab says otherwise,
     *  exactly as the other words do. */
    var libraryBoxDepthFixed by mutableStateOf(BAKED_LIBRARY_BOX_DEPTH_FIXED)
        private set
    /** The search pill's glass (27.b.8.11.55, diagnostic): false stands the pill on
     *  the flat field, true draws its glass as before. Stands at its baked measure
     *  until the lab says otherwise, exactly as the other words do. */
    var libraryPillGlass by mutableStateOf(BAKED_LIBRARY_PILL_GLASS)
        private set
    /** The library entry's live blur (27.b.8.11.57, diagnostic): false wears no live
     *  blur on the four home layers through the entry travel, true blurs them as
     *  before. Stands at its baked measure until the lab says otherwise, exactly as
     *  the other words do. */
    var libraryEntryLiveBlur by mutableStateOf(BAKED_LIBRARY_ENTRY_LIVE_BLUR)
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
        panelTint = prefs.getFloat("panel_tint", BAKED_PANEL_TINT)
        panelOpacity = prefs.getFloat("panel_opacity", BAKED_PANEL_OPACITY)
        panelBrightness = prefs.getFloat("panel_brightness", BAKED_PANEL_BRIGHTNESS)
        panelFanStrength = prefs.getFloat("panel_fan", BAKED_PANEL_FAN_STRENGTH)
        panelTopLight = prefs.getFloat("panel_top_light", BAKED_PANEL_TOP_LIGHT)
        panelGlowStrength = prefs.getFloat("panel_glow_strength", BAKED_PANEL_GLOW_STRENGTH)
        folderGrowPathStart = prefs.getFloat("folder_grow_path", BAKED_FOLDER_GROW_PATH_START)
        folderPanelTintAlpha = prefs.getFloat("folder_panel_tint_alpha", BAKED_FOLDER_PANEL_TINT_ALPHA)
        folderSpeed = prefs.getFloat("folder_speed", BAKED_FOLDER_SPEED)
        folderLensStrikeInterval = prefs.getInt("folder_lens_strike_interval", BAKED_FOLDER_LENS_STRIKE_INTERVAL).coerceIn(1, 8)
        todayFlowSpeed = prefs.getFloat("today_flow_speed", BAKED_TODAY_FLOW_SPEED)
        plateDrawBackdrop = prefs.getBoolean("plate_draw_backdrop", BAKED_PLATE_DRAW_BACKDROP)
        wallpaperLayer = prefs.getBoolean("wallpaper_layer", BAKED_WALLPAPER_LAYER)
        pagerLayer = prefs.getBoolean("pager_layer", BAKED_PAGER_LAYER)
        plateScreenLayer = prefs.getBoolean("plate_screen_layer", BAKED_PLATE_SCREEN_LAYER)
        libraryBoxGlass = prefs.getBoolean("library_box_glass", BAKED_LIBRARY_BOX_GLASS)
        libraryBoxRefraction = prefs.getBoolean("library_box_refraction", BAKED_LIBRARY_BOX_REFRACTION)
        libraryBoxLightFixed = prefs.getBoolean("library_box_light_fixed", BAKED_LIBRARY_BOX_LIGHT_FIXED)
        libraryBoxDepthFixed = prefs.getBoolean("library_box_depth_fixed", BAKED_LIBRARY_BOX_DEPTH_FIXED)
        libraryPillGlass = prefs.getBoolean("library_pill_glass", BAKED_LIBRARY_PILL_GLASS)
        libraryEntryLiveBlur = prefs.getBoolean("library_entry_live_blur", BAKED_LIBRARY_ENTRY_LIVE_BLUR)
    }

    private fun save(key: String, value: Any) {
        val context = appContext ?: return
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        when (value) {
            is Boolean -> editor.putBoolean(key, value)
            is Float -> editor.putFloat(key, value)
            is Int -> editor.putInt(key, value)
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
    fun applyPanelTint(value: Float) { panelTint = value; save("panel_tint", value) }
    fun applyPanelOpacity(value: Float) { panelOpacity = value; save("panel_opacity", value) }
    fun applyPanelBrightness(value: Float) { panelBrightness = value; save("panel_brightness", value) }
    fun applyPanelFan(value: Float) { panelFanStrength = value; save("panel_fan", value) }
    fun applyPanelTopLight(value: Float) { panelTopLight = value; save("panel_top_light", value) }
    fun applyPanelGlowStrength(value: Float) { panelGlowStrength = value; save("panel_glow_strength", value) }
    fun applyFolderGrowPathStart(value: Float) { folderGrowPathStart = value; save("folder_grow_path", value) }
    fun applyFolderPanelTintAlpha(value: Float) { folderPanelTintAlpha = value; save("folder_panel_tint_alpha", value) }
    fun applyFolderSpeed(value: Float) { folderSpeed = value; save("folder_speed", value) }
    fun applyFolderLensStrikeInterval(value: Int) { val struck = value.coerceIn(1, 8); folderLensStrikeInterval = struck; save("folder_lens_strike_interval", struck) }
    fun applyTodayFlowSpeed(value: Float) { todayFlowSpeed = value; save("today_flow_speed", value) }
    fun applyPlateDrawBackdrop(on: Boolean) { plateDrawBackdrop = on; save("plate_draw_backdrop", on) }
    fun applyWallpaperLayer(on: Boolean) { wallpaperLayer = on; save("wallpaper_layer", on) }
    fun applyPagerLayer(on: Boolean) { pagerLayer = on; save("pager_layer", on) }
    fun applyPlateScreenLayer(on: Boolean) { plateScreenLayer = on; save("plate_screen_layer", on) }
    fun applyLibraryBoxGlass(on: Boolean) { libraryBoxGlass = on; save("library_box_glass", on) }
    fun applyLibraryBoxRefraction(on: Boolean) { libraryBoxRefraction = on; save("library_box_refraction", on) }
    fun applyLibraryBoxLightFixed(on: Boolean) { libraryBoxLightFixed = on; save("library_box_light_fixed", on) }
    fun applyLibraryBoxDepthFixed(on: Boolean) { libraryBoxDepthFixed = on; save("library_box_depth_fixed", on) }
    fun applyLibraryPillGlass(on: Boolean) { libraryPillGlass = on; save("library_pill_glass", on) }
    fun applyLibraryEntryLiveBlur(on: Boolean) { libraryEntryLiveBlur = on; save("library_entry_live_blur", on) }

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
        applyPanelTint(BAKED_PANEL_TINT)
        applyPanelOpacity(BAKED_PANEL_OPACITY)
        applyPanelBrightness(BAKED_PANEL_BRIGHTNESS)
        applyPanelFan(BAKED_PANEL_FAN_STRENGTH)
        applyPanelTopLight(BAKED_PANEL_TOP_LIGHT)
        applyPanelGlowStrength(BAKED_PANEL_GLOW_STRENGTH)
        applyFolderGrowPathStart(BAKED_FOLDER_GROW_PATH_START)
        applyFolderPanelTintAlpha(BAKED_FOLDER_PANEL_TINT_ALPHA)
        applyFolderSpeed(BAKED_FOLDER_SPEED)
        applyFolderLensStrikeInterval(BAKED_FOLDER_LENS_STRIKE_INTERVAL)
        applyTodayFlowSpeed(BAKED_TODAY_FLOW_SPEED)
        applyPlateDrawBackdrop(BAKED_PLATE_DRAW_BACKDROP)
        applyWallpaperLayer(BAKED_WALLPAPER_LAYER)
        applyPagerLayer(BAKED_PAGER_LAYER)
        applyPlateScreenLayer(BAKED_PLATE_SCREEN_LAYER)
        applyLibraryBoxGlass(BAKED_LIBRARY_BOX_GLASS)
        applyLibraryBoxRefraction(BAKED_LIBRARY_BOX_REFRACTION)
        applyLibraryBoxLightFixed(BAKED_LIBRARY_BOX_LIGHT_FIXED)
        applyLibraryBoxDepthFixed(BAKED_LIBRARY_BOX_DEPTH_FIXED)
        applyLibraryPillGlass(BAKED_LIBRARY_PILL_GLASS)
        applyLibraryEntryLiveBlur(BAKED_LIBRARY_ENTRY_LIVE_BLUR)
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
    val railGlowStrength: Float = GlassLab.BAKED_RAIL_GLOW_STRENGTH, val railGlowSize: Float = GlassLab.BAKED_RAIL_GLOW_SIZE,
    /** The folder panels' own six (27.b.8.7.86, one fewer since 27.b.8.7.89), riding beside
     *  the two groups above: a surface of the panels reads these, never the groups'. They
     *  stand at their baked values whenever the lab is off, exactly as the groups' do. The
     *  one peak serves both edges: the panel's foot reads [panelTopLight] since 27.b.8.7.89. */
    val panelTint: Float = GlassLab.BAKED_PANEL_TINT, val panelOpacity: Float = GlassLab.BAKED_PANEL_OPACITY,
    val panelBrightness: Float = GlassLab.BAKED_PANEL_BRIGHTNESS,
    val panelFanStrength: Float = GlassLab.BAKED_PANEL_FAN_STRENGTH,
    val panelTopLight: Float = GlassLab.BAKED_PANEL_TOP_LIGHT,
    val panelGlowStrength: Float = GlassLab.BAKED_PANEL_GLOW_STRENGTH,
    /** Where along its grow's road the home folder's panel steps in (27.b.8.10.8),
     *  riding beside the panels' six: the lab's while the lab is on, its baked measure
     *  otherwise. The grow's starting scale is no longer a word of its own — it is the
     *  road's measure read at this start, the tile's own share at the road's head. */
    val folderGrowPathStart: Float = GlassLab.BAKED_FOLDER_GROW_PATH_START,
    /** The home folder panel's own tint strength (27.b.8.10.11), riding beside the
     *  grow's word: the lab's while the lab is on, its baked measure otherwise. The
     *  panel's glass lays it at its own surface alone — no other surface reads it,
     *  and the palette and the recipe keep theirs. */
    val folderPanelTintAlpha: Float = GlassLab.BAKED_FOLDER_PANEL_TINT_ALPHA,
    /** The folder opening's speed multiplier (27.b.8.10.16), riding beside the
     *  grow's word: the lab's while the lab is on, its baked measure otherwise. The
     *  panel's springs — the opening's and the close's — read it; no other spring
     *  does, and the predictive swipe's frames are not a spring's to scale. */
    val folderSpeed: Float = GlassLab.BAKED_FOLDER_SPEED,
    /** The folder panel glass's strike interval (27.b.8.10.20), riding beside the
     *  speed's word: the lab's while the lab is on, its baked measure otherwise. The
     *  panel's glass gate reads it for its cadence alone — the gate's other words,
     *  when it stands and when it lowers, do not move with it. */
    val folderLensStrikeInterval: Int = GlassLab.BAKED_FOLDER_LENS_STRIKE_INTERVAL,
    /** The Today page's flow speed multiplier (27.b.8.11.7), riding beside the
     *  folder speed's word: the lab's while the lab is on, its baked measure
     *  otherwise. The springs that carry the widget page's tiles to their new
     *  seats read it; a tile at the finger does not, and no other spring does. */
    val todayFlowSpeed: Float = GlassLab.BAKED_TODAY_FLOW_SPEED)

@Composable
internal fun rememberGlassRecipe(): GlassRecipe {
    GlassLab.load(LocalContext.current)
    return if (GlassLab.enabled) GlassRecipe(GlassLab.blurDp, GlassLab.bandDp, GlassLab.strengthDp, GlassLab.tintAlpha,
        if (GlassLab.fanMode) GlassLab.fanStrength else 0f, GlassLab.glowStrength, GlassLab.glowSize,
        if (GlassLab.fanMode) GlassLab.railFanStrength else 0f, GlassLab.railGlowStrength, GlassLab.railGlowSize,
        GlassLab.panelTint, GlassLab.panelOpacity, GlassLab.panelBrightness, GlassLab.panelFanStrength,
        GlassLab.panelTopLight, GlassLab.panelGlowStrength, folderGrowPathStart = GlassLab.folderGrowPathStart,
        folderPanelTintAlpha = GlassLab.folderPanelTintAlpha, folderSpeed = GlassLab.folderSpeed,
        folderLensStrikeInterval = GlassLab.folderLensStrikeInterval, todayFlowSpeed = GlassLab.todayFlowSpeed)
    else GlassRecipe(GlassLab.BAKED_BLUR_DP, GlassLab.BAKED_BAND_DP, GlassLab.BAKED_STRENGTH_DP, null)
}

/** The folder panels' brightness as a filter over their background stack (27.b.8.7.86): a plain
 *  scale of the fill's own colours, so the lab's brightness knob lifts or settles the frost and
 *  the sheen together without touching their alphas — the tint and the stack's master alpha are
 *  separate knobs, read at their own places. Null at the plain 1, so an untuned panel draws no
 *  filter at all. */
internal fun panelBrightnessFilter(brightness: Float): androidx.compose.ui.graphics.ColorFilter? =
    if (brightness == 1f) null else androidx.compose.ui.graphics.ColorFilter.colorMatrix(
        androidx.compose.ui.graphics.ColorMatrix().apply { setToScale(brightness, brightness, brightness, 1f) })

/** The same brightness struck on the stack's layer (27.b.8.7.87): a graphics layer in this
 *  Compose takes no colour filter of its own — the panels' first strike named one and did not
 *  build — so the filter rides the layer as a render effect instead, the very road the plate
 *  bake lays its vibrancy down (see folioPlateBakeEffect): the framework's colour-filter effect
 *  built off the filter above, carried back into Compose. Null at the plain 1, as the filter
 *  is, so an untuned panel lays no effect on its layer at all. */
internal fun panelBrightnessEffect(brightness: Float): RenderEffect? {
    val filter = panelBrightnessFilter(brightness) ?: return null
    return android.graphics.RenderEffect
        .createColorFilterEffect(filter.asAndroidColorFilter())
        .asComposeRenderEffect()
}
