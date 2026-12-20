package com.mccal.folio

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.activity.compose.BackHandler
import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Above the pager and side dock, in the same root coordinates as the tapped pill.
// The page owns the session and drops it when it leaves the viewport.
internal class LibrarySearchLayer {
    private var owner by mutableStateOf<Any?>(null)
    private var content by mutableStateOf<(@Composable () -> Unit)?>(null)

    internal var rail by mutableStateOf<SearchRail?>(null)
    val active get() = owner != null

    fun showing(token: Any) = owner === token

    fun show(token: Any, search: @Composable () -> Unit) {
        owner = token
        content = search
    }

    fun dismiss(token: Any) {
        if (showing(token)) {
            owner = null
            content = null
        }
    }

    @Composable fun Render() { content?.invoke() }
}

internal val LocalLibrarySearch = compositionLocalOf<LibrarySearchLayer?> { null }

internal data class SearchRail(val image: GraphicsLayer, val bounds: Rect)

// Redirect only the existing clock and gauge during search. Their layout slot,
// notifications and dock stay in place. No second clock, bitmap or blur pass.
@Composable
internal fun Modifier.libraryStatusSource(): Modifier {
    val search = LocalLibrarySearch.current ?: return this
    val image = rememberGraphicsLayer()
    DisposableEffect(search, image) {
        onDispose { if (search.rail?.image === image) search.rail = null }
    }
    return onGloballyPositioned {
        search.rail = SearchRail(image, Rect(it.positionInRoot(), Size(it.size.width.toFloat(), it.size.height.toFloat())))
    }.drawWithContent {
        if (search.active) image.record { this@drawWithContent.drawContent() }
        else drawContent()
    }
}

// Measured independently in the three Duo search recordings. The upright
// index sits beside the results. The other two track the live rail centre.
internal data class LibrarySearchGeometry(
    val rise: Dp, val indexDx: Dp, val firstDy: Dp, val lastDy: Dp, val rows: Int,
)

internal fun librarySearchGeometry(screen: LayoutScreen) = when (screen) {
    LayoutScreen.COVER -> LibrarySearchGeometry(40.8.dp, 185.1.dp, (-160).dp, 29.1.dp, 16)
    LayoutScreen.INNER_UPRIGHT -> LibrarySearchGeometry(53.dp, 221.1.dp, (-275).dp, 115.2.dp, 32)
    LayoutScreen.INNER -> LibrarySearchGeometry(52.8.dp, 428.dp, (-176).dp, 64.dp, 20)
}

@Composable
internal fun LibrarySearchHint() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, null, Modifier.size(22.dp), tint = Color.White)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.library_title), color = Color.White, fontSize = FolioType.TITLE3.sp,
            fontFamily = FolioFonts.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// PixelCopy downsamples straight into a small buffer. Never read the full window back
// to the CPU or sample it again when the keyboard, query or scroll position changes.
@Composable
private fun LibrarySearchGround() {
    val window = LocalContext.current.asActivity()?.window
    val solid = LocalSolidGlass.current || SafeMode.active
    val scope = rememberCoroutineScope()
    var ground by remember(window, solid) { mutableStateOf<ImageBitmap?>(null) }
    DisposableEffect(window, solid) {
        var active = true
        if (!solid && window != null) {
            val view = window.decorView
            val scale = 192f / maxOf(view.width, view.height, 1)
            if (view.width > 0 && view.height > 0) {
                val shot = Bitmap.createBitmap((view.width * scale).toInt().coerceAtLeast(1),
                    (view.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                try {
                    PixelCopy.request(window, shot, { result ->
                        if (active && result == PixelCopy.SUCCESS) scope.launch {
                            val image = withContext(Dispatchers.Default) { FrostBlur.blurred(shot, maxSide = 192) }
                            if (active) ground = image.asImageBitmap()
                        }
                    }, Handler(Looper.getMainLooper()))
                } catch (_: IllegalArgumentException) {
                    // The window can lose its surface during a fold. Keep the dark fallback.
                }
            }
        }
        onDispose { active = false }
    }
    val image = ground
    if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
    val dim = when {
        solid -> 1f
        image == null -> .76f
        else -> .32f
    }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = dim) })
}

internal data class LibraryIndex(val apps: List<AppEntry>, val sections: Map<String, Int>)

internal fun libraryIndex(apps: List<AppEntry>, locale: Locale): LibraryIndex {
    val collator = Collator.getInstance(locale)
    val groups = apps.groupBy { Pinyin.heading(it.label) }
    val labels = groups.keys.sortedWith(compareBy<String> { it == "#" }.thenComparator { a, b -> collator.compare(a, b) })
    val ordered = ArrayList<AppEntry>(apps.size)
    val sections = linkedMapOf<String, Int>()
    for (label in labels) {
        sections[label] = ordered.size
        ordered.addAll(groups.getValue(label).sortedWith { a, b -> collator.compare(a.label, b.label) })
    }
    return LibraryIndex(ordered, sections)
}

@Composable
internal fun LibrarySearch(anchor: Offset, width: Dp, height: Dp, hintWidthPx: Int, screen: LayoutScreen, apps: List<AppEntry>,
    launchApp: (AppEntry) -> Unit, close: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val density = LocalDensity.current
    val left = with(density) { anchor.x.toDp().coerceAtLeast(0.dp) }
    val top = with(density) { anchor.y.toDp().coerceAtLeast(0.dp) }
    val index by key(apps, locale) {
        produceState<LibraryIndex?>(null) {
            value = withContext(Dispatchers.Default) { libraryIndex(apps, locale) }
        }
    }
    var query by remember { mutableStateOf("") }
    val words = query.trim()
    val catalog = index
    val results = remember(catalog, words) {
        catalog?.apps?.let { list -> if (words.isEmpty()) list else list.filter { appMatches(it, words) } }
    }
    val reduce = LocalReduceMotion.current
    val appear = remember { Animatable(if (reduce) 1f else 0f) }
    val keyboard = LocalSoftwareKeyboardController.current
    var closing by remember { mutableStateOf(false) }
    val dismiss = { keyboard?.hide(); query = ""; closing = true }
    BackHandler { dismiss() }
    LaunchedEffect(closing) {
        if (closing) {
            if (!reduce) appear.animateTo(0f, tween(170))
            close()
        } else if (!reduce) appear.animateTo(1f, tween(240))
    }
    // Block touches to Home even in the empty margins of the search results.
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope {
        while (true) awaitPointerEvent()
    } }.testTag("library-search")) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value }) { LibrarySearchGround() }
        val spec = remember(screen) { librarySearchGeometry(screen) }
        val centreY = maxHeight / 2
        val list = rememberLazyListState()
        val rail = LocalLibrarySearch.current?.rail
        val indexX = if (screen != LayoutScreen.INNER_UPRIGHT && rail != null)
            with(density) { rail.bounds.center.x.toDp() }
        else maxWidth / 2 + spec.indexDx
        val railBottom = if (rail == null) 0.dp else with(density) {
            val bounds = rail.bounds
            val rise = minOf(spec.rise, (bounds.top.toDp() - 4.dp).coerceAtLeast(0.dp))
            Box(Modifier.absoluteOffset(bounds.left.toDp(), bounds.top.toDp())
                .size(bounds.width.toDp(), bounds.height.toDp())
                .graphicsLayer { translationY = -rise.toPx() * appear.value }
                .testTag("library-status").drawBehind { drawLayer(rail.image) })
            bounds.bottom.toDp() - rise
        }
        BoxWithConstraints(Modifier.fillMaxSize().absolutePadding(left = left, top = top)) {
            val fieldWidth = minOf(width, maxWidth)
            val gap = if (screen == LayoutScreen.COVER) 12.dp else 14.dp
            val listGap = when (screen) {
                LayoutScreen.COVER -> 12.dp
                LayoutScreen.INNER_UPRIGHT -> 28.dp
                LayoutScreen.INNER -> 34.dp
            }
            val header = Modifier.clip(CircleShape).background(Color.White.copy(alpha = .19f))
                .border(1.dp, Color.White.copy(alpha = .32f), CircleShape)
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
            Box(Modifier.width(fieldWidth).height(height)) {
                val progress = appear.value
                val startInset = with(density) { (fieldWidth - hintWidthPx.toDp()) / 2 }
                val inset = startInset + (14.dp - startInset) * progress
                Row(Modifier.width(fieldWidth - (height + gap) * progress).fillMaxHeight()
                    .testTag("library-field").then(header).padding(start = inset.coerceAtLeast(0.dp), end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(22.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(query, { query = it }, Modifier.weight(1f).focusRequester(focus).testTag("library-query"),
                        textStyle = TextStyle(color = Color.White, fontSize = FolioType.TITLE3.sp, fontFamily = FolioFonts.Text),
                        cursorBrush = SolidColor(Color.White), singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() })) { field ->
                        Box {
                            if (query.isEmpty()) Text(stringResource(R.string.library_title), color = Color.White.copy(alpha = 1f - .2f * progress),
                                fontFamily = FolioFonts.Text, fontSize = FolioType.TITLE3.sp, maxLines = 1)
                            field()
                        }
                    }
                    if (query.isNotEmpty()) Box(Modifier.size(42.dp).testTag("library-clear").clickable(role = Role.Button) {
                        query = ""; focus.requestFocus(); keyboard?.show()
                    }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Cancel, stringResource(R.string.clear_search), Modifier.size(21.dp), tint = Color.White)
                    }
                }
                Box(Modifier.align(Alignment.CenterEnd).size(height).graphicsLayer {
                    val split = ((appear.value - .52f) / .48f).coerceIn(0f, 1f)
                    alpha = split
                    translationX = (1f - split) * height.toPx() * .5f
                    scaleX = .65f + .35f * split
                    scaleY = scaleX
                }.then(header).testTag("library-close").clickable(role = Role.Button, onClick = dismiss),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.cancel), Modifier.size(29.dp), tint = Color.White)
                }
            }
            Box(Modifier.fillMaxSize().imePadding().navigationBarsPadding().padding(top = height + listGap).graphicsLayer {
                alpha = ((appear.value - .45f) / .55f).coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 12.dp.toPx()
            }) {
                if (results != null && results.isEmpty() && words.isNotEmpty()) {
                    Column(Modifier.width(fieldWidth).align(Alignment.CenterStart).testTag("library-empty"),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        val ink = Color.White.copy(alpha = .75f)
                        Icon(Icons.Rounded.Search, null, Modifier.size(54.dp), tint = ink)
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.widget_search_empty, words), color = ink, fontSize = FolioType.TITLE3.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Text(stringResource(R.string.widget_search_retry), color = ink, fontSize = FolioType.SUBHEAD.sp, textAlign = TextAlign.Center)
                    }
                } else if (results != null) {
                    LaunchedEffect(words) { list.scrollToItem(0) }
                    LazyColumn(Modifier.width(fieldWidth).fillMaxHeight().testTag("library-results"), state = list) {
                        items(results, key = { it.id }) { app ->
                            LibraryResult(app, if (screen == LayoutScreen.COVER) 74.dp else 70.dp) { keyboard?.hide(); close(); launchApp(app) }
                        }
                    }
                }
            }
        }
        if (words.isEmpty() && catalog != null) {
            val scope = rememberCoroutineScope()
            val side = 42.dp
            val x = (indexX - side / 2).coerceIn(0.dp, (maxWidth - side).coerceAtLeast(0.dp))
            val first = maxOf(centreY + spec.firstDy, railBottom + 18.dp, top + height + 7.dp)
            val last = centreY + spec.lastDy
            BoxWithConstraints(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
                val end = minOf(last, maxHeight - 18.dp)
                if (end >= first) {
                    LibraryLetters(catalog.sections, spec, end - first,
                        Modifier.absoluteOffset(x, first - 7.dp).width(side).graphicsLayer {
                            alpha = ((appear.value - .45f) / .55f).coerceIn(0f, 1f)
                        }) { scope.launch { list.scrollToItem(it) } }
                }
            }
        }
    }
}

@Composable
private fun LibraryResult(app: AppEntry, height: Dp, launch: () -> Unit) {
    val touch = remember(app.id) { IconTouch() }
    Column(Modifier.fillMaxWidth().height(height).testTag("library-result-${app.id}")
        .iconTouch(touch, onScrollTap = launch)
        .clickable(remember { MutableInteractionSource() }, indication = null, onClick = launch)
        .pressFeedback(pressed = false, dimOnly = true, touch = touch)) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, null, Modifier.size(48.dp), shape = TileIconShape, badge = false)
            Text(app.label, Modifier.padding(start = 16.dp), color = Color.White, fontSize = FolioType.BODY.sp,
                fontFamily = FolioFonts.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.padding(start = 64.dp).fillMaxWidth().height(.5.dp).background(Color.White.copy(alpha = .18f)))
    }
}

@Composable
private fun LibraryLetters(sections: Map<String, Int>, spec: LibrarySearchGeometry, span: Dp,
    modifier: Modifier, jump: (Int) -> Unit) {
    if (sections.isEmpty()) return
    val letters = remember(sections) { sections.keys.toList() }
    val slots = minOf(spec.rows, 1 + (span / 11.dp).toInt())
    // Keep separator dots for a busy index even if every heading would fit.
    val dotted = letters.size > slots / 2 + 1
    val count = if (dotted) slots else minOf(slots, letters.size)
    val pitch = minOf(span / (count - 1).coerceAtLeast(1), (spec.lastDy - spec.firstDy) / (spec.rows - 1))
    Box(modifier.height(pitch * (count - 1) + 14.dp).testTag("library-index").pointerInput(sections) {
        awaitPointerEventScope {
            var previous = -1
            while (true) {
                val change = awaitPointerEvent().changes.first()
                if (!change.pressed) { previous = -1; continue }
                change.consume()
                // The first and last glyph centres bound the drag range.
                val fraction = (change.position.y - 7.dp.toPx()) / (size.height - 14.dp.toPx()).coerceAtLeast(1f)
                val i = (fraction.coerceIn(0f, 1f) * letters.lastIndex).roundToInt()
                if (previous != i) { jump(sections.getValue(letters[i])); previous = i }
            }
        }
    }) {
        // Position each centre from the same origin to avoid cumulative pixel rounding.
        repeat(count) { row ->
            val i = (row * letters.lastIndex.toFloat() / (count - 1).coerceAtLeast(1)).roundToInt()
            Box(Modifier.absoluteOffset(y = pitch * row).height(14.dp).fillMaxWidth(),
                contentAlignment = Alignment.Center) {
                if (dotted && row % 2 == 1 && row != count - 1) {
                    Box(Modifier.size(5.dp).background(Color.White, CircleShape).testTag("library-index-dot"))
                } else Text(letters[i], color = Color.White, fontWeight = FontWeight.Bold,
                    fontSize = FolioType.CAPTION.sp, lineHeight = 14.sp, maxLines = 1)
            }
        }
    }
}
