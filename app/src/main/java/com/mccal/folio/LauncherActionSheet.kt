package com.mccal.folio

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.layout.positionInWindow
import androidx.activity.OnBackPressedCallback
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Handles Back on the ComponentDialog which owns a Material modal sheet. A regular Compose
 * BackHandler sees the activity owner inherited by the sheet composition, while platform Back is
 * dispatched to the dialog first.
 *
 * The one added last answers first, so something inside a sheet (Settings going up a page) is asked before the
 * sheet itself (closing). [enabled] turns it off without taking it out, which would lose that place.
 */
@Composable
internal fun ModalDialogBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val localView = androidx.compose.ui.platform.LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnBack by rememberUpdatedState(onBack)
    val dispatcherOwner = remember(localView) {
        val dialogWindow = (localView.parent as? DialogWindowProvider)?.window
        dialogWindow?.decorView?.findViewTreeOnBackPressedDispatcherOwner()
    }
    val callback = remember {
        object : OnBackPressedCallback(enabled) {
            // Predictive back: full-screen sheets follow the swipe (SheetBackProgress) before it commits or cancels.
            override fun handleOnBackProgressed(backEvent: androidx.activity.BackEventCompat) { SheetBackProgress.floatValue = backEvent.progress }
            override fun handleOnBackCancelled() { SheetBackProgress.floatValue = 0f }
            override fun handleOnBackPressed() { SheetBackProgress.floatValue = 0f; currentOnBack() }
        }
    }
    SideEffect { callback.isEnabled = enabled }
    DisposableEffect(dispatcherOwner, lifecycleOwner) {
        dispatcherOwner?.onBackPressedDispatcher?.addCallback(lifecycleOwner, callback)
        onDispose { callback.remove() }
    }
}

/**
 * iOS 18's Home "Edit" menu: tapping Edit while icons wiggle opens a short menu right under the button, the same
 * on the cover, unfolded and turned sideways (it's a popover, not a sheet, so it never covers the page you're editing).
 */
@Composable
internal fun HomeEditMenu(anchor: androidx.compose.ui.unit.IntRect?, onDismiss: () -> Unit, onWidgets: () -> Unit, onWallpaper: () -> Unit,
    onLook: () -> Unit, onPageOverview: () -> Unit) {
    val density = LocalDensity.current
    val margin = with(density) { 12.dp.roundToPx() }
    val reduceMotion = LocalReduceMotion.current
    val appear = remember { androidx.compose.animation.core.Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, FolioMotion.spring(FolioMotion.Quick)) }
    var alignEnd by remember { mutableStateOf(false) }
    val position = remember(anchor, margin) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize): IntOffset {
                val a = anchor ?: androidx.compose.ui.unit.IntRect(windowSize.width / 2, margin * 4, windowSize.width / 2, margin * 4)
                // Line the menu up with the Edit button's leading edge, or its trailing edge when that keeps it on screen.
                val fromStart = a.left
                val fromEnd = a.right - popupContentSize.width
                val x = (if (fromStart + popupContentSize.width + margin <= windowSize.width) fromStart else fromEnd)
                    .coerceIn(margin, maxOf(margin, windowSize.width - popupContentSize.width - margin))
                alignEnd = x != fromStart
                // Below the button, or above it when the button is near the bottom (the unfolded Edit bar).
                val below = a.bottom + margin / 2
                val y = if (below + popupContentSize.height + margin <= windowSize.height) below
                    else (a.top - margin / 2 - popupContentSize.height).coerceAtLeast(margin)
                return IntOffset(x, y)
            }
        }
    }
    androidx.compose.ui.window.Popup(popupPositionProvider = position, onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
        var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        Column(Modifier.width(300.dp).onGloballyPositioned { origin = it.positionOnScreen() - it.positionInWindow() }
            .graphicsLayer {
                val g = appear.value; alpha = g.coerceIn(0f, 1f); scaleX = .7f + .3f * g; scaleY = scaleX
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (alignEnd) 1f else 0f, 0f)
            }
            .dialogGlass(origin, 36, .55f).testTag("home-edit-menu")
            .verticalScroll(rememberScrollState()).padding(vertical = 14.dp)) {
            // iOS's edit menu is light glass with the icon leading and the label after it,
            // rows a full 62dp apart — not the dark label-first menu this used to draw.
            CompositionLocalProvider(LocalLightIconMenu provides true) {
                @Composable fun item(tag: String, label: Int, icon: ImageVector, action: () -> Unit) {
                    MenuRow(stringResource(label), icon, tag = "empty-space-$tag", minHeight = 62.dp,
                        verticalPadding = 16.dp, maxLines = 2) { onDismiss(); action() }
                }
                item("widgets", R.string.add_widget_2, Icons.Rounded.Widgets, onWidgets)
                item("look", R.string.today_customize, Icons.Rounded.Palette, onLook)
                item("wallpaper", R.string.today_wallpaper, Icons.Rounded.Wallpaper, onWallpaper)
                item("page-overview", R.string.today_pages, Icons.Rounded.ViewModule, onPageOverview)
            }
        }
    }
}
