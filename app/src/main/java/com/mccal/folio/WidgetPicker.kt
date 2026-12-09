package com.mccal.folio

import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.ui.res.stringResource
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.widget.RemoteViews
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.LinkedHashMap
import android.os.UserManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope

internal data class WidgetCatalogEntry(
    val provider: AppWidgetProviderInfo,
    val providerLabel: String,
    val appLabel: String,
    val description: String,
    val userSerial: Long = 0,
    val profileLabel: String,
    val isWork: Boolean = false,
    /** The app's icon, for the app row over the gallery; null if Android won't give one. */
    val appIcon: Bitmap? = null,
)

internal data class WidgetPickerSession(
    val provider: AppWidgetProviderInfo?,
    val slot: Int,
    val span: WidgetSpan,
    val pointer: Offset,
    val dragging: Boolean,
    val targetIndex: Int? = null,
    val candidate: WidgetPlacement? = null,
    val builtinId: Int? = null,
)

internal fun widgetCatalog(context: Context, providers: List<AppWidgetProviderInfo>, profile: AppProfile): List<WidgetCatalogEntry> {
    val pm = context.packageManager
    val launcherApps = context.getSystemService(LauncherApps::class.java)
    // One icon per app, not per widget: the pack with 430 widgets is still one icon.
    val icons = HashMap<String, Bitmap?>()
    return providers.map { provider ->
        val packageName = provider.provider.packageName
        val appLabel = runCatching {
            launcherApps.getApplicationInfo(packageName, 0, provider.profile).loadLabel(pm).toString()
        }.recoverCatching {
            if (provider.profile != Process.myUserHandle()) throw it
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }
            .getOrDefault(packageName)
        val providerLabel = provider.loadLabel(pm).toString()
        val description = runCatching { provider.loadDescription(context)?.toString().orEmpty() }.getOrDefault("")
        val icon = icons.getOrPut("$packageName/${provider.profile.hashCode()}") {
            runCatching { launcherApps.getApplicationInfo(packageName, 0, provider.profile).loadIcon(pm).iconBitmap() }.getOrNull()
        }
        WidgetCatalogEntry(provider, providerLabel, appLabel, description, profile.userSerial, profile.label, profile.isWork, icon)
    }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.providerLabel.lowercase() }))
}

private sealed interface CatalogPreview {
    data class Remote(val views: RemoteViews) : CatalogPreview
    data class Picture(val bitmap: Bitmap) : CatalogPreview
    data object Missing : CatalogPreview
}

private object WidgetPreviewCache {
    private const val MAX_BYTES = 16 * 1024 * 1024
    private val values = object : LinkedHashMap<String, CatalogPreview>(16, .75f, true) {}
    private var bytes = 0
    @Synchronized fun get(key: String) = values[key]
    @Synchronized fun put(key: String, value: CatalogPreview) {
        values.remove(key)?.let { bytes -= it.cost }
        values[key] = value; bytes += value.cost
        val iterator = values.entries.iterator()
        while (bytes > MAX_BYTES && iterator.hasNext()) { bytes -= iterator.next().value.cost; iterator.remove() }
    }
    private val CatalogPreview.cost get() = when (this) {
        is CatalogPreview.Picture -> bitmap.allocationByteCount
        is CatalogPreview.Remote -> 64 * 1024
        CatalogPreview.Missing -> 1
    }
}

private suspend fun loadWidgetPreview(context: Context, provider: AppWidgetProviderInfo, span: WidgetSpan): CatalogPreview {
    val density = context.resources.displayMetrics.densityDpi
    val key = "${provider.provider.flattenToString()}|${provider.profile.hashCode()}|$density|${span.width}x${span.height}"
    WidgetPreviewCache.get(key)?.let { return it }
    val loaded = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        var remote: RemoteViews? = null
        if (android.os.Build.VERSION.SDK_INT >= 35 &&
            provider.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0) {
            remote = runCatching { manager.getWidgetPreview(provider.provider, provider.profile,
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) }.getOrNull()
        }
        if (remote == null && provider.previewLayout != 0)
            remote = runCatching { RemoteViews(provider.provider.packageName, provider.previewLayout) }.getOrNull()
        remote?.let(CatalogPreview::Remote) ?: run {
            val drawable = runCatching { provider.loadPreviewImage(context, density) }.getOrNull()
                ?: runCatching { provider.loadIcon(context, density) }.getOrNull()
            drawable
        }
    }
    // Drawable.draw may touch theme/view state. Convert it on Compose's UI thread; only resource
    // discovery and generated-preview IPC belong on the worker dispatcher.
    val result = when (loaded) {
        is CatalogPreview -> loaded
        is Drawable -> CatalogPreview.Picture(loaded.catalogBitmap())
        else -> CatalogPreview.Missing
    }
    WidgetPreviewCache.put(key, result)
    return result
}

/** An app icon at the size the app row draws it (44 dp on a dense screen), so 800 widgets don't cost 800 icons. */
private fun Drawable.iconBitmap(size: Int = 144): Bitmap =
    Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
        setBounds(0, 0, size, size)
        draw(android.graphics.Canvas(bitmap))
    }

private fun Drawable.catalogBitmap(): Bitmap {
    val sourceWidth = intrinsicWidth.takeIf { it > 0 } ?: 144
    val sourceHeight = intrinsicHeight.takeIf { it > 0 } ?: 144
    val scale = minOf(1f, 720f / sourceWidth, 480f / sourceHeight)
    val w = (sourceWidth * scale).toInt().coerceAtLeast(1)
    val h = (sourceHeight * scale).toInt().coerceAtLeast(1)
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = android.graphics.Canvas(bitmap)
        setBounds(0, 0, w, h)
        draw(canvas)
    }
}

@Composable
internal fun WidgetProviderPreview(entry: WidgetCatalogEntry, span: WidgetSpan, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val preview by produceState<CatalogPreview?>(null, entry.provider, span, context.resources.displayMetrics.densityDpi) {
        value = loadWidgetPreview(context, entry.provider, span)
    }
    Box(modifier.background(Color.White.copy(alpha = .1f)), contentAlignment = Alignment.Center) {
        when (val value = preview) {
            is CatalogPreview.Remote -> AndroidView(factory = { previewContext ->
                object : android.widget.FrameLayout(previewContext) {
                    override fun dispatchTouchEvent(event: android.view.MotionEvent?): Boolean = false
                }.apply {
                    importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    isFocusable = false
                    isClickable = false
                    runCatching { addView(value.views.apply(previewContext, this)) }
                        .onFailure { addView(android.widget.TextView(previewContext).apply { text = entry.providerLabel
                            FolioFonts.textTypeface(androidx.compose.ui.text.font.FontWeight.Normal)?.let { typeface = it } }) }
                }
            }, modifier = Modifier.fillMaxSize().padding(FolioSpace.SNUG.dp))
            is CatalogPreview.Picture -> Image(value.bitmap.asImageBitmap(), null, Modifier.fillMaxSize().padding(FolioSpace.SMALL.dp),
                contentScale = ContentScale.Fit)
            CatalogPreview.Missing -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(entry.providerLabel, style = MaterialTheme.typography.bodySmall, color = Color.White)
                Text("${span.width} × ${span.height}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .6f))
            }
            null -> SnapLoader(size = 26.dp, color = Color.White)
        }
    }
}

@Composable
internal fun VisualWidgetPicker(
    entries: List<WidgetCatalogEntry>?,
    profiles: List<AppProfile>,
    selectedProfile: AppProfile,
    onSelectProfile: (AppProfile) -> Unit,
    onTurnOnWork: (Long) -> Unit,
    hiddenForDrag: Boolean,
    footprint: (AppWidgetProviderInfo) -> WidgetSpan?,
    onBack: () -> Unit,
    onTap: (AppWidgetProviderInfo) -> Unit,
    onBuiltin: (Int) -> Unit,
    onDragStart: (AppWidgetProviderInfo, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: () -> Unit,
    onCancelDrag: () -> Unit,
    /** Where a widget added now will go ("Adding to Home, page 2", "Adding to Today View"), or null when it goes to the first free spot. */
    destination: String? = null,
    /** A widget's size limits, for the size switch in the second step. */
    constraintsOf: (AppWidgetProviderInfo) -> WidgetSpanConstraints? = { null },
    /** The Home page the widget is going to, for the page map in the second step; null for the Today View and stacks, which add at the widget's own size. */
    placement: PickerPlacement? = null,
    /** Adds a widget (a provider, or one of Folio's by id) at a Home cell and size chosen on the page map. */
    onAddAt: (AppWidgetProviderInfo?, Int?, Int, WidgetSpan) -> Unit = { _, _, _, _ -> },
    /** Told the size chosen in the second step just before [onTap] or [onBuiltin] runs: the placement mode reads it
     *  for the spot on Home itself, and an add with no page map (the Today View above all) reads it for the span the
     *  widget stands at there (27.b.8.11.7). */
    onPlaceSize: (WidgetSpan) -> Unit = {},
) {
    val wide = LocalConfiguration.current.screenWidthDp >= WIDE_PICKER_MIN_DP
    val widgetPanelLabel = stringResource(R.string.widget_panel_title)
    val suggestionsLabel = stringResource(R.string.suggestions)
    val bigClockLabel = stringResource(R.string.big_clock)
    val photosLabel = stringResource(R.string.photos_widget)
    val photoWidgetOpen = rememberGateOpen(FeatureGate.PHOTO_WIDGET)
    val searchLabel = stringResource(R.string.search)
    val searchWidgetOpen = rememberGateOpen(FeatureGate.SEARCH_WIDGET)
    val upNextLabel = stringResource(R.string.up_next)
    val dateLabel = stringResource(R.string.date)
    val clockLabel = stringResource(R.string.clock)
    val folioLabel = stringResource(R.string.folio)
    var query by rememberSaveable { mutableStateOf("") }
    val latestDragStart by rememberUpdatedState(onDragStart)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestDrop by rememberUpdatedState(onDrop)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val words = query.trim().lowercase()
    // The app row: one app's widgets at a time, the Notification App Row's habit (after Axon by Nepeta). On a phone
    // with one 430-widget pack, grouping by app alone put that pack in front of everything else.
    var selectedApp by rememberSaveable { mutableStateOf<String?>(null) }
    // Apps whose "Show all" was tapped; the rest show one row each.
    var expandedApps by remember { mutableStateOf(emptySet<String>()) }
    val folioIcon = remember { runCatching { context.packageManager.getApplicationIcon(context.packageName).iconBitmap() }.getOrNull() }
    val showFolio = selectedProfile.isPersonal
    val apps = remember(entries, showFolio) {
        (if (showFolio) listOf(FOLIO_WIDGETS to folioIcon) else emptyList()) +
            entries.orEmpty().groupBy { it.appLabel }.map { (label, group) -> label to group.first().appIcon }
    }
    val filtered = remember(entries, words, selectedApp) { entries.orEmpty().filter { entry ->
        (selectedApp == null || (selectedApp != FOLIO_WIDGETS && entry.appLabel == selectedApp)) &&
        matchesWidgetSearch(words, entry.appLabel, entry.providerLabel, entry.description, entry.provider.provider.packageName)
    } }
    val allBuiltins = listOf(Triple(CLOCK_WIDGET, clockLabel, Icons.Rounded.Schedule), Triple(DATE_WIDGET, dateLabel, Icons.Rounded.CalendarToday),
        Triple(UP_NEXT_WIDGET, upNextLabel, androidx.compose.material.icons.Icons.AutoMirrored.Rounded.EventNote), Triple(BIG_CLOCK_WIDGET, bigClockLabel, Icons.Rounded.LockClock), Triple(SUGGESTIONS_WIDGET, suggestionsLabel, androidx.compose.material.icons.Icons.Rounded.AutoAwesome),
        Triple(PHOTO_WIDGET, photosLabel, Icons.Rounded.PhotoLibrary), Triple(SEARCH_WIDGET, searchLabel, Icons.Rounded.Search),
        Triple(INFO_WIDGET, widgetPanelLabel, Icons.Rounded.Widgets))
        .filter { it.first != PHOTO_WIDGET || photoWidgetOpen }
        .filter { it.first != SEARCH_WIDGET || searchWidgetOpen }
    // Folio's own widgets are searchable like any app's, and shown with the Folio chip or while browsing.
    val builtins = if ((selectedApp == null || selectedApp == FOLIO_WIDGETS) && selectedProfile.isPersonal)
        allBuiltins.filter { matchesWidgetSearch(words, it.second, folioLabel) } else emptyList()
    // iOS widget gallery: dark glass, large title, search capsule, grid of preview cards grouped by app.
    val ink = Color.White
    val secondary = FolioColors.SecondaryLabel
    // The second step: one widget chosen from the gallery, shown large with its size switch and page map. A key, not the entry, so it survives
    // the gallery reloading; "p:" is a provider (with its profile), "b:" one of Folio's own.
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val chosenEntry = chosen?.takeIf { it.startsWith("p:") }?.let { key -> entries.orEmpty().firstOrNull { providerKey(it) == key } }
    val chosenBuiltin = chosen?.takeIf { it.startsWith("b:") }?.drop(2)?.toIntOrNull()?.let { id -> allBuiltins.firstOrNull { it.first == id } }
    androidx.activity.compose.BackHandler(enabled = !hiddenForDrag && (chosenEntry != null || chosenBuiltin != null)) { chosen = null }
    Surface(Modifier.fillMaxSize().alpha(if (hiddenForDrag) 0f else 1f)
        .then(if (hiddenForDrag) Modifier.clearAndSetSemantics { }.focusProperties { canFocus = false } else Modifier)
        .testTag("visual-widget-picker"),
        color = Color(0xFF111114), contentColor = ink) {
        if (chosenEntry != null) WidgetDetail(chosenEntry.providerLabel, if (chosenEntry.isWork) "${chosenEntry.appLabel} · ${chosenEntry.profileLabel}" else chosenEntry.appLabel,
            chosenEntry.description, constraintsOf(chosenEntry.provider), footprint(chosenEntry.provider) ?: WidgetSpan(2, 2), placement,
            onBack = { chosen = null },
            onAdd = { index, span ->
                chosen = null
                // Off the page map (the Today View, a stack, a replacement the map cannot
                // draw) the chosen size travels by [onPlaceSize], as it does for the place
                // button below: [onTap] had no other way to hear it, and a size picked here
                // was dropped on the floor (27.b.8.11.7).
                if (placement != null && index != null) onAddAt(chosenEntry.provider, null, index, span)
                else { onPlaceSize(span); onTap(chosenEntry.provider) }
            }, onPlace = { span -> chosen = null; onPlaceSize(span); onTap(chosenEntry.provider) }) { size -> WidgetProviderPreview(chosenEntry, size, Modifier.fillMaxSize()) }
        else if (chosenBuiltin != null) WidgetDetail(chosenBuiltin.second, folioLabel, "", builtinWidgetConstraints(chosenBuiltin.first),
            builtinDefaultSpan(chosenBuiltin.first), placement,
            onBack = { chosen = null },
            onAdd = { index, span ->
                chosen = null
                if (placement != null && index != null) onAddAt(null, chosenBuiltin.first, index, span)
                else { onPlaceSize(span); onBuiltin(chosenBuiltin.first) }
            }, onPlace = { span -> chosen = null; onPlaceSize(span); onBuiltin(chosenBuiltin.first) }) { BuiltinLivePreview(chosenBuiltin.first, Modifier.fillMaxSize()) }
        else Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.folioSafeTop).navigationBarsPadding().padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = FolioSpace.SNUG.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.widgets), color = ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(Modifier.size(FolioTouch.MIN.dp).clickable(onClickLabel = stringResource(R.string.close), onClick = onBack),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = ink, modifier = Modifier.size(20.dp))
                    }
                }
            }
            destination?.let {
                // The picker knows where it was opened from; saying so beats adding a widget to a place you did not expect.
                Text(it, color = LocalAccent.current.ink, fontSize = FolioType.COMPACT.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = FolioSpace.SMALL.dp).clip(CircleShape).background(LocalAccent.current.fill.copy(alpha = .18f))
                        .padding(horizontal = FolioSpace.MEDIUM.dp, vertical = FolioSpace.SMALL.dp).testTag("widget-picker-destination"))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = FolioSpace.MEDIUM.dp).clip(RoundedCornerShape(FolioRadius.ROW.dp)).background(Color.White.copy(alpha = .12f))
                .padding(horizontal = FolioSpace.MEDIUM.dp, vertical = FolioSpace.COMPACT.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = secondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.search_widgets), color = secondary, fontSize = FolioType.BODY.sp)
                    androidx.compose.foundation.text.BasicTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("widget-catalog-search"),
                        singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FolioFonts.Text, color = ink, fontSize = FolioType.BODY.sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(ink))
                }
            }
            if (apps.size > 1 && !wide) WidgetAppRow(apps.map { (key, icon) -> key to icon }, selectedApp, labelOf = { if (it == FOLIO_WIDGETS) folioLabel else it }) { app ->
                selectedApp = if (selectedApp == app) null else app
                focusManager.clearFocus(); keyboard?.hide()
            }
            if (profiles.any { it.isWork }) Row(Modifier.fillMaxWidth().padding(bottom = FolioSpace.COMPACT.dp),
                horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
                profiles.forEach { profile ->
                    val selected = profile.userSerial == selectedProfile.userSerial
                    Text(profile.label, color = if (selected) Color.Black else ink, fontSize = FolioType.COMPACT.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(CircleShape).background(if (selected) Color.White else Color.White.copy(alpha = .14f))
                            .clickable { onSelectProfile(profile) }.padding(horizontal = FolioSpace.COMFY.dp, vertical = FolioSpace.SMALL.dp))
                }
            }
            if (!selectedProfile.available || !selectedProfile.unlocked || selectedProfile.quiet) {
                Column(Modifier.fillMaxWidth().padding(FolioSpace.XXL.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (selectedProfile.quiet) stringResource(R.string.work_apps_are_paused)
                        else stringResource(R.string.work_profile_is_unavailable), color = secondary)
                    if (selectedProfile.isWork) FolioButton(stringResource(R.string.turn_on), { onTurnOnWork(selectedProfile.userSerial) },
                        Modifier.padding(top = FolioSpace.MEDIUM.dp))
                }
            }
            val catalogState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            val appCounts = remember(entries, builtins.size) { entries.orEmpty().groupingBy { it.appLabel }.eachCount() }
            // Unfolded, the apps stand in a list beside the gallery instead of a row above it: no second step, every widget of the app at once.
            Row(Modifier.fillMaxSize()) {
            if (wide && apps.size > 1) WidgetAppList(apps, selectedApp, labelOf = { if (it == FOLIO_WIDGETS) folioLabel else it },
                countOf = { if (it == FOLIO_WIDGETS) allBuiltins.size else appCounts[it] ?: 0 }, allLabel = stringResource(R.string.all_widgets)) { app ->
                selectedApp = if (app == null || selectedApp == app) null else app
                focusManager.clearFocus(); keyboard?.hide()
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            // The same count GridCells.Adaptive(168.dp) arrives at, so a capped app is exactly one full row.
            val columns = maxOf(((maxWidth + FolioSpace.COMFY.dp) / (168.dp + FolioSpace.COMFY.dp)).toInt(), 1)
            LazyVerticalGrid(GridCells.Adaptive(168.dp), Modifier.fillMaxSize().edgeFade(catalogState).testTag("widget-catalog-list"), state = catalogState,
                horizontalArrangement = Arrangement.spacedBy(FolioSpace.COMFY.dp), verticalArrangement = Arrangement.spacedBy(FolioSpace.COMFY.dp),
                contentPadding = PaddingValues(bottom = 24.dp)) {
                fun showAll(app: String, count: Int) = item("more-$app", span = { GridItemSpan(maxLineSpan) }) {
                    Text(pluralStringResource(R.plurals.show_all_widgets, count, count), color = LocalAccent.current.fill,
                        fontSize = FolioType.BODY.sp, modifier = Modifier.heightIn(min = FolioTouch.MIN.dp).wrapContentHeight()
                            .clickable { expandedApps = expandedApps + app }.padding(horizontal = FolioSpace.HAIR.dp).testTag("widget-show-all-${if (app == FOLIO_WIDGETS) "folio" else app}"))
                }
                fun header(key: String, title: String, count: Int? = null) = item(key, span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.padding(top = FolioSpace.MEDIUM.dp, start = FolioSpace.HAIR.dp), verticalAlignment = Alignment.Bottom) {
                        Text(title, color = ink, fontSize = FolioType.TITLE3.sp, fontWeight = FontWeight.SemiBold)
                        count?.let { Text("  $it", color = secondary, fontSize = FolioType.FOOTNOTE.sp) }
                    }
                }
                if (entries == null) item("catalog-loading", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.TopCenter) { SnapLoader(size = 40.dp, color = ink) }
                }
                if (builtins.isNotEmpty()) {
                    // Folio's own widgets follow the same rule as any app's: one row while browsing.
                    val cappedFolio = selectedApp == null && FOLIO_WIDGETS !in expandedApps && builtins.size > columns
                    header("duo-widgets", folioLabel, if (cappedFolio) builtins.size else null)
                    items(if (cappedFolio) builtins.take(columns) else builtins, key = { "builtin-${it.first}" }) { (id, label, _) ->
                        GalleryCard(label, stringResource(R.string.folio), stringResource(when (id) { BIG_CLOCK_WIDGET, MUSIC_WIDGET, SEARCH_WIDGET -> R.string.wide; PHOTO_WIDGET -> R.string.tall; else -> R.string.small }), Modifier.testTag("widget-builtin-$id")
                            .clickable { focusManager.clearFocus(); keyboard?.hide(); chosen = "b:$id" }) {
                            // The widget itself, drawn live at the size it starts at: the Clock shows the time, Up Next the next event.
                            val start = builtinDefaultSpan(id)
                            val real = placement?.contentSize?.invoke(start, 2)
                            BuiltinLivePreview(id, Modifier.fillMaxWidth().then(if (real == null) Modifier.aspectRatio((start.width.toFloat() / start.height).coerceIn(.7f, 2.2f)).clip(RoundedCornerShape(FolioRadius.NOTIFICATION.dp)) else Modifier), real)
                        }
                    }
                    if (cappedFolio) showAll(FOLIO_WIDGETS, builtins.size)
                }
                filtered.groupBy { it.appLabel }.forEach { (app, group) ->
                    // Browsing shows one row per app; searching, choosing the app, or Show All shows the lot.
                    val capped = words.isEmpty() && selectedApp == null && app !in expandedApps && group.size > columns
                    header("header-$app", app, if (capped) group.size else null)
                    items(if (capped) group.take(columns) else group, key = { it.provider.provider.flattenToString() }) { entry ->
                        val span = footprint(entry.provider)
                        var origin by remember { mutableStateOf(Offset.Zero) }
                        val sizeName = span?.let { when { it.width <= 2 && it.height <= 2 -> stringResource(R.string.small); it.height <= 2 -> stringResource(R.string.medium); else -> stringResource(R.string.large) } }
                        GalleryCard(entry.providerLabel, if (entry.isWork) "${entry.appLabel} · ${entry.profileLabel}" else entry.appLabel,
                            span?.let { "$sizeName · ${it.width} × ${it.height}" } ?: stringResource(R.string.doesn_t_fit_this_layout),
                            Modifier.testTag("widget-provider-${entry.provider.provider.flattenToString()}${if (entry.isWork) "-profile-${entry.userSerial}" else ""}")
                                .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
                                .pointerInput(entry.provider) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { point ->
                                            focusManager.clearFocus(); keyboard?.hide()
                                            latestDragStart(entry.provider, origin + point)
                                        },
                                        onDrag = { change, _ -> change.consume(); latestDrag(origin + change.position) },
                                        onDragEnd = { latestDrop() }, onDragCancel = { latestCancelDrag() })
                                }.clickable(enabled = span != null, onClick = {
                                    focusManager.clearFocus(); keyboard?.hide(); chosen = providerKey(entry)
                                }),
                            dimmed = span == null,
                            // Under a heading that already names the app the widget's own description is more use; a search crosses apps, so it keeps the app name.
                            description = entry.description.takeIf { words.isEmpty() && !entry.isWork }) {
                            val ratio = span?.let { it.width.toFloat() / it.height } ?: 1f
                            val previewTag = "widget-preview-${entry.provider.provider.flattenToString()}${if (entry.isWork) "-profile-${entry.userSerial}" else ""}"
                            Box(Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(.7f, 2.2f)).clip(RoundedCornerShape(22.dp)).testTag(previewTag)) {
                                WidgetProviderPreview(entry, span ?: WidgetSpan(2, 2), Modifier.fillMaxSize())
                            }
                        }
                    }
                    if (capped) showAll(app, group.size)
                }
                if (galleryIsEmpty(entries != null, filtered.size, builtins.size)) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.no_widgets_found), color = secondary, modifier = Modifier.padding(FolioSpace.XL.dp))
                }
            }
            }
            }
        }
    }
}

/** The key the picker keeps for a chosen provider: the widget and the profile it is in, so a work widget is not taken for a personal one. */
private fun providerKey(entry: WidgetCatalogEntry) = "p:${entry.provider.provider.flattenToString()}|${entry.userSerial}"

/**
 * One of Folio's own widgets, drawn live the way Home draws it (the Clock shows the time, Up Next the next event) over a soft accent backdrop
 * where the glass has something to show against. It does nothing when touched: the card or step around it takes the tap.
 */
@Composable
private fun BuiltinLivePreview(id: Int, modifier: Modifier = Modifier, real: WidgetContentSize? = null) {
    CompositionLocalProvider(LocalHomeInk provides HomeInk(dark = false)) {
        BoxWithConstraints(modifier.clearAndSetSemantics { }) {
            // With the size it has on Home, the card is laid out at that size and scaled to the box, so it shows what Home shows; the backdrop follows its corners.
            val scale = if (real != null) maxWidth.value / real.widthDp else 1f
            val shape = RoundedCornerShape(((if (real != null) FolioRadius.PANEL * scale else FolioRadius.NOTIFICATION.toFloat())).dp)
            Box(Modifier.fillMaxWidth().clip(shape).background(LocalAccent.current.fill.copy(alpha = .55f))) {
                if (real != null) ScaledPreview(real, scale, Modifier.clip(shape)) { BuiltinWidgetCard(id, -1) {} }
                else BuiltinWidgetCard(id, -1) {}
            }
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}

/**
 * One widget in the gallery, Apple's way: the preview large with no frame around it and a plus in its corner, the name under it, then what
 * the widget says about itself ([description], or the app's name when it says nothing) and how big it will be. The whole card adds it.
 */
@Composable
private fun GalleryCard(title: String, subtitle: String, detail: String, modifier: Modifier, dimmed: Boolean = false,
    description: String? = null, preview: @Composable () -> Unit) {
    Column(modifier.alpha(if (dimmed) .45f else 1f).padding(vertical = FolioSpace.SMALL.dp)) {
        Box {
            preview()
            if (!dimmed) Box(Modifier.align(Alignment.BottomEnd).padding(FolioSpace.SMALL.dp).size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Text(title, color = Color.White, fontSize = FolioType.SUBHEAD.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = FolioSpace.COMPACT.dp, start = FolioSpace.HAIR.dp))
        Text(description?.takeIf { it.isNotBlank() } ?: subtitle, color = FolioColors.SecondaryLabel, fontSize = FolioType.FOOTNOTE.sp, maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = FolioSpace.HAIR.dp))
        // Secondary, not fainter: at .45 on the picker's near-black the size line read about 4.3:1, under AA.
        Text(detail, color = FolioColors.SecondaryLabel, fontSize = FolioType.GROUP_LABEL.sp, maxLines = 1, modifier = Modifier.padding(start = FolioSpace.HAIR.dp, bottom = FolioSpace.HAIR.dp))
    }
}

/** The window width, in dp, from which the picker puts its app list beside the gallery (an unfolded Fold, a tablet). */
internal const val WIDE_PICKER_MIN_DP = 720

/** The app row's key for Folio's own widgets: not an app label, so no installed app can be mistaken for it. */
private const val FOLIO_WIDGETS = "\u0000folio"

/**
 * A row of app icons over the gallery. Tapping one shows only that app's widgets; tapping it again shows them all.
 * Every app is one icon here however many widgets it has, which is what keeps a large widget pack from being a wall.
 */
@Composable
private fun WidgetAppRow(apps: List<Pair<String, Bitmap?>>, selected: String?, labelOf: (String) -> String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().padding(bottom = FolioSpace.COMPACT.dp).testTag("widget-app-row"),
        horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
        items(apps, key = { it.first }) { (key, icon) ->
            val on = key == selected
            val label = labelOf(key)
            Column(Modifier.width(72.dp).clip(RoundedCornerShape(FolioRadius.PANEL.dp))
                .background(if (on) Color.White.copy(alpha = .16f) else Color.Transparent)
                .selectable(on, onClick = { onSelect(key) }, role = androidx.compose.ui.semantics.Role.Tab)
                .padding(vertical = FolioSpace.SMALL.dp).testTag("widget-app-${if (key == FOLIO_WIDGETS) "folio" else key}"),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = .1f)), contentAlignment = Alignment.Center) {
                    icon?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                        ?: Icon(Icons.Rounded.Widgets, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Text(label, color = if (on) Color.White else FolioColors.SecondaryLabel, fontSize = FolioType.GROUP_LABEL.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = FolioSpace.HAIR.dp, start = 2.dp, end = 2.dp))
            }
        }
    }
}

/**
 * The wide picker's app list: "All widgets", then every app with its icon and how many widgets it has. The same keys and test tags as the
 * [WidgetAppRow] a phone shows, so choosing an app works the same; tapping the chosen one again (or All widgets) shows everything.
 */
@Composable
private fun WidgetAppList(apps: List<Pair<String, Bitmap?>>, selected: String?, labelOf: (String) -> String, countOf: (String) -> Int,
    allLabel: String, onSelect: (String?) -> Unit) {
    androidx.compose.foundation.lazy.LazyColumn(Modifier.width(264.dp).fillMaxHeight().padding(end = FolioSpace.MEDIUM.dp).testTag("widget-app-list"),
        verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "all") {
            Row(Modifier.fillMaxWidth().heightIn(min = FolioTouch.MIN.dp).clip(RoundedCornerShape(FolioRadius.ROW.dp))
                .background(if (selected == null) Color.White.copy(alpha = .16f) else Color.Transparent)
                .selectable(selected == null, onClick = { onSelect(null) }, role = androidx.compose.ui.semantics.Role.Tab)
                .padding(horizontal = FolioSpace.MEDIUM.dp).testTag("widget-app-all"), verticalAlignment = Alignment.CenterVertically) {
                Text(allLabel, color = Color.White, fontSize = FolioType.CALLOUT.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
        }
        items(apps, key = { it.first }) { (key, icon) ->
            val on = key == selected
            Row(Modifier.fillMaxWidth().heightIn(min = FolioTouch.MIN.dp).clip(RoundedCornerShape(FolioRadius.ROW.dp))
                .background(if (on) Color.White.copy(alpha = .16f) else Color.Transparent)
                .selectable(on, onClick = { onSelect(key) }, role = androidx.compose.ui.semantics.Role.Tab)
                .padding(horizontal = FolioSpace.MEDIUM.dp, vertical = FolioSpace.SMALL.dp)
                .testTag("widget-app-${if (key == FOLIO_WIDGETS) "folio" else key}"), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(FolioRadius.CONTROL.dp)).background(Color.White.copy(alpha = .1f)), contentAlignment = Alignment.Center) {
                    icon?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                        ?: Icon(Icons.Rounded.Widgets, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Text(labelOf(key), color = Color.White, fontSize = FolioType.CALLOUT.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = FolioSpace.MEDIUM.dp))
                Text("${countOf(key)}", color = FolioColors.SecondaryLabel, fontSize = FolioType.SUBHEAD.sp)
            }
        }
    }
}

/** True when [words] (already lowercase and trimmed) is empty or appears in any of [texts]. */
internal fun matchesWidgetSearch(words: String, vararg texts: String): Boolean =
    words.isEmpty() || texts.any { it.lowercase().contains(words) }

/** The "No Widgets Found" message belongs only to a loaded gallery with nothing to show, Folio's own widgets included. */
internal fun galleryIsEmpty(loaded: Boolean, systemWidgets: Int, folioWidgets: Int): Boolean =
    loaded && systemWidgets == 0 && folioWidgets == 0


// Section split S9: the widget picker's state and its VisualWidgetPicker call, out of
// LauncherScreen's giant lambda. The three caller-owned states arrive as slots so the moved
// body keeps reading and writing them exactly as it did inline (several picker callbacks read
// the session at event time, long after the composition that installed them). The caller's
// current draft and its leave-the-temporary-page step arrive as plain parameters, as they do
// for the placement overlay (S10), which binds the step to the same local name.

/** A get/set handle to a state the caller owns, so an extracted section can keep a delegated
 *  local for it and every read/write lands on the caller's state. */
internal class StateSlot<T>(private val read: () -> T, private val write: (T) -> Unit) {
    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): T = read()
    operator fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: T) = write(value)
}

/** What the placement overlay (S10) needs from the picker: the loaded catalog and the grid
 *  sizing the picker worked out. */
internal class WidgetPickerContext(
    val catalog: List<WidgetCatalogEntry>?,
    val sizing: WidgetGridSizing,
    val topPitch: Float
)

@Composable
internal fun WidgetPicker(
    state: LauncherState,
    picker: WidgetRequest,
    widgets: WidgetController,
    model: LauncherModel,
    geometry: HomeGeometry,
    visibleRows: Int,
    pageRows: (Int) -> Int,
    draftAt: (Int, WidgetSpan, Int) -> WidgetPlacement?,
    widgetDraft: WidgetPlacement?,
    expandedWorkspace: Boolean,
    homePages: Int,
    launcherActivity: MainActivity,
    sheetSlot: StateSlot<String>,
    widgetSessionSlot: StateSlot<WidgetPickerSession?>,
    widgetPlacementMessageSlot: StateSlot<String?>,
    scope: CoroutineScope,
    pager: LauncherPager,
    lastHomePage: () -> Int,
    onLeaveTemporaryWidgetPage: () -> Unit,
    onBack: () -> Unit
): WidgetPickerContext {
    var sheet by sheetSlot
    var widgetSession by widgetSessionSlot
    var widgetPlacementMessage by widgetPlacementMessageSlot
    val widgetPickerBack = onBack
    val leaveTemporaryWidgetPage = onLeaveTemporaryWidgetPage
    val catalogProfiles = remember(state.profiles) { state.profiles.filter { it.isPersonal || it.isWork } }
    val selectedProfile = catalogProfiles.firstOrNull { it.userSerial == picker.profileSerial }
        ?: catalogProfiles.firstOrNull { it.isPersonal } ?: AppProfile(0, stringResource(R.string.personal), true, false, false, true, true)
    val userManager = remember(launcherActivity) { launcherActivity.getSystemService(UserManager::class.java) }
    val providers = remember(picker.packageName, selectedProfile, sheet, state.apps) {
        val user = userManager.getUserForSerialNumber(selectedProfile.userSerial)
        if (user == null || !selectedProfile.available || !selectedProfile.unlocked || selectedProfile.quiet) emptyList()
        else runCatching { picker.packageName?.let { widgets.providersForPackage(it, user) }
            ?: widgets.providers(user) }.getOrDefault(emptyList()).filter { provider ->
            provider.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 &&
                provider.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0
        }
    }
    val catalog by produceState<List<WidgetCatalogEntry>?>(null, providers, selectedProfile.userSerial, sheet) {
        value = withContext(Dispatchers.IO) { widgetCatalog(launcherActivity, providers, selectedProfile) }
    }
    val topPitch = (geometry.widgetHeight + 18f) / 2f
    val pickerSizing = remember(geometry, visibleRows) { WidgetGridSizing(GRID_COLUMNS, visibleRows,
        geometry.cellWidth, minOf(topPitch, geometry.rowHeight),
        maxOf(topPitch, geometry.rowHeight), 10f, 18f,
        topRowHeightDp = topPitch, appRowHeightDp = geometry.rowHeight) }
    // A widget bound for Today View is told the size of the card it will stand in, struck by
    // todayCardSize from this same geometry: Home's own widget height for its span, the name
    // standing under the card and taking nothing out of it (27.b.8.11.5).
    val footprint: (AppWidgetProviderInfo) -> WidgetSpan? = { provider ->
        widgets.sizing(provider, pickerSizing)?.takeIf { it.minimumFitsGrid }?.preferred
    }
    // The second step draws the page the widget is going to; the Today View and stacks have no page to draw, and a replacement
    // below the six-row grid is locked to where it already is, so those keep the placement mode.
    var placeSpan by remember { mutableStateOf<WidgetSpan?>(null) }
    val existingPlacement = model.placement(picker.slot)
    val pickerPlacement = if (picker.toToday || picker.stackSlot != null || (existingPlacement != null && existingPlacement.row + existingPlacement.spanY > GRID_ROWS)) null else {
        val first = if (expandedWorkspace) -1 else 0
        fun free(page: Int, span: WidgetSpan, exact: Boolean) = (0 until HOME_CELLS).map { homeCellIndex(page, it) }
            .firstOrNull { widgetCandidate(state.layout, picker.slot, it, span.width, span.height, if (exact) pageRows(page) else visibleRows) != null }
        val start = existingPlacement?.let { homeCellIndex(it.page, it.row * GRID_COLUMNS + it.column) }
            ?: picker.targetIndex.takeUnless { it == Int.MIN_VALUE } ?: 0
        PickerPlacement(first, homePages, start,
            rows = { page -> pageRows(page) },
            taken = { page -> buildSet {
                state.layout.slotsForPage(page).forEachIndexed { local, id -> if (id != null) add(local) }
                state.widgetPlacements.filter { it.page == page && it.slot != picker.slot }.forEach { w -> w.coveredIndices().forEach { add(homeCellLocal(it)) } }
            } },
            fits = { index, span -> draftAt(index, span, picker.slot) != null },
            contentSize = { span, row -> pickerSizing.contentSize(0, row.coerceIn(0, GRID_ROWS - 1), span.width, span.height) },
            freeOnPage = { page, span -> free(page, span, exact = true) },
            firstFree = { span, page -> (listOf(page) + (first..homePages).filter { it != page }).firstNotNullOfOrNull { free(it, span, exact = false) } })
    }
    VisualWidgetPicker(catalog, catalogProfiles.ifEmpty { listOf(selectedProfile) }, selectedProfile,
        onSelectProfile = { picker.profileSerial = it.userSerial; widgetPlacementMessage = null },
        onTurnOnWork = { model.turnOnWork(it) }, hiddenForDrag = widgetSession != null,
        footprint = footprint,
        constraintsOf = { provider -> widgets.sizing(provider, pickerSizing) },
        placement = pickerPlacement,
        onPlaceSize = { placeSpan = it },
        onAddAt = { provider, builtinId, index, span ->
            val draft = draftAt(index, span, picker.slot)
            if (draft == null) widgetPlacementMessage = launcherActivity.getString(R.string.there_isn_t_room_there_try_another_space)
            else {
                if (provider != null) widgets.add(draft, provider, pickerSizing)
                else if (builtinId != null) widgets.setBuiltin(draft.copy(id = builtinId))
                widgetPlacementMessage = null; sheet = ""; picker.packageName = null
            }
        },
        onBack = widgetPickerBack,
        onTap = tap@{ provider ->
            if (picker.toToday) {
                // A size chosen in the detail step stands here, as it does on Home: the
                // detail's Add carried its span no further than the sheet's own callbacks
                // once, so a size picked there — a Gallery widget's 4 x 6 among them — was
                // dropped and the widget stood at its preference however it was asked for
                // (27.b.8.11.7). Unchosen, the provider's own preferred span stands, kept
                // whole as 27.b.8.11.6 struck it; a chosen size the widget's own limits
                // refuse falls back to that preference, as on Home.
                val constraints = widgets.sizing(provider, pickerSizing)
                val chosenSpan = placeSpan?.takeIf { constraints == null || constraints.accepts(it) }
                placeSpan = null
                val span = chosenSpan ?: constraints?.preferred ?: WidgetSpan(GRID_COLUMNS, 2)
                widgets.addToToday(provider, span, pickerSizing,
                    todayCardSize(geometry.cellWidth, geometry.widgetHeight, geometry.rowHeight, span))
                picker.toToday = false; sheet = ""; picker.packageName = null
                return@tap
            }
            picker.stackSlot?.let { stackSlot ->
                // A stack keeps the footprint it stands at, so a size chosen in the detail
                // step has no meaning here; it is spent all the same, so it can never leak
                // into a later add (27.b.8.11.7).
                placeSpan = null
                val placement = model.placement(stackSlot)
                val min = widgets.sizing(provider, pickerSizing)?.minimum
                if (placement == null || (min != null && (min.width > placement.spanX || min.height > placement.spanY))) {
                    widgetPlacementMessage = launcherActivity.getString(R.string.this_widget_needs_a_bigger_space_than_th)
                } else {
                    widgets.addToStack(stackSlot, provider, pickerSizing)
                    picker.stackSlot = null; sheet = ""; picker.packageName = null; widgetPlacementMessage = null
                }
                return@tap
            }
            footprint(provider)?.let { defaultSpan ->
                val existing = model.placement(picker.slot)
                val constraints = widgets.sizing(provider, pickerSizing)
                // A size chosen in the picker's second step wins over the old footprint and the widget's own.
                val chosenSpan = placeSpan?.takeIf { constraints == null || constraints.accepts(it) }
                placeSpan = null
                val span = chosenSpan ?: existing?.let { placement ->
                    WidgetSpan(placement.spanX, placement.spanY).takeIf {
                        constraints != null && it.width in constraints.minimum.width..constraints.maximum.width &&
                            it.height in constraints.minimum.height..constraints.maximum.height
                    }
                } ?: defaultSpan
                val special = existing?.takeIf { it.row + it.spanY > GRID_ROWS }
                if (special != null) {
                    widgetSession = WidgetPickerSession(provider, picker.slot,
                        WidgetSpan(special.spanX, special.spanY), Offset.Zero,
                        dragging = false, candidate = special)
                    widgetPlacementMessage = null
                    scope.launch { pager.scrollToPage(special.page.coerceAtLeast(0).coerceAtMost(homePages - 1)) }
                    return@let
                }
                val requestedIndex = existing?.let { homeCellIndex(it.page, it.row * GRID_COLUMNS + it.column) }
                    ?: picker.targetIndex.takeUnless { it == Int.MIN_VALUE } ?: 0
                val requestedPage = homeCellPage(requestedIndex).coerceIn(if (expandedWorkspace) -1 else 0, homePages)
                val availablePages = (if (expandedWorkspace) -1 else 0)..homePages
                val autoPages = (listOf(requestedPage) + availablePages.filter { it != requestedPage })
                val freeIndex = if (existing != null || picker.exactTarget) requestedIndex.takeIf {
                    draftAt(it, span, picker.slot) != null
                } else autoPages.asSequence().flatMap { page ->
                    (0 until HOME_CELLS).asSequence().map { homeCellIndex(page, it) }
                }.firstOrNull { widgetCandidate(state.layout, picker.slot, it, span.width, span.height, visibleRows) != null }
                val targetIndex = freeIndex ?: requestedIndex
                widgetSession = WidgetPickerSession(provider, picker.slot, span, Offset.Zero,
                    dragging = false, targetIndex = targetIndex)
                widgetPlacementMessage = if (freeIndex == null)
                    launcherActivity.getString(R.string.there_isn_t_room_for_this_size_choose_an) else null
                scope.launch { pager.scrollToPage(homeCellPage(targetIndex).coerceIn(0, homePages)) }
            }
        },
        onBuiltin = builtin@{ builtinId ->
            if (picker.toToday) {
                // The detail step's chosen size stands here too, within the card's own
                // limits (27.b.8.11.7); unchosen, the card starts at its own default, as
                // it did. A chosen size its limits refuse falls back to that default.
                val limits = builtinWidgetConstraints(builtinId)
                val chosenSpan = placeSpan?.takeIf { limits == null || limits.accepts(it) }
                placeSpan = null
                model.addTodayWidget(builtinId, chosenSpan ?: builtinDefaultSpan(builtinId))
                picker.toToday = false; sheet = ""; return@builtin
            }
            picker.stackSlot?.let { stackSlot ->
                // As with a provider's stack above: the footprint is the stack's own, and
                // the detail step's size is spent so it cannot leak (27.b.8.11.7).
                placeSpan = null
                model.addToStack(stackSlot, builtinId); picker.stackSlot = null; sheet = ""; picker.packageName = null
                return@builtin
            }
            val existing = model.placement(picker.slot)
            val special = existing?.takeIf { it.row + it.spanY > GRID_ROWS }
            // Big Clock starts as wide as the page, like the Lock Screen clock; the others are small.
            val limits = builtinWidgetConstraints(builtinId)
            // Replacing keeps the old footprint only when the new widget accepts it: a narrow Suggestions slot is
            // too small for the Music widget, which then starts at its own preferred size.
            val chosenSpan = placeSpan?.takeIf { limits == null || limits.accepts(it) }
            placeSpan = null
            val span = chosenSpan ?: existing?.let { WidgetSpan(it.spanX, it.spanY) }?.takeIf { limits == null || limits.accepts(it) }
                ?: builtinDefaultSpan(builtinId)
            if (special != null) {
                widgetSession = WidgetPickerSession(null, picker.slot, span, Offset.Zero,
                    dragging = false, candidate = special, builtinId = builtinId)
                widgetPlacementMessage = null
                scope.launch { pager.scrollToPage(special.page.coerceAtLeast(0).coerceAtMost(homePages - 1)) }
                return@builtin
            }
            val requested = existing?.let {
                homeCellIndex(it.page, it.row * GRID_COLUMNS + it.column)
            } ?: picker.targetIndex.takeUnless { it == Int.MIN_VALUE } ?: 0
            val requestedPage = homeCellPage(requested).coerceIn(if (expandedWorkspace) -1 else 0, homePages)
            val availablePages = (if (expandedWorkspace) -1 else 0)..homePages
            val exact = model.placement(picker.slot) != null || picker.exactTarget
            val candidates = if (exact) sequenceOf(requested)
                else (listOf(requestedPage) + availablePages.filter { it != requestedPage }).asSequence()
                    .flatMap { page -> (0 until HOME_CELLS).asSequence().map { homeCellIndex(page, it) } }
            val free = candidates.firstOrNull {
                widgetCandidate(state.layout, picker.slot, it, span.width, span.height, if (exact) pageRows(homeCellPage(it)) else visibleRows) != null
            }
            widgetSession = WidgetPickerSession(null, picker.slot, span, Offset.Zero,
                dragging = false, targetIndex = free ?: requested, builtinId = builtinId)
            widgetPlacementMessage = if (free == null)
                launcherActivity.getString(R.string.there_isn_t_room_for_this_card_choose_an) else null
            scope.launch { pager.scrollToPage(homeCellPage(free ?: requested).coerceIn(0, homePages)) }
        },
        onDragStart = { provider, point ->
            if (picker.stackSlot == null && !picker.toToday) footprint(provider)?.let { span ->
                widgetSession = WidgetPickerSession(provider, picker.slot, span, point, dragging = true)
                widgetPlacementMessage = null
                scope.launch { pager.scrollToPage(lastHomePage().coerceIn(0, homePages - 1)) }
            }
        },
        onDrag = { point -> widgetSession = widgetSession?.copy(pointer = point) },
        onDrop = {
            val session = widgetSession
            if (session != null && widgetDraft != null) {
                session.provider?.let { widgets.add(widgetDraft, it, pickerSizing) }
                    ?: session.builtinId?.let { widgets.setBuiltin(widgetDraft.copy(id = it)) }
                widgetSession = null; sheet = ""; picker.packageName = null
            } else {
                leaveTemporaryWidgetPage(); widgetSession = null
                widgetPlacementMessage = launcherActivity.getString(R.string.there_isn_t_room_there_try_another_space)
            }
        },
        onCancelDrag = {
            if (widgetSession != null) {
                leaveTemporaryWidgetPage(); widgetSession = null
            }
        },
        destination = when {
            picker.toToday -> stringResource(R.string.adding_to_today_view)
            picker.stackSlot != null -> stringResource(R.string.adding_to_a_stack)
            picker.targetIndex != Int.MIN_VALUE && homeCellPage(picker.targetIndex) >= 0 ->
                stringResource(R.string.adding_to_page, homeCellPage(picker.targetIndex) + 1)
            else -> null
        })
    return WidgetPickerContext(catalog = catalog, sizing = pickerSizing, topPitch = topPitch)
}
