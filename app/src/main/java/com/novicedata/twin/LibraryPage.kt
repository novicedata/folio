package com.novicedata.twin

import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.ScrollState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
 * Glass: shared by the categories, search field and close button.
 * Pill shape: the swipe-down search capsule, RoundedCornerShape(50) (Spotlight.kt:376).
 * Labels: the home page labels (11sp/14sp, gap 5dp cover/landscape, 11dp portrait).
 * Categories: Duo's nine boxes in reading order.
 * Mini cluster: Yeonwoo's 22:24 answer — the four minis are the same squircle as the
 * base icon, outer corners flush to the slot's corners, gap scaled by the icon-size
 * ratio (spec §2). The minis open the category together.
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

/** Reading order in the Duo portrait recording, including the last row at 5.22s. */
internal enum class LibraryCategory(@androidx.annotation.StringRes val titleRes: Int) {
    SUGGESTIONS(R.string.suggestions),
    RECENT(R.string.library_category_recent),
    UTILITIES(R.string.library_category_utilities),
    SOCIAL(R.string.library_category_social),
    ENTERTAINMENT(R.string.library_category_entertainment),
    CREATIVITY(R.string.library_category_creativity),
    PRODUCTIVITY_FINANCE(R.string.library_category_productivity_finance),
    INFO_BOOKS(R.string.library_category_info_books),
    OTHER(R.string.library_category_other),
}

// Android has no Utilities or Books category. Use known system counterparts first,
// even when the icon substitution setting is off.
private fun libraryCategoryFor(pkg: String, androidCategory: Int): LibraryCategory {
    when (IconSubstitution.assetFor(pkg)) {
        "calculator", "settings", "findmy" -> return LibraryCategory.UTILITIES
        "phone", "messages" -> return LibraryCategory.SOCIAL
        "music", "games", "tv" -> return LibraryCategory.ENTERTAINMENT
        "photos", "voicememos" -> return LibraryCategory.CREATIVITY
        "finder", "contacts", "notes", "reminders", "mail" -> return LibraryCategory.PRODUCTIVITY_FINANCE
        "news", "books", "weather" -> return LibraryCategory.INFO_BOOKS
    }
    return when (pkg) {
        "com.android.calculator2", "com.sec.android.app.clockpackage", "com.google.android.deskclock",
        "com.samsung.android.app.watchmanager" -> LibraryCategory.UTILITIES
        "com.sec.android.app.camera", "com.google.android.GoogleCamera" -> LibraryCategory.CREATIVITY
        else -> when (androidCategory) {
            ApplicationInfo.CATEGORY_ACCESSIBILITY -> LibraryCategory.UTILITIES
            ApplicationInfo.CATEGORY_SOCIAL -> LibraryCategory.SOCIAL
            ApplicationInfo.CATEGORY_GAME, ApplicationInfo.CATEGORY_AUDIO -> LibraryCategory.ENTERTAINMENT
            ApplicationInfo.CATEGORY_NEWS -> LibraryCategory.INFO_BOOKS
            ApplicationInfo.CATEGORY_IMAGE, ApplicationInfo.CATEGORY_VIDEO -> LibraryCategory.CREATIVITY
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> LibraryCategory.PRODUCTIVITY_FINANCE
            else -> LibraryCategory.OTHER
        }
    }
}

// Only resolve entries left in Other by the system, package and Android rules.
// Review these Play IDs quarterly for retired, merged or repurposed apps.
private fun libraryFallback(pkg: String, tag: Int?): LibraryCategory {
    if (tag == ApplicationInfo.CATEGORY_MAPS) return LibraryCategory.UTILITIES
    return when (pkg) {
        "com.nhn.android.nmap", "net.daum.android.map", "com.skt.tmap.ku",
        "com.locnall.KimGiSa", "com.google.android.apps.maps", "com.kakao.taxi",
        "com.naver.labs.translator" -> LibraryCategory.UTILITIES
        "com.kakao.talk", "com.kakao.story", "jp.naver.line.android", "com.nhn.android.band",
        "com.instagram.android", "com.facebook.katana", "com.facebook.orca",
        "org.telegram.messenger", "com.whatsapp", "com.discord" -> LibraryCategory.SOCIAL
        "viva.republica.toss", "com.kakaobank.channel", "com.kakaopay.app", "com.kbstar.kbbank",
        "com.shinhan.sbanking", "com.wooribank.smart.npib", "com.samsung.android.spay",
        "com.nhn.android.mail", "com.nhn.android.calendar" -> LibraryCategory.PRODUCTIVITY_FINANCE
        "com.google.android.youtube", "com.iloen.melon", "com.ktmusic.geniemusic",
        "com.naver.vibe" -> LibraryCategory.ENTERTAINMENT
        "com.nhn.android.webtoon", "com.kakao.page", "com.initialcoms.ridi",
        "com.nhn.android.nbooks" -> LibraryCategory.INFO_BOOKS
        else -> LibraryCategory.OTHER
    }
}

/** Counts are local to this install snapshot. Count launcher entries, including
 * multiple activities or profiles sharing the same package lookup. */
internal data class LibraryDistribution(
    val beforeFallback: Map<LibraryCategory, Int>,
    val counts: Map<LibraryCategory, Int>,
    val undefinedOther: Int,
    val failedOther: Int,
    val unsupportedOther: Int,
)

internal data class LibraryAppData(
    val categories: Map<String, LibraryCategory>,
    val installTimes: Map<String, Long>,
    val distribution: LibraryDistribution,
) {
    val visibleCategories = LibraryCategory.entries.filter {
        it == LibraryCategory.SUGGESTIONS || it == LibraryCategory.RECENT || it in distribution.counts
    }
}

internal fun loadLibraryAppData(
    apps: List<AppEntry>,
    androidCategory: (String) -> Int?,
    installedAt: (String) -> Long,
): LibraryAppData {
    val entries = apps.groupingBy { it.packageName }.eachCount()
    val before = mutableMapOf<LibraryCategory, Int>()
    val counts = mutableMapOf<LibraryCategory, Int>()
    var undefined = 0
    var failed = 0
    var unsupported = 0
    val categories = entries.mapValues { (pkg, count) ->
        val tag = androidCategory(pkg)
        val original = libraryCategoryFor(pkg, tag ?: ApplicationInfo.CATEGORY_UNDEFINED)
        before[original] = before.getOrDefault(original, 0) + count
        val category = if (original == LibraryCategory.OTHER) {
            when (tag) {
                null -> failed += count
                ApplicationInfo.CATEGORY_UNDEFINED -> undefined += count
                else -> unsupported += count
            }
            libraryFallback(pkg, tag)
        } else original
        counts[category] = counts.getOrDefault(category, 0) + count
        category
    }
    return LibraryAppData(categories, entries.keys.associateWith(installedAt),
        LibraryDistribution(before, counts, undefined, failed, unsupported))
}

/** In-memory cache for the Library's classified packages and install times, keyed on the
 *  install state (the sorted distinct package names). It lives outside any
 *  composition, so a LibraryPage dispose/recompose never reloads the data — only an
 *  install/uninstall (a new key) does. All access is on the main thread: the
 *  LaunchedEffect reads and writes it outside its IO block. */
private object LibraryAppDataCache {
    private var key: String? = null
    private var data: LibraryAppData? = null
    fun get(installKey: String): LibraryAppData? = if (key == installKey) data else null
    fun put(installKey: String, value: LibraryAppData) { key = installKey; data = value }
}

internal data class LibraryBoxData(
    val category: LibraryCategory,
    val apps: List<AppEntry>,
) {
    val singles = if (apps.size <= 4) apps else apps.take(3)
    val cluster = if (apps.size <= 4) emptyList() else apps.subList(3, minOf(7, apps.size))
}

/** Suggestions reuse Spotlight's local launch scores. Fill any open seats in
 * launcher order. Recently added is independent of launch history. */
internal fun buildLibraryBoxes(
    apps: List<AppEntry>,
    data: LibraryAppData?,
    collator: Collator,
    scores: Map<String, Double>,
): List<LibraryBoxData> {
    val recent = if (data != null) apps.sortedByDescending { data.installTimes[it.packageName] ?: 0L }.take(4)
    else emptyList()
    val suggested = if (scores.isEmpty()) apps.take(4) else apps.sortedByDescending { scores[it.id] ?: 0.0 }.take(4)
    val grouped = if (data == null) emptyMap() else apps.groupBy {
        data.categories.getValue(it.packageName)
    }
    return (data?.visibleCategories ?: LibraryCategory.entries).map { category ->
        val list = when (category) {
            LibraryCategory.SUGGESTIONS -> suggested
            LibraryCategory.RECENT -> recent
            else -> grouped[category].orEmpty().sortedWith { a, b -> collator.compare(a.label, b.label) }
        }
        LibraryBoxData(category, list)
    }
}

internal data class LibraryLight(val top: Float, val bottom: Float)

/** Read the existing 32×32 wallpaper grid in window coordinates, independently
 * of which pane hosts the page. No bitmap sampling or scroll-frame reads. */
@Composable
private fun rememberLibraryLight(dx: Float, dy: Float, width: Float, height: Float): LibraryLight {
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density
    val revision = SystemWallpaperCache.revision.intValue
    val fallback = rememberBackdropLuma()
    val fraction = WallpaperPlacement.fraction
    return remember(window, density, revision, fallback, fraction, dx, dy, width, height) {
        val w = window.width / density
        val h = window.height / density
        val copy = SystemWallpaperCache.copyAndGridFor(w / h.coerceAtLeast(1f))
        if (copy == null) return@remember LibraryLight(fallback, fallback)
        val (bitmap, grid) = copy
        val strip = minOf(24f, height / 2)
        fun edge(y: Float) = wallpaperLumaBehind(grid, bitmap.width, bitmap.height, w, h, fraction,
            w / 2 + dx - width / 2, h / 2 + dy + y, width, strip) ?: fallback
        LibraryLight(edge(-height / 2), edge(height / 2 - strip))
    }
}

@Composable
private fun settledScrollDp(scroll: ScrollState): Float {
    val density = LocalDensity.current.density
    val settled by produceState(remember(scroll) { scroll.value }, scroll) {
        snapshotFlow { if (scroll.isScrollInProgress) null else scroll.value }
            .collect { if (it != null) value = it }
    }
    return settled / density
}

/** The 720px cover reference has a ~9px inner band on both the pill and
 * the much taller boxes. Keep its reach in dp and follow the corner tangent
 * separately for the hairline. The wallpaper already supplies the frost. */
internal fun Modifier.libraryGlass(shape: Shape, light: LibraryLight, passing: Backdrop? = null): Modifier {
    val plate = clip(shape)
    val ground = if (passing == null) plate else plate.drawBackdrop(
        passing, shape = { shape }, effects = { twinGlassBlurOnly(6f) },
        highlight = null, shadow = null,
    )
    return ground.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val band = (6.dp.toPx() / size.height.coerceAtLeast(1f)).coerceAtMost(.49f)
        val corner = (shape as? SuperellipseBoxShape)?.tangentFraction ?: .5f
        val box = shape is SuperellipseBoxShape
        fun strength(luma: Float) = ((luma - .12f) / .62f).coerceIn(0f, 1f)
        val top = strength(light.top)
        val bottom = strength(light.bottom)
        val base = if (box) .055f else .115f
        fun white(alpha: Float) = Color.White.copy(alpha = alpha)
        val fill = Brush.verticalGradient(
            0f to white(base + .05f + .17f * top),
            band * .4f to white(base + .02f + .06f * top),
            band to white(base), 1f - band to white(base),
            1f - band * .4f to white(base + .02f + .07f * bottom),
            1f to white(base + .05f + .19f * bottom),
        )
        val side = Color.Black.copy(alpha = .36f)
        val rim = Brush.verticalGradient(
            0f to white(.29f + .63f * top),
            corner * .3f to white(.11f + .24f * top),
            corner * .85f to side, 1f - corner * .85f to side,
            1f - corner * .3f to white(.08f + .27f * bottom),
            1f to white(.20f + .70f * bottom),
        )
        // The outer half of this centred stroke is clipped by the plate.
        val stroke = Stroke(width = 1.5.dp.toPx())
        onDrawBehind {
            drawRect(fill)
            drawOutline(outline, rim, style = stroke)
        }
    }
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
    description: String? = null,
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
    AppIcon(app, description, frame.iconTouch(touch, onScrollTap = tap)
        .clickable(interaction, indication = null, onClick = tap)
        .pressFeedback(pressed = false, launching = launching, dimOnly = true, touch = touch),
        shape = TileIconShape)
}

/** Four full-size slots. Only overflow turns the last slot into a mini grid. */
@Composable
private fun LibraryBoxIcons(
    singles: List<AppEntry>,
    cluster: List<AppEntry>,
    spec: LibrarySpec,
    onLaunch: (AppEntry) -> Unit,
    onOpen: () -> Unit,
) {
    singles.forEachIndexed { index, app ->
        val row = index / 2
        val col = index % 2
        LibraryAppIcon(app, spec.iconSize,
            offsetX = spec.iconPadL + col * spec.iconColPitch,
            offsetY = spec.iconPadT + row * spec.iconRowPitch,
            onLaunch = onLaunch)
    }
    if (cluster.isNotEmpty()) {
        // The cluster fills one large-icon slot: the four minis sit at the slot's four
        // corners, outer corners flush to the slot's corners (no padding inside the slot).
        val touch = remember { IconTouch() }
        Box(Modifier.offset((spec.iconPadL + spec.iconColPitch).dp, (spec.iconPadT + spec.iconRowPitch).dp)
            .size(spec.iconSize.dp).iconTouch(touch, onScrollTap = onOpen)
            .pressFeedback(pressed = false, dimOnly = true, touch = touch)) {
            cluster.forEachIndexed { index, app ->
                LibraryAppIcon(app, spec.miniSize,
                    offsetX = (index % 2) * (spec.miniSize + spec.miniGap),
                    offsetY = (index / 2) * (spec.miniSize + spec.miniGap),
                    onLaunch = null)
            }
        }
    }
}

/** The Library box's own corner (Duo fit, duo-liquid-rim-spec.md §8): a superellipse
 *  with exponent 2.5 and the tangent at 22% of the box's width — cover 36.0dp, portrait
 *  40.7dp, landscape 34.3dp. NOT the app icon's corner (TileIconShape, 2.33 / 28.7%):
 *  that tangent (47.0dp cover) is wider than the folder panel's own 38dp, so it read as
 *  a magnified folder icon. One shape serves the clip and the rim. */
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
    light: LibraryLight,
    onLaunch: (AppEntry) -> Unit,
    onOpen: () -> Unit,
) {
    val labelSize = LocalLabelSize.current
    val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
    val ink = LocalHomeInk.current
    val open = if (cluster.isEmpty()) Modifier else Modifier
        .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onOpen)
    Column(open, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(spec.boxSide.dp).libraryGlass(LibraryBoxShape, light)) {
            LibraryBoxIcons(singles, cluster, spec, onLaunch, onOpen)
        }
        Text(title, Modifier.width(spec.boxSide.dp).padding(top = labelGap),
            color = ink.primary,
            fontSize = (labelSize.sp * labelFactor).sp, lineHeight = (labelSize.lineSp * labelFactor).sp,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = TwinFonts.Text, shadow = ink.labelShadow))
    }
}

/** Keep the input pinned to the measured capsule even in the trailing pane. */
@Composable
private fun LibrarySearchPill(ground: Modifier, spec: LibrarySpec, screen: LayoutScreen, left: Dp, top: Dp, backdrop: Backdrop?,
    apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit, reset: () -> Unit) {
    val light = rememberLibraryLight(spec.pillDx, spec.pillDy, spec.pillW, spec.pillH)
    val pillShape = RoundedCornerShape(50)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val layer = checkNotNull(LocalLibrarySearch.current)
    val currentApps by rememberUpdatedState(apps)
    val launch by rememberUpdatedState(onLaunch)
    val owner = remember(spec, layer) { Any() }
    val hintWidth = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    DisposableEffect(owner) { onDispose { layer.dismiss(owner) } }
    Box(ground.offset(x = left, y = top).size(spec.pillW.dp, spec.pillH.dp)
        .onGloballyPositioned { coordinates = it }
        .drawWithContent { if (!layer.showing(owner)) drawContent() }
        .libraryGlass(pillShape, light, backdrop)
        .clickable(remember { MutableInteractionSource() }, indication = null) {
            val anchor = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: return@clickable
            layer.show(owner) {
                LibrarySearch(anchor, spec.pillW.dp, spec.pillH.dp, hintWidth.intValue, screen, currentApps, light, launch) {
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
    var appData by remember(installKey) { mutableStateOf(LibraryAppDataCache.get(installKey)) }
    LaunchedEffect(showCategories, installKey) {
        if (showCategories) {
            val cached = LibraryAppDataCache.get(installKey)
            if (cached != null) {
                appData = cached
            } else {
                val loaded = withContext(Dispatchers.IO) {
                    val pm = context.packageManager
                    loadLibraryAppData(apps,
                        androidCategory = { pkg -> runCatching { pm.getApplicationInfo(pkg, 0).category }.getOrNull() },
                        installedAt = { pkg -> runCatching { pm.getPackageInfo(pkg, 0).firstInstallTime }.getOrDefault(0L) })
                }
                LibraryAppDataCache.put(installKey, loaded)
                appData = loaded
            }
        }
    }
    val collator = remember { Collator.getInstance() }
    var scores by remember { mutableStateOf(emptyMap<String, Double>()) }
    if (visible) {
        val scope = rememberCoroutineScope()
        androidx.lifecycle.compose.LifecycleResumeEffect(context) {
            val refresh = scope.launch {
                scores = withContext(Dispatchers.IO) { RecentApps.frecency(context) }
            }
            onPauseOrDispose { refresh.cancel() }
        }
    }
    val boxes = remember(apps, appData, collator, scores) { buildLibraryBoxes(apps, appData, collator, scores) }
    val labelSize = LocalLabelSize.current
    val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
    val labelLineHeight = with(LocalDensity.current) { (labelSize.lineSp * labelFactor).sp.toDp() }
    val scrollState = rememberScrollState()
    var selected by remember(visible, screen) { mutableStateOf<LibraryCategory?>(null) }
    val category = boxes.firstOrNull { it.category == selected }
    val progress = if (category != null) remember(category.category) { Animatable(0f) } else null
    val ground = if (progress == null) Modifier else Modifier.clearAndSetSemantics {}.graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = (1f - progress.value * 1.8f).coerceAtLeast(0f)
    }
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
            val scrollDp = settledScrollDp(scrollState)
            // The fixed glass samples the passing icons only while scrolled.
            val scrolled by remember(scrollState) { derivedStateOf { scrollState.value > 0 } }
            val passing = if (scrolled && backdrop != null && isRenderEffectSupported()) rememberLayerBackdrop() else null
            val pillGround = if (passing != null && backdrop != null) rememberCombinedBackdrop(backdrop, passing) else null
            val zoom = if (progress == null) Modifier else Modifier.graphicsLayer {
                scaleX = 1f + .12f * progress.value
                scaleY = scaleX
            }
            Column(Modifier.fillMaxSize().then(ground).then(zoom)
                .then(if (passing != null) Modifier.layerBackdrop(passing) else Modifier)
                .verticalScroll(scrollState).offset(x = gridOffsetX).padding(top = topPadding),
                horizontalAlignment = Alignment.CenterHorizontally) {
                // Each row's box centres sit exactly one row pitch apart, so the
                // label's height never moves a box. An odd last box sits in the
                // left column, a spacer keeping the row's width (and the box's seat).
                rows.forEachIndexed { rowIndex, row ->
                    val isLastRow = rowIndex == rows.size - 1
                    Box(Modifier.height(if (isLastRow) lastRowHeight else rowHeight)) {
                        Row(Modifier.width(rowWidth), horizontalArrangement = Arrangement.spacedBy(colGap)) {
                            row.forEachIndexed { column, box ->
                                val light = rememberLibraryLight(spec.box1Dx + column * spec.colPitch,
                                    spec.box1Dy + rowIndex * spec.rowPitch - scrollDp, spec.boxSide, spec.boxSide)
                                LibraryCategoryBox(stringResource(box.category.titleRes), box.singles, box.cluster,
                                    spec, labelGap, light, onLaunch) { selected = box.category }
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
            LibrarySearchPill(ground, spec, screen,
                left = pillCentreX - (spec.pillW / 2f).dp,
                top = pillCentreY - (spec.pillH / 2f).dp,
                backdrop = pillGround, apps = apps, onLaunch = onLaunch) {
                scope.launch { scrollState.scrollTo(0) }
            }
            if (category != null && progress != null) {
                val index = boxes.indexOf(category)
                val tileX = anchorX + spec.colPitch.dp * (index % 2 - .5f)
                val tileY = centreY + spec.box1Dy.dp + rowHeight * (index / 2) -
                    with(LocalDensity.current) { scrollState.value.toDp() }
                OpenLibraryCategory(category, spec, anchorX, centreY, tileX, tileY, progress, onLaunch) {
                    selected = null
                }
            }
        }
    }
}

// SE3 at 375pt: three rows have centres at -34, +52, +138, with the title
// 86pt above the first. Removing a row moves the whole group down half a pitch.
// Keep the Library's own four-column span and icon size on each posture.
@Composable
private fun OpenLibraryCategory(
    category: LibraryBoxData,
    spec: LibrarySpec,
    anchorX: Dp,
    centreY: Dp,
    tileX: Dp,
    tileY: Dp,
    progress: Animatable<Float, AnimationVector1D>,
    onLaunch: (AppEntry) -> Unit,
    onClosed: () -> Unit,
) {
    var closing by remember { mutableStateOf(false) }
    val reduce = LocalReduceMotion.current
    BackHandler { closing = true }
    LaunchedEffect(closing, reduce) {
        val target = if (closing) 0f else 1f
        if (reduce) progress.snapTo(target)
        else progress.animateTo(target, tween(if (closing) 300 else 380,
            easing = CubicBezierEasing(.2f, .75f, .25f, 1f)))
        if (closing) onClosed()
    }
    val ink = LocalHomeInk.current
    val label = LocalLabelSize.current
    val factor = glanceFontFactor(LocalDensity.current.fontScale)
    val line = with(LocalDensity.current) { (label.lineSp * factor).sp.toDp() }
    BoxWithConstraints(Modifier.fillMaxSize()
        .clickable(remember { MutableInteractionSource() }, indication = null) { closing = true }
        .testTag("library-category")) {
        val width = minOf(maxWidth, (spec.boxSide + spec.colPitch).dp)
        val pitch = maxOf(86.dp, spec.iconSize.dp + line + 8.dp)
        val rows = (category.apps.size + 3) / 4
        val titleTop = maxOf(40.dp, centreY - 140.dp - pitch * ((rows - 3) / 2f))
        val left = anchorX - width / 2
        val gridTop = 106.dp - spec.iconSize.dp / 2
        val pivot = centreY - titleTop
        val startScale = spec.boxSide / width.value.coerceAtLeast(spec.boxSide)
        // Transform the visible rows as a unit. The pager still owns horizontal
        // swipes, and the wallpaper already has the Library's blur.
        Column(Modifier.offset(left, titleTop).width(width).height((maxHeight - titleTop - 24.dp).coerceAtLeast(0.dp))
            .graphicsLayer {
                val remaining = 1f - progress.value
                val scale = 1f - remaining * (1f - startScale)
                compositingStrategy = CompositingStrategy.ModulateAlpha
                transformOrigin = TransformOrigin(.5f, pivot.toPx() / size.height.coerceAtLeast(1f))
                scaleX = scale
                scaleY = scale
                translationX = (tileX - anchorX).toPx() * remaining
                translationY = (tileY - centreY).toPx() * remaining
                alpha = (progress.value * 1.5f).coerceAtMost(1f)
            }) {
            Text(stringResource(category.category.titleRes),
                Modifier.padding(start = maxOf(0.dp, (width / 4 - spec.iconSize.dp) / 2 + 4.dp))
                    .height(40.dp).graphicsLayer { alpha = progress.value * progress.value },
                color = ink.primary, fontFamily = TwinFonts.Text, fontWeight = FontWeight.Bold,
                fontSize = (32 * factor).sp, lineHeight = (40 * factor).sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(gridTop - 40.dp - 8.dp))
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.width(width),
                contentPadding = PaddingValues(top = 8.dp)) {
                items(category.apps.size, key = { category.apps[it].id }) { index ->
                    val app = category.apps[index]
                    Column(Modifier.height(pitch), horizontalAlignment = Alignment.CenterHorizontally) {
                        LibraryAppIcon(app, spec.iconSize, 0f, 0f, onLaunch, app.label)
                        Text(app.label, Modifier.padding(top = 4.dp), color = ink.primary,
                            fontSize = (label.sp * factor).sp, lineHeight = (label.lineSp * factor).sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = TwinFonts.Text, shadow = ink.labelShadow))
                    }
                }
            }
        }
    }
}
