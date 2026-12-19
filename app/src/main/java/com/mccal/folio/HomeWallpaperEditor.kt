package com.mccal.folio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Source { CURRENT, SYSTEM, COLOR, GRADIENT, PHOTO }

internal fun wallpaperFill(hue: Float, gradient: Boolean): Bitmap {
    val pixels = IntArray(512) { y ->
        val t = if (gradient) y / 511f else 0f
        android.graphics.Color.HSVToColor(floatArrayOf((hue + 55f * t) % 360f, .62f, .83f - .52f * t))
    }
    return Bitmap.createScaledBitmap(Bitmap.createBitmap(pixels, 1, pixels.size, Bitmap.Config.ARGB_8888), 512, 512, false)
}

private fun saveWallpaper(context: Context, key: WallpaperCopyKey, image: Bitmap): Boolean {
    val file = File.createTempFile("home-wallpaper", ".png", context.cacheDir)
    return try {
        file.outputStream().use { if (!image.compress(Bitmap.CompressFormat.PNG, 100, it)) return false }
        if (!storeFolioWallpaperOriginal(context, key, Uri.fromFile(file))) return false
        refreshSystemWallpaperCopy(context, key)
        FolioWallpaperState.bump()
        true
    } finally {
        file.delete()
    }
}

@Composable
internal fun HomeWallpaperEditor(state: LauncherState, page: Int, close: () -> Unit) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val screen = wallpaperCopyKeyFor(config)
    val aspect = config.screenWidthDp.toFloat() / config.screenHeightDp.coerceAtLeast(1)
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf(Source.CURRENT) }
    var hue by remember { mutableFloatStateOf(215f) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var blur by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) { photo = uri; source = Source.PHOTO }
    }
    // Do not re-decode a photo or repeatedly allocate gradients for transient slider positions.
    var angle by remember { mutableFloatStateOf(hue) }
    val preview by key(screen, source, angle, photo, blur) {
        produceState<Bitmap?>(null) {
            val choice = source
            val colorHue = angle
            val uri = photo
            val soften = blur
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = when (choice) {
                        Source.CURRENT -> SystemWallpaperCache.bitmapFor(screen) ?: loadSystemWallpaperCopy(context, screen)
                        Source.SYSTEM -> loadPhoneWallpaper(context, screen != WallpaperCopyKey.COVER)?.asAndroidBitmap()
                        Source.COLOR, Source.GRADIENT -> wallpaperFill(colorHue, choice == Source.GRADIENT)
                        Source.PHOTO -> ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, requireNotNull(uri))) { decoder, info, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            val size = info.size
                            val longest = maxOf(size.width, size.height)
                            if (longest > 2048) decoder.setTargetSize((size.width * 2048 / longest).coerceAtLeast(1),
                                (size.height * 2048 / longest).coerceAtLeast(1))
                        }
                    }
                    if (soften && raw != null) FrostBlur.blurred(raw, maxSide = 512, radius = 10) else raw
                }.getOrNull()
            }
            if (value == null && choice != Source.CURRENT)
                Toast.makeText(context, R.string.wallpaper_copy_status_failed, Toast.LENGTH_SHORT).show()
        }
    }
    FolioDialog(onDismissRequest = { if (!saving) close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        FolioDialogWindow(dim = 0f)
        Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(8.dp).testTag("home-wallpaper"), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FilledTonalButton(close, enabled = !saving) { Text(stringResource(R.string.cancel)) }
                Button(enabled = !saving && (preview != null || source == Source.CURRENT && !blur), onClick = {
                    val image = preview
                    if (source == Source.CURRENT && !blur) close()
                    else if (image != null) {
                        saving = true
                        val reset = source == Source.SYSTEM && !blur
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (reset) { clearFolioWallpaper(context, screen); true }
                                    else saveWallpaper(context, screen, image)
                                }.getOrDefault(false)
                            }
                            saving = false
                            if (ok) close() else Toast.makeText(context, R.string.that_photo_could_not_be_saved, Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text(stringResource(R.string.done)) }
            }
            Box(Modifier.weight(1f).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.widthIn(max = 480.dp).heightIn(max = 468.dp).aspectRatio(aspect)
                    .clip(RoundedCornerShape(FolioRadius.PANEL.dp)).background(Color.DarkGray)) {
                    preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), alignment = Alignment.BottomCenter,
                        contentScale = ContentScale.Crop) }
                    WallpaperHomeSample(state, page)
                }
            }
            if (source == Source.COLOR || source == Source.GRADIENT) {
                Slider(hue, { hue = it }, onValueChangeFinished = { angle = hue }, enabled = !saving, valueRange = 0f..360f,
                    modifier = Modifier.widthIn(max = 360.dp).description(R.string.wallpaper_tweak_hue))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                @Composable fun tool(icon: ImageVector, label: Int, selected: Boolean, action: () -> Unit) {
                    IconButton(action, Modifier.clip(CircleShape).background(if (selected) LocalAccent.current.fill else Color.DarkGray),
                        enabled = !saving) { Icon(icon, stringResource(label), tint = Color.White) }
                }
                tool(Icons.Rounded.Link, R.string.folio_wallpaper_use_system, source == Source.SYSTEM) { source = Source.SYSTEM }
                tool(Icons.Rounded.Circle, R.string.color, source == Source.COLOR) { source = Source.COLOR }
                tool(Icons.Rounded.Gradient, R.string.home_gradient, source == Source.GRADIENT) { source = Source.GRADIENT }
                tool(Icons.Rounded.Photo, R.string.background_photo, source == Source.PHOTO) {
                    runCatching { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }.onFailure {
                        Toast.makeText(context, R.string.the_photo_picker_is_unavailable, Toast.LENGTH_SHORT).show()
                    }
                }
                tool(Icons.Rounded.BlurOn, R.string.wallpaper_blur, blur) { blur = !blur }
            }
        }
    }
}
