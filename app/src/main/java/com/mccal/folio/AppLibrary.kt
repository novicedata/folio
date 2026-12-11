@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mccal.folio

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInWindow

/** Incremented to focus the All apps search field (e.g. after a middle swipe-down on Home). */
internal val librarySearchFocusRequests = mutableIntStateOf(0)

@Composable
internal fun AppLibrary(
    state: LauncherState, query: String, onQuery: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit, onPin: (String, Boolean) -> Unit, onActions: (AppEntry) -> Unit,
    modifier: Modifier = Modifier, editing: Boolean = false,
    drag: HomeDragState? = null, page: Int? = null,
    onLaunchFrom: (AppEntry, android.graphics.Rect?) -> Unit = { app, _ -> onLaunch(app) },
    onTurnOnWork: (Long) -> Unit = {},
    /** Held by Home so a fold or an unfold, which builds this again for the other layout, keeps the place (LibraryPlace). */
    place: LibraryPlace? = null,
    /** Over a blurred Home instead of on a page: no panel slab — the elements themselves carry the glass. */
    overlay: Boolean = false,
    /** Carrying an app out of an open category folder (CategoryFolder's bridge to Home's drag). */
    onCarryStart: ((AppEntry) -> Unit)? = null, onCarryFinish: (cancelled: Boolean) -> Unit = {},
    homeRootOnScreen: () -> androidx.compose.ui.geometry.Offset = { androidx.compose.ui.geometry.Offset.Zero },
    /** The drag scope the tiles register under (the overlay's LIBRARY_OVERLAY_SCOPE); null elsewhere. */
    dragScope: String? = null,
    /** A fixed category column count, where the layout asks for one (the unfolded overlay's right-hand
     *  column runs two across, however wide the window is); null sizes the columns from the width. */
    columnCount: Int? = null,
    /** Home's own backdrop, sharp: over the overlay the category boxes and the search pill
     *  refract it with the shared glass recipe, over the field blur below. Null keeps their
     *  flat fills (the sheet, previews). */
    backdrop: com.kyant.backdrop.Backdrop? = null,
    /** The overlay's vertical frame — the window's insets plus the room Home's controls take at the
     *  bottom. The body spans the full window, so the list runs edge to edge and only its resting
     *  rows keep this far clear of the top and bottom. Zero outside the overlay. */
    frameTop: androidx.compose.ui.unit.Dp = 0.dp,
    frameBottom: androidx.compose.ui.unit.Dp = 0.dp,
    /** The overlay only: the extra rest between the floating header's foot and the first row, past the
     *  search field's own bottom padding — the Duo leaves about 29 dp there upright and about 35 on the
     *  cover (device sweep, 2026-12-01). Zero outside the overlay. */
    headerGap: androidx.compose.ui.unit.Dp = 0.dp,
    /** The overlay only: the field blur the glass elements lay under their shared recipe, in
     *  pixels, read in the draw phase (27.b.8.6.7). While the library's ground was a recording
     *  it drew this blur into the field the elements sampled; the ground is a frost tint now
     *  and blurs nothing, so the elements lay the blur themselves, at the ground's own old
     *  strength — the radius the entry gives the live blur everywhere else. Null outside the
     *  overlay. */
    backdropBlurRadius: (() -> Float)? = null,
    /** The overlay only: the library body's own recorded layer. The overlay's list records
     *  itself into it as it draws — its rows and category boxes, never the header — so the
     *  header's glass can sample what actually stands behind it (27.b.8.7.1). Null outside
     *  the overlay. */
    bodyBackdrop: com.kyant.backdrop.backdrops.LayerBackdrop? = null,
    /** The overlay only: Home's backdrop with the body's layer laid over it — the field
     *  the header's glass (the search pill, the round clear button) samples, so what
     *  scrolls under the pill bends in its lens as it passes (27.b.8.7.1). The category
     *  boxes keep [backdrop] alone: they stand inside the recording, and a box sampling
     *  this field would be sampling itself. Null outside the overlay. */
    headerBackdrop: com.kyant.backdrop.Backdrop? = null,
    /** The browsing categories struck ahead of time, handed over by a caller that keeps this
     *  library's ground warm (the overlay strikes them at Home's idle, 27.b.8.7.27): they stand
     *  as the category computation's opening value, so the library's first frame already wears
     *  its boxes instead of standing empty until the computation lands. The computation itself
     *  still runs on the same keys and settles the same map, so a stale or missing seed costs
     *  exactly what it cost before — a frame or two of the old behaviour — and never more. */
    categoriesSeed: Map<LibraryCategory, List<AppEntry>>? = null,
    /** The overlay only: the frost plate — Home's field with the field blur already struck
     *  into it once for the whole window (27.b.8.7.28). The category boxes sample this
     *  instead of [backdrop] and lay no field blur of their own; the header's glass keeps
     *  [backdrop] with its blur, sampling the combined field as it always has. Null outside
     *  the overlay, where the boxes keep [backdrop] and their own blur. */
    boxBackdrop: com.kyant.backdrop.Backdrop? = null,
) {
    val ownPlace = remember { LibraryPlace() }
    val kept = place ?: ownPlace
    val appOptionsLabel = stringResource(R.string.app_options)
    val glass = !editing
    val ink = if (glass) Ink else MaterialTheme.colorScheme.onSurface
    // Over the blurred ground the list's words are white, as the Duo's are; on the panel they keep ink.
    val rowInk = if (overlay) Color.White else ink
    val glassRecipe = rememberGlassRecipe()
    // The tint is a composable read, so it is taken here in the body: the draw lambdas below
    // run outside composition and cannot read it there (the pill in IosControls does the same).
    val glassTint = Glass
    val rimHighlight = rememberFolioRimHighlight()
    // The field the header's glass samples: the overlay's combined field (Home under the
    // body's own recording) when the caller hands one over, Home's backdrop alone otherwise.
    val pillBackdrop = if (overlay) headerBackdrop ?: backdrop else null
    val pinned = remember(state.homeSlots, state.leadingSlots) {
        (state.homeSlots.asSequence() + state.leadingSlots.asSequence()).filterNotNull().toSet()
    }
    // Only a work profile gets the Work switch; clones (Dual Messenger) stay in the main list beside their originals.
    val hasWork = state.profiles.any { it.isWork } || state.apps.any { it.kind == ProfileKind.WORK }
    // With Work turned off in Settings the switch goes away and only personal apps are listed.
    val workSwitch = hasWork && state.libraryWork
    var showWork by kept::work
    val context = androidx.compose.ui.platform.LocalContext.current
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusRequest = librarySearchFocusRequests.intValue
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0 && !editing) {
            kotlinx.coroutines.delay(280) // let the page settle first
            runCatching { searchFocus.requestFocus(); keyboard?.show() }
        }
    }
    val listState = rememberLazyListState()
    // Search mode is a place, not a text (27.b.2.4): the pill taking focus swaps the category
    // tiles for the whole A–Z list even before a letter is typed, the way the Duo's library
    // does. It ends from the round ✕ beside the pill, which also clears the text, drops the
    // focus and puts the keyboard away.
    var searchMode by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val exitSearch = { searchMode = false; if (query.isNotEmpty()) onQuery(""); focusManager.clearFocus(); keyboard?.hide() }
    val stripScope = rememberCoroutineScope()
    val selectedProfile = if (showWork) state.profiles.firstOrNull { it.isWork } else state.profiles.firstOrNull { it.isPersonal }
    // The list keeps its place by item, so typing replaced the tiles and left the results scrolled down.
    // A page resize can compose this during measurement; defer the reset to the next layout pass. The same list and words
    // after a fold (this built again) are not a change, so the place is kept.
    val scrollKey = listOf(showWork, selectedProfile?.available, selectedProfile?.quiet, query, searchMode)
    LaunchedEffect(scrollKey) {
        if (kept.scrollKey != scrollKey) listState.requestScrollToItem(0)
        kept.scrollKey = scrollKey
    }
    // Leaving the library, for an app or the Home button, clears the search like iOS does; it used to wait there for the next visit.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val latestQuery by rememberUpdatedState(query)
    val searchModeNow by rememberUpdatedState(searchMode)
    val exitSearchNow by rememberUpdatedState(exitSearch)
    DisposableEffect(lifecycle, editing) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && !editing && (latestQuery.isNotEmpty() || searchModeNow)) exitSearchNow()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    // Hidden apps stay out of the App Library entirely, like iOS; they're listed (after unlocking) in Settings.
    val visibleApps = remember(state.apps, state.loading, query, showWork, workSwitch, hasWork, state.hiddenApps, editing) {
        libraryVisibleApps(state, query, showWork, editing)
    }
    // iOS-style App Library: category tiles while browsing; the A–Z list for search, hidden and editing.
    var openCategory by kept::category
    val browsing = state.libraryCategories && !editing && !searchMode && query.isBlank()
    val cleared by SuggestionsHistory.generation.collectAsStateWithLifecycle()
    val categorized by produceState(categoriesSeed ?: emptyMap(), visibleApps, browsing, cleared) {
        if (!browsing) return@produceState
        value = categorizeLibraryApps(context, visibleApps)
    }
    val groups = remember(visibleApps) {
        visibleApps.groupBy {
            Pinyin.heading(it.label)
        }
    }
    val groupList = remember(groups) { groups.entries.toList() }
    // Where each letter's run starts in the one list, counting the rows the list puts above the
    // groups — the index strip jumps by these.
    val sectionStarts = remember(groupList, showWork, selectedProfile?.available, editing, query) {
        var next = 0
        if (showWork && selectedProfile?.available == false) next++
        if (!editing && query.isBlank()) next++
        groupList.map { (letter, entries) -> val start = next; next += entries.size; letter to start }
    }
    // The tiles and the list trade places with a short fade and rise, near the Duo's measured
    // crossfade (its search opens in .27–.38 s). The first composition keeps the place it
    // opened in; the shift is read while drawing, so the swap never recomposes per frame.
    val switchShift = remember { Animatable(0f) }
    var switchSeen by remember { mutableStateOf(false) }
    LaunchedEffect(browsing) {
        if (!switchSeen) { switchSeen = true; return@LaunchedEffect }
        switchShift.snapTo(1f); switchShift.animateTo(0f, tween(300))
    }
    // The switch layer is only on while the shift is actually moving (27.b.8.11.52): at rest
    // the shift reads 0, so the graphicsLayer is a visual no-op — but it still forces the
    // whole list into a full-screen offscreen layer that is re-rendered on every scroll
    // frame, and the per-frame texture working set keeps the GPU cache from retaining the
    // icons (the library scroll stutter). The derived state only flips at the transition
    // boundaries, so the list never recomposes per frame for this; the shift itself is
    // still read in the draw phase, as before.
    val switchActive by remember { derivedStateOf { switchShift.value != 0f } }
    // Keep where the list is scrolled, and put it back once there is a list to scroll (the category tiles load a moment
    // after the library is built, and a place past the end of an empty list would be lost).
    val listReady = !browsing || categorized.isNotEmpty()
    LaunchedEffect(listReady) {
        if (!listReady) return@LaunchedEffect
        if (kept.index > 0 || kept.offset > 0) listState.scrollToItem(kept.index, kept.offset)
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> kept.index = index; kept.offset = offset }
    }
    // Like iOS, a category opens as an expanded folder over the library instead of replacing it.
    openCategory?.takeIf { browsing }?.let { category ->
        CategoryFolder(stringResource(category.title), categorized[category].orEmpty(), onDismiss = { openCategory = null },
            onLaunch = { app, bounds -> openCategory = null; onLaunchFrom(app, bounds) },
            // The menu opens over the still-open folder: clearing the category here would tear the
            // folder down at the very moment a hold turns into a drag out of it.
            onActions = onActions,
            drag = drag, page = page ?: 0,
            onCarryStart = onCarryStart, onCarryFinish = onCarryFinish, homeRootOnScreen = homeRootOnScreen)
    }
    // As an overlay there is no panel slab and no sheen — the search pill, the category cards and the
    // letter chips keep their own glass fills, as in iOS.
    var libraryWidth by remember { mutableStateOf(360.dp) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // The window's posture, read here as well as in the body below: the category rows'
    // bottom rest is struck per posture (27.b.8.4.7, the re-audit's label zones).
    val appConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
    val wideWindow = appConfiguration.screenWidthDp > appConfiguration.screenHeightDp
    // The category boxes' measures for this window's screen (27.b.8.4.10): the same
    // posture read the body's pill strike makes — the wide layout is landscape, the
    // cover is the narrow tall window, the rest is the upright inner screen.
    val boxSpec = libraryBoxSpec(when {
        wideWindow -> LayoutScreen.INNER
        appConfiguration.screenWidthDp < 550 -> LayoutScreen.COVER
        else -> LayoutScreen.INNER_UPRIGHT
    })
    // The header (title, profile switch, search field), shared by the two layouts in body below.
    val header: @Composable () -> Unit = {
            // iOS App Library has no title bar, just its search field; choosing Home apps keeps a title and count.
            if (editing) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.choose_home_apps_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(pluralStringResource(R.plurals.pinned, pinned.size, pinned.size), color = ink, fontSize = FolioType.GROUP_LABEL.sp)
            }
            if (workSwitch) Row(Modifier.fillMaxWidth().padding(top = FolioSpace.COMPACT.dp), horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
                IosChip(selected = !showWork, onClick = { showWork = false }, label = { Text(stringResource(R.string.personal)) })
                IosChip(selected = showWork, onClick = { showWork = true }, label = { Text(stringResource(R.string.work)) })
            }
            if (editing) IosSearchField(query, onQuery, stringResource(R.string.search_apps), Modifier.padding(vertical = FolioSpace.MEDIUM.dp),
                fieldModifier = Modifier.testTag("pin-search"), ink = ink)
            else Row(Modifier.then(if (overlay) Modifier.width(boxSpec.pillWidth) else Modifier), verticalAlignment = Alignment.CenterVertically) {
                IosSearchField(query, onQuery, stringResource(R.string.app_library), Modifier.weight(1f).padding(vertical = FolioSpace.MEDIUM.dp),
                    backdrop = pillBackdrop,
                    backdropBlurRadius = if (overlay) backdropBlurRadius else null,
                    capsuleMinHeight = LIBRARY_PILL_HEIGHT_DP.dp,
                    fieldModifier = Modifier.focusRequester(searchFocus).onFocusChanged { if (it.isFocused) searchMode = true }.testTag("library-search"),
                    ink = if (overlay) Color.White else ink, onSearch = {
                        if (query.isNotBlank()) openEnterSearch(context, state, query)
                    })
                // The Duo's way out of search: a round ✕ beside the pill, there while search
                // mode lasts and gone with it.
                AnimatedVisibility(visible = searchMode, enter = fadeIn(tween(220)) + expandHorizontally(tween(220)),
                    exit = fadeOut(tween(180)) + shrinkHorizontally(tween(180))) {
                    // The pill's own liquid glass (27.b.8.3.3), drawn on the same backdrop with
                    // the same recipe; the flat wash stays for the sheet, which has no backdrop.
                    // The ✕ capsule's own measures, struck by the slot sweep (27.b.8.7.46): 49.5 dp
                    // across (the three postures' mean) on a 10.7 dp rest from the pill — its own
                    // literals, not the shared space scale, so the pill's struck width less this
                    // rest and the capsule lands on the Duo's searching pill in every posture.
                    Box(Modifier.padding(start = 10.7.dp).size(49.5.dp)
                        .then(if (overlay && pillBackdrop != null && com.kyant.backdrop.isRenderEffectSupported())
                            Modifier.drawBackdrop(pillBackdrop, shape = { androidx.compose.foundation.shape.CircleShape },
                                effects = { backdropBlurRadius?.let { fieldBlur -> val radius = fieldBlur(); if (radius > .5f) blur(radius) }
                                    folioGlassEffects(glassRecipe.blurDp, glassRecipe.bandDp, glassRecipe.strengthDp) },
                                highlight = { rimHighlight },
                                shadow = null,
                                onDrawSurface = { drawRect(glassTint.copy(alpha = glassRecipe.tintAlpha ?: GlassLab.BAKED_TINT_ALPHA), blendMode = androidx.compose.ui.graphics.BlendMode.Luminosity) })
                                .folioGlassTrim(androidx.compose.foundation.shape.CircleShape)
                            else Modifier.background((if (overlay) Color.White else ink).copy(alpha = .22f), androidx.compose.foundation.shape.CircleShape))
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .clickable { exitSearch() }.testTag("library-search-exit"),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cancel), tint = if (overlay) Color.White else ink, modifier = Modifier.size(20.dp))
                    }
                }
            }
    }
    // The scrolling list's content, shared by the two layouts in body below.
    val listContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
                if (showWork && selectedProfile?.available == false) item("work-paused") {
                    Column(Modifier.fillMaxWidth().padding(vertical = FolioSpace.XL.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (selectedProfile.quiet) stringResource(R.string.work_apps_are_paused) else stringResource(R.string.work_profile_is_unavailable), color = rowInk)
                        if (selectedProfile.quiet) FolioButton(stringResource(R.string.turn_on_work_apps), { onTurnOnWork(selectedProfile.userSerial) },
                            Modifier.padding(top = FolioSpace.COMPACT.dp), tag = "turn-on-work")
                    }
                }
                if (!editing && query.isBlank()) item("downloading") { DownloadingApps(rowInk) }
                if (browsing && categorized.isNotEmpty()) {
                    // Tiles stay iPhone-sized: more columns on the wide inner screen instead of giant tiles.
                    // The overlay's body is already Duo-measured by its caller, so it always runs two
                    // across like the Duo; the width rule remains for the sheet and other page hosts.
                    val columns = columnCount ?: if (overlay) 2 else libraryColumns(libraryWidth.value)
                    items(categorized.entries.toList().chunked(columns), key = { row -> "cat-" + row.first().key.name }) { row ->
                        // The rest under a row of boxes is the lower half of the label
                        // zone (27.b.8.4.10): the card's own label now stands high in
                        // the zone at the Duo's ink distance, and this rest — the box
                        // spec's, per posture — keeps the whole zone at the Duo's
                        // about 40 dp, where the flat 8/18 dp split used to leave it
                        // at 40 on the cover and upright and 50 in the wide layout.
                        Row(Modifier.fillMaxWidth().padding(bottom = boxSpec.labelZoneBottom), horizontalArrangement = Arrangement.spacedBy(boxSpec.rowGap)) {
                            row.forEach { (cat, apps) ->
                                CategoryCard(stringResource(cat.title), apps, Modifier.weight(1f), labelColor = if (overlay) Color.White else ink, drag = drag, page = page, scope = dragScope, backdrop = if (overlay) backdrop else null, backdropBlurRadius = if (overlay) backdropBlurRadius else null, boxBackdrop = if (overlay) boxBackdrop else null, spec = boxSpec, onLaunch = onLaunchFrom) { openCategory = cat }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else if (groups.isEmpty()) item { Text(if (state.loading) stringResource(R.string.loading_apps) else stringResource(R.string.no_apps_found), Modifier.padding(vertical = FolioSpace.XL.dp), color = rowInk) }
                // While the tiles are still being worked out, show nothing rather than the whole A to Z list for a moment.
                // No letter headings (27.b.8.3.3): the Duo's list runs in one unbroken order and
                // the index strip is the guide, so the groups flow straight into each other.
                if (!browsing) groups.forEach { (_, entries) ->
                    items(entries, key = { it.id }) { app ->
                        val isPinned = app.id in pinned
                        val launchBounds = remember { android.graphics.Rect() }
                        val iconPlace = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
                        val dragModifier = if (drag != null) Modifier.dropRegion(drag, DropTarget.Library(app.id), app.id, page, scope = dragScope) else Modifier
                        val click = {
                            if (editing) onPin(app.id, !isPinned)
                            else {
                                // Measured when the icon is tapped, not on every frame it moves while scrolling.
                                iconPlace[0]?.takeIf { it.isAttached }?.let { launchBounds.set(it.boundsInWindow().toAndroidBounds()) }
                                onLaunchFrom(app, launchBounds)
                            }
                        }
                        Column {
                        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).then(dragModifier).clip(RoundedCornerShape(FolioRadius.CARD.dp)).testTag("library-app-${app.id}")
                            .then(if (drag == null) Modifier.combinedClickable(onClick = click, onLongClick = { onActions(app) })
                                else Modifier.clickable(onClick = click).semantics { onLongClick(appOptionsLabel) { onActions(app); true } })
                            .padding(vertical = FolioSpace.SNUG.dp), verticalAlignment = Alignment.CenterVertically) {
                            // No badge stands inside the library (27.b.8.7.81, the owner's word):
                            // neither the number nor the dot, in this list or in the search
                            // results that run through the same rows. Home, the dock and the
                            // folders keep theirs; the library's boundary is where they stop.
                            AppIcon(app, null, Modifier.size(48.5.dp)
                                .onGloballyPositioned { iconPlace[0] = it }.clip(TileIconShape), badge = false)
                            // The label's start is the icon and its rest, struck by the slot sweep
                            // (27.b.8.7.46): 48.5 + 16.5. The new-app dot that used to stand in
                            // this row and push the label over is gone from the list (27.b.8.7.46);
                            // Home's tiles keep theirs.
                            Row(Modifier.weight(1f).padding(start = 16.5.dp), verticalAlignment = Alignment.CenterVertically) {
                                // A clone sits right beside its original with the same name; the line under it tells them apart.
                                // Not while Screenshot Mode swaps it: the profile's name would give the swap away.
                                Column {
                                    Text(app.label, maxLines = 2, fontSize = FolioType.COMPACT.sp, color = rowInk)
                                    if (app.kind == ProfileKind.CLONE && app.iconFrom == null) Text(profileName(app), color = rowInk.copy(alpha = .6f),
                                        fontSize = FolioType.FOOTNOTE.sp, maxLines = 1, modifier = Modifier.testTag("library-profile-${app.id}"))
                                }
                            }
                            if (editing) IconButton(onClick = { onPin(app.id, !isPinned) }, Modifier.testTag("pin-${app.id}")) {
                                // iOS selection: filled blue check when on Home, empty ring when not.
                                Icon(if (isPinned) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    if (isPinned) stringResource(R.string.remove_from_home_3, app.label) else stringResource(R.string.pin_to_home, app.label),
                                    tint = if (isPinned) LocalAccent.current.ink else ink.copy(alpha = .35f),
                                    modifier = Modifier.size(24.dp))
                            }
                        }
                        // The Duo's hairline between rows (27.b.8.4.3), struck from the
                        // label's start — the icon and its gap — to the row's end.
                        Box(Modifier.fillMaxWidth().padding(start = 65.dp).height(0.5.dp)
                            .background(rowInk.copy(alpha = if (overlay) .25f else .15f)))
                        }
                    }
                }
    }
    // The body either way; only its ground and its layout change. On a page (or in the pins sheet) it
    // stands on the glass panel slab and the list stacks under the header in a column; as an overlay the
    // blurred Home behind it is the ground, the list runs the body's full height with no edge fade, and
    // the header floats over it — content scrolls under the search pill to the body's edges, the way the
    // Duo's library does. As an overlay the caller's chain already wears the edge margins; a second
    // helping in here shrank every tile below the Duo's measure (the search pill narrows with it).
    // The strip keeps a lane of its own at the list's edge (27.b.8.3.3): the list's content
    // stops short of it, so the letters never lie over a row.
    val stripShown = !browsing && sectionStarts.size > 1
    val body: @Composable (Modifier) -> Unit = { root ->
        if (overlay) {
            var headerHeight by remember { mutableStateOf(140.dp) }
            var bodyRect by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
            // On the cover and the wide layouts the strip starts below the status ring, as the
            // Duo's does (27.b.8.3.3, reworked in 27.b.8.4.2). The clearance is read from the
            // rail's own published window position (RailWindowPosition) — never passed down
            // through the launcher's composition — so when the ring is resized or moved in a
            // later pass the strip follows it on its own. The posture is read from the window
            // itself: the wide layout is landscape, the cover is the narrow tall window.
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            val widePosture = configuration.screenWidthDp > configuration.screenHeightDp
            val coverPosture = !widePosture && configuration.screenWidthDp < 550
            val railPosture = widePosture || coverPosture
            // The pill's place is the Duo's own, posture by posture, struck the way the
            // Duo's screen lays over this one centred — the re-audit's rule (27.b.8.4.7):
            // what an element's distance from the screen's centre is on the Duo, it is
            // here, and the leftover screen stays background. The earlier strikes held
            // the pill's top distance equal instead, which on the cover — whose window
            // stands 73 dp taller than the Duo's screen — left the pill a half-height
            // difference (about 36 dp) too high by the centre measure, the offset the
            // overlay photographs showed. The caller's frameTop lands near the place
            // but not on it, so the difference is corrected here where the header is
            // placed; the measured header height carries the list and the strip with
            // it. Against 8.4.6 the centre corrections are: cover +36.1 (browsing
            // −36.9, search −35.3), wide +16.8 (−17.0/−16.6), portrait −9.5 (+9.7/+9.4).
            val pillShift = when {
                widePosture -> 13.dp
                coverPosture -> 31.1.dp
                else -> (-6.3).dp
            }
            // The first row of boxes does not follow the pill by the same amount in
            // every posture: the Duo leaves a longer rest under its pill upright
            // (its first box stands about 85 dp below the pill's foot, against about
            // 28 here before this strike), and a touch less on the cover. The list's
            // top rest takes the difference, so the boxes meet their centre measure
            // as the pill meets its own (27.b.8.4.7).
            val listTopExtra = when {
                widePosture -> 0.dp
                coverPosture -> (-3.8).dp
                else -> 52.dp
            }
            // While the search is focused the rail rises, as the Duo's ring does; the rail
            // reads this signal itself, and the strip follows its published position
            // (27.b.8.4.3). The signal stands on the rail postures alone (27.b.8.7.66):
            // upright there is no rail to rise, and the stack over the bottom bar stands
            // still while the search stands, exactly as it stands on Home.
            LaunchedEffect(searchMode, railPosture) { LibrarySearchSignal.active = searchMode && railPosture }
            DisposableEffect(Unit) { onDispose { LibrarySearchSignal.active = false; RailWindowPosition.stripTopPx = 0f } }
            // While the search stands, the strip hangs from the header alone, never chasing
            // the rail's foot (27.b.8.7.66): its top is then a fixed mark in the window, the
            // one the rising stack caps itself against. Browsing keeps the struck seat
            // under the ring, as it was.
            val stripTop = if (railPosture && !state.leftHanded && !searchMode && RailWindowPosition.bottomPx > 0f)
                maxOf(headerHeight + headerGap, with(density) { RailWindowPosition.bottomPx.toDp() } - with(density) { bodyRect.top.toDp() } + 8.dp)
            else headerHeight + headerGap
            // The strip's top in the window's own frame, published for the rail: while the
            // search stands, the rising stack caps itself a breath above this mark
            // (27.b.8.7.66). Struck from the strip's own seat — its top padding in the body,
            // the 6 dp the strip's placement adds under stripTop.
            LaunchedEffect(bodyRect, stripTop) {
                RailWindowPosition.stripTopPx =
                    if (bodyRect != androidx.compose.ui.geometry.Rect.Zero)
                        bodyRect.top + with(density) { (stripTop + 6.dp).toPx() } else 0f
            }
            // On the rail postures the strip hangs in the rail's own column, centred under
            // the ring, not at the list's edge (27.b.8.4.3): the shift is the distance from
            // where the strip would sit at the body's right edge to the ring's centre. The
            // shift runs either way (27.b.8.7.66): it was held at zero or more, which left
            // the strip off the ring's centre whenever that centre stood inside its seat.
            val stripShiftPx = if (railPosture && RailWindowPosition.centerPx > 0f && bodyRect != androidx.compose.ui.geometry.Rect.Zero)
                (RailWindowPosition.centerPx - (bodyRect.right - with(density) { 15.dp.toPx() }))
            // Upright there is no rail column to hang in; the Duo's strip stands
            // 24.5 dp nearer the window's edge than this body's right edge puts it
            // (the re-audit's centre measure, 27.b.8.4.7), so it shifts out by that.
            else if (!railPosture) with(density) { 24.5.dp.toPx() }
            else 0f
            // The strip settles between the ring and the keyboard (27.b.8.4.5): its bottom
            // clears whichever is higher, the caller's frame bottom or the keyboard's top.
            // The strip's own measured height shrinks with it, so the dot thinning is struck
            // from the span actually visible — the portrait strip thins too, now.
            val imeBottomDp = with(density) { androidx.compose.foundation.layout.WindowInsets.ime.getBottom(this).toDp() }
            val stripBottom = maxOf(frameBottom + 12.dp, imeBottomDp + 12.dp)
            Box(root.onGloballyPositioned { bodyRect = androidx.compose.ui.geometry.Rect(it.positionInWindow(), androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
                // The boxes' shared glass (27.b.8.11.58): one lens over the whole body,
                // sampling the frost plate the boxes already shared, struck once for the
                // list instead of once per box on every frame of a scroll. The boxes stand
                // transparent over it (LibraryCategories), keeping their rim and trim; the
                // body's shape is a zero-radius corner shape because the lens reads a shape
                // by type alone and throws on a plain rectangle. The gate is the lab's
                // box-glass switch: off, the body wears no lens and the boxes fall back to
                // their flat card, exactly as they did. The lens itself rides the lab's
                // refraction switch (27.b.8.11.60): off, the body draws the plate with no
                // bend — the boxes stand transparent over it, rim, trim and tint kept —
                // and only the refraction goes.
                .then(if (GlassLab.libraryBoxGlass && boxBackdrop != null && com.kyant.backdrop.isRenderEffectSupported()) Modifier.drawBackdrop(boxBackdrop, shape = { RoundedCornerShape(0.dp) },
                    effects = { if (GlassLab.libraryBoxRefraction) folioGlassLens(glassRecipe.bandDp, glassRecipe.strengthDp, exponent = LIBRARY_BOX_EXPONENT) },
                    highlight = null, shadow = null,
                    onDrawSurface = { drawRect(glassTint.copy(alpha = glassRecipe.tintAlpha ?: GlassLab.BAKED_TINT_ALPHA), blendMode = androidx.compose.ui.graphics.BlendMode.Luminosity) })
                else Modifier)) {
                LazyColumn(Modifier.fillMaxSize().then(if (switchActive) Modifier.graphicsLayer { alpha = 1f - .35f * switchShift.value; translationY = 14.dp.toPx() * switchShift.value } else Modifier).onSizeChanged { libraryWidth = with(density) { it.width.toDp() } }.testTag("all-apps-list")
                    // The body records itself for the header's glass (27.b.8.7.1): the layer
                    // stands last in the chain, past the crossfade's own layer, the way the
                    // pager's backdrop records the pager — so the recording is the body as
                    // it is seen, shift and fade included. The recording stands on the column
                    // itself, at its full height: a wrapper that reported a shorter height
                    // (27.b.8.7.27's band) cut the hit path of every tile below the band —
                    // hit testing accumulates in-bounds down the layout path — and holds
                    // there stopped reaching the root's drag arbiter at all.
                    .then(if (bodyBackdrop != null) Modifier.layerBackdrop(bodyBackdrop) else Modifier), state = listState,
                    // A picked-up library tile stops its column for the carry (27.b.8.7.35):
                    // the drag state carries the flag — struck at the pick-up, cleared as the
                    // session ends — and the column, this one and the sheet's below, stands
                    // still for the carry's length. A hold's wait never locks it, so a scroll
                    // begun on the column answers the finger at once.
                    userScrollEnabled = drag == null || !drag.libraryScrollLock,
                    contentPadding = PaddingValues(top = headerHeight + headerGap + listTopExtra, bottom = frameBottom + 12.dp, end = if (stripShown) 30.dp else 0.dp), content = listContent)
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .onSizeChanged { headerHeight = with(density) { it.height.toDp() } }) {
                    Column(Modifier.padding(top = frameTop + 18.dp + pillShift)) { header() }
                }
                if (stripShown) LibraryIndexStrip(sectionStarts, Color.White, listState, stripScope,
                    Modifier.align(Alignment.CenterEnd).offset { androidx.compose.ui.unit.IntOffset(stripShiftPx.roundToInt(), 0) }.fillMaxHeight()
                        .padding(top = stripTop + 6.dp, bottom = stripBottom, end = 2.dp).testTag("library-index"))
            }
        } else Column(root.then(if (glass) Modifier.background(Brush.verticalGradient(
            listOf(Color.White.copy(alpha = .09f), Color.Transparent))) else Modifier)
            .padding(horizontal = FolioSpace.LARGE.dp).padding(top = 18.dp)) {
            header()
            Box(Modifier.weight(1f)) {
                LazyColumn(Modifier.fillMaxSize().edgeFade(listState).then(if (switchActive) Modifier.graphicsLayer { alpha = 1f - .35f * switchShift.value; translationY = 14.dp.toPx() * switchShift.value } else Modifier).onSizeChanged { libraryWidth = with(density) { it.width.toDp() } }.testTag("all-apps-list"), state = listState,
                    userScrollEnabled = drag == null || !drag.libraryScrollLock,
                    contentPadding = PaddingValues(bottom = 12.dp, end = if (stripShown) 30.dp else 0.dp), content = listContent)
                if (stripShown) LibraryIndexStrip(sectionStarts, ink, listState, stripScope,
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(top = 6.dp, bottom = 6.dp, end = 2.dp).testTag("library-index"))
            }
        }
    }
    if (overlay) body(modifier)
    else Surface(modifier, shape = RoundedCornerShape(FolioRadius.PANEL.dp),
        color = if (glass) Glass.copy(alpha = .48f) else MaterialTheme.colorScheme.surface,
        contentColor = ink,
        border = if (glass) BorderStroke(1.dp, Color.White.copy(alpha = .38f)) else null) { body(Modifier) }
}

/**
 * The apps the library lists, struck the one way every reader strikes them: at a start Home's
 * apps come first and the library waits for all of them rather than show a part as everything;
 * a renamed app answers to both names, the same as in Spotlight; the work switch, when the
 * device carries one, parts the two profiles; hidden apps stay out. The overlay's idle seed
 * of the categories reads this same strike, so the seed and the library can never part.
 */
internal fun libraryVisibleApps(state: LauncherState, query: String, showWork: Boolean,
    editing: Boolean): List<AppEntry> {
    val hasWork = state.profiles.any { it.isWork } || state.apps.any { it.kind == ProfileKind.WORK }
    val workSwitch = hasWork && state.libraryWork
    val text = query.trim()
    return (if (state.loading) emptyList() else state.apps).filter {
        (if (workSwitch) (it.kind == ProfileKind.WORK) == showWork else !(hasWork && it.kind == ProfileKind.WORK)) &&
            appMatches(it, text) && (editing || it.id !in state.hiddenApps) }
}

/**
 * The browsing categories struck off a visible list: the recents stand first as their own
 * category, the rest group by their store category, largest first with the leavings last, each
 * group in name order. Struck on IO, the way the library has always struck it — the overlay
 * strikes it at Home's idle and hands the map over as the seed (27.b.8.7.27), and the strike
 * itself is unchanged, so the seeded library and the struck one wear the same boxes.
 */
internal suspend fun categorizeLibraryApps(context: android.content.Context,
    visibleApps: List<AppEntry>): Map<LibraryCategory, List<AppEntry>> =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val pm = context.packageManager
        val byId = visibleApps.associateBy { it.id }
        val suggestions = RecentApps.load(context).mapNotNull(byId::get).take(8)
        val collator = java.text.Collator.getInstance()
        val grouped = visibleApps.groupBy { LibraryCategory.of(pm, (it.iconFrom ?: it).component.packageName) }
            .mapValues { (_, apps) -> apps.sortedWith(compareBy(collator) { it.label }) }
        buildMap {
            if (suggestions.isNotEmpty()) put(LibraryCategory.SUGGESTIONS, suggestions)
            grouped.entries.sortedWith(compareBy({ it.key == LibraryCategory.OTHER }, { -it.value.size })).forEach { put(it.key, it.value) }
        }
    }

/**
 * The index strip down the list's right edge (27.b.2.4): the letters the list actually has, in
 * its own order — Korean initial sounds first, then A–Z, then #. A touch or a scrub moves the
 * list to that letter's run; the strip itself never scrolls.
 */
@Composable
private fun LibraryIndexStrip(sections: List<Pair<String, Int>>, ink: Color,
    listState: androidx.compose.foundation.lazy.LazyListState, scope: kotlinx.coroutines.CoroutineScope,
    modifier: Modifier = Modifier) {
    var picked by remember { mutableIntStateOf(-1) }
    var stripHeightPx by remember { mutableIntStateOf(0) }
    val stripDensity = androidx.compose.ui.platform.LocalDensity.current
    // The cells the strip actually shows. The Duo's strip holds its cell pitch —
    // 12.6 dp, counted off its own strip — the whole height of the strip, however
    // long that is: a letter stands at its section's place along the strip and a
    // dot fills every cell between letters (27.b.8.4.7, the re-audit's finding:
    // the old rule spent 12.6 dp only as the thinning threshold, so a long strip
    // — the upright one runs about 500 dp — showed every letter at whatever
    // wider pitch the height divided into, with no dots at all). Only when the
    // sections outnumber the cells the pitch allows do the letters thin out
    // evenly, a dot standing for each run of skipped ones (27.b.8.4.3). A cell
    // carries the section position it scrubs to — a letter its own, a dot the
    // place its cell falls in.
    val cells: List<Pair<String?, Float>> = remember(sections, stripHeightPx) {
        val maxCells = if (stripHeightPx > 0) (stripHeightPx / with(stripDensity) { 12.6.dp.toPx() }).toInt().coerceAtLeast(1) else sections.size
        when {
            sections.size <= 1 -> sections.mapIndexed { i, (letter, _) -> letter to i.toFloat() }
            maxCells >= sections.size -> {
                val out = MutableList<Pair<String?, Float>>(maxCells) { null to 0f }
                sections.forEachIndexed { i, (letter, _) ->
                    val at = (i.toFloat() * (maxCells - 1) / (sections.size - 1)).roundToInt().coerceIn(0, maxCells - 1)
                    out[at] = letter to i.toFloat()
                }
                out.indices.forEach { c ->
                    if (out[c].first == null) out[c] = null to c.toFloat() * (sections.size - 1) / (maxCells - 1).coerceAtLeast(1)
                }
                out
            }
            else -> {
                val letters = ((maxCells + 1) / 2).coerceAtLeast(2)
                val shown = (0 until letters).map { i -> (i * (sections.size - 1).toFloat() / (letters - 1)).roundToInt() }.distinct()
                val out = mutableListOf<Pair<String?, Float>>()
                shown.forEachIndexed { k, idx ->
                    if (k > 0 && idx - shown[k - 1] > 1) out.add(null to (shown[k - 1] + idx) / 2f)
                    out.add(sections[idx].first to idx.toFloat())
                }
                out
            }
        }
    }
    Column(modifier.width(26.dp).onSizeChanged { stripHeightPx = it.height }.pointerInput(cells) {
        awaitEachGesture {
            fun pick(y: Float) {
                if (cells.isEmpty()) return
                val ci = (y / size.height * cells.size).toInt().coerceIn(0, cells.lastIndex)
                val i = cells[ci].second.roundToInt().coerceIn(0, sections.lastIndex)
                if (i != picked) { picked = i; scope.launch { listState.scrollToItem(sections[i].second) } }
            }
            // The strip eats its touches whole (27.b.8.3.3): a scrub that reached the rows
            // beneath could press one and start a carry out of the library.
            val down = awaitFirstDown()
            down.consume()
            pick(down.position.y)
            do {
                val event = awaitPointerEvent()
                event.changes.forEach { it.consume() }
                event.changes.firstOrNull { it.id == down.id }?.let { pick(it.position.y) }
            } while (event.changes.any { it.pressed })
            picked = -1
        }
    }) {
        cells.forEach { (letter, _) ->
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (letter != null) Text(letter, color = ink.copy(alpha = .75f), fontSize = 13.sp, fontWeight = FontWeight.Normal,
                    // A dot is a box, so it sits on its cell's centre exactly; a letter is
                    // ink inside a line box, and the font's own padding pushed that ink
                    // about 4.5 dp below the centre — the letter-to-dot rhythm crushed to
                    // 8.0/17.7 against the Duo's even 12.6, near enough to read as the
                    // letters and dots overlapping (the device check of 27.b.8.4.8). The
                    // letter's line is struck at its own height with the font padding
                    // trimmed away and the line centred — the badge count's own recipe
                    // (LiveIcons) — so its ink lands on the cell's centre like the dot's.
                    // 13 sp, not 16: at 16 the Hangul ink stood about 6.1–6.5 dp against
                    // the Duo's 4.7–5.6 pt (the Latin already matched, and stands a touch
                    // small at 13 — the strip is mostly initial sounds, so the Hangul
                    // rules), and the letters stood semibold where the Duo's are regular.
                    // One miss the trim cannot reach: even trimmed and centred, the ink
                    // still stood about 3.1 dp low at 16 sp, because the device font sets
                    // its Hangul ink low in its own ascent–descent span — a proportion of
                    // the size, not a fixed distance — so the letter is lifted by the
                    // proportional share, 2.5 sp at 13, on the letter alone: the cell,
                    // the dot and the touch are untouched (27.b.8.4.11, the device check
                    // of 27.b.8.4.10).
                    // The lift is struck on the Hangul ink, though, and a Latin capital
                    // rides higher in the same span — its cap height stands about 1.5 dp
                    // above where the Hangul block stands — so at the Hangul lift the
                    // Latin letters overshot their cells' centres by that much and the
                    // letter-to-dot rhythm zigzagged through the A–Z run (3.1–3.6 against
                    // 6.3–6.8) in every posture while the Hangul run stood even. Latin
                    // letters and the # take 1.5 dp less lift; the Hangul initials keep
                    // the full share (27.b.8.4.12, the device check of 27.b.8.4.11).
                    modifier = Modifier.offset {
                        val hangul = letter.firstOrNull()?.let { it in 'ㄱ'..'ㅎ' } == true
                        val lift = 2.5.sp.roundToPx() - if (hangul) 0 else 1.5.dp.roundToPx()
                        androidx.compose.ui.unit.IntOffset(0, -lift)
                    },
                    style = androidx.compose.ui.text.TextStyle(fontFamily = FolioFonts.Text, lineHeight = 13.sp,
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                            androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                            androidx.compose.ui.text.style.LineHeightStyle.Trim.Both)))
                else Box(Modifier.size(7.dp).background(ink.copy(alpha = .55f), androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}

/** The profile an app is from, as people read it: a clone says Dual, the rest keep the name their profile was given. */
@Composable
internal fun profileName(app: AppEntry): String =
    if (app.kind == ProfileKind.CLONE) stringResource(R.string.profile_dual) else app.profileLabel
