package com.mccal.folio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mccal.folio.market.Capability

/**
 * What is left of the Market (27.b.8.13.6): Settings, and only Settings. The Sources, Packages and Installed
 * tabs are gone, and with them every way to connect a source or download a package. The sheet that used to
 * hold the store now holds Folio's own Settings, so the app icon and Android's settings gear land there.
 */
internal enum class MarketTab(@androidx.annotation.StringRes val label: Int) {
    SETTINGS(R.string.settings),
}

@Composable
internal fun MarketScreen(
    session: MarketSession,
    installedTweaks: Set<String>,
    onClose: () -> Unit,
    /** Folio's own Settings. Without it, a way back to them is all this screen offers. */
    settingsContent: (@Composable () -> Unit)? = null,
) {
    // A link or a package file that arrived before the store went away asks for nothing now.
    LaunchedEffect(Unit) {
        MarketLink.pending = null
        MarketImport.pending = null
    }
    if (settingsContent != null) {
        settingsContent()
    } else {
        Column {
            val context = androidx.compose.ui.platform.LocalContext.current
            SheetGroup(Modifier.padding(bottom = FolioSpace.LARGE.dp)) {
                IosActionRow(stringResource(R.string.open_folio_settings)) {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_APPLICATION_PREFERENCES)
                                .setPackage(context.packageName)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            }
        }
    }
}

/** What Folio can do today, for the "Needs a newer Folio" check on packages already on the phone. */
internal val MARKET_CAPABILITIES: Set<Capability> = MarketHost(NoLauncher).capabilities

private object NoLauncher : MarketLauncher {
    override val state = LauncherState()
    override fun installTweak(feature: TweakFeature) = Unit
    override fun removeTweak(feature: TweakFeature) = Unit
    override fun setFeatureScope(id: String, screen: FolioScreen, value: ScopeValue) = Unit
    override fun applyTheme(theme: FolioTheme) = Unit
}

/**
 * What opens when something asks for "Folio's settings" by name: Android's gear (APPLICATION_PREFERENCES),
 * which the Home app settings, the Accessibility page and a tile's long press all use. It lands on Settings,
 * which is all the old Market sheet holds now.
 */
internal fun linkForSettingsRequest(action: String?, marketEnabled: Boolean): MarketLink? =
    MarketLink.Settings.takeIf { action == android.content.Intent.ACTION_APPLICATION_PREFERENCES }

/**
 * Which sheet the Folio app icon opens: Settings. There is no store for it to open any more.
 */
internal fun sheetForAppIcon(linkedPage: CustomizationPage?, currentPage: CustomizationPage, marketEnabled: Boolean): String =
    "settings"

/**
 * A `folio://` link someone shared. Package and source links opened the store; with the store gone they open
 * nothing, and [parse] refuses them rather than guessing. [Settings] is set in code only, by the gear above.
 */
internal sealed interface MarketLink {
    data class Package(val id: String) : MarketLink
    data class Source(val url: String) : MarketLink
    data object Updates : MarketLink
    /** Android's own gear for Folio's settings (Home app settings, a tile's long press). */
    data object Settings : MarketLink

    companion object {
        /** Nothing a link can say opens anything now. */
        fun parse(uri: String?): MarketLink? = null

        /** Where Settings is asked to go before it opens, set by the activity that received the request. */
        var pending: MarketLink? by mutableStateOf(null)
    }
}

/** Whether a package belongs in Browse for [query]: every word typed appears in its name, id, author or section, ignoring case. A blank query matches all. */
internal fun marketMatches(name: String, id: String, author: String?, section: String?, query: String): Boolean {
    val words = query.trim().lowercase().split(" ").filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val haystack = listOfNotNull(name, id, author, section).joinToString(" ").lowercase()
    return words.all { it in haystack }
}
