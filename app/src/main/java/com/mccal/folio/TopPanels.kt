@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mccal.folio

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.dismiss
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter


/**
 * Folio's pull-down shade: Control Center alone since 27.b.8.7.53 (Notification Center was removed; notifications are the system's, and
 * the caller opens the system shade for them instead). [progress] is the shared overlay animation (0 closed … 1 open); the launcher
 * behind blurs with the same value.
 */
@Composable
internal fun TopPanels(panel: ShadePanel?, progress: () -> Float, status: DeviceStatus, onClose: () -> Unit,
    onSystemPanel: (ShadePanel) -> Unit,
    ccControls: List<String> = CcControl.DEFAULTS, onCcControls: (List<String>) -> Unit = {},
    ccLayout: CcSavedLayout? = null, onCcLayout: (CcSavedLayout?) -> Unit = {},
    ccSize: PanelSize = PanelSize.STANDARD, ccCentered: Boolean = false, ccLeft: Boolean = false, ccLook: CcLook = CcLook.CLEAR,
    ccOptions: CcOptions = CcOptions(),
    focusModes: List<FocusMode> = emptyList(), activeFocus: String? = null, onFocus: (String?) -> Unit = {}) {
    val open = panel == ShadePanel.QUICK_SETTINGS
    // Each way out notes its reason in the bug-report trail first, so a panel that closes by itself says why.
    val closeBy: (PanelClose) -> Unit = { why -> Diagnostics.panelClosed(panel, why); onClose() }
    OverlayBackHandler(open) { closeBy(PanelClose.BACK) }
    val pageBack = remember { CcPageBack() }
    // The swipe up that closes the panel pulls it with the finger; a panel opened again starts from rest.
    val pull = remember { PanelPull() }
    LaunchedEffect(open) { if (open) pull.reset() }
    val pullGesture = rememberPanelPull(pull, pageBack) { closeBy(PanelClose.SWIPE_UP) }
    var shown by remember { mutableStateOf<ShadePanel?>(null) }
    if (open) shown = panel
    val current = shown ?: return
    if (!open && progress() <= 0.001f) { shown = null; return }
    val lift = with(LocalDensity.current) { 28.dp.toPx() }
    val config = LocalConfiguration.current
    val wide = config.fitsRegularHomeLayout()

    // Clear glass is as light as the backdrop allows: how bright the backdrop picture is sets the dim and the tiles (the tone eases between values).
    val backdrop = LocalShadeBackdropImage.current
    val targetTone = androidx.compose.runtime.remember(backdrop, ccLook) {
        if (ccLook == CcLook.CLEAR && backdrop != null) {
            ccClearTone(ccBrightness(IntArray(backdrop.width * backdrop.height).also { backdrop.readPixels(it) }), dimScale = 1f)
        } else CC_DEFAULT_TONE
    }
    val toneSpec = androidx.compose.animation.core.tween<Float>(220)
    val dimNow by androidx.compose.animation.core.animateFloatAsState(targetTone.dim, toneSpec, label = "panel dim")
    val blackNow by androidx.compose.animation.core.animateFloatAsState(targetTone.tileBlack, toneSpec, label = "tile black")
    val whiteNow by androidx.compose.animation.core.animateFloatAsState(targetTone.tileWhite, toneSpec, label = "tile white")
    val tone = androidx.compose.runtime.remember(dimNow, blackNow, whiteNow) { CcGlassTone(dimNow, blackNow, whiteNow) }

    // Scrim: tap or swipe up anywhere to close.
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress() * PanelPull.fade(pull.offset, size.height) }
        .then(if (LocalShadeBackdropImage.current != null || LocalShadeBackdropPending.current || (LocalShadeOverApps.current && !LocalShadeBackdropBlur.current)) Modifier else Modifier.background(FolioGlass.scrim))
        .then(if (open) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = { closeBy(PanelClose.TAP_OUTSIDE) })
            .then(pullGesture) else Modifier)
        .testTag("top-panel-scrim")) {
        // Where the backdrop is a picture (over an app that cannot blur its window, or Home behind a panel): the picture, blurred once, fades in
        // under a dim. Over an app with no picture yet or none possible, Folio's frosted glass stands in.
        val picture = LocalShadeBackdropImage.current
        val fadeIn by androidx.compose.animation.core.animateFloatAsState(if (picture != null) .94f else 0f, androidx.compose.animation.core.tween(160), label = "backdrop picture")
        // The picture is taken after the panel has begun to open: until it exists the frosted glass holds the place, so the tiles never sit on sharp Home.
        val standIn = shadeStandInAlpha(LocalShadeBackdropPending.current, picture != null, fadeIn)
        if (standIn > 0f) FrostedBackdrop(LocalWallpaperTone.current, Modifier.fillMaxSize().graphicsLayer { alpha = standIn })
        if (picture != null) {
            androidx.compose.foundation.Image(picture, null, Modifier.fillMaxSize().graphicsLayer { alpha = fadeIn },
                contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = tone.dim)))
        } else if (LocalShadeOverApps.current && !LocalShadeBackdropBlur.current) {
            FrostedBackdrop(LocalWallpaperTone.current, Modifier.fillMaxSize().graphicsLayer { alpha = .86f })
        }
    }

    // Half folded, Control Center moves off the hinge like iPhone Duo's controls.
    val hinge = LocalHinge.current?.takeIf { it.active }
    CompositionLocalProvider(LocalWindowHinge provides LocalHinge.current, LocalHinge provides hinge, LocalCcLook provides ccLook, LocalCcTone provides tone, LocalPanelPull provides pull) {
    FoldAvoidingBox(Modifier.windowInsetsPadding(WindowInsets.folioSafeTop).navigationBarsPadding().padding(start = FolioSpace.LARGE.dp, end = FolioSpace.LARGE.dp, top = FolioSpace.XXL.dp, bottom = FolioSpace.MEDIUM.dp),
        contentAlignment = when {
            wide && ccCentered -> Alignment.TopCenter
            wide && ccLeft -> Alignment.TopStart
            else -> Alignment.TopEnd
        }) {
        // Control Center is a compact fixed grid (like iPad) so it isn't oversized.
        // A compact Control Center slides in from the side it sits on and back to it when it closes (the same progress runs both ways); in the
        // middle, or without the compact panel, it grows from its corner as before. Reduce Motion keeps the corner's fade alone.
        val slideReduce = LocalReduceMotion.current
        val slideRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        val slideSign = (if (ccCentered) 0f else if (ccLeft) -1f else 1f) * (if (slideRtl) -1f else 1f)
        val slideCompact = ccOptions.compact && wide && !slideReduce && slideSign != 0f
        val panelModifier = Modifier.widthIn(max = if (ccOptions.compact && wide) CC_COMPACT_WIDTH_DP.dp else Dp.Infinity) // Control Center fills the window; its grid sets its own width
            .fillMaxWidth()
            // Taps on gaps inside the panel must not fall through to the scrim and close it. Control Center's own margins (beside and around the grid) are
            // the exception: a tap there closes it, as a tap outside does; the grid and the page strip take their own taps (see ControlCenter).
            .pointerInput(current) { detectTapGestures(onTap = { _: androidx.compose.ui.geometry.Offset -> closeBy(PanelClose.TAP_OUTSIDE) }) }
            // A swipe up that starts in Control Center's margins is the same swipe as one under it (it used to count as a tap there and close the panel from any page).
            .then(if (open) pullGesture else Modifier)
            .graphicsLayer {
                val p = progress()
                val pulled = pull.offset
                // Control Center grows out of the corner it was pulled from; it fades only as it closes, not in a back preview.
                alpha = OverlayBack.unpreviewed(p) * PanelPull.fade(pulled, size.height)
                if (slideCompact) {
                    translationX = slideSign * (size.width + 48.dp.toPx()) * (1f - p)
                    translationY = pulled
                } else {
                    translationY = -lift * (1f - p) + pulled
                    scaleX = .92f + .08f * p; scaleY = scaleX
                    transformOrigin = TransformOrigin(1f, 0f)
                }
            }
        androidx.compose.animation.AnimatedContent(current, Modifier.fillMaxWidth(), transitionSpec = {
            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200))
                .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)))
                .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
        }, contentAlignment = Alignment.TopStart, label = "panel switch") {
            Box(Modifier.fillMaxWidth(), contentAlignment = when {
                wide && ccCentered -> Alignment.TopCenter
                wide && ccLeft -> Alignment.TopStart
                else -> Alignment.TopEnd
            }) {
                ControlCenter(panelModifier, status, ccControls, onCcControls, ccSize, ccOptions, wide, onClose, focusModes, activeFocus, onFocus, panelOpen = open, pageBack = pageBack, ccLayout = ccLayout, onCcLayout = onCcLayout) { onSystemPanel(ShadePanel.QUICK_SETTINGS) }
            }
        }
    }
    }
}

/** True while the panels are drawn over another app from the gestures service rather than on Home: no dialogs, no typing, no fold information. */
internal val LocalShadeOverApps = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Whether the window behind the panels is really blurred (the phone allows it and Settings › Blur is on); over an app without it the dim is stronger. */
internal val LocalShadeBackdropBlur = androidx.compose.runtime.staticCompositionLocalOf { true }

/** The shrunk, blurred picture of the app behind the panels, when one could be taken; null draws Folio's frosted glass instead. */
internal val LocalShadeBackdropImage = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.ui.graphics.ImageBitmap?> { null }

/**
 * True from the moment a panel starts opening on Home until the blurred picture behind it exists (or cannot be made). The picture is
 * taken after the panel has begun to open, so for a few frames the tiles would sit on sharp Home and the blur would arrive after them:
 * while this is true the frosted glass stands in, and hands over to the picture as it fades in ([shadeStandInAlpha]).
 */
internal val LocalShadeBackdropPending = androidx.compose.runtime.staticCompositionLocalOf { false }

/** How strong the frosted stand-in is while it holds the place of the picture; the same as over an app, where it is all there is. */
internal const val SHADE_STAND_IN_ALPHA = .86f

/**
 * The stand-in's strength: full while the picture is pending, then eased out as the picture fades in ([fade] runs 0 to
 * [fadeEnd]), so the hand-over is one continuous change with no step at the moment the picture arrives. Nothing when there is neither.
 */
internal fun shadeStandInAlpha(pending: Boolean, hasPicture: Boolean, fade: Float, fadeEnd: Float = .94f): Float = when {
    pending -> SHADE_STAND_IN_ALPHA
    hasPicture -> SHADE_STAND_IN_ALPHA * (1f - (fade / fadeEnd).coerceIn(0f, 1f))
    else -> 0f
}

/** How Notification Center sits on a wide screen: filling it with the clock beside the list, a card under the corner pulled from, or beside Control Center. */
enum class NcLayout(@androidx.annotation.StringRes val label: Int) {
    FULL_SCREEN(R.string.nc_layout_full), CARD(R.string.nc_layout_card), SIDE_BY_SIDE(R.string.nc_layout_both)
}

/** Control Center size choice (the largest a small control can be). */
enum class PanelSize(@androidx.annotation.StringRes val label: Int, val cell: Dp) {
    SMALL(R.string.small, 50.dp), COMPACT(R.string.compact, 58.dp), STANDARD(R.string.standard, 66.dp), LARGE(R.string.large, 76.dp), EXTRA_LARGE(R.string.extra_large, 88.dp)
}

/**
 * How Control Center's tiles are drawn (McCal 25 Oct 2026, from the Lab's options A to C): Clear glass is see-through with a bright edge
 * (3.5:1 for white text on the Lab's backdrop, so best on a dark wallpaper), Frosted gives them dark smoky tiles with no plate behind (about 9:1), Solid is the
 * opaque look it had before (10.6:1).
 */
enum class CcLook(@androidx.annotation.StringRes val label: Int) { CLEAR(R.string.cc_look_clear), FROSTED(R.string.cc_look_frosted), SOLID(R.string.cc_look_solid) }

internal val LocalCcLook = androidx.compose.runtime.compositionLocalOf { CcLook.CLEAR }

/** What Clear glass uses over the backdrop at hand (its dim and its tiles), worked out from how bright the backdrop is; see [ccClearTone]. */
private val LocalCcTone = androidx.compose.runtime.staticCompositionLocalOf { CC_DEFAULT_TONE }

/** The page a swipe up goes back to from page [current] (in the order of the pages), or null on the first, where the same swipe closes the panel. */
internal fun ccBackTarget(current: Int): Int? = if (current > 0) current - 1 else null

/** What a swipe up in the empty space under the controls does: end editing, go back a page, or (on the first page, not editing) close the panel. */
internal sealed interface CcSwipeUp {
    object StopEditing : CcSwipeUp
    data class GoBack(val page: Int) : CcSwipeUp
    object Close : CcSwipeUp
}

internal fun ccSwipeUp(editing: Boolean, current: Int): CcSwipeUp =
    if (editing) CcSwipeUp.StopEditing else ccBackTarget(current)?.let { CcSwipeUp.GoBack(it) } ?: CcSwipeUp.Close

/**
 * Lets the scrim behind the panels ask Control Center to go back a page before it closes the panel: a swipe up that starts in the
 * empty space under the controls lands on the scrim, not on the pager, and used to close the panel from the Media and Connectivity pages.
 */
internal class CcPageBack {
    var back: (() -> Boolean)? = null
    /** True if Control Center took the swipe by going back a page. */
    fun goBack(): Boolean = back?.invoke() == true
}

/** One page of Control Center: Controls pages are numbered from 0 when the controls need more than one. */
internal data class CcPageSpec(val page: CcPage, val index: Int)

/** The pages in order, as the pager and the strip both read them: [controlsPages] Controls pages, then [extra] (see [ccExtraPages]). */
internal fun ccPageSpecs(controlsPages: Int, extra: List<CcPage>): List<CcPageSpec> = List(controlsPages) { CcPageSpec(CcPage.CONTROLS, it) } + extra.map { CcPageSpec(it, 0) }

private val CcLook.tile: Color
    @Composable get() = when (this) {
        CcLook.CLEAR -> {
            // The tile's black and white fills as one color: black first, then white over it (see CcGlassTone).
            val t = LocalCcTone.current
            val alpha = 1f - (1f - t.tileBlack) * (1f - t.tileWhite)
            val gray = if (alpha > 0f) t.tileWhite / alpha else 1f
            Color(gray, gray, gray, alpha)
        }
        CcLook.FROSTED -> FolioGlass.frostedTile
        CcLook.SOLID -> FolioGlass.module
    }
/** A round toggle at rest: Solid keeps the lighter disc it always had on its dark modules. */
private val CcLook.toggleOff: Color @Composable get() = if (this == CcLook.SOLID) Color.White.copy(alpha = .16f) else tile
private val CcLook.edge: androidx.compose.foundation.BorderStroke get() = when (this) {
    CcLook.CLEAR -> androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.White.copy(alpha = .42f), Color.White.copy(alpha = .12f))))
    CcLook.FROSTED -> androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .14f))
    CcLook.SOLID -> FolioGlass.edge
}

/** Small (1×1) controls the user can add, remove and order. */
internal enum class CcControl(@androidx.annotation.StringRes val label: Int) {
    ROTATION(R.string.rotation_lock), DND(R.string.do_not_disturb), FLASHLIGHT(R.string.flashlight), CAMERA(R.string.camera), TIMER(R.string.timer),
    ALARM(R.string.alarm), CALCULATOR(R.string.calculator), SCREENSHOT(R.string.screenshot), LOCK(R.string.lock_screen), WALLET(R.string.wallet),
    NOTES(R.string.notes), HOTSPOT(R.string.hotspot), BATTERY_SAVER(R.string.battery_saver), SETTINGS(R.string.settings), SYSTEM(R.string.android_quick_settings),
    // Apple's other tiles that open a system page or app without any special permission.
    CAST(R.string.screen_mirroring), DISPLAY(R.string.display), ACCESSIBILITY(R.string.accessibility), RECORDER(R.string.recorder), LOCATION(R.string.location), VPN(R.string.vpn),
    // Tiles that show a value and step through it on a tap (see [CcValue]), or switch something Android keeps behind a permission (see [DeviceControls]).
    SOUND_MODE(R.string.sound_mode), SCREEN_TIMEOUT(R.string.screen_timeout), NIGHT_LIGHT(R.string.night_light);

    companion object {
        val DEFAULTS = listOf(ROTATION, DND, FLASHLIGHT, CAMERA, TIMER, CALCULATOR, SCREENSHOT, SYSTEM).map { it.name }
        val WALLETS = listOf("com.google.android.apps.walletnfcrel", "com.samsung.android.spay")
        val NOTE_APPS = listOf("com.samsung.android.app.notes", "com.google.android.keep")
    }
}

private fun CcControl.icon(): ImageVector = when (this) {
    CcControl.ROTATION -> Icons.Rounded.ScreenLockRotation
    CcControl.DND -> Icons.Rounded.DarkMode
    CcControl.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    CcControl.CAMERA -> Icons.Rounded.PhotoCamera
    CcControl.TIMER -> Icons.Rounded.Timer
    CcControl.ALARM -> Icons.Rounded.Alarm
    CcControl.CALCULATOR -> Icons.Rounded.Calculate
    CcControl.SCREENSHOT -> Icons.Rounded.Screenshot
    CcControl.LOCK -> Icons.Rounded.Lock
    CcControl.WALLET -> Icons.Rounded.Wallet
    CcControl.NOTES -> Icons.Rounded.EditNote
    CcControl.HOTSPOT -> Icons.Rounded.WifiTethering
    CcControl.BATTERY_SAVER -> Icons.Rounded.BatterySaver
    CcControl.SETTINGS -> Icons.Rounded.Settings
    CcControl.SYSTEM -> Icons.Rounded.Tune
    CcControl.CAST -> Icons.Rounded.Cast
    CcControl.DISPLAY -> Icons.Rounded.BrightnessMedium
    CcControl.ACCESSIBILITY -> Icons.Rounded.Accessibility
    CcControl.RECORDER -> Icons.Rounded.Mic
    CcControl.LOCATION -> Icons.Rounded.LocationOn
    CcControl.VPN -> Icons.Rounded.VpnKey
    CcControl.SOUND_MODE -> Icons.Rounded.NotificationsActive
    CcControl.SCREEN_TIMEOUT -> Icons.Rounded.Timelapse
    CcControl.NIGHT_LIGHT -> Icons.Rounded.WbTwilight
}

/**
 * What a control shows beyond its icon and name: a [caption] for the value it holds (Ring, 30s) and an [icon] when the picture follows
 * that value. Controls that only do one thing have none ([CcValue.NONE]). Drawn under the icon on a one-cell tile and beside the name on a wide one.
 */
internal data class CcValue(val icon: ImageVector? = null, val caption: String? = null) {
    companion object { val NONE = CcValue() }
}

@Composable
private fun ControlCenter(modifier: Modifier, status: DeviceStatus, controlNames: List<String>, onControls: (List<String>) -> Unit,
    size: PanelSize, ccOptions: CcOptions, wide: Boolean, onClose: () -> Unit,
    focusModes: List<FocusMode>, activeFocus: String?, onFocus: (String?) -> Unit, panelOpen: Boolean = true, pageBack: CcPageBack? = null, onSwitch: ((ShadePanel) -> Unit)? = null, reserveSwitchRow: Boolean = false, ccLayout: CcSavedLayout? = null, onCcLayout: (CcSavedLayout?) -> Unit = {}, onSystem: () -> Unit) {
    val context = LocalContext.current
    // Every way out notes its reason in the bug-report trail first (see Diagnostics.panelClosed).
    val closeFor: (PanelClose) -> Unit = { why -> Diagnostics.panelClosed(ShadePanel.QUICK_SETTINGS, why); onClose() }
    val controls = remember { DeviceControls(context) }
    DisposableEffect(controls) { controls.start(); onDispose { controls.stop() } }
    val open = { intent: Intent -> closeFor(PanelClose.CONTROL); runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; Unit }
    // Starts the first intent a phone has an app for, and says so when none opens: a tap that silently does nothing reads as broken (#554).
    // Starting and catching is the check, because `resolveActivity` can't see another app's activities without a <queries> entry.
    val openFirst = { label: Int, intents: List<Intent> ->
        closeFor(PanelClose.CONTROL)
        val opened = intents.any { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
        if (!opened) FolioNotice.show(context, context.getString(R.string.folio_couldn_t_open_1_s_on_this_phone, context.getString(label)))
    }
    fun launchFirst(packages: List<String>) = packages.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
    fun available(control: CcControl) = when (control) {
        CcControl.WALLET -> launchFirst(CcControl.WALLETS) != null
        CcControl.NOTES -> launchFirst(CcControl.NOTE_APPS) != null
        CcControl.FLASHLIGHT -> controls.hasTorch
        else -> true
    }
    val chosen = remember(controlNames) { controlNames.mapNotNull { n -> CcControl.entries.firstOrNull { it.name == n } } }.filter(::available)
    val edit = remember { HomeEditMode() }
    // Moving controls (FeatureGate.CC_REORDER): while it is shut, edit mode only adds and removes, as before.
    val reorder = if (FeatureGate.CC_REORDER.isOpen(context)) remember { CcReorderState() } else null
    // What this edit session changed, so Undo can take it back a step at a time (a drag, a resize, a remove, an add, a reset). It ends with the session.
    var history by remember { mutableStateOf(CcEditHistory()) }
    val editView = androidx.compose.ui.platform.LocalView.current
    val record = { history = history.push(CcEditState(controlNames, ccLayout)) }
    val changeControls: (List<String>) -> Unit = { next -> record(); onControls(next) }
    val changeLayout: (List<CcSlot>, Int, Boolean) -> Unit = { next, columns, focus -> record(); onCcLayout(CcSavedLayout(columns, next, focus)) }
    val undoEdit = {
        history.pop()?.let { (before, rest) ->
            history = rest
            if (before.controls != controlNames) onControls(before.controls)
            if (before.layout != ccLayout) onCcLayout(before.layout)
            editView.announceForAccessibility(context.getString(R.string.cc_undone))
        }
        Unit
    }
    LaunchedEffect(edit.active) { history = CcEditHistory() }
    val moveControl: (String, String) -> Unit = { moving, target -> changeControls(ccMoveControl(controlNames, moving, target)) }
    SafeBackHandler(edit.active) { edit.stop() }
    // Pages that would repeat the first are left out, Now Playing is a slim row while nothing plays and the battery ring stands apart from the dots (FeatureGate.CC_PAGES_DEDUPE).
    val dedupe = remember { FeatureGate.CC_PAGES_DEDUPE.isOpen(context) }
    // The deeper settings (FeatureGate.CC_SETTINGS_V2): until the gate opens the options are the defaults, so nothing below changes.
    val v2 = remember { FeatureGate.CC_SETTINGS_V2.isOpen(context) }
    val options = if (v2) ccOptions else CcOptions()
    // "Edit controls" in Settings opens the panel in edit mode, on the first page.
    val editRequested = remember { v2 && CcEditRequest.take() }
    val closeScope = rememberCoroutineScope()

    fun isOn(control: CcControl) = when (control) {
        CcControl.ROTATION -> controls.rotationLocked
        CcControl.DND -> controls.dndOn
        CcControl.FLASHLIGHT -> controls.torchOn
        CcControl.BATTERY_SAVER -> controls.powerSaveOn
        CcControl.NIGHT_LIGHT -> controls.nightLightOn
        CcControl.SOUND_MODE -> controls.ringer != AudioManager.RINGER_MODE_NORMAL
        else -> false
    }
    // The value a tile holds, read while composing so it follows the phone (the ringer and the timeout are re-read when they change).
    fun valueOf(control: CcControl): CcValue = when (control) {
        CcControl.SOUND_MODE -> when (controls.ringer) {
            AudioManager.RINGER_MODE_SILENT -> CcValue(Icons.Rounded.NotificationsOff, context.getString(R.string.ringer_silent))
            AudioManager.RINGER_MODE_VIBRATE -> CcValue(Icons.Rounded.Vibration, context.getString(R.string.ringer_vibrate))
            else -> CcValue(Icons.Rounded.NotificationsActive, context.getString(R.string.ringer_ring))
        }
        CcControl.SCREEN_TIMEOUT -> CcValue(null, ccTimeoutLabel(controls.screenTimeoutMs).let { (n, minutes) ->
            if (n == 0) "" else if (n < 0) context.getString(R.string.timeout_never) else context.getString(if (minutes) R.string.timeout_minutes else R.string.timeout_seconds, n) })
        else -> CcValue.NONE
    }
    fun accent(control: CcControl) = when (control) {
        CcControl.ROTATION -> AccentRed
        CcControl.DND -> AccentPurple
        CcControl.BATTERY_SAVER -> AccentOrange
        CcControl.SOUND_MODE -> AccentRed
        CcControl.NIGHT_LIGHT -> AccentOrange
        else -> Color.White
    }
    fun runNow(control: CcControl) {
        when (control) {
            CcControl.ROTATION -> if (!controls.toggleRotationLock()) open(controls.writeSettingsIntent())
            CcControl.DND -> if (!controls.toggleDnd()) open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            CcControl.FLASHLIGHT -> controls.toggleTorch()
            CcControl.CAMERA -> open(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            CcControl.TIMER -> openFirst(R.string.timer, listOf(Intent(AlarmClock.ACTION_SHOW_TIMERS), Intent(AlarmClock.ACTION_SHOW_ALARMS)))
            CcControl.ALARM -> openFirst(R.string.alarm, listOf(Intent(AlarmClock.ACTION_SHOW_ALARMS)))
            CcControl.CALCULATOR -> {
                val calc = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
                val target = if (calc.resolveActivity(context.packageManager) != null) calc else {
                    listOf("com.google.android.calculator", "com.sec.android.app.popupcalculator", "com.android.calculator2")
                        .firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) } ?: calc
                }
                open(target)
            }
            // Close first so the panel isn't in the screenshot.
            // (A main-thread post, not a composition scope: the panel leaves composition as it closes.)
            CcControl.SCREENSHOT -> { closeFor(PanelClose.CONTROL); android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (!SystemShadeAccessibilityService.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT))
                    FolioNotice.show(context, context.getString(R.string.needs_accessibility_service)) }, 450) }
            CcControl.LOCK -> { closeFor(PanelClose.CONTROL); if (!SystemShadeAccessibilityService.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)) onSystem() }
            CcControl.WALLET -> launchFirst(CcControl.WALLETS)?.let(open)
            CcControl.NOTES -> launchFirst(CcControl.NOTE_APPS)?.let(open)
            CcControl.HOTSPOT -> open(Intent("android.settings.TETHER_SETTINGS").takeIf { it.resolveActivity(context.packageManager) != null }
                ?: Intent(Settings.ACTION_WIRELESS_SETTINGS))
            CcControl.BATTERY_SAVER -> open(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            CcControl.SETTINGS -> open(Intent(Settings.ACTION_SETTINGS))
            CcControl.SYSTEM -> { closeFor(PanelClose.CONTROL); onSystem() }
            CcControl.CAST -> openFirst(R.string.screen_mirroring, listOf(Intent(Settings.ACTION_CAST_SETTINGS)))
            CcControl.DISPLAY -> open(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            CcControl.ACCESSIBILITY -> open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            CcControl.RECORDER -> openFirst(R.string.recorder, listOf(Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)))
            CcControl.LOCATION -> open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            CcControl.VPN -> open(Intent(Settings.ACTION_VPN_SETTINGS))
            CcControl.SOUND_MODE -> if (!controls.cycleRinger()) open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            CcControl.SCREEN_TIMEOUT -> if (!controls.cycleScreenTimeout()) open(controls.writeSettingsIntent())
            // Switches Night Light itself when Folio has been given the secure-settings permission (one adb grant, as the System Bridge does); otherwise opens its page.
            CcControl.NIGHT_LIGHT -> if (!controls.toggleNightLight()) openFirst(R.string.night_light, listOf(Intent("android.settings.NIGHT_DISPLAY_SETTINGS"), Intent(Settings.ACTION_DISPLAY_SETTINGS)))
        }
    }

    fun run(control: CcControl) {
        runNow(control)
        // After the tile's own press and haptic, not instead of them.
        if (ccClosesAfterTap(control, options)) closeScope.launch { delay(CC_CLOSE_AFTER_MS); closeFor(PanelClose.AFTER_TOGGLE) }
    }

    var panelBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // The gallery card, when it has to stand low, asks the panel to shrink out of its way; it glides there and comes back (a snap with reduced motion).
    var galleryFit by remember { mutableFloatStateOf(1f) }
    val fitNow by androidx.compose.animation.core.animateFloatAsState(galleryFit, if (LocalReduceMotion.current) androidx.compose.animation.core.snap() else FolioMotion.spring<Float>(FolioMotion.Glide), label = "gallery fit") // english-only
    // The editor on a wide window (FeatureGate.CC_TWO_PANE): the panel on the left and "Add a Control" as a list beside it (CcTwoPane.kt) instead of the floating card.
    val twoPaneGate = remember { FeatureGate.CC_TWO_PANE.isOpen(context) }
    val addFeed = remember { CcAddPaneFeed() }
    // The panel keeps the columns it has outside the editor, so the pane must be wide enough for them at the touch size; if not, the editor stays one pane.
    val keepColumnsMin = { containerDp: Float, heightDp: Float? ->
        val cell = (size.cell + if (wide) 8.dp else 0.dp).value
        val columns = controlCenterGrid(containerDp, heightDp, chosen.size, focusModes.isNotEmpty(), cell, FolioTouch.MIN.toFloat(), (FolioSpace.LARGE * 2).toFloat(), options.rail).columns
        controlCenterMinPanelDp(columns, cell, FolioTouch.MIN.toFloat(), (FolioSpace.LARGE * 2).toFloat())
    }
    CcTwoPaneHost(modifier, edit.active && twoPaneGate, addFeed, keepColumnsMin) { twoPane, panelSize ->
    BoxWithConstraints(panelSize.testTag("control-center").semantics { isTraversalGroup = true; traversalIndex = 0f }
        .graphicsLayer { scaleX = fitNow; scaleY = fitNow; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 0f) }.onGloballyPositioned { panelBounds = it.boundsInWindow() }) {
        val sizeCell = size.cell + if (wide) 8.dp else 0.dp
        val tall = if (maxHeight == Dp.Infinity) null else maxHeight.value
        // Fills the window: 4, 6 or 8 columns by the width, cells near the size chosen; the page strip at the edge on a wide panel, under the grid on a narrow one.
        val gridFor = { minColumns: Int -> controlCenterGrid(maxWidth.value, tall, chosen.size, focusModes.isNotEmpty(), sizeCell.value, FolioTouch.MIN.toFloat(), (FolioSpace.LARGE * 2).toFloat(), options.rail, minColumns) }
        // In the editor's two panes the panel keeps the columns it has outside the editor, so the layout being edited is the one that is saved, as long as the tiles stay at the touch size.
        val keptColumns = twoPane?.let { controlCenterGrid(it.containerDp, tall, chosen.size, focusModes.isNotEmpty(), sizeCell.value, FolioTouch.MIN.toFloat(), (FolioSpace.LARGE * 2).toFloat(), options.rail).columns }
        val grid = keptColumns?.let(gridFor)?.takeIf { it.cellDp >= FolioTouch.MIN } ?: gridFor(4)
        val gap = grid.gapDp.dp
        val cols = grid.columns
        val cell = grid.cellDp.dp
        fun span(n: Int): Dp = cell * n + gap * (n - 1)
        val gridWidth = span(cols)
        val focusOn = focusModes.isNotEmpty()
        // What the header and the strip take; the rest is for the pages. Controls that do not fit go on another page, never into a scroll (PNL-1).
        // The switch, drawn once above both panels, has a row of its own above this header (reserveSwitchRow), which the pages give up room for.
        val chrome = FolioTouch.MIN.dp + gap + CC_PANEL_PAD_DP.dp * 2 + (if (grid.stripAtEdge || grid.stripInHeader) 0.dp else grid.stripDp.dp) +
            (if (reserveSwitchRow) PANEL_SWITCH_ROW_DP.dp + gap else 0.dp)
        val pagesAvailable = if (maxHeight == Dp.Infinity) null else (maxHeight - chrome).coerceAtLeast(cell)
        // With the Media page switched off the sliders move onto a Controls page instead of vanishing (they are never behind a preference).
        val plan = remember(cols, cell, gap, pagesAvailable, chosen.size, focusOn, options.mediaPage) { ccPlanControls(cols, cell.value, gap.value, pagesAvailable?.value, chosen.size, focusOn, options.mediaPage) }
        // A page is shown when the first cannot hold what it holds (the automatic hiding) and its switch is on.
        val neededPages = remember(plan, pagesAvailable, cell, gap, focusOn, dedupe) { ccExtraPages(plan, pagesAvailable?.value, cell.value, gap.value, focusOn, dedupe) }
        // Pages the first one has to give up (it ran out of room) and whose switch is on; the editor's grid needs those to be none.
        val neededShown = remember(neededPages, options.mediaPage, options.connectivityPage) { ccShownExtraPages(neededPages, options) }
        // Beside the grid the rail always lists the Media and Connectivity pages, as the Duo does.
        val extraPages = remember(neededPages, options.mediaPage, options.connectivityPage, grid.stripAtEdge) { ccRailExtraPages(neededPages, options, grid.stripAtEdge) }
        // The Control Center editor (FeatureGate.CC_EDITOR): when the modules fit, the Controls are places on a grid that can be rearranged, and a
        // window too short for all of it splits the grid into pages by rows (PNL-1: never a scroll); a held control dwelling at a page's edge is carried
        // to the next page. A window that cannot hold the modules at all (they moved to their own pages) keeps the ordered list.
        val editorOn = remember { FeatureGate.CC_EDITOR.isOpen(context) }
        val slotMode = editorOn && neededShown.isEmpty() && plan.focusOnFirst && plan.slidersOnFirst
        // The editor's places, and how many rows a page holds: the window's rows less the "Add a Control" row, kept free on every page so the pages
        // break in the same places whether or not the editor is open. The editor adds one empty row to drop into, which opens a page when the last is full.
        val slots = remember(ccLayout, cols, chosen, focusOn) { ccLayoutFor(ccLayout, cols, chosen.map { it.name }, focusOn) }
        val addRowHeight = if (slotMode) FolioTouch.MIN.dp + gap else 0.dp
        val slotPerPage = if (pagesAvailable == null) 40 else maxOf(3, minOf(ccRowsForWindow(LocalConfiguration.current.screenHeightDp.toFloat()), ccRowsThatFit((pagesAvailable - addRowHeight).value, cell.value, gap.value)))
        // Pages come only from overflow: the empty row never opens a page of its own, so a full last page has no spare row (as iOS, which has no empty page).
        val slotUsed = if (slotMode) maxOf(ccRowsUsed(slots), ccRowsUsed(ccDefaultLayout(cols, chosen.map { it.name }, focusOn))).coerceAtLeast(1) else 0
        val slotSpare = slotMode && edit.active && slotUsed - ccPageStarts(slots, slotPerPage, slotUsed).last() < slotPerPage
        val slotRows = slotUsed + (if (slotSpare) 1 else 0)
        val slotStarts = remember(slots, slotPerPage, slotRows, slotMode) { if (slotMode) ccPageStarts(slots, slotPerPage, slotRows) else listOf(0) }
        fun slotEnd(index: Int) = slotStarts.getOrNull(index + 1) ?: maxOf(slotRows, slotStarts[index] + 1)
        val pages = remember(plan, extraPages, slotMode, slotStarts.size) { ccPageSpecs(if (slotMode) slotStarts.size else plan.perPage.size, extraPages) }
        // The pager runs forward but its pages are in reverse (Controls at the last index): the first page is anchored at the bottom, the next ones come down from above,
        // and a swipe up past the first page has nowhere to go, so it closes the panel. (reverseLayout stopped the drag from following the finger.)
        // It opens on the first page, or on the page it was last left on (Open on), and always on the first when Settings asked for edit mode.
        val startPosition = remember { if (editRequested) 0 else ccStartPage(options.openOn, CcLastPage.page, pages) }
        val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = pages.lastIndex - startPosition) { pages.size }
        val firstIndex = pages.lastIndex
        val current = firstIndex - pager.currentPage // the page shown, in the order of [pages]
        // A different set of pages (another window, a fold, a font size) starts again on the first. With fewer pages shown the same count can hold other pages, so the pages themselves are the key.
        // (Not the first time: the pager was built on the page it should open on.)
        // (In the editor the number of Controls pages follows the layout, so that count is not part of the key: see the effect below.)
        val pagesSettled = remember { booleanArrayOf(false) }
        LaunchedEffect(if (slotMode) pages.filter { it.page != CcPage.CONTROLS } else if (dedupe || v2) pages else pages.size, slotMode) {
            if (!pagesSettled[0]) { pagesSettled[0] = true; return@LaunchedEffect }
            if (pager.currentPage != pages.lastIndex) pager.scrollToPage(pages.lastIndex)
        }
        // A move, an Undo or an add can open or close a Controls page in the editor. The pager counts its pages from the other end, so the page in view
        // is put back (never past the last Controls page), and the editing is not ended by the page number being read on the way.
        val reduceMotionNow = LocalReduceMotion.current
        val pageCountSeen = remember { intArrayOf(pages.size) }
        val logicalSeen = remember { intArrayOf(0) }
        SideEffect { if (pageCountSeen[0] == pages.size) logicalSeen[0] = firstIndex - pager.currentPage }
        LaunchedEffect(pages.size) {
            if (pageCountSeen[0] == pages.size) return@LaunchedEffect
            pageCountSeen[0] = pages.size
            if (!slotMode) return@LaunchedEffect
            val lastControls = pages.count { it.page == CcPage.CONTROLS } - 1
            val want = if (edit.active) minOf(logicalSeen[0], lastControls) else 0
            val index = pages.lastIndex - want
            // The same page kept in view is only the pager's count re-anchoring, which must not be seen; a page that is gone (an Undo, a move out of it) slides back to the one before.
            if (pager.currentPage != index) { if (want == logicalSeen[0] || reduceMotionNow) pager.scrollToPage(index) else pager.animateScrollToPage(index, animationSpec = FolioMotion.spring(FolioMotion.Sheet)) }
        }
        // The page in view is remembered for Open on: Last page used.
        LaunchedEffect(current, pages) { if (v2) CcLastPage.page = pages.getOrNull(current)?.page }
        LaunchedEffect(Unit) { if (editRequested) edit.start() }
        val pageScope = rememberCoroutineScope()
        val reduceMotion = LocalReduceMotion.current
        // Editing carries across the Controls pages (the gallery to add from is on the last); it ends on Media and Connectivity.
        LaunchedEffect(current, pages.getOrNull(current)?.page) {
            // A pager index past the new page count (a page just went away) is not a page the person went to.
            val shown = pages.getOrNull(current) ?: return@LaunchedEffect
            if (shown.page != CcPage.CONTROLS && pageCountSeen[0] == pages.size) edit.stop()
        }
        // Swipe away: an upward drag that the first page cannot use (there is no page before it) pulls the whole panel up with the finger. Past
        // CC_SWIPE_AWAY_DP, or with a quick flick up, it closes; otherwise it springs back on Quick. Not while editing, where a drag is for moving things.
        val closeLabel = stringResource(R.string.close)
        val pull = remember { PanelPull() }
        // Closing leaves the pull where it was while the panel fades out. Pulled open again in that time, this same panel is reused, so it starts from rest.
        LaunchedEffect(panelOpen) { if (ccSwipeAwayOnOpenChange(panelOpen, pull.offset) == 0f) pull.reset() }
        val swipeDensity = androidx.compose.ui.platform.LocalDensity.current
        // The connection below is made once, so it reads these through State: a new density (a fold, a display-size change) or a new onClose is seen at the next gesture.
        val swipeAwayPx by rememberUpdatedState(with(swipeDensity) { CC_SWIPE_AWAY_DP.dp.toPx() })
        val flickPx by rememberUpdatedState(with(swipeDensity) { CC_SWIPE_AWAY_FLICK_DP.dp.toPx() })
        val swipedAway by rememberUpdatedState { closeFor(PanelClose.SWIPE_UP) }
        val tick by rememberUpdatedState(androidx.compose.ui.platform.LocalHapticFeedback.current)
        val swipeConnection = remember(pager, edit, pull) {
            CcSwipeAwayConnection(pull, pageScope, onFirstPage = { pager.currentPage == pager.pageCount - 1 }, editing = { edit.active },
                thresholdPx = { swipeAwayPx }, flickPx = { flickPx }, close = { swipedAway() },
                tick = { tick.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) })
        }
        fun goTo(page: Int) { val index = firstIndex - page; pageScope.launch { if (reduceMotion) pager.scrollToPage(index) else pager.animateScrollToPage(index, animationSpec = FolioMotion.spring(FolioMotion.Sheet)) } }
        // A swipe up in the empty space under the controls reaches the scrim, which asks here first: from Media or Connectivity it goes back a page, and only the first page lets it close the panel.
        // Read when the swipe lands, not when it was last drawn: a swipe made while the page is still changing counts against the page it is changing to, and one made while editing ends the editing first.
        DisposableEffect(pageBack, pager, edit, firstIndex) {
            pageBack?.back = {
                when (val action = ccSwipeUp(edit.active, firstIndex - pager.targetPage)) {
                    CcSwipeUp.StopEditing -> { edit.stop(); true }
                    is CcSwipeUp.GoBack -> { goTo(action.page); true }
                    CcSwipeUp.Close -> false
                }
            }
            onDispose { pageBack?.back = null }
        }
        // The pages share one height (the Controls page's rows), so the panel does not change size as you move between them.
        // While editing, the last Controls page also holds the gallery of controls to add back, so it counts for the page height.
        val galleryRows = if (edit.active) ccEditGalleryRows(0, cols) else 0
        // What the gallery can add: modules taken off in the editor and controls that are not on the page. The + in the header and Add a Control both open it.
        var galleryOpen by remember { mutableStateOf(false) }
        val galleryItems = run {
            val moduleLabel: @Composable (String) -> String = { id -> when (id) {
                CC_CONNECTIVITY -> stringResource(R.string.cc_page_connectivity); CC_MEDIA -> stringResource(R.string.now_playing)
                CC_BRIGHTNESS -> stringResource(R.string.brightness); CC_VOLUME -> stringResource(R.string.volume); else -> stringResource(R.string.focus) } }
            (if (slotMode) ccMissingModules(slots, focusOn) else emptyList()).map { id -> CcGalleryItem(id, moduleLabel(id), when (id) { CC_CONNECTIVITY -> Icons.Rounded.Wifi; CC_MEDIA -> Icons.Rounded.MusicNote
                CC_BRIGHTNESS -> Icons.Rounded.LightMode; CC_VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp; else -> Icons.Rounded.DarkMode }, true) } +
                CcControl.entries.filter { it !in chosen && available(it) }.map { c -> CcGalleryItem(c.name, stringResource(c.label), c.icon(), false) }
        }
        val addFromGallery: (CcGalleryItem) -> Unit = { item ->
            if (item.module) changeLayout(ccAdd(slots, item.id, cols, slotRows + slotPerPage) ?: slots, cols, focusOn) else changeControls(controlNames + item.id)
            if (galleryItems.size <= 1) galleryOpen = false
        }
        // With two panes the list beside the panel is the gallery: it is handed what to show and what a plus does, and the card stays shut.
        if (twoPane != null) SideEffect { addFeed.items = galleryItems; addFeed.onAdd = addFromGallery }
        if (galleryOpen && edit.active && twoPane == null) CcControlGallery(galleryItems, panel = panelBounds, fit = fitNow, minFit = FolioTouch.MIN / cell.value, onFit = { galleryFit = it }, onDismiss = { galleryOpen = false }, onAdd = addFromGallery)
        // The editor's gallery is a sheet, not rows under the grid, so the places page counts only its own rows (with the gallery's two counted too, a
        // control in the sixth row made the page "too tall", it became a scroll container and cut off the resize handles in the last column).
        fun controlsRows(index: Int) = if (slotMode) slotEnd(index.coerceIn(0, slotStarts.lastIndex)) - slotStarts[index.coerceIn(0, slotStarts.lastIndex)]
            else ccPlanRows(plan, index, cols, focusOn) + if (index == plan.perPage.lastIndex) galleryRows else 0
        val neededRows = maxOf(if (CcPage.MEDIA in extraPages) ccMediaRows(plan, focusOn) else 0, (if (slotMode) slotStarts.indices.toList() else plan.perPage.indices.toList()).maxOf { controlsRows(it) })
        // The editor's "Add a Control" row stands under its grid on the last page, so the pages are as tall as a grid plus that row while editing.
        val addRowShown = if (slotMode && edit.active) addRowHeight else 0.dp
        val wantedHeight = cell * neededRows + gap * (neededRows - 1) + addRowShown
        val pageHeight = if (pagesAvailable == null) wantedHeight else minOf(wantedHeight, pagesAvailable).coerceAtLeast(cell)

        // The sliders: beside the small controls with four columns, at the end of the top row with six or eight.
        var hold by remember { mutableStateOf<CcHold?>(null) }
        val brightnessSlider: @Composable (Dp) -> Unit = { height ->
            TallSlider(if (controls.brightness < .35f) Icons.Rounded.BrightnessLow else Icons.Rounded.LightMode, stringResource(R.string.brightness), controls.brightness, cell, height,
                onStart = { if (!android.provider.Settings.System.canWrite(context)) open(controls.writeSettingsIntent()) }, ticks = options.sliderTicks,
                onHold = controls::holdBrightness,
                // Dragging the slider turns Auto off; this says so and turns it back on (v2). It follows the phone's own mode, so it also
                // changes when automatic brightness is switched somewhere else.
                // Not while editing: tiles do nothing then, and the minus badge sits where the chip is.
                badge = if (v2 && controls.autoBrightnessKnown && !edit.active) { alpha ->
                    AutoBrightnessChip(controls.brightnessAuto, cell, alpha) {
                        if (!android.provider.Settings.System.canWrite(context)) open(controls.writeSettingsIntent()) else controls.setBrightnessAuto(!controls.brightnessAuto)
                    }
                } else null, onLongPress = if (edit.active) null else { { hold = CcHold.BRIGHTNESS } }) { value ->
                controls.changeBrightness(value) }
        }
        val volumeSlider: @Composable (Dp) -> Unit = { height ->
            TallSlider(when {
                controls.volume <= .01f -> Icons.AutoMirrored.Rounded.VolumeOff
                controls.volume < .5f -> Icons.AutoMirrored.Rounded.VolumeDown
                else -> Icons.AutoMirrored.Rounded.VolumeUp
            }, stringResource(R.string.volume), controls.volume, cell, height, ticks = options.sliderTicks, onHold = controls::holdVolume,
                onLongPress = if (edit.active) null else { { hold = CcHold.VOLUME } }) { controls.changeVolume(it) }
        }
        val sliders: @Composable (Dp) -> Unit = { height -> brightnessSlider(height); volumeSlider(height) }

        // The cards a press and hold on a slider opens (CcHoldCard): the same control wider, with what a tap leaves out.
        when (hold) {
            CcHold.BRIGHTNESS -> {
                val dark = (androidx.compose.ui.platform.LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
                CcHoldTall(if (controls.brightness < .35f) Icons.Rounded.BrightnessLow else Icons.Rounded.LightMode, stringResource(R.string.brightness), controls.brightness, onDismiss = { hold = null },
                    onStart = { if (!android.provider.Settings.System.canWrite(context)) open(controls.writeSettingsIntent()) }, onHold = controls::holdBrightness,
                    toggles = {
                        if (controls.autoBrightnessKnown) CcHoldToggle(Icons.Rounded.BrightnessAuto, stringResource(R.string.cc_auto_brightness), stringResource(if (controls.brightnessAuto) R.string.state_on else R.string.state_off), controls.brightnessAuto) {
                            if (!android.provider.Settings.System.canWrite(context)) open(controls.writeSettingsIntent()) else controls.setBrightnessAuto(!controls.brightnessAuto) }
                        // Android keeps the system dark theme behind Settings, so this shows its state and opens Display settings.
                        CcHoldToggle(Icons.Rounded.DarkMode, stringResource(R.string.cc_dark_theme), stringResource(if (dark) R.string.state_on else R.string.state_off), dark) { hold = null; open(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
                    }) { controls.changeBrightness(it) }
            }
            CcHold.VOLUME -> CcHoldCard(stringResource(R.string.volume), onDismiss = { hold = null }) {
                listOf(AudioManager.STREAM_MUSIC to R.string.cc_hold_media, AudioManager.STREAM_RING to R.string.cc_hold_ring, AudioManager.STREAM_ALARM to R.string.cc_hold_alarm).forEach { (stream, name) ->
                    var level by remember(stream) { mutableStateOf(controls.streamFraction(stream)) }
                    CcHoldSlider(if (level <= .01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, stringResource(name), level) { v ->
                        level = v
                        if (stream == AudioManager.STREAM_MUSIC) controls.changeVolume(v) else controls.setStreamVolume(stream, v)
                    }
                }
                CcHoldAction(stringResource(R.string.cc_hold_open_volume)) { hold = null; controls.showVolumePanel() }
            }
            null -> {}
        }

        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        val connectivity = listOf(
            ConnectivityItem(Icons.Rounded.AirplanemodeActive, stringResource(R.string.airplane_mode_2), status.airplane, AccentOrange) { open(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) },
            ConnectivityItem(Icons.Rounded.SignalCellularAlt, stringResource(R.string.cellular_data), !status.airplane && (status.cellularLevel ?: 0) > 0, AccentGreen, status.carrierName) { open(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) },
            ConnectivityItem(Icons.Rounded.Wifi, stringResource(R.string.wi_fi), status.wifiConnected && !status.airplane, AccentBlue, status.wifiName) { open(Intent(Settings.Panel.ACTION_WIFI)) },
            ConnectivityItem(Icons.Rounded.Bluetooth, stringResource(R.string.bluetooth), controls.bluetoothOn, AccentBlue) {
                val panel = Intent("android.settings.panel.action.BLUETOOTH")
                val target = if (panel.resolveActivity(context.packageManager) != null) panel else Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                open(target)
            },
        )

        // Focus, like iOS: the Focus that's on (or "Focus"); the icon toggles it, the rest opens the list. It stands under the modules on the first page, or on the Media page when the first has no row for it.
        val focusModuleAt: @Composable (Dp, Dp) -> Unit = { focusWidth, focusHeight ->
            var focusOpen by remember { mutableStateOf(false) }
            val current = focusModes.firstOrNull { it.id == activeFocus }
            if (focusOpen) Module(Modifier.width(focusWidth)) {
                Column(Modifier.fillMaxWidth().padding(vertical = FolioSpace.SMALL.dp)) {
                    focusModes.forEach { mode ->
                        val on = mode.id == activeFocus
                        Row(Modifier.fillMaxWidth().clickable { onFocus(if (on) null else mode.id); focusOpen = false }
                            .padding(horizontal = FolioSpace.COMFY.dp, vertical = FolioSpace.SMALL.dp).testTag("cc-focus-${mode.id}"), verticalAlignment = Alignment.CenterVertically) {
                            RoundToggle(mode.icon(), mode.name, on, Color(mode.color), 40.dp) { onFocus(if (on) null else mode.id); focusOpen = false }
                            Spacer(Modifier.width(12.dp))
                            Text(mode.name, color = Color.White, fontSize = FolioType.SUBHEAD.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (on) Text(stringResource(R.string.on), color = FolioGlass.secondary, fontSize = FolioType.FOOTNOTE.sp)
                        }
                    }
                }
            } else Module(Modifier.width(focusWidth).height(focusHeight).clickable(onClickLabel = stringResource(R.string.choose_a_focus)) { focusOpen = true }.testTag("cc-focus")) {
                Row(Modifier.fillMaxSize().padding(horizontal = cell * .14f), verticalAlignment = Alignment.CenterVertically) {
                    val mode = current ?: focusModes.first()
                    RoundToggle(mode.icon(), mode.name, current != null, Color(mode.color), cell * .7f) {
                        onFocus(if (current != null) null else mode.id)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(current?.name ?: stringResource(R.string.focus), color = Color.White, fontSize = ccTileSp(FolioType.SUBHEAD.toFloat()), fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        if (current != null) Text(stringResource(R.string.on), color = FolioGlass.secondary, fontSize = ccTileSp(FolioType.FOOTNOTE.toFloat()))
                    }
                }
            }
        }

        val focusModule: @Composable () -> Unit = { focusModuleAt(span(cols), cell) }

        // What a place in the editor is called, for the pages' announcements as well as for its tiles.
        val slotLabel: (String) -> String = { id -> when (id) {
            CC_CONNECTIVITY -> context.getString(R.string.cc_page_connectivity); CC_MEDIA -> context.getString(R.string.now_playing)
            CC_BRIGHTNESS -> context.getString(R.string.brightness); CC_VOLUME -> context.getString(R.string.volume); CC_FOCUS -> context.getString(R.string.focus)
            else -> CcControl.entries.firstOrNull { it.name == id }?.let { context.getString(it.label) } ?: id } }
        // Carries [id] to the page [by] pages away (1 the next, -1 the one before) and turns to it. False when that page has no room for it.
        val carryTo: (String, Int, Int) -> Boolean = carry@{ id, from, by ->
            val to = from + by
            if (to !in slotStarts.indices) return@carry false
            val next = ccCarry(slots, id, cols, slotStarts[to], slotEnd(to), fromBottom = by < 0)
            if (next == null) { editView.announceForAccessibility(context.getString(R.string.cc_page_full, to + 1, slotLabel(id))); return@carry false }
            changeLayout(next, cols, focusOn)
            goTo(to)
            editView.announceForAccessibility(context.getString(R.string.cc_moved_to_page, slotLabel(id), to + 1))
            true
        }

        // One page's content. Pages scroll on their own when a window is too short for them.
        val pageContent: @Composable (CcPageSpec) -> Unit = { spec ->
            // The grid is centered in a header that may be wider than it (a short, narrow window puts the page dots in the header).
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // A page scrolls only where its rows do not fit the window. A scroll container that cannot scroll still took the downward drag
            // (its edge stretch ate it), so a swipe down never reached the pager; with none, or with the stretch off, the pager gets it.
            val rowsFit = ccRowsThatFit(pageHeight.value, cell.value, gap.value)
            val rowsNeeded = when (spec.page) { CcPage.CONTROLS -> controlsRows(spec.index); CcPage.MEDIA -> ccMediaRows(plan, focusOn); CcPage.CONNECTIVITY -> 4 }
            @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
            CompositionLocalProvider(androidx.compose.foundation.LocalOverscrollConfiguration provides null) {
            // The editor's pages never scroll (PNL-1): what does not fit is on another page.
            val scrolls = !(slotMode && spec.page == CcPage.CONTROLS) && rowsNeeded > rowsFit
            val pageScroll = rememberScrollState()
            // The page's own box, so a control held at its edge can be carried to the next page (see CcSlotGrid).
            var pageBox by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
            Column(Modifier.width(gridWidth).onGloballyPositioned { pageBox = it }
                .then(if (scrolls) Modifier.fadingVerticalScroll(pageScroll) else Modifier), verticalArrangement = Arrangement.spacedBy(gap)) {
                when (spec.page) {
                    CcPage.CONTROLS -> {
                        val first = spec.index == 0
                        val before = plan.perPage.take(spec.index).sum()
                        val allPageControls = chosen.subList(before, before + (plan.perPage.getOrNull(spec.index) ?: 0))
                        val focusBesideCount = if (spec.index == 0 && focusOn && plan.focusOnFirst) minOf(2, allPageControls.size) else 0
                        val pageControls = allPageControls.drop(focusBesideCount)
                        if (slotMode) {
                            // The Control Center editor: every module and control at its own place, the page's rows of them (see CcSlotGrid).
                            var slotConnectivityOpen by remember { mutableStateOf(false) }
                            val pageAt = spec.index.coerceIn(0, slotStarts.lastIndex)
                            val pageStart = slotStarts[pageAt]
                            val pageEnd = slotEnd(pageAt)
                            val pageSlots = remember(slots, pageStart, pageEnd) { ccPageSlots(slots, pageStart, pageEnd) }
                            val labelOfSlot: @Composable (String) -> String = { id -> slotLabel(id) }
                            CcSlotGrid(pageSlots, cols, pageEnd - pageStart, cell, gap, edit.active, raised = if (slotConnectivityOpen) CC_CONNECTIVITY else null,
                                removable = { true }, labelOf = labelOfSlot,
                                onChange = { next -> changeLayout(ccMergePage(slots, pageStart, pageEnd, next), cols, focusOn) },
                                onRemove = { id -> if (CcControl.entries.any { it.name == id }) changeControls(controlNames - id) else changeLayout(ccRemove(slots, id), cols, focusOn) },
                                onEnterEdit = { edit.start() }, viewport = { pageBox },
                                carryNext = if (pageAt < slotStarts.lastIndex) { id -> carryTo(id, pageAt, 1) } else null,
                                carryBack = if (pageAt > 0) { id -> carryTo(id, pageAt, -1) } else null) { slot ->
                                when (slot.id) {
                                    CC_CONNECTIVITY ->
                                        // The open list is wider and taller than the 2 by 2 place it came from, so it is measured without that place's limits
                                        // (it wrapped "Cellular Data" onto three lines and ran over Focus and Rotation) and slid left to stay inside the grid.
                                        // It also stands over Not Playing, Focus and the sliders, so it is drawn on a solid surface, not the see-through tile:
                                        // the iPhone blurs what is behind it, and without a blur the neighbors' names ran through its own ("Airplane Mode" over "Not Playing").
                                        if (slotConnectivityOpen && !edit.active) Module(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                                            .offset(x = -((cell + gap) * maxOf(0, slot.col + minOf(cols, 4) - cols)))
                                            .width(span(minOf(cols, 4))).wrapContentHeight(unbounded = true)
                                            .combinedClickable(onClick = { slotConnectivityOpen = false }, onLongClick = { slotConnectivityOpen = false }), color = FolioColors.MenuSurface) {
                                            ConnectivityList(connectivity, Modifier.fillMaxWidth().padding(vertical = FolioSpace.SMALL.dp))
                                        } else Module(Modifier.fillMaxSize().combinedClickable(onClick = {}, enabled = !edit.active, onLongClick = {
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); slotConnectivityOpen = true
                                        }, onLongClickLabel = stringResource(R.string.show_connectivity_details))) {
                                            Column(Modifier.fillMaxSize().padding(cell * .16f), verticalArrangement = Arrangement.SpaceBetween) {
                                                connectivity.chunked(2).forEach { pair ->
                                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        pair.forEach { RoundToggle(it.icon, it.label, it.on, it.accent, cell * .7f) { if (!edit.active) it.onClick() } }
                                                    }
                                                }
                                            }
                                        }
                                    CC_BRIGHTNESS -> brightnessSlider(span(slot.h))
                                    CC_VOLUME -> volumeSlider(span(slot.h))
                                    CC_FOCUS -> focusModuleAt(span(slot.w), span(slot.h))
                                    else -> CcControl.entries.firstOrNull { it.name == slot.id }?.let { c ->
                                        val v = valueOf(c)
                                        if (slot.w == 1) SquareToggle(v.icon ?: c.icon(), stringResource(c.label), isOn(c), accent(c), cell, v.caption) { if (!edit.active) run(c) }
                                        else Module(Modifier.fillMaxSize().clickable(enabled = !edit.active) { run(c) }) {
                                            Row(Modifier.fillMaxSize().padding(horizontal = cell * .09f), verticalAlignment = Alignment.CenterVertically) {
                                                // A little smaller than a one-cell toggle, so a two-cell tile has the room for its name (Rotation, Camera) and, for a
                                                // control that holds a value, for the name on up to two lines over the value.
                                                RoundToggle(v.icon ?: c.icon(), stringResource(c.label), isOn(c), accent(c), cell * .58f) { if (!edit.active) run(c) }
                                                Spacer(Modifier.width(4.dp))
                                                Column(Modifier.weight(1f)) {
                                                    val hasValue = !v.caption.isNullOrEmpty()
                                                    Text(stringResource(c.label), color = Color.White, fontSize = ccTileSp(if (hasValue) FolioType.FOOTNOTE.toFloat() else if (stringResource(c.label).length > 7) 12f else FolioType.SUBHEAD.toFloat()), fontWeight = FontWeight.SemiBold,
                                                        maxLines = if (hasValue) 2 else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, lineHeight = ccTileSp(if (hasValue) 15f else 20f))
                                                    if (!v.caption.isNullOrEmpty()) Text(v.caption, color = Color.White.copy(alpha = .7f), fontSize = ccTileSp(FolioType.FOOTNOTE.toFloat()), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                        // Row 1–2: connectivity (2×2, long-press to expand like iOS) and now playing; with six or eight columns the sliders end this row.
                        var connectivityOpen by remember { mutableStateOf(false) }
                        val topBlock: @Composable () -> Unit = {
                            if (connectivityOpen) Module(Modifier.width(span(if (cols >= 6) cols - 2 else cols)).combinedClickable(onClick = { connectivityOpen = false }, onLongClick = { connectivityOpen = false })) {
                                ConnectivityList(connectivity, Modifier.fillMaxWidth().padding(vertical = FolioSpace.SMALL.dp))
                            }
                            else Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                Module(Modifier.size(span(2)).combinedClickable(onClick = {}, onLongClick = {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); connectivityOpen = true
                                }, onLongClickLabel = stringResource(R.string.show_connectivity_details))) {
                                    Column(Modifier.fillMaxSize().padding(cell * .16f), verticalArrangement = Arrangement.SpaceBetween) {
                                        connectivity.chunked(2).forEach { pair ->
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                pair.forEach { RoundToggle(it.icon, it.label, it.on, it.accent, cell * .7f, it.onClick) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (first) { if (cols >= 6) Row(horizontalArrangement = Arrangement.spacedBy(gap)) { topBlock(); sliders(span(2)) } else topBlock() }
                        // Focus: see focusModule.
                        // A small bar, as in the editor: two cells wide, with the first two controls beside it.
                        if (focusBesideCount > 0) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            focusModuleAt(span(2), cell)
                            allPageControls.take(focusBesideCount).forEach { c -> EditableControl(c, isOn(c), accent(c), cell, edit, onRemove = { changeControls(controlNames - c.name) }, reorder = reorder, onMove = moveControl, onNudge = { by -> changeControls(ccMoveControlBy(controlNames, c.name, by)) }, value = valueOf(c),
                                settleIndex = if (first) allPageControls.indexOf(c) else -1, panelOpen = panelOpen) { run(c) } }
                        } else if (first && focusOn && plan.focusOnFirst) focusModuleAt(span(2), cell)
                        // Row 3–4 with four columns: the first four small controls (2×2) and brightness + volume sliders
                        // (With the Media page off and no room on the first page, the same block leads the next Controls page; with no control to put beside them the sliders stand in the middle.)
                        if (cols == 4 && spec.index == plan.sliderPage) {
                            val beside = pageControls.take(4)
                            Row(if (beside.isEmpty()) Modifier.width(gridWidth) else Modifier,
                                horizontalArrangement = if (beside.isEmpty()) Arrangement.Center else Arrangement.spacedBy(gap)) {
                                if (beside.isNotEmpty()) Column(Modifier.width(span(2)), verticalArrangement = Arrangement.spacedBy(gap)) {
                                    beside.chunked(2).forEach { pair ->
                                        Row(Modifier.zIndex(if (reorder?.moving in pair.map { it.name }) 1f else 0f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                            pair.forEach { c -> EditableControl(c, isOn(c), accent(c), cell, edit, onRemove = { changeControls(controlNames - c.name) }, reorder = reorder, onMove = moveControl, onNudge = { by -> changeControls(ccMoveControlBy(controlNames, c.name, by)) }, value = valueOf(c),
                                                settleIndex = if (first) beside.indexOf(c) else -1, panelOpen = panelOpen) { run(c) } }
                                        }
                                    }
                                }
                                sliders(span(2))
                            }
                        }
                        // The rest, one row of the grid at a time
                        (if (cols >= 6 || spec.index != plan.sliderPage) pageControls else pageControls.drop(4)).chunked(cols).forEach { row ->
                            // The row holding the control being dragged is drawn above the rows after it.
                            Row(Modifier.zIndex(if (reorder?.moving in row.map { it.name }) 1f else 0f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { c -> EditableControl(c, isOn(c), accent(c), cell, edit, onRemove = { changeControls(controlNames - c.name) }, reorder = reorder, onMove = moveControl, onNudge = { by -> changeControls(ccMoveControlBy(controlNames, c.name, by)) }, value = valueOf(c),
                                    settleIndex = if (first) pageControls.indexOf(c) else -1, panelOpen = panelOpen) { run(c) } }
                            }
                        }
                        }
                        // Edit mode: "Add a Control" under the grid opens the gallery (the + in the header does the same).
                        if (edit.active && twoPane == null && spec.index == (if (slotMode) slotStarts.lastIndex else plan.perPage.lastIndex)) {
                            Row(Modifier.width(gridWidth).clip(RoundedCornerShape(FolioRadius.CARD.dp)).then(if (galleryItems.isEmpty()) Modifier else Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) { galleryOpen = true })
                                .heightIn(min = FolioTouch.MIN.dp).padding(FolioSpace.SMALL.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                if (galleryItems.isNotEmpty()) Icon(Icons.Rounded.AddCircle, null, tint = Color.White, modifier = Modifier.padding(end = FolioSpace.SNUG.dp).size((FolioSpace.XL.dp.value * ccIconScale(LocalDensity.current.fontScale)).dp))
                                Text(if (galleryItems.isEmpty()) stringResource(R.string.all_controls_added) else stringResource(R.string.add_a_control),
                                    color = if (galleryItems.isEmpty()) FolioGlass.secondary else Color.White, fontSize = FolioType.SUBHEAD.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    // Media and sound: Now Playing large, with brightness and volume tall beside it.
                    CcPage.MEDIA -> {
                        // The sliders stand here only if the first page has none (otherwise this page would repeat them); the larger Now Playing takes their width.
                        val slidersHere = ccMediaPageHasSliders(plan, dedupe)
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            if (slidersHere) sliders(span(3))
                        }
                        // The sliders stand on the first page, so the volume has its own bar here, like the Music page of an iPhone.
                        if (!slidersHere) MediaVolumeBar(controls.volume, span(cols), cell, options.sliderTicks, !edit.active) { controls.changeVolume(it) }
                        if (focusOn && !plan.focusOnFirst) focusModule()
                    }
                    // Connectivity: each connection as a full row, with its state.
                    CcPage.CONNECTIVITY -> Module(Modifier.width(span(cols))) { ConnectivityList(connectivity, Modifier.fillMaxWidth().padding(vertical = FolioSpace.SMALL.dp)) }
                }
            }
            }
            }
        }

        // The edge or bottom strip that moves between pages (tap), as on the iPad; a swipe across the panel does the same.
        val strip: @Composable () -> Unit = {
            val label: @Composable (CcPage) -> String = { page -> stringResource(when (page) { CcPage.CONTROLS -> R.string.cc_page_controls; CcPage.MEDIA -> R.string.cc_page_media; CcPage.CONNECTIVITY -> R.string.cc_page_connectivity }) }
            val controlsPages = pages.count { it.page == CcPage.CONTROLS }
            val items: @Composable () -> Unit = {
                pages.forEachIndexed { index, spec ->
                    val page = spec.page
                    val selected = current == index
                    val name = label(page)
                    val description = stringResource(R.string.cc_page_of, name, index + 1, pages.size)
                    // Minimal, as Apple draws them: a bare glyph, and only the page in view gets a soft round fill.
                    val fill by androidx.compose.animation.core.animateFloatAsState(if (selected) .28f else 0f,
                        if (reduceMotion) androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(180), label = "cc page fill")
                    Box(Modifier.size(FolioTouch.MIN.dp).clip(CircleShape).background(Color.White.copy(alpha = fill))
                        .clickable(role = androidx.compose.ui.semantics.Role.Tab) { goTo(index) }
                        .semantics { contentDescription = description; this.selected = selected },
                        contentAlignment = Alignment.Center) {
                        // With more than one Controls page each says which it is, so the marks are never the same.
                        if (page == CcPage.CONTROLS && controlsPages > 1) Text("${spec.index + 1}", color = if (selected) Color.White else Color.White.copy(alpha = .65f),
                            fontSize = FolioType.SUBHEAD.sp, fontWeight = FontWeight.Bold)
                        else Icon(when (page) { CcPage.CONTROLS -> Icons.Rounded.Favorite; CcPage.MEDIA -> Icons.Rounded.MusicNote; CcPage.CONNECTIVITY -> Icons.Rounded.SettingsInputAntenna },
                            null, tint = if (selected) Color.White else Color.White.copy(alpha = .65f), modifier = Modifier.size((22 * ccIconScale(LocalDensity.current.fontScale)).dp))
                    }
                }
            }
            // A swipe up or down along the strip changes page too, as on the Duo: down goes to the next page and up goes back, the way the pages are laid out.
            val stripPage by rememberUpdatedState(current)
            val stripPages by rememberUpdatedState(pages.size)
            val swipePages = Modifier.pointerInput(Unit) {
                var travel = 0f
                val threshold = 24.dp.toPx()
                detectVerticalDragGestures(onDragStart = { travel = 0f }, onDragCancel = { travel = 0f },
                    onDragEnd = {
                        val target = ccStripSwipeTarget(stripPage, stripPages, travel, threshold)
                        if (target != stripPage) goTo(target)
                        travel = 0f
                    }) { change, by -> change.consume(); travel += by }
            }
            if (grid.stripInHeader) Row(verticalAlignment = Alignment.CenterVertically) {
                // Small dots, each a 32 by 48 dp target side by side (no gap between targets, so a tap near the edge cannot hit the wrong page): a short window has no row to spare for round buttons.
                pages.forEachIndexed { index, spec ->
                    val selected = current == index
                    val description = stringResource(R.string.cc_page_of, label(spec.page), index + 1, pages.size)
                    Box(Modifier.size(32.dp, FolioTouch.MIN.dp).clickable(role = androidx.compose.ui.semantics.Role.Tab) { goTo(index) }
                        .semantics { contentDescription = description; this.selected = selected }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(if (selected) 10.dp else 8.dp).clip(CircleShape).background(if (selected) Color.White else Color.White.copy(alpha = .4f)))
                    }
                }
            }
            else if (grid.stripAtEdge) {
                val roomy = (tall ?: 0f) >= 560f
                val railGap = FolioSpace.SMALL.dp
                // As beside the grid on the iPhone and the Duo: the battery first, then the pages. Only where the column has the height for it.
                val ring = (tall ?: Float.MAX_VALUE) >= 360f
                // Under the ring, the connection marks the Duo's rail shows (Wi-Fi, then cellular), when the column is tall enough for them and
                // every page button as well, at the text size the person uses (their words grow with it).
                val marks = ring && (tall ?: Float.MAX_VALUE) >= 520f && (tall == null ||
                    ccRailShowsReadouts(tall - 2 * CC_PANEL_PAD_DP, pages.size, railGap.value, dedupe, LocalDensity.current.fontScale))
                // Tall enough: the status stays at the top and the page icons stand in the middle of the grid's height, as Apple places them.
                val railHeight = if (roomy) pageHeight + FolioTouch.MIN.dp + gap + (if (reserveSwitchRow) PANEL_SWITCH_ROW_DP.dp + gap else 0.dp) else 0.dp
                // The page icons are measured against the status above them and never stand higher than its bottom and a gap (the middle of a
                // rail on the Fold's inner screen put the first page under the cellular mark and against the Wi-Fi name).
                androidx.compose.ui.layout.Layout(content = {
                    Column(verticalArrangement = Arrangement.spacedBy(railGap), horizontalAlignment = Alignment.CenterHorizontally) {
                        // A gap on top of the strip's own keeps the ring from reading as the first page dot.
                        if (ring) Box(if (dedupe) Modifier.padding(bottom = CC_BATTERY_APART_DP.dp) else Modifier) { BatteryRing(status) }
                        if (marks) RailReadouts(status)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(if (roomy) FolioSpace.TINY.dp else railGap), horizontalAlignment = Alignment.CenterHorizontally) { items() }
                }, modifier = swipePages.heightIn(min = railHeight)) { measurables, constraints ->
                    val free = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
                    val statusPlaced = measurables[0].measure(free)
                    val pagesPlaced = measurables[1].measure(free)
                    val pagesTop = kotlin.math.ceil(ccRailPagesTop(constraints.minHeight.toFloat(), statusPlaced.height.toFloat(), pagesPlaced.height.toFloat(),
                        railGap.toPx(), roomy)).toInt()
                    val width = maxOf(statusPlaced.width, pagesPlaced.width).coerceIn(constraints.minWidth, constraints.maxWidth)
                    layout(width, maxOf(constraints.minHeight, pagesTop + pagesPlaced.height)) {
                        statusPlaced.place((width - statusPlaced.width) / 2, 0)
                        pagesPlaced.place((width - pagesPlaced.width) / 2, pagesTop)
                    }
                }
            }
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpace.COMFY.dp, Alignment.CenterHorizontally)) { items() }
        }

        ProvideJiggle(edit) {
        Box(Modifier.fillMaxWidth().padding(vertical = CC_PANEL_PAD_DP.dp).graphicsLayer { translationY = pull.offset; alpha = PanelPull.fade(pull.offset, this.size.height) }
            .semantics { dismiss(closeLabel) { closeFor(PanelClose.ACCESSIBILITY); true } }, contentAlignment = Alignment.TopCenter) {
            Row(Modifier.padding(horizontal = FolioSpace.LARGE.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Top) {
                // The grid takes the taps that land between its controls, so only the margins around it close the panel.
                Column(Modifier.width(maxOf(gridWidth, if (grid.stripInHeader) ccHeaderMinWidth(pages.size).dp else 0.dp)).pointerInput(Unit) { detectTapGestures() }, verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (reserveSwitchRow) Spacer(Modifier.height(PANEL_SWITCH_ROW_DP.dp))
                    // iOS 18 header: edit on the left, power on the right.
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (edit.active) {
                            PanelPill(stringResource(R.string.done)) { edit.stop() }
                            if (galleryItems.isNotEmpty() && twoPane == null) { Spacer(Modifier.width(gap)); GlassIconButton(Icons.Rounded.Add, stringResource(R.string.add_a_control)) { galleryOpen = true } }
                            if (history.canUndo) { Spacer(Modifier.width(gap)); GlassIconButton(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo)) { undoEdit() } }
                        }
                        else if (pages.getOrNull(current)?.page == CcPage.CONTROLS) GlassIconButton(Icons.Rounded.Add, stringResource(R.string.edit_controls)) { edit.start() }
                        Spacer(Modifier.weight(1f))
                        // The switch to Notification Center stands in the middle of the header while there is room beside the edit and power buttons.
                        if (grid.stripInHeader) { strip(); Spacer(Modifier.weight(1f)) }
                        // A button for the way out, for anyone who does not know the swipe (a short, narrow window has no room for it: the swipe and a tap outside close there).
                        else GlassIconButton(Icons.Rounded.KeyboardArrowUp, closeLabel) { closeFor(PanelClose.CLOSE_BUTTON) }
                        GlassIconButton(Icons.Rounded.PowerSettingsNew, stringResource(R.string.power_menu)) {
                            closeFor(PanelClose.CONTROL); if (!SystemShadeAccessibilityService.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)) onSystem()
                        }
                    }
                    // Pages are stacked and the next one comes down with a swipe down (reverseLayout: the first page is anchored, so a swipe up past it closes the panel), as the pages beside the grid read on the Duo. The settle is Folio's Sheet spring
                    // (a snap with Reduce Motion), and each page fades and shrinks a little as it leaves, read while drawing from where the finger has taken it.
                    androidx.compose.foundation.pager.VerticalPager(pager, Modifier.fillMaxWidth().height(pageHeight)
                        // The pages travel with the finger and leave through the bottom of the screen, as Apple's do, instead of being cut off at the
                        // controls' own edge: the pager is laid out as tall as the room under the header, while the panel still reports the controls' height.
                        .layout { measurable, constraints ->
                            val shown = constraints.maxHeight
                            val tall = maxOf(shown, pagesAvailable?.roundToPx() ?: shown)
                            val placeable = measurable.measure(constraints.copy(minHeight = tall, maxHeight = tall))
                            layout(placeable.width, shown) { placeable.place(0, 0) }
                        }.nestedScroll(swipeConnection), pageSpacing = gap, horizontalAlignment = Alignment.Start, userScrollEnabled = true,
                        flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(pager,
                            // A page is the whole panel tall, so the usual halfway rule asked for a drag across half the screen: a fifth of it is enough to turn the page, and a short swipe springs back.
                            snapPositionalThreshold = CC_PAGE_TURN,
                            snapAnimationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else FolioMotion.spring(FolioMotion.Sheet))) { index ->
                        // The pager is laid out taller than the controls (see above), so a tap under them lands on it, and the grid's own
                        // handler swallows taps: a tap below the controls closes the panel here, as it did before the pages ran to the screen's edge.
                        val shownPx = with(LocalDensity.current) { pageHeight.toPx() }
                        Box(Modifier.fillMaxSize().graphicsLayer {
                            // A page at rest is exactly 1 (a hair of float residue after a layout change made it .9999 and drew the page through an
                            // offscreen layer, which cut off everything drawn past its edge: the resize handles of the last column in edit mode).
                            val away = kotlin.math.abs((pager.currentPage - index) + pager.currentPageOffsetFraction).coerceIn(0f, 1f).let { if (it < .005f) 0f else it }
                            // The page slides with the finger (the pager does that) and thins out as it leaves, so the one coming in reads as the one in front.
                            alpha = ccPageAlpha(away)
                            if (!reduceMotion) { val scale = 1f - CC_PAGE_SHRINK * away; scaleX = scale; scaleY = scale }
                        }.pointerInput(shownPx) { detectTapGestures { at -> if (at.y > shownPx) closeFor(PanelClose.TAP_BELOW) } },
                            contentAlignment = Alignment.TopStart) { pageContent(pages[firstIndex - index]) }
                    }
                    if (!grid.stripAtEdge && !grid.stripInHeader && pages.size > 1) strip()
                }
                if (grid.stripAtEdge) Box(Modifier.pointerInput(Unit) { detectTapGestures() }) { strip() }
            }
        }
        }
    }
    }
}

/** The battery as a ring with its percent, at the top of the page strip; green while charging. Says the same in words for TalkBack. */
@Composable
private fun BatteryRing(status: DeviceStatus) {
    val level = status.battery
    val words = when {
        level == null -> stringResource(R.string.battery_unavailable)
        status.charging -> stringResource(R.string.battery_1_d_percent_charging, level)
        else -> stringResource(R.string.battery_1_d_percent, level)
    }
    val ring = if (status.charging) FolioColors.Green else Color.White
    Box(Modifier.size(FolioTouch.MIN.dp).semantics { contentDescription = words }, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(38.dp)) {
            val stroke = size.width * .1f
            val inset = stroke / 2f
            val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val corner = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(Color.White.copy(alpha = .25f), 0f, 360f, false, corner, arc, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
            if (level != null) drawArc(ring, -90f, 360f * level.coerceIn(0, 100) / 100f, false, corner, arc,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        // The number lives inside a fixed 38 dp ring, so it follows the font size only up to 1.3 times (at 2.0 the "100" was wider than the ring, and three digits still touched it at 1.3, so they are a little smaller); the words for TalkBack carry the full value.
        val ringFont = with(androidx.compose.ui.platform.LocalDensity.current) { (12f * minOf(fontScale, 1.3f) * (if ((level ?: 0) >= 100) .82f else 1f)).dp.toSp() }
        if (level != null) Text(level.toString(), color = Color.White, fontSize = ringFont, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * The two connection marks on the rail beside the grid, as the Duo draws Wi-Fi and signal under the battery: a mark dims when it has no
 * signal, and TalkBack reads each as its name and state. They are read-only; the Connectivity page changes them.
 */
@Composable
internal fun RailReadouts(status: DeviceStatus) {
    val wifiOn = status.wifiConnected && !status.airplane
    val cellOn = !status.airplane && (status.cellularLevel ?: 0) > 0
    val wifiWords = stringResource(R.string.cc_rail_mark, stringResource(R.string.wi_fi), stringResource(if (wifiOn) R.string.state_on else R.string.state_off))
    val cellWords = if (status.cellularLevel == null) stringResource(R.string.cellular_signal_unavailable) else stringResource(R.string.cc_rail_mark, stringResource(R.string.cellular_data), stringResource(if (cellOn) R.string.state_on else R.string.state_off))
    // Words under the marks, as on the Duo: the network's name when Android gives it (else "Wi-Fi"), and SOS when the phone has no signal at all.
    val noService = !status.airplane && status.cellularLevel == 0
    // A name too long for the rail slides sideways to show all of it (still ellipsized when the person asked for less motion).
    val reduceMotion = LocalReduceMotion.current
    val slide = if (reduceMotion) Modifier else Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 600, velocity = 24.dp)
    val slideEnd = if (reduceMotion) TextOverflow.Ellipsis else TextOverflow.Clip
    val wordSize = FolioType.GROUP_LABEL.sp
    // A set line height, so ccRailReadoutsHeight knows how tall the marks are before the rail places its page buttons.
    val wordLine = CC_RAIL_WORD_LINE_SP.sp
    Column(Modifier.widthIn(max = 56.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(FolioSpace.TINY.dp)) {
        Icon(Icons.Rounded.Wifi, null, tint = Color.White.copy(alpha = if (wifiOn) 1f else .35f), modifier = Modifier.size(CC_RAIL_MARK_DP.dp).semantics { contentDescription = wifiWords })
        if (wifiOn) Text(status.wifiName ?: stringResource(R.string.wi_fi), color = Color.White, fontSize = wordSize, lineHeight = wordLine, maxLines = 1, overflow = slideEnd,
            modifier = slide.clearAndSetSemantics {})
        Icon(Icons.Rounded.SignalCellularAlt, null, tint = Color.White.copy(alpha = if (cellOn) 1f else .35f), modifier = Modifier.size(CC_RAIL_MARK_DP.dp).semantics { contentDescription = cellWords })
        // No service: SOS. Otherwise the network the phone is on.
        if (noService) Text(stringResource(R.string.status_sos), color = Color.White, fontSize = wordSize, lineHeight = wordLine, fontWeight = FontWeight.SemiBold, maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {})
        else if (cellOn && status.carrierName != null) Text(status.carrierName!!, color = Color.White, fontSize = wordSize, lineHeight = wordLine, maxLines = 1, overflow = slideEnd,
            modifier = slide.clearAndSetSemantics {})
    }
}

/** The four connections as rows, each with its switch and its state: the long-press view on the Controls page and the whole Connectivity page. */
@Composable
private fun ConnectivityList(items: List<ConnectivityItem>, modifier: Modifier) {
    // The open connectivity block, as the iPhone Duo draws it: two columns of glass tiles, each with its icon above its name and state. Where a column is
    // wide enough (150 dp) the first row is two slim pills (icon beside the text), the way the Duo shows Airplane Mode and Personal Hotspot; on a narrow
    // window, such as a flip's cover, every control is a tile, because a pill's text would have 30 dp. Two rows of tiles are about 210 dp tall, so the
    // block fits a short window that the old four-row list ran off the bottom of (the last row's state was cut).
    BoxWithConstraints(modifier) {
        val pills = (maxWidth - FolioSpace.SMALL.dp * 3) / 2 >= CC_CONNECTIVITY_PILL_MIN_WIDTH.dp
        Column(Modifier.fillMaxWidth().padding(horizontal = FolioSpace.SMALL.dp), verticalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
            items.chunked(2).forEachIndexed { row, pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
                    pair.forEach { item ->
                        if (pills && row == 0) ConnectivityPill(item, Modifier.weight(1f)) else ConnectivityTile(item, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** A column is wide enough for a pill (icon beside two lines of text) from this many dp. */
private const val CC_CONNECTIVITY_PILL_MIN_WIDTH = 150

/** The name of a control's network or carrier, sliding sideways when it is too long for its place (ellipsized when motion is reduced), else On or Off. */
@Composable
private fun ConnectivityState(item: ConnectivityItem) {
    val reduce = LocalReduceMotion.current
    val name = item.detail?.takeIf { item.on }
    Text(name ?: stringResource(if (item.on) R.string.state_on else R.string.state_off), color = FolioGlass.secondary, fontSize = FolioType.FOOTNOTE.sp,
        maxLines = 1, overflow = if (reduce) TextOverflow.Ellipsis else TextOverflow.Clip,
        modifier = if (name == null || reduce) Modifier else Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 600, velocity = 24.dp))
}

/** A big glass tile: the round toggle at the top left, the name and state at the bottom left. */
@Composable
private fun ConnectivityTile(item: ConnectivityItem, modifier: Modifier) {
    Column(modifier.fillMaxHeight().heightIn(min = 92.dp).clip(RoundedCornerShape(FolioRadius.GROUP.dp)).background(Color.White.copy(alpha = .10f))
        .clickable(onClick = item.onClick).padding(FolioSpace.COMPACT.dp), verticalArrangement = Arrangement.SpaceBetween) {
        RoundToggle(item.icon, item.label, item.on, item.accent, 36.dp, item.onClick)
        // "Airplane Mode" and "Cellular Data" take two lines in a narrow tile, as they do on the Duo; "Bluetooth" is one word and fits.
        Column(Modifier.padding(top = FolioSpace.SNUG.dp)) {
            Text(item.label, color = Color.White, fontSize = FolioType.FOOTNOTE.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ConnectivityState(item)
        }
    }
}

/** A slim glass pill: the round toggle, then the name and state beside it. */
@Composable
private fun ConnectivityPill(item: ConnectivityItem, modifier: Modifier) {
    Row(modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(FolioRadius.RAIL.dp)).background(Color.White.copy(alpha = .10f))
        .clickable(onClick = item.onClick).padding(FolioSpace.SNUG.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundToggle(item.icon, item.label, item.on, item.accent, 44.dp, item.onClick)
        Spacer(Modifier.width(FolioSpace.COMPACT.dp))
        Column(Modifier.weight(1f)) {
            Text(item.label, color = Color.White, fontSize = FolioType.SUBHEAD.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ConnectivityState(item)
        }
    }
}

/** How long after the control before it a control starts to settle in, and how many controls count (the rest start with the last). */
private const val CC_SETTLE_STAGGER_MS = 6
private const val CC_SETTLE_COUNT = 8

/**
 * How a control looks while it arrives: [alpha] fades in, [scale] grows from [SCALE_FROM] to 1, and [blurRadiusDp] clears from [BLUR_DP] to nothing, all on
 * the same 0 to 1 progress, so a control comes in small, ghosted and soft and sharpens as it lands. Pure, so the ends can be tested.
 * Measured on a screen recording of an iPhone's Control Center (23 Nov 2026): tiles arrive together a few frames after the swipe, slightly small and
 * blurred, and are settled by about a quarter of a second.
 */
internal object CcSettle {
    const val SCALE_FROM = .92f
    const val BLUR_DP = 6f
    fun alpha(progress: Float): Float = progress.coerceIn(0f, 1f)
    fun scale(progress: Float): Float = SCALE_FROM + (1f - SCALE_FROM) * progress.coerceIn(0f, 1f)
    fun blurRadiusDp(progress: Float): Float = BLUR_DP * (1f - progress.coerceIn(0f, 1f))
}

/**
 * The arrival of Control Center, one shot and never a loop: once the panel is open each control fades in, grows from 92 percent and clears from a 6 dp
 * blur, [CC_SETTLE_STAGGER_MS] after the one before it (so the grid reads as arriving together), on a quick spring that is settled in about a quarter of
 * a second. The panel's own fade and lift already say "opening"; this says the controls landed. Nothing moves in edit mode (the controls are being
 * arranged), under Reduce Motion, or when [index] is negative. It starts from nothing on each open, so a closing panel is not cut short. The blur layer
 * exists only while the control is still arriving, so a settled control carries no extra render pass.
 */
@Composable
private fun Modifier.ccSettleIn(index: Int, open: Boolean, edit: Boolean): Modifier {
    if (index < 0 || edit || LocalReduceMotion.current) return this
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        progress.snapTo(0f)
        delay(index.coerceAtMost(CC_SETTLE_COUNT - 1) * CC_SETTLE_STAGGER_MS.toLong())
        progress.animateTo(1f, FolioMotion.spring(FolioMotion.Quick))
    }
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    return graphicsLayer {
        val p = progress.value
        alpha = CcSettle.alpha(p)
        val scale = CcSettle.scale(p)
        scaleX = scale; scaleY = scale
        val radius = CcSettle.blurRadiusDp(p) * density
        renderEffect = if (radius >= .5f) androidx.compose.ui.graphics.BlurEffect(radius, radius, androidx.compose.ui.graphics.TileMode.Decal) else null
    }
}

/** A 1×1 control that wiggles with a "–" while editing. */
@Composable
private fun EditableControl(control: CcControl, on: Boolean, accent: Color, cell: Dp, edit: HomeEditMode, onRemove: () -> Unit,
    reorder: CcReorderState? = null, onMove: (moving: String, target: String) -> Unit = { _, _ -> }, onNudge: (by: Int) -> Unit = {},
    settleIndex: Int = -1, panelOpen: Boolean = true, value: CcValue = CcValue.NONE, onRun: () -> Unit) {
    Box(Modifier.ccSettleIn(settleIndex, panelOpen, edit.active).jiggle(control.name, .6f).then(
        if (reorder != null) Modifier.ccReorderable(control.name, reorder, edit.active, stringResource(R.string.move_control_earlier, stringResource(control.label)),
            stringResource(R.string.move_control_later, stringResource(control.label)), onMove) { onNudge(it) } else Modifier)) {
        SquareToggle(value.icon ?: control.icon(), stringResource(control.label), on, accent, cell, value.caption) { if (!edit.active) onRun() }
        if (edit.active) JiggleRemoveButton(stringResource(R.string.remove_control, stringResource(control.label)), insetX = (-7).dp, onRemove = onRemove)
    }
}

/** [detail] is the network or carrier name shown instead of "On" while the connection is on (null when Android does not give one). */
private data class ConnectivityItem(val icon: ImageVector, val label: String, val on: Boolean, val accent: Color, val detail: String? = null, val onClick: () -> Unit)

/**
 * A tile dips a little under the finger and springs back (McCal 25 Oct 2026, finishing touches): a spring from FolioMotion that follows the finger and
 * can be interrupted, scale and alpha read while drawing, and under Reduce Motion no scale at all, only the dim (DYN-6, DYN-11).
 */
@Composable
private fun Modifier.ccPress(pressed: Boolean): Modifier {
    val reduce = LocalReduceMotion.current
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed && !reduce) CC_PRESS_SCALE else 1f, FolioMotion.spring(FolioMotion.Quick), label = "tile press")
    val alpha by androidx.compose.animation.core.animateFloatAsState(if (pressed) .88f else 1f, FolioMotion.spring(FolioMotion.Quick), label = "tile press alpha")
    return graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
}

private const val CC_PRESS_SCALE = .94f

/**
 * The page a swipe along the page strip lands on: a drag of [travel] pixels (down is positive) that is at least [threshold] moves one page, down to
 * the next and up back, and never past either end. Shorter drags stay where they are.
 */
internal fun ccStripSwipeTarget(current: Int, count: Int, travel: Float, threshold: Float): Int = when {
    travel >= threshold -> (current + 1).coerceAtMost(count - 1)
    travel <= -threshold -> (current - 1).coerceAtLeast(0)
    else -> current
}

/** The leaving page thins out as it goes (a quarter of its weight left a whole page away), so a page half-way is still readable. */
internal fun ccPageAlpha(away: Float): Float = 1f - .75f * away.coerceIn(0f, 1f)

/** How far up the panel has to be pulled to close, and how fast a flick (px per second) closes it from less. */
internal const val CC_SWIPE_AWAY_DP = 96f
/** A flick up faster than this closes Control Center, in dp per second (about what 1400 px per second was on the Fold's 2.6 density), so a dense screen needs no lighter a flick. */
internal const val CC_SWIPE_AWAY_FLICK_DP = 530f
private const val CC_PAGE_SHRINK = .05f

@Composable
internal fun RoundToggle(icon: ImageVector, label: String, on: Boolean, accent: Color, size: Dp, onClick: () -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val stateText = stringResource(if (on) R.string.state_on else R.string.state_off)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(Modifier.size(size).ccPress(pressed).clip(CircleShape).background(if (on) accent else LocalCcLook.current.toggleOff)
        .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current) { haptic.toggle(!on); onClick() }
        .semantics { contentDescription = label; stateDescription = stateText; role = androidx.compose.ui.semantics.Role.Switch },
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * .46f))
    }
}

@Composable
private fun SquareToggle(icon: ImageVector, label: String, on: Boolean, accent: Color, size: Dp, caption: String? = null, onClick: () -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // A tile that holds a value says it too, so TalkBack reads "Sound mode, Vibrate" and not just on or off.
    val state = caption?.takeIf { it.isNotEmpty() } ?: stringResource(if (on) R.string.state_on else R.string.state_off)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(Modifier.size(size).ccPress(pressed).clip(RoundedCornerShape(size * .3f)).background(if (on) accent else LocalCcLook.current.tile)
        .clickable(interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, role = androidx.compose.ui.semantics.Role.Button) { haptic.toggle(!on); onClick() }
        .semantics { contentDescription = label; stateDescription = state }, contentAlignment = Alignment.Center) {
        val ink = if (on && accent == Color.White) Color.Black else Color.White
        if (caption.isNullOrEmpty()) Icon(icon, null, tint = ink, modifier = Modifier.size(size * .4f))
        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(size * .34f))
            // Short on purpose (Ring, 30s, Silent): at the largest text size it still fits a one-cell tile on one line.
            Text(caption, color = ink, fontSize = ccTileSp(FolioType.CAPTION.toFloat()), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = size * .06f))
        }
    }
}

/** The volume as a wide bar under Now Playing: a speaker icon, a fill that follows a drag or tap along it, and the percent. */
@Composable
private fun MediaVolumeBar(value: Float, width: Dp, cell: Dp, ticks: Boolean, enabled: Boolean, onValue: (Float) -> Unit) {
    val shown by androidx.compose.animation.core.animateFloatAsState(value.coerceIn(0f, 1f),
        if (LocalReduceMotion.current) androidx.compose.animation.core.snap() else FolioMotion.spring(FolioMotion.Snap), label = "media volume")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val label = stringResource(R.string.volume)
    val icon = when {
        shown <= .01f -> Icons.AutoMirrored.Rounded.VolumeOff
        shown < .5f -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }
    val height = maxOf(cell * .5f, FolioTouch.MIN.dp)
    Box(Modifier.size(width, height).clip(RoundedCornerShape(height / 2)).background(LocalCcLook.current.tile)
        .then(if (!enabled) Modifier else Modifier
            .pointerInput(Unit) { detectTapGestures { at -> onValue((at.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                var last = -1f
                detectHorizontalDragGestures(onDragStart = { last = -1f }) { change, _ ->
                    change.consume()
                    val v = (change.position.x / size.width).coerceIn(0f, 1f)
                    if (ticks && (v == 0f || v == 1f) && v != last) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick)
                    last = v
                    onValue(v)
                }
            })
        .semantics {
            contentDescription = label
            progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(value, 0f..1f)
            if (enabled) setProgress { target -> onValue(target.coerceIn(0f, 1f)); true }
        }) {
        Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(shown).background(Color.White))
        Icon(icon, null, tint = if (shown > .1f) FolioColors.MenuSurface else Color.White, modifier = Modifier.align(Alignment.CenterStart).padding(start = height * .28f).size(height * .44f))
        Text((shown * 100).toInt().toString() + "%", color = if (shown > .9f) FolioColors.MenuSurface else Color.White, fontSize = FolioType.FOOTNOTE.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = height * .3f).clearAndSetSemantics {})
    }
}

@Composable
private fun TallSlider(icon: ImageVector, label: String, value: Float, width: Dp, height: Dp,
    onStart: () -> Unit = {}, onHold: (Boolean) -> Unit = {}, ticks: Boolean = true, badge: (@Composable BoxScope.(Float) -> Unit)? = null, onLongPress: (() -> Unit)? = null, onValue: (Float) -> Unit) {
    // A change from outside (a volume key, automatic brightness) moves the fill with the same no-overshoot spring as a drag,
    // and not at all under Reduce Motion. It never ticks: the haptics below run only from the finger.
    val shown by androidx.compose.animation.core.animateFloatAsState(value.coerceIn(0f, 1f),
        if (LocalReduceMotion.current) androidx.compose.animation.core.snap() else FolioMotion.spring(FolioMotion.Snap), label = label)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var dragging by remember { mutableStateOf(false) }
    val readout by androidx.compose.animation.core.animateFloatAsState(if (dragging) 1f else 0f, FolioMotion.spring(FolioMotion.Quick), label = "slider readout")
    val holdLabel = stringResource(R.string.cc_show_options)
    Box(Modifier.size(width, height).clip(RoundedCornerShape(width * .36f)).background(LocalCcLook.current.tile)
        // A press and hold that does not move opens the control's card; a drag that starts first cancels it.
        .then(if (onLongPress == null) Modifier else Modifier.pointerInput(Unit) {
            detectTapGestures(onLongPress = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onLongPress() })
        })
        .pointerInput(Unit) {
            var last = -1f
            detectVerticalDragGestures(onDragStart = { onStart(); onHold(true); last = -1f; dragging = true },
                onDragEnd = { dragging = false; onHold(false) }, onDragCancel = { dragging = false; onHold(false) }) { change, _ ->
                change.consume()
                val v = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                // Like iOS: a tick when the slider hits its top or bottom.
                if (ticks && (v == 0f || v == 1f) && v != last) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick)
                last = v
                onValue(v)
            }
        }
        .semantics {
            contentDescription = label
            progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(value, 0f..1f)
            setProgress { target -> onStart(); onValue(target.coerceIn(0f, 1f)); true } // TalkBack can adjust it
            if (onLongPress != null) onLongClick(holdLabel) { onLongPress(); true }
        }) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(shown).background(Color.White))
        Icon(icon, null, tint = if (shown > .18f) FolioColors.MenuSurface else Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = width * .22f).size(width * .36f))
        // The number while a finger is on it, over the part above the fill: it fades in and out and never moves the slider.
        // Dark once the white fill reaches it, like the icon below, so it stays readable at 100%.
        val readoutOnFill = shown > 1f - (width * .22f + FolioType.FOOTNOTE.dp / 2) / height
        Text((shown * 100).toInt().toString(), color = if (readoutOnFill) FolioColors.MenuSurface else Color.White, fontSize = FolioType.FOOTNOTE.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = width * .22f).graphicsLayer { alpha = readout })
        // A chip at the top (Auto brightness) steps aside for the number while a finger is on the slider.
        badge?.invoke(this, 1f - readout)
    }
}

/**
 * Auto brightness as a chip on the brightness slider: green while the phone sets the brightness, dark while the person does.
 * A switch to TalkBack, named "Auto brightness"; its target is the slider's width by 48 dp, the drawn pill smaller.
 */
@Composable
private fun BoxScope.AutoBrightnessChip(on: Boolean, width: Dp, alpha: Float, onClick: () -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val name = stringResource(R.string.cc_auto_brightness)
    val stateText = stringResource(if (on) R.string.state_on else R.string.state_off)
    // The word follows the font size only up to 1.3 times: it lives on a slider as wide as one cell (the full size is in the words for TalkBack).
    val font = with(LocalDensity.current) { (FolioType.FOOTNOTE * minOf(fontScale, 1.3f)).dp.toSp() }
    Box(Modifier.align(Alignment.TopCenter).size(width, FolioTouch.MIN.dp).graphicsLayer { this.alpha = alpha }
        .clickable(role = androidx.compose.ui.semantics.Role.Switch) { haptic.toggle(!on); onClick() }
        .semantics(mergeDescendants = true) { contentDescription = name; stateDescription = stateText },
        contentAlignment = Alignment.Center) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) AccentGreen else FolioColors.MenuSurface.copy(alpha = .72f))
            // The pill stays inside a slider that is one small cell wide (six and eight columns, a narrow window): "Auto" was cut off at its edge.
            .padding(horizontal = (width * .1f).coerceAtMost(FolioSpace.COMPACT.dp), vertical = FolioSpace.TINY.dp)) {
            Text(stringResource(R.string.cc_auto), color = if (on) FolioColors.MenuSurface else Color.White, fontSize = font, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                modifier = Modifier.clearAndSetSemantics {})
        }
    }
}

/** The height of the row the switch stands in at the top of a panel (the 48 dp touch target of its buttons), kept free where the switch is drawn once above both panels. */
private const val PANEL_SWITCH_ROW_DP = 48

private val NotifGlass = FolioGlass.card
private val AccentBlue = FolioColors.Blue
private val AccentGreen = FolioColors.Green
private val AccentOrange = FolioColors.Orange
private val AccentPurple = FolioColors.Indigo
private val AccentRed = FolioColors.Red

private class DeviceControls(private val context: Context) {
    private val camera = context.getSystemService(CameraManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val torchId = runCatching {
        camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
    }.getOrNull()

    val hasTorch get() = torchId != null
    var torchOn by mutableStateOf(false); private set
    // Both sliders follow the phone while the panel is up (SystemLevels.kt): the side keys, the system volume panel, a mute,
    // automatic brightness. The volume slider is the music stream. A held slider ignores outside changes until release.
    private val volumeLevel = LiveLevel(0f)
    private val brightnessLevel = LiveLevel(.5f)
    val volume get() = volumeLevel.value
    val brightness get() = brightnessLevel.value
    /** Whether the phone sets the brightness by itself, and whether it says (the setting is missing on some). Follows the system, like the sliders. */
    var brightnessAuto by mutableStateOf(false); private set
    var autoBrightnessKnown by mutableStateOf(false); private set
    private var manualModeSet = false
    private fun applyMode(reading: SystemReading) {
        brightnessAuto = reading.brightnessMode == BrightnessMode.AUTO
        autoBrightnessKnown = reading.brightnessMode != BrightnessMode.UNKNOWN
        // Automatic brightness, or another app, took the mode: the next drag must switch it back to manual.
        manualModeSet = reading.brightnessManual
    }
    var rotationLocked by mutableStateOf(false); private set
    var dndOn by mutableStateOf(false); private set
    var bluetoothOn by mutableStateOf(false); private set
    var powerSaveOn by mutableStateOf(false); private set
    /** The ringer (AudioManager.RINGER_MODE_*), the screen timeout in ms (0 when unknown) and Night Light, re-read whenever the volume observers fire. */
    var ringer by mutableStateOf(AudioManager.RINGER_MODE_NORMAL); private set
    var screenTimeoutMs by mutableStateOf(0); private set
    var nightLightOn by mutableStateOf(false); private set

    private fun readValues() {
        ringer = runCatching { audio.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        screenTimeoutMs = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT) }.getOrDefault(0)
        nightLightOn = runCatching { Settings.Secure.getInt(context.contentResolver, NIGHT_LIGHT_KEY, 0) == 1 }.getOrDefault(false)
    }

    /** Steps Ring, Vibrate, (Silent where Do Not Disturb access lets Folio set it). False when nothing could be set, so the tile can open the access page. */
    fun cycleRinger(): Boolean {
        val next = ccNextRinger(ringer, notifications.isNotificationPolicyAccessGranted)
        val set = runCatching { audio.ringerMode = next }.isSuccess
        if (set) ringer = runCatching { audio.ringerMode }.getOrDefault(next)
        return set
    }

    /** Steps the screen timeout through [CC_TIMEOUTS]. False when "Modify system settings" has not been granted. */
    fun cycleScreenTimeout(): Boolean {
        if (!Settings.System.canWrite(context)) return false
        val next = ccNextTimeout(screenTimeoutMs)
        val set = runCatching { Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, next) }.isSuccess
        if (set) screenTimeoutMs = next
        return set
    }

    /** Switches Night Light when Folio holds WRITE_SECURE_SETTINGS; false when it does not (the tile then opens Night Light's own page). */
    fun toggleNightLight(): Boolean {
        if (context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false
        val set = runCatching { Settings.Secure.putInt(context.contentResolver, NIGHT_LIGHT_KEY, if (nightLightOn) 0 else 1) }.isSuccess
        if (set) nightLightOn = !nightLightOn
        return set
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchId) {
                val was = torchOn
                torchOn = enabled
            }
        }
    }

    private val levels = SystemLevels(context) { reading ->
        volumeLevel.fromOutside(reading.volume)
        brightnessLevel.fromOutside(reading.brightness)
        applyMode(reading)
        readValues()
    }

    fun start() {
        runCatching { camera.registerTorchCallback(torchCallback, null) }
        levels.read().let { volumeLevel.fromOutside(it.volume); brightnessLevel.fromOutside(it.brightness); applyMode(it) }
        levels.start()
        rotationLocked = runCatching { Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 0 }.getOrDefault(false)
        dndOn = notifications.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        bluetoothOn = runCatching { context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false)
        powerSaveOn = runCatching { context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true }.getOrDefault(false)
        readValues()
    }

    /** Unregisters everything start() registered: the torch callback and the volume, brightness and screen observers. */
    fun stop() { levels.stop(); runCatching { camera.unregisterTorchCallback(torchCallback) } }

    /** A finger went down on, or came up from, a slider. On release the latest outside change lands, then the real value is read. */
    fun holdVolume(down: Boolean) { if (down) volumeLevel.hold() else { volumeLevel.release(); levels.requestRefresh() } }
    fun holdBrightness(down: Boolean) { if (down) brightnessLevel.hold() else { brightnessLevel.release(); levels.requestRefresh() } }

    /** A stream's volume as 0 to 1 (Ring and Alarm as well as Media, for the volume card). */
    fun streamFraction(stream: Int): Float {
        val max = audio.getStreamMaxVolume(stream); val min = audio.getStreamMinVolume(stream)
        return if (max <= min) 0f else ((audio.getStreamVolume(stream) - min).toFloat() / (max - min)).coerceIn(0f, 1f)
    }

    /** Sets a stream other than Media; Android may refuse Ring while Do Not Disturb is on, which is left as it was. */
    fun setStreamVolume(stream: Int, value: Float) {
        val max = audio.getStreamMaxVolume(stream); val min = audio.getStreamMinVolume(stream)
        runCatching { audio.setStreamVolume(stream, volumeStep(value, min, max), 0) }
    }

    /** Shows Android's own volume panel. */
    fun showVolumePanel() { runCatching { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI) } }

    fun toggleTorch() { torchId?.let { id -> runCatching { camera.setTorchMode(id, !torchOn) } } }

    fun changeVolume(value: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, volumeStep(value, min, max), 0); volumeLevel.fromUser(value) }
    }

    /** Returns false when "Modify system settings" hasn't been granted yet. */
    fun changeBrightness(value: Float): Boolean {
        if (!Settings.System.canWrite(context)) return false
        val level = (value * 255).toInt().coerceIn(1, 255)
        if (level == (brightness * 255).toInt()) return true // skip identical writes while dragging
        brightnessLevel.fromUser(value)
        runCatching {
            // Dragging the slider means the person is choosing the level, so Auto goes off (the Auto chip shows it and turns it back on).
            if (!manualModeSet) {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                manualModeSet = true
                brightnessAuto = false
            }
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, level)
        }
        return true
    }

    /** Turns Auto brightness on or off from the chip. Returns false when "Modify system settings" hasn't been granted yet. */
    fun setBrightnessAuto(on: Boolean): Boolean {
        if (!Settings.System.canWrite(context)) return false
        runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (on) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            brightnessAuto = on
            manualModeSet = !on
        }
        levels.requestRefresh()
        return true
    }

    fun toggleRotationLock(): Boolean {
        if (!Settings.System.canWrite(context)) return false
        runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (rotationLocked) 1 else 0)
            rotationLocked = !rotationLocked
        }
        return true
    }

    /** Returns false when Do Not Disturb access hasn't been granted yet. */
    fun toggleDnd(): Boolean {
        if (!notifications.isNotificationPolicyAccessGranted) return false
        notifications.setInterruptionFilter(if (dndOn) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        dndOn = !dndOn
        return true
    }

    fun writeSettingsIntent() = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
}


private fun androidx.compose.ui.hapticfeedback.HapticFeedback.toggle(on: Boolean) = performHapticFeedback(
    if (on) androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOn else androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOff)


@Composable
private fun Module(modifier: Modifier, color: Color? = null, content: @Composable BoxScope.() -> Unit) {
    val look = LocalCcLook.current
    Box(modifier.clip(RoundedCornerShape(26.dp)).background(color ?: look.tile)
        .border(look.edge, RoundedCornerShape(26.dp)), content = content)
}

@Composable
private fun GlassIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    // The drawn circle and its icon follow the font size the person chose (up to a third larger), inside a target that never drops below 48 dp.
    val grow = ccIconScale(LocalDensity.current.fontScale)
    Box(Modifier.minimumInteractiveComponentSize().clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) { Box(Modifier.size((34 * grow).dp).clip(CircleShape).background(NotifGlass), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size((18 * grow).dp))
    } }
}

@Composable
private fun PanelPill(label: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = FolioTouch.MIN.dp).clip(RoundedCornerShape(50)).background(NotifGlass).clickable(onClick = onClick)
        .padding(horizontal = FolioSpace.COMFY.dp, vertical = FolioSpace.MEDIUM.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontSize = FolioType.FOOTNOTE.sp, fontWeight = FontWeight.Medium)
    }
}

/** How far a drag has to take a Control Center page (as a fraction of its height) before letting go turns it. */
private const val CC_PAGE_TURN = .12f

/** How much Control Center's header and strip icons grow with the font size: never smaller than drawn, never past a third larger, so they stay inside their 48 dp targets. */
internal fun ccIconScale(fontScale: Float): Float = fontScale.coerceIn(1f, 4f / 3f)

/** Text on a control tile, [base] sp at normal size and growing with the system text size only up to 1.3x: the tile does not grow with it, so past that the text would not fit. */
@Composable
private fun ccTileSp(base: Float): androidx.compose.ui.unit.TextUnit =
    with(LocalDensity.current) { (base * minOf(fontScale, 1.3f)).dp.toSp() }
