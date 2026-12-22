package com.mccal.folio

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What is left of the Market (27.b.8.13.6): Settings, and only Settings. The Sources, Packages and Installed
 * tabs are gone, so there is no tab bar and no way to connect a source or download a package.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MarketScreenRenderTest {
    @get:Rule val compose = createComposeRule()

    private class NoopLauncher : MarketLauncher {
        override var state = LauncherState()
        override fun installTweak(feature: TweakFeature) = Unit
        override fun removeTweak(feature: TweakFeature) = Unit
        override fun setFeatureScope(id: String, screen: FolioScreen, value: ScopeValue) = Unit
        override fun applyTheme(theme: FolioTheme) = Unit
    }

    private fun session(): MarketSession {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        return MarketSession(context, NoopLauncher(), kotlinx.coroutines.Dispatchers.Unconfined)
    }

    @Test fun `the old Market sheet shows Folio's own settings, with no tabs`() {
        compose.setContent {
            MarketScreen(session(), emptySet(), onClose = {}, settingsContent = { androidx.compose.material3.Text("Folio settings live here") })
        }
        compose.onNodeWithText("Folio settings live here").assertIsDisplayed()
        for (tab in listOf("sources", "packages", "installed", "settings")) {
            compose.onNodeWithTag("market-tab-$tab").assertDoesNotExist()
        }
    }

    @Test fun `without settings of its own it only offers a way back to Folio's settings`() {
        compose.setContent { MarketScreen(session(), emptySet(), onClose = {}) }
        compose.onNodeWithText("Open Folio Settings").assertIsDisplayed()
    }

    @Test fun `the app icon opens Settings, whatever it asked for`() {
        assertEquals("settings", sheetForAppIcon(null, CustomizationPage.OVERVIEW, marketEnabled = true))
        assertEquals("settings", sheetForAppIcon(null, CustomizationPage.OVERVIEW, marketEnabled = false))
        assertEquals("settings", sheetForAppIcon(CustomizationPage.PERMISSIONS, CustomizationPage.OVERVIEW, marketEnabled = true))
        assertEquals("settings", sheetForAppIcon(null, CustomizationPage.SOFTWARE_UPDATE, marketEnabled = true))
    }
}
