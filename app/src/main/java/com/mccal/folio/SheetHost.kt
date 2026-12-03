@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mccal.folio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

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
    deviceStatus: DeviceStatus,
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
                    AppLibrary(state, pinQuery, onPinQueryChange, onLaunch, model::setPinned,
                        onActions = { overlays.menu = it.id; onSheetChange("") }, editing = true, modifier = Modifier.weight(1f).fillMaxWidth(),
                        onTurnOnWork = { model.turnOnWork(it) })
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
                "expandedWidget" -> model.placement(picker.slot)?.let { placement ->
                    ExpandedWidgetPreview(placement, deviceStatus, onClose = { onSheetChange("") })
                }
            }
        }
    }
}
