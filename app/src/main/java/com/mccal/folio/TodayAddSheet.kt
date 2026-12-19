package com.mccal.folio

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported

private val sheetColor = FolioColors.LightBackground
private val secondaryInk = FolioColors.SecondaryLabelOnLight
private val cardShape = RoundedCornerShape(FolioRadius.SHEET_TOP.dp)
private fun WidgetCatalogEntry.appKey() = "${provider.provider.packageName}|$userSerial"
private data class Variant(val entry: WidgetCatalogEntry, val span: WidgetSpan)

@Composable
internal fun TodayAddSheet(entries: List<WidgetCatalogEntry>?, profiles: List<AppProfile>, profile: AppProfile,
    selectProfile: (AppProfile) -> Unit, turnOn: (Long) -> Unit, footprint: (AppWidgetProviderInfo) -> WidgetSpan?,
    limits: (AppWidgetProviderInfo) -> WidgetSpanConstraints?, dismiss: () -> Unit,
    add: (AppWidgetProviderInfo, WidgetSpan) -> Unit) {
    var chosen by rememberSaveable(profile.userSerial) { mutableStateOf<String?>(null) }
    val catalog = remember(entries, profile) { entries?.filter { it.userSerial == profile.userSerial } }
    val selected = catalog?.firstOrNull { providerKey(it) == chosen }
    WidgetSheet(60.dp, dismiss) {
        val keyboard = LocalSoftwareKeyboardController.current
        val focus = LocalFocusManager.current
        var query by rememberSaveable { mutableStateOf("") }
        var searching by rememberSaveable { mutableStateOf(false) }
        val words = query.trim().lowercase()
        val groups = remember(catalog, words) {
            catalog.orEmpty().filter {
                matchesWidgetSearch(words, it.appLabel, it.providerLabel, it.description, it.provider.provider.packageName)
            }.groupBy { it.appKey() }.values.toList()
        }
        val open: (WidgetCatalogEntry) -> Unit = {
            focus.clearFocus()
            keyboard?.hide()
            chosen = providerKey(it)
        }
        Box(Modifier.fillMaxSize().testTag("visual-widget-picker")) {
            val glass = rememberLayerBackdrop()
            val blur = !LocalSolidGlass.current && isRenderEffectSupported()
            val list = if (blur) Modifier.layerBackdrop(glass) else Modifier
            key(profile.userSerial, words, searching) {
                WidgetCatalog(groups, catalog != null, searching, query, footprint, open, list,
                    profiles, profile, selectProfile, turnOn)
            }
            Column {
                Grabber(dismiss)
                SearchPill(query, searching, if (blur) glass else null, { query = it }, { searching = true }) {
                    searching = false
                    query = ""
                    focus.clearFocus()
                    keyboard?.hide()
                }
            }
        }
    }
    if (selected != null) {
        val variants = remember(selected, catalog, footprint) {
            // Keep one real example per provider. Placement sizes are selected separately.
            catalog.orEmpty().filter { it.appKey() == selected.appKey() }.mapNotNull { entry ->
                footprint(entry.provider)?.let { Variant(entry, it) }
            }
        }
        if (variants.isNotEmpty()) WidgetSheet(80.dp, { chosen = null }) {
            VariantPages(variants, Variant(selected, footprint(selected.provider) ?: variants.first().span),
                limits = limits, close = { chosen = null }, add = {
                    chosen = null
                    add(it.entry.provider, it.span)
                })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetSheet(top: Dp, dismiss: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.padding(top = top), containerColor = sheetColor, contentColor = Color.Black,
        shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp),
        scrimColor = Color.Black.copy(alpha = .16f), dragHandle = null
    ) { content() }
}

@Composable
private fun Grabber(dismiss: (() -> Unit)? = null) {
    val close = stringResource(R.string.close)
    Box(Modifier.fillMaxWidth().height(32.dp).then(if (dismiss == null) Modifier else
        Modifier.testTag("gallery-dismiss").semantics { onClick(close) { dismiss(); true } }), contentAlignment = Alignment.Center) {
        Box(Modifier.size(60.dp, 4.dp).background(Color.Black.copy(alpha = .26f), CircleShape))
    }
}

@Composable
private fun SearchPill(query: String, active: Boolean, glass: LayerBackdrop?, change: (String) -> Unit,
    activate: () -> Unit, cancel: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    val frost = if (glass != null) Modifier.drawBackdrop(glass, shape = { CircleShape },
        effects = { folioGlassBlurOnly(10f) }, shadow = null, highlight = null,
        onDrawSurface = { drawRect(Color.White.copy(alpha = .62f)) })
    else Modifier.background(Color.White, CircleShape)
    Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        val pill = Modifier.weight(1f).heightIn(min = 46.dp).shadow(5.dp, CircleShape).then(frost)
            .testTag("widget-catalog-search")
        val hint = stringResource(R.string.search_widgets)
        if (!active) {
            // A dialog can automatically focus its first text field. Only create
            // the editor after an explicit tap so browsing starts with cards.
            Row(pill.clickable(onClick = activate), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, Modifier.size(24.dp), tint = secondaryInk)
                Spacer(Modifier.width(6.dp))
                Text(hint, color = secondaryInk, fontSize = FolioType.TITLE3.sp, maxLines = 1)
            }
            return@Row
        }
        val requester = remember { FocusRequester() }
        LaunchedEffect(requester) { requester.requestFocus(); keyboard?.show() }
        BasicTextField(query, change, pill.focusRequester(requester), singleLine = true,
            textStyle = TextStyle(color = Color.Black, fontSize = FolioType.TITLE3.sp),
            cursorBrush = SolidColor(FolioColors.Blue),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() })) { field ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, Modifier.size(24.dp), tint = secondaryInk)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(hint, color = secondaryInk, fontSize = FolioType.TITLE3.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    field()
                }
                if (query.isNotEmpty()) IconButton({ change(""); requester.requestFocus() },
                    Modifier.size(32.dp).testTag("today-clear")) {
                    Icon(Icons.Rounded.Cancel, stringResource(R.string.clear_search), tint = Color.Black)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        IconButton(cancel, Modifier.size(46.dp).shadow(3.dp, CircleShape).background(Color.White)
            .testTag("today-cancel-search")) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) }
    }
}

@Composable
private fun AppIcon(entry: WidgetCatalogEntry, size: Dp) {
    val icon = Modifier.size(size).clip(RoundedCornerShape(24))
    entry.appIcon?.let { Image(it.asImageBitmap(), null, icon) }
        ?: Icon(Icons.Rounded.Widgets, null, icon, tint = secondaryInk)
}

@Composable
private fun WidgetCatalog(groups: List<List<WidgetCatalogEntry>>, loaded: Boolean, searching: Boolean, query: String,
    footprint: (AppWidgetProviderInfo) -> WidgetSpan?, open: (WidgetCatalogEntry) -> Unit, modifier: Modifier,
    profiles: List<AppProfile>, profile: AppProfile, selectProfile: (AppProfile) -> Unit, turnOn: (Long) -> Unit) {
    val suggestions = remember(groups, searching, footprint) {
        if (searching) emptyList() else groups.asSequence().mapNotNull { group ->
            group.firstNotNullOfOrNull { entry -> footprint(entry.provider)?.let { Variant(entry, it) } }
        }.take(11).toList()
    }
    val wide = suggestions.firstOrNull { it.span.width > it.span.height }
    val cards = listOfNotNull(wide) + suggestions.filter { it != wide }.take(10)
    LazyVerticalGrid(GridCells.Fixed(2), modifier.fillMaxSize().testTag("widget-catalog-list"),
        contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 90.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        if (profiles.any { it.isWork }) item(span = { GridItemSpan(maxLineSpan) }) {
            Row(horizontalArrangement = Arrangement.Center) {
                profiles.forEach { option ->
                    TextButton({ selectProfile(option) }) {
                        Text(option.label, color = if (profile == option) Color.Black else secondaryInk)
                    }
                }
            }
        }
        if (!profile.available || !profile.unlocked || profile.quiet) item(span = { GridItemSpan(maxLineSpan) }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(if (profile.quiet) R.string.work_apps_are_paused else R.string.work_profile_is_unavailable))
                if (profile.isWork) TextButton({ turnOn(profile.userSerial) }) { Text(stringResource(R.string.turn_on)) }
            }
        } else if (galleryIsEmpty(loaded, groups.size)) item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.testTag("today-no-results").padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Search, null, Modifier.size(60.dp), tint = secondaryInk)
                Spacer(Modifier.height(12.dp))
                Text(if (query.isBlank()) stringResource(R.string.no_widgets_found)
                    else stringResource(R.string.widget_search_empty, query),
                    fontSize = FolioType.TITLE3.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                if (query.isNotBlank()) Text(stringResource(R.string.widget_search_retry), color = secondaryInk,
                    fontSize = FolioType.COMPACT.sp, textAlign = TextAlign.Center)
            }
        }
        items(cards, key = { providerKey(it.entry) }, span = { GridItemSpan(if (it == wide) 2 else 1) }) { card ->
            val entry = card.entry
            Column(Modifier.fillMaxWidth().testTag("today-suggestion-${entry.appKey()}").clickable { open(entry) }.padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Preview(card, Modifier.fillMaxWidth().aspectRatio(card.span.width.toFloat() / card.span.height))
                Spacer(Modifier.height(5.dp))
                Text(entry.appLabel, fontSize = FolioType.GROUP_LABEL.sp, lineHeight = 15.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (entry.providerLabel != entry.appLabel) Text(entry.providerLabel, color = secondaryInk,
                    fontSize = FolioType.GROUP_LABEL.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        items(groups, key = { it.first().appKey() }, span = { GridItemSpan(maxLineSpan) }) { group ->
            val first = group.first()
            val available = group.firstOrNull { footprint(it.provider) != null }
            Column(Modifier.fillMaxWidth().testTag("today-app-${first.appKey()}")
                .clickable(enabled = available != null) { available?.let(open) }
                .alpha(if (available == null) .45f else 1f)) {
                Row(Modifier.heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(first, 48.dp)
                    Text(first.appLabel, Modifier.padding(start = 16.dp), fontSize = FolioType.CALLOUT.sp,
                        fontWeight = FontWeight.Medium)
                }
                HorizontalDivider(Modifier.padding(start = 64.dp), thickness = .5.dp, color = Color.Black.copy(alpha = .09f))
            }
        }
    }
}

@Composable
private fun Preview(card: Variant, modifier: Modifier) {
    // Record the clipped example once. Its alpha includes the provider's own
    // transparent pixels, any letterboxing and the icon-only fallback.
    val example = rememberGraphicsLayer()
    val shadow = rememberGraphicsLayer()
    val radius = with(LocalDensity.current) { 6.dp.toPx() }
    val blur = remember(radius) { BlurEffect(radius, radius, TileMode.Decal) }
    val ink = remember { ColorFilter.tint(Color.Black.copy(alpha = .20f)) }
    val frame = modifier.drawWithContent {
        example.record { this@drawWithContent.drawContent() }
        // Leave three blur radii of transparent space outside the card without
        // changing its measured footprint or clipping a full-width shadow.
        val pad = 18.dp.roundToPx()
        val padded = IntSize(size.width.toInt() + 2 * pad, size.height.toInt() + 2 * pad)
        shadow.colorFilter = ink
        shadow.renderEffect = blur
        shadow.record(this, layoutDirection, padded) {
            translate(pad.toFloat(), pad.toFloat()) { drawLayer(example) }
        }
        translate(-pad.toFloat(), 3.dp.toPx() - pad) { drawLayer(shadow) }
        drawLayer(example)
    }
    WidgetProviderPreview(card.entry, card.span, frame.clip(cardShape), edgeToEdge = true)
}

@Composable
private fun VariantPages(variants: List<Variant>, initial: Variant,
    limits: (AppWidgetProviderInfo) -> WidgetSpanConstraints?, close: () -> Unit, add: (Variant) -> Unit) {
    val pager = rememberPagerState(initialPage = variants.indexOf(initial).coerceAtLeast(0)) { variants.size }
    val index = pager.currentPage.coerceIn(variants.indices)
    val choices = remember { mutableStateMapOf<String, WidgetSpan>() }
    val provider = variants[index]
    val id = providerKey(provider.entry)
    val sizes = remember(provider, limits) { todaySpans(provider.span, limits(provider.entry.provider)) }
    val active = provider.copy(span = choices[id]?.takeIf { it in sizes } ?: provider.span)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(68.dp)) {
            Grabber()
            Row(Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                AppIcon(active.entry, 30.dp)
                Text(active.entry.appLabel, Modifier.weight(1f).padding(start = 8.dp), fontSize = FolioType.SUBHEAD.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(close, Modifier.testTag("widget-detail-back")) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.close), Modifier.size(26.dp))
                }
            }
        }
        Text(active.entry.providerLabel, Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp),
            fontSize = FolioType.TITLE.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        val dimensions = stringResource(R.string.widget_size_dimensions, active.span.width, active.span.height)
        if (active.entry.description.isNotBlank() || sizes.isEmpty()) {
            Text(active.entry.description.ifBlank { dimensions }, Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                color = secondaryInk, fontSize = FolioType.CALLOUT.sp, lineHeight = 21.sp,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (sizes.isNotEmpty()) key(id) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                Row(Modifier.heightIn(min = FolioTouch.MIN.dp).clip(CircleShape)
                    .background(FolioColors.TertiaryFill.copy(alpha = .12f))
                    .clickable(enabled = !pager.isScrollInProgress) { expanded = true }
                    .testTag("today-size").padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.size), color = secondaryInk, fontSize = FolioType.SUBHEAD.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(dimensions, fontWeight = FontWeight.SemiBold, fontSize = FolioType.CALLOUT.sp)
                    Icon(Icons.Rounded.KeyboardArrowDown, null)
                }
                DropdownMenu(expanded, { expanded = false }, containerColor = sheetColor,
                    shape = RoundedCornerShape(FolioRadius.CARD.dp)) {
                    CompositionLocalProvider(LocalLightIconMenu provides true) {
                        sizes.forEach { span ->
                            MenuRow(stringResource(R.string.widget_size_dimensions, span.width, span.height),
                                checked = span == active.span, tag = "today-size-${span.width}x${span.height}") {
                                choices[id] = span
                                expanded = false
                            }
                        }
                    }
                }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().testTag("today-variants"),
            contentPadding = PaddingValues(horizontal = 54.dp)) { page ->
            // A provider ships one example. Keep its original aspect ratio even
            // when adding at another supported size.
            val card = variants[page]
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val ratio = card.span.width.toFloat() / card.span.height
                val width = minOf(maxWidth - 12.dp, maxHeight * ratio,
                    if (card.span.width <= 2 && card.span.height <= 2) 150.dp else 320.dp).coerceAtLeast(1.dp)
                // Bring the next small card into the gutter without moving the selected card.
                val shift = ((maxWidth - width) / 2 - 18.dp).coerceAtLeast(0.dp)
                Preview(card, Modifier.graphicsLayer {
                    val distance = pager.currentPage - page + pager.currentPageOffsetFraction
                    translationX = distance.coerceIn(-1f, 1f) * shift.toPx()
                }.width(width).aspectRatio(ratio))
            }
        }
        val count = minOf(10, variants.size)
        val start = (index - count / 2).coerceIn(0, variants.size - count)
        Row(Modifier.height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(count) { dot ->
                val i = start + dot
                val edge = (dot == 0 && start > 0) || (dot == count - 1 && i < variants.lastIndex)
                Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(if (edge && i != index) 4.dp else 8.dp)
                        .background(if (i == index) Color.Black else secondaryInk, CircleShape))
                }
            }
        }
        Row(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).fillMaxWidth()
            .heightIn(min = 50.dp).clip(CircleShape).background(FolioColors.Blue)
            .clickable(enabled = !pager.isScrollInProgress) { add(active) }.testTag("widget-detail-add"),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AddCircle, null, Modifier.size(20.dp), tint = Color.White)
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.add_widget_2), fontSize = FolioType.CALLOUT.sp, color = Color.White,
                fontWeight = FontWeight.Medium)
        }
    }
}
