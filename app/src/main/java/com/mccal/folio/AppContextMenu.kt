package com.mccal.folio

import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.isRenderEffectSupported
import kotlin.math.pow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Last on-screen bounds of each app icon, so a long-press menu can lift the icon in place. */
internal object IconBounds {
    private val bounds = HashMap<String, Rect>()
    fun update(id: String, rect: Rect) { if (!rect.isEmpty) bounds[id] = Rect(rect) }
    fun of(id: String): Rect? = bounds[id]
}

/**
 * A rectangle whose corners are superellipse arcs — the iOS-style continuous corner Duo's
 * menu uses — instead of the circular arcs RoundedCornerShape draws. [cornerPx] is the corner size
 * in px; the shape keeps the menu's 50.dp corner size, only the curve changes, so the menu's size
 * and layout are untouched. Each corner is a quarter-superellipse sampled in 8 steps, the same
 * formula as the icon SquircleShape in LiveIcons.kt, applied to the corners of a rectangle.
 */
internal fun squircleRectShape(cornerPx: Float): androidx.compose.ui.graphics.Shape =
    GenericShape { size, _ ->
        val w = size.width; val h = size.height
        val r = cornerPx.coerceAtMost(w / 2f).coerceAtMost(h / 2f)
        val steps = 8
        val pi = kotlin.math.PI.toFloat()
        // The Duo's own corner, not a generic squircle: the pack's tiles fit a superellipse
        // exponent n ≈ 2.33 (TILE_ICON_EXPONENT, duo-liquid-rim-spec §8), and the menu is the
        // same corner. n = 4 (sqrt) is squarer — it hugs the corner and turns late — which is
        // why 44 dp still read as "not as smooth as the Duo" on device. 2 / n = 0.858.
        val power = 2f / TILE_ICON_EXPONENT
        fun arc(cx: Float, cy: Float, theta0: Float, theta1: Float) {
            for (i in 0..steps) {
                val t = theta0 + (theta1 - theta0) * i / steps
                val c = kotlin.math.cos(t); val s = kotlin.math.sin(t)
                val x = cx + r * kotlin.math.sign(c) * kotlin.math.abs(c).pow(power)
                val y = cy + r * kotlin.math.sign(s) * kotlin.math.abs(s).pow(power)
                lineTo(x, y)
            }
        }
        moveTo(r, 0f)
        lineTo(w - r, 0f)
        arc(w - r, r, 3 * pi / 2, 2 * pi) // top-right
        lineTo(w, h - r)
        arc(w - r, h - r, 0f, pi / 2) // bottom-right
        lineTo(r, h)
        arc(r, h - r, pi / 2, pi) // bottom-left
        lineTo(0f, r)
        arc(r, r, pi, 3 * pi / 2) // top-left
        close()
    }

internal data class QuickAction(val label: String, val icon: Bitmap?, val info: ShortcutInfo)

/** The app's own shortcuts (Folio can read them as the default Home app). Call off the main thread. */
internal fun loadQuickActions(context: android.content.Context, app: AppEntry, limit: Int = 4): List<QuickAction> = runCatching {
    // Screenshot Mode: a swapped app's own shortcuts would name the real app.
    if (app.iconFrom != null) return@runCatching emptyList()
    val apps = context.getSystemService(LauncherApps::class.java)
    if (!apps.hasShortcutHostPermission()) return@runCatching emptyList()
    val query = LauncherApps.ShortcutQuery().setPackage(app.component.packageName).setActivity(app.component)
        .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
    apps.getShortcuts(query, app.user).orEmpty().filter { it.isEnabled }.sortedBy { it.rank }.take(limit).map { info ->
        QuickAction((info.shortLabel ?: info.longLabel ?: "").toString(),
            runCatching { apps.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi)?.toBitmap(96, 96) }.getOrNull(), info)
    }
}.getOrDefault(emptyList())

/**
 * Starts one of [app]'s quick actions. One that won't start (the app has removed or turned it off) says so, the way an
 * app that won't open does, instead of the menu closing on nothing.
 */
internal fun startQuickAction(context: android.content.Context, app: AppEntry, action: QuickAction) {
    runCatching { context.getSystemService(LauncherApps::class.java).startShortcut(action.info, null, null) }
        .onFailure { FolioNotice.show(context, context.getString(R.string.app_is_unavailable, action.label.ifBlank { app.label }), app.icon) }
}

/**
 * iPhone-style long-press menu: the icon is back to its own size where it is, Home stays sharp behind (no blur, no dim),
 * and a compact menu appears next to it with Folio's four rows (the app's own quick actions are not shown).
 */
@Composable
internal fun AppContextMenu(
    app: AppEntry, onHome: Boolean, hidden: Boolean,
    /** Why Home editing is locked (a Focus limiting pages, or hidden pages), if it is: editing rows are replaced by this note. */
    lockedBy: String? = null,
    onDismiss: () -> Unit, onMove: () -> Unit, onAddOrRemove: () -> Unit, onCreateFolder: () -> Unit, hasFolders: Boolean = false,
    onWidgets: (() -> Unit)?, onToggleHidden: () -> Unit, onInfo: () -> Unit, onRename: () -> Unit,
    /** This app's own icon look; null where an icon has none to change. */
    onEditIcon: (() -> Unit)? = null,
    /** Choose the apps tucked behind this icon (Icon Stacks); null where stacks don't apply. */
    onStack: (() -> Unit)? = null,
    /** On Home: Remove App opens the choice to delete it or just take it off Home. Null keeps Remove from Home. */
    onRemoveApp: (() -> Unit)? = null,
    /** In the menu off Home: Delete App, straight to Android's confirmation. Null where the app can't be deleted here. */
    onDeleteApp: (() -> Unit)? = null,
    /** This icon's Icon Actions as menu rows ("Swipe up: Flashlight"), the path for a keyboard or Switch Access (INT-16). */
    iconActions: List<Pair<String, () -> Unit>> = emptyList(),
    anchor: Rect? = null,
    folderActions: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // The app panel without the flick (A11Y-2); null where the panel is off.
    val openPanel = LocalAppPanel.current.takeIf { folderActions == null }
    val appear = remember { Animatable(0f) }
    // The 0.6.9 motion pass (MO5, the Lab's "Grow from the icon"): the menu opens on the Menu token instead of its own numbers,
    // closes back into the icon instead of vanishing, and under Reduce Motion only fades. Without the pass it is as before.
    val pass = FolioMotion.v2
    val still = pass && LocalReduceMotion.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appear.animateTo(1f, FolioMotion.spring(FolioMotion.pick(old = .72f to Spring.StiffnessMediumLow, new = FolioMotion.Menu))) }
    /** Tapping outside or going back: with the pass the menu goes back into the icon first. An action closes it at once. */
    val dismiss: () -> Unit = {
        if (!pass) onDismiss() else if (!closing) {
            closing = true
            scope.launch {
                appear.animateTo(0f, if (still) androidx.compose.animation.core.tween(MENU_FADE_MS) else FolioMotion.spring(FolioMotion.Firm))
                onDismiss()
            }
        }
    }
    val solid = LocalSolidGlass.current
    // No RegisterOpenWindow(LauncherSheets): that raises MainActivity's shared blur while a sheet is
    // registered, so Home would blur behind this menu. This menu stands on the sharp Home like Duo;
    // the widget menu skips it for the same reason. In a folder the panel itself is already frosted,
    // so the menu adds no blur there either.

    val actions by produceState(emptyList<QuickAction>(), app.id, app.iconFrom) { if (!app.isShortcut) value = withContext(Dispatchers.IO) { loadQuickActions(context, app) } }

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        FolioDialogWindow(dim = 0f)
        var origin by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }
            .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f) }
            .clickable(remember { MutableInteractionSource() }, null, onClick = dismiss)) {
            val screenW = with(density) { maxWidth.toPx() }
            val screenH = with(density) { maxHeight.toPx() }
            val homeAnchor = remember(app.id) {
                IconBounds.of(app.id)?.let { bounds ->
                    // The bounds are in the ACTIVITY window's coordinates, so the offset to
                    // screen coordinates must come from the ACTIVITY window (its decor view),
                    // not the dialog's hostView: the dialog window can sit below the status
                    // bar while the activity is fullscreen, and the dialog's offset would put
                    // the menu one status-bar height off the icon it belongs to. (The Dialog
                    // used to draw a lifted copy of the icon here too, until .12.26 removed it;
                    // the grid icon itself is back to its own size now, and this anchor only places the menu.)
                    val loc = IntArray(2)
                    context.asActivity()?.window?.decorView?.getLocationOnScreen(loc)
                    Rect(bounds).apply { offset(loc[0], loc[1]) }
                }
            }
            val icon = anchor ?: homeAnchor ?: Rect((screenW / 2 - 80).toInt(), (screenH / 3).toInt(), (screenW / 2 + 80).toInt(), (screenH / 3 + 160).toInt())
            val iconLeft = icon.left - origin.x
            val iconTop = icon.top - origin.y
            val iconSize = icon.width().toFloat()

            // No lifted copy here: the grid icon itself is back to its own size while its menu is open
            // (PressFeedback returns it to 1.0x, no shadow), so drawing a second icon in
            // the Dialog only made a duplicate. The menu still positions from the same
            // icon bounds below.

            // Menu below the icon, or above when there's no room; aligned to the icon, kept on screen.
            // Duo's menu is about 55% of the screen width; Folio's was content-sized (180-260dp), much narrower.
            // Capped so the unfolded screen doesn't get a menu far wider than Duo's.
            val menuWidthPx = minOf(screenW * 0.55f, with(density) { 340.dp.toPx() })
            var menuW by remember { mutableFloatStateOf(menuWidthPx) }
            val gap = with(density) { 14.dp.toPx() }
            val safeTop = with(density) { 56.dp.toPx() }      // clear of the camera and island
            val safeBottom = with(density) { 32.dp.toPx() }
            val spaceBelow = screenH - (iconTop + iconSize * 1.06f + gap) - safeBottom
            val spaceAbove = iconTop - gap - safeTop
            // Folio's own rows only, plus the app panel and the icon's custom actions when they exist —
            // the app's own quick actions (Upload, My Drive, …) are not shown: Duo's menu is just the
            // four rows. Clear Badge when the app has one, and the short list Duo keeps — Hide and
            // Widgets on Home; the folder's own rows in a folder.
            val extraRows = if (folderActions != null) 1
            else (if (onWidgets != null) 1 else 0) + 1
            val folioRows = 2 + iconActions.size + (if (openPanel != null) 1 else 0) +
                (if (onEditIcon != null && lockedBy == null) 1 else 0) +
                (if ((LocalBadgeCounts.current[BadgeKey.of(app)] ?: 0) > 0 && LocalIconLook.current.badges != BadgeStyle.OFF && lockedBy == null) 1 else 0) + extraRows
            val estimatedH = with(density) { (43.dp * folioRows + 22.5.dp).toPx() }
            // Prefer below (like iOS) when it fits; otherwise whichever side has more room, scrolling if needed.
            val below = estimatedH <= spaceBelow || spaceBelow >= spaceAbove
            val maxMenuH = with(density) { (if (below) spaceBelow else spaceAbove).coerceAtLeast(120f).toDp() }
            val menuLeft = popupLeft(iconLeft + iconSize / 2, menuW, screenW, gap)
            val origX = ((iconLeft + iconSize / 2 - menuLeft) / menuW).coerceIn(0f, 1f)
            // Positioned from the measured menu height: the dialog can be shorter than the screen (navigation bar),
            // so aligning to its bottom edge made the menu overlap the lifted icon.
            var menuH by remember { mutableIntStateOf(0) }
            val lift = iconSize * .05f
            // Duo's menu corners are a squircle (continuous curve), not a circular arc: the
            // superellipse corner stays full to the edge and rounds off smoothly, where
            // RoundedCornerShape's arc cuts the corner short. The 26.dp size read as almost
            // straight on device (Duo's corner is about twice as round), so this is 50.dp,
            // struck at the Duo's own exponent n ≈ 2.33 (see squircleRectShape).
            val menuShape = squircleRectShape(with(density) { 50.dp.toPx() })
            // Duo's menu is frosted glass: translucent, the home behind it blurred through the card.
            // The tint is drawn over the backdrop blur; without a backdrop it falls back to the old fill.
            // The tint is .6, not .8, so the blurred backdrop's own colours show through and the tint
            // follows the environment (warm where the home is warm) instead of reading as milky grey.
            val menuBg = FolioColors.LightGlassCard.copy(alpha = if (solid) 1f else .6f)
            val menuGround = if (!solid) PanelGlass.backdrop(LocalContext.current.asActivity(), PanelGlass.Kind.HOME) else null
            // The menu's own blur: Duo's backdrop is far softer than the shared 1.2dp frost, so the
            // menu carries a stronger blur of its own (like the folder panel's 17dp, per-surface).
            val menuBlurDp = 10f
            val rimHighlight = rememberFolioRimHighlight()
            val menuGlass = if (menuGround != null && isRenderEffectSupported()) {
                Modifier.drawBackdrop(menuGround, shape = { menuShape },
                    // Duo's menu has almost no refraction: blur only, no fused lens. The lens's
                    // bright rim is what made Folio's menu read as white glass; without it the
                    // edge light is the blurred backdrop itself, following the environment.
                    effects = { folioGlassBlurOnly(menuBlurDp) },
                    // The rim light follows the backdrop's own luma (brighter where the home is
                    // bright), like Duo's edge; the old uniform .25 white border is gone.
                    highlight = { rimHighlight }, shadow = null,
                    // The menu lives in a Dialog window, but the backdrop was recorded in the
                    // activity window. LayerBackdrop falls back to positionInWindow() across
                    // windows (its localPositionOf throws; the TODO in its drawBackdrop says
                    // so), which mixes the two windows' coordinate spaces and misses the
                    // dialog window's screen offset — so the backdrop draws shifted down by
                    // that offset and the menu shows home content from above its own position
                    // (the Drive/Phone icons from the row above appear inside the menu).
                    // Shifting the backdrop draw back up by the dialog's screen origin puts
                    // the sampled region back where the menu actually is.
                    onDrawBackdrop = {
                        withTransform({ translate(-origin.x, -origin.y) }) { it() }
                    },
                    onDrawSurface = { drawRect(FolioColors.LightGlassCard.copy(alpha = .6f)) })
            } else null
            CompositionLocalProvider(LocalLightIconMenu provides true) {
            Column(Modifier.offset {
                    IntOffset(menuLeft.roundToInt(),
                        if (below) (iconTop + iconSize + lift + gap).roundToInt() else (iconTop - lift - gap - menuH).roundToInt())
                }
                .onSizeChanged { menuW = it.width.toFloat(); menuH = it.height }
                .width(with(density) { menuWidthPx.toDp() })
                .heightIn(max = maxMenuH)
                .graphicsLayer {
                    if (!still) { val s = .7f + .3f * appear.value; scaleX = s; scaleY = s }
                    transformOrigin = TransformOrigin(origX, if (below) 0f else 1f)
                    // With the pass the menu fades as it grows and shrinks, so closing reads as going back into the icon.
                    if (pass) alpha = (appear.value * 1.4f).coerceIn(0f, 1f)
                }
                .clip(menuShape).then(menuGlass ?: Modifier.background(menuBg).border(1.dp, Color.White.copy(alpha = .15f), menuShape))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .fadingVerticalScroll()
                // Duo's insets: the top matches Folio's (keep 18dp = 9dp here + 9dp row padding), the
                // bottom is ~25% deeper (22.5dp = 13.5dp here + 9dp row padding).
                .padding(top = 9.dp, bottom = 13.5.dp)) {
                openPanel?.let { open ->
                    MenuRow(stringResource(R.string.app_panel), Icons.Rounded.ViewAgenda, tag = "menu-app-panel", minHeight = 42.dp, verticalPadding = 9.dp) { onDismiss(); open(app) }
                }
                // The icon's own gestures, so each one can be run without the gesture itself.
                iconActions.forEach { (label, run) ->
                    MenuRow(label, Icons.Rounded.TouchApp, minHeight = 42.dp, verticalPadding = 9.dp) { onDismiss(); run() }
                }
                if (lockedBy != null) {
                    Text(lockedBy, color = Color.Black.copy(alpha = .65f), fontSize = FolioType.FOOTNOTE.sp,
                        modifier = Modifier.padding(horizontal = FolioSpace.LARGE.dp, vertical = FolioSpace.MEDIUM.dp))
                } else {
                MenuRow(stringResource(R.string.edit_home_screen), Icons.Rounded.AppRegistration, minHeight = 42.dp, verticalPadding = 9.dp) { onMove() }
                onEditIcon?.let { editIcon ->
                    MenuRow(stringResource(R.string.edit_icon), Icons.Rounded.Palette, tag = "menu-edit-icon", minHeight = 42.dp, verticalPadding = 9.dp) { editIcon() }
                }
                if ((LocalBadgeCounts.current[BadgeKey.of(app)] ?: 0) > 0 && LocalIconLook.current.badges != BadgeStyle.OFF) {
                    val activity = androidx.activity.compose.LocalActivity.current as? MainActivity
                    MenuRow(stringResource(R.string.clear_badge), Icons.Rounded.NotificationsOff, minHeight = 42.dp, verticalPadding = 9.dp) {
                        activity?.let { BadgeClears.clear(app.packageName, it.latestNotifications, app.user) }
                        // A badge the warehouse holds is cleared the same way: remember what it showed,
                        // so it stays away until the app's own total rises past it. A profile copy keeps
                        // its tally, so only the bare package's count is remembered here.
                        if (BadgeKey.of(app) == app.packageName) SamsungBadges.noteCleared(app.packageName)
                        onDismiss()
                    }
                }
                // A shortcut exists only as this icon, so removing it deletes it (like iOS's "Delete Bookmark").
                val removeApp = onRemoveApp.takeIf { onHome && !app.isShortcut }
                MenuRow(when { folderActions != null -> stringResource(R.string.remove)
                    app.isShortcut -> stringResource(R.string.delete_shortcut); removeApp != null -> stringResource(R.string.remove_app)
                    onHome -> stringResource(R.string.remove_from_home); else -> stringResource(R.string.add_to_home) },
                    if (onHome || app.isShortcut) Icons.Rounded.RemoveCircleOutline else Icons.Rounded.AddCircleOutline,
                    destructive = onHome || app.isShortcut, tag = "menu-remove-or-add", minHeight = 42.dp, verticalPadding = 9.dp) { removeApp?.invoke() ?: onAddOrRemove() }
                onDeleteApp?.takeIf { !onHome && !app.isShortcut }?.let {
                    MenuRow(stringResource(R.string.delete_app), Icons.Rounded.DeleteOutline, destructive = true, tag = "menu-delete-app", minHeight = 42.dp, verticalPadding = 9.dp) { it() }
                }
                }
                // Duo keeps the menu short: four rows. Hide and Widgets, and the folder's own rows in a folder.
                if (folderActions != null) folderActions()
                else {
                    MenuRow(if (hidden) stringResource(R.string.show_in_app_library) else stringResource(R.string.hide_from_app_library), if (hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, minHeight = 42.dp, verticalPadding = 9.dp) { onToggleHidden() }
                    onWidgets?.let { MenuRow(stringResource(R.string.widgets), Icons.Rounded.Widgets, minHeight = 42.dp, verticalPadding = 9.dp) { it() } }
                }
            }
            }
        }
    }
}

internal val LocalLightIconMenu = compositionLocalOf { false }

@Composable
internal fun MenuRow(label: String, icon: ImageVector? = null, bitmap: Bitmap? = null, destructive: Boolean = false,
    tag: String? = null,
    /** False dims the row and stops taps (a size this widget can't be). */
    enabled: Boolean = true,
    /** Non-null adds iOS's leading checkmark column to a choice: true shows the mark, false keeps the labels lined up. */
    checked: Boolean? = null,
    /** A menu that must survive the largest text lets a label wrap (A11Y-12); the app icon's menu keeps one line. */
    maxLines: Int = 1,
    /** The row's minimum height and vertical padding; the long-press app menu passes Duo's tighter pitch (42dp / 9dp). */
    minHeight: Dp = 48.dp,
    verticalPadding: Dp = FolioSpace.MEDIUM.dp,
    onClick: () -> Unit) {
    val light = LocalLightIconMenu.current
    val ink = if (light) {
        if (destructive) Color(0xFFB5262D) else Color.Black
    } else if (destructive) FolioColors.RedOnDark else Color.White
    val tint = if (enabled) ink else ink.copy(alpha = .35f)
    Row(Modifier.fillMaxWidth().heightIn(min = minHeight).clickable(enabled = enabled, onClick = onClick)
        .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        .then(if (checked != null) Modifier.semantics { selected = checked } else Modifier)
        .padding(horizontal = 30.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically) {
        if (checked != null) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.CenterStart) {
                if (checked) Icon(Icons.Rounded.Check, null, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
        val glyph: @Composable () -> Unit = {
            when {
                bitmap != null -> Image(bitmap.asImageBitmap(), null, Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)))
                icon != null -> Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                light -> Icon(Icons.Rounded.Bolt, null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        if (light) {
            Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) { glyph() }
            Spacer(Modifier.width(10.dp))
        }
        Text(label, color = tint, fontSize = FolioType.BODY.sp, fontWeight = FontWeight.Normal,
            fontFamily = if (light) FolioFonts.Text else null, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        if (!light) {
            Spacer(Modifier.width(10.dp))
            glyph()
        }
    }
}

@Composable
internal fun MenuDivider() = HorizontalDivider(color = (if (LocalLightIconMenu.current) Color.Black else Color.White).copy(alpha = .1f), thickness = .5.dp)

/** Rename an app: the typed name replaces the label everywhere, and an empty field puts Android's name back. */
@Composable
internal fun RenameAppAlert(app: AppEntry, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var name by remember(app.id) { mutableStateOf(if (app.label == app.systemLabel) "" else app.label) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(app.id) { runCatching { focus.requestFocus() } }
    // Folio's alert is always dark, like its sheets, so the field's ink is white rather than the system's.
    val ink = Color.White
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_app)) },
        text = {
            Column {
                Text(stringResource(R.string.leave_it_empty_to_use_s_again, app.systemLabel), fontSize = FolioType.FOOTNOTE.sp)
                androidx.compose.foundation.text.BasicTextField(name, { name = it.takeAppName() },
                    Modifier.padding(top = FolioSpace.MEDIUM.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(ink.copy(alpha = .08f)).padding(horizontal = FolioSpace.COMPACT.dp, vertical = FolioSpace.COMPACT.dp)
                        .focusRequester(focus).testTag("app-name"),
                    singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FolioFonts.Text, color = ink, fontSize = FolioType.BODY.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(ink),
                    decorationBox = { field ->
                        Box {
                            // The app's own name as a hint, so an empty field doesn't look like a blank row.
                            if (name.isEmpty()) Text(app.systemLabel, color = ink.copy(alpha = .4f), fontSize = FolioType.BODY.sp)
                            field()
                        }
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onRename(name) }))
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onRename(name) }) { Text(stringResource(R.string.done)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
// The buttons stay Material's TextButton: Folio's AlertDialog restyles them itself, the way its other alerts do.
}

/** Reduce Motion with the motion pass: the menu fades out over this long instead of going back into the icon. */
private const val MENU_FADE_MS = 150
