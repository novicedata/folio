package com.novicedata.twin

import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The widget picker shows one row per app while browsing, and one app at a time from the row of app icons.
 *
 * On the Fold8 805 widgets are installed and 430 come from one pack; grouped by app and uncapped, that pack was the
 * wall in front of Calendar and Clock (update-map, "Widget picker, cleaner").
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp")
class WidgetPickerAppRowTest {
    @get:Rule val compose = createComposeRule()

    private val personal = AppProfile(0, "Personal", isPersonal = true, isWork = false, quiet = false, unlocked = true, available = true)

    private fun entry(pkg: String, app: String, name: String) = WidgetCatalogEntry(
        AppWidgetProviderInfo().apply {
            provider = ComponentName(pkg, "$pkg.$name")
            // Hidden from the public SDK, and what the preview reads first; a real provider always has it.
            AppWidgetProviderInfo::class.java.getField("providerInfo").set(this, android.content.pm.ActivityInfo().apply {
                packageName = pkg; this.name = "$pkg.$name"
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg }
            })
        }, name, app, "", 0, "Personal")

    // "Pack" has ten widgets, "Clock" two: at 400 dp wide the grid has two columns.
    private val entries = (1..10).map { entry("com.pack", "Pack", "W$it") } + listOf(entry("com.clock", "Clock", "Alarm"), entry("com.clock", "Clock", "World"))

    @Test fun `one app row opens all the providers in a pack`() {
        compose.setContent {
            VisualWidgetPicker(entries, listOf(personal), personal, {}, {}, hiddenForDrag = false,
                footprint = { WidgetSpan(2, 2) }, onBack = {}, onTap = {})
        }
        compose.onNodeWithTag("today-app-com.pack|0").performClick()
        compose.onNodeWithTag("today-variants").assertIsDisplayed()
        compose.onAllNodesWithText("W1")[0].assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h900dp")
class WidgetPickerWideTest {
    @get:Rule val compose = createComposeRule()

    private val personal = AppProfile(0, "Personal", isPersonal = true, isWork = false, quiet = false, unlocked = true, available = true)

    private fun entry(pkg: String, app: String, name: String) = WidgetCatalogEntry(
        AppWidgetProviderInfo().apply {
            provider = ComponentName(pkg, "$pkg.$name")
            AppWidgetProviderInfo::class.java.getField("providerInfo").set(this, android.content.pm.ActivityInfo().apply {
                packageName = pkg; this.name = "$pkg.$name"
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg }
            })
        }, name, app, "", 0, "Personal")

    private val entries = listOf(entry("com.clock", "Clock", "Alarm"), entry("com.clock", "Clock", "World"), entry("com.mail", "Mail", "Inbox"))

    @Test fun `wide windows use the same gallery and variant pages`() {
        compose.setContent {
            VisualWidgetPicker(entries, listOf(personal), personal, {}, {}, hiddenForDrag = false,
                footprint = { WidgetSpan(2, 2) }, onBack = {}, onTap = {})
        }
        compose.onNodeWithTag("widget-catalog-search").assertIsDisplayed()
        compose.onNodeWithTag("today-app-com.mail|0").performClick()
        compose.onAllNodesWithText("Inbox")[0].assertIsDisplayed()
    }
}
