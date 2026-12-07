package com.mccal.folio

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Glass Lab's comparison bench (27.b.8.7.16, standing upright in 27.b.8.7.17, laid out in
 * bands in 27.b.8.7.18, its live half set at its real size in 27.b.8.7.19 and projected whole
 * in 27.b.8.7.20): a room of its own
 * that fills the screen in two bands — the comparison
 * on the upper seventy percent, split in half, the Duo's own capture on the left, a whole frame
 * as it was taken, never cropped, only fitted to its half, and Folio's live glass on the right,
 * answering the sliders as they move; and the controls on the lower thirty, a bounded panel
 * that holds the target switch, the mechanism switch (the fan, or the straight band the glass
 * wore before it) and only the chosen target's three knobs, compact, in rows of their own. The
 * floating panel 27.b.8.7.17 laid over the split is gone: spread across the whole screen, its
 * sliders scattered down the full height, it covered the very glass it was tuning — no control
 * stands on the comparison band now, and the panel's edge is a line, not a fade. The bench tunes
 * one family of glass at a time, the library or the rail. The card this bench grew in stacked
 * the stills above the scene in a scrolling sheet, where the two could never be seen in one
 * glance and the sheet's own translucency let the home behind it wash over the stills; the split
 * and the bands are the answer to both.
 *
 * What stands on the live half is the real thing wherever the real thing can stand in a dialog,
 * and since 27.b.8.7.20 it stands there the way Folio's own Home preview stands Home: drawn
 * whole, at the real size, on a stage of the cover screen's own measures (475 × 751), and the
 * finished stage projected into its half of the bench by one even scale — never clipped, never
 * stretched unevenly. The fitting it replaces (27.b.8.7.19) stood the scene at its real size in
 * the half and clipped what overflowed, which cut away the very thing under judgment: the boxes
 * stood against the half's edges, their outer light — the bright shoulder outside a box's
 * boundary — falling outside the room, and the rail lost its lower cap the same way. On the
 * stage the whole screen lands in the room, smaller: the boxes' light stands on the ground
 * around them as it does in the library, and the rail stands whole from cap to cap. The glass
 * inside the stage samples backdrops recorded inside the same stage, so the projection takes
 * the sampling with it, exactly as it does in the Home preview.
 *
 * The library scene is the cover's library itself: the real search pill and the real
 * [CategoryCard]s over the library's own ground — the wallpaper copy over the whole stage,
 * recorded, and the palette glass at the ground's own fixed tint over it, the frost
 * [LibraryOverlay] lays — the elements laying the settled entry's field blur under the
 * recipe exactly as the settled library does (panelBlur × 13.5 at the entry's rest). The body stands where the
 * cover's body stands: the Duo's 333.2 pt column at its own start (the 16 dp edge margin and
 * the column's 4 dp on top of it), the pill resting where the cover's rests, the boxes under
 * it at the header's own gap, two across at the body's own spacing. Four boxes stand there,
 * not two, because a box's light rides on the ground under its own bounds (27.b.8.7.9) and
 * one box on one ground could not settle it; on the stage's whole picture the rows stand on
 * the grounds the cover's own rows stand on. The cards are fed the device's own apps, grouped
 * the way [AppLibrary] groups them; only their taps are inert.
 *
 * The rail scene is the one stand-in, and the reason is structural: the dock is not a widget
 * but a section of Home's frame (DockSection), driven by the pager's state, the drag state
 * and the library entry's springs — machinery a dialog does not have, whose gestures would
 * have no host here. What stands instead is the dock's own glass surface struck through the
 * very code the dock itself runs — the rail form's shape from the cover preset (its width,
 * and the Duo's third-of-the-short-side corner), the rail's own blur beside the shared
 * recipe's band and strength, the dock's tint at the status style's strength, the shared rim
 * highlight, and the trim with the rail branch and the rail group's knobs — over the same
 * recorded wallpaper, standing where the cover's Home stands it: in the edge lane DockSection
 * seats it in, at the top and the whole height the cover's own geometry strikes, its places
 * on their own row height and its apps at the geometry's own dock icon size. The glass the
 * knobs tune is identical; only the tiles' drag and launch are absent, and neither moves
 * the light.
 *
 * The panel scene (27.b.8.7.86) is a stand-in of the same kind: a folder panel itself — its
 * fill stack and its trim, struck through the panels' own code — centred on the stage over
 * the recorded wallpaper, answering the panels' six knobs. A real folder's pager and drag
 * are absent, as the rail's are, and neither moves the fill or the light.
 */

/** Which family of glass the bench is settling: the library's boxes and pill, the rail's, or the folder panels'. */
private enum class LabTarget { LIBRARY, RAIL, PANEL }

/** The cover screen's own measures: the stage both live scenes are drawn on, whole, at the
 *  size the cover itself wears them, before the projection shrinks the stage into its half. */
private const val LAB_STAGE_WIDTH_DP = 475f
private const val LAB_STAGE_HEIGHT_DP = 751f

/** The projection (27.b.8.7.20): the stage drawn whole at the cover screen's real size, then
 *  shrunk by one even scale until it fits the room it stands in, centred — the fitting Folio's
 *  own Home preview uses (a requiredSize stage under a graphicsLayer scale). Nothing is
 *  clipped and nothing is stretched unevenly: the whole screen the stage carries lands in the
 *  room, smaller, the way the Duo's still beside it is the whole of its frame, smaller. The
 *  glass inside samples backdrops recorded inside the same stage, so the scale takes the
 *  sampling with it, as it does in the Home preview. */
@Composable
private fun LabProjectedStage(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth.value / LAB_STAGE_WIDTH_DP, maxHeight.value / LAB_STAGE_HEIGHT_DP)
        Box(Modifier.requiredSize(LAB_STAGE_WIDTH_DP.dp, LAB_STAGE_HEIGHT_DP.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }) { content() }
    }
}

@Composable
internal fun GlassLabCompare(state: LauncherState, onDone: () -> Unit) {
    var target by remember { mutableStateOf(LabTarget.LIBRARY) }
    Dialog(onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            // The comparison band: the upper seventy percent, the Duo's half against Folio's,
            // and nothing standing on it but the halves' own name chips.
            Row(Modifier.fillMaxWidth().weight(7f)) {
                DuoStill(
                    if (target == LabTarget.LIBRARY) "lab/duo-library.b64" else "lab/duo-home.b64",
                    if (target == LabTarget.LIBRARY) R.string.glass_lab_duo_library else R.string.glass_lab_duo_home,
                    Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (target) {
                        LabTarget.LIBRARY -> GlassLabLibraryScene(state, Modifier.fillMaxSize())
                        LabTarget.RAIL -> GlassLabRailScene(state, Modifier.fillMaxSize())
                        LabTarget.PANEL -> GlassLabPanelScene(state, Modifier.fillMaxSize())
                    }
                    LabHalfLabel(stringResource(R.string.glass_lab_folio), Modifier.align(Alignment.TopStart))
                }
            }
            // The control band: the lower thirty percent, a panel with a ruled edge, holding
            // every control the bench has and nothing of the comparison.
            LabControlPanel(target, { target = it }, onDone, Modifier.fillMaxWidth().weight(3f))
        }
    }
}

/** A small dark chip naming a half of the bench, seated where it cannot hide the glass it names. */
@Composable
private fun LabHalfLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Color.White.copy(alpha = .75f), fontSize = FolioType.FOOTNOTE.sp,
        modifier = modifier.padding(10.dp).background(Color.Black.copy(alpha = .35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp))
}

/** The bench's control band: a panel that fills the lower thirty percent of the screen and
 *  stops at a ruled edge, so nothing of it stands on the comparison above. The target switch,
 *  the mechanism switch and Done share its head row, and the chosen target's knobs stand under
 *  it, each on one compact row — three for the library and the rail, six for the panels
 *  (27.b.8.7.86, one fewer since 27.b.8.7.89), whose set scrolls inside the band where the
 *  others stand whole. */
@Composable
private fun LabControlPanel(target: LabTarget, onTarget: (LabTarget) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.background(Color.Black.copy(alpha = .55f))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .18f)))
        Column(Modifier.fillMaxSize().padding(horizontal = FolioSpace.MEDIUM.dp, vertical = FolioSpace.SNUG.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IosSegmented(listOf(LabTarget.LIBRARY to stringResource(R.string.glass_group_library),
                    LabTarget.RAIL to stringResource(R.string.glass_group_rail),
                    LabTarget.PANEL to stringResource(R.string.glass_group_panel)), target, onTarget,
                    Modifier.weight(1f), tag = "glass-lab-target")
                Text(stringResource(R.string.glass_fan_mode), color = Color.White, fontSize = FolioType.BODY.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = FolioSpace.MEDIUM.dp, end = FolioSpace.SNUG.dp).widthIn(max = 120.dp))
                IosSwitch(GlassLab.fanMode, { GlassLab.applyFanMode(it) }, Modifier.testTag("glass-fan-mode-switch"))
                TextButton(onClick = onDone) { Text(stringResource(R.string.done), color = Color.White) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            when (target) {
                LabTarget.LIBRARY -> {
                    LabKnob(stringResource(R.string.glass_fan), "${(GlassLab.fanStrength * 100).toInt()}%", GlassLab.fanStrength, 0f..1.5f) { GlassLab.applyFan(it) }
                    LabKnob(stringResource(R.string.glass_glow_strength), "${(GlassLab.glowStrength * 100).toInt()}%", GlassLab.glowStrength, 0.5f..1.5f) { GlassLab.applyGlowStrength(it) }
                    LabKnob(stringResource(R.string.glass_glow_size), "${(GlassLab.glowSize * 100).toInt()}%", GlassLab.glowSize, 0.5f..1.5f) { GlassLab.applyGlowSize(it) }
                }
                LabTarget.RAIL -> {
                    LabKnob(stringResource(R.string.glass_rail_fan), "${(GlassLab.railFanStrength * 100).toInt()}%", GlassLab.railFanStrength, 0f..1.5f) { GlassLab.applyRailFan(it) }
                    LabKnob(stringResource(R.string.glass_rail_glow_strength), "${(GlassLab.railGlowStrength * 100).toInt()}%", GlassLab.railGlowStrength, 0.5f..1.5f) { GlassLab.applyRailGlowStrength(it) }
                    LabKnob(stringResource(R.string.glass_rail_glow_size), "${(GlassLab.railGlowSize * 100).toInt()}%", GlassLab.railGlowSize, 0.5f..1.5f) { GlassLab.applyRailGlowSize(it) }
                }
                LabTarget.PANEL -> {
                    LabKnob(stringResource(R.string.glass_panel_tint), "${(GlassLab.panelTint * 100).toInt()}%", GlassLab.panelTint, 0f..2f) { GlassLab.applyPanelTint(it) }
                    LabKnob(stringResource(R.string.glass_panel_opacity), "${(GlassLab.panelOpacity * 100).toInt()}%", GlassLab.panelOpacity, 0f..2f) { GlassLab.applyPanelOpacity(it) }
                    LabKnob(stringResource(R.string.glass_panel_brightness), "${(GlassLab.panelBrightness * 100).toInt()}%", GlassLab.panelBrightness, 0f..2f) { GlassLab.applyPanelBrightness(it) }
                    LabKnob(stringResource(R.string.glass_panel_fan), "${(GlassLab.panelFanStrength * 100).toInt()}%", GlassLab.panelFanStrength, 0f..1.5f) { GlassLab.applyPanelFan(it) }
                    LabKnob(stringResource(R.string.glass_panel_top_light), "${(GlassLab.panelTopLight * 100).toInt()}%", GlassLab.panelTopLight, 0f..0.6f) { GlassLab.applyPanelTopLight(it) }
                    LabKnob(stringResource(R.string.glass_panel_glow_strength), "${(GlassLab.panelGlowStrength * 100).toInt()}%", GlassLab.panelGlowStrength, 0.5f..1.5f) { GlassLab.applyPanelGlowStrength(it) }
                }
            }
            }
        }
    }
}

/** One knob of the bench on a single row — its name, its slider, its reading — standing about
 *  a slider's own height, where the sheet's slider row (a label line over the slider, with its
 *  own padding around both) stood near twice that, and three of them could never have stood in
 *  the band beside the switches. */
@Composable
private fun LabKnob(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(108.dp), color = Color.White, fontSize = FolioType.BODY.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        IosSlider(value, onChange, valueRange = range,
            modifier = Modifier.weight(1f).semantics { contentDescription = label })
        Text(valueLabel, Modifier.width(52.dp), color = Color.White.copy(alpha = .6f), fontSize = FolioType.BODY.sp,
            maxLines = 1, textAlign = TextAlign.End)
    }
}

/** A bundled picture carried as base64 text, as the icon pack's artwork is: the Duo's captures,
 *  whole frames, decoded once and kept. */
@Composable
private fun rememberLabStill(asset: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(asset) {
        runCatching {
            val text = context.assets.open(asset).bufferedReader().readText()
            val bytes = android.util.Base64.decode(text, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

/** One Duo capture, whole: fitted into its half of the split at its own aspect, never cropped. */
@Composable
private fun DuoStill(asset: String, labelRes: Int, modifier: Modifier = Modifier) {
    val bitmap = rememberLabStill(asset)
    Box(modifier.background(Color.Black)) {
        if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        LabHalfLabel(stringResource(labelRes), Modifier.align(Alignment.TopStart))
    }
}

/** The library half of the bench, live: the cover's library drawn whole on the stage — the
 *  real search pill and four real [CategoryCard]s where the cover's own stand, over the
 *  library's own ground — and the stage projected into the half, all of it answering the
 *  library group's sliders as they move. */
@Composable
private fun GlassLabLibraryScene(state: LauncherState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val spec = libraryBoxSpec(LayoutScreen.COVER)
    val sceneBackdrop = rememberLayerBackdrop()
    // The device's own categories, grouped and ordered the way AppLibrary groups and orders them.
    val categories by produceState(emptyList<Pair<LibraryCategory, List<AppEntry>>>(), state.apps) {
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            state.apps.groupBy { LibraryCategory.of(pm, (it.iconFrom ?: it).component.packageName) }
                .entries.sortedWith(compareBy({ it.key == LibraryCategory.OTHER }, { -it.value.size }))
                .take(4).map { it.key to it.value }
        }
    }
    var query by remember { mutableStateOf("") }
    // The settled library's field blur, as LibraryOverlay hands it to the elements at the entry's rest.
    val fieldBlur: () -> Float = { with(density) { (state.panelBlur * 13.5f).dp.toPx() } }
    LabProjectedStage(modifier) {
        Box(Modifier.fillMaxSize()) {
            // The stage's ground, recorded for its glass: the kept wallpaper copy over the
            // whole stage, as it stands on the cover screen itself.
            Box(Modifier.matchParentSize().layerBackdrop(sceneBackdrop)) { DuneWallpaper(Modifier.fillMaxSize()) }
            // The library's ground: the palette glass at the ground's own fixed tint — since
            // 27.b.8.7.33 the real ground no longer answers the recipe's tint knob, and the
            // bench's ground stands as the real one stands, or the bench would settle the
            // boxes against a ground the library never wears.
            Box(Modifier.matchParentSize().background(Glass.copy(alpha = GlassLab.BAKED_TINT_ALPHA)))
            // The body where the cover's body stands: the Duo's 333.2 pt column at its own
            // start, the pill at its own rest, the boxes under it at the header's own gap,
            // two across on the spec's own row spacing with the label zone under each row — so a box's
            // size is struck from the stage exactly as the library strikes it from the body,
            // and the ground the cover itself leaves around the column stands around it here,
            // the boxes' outer light whole upon it.
            Column(Modifier.padding(start = LAB_COVER_BODY_START, top = LAB_COVER_PILL_REST).width(333.2.dp)) {
                IosSearchField(query, { query = it }, stringResource(R.string.app_library),
                    Modifier.padding(vertical = FolioSpace.MEDIUM.dp),
                    backdrop = sceneBackdrop, backdropBlurRadius = fieldBlur,
                    capsuleMinHeight = LIBRARY_PILL_HEIGHT_DP.dp)
                Spacer(Modifier.height(23.dp))
                categories.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = spec.labelZoneBottom),
                        horizontalArrangement = Arrangement.spacedBy(spec.rowGap)) {
                        row.forEach { (category, apps) ->
                            CategoryCard(stringResource(category.title), apps, Modifier.weight(1f),
                                backdrop = sceneBackdrop, backdropBlurRadius = fieldBlur, spec = spec,
                                onLaunch = { _, _ -> }, onOpen = {})
                        }
                        repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** Where the cover library's body starts on the stage: its left edge — the 16 dp edge margin
 *  LibraryOverlay lays, and the column's own 4 dp on top of it — and the rest above its pill,
 *  whose glass rests 59 dp from the cover's top, the field's own vertical padding carrying
 *  12 of them. */
private val LAB_COVER_BODY_START = 20.dp
private val LAB_COVER_PILL_REST = 47.dp

/** The rail half of the bench, live: the cover's Home drawn whole on the stage — the recorded
 *  wallpaper over the whole stage and the rail dock's glass surface standing where Home
 *  stands it, at its whole height — and the stage projected into the half, all of it
 *  answering the rail group's sliders as they move. */
@Composable
private fun GlassLabRailScene(state: LauncherState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val preset = duoRuntimePreset(state.presetFor(LayoutScreen.COVER), LAB_STAGE_WIDTH_DP, LAB_STAGE_HEIGHT_DP,
        configuration.classScale)
    // The cover Home's own geometry at the stage's measures, struck the way the Home preview
    // strikes it, so the rail takes the top, the height, the row height and the icon size
    // Home itself gives it — its lower cap included, whole.
    val geometry = homeGeometry(LAB_STAGE_WIDTH_DP, LAB_STAGE_HEIGHT_DP, preset, state.labels,
        statusHeight = if (state.verticalStatus) 180f else 0f, labelHeight = 20f,
        appRows = state.homeAppRows, dockSlots = state.dock.size, fillSpace = state.homeRows == 0,
        railControls = 0,
        widgetsFillRows = FeatureGate.WIDGETS_FILL_ROWS.isOpen(context),
        shrinkIconsForRows = state.homeRows > BASE_APP_ROWS,
        duoSpacing = FeatureGate.DUO_SPACING.isOpen(context))
    val sceneBackdrop = rememberLayerBackdrop()
    val appsById = remember(state.apps) { state.apps.associateBy { it.id } }
    val dockApps = remember(state.dock, appsById) { state.dock.filterNotNull().mapNotNull(appsById::get) }
    LabProjectedStage(modifier) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().layerBackdrop(sceneBackdrop)) { DuneWallpaper(Modifier.fillMaxSize()) }
            // The rail in its own lane, at its own top: the seat DockSection gives it on Home.
            Box(Modifier.align(railTop(state.leftHanded)).railEdge(state.leftHanded, 12.dp)
                .offset(y = geometry.dockTop.dp)) {
                GlassLabRail(state, preset, geometry, sceneBackdrop, dockApps)
            }
        }
    }
}

/** The folder panels' half of the bench, live (27.b.8.7.86): a stand-in, as the rail's scene is —
 *  a real folder carries its pager and its drag machinery with it, and none of that
 *  moves the panel's fill or its light. What stands here is the panel itself, struck through the
 *  very code the panels run: the true glass below and the trim with the panel branch, at the
 *  cover folder's own struck size and corner, centred on the stage over the recorded wallpaper.
 *  The field a real folder stands on is the library's blurred ground, which the bench does not
 *  rebuild; the panel's own light is what the panel knobs settle here, and it stands exactly as
 *  it stands in a folder.
 *
 *  Since 27.b.8.8.5 the panel stands here the way a settled home folder's panel stands on the
 *  device: as the true glass — the chain over the stage's recorded wallpaper, struck at the
 *  panel's own blur (the field's share of the shared radius with the recipe's blur over it
 *  until 27.b.8.10.3, the panel's own struck depth since), the very stack the split layer
 *  laid in Home's window while the panel stood in its own. Since 27.b.8.8.8 that stack is the
 *  library box's face — the shared chain and the palette tint at the recipe's alpha, with no
 *  veil, sheen or stack measures of the panels' over it — so the bench settles the face the
 *  device shows. The bench strikes the panel's own harder refraction too (27.b.8.8.10,
 *  PANEL_GLASS_REFRACTION_BOOST), as the panel's own call does since 27.b.8.10.0, when the
 *  panel came into Home's window and began laying this glass itself. The bench has no gate:
 *  the panel stands settled here by construction, as it stands nowhere else. */
@Composable
private fun GlassLabPanelScene(state: LauncherState, modifier: Modifier = Modifier) {
    val recipe = rememberGlassRecipe()
    // The panel's own tint, as the panel's own call takes it (27.b.8.10.8), and its
    // strength with it since 27.b.8.10.11; read here, the draw lambda cannot.
    val glassTint = FOLDER_PANEL_TINT
    val glassTintAlpha = recipe.folderPanelTintAlpha
    val panelShape = SuperellipsePanelShape(TILE_ICON_EXPONENT, 38.dp)
    // The lens over the stage takes the panel's corner-based twin (27.b.8.8.7), as the
    // panel's own lens does; the clips and the trim keep the plain shape, whose
    // outline is the same curve point for point.
    val panelGlassShape = SuperellipsePanelGlassShape(TILE_ICON_EXPONENT, 38.dp)
    val sceneBackdrop = rememberLayerBackdrop()
    LabProjectedStage(modifier) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().layerBackdrop(sceneBackdrop)) { DuneWallpaper(Modifier.fillMaxSize()) }
            Box(Modifier.align(Alignment.Center).size(296.9.dp, 353.5.dp)) {
                Box(Modifier.fillMaxSize()
                    .then(if (isRenderEffectSupported()) Modifier.drawBackdrop(sceneBackdrop, shape = { panelGlassShape },
                        effects = { folioGlassEffects(
                            FOLDER_PANEL_BLUR_DP,
                            recipe.bandDp, recipe.strengthDp * PANEL_GLASS_REFRACTION_BOOST,
                            exponent = TILE_ICON_EXPONENT) },
                        highlight = null, shadow = null,
                        onDrawSurface = { drawRect(glassTint.copy(alpha = glassTintAlpha),
                            blendMode = BlendMode.Luminosity) })
                    else Modifier)
                    .clip(panelShape))
                Box(Modifier.fillMaxSize().folioGlassTrim(panelShape, panel = true))
            }
        }
    }
}

/** The rail dock's glass surface, through the dock's own code path (see [GlassLabCompare]): the
 *  rail form's shape and blur, the dock tint, the rail branch of the trim on the rail group's
 *  knobs, and the dock's own apps standing in it — at the cover geometry's own measures: its
 *  whole height, its places on their own row height, its apps at its own dock icon size. */
@Composable
private fun GlassLabRail(state: LauncherState, preset: LayoutPreset, geometry: HomeGeometry, backdrop: Backdrop, dockApps: List<AppEntry>) {
    val recipe = rememberGlassRecipe()
    val rimHighlight = rememberFolioRimHighlight()
    val dockGlassTint = DockGlassTint
    // The rail form's fixed tint, as DockSection reads it since 27.b.8.7.93.
    val dockGlassAlpha = FOLIO_RAIL_TINT_ALPHA
    val railShape = RoundedCornerShape((preset.dockWidth * DUO_RAIL_RADIUS_FRACTION).dp)
    // The places the Side Bar shows whole, as DockSection shows them.
    val shownApps = dockApps.take(geometry.dockShownSlots)
    Box(Modifier.width(preset.dockWidth.dp).height(geometry.dockHeight.dp)
        .then(if (isRenderEffectSupported()) Modifier.drawBackdrop(backdrop, shape = { railShape },
            effects = { folioGlassEffects(FOLIO_RAIL_BLUR_DP, recipe.bandDp, recipe.strengthDp) },
            highlight = { rimHighlight },
            shadow = null,
            onDrawSurface = { drawRect(dockGlassTint.copy(alpha = dockGlassAlpha), blendMode = BlendMode.Luminosity) })
        else Modifier.background(dockGlassTint.copy(alpha = dockGlassAlpha), railShape))
        .folioGlassTrim(railShape, rail = true, railKnobs = true),
        contentAlignment = Alignment.TopCenter) {
        Column(Modifier.padding(vertical = FolioSpace.SNUG.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            shownApps.forEach { app ->
                Box(Modifier.height(geometry.dockRowHeight.dp), contentAlignment = Alignment.Center) {
                    AppIcon(app, null, Modifier.size(geometry.dockIcon.dp), shape = TileIconShape)
                }
            }
        }
    }
}
