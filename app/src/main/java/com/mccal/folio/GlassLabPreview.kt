package com.mccal.folio

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
 * bands in 27.b.8.7.18, its live half set at its real size in 27.b.8.7.19): a room of its own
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
 * What stands on the live half is the real thing wherever the real thing can stand in a dialog.
 * The library half is the library itself: the real search pill and the real [CategoryCard]s, over
 * the library's own ground — the palette glass at the recipe's tint, the frost [LibraryOverlay]
 * lays — sampling a recording of the wallpaper copy and laying the settled entry's field blur
 * under the recipe exactly as the settled library does (panelBlur × 13.5 at the entry's rest).
 * Four boxes stand there, not two, because a box's light rides on the ground under its own
 * bounds (27.b.8.7.9) and one box on one ground could not settle it. They stand as the library
 * itself stands them — two across at the body's own spacing, under the pill at the header's own
 * gap — on a stage of the real body's own width for the screen, centred in the half and clipped
 * at its edges: the scene is never stretched or spread to fit its room (27.b.8.7.18 filled the
 * half with a column that spread the boxes down the whole frame on even spacing, so the boxes
 * grew past their real size and, their rows together taller than the band, overlapped and ate
 * each other's icons). Only the stage's ground moves: the recorded wallpaper is laid a quarter
 * taller than the stage and centred on it, so the two rows stand on different bands of the
 * picture — the upper on the bright ground, the lower on the dark — as they do in the library
 * itself. The cards are fed the device's own apps, grouped the way [AppLibrary] groups them;
 * only their taps are inert.
 *
 * The rail half is the one stand-in, and the reason is structural: the dock is not a widget but a
 * section of Home's frame (DockSection), driven by the pager's state, the drag state and the
 * library entry's springs — machinery a dialog does not have, whose gestures would have no host
 * here. What stands instead is the dock's own glass surface struck through the very code the
 * dock itself runs: the rail form's shape from the screen's own preset (its width, and the Duo's
 * third-of-the-short-side corner), the rail's own blur beside the shared recipe's band and
 * strength, the dock's tint at the status style's strength, the shared rim highlight, and the
 * trim with the rail branch and the rail group's knobs — over the same recorded wallpaper, with
 * the dock's own apps standing in it at the dock's own icon size, at the rail's own height: its
 * places on their pitch, the floor term of the measure LayoutModel strikes the dock's height
 * from, never stretched to the room it stands in (27.b.8.7.19: the surface used to fill the
 * half's whole height, a long empty capsule trailing under its apps). The glass the knobs tune
 * is identical; only the tiles' drag and launch are absent, and neither moves the light.
 */

/** Which family of glass the bench is settling: the library's boxes and pill, or the rail's. */
private enum class LabTarget { LIBRARY, RAIL }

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
 *  the mechanism switch and Done share its head row, and the chosen target's three knobs stand
 *  under it, each on one compact row — the whole set inside the band in every posture. */
@Composable
private fun LabControlPanel(target: LabTarget, onTarget: (LabTarget) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.background(Color.Black.copy(alpha = .55f))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .18f)))
        Column(Modifier.fillMaxSize().padding(horizontal = FolioSpace.MEDIUM.dp, vertical = FolioSpace.SNUG.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IosSegmented(listOf(LabTarget.LIBRARY to stringResource(R.string.glass_group_library),
                    LabTarget.RAIL to stringResource(R.string.glass_group_rail)), target, onTarget,
                    Modifier.weight(1f), tag = "glass-lab-target")
                Text(stringResource(R.string.glass_fan_mode), color = Color.White, fontSize = FolioType.BODY.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = FolioSpace.MEDIUM.dp, end = FolioSpace.SNUG.dp).widthIn(max = 120.dp))
                IosSwitch(GlassLab.fanMode, { GlassLab.applyFanMode(it) }, Modifier.testTag("glass-fan-mode-switch"))
                TextButton(onClick = onDone) { Text(stringResource(R.string.done), color = Color.White) }
            }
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

/** The library half of the bench, live: the real search pill and four real [CategoryCard]s at
 *  their real sizes on a stage of the real library body's width, centred in the half and
 *  clipped at its edges, all of it answering the library group's sliders as they move. */
@Composable
private fun GlassLabLibraryScene(state: LauncherState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val recipe = rememberGlassRecipe()
    val screen = layoutScreenFor(configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat(),
        configuration.classScale)
    val spec = libraryBoxSpec(screen)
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
    // The stage's width: the real library body's own width on this screen, the measure
    // LibraryOverlay hands AppLibrary — the Duo's fixed 337 pt column on the cover, Home's four
    // upright columns (their boxes capped by the spec, as there), and unfolded the right-hand
    // column's fraction of the window less its edge margins and the rail's lane. Inside the
    // stage the layout is AppLibrary's own — the pill across the body, the boxes two across on
    // a 20 dp spacing with the label zone under each row — so a box's size is struck from the
    // stage exactly as the library strikes it from the body, and nothing is scaled or spread
    // to fit the half the stage stands in.
    val preset = duoRuntimePreset(state.presetFor(screen), configuration.screenWidthDp.toFloat(),
        configuration.screenHeightDp.toFloat(), configuration.classScale)
    val stageWidth = when (screen) {
        LayoutScreen.COVER -> 337.dp
        LayoutScreen.INNER_UPRIGHT -> (4f * DUO_PORTRAIT_COLUMN_PITCH_DP).dp
        LayoutScreen.INNER -> (configuration.screenWidthDp * EXPANDED_LIBRARY_COLUMN_FRACTION).dp - 32.dp -
            if (state.verticalStatus && !state.leftHanded) (preset.dockWidth + 12f).dp else 0.dp
    }
    // The rest between the pill and the first row of boxes, LibraryOverlay's own header gap.
    val headerGap = if (screen == LayoutScreen.COVER) 23.dp else 17.dp
    Box(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        // The stage itself: fixed width, its own height, centred in the half, its overflow
        // clipped evenly on both sides — the Duo's half beside it is shown whole and small;
        // this one is shown at its real size, as his library wears it.
        Box(Modifier.width(stageWidth).clipToBounds()) {
            // The stage's ground, recorded for its glass: the kept wallpaper copy, laid a
            // quarter taller than the stage and centred on it — the only thing about the
            // scene that moves, so the grid's two rows stand on different bands of the
            // picture (the upper on the bright ground, the lower on the dark), the way the
            // library's own first rows do.
            BoxWithConstraints(Modifier.matchParentSize().layerBackdrop(sceneBackdrop)) {
                Box(Modifier.align(Alignment.Center).fillMaxWidth()
                    .height(maxHeight * LAB_STAGE_WALLPAPER_SPAN)) {
                    DuneWallpaper(Modifier.fillMaxSize())
                }
            }
            // The library's ground (27.b.8.6.7): the palette glass at the recipe's tint, and nothing else.
            Box(Modifier.matchParentSize().background(Glass.copy(alpha = recipe.tintAlpha ?: GlassLab.BAKED_TINT_ALPHA)))
            Column {
                IosSearchField(query, { query = it }, stringResource(R.string.app_library),
                    Modifier.padding(vertical = FolioSpace.MEDIUM.dp),
                    backdrop = sceneBackdrop, backdropBlurRadius = fieldBlur)
                Spacer(Modifier.height(headerGap))
                categories.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = spec.labelZoneBottom),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { (category, apps) ->
                            CategoryCard(stringResource(category.title), apps, Modifier.weight(1f),
                                backdrop = sceneBackdrop, backdropBlurRadius = fieldBlur, spec = spec,
                                onLaunch = {}, onOpen = {})
                        }
                        repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** How much taller than its stage the library scene's recorded wallpaper is laid, so the
 *  stage's window onto the picture rides higher and lower than the stage itself and the two
 *  rows of boxes stand on different bands of it. The stage's own measures never read it. */
private const val LAB_STAGE_WALLPAPER_SPAN = 1.25f

/** The rail half of the bench, live: the rail dock's glass surface over the recorded wallpaper,
 *  answering the rail group's sliders as they move. */
@Composable
private fun GlassLabRailScene(state: LauncherState, modifier: Modifier = Modifier) {
    val configuration = LocalConfiguration.current
    val screen = layoutScreenFor(configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat(),
        configuration.classScale)
    val preset = duoRuntimePreset(state.presetFor(screen), configuration.screenWidthDp.toFloat(),
        configuration.screenHeightDp.toFloat(), configuration.classScale)
    val sceneBackdrop = rememberLayerBackdrop()
    val appsById = remember(state.apps) { state.apps.associateBy { it.id } }
    val dockApps = remember(state.dock, appsById) { state.dock.filterNotNull().mapNotNull(appsById::get).take(5) }
    Box(modifier.clipToBounds()) {
        Box(Modifier.fillMaxSize().layerBackdrop(sceneBackdrop)) { DuneWallpaper(Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlassLabRail(state, preset, sceneBackdrop, dockApps)
        }
    }
}

/** The rail dock's glass surface, through the dock's own code path (see [GlassLabCompare]): the
 *  rail form's shape and blur, the dock tint, the rail branch of the trim on the rail group's
 *  knobs, and the dock's own apps at the dock's own icon size standing in it. */
@Composable
private fun GlassLabRail(state: LauncherState, preset: LayoutPreset, backdrop: Backdrop, dockApps: List<AppEntry>) {
    val recipe = rememberGlassRecipe()
    val rimHighlight = rememberFolioRimHighlight()
    val dockGlassTint = DockGlassTint
    val dockGlassAlpha = recipe.tintAlpha ?: state.statusStyle.railGlass
    val railShape = RoundedCornerShape((preset.dockWidth * DUO_RAIL_RADIUS_FRACTION).dp)
    val iconSize = dockIconSize(preset.iconSize).dp
    // The rail's own height, never the room's: LayoutModel strikes the dock's height from its
    // places — so many places at their pitch, plus the ends' rest — and the surface here takes
    // that measure for the places it stands, its rows dividing what the ends leave, exactly as
    // DockSection's column divides it. (27.b.8.7.19: the surface filled the half's whole height
    // before, a long empty capsule trailing under its apps.)
    val pitch = if (preset.dockCompact) COMPACT_DOCK_PITCH else STANDARD_DOCK_PITCH
    val railHeight = (dockApps.size * pitch + 16f).dp
    val rowHeight = if (dockApps.isEmpty()) pitch.dp
        else ((railHeight - (FolioSpace.SNUG * 2).dp) / dockApps.size).coerceAtLeast(pitch.dp)
    Box(Modifier.width(preset.dockWidth.dp).height(railHeight)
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
            dockApps.forEach { app ->
                Box(Modifier.height(rowHeight), contentAlignment = Alignment.Center) {
                    AppIcon(app, null, Modifier.size(iconSize), shape = TileIconShape)
                }
            }
        }
    }
}
