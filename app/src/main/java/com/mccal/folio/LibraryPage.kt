package com.mccal.folio

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.isRenderEffectSupported
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The new App Library on the far-right page (8.11.65) — built fresh from Yeonwoo's
 * measurements and his words (2026-12-11 22:12), not from the deleted Library of .51.
 * The far-right page used to mirror the left widget page (a second TodayView); it now
 * shows a search pill and seven category boxes (recent + six tag categories + other).
 * The left widget page is untouched. The right page keeps its page key/semantics
 * ("widgets") — only its content changes.
 *
 * Values: library-rebuild-spec-65.md (§2, per posture, dp, true-screen-centre origin).
 * Glass: the folder ICON's glass, exactly as-is (HomeTiles.kt `FolderTile`, spec §4).
 * Pill shape: the swipe-down search capsule, RoundedCornerShape(50) (Spotlight.kt:376).
 * Labels: the home page labels (11sp/14sp, gap 5dp cover/landscape, 11dp portrait).
 * Categories: Yeonwoo's seven, by `ApplicationInfo.category` (spec §6, approved 22:24).
 * Mini cluster: Yeonwoo's 22:24 answer — the four minis are the same squircle as the
 * base icon, outer corners flush to the slot's corners, gap scaled by the icon-size
 * ratio (spec §2). The bundled mini cluster stays inert.
 */

/** Per-posture Library values, from Yeonwoo's measurements (spec §2). All dp. */
private data class LibrarySpec(
    val pillW: Float,
    val pillH: Float,
    /** Search pill centre, from the true screen centre. */
    val pillDx: Float,
    val pillDy: Float,
    /** Category box side (square). */
    val boxSide: Float,
    /** First (row 1, col 1) box centre, from the true screen centre. */
    val box1Dx: Float,
    val box1Dy: Float,
    val colPitch: Float,
    val rowPitch: Float,
    /** App icon inside a box (square). */
    val iconSize: Float,
    val iconRowPitch: Float,
    val iconColPitch: Float,
    /** Box edge to first icon (left / top). */
    val iconPadL: Float,
    val iconPadT: Float,
    /** The Home grid's firstRowDy for this posture (DuoGridCoordinates) — the Library
     *  grid is struck from the same screen centre, so it shares the value. */
    val firstRowDy: Float,
) {
    /** The grid's centre dx from the screen centre (midpoint of the two columns). */
    val gridDx: Float get() = box1Dx + colPitch / 2f
    /** The pill's centre dx from the grid's centre (the pill rides the grid, not the
     *  screen's width centre — recentring it would move it off the boxes). */
    val pillDxFromGrid: Float get() = pillDx - gridDx
    /** Mean gap between large icons inside a box (row and column gaps averaged). */
    val iconGap: Float get() = ((iconRowPitch - iconSize) + (iconColPitch - iconSize)) / 2f
    /** Mini icon size: 2m + g_mini = S and g_mini = g × (m/S) → m = S / (2 + g/S). */
    val miniSize: Float get() = iconSize / (2f + iconGap / iconSize)
    /** Mini gap: the large gap scaled by the icon-size ratio (mini/large). */
    val miniGap: Float get() = iconGap * (miniSize / iconSize)
}

private fun librarySpec(screen: LayoutScreen): LibrarySpec = when (screen) {
    LayoutScreen.COVER -> LibrarySpec(
        pillW = 345f, pillH = 50f, pillDx = -43.0f, pillDy = -276.5f,
        boxSide = 163.6f, box1Dx = -135.8f, box1Dy = -137.2f,
        colPitch = 181.5f, rowPitch = 203.2f,
        iconSize = 62f, iconRowPitch = 76.4f, iconColPitch = 76.2f,
        iconPadL = 12.5f, iconPadT = 12.4f, firstRowDy = -253.2f)
    LayoutScreen.INNER_UPRIGHT -> LibrarySpec(
        pillW = 392f, pillH = 48f, pillDx = 0.6f, pillDy = -354.8f,
        boxSide = 185.1f, box1Dx = -102.5f, box1Dy = -209.1f,
        colPitch = 205.9f, rowPitch = 220.8f,
        iconSize = 59f, iconRowPitch = 77.1f, iconColPitch = 79.4f,
        iconPadL = 23.7f, iconPadT = 23.2f, firstRowDy = -376.1f)
    LayoutScreen.INNER -> LibrarySpec(
        pillW = 329f, pillH = 48f, pillDx = 201.9f, pillDy = -259.1f,
        boxSide = 156.1f, box1Dx = 115.4f, box1Dy = -126.6f,
        colPitch = 172.8f, rowPitch = 192.8f,
        iconSize = 59.5f, iconRowPitch = 72.5f, iconColPitch = 72.6f,
        iconPadL = 12.0f, iconPadT = 12.2f, firstRowDy = -253.2f)
}

/** The Library grid's centre dx from the screen centre, for the caller's anchor. */
internal fun libraryGridDx(screen: LayoutScreen): Float = librarySpec(screen).gridDx

/** The Library's firstRowDy for the caller's screen-centre strike. */
internal fun libraryFirstRowDy(screen: LayoutScreen): Float = librarySpec(screen).firstRowDy

/** Yeonwoo's seven categories, in the order he gave them. */
internal enum class LibraryCategory(@androidx.annotation.StringRes val titleRes: Int) {
    RECENT(R.string.library_category_recent),
    SOCIAL(R.string.library_category_social),
    ENTERTAINMENT(R.string.library_category_entertainment),
    INFO_BOOKS(R.string.library_category_info_books),
    PHOTO_VIDEO(R.string.library_category_photo_video),
    FINANCE_PRODUCTIVITY(R.string.library_category_finance_productivity),
    OTHER(R.string.library_category_other),
}

/** Android category → Yeonwoo's category (spec §6, approved by Yeonwoo 2026-12-11 22:24).
 *  Only the constants the Android SDK actually declares on ApplicationInfo are used
 *  (8.11.66: CATEGORY_ENTERTAINMENT, CATEGORY_MUSIC, CATEGORY_BOOKS, CATEGORY_EDUCATION
 *  and CATEGORY_FINANCE do not exist on ApplicationInfo, so the .65 lines naming them
 *  never compiled). Apps that would have carried those tags therefore land in 기타:
 *  book/education apps have no BOOKS/EDUCATION tag to carry, and finance apps have no
 *  FINANCE tag — only NEWS still feeds 정보 및 도서, only PRODUCTIVITY still feeds
 *  금융 및 생산성. Music players still land in 엔터테인먼트 through CATEGORY_AUDIO
 *  (the SDK's own description is "audio or music"), and games through CATEGORY_GAME.
 *  Everything else, including CATEGORY_UNDEFINED, lands in 기타 — Yeonwoo accepts this. */
private fun libraryCategoryFor(androidCategory: Int): LibraryCategory = when (androidCategory) {
    ApplicationInfo.CATEGORY_SOCIAL -> LibraryCategory.SOCIAL
    ApplicationInfo.CATEGORY_GAME, ApplicationInfo.CATEGORY_AUDIO -> LibraryCategory.ENTERTAINMENT
    ApplicationInfo.CATEGORY_NEWS -> LibraryCategory.INFO_BOOKS
    ApplicationInfo.CATEGORY_IMAGE, ApplicationInfo.CATEGORY_VIDEO -> LibraryCategory.PHOTO_VIDEO
    ApplicationInfo.CATEGORY_PRODUCTIVITY -> LibraryCategory.FINANCE_PRODUCTIVITY
    else -> LibraryCategory.OTHER
}

/** Per-app tags and install times, read off the main thread (Spotlight.kt:281 pattern). */
private data class LibraryAppData(
    val categories: Map<String, Int>,
    val installTimes: Map<String, Long>,
)

/** In-memory cache for the Library's per-app tags and install times, keyed on the
 *  install state (the sorted distinct package names). It lives outside any
 *  composition, so a LibraryPage dispose/recompose never reloads the data — only an
 *  install/uninstall (a new key) does. All access is on the main thread: the
 *  produceState producer reads and writes it outside its IO block. */
private object LibraryAppDataCache {
    private var key: String? = null
    private var data: LibraryAppData? = null
    fun get(installKey: String): LibraryAppData? = if (key == installKey) data else null
    fun put(installKey: String, value: LibraryAppData) { key = installKey; data = value }
}

/** One box's contents: up to 3 single apps, then up to 4 overflow apps in the cluster. */
private data class LibraryBoxData(
    val category: LibraryCategory,
    val singles: List<AppEntry>,
    val cluster: List<AppEntry>,
)

/**
 * Assigns apps to the seven boxes. "최근 추가된 항목" is the 4 most recently installed
 * apps (by firstInstallTime, most recent first); the other categories are alphabetical
 * (가나다순) by app name. A category shows at most 7 apps (3 singles + 4 in the cluster);
 * an 8th app and beyond is not shown. The 4 recent apps also appear in their tag
 * category's box (as iOS does) — the spec is silent on this, so the duplication is noted.
 */
private fun buildLibraryBoxes(
    apps: List<AppEntry>,
    data: LibraryAppData?,
    collator: Collator,
): List<LibraryBoxData> {
    val recent = if (data != null) apps.sortedByDescending { data.installTimes[it.packageName] ?: 0L }.take(4)
    else emptyList()
    val byCategory = LibraryCategory.entries.filter { it != LibraryCategory.RECENT }.associateWith { category ->
        if (data == null) emptyList()
        else apps.filter { libraryCategoryFor(data.categories[it.packageName] ?: ApplicationInfo.CATEGORY_UNDEFINED) == category }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }
    return LibraryCategory.entries.map { category ->
        val list = if (category == LibraryCategory.RECENT) recent else byCategory[category] ?: emptyList()
        LibraryBoxData(category, singles = list.take(3), cluster = list.drop(3).take(4))
    }
}

/** The Library box's white veil (27.b.8.11.77, panel-only frost): a flat white
 *  haze over the box's blurred ground, the mockup's soft frosted look — struck
 *  from the mockup, a touch past the old background frost's 0.15 brightness
 *  because the plate stands alone now, with no frosted ground behind it to
 *  lift it. A solid colour only, never a blur: one flat draw, no texture read. */
private const val LIBRARY_BOX_VEIL_ALPHA = 0.20f

/**
 * The Library box's and search pill's plate (27.b.8.11.77, panel-only frost):
 * 1.9dp for boxes and 6dp for the fixed search header, no refraction — the fused lens (folioGlassEffects)
 * is gone from this plate — plus the white veil above, so the plate reads as
 * a frosted panel, not liquid glass. The rim highlight, the DockGlassTint
 * luminosity rect and the trim stand as they stood. The background frost is
 * gone with the same build: the wallpaper stands sharp and only the plates
 * blur, so the blur's area is the plates, not the whole window. No folder
 * colour tint: the boxes and the pill are uncoloured, so the onDrawSurface is
 * only the luminosity rect.
 */
@Composable
private fun libraryGlassPlate(backdrop: Backdrop?, lensShape: Shape, silhouette: Shape, blurDp: Float = FOLIO_RAIL_BLUR_DP): Modifier {
    val rimHighlight = rememberFolioRimHighlight()
    val railTint = DockGlassTint
    return if (backdrop != null && isRenderEffectSupported()) Modifier.drawBackdrop(backdrop, shape = { lensShape },
        effects = {
            // Leave room for the kernel at each edge of the plate.
            val blurPx = blurDp.dp.toPx()
            blur(blurPx)
            if (blurPx > padding) padding = blurPx
        },
        highlight = { rimHighlight },
        shadow = null,
        onDrawSurface = { drawRect(railTint.copy(alpha = FOLIO_RAIL_TINT_ALPHA), blendMode = BlendMode.Luminosity) })
        .background(Color.White.copy(alpha = LIBRARY_BOX_VEIL_ALPHA))
        .folioGlassTrim(silhouette)
    else Modifier.background(Glass.copy(alpha = .72f)).border(1.dp, Color.White.copy(alpha = .55f), silhouette)
}

/** One app icon inside a box. A single icon launches on tap; a cluster mini is inert
 *  (Yeonwoo will specify what a bundled-icon tap does later). No badge: icons inside
 *  a container read like the folder's minis, not like Home's icons. */
@Composable
private fun LibraryAppIcon(
    app: AppEntry,
    size: Float,
    offsetX: Float,
    offsetY: Float,
    onLaunch: ((AppEntry) -> Unit)?,
) {
    val frame = Modifier.offset(x = offsetX.dp, y = offsetY.dp).size(size.dp)
    if (onLaunch == null) {
        AppIcon(app, null, frame.clip(TileIconShape))
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val touch = remember(app.id) { IconTouch() }
    var launching by remember(app.id) { mutableStateOf(false) }
    if (launching) LaunchedEffect(app.id) {
        delay(PressFeedback.HOLD_MS)
        launching = false
    }
    val tap = {
        launching = true
        onLaunch(app)
    }
    AppIcon(app, null, frame.iconTouch(touch, onScrollTap = tap)
        .clickable(interaction, indication = null, onClick = tap)
        .pressFeedback(pressed = false, launching = launching, dimOnly = true, touch = touch),
        shape = TileIconShape)
}

/** The 2×2 inside a box: slots (1,1), (1,2), (2,1) are single apps; slot (2,2) is the
 *  mini 2×2 cluster of the overflow apps (top-left first). An empty slot shows nothing. */
@Composable
private fun LibraryBoxIcons(
    singles: List<AppEntry>,
    cluster: List<AppEntry>,
    spec: LibrarySpec,
    onLaunch: (AppEntry) -> Unit,
) {
    val slots = listOf(0 to 0, 0 to 1, 1 to 0)
    singles.forEachIndexed { index, app ->
        val (row, col) = slots[index]
        LibraryAppIcon(app, spec.iconSize,
            offsetX = spec.iconPadL + col * spec.iconColPitch,
            offsetY = spec.iconPadT + row * spec.iconRowPitch,
            onLaunch = onLaunch)
    }
    if (cluster.isNotEmpty()) {
        // The cluster fills one large-icon slot: the four minis sit at the slot's four
        // corners, outer corners flush to the slot's corners (no padding inside the slot).
        cluster.forEachIndexed { index, app ->
            LibraryAppIcon(app, spec.miniSize,
                offsetX = spec.iconPadL + spec.iconColPitch + (index % 2) * (spec.miniSize + spec.miniGap),
                offsetY = spec.iconPadT + spec.iconRowPitch + (index / 2) * (spec.miniSize + spec.miniGap),
                onLaunch = null)
        }
    }
}

/** The Library box's own corner (Duo fit, duo-liquid-rim-spec.md §8): a superellipse
 *  with exponent 2.5 and the tangent at 22% of the box's width — cover 36.0dp, portrait
 *  40.7dp, landscape 34.3dp. NOT the app icon's corner (TileIconShape, 2.33 / 28.7%):
 *  that tangent (47.0dp cover) is wider than the folder panel's own 38dp, so it read as
 *  a magnified folder icon. One shape serves the clip, the lens and the trim. */
private val LibraryBoxShape = SuperellipseBoxShape(2.5f, 0.22f)

/** One category box (squircle, folder-icon glass) with its label below it, struck the
 *  way Home's labels are struck (11sp/14sp, home ink primary, one line, centred). */
@Composable
private fun LibraryCategoryBox(
    title: String,
    singles: List<AppEntry>,
    cluster: List<AppEntry>,
    spec: LibrarySpec,
    labelGap: Dp,
    backdrop: Backdrop?,
    onLaunch: (AppEntry) -> Unit,
) {
    val labelSize = LocalLabelSize.current
    val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
    val ink = LocalHomeInk.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(spec.boxSide.dp).clip(LibraryBoxShape)
            .then(libraryGlassPlate(backdrop,
                lensShape = LibraryBoxShape,
                silhouette = LibraryBoxShape))) {
            LibraryBoxIcons(singles, cluster, spec, onLaunch)
        }
        Text(title, Modifier.width(spec.boxSide.dp).padding(top = labelGap),
            color = ink.primary,
            fontSize = (labelSize.sp * labelFactor).sp, lineHeight = (labelSize.lineSp * labelFactor).sp,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = FolioFonts.Text, shadow = ink.labelShadow))
    }
}

/** Keep the input pinned to the measured capsule even in the trailing pane. */
@Composable
private fun LibrarySearchPill(spec: LibrarySpec, screen: LayoutScreen, left: Dp, top: Dp, backdrop: Backdrop?,
    apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit, reset: () -> Unit) {
    val pillShape = RoundedCornerShape(50)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val layer = checkNotNull(LocalLibrarySearch.current)
    val currentApps by rememberUpdatedState(apps)
    val launch by rememberUpdatedState(onLaunch)
    val owner = remember(spec, layer) { Any() }
    val hintWidth = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    DisposableEffect(owner) { onDispose { layer.dismiss(owner) } }
    Box(Modifier.offset(x = left, y = top).size(spec.pillW.dp, spec.pillH.dp)
        .onGloballyPositioned { coordinates = it }
        .drawWithContent { if (!layer.showing(owner)) drawContent() }
        .clip(pillShape).then(libraryGlassPlate(backdrop, lensShape = pillShape, silhouette = pillShape, blurDp = 6f))
        .clickable(remember { MutableInteractionSource() }, indication = null) {
            val anchor = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: return@clickable
            layer.show(owner) {
                LibrarySearch(anchor, spec.pillW.dp, spec.pillH.dp, hintWidth.intValue, screen, currentApps, launch) {
                    layer.dismiss(owner)
                    reset()
                }
            }
        }
        .testTag("library-search-pill"), contentAlignment = Alignment.Center) {
        Box(Modifier.onSizeChanged { hintWidth.intValue = it.width }) { LibrarySearchHint() }
    }
}

/**
 * The Library on the far-right page. [anchorX] is the page-local x of the Library
 * grid's centre (the midpoint of the two box columns); [centreY] is the page-local y
 * of the true screen centre — the caller strikes both from the window (see
 * PagerSection / ExpandedWorkspace). The pill rides the grid, not the screen's width
 * centre. The grid scrolls; the pill is a fixed header above it.
 * [visible] gates the search UI independently of idle category preparation.
 * The pager suppresses offscreen drawing while the cover neighbour is warm.
 */
@Composable
internal fun LibraryPage(
    screen: LayoutScreen,
    anchorX: Dp,
    centreY: Dp,
    labelGap: Dp,
    backdrop: Backdrop?,
    apps: List<AppEntry>,
    onLaunch: (AppEntry) -> Unit,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val spec = librarySpec(screen)
    val context = LocalContext.current
    // The install-state key: the sorted distinct package names. The data cache is
    // keyed on this, so an install/uninstall reloads but a dispose/recompose does not.
    val installKey = remember(apps) { apps.map { it.packageName }.distinct().sorted().joinToString(",") }
    // The load runs on entry or idle cover preparation, and the result is cached by install
    // key: a later entry — or a dispose/recompose — reads the cache and never re-runs
    // the IO. While the page is cold the producer does nothing, so no
    // PackageManager call and no completion recomposition reach the home scroll.
    val showCategories = visible || LocalPrepareCoverLibrary.current
    val appData by produceState<LibraryAppData?>(LibraryAppDataCache.get(installKey), showCategories, installKey) {
        if (showCategories) {
            val cached = LibraryAppDataCache.get(installKey)
            if (cached != null) {
                value = cached
            } else {
                val loaded = withContext(Dispatchers.IO) {
                    val pm = context.packageManager
                    val packages = apps.map { it.packageName }.distinct()
                    LibraryAppData(
                        categories = packages.associateWith { pkg ->
                            runCatching { pm.getApplicationInfo(pkg, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
                        },
                        installTimes = packages.associateWith { pkg ->
                            runCatching { pm.getPackageInfo(pkg, 0).firstInstallTime }.getOrDefault(0L)
                        })
                }
                LibraryAppDataCache.put(installKey, loaded)
                value = loaded
            }
        }
    }
    val collator = remember { Collator.getInstance() }
    val boxes = remember(apps, appData, collator) { buildLibraryBoxes(apps, appData, collator) }
    val labelSize = LocalLabelSize.current
    val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
    val labelLineHeight = with(LocalDensity.current) { (labelSize.lineSp * labelFactor).sp.toDp() }
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier.fillMaxSize().testTag("library-page")) {
        // Keep only the shell until entry or idle preparation.
        if (showCategories) {
            val pageWidth = maxWidth
            val gridOffsetX = anchorX - pageWidth / 2f
            // The first box's top edge, struck from the screen centre (scroll = 0 rests it
            // exactly where Yeonwoo measured it).
            val topPadding = centreY + spec.box1Dy.dp - (spec.boxSide / 2f).dp
            val rowWidth = (spec.boxSide + spec.colPitch).dp
            val colGap = (spec.colPitch - spec.boxSide).dp
            val rowHeight = spec.rowPitch.dp
            val lastRowHeight = (spec.boxSide.dp + labelGap + labelLineHeight + 2.dp)
            val rows = boxes.chunked(2)
            // The fixed glass samples the passing icons only while scrolled. Its
            // backdrop is separate from the wallpaper sampled by the boxes themselves.
            val scrolled by remember(scrollState) { derivedStateOf { scrollState.value > 0 } }
            val passing = if (scrolled && backdrop != null && isRenderEffectSupported()) rememberLayerBackdrop() else null
            val pillGround = if (passing != null && backdrop != null) rememberCombinedBackdrop(backdrop, passing) else backdrop
            Column(Modifier.fillMaxSize().then(if (passing != null) Modifier.layerBackdrop(passing) else Modifier)
                .verticalScroll(scrollState).offset(x = gridOffsetX).padding(top = topPadding),
                horizontalAlignment = Alignment.CenterHorizontally) {
                // Four rows; each row's box centres sit exactly one row pitch apart, so the
                // label's height never moves a box. The last row holds a single box in the
                // left column, a spacer keeping the row's width (and the box's seat).
                rows.forEachIndexed { rowIndex, row ->
                    val isLastRow = rowIndex == rows.size - 1
                    Box(Modifier.height(if (isLastRow) lastRowHeight else rowHeight)) {
                        Row(Modifier.width(rowWidth), horizontalArrangement = Arrangement.spacedBy(colGap)) {
                            row.forEach { box ->
                                LibraryCategoryBox(stringResource(box.category.titleRes), box.singles, box.cluster,
                                    spec, labelGap, backdrop, onLaunch)
                            }
                            if (row.size == 1) Spacer(Modifier.width(spec.boxSide.dp))
                        }
                    }
                }
                // Leave the last caption just above the edge, without the old
                // 200 dp comparison spacer. All measured box centres stay unchanged.
                Spacer(Modifier.height(when (screen) {
                    LayoutScreen.COVER -> 44.dp
                    LayoutScreen.INNER_UPRIGHT -> 52.dp
                    LayoutScreen.INNER -> 38.dp
                }))
            }
            // An offscreen neighbour must never keep a search dialog alive.
            if (!visible) return@BoxWithConstraints
            // The pill, fixed above the scroll: its centre rides the grid's centre.
            val pillCentreX = anchorX + spec.pillDxFromGrid.dp
            val pillCentreY = centreY + spec.pillDy.dp
            val scope = rememberCoroutineScope()
            LibrarySearchPill(spec, screen,
                left = pillCentreX - (spec.pillW / 2f).dp,
                top = pillCentreY - (spec.pillH / 2f).dp,
                backdrop = pillGround, apps = apps, onLaunch = onLaunch) {
                scope.launch { scrollState.scrollTo(0) }
            }
        }
    }
}
