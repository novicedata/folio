package com.mccal.folio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * iOS's Customize for Home: a short sheet over Home with the icon looks (Default, Dark, Clear, Tinted) drawn on one of your own
 * apps, so you pick by seeing it. The change applies at once and Home stays visible above the sheet. The same choice, and the rest
 * of the icon options, are still in Folio's settings.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CustomizeHomeSheet(
    sample: AppEntry?, style: IconStyle, tint: Long, tintFromWallpaper: Boolean,
    onStyle: (IconStyle) -> Unit, onTintFromWallpaper: () -> Unit, onTint: (Long) -> Unit, onDone: () -> Unit,
    dim: Boolean, labels: Boolean, onDim: (Boolean) -> Unit, onLabels: (Boolean) -> Unit,
    mode: AppearanceMode?, onMode: (AppearanceMode) -> Unit,
) {
    FolioDialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        FolioDialogWindow(dim = 0f)
        var origin by remember { mutableStateOf(Offset.Zero) }
        Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }
            .clickable(interactionSource = null, indication = null, onClick = onDone)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp), contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().dialogGlass(origin, 40, .45f, Color.Black)
                .clickable(interactionSource = null, indication = null) {}
                .verticalScroll(rememberScrollState()).padding(12.dp).testTag("customize-home-sheet"),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconToggleButton(dim, onDim) {
                        Icon(if (dim) Icons.Rounded.Brightness4 else Icons.Rounded.WbSunny,
                            stringResource(R.string.dim_wallpaper), tint = Color.White)
                    }
                    Text(stringResource(R.string.today_customize), color = Color.White, fontSize = FolioType.BODY.sp,
                        fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.weight(1f))
                    IconToggleButton(labels, onLabels) {
                        Icon(if (labels) Icons.Rounded.GridView else Icons.Rounded.CropSquare,
                            stringResource(R.string.labels), tint = Color.White)
                    }
                }
                FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(IconStyle.DEFAULT, IconStyle.DARK, IconStyle.CLEAR, IconStyle.TINTED).forEach { option ->
                        StyleTile(option, option == style, sample, { onStyle(option) }, Modifier.widthIn(min = 72.dp))
                    }
                }
                if (style == IconStyle.TINTED) {
                    TintSliders(tint, onTint)
                    IconToggleButton(tintFromWallpaper, { if (it) onTintFromWallpaper() else onTint(tint) }) {
                        Icon(Icons.Rounded.Colorize, stringResource(R.string.wallpaper_color),
                            tint = if (tintFromWallpaper) LocalAccent.current.ink else Color.White)
                    }
                }
                if (mode != null) FlowRow(Modifier.selectableGroup().clip(CircleShape).background(Color.Black.copy(alpha = .22f))) {
                    listOf(AppearanceMode.LIGHT to R.string.light, AppearanceMode.DARK to R.string.dark,
                        AppearanceMode.SYSTEM to R.string.automatic).forEach { (choice, label) ->
                        Text(stringResource(label), Modifier.clip(CircleShape)
                            .background(Color.White.copy(alpha = if (mode == choice) .25f else 0f))
                            .selectable(mode == choice, role = Role.RadioButton) { onMode(choice) }
                            .padding(horizontal = 14.dp, vertical = 10.dp), color = Color.White, fontSize = FolioType.FOOTNOTE.sp)
                    }
                }
            }
        }
    }
}

// Keep drags local. Persist only on release, so a sweep does not rewrite settings every frame.
@Composable
private fun TintSliders(tint: Long, commit: (Long) -> Unit) {
    val hsv = remember(tint) { FloatArray(3).also { android.graphics.Color.colorToHSV(tint.toInt(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1]) }
    val finish = { commit(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, 1f)).toLong().and(4294967295L)) }
    @Composable fun channel(label: Int, value: Float, colors: List<Color>, change: (Float) -> Unit) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(20.dp).clip(CircleShape).background(Brush.horizontalGradient(colors)))
            Slider(value, change, Modifier.description(label), onValueChangeFinished = finish,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent))
        }
    }
    channel(R.string.tint_color, hue / 360f, (0..6).map { Color.hsv(it * 60f, 1f, 1f) }) { hue = it * 360f }
    channel(R.string.wallpaper_tweak_saturation, saturation, listOf(Color.White, Color.hsv(hue, 1f, 1f))) { saturation = it }
}

/** One look, drawn on a real app, with its name under it. The picked one is ringed and read out as selected. */
@Composable
private fun StyleTile(style: IconStyle, selected: Boolean, sample: AppEntry?, onClick: () -> Unit, modifier: Modifier) {
    val frame = RoundedCornerShape(FolioRadius.CONTROL.dp)
    Column(modifier.clip(frame).background(Color.White.copy(alpha = if (selected) .22f else 0f)).selectable(selected, role = Role.RadioButton, onClick = onClick)
        .padding(vertical = FolioSpace.SMALL.dp).testTag("customize-style-${style.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
            if (sample != null) CompositionLocalProvider(LocalAppIconStyles provides mapOf(sample.id to AppIconOverride(style = style))) {
                AppIcon(sample, null, Modifier.size(56.dp), shape = TileIconShape, badge = false)
            }
        }
        Text(stringResource(style.label), color = Color.White.copy(alpha = if (selected) 1f else .6f), fontSize = FolioType.FOOTNOTE.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, softWrap = false, modifier = Modifier.padding(top = FolioSpace.TINY.dp))
    }
}

/**
 * The color Tinted icons take: the wallpaper's own (it follows when the wallpaper changes), or one of eight. Shared by
 * Customize and the settings page, so both offer the same choices.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IconTintSwatches(fromWallpaper: Boolean, tint: Long, onWallpaper: () -> Unit, onColor: (Long) -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurface
    FlowRow(Modifier.fillMaxWidth().padding(vertical = FolioSpace.SNUG.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(FolioSpace.COMPACT.dp),
        verticalArrangement = Arrangement.spacedBy(FolioSpace.COMPACT.dp)) {
        val tone = LocalWallpaperTone.current
        Box(Modifier.size(40.dp).clip(CircleShape)
            .background(wallpaperIconTint(tone)?.let { Color(it) } ?: Color.Gray)
            .then(if (fromWallpaper) Modifier.border(3.dp, ring, CircleShape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onWallpaper)
            .description(R.string.wallpaper_color).semantics { selected = fromWallpaper },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Wallpaper, null, tint = Color.Black.copy(alpha = .6f), modifier = Modifier.size(18.dp))
        }
        listOf(FolioColors.Value.Warning, FolioColors.Value.RedSoft, 0xFFFF7EB6, 0xFFBF8CFF, 0xFF64B5FF, 0xFF5EE0C4, 0xFF9BE15D, 0xFFE8E8E8).forEach { c ->
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                .then(if (!fromWallpaper && tint == c) Modifier.border(3.dp, ring, CircleShape) else Modifier)
                .clickable(role = Role.RadioButton) { onColor(c) }
                .description(R.string.tint_color).semantics { selected = !fromWallpaper && tint == c })
        }
    }
}
