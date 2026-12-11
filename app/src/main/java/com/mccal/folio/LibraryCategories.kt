package com.mccal.folio

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.combinedClickable
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.graphicsLayer
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.isRuntimeShaderSupported
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** App Library categories, from the category apps declare plus simple package hints. */
internal enum class LibraryCategory(@androidx.annotation.StringRes val title: Int) {
    SUGGESTIONS(R.string.suggestions), SOCIAL(R.string.social), PRODUCTIVITY(R.string.productivity_finance), CREATIVITY(R.string.photo_video),
    ENTERTAINMENT(R.string.entertainment), GAMES(R.string.games), INFO(R.string.information_reading), TRAVEL(R.string.travel_maps),
    SHOPPING(R.string.shopping_food), UTILITIES(R.string.utilities), OTHER(R.string.other);

    companion object {
        // One answer per package for the life of the process: the same apps are sorted again on every change to the list.
        private val known = java.util.concurrent.ConcurrentHashMap<String, LibraryCategory>()

        fun of(pm: PackageManager, packageName: String): LibraryCategory =
            known.getOrPut(packageName) { lookup(pm, packageName) }

        /** An installed, updated or removed package may declare another category now; the next list asks again. */
        fun forget(packageName: String) { known.remove(packageName) }

        private fun lookup(pm: PackageManager, packageName: String): LibraryCategory {
            val p0 = packageName.lowercase()
            // Browsers and system tools often declare odd categories; our hints win for them.
            if (hint(p0, "chrome", "firefox", "browser", "opera", "brave", "edge", "duckduckgo", "settings", "myfiles", "files",
                    "clock", "calculator", "contacts", "dialer", "vending", "authenticator", "callfilter", "call.filter", "vpn")) return UTILITIES
            val declared = runCatching { pm.getApplicationInfo(packageName, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
            when (declared) {
                ApplicationInfo.CATEGORY_SOCIAL -> return SOCIAL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return PRODUCTIVITY
                ApplicationInfo.CATEGORY_IMAGE, ApplicationInfo.CATEGORY_VIDEO -> return if (hint(packageName, "youtube", "netflix", "tv", "hulu", "disney", "twitch")) ENTERTAINMENT else CREATIVITY
                ApplicationInfo.CATEGORY_AUDIO -> return ENTERTAINMENT
                ApplicationInfo.CATEGORY_GAME -> return GAMES
                ApplicationInfo.CATEGORY_NEWS -> return INFO
                ApplicationInfo.CATEGORY_MAPS -> return TRAVEL
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> return UTILITIES
            }
            val p = packageName.lowercase()
            return when {
                hint(p, "discord", "twitter", "instagram", "facebook", "whatsapp", "telegram", "snapchat", "reddit", "linkedin", "tiktok", "threads", "messenger", "signal", "teams", "slack") -> SOCIAL
                hint(p, "mail", "gmail", "calendar", "office", "docs", "sheets", "notes", "drive", "bank", "pay", "wallet", "finance", "cash", "venmo", "chatgpt", "claude", "perplexity", "bard", "calendly") -> PRODUCTIVITY
                hint(p, "spotify", "music", "youtube", "netflix", "hulu", "disney", "twitch", "podcast", "audible", "tv") -> ENTERTAINMENT
                hint(p, "camera", "gallery", "photo", "lightroom", "snapseed", "video", "capcut") -> CREATIVITY
                hint(p, "game", "games", "roblox", "minecraft", "chess") -> GAMES
                hint(p, "news", "weather", "kindle", "books", "health", "fitness", "wiki") -> INFO
                hint(p, "maps", "uber", "lyft", "airline", "travel", "transit", "waze", "airbnb") -> TRAVEL
                hint(p, "shop", "amazon", "store", "ebay", "doordash", "ubereats", "grubhub", "food", "starbucks", "target", "walmart") -> SHOPPING
                hint(p, "settings", "files", "myfiles", "clock", "calculator", "contacts", "dialer", "phone", "messaging", "vending", "chrome", "browser", "firefox", "vpn", "authenticator", "security") -> UTILITIES
                else -> OTHER
            }
        }

        private fun hint(p: String, vararg words: String) = words.any { p.contains(it) }
    }
}

/** What a screen reader says for an icon with no label beside it: a clone adds Dual, so it isn't read as its original. */
@Composable
private fun spokenName(app: AppEntry): String = if (app.kind == ProfileKind.CLONE && app.iconFrom == null) "${app.label}, ${profileName(app)}" else app.label

/**
 * A library box's measures on one screen, struck off the Duo's own captures (27.b.8.4.10, the
 * box-geometry measure and its upright recheck). On the Duo the gaps between a box's big icons are a
 * fixed pair with the padding — about 12 pt on the cover and the wide screen, about 24 upright — and
 * the box's size is what those leave; Folio's box is the column's width instead, so the gaps are the
 * fixed side here and the padding is struck from the box, never the other way round. (The old strike
 * fixed the gap at 10 and let the padding give, which is how the cover's padding came out narrow
 * while its box matched the Duo's exactly — and why striking the icons alone at 60 in 8.4.9 would
 * have swung that padding wide of the Duo's.) Upright, the Duo's box is a 191.1 pt square whatever
 * the column offers — the recheck: it is square, not the wide rectangle the first measure read — so
 * the card caps its own width there and centres in its slot; the cap is a size, not a shape.
 * [labelTop] stands the title's ink — not its frame — at the Duo's distance under the box (about
 * 8 pt on the cover and wide, 7.3 upright, against the 18 the frame's 12 dp rest used to give), and
 * [labelZoneBottom] is the rest of that label zone, which the card's row in AppLibrary adds under
 * the card, so a row's whole zone stays the Duo's (about 40 dp) with the title high in it, as his is.
 */
internal data class LibraryBoxSpec(
    val gapH: Dp, val gapV: Dp, val boxMax: Dp?, val labelTop: Dp, val labelZoneBottom: Dp,
    /** The rest between two boxes in a row, struck by the slot sweep (27.b.8.7.46): a fixed
     *  measure per screen, where the row used to take a flat 20 everywhere. With the body's own
     *  struck width it is what makes a box land on the Duo's measure — (333.2 − 16.7) / 2 = 158.25
     *  on the cover. */
    val rowGap: Dp,
    /** The search pill's width at rest on this screen — the box grid's own width, struck by the
     *  same sweep: the pill spans the grid, not the body it happens to sit in. */
    val pillWidth: Dp,
)

/** The library search capsule's height, the mean of the three postures' slot strikes
 *  (48.3 / 48.5 / 49.0 → 48.6 pt, 27.b.8.7.46). The library's own measure: the shared flat
 *  search field keeps its 40, and its glass capsule default keeps its 50 — only the App
 *  Library's field takes this, through the field's capsule-height parameter. */
internal const val LIBRARY_PILL_HEIGHT_DP = 48.6f

internal fun libraryBoxSpec(screen: LayoutScreen): LibraryBoxSpec = when (screen) {
    LayoutScreen.COVER -> LibraryBoxSpec(gapH = 14.2.dp, gapV = 14.6.dp, boxMax = null,
        labelTop = 2.dp, labelZoneBottom = 18.dp, rowGap = 16.7.dp, pillWidth = 333.2.dp)
    LayoutScreen.INNER -> LibraryBoxSpec(gapH = 13.2.dp, gapV = 13.8.dp, boxMax = null,
        labelTop = 2.dp, labelZoneBottom = 17.dp, rowGap = 17.dp, pillWidth = 334.dp)
    LayoutScreen.INNER_UPRIGHT -> LibraryBoxSpec(gapH = 21.5.dp, gapV = 21.3.dp, boxMax = 191.1.dp,
        labelTop = 1.dp, labelZoneBottom = 17.dp, rowGap = 21.1.dp, pillWidth = 404.2.dp)
}

/**
 * The last strike of a [CategoryCard]'s ground reading, kept in plain fields off snapshot
 * state (27.b.8.7.33): the bounds and the strike's other inputs as they stood when the
 * reading was last struck, so the layout callback can tell a moved box from a changed
 * reading — the bounds move on every scroll frame, the reading, rounded to hundredths,
 * mostly does not.
 */
private class LumaMemo {
    var bounds: androidx.compose.ui.geometry.Rect? = null
    var revision: Int = Int.MIN_VALUE
    var windowWidthPx: Float = 0f
    var windowHeightPx: Float = 0f
    var backdrop: Backdrop? = null
}

/** iOS App Library tile: three big icons and a mini cluster that opens the whole category. */
@Composable
internal fun CategoryCard(title: String, apps: List<AppEntry>, modifier: Modifier, labelColor: Color = Color.White,
    drag: HomeDragState? = null, page: Int? = null, scope: String? = null,
    /** Home's own backdrop, sharp: over it the box is real glass, refracting the field with
     *  the shared recipe over the field blur below, as the Duo's boxes do. Null keeps the
     *  flat card fill. */
    backdrop: Backdrop? = null,
    /** The field blur under the shared recipe, in pixels, read in the draw phase, where the
     *  backdrop handed over is Home's sharp field rather than a pre-blurred ground — the
     *  library's boxes since the ground became a tint (27.b.8.6.7). Null lays none. */
    backdropBlurRadius: (() -> Float)? = null,
    /** The frost plate (27.b.8.7.28): Home's field with the field blur already struck into
     *  it once for the whole window, recorded by the overlay's plate node. Handed over, the
     *  box samples the plate and lays no field blur of its own — the blur it used to strike
     *  inside its own chain, every frame, is the plate's one strike now. Since 27.b.8.7.29
     *  the plate's recording carries the recipe's vibrancy and blur struck into it as well
     *  (the plate node's own draw bakes them into the recording alone), so over the plate
     *  the box's chain keeps only its lens. [backdrop] still stands as the box's ground
     *  reading (its local luma is struck off it) and as the sampling source wherever no
     *  plate is handed over. */
    boxBackdrop: Backdrop? = null,
    /** The box's measures for the window's screen (see [LibraryBoxSpec]); the cover's by default. */
    spec: LibraryBoxSpec = libraryBoxSpec(LayoutScreen.COVER),
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit, onOpen: () -> Unit) {
    val showAllText = stringResource(R.string.show_all_apps_in, apps.size, title)
    val glassRecipe = rememberGlassRecipe()
    // The palette glass, as every non-rail surface takes; read here, the draw lambda cannot.
    val glassTint = Glass
    // The ground this box itself stands on (27.b.8.7.9, rim spec §11): the Duo's boxes are not lit
    // alike — their bottom glow and their spike ride on the brightness of the ground under the box —
    // so the box keeps its own window bounds as they are laid out (below), and the luma of the kept
    // wallpaper copy's region behind them is read off the grid the copy was measured into when it
    // landed, the bounds carried into the picture by the same cover placement that draws it. Nothing
    // is sampled per frame: the grid is struck once per copy, and this read is arithmetic over it,
    // redone only when the bounds, the copy or the window changes. No ground in hand — no copy kept,
    // or the flat card a sheet shows, which stands on no wallpaper — leaves the box at the shared
    // settings it had: the whole-picture tone for the spike, the fixed .14 for the glow. The reading
    // is rounded to hundredths so a hair of scroll does not restrike the box's light.
    var localLuma by remember { mutableStateOf<Float?>(null) }
    val lumaMemo = remember { LumaMemo() }
    // Where each big icon stands, kept as it is laid out (27.b.8.7.70): a tap on one launches
    // through these bounds, so the system's scale-up — and the growth that rides with it —
    // starts from the icon itself, the A–Z rows' own bargain. Until this build the box
    // launched with no bounds at all, so nothing could open out of it.
    val bigPlace = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(4) }
    val bigBounds = remember { android.graphics.Rect() }
    val groundRevision = SystemWallpaperCache.revision.intValue
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val windowWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val windowHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    // The rim's light follows the ground under this box (27.b.8.7.9) — unless the lab's
    // light pin (27.b.8.11.55, diagnostic) stands, in which case the rim reads the shared
    // once-measured tone instead, so its alpha stands still through a scroll.
    val rimHighlight = if (GlassLab.libraryBoxLightFixed) rememberFolioRimHighlight() else rememberFolioRimHighlight(localLuma)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // The Duo's boxes round on a superellipse arc, the icons' own curve family (fitted off the
        // Duo's and the SE3's boxes in 27.b.8.7.4, duo-liquid-rim-spec §8: exponent about 2.5,
        // tangent length about 22% of the box's width). 27.b.8.7.5 shipped that curve and died
        // entering the library in both postures, and 27.b.8.7.6 put the box back on the 17%
        // circular arc while the cause was run down offline: the points audit clean (finite,
        // monotone, no self-intersection at every box size and aspect), but the shape that drew
        // them was a plain Shape, and the backdrop lens reads a shape by type alone — kyant's
        // own rounded shape or a corner-based one, nothing else — so the box's Generic outline
        // threw the lens's unsupported-shape exception on the library's first frame.
        // LibraryBoxShape is that same curve declared as a corner-based shape now, its declared
        // corner size the tangent length itself, so the lens takes it and the outline everything
        // clips and trims by is the measured curve again. One quiet cost rides with it: the
        // corner fan reads a Rounded outline or nothing, so on this Generic outline the box's
        // corners keep the straight band alone (superellipse-lens-survey §4, accepted).
        val boxShape = LibraryBoxShape
        BoxWithConstraints(Modifier.onGloballyPositioned { coordinates ->
                // The ground reading is struck here, in the layout phase (27.b.8.7.33,
                // codebase audit H1): the bounds land in the memo's plain fields, the luma
                // is struck off them at once, and only the rounded reading itself — the one
                // value the composition reads — is snapshot state, written when it actually
                // changes. The bounds stood as state before, written on every layout, so
                // through a scroll every visible box recomposed on every frame and restruck
                // its rim and its backdrop node with the recomposition, though the reading
                // it recomposed for is rounded to hundredths and stands still for whole
                // runs of the scroll. The strike is the same arithmetic over the same grid,
                // carried into the picture by the same cover placement; only its keeping
                // changes, and neither the reading nor the light moves.
                val bounds = coordinates.boundsInWindow()
                val memo = lumaMemo
                if (bounds != memo.bounds || groundRevision != memo.revision ||
                    windowWidthPx != memo.windowWidthPx || windowHeightPx != memo.windowHeightPx ||
                    backdrop !== memo.backdrop) {
                    memo.bounds = bounds
                    memo.revision = groundRevision
                    memo.windowWidthPx = windowWidthPx
                    memo.windowHeightPx = windowHeightPx
                    memo.backdrop = backdrop
                    val raw = if (backdrop == null) null else {
                        val aspect = configuration.screenWidthDp.toFloat() /
                            configuration.screenHeightDp.coerceAtLeast(1)
                        SystemWallpaperCache.copyAndGridFor(aspect)?.let { (bitmap, grid) ->
                            wallpaperLumaBehind(grid, bitmap.width, bitmap.height, windowWidthPx,
                                windowHeightPx, WallpaperPlacement.fraction, bounds.left, bounds.top,
                                bounds.width, bounds.height)
                        }
                    }
                    val rounded = raw?.let { (it * 100).roundToInt() / 100f }
                    if (rounded != localLuma) localLuma = rounded
                }
            }
            .widthIn(max = spec.boxMax ?: Dp.Unspecified).fillMaxWidth().aspectRatio(1f)
            // The box stands in no layer of its own (27.b.8.7.32, optimisation pass five):
            // 27.b.8.7.29 stood it in one so the body's recording would composite the
            // struck raster instead of striking the box again, but the glass node's draw
            // reads its standing window coordinates, so under the scroll the layer was
            // invalidated and re-recorded every frame — and each recording ran the whole
            // chain again inside the recording canvas and struck its own targets. The
            // pass-four trace decomposition (hidden_files/optimization-pass4-design.md)
            // laid a fixed floor of ~+52 allocations a frame at that door, in frames
            // where no box drew at all, and pass five takes the layer back out: a moving
            // glass surface's output changes every frame, so a raster of it can never
            // stand to be composited twice. The plate bake (A) stays — and since
            // 27.b.8.11.58 the box's chain over the plate keeps no lens and no blur: the
            // body's own lens covers it, so the box's glass is the body's one strike, not
            // the box's — and since 27.b.8.11.59 the box keeps a highlight-only draw over
            // the plate, because the rim is a drawBackdrop highlight slot and not part of
            // the trim: a bare box lost its top light, and the settled library's boxes
            // stood rimless. The draw below restrikes nothing the body already struck —
            // no blur, no refraction — only the rim, the tint, and the lift the body's
            // fused lens laid under the box (see the effects note), so the box and the
            // gaps keep the same saturation.
            // The box's glass (27.b.8.11.55, diagnostic; hoisted 27.b.8.11.58; rim restored
            // 27.b.8.11.59): over the frost plate the body's own lens covers the box
            // (AppLibrary's root Box), so the box strikes no lens and no blur of its own
            // — its glass struck once for the whole body instead of once per box on every
            // frame — and the body's lens carries the same tint. Off the overlay, where
            // no plate is handed over, the box keeps its own draw over the sharp backdrop,
            // field blur and all. The lab's glass switch stands it on the flat card either
            // way when off; the trim below stands either way, its own light and depth
            // pinned by their own switches.
            .then(when {
                GlassLab.libraryBoxGlass && boxBackdrop != null && isRenderEffectSupported() -> Modifier.drawBackdrop(boxBackdrop, shape = { boxShape },
                    effects = {
                        // The lift the body's fused lens laid under the box, restruck here so
                        // the box and the gaps keep the same saturation — only where the fused
                        // lens runs. On a runtime without runtime shaders the plate's bake
                        // already holds the lift and the box must not lay it again (the same
                        // support test the lens reads, so the two never part).
                        if (isRuntimeShaderSupported()) vibrancy()
                    },
                    highlight = { rimHighlight },
                    shadow = null,
                    onDrawSurface = { drawRect(glassTint.copy(alpha = glassRecipe.tintAlpha ?: GlassLab.BAKED_TINT_ALPHA), blendMode = BlendMode.Luminosity) })
                GlassLab.libraryBoxGlass && backdrop != null && isRenderEffectSupported() -> Modifier.drawBackdrop(backdrop, shape = { boxShape },
                    effects = {
                        backdropBlurRadius?.let { fieldBlur -> val radius = fieldBlur(); if (radius > .5f) blur(radius) }
                        folioGlassEffects(glassRecipe.blurDp, glassRecipe.bandDp, glassRecipe.strengthDp,
                            exponent = LIBRARY_BOX_EXPONENT)
                    },
                    highlight = { rimHighlight },
                    shadow = null,
                    onDrawSurface = { drawRect(glassTint.copy(alpha = glassRecipe.tintAlpha ?: GlassLab.BAKED_TINT_ALPHA), blendMode = BlendMode.Luminosity) })
                else -> Modifier.background(FolioGlass.card)
            })
            .clip(boxShape)
            .folioGlassTrim(boxShape, box = true, boxGlowLuma = localLuma)) {
            // The Duo's big icons in a library box are 60 pt in every posture —
            // re-measured off the Duo's own captures for the device check of
            // 27.b.8.4.8, which found the re-audit's 64.7/62 had carried the Home
            // icons' size into the box, where the Duo's are smaller. The gaps
            // between them are the Duo's fixed pair for this screen (the spec),
            // and the padding is what gives: it is struck from the cell the Duo's
            // measure asks for, so a wider box (a wider column) pads more instead
            // of growing its icons — and a narrower one pads less, its gaps and
            // icons holding. The box is square by its aspect ratio, so the
            // vertical rest is struck from the same width. A card measured very
            // narrow mid-resize still shrinks its cell rather than give a
            // negative padding (a crash on a window-size change).
            val gapH = spec.gapH
            val gapV = spec.gapV
            val cellTarget = 60.dp
            val cell = minOf(cellTarget, ((maxWidth - gapH) / 2).coerceAtLeast(0.dp),
                ((maxWidth - gapV) / 2).coerceAtLeast(0.dp))
            val padH = ((maxWidth - cell * 2 - gapH) / 2).coerceAtLeast(0.dp)
            val padV = ((maxWidth - cell * 2 - gapV) / 2).coerceAtLeast(0.dp)
            val big = if (apps.size > 4) apps.take(3) else apps.take(4)
            val rest = if (apps.size > 4) apps.drop(3) else emptyList()
            Column(Modifier.padding(horizontal = padH, vertical = padV), verticalArrangement = Arrangement.spacedBy(gapV)) {
                for (row in 0 until 2) Row(horizontalArrangement = Arrangement.spacedBy(gapH)) {
                    for (col in 0 until 2) {
                        val index = row * 2 + col
                        when {
                            index < big.size -> AppIcon(big[index], spokenName(big[index]), Modifier.size(cell)
                                .onGloballyPositioned { bigPlace[index] = it }
                                .then(if (drag != null) Modifier.dropRegion(drag, DropTarget.Library(big[index].id), big[index].id, page, scope = scope) else Modifier)
                                .clickable {
                                    val place = bigPlace[index]?.takeIf { it.isAttached }
                                    onLaunch(big[index], place?.let { bigBounds.set(it.boundsInWindow().toAndroidBounds()); bigBounds })
                                }, shape = TileIconShape, badge = false)
                            index == 3 && rest.isNotEmpty() -> Box(Modifier.size(cell).clip(TileIconShape)
                                .clickable(onClick = onOpen).semantics { contentDescription = showAllText },
                                // The Duo centres the cluster in its cell (about 4 pt in
                                // from the cell's corner, every posture); at the corner
                                // it stood its own gap closer to the big icons than his.
                                contentAlignment = Alignment.Center) {
                                // The mini cluster keeps the Duo's own mini size in
                                // every posture (27.b.8.4.9, the same re-measure as
                                // the big icons): 24 pt, on a 29 pt pitch — the
                                // re-audit's 27.3/29.3 had read the pitch itself as
                                // the size. Never past the cell's own half.
                                val mini = 24.dp.coerceAtMost(((cell - 4.dp) / 2).coerceAtLeast(0.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    rest.take(4).chunked(2).forEach { pair ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            pair.forEach { AppIcon(it, null, Modifier.size(mini).clip(TileIconShape)) }
                                        }
                                    }
                                }
                            }
                            else -> Spacer(Modifier.size(cell))
                        }
                    }
                }
            }
        }
        // iOS sets a category's title on two lines ("Productivity & Finan..." was cut at one, 27 Oct sweep F08); two 12 sp lines still fit the 48 dp target.
        Text(title, color = labelColor, fontSize = FolioType.GROUP_LABEL.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            // Over the library's field the Duo's white titles carry the same soft shadow Home's labels do;
            // on a panel there is no ground to read against, so the flat card keeps none.
            style = TextStyle(fontFamily = FolioFonts.Text, shadow = if (backdrop != null) HomeInk(dark = false).labelShadow else null),
            // The label's rest above it stands its ink at the Duo's distance under
            // the box (the spec's labelTop, 27.b.8.4.10): the frame's old 12 dp rest
            // put the ink about 18 dp under the box against the Duo's about 8,
            // because the ink sits some 6 dp into its own line box. The rest of
            // the zone moved under the card's row instead, so the zone under a
            // box — this rest, the label and the row's bottom rest — stays the
            // Duo's ~40 dp, not the ~69 the 48 dp minimum used to make of it,
            // with the title high in it as his is. Two lines still grow past it.
            lineHeight = (FolioType.GROUP_LABEL * 1.25f).sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = spec.labelTop).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen)
                .heightIn(min = 20.dp).wrapContentHeight(Alignment.CenterVertically))
    }
}

/**
 * The drag source scope of an app carried out of an open library category. It tells the carried app
 * apart from a plain library drag: Home leaves the library overlay standing (faded out) until the
 * carry lands, because this folder is a Dialog hosted by that overlay — closing the overlay at the
 * hand-over would tear the folder's window down and cancel the drag it is still feeding.
 */
internal const val LIBRARY_CATEGORY_SCOPE = "library-category"

/**
 * The drag scope of the App Library overlay's own tiles. While the overlay stands, it is the root's
 * active source scope, so a hold can only pick up the overlay's tiles: Home's cells lie exactly
 * under them and outrank a library tile in the root's hit test (a Home cell scores 1, a library
 * tile 0), which made a hold on a library icon pick the Home app beneath it — or nothing at all,
 * over an empty cell. FolderPanel's scope discipline, applied to the overlay.
 */
internal const val LIBRARY_OVERLAY_SCOPE = "library-overlay"

/**
 * How long a picked-up library app must be held still before its menu follows; the pickup itself
 * already waited out the long-press. Moving first makes it a drag and the menu never interrupts
 * one — iOS's arbitration, one owner per gesture, on every library surface.
 */
internal const val LIBRARY_MENU_HOLD_MS = 400L

/** A category opened full size: a simple icon grid with labels. */
/** An App Library category opened like an iOS folder: big title and a rounded glass card of every app, over a dimmed background. */
@Composable
internal fun CategoryFolder(title: String, apps: List<AppEntry>, onDismiss: () -> Unit, onLaunch: (AppEntry, android.graphics.Rect?) -> Unit, onActions: (AppEntry) -> Unit,
    drag: HomeDragState? = null, page: Int = 0,
    /** Carrying an app out past the card's edge, FolderPanel's bridge: this window keeps the finger and
     *  feeds Home's drag until the app is let go. Null turns the hand-over off (the pins sheet, the
     *  unfolded pane) and the folder is tap-and-menu only, as it always was. */
    onCarryStart: ((AppEntry) -> Unit)? = null, onCarryFinish: (cancelled: Boolean) -> Unit = {},
    homeRootOnScreen: () -> androidx.compose.ui.geometry.Offset = { androidx.compose.ui.geometry.Offset.Zero }) {
    // The close runs the entrance backwards (27.b.8.7.70): the exit is remembered before the
    // Dialog that asks for it, so a dismissal — the scrim, the Back button — plays the reverse
    // first and the folder goes only when the run has finished. Until this build the state
    // was simply cut, and the folder vanished in the frame it was dismissed, where its
    // entrance takes a quarter second to arrive. A launch keeps the instant teardown: the
    // app opening covers the cut, as it always has.
    val exit = rememberOverlayExit()
    val latestDismiss by rememberUpdatedState(onDismiss)
    val dismiss = { exit.close { latestDismiss() } }
    androidx.compose.ui.window.Dialog(onDismissRequest = dismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // The folder's entrance runs at full damping in both branches (27.b.8.8.3, the owner's
        // word): the old .82 and Menu's .78 both overshot the panel's standing size at the end
        // of the grow. Each branch keeps its own stiffness; the damping alone goes to 1.
        val appear = rememberEntrance(FolioMotion.pick(old = 1f to 600f, new = 1f to 650f), scenario = PerfScenario.MENU)
        val solidGlass = LocalSolidGlass.current
        val fade = rememberReducedFade()
        // FolioDialogWindow(dim = 0f, blurRadiusDp = 24) used to blur behind this window, which does nothing where Android has window blur off
        // (battery saver, some emulators). Home's own blur works everywhere and follows Settings, and fades in with this folder (FolderBlur);
        // Reduce Transparency gets the stronger dim and no blur.
        FolioDialogWindow(dim = 0f)
        // True from the moment an app is carried past the card's edge: the folder is drawn at zero
        // opacity but stays, because its window has the finger and has to keep receiving it until the
        // app is let go (FolderPanel's carry, word for word).
        var carrying by remember { mutableStateOf(false) }
        // Home has been told the carried app was let go. An ended drag can still be followed by its own
        // cancel callback when this folder is torn down, and Home must hear about the end once.
        val carryHandled = remember { booleanArrayOf(false) }
        val carryFade by androidx.compose.animation.core.animateFloatAsState(if (carrying) 0f else 1f,
            FolioMotion.spring(FolioMotion.Quick), label = "category carry fade")
        RegisterFolderBlur { appear.value * fade.value * carryFade * (1f - exit.progress.value) }
        val view = androidx.compose.ui.platform.LocalView.current
        // The same two calls FolderPanel's window takes (27.b.8.7.72): this folder stands in a Dialog
        // window too, and without them the window is kept out of the camera's strip and the swipe
        // bar's strip. The dim itself stands in Home's window since 27.b.8.7.73 — these calls alone
        // left the swipe bar's strip raw — and the flags stay for the window's own ground.
        // FolioDialogWindow above is shared with the other sheets and keeps its own setup; the
        // reach is this folder's alone, so it is asked for here.
        androidx.compose.runtime.LaunchedEffect(view) {
            (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { w ->
                w.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                w.attributes = w.attributes.apply {
                    layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            }
        }
        val latestCarryStart by rememberUpdatedState(onCarryStart)
        val latestCarryFinish by rememberUpdatedState(onCarryFinish)
        val latestHomeOrigin by rememberUpdatedState(homeRootOnScreen)
        val latestActions by rememberUpdatedState(onActions)
        // The grid-level hold below outlives any one composition of this folder, so it
        // reads the standing's apps through this, never a captured list (27.b.8.7.37).
        val latestApps by rememberUpdatedState(apps)
        // One owner for a hold on a tile (iOS's arbitration): the drag detector below picks the app
        // up, movement makes it a carry, and only a further still hold brings the menu — fired by
        // this timer, never by a second long-press detector racing the first. Once the menu has
        // fired it owns the gesture: later movement is swallowed, not carried.
        val gestureScope = androidx.compose.runtime.rememberCoroutineScope()
        var menuJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        val menuFired = remember { booleanArrayOf(false) }
        val appOptionsLabel = stringResource(R.string.app_options)
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        // A point in this window, in Home's coordinates (both windows are full screen, but not
        // necessarily at the same origin) — FolderPanel's conversion, unchanged.
        fun toHome(windowPoint: androidx.compose.ui.geometry.Offset): androidx.compose.ui.geometry.Offset {
            val onScreen = IntArray(2); val inWindow = IntArray(2)
            view.getLocationOnScreen(onScreen); view.getLocationInWindow(inWindow)
            return androidx.compose.ui.geometry.Offset((onScreen[0] - inWindow[0]).toFloat(), (onScreen[1] - inWindow[1]).toFloat()) +
                windowPoint - latestHomeOrigin()
        }
        var draggingAppId by remember { mutableStateOf<String?>(null) }
        // The grid's scroll lock for a picked-up tile (27.b.8.7.35): struck at the pick-up
        // and held for the carry, so the grid cannot run out from under the carried tile —
        // the same bargain the library's columns take from the drag state, kept here
        // because this grid's arbiter is its own. It does NOT stand while a hold's wait
        // stands: the wait is a pure timer in window coordinates now, and a scroll begun
        // on the grid answers the finger at once (the lock-for-the-wait of 27.b.8.7.33 is
        // gone with the wait it served).
        var gridScrollLock by remember { mutableStateOf(false) }
        var dragOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        // Where the dragged app's cell was centered when it was picked up: the finger is that plus how
        // far it has moved, so the icon can follow the finger before the hand-over.
        var dragStart by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        var cardBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
        val childBounds = remember { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        val carryDrag = if (onCarryStart != null) drag else null
        // The grid's state and its place in the window, kept at the folder's level since
        // 27.b.8.7.37: the folder's hold is struck by one detector on the grid itself (see
        // the grid below), which hits a press against the grid's visible items and reads
        // a tile's window bounds from the grid's own layout — the grid's place plus the
        // item's offset in it — instead of any tile's own record, so no tile's life or
        // death stands in the gesture's path. The tiles' own bounds record (childBounds
        // above) stands as the fallback for an item the layout has not placed.
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        var gridPosition by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        fun folderItemBounds(app: AppEntry): androidx.compose.ui.geometry.Rect? =
            gridState.layoutInfo.visibleItemsInfo.firstOrNull { (it.key as? String) == app.id }?.let { info ->
                androidx.compose.ui.geometry.Rect(
                    gridPosition + androidx.compose.ui.geometry.Offset(info.offset.x.toFloat(), info.offset.y.toFloat()),
                    androidx.compose.ui.geometry.Size(info.size.width.toFloat(), info.size.height.toFloat()))
            } ?: childBounds[app.id]
        // Where a tile stands for a launch (27.b.8.7.70): the folder's own window frame
        // carried into Home's, the conversion the menu's lift already makes — toHome
        // puts the cell in Home's root coordinates, and the root's place in its own window
        // is the last shift into the frame launchApp reads. Until this build a tap here
        // launched with no bounds at all, so nothing could open out of the tile.
        fun launchBounds(app: AppEntry): android.graphics.Rect? = folderItemBounds(app)?.let { cell ->
            val shift = carryDrag?.landing?.rootInWindow ?: androidx.compose.ui.geometry.Offset.Zero
            androidx.compose.ui.geometry.Rect(toHome(cell.topLeft) + shift, cell.size).toAndroidBounds()
        }
        // No dim is drawn here any more (27.b.8.7.73): the dim stands in Home's window, which reaches the strips this
        // window is kept out of; this box keeps the tap that dismisses and the ground the panel centres on.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value * fade.value * carryFade * (1f - exit.progress.value) }.clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = dismiss)
            .testTag("category-folder-scrim"))
        FoldAvoidingBox(Modifier.windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing).padding(FolioSpace.XXL.dp)) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val availableHeight = maxHeight
                // The Duo's folder panel is a fixed measure per screen, not a share of the
                // window (27.b.8.7.46, slot sweep): 293 × 348 pt on the inner screens. On the
                // cover the panel's slot pixels were struck at two scales — its own edges at
                // 2.63 px/pt, its icons at 2.56 — and the panel takes the mean scale, 2.595:
                // 770.6 px / 2.595 ≈ 296.9 wide, 917.5 px / 2.595 ≈ 353.5 tall. Three columns
                // on every screen, and the folder's icons are Home's icons — the same Duo
                // measures from the same constants, never a size of the folder's own.
                val folderScreen = layoutScreenFor(configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat())
                val panelWidth = if (folderScreen == LayoutScreen.COVER) 296.9.dp else 293.dp
                val panelHeight = if (folderScreen == LayoutScreen.COVER) 353.5.dp else 348.dp
                val width = minOf(maxWidth, panelWidth)
                val columns = 3
                // 27.b.8.11.33: the unfolded window wears the cover's icon, as Home's grid does — a
                // regular inner window wider than tall takes the phone figure, the upright one keeping the inner.
                val folderIcon = (if (folderScreen == LayoutScreen.COVER ||
                    (folderScreen == LayoutScreen.INNER && configuration.screenWidthDp > configuration.screenHeightDp)) DUO_PHONE_ICON_DP else DUO_INNER_ICON_DP).dp
                // The grid's side padding, struck so the first icon stands 28 pt in from the
                // panel's edge, as the Duo's does: padding + (cell − icon) / 2 = 28.
                val gridPadH = if (folderScreen == LayoutScreen.COVER) 12.8.dp else 14.1.dp
                // The rows take the same derived split as Home's folder (27.b.8.7.76, restruck
                // 27.b.8.7.78): the first icon's top stands 28.4 below the panel's top, the
                // bottom margin takes the same measured to the last row's label foot, a row
                // stands at its own struck height (the icon, the TINY rest under it and the
                // label's one line), and the two gaps between the three rows
                // split what the panel's height leaves between the margins and the rows.
                // The label's line is Home's own label line (27.b.8.7.79), counted the way
                // HomeGeometry counts it — the struck line height, turned to dp.
                val folderLabelLine = with(LocalDensity.current) { (LocalLabelSize.current.lineSp * glanceFontFactor(fontScale)).sp.toDp() }
                val folderRowHeight = folderIcon + FolioSpace.TINY.dp + folderLabelLine
                val folderRowGap = (panelHeight - 56.8.dp - folderRowHeight * 3) / 2
                // The panel's fill (27.b.8.7.86): the picture of the scene the panel laid inside
                // itself from 27.b.8.7.81 is gone, at the owner's word — the fill is the gradient
                // frost alone again, as it stood before the picture came. It stands in its own box
                // behind the grid below, so the lab's panel knobs read the fill stack whole — its
                // master alpha and its brightness on the stack's layer, the veil's tint on the
                // brush — without the layer ever touching the apps the grid draws above it.
                val panelRecipe = rememberGlassRecipe()
                // The panel's outline, the icons' own superellipse at the panel's corner
                // size since 27.b.8.7.99: the fill's clip, the grid's clip and the trim
                // all read this one shape, as Home's folder reads its own.
                val panelShape = SuperellipsePanelShape(TILE_ICON_EXPONENT, 36.dp)
                Column(Modifier.width(width).graphicsLayer {
                    // The exit runs the entrance's own measures backwards: the panel fades and
                    // shrinks toward its .9 on the shown progress, entrance less exit.
                    val shown = appear.value * (1f - exit.progress.value)
                    alpha = shown * fade.value * carryFade; scaleX = .9f + .1f * shown; scaleY = scaleX
                }) {
                    // The title takes the Duo's own size (27.b.8.7.78): the original's folder
                    // title ink measures 30.2 pt tall, where Folio's stood at 24.4 dp of ink —
                    // 35 sp stands the same height, as Home's folder title now takes.
                    Text(title, color = Color.White, fontSize = 35.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 25.3.dp, bottom = 32.5.dp))
                    Box {
                    // The panel's fill, standing behind the grid in its own box (27.b.8.7.86):
                    // the folder's white frost (27.b.8.7.76, restruck to .27 in 27.b.8.7.79) —
                    // FolderBackdrop's struck white over the library's blurred field, which
                    // stands in Home's window behind this one, so the panel stands brighter
                    // than its field as the Duo's does, the scene's tones showing through it —
                    // with the thin white sheen at the panel's head over it (27.b.8.7.79). It
                    // stood as backgrounds on the grid itself until this build; it stands apart
                    // now so the lab's panel knobs read the stack whole — its master alpha and
                    // its brightness on the stack's layer, the veil's tint on the brush — and
                    // the layer never touches the apps above it. A solid card keeps its plain
                    // fill, apart from the layer as it was apart from the sheen. The panel
                    // itself samples and records nothing — the light, and the glass, cost no
                    // recording.
                    Box(Modifier.matchParentSize().clip(panelShape)) {
                        if (solidGlass) {
                            Box(Modifier.fillMaxSize().background(FolderBackdrop.sheetBrush(solid = true)))
                        } else {
                            Box(Modifier.fillMaxSize().graphicsLayer {
                                alpha = panelRecipe.panelOpacity
                                renderEffect = panelBrightnessEffect(panelRecipe.panelBrightness)
                            }) {
                                Box(Modifier.fillMaxSize()
                                    .background(FolderBackdrop.sheetBrush(solid = false, tintK = panelRecipe.panelTint)))
                                Box(Modifier.fillMaxSize().background(FolderBackdrop.cardSheen()))
                            }
                        }
                    }
                    // Lazy, so a category with dozens of apps only builds the rows on screen as it opens.
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        androidx.compose.foundation.lazy.grid.GridCells.Fixed(columns),
                        Modifier.fillMaxWidth().height(minOf(panelHeight, (availableHeight - 64.dp).coerceAtLeast(0.dp))).clip(panelShape)
                            // The shared edge light in place of the hairline (27.b.8.7.70): the
                            // trim the boxes and the rail wear — the dark line on the boundary
                            // and the bright bands easing in off the top and bottom edges, over
                            // the fill standing behind the grid in its own box.
                            .folioGlassTrim(panelShape, panel = true)
                            .onGloballyPositioned { cardBounds = it.boundsInWindow(); gridPosition = it.positionInWindow() }
                            .pointerInput(Unit) { detectTapGestures() }
                            .then(if (carryDrag != null) Modifier.pointerInput(Unit) {
                                // The folder's hold, struck at the grid's level (27.b.8.7.37):
                                // one detector for the whole grid, hitting each press against
                                // the grid's visible items — where until this build every tile
                                // carried its own detector, and a tile struck again or struck
                                // off mid-wait (the grid re-laying a row, say) tore the wait's
                                // coroutine down with it, silently: the press greyed, nothing
                                // picked up, and the FolioDrag log stood empty, because the
                                // wait's end was struck only where the wait returned. The
                                // wait itself is the library's window-coordinate timer, word
                                // for word; the grid is not locked while it stands, and locks
                                // at the pick-up, inside onDragStart below.
                                detectFolderDragAfterLongPress(
                                    gridState = gridState,
                                    gridWindowPosition = { gridPosition },
                                    appAt = { index -> latestApps.getOrNull(index) },
                                    onDragStart = { app ->
                                        gridScrollLock = true; draggingAppId = app.id; dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                        dragStart = folderItemBounds(app)?.center ?: androidx.compose.ui.geometry.Offset.Zero
                                        // The menu's one chance: a further still hold after the pickup.
                                        // Any movement cancels the timer before it can fire.
                                        menuFired[0] = false; menuJob?.cancel()
                                        menuJob = gestureScope.launch {
                                            kotlinx.coroutines.delay(LIBRARY_MENU_HOLD_MS)
                                            if (draggingAppId == app.id && !carrying && !menuFired[0] &&
                                                dragOffset == androidx.compose.ui.geometry.Offset.Zero) {
                                                menuFired[0] = true
                                                // The menu lifts the app's icon where it stands, from
                                                // IconBounds — a map only Home's tiles record in, so a
                                                // folder app was lifted at its Home tile's place, or at
                                                // the map's fallback near the top of the screen. Record
                                                // this tile's bounds: toHome puts them in Home's root
                                                // coordinates, and the root's own place in its window
                                                // is the last shift into the map's coordinates.
                                                folderItemBounds(app)?.let { cell ->
                                                    val dragState = carryDrag
                                                    val shift = if (dragState == null) androidx.compose.ui.geometry.Offset.Zero
                                                        else dragState.landing.rootInWindow
                                                    IconBounds.update(app.id, androidx.compose.ui.geometry.Rect(
                                                        toHome(cell.topLeft) + shift, cell.size).toAndroidBounds())
                                                }
                                                latestActions(app)
                                            }
                                        } },
                                    onDragEnd = {
                                        gridScrollLock = false
                                        menuJob?.cancel()
                                        val wasCarrying = carrying
                                        if (wasCarrying) { carryHandled[0] = true; latestCarryFinish(false) }
                                        draggingAppId = null; dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                    },
                                    onDragCancel = { app ->
                                        gridScrollLock = false
                                        menuJob?.cancel()
                                        if (carrying) { if (!carryHandled[0]) { carryHandled[0] = true; latestCarryFinish(true) } }
                                        else if (draggingAppId == app.id) {
                                            draggingAppId = null; dragOffset = androidx.compose.ui.geometry.Offset.Zero
                                        }
                                    },
                                ) { app, change, amount ->
                                    change.consume()
                                    // The menu fired and owns this hold now: swallow the movement.
                                    if (menuFired[0]) return@detectFolderDragAfterLongPress
                                    menuJob?.cancel()
                                    dragOffset += amount
                                    val anchor = folderItemBounds(app) ?: return@detectFolderDragAfterLongPress
                                    val point = dragStart + dragOffset
                                    if (carrying) { carryDrag.pointer = toHome(point); return@detectFolderDragAfterLongPress }
                                    val carry = latestCarryStart
                                    if (carry != null && cardBounds != androidx.compose.ui.geometry.Rect.Zero && !cardBounds.contains(point)) {
                                        // Over the edge: hand the drag to Home, which draws the icon
                                        // under the finger. The scope tells Home this one came from
                                        // the folder, so the library overlay fades instead of closing.
                                        val root = toHome(point)
                                        val chip = toHome(anchor.topLeft)
                                        carryDrag.source = DragRegion(DropTarget.Library(app.id),
                                            androidx.compose.ui.geometry.Rect(chip, anchor.size),
                                            app.id, page, scope = LIBRARY_CATEGORY_SCOPE)
                                        carryDrag.origin = root; carryDrag.pointer = root
                                        carryDrag.originPage = page; carryDrag.moved = true
                                        carrying = true
                                        haptic.perform(FolioHaptic.Step)
                                        carry(app)
                                        return@detectFolderDragAfterLongPress
                                    }
                                }
                            } else Modifier)
                            .edgeFade(gridState).testTag("category-folder"),
                        state = gridState, userScrollEnabled = !gridScrollLock, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = gridPadH, end = gridPadH, top = 28.4.dp, bottom = 28.4.dp),
                        verticalArrangement = Arrangement.spacedBy(folderRowGap)) {
                        items(apps.size, key = { apps[it].id }) { index ->
                            val app = apps[index]
                            Column(Modifier
                                // The cell stands at its row's own struck height (27.b.8.7.78),
                                // the icon at its top: no vertical padding of its own.
                                .height(folderRowHeight)
                                .onGloballyPositioned { childBounds[app.id] = it.boundsInWindow() }
                                .graphicsLayer {
                                    if (draggingAppId == app.id && !carrying) {
                                        val cell = childBounds[app.id]?.center ?: dragStart
                                        translationX = dragStart.x + dragOffset.x - cell.x
                                        translationY = dragStart.y + dragOffset.y - cell.y
                                        val s = 1.06f; scaleX = s; scaleY = s
                                    }
                                }
                                .zIndex(if (draggingAppId == app.id) 1f else 0f)
                                // No rounded clip on the cell (27.b.8.7.78): it sheared the
                                // notification badge where the pill hangs past the icon's top
                                // corner — the same cut Home's folder cells lost with their
                                // Surface — so the cell's content stands unclipped now.
                                // With the carry detector live it owns the hold (see menuJob above), so
                                // the click keeps only the tap; a second long-press detector here raced
                                // it, and the menu opening mid-hold is what killed carries. Without the
                                // detector (the pins sheet, the unfolded pane) the long-press menu is the
                                // only hold there is, as before. Switch access keeps its long-click either way.
                                .then(if (carryDrag != null) Modifier.combinedClickable { onLaunch(app, launchBounds(app)) }
                                    .semantics { onLongClick(appOptionsLabel) { onActions(app); true } }
                                    else Modifier.combinedClickable(onLongClick = { onActions(app) }) { onLaunch(app, launchBounds(app)) }),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                // No badge inside the library at all (27.b.8.7.81): where
                                // 27.b.8.7.79 took only the numberless dot out of folders, the
                                // library's own folder now takes the number out too — the badge
                                // switch itself is off here, so neither stands. Home's folder
                                // keeps its numbers, as it did.
                                AppIcon(app, null, Modifier.size(folderIcon), shape = TileIconShape, badge = false)
                                // The label takes Home's own label measure (27.b.8.7.79): the
                                // same LabelSize size and line as a Home tile's name, struck the
                                // way HomeTiles strikes it — and the grid's row derivation
                                // counts this very line. Home's label shadow came with it
                                // (27.b.8.7.80); since 27.b.8.7.88 the folder's names take the
                                // tighter folder shadow, the same strike Home's folder takes —
                                // the wide blur bands behind a long name on the panel's frost.
                                val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
                                Text(app.label, color = Color.White, fontSize = (LocalLabelSize.current.sp * labelFactor).sp, lineHeight = (LocalLabelSize.current.lineSp * labelFactor).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = FolioFonts.Text, shadow = LocalHomeInk.current.folderLabelShadow),
                                    modifier = Modifier.padding(top = FolioSpace.TINY.dp, start = FolioSpace.HAIR.dp, end = FolioSpace.HAIR.dp))
                                // A clone sits beside its original with the same name, as in the A to Z list.
                                if (app.kind == ProfileKind.CLONE && app.iconFrom == null) Text(profileName(app), color = Color.White.copy(alpha = .6f), style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                    maxLines = 1, modifier = Modifier.testTag("category-profile-${app.id}"))
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

/**
 * The open category's own drag-after-hold detector, struck at the folder grid's level since
 * 27.b.8.7.37: one detector on the grid itself, hitting each press against the grid's
 * visible items. It stood on every tile before, and a tile struck again or struck off
 * mid-wait — the grid re-laying a row under the resting finger, an item leaving the
 * composition — tore the wait's coroutine down with the tile's node, silently: the wait's
 * end was struck only where the wait returned, so a cancelled wait left no line at all,
 * which is what the last build's empty FolioDrag log was made of (drag-diagnosis-4). At
 * the grid's level no tile's life stands in the gesture's path: the press is hit against
 * [gridState]'s layout, the wait runs, and the pick-up is struck again where the finger
 * rests, exactly as the library root's arbiter strikes it.
 *
 * The wait is the library's window-coordinate timer (27.b.8.7.35,
 * [awaitWindowHoldOrCancellation]): a change's place in the window is its grid place plus
 * [gridWindowPosition], the radius is the fixed 30 dp, and nothing is locked while the
 * wait stands; the caller locks its grid at the pick-up, inside [onDragStart], and clears
 * it in [onDragEnd] / [onDragCancel]. Past the wait the contract is the stock detector's
 * own: the pick-up fires [onDragStart] with the app struck at the rest, each move hands
 * its delta to [onDrag] (which consumes the change, as it always did), an unconsumed
 * release ends the drag, a consumed one — or a second pointer, or the change gone —
 * cancels it, and a wait that cancels fires nothing at all.
 *
 * TEMPORARY (27.b.8.7.37): every path through here leaves a FolioDrag line — the press's
 * entry and what it struck, the wait's beginning, and its end struck in a finally when
 * cancellation tears it — so no press can die in silence again (see FolioRec.kt).
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectFolderDragAfterLongPress(
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    gridWindowPosition: () -> androidx.compose.ui.geometry.Offset,
    appAt: (Int) -> AppEntry?,
    onDragStart: (AppEntry) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: (AppEntry) -> Unit,
    onDrag: (app: AppEntry, change: androidx.compose.ui.input.pointer.PointerInputChange,
        dragAmount: androidx.compose.ui.geometry.Offset) -> Unit,
) {
    awaitEachGesture {
        // TEMPORARY (27.b.8.7.39): the block is armed and guarded whole. The ARM line is
        // struck as the block opens, before the first down is awaited, and the guard
        // strikes the cancelled end for a tear anywhere the block's own lines cannot
        // reach — the first down's await above all, which through 27.b.8.7.38 stood
        // outside the wait's finally, and the gesture runner swallows a block's
        // cancellation whole, so a torn press left no line at all (drag diagnosis six).
        // The wait's own finally keeps its line for a tear inside the wait; the guard's
        // flag keeps the two from striking the same tear twice. The first down is awaited
        // on the Main pass since this build: the Initial pass's await is this app's one
        // unproven delivery — a separate window, an ancestor node — where every detector
        // proven in this window (the tiles' press, the grid's taps and scroll) rides Main,
        // and the wait past the down reads the Initial pass by id, untouched by the
        // change.
        logFolioDragFolderArm()
        var waitStood = false
        try {
            val down = awaitFirstDown(requireUnconsumed = false,
                pass = androidx.compose.ui.input.pointer.PointerEventPass.Main)
            fun itemAt(point: androidx.compose.ui.geometry.Offset) =
                gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                    point.x >= info.offset.x && point.x < info.offset.x + info.size.width &&
                        point.y >= info.offset.y && point.y < info.offset.y + info.size.height
                }
            val downInfo = itemAt(down.position)
            val downApp = downInfo?.let { appAt(it.index) }
            logFolioDragFolderDown(downApp?.id, downInfo != null)
            if (downApp == null) return@awaitEachGesture
            logFolioDragWaitBegin("folder")
            waitStood = true
            var waitEnded = false
            val wait = try {
                val struck = awaitWindowHoldOrCancellation(down) { it + gridWindowPosition() }
                waitEnded = true
                struck
            } finally {
                if (!waitEnded) logFolioDragWaitCancelled("folder")
            }
            val held = wait.held
            if (held == null) {
                logFolioDragWaitEnd("folder", "CANCEL", wait.reason, wait.maxDriftDp, wait.atMs)
                return@awaitEachGesture
            }
            // The pick-up is struck where the finger rests at the timeout, as the library
            // root strikes it: a hold that drifted onto a neighbour — or onto a gap — picks
            // nothing up, never the tile the finger left.
            val restApp = itemAt(held.position)?.let { appAt(it.index) }
            if (restApp == null || restApp.id != downApp.id) {
                logFolioDragWaitEnd("folder", "CANCEL", "REHIT_MISS", wait.maxDriftDp, wait.atMs)
                return@awaitEachGesture
            }
            val app = restApp
            logFolioDragWaitEnd("folder", "PICKUP", wait.reason, wait.maxDriftDp, wait.atMs)
            onDragStart(app)
            var previous = held.position
            var ended = false
            try {
                while (!ended) {
                    val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    when {
                        change == null || event.changes.any { it.id != down.id && it.pressed } -> {
                            onDragCancel(app); ended = true
                        }
                        !change.pressed -> {
                            if (change.isConsumed) onDragCancel(app) else onDragEnd()
                            ended = true
                        }
                        else -> {
                            val amount = change.position - previous
                            previous = change.position
                            if (amount != androidx.compose.ui.geometry.Offset.Zero) onDrag(app, change, amount)
                        }
                    }
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                onDragCancel(app)
                throw cancel
            }
        } catch (torn: kotlinx.coroutines.CancellationException) {
            if (!waitStood) logFolioDragWaitCancelled("folder")
            throw torn
        }
    }
}
