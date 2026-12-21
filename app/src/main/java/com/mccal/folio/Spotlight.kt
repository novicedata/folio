@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mccal.folio

import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported

/** Spotlight sections that can be turned off in settings. */
internal enum class SpotlightSection(@androidx.annotation.StringRes val title: Int) { SUGGESTIONS(R.string.suggestions), CONTACTS(R.string.contacts), SETTINGS(R.string.phone_settings), CALCULATOR(R.string.calculator), WEB(R.string.search_the_web_ask_ai) }

/** How many of Folio's own settings Spotlight lists; the rest are counted, not listed. */
private const val FOLIO_SETTING_ROWS = 3

// Duo reaches the column in ~230 ms, expands another 2% and settles by
// ~450 ms. A .002 threshold leaves about a pixel at the end of the clip.
internal fun spotlightOpenSpring() = MotionSpeed.spring(.77f, 280f, visibilityThreshold = .002f)

// Duo 0.60 / 0.65 / 0.70 s: the pill's foot is at y ≈ 47 / 121 / 158
// on its way to 176. The panel's head follows it about 17 px below. Scale
// away from those two edges and give them exactly the same displacement.
// Keep the spring's small overshoot so both surfaces also return together.
internal fun spotlightOffsetY(p: Float, travel: Float) = -travel * (1f - p) * (1f - .3f * p)
internal fun spotlightPanelScale(p: Float) = 1f - .33f * (1f - p)

// At the same frames the pill spans 212 / 363 / 464 px of its final 544.
// It fills vertically while still attached to the edge, then flattens out.
internal fun spotlightWidthGrowth(p: Float) = p + .42f * kotlin.math.sqrt(p) * (1f - p) * (1f - p)
internal fun spotlightHeightGrowth(p: Float) = p * (3f - 2f * p)

/** Below this much room above the keyboard Spotlight uses its compact chrome so the first result shows whole. */
private val SPOTLIGHT_TIGHT_ABOVE_KEYBOARD = 320.dp

/** Below this the field plus one compact result row no longer fits, so no panel is drawn at all. */
private val SPOTLIGHT_INLINE_HIT_ABOVE_KEYBOARD = 170.dp

/**
 * The results panel's own blur (27.b.8.9.5), where every other Spotlight surface keeps the
 * recipe's: the panel alone takes a Duo-depth frost, struck panel-only at the owner's word.
 * A radius this size costs less than it reads — the platform's blur lowers its own resolution
 * as the radius grows, so the deep frost is a downsampled one in all but name.
 */
private const val SPOTLIGHT_PANEL_BLUR_DP = 20f

/**
 * Below this the field plus one row of suggestion icons no longer fits above the keyboard (the 48 dp field, the gaps around it
 * and a 48 dp row), so the empty Spotlight shows the field alone rather than a card the keyboard cuts in half.
 */
internal const val SPOTLIGHT_STRIP_ABOVE_KEYBOARD_DP = 128f

/** How the suggestions are drawn while nothing is typed. */
internal enum class SuggestionsShape { FULL, STRIP, NONE }

/**
 * The suggestions card needs [SPOTLIGHT_TIGHT_ABOVE_KEYBOARD] of room to show whole (its heading, a card of app cells with labels).
 * A flip's cover screen or a phone on its side leaves far less above a keyboard, where that card was drawn half under the keys
 * (seen at 748x720: the field, the heading and the top of a card). With room for one row it becomes a single row of icons; with
 * less than that, nothing, and the field stands alone.
 */
internal fun suggestionsShape(aboveKeyboardDp: Float): SuggestionsShape = when {
    aboveKeyboardDp >= SPOTLIGHT_TIGHT_ABOVE_KEYBOARD.value -> SuggestionsShape.FULL
    aboveKeyboardDp >= SPOTLIGHT_STRIP_ABOVE_KEYBOARD_DP -> SuggestionsShape.STRIP
    else -> SuggestionsShape.NONE
}

/** Remembers the last apps launched from Folio, for Spotlight suggestions. Stays on the device. */
internal object RecentApps {
    private const val KEY = "recent_apps"
    private const val LAUNCHES = "launch_log"
    private const val MAX_LAUNCHES = 300
    private const val HALF_LIFE_MS = 7 * 24 * 60 * 60 * 1000.0

    fun record(context: Context, id: String) {
        val prefs = context.getSharedPreferences("folio", 0)
        val list = (listOf(id) + (prefs.getString(KEY, "") ?: "").split('\n').filter { it.isNotBlank() && it != id }).take(12)
        val log = (listOf("$id|${System.currentTimeMillis()}") + (prefs.getString(LAUNCHES, "") ?: "").split('\n').filter { it.isNotBlank() }).take(MAX_LAUNCHES)
        prefs.edit().putString(KEY, list.joinToString("\n")).putString(LAUNCHES, log.joinToString("\n")).apply()
    }

    /** Empties the recents list and the launch log (Clear Suggestions History). */
    fun clear(context: Context) {
        context.getSharedPreferences("folio", 0).edit().remove(KEY).remove(LAUNCHES).apply()
    }

    fun load(context: Context): List<String> =
        (context.getSharedPreferences("folio", 0).getString(KEY, "") ?: "").split('\n').filter { it.isNotBlank() }

    /** Frecency per app: each launch counts 1, halving every 7 days (idea credited to QuickLaunch). */
    fun frecency(context: Context, now: Long = System.currentTimeMillis()): Map<String, Double> =
        frecencyOf((context.getSharedPreferences("folio", 0).getString(LAUNCHES, "") ?: "").split('\n'), now)

    internal fun frecencyOf(lines: List<String>, now: Long): Map<String, Double> {
        val scores = HashMap<String, Double>()
        lines.forEach { line ->
            val cut = line.lastIndexOf('|'); if (cut <= 0) return@forEach
            val at = line.substring(cut + 1).toLongOrNull() ?: return@forEach
            val age = (now - at).coerceAtLeast(0)
            scores.merge(line.substring(0, cut), Math.pow(0.5, age / HALF_LIFE_MS), Double::plus)
        }
        return scores
    }
}

/** iOS-style Spotlight over Home: suggestions, apps, contacts, settings, calculator, web and AI. */
@Composable
internal fun SpotlightOverlay(visible: Boolean, progress: () -> Float, state: LauncherState, onClose: () -> Unit,
    onLaunch: (AppEntry) -> Unit, onAddToHome: (AppEntry) -> Unit, onOpenFolioSetting: (CustomizationPage, String?) -> Unit = { _, _ -> }) {
    OverlayBackHandler(visible, onClose)
    // Composed while visible or still animating out; every layer follows the one shared spring,
    // so scrim, content and the blurred Home behind always move together.
    // Composed while visible or animating out. (A pre-warmed hidden copy measured no faster and stole
    // keyboard focus from the visible one, so it was removed.)
    var composed by remember { mutableStateOf(false) }
    if (visible) composed = true
    LaunchedEffect(visible) {
        if (!visible) { snapshotFlow { progress() }.first { it <= .001f }; composed = false }
    }
    if (!composed) return
    // A stopped activity can suspend the closing spring with hit-testable results over Home.
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        composed = false
    }
    // Only the two search surfaces move and fade. Home stays sharp and the
    // transparent dismissal target stays put without a full-screen layer.
    if (visible) Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onClose))
    SpotlightContent(state, active = visible, progress, onClose, onLaunch, onAddToHome, onOpenFolioSetting)
}

@Composable
private fun SpotlightContent(state: LauncherState, active: Boolean, progress: () -> Float,
    onClose: () -> Unit, onLaunch: (AppEntry) -> Unit, onAddToHome: (AppEntry) -> Unit,
    onOpenFolioSetting: (CustomizationPage, String?) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val windowInfo = androidx.compose.ui.platform.LocalWindowInfo.current
    val view = androidx.compose.ui.platform.LocalView.current
    var fieldFocused by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible
    /** Focus the field and raise the keyboard, falling back to the window's IME controller. */
    suspend fun raiseKeyboard() {
        // Android ignores keyboard requests from a window without focus (e.g. right after the side-key
        // picker, a panel or a menu closes), so wait for it first.
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        withFrameNanos { }
        // Up to about 1.5 s: a busy first frame (just after Home starts) can leave the field unattached for a while.
        repeat(20) { attempt ->
            kotlinx.coroutines.delay(if (attempt == 0) 90 else 70)
            runCatching { focus.requestFocus() }
            if (fieldFocused) {
                keyboard?.show()
                kotlinx.coroutines.delay(260)
                if (!WindowInsetsHolderIme.visible(view)) runCatching {
                    context.asActivity()?.window?.let { w ->
                        androidx.core.view.WindowCompat.getInsetsController(w, view).show(androidx.core.view.WindowInsetsCompat.Type.ime())
                    }
                }
                return
            }
        }
    }
    LaunchedEffect(active) {
        // Keyboard only after Spotlight's first frames are on screen and the field is attached
        // (idea credited to QuickLaunch).
        // Keep the selected result on screen through the closing fade.
        if (active) {
            query = ""
            raiseKeyboard()
        } else focusManager.clearFocus(force = true)
    }
    // Coming back to Spotlight (permission prompt, shade, app switch) brings the keyboard back.
    LaunchedEffect(active, windowInfo.isWindowFocused) {
        if (active && windowInfo.isWindowFocused && !imeVisible) {
            kotlinx.coroutines.delay(150)
            // If focus never landed (the window lost focus while Spotlight opened), try again from the start.
            if (fieldFocused) keyboard?.show() else raiseKeyboard()
        }
    }
    // Hiding the keyboard (Back, or the keyboard's own hide button) dismisses Spotlight too, like iOS: the keyboard is
    // Spotlight's input, so once it's gone the search is over. Only while Folio has window focus, so a permission
    // prompt or the notification shade doesn't close it.
    // isImeVisible alone can lag on some keyboards; the keyboard's target height is updated as soon as it starts moving.
    val imeTarget = WindowInsets.imeAnimationTarget.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    val imeState = androidx.compose.runtime.rememberUpdatedState(imeVisible || imeTarget)
    val configState = androidx.compose.runtime.rememberUpdatedState(LocalConfiguration.current.let { Triple(it.orientation, it.screenWidthDp, it.screenHeightDp) })
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var wasUp = false
        snapshotFlow { imeState.value }.collectLatest { up ->
            if (up) { wasUp = true; return@collectLatest }
            if (!wasUp) return@collectLatest
            // The keyboard also drops for a moment when folding, rotating or switching to voice typing; only a
            // keyboard that stays down (and a window that kept focus and size) means the user dismissed it.
            val config = configState.value
            kotlinx.coroutines.delay(450)
            if (!imeState.value && windowInfo.isWindowFocused && configState.value == config) {
                wasUp = false; focusManager.clearFocus(force = true); onClose()
            }
        }
    }
    var frecency by remember { mutableStateOf(emptyMap<String, Double>()) }
    LaunchedEffect(active) { if (active) frecency = withContext(Dispatchers.IO) { RecentApps.frecency(context) } }
    val wide = LocalConfiguration.current.fitsRegularHomeLayout()

    val apps = remember(state.apps, state.hiddenApps) { state.apps.filter { it.id !in state.hiddenApps } }
    // Suggestions for this time of day first, then recent and dock apps to fill the row.
    // On opening, a fresh shared ranking shows at once (reading it never waits); the full one follows from the IO thread.
    val timely by produceState(emptyList<AppEntry>(), apps, active) {
        if (!active) return@produceState
        Suggestions.cachedForNow(context, apps)?.let { value = it }
        value = withContext(Dispatchers.IO) { Suggestions.forNow(context, apps) }
    }
    val recent = remember(apps, frecency, timely) {
        val byId = apps.associateBy { it.id }
        (timely + frecency.entries.sortedByDescending { it.value }.mapNotNull { byId[it.key] } +
            RecentApps.load(context).mapNotNull(byId::get) + state.dock.mapNotNull { it?.let(byId::get) }).distinctBy { it.id }.take(8)
    }
    val q = query.trim()
    fun shows(section: SpotlightSection) = section.name !in state.spotlightHidden
    val appHits = remember(q, apps, frecency) { if (q.isEmpty()) emptyList() else rankApps(apps, q, frecency) }
    // The declared category of every app on the phone, read off the package manager on the IO
    // thread: the related fill below reads it, and nothing else does.
    val appCategories by produceState(emptyMap<String, Int>(), apps) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            apps.map { it.packageName }.distinct().associateWith { pkg ->
                runCatching { pm.getApplicationInfo(pkg, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
            }
        }
    }
    // Name hits first, exactly as ranked — the ranking above is untouched. The related fill
    // (27.b.8.9.5) stands only where that ranking found nothing at all, so a word that names
    // an app never meets it; the panel, the Search key and the room gate all read this one list.
    val hits = remember(appHits, q, apps, appCategories) {
        if (q.isEmpty() || appHits.isNotEmpty()) appHits
        else relatedApps(apps, q) { appCategories[it.packageName] ?: ApplicationInfo.CATEGORY_UNDEFINED }
    }
    val configuration = LocalConfiguration.current
    // The room above the keyboard. A flip's cover screen or a phone on its side leaves little more than the field and half a
    // result, so below this the chrome shrinks (less padding, no Top Hit heading, a smaller icon) and a hit shows whole.
    val aboveKeyboard = configuration.screenHeightDp.dp -
        with(androidx.compose.ui.platform.LocalDensity.current) { WindowInsets.imeAnimationTarget.getBottom(this).toDp() }
    val tight = aboveKeyboard < SPOTLIGHT_TIGHT_ABOVE_KEYBOARD
    // Not even one compact row fits: no panel is drawn for the keyboard to cut in half, and no result
    // rides in the field either (27.b.8.9.1) — the Search key still launches the top hit from there.
    val noPanelRoom = tight && aboveKeyboard < SPOTLIGHT_INLINE_HIT_ABOVE_KEYBOARD && hits.isNotEmpty()
    val shortcuts = remember(context, configuration) { systemSettingShortcuts(context) }
    val settingsLabel = stringResource(R.string.settings)
    val settingsVisible = shows(SpotlightSection.SETTINGS)
    val settingHits = remember(q, shortcuts, settingsLabel, settingsVisible) {
        if (settingsVisible) searchSystemSettings(shortcuts, q, settingsLabel) else emptyList()
    }
    // Folio's own settings and pages, found the way Settings search finds them (the same index and gates), under the same Settings switch as the phone's.
    val folioHits = remember(q, settingsVisible, configuration) { if (settingsVisible && q.isNotEmpty()) folioSettingHits(context, q) else emptyList() }
    val math = remember(q) { evaluateMath(q) }
    var contactsGranted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contactsGranted = it }
    val contacts by produceState(emptyList<ContactHit>(), q, contactsGranted) {
        if (contactsGranted && q.length >= 2) kotlinx.coroutines.delay(150) // debounce typing
        value = if (contactsGranted && q.length >= 2) withContext(Dispatchers.IO) { queryContacts(context, q) } else emptyList()
    }
    val launch = { app: AppEntry -> onClose(); onLaunch(app) }
    val start = { intent: Intent -> onClose(); runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; Unit }
    fun openSetting(setting: SystemSettingShortcut) {
        if (openSystemSetting(context, setting.action)) onClose()
        else android.widget.Toast.makeText(context, R.string.phone_settings_unavailable, android.widget.Toast.LENGTH_SHORT).show()
    }

    // imeAnimationTarget changes once per keyboard show/hide (not every animation frame), so results
    // re-layout a single time instead of on each frame of the keyboard sliding in.
    // Half folded, Spotlight moves off the hinge like iPhone Duo's system panels.
    FoldAvoidingBox(contentAlignment = Alignment.TopCenter) {
    // In the 720 px Duo clip (1.34 s), both surfaces span x ≈ 36..580. On the
    // recorded cover (1.51 px/dp) that leaves 24 dp at the start and the same
    // 92 dp rail clearance. Keep the inner screens' centred 470 dp column.
    val cover = !configuration.fitsRegularHomeLayout()
    val coverStart = 24.dp
    val coverEnd = 92.dp
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val leftInset = if (rtl) coverEnd else coverStart
    val rightInset = if (rtl) coverStart else coverEnd
    val solidGlass = LocalSolidGlass.current
    // The search's own glass (27.b.8.9.2): the capsule and the panel stand in this window, over the
    // ground Home records — the one ground the library stands on, posted by the screen that strikes
    // it for the settled folder panels — so both sample it directly here and no split is needed.
    // Solid glass (Reduce Transparency) and a runtime without render effects keep the flat fills.
    val glassRecipe = rememberGlassRecipe()
    val rimHighlight = rememberFolioRimHighlight()
    val glassGround = if (solidGlass) null else PanelGlass.backdrop(context.asActivity(), PanelGlass.Kind.HOME)
    val glassOk = glassGround != null && isRenderEffectSupported()
    // The capsule's head room. On the cover screen alone the capsule's struck 24 put its top under
    // the camera's punch hole and the hole ate it (the owner's device, 27.b.8.9.1), so there the
    // capsule drops below the cutout itself — the lowest bounding rect that reaches into the
    // column's span, read off the window, plus 8 — and keeps its 24 where no cutout reaches in.
    // The inner screens keep their 14 untouched: their cameras stand clear of the column.
    val pillTop = if (cover) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val cutoutFloor = remember(view, configuration, rtl) {
            val rects = runCatching { androidx.core.view.ViewCompat.getRootWindowInsets(view)?.displayCutout?.boundingRects }
                .getOrNull().orEmpty()
            with(density) {
                val columnStart = leftInset.roundToPx()
                val columnEnd = configuration.screenWidthDp.dp.roundToPx() - rightInset.roundToPx()
                rects.filter { it.right > columnStart && it.left < columnEnd }.maxOfOrNull { it.bottom }?.toDp() ?: 0.dp
            }
        }
        maxOf(24.dp, cutoutFloor + 8.dp)
    } else 14.dp
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.imeAnimationTarget),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).testTag("spotlight")
            .then(if (cover) Modifier.fillMaxWidth().padding(start = coverStart, end = coverEnd) else Modifier.width(470.dp))
            .padding(top = pillTop)) {
            // The search capsule: the query and its cursor at the left, the microphone's seat at the
            // right while nothing is typed and the clear button there once it is — no result rides
            // in the capsule (27.b.8.9.1); every result stands in the panel below it.
            val fieldScope = rememberCoroutineScope()
            // Duo y ≈ 37..176, then 192..399. Keep the semicircular ends and
            // measure the gap from the pill's foot even below a camera cutout.
            val pillHeight = if (cover) 92.dp else 88.dp
            val panelGap = if (cover) 11.dp else 14.dp
            val pillShape = RoundedCornerShape(50)
            // The capsule's glass (27.b.8.9.2, the owner's read of the Duo): the shared chain over
            // the ground, wearing the tint the Duo's capsule wears — black at its head, thinning
            // as it falls until it stands transparent at its foot (see spotlightPillTint; the
            // white the fall once ended in is gone since 27.b.8.9.4). The words stand at its
            // middle, over the fall's dark half. Where the glass cannot stand, the flat black
            // and its hairline stand as they did.
            val pillSurface = if (glassOk) Modifier.drawBackdrop(glassGround!!, shape = { pillShape },
                    effects = { folioGlassEffects(glassRecipe.blurDp, glassRecipe.bandDp, glassRecipe.strengthDp) },
                    highlight = { rimHighlight }, shadow = null,
                    onDrawSurface = { drawRect(spotlightPillTint()) })
                .folioGlassTrim(pillShape)
            else Modifier.background(Color.Black.copy(alpha = .9f), pillShape).border(FolioGlass.edge, pillShape)
            // The drop starts at screen centre (x ≈ 360) and moves over the
            // column (x ≈ 308) as it stretches. The inner column is centred.
            val startOffset = if (cover) (rightInset - leftInset) / 2 else 0.dp
            val travel = with(androidx.compose.ui.platform.LocalDensity.current) { (pillTop + pillHeight).toPx() }
            val still = LocalReduceMotion.current
            // The rim is one static image inside the capsule (27.b.8.12.7, heat on
            // cover): derivedStateOf flips only once, when the overlay passes .75,
            // so the rim is recorded once with the capsule and removed once — no
            // per-frame opacity work, and the landed capsule has no rim. The rim
            // no longer fades smoothly; it is at a fixed .65 until .75, then gone.
            val showRim by remember(still) { derivedStateOf { !still && progress() < .75f } }
            Box(Modifier.fillMaxWidth().height(pillHeight)
                .graphicsLayer {
                    val p = progress().coerceAtLeast(0f)
                    val fade = OverlayBack.unpreviewed(p)
                    // The dark edge is already visible as the panel begins to fade in.
                    alpha = if (still) fade else (fade * 12f).coerceAtMost(1f)
                    if (still) return@graphicsLayer
                    val growth = spotlightWidthGrowth(p)
                    val dotPx = 24.dp.toPx()
                    val dotScaleX = (dotPx / size.width).coerceAtMost(1f)
                    val dotScaleY = (dotPx / size.height).coerceAtMost(1f)
                    transformOrigin = TransformOrigin(.5f, 1f)
                    translationX = startOffset.toPx() * (1f - growth)
                    translationY = spotlightOffsetY(p, travel)
                    scaleX = dotScaleX + (1f - dotScaleX) * growth
                    scaleY = dotScaleY + (1f - dotScaleY) * spotlightHeightGrowth(p)
                }) {
            Row(Modifier.fillMaxSize().testTag("spotlight-pill").then(pillSurface).clip(pillShape)
                // The whole capsule is the tap target, not just the text line.
                .clickable(remember { MutableInteractionSource() }, null) { fieldScope.launch { raiseKeyboard() } }
                .padding(start = if (cover) 34.dp else FolioSpace.XXL.dp,
                    end = if (cover) 22.dp else FolioSpace.SMALL.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.search), color = Color.White.copy(alpha = .55f), fontSize = 20.sp)
                    BasicTextField(query, { query = it }, Modifier.fillMaxWidth().focusRequester(focus)
                        .onFocusChanged { fieldFocused = it.isFocused }.testTag("spotlight-field"),
                        singleLine = true, textStyle = TextStyle(fontFamily = FolioFonts.Text, color = Color.White, fontSize = 20.sp), cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            when {
                                hits.isNotEmpty() -> launch(hits.first())
                                // The order the results are drawn in: Folio's own settings, then the phone's.
                                folioHits.isNotEmpty() -> folioHits.first().let { hit -> onClose(); onOpenFolioSetting(hit.page, hit.focus) }
                                settingHits.isNotEmpty() -> openSetting(settingHits.first())
                                q.isNotEmpty() -> { onClose(); openEnterSearch(context, state, q) }
                            }
                        }))
                }
                // The capsule holds the words and their clearing alone (27.b.8.9.1, at the owner's
                // word): the first build's run chip and top-hit icon at its right end read on the
                // device as results floating in the search field itself, over the panel's head.
                if (query.isNotEmpty()) Box(Modifier.minimumInteractiveComponentSize().size(44.dp).clip(CircleShape).clickable { query = "" }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Cancel, stringResource(R.string.clear_text), tint = Color.White.copy(alpha = .6f), modifier = Modifier.size(20.dp))
                } else {
                    // The microphone's seat, at the capsule's right end while nothing is typed.
                    Box(Modifier.size(FolioTouch.MIN.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Mic, null, tint = Color.White.copy(alpha = .75f), modifier = Modifier.size(24.dp))
                    }
                }
            }
            // One static stroke inside the capsule image: fixed .65, no per-frame
            // opacity, removed once at .75 by showRim above.
            if (showRim) {
                Spacer(Modifier.matchParentSize()
                    .drawBehind {
                        if (size.minDimension <= 0f) return@drawBehind
                        val stroke = minOf(8.dp.toPx(), size.minDimension / 2f)
                        val inset = stroke / 2f
                        drawRoundRect(
                            color = Color.White.copy(alpha = .65f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius(size.minDimension / 2f - inset),
                            style = Stroke(stroke),
                        )
                    })
            }
            }

            // The one frosted panel under the capsule, as tall as its content and stopping 12 short
            // of the keyboard, Home showing in the gap as it does under the Duo's panel
            // (27.b.8.9.1). Its fill stood in for one pass as the folder panels' frost and sheen;
            // since 27.b.8.9.2 it is the true glass below, over the sharp Home it frosts itself.
            // The cover's upper-right contour fits a 75 px tangent at n = 2.33.
            // The lens, trim, flat fill and clip all use the same outline.
            val panelShape = SuperellipsePanelGlassShape(TILE_ICON_EXPONENT, if (cover) 50.dp else 38.dp)
            val showPanel = if (q.isEmpty()) shows(SpotlightSection.SUGGESTIONS) && recent.isNotEmpty() &&
                suggestionsShape(aboveKeyboard.value) != SuggestionsShape.NONE else !noPanelRoom
            if (showPanel) {
                Spacer(Modifier.height(panelGap))
                // The cap is the room above the keys less the capsule's head, the capsule and the
                // gap under the panel; the sheen rides matchParentSize, because as a filling child
                // it stretched the first build's panel to the keyboard whatever the content — the
                // tall empty sheet the empty search stood on, with Home's grid showing through it.
                val panelMaxHeight = (aboveKeyboard - pillTop - pillHeight - panelGap - 12.dp).coerceAtLeast(0.dp)
                // The panel's glass (27.b.8.9.2): the capsule's own road — the shared chain over
                // the ground, with one even murky grey laid flat over it (see spotlightPanelTint;
                // the fall it wore at first is gone since 27.b.8.9.4) — in place of the folder
                // frost and sheen that stood in for it. The flat fill stands, sheen and all,
                // where the glass cannot. The chain's blur is the panel's own since 27.b.8.9.5
                // (SPOTLIGHT_PANEL_BLUR_DP); its band and strength stay the recipe's.
                val panelSurface = if (glassOk) Modifier.drawBackdrop(glassGround!!, shape = { panelShape },
                        effects = { folioGlassEffects(SPOTLIGHT_PANEL_BLUR_DP, glassRecipe.bandDp, glassRecipe.strengthDp) },
                        highlight = { rimHighlight }, shadow = null,
                        onDrawSurface = { drawRect(spotlightPanelTint()) })
                    .folioGlassTrim(panelShape)
                else Modifier.background(FolderBackdrop.cardBrush(solidGlass), panelShape).border(FolioGlass.edge, panelShape)
                Box(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = panelMaxHeight)
                    .graphicsLayer {
                        val p = progress().coerceAtLeast(0f)
                        val fade = OverlayBack.unpreviewed(p)
                        alpha = if (still) fade else ((fade - .05f) / .78f).coerceIn(0f, 1f)
                        if (still) return@graphicsLayer
                        transformOrigin = TransformOrigin(.5f, 0f)
                        translationY = spotlightOffsetY(p, travel)
                        scaleX = spotlightPanelScale(p)
                        scaleY = scaleX
                    }
                    .testTag("spotlight-panel").then(panelSurface).clip(panelShape)) {
                    if (!glassOk && !solidGlass) Box(Modifier.matchParentSize().background(FolderBackdrop.cardSheen()))
                    val resultsState = androidx.compose.foundation.lazy.rememberLazyListState()
                    // The list rewinds to its head when the words change (27.b.8.10.1): the state
                    // is the saved kind and nothing ever rewound it, so a place scrolled to in one
                    // search stood into the next — the new words' results opened at the old index,
                    // clamped to the end of a shorter list, and the last section showed first.
                    // The same words changing nothing, a place the owner scrolled to while they
                    // stand is left exactly where they put it.
                    LaunchedEffect(q) {
                        if (resultsState.firstVisibleItemIndex > 0 || resultsState.firstVisibleItemScrollOffset > 0)
                            resultsState.scrollToItem(0)
                    }
                    LazyColumn(Modifier.fillMaxWidth().edgeFade(resultsState), state = resultsState,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(FolioSpace.COMFY.dp)) {
                        if (q.isEmpty()) {
                            when (suggestionsShape(aboveKeyboard.value)) {
                                SuggestionsShape.FULL -> item("suggestions") { SuggestionRow(recent.take(4), cover, launch) }
                                SuggestionsShape.STRIP -> item("suggestions-strip") { SuggestionStrip(recent, launch) }
                                SuggestionsShape.NONE -> Unit
                            }
                        } else {
                            hits.firstOrNull()?.let { top -> item("top") {
                                TopResultRow(top, homeOffer(state.layout, top.id),
                                    onAdd = { onAddToHome(top) }, onLaunch = { launch(top) })
                            } }
                            math?.takeIf { shows(SpotlightSection.CALCULATOR) }?.let { result -> item("math") {
                                PanelSection(stringResource(R.string.calculator)) {
                                    ResultRow(Icons.Rounded.Calculate, "= $result", q) {
                                        val clip = context.getSystemService(android.content.ClipboardManager::class.java)
                                        clip.setPrimaryClip(android.content.ClipData.newPlainText("Result", result))
                                    }
                                }
                            } }
                            if (hits.size > 1) item("apps") {
                                PanelSection(stringResource(R.string.apps)) {
                                    hits.drop(1).take(8).forEachIndexed { index, app ->
                                        if (index > 0) PanelDivider()
                                        AppResultRow(app) { launch(app) }
                                    }
                                }
                            }
                            if (folioHits.isNotEmpty()) item("folio-settings") {
                                PanelSection(stringResource(R.string.folio_settings)) {
                                    folioHits.take(FOLIO_SETTING_ROWS).forEach { hit ->
                                        ResultRow(Icons.Rounded.Tune, hit.title, hit.where ?: stringResource(R.string.settings)) { onClose(); onOpenFolioSetting(hit.page, hit.focus) }
                                    }
                                    if (folioHits.size > FOLIO_SETTING_ROWS) Text(stringResource(R.string.more_in_settings, folioHits.size - FOLIO_SETTING_ROWS),
                                        color = FolioGlass.secondary, fontSize = FolioType.FOOTNOTE.sp, modifier = Modifier.padding(horizontal = FolioSpace.SMALL.dp, vertical = FolioSpace.TINY.dp))
                                }
                            }
                            if (settingHits.isNotEmpty()) item("settings") {
                                PanelSection(stringResource(R.string.phone_settings)) { settingHits.forEach { setting ->
                                    ResultRow(Icons.Rounded.Settings, setting.title, stringResource(R.string.phone_settings)) { openSetting(setting) }
                                } }
                            }
                            if (shows(SpotlightSection.CONTACTS) && contacts.isNotEmpty()) item("contacts") {
                                PanelSection(stringResource(R.string.contacts)) { contacts.forEach { c ->
                                    ResultRow(Icons.Rounded.Person, c.name, c.address, trailing = c.address?.let { address -> {
                                        // iPhone-style quick actions: message (default texting app or OpenBubbles) and call.
                                        if (!address.contains('@')) SpotlightRoundAction(Icons.Rounded.Call, "Call ${c.name}") {
                                            start(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", address, null)))
                                        }
                                        SpotlightRoundAction(Icons.Rounded.ChatBubble, "Message ${c.name}") {
                                            Messaging.conversationIntent(context, state.messagesApp, address)?.let(start)
                                        }
                                    } }) { start(Intent(Intent.ACTION_VIEW, c.uri)) }
                                } }
                            } else if (shows(SpotlightSection.CONTACTS) && !contactsGranted && q.length >= 2) item("contacts-permission") {
                                PanelSection(stringResource(R.string.contacts)) { ResultRow(Icons.Rounded.PersonSearch, stringResource(R.string.search_your_contacts), stringResource(R.string.allow_contacts_access)) {
                                    contactsPermission.launch(Manifest.permission.READ_CONTACTS)
                                } }
                            }
                            if (math == null && hits.isEmpty() && contacts.isEmpty() && settingHits.isEmpty()) item("none") {
                                Text(stringResource(R.string.no_results_on_this_phone), color = Color.White.copy(alpha = .6f), fontSize = FolioType.FOOTNOTE.sp,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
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
 * The search capsule's tint over its glass (27.b.8.9.2), restruck at 27.b.8.9.4 off the owner's
 * closer device read of the Duo: the capsule does not turn white at its foot at all — its black
 * simply thins as it falls, growing transparent until the ground stands through it, and the pale
 * foot the earlier strikes painted in was that show-through, with the trim's thin light at the
 * very foot. So the fall is one colour now, black alone, fading as it goes: .96 at the head,
 * .88 past the middle where the words stand, .32 at the foot. The white stops of 27.b.8.9.2 and
 * 27.b.8.9.3 are gone — on the device they read as a pale band snapping on at the capsule's foot.
 */
private fun spotlightPillTint(): Brush = Brush.verticalGradient(
    colorStops = arrayOf(0f to Color.Black.copy(alpha = .96f), .55f to Color.Black.copy(alpha = .88f),
        1f to Color.Black.copy(alpha = .32f)))

/**
 * The results panel's tint over its glass: one even murky grey, no fall at all (27.b.8.9.4). The
 * gradient of 27.b.8.9.2, deepened at 27.b.8.9.3, read wrong against the Duo, whose panel the
 * owner reads as a flat clouded grey from head to foot — so the fall goes and a single tone
 * stands in its place: [FolioColors.SpotlightPanel] over the glass, deeper than the old
 * fall's average, so Home stands through it less than it did. The tint itself never moved
 * since; the blur under it took the panel's own depth at 27.b.8.9.5 (SPOTLIGHT_PANEL_BLUR_DP).
 * At 27.b.8.9.6 the tone lightens to .48: with the blur now carrying the panel's murk, the .74
 * tone over it sealed the panel into a flat card and Home stood through it not at all, where
 * the Duo's panel keeps its ground a smudge behind the grey — so the grey now only clothes
 * the frost and the blurring does the hiding. At 27.b.8.9.7 the tone lightens again to .35 on
 * the owner's word: the panel may stand more transparent yet, the ground showing through the
 * frost a touch plainer while the grey still clothes it.
 */
private fun spotlightPanelTint(): Brush = SolidColor(FolioColors.SpotlightPanel.copy(alpha = .35f))

/**
 * A section inside the one panel (27.b.8.9.0): a small heading with its hairline, then the rows
 * standing on the panel's own frost — where until this build every section was a card of its own
 * standing on the blurred Home.
 */
@Composable
private fun PanelSection(title: String?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
        if (title != null) PanelHeader(title)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FolioSpace.HAIR.dp), content = content)
    }
}

@Composable
private fun PanelHeader(title: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, color = FolioGlass.secondary, fontSize = FolioType.FOOTNOTE.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = FolioSpace.TINY.dp))
        Spacer(Modifier.height(FolioSpace.SMALL.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
    }
}

/** The hairline between two app rows, starting where the row's name starts (past its icon). */
@Composable
private fun PanelDivider() {
    Box(Modifier.padding(start = 56.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
}

/** Observe the whole launch target, but draw the press only on its icon and badge. */
private class SpotlightAppPress(val target: Modifier, val icon: Modifier)

@Composable
private fun rememberSpotlightAppPress(app: AppEntry, onLaunch: () -> Unit, onLongClick: (() -> Unit)? = null): SpotlightAppPress {
    val touch = remember(app.id) { IconTouch() }
    val interaction = remember(app.id) { MutableInteractionSource() }
    var launching by remember(app.id) { mutableStateOf(false) }
    if (launching) LaunchedEffect(app.id) {
        kotlinx.coroutines.delay(PressFeedback.HOLD_MS)
        launching = false
    }
    val target = Modifier.iconTouch(touch).combinedClickable(
        interactionSource = interaction, indication = null, onClickLabel = app.label,
        onLongClick = onLongClick, onClick = {
            launching = true
            onLaunch()
        })
    return SpotlightAppPress(target, Modifier.iconDim(touch, launching, lifted = false, holdAlpha = rememberUpdatedState(1f)))
}

/** One app result in the panel: a 44 icon and its name on a 53 row, the Duo's struck measures. */
@Composable
private fun AppResultRow(app: AppEntry, onClick: () -> Unit) {
    val press = rememberSpotlightAppPress(app, onClick)
    Row(Modifier.fillMaxWidth().height(53.dp).then(press.target),
        verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app, app.label, Modifier.size(44.dp).then(press.icon), shape = RoundedCornerShape(11.dp))
        Spacer(Modifier.width(12.dp))
        Text(app.label, color = Color.White, fontSize = FolioType.CALLOUT.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The empty search's one row: four suggested apps, icon and name, the Duo's suggestion strip. */
@Composable
private fun SuggestionRow(apps: List<AppEntry>, cover: Boolean, onLaunch: (AppEntry) -> Unit) {
    // On Duo the suggestions are Home-sized, 43 px below the panel's top.
    // Together with the list's 18 dp insets this gives a ~206 px cover panel
    // at default text size, still free to grow with the label or stop at the IME.
    val iconSize = if (cover) DUO_PHONE_ICON_DP.dp else 52.dp
    val top = if (cover) FolioSpace.COMPACT.dp else FolioSpace.SNUG.dp
    val bottom = if (cover) FolioSpace.TINY.dp else FolioSpace.SNUG.dp
    val labelGap = if (cover) FolioSpace.HAIR.dp else FolioSpace.TINY.dp
    Row(Modifier.fillMaxWidth()) {
        apps.forEach { app ->
            val view = androidx.compose.ui.platform.LocalView.current
            val ctx = LocalContext.current
            val press = rememberSpotlightAppPress(app, { onLaunch(app) }, onLongClick = {
                // Long-press to drag into split screen beside the app that's open.
                startSplitDrag(view, ctx, app.component, app.user, app.label, app.icon)
            })
            Column(Modifier.weight(1f).then(press.target).padding(top = top, bottom = bottom),
                horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(app, app.label, Modifier.width(iconSize).aspectRatio(1f).then(press.icon), shape = RoundedCornerShape(25))
                Text(app.label, color = Color.White, fontSize = FolioType.CAPTION.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = labelGap, start = FolioSpace.HAIR.dp, end = FolioSpace.HAIR.dp))
            }
        }
        repeat(4 - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * The typed search's head row, standing at the panel's head (27.b.8.9.0): the top hit as a big icon
 * with its name under it, and beside it the one round grey action Folio offers a hit — add to Home,
 * when the hit is not on Home yet. The web targets that stood here and in their own section below
 * are gone from the panel (27.b.8.9.1, at the owner's word): the panel is the app list, the Duo's
 * way, and web search keeps its Search-key path and its settings, which are untouched.
 */
@Composable
private fun TopResultRow(top: AppEntry, offer: HomeOffer, onAdd: () -> Unit, onLaunch: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpace.LARGE.dp)) {
        val press = rememberSpotlightAppPress(top, onLaunch)
        Column(Modifier.width(76.dp).then(press.target)
            .padding(vertical = FolioSpace.TINY.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AppIcon(top, top.label, Modifier.size(56.dp).then(press.icon), shape = RoundedCornerShape(FolioRadius.CARD.dp))
            Text(top.label, color = Color.White, fontSize = FolioType.CAPTION.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = FolioSpace.TINY.dp, start = FolioSpace.HAIR.dp, end = FolioSpace.HAIR.dp))
        }
        if (offer == HomeOffer.Add) SpotlightAction(Icons.Rounded.Add, stringResource(R.string.add_to_home), onAdd)
    }
}

/** One round action in the head row: a grey circle and its name under it. */
@Composable
private fun SpotlightAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.width(76.dp).clip(RoundedCornerShape(FolioRadius.CARD.dp)).clickable(onClickLabel = label, onClick = onClick)
        .padding(vertical = FolioSpace.TINY.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Text(label, color = Color.White, fontSize = FolioType.CAPTION.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = FolioSpace.TINY.dp, start = FolioSpace.HAIR.dp, end = FolioSpace.HAIR.dp))
    }
}

@Composable
internal fun WebSearchChips(targets: List<WebSearchTarget>, onPick: (WebSearchTarget) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().testTag("web-search-chips"), horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp),
        verticalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
        targets.forEach { target ->
            Row(Modifier.clip(RoundedCornerShape(50)).background(SpotGlass)
                .clickable { onPick(target) }
                .padding(horizontal = FolioSpace.COMFY.dp, vertical = 9.dp).testTag("web-chip-${target.name}"), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (target.ai) Icons.Rounded.AutoAwesome else Icons.Rounded.Public, null,
                    tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(target.label, color = Color.White, fontSize = FolioType.COMPACT.sp)
            }
        }
    }
}

/** One row of suggested apps, icons only, for the room a short window leaves above the keyboard. Each icon says its name to TalkBack. */
@Composable
private fun SuggestionStrip(apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("spotlight-suggestion-strip")) {
        val fit = (maxWidth / (FolioTouch.MIN.dp + FolioSpace.SMALL.dp)).toInt().coerceAtLeast(1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            apps.take(fit).forEach { app ->
                val press = rememberSpotlightAppPress(app, { onLaunch(app) })
                Box(Modifier.size(FolioTouch.MIN.dp).then(press.target),
                    contentAlignment = Alignment.Center) {
                    AppIcon(app, app.label, Modifier.size(40.dp).then(press.icon), shape = RoundedCornerShape(FolioRadius.CONTROL.dp))
                }
            }
        }
    }
}

@Composable
private fun ResultRow(icon: ImageVector, title: String, subtitle: String?, trailing: (@Composable RowScope.() -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(FolioRadius.ROW.dp)).clickable(onClick = onClick).padding(horizontal = FolioSpace.SMALL.dp, vertical = FolioSpace.COMPACT.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = FolioType.SUBHEAD.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, color = Color.White.copy(alpha = .6f), fontSize = FolioType.GROUP_LABEL.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        trailing?.let { Row(horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp), content = it) }
    }
}

@Composable
private fun SpotlightRoundAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    // The circle is still 36 dp; the tap is 48 (A11Y-1). The target is the box around it, not the circle.
    Box(Modifier.size(FolioTouch.MIN.dp).clickable(onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Search logic

/**
 * Whether an app answers to [query] in a plain A–Z list (the pin list, the dock's and an icon stack's choosers):
 * the name you gave it or the one Android gives it, as typed or in pinyin. Spotlight ranks its results, with [rankApps].
 */
internal fun appMatches(app: AppEntry, query: String): Boolean =
    app.label.contains(query, true) || app.systemLabel.contains(query, true) || Pinyin.matches(app.label, query) || Pinyin.matches(app.systemLabel, query)

/**
 * Prefix beats word-start beats substring beats initials ("gm" → Google Maps). An app you renamed is still
 * found by the name Android gives it, after everything matching the name you chose.
 */
internal fun rankApps(apps: List<AppEntry>, query: String, frecency: Map<String, Double> = emptyMap()): List<AppEntry> {
    val boost: (AppEntry) -> Double = { frecency[it.id] ?: 0.0 }
    val hits = rankByLabel(apps, query, boost) { it.label }
    val matched = hits.mapTo(mutableSetOf(), AppEntry::id)
    val renamed = apps.filter { it.label != it.systemLabel && it.id !in matched }
    return if (renamed.isEmpty()) hits else hits + rankByLabel(renamed, query, boost) { it.systemLabel }
}

/**
 * One everyday word and its kin (27.b.8.9.5): the words that call it ([keys], Korean and
 * English), the Android categories its apps declare ([categories]) and the words its apps
 * carry in their package names and labels ([hints]).
 */
internal class RelatedKind(val keys: Set<String>, val categories: Set<Int>, val hints: Set<String>)

/**
 * The related words (27.b.8.9.5), a small table struck to grow: 사진 is the case that must
 * land — the Duo answers it with the gallery, the camera and the magnifier, none of which
 * the word names — and a few everyday words stand beside it, no wider. An app is kin when
 * it declares one of the kind's categories or carries one of its hints in its package name
 * or either of its names.
 */
internal val SPOTLIGHT_RELATED_KINDS: List<RelatedKind> = listOf(
    RelatedKind(setOf("사진", "photo", "photos", "picture", "pictures"),
        setOf(ApplicationInfo.CATEGORY_IMAGE),
        setOf("camera", "gallery", "photo", "image", "pic", "magnifier", "카메라", "갤러리", "확대기", "돋보기")),
    RelatedKind(setOf("음악", "노래", "music"),
        setOf(ApplicationInfo.CATEGORY_AUDIO),
        setOf("music", "audio", "spotify", "podcast", "melon", "멜론", "음악", "노래")),
    RelatedKind(setOf("영상", "비디오", "동영상", "영화", "video", "videos"),
        setOf(ApplicationInfo.CATEGORY_VIDEO),
        setOf("video", "youtube", "netflix", "영상", "비디오", "동영상")),
    RelatedKind(setOf("메모", "노트", "memo", "note", "notes"),
        emptySet(),
        setOf("note", "notes", "memo", "메모", "노트")),
    RelatedKind(setOf("지도", "내비", "길찾기", "map", "maps"),
        setOf(ApplicationInfo.CATEGORY_MAPS),
        setOf("maps", "map", "navi", "navigation", "tmap", "지도", "내비", "티맵")),
    RelatedKind(setOf("날씨", "weather"),
        emptySet(),
        setOf("weather", "날씨")),
    RelatedKind(setOf("계산기", "calculator", "calc"),
        emptySet(),
        setOf("calculator", "calc", "계산기")),
)

/** The kind a query calls, if any: the query is the word, holds the word, or starts it. */
private fun relatedKind(query: String): RelatedKind? {
    val q = query.trim().lowercase()
    if (q.length < 2) return null
    return SPOTLIGHT_RELATED_KINDS.firstOrNull { kind ->
        kind.keys.any { key -> q == key || q.contains(key) || key.startsWith(q) }
    }
}

/**
 * The Duo's related apps (27.b.8.9.5): when the name ranking finds nothing at all, the apps
 * kin to the word stand in the Apps list instead — in the list's own order, which is the
 * apps' label order. Pinned shortcuts are not apps and never fill. Pure, so it's unit-tested;
 * the caller resolves each app's declared category.
 */
internal fun relatedApps(apps: List<AppEntry>, query: String, categoryOf: (AppEntry) -> Int): List<AppEntry> {
    val kind = relatedKind(query) ?: return emptyList()
    return apps.filter { app ->
        !app.isShortcut && (categoryOf(app) in kind.categories || kind.hints.any { hint ->
            app.packageName.lowercase().contains(hint) || app.label.contains(hint, true) || app.systemLabel.contains(hint, true)
        })
    }
}

/** Label ranking used by Spotlight; shorter labels win ties. Pure, so it's unit-tested. */
internal fun <T> rankByLabel(items: List<T>, query: String, boost: (T) -> Double = { 0.0 }, label: (T) -> String): List<T> {
    val q = query.lowercase()
    return items.mapNotNull { item ->
        val text = label(item).lowercase()
        // A Chinese name also answers to its pinyin, joined ("weixin") and by initials ("wx"), like iOS.
        val pinyin = Pinyin.syllables(text)
        val score = listOfNotNull(labelScore(text, text.split(' ', '-', '.', '_').filter { it.isNotEmpty() }, q),
            pinyin.takeIf { it.isNotEmpty() }?.let { labelScore(it.joinToString(""), it, q) }).minOrNull()
        score?.let { Triple(it, item, label(item).length) }
    }.sortedWith(compareBy<Triple<Int, T, Int>>({ it.first }, { -boost(it.second) }, { it.third })).map { it.second }
}

private fun labelScore(text: String, words: List<String>, q: String): Int? = when {
    text == q -> 0
    text.startsWith(q) -> 1
    words.any { it.startsWith(q) } -> 2
    text.contains(q) -> 3
    words.joinToString("") { it.take(1) }.startsWith(q) -> 4
    isSubsequence(q, text) -> 5 // fuzzy: letters in order ("spfy" → Spotify)
    else -> null
}

internal fun isSubsequence(needle: String, hay: String): Boolean {
    if (needle.length < 2) return false
    var i = 0
    for (c in hay) if (i < needle.length && c == needle[i]) i++
    return i == needle.length
}

/** Evaluates simple arithmetic like "12*(3+4)/2". Returns null when the query isn't math. */
internal fun evaluateMath(input: String): String? {
    val text = input.replace('×', '*').replace('÷', '/').replace(" ", "")
    if (text.length < 3 || !text.any { it in "+-*/^%" } || !text.all { it.isDigit() || it in "+-*/^%.()" }) return null
    // Phone numbers and dates ("555-1234", "2026-09-12") aren't sums.
    if (Regex("""^\d+(-\d+)+$""").matches(text)) return null
    return runCatching {
        val parser = MathParser(text)
        val value = parser.expression()
        if (!parser.done || value.isNaN() || value.isInfinite()) null
        else if (value == Math.rint(value) && kotlin.math.abs(value) < 1e15) value.toLong().toString()
        else String.format(java.util.Locale.ROOT, "%.6f", value).trimEnd('0').trimEnd('.')
    }.getOrNull()
}

private class MathParser(private val text: String) {
    private var i = 0
    val done get() = i == text.length
    private fun peek() = text.getOrNull(i)
    fun expression(): Double {
        var v = term()
        while (peek() == '+' || peek() == '-') { val op = text[i++]; val r = term(); v = if (op == '+') v + r else v - r }
        return v
    }
    private fun term(): Double {
        var v = power()
        while (peek() == '*' || peek() == '/' || peek() == '%') {
            val op = text[i++]; val r = power()
            v = when (op) { '*' -> v * r; '/' -> v / r; else -> v % r }
        }
        return v
    }
    private fun power(): Double { val b = unary(); return if (peek() == '^') { i++; Math.pow(b, power()) } else b }
    private fun unary(): Double {
        if (peek() == '-') { i++; return -unary() }
        if (peek() == '(') { i++; val v = expression(); require(peek() == ')'); i++; return v }
        val start = i
        while (peek()?.let { it.isDigit() || it == '.' } == true) i++
        return text.substring(start, i).toDouble()
    }
}

private data class ContactHit(val name: String, val address: String?, val uri: Uri)

private fun queryContacts(context: Context, query: String): List<ContactHit> = runCatching {
    val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query))
    context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY,
        ContactsContract.Contacts.DISPLAY_NAME_PRIMARY), null, null, null)?.use { c ->
        buildList {
            while (c.moveToNext() && size < 5) {
                val id = c.getLong(0)
                add(ContactHit(c.getString(2) ?: continue, contactAddress(context, id),
                    ContactsContract.Contacts.getLookupUri(id, c.getString(1)) ?: ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id)))
            }
        }
    } ?: emptyList()
}.getOrDefault(emptyList())

/** The contact's primary phone number, else their first email (for Message / Call buttons). */
private fun contactAddress(context: Context, contactId: Long): String? {
    fun first(uri: Uri, column: String, contactColumn: String, primary: String) = runCatching {
        context.contentResolver.query(uri, arrayOf(column), "$contactColumn = ?", arrayOf(contactId.toString()), "$primary DESC")
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()
    return first(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, ContactsContract.CommonDataKinds.Phone.NUMBER,
        ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.IS_PRIMARY)
        ?: first(ContactsContract.CommonDataKinds.Email.CONTENT_URI, ContactsContract.CommonDataKinds.Email.ADDRESS,
            ContactsContract.CommonDataKinds.Email.CONTACT_ID, ContactsContract.CommonDataKinds.Email.IS_PRIMARY)
}

private val SpotGlass = FolioGlass.card

/** Whether the IME is actually on screen for [view]'s window. */
private object WindowInsetsHolderIme {
    fun visible(view: android.view.View): Boolean =
        androidx.core.view.ViewCompat.getRootWindowInsets(view)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
}
