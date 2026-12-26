package com.novicedata.twin

import androidx.compose.ui.res.stringResource
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Widgets
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.widget.RemoteViews
import android.widget.FrameLayout
import android.view.Gravity
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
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

private suspend fun loadWidgetPreview(context: Context, provider: AppWidgetProviderInfo, span: WidgetSpan, imageOnly: Boolean): CatalogPreview {
    val density = context.resources.displayMetrics.densityDpi
    val key = "${provider.provider.flattenToString()}|${provider.profile.hashCode()}|$density|${span.width}x${span.height}|$imageOnly"
    WidgetPreviewCache.get(key)?.let { return it }
    val loaded = withContext(Dispatchers.IO) {
        val manager = AppWidgetManager.getInstance(context)
        var remote: RemoteViews? = null
        if (!imageOnly && android.os.Build.VERSION.SDK_INT >= 35 &&
            provider.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0) {
            remote = runCatching { manager.getWidgetPreview(provider.provider, provider.profile,
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) }.getOrNull()
        }
        if (!imageOnly && remote == null && provider.previewLayout != 0)
            remote = runCatching { RemoteViews(provider.provider.packageName, provider.previewLayout) }.getOrNull()
        remote?.let(CatalogPreview::Remote) ?: run {
            val drawable = runCatching { provider.loadPreviewImage(context, density) }.getOrNull()
                ?: if (imageOnly) null else runCatching { provider.loadIcon(context, density) }.getOrNull()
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

/** A provider may supply a wrap-content view or draw into just one corner
 * of a match-parent root. Keep its dimensions and centre the painted area. */
internal class WidgetExampleFrame(context: Context, private val unavailable: () -> Unit) : FrameLayout(context) {
    override fun dispatchTouchEvent(event: android.view.MotionEvent?): Boolean = false

    fun bind(views: RemoteViews) {
        runCatching {
            val example = views.apply(context, this)
            val params = example.layoutParams as? LayoutParams
                ?: LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            params.gravity = Gravity.CENTER
            addView(example, params)
        }.onFailure { unavailable() }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!changed || width == 0 || height == 0 || childCount == 0) return
        val child = getChildAt(0)
        child.translationX = 0f
        child.translationY = 0f
        // A small mask only on initial layout or size change, never during drawing.
        // Hardware-only content may reject a software canvas. Keep its centred layout.
        val side = 96
        val mask = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(side * side)
        try {
            val canvas = android.graphics.Canvas(mask)
            canvas.scale(side.toFloat() / width, side.toFloat() / height)
            dispatchDraw(canvas)
            mask.getPixels(pixels, 0, side, 0, 0, side, side)
        } catch (_: RuntimeException) {
            return
        } finally {
            mask.recycle()
        }
        var x0 = side
        var y0 = side
        var x1 = 0
        var y1 = 0
        for (i in pixels.indices) {
            if (pixels[i] ushr 24 == 0) continue
            val x = i % side
            val y = i / side
            x0 = minOf(x0, x)
            y0 = minOf(y0, y)
            x1 = maxOf(x1, x + 1)
            y1 = maxOf(y1, y + 1)
        }
        if (x0 == side) {
            unavailable()
            return
        }
        child.translationX = (side - x0 - x1) * width / (2f * side)
        child.translationY = (side - y0 - y1) * height / (2f * side)
    }
}

@Composable
internal fun WidgetProviderPreview(entry: WidgetCatalogEntry, span: WidgetSpan, modifier: Modifier = Modifier, edgeToEdge: Boolean = false) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.densityDpi
    var imageOnly by remember(entry.provider, span, density) { mutableStateOf(false) }
    val preview by key(entry.provider, span, density, imageOnly) {
        produceState<CatalogPreview?>(null) {
            value = loadWidgetPreview(context, entry.provider, span, imageOnly)
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        when (val value = preview) {
            is CatalogPreview.Remote -> AndroidView(factory = { previewContext ->
                WidgetExampleFrame(previewContext) { imageOnly = true }.apply {
                    importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    isFocusable = false
                    isClickable = false
                    bind(value.views)
                }
            }, modifier = Modifier.fillMaxSize().padding(if (edgeToEdge) 0.dp else TwinSpace.SNUG.dp))
            is CatalogPreview.Picture -> Image(value.bitmap.asImageBitmap(), null, Modifier.fillMaxSize().padding(if (edgeToEdge) 0.dp else TwinSpace.SMALL.dp),
                contentScale = ContentScale.Fit)
            // No example shipped: the app icon alone, no plate and no label.
            CatalogPreview.Missing -> entry.appIcon?.let {
                Image(it.asImageBitmap(), null, Modifier.fillMaxSize(.42f).clip(RoundedCornerShape(24)))
            } ?: Icon(Icons.Rounded.Widgets, null, Modifier.fillMaxSize(.42f), tint = TwinColors.LabelVariant)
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
    constraintsOf: (AppWidgetProviderInfo) -> WidgetSpanConstraints? = { null },
    placement: PickerPlacement? = null,
    onAddAt: (AppWidgetProviderInfo, Int, WidgetSpan) -> Unit = { _, _, _ -> },
    onPlaceSize: (WidgetSpan) -> Unit = {},
) {
    if (hiddenForDrag) return
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var width by rememberSaveable { mutableIntStateOf(0) }
    var height by rememberSaveable { mutableIntStateOf(0) }
    val selected = entries?.firstOrNull { providerKey(it) == pending }
    if (placement != null && selected != null) {
        val back = { pending = null }
        androidx.activity.compose.BackHandler(onBack = back)
        HomePlacementMap(selected.providerLabel, constraintsOf(selected.provider), WidgetSpan(width, height),
            placement, back, onAdd = { index, span -> onAddAt(selected.provider, index, span) },
            onPlace = { span -> pending = null; onPlaceSize(span); onTap(selected.provider) })
    } else {
        TodayAddSheet(entries, profiles, selectedProfile, onSelectProfile, onTurnOnWork,
            footprint, constraintsOf, onBack) { provider, span ->
            val entry = entries?.firstOrNull { it.provider == provider }
            if (placement != null && entry != null) {
                width = span.width
                height = span.height
                pending = providerKey(entry)
            } else {
                onPlaceSize(span)
                onTap(provider)
            }
        }
    }
}

/** The key the picker keeps for a chosen provider: the widget and the profile it is in, so a work widget is not taken for a personal one. */
internal fun providerKey(entry: WidgetCatalogEntry) = "p:${entry.provider.provider.flattenToString()}|${entry.userSerial}"

/** True when [words] (already lowercase and trimmed) is empty or appears in any of [texts]. */
internal fun matchesWidgetSearch(words: String, vararg texts: String): Boolean =
    words.isEmpty() || texts.any { it.lowercase().contains(words) }

/** The "No Widgets Found" message belongs only to a loaded gallery with nothing to show. */
internal fun galleryIsEmpty(loaded: Boolean, systemWidgets: Int): Boolean =
    loaded && systemWidgets == 0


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
    // Today scrolls vertically and uses the same row limit as its resize grip.
    val pickerRows = if (picker.toToday) GRID_ROWS else visibleRows
    val pickerSizing = remember(geometry, pickerRows) { WidgetGridSizing(GRID_COLUMNS, pickerRows,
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
        constraintsOf = { provider -> if (picker.stackSlot == null) widgets.sizing(provider, pickerSizing) else null },
        placement = pickerPlacement,
        onPlaceSize = { placeSpan = it },
        onAddAt = { provider, index, span ->
            val draft = draftAt(index, span, picker.slot)
            if (draft == null) widgetPlacementMessage = launcherActivity.getString(R.string.there_isn_t_room_there_try_another_space)
            else {
                widgets.add(draft, provider, pickerSizing)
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
        })
    return WidgetPickerContext(catalog = catalog, sizing = pickerSizing, topPitch = topPitch)
}
