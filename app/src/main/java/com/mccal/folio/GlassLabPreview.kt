package com.mccal.folio

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Glass Lab's comparison bench (27.b.8.7.16): the Duo's own captures at the top, whole frames
 * as they were taken — never cropped, only scaled to the room they have — and under them a live
 * Folio scene over Folio's kept copy of the wallpaper, so a slider move can be judged against the
 * Duo's glass on the same screen, in the same light.
 *
 * What stands in the scene is the real thing wherever the real thing can stand in a sheet. The
 * library half is the library itself: the real search pill and the real [CategoryCard]s, over the
 * library's own ground — the palette glass at the recipe's tint, the frost [LibraryOverlay] lays —
 * sampling a recording of the wallpaper copy and laying the settled entry's field blur under the
 * recipe exactly as the settled library does (panelBlur × 13.5 at the entry's rest). The cards are
 * fed the device's own apps, grouped the way [AppLibrary] groups them; only their taps are inert.
 *
 * The rail half is the one stand-in, and the reason is structural: the dock is not a widget but a
 * section of Home's frame (DockSection), driven by the pager's state, the drag state and the
 * library entry's springs — machinery a settings sheet does not have, whose gestures would have
 * no host here. What stands instead is the dock's own glass surface struck through the very code
 * the dock itself runs: the rail form's shape from the screen's own preset (its width, and the
 * Duo's third-of-the-short-side corner), the rail's own blur beside the shared recipe's band and
 * strength, the dock's tint at the status style's strength, the shared rim highlight, and the
 * trim with the rail branch and the rail group's knobs — over the same recorded wallpaper, with
 * the dock's own apps standing in it at the dock's own icon size. The glass the knobs tune is
 * identical; only the tiles' drag and launch are absent, and neither moves the light.
 */
@Composable
internal fun GlassLabPreview(state: LauncherState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FolioSpace.MEDIUM.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpace.MEDIUM.dp)) {
            DuoStill("lab/duo-library.b64", R.string.glass_lab_duo_library, Modifier.weight(1f))
            DuoStill("lab/duo-home.b64", R.string.glass_lab_duo_home, Modifier.weight(1f))
        }
        Text(stringResource(R.string.glass_lab_folio), color = Color.White.copy(alpha = .55f),
            fontSize = FolioType.FOOTNOTE.sp)
        GlassLabScene(state)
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

/** One Duo capture, whole: fitted into its share of the row at its own aspect, never cropped. */
@Composable
private fun DuoStill(asset: String, labelRes: Int, modifier: Modifier = Modifier) {
    val bitmap = rememberLabStill(asset)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(FolioSpace.TINY.dp)) {
        Text(stringResource(labelRes), color = Color.White.copy(alpha = .55f), fontSize = FolioType.FOOTNOTE.sp)
        if (bitmap != null) Image(bitmap, null,
            Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1))
                .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Fit)
    }
}

/** The live half of the bench: the library's pill and boxes and the rail dock's glass, over a
 *  recording of the wallpaper copy, all of it answering the lab's sliders as they move. */
@Composable
private fun GlassLabScene(state: LauncherState) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val recipe = rememberGlassRecipe()
    val screen = layoutScreenFor(configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat(),
        configuration.classScale)
    val preset = duoRuntimePreset(state.presetFor(screen), configuration.screenWidthDp.toFloat(),
        configuration.screenHeightDp.toFloat(), configuration.classScale)
    val spec = libraryBoxSpec(screen)
    val previewBackdrop = rememberLayerBackdrop()
    // The device's own categories, grouped and ordered the way AppLibrary groups and orders them.
    val categories by produceState(emptyList<Pair<LibraryCategory, List<AppEntry>>>(), state.apps) {
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            state.apps.groupBy { LibraryCategory.of(pm, (it.iconFrom ?: it).component.packageName) }
                .entries.sortedWith(compareBy({ it.key == LibraryCategory.OTHER }, { -it.value.size }))
                .take(2).map { it.key to it.value }
        }
    }
    val appsById = remember(state.apps) { state.apps.associateBy { it.id } }
    val dockApps = remember(state.dock, appsById) { state.dock.filterNotNull().mapNotNull(appsById::get).take(5) }
    var query by remember { mutableStateOf("") }
    // The settled library's field blur, as LibraryOverlay hands it to the elements at the entry's rest.
    val fieldBlur: () -> Float = { with(density) { (state.panelBlur * 13.5f).dp.toPx() } }
    Box(Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(18.dp))) {
        Box(Modifier.fillMaxSize().layerBackdrop(previewBackdrop)) { DuneWallpaper(Modifier.fillMaxSize()) }
        // The library's ground (27.b.8.6.7): the palette glass at the recipe's tint, and nothing else.
        Box(Modifier.fillMaxSize().background(Glass.copy(alpha = recipe.tintAlpha ?: GlassLab.BAKED_TINT_ALPHA)))
        Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(FolioSpace.MEDIUM.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IosSearchField(query, { query = it }, stringResource(R.string.app_library),
                    backdrop = previewBackdrop, backdropBlurRadius = fieldBlur)
                Row(horizontalArrangement = Arrangement.spacedBy(spec.gapH)) {
                    categories.forEach { (category, apps) ->
                        CategoryCard(stringResource(category.title), apps,
                            Modifier.weight(1f).widthIn(max = 176.dp),
                            backdrop = previewBackdrop, backdropBlurRadius = fieldBlur, spec = spec,
                            onLaunch = {}, onOpen = {})
                    }
                    if (categories.isEmpty()) Spacer(Modifier.weight(1f))
                }
            }
            GlassLabRail(state, preset, previewBackdrop, dockApps)
        }
    }
}

/** The rail dock's glass surface, through the dock's own code path (see [GlassLabPreview]): the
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
    Box(Modifier.width(preset.dockWidth.dp).fillMaxHeight()
        .then(if (isRenderEffectSupported()) Modifier.drawBackdrop(backdrop, shape = { railShape },
            effects = { folioGlassEffects(FOLIO_RAIL_BLUR_DP, recipe.bandDp, recipe.strengthDp) },
            highlight = { rimHighlight },
            shadow = null,
            onDrawSurface = { drawRect(dockGlassTint.copy(alpha = dockGlassAlpha), blendMode = BlendMode.Luminosity) })
        else Modifier.background(dockGlassTint.copy(alpha = dockGlassAlpha), railShape))
        .folioGlassTrim(railShape, rail = true, railKnobs = true),
        contentAlignment = Alignment.TopCenter) {
        Column(Modifier.padding(vertical = FolioSpace.SNUG.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            dockApps.forEach { app -> AppIcon(app, null, Modifier.size(iconSize), shape = TileIconShape) }
        }
    }
}
