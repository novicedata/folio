@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.mccal.folio

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.PixelFormat
import kotlin.math.roundToInt
import android.os.Process
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import org.json.JSONObject

/** Set by MainActivity: while Folio's Home is showing, the everywhere overlays step aside. */
internal object FolioForeground {
    val visible = MutableStateFlow(false)
    /** When Home last paused (uptime ms), so a shortcut that starts on top of Home can tell Home is what is underneath. */
    @Volatile var pausedAt = 0L
    /** Whether Home paused only an instant ago, which is what starting a shortcut activity over it looks like. */
    fun justPaused(now: Long = android.os.SystemClock.uptimeMillis()): Boolean = !visible.value && now - pausedAt in 0..HOME_JUST_PAUSED_MS
    const val HOME_JUST_PAUSED_MS = 1_000L
}

/** Lifecycle for ComposeViews that live in windows with no activity behind them: accessibility overlays and the StandBy glow on another display. */
internal class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    fun start() { saved.performRestore(null); registry.currentState = Lifecycle.State.RESUMED }
    fun stop() { registry.currentState = Lifecycle.State.DESTROYED }
}

/**
 * Folio's panels, the pull-down strip and the big-buttons bar over every app, drawn from the shade-gesture accessibility service.
 * Windows are sized to their visible parts so the rest of the screen keeps working normally.
 */
internal class EverywhereOverlay(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val prefs = service.getSharedPreferences(SettingKeys.PREFS, 0)
    private val owner = OverlayOwner()
    private val density get() = service.resources.displayMetrics.density

    private var buttons: ComposeView? = null
    private var crackgate: ComposeView? = null
    private var buttonSettings: ButtonBarSettings? = null
    private var buttonParams: WindowManager.LayoutParams? = null
    private companion object { const val SHADE_WAIT_MS = 45_000L; const val PULL_ENTRY_WAIT_MS = 700L; const val SNAPSHOT_WAIT_MS = 260L; const val SHADE_CLOSE_MS = 450L }

    private data class Settings(val buttons: ButtonBarSettings = ButtonBarSettings(),
        val reduceMotion: Boolean = false, val shadePull: Boolean = false, val shadeOverApps: Boolean = false, val folioPanels: Boolean = true,
        val verticalStatus: Boolean = true,
        val pullTarget: PullTarget = PullTarget.BOTH, val crackgate: Boolean = false, val shadePullTab: Boolean = true)
    /** Buttons in Every App (Settings › In Every App). */
    internal data class ButtonBarSettings(val on: Boolean = false, val height: Float = 52f, val width: Float = .5f,
        val androidOrder: Boolean = false, val light: Boolean = false, val fade: Boolean = true)
    private val settings = MutableStateFlow(readSettings())
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key != SettingKeys.STATE) return@OnSharedPreferenceChangeListener
        val next = readSettings()
        if (next == settings.value) return@OnSharedPreferenceChangeListener // layout saves don't touch overlays
        settings.value = next
        sync()
    }
    private var foregroundJob: kotlinx.coroutines.Job? = null
    private val scopeJob = kotlinx.coroutines.SupervisorJob()
    private val scope by lazy { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate + scopeJob) }
    /** Whether the app in front has hidden the system bars, watched only while an overlay depends on it. */
    private var fullScreen = false
    private var fullScreenJob: kotlinx.coroutines.Job? = null

    private val recordingWatch = RecordingWatch(PrivateViewState.OVERLAY)

    fun start() {
        owner.start()
        TriggerSignals.acquire(service)
        // The overlay can stay on screen over another app while that app is recorded, with Folio's own window stopped.
        PrivateRecording.load(service)
        ScreenshotSwap.load(service) // the saved Swap Apps rules, so a swapped app is never named without Home
        recordingWatch.start(wm, service.mainExecutor)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        // Going Home takes the user away from whatever the panels were drawn over, so they go too.
        foregroundJob = scope.launch { FolioForeground.visible.collect { sync(); if (it) removeShade() } }
        // The Crackgate joke: CrackgateOwner decides when it is up, this only draws it (and a window that is already up stays across a restart of the overlay).
        scope.launch { CrackgateOwner.shown.collect { showCrackgate(it) } }
        sync()
    }

    fun stop() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        scopeJob.cancel()
        fullScreenJob?.cancel(); fullScreenJob = null
        removeButtons(); removeShade(); pullStrip.remove(); pullTabs.remove()
        CrackgateOwner.stop(); removeCrackgate()
        TriggerSignals.release()
        recordingWatch.stop(wm)
        owner.stop()
    }

    // The Crackgate window is left alone here on purpose: it is MATCH_PARENT, so it follows the display, and recreating it would fade it in again and replay its changes.
    fun onConfigurationChanged() { removeButtons(); removeShade(); pullStrip.remove(); pullTabs.remove(); sync() }

    /**
     * Draws the Crackgate joke over whatever is on screen, or takes it down for null. The window is click-through (not touchable, not focusable),
     * so every touch goes to the app underneath, and hidden from TalkBack, as it is only a picture.
     */
    private fun showCrackgate(shown: CrackgateShown?) {
        if (shown == null) { removeCrackgate(); return }
        if (crackgate != null) return
        val view = ComposeView(service).apply {
            setViewTreeLifecycleOwner(owner); setViewTreeSavedStateRegistryOwner(owner)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            setContent { CrackgateFault(shown) }
        }
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT).apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
        view.visibility = if (crackgateVisible(FolioForeground.visible.value)) View.VISIBLE else View.INVISIBLE
        if (runCatching { wm.addView(view, params) }.isSuccess) crackgate = view else CrackgateOwner.stop()
    }

    private fun removeCrackgate() { crackgate?.let { runCatching { wm.removeView(it) } }; crackgate = null }

    /**
     * The system bars tell us when an app has gone full screen: video players, games and readers hide them, and
     * the display's own insets report that even from a service. Only sampled while an overlay cares.
     */
    private fun fullScreenNow(): Boolean = runCatching {
        !wm.currentWindowMetrics.windowInsets.isVisible(android.view.WindowInsets.Type.statusBars())
    }.getOrDefault(false)

    /**
     * How much room Android keeps at the bottom for itself: the three buttons, or the gesture strip, which apps
     * are told not to cover because the swipe there always belongs to the system.
     */
    private fun navigationInset(): Int = runCatching {
        val insets = wm.currentWindowMetrics.windowInsets
        maxOf(insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom,
            insets.getInsets(android.view.WindowInsets.Type.mandatorySystemGestures()).bottom)
    }.getOrDefault((24 * density).toInt())

    private fun landscapeNow(): Boolean =
        service.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    /** The unfolded screen: the same size-class rule Home uses, so it is wide in any pose and never "turned sideways". */
    private fun onUnfoldedScreen(): Boolean = service.resources.configuration.let {
        layoutScreenFor(it.screenWidthDp.toFloat(), it.screenHeightDp.toFloat(), it.classScale) != LayoutScreen.COVER
    }

    private fun watchFullScreen(needed: Boolean) {
        if (!needed) { fullScreenJob?.cancel(); fullScreenJob = null; fullScreen = false; return }
        if (fullScreenJob != null) return
        fullScreenJob = scope.launch {
            while (true) {
                val now = fullScreenNow()
                if (now != fullScreen) { fullScreen = now; sync() }
                kotlinx.coroutines.delay(600)
            }
        }
    }

    private fun readSettings(): Settings = runCatching {
        val j = JSONObject(prefs.getString(SettingKeys.STATE, "{}") ?: "{}")
        Settings(ButtonBarSettings(j.optBoolean(SettingKeys.BUTTON_BAR, false),
                j.optDouble(SettingKeys.BUTTON_BAR_HEIGHT, 52.0).toFloat().coerceIn(44f, 60f),
                j.optDouble(SettingKeys.BUTTON_BAR_WIDTH, .5).toFloat().coerceIn(.3f, .8f),
                j.optBoolean(SettingKeys.BUTTON_BAR_ANDROID_ORDER, false), j.optBoolean(SettingKeys.BUTTON_BAR_LIGHT, false),
                j.optBoolean(SettingKeys.BUTTON_BAR_FADE, true)),
            j.optBoolean("reduceMotion", false),
            j.optBoolean("shadePull", false), j.optBoolean("shadeOverApps", false), j.optBoolean("folioPanels", true),
            j.optBoolean("verticalStatus", true),
            pullTargetFrom(j.optString("pullTarget").ifEmpty { null }),
            crackgate = j.optJSONObject("duet")?.optBoolean("crackgate", false) == true, shadePullTab = j.optBoolean("shadePullTab", true))
    }.getOrDefault(Settings())

    private fun sync() {
        val s = settings.value.let { if (SafeMode.active) it.copy(buttons = ButtonBarSettings()) else it }
        val home = FolioForeground.visible.value
        // Over Folio itself the fault stays hidden (it keeps its timer and its shake and screen-off listeners); it shows again over other apps.
        crackgate?.visibility = if (crackgateVisible(home)) View.VISIBLE else View.INVISIBLE
        // The joke goes the moment its switch is turned off or its gate is shut.
        if (CrackgateOwner.shown.value != null) {
            if (!s.crackgate || !FeatureGate.CRACKGATE.isOpen(service)) CrackgateOwner.stop() else CrackgateOwner.onFolioReduceMotion(s.reduceMotion)
        }
        val pullPossible = pullStripWanted(s.shadePull, s.shadeOverApps, s.folioPanels, SafeMode.active, home, false)
        // Over Home the strip stands on the status switch alone (27.b.8.11.27): the bar is hidden
        // there, so without it the first pull from the top edge is spent revealing the bar and
        // only the second opens the shade. The strip catches that first pull. It never reaches
        // Home through the pull switch above — that rule keeps Folio's own Home out on purpose.
        val homeStrip = home && homeStripWanted(s.verticalStatus, SafeMode.active)
        watchFullScreen(!home && (s.buttons.on || pullPossible))
        if ((pullPossible && !fullScreen) || homeStrip) pullStrip.add() else pullStrip.remove()
        // Where the app is full screen the system keeps the swipe from the top, so two small tabs stand in for the strip.
        if (pullTabWanted(pullPossible, s.shadePullTab, fullScreen)) pullTabs.add() else pullTabs.remove()
        // The bar presses the same buttons the system's does, so it steps aside where the system's bar does.
        if (s.buttons.on && !home && !fullScreen) addButtons(s.buttons) else removeButtons()
    }

    // ---- Folio's panels over other apps ------------------------------------------------------

    private data class ShadeConfig(val overApps: Boolean, val panels: Boolean,
        val controls: List<String>, val size: PanelSize, val centered: Boolean, val left: Boolean = false,
        val look: CcLook = CcLook.CLEAR, val options: CcOptions = CcOptions(), val ccLayout: CcSavedLayout? = null)

    private fun readShadeConfig(): ShadeConfig = runCatching {
        val j = JSONObject(prefs.getString(SettingKeys.STATE, "{}") ?: "{}")
        ShadeConfig(j.optBoolean("shadeOverApps", false), j.optBoolean("folioPanels", true),
            j.optJSONArray("ccControls")?.let { a -> (0 until a.length()).map(a::getString).filter { name -> CcControl.entries.any { it.name == name } } }
                ?: CcControl.DEFAULTS,
            runCatching { PanelSize.valueOf(j.optString("ccSize")) }.getOrDefault(PanelSize.STANDARD), j.optBoolean("ccCentered", false),
            j.optBoolean("ccLeft", false),
            runCatching { CcLook.valueOf(j.optString("ccLook")) }.getOrDefault(CcLook.CLEAR), CcOptions.read(j),
            // The layout made in the editor, so over an app Control Center is arranged as it is on Home.
            ccLayoutFromJson(j.optJSONObject("ccLayout")))
    }.getOrDefault(ShadeConfig(false, true, CcControl.DEFAULTS, PanelSize.STANDARD, false))

    private var shade: ComposeView? = null
    private val shadePanel = MutableStateFlow<ShadePanel?>(null)
    private var shadeMonitor: DeviceStatusMonitor? = null
    private var shadeTimer: kotlinx.coroutines.Job? = null
    private var shadeReceiverOn = false
    private val shadeRemoval = Runnable { removeShade() }
    private val shadeScreenOff = object : BroadcastReceiver() { override fun onReceive(context: Context, intent: Intent) { removeShade() } }

    /**
     * Draws Folio's Notification Center or Control Center over the open app, for the actions that ask for the shade (a phone's
     * one-hand operation, a Routine, a shortcut). Returns false, and draws nothing, when the phone's own shade should open instead:
     * the switch is off, Safe Mode is on, or the phone is locked. The window is not focusable, so Back goes to the app underneath and
     * the panels close by a tap outside, a swipe up, going Home, the screen turning off, or after a short wait.
     */
    fun openShade(panel: ShadePanel): Boolean {
        // Folio's own Notification Center is gone: the phone's shade answers for notifications, so this draws nothing.
        if (panel == ShadePanel.NOTIFICATIONS) return false
        val config = readShadeConfig()
        val locked = service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: true
        if (!shadeOverAppsWanted(config.overApps, config.panels, SafeMode.active, locked, panel)) return false
        shadePanel.value = panel
        shadeTimer?.cancel(); shadeTimer = scope.launch { kotlinx.coroutines.delay(SHADE_WAIT_MS); closeShade() }
        shade?.removeCallbacks(shadeRemoval) // opened again while it was closing: keep it
        setShadeTouchable(true)
        if (shade != null) { animateShadeBlur(shadeBlurPx); return true } // already up (or closing): the panel changes in place and the blur comes back
        // The look Home gives the panels (tinted cards, glass strength, blur) comes from the same saved state, so over an app they read the same.
        val wallpaperTone = runCatching { android.app.WallpaperManager.getInstance(service).androidWallpaperTone(service) }.getOrDefault(WallpaperTone())
        val look = runCatching { decodeLauncherState(prefs.getString(SettingKeys.STATE, "{}") ?: "{}", null) }.getOrNull()
        // Home blurs behind its panels by Settings › Blur; over an app the window does the same, when the phone allows blurring windows.
        shadeBlurPx = look?.let { (it.panelBlur * 32 * density).toInt() }?.takeIf { it >= 2 && wm.isCrossWindowBlurEnabled } ?: 0
        // Where the window cannot be blurred (One UI turns it off) and Blur is on, a screenshot is taken before the panel exists, shrunk and blurred once off
        // the main thread, and shown behind the panels; Folio's frosted glass stands in while it is on its way or if the phone refuses it.
        val wantSnapshot = shadeBlurPx == 0 && look != null && look.panelBlur >= .05f && !look.reduceTransparency && SystemShadeAccessibilityService.canSnapshot()
        val request = ++shadeRequest
        fun show(snapshot: android.graphics.Bitmap?) {
            if (request != shadeRequest || shade != null) { snapshot?.recycle(); return }
            shadeBackdrop.value = snapshot?.asImageBitmap()
            val monitor = DeviceStatusMonitor(service).also { it.onStart(owner) }
            val view = ComposeView(service).apply {
                setViewTreeLifecycleOwner(owner); setViewTreeSavedStateRegistryOwner(owner)
                setContent { FolioFontScope {
                    val current by shadePanel.collectAsStateWithLifecycle()
                    val status by monitor.state.collectAsStateWithLifecycle()
                    val reduceMotion = settings.collectAsStateWithLifecycle().value.reduceMotion
                    // The window is added with its panel already chosen, which would start the animation at its end: open one frame later,
                    // on the same spring Home's own panels use, so the shade slides in like them and closes the way it opened.
                    var shown by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { shown = true }
                    val progress by rememberSettlingProgress(if (current != null && shown) 1f else 0f,
                        MotionSpeed.spring(.86f, androidx.compose.animation.core.Spring.StiffnessMediumLow))
                    val wide = androidx.compose.ui.platform.LocalConfiguration.current.fitsRegularHomeLayout()
                    CompositionLocalProvider(LocalShadeOverApps provides true, LocalDeviceStatus provides status,
                        LocalReduceMotion provides reduceMotion, LocalShadeBackdropBlur provides (shadeBlurPx > 0), LocalShadeBackdropImage provides shadeBackdrop.collectAsStateWithLifecycle().value, LocalWallpaperTone provides wallpaperTone,
                        LocalTintOptions provides (look?.let { tintOptionsFor(it, wide) } ?: TintOptions()),
                        LocalGlassLook provides (look?.let { GlassLook(it.widgetGlass, it.glassOutline) } ?: GlassLook())) {
                        TopPanels(current, { progress }, status, onClose = { closeShade() },
                            // "Android notifications" and the like ask for the phone's own shade: ours closes while it opens.
                            onSystemPanel = { p -> closeShade(); SystemShadeAccessibilityService.open(service, p) },
                            ccControls = config.controls,
                            ccSize = config.size, ccCentered = config.centered, ccLeft = config.left, ccLook = config.look, ccOptions = config.options, ccLayout = config.ccLayout)
                    }
                } }
            }
            val params = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT).apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
            if (shadeBlurPx > 0) params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            if (runCatching { wm.addView(view, params) }.isFailure) { monitor.onStop(owner); shadePanel.value = null; shadeTimer?.cancel(); return }
            shade = view; shadeMonitor = monitor
            animateShadeBlur(shadeBlurPx)
            if (!shadeReceiverOn) { runCatching { service.registerReceiver(shadeScreenOff, IntentFilter(Intent.ACTION_SCREEN_OFF)); shadeReceiverOn = true } }
        }
        if (wantSnapshot) {
            var arrived = false
            val asked = android.os.SystemClock.elapsedRealtime()
            val finish: (android.graphics.Bitmap?) -> Unit = { snapshot ->
                if (!arrived) { arrived = true; show(snapshot) }
                // A phone that is slow to hand over the picture (a big screen, One UI) used to lose it: the panel was already up on the frosted
                // glass and the late picture was thrown away, so the blur never showed. It fades in under the panel when it comes.
                else if (snapshot != null) lateBackdrop(request, snapshot, android.os.SystemClock.elapsedRealtime() - asked)
            }
            SystemShadeAccessibilityService.takeBackdrop(finish)
            scope.launch { kotlinx.coroutines.delay(SNAPSHOT_WAIT_MS); finish(null) }
        } else show(null)
        return true
    }

    /** The blurred picture of the app, arrived after the panel was drawn: shown if that panel is still up and has no picture, otherwise dropped. */
    private fun lateBackdrop(request: Int, snapshot: android.graphics.Bitmap, tookMs: Long) {
        if (request == shadeRequest && shade != null && shadePanel.value != null && shadeBackdrop.value == null) {
            android.util.Log.i("FolioShade", "backdrop arrived late, after $tookMs ms")
            shadeBackdrop.value = snapshot.asImageBitmap()
        } else snapshot.recycle()
    }

    private fun closeShade() {
        if (shade == null) shadeRequest++ // a request still waiting for its picture is dropped
        shadePanel.value = null
        shadeTimer?.cancel()
        // The panels take about 0.4 s to settle shut; taps go through to the app underneath meanwhile, and the window goes after.
        setShadeTouchable(false)
        animateShadeBlur(0)
        shade?.postDelayed(shadeRemoval, SHADE_CLOSE_MS)
    }

    private var shadeBlurPx = 0
    private var shadeRequest = 0
    internal val shadeBackdrop = MutableStateFlow<androidx.compose.ui.graphics.ImageBitmap?>(null)
    private var shadeBlurAnimator: android.animation.ValueAnimator? = null

    /**
     * Moves the blur behind the shade to [target] over about the time the panels take, a step at a time rather than in one jump; with
     * Reduce Motion it is set at once. A window without the blur flag (blur off, or the phone not blurring windows) is left alone.
     */
    private fun animateShadeBlur(target: Int) {
        val view = shade ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        if (params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND == 0) return
        shadeBlurAnimator?.cancel()
        fun apply(radius: Int) { params.blurBehindRadius = radius; runCatching { wm.updateViewLayout(view, params) } }
        if (settings.value.reduceMotion || params.blurBehindRadius == target) { apply(target); return }
        shadeBlurAnimator = android.animation.ValueAnimator.ofInt(params.blurBehindRadius, target).apply {
            duration = SHADE_CLOSE_MS / 2
            addUpdateListener { apply(it.animatedValue as Int) }
            start()
        }
    }

    /** While it closes, the shade only draws: the app underneath gets the touches. */
    private fun setShadeTouchable(touchable: Boolean) {
        val view = shade ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        val flags = if (touchable) params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv() else params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if (flags != params.flags) { params.flags = flags; runCatching { wm.updateViewLayout(view, params) } }
    }

    internal fun removeShade() {
        shadeRequest++ // a request still waiting for its picture must not add a window after this (Home came to the front, or the configuration changed)
        shadeTimer?.cancel(); shadeTimer = null
        shadeBlurAnimator?.cancel(); shadeBlurAnimator = null
        shade?.let { it.removeCallbacks(shadeRemoval); runCatching { wm.removeView(it) } }; shade = null
        shadePanel.value = null
        // The blurred picture of the app behind the panel goes with the panel. Only let go of, not recycled: a frame may still be drawing it.
        shadeBackdrop.value = null
        shadeMonitor?.onStop(owner); shadeMonitor = null
        if (shadeReceiverOn) { runCatching { service.unregisterReceiver(shadeScreenOff) }; shadeReceiverOn = false }
    }

    // ---- Pull down from the top edge: see PullStrip ------------------------------------------

    private val pullStrip = PullStrip(service, wm) { panel -> pullFromEdge(panel) }

    /** A pull on the strip or on one of the tabs: Folio's panel, or the phone's own, by the choice made in Settings. */
    private fun pullFromEdge(panel: ShadePanel) {
        // The choice is read now, at the pull, so changing it needs no restart. A panel that is not Folio's here is the phone's own.
        if (panel == ShadePanel.NOTIFICATIONS || !pullOpensFolio(panel, settings.value.pullTarget)) { SystemShadeAccessibilityService.open(service, panel); return }
        // Through the same transparent entry a shortcut uses: a shade opened with an activity of ours in front gets the blur behind it,
        // and one opened from the service alone did not on the Android 17 emulator (the blur layer stayed invisible).
        val entry = ShadeShortcutQuickSettings::class.java
        val before = ShadeShortcutActivity.created.get()
        val started = runCatching { service.startActivity(Intent(service, entry).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (!started && !openShade(panel)) SystemShadeAccessibilityService.open(service, panel)
        // A start the system quietly refuses throws nothing and shows nothing: if the entry never ran, open the panel directly (no blur, but it opens).
        else if (started) scope.launch {
            kotlinx.coroutines.delay(PULL_ENTRY_WAIT_MS)
            if (ShadeShortcutActivity.created.get() == before && !openShade(panel)) SystemShadeAccessibilityService.open(service, panel)
        }
    }

    private val pullTabs = PullTabs(service, wm) { panel -> pullFromEdge(panel) }

    // ---- Buttons in Every App ----------------------------------------------------------------

    /**
     * A large Back / Home / Recents bar for people who find the system's buttons too small, especially on the inner
     * screen. It floats above the app, presses the same buttons Android's own bar does, and gets out of the way in
     * full-screen apps.
     */
    private fun addButtons(s: ButtonBarSettings) {
        if (buttons != null) { if (buttonSettings != s) { removeButtons(); addButtons(s) }; return }
        buttonSettings = s
        val view = ComposeView(service).apply {
            setViewTreeLifecycleOwner(owner); setViewTreeSavedStateRegistryOwner(owner)
            setContent { FolioFontScope { ButtonBar(s, onAction = { service.performGlobalAction(it) }, onLift = ::liftButtons) } }
        }
        val params = WindowManager.LayoutParams(
            (service.resources.displayMetrics.widthPixels * s.width).toInt(), (s.height * density).toInt() + (20 * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            // Above Android's own navigation, whether that's the gesture strip or the three buttons, plus any
            // lift the bar was dragged to on this screen.
            y = navigationInset() + (10 * density).toInt() +
                (ButtonBarPosition.load(service, wideScreen(), landscapeNow()) * density).toInt()
        }
        runCatching { wm.addView(view, params); buttons = view; buttonParams = params }
    }

    /**
     * Long-press and drag moves the bar up the screen, the way the island moves: it gets it off the keyboard, off
     * an app's own bottom bar, or wherever it's in the way. The spot is kept per screen and orientation.
     */
    private fun liftButtons(deltaPx: Float, done: Boolean) {
        val view = buttons ?: return
        val params = buttonParams ?: return
        val floor = navigationInset() + (10 * density).toInt()
        val ceiling = (service.resources.displayMetrics.heightPixels * .6f).toInt()
        params.y = liftedBarOffset((params.y - deltaPx).toInt(), floor, ceiling)
        runCatching { wm.updateViewLayout(view, params) }
        if (done) ButtonBarPosition.save(service, wideScreen(), landscapeNow(), (params.y - floor) / density)
    }

    private fun wideScreen(): Boolean = service.resources.configuration.smallestScreenWidthDp >= 600

    private fun removeButtons() {
        buttons?.let { runCatching { wm.removeView(it) } }; buttons = null; buttonSettings = null; buttonParams = null
    }


}

/**
 * Whether Android is on gesture navigation rather than the three buttons. Big Buttons is meant to replace small
 * system buttons, so the settings page says when both would be on screen at once.
 */
internal fun gestureNavigation(context: android.content.Context): Boolean =
    runCatching { android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_mode") == 2 }.getOrDefault(true)

/**
 * Where the buttons were dragged to, as a lift in dp above their resting place at the bottom. Saved beside the
 * island's own dragged position, per screen and orientation: a spot picked in landscape means nothing once it turns.
 */
internal object ButtonBarPosition {
    private fun key(wide: Boolean, landscape: Boolean) =
        "button_bar_lift_" + (if (wide) "inner" else "cover") + (if (landscape) "_landscape" else "")

    fun load(context: android.content.Context, wide: Boolean, landscape: Boolean): Float =
        context.getSharedPreferences("folio", 0).getFloat(key(wide, landscape), 0f)

    fun save(context: android.content.Context, wide: Boolean, landscape: Boolean, liftDp: Float) {
        context.getSharedPreferences("folio", 0).edit().putFloat(key(wide, landscape), liftDp).apply()
    }

    fun reset(context: android.content.Context) {
        context.getSharedPreferences("folio", 0).edit().apply {
            for (wide in listOf(true, false)) for (landscape in listOf(true, false)) remove(key(wide, landscape))
        }.apply()
    }
}

/** Whether the island should step aside right now: shared by the service and its tests. */
internal fun overlayStepsAside(hideFullScreen: Boolean, hideLandscape: Boolean, fullScreen: Boolean, landscape: Boolean,
    onUnfoldedScreen: Boolean = false, hideLandscapeUnfolded: Boolean = false): Boolean =
    (hideFullScreen && fullScreen) || (hideLandscape && landscape && (!onUnfoldedScreen || hideLandscapeUnfolded))

/**
 * The Buttons in Every App bar: one glass pill with three large targets. It fades while you're not using it, and
 * a long-press drag moves it up the screen. Full-screen apps are the service's business: it takes the bar away.
 */
@androidx.compose.runtime.Composable
private fun ButtonBar(s: EverywhereOverlay.ButtonBarSettings, onAction: (Int) -> Unit, onLift: (Float, Boolean) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var touched by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    var faded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(touched, s.fade) {
        faded = false
        if (s.fade) { kotlinx.coroutines.delay(2200); faded = true }
    }
    // Full-screen apps are handled by the service, which takes the whole window away.
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        if (faded) .35f else 1f, androidx.compose.animation.core.tween(350), label = "button bar")
    val ink = if (s.light) FolioColors.SecondaryBackground else androidx.compose.ui.graphics.Color.White
    val actions = listOf(
        Triple(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS, stringResource(R.string.action_a11y_recents), Icons.Rounded.Menu),
        Triple(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME, stringResource(R.string.action_a11y_home), Icons.Rounded.Circle),
        Triple(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK, stringResource(R.string.action_a11y_back), Icons.Rounded.ChevronLeft),
    ).let { if (s.androidOrder) it.reversed() else it }
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()
        .padding(bottom = FolioSpace.COMPACT.dp), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
        androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.fillMaxWidth().height(s.height.dp)
            .alpha(alpha)
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { touched = System.currentTimeMillis(); haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                    onDragEnd = { onLift(0f, true) },
                    onDragCancel = { onLift(0f, true) },
                    onDrag = { change, drag -> change.consume(); onLift(drag.y, false) })
            }
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(s.height.dp / 2))
            .background(if (s.light) androidx.compose.ui.graphics.Color.White.copy(alpha = .72f) else FolioColors.SecondaryBackground.copy(alpha = .62f))
            .border(1.dp, (if (s.light) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White).copy(alpha = if (s.light) .08f else .28f),
                androidx.compose.foundation.shape.RoundedCornerShape(s.height.dp / 2)),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            actions.forEach { (action, label, icon) ->
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f).fillMaxHeight()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(s.height.dp / 2))
                    .clickable(onClickLabel = label) {
                        touched = System.currentTimeMillis()
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick)
                        onAction(action)
                    }, contentAlignment = androidx.compose.ui.Alignment.Center) {
                    androidx.compose.material3.Icon(icon, label, tint = ink, modifier = androidx.compose.ui.Modifier.size((s.height * .46f).dp)
                        .then(if (action == android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK) androidx.compose.ui.Modifier.mirroredForRtl() else androidx.compose.ui.Modifier))
                }
            }
        }
    }
}
