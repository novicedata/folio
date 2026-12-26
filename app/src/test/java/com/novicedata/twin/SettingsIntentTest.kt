package com.novicedata.twin

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsIntentTest {
    @Test fun `the Android settings gear always opens Twin Settings`() {
        val gear = Intent(Intent.ACTION_APPLICATION_PREFERENCES)
        assertTrue(opensSettings(gear, defaultHome = true))
        assertTrue(opensSettings(gear, defaultHome = false))
    }

    @Test fun `each app icon opens Settings once Twin is Home and previews Home until then`() {
        for (icon in AppIconChoice.entries) {
            val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(TWIN_CLASSES, "$TWIN_CLASSES.${icon.alias}")
            assertTrue(icon.alias, opensSettings(launch, defaultHome = true))
            assertFalse(icon.alias, opensSettings(launch, defaultHome = false))
        }
    }

    @Test fun `a Home press stays on Home`() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .setClassName(TWIN_CLASSES, "$TWIN_CLASSES.MainActivity")
        assertFalse(opensSettings(home, defaultHome = true))
    }

    @Test fun `a link sent to Home is not a settings request`() {
        val link = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("twin://example"))
            .setClassName(TWIN_CLASSES, "$TWIN_CLASSES.MainActivity")
        assertFalse(opensSettings(link, defaultHome = true))
        assertFalse(opensSettings(link, defaultHome = false))
    }
}
