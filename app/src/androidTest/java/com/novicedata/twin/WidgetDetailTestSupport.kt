package com.novicedata.twin

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick

internal fun widgetAppTag(info: android.appwidget.AppWidgetProviderInfo): String {
    val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
    val serial = context.getSystemService(android.os.UserManager::class.java).getSerialNumberForUser(info.profile)
    return "today-app-${info.provider.packageName}|$serial"
}

/** Open the Home placement map if available, then enter manual placement. */
fun ComposeTestRule.continueToPlacement() {
    waitForIdle()
    onNodeWithTag("widget-detail-add", useUnmergedTree = true).performClick()
    waitForIdle()
    val place = onAllNodesWithTag("widget-detail-place", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    if (place) onNodeWithTag("widget-detail-place", useUnmergedTree = true).performClick()
}
