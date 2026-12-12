@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mccal.folio

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Home's sheet host, cut out of LauncherScreen's one large composition (section split S7): the modal sheet
// that carries the dock's app chooser, the pin chooser, Settings and the Market. The sheet's name and the
// Settings page are the caller's state, arrived as a value and a change callback; the Market rides along
// inside, hosted here as it was — it leaves with the Market itself in the cleanup, not with this cut.
@Composable
internal fun SheetHost(
    sheet: String,
    onSheetChange: (String) -> Unit,
    picker: WidgetRequest,
    dockSlot: Int,
    state: LauncherState,
    model: LauncherModel,
    pinQuery: String,
    onPinQueryChange: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    overlays: HomeOverlays,
    customizationPage: CustomizationPage,
    onCustomizationPageChange: (CustomizationPage) -> Unit,
    pager: LauncherPager,
    homePages: Int,
    wide: Boolean,
    layoutScreen: LayoutScreen,
    isDefaultHome: Boolean,
    appearance: AppearanceState,
    onAppearanceMode: (AppearanceMode) -> Unit,
    onAppearanceAccent: (AccentChoice) -> Unit,
    onAppearanceManual: (String, Double, Double) -> Unit,
    onAppearanceDeviceLocation: () -> Unit,
    onAppearanceClear: () -> Unit,
    onShadeSetup: () -> Unit,
    onShowWhatsNew: () -> Unit,
    onMakeDefault: () -> Unit,
    marketSession: MarketSession,
    widgets: WidgetController,
    launcherActivity: MainActivity
) {
    if (sheet.isNotEmpty() && sheet != "widgets" && sheet != "widgetActions") {
        val activeCustomizationPage = if (sheet == "settings:wallpaper") CustomizationPage.WALLPAPER else customizationPage
        ModalBottomSheet(onDismissRequest = {
            onSheetChange(""); picker.packageName = null; picker.exactTarget = false
        }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
            containerColor = MaterialTheme.colorScheme.surface, fullScreen = sheet.startsWith("settings") || sheet == "market") {
            // Settings answers Back first while it's past its top page, here and in the Market's Settings tab
            // (CustomizationSheet); whatever reaches the sheet closes it.
            // With New motion, closing with Back or Done plays the page's or sheet's exit first.
            val sheetExit = LocalOverlayExit.current
            ModalDialogBackHandler {
                sheetExit.closeWithExit { onSheetChange(""); picker.packageName = null; picker.exactTarget = false }
            }
            when (sheet) {
                "dock" -> AppPicker(pickerApps(state), dockSlot,
                    onSelect = {
                        if (canPlaceInDock(state.layout, it.id, model.dockCapacity)) {
                            model.applyDrop(it.id, DropTarget.Dock(dockSlot)); onSheetChange("")
                        }
                    },
                    onClear = { model.removePlacement(DropTarget.Dock(dockSlot)) },
                    onLongClick = { overlays.menu = it.id; onSheetChange("") },
                    canSelect = { canPlaceInDock(state.layout, it.id, model.dockCapacity) }, refusal = { dockRefusal(state.layout, it.id, model.dockCapacity) },
                    blockedHint = if (state.dock.none { it == null }) stringResource(R.string.dock_full_move_an_app_out_first) else null)
                "pins" -> Column(Modifier.fillMaxHeight(.9f).imePadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpace.XL.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { sheetExit.closeWithExit { onSheetChange("") } }) { Text(stringResource(R.string.done)) }
                    }
                    PinAppList(state, pinQuery, onPinQueryChange, model::setPinned,
                        onActions = { overlays.menu = it.id; onSheetChange("") },
                        onTurnOnWork = { model.turnOnWork(it) }, modifier = Modifier.weight(1f).fillMaxWidth())
                }
                "settings", "settings:wallpaper", "market" -> {
                  val settingsSheet: @Composable (String) -> Unit = { host ->
                    CompositionLocalProvider(LocalPreviewPage provides pager.currentPage.coerceIn(0, homePages - 1)) {
                    CustomizationSheet(state, wide, model, initiallyUpright = layoutScreen == LayoutScreen.INNER_UPRIGHT, isDefaultHome = isDefaultHome,
                    page = activeCustomizationPage, onPage = { onCustomizationPageChange(it); onSheetChange(host) },
                    onMakeDefault = { onSheetChange(""); onMakeDefault() },
                    onClose = { sheetExit.closeWithExit { onSheetChange("") } }, onEditPins = { onSheetChange("pins") },
                    // Settings > Control Center > Edit controls: Settings closes and Control Center opens in edit mode.
                    onEditControlCenter = { onSheetChange(""); CcEditRequest.request(); launcherActivity.openSystemShade(ShadePanel.QUICK_SETTINGS) },
                    onWidget = { picker.slot = it; picker.anyApp(); onSheetChange("widgets") },
                    onAddWidget = { page -> picker.slot = model.nextWidgetSlot(); picker.targetIndex = page * HOME_CELLS; picker.anyApp(); onSheetChange("widgets") },
                    onRemoveWidget = widgets::remove,
                    onExportLayout = { onSheetChange(""); launcherActivity.backups.startExport() },
                    onSaveLayoutToFolder = { launcherActivity.backups.saveToFolioFolder(it) },
                    onImportLayout = { onSheetChange(""); launcherActivity.backups.startImport() },
                    appearance = appearance, onAppearanceMode = onAppearanceMode, onAppearanceAccent = onAppearanceAccent,
                    onAppearanceManual = onAppearanceManual, onAppearanceDeviceLocation = onAppearanceDeviceLocation,
                    onAppearanceClear = onAppearanceClear,
                    onShadeSetup = { onSheetChange(""); onShadeSetup() },
                    onShowWhatsNew = { onSheetChange(""); onShowWhatsNew() },
                    onOpenMarket = { onCustomizationPageChange(CustomizationPage.OVERVIEW); onSheetChange("market") },
                    homePage = pager.currentPage.coerceIn(0, homePages - 1))
                    }
                  }
                  if (sheet == "market") {
                      // The Market lives here, so its Settings tab is Folio's own Settings rather than a jump.
                      MarketScreen(marketSession, state.installedTweaks, onClose = { sheetExit.closeWithExit { onSheetChange("") } },
                          settingsContent = { settingsSheet("market") })
                  } else {
                      settingsSheet("settings")
                  }
                }
            }
        }
    }
}

/** The pin chooser (27.b.8.11.61): the pins sheet's own list, cut out of the deleted App
 *  Library's editing branch — a plain A–Z list of every installed app, hidden apps included,
 *  with a pin toggle per row. No category tiles, no index strip, no search surface beyond the
 *  sheet's own field: the Library is gone, and this list is what choosing Home apps is now. */
@Composable
internal fun PinAppList(
    state: LauncherState,
    query: String,
    onQuery: (String) -> Unit,
    onPin: (String, Boolean) -> Unit,
    onActions: (AppEntry) -> Unit,
    onTurnOnWork: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val pinned = remember(state.homeSlots, state.leadingSlots) {
        (state.homeSlots.asSequence() + state.leadingSlots.asSequence()).filterNotNull().toSet()
    }
    // Only a work profile gets the Work switch; clones (Dual Messenger) stay in the main list beside their originals.
    val hasWork = state.profiles.any { it.isWork } || state.apps.any { it.kind == ProfileKind.WORK }
    var showWork by remember { mutableStateOf(false) }
    val selectedProfile = if (showWork) state.profiles.firstOrNull { it.isWork } else state.profiles.firstOrNull { it.isPersonal }
    val listState = rememberLazyListState()
    // The list keeps its place by item: typing replaces the results, and a filter change
    // puts the list back at the top rather than leaving it scrolled down.
    val scrollKey = listOf(showWork, selectedProfile?.available, selectedProfile?.quiet, query)
    LaunchedEffect(scrollKey) { listState.requestScrollToItem(0) }
    val visibleApps = remember(state.apps, state.loading, query, showWork, hasWork) {
        val text = query.trim()
        (if (state.loading) emptyList() else state.apps).filter {
            (if (hasWork) (it.kind == ProfileKind.WORK) == showWork else !(hasWork && it.kind == ProfileKind.WORK)) &&
                appMatches(it, text)
        }
    }
    val groups = remember(visibleApps) { visibleApps.groupBy { Pinyin.heading(it.label) } }
    Column(modifier) {
        // Choosing Home apps keeps a title and count.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.choose_home_apps_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(pluralStringResource(R.plurals.pinned, pinned.size, pinned.size), color = ink, fontSize = FolioType.GROUP_LABEL.sp)
        }
        if (hasWork) Row(Modifier.fillMaxWidth().padding(top = FolioSpace.COMPACT.dp), horizontalArrangement = Arrangement.spacedBy(FolioSpace.SMALL.dp)) {
            IosChip(selected = !showWork, onClick = { showWork = false }, label = { Text(stringResource(R.string.personal)) })
            IosChip(selected = showWork, onClick = { showWork = true }, label = { Text(stringResource(R.string.work)) })
        }
        IosSearchField(query, onQuery, stringResource(R.string.search_apps), Modifier.padding(vertical = FolioSpace.MEDIUM.dp),
            fieldModifier = Modifier.testTag("pin-search"), ink = ink)
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            if (showWork && selectedProfile?.available == false) item("work-paused") {
                Column(Modifier.fillMaxWidth().padding(vertical = FolioSpace.XL.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (selectedProfile.quiet) stringResource(R.string.work_apps_are_paused) else stringResource(R.string.work_profile_is_unavailable), color = ink)
                    if (selectedProfile.quiet) FolioButton(stringResource(R.string.turn_on_work_apps), { onTurnOnWork(selectedProfile.userSerial) },
                        Modifier.padding(top = FolioSpace.COMPACT.dp), tag = "turn-on-work")
                }
            }
            if (groups.isEmpty()) item { Text(if (state.loading) stringResource(R.string.loading_apps) else stringResource(R.string.no_apps_found), Modifier.padding(vertical = FolioSpace.XL.dp), color = ink) }
            // No letter headings: the groups flow straight into each other in one unbroken order.
            groups.forEach { (_, entries) ->
                items(entries, key = { it.id }) { app ->
                    val isPinned = app.id in pinned
                    Column {
                        Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(FolioRadius.CARD.dp)).testTag("pin-app-${app.id}")
                            .combinedClickable(onClick = { onPin(app.id, !isPinned) }, onLongClick = { onActions(app) })
                            .padding(vertical = FolioSpace.SNUG.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(app, null, Modifier.size(48.5.dp).clip(TileIconShape), badge = false)
                            // The label's start is the icon and its rest: 48.5 + 16.5.
                            Row(Modifier.weight(1f).padding(start = 16.5.dp), verticalAlignment = Alignment.CenterVertically) {
                                // A clone sits right beside its original with the same name; the line under it tells them apart.
                                Column {
                                    Text(app.label, maxLines = 2, fontSize = FolioType.COMPACT.sp, color = ink)
                                    if (app.kind == ProfileKind.CLONE && app.iconFrom == null) Text(profileName(app), color = ink.copy(alpha = .6f),
                                        fontSize = FolioType.FOOTNOTE.sp, maxLines = 1, modifier = Modifier.testTag("pin-profile-${app.id}"))
                                }
                            }
                            IconButton(onClick = { onPin(app.id, !isPinned) }, Modifier.testTag("pin-${app.id}")) {
                                // iOS selection: filled blue check when on Home, empty ring when not.
                                Icon(if (isPinned) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    if (isPinned) stringResource(R.string.remove_from_home_3, app.label) else stringResource(R.string.pin_to_home, app.label),
                                    tint = if (isPinned) LocalAccent.current.ink else ink.copy(alpha = .35f),
                                    modifier = Modifier.size(24.dp))
                            }
                        }
                        // The Duo's hairline between rows, struck from the label's start — the icon and its gap — to the row's end.
                        Box(Modifier.fillMaxWidth().padding(start = 65.dp).height(0.5.dp).background(ink.copy(alpha = .15f)))
                    }
                }
            }
        }
    }
}

/** The profile an app is from, as people read it: a clone says Dual, the rest keep the name their profile was given. */
@Composable
internal fun profileName(app: AppEntry): String =
    if (app.kind == ProfileKind.CLONE) stringResource(R.string.profile_dual) else app.profileLabel
