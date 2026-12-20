package com.mccal.folio

import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.lifecycle.repeatOnLifecycle
import android.app.role.RoleManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.result.contract.ActivityResultContracts
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter

/** Elapsed time includes binder waits. No timer, sampling loop or per-frame logging. */
internal inline fun <T> homeReturnStep(step: String, work: () -> T): T {
    val start = android.os.SystemClock.elapsedRealtime()
    try {
        return work()
    } finally {
        android.util.Log.i("FolioHomeReturn", "$step ${android.os.SystemClock.elapsedRealtime() - start}ms")
    }
}

class MainActivity : ComponentActivity() {
    private val model: LauncherModel by viewModels()
    private lateinit var widgets: WidgetController
    internal lateinit var backups: BackupController
        private set
    private val homeRequests = mutableIntStateOf(0)
    /** True when the Home press that made [homeRequests] count up found Folio already in front, with no overlay of its own open. */
    private val homeFromFront = mutableStateOf(false)
    /** Set when Folio stops (an app is in front) and cleared once it is back in front; a Home press while it is false is a press on Home. */
    private var stoppedSinceHome = true
    private val homeReturn = HomeReturnLaunch()
    private val searchRequests = mutableIntStateOf(0)
    /** Opened from Android Settings (Home app gear / "Additional settings in the app"). */
    private val settingsRequests = mutableIntStateOf(0)
    /** The requests Home has acted on, so one that already opened Settings doesn't open it again when Home draws anew. */
    internal val settingsRequestsSeen = RequestLatch()
    private val defaultHome = mutableStateOf(false)
    private val showFirstRun = mutableStateOf(false)
    private val showWhatsNew = mutableStateOf(false)
    private val whatsNewRequested = mutableStateOf(false)
    private val showDevBuild = mutableStateOf(false)
    /** A theme shared to Folio, waiting for Apply or Cancel. */
    private val sharedTheme = mutableStateOf<FolioTheme?>(null)
    private lateinit var setupExperience: SetupExperience
    private lateinit var status: DeviceStatusMonitor
    private lateinit var appearance: AppearanceStore
    private var appearanceLocationGeneration = 0
    private var appearancePermissionGeneration = -1
    private var appearanceLocationCancellation: CancellationSignal? = null
    private var timeReceiverRegistered = false
    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { appearance.refresh(systemDark()) }
    }
    private val locationPermission = activityResultRegistry.register("duo.appearance.location", this,
        ActivityResultContracts.RequestPermission(), permissionResult@{ granted ->
        if (appearancePermissionGeneration != appearanceLocationGeneration || isDestroyed) return@permissionResult
        appearancePermissionGeneration = -1
        if (granted) requestAppearanceLocation(keepPending = true)
        else finishAppearanceLocation(getString(R.string.location_permission_wasn_t_granted_using))
    })
    private var openingDiscover = false
    private var shadeSetupDialog: android.app.AlertDialog? = null
    private var returningFromShadeSettings = false
    private var shadeSetupOwnsExternalUi = false
    private var recreatingShadeSetup = false
    // The gestures dialog asked to show while the build page or What's New was up; it shows when they close.
    private var shadeSetupWaiting = false
    // The gestures dialog is up (or waiting to be): the setup reminder card holds back until it's gone.
    private val shadeSetupUp = mutableStateOf(false)
    /**
     * Whether this phone sees Clear Badges When Opened ([FeatureGate.BADGES_WHEN_OPENED]). Read once in `onCreate`,
     * since asking the gate reads preferences and a redeemed supporter code restarts Folio anyway (CMP-9).
     */
    private var badgesGateOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // The wallpaper theme must be chosen before the window exists (switching to it starts the screen again).
        // A copy of that wallpaper kept on disk is drawn by Folio instead, so the window is built opaque for it:
        // the original showing through as well would double the picture.
        if (!wallpaperCopyKept(this)) setTheme(R.style.Theme_Duo_Wallpaper)
        intent.dropUnreadableExtras() // an extra from another app that Folio cannot unpack must not crash Home
        super.onCreate(savedInstanceState)
        FolioMotion.initialize(this)
        setupExperience = SetupExperience(this)
        Installs.start(this); NewApps.load(this)
        badgesGateOpen = FeatureGate.BADGES_WHEN_OPENED.isOpen(this)
        FocusScheduler.run(this)
        // Focus triggers (folding, charging, headphones): listen only while some Focus uses one.
        // Gated (FeatureGate.FOCUS_TRIGGERS): a phone the feature is shut for never registers a listener.
        if (FeatureGate.FOCUS_TRIGGERS.isOpen(this)) lifecycleScope.launch {
            model.state.map { st -> st.focusModes.any { it.triggers.any } }.distinctUntilChanged().collectLatest { listening ->
                if (listening) focusSignals(this@MainActivity).collect { model.onFocusSignals(it) }
            }
        }
        // Updates staged by the daily refresh while Folio was not running go in a little after start, once Home is up.
        if (MarketAutoUpdate.enabled(this)) lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.delay(20_000)
            runCatching { MarketAutoUpdate.applyStaged(applicationContext, MarketSession(applicationContext, ModelLauncher(model))) }
        }
        // USER_PRESENT is a protected system broadcast delivered to runtime receivers.
        showFirstRun.value = setupExperience.entryDecision(SetupExperience.hadLauncherState(this)) ==
            SetupEntryDecision.SHOW
        showWhatsNew.value = savedInstanceState == null && WhatsNew.shouldShow(this, firstRun = showFirstRun.value)
        // Folio Dev only: its builds keep one version name, so What's New never shows; this page is keyed to the commit.
        // Not tied to savedInstanceState: after an install the app is killed and Android restores Home from saved state, which
        // is exactly when a new build needs announcing. The commit check keeps it to once per build.
        showDevBuild.value = DevBuild.shouldShow(this)
        returningFromShadeSettings = savedInstanceState?.getBoolean(SHADE_SETTINGS_PENDING) == true
        val restoreShadeDialog = savedInstanceState?.getBoolean(SHADE_DIALOG_VISIBLE) == true
        appearance = AppearanceStore(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        widgets = WidgetController(this, model) { active ->
            LiveDiscover.setExternalResultPending(this, "main", "widget-setup", active)
        }.also { it.restore(savedInstanceState) }
        backups = BackupController(this, model, widgets) { active ->
            LiveDiscover.setExternalResultPending(this, "main", "layout-backup", active)
        }.also { it.restore() }
        status = DeviceStatusMonitor(this).also { lifecycle.addObserver(it) }
        lifecycle.addObserver(TriggerSignals.Observer(this))
        PrivateRecording.load(this)
        // One notice when the private view goes on, none when it goes off (everything just returns).
        lifecycleScope.launch {
            PrivateRecording.started.collect { FolioNotice.show(this@MainActivity, getString(R.string.recording_private_view_on), toastFallback = false) }
        }
        updateDefaultHome()
        if (savedInstanceState == null && intent.getStringExtra("duo_destination") == "search") searchRequests.intValue++
        if (savedInstanceState == null && opensSettings(intent)) {
            SoftwareUpdate.openRequested = intent.getBooleanExtra(SoftwareUpdate.EXTRA_OPEN_UPDATE, false)
            linkForSettingsRequest(intent.action, MarketAccess.isOpen(this))?.let { MarketLink.pending = it }
            settingsRequests.intValue++
        }
        if (savedInstanceState == null && takeMarketLink(intent)) settingsRequests.intValue++
        intent.removeExtra("duo_destination")
        // A recreated activity (rotation, fold, process restart) keeps the pending alert; the launch intent is used once.
        if (savedInstanceState == null) { takeSharedTheme(intent) }
        else sharedTheme.value = savedInstanceState.getString(PENDING_THEME)?.let(FolioTheme::fromJson)
        setContent {
            val savedState = model.state.collectAsStateWithLifecycle().value
            // Home is fully drawn once its own apps are in; at a start they come ahead of the rest.
            androidx.activity.compose.ReportDrawnWhen { savedState.homeReady }
            val safeMode = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(SafeMode.active) }
            val solidGlass = savedState.reduceTransparency || rememberSystemHighContrast()
            val state = rememberDisguised(FocusPages.effective(if (safeMode.value) SafeMode.effective(savedState) else savedState)
                .let { if (solidGlass) it.withSolidGlass() else it })
            // A kept copy of Android's wallpaper is drawn into Home's layer like any background of Folio's, so
            // wherever the branches below ask whether the original shows through, a copy in hand answers no.
            val copyInHand = rememberWallpaperCopyInHand()
            androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(31_000); SafeMode.markStable(this@MainActivity) }
            // Badge numbers become dots while the private view is on.
            val privateView by PrivateRecording.on.collectAsStateWithLifecycle()
            // Saveable: a theme or language change recreates the activity, and the answer must not be asked again.
            val safeAcknowledged = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            if (safeMode.value && !safeAcknowledged.value) AlertDialog(onDismissRequest = {}, dismissible = false,
                title = { androidx.compose.material3.Text(getString(R.string.folio_started_in_safe_mode)) },
                text = { androidx.compose.material3.Text(stringResource(R.string.folio_closed_unexpectedly_twice_so_opt)) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { SafeMode.exit(this@MainActivity); safeMode.value = false }) {
                    androidx.compose.material3.Text(getString(R.string.restart_normally)) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { safeAcknowledged.value = true }) {
                    androidx.compose.material3.Text(getString(R.string.continue_in_safe_mode)) } })
            // After a crash or a freeze, offer to report it once, on the next launch. Safe Mode already has its own
            // alert for repeated crashes, so this waits until that one is answered rather than stacking on top of it.
            val unreported = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<java.io.File?>(null) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                unreported.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Diagnostics.unaskedFailure(this@MainActivity) }
            }
            val reportScope = androidx.compose.runtime.rememberCoroutineScope()
            if (unreported.value != null && (!safeMode.value || safeAcknowledged.value)) AlertDialog(
                onDismissRequest = { unreported.value?.let { Diagnostics.markAsked(this@MainActivity, it) }; unreported.value = null },
                title = { androidx.compose.material3.Text(stringResource(R.string.folio_closed_unexpectedly)) },
                text = { androidx.compose.material3.Text(stringResource(R.string.send_a_report_to_help_fix_it)) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = {
                    val report = unreported.value
                    unreported.value = null
                    reportScope.launch {
                        if (Diagnostics.send(this@MainActivity, email = true)) report?.let { Diagnostics.markAsked(this@MainActivity, it) }
                        else FolioNotice.show(this@MainActivity, getString(R.string.the_report_couldn_t_be_opened))
                    }
                }) { androidx.compose.material3.Text(stringResource(R.string.send_report)) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = {
                    unreported.value?.let { Diagnostics.markAsked(this@MainActivity, it) }; unreported.value = null
                }) { androidx.compose.material3.Text(stringResource(R.string.not_now)) } })
            val deviceStatus = ScreenshotMode.status(status.state.collectAsStateWithLifecycle().value, ScreenshotMode.on.collectAsStateWithLifecycle().value)
            // Folio shows its own status in the rail, so hide Android's status bar on Home (it
            // stays in apps, and a swipe from the very top edge reveals it briefly).
            androidx.compose.runtime.LaunchedEffect(state.verticalStatus) {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (state.verticalStatus) hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                    else show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                }
            }
            // An open folder's field stands in this window (27.b.8.7.73): the level is the folder's own progress,
            // watched as it moves — the entrance, the carry fade, the exit. The field's halves read it directly
            // (the dim below, and the blur's gate), never the shared overlay spring (27.b.8.7.74): the spring is
            // the panels' and Spotlight's clock, and a folder that had closed on its own exit kept standing in
            // it until the spring settled — a gray field for seconds after the panel had gone. The level also
            // lifts while an app is carried out over a sharp Home.
            val folderLevel by androidx.compose.runtime.produceState(0f) {
                androidx.compose.runtime.snapshotFlow { FolderBlur.level(this@MainActivity) }.collect { value = it }
            }
            val folderField by androidx.compose.runtime.remember {
                androidx.compose.runtime.derivedStateOf { folderLevel > 0f }
            }
            val overlayOpen = topPanel.value != null || spotlightVisible.value || LauncherSheets.isOpen(this@MainActivity)
            MotionSpeed.current = state.motionSpeed
            // The trail for bug reports: what was open, and a heartbeat while Home is showing.
            val overlayName = listOfNotNull(topPanel.value?.name, getString(R.string.spotlight).takeIf { spotlightVisible.value },
                "sheet".takeIf { LauncherSheets.isOpen(this@MainActivity) })
                .joinToString(" + ").ifEmpty { null }
            androidx.compose.runtime.LaunchedEffect(overlayName) { Diagnostics.event(overlayName?.let { "Open: $it" } ?: getString(R.string.nothing_open_over_home)) }
            val regular = androidx.compose.ui.platform.LocalConfiguration.current.fitsRegularHomeLayout()
            androidx.compose.runtime.LaunchedEffect(regular) { Diagnostics.event(if (regular) getString(R.string.unfolded_layout) else getString(R.string.folded_layout)) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                    while (true) { kotlinx.coroutines.delay(30_000); Diagnostics.checkpoint(this@MainActivity, visible = true) }
                }
            }
            // Spotlight no longer stands in the blur's share (27.b.8.9.0): the Duo's search stands on
            // the sharp Home, its panel frosting the scene for itself, so only the panels and the
            // sheets raise the shared blur now. Spotlight keeps a clock of its own on the same spring
            // for its fade and its back-swipe preview; everything else that reads overlayOpen — the
            // covered-Home reckoning, the setup card's wait — keeps counting Spotlight as it did.
            val blurOpen = topPanel.value != null || LauncherSheets.isOpen(this@MainActivity)
            val overlayProgress by rememberSettlingProgress(if (blurOpen) 1f else 0f,
                MotionSpeed.spring(.86f, androidx.compose.animation.core.Spring.StiffnessMediumLow))
            val spotlightProgress by rememberSettlingProgress(if (spotlightVisible.value) 1f else 0f,
                MotionSpeed.spring(.86f, androidx.compose.animation.core.Spring.StiffnessMediumLow))
            // A back swipe that closed Spotlight or a panel keeps its preview until the close ends; the next one starts clean (MO7).
            val overlayShowing = topPanel.value != null || spotlightVisible.value
            androidx.compose.runtime.LaunchedEffect(overlayShowing) { if (overlayShowing) OverlayBack.swipe.snapTo(0f) }
            val backdropBlurPx = with(androidx.compose.ui.platform.LocalDensity.current) { (state.panelBlur * 32).dp.toPx() }
            val backdropBlur = androidx.compose.runtime.remember(backdropBlurPx) {
                androidx.compose.ui.graphics.BlurEffect(backdropBlurPx, backdropBlurPx, androidx.compose.ui.graphics.TileMode.Clamp)
            }
            // A folder standing alone blurs its field softer than the overlays do (27.b.8.7.76): the Duo's folder
            // field is the lighter blur, struck at six tenths of the shared radius. The panels keep
            // the whole radius — the choice is made where the effect is read below, on which share is standing.
            val folderBackdropBlur = androidx.compose.runtime.remember(backdropBlurPx) {
                val px = FolderBackdrop.fieldBlurPx(backdropBlurPx)
                androidx.compose.ui.graphics.BlurEffect(px, px, androidx.compose.ui.graphics.TileMode.Clamp)
            }
            // Home's own folder's field stands a touch shallower (27.b.8.10.7): its struck
            // radius at the share the panel's own blur took, 17 of the field's 20, laid as a
            // blurred copy over the sharp Home in its own layer under the dim (see the layer
            // below), so the copy can fade as the folder leaves. The category folder's drive
            // keeps the whole share above, at every level and at its whole. The copy's layer
            // is struck at half size since 27.b.8.10.15 (see HomeFolderFieldCopy below), so
            // the effect handed to it is the same radius read in that layer's own measure:
            // half the pixels, doubled back by the layer's scale as it is laid — the frost
            // the field shows is the struck radius whole.
            val homeFolderBackdropBlur = androidx.compose.runtime.remember(backdropBlurPx) {
                val px = FolderBackdrop.homeFieldBlurPx(backdropBlurPx) / 2f
                androidx.compose.ui.graphics.BlurEffect(px, px, androidx.compose.ui.graphics.TileMode.Clamp)
            }
            // Which of the folder field's blurs stands while its share is the only one over Home: the level's own
            // share of the radius as it rises (27.b.8.7.97) and as it leaves (27.b.8.7.96), the struck fixed
            // effect itself once the share stands whole. Home's own folder reads the fixed effect itself since
            // 27.b.8.10.6 (see the layer below); this drive is the category folder's share now.
            val folderFieldBlur = androidx.compose.runtime.remember { FolderFieldBlur() }
            // The home folder's field fade (27.b.8.10.7): how far its blurred copy stands over
            // the sharp Home, read where the copy's layer is drawn below.
            val homeFolderFieldFade = androidx.compose.runtime.remember { HomeFolderFieldFade() }
            // Behind Notification Center and Control Center the blur is one picture: Home is captured once when the panel opens, blurred once off
            // the main thread and faded in, instead of blurring Home's live layer on every frame of the open and the close (PNL-8). Spotlight and
            // the sheets keep the live blur. If the picture cannot be made, the live blur is used for that panel.
            val homeLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
            val smallLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
            val pictureDensity = androidx.compose.ui.platform.LocalDensity.current
            val pictureDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
            var panelSession by androidx.compose.runtime.remember { mutableStateOf(false) }
            val panelBackdropHolder = androidx.compose.runtime.remember { PanelBackdropHolder() }
            val panelBackdrop = panelBackdropHolder.image
            var panelSnapshotFailed by androidx.compose.runtime.remember { mutableStateOf(false) }
            val panelOpen = topPanel.value != null
            // A picture is on its way (the same early exits as the capture below), so the panel shows frosted glass until it arrives.
            val panelStandIn = (panelOpen || panelSession) && panelBackdrop == null && !panelSnapshotFailed && !SafeMode.active &&
                !(!copyInHand && this@MainActivity.showsWallpaper) &&
                panelBackdropSnapshotWanted(backdropBlurPx, LauncherPages.isOpen(this@MainActivity), SettingsPeek.value != null, SafeMode.active)
            androidx.compose.runtime.LaunchedEffect(panelOpen) {
                if (!panelOpen) return@LaunchedEffect
                panelSession = true; panelSnapshotFailed = false
                // With Android's own wallpaper showing through, Home's layer is transparent around its icons and text: a picture of it would
                // let the sharp Home show through, so that case keeps the live blur. A kept copy is drawn into the
                // layer instead, so a picture of the layer holds the background like any other case.
                if (!copyInHand && this@MainActivity.showsWallpaper) { panelSnapshotFailed = true; return@LaunchedEffect }
                // Safe Mode takes no pictures at all: the live blur stands in, as when a picture cannot be made.
                if (SafeMode.active) { panelSnapshotFailed = true; return@LaunchedEffect }
                if (!panelBackdropSnapshotWanted(backdropBlurPx, LauncherPages.isOpen(this@MainActivity), SettingsPeek.value != null, SafeMode.active)) return@LaunchedEffect
                try {
                    // Shrunk on the GPU to a quarter first, so reading the picture back costs a sixteenth of the pixels and never holds up a frame.
                    val full = homeLayer.size
                    val quarter = androidx.compose.ui.unit.IntSize((full.width / 4).coerceAtLeast(1), (full.height / 4).coerceAtLeast(1))
                    smallLayer.record(pictureDensity, pictureDirection, quarter) {
                        scale(.25f, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawLayer(homeLayer) }
                    }
                    val shot = smallLayer.toImageBitmap()
                    val side = (360 - 240 * state.panelBlur.coerceIn(0f, 1f)).toInt()
                    // The software copy the blur reads is made for it alone, so it is given back as soon as the blurred picture exists.
                    val blurred = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        PanelBackdrop.blurAndRelease(shot.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)) { FrostBlur.blurred(it, maxSide = side) }
                    }
                    panelBackdropHolder.put(blurred)
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { panelSnapshotFailed = true }
            }
            // Gone with the panel's close, not before: the picture stays under the dim while it settles shut.
            androidx.compose.runtime.LaunchedEffect(Unit) {
                snapshotFlow { overlayProgress <= .02f && topPanel.value == null }.collect { settled ->
                    if (settled) {
                        panelSession = false; panelBackdropHolder.drop()
                        // The reference is gone now; the bitmap is given back after two frames, when none can still be drawing it.
                        androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }
                        panelBackdropHolder.recycleRetired()
                    }
                }
            }
            // The folder panels took a picture of their own here from 27.b.8.7.81 to 27.b.8.7.85 — the
            // same one-off capture the panels make above, struck when a folder opened and laid inside
            // the panel — and it is gone in 27.b.8.7.86, at the owner's word: the panels keep their
            // plain gradient fill, and no picture is taken for them. The panels' own picture above
            // (the shade's, PNL-8) is untouched by the removal, as is its holder.
            DuoTheme(appearance.state.dark) { val notificationItems = IslandListenerService.notifications.collectAsStateWithLifecycle().value
            // Progress ticks for every install session on the phone. Kept as a State that nothing here reads, so a tick
            // reaches only the icons that are installing (see LocalInstallProgress) instead of recomposing all of Home.
            val installProgress = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptyMap<String, Float>()) }
            // Only while Folio is on screen (STARTED), as collectAsStateWithLifecycle was: a tick the UI can't draw costs nothing.
            androidx.compose.runtime.LaunchedEffect(Unit) {
                lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                    Installs.active.collect { sessions -> installProgress.value = sessions.values.associate { it.packageName to it.progress } }
                }
            }
            val newApps = NewApps.packages.collectAsStateWithLifecycle().value
            // The Discover host is a not-touchable window stacked above the keyboard; Android drops every key
            // tap "due to occlusion" while it exists. Remove it whenever a keyboard can be up.
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            val imeUp = WindowInsets.isImeVisible ||
                WindowInsets.imeAnimationTarget.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
            val typing = spotlightVisible.value || imeUp
            androidx.compose.runtime.DisposableEffect(typing) {
                if (typing) LiveDiscover.setExternalResultPending(this@MainActivity, "main", "keyboard", true)
                onDispose { if (typing) LiveDiscover.setExternalResultPending(this@MainActivity, "main", "keyboard", false) }
            }
            val clearedBadges = BadgeClears.cleared.collectAsStateWithLifecycle().value
            // Samsung's badge warehouse (27.b.8.11.47): an app's own total unread, read where One UI
            // reads it, so a badge can say what the app says instead of what is still sitting in
            // the shade. The watcher lives while Home does; the warehouse is re-read when it
            // changes, when the shade changes, and whenever Home comes back to the front.
            androidx.compose.runtime.DisposableEffect(Unit) {
                SamsungBadges.start(this@MainActivity)
                onDispose { SamsungBadges.stop(this@MainActivity) }
            }
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { SamsungBadges.refresh(this@MainActivity); onPauseOrDispose {} }
            androidx.compose.runtime.LaunchedEffect(notificationItems) { SamsungBadges.refresh(this@MainActivity) }
            val providerCounts = SamsungBadges.counts.collectAsStateWithLifecycle().value
            val providerCleared = SamsungBadges.cleared.collectAsStateWithLifecycle().value
            // Recent-app dots (Beta): refreshed every minute while Home is showing.
            val recentPackages by androidx.compose.runtime.produceState(emptySet<String>(), state.dockRecentDots) {
                if (!state.dockRecentDots) { value = emptySet(); return@produceState }
                lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                    while (true) {
                        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { RecentUse.packages(this@MainActivity) }
                        kotlinx.coroutines.delay(60_000)
                    }
                }
            }
            val iconsAreDark by androidx.compose.runtime.produceState<Boolean?>(null, state.apps) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    iconsMostlyDark(state.apps.filter { LiveIcons.kind(this@MainActivity, it.packageName) == null && it.shortcutId == null }.map { it.icon })
                }
            }
            val postedTallies = androidx.compose.runtime.remember(notificationItems, clearedBadges) { BadgeClears.tallies(notificationItems, clearedBadges) }
            val postedBadges = androidx.compose.runtime.remember(postedTallies) { postedTallies.mapValues { it.value.count } }
            // A warehouse count replaces the tally for its package (SamsungBadges.mergeCounts); a
            // package the warehouse says nothing about keeps its tally, and a count it holds is
            // exact, so its key never shows a dot.
            val mergedBadges = androidx.compose.runtime.remember(postedBadges, providerCounts, providerCleared) {
                SamsungBadges.mergeCounts(postedBadges, providerCounts, providerCleared)
            }
            val badgeDots = androidx.compose.runtime.remember(postedTallies, providerCounts) {
                SamsungBadges.mergeDots(postedTallies.filterValues { !it.exact }.keys, providerCounts)
            }
            // Clear Badges When Opened: the counts already seen are hidden, and a seen count follows its app down when
            // notifications go away elsewhere. Nothing of this runs while the switch is off or the gate is shut.
            val clearsBadgesWhenOpened = clearsBadgesWhenOpened(state.badgesWhenOpened)
            val seenBadges = if (clearsBadgesWhenOpened) state.badgesSeen else emptyMap()
            val badgeCounts = androidx.compose.runtime.remember(mergedBadges, seenBadges) { BadgesWhenOpened.visible(mergedBadges, seenBadges) }
            if (clearsBadgesWhenOpened) androidx.compose.runtime.LaunchedEffect(mergedBadges) { model.trimBadgesSeen(mergedBadges) }
            androidx.compose.runtime.SideEffect { latestNotifications = notificationItems }
            val wallpaperTone = rememberWallpaperTone()
            // Re-read on every resume so turning Remove animations on/off applies without restarting.
            val reduceMotionState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(reduceMotionEnabled(this@MainActivity)) }
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { reduceMotionState.value = reduceMotionEnabled(this@MainActivity); onPauseOrDispose { } }
            // Folio's own Reduce Motion, or Android's Remove animations: the same flag to every screen.
            val reduceMotion = reduceMotionState.value || state.reduceMotion
            val iconTint = if (state.iconTintFromWallpaper) wallpaperIconTint(wallpaperTone)?.toLong()?.and(0xFFFFFFFFL) ?: state.iconTint else state.iconTint
            val librarySearch = androidx.compose.runtime.remember(homeRequests.intValue) { LibrarySearchLayer() }
            androidx.compose.runtime.CompositionLocalProvider(
                LocalLibrarySearch provides librarySearch,
                LocalWallpaperTone provides wallpaperTone,
                LocalGlassLook provides GlassLook(state.widgetGlass, state.glassOutline),
                LocalSolidGlass provides solidGlass,
                LocalFolderLook provides FolderLook(state.folderColumns, state.folderBackground),
                LocalLabelSize provides state.labelSize,
                LocalDeviceStatus provides deviceStatus,
                LocalReduceMotion provides reduceMotion,
                LocalHinge provides rememberHinge(this@MainActivity),
                // Tablets and desktop windows draw Folio proportionally larger instead of a phone-sized layout lost in a
                // big window; phones and foldables stay at exactly the system density (see uiScale).
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.platform.LocalDensity.current.let { d ->
                    val config = androidx.compose.ui.platform.LocalConfiguration.current
                    val scale = uiScale(config.screenWidthDp.toFloat(), config.screenHeightDp.toFloat(), config.classScale)
                    if (scale == 1f) d else androidx.compose.ui.unit.Density(d.density * scale, d.fontScale)
                },
                LocalTintOptions provides tintOptionsFor(state, androidx.compose.ui.platform.LocalConfiguration.current.fitsRegularHomeLayout()),
                androidx.compose.ui.platform.LocalHapticFeedback provides (if (state.haptics) androidx.compose.ui.platform.LocalHapticFeedback.current else NoHaptics),
                LocalIconLook provides IconLook(state.iconStyle, androidx.compose.ui.graphics.Color(iconTint), state.iconShape, state.iconPack, privateBadgeStyle(state.badgeStyle, privateView), state.badgeColor, state.liveIcons, state.liveIconLook, state.badgeLook, state.badgeSize),
                LocalFocusLock provides FocusPages.lock(savedState),
                LocalAppIconStyles provides state.appIconStyles,
                LocalIconsAreDark provides iconsAreDark,
                LocalRecentPackages provides recentPackages,
                LocalSwappedApps provides androidx.compose.runtime.remember(state.apps) { swappedByPackage(state.apps) },
                LocalBadgeCounts provides badgeCounts, LocalBadgeDots provides badgeDots, LocalInstallProgress provides installProgress, LocalNewApps provides newApps, LocalFolderColors provides state.folderColors) { FoldTransitionHost(FeatureScopes.on(state.featureScopes, DUET_ID, state.foldEffect,
                    screenFor(androidx.compose.ui.platform.LocalConfiguration.current.fitsRegularHomeLayout())), state.foldIntensity, state.stayAwakeOnFold,
                    // Reduce Motion: a plain shade, no frost, tilt, shrink or picture moving (DYN-11: motion becomes a fade).
                    state.foldSnapshot && !reduceMotion, state.haptics,
                    if (reduceMotion) com.mccal.folio.duet.DuetStyles.reducedMotion(state.duet.resolved()) else state.duet.resolved(), state.duet.plays,
                    reduceMotion = reduceMotion) {
                // Home's drag, its overlay stands and its edit mode live here, ahead of the blurred
                // box, since 27.b.8.10.0: the folder panel stands in this stack now, outside the
                // screen, and works by the same three lives — the screen inside the box takes them
                // as parameters, and the panel's host below the box takes them directly, which is
                // why they stand where both can read them (27.b.8.10.2: at the first strike they
                // stood inside the box's own content, where the host below could not see them, and
                // the build stopped on the host's reads). Spotlight's open closes the folder
                // through the same stands (see openSpotlight).
                val homeDrag = androidx.compose.runtime.remember { HomeDragState() }
                val homeOverlays = rememberHomeOverlays()
                val homeEditMode = androidx.compose.runtime.remember { HomeEditMode() }
                // Whether Home's own folder's blurred copy stands whole over the sharp Home
                // (27.b.8.10.17): the copy standing under exactly the guards its own stand
                // below keeps, a panel's share not standing, and the folder's level at or
                // past the head of the copy's opening ramp (HomeFolderFieldFade.RAMP_FULL)
                // — the level from which the fade drive's product stands whole in either
                // direction: the ramp climbed and the close's fade not yet begun on the
                // way down, its span's head still below. There the copy's alpha is exactly
                // one and the sharp Home under it shows nothing at all; below it, on the
                // rise, the sharp Home is the copy's own mixture and must be drawn for
                // the blur to sink into, and on the way down the sharp Home is drawn
                // again from there, ahead of the fade's first thinning at its own head —
                // early, never late. A derived word, so the draw below wakes only on the
                // span's two crossings and never on the travel's frames between them. A
                // carry out of the folder is outside the span by the folder's own hand:
                // its registered level is the panel's growth times its carry fade, which
                // falls to nothing as the carry starts, so the level leaves the span and
                // Home stands sharp again before the copy has thinned — the carried app
                // rides Home's own tree, over the sharp Home, exactly as it did while
                // the sharp Home was drawn on every frame.
                val homeFieldCoversHome = androidx.compose.runtime.remember {
                    androidx.compose.runtime.derivedStateOf {
                        overlayProgress <= .02f && SettingsPeek.value == null &&
                            !LauncherPages.isOpen(this@MainActivity) && (!panelSession || panelSnapshotFailed) &&
                            FolderBlur.isOpen(this@MainActivity) && FolderBlur.isHome(this@MainActivity) &&
                            FolderBlur.level(this@MainActivity) >= HomeFolderFieldFade.RAMP_FULL
                    }
                }
                androidx.compose.runtime.SideEffect { closeFolderPanel = { homeOverlays.folder = null } }
                // The launcher blurs behind the panels and the sheets with the same spring they use;
                // Spotlight stands outside the share since 27.b.8.9.0 (see blurOpen above).
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()
                    .graphicsLayer {
                    val p = overlayProgress
                    // Fixed radius while any overlay is showing: a constant blur is cached by the RenderThread,
                    // whereas animating the radius re-blurred the whole Home every frame (~14ms of GPU per
                    // frame). The overlay's scrim fades in over it, which hides the switch.
                    // A folder's share of the blur stands on the folder's own level, not on the spring's
                    // progress (27.b.8.7.74): the level is the folder's own entrance and exit curve, so the
                    // field rises and falls with the panel. And while the folder's share is the only one
                    // standing, the radius is the folder's softer one (27.b.8.7.76); the moment the spring's
                    // share stands, the full radius is the field's, as it always was.
                    // As the folder leaves, its share is thinned by the level itself, read here as the layer
                    // is drawn (27.b.8.7.96): until this build the share stood at its whole radius until the
                    // level crossed .02 and then went at once, and the level's tail is not swift — the
                    // owner's recording holds a close frozen in it, the panel, the dim and the whole blur
                    // standing together for a third of a second before the spring finished in a single
                    // frame — so Home stood fully blurred long after its panel had gone, and then cleared
                    // in one step. The thinned share falls with the panel, is nothing in the frame the
                    // panel is, and a level that stalls stalls at its own small share of the blur. The
                    // rise reads the same share since 27.b.8.7.97: until then the level's first tick
                    // stood the whole radius in a single frame, ahead of the panel still growing and
                    // of the dim that fades by the level, so the entrance snapped its blur on; the
                    // radius climbs with the level now and stands whole only as the folder does.
                    // Home's own folder stands apart since 27.b.8.10.6: its field takes the struck fixed
                    // effect whole from the first frame its level stands, and holds it until the level is
                    // gone at the close's end. The climbing radius was the stutter the owner's device read
                    // named — a radius that moves remakes the whole-screen blur at every pixel step of the
                    // travel, the ~14ms of GPU a frame this layer's own note above reckons, over the
                    // 120 Hz frame's whole budget — where a fixed radius is cached, as the panels' share
                    // above stands. The dim fades by the level over the field and hides the switch, as it
                    // hides the panels'. The category folder's share keeps the levelled radius it climbs
                    // and falls by, read through the drive as it always was.
                    // Since 27.b.8.10.7 the home folder's field does not stand on this layer at all: it
                    // is laid as a blurred copy of the recorded layer in its own layer under the dim
                    // (see below the box), at its thinned depth, so the copy can fade by alpha over the
                    // close's last span — on this layer the fixed effect stood whole until the level
                    // reached nothing and then went at once, and the field's sharpness cleared in a
                    // single frame behind the dim that had already faded. This layer's own effect
                    // serves the panels' share and the category folder's alone now.
                    renderEffect = if (backdropBlurPx >= 2f && !LauncherPages.isOpen(this@MainActivity) && SettingsPeek.value == null &&
                        (!panelSession || panelSnapshotFailed))
                        (if (p > .02f) backdropBlur
                        else if (FolderBlur.isHome(this@MainActivity)) null
                        else folderFieldBlur.effect(FolderBlur.level(this@MainActivity), backdropBlurPx, folderBackdropBlur))
                    else null
                }
                    // Home is recorded into a layer of its own so a panel can take its picture; the effect above sits outside it.
                    .then(if (backdropBlurPx >= 2f) androidx.compose.ui.Modifier.drawWithContent {
                        PerfCounters.noteHomeRecord()
                        homeLayer.record { this@drawWithContent.drawContent() }
                        // An open folder's blur is the shared overlay blur on the layer outside (27.b.8.7.73): until this
                        // build a second copy of Home was recorded and blurred here on every draw the folder's opening
                        // moved, at its own level — the recording never cached, and the folder's window above cost a
                        // second surface besides. The picture is drawn plain now; the effect above does the work.
                        // While the folder's blurred copy stands whole over Home (see
                        // homeFieldCoversHome above), the sharp picture under it is not
                        // drawn at all (27.b.8.10.17): it is composited on every frame of
                        // the travel under a copy that hides it whole, a full-screen
                        // texture spent on nothing the eye can reach. The record above
                        // still runs — the copy strikes from this layer, and its strikes
                        // over the covered span must hold the Home the fade is about to
                        // uncover — and the word is derived, so this draw wakes only as
                        // the level crosses the ramp's head in either direction: on the
                        // way down the sharp Home is drawn again from there, ahead of
                        // the fade's first thinning, recorded fresh in the same pass, so
                        // no frame of the leave shows the copy thinning over nothing,
                        // and none shows it whole over a Home that arrives late.
                        if (!homeFieldCoversHome.value) drawLayer(homeLayer)
                    } else androidx.compose.ui.Modifier)) {
                LauncherScreen(state, model, widgets, homeRequests.intValue, homeFromFront = homeFromFront.value,
                    onLaunch = { launchApp(it) }, onMakeDefault = ::makeDefault, onAppInfo = ::appInfo,
                    isDefaultHome = defaultHome.value, deviceStatus = deviceStatus, onStatusMode = ::setStatusMode,
                    onDiscover = ::openDiscover, searchRequests = searchRequests.intValue, settingsRequests = settingsRequests.intValue,
                    onLaunchFrom = ::launchApp, onGoogleSearch = ::openGoogleSearch,
                    appearance = appearance.state,
                    onAppearanceMode = ::selectAppearance,
                    onAppearanceAccent = { appearance.setAccent(it, systemDark()) },
                    onAppearanceManual = { place, lat, lon -> cancelAppearanceLocation(); appearance.setManual(place, lat, lon, systemDark()) },
                    onAppearanceDeviceLocation = ::useAppearanceLocation,
                    onAppearanceClear = { cancelAppearanceLocation(); appearance.clearLocation(systemDark()) },
                    onShadeSetup = ::showShadeSetup, onShowWhatsNew = { whatsNewRequested.value = true },
                    drag = homeDrag, overlays = homeOverlays, homeEdit = homeEditMode)
                }
                librarySearch.Render()
                // An open folder's dim stands here, in Home's window, not in the folder's own (27.b.8.7.73): the folder's
                // Dialog window is kept out of the strips the system keeps for itself — the camera's at the top of the
                // cover screen, the swipe bar's at the foot of every screen — however it is flagged (.72 gave it the
                // flags and the swipe bar's strip still stood raw; no capture even holds that strip), while this
                // window's layers reach them, as Spotlight's field proves every time it opens. The dim is faded by the
                // folder's own level, read as it draws, so it arrives and leaves with the panel standing above it —
                // in this stack since 27.b.8.10.0, in its own window over it before — and it takes no touches: the
                // panel keeps the finger, above all while an app is carried out onto Home, whose drag runs on the
                // shared state the folder feeds it.
                // Home's own folder's field (27.b.8.10.7): a blurred copy of Home's recorded
                // layer over the sharp Home, under the dim — the copy the fade drive above
                // reads. It stands under the same guards the base layer's own effect stood
                // under while it carried this field, and it stands down while a panel's share
                // stands on the base layer (the spring's progress past its step), where the
                // whole radius over Home itself is the field. The copy's radius never moves
                // — the fixed effect at the thinned depth — and only its alpha moves, over
                // the close's last span, so no frame of the leave takes the field's
                // sharpness in one step. The copy is drawn live under its effect (see
                // HomeFolderFieldCopy below): its blur stands on a layer that itself
                // never moves through the travel, so the fixed radius caches as struck.
                if (FolderBlur.isOpen(this@MainActivity) && FolderBlur.isHome(this@MainActivity) && backdropBlurPx >= 2f &&
                    !LauncherPages.isOpen(this@MainActivity) && SettingsPeek.value == null && (!panelSession || panelSnapshotFailed))
                    HomeFolderFieldCopy(homeLayer, homeFolderBackdropBlur,
                        alpha = { if (overlayProgress > .02f) 0f
                            else homeFolderFieldFade.alpha(FolderBlur.level(this@MainActivity)) })
                if (FolderBlur.isOpen(this@MainActivity)) androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize()
                        .graphicsLayer { alpha = FolderBlur.level(this@MainActivity) }
                        .background(FolderBackdrop.scrim(solidGlass)))
                // The open folder's panel stands here (27.b.8.10.0), over the dim: in this window,
                // in this stack, where it samples the ground Home posts itself and its glass stands
                // from the first frame of the grow. Until this build the panel stood in its own
                // Dialog window over this stack, where no backdrop can be sampled, and a split
                // layer stood at this place instead, laying the panel's fill alone as true glass
                // while the panel stood settled (27.b.8.8.5) — the gate, the layer and the lift
                // are gone with the window. The panel takes the touches here, as it took them in
                // its window; the dim under it takes none, as it never did.
                HomeFolderOverlay(overlays = homeOverlays,
                    appsById = androidx.compose.runtime.remember(state.apps) { state.apps.associateBy { it.id } },
                    state = state, model = model, homePages = state.homePages, drag = homeDrag,
                    folderEditing = rememberGateOpen(FeatureGate.FOLDER_EDITING),
                    focusLock = LocalFocusLock.current, focus = androidx.compose.ui.platform.LocalFocusManager.current,
                    keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current,
                    haptic = androidx.compose.ui.platform.LocalHapticFeedback.current, homeEdit = homeEditMode,
                    homeView = androidx.compose.ui.platform.LocalView.current, sharedBlurPx = backdropBlurPx,
                    onLaunchFrom = ::launchApp)
                // Home stays portrait on the cover screen (FoldAvoidance.kt).
                CoverPortraitLock(false)
                // Simple Mode: nothing appears by itself over Simple Home. Held, not marked seen, so each still shows after.
                val simpleQuiet = state.simple != null
                // One prompt at a time: the card also waits while the gestures dialog is up, and comes back when it closes.
                SetupReminderCard(defaultHome.value, blocked = simpleQuiet || overlayOpen || folderField || showFirstRun.value || !defaultHome.value || shadeSetupUp.value, onMakeDefault = ::makeDefault,
                    onShadeSetup = ::showShadeSetup) { SettingsLink.page = CustomizationPage.PERMISSIONS; settingsRequests.intValue++ }
                sharedTheme.value?.let { theme ->
                    AlertDialog(onDismissRequest = { sharedTheme.value = null },
                        title = { androidx.compose.material3.Text(stringResource(R.string.apply_1, theme.name)) },
                        text = { androidx.compose.material3.Text(stringResource(R.string.this_changes_icons_badges_glass_text_on)) },
                        confirmButton = { androidx.compose.material3.TextButton(onClick = { model.applyTheme(theme); sharedTheme.value = null }) {
                            androidx.compose.material3.Text(getString(R.string.apply)) } },
                        dismissButton = { androidx.compose.material3.TextButton(onClick = { sharedTheme.value = null }) {
                            androidx.compose.material3.Text(getString(R.string.cancel)) } })
                }
                // The gestures dialog never opens on top of either sheet: it waits here and shows once both are closed.
                val startupSheet = startupSheetUp()
                androidx.compose.runtime.LaunchedEffect(startupSheet) {
                    if (!startupSheet && shadeSetupWaiting) { shadeSetupWaiting = false; showShadeSetup() }
                }
                // After What's New, not on top of it: the build page waits until that sheet has been closed.
                if (!simpleQuiet && (showDevBuild.value || DevBuild.reopen.intValue > 0) && !showWhatsNew.value && !whatsNewRequested.value) DevBuild.load(this@MainActivity)?.let { dev ->
                    val before = androidx.compose.runtime.remember { DevBuild.seen(this@MainActivity) }
                    DevBuildSheet(dev, before) { showDevBuild.value = false; DevBuild.reopen.intValue = 0; DevBuild.markSeen(this@MainActivity, dev) }
                }
                if (!simpleQuiet && (showWhatsNew.value || whatsNewRequested.value)) WhatsNewSheet(
                    // A beta build offers the testers' list from here; it closes this sheet and opens Settings on that page.
                    onWhatToTest = if (WhatToTest.available(SoftwareUpdate.installedVersion(this@MainActivity), packageName)) ({
                        showWhatsNew.value = false; whatsNewRequested.value = false; WhatsNew.markSeen(this@MainActivity)
                        SettingsLink.page = CustomizationPage.WHAT_TO_TEST; settingsRequests.intValue++
                    }) else null) { showWhatsNew.value = false; whatsNewRequested.value = false; WhatsNew.markSeen(this@MainActivity) }
                androidx.compose.runtime.CompositionLocalProvider(LocalShadeBackdropImage provides panelBackdrop, LocalShadeBackdropPending provides panelStandIn) {
                TopPanels(topPanel.value, { OverlayBack.shown(overlayProgress, OverlayBack.swipe.value) }, deviceStatus, onClose = { topPanel.value = null },
                    onSystemPanel = { openAndroidShade(it) },
                    ccControls = state.ccControls, onCcControls = model::setCcControls, ccLayout = state.ccLayout, onCcLayout = model::setCcLayout,
                    ccSize = state.ccSize, ccCentered = state.ccCentered, ccLeft = state.ccLeft, ccLook = state.ccLook, ccOptions = state.ccOptions,
                    focusModes = state.focusModes, activeFocus = state.activeFocus, onFocus = model::setFocus)
                }
                SpotlightOverlay(spotlightVisible.value, { OverlayBack.shown(spotlightProgress, OverlayBack.swipe.value) }, state, onClose = { spotlightVisible.value = false },
                    onLaunch = { launchApp(it) },
                    // A Folio setting found in Spotlight: Settings opens on its page and scrolls to the row, as a result in Settings search does.
                    onOpenFolioSetting = { page, row -> SettingsFocus.label = row; SettingsLink.page = page; settingsRequests.intValue++ },
                    onAddToHome = { app ->
                        // Stays open, so more can be added; the row turns into "On Home" by itself.
                        model.setPinned(app.id, true)
                        FolioNotice.show(this@MainActivity, getString(R.string.added_to_home, app.label), app.icon)
                    })
                // Last, so the corners sit above everything in Home's window.
                if (state.roundedCorners) RoundedScreenCorners(state.cornerRadius.dp)
            } } }
        }
        FoldRenderExperiment.attach(this)
        // Reassert the token after recreation (and after process restoration, where the
        // in-memory owner set is empty) before any external UI can uncover Discover.
        if (returningFromShadeSettings || restoreShadeDialog) ownShadeSetupExternally()
        if (restoreShadeDialog || (savedInstanceState == null && intent.getStringExtra("duo_destination") == "shade_setup")) window.decorView.post { if (!isFinishing && !isDestroyed) showShadeSetup() }
    }

    private var startWork: Job? = null
    private var resumeWork: Job? = null
    private var listeningForWidgets = false

    override fun onRestart() = homeReturnStep("restart") {
        super.onRestart()
        homeReturn.begin()
        // The monitor has already received ON_STOP. Reattach it after the first
        // frames so network, telephony and battery IPC do not delay input.
        lifecycle.removeObserver(status)
    }

    override fun onStart() = homeReturnStep("start") {
        super.onStart()
        // startListening applies pending RemoteViews to live views on the calling thread.
        // Keep it on main, after two frame opportunities, and pair it with this start only.
        startWork = lifecycleScope.launch {
            homeReturnStep("firstFrame") { awaitFrame() }
            homeReturnStep("secondFrame") { awaitFrame() }
            // addObserver is idempotent on cold start, where we want status immediately.
            lifecycle.addObserver(status)
            homeReturnStep("thirdFrame") { awaitFrame() }
            homeReturnStep("widgetHost") { widgets.host.startListening() }
            listeningForWidgets = true
            Diagnostics.event("Widgets listening") // english-only
            if (!showDevBuild.value) {
                val show = withContext(Dispatchers.IO) {
                    homeReturnStep("devBuild.io") { DevBuild.shouldShow(applicationContext) }
                }
                if (show) showDevBuild.value = true
            }
        }
        if (!timeReceiverRegistered) homeReturnStep("timeReceiver") {
            ContextCompat.registerReceiver(this, timeReceiver, IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED); addAction(Intent.ACTION_DATE_CHANGED)
            }, ContextCompat.RECEIVER_NOT_EXPORTED)
            timeReceiverRegistered = true
        }
        homeReturnStep("appearance.start") { appearance.refresh(systemDark()) }
        homeReturnStep("recordingWatch") { listenForRecording() }
    }

    private val recordingWatch = RecordingWatch(PrivateViewState.ACTIVITY)

    /**
     * Android 15+: is Folio's window in a screen recording or share? Registered while Folio is on screen. The overlay
     * service listens on its own for as long as it runs, so a recording of another app is still seen when this stops.
     */
    private fun listenForRecording() = recordingWatch.start(windowManager, mainExecutor)

    override fun onStop() {
        recordingWatch.stop(windowManager)
        homeReturn.cancel()
        stoppedSinceHome = true
        Diagnostics.panelClosed(topPanel.value, PanelClose.HOME_STOPPED)
        closeOverlays() // never come back to a blurred Home
        if (timeReceiverRegistered) { unregisterReceiver(timeReceiver); timeReceiverRegistered = false }
        startWork?.cancel()
        if (listeningForWidgets) {
            widgets.host.stopListening()
            listeningForWidgets = false
            Diagnostics.event("Widgets stopped listening (Home stopped)") // english-only
        }
        model.flushPending()
        super.onStop()
    }
    override fun onDestroy() {
        LauncherSheets.closeAllOf(this); LauncherPages.closeAllOf(this) // an entry left by a window that never closed cannot outlive its screen
        recreatingShadeSetup = isChangingConfigurations
        shadeSetupDialog?.dismiss()
        if (!isChangingConfigurations) releaseShadeSetupOwnership()
        cancelAppearanceLocation()
        super.onDestroy()
    }
    override fun onPause() {
        resumeWork?.cancel()
        homeReturn.cancel()
        super.onPause()
        FolioForeground.pausedAt = android.os.SystemClock.uptimeMillis()
        FolioForeground.visible.value = false
        Diagnostics.event(getString(R.string.home_hidden))
        Diagnostics.checkpoint(this, visible = false)
    }
    override fun onPostResume() = homeReturnStep("postResume") {
        super.onPostResume()
        homeReturn.resumed(hasWindowFocus())
    }

    override fun onResume() = homeReturnStep<Unit>("resume") {
        super.onResume()
        stoppedSinceHome = false
        homeReturnStep("scheduleUpdates") { SoftwareUpdate.startCheckIfDue(this) }
        FolioForeground.visible.value = true
        Diagnostics.event("Home shown (${Diagnostics.screenSize(this)})")
        widgets.refreshReport()
        homeReturnStep("checkpoint") { Diagnostics.checkpoint(this, visible = true) }
        FolioActions.home = java.lang.ref.WeakReference(this)
        resumeWork = lifecycleScope.launch {
            launch { model.syncFocus() }
            defaultHome.value = withContext(Dispatchers.IO) {
                homeReturnStep("homeRole.io") { holdsHomeRole() }
            }
        }
        if (SpotlightRequest.consume()) openSpotlight()
        FolioActions.pendingPanel?.let { FolioActions.pendingPanel = null; showPanel(it) }
        if (returningFromShadeSettings) {
            returningFromShadeSettings = false
            releaseShadeSetupOwnership()
        }
        val discover = DiscoverSession.host.get()
        if (discover != null) window.decorView.doOnPreDraw {
            it.postOnAnimation { if (DiscoverSession.host.get() === discover) DiscoverSession.dismiss() }
        }
        homeReturnStep("scheduleApps") { model.refresh() }
        homeReturnStep("appearance.resume") { appearance.refresh(systemDark()) }
        window.decorView.post {
            if (!isFinishing && !isDestroyed && !LiveDiscover.viewport.isEmpty)
                homeReturnStep("discover") { LiveDiscover.prepare(this, LiveDiscover.viewport, LiveDiscover.pageWidth) }
        }
    }

    /** Folio's own iOS-style panels on Home; the Android shade when that setting is off. */
    internal val topPanel = androidx.compose.runtime.mutableStateOf<ShadePanel?>(null)

    /**
     * Closes the open folder panel, registered by the composition that holds the overlay stands
     * (27.b.8.10.0): the panel stands in this activity's stack now, and the one caller outside
     * that composition — opening Spotlight — closes the folder through this, the way the folder
     * and Spotlight never stand together.
     */
    private var closeFolderPanel: (() -> Unit)? = null
    /** The notifications on screen now, for Clear Badge. */
    internal var latestNotifications: List<NotificationItem> = emptyList()
    internal val spotlightVisible = androidx.compose.runtime.mutableStateOf(false)
    /** Opens Spotlight, Notification Center or Control Center (Folio's own panels when enabled). */
    internal fun showPanel(panel: ShadePanel) { if (panel == ShadePanel.SEARCH) openSpotlight() else openSystemShade(panel) }

    internal fun openSpotlight() { if (SimpleQuiet.active) return; Diagnostics.panelClosed(topPanel.value, PanelClose.SPOTLIGHT); topPanel.value = null; closeFolderPanel?.invoke(); spotlightVisible.value = true } // no Spotlight in Simple Mode; an open folder closes first (27.b.8.10.0) — the two share this window now, and Spotlight's field must never stand over the panel
    private fun closeOverlays() { topPanel.value = null; spotlightVisible.value = false }

    /**
     * The Home button is the way out of anything, so an overlay can never leave Home stuck behind it with no way back. Leaving
     * the Welcome this way is "Skip for now": it does not come back by itself (a font size change recreates the activity), and
     * Finish setting up still lists what is left, and Settings › Help › Show Welcome Again opens it at the page you left.
     */
    private fun closeEverything() {
        Diagnostics.panelClosed(topPanel.value, PanelClose.HOME_BUTTON)
        closeOverlays(); setupExperience.deferByHome(showFirstRun.value); showFirstRun.value = false
    }

    internal fun openSystemShade(panel: ShadePanel) {
        // Folio's own panels are Control Center only now; notifications are the phone's own shade, as the owner chose.
        if (panel == ShadePanel.QUICK_SETTINGS && model.state.value.folioPanels) topPanel.value = panel else openAndroidShade(panel)
    }

    internal fun openAndroidShade(panel: ShadePanel) {
        when (SystemShadeAccessibilityService.open(this, panel)) {
            ShadeOpenResult.OPENED -> Unit
            ShadeOpenResult.SERVICE_DISABLED -> showShadeSetup()
            ShadeOpenResult.SERVICE_STARTING -> FolioNotice.show(this, getString(R.string.folio_gestures_are_starting_swipe_down_a))
            ShadeOpenResult.ACTION_REJECTED -> FolioNotice.show(this, getString(R.string.android_couldn_t_open_the_system_panel))
        }
    }

    /** The build page or What's New is up, or about to be: the same conditions that show them in the content above. */
    private fun startupSheetUp() = showWhatsNew.value || whatsNewRequested.value ||
        ((showDevBuild.value || DevBuild.reopen.intValue > 0) && DevBuild.load(this) != null)

    private fun showShadeSetup() {
        if (shadeSetupDialog?.isShowing == true) return
        ownShadeSetupExternally()
        // Two prompts at once read as one: after an install, a restored gestures dialog came up over the build page.
        if (startupSheetUp()) { shadeSetupWaiting = true; shadeSetupUp.value = true; return }
        shadeSetupDialog = android.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.turn_on_folio_gestures))
            .setMessage(getString(R.string.shade_setup_steps, getString(R.string.shade_service_label)) +
                getString(R.string.folio_uses_it_to_open_notification_cente) +
                getString(R.string.it_can_t_read_what_s_on_your_screen))
            .setNegativeButton(getString(R.string.not_now), null)
            .setNeutralButton(getString(R.string.app_info)) { _, _ ->
                returningFromShadeSettings = true
                runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName"))) }
                    .onFailure { returningFromShadeSettings = false; releaseShadeSetupOwnership() }
            }
            .setPositiveButton(getString(R.string.open_settings)) { _, _ ->
                returningFromShadeSettings = true
                val opened = runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }.isSuccess
                if (!opened) {
                    returningFromShadeSettings = false
                    releaseShadeSetupOwnership()
                    FolioNotice.show(this, getString(R.string.accessibility_settings_are_unavailable))
                }
            }
            .also { dialog -> dialog.setOnDismissListener {
                shadeSetupDialog = null
                shadeSetupUp.value = false
                if (!returningFromShadeSettings && !recreatingShadeSetup) releaseShadeSetupOwnership()
            } }
            .show()
        shadeSetupUp.value = true
    }


    private fun ownShadeSetupExternally() {
        if (shadeSetupOwnsExternalUi) return
        shadeSetupOwnsExternalUi = true
        LiveDiscover.setExternalResultPending(this, "main", "shade-service-setup", true)
    }

    private fun releaseShadeSetupOwnership() {
        if (!shadeSetupOwnsExternalUi) return
        shadeSetupOwnsExternalUi = false
        LiveDiscover.setExternalResultPending(this, "main", "shade-service-setup", false)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) = homeReturnStep("windowFocus.$hasFocus") {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            setStatusMode(model.state.value.verticalStatus)
            homeReturn.focused()
        }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        widgets.save(outState)
        outState.putBoolean(SHADE_DIALOG_VISIBLE, (shadeSetupDialog?.isShowing == true || shadeSetupWaiting) && !returningFromShadeSettings)
        outState.putBoolean(SHADE_SETTINGS_PENDING, returningFromShadeSettings)
        sharedTheme.value?.let { outState.putString(PENDING_THEME, it.toJson().toString()) }
        super.onSaveInstanceState(outState)
    }
    /** Android's "Home app settings" gear, or Folio's own app icon (the FolioSettingsApp alias). Until Folio is the
     * Home app, its icon opens Home instead, as a preview you can leave with Back or the Home gesture. */
    /**
     * A `folio://package/…` or `folio://source/…` link someone shared. Folio remembers what to open and asks for the
     * Market; a link it doesn't understand is ignored rather than guessed at.
     */
    private fun takeMarketLink(intent: Intent): Boolean {
        if (intent.action != Intent.ACTION_VIEW) return false
        val link = MarketLink.parse(intent.data?.toString()) ?: return false
        intent.data = null
        // A supporter's code arrives as folio://redeem, which RedeemActivity handles and Settings answers.
        if (!MarketAccess.isOpen(this)) return false
        MarketLink.pending = link
        return true
    }

    private fun opensSettings(intent: Intent) = intent.action == Intent.ACTION_APPLICATION_PREFERENCES ||
        (fromAppIcon(intent) && defaultHome.value)
    private fun fromAppIcon(intent: Intent) = intent.component?.className?.startsWith("$FOLIO_CLASSES.${AppIconChoice.ALIAS_PREFIX}") == true

    /** Any app can start Home with this extra, so it's parsed again and only ever applied after the user taps Apply. */
    private fun takeSharedTheme(intent: Intent?) {
        val raw = intent?.getStringExtra(ThemeImportActivity.EXTRA_THEME) ?: return
        intent.removeExtra(ThemeImportActivity.EXTRA_THEME)
        sharedTheme.value = raw.takeIf { it.length <= ThemeImportActivity.MAX_BYTES }?.let(FolioTheme::fromJson)
    }

    override fun onNewIntent(intent: Intent) = homeReturnStep("newIntent") {
        intent.dropUnreadableExtras()
        super.onNewIntent(intent)

        setIntent(intent)
        takeSharedTheme(intent)
        FoldRenderExperiment.onNewIntent(this, intent)
        // Only the app alias needs the role synchronously to route this intent.
        if (fromAppIcon(intent)) updateDefaultHome()
        if (intent.getStringExtra("duo_destination") == "search") searchRequests.intValue++
        // From the Notification shade shortcut when the gestures service is off: explain how to turn it on.
        if (intent.getStringExtra("duo_destination") == "shade_setup") showShadeSetup()
        // One chain: tapping Folio's icon opens Settings *or* goes Home, never both.
        if (opensSettings(intent)) {
            SoftwareUpdate.openRequested = intent.getBooleanExtra(SoftwareUpdate.EXTRA_OPEN_UPDATE, false)
            linkForSettingsRequest(intent.action, MarketAccess.isOpen(this))?.let { MarketLink.pending = it }
            settingsRequests.intValue++
        }
        else if (takeMarketLink(intent)) settingsRequests.intValue++
        else if (intent.hasCategory(Intent.CATEGORY_HOME) || fromAppIcon(intent) || intent.getStringExtra("duo_destination") == "home") {
            // Pressing the Home button on Home goes to the first page; from an app (stopped, so true here) it keeps the page you left.
            val overlayOpen = spotlightVisible.value || topPanel.value != null || showFirstRun.value
            homeFromFront.value = intent.hasCategory(Intent.CATEGORY_HOME) && !stoppedSinceHome && !overlayOpen
            homeReturn.begin()
            closeEverything(); homeRequests.intValue++
        }
        intent.removeExtra("duo_destination")
    }

    @Deprecated("Widget configuration uses the platform host request-code API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!widgets.onActivityResult(requestCode, resultCode)) super.onActivityResult(requestCode, resultCode, data)
    }

    /**
     * Whether Clear Badges When Opened is doing anything here: the switch on, and the gate open for this phone. Asked
     * at both entry points, so a phone the gate is shut for hides no badge and remembers no counts (REL-4a).
     */
    private fun clearsBadgesWhenOpened(switchOn: Boolean): Boolean = switchOn && badgesGateOpen

    /** The badge filed under [badge] ([BadgeKey]) now counts as seen, so it goes away until a new notification arrives. */
    private fun noteBadgeSeen(badge: String) {
        if (!clearsBadgesWhenOpened(model.state.value.badgesWhenOpened)) return
        model.noteBadgeSeen(badge, BadgeClears.counts(latestNotifications, BadgeClears.cleared.value)[badge] ?: 0)
    }

    private fun launchApp(app: AppEntry, bounds: android.graphics.Rect? = null) {
        // Tile bounds are mutable and may be updated while the window is returning.
        val source = bounds?.let { android.graphics.Rect(it) }
        homeReturn.select { startSelectedApp(app, source) }
    }

    private fun startSelectedApp(app: AppEntry, bounds: android.graphics.Rect?) {
        RecentApps.record(this, app.id)
        NewApps.opened(this, app.packageName)
        noteBadgeSeen(BadgeKey.of(app))
        try {
            val user = getSystemService(UserManager::class.java).getUserForSerialNumber(app.userSerial)
                ?: throw IllegalStateException(getString(R.string.profile_is_unavailable))
            val launcherApps = getSystemService(LauncherApps::class.java)
            val shortcut = app.shortcutId
            if (shortcut != null) launcherApps.startShortcut(app.packageName, shortcut, screenBounds(bounds), launchOptions(bounds), user)
            else launcherApps.startMainActivity(app.component, user, screenBounds(bounds), launchOptions(bounds))
        } catch (_: Exception) { FolioNotice.show(this, getString(R.string.app_is_unavailable, app.label), app.icon); model.refresh() }
    }

    private fun screenBounds(bounds: android.graphics.Rect?): android.graphics.Rect? = bounds?.takeUnless { it.isEmpty }?.let {
        val location = IntArray(2); window.decorView.getLocationOnScreen(location)
        android.graphics.Rect(it).apply { offset(location[0], location[1]) }
    }
    private fun launchOptions(bounds: android.graphics.Rect?): Bundle? = bounds?.takeUnless { it.isEmpty }?.let {
        android.app.ActivityOptions.makeScaleUpAnimation(window.decorView, it.left, it.top, it.width(), it.height()).toBundle()
    }
    private fun openGoogleSearch(bounds: android.graphics.Rect?): Boolean = try {
        startActivity(googleSearchIntent().apply { sourceBounds = screenBounds(bounds) }, launchOptions(bounds))
        true
    } catch (_: android.content.ActivityNotFoundException) { false }
      catch (_: SecurityException) { false }

    private fun openDiscover() {
        if (DiscoverEmbedding.supported(this)) {
            if (openingDiscover) return
            openingDiscover = true
            // A very quick reopen can arrive before the previous return's deferred cleanup.
            // Finish that session before taking a new image, so it cannot invalidate this copy.
            DiscoverSession.dismiss()
            DiscoverMotion.capture(this) {
                openingDiscover = false
                if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return@capture
                DiscoverSession.apps = model.state.value.apps
                startActivity(Intent(this, DiscoverActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_NO_ANIMATION))
            }
        }
        else showDiscoverFallback()
    }

    private fun showDiscoverFallback() {
        val google = packageManager.getLaunchIntentForPackage(DiscoverClient.GOOGLE_PACKAGE)
        android.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.discover_isn_t_available_here))
            .setMessage(getString(R.string.folio_can_t_place_the_discover_feed_besi))
            .setNegativeButton(getString(R.string.stay_on_home), null)
            .apply {
                if (google != null) setPositiveButton(getString(R.string.open_google)) { _, _ ->
                    runCatching { startActivity(google) }
                }
            }
            .show()
    }

    private fun makeDefault() {
        // Samsung may immediately cancel a role request; its Home settings is reliable.
        try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        catch (_: android.content.ActivityNotFoundException) {
            val role = getSystemService(RoleManager::class.java)
            if (role.isRoleAvailable(RoleManager.ROLE_HOME)) startActivity(role.createRequestRoleIntent(RoleManager.ROLE_HOME))
            else startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        }
    }

    private fun holdsHomeRole() = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    private fun updateDefaultHome() {
        defaultHome.value = holdsHomeRole()
    }

    internal val homeAppearance get() = appearance.state.mode
    internal fun selectAppearance(mode: AppearanceMode) {
        cancelAppearanceLocation()
        appearance.setMode(mode, systemDark())
    }

    private fun systemDark() = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun useAppearanceLocation() {
        cancelAppearanceLocation()
        appearance.locationStatus(getString(R.string.waiting_for_approximate_device_location))
        LiveDiscover.setExternalResultPending(this, "main", "appearance-location", true)
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED)
            requestAppearanceLocation(keepPending = true)
        else {
            appearancePermissionGeneration = appearanceLocationGeneration
            runCatching { locationPermission.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }
                .onFailure { finishAppearanceLocation(getString(R.string.location_permission_couldn_t_be_requeste)) }
        }
    }

    private fun requestAppearanceLocation(keepPending: Boolean = false) {
        if (!keepPending) LiveDiscover.setExternalResultPending(this, "main", "appearance-location", true)
        val generation = ++appearanceLocationGeneration
        val manager = getSystemService(LocationManager::class.java)
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            finishAppearanceLocation(getString(R.string.location_permission_isn_t_available_usin)); return
        }
        val cached = runCatching { manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }
            .maxByOrNull { it.time }?.takeIf { System.currentTimeMillis() - it.time <= 15 * 60_000 } }.getOrNull()
        if (cached != null) {
            if (generation == appearanceLocationGeneration) appearance.setDeviceLocation(cached.latitude, cached.longitude, systemDark())
            finishAppearanceLocation(null); return
        }
        val provider = runCatching { when {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            manager.isProviderEnabled(LocationManager.PASSIVE_PROVIDER) -> LocationManager.PASSIVE_PROVIDER
            else -> null
        } }.getOrNull() ?: run { finishAppearanceLocation(getString(R.string.no_approximate_location_provider_is_avai)); return }
        val cancellation = CancellationSignal()
        appearanceLocationCancellation = cancellation
        window.decorView.postDelayed({
            if (generation == appearanceLocationGeneration && appearanceLocationCancellation === cancellation) {
                cancellation.cancel(); finishAppearanceLocation(getString(R.string.location_timed_out_using_the_system_them))
            }
        }, 10_000)
        runCatching { manager.getCurrentLocation(provider, cancellation, ContextCompat.getMainExecutor(this)) { location ->
            if (generation != appearanceLocationGeneration || isDestroyed) return@getCurrentLocation
            if (location != null) appearance.setDeviceLocation(location.latitude, location.longitude, systemDark())
            finishAppearanceLocation(if (location == null) getString(R.string.location_is_unavailable_using_the_system) else null)
        } }.onFailure { finishAppearanceLocation(getString(R.string.location_is_unavailable_using_the_system)) }
    }

    private fun cancelAppearanceLocation() {
        appearanceLocationGeneration++
        appearancePermissionGeneration = -1
        appearanceLocationCancellation?.cancel(); appearanceLocationCancellation = null
        if (::appearance.isInitialized) appearance.locationStatus(null)
        LiveDiscover.setExternalResultPending(this, "main", "appearance-location", false)
    }

    private fun finishAppearanceLocation(message: String?) {
        appearanceLocationGeneration++
        appearancePermissionGeneration = -1
        appearanceLocationCancellation = null
        appearance.locationStatus(message)
        LiveDiscover.setExternalResultPending(this, "main", "appearance-location", false)
    }

    /** The window's size in dp, to tell a fold or a resize from a change that leaves the layout alone. */
    private var lastWindowSize: Pair<Int, Int>? = null
        get() = field ?: (resources.configuration.screenWidthDp to resources.configuration.screenHeightDp).also { field = it }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // A panel is drawn for the screen it opened on. Folding, unfolding or being resized leaves it laid out for a
        // screen that is no longer there, and on some phones it can't be dismissed at all (reported on r/GalaxyFold
        // from a Fold8 Ultra), so a real size change closes it and Home comes back clean.
        val size = newConfig.screenWidthDp to newConfig.screenHeightDp
        val was = lastWindowSize
        lastWindowSize = size
        // Only the panel: Spotlight lays itself out for the new screen, and closing it would throw away a search
        // somebody is halfway through typing.
        if (windowChangedShape(was, size)) {
            Diagnostics.panelClosed(topPanel.value, PanelClose.WINDOW_RESIZED, "${was?.first}x${was?.second} to ${size.first}x${size.second} dp") // english-only
            topPanel.value = null
        }
        // Folding, Display size, Smallest width or split screen can bring Android's status bar back over the Side Bar
        // status; hide it again once the new layout is in place.
        window.decorView.post { setStatusMode(model.state.value.verticalStatus) }
    }

    private fun setStatusMode(vertical: Boolean) {
        LiveDiscover.host.get()?.statusMode(vertical)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (vertical) controller.hide(WindowInsetsCompat.Type.statusBars()) else controller.show(WindowInsetsCompat.Type.statusBars())
    }

    private fun appInfo(app: AppEntry) {
        try {
            val user = getSystemService(UserManager::class.java).getUserForSerialNumber(app.userSerial)
                ?: throw IllegalStateException(getString(R.string.profile_is_unavailable))
            getSystemService(LauncherApps::class.java).startAppDetailsActivity(app.component, user, null, null)
        } catch (_: Exception) {
            FolioNotice.show(this, getString(R.string.app_is_unavailable, app.label), app.icon)
            model.refresh()
        }
    }

    private companion object {
        const val SHADE_DIALOG_VISIBLE = "duo.shade.dialog_visible"
        const val SHADE_SETTINGS_PENDING = "duo.shade.settings_pending"
        const val PENDING_THEME = "folio.theme.pending"
    }
}

/**
 * Turns a count of requests into events: [take] is true once for each new request. Home is drawn again after Simple
 * Mode, and a plain "the count is above zero" opened Settings again for a request it had already handled.
 */
internal class RequestLatch {
    private var handled = 0
    fun take(request: Int): Boolean = (request > handled).also { if (it) handled = request }
}

/** Whether a panel opening over Home takes the one-off picture it blurs behind itself: blur is on, nothing else is over Home, and Safe Mode is off. */
internal fun panelBackdropSnapshotWanted(blurPx: Float, pagesOpen: Boolean, settingsPeeking: Boolean, safeMode: Boolean): Boolean =
    !safeMode && blurPx >= 2f && !pagesOpen && !settingsPeeking

/**
 * Home's own folder's field: the blurred copy of Home's recorded layer that stands over
 * the sharp Home under the folder's dim (27.b.8.10.7), drawn live under its fixed
 * effect. The owner's PerfLog read of 27.b.8.10.11 put the folder opening's median
 * frame at 55.5 ms against the 8.3 ms budget, the excess spread through the whole
 * travel, where the fixed radius was supposed to have the RenderThread cache the
 * struck blur. A plate of the copy's own was struck against it in 27.b.8.10.12 —
 * recorded once as the folder opens and once more as it settles, replayed between —
 * and priced by the diagnosis switches of 27.b.8.10.14 on the owner's device: the
 * struck stand read worse (the replay itself redrew on nearly every frame of the
 * travel), so the plate and its switches stand down in 27.b.8.10.16 and the live
 * copy stands alone, carrying the two passes below. The close's fade (27.b.8.10.10)
 * rides the copy's wrapper as alpha, and the predictive swipe moves the level and
 * the alpha the same way.
 *
 * Two more passes since 27.b.8.10.15, at the survey that followed the switches: the
 * fade's alpha stands on a wrapper of its own now, apart from the blurred layer —
 * the alpha reads the level on every frame of the travel, and a layer whose word
 * changes every frame is restruck every frame, its fixed-radius blur with it, the
 * cache the radius was struck for holding only on a layer that stands still; the
 * wrapper composites the finished frost at the moving alpha and the layer under it
 * keeps its effect and nothing else that moves. And the copy is struck at half size:
 * at the field's radius the full picture holds no detail the frost would keep, so
 * Home is recorded into the copy at half, blurred there at the radius's own half and
 * laid back at twice the size — the blur's bill and the composite's fall to a quarter
 * of theirs, and the field shown is the same field.
 *
 * The field's depth followed the folder's level for one build (27.b.8.10.16) — by
 * mixture, not by radius: the copy stood struck at two depths and two wrappers mixed
 * their alphas by the level. The owner's PerfLog read of that build put the opening's
 * median frame at 50.5 ms against this stand's 21.0, the frame's sync stage trebled
 * (9.3 ms against 3.3) under the second full-field composite, so the mixture stands
 * down in 27.b.8.10.17 at the owner's word and the one copy stands alone again,
 * exactly as the switches-off read of 27.b.8.10.15 crowned it. The folder speed word
 * the same build struck in the Glass Lab stands untouched. The one copy takes an
 * opening ramp in the same build, at the owner's word — its alpha climbing with the
 * level over the rise's first half, struck in the fade drive itself as a second
 * share beside the close's fade (see HomeFolderFieldFade), on this wrapper alone:
 * the layer under it reads nothing that moves, as it never has.
 */
@androidx.compose.runtime.Composable
private fun HomeFolderFieldCopy(
    homeLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    blur: androidx.compose.ui.graphics.RenderEffect?,
    alpha: () -> Float,
) {
    // The fade's alpha on its own wrapper (27.b.8.10.15, see the note above): the
    // blurred layer under it stands still through the travel, so its fixed radius
    // can cache as it was struck to.
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()
        .graphicsLayer { this.alpha = alpha() }) {
        HomeFieldHalfCopy(homeLayer, blur)
    }
}

/** The field's copy at half size (27.b.8.10.15's room): Home recorded at half,
 *  blurred on that layer at the effect handed in, and laid back at twice the size
 *  from the room's own head corner. The layer's word never changes through the
 *  travel — its effect is fixed and it reads nothing that moves — so the blur
 *  struck on it caches the way the fixed radius was struck to. */
@androidx.compose.runtime.Composable
private fun HomeFieldHalfCopy(
    homeLayer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    blur: androidx.compose.ui.graphics.RenderEffect?,
) {
    BoxWithConstraints(androidx.compose.ui.Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier
            .size(maxWidth / 2, maxHeight / 2)
            .graphicsLayer {
                renderEffect = blur
                scaleX = 2f; scaleY = 2f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
            }
            .drawWithContent {
                PerfCounters.noteFieldCopyDraw()
                scale(.5f, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawLayer(homeLayer) }
            })
    }
}
