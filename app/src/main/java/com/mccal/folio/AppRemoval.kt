package com.mccal.folio

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.isRenderEffectSupported

/**
 * Deleting an app from Folio, the iOS way on Android's rules (Lab scene `delete-apps`): a Home icon's Remove App opens
 * one choice, Remove from Home, Delete App or Cancel, in Duo's order and Duo's glass alert; a menu off Home says
 * Delete App directly. Android shows its own "uninstall?" confirmation for every delete and a launcher can't skip it,
 * so Folio's alert is a choice, never a second "are you sure?". Hide lives in the menu only, and App Info is not
 * offered here (연우, 19 Dec). No Archive in this version (McCal, 10 Oct).
 */
internal enum class RemoveChoice { REMOVE_FROM_HOME, DELETE }

/** Why an app can't be deleted from Folio, if it can't. */
internal enum class RemoveReason { NONE, CAME_WITH_PHONE, WORK_APP }

internal data class RemoveOptions(val reason: RemoveReason, val choices: List<RemoveChoice>)

/**
 * What Remove App offers. Only Android can delete an app that came with the phone, and a work app is deleted from
 * App Info for now (a launcher deleting across profiles is not checked on a phone yet), so neither gets a Delete
 * that fails; both keep Remove from Home.
 */
internal fun removeOptions(cameWithPhone: Boolean, isWork: Boolean, onHome: Boolean): RemoveOptions {
    val home = listOfNotNull(RemoveChoice.REMOVE_FROM_HOME.takeIf { onHome })
    return when {
        cameWithPhone -> RemoveOptions(RemoveReason.CAME_WITH_PHONE, home)
        isWork -> RemoveOptions(RemoveReason.WORK_APP, home)
        else -> RemoveOptions(RemoveReason.NONE, home + RemoveChoice.DELETE)
    }
}

/** Whether Folio can ask Android to delete this app (the Delete App row). */
internal fun canDelete(cameWithPhone: Boolean, isWork: Boolean) = !cameWithPhone && !isWork

/** Whether [packageName] shipped with the phone, updated or not. Unknown counts as yes, so Folio never offers a Delete that fails. */
internal fun cameWithPhone(context: Context, packageName: String): Boolean = shippedWithPhone(context.packageManager, packageName) ?: true

/**
 * Remove App and Delete App for [app] as Home shows it. A Screenshot Mode stand-in is one of the phone's own apps, so a
 * swapped app is removed like one: no Delete App, and the alert says only Android can delete it. Otherwise a screenshot
 * of the menu would give the swap away, since the real stand-in never offers Delete.
 */
internal fun cameWithPhone(context: Context, app: AppEntry): Boolean = app.iconFrom != null || cameWithPhone(context, app.packageName)

/**
 * Whether [packageName] shipped with the phone, updated or not; null when Android won't say. The one check behind
 * Delete App (unknown means no Delete) and Screenshot Mode's stand-ins (unknown means not a stand-in).
 */
internal fun shippedWithPhone(pm: android.content.pm.PackageManager, packageName: String): Boolean? = runCatching {
    pm.getApplicationInfo(packageName, 0).flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
}.getOrNull()

/**
 * Android's own uninstall confirmation for [packageName], returning whether it was deleted. Needs
 * REQUEST_DELETE_PACKAGES (an install-time permission, no prompt). Deprecated in favor of PackageInstaller.uninstall,
 * which would need a receiver and a background activity start for the same dialog; this asks for the same thing
 * from the screen the person is on.
 */
@Suppress("DEPRECATION")
internal fun uninstallIntent(packageName: String): Intent =
    Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.fromParts("package", packageName, null)).putExtra(Intent.EXTRA_RETURN_RESULT, true)

/** What came of a Delete App, read from Android's answer and whether the package is still there. */
internal enum class DeleteOutcome { DELETED, CANCELED, FAILED }

/**
 * Android's uninstall screen answers Cancel with RESULT_FIRST_USER, not RESULT_CANCELED: the newer screen
 * (packageinstaller v2, seen on the Android 17 emulator, 12 Oct) sends no status with it, the older one sends
 * DELETE_FAILED_ABORTED. A real failure always carries its status code. So reading the result code alone called a
 * Cancel a failure. The package being gone is the surest sign of a delete, whatever the code says.
 */
internal fun deleteOutcome(resultCode: Int, installResult: Int?, stillInstalled: Boolean): DeleteOutcome = when {
    !stillInstalled -> DeleteOutcome.DELETED
    resultCode == android.app.Activity.RESULT_CANCELED || installResult == null || installResult == DELETE_FAILED_ABORTED ->
        DeleteOutcome.CANCELED
    else -> DeleteOutcome.FAILED
}

/** PackageManager.DELETE_FAILED_ABORTED, hidden in the SDK: the person backed out of Android's confirmation. */
private const val DELETE_FAILED_ABORTED = -5

/** Intent.EXTRA_INSTALL_RESULT, hidden in the SDK: the uninstall screen's status code, when it sends one. */
private const val EXTRA_INSTALL_RESULT = "android.intent.extra.INSTALL_RESULT"

internal fun installResultOf(data: Intent?): Int? = data?.takeIf { it.hasExtra(EXTRA_INSTALL_RESULT) }?.getIntExtra(EXTRA_INSTALL_RESULT, 0)

internal fun isInstalled(context: Context, packageName: String): Boolean =
    runCatching { context.packageManager.getApplicationInfo(packageName, 0); true }.getOrDefault(false)

/**
 * Remove App's one alert, Duo's glass card: title and reason on frosted glass, the choices as full-width pills with
 * Cancel last in the stack, Delete in red. The card shares the menu's tint, blur and rim but lays the tint thicker
 * (.75 against the menu's .6) and the pills fill stronger (.35): measured against Duo's alert, the menu's values left
 * card and pills within a few luminance points of each other over a dark wallpaper, where Duo's step is about fifty,
 * and matching Duo's brightness outright (.85/.45) read too bright and solid on device, the pills showing almost no
 * background through them. Home dims behind it like Duo's.
 */
@Composable
internal fun RemoveAppAlert(app: AppEntry, options: RemoveOptions, onChoice: (RemoveChoice) -> Unit, onDismiss: () -> Unit) {
    RemovalCard("remove-app-alert", onDismiss) {
        val ink = Color.Black
        Text(stringResource(R.string.remove_app_title, app.label), color = ink,
            fontSize = FolioType.TITLE3.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(8.dp))
        Text(when (options.reason) {
            RemoveReason.NONE -> stringResource(R.string.remove_app_message)
            RemoveReason.CAME_WITH_PHONE -> stringResource(R.string.remove_app_came_with_phone, app.label)
            RemoveReason.WORK_APP -> stringResource(R.string.remove_app_work, app.label)
        }, color = ink.copy(alpha = .55f), fontSize = FolioType.SUBHEAD.sp,
            modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(20.dp))
        options.choices.forEach { choice ->
            RemovePill(stringResource(when (choice) {
                RemoveChoice.REMOVE_FROM_HOME -> R.string.remove_from_home
                RemoveChoice.DELETE -> R.string.delete_app
            }), red = choice == RemoveChoice.DELETE,
                tag = "remove-app-${choice.name.lowercase()}") { onChoice(choice) }
            Spacer(Modifier.height(8.dp))
        }
        RemovePill(stringResource(R.string.cancel), red = false, tag = "remove-app-cancel", onClick = onDismiss)
    }
}

@Composable
internal fun RemoveTodayAlert(name: String, onDismiss: () -> Unit, onRemove: () -> Unit) {
    RemovalCard("remove-today-alert", onDismiss) {
        Text(stringResource(R.string.today_remove_title, name), color = Color.Black,
            fontSize = FolioType.TITLE3.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.today_remove_reason), color = Color.Black.copy(alpha = .55f),
            fontSize = FolioType.SUBHEAD.sp)
        Spacer(Modifier.height(20.dp))
        Row {
            RemovePill(stringResource(R.string.cancel), false, "today-cancel", Modifier.weight(1f), onDismiss)
            Spacer(Modifier.width(8.dp))
            RemovePill(stringResource(R.string.remove), true, "today-confirm", Modifier.weight(1f), onRemove)
        }
    }
}

@Composable
private fun RemovalCard(tag: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, FolioMotion.spring(FolioMotion.pick(old = .72f to Spring.StiffnessMediumLow, new = FolioMotion.Menu))) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        FolioDialogWindow(dim = .3f)
        var origin by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)) {
            Column(Modifier.align(Alignment.Center)
                .width(minOf(maxWidth * .86f, 320.dp))
                .graphicsLayer {
                    val s = .92f + .08f * appear.value
                    scaleX = s; scaleY = s
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .dialogGlass(origin, 40, .75f)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .testTag(tag)
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp)) {
                content()
            }
        }
    }
}

/** One choice in the remove alert: Duo's full-width pill, grey fill that deepens while held. */
@Composable
private fun RemovePill(label: String, red: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(percent = 50))
        .background(FolioColors.TertiaryFill.copy(alpha = if (pressed) .48f else .35f))
        .clickable(source, null, onClick = onClick)
        .testTag(tag), contentAlignment = Alignment.Center) {
        Text(label, color = if (red) FolioColors.RedLight else Color.Black, fontSize = FolioType.BODY.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Modifier.dialogGlass(origin: Offset, corner: Int, tint: Float, color: Color = FolioColors.LightGlassCard,
    vibrantBlurDp: Float? = null): Modifier {
    val solid = LocalSolidGlass.current
    val density = LocalDensity.current
    val cardShape = squircleRectShape(with(density) { corner.dp.toPx() })
    val cardBg = color.copy(alpha = if (solid) 1f else tint)
    val cardGround = if (!solid) PanelGlass.backdrop(LocalContext.current.asActivity(), PanelGlass.Kind.HOME) else null
    val rimHighlight = rememberFolioRimHighlight()
    val cardGlass = if (cardGround != null && isRenderEffectSupported()) {
        Modifier.drawBackdrop(cardGround, shape = { cardShape },
            effects = {
                if (vibrantBlurDp == null) folioGlassBlurOnly(10f)
                else {
                    vibrancy()
                    blur(vibrantBlurDp.dp.toPx())
                }
            },
            highlight = { rimHighlight }, shadow = null,
            // Same cross-window shift as the menu: the backdrop was recorded in the activity
            // window, so its draw is shifted back by this dialog's screen origin.
            onDrawBackdrop = { withTransform({ translate(-origin.x, -origin.y) }) { it() } },
            onDrawSurface = { drawRect(color.copy(alpha = tint)) })
    } else null
    return clip(cardShape).then(cardGlass ?: Modifier.background(cardBg).border(1.dp, Color.White.copy(alpha = .15f), cardShape))
}
