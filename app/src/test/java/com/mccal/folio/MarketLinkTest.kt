package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Shared links: with the store gone (27.b.8.13.6), package and source links open nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MarketLinkTest {
    @Test fun `package, source and update links open nothing`() {
        for (link in listOf(
            "folio://package/com.mccal.folio.cabinet",
            "folio://package/dev.maya.sunset-icons?from=chat#top",
            "folio://source/https%3A%2F%2Ffolio.mccal.dev%2Fsource%2F",
            "folio://market/updates",
            null, "", "   ", "folio://", "folio://package/", "folio://nonsense/thing",
            "https://folio.mccal.dev/source/", "javascript:alert(1)",
        )) {
            assertNull(link, MarketLink.parse(link))
        }
    }

    @Test fun `a supporter code isn't a store link`() {
        assertNull(MarketLink.parse("folio://early/" + "X".repeat(40)))
        assertNull(MarketLink.parse("folio://redeem?c=" + "X".repeat(40)))
    }

    @Test fun `Android's settings gear opens Settings, and nothing a link says reaches it`() {
        val gear = android.content.Intent.ACTION_APPLICATION_PREFERENCES
        assertEquals(MarketLink.Settings, linkForSettingsRequest(gear, marketEnabled = true))
        assertEquals(MarketLink.Settings, linkForSettingsRequest(gear, marketEnabled = false))
        assertNull(linkForSettingsRequest(android.content.Intent.ACTION_MAIN, marketEnabled = true))
        assertNull(linkForSettingsRequest(null, marketEnabled = true))
        assertNull(MarketLink.parse("folio://market/settings"))
    }
}
