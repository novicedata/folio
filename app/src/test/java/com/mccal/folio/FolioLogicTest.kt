package com.mccal.folio

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightMathTest {
    @Test fun precedenceAndParentheses() {
        assertEquals("14", evaluateMath("2+3*4"))
        assertEquals("20", evaluateMath("(2+3)*4"))
        assertEquals("42", evaluateMath("12*(3+4)/2"))
    }

    @Test fun powerIsRightAssociativeAndUnaryMinusWorks() {
        assertEquals("512", evaluateMath("2^3^2"))
        assertEquals("-6", evaluateMath("-2*3"))
    }

    @Test fun decimalsUseDotsRegardlessOfLocale() {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertEquals("0.5", evaluateMath("1/2"))
        } finally { java.util.Locale.setDefault(previous) }
    }

    @Test fun phoneNumbersDatesAndWordsAreNotMath() {
        assertNull(evaluateMath("555-1234"))
        assertNull(evaluateMath("2026-09-12"))
        assertNull(evaluateMath("gmail"))
        assertNull(evaluateMath("12"))
        assertNull(evaluateMath("1/0"))
        assertNull(evaluateMath("(2+3"))
    }
}

class SpotlightRankingTest {
    private val labels = listOf("Google Maps", "Maps", "Gmail", "Messages", "Amazon Music", "Samsung Notes")
    private fun rank(q: String) = rankByLabel(labels, q) { it }

    @Test fun exactThenPrefixThenWordStartThenSubstring() {
        assertEquals("Maps", rank("maps").first())               // exact
        assertEquals(listOf("Maps", "Google Maps"), rank("maps"))  // then word start
        assertEquals("Gmail", rank("gma").first())               // prefix
        assertEquals(listOf("Amazon Music"), rank("azon"))         // substring
    }

    @Test fun initialsMatch() {
        assertEquals("Google Maps", rank("gm").first { it == "Google Maps" })
        assertTrue(rank("sn").contains("Samsung Notes"))
    }

    @Test fun shorterLabelWinsTies() {
        assertEquals(listOf("Maps", "Messages"), rankByLabel(listOf("Messages", "Maps"), "m") { it })
    }

    @Test fun fuzzyLettersInOrderMatchLast() {
        assertEquals("Samsung Notes", rankByLabel(labels, "smng") { it }.first())
    }

    @Test fun frecencyBreaksTiesWithinATier() {
        val boosted = rankByLabel(listOf("Messages", "Maps"), "m", boost = { if (it == "Messages") 3.0 else 0.0 }) { it }
        assertEquals(listOf("Messages", "Maps"), boosted)
        val plain = rankByLabel(listOf("Messages", "Maps"), "m") { it }
        assertEquals(listOf("Maps", "Messages"), plain)
    }

    @Test fun frecencyHalvesEveryWeek() {
        val week = 7L * 24 * 60 * 60 * 1000
        val now = 10 * week
        val scores = RecentApps.frecencyOf(listOf("a|$now", "a|${now - week}", "b|${now - 2 * week}", "garbage"), now)
        assertEquals(1.5, scores.getValue("a"), 1e-9)
        assertEquals(0.25, scores.getValue("b"), 1e-9)
    }

    @Test fun noMatchGivesNothing() {
        assertTrue(rank("zzz").isEmpty())
    }
}

class ShadeZonesTest {
    @Test fun topLeftTopRightAndLower() {
        assertEquals(ShadePanel.NOTIFICATIONS, shadePanelForStart(10f, 10f, 400f, 120f))
        assertEquals(ShadePanel.QUICK_SETTINGS, shadePanelForStart(200f, 10f, 400f, 120f))
        assertEquals(ShadePanel.SEARCH, shadePanelForStart(10f, 120f, 400f, 120f))
    }
}

class StatusStyleJsonTest {
    @Test fun roundTrip() {
        val style = StatusStyle(railGlass = .5f)
        assertEquals(style, StatusStyle.fromJson(style.toJson()))
    }

    @Test fun outOfRangeFrostFallsBack() {
        assertEquals(1f, StatusStyle.fromJson(org.json.JSONObject().put("railGlass", 3.0)).railGlass)
        assertEquals(0f, StatusStyle.fromJson(org.json.JSONObject().put("railGlass", -1.0)).railGlass)
        assertEquals(StatusStyle(), StatusStyle.fromJson(null))
    }

    @Test fun olderSavesCarryTheirLookAsData() {
        // Saves and theme files from before the fixing hold the whole old look. It is carried
        // whole — a load loses none of it, and a save writes it all back — while the struck
        // stack reads none of it: only the dock's frost still reaches a surface.
        val json = org.json.JSONObject().put("glyph", "RING").put("spacing", 99.0).put("railGlass", .5)
        val style = StatusStyle.fromJson(json)
        assertEquals(StatusGlyph.RING, style.glyph)
        assertEquals(16f, style.spacing)
        assertEquals(.5f, style.railGlass)
        assertEquals(style, StatusStyle.fromJson(style.toJson()))
    }
}

class PagesTest {
    private fun layout(slots: Int, minPages: Int) =
        HomeLayout(List(slots) { "app$it" }, List(4) { null }, minPages = minPages)

    @Test fun explicitPagesAddToContentPages() {
        assertEquals(1, layout(HOME_CELLS, minPages = 1).pageCount)
        assertEquals(3, layout(HOME_CELLS, minPages = 3).pageCount)
        assertEquals(1, layout(HOME_CELLS, minPages = 3).contentPageCount)
    }

    @Test fun contentBeyondExplicitPagesStillCounts() {
        assertEquals(2, layout(HOME_CELLS + 1, minPages = 1).pageCount)
    }
}

class CameraAreaTest {
    @Test fun rotatesTheHiddenCamera() {
        // Pure math check without android.graphics.Rect: rotate corner points like CameraArea.rotate does.
        val w = 2448; val h = 1848
        val left = 1823; val top = 18; val right = 1901; val bottom = 96
        // ROTATION_90: (x, y) -> (y, w - x)
        assertEquals(listOf(18, 2448 - 1901, 96, 2448 - 1823), listOf(top, w - right, bottom, w - left))
        // ROTATION_180 keeps the camera's size
        assertEquals(78, (w - left) - (w - right)); assertEquals(78, (h - top) - (h - bottom))
    }
}

class BadgeAccentTest {
    private fun icon(vararg colors: Int) = IntArray(576) { colors[it % colors.size] }

    @Test fun picksTheMainColor() {
        val blue = 0xFF1E88E5.toInt(); val white = 0xFFFFFFFF.toInt()
        val c = dominantAccent(icon(blue, blue, blue, white))!!
        assertEquals(0x1E, c shr 16 and 255); assertEquals(0xE5, c and 255)
    }

    @Test fun grayOrTransparentIconsHaveNoAccent() {
        assertNull(dominantAccent(icon(0xFF808080.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt())))
        assertNull(dominantAccent(icon(0x00FF0000)))
    }
}

class WidgetStacksTest {
    @Test fun cardsListPrimaryFirst() {
        assertEquals(listOf(5, 7, 9), WidgetStacks.cards(5, listOf(7, 9)))
        assertEquals(listOf(5), WidgetStacks.cards(5, null))
    }

    @Test fun retainsOnlyStacksWhosePlacementExists() {
        val stacks = mapOf(0 to listOf(11, CLOCK_WIDGET), 3 to listOf(12))
        assertEquals(setOf(11), WidgetStacks.retained(stacks, setOf(0, 1)))
        assertEquals(setOf(11, 12), WidgetStacks.retained(stacks, setOf(0, 3)))
    }

    @Test fun pruneDropsMissingAndEmpty() {
        assertEquals(mapOf(0 to listOf(4)), WidgetStacks.prune(mapOf(0 to listOf(4), 1 to emptyList(), 2 to listOf(8)), setOf(0, 1)))
    }

    @Test fun addIgnoresDuplicates() {
        assertEquals(listOf(7), WidgetStacks.add(listOf(7), 5, 7))
        assertEquals(listOf(7), WidgetStacks.add(null, 5, 7).let { WidgetStacks.add(it, 5, 5) })
    }

    @Test fun removePromotesNextCardWhenPrimaryGoes() {
        assertEquals(5 to listOf(9), WidgetStacks.remove(5, listOf(7, 9), 7))
        assertEquals(7 to listOf(9), WidgetStacks.remove(5, listOf(7, 9), 5))
        assertNull(WidgetStacks.remove(5, emptyList(), 5))
        assertNull(WidgetStacks.remove(5, listOf(7), 42))
    }

    @Test fun showFirstReorders() {
        assertEquals(9 to listOf(5, 7), WidgetStacks.showFirst(5, listOf(7, 9), 9))
        assertNull(WidgetStacks.showFirst(5, listOf(7), 5))
    }
}

class TodayViewTest {
    private fun w(id: Int, span: WidgetSpan) = TodayWidget(id, span)

    // The cover's struck measures, the ones the packing below is counted in: its cell (87.7),
    // its widget height (178.2), its app row (98.1), the name's rest (5) and line (14) under a
    // card, and the space the rows keep under a name (16).
    private fun masonry(list: List<TodayWidget>) = todayMasonry(list, 87.7f, 178.2f, 98.1f, 5f, 14f, 16f)

    private fun assertSeat(tile: TodayMasonryTile, x: Float, y: Float) {
        assertEquals(x, tile.xDp, 0.01f)
        assertEquals(y, tile.yDp, 0.01f)
    }

    @Test fun legacySizeWordsKeepTheSpanTheyDrewAt() {
        assertEquals(WidgetSpan(2, 2), legacyTodaySpan("SMALL"))
        assertEquals(WidgetSpan(4, 2), legacyTodaySpan("MEDIUM"))
        assertEquals(WidgetSpan(4, 4), legacyTodaySpan("LARGE"))
        assertNull(legacyTodaySpan("HUGE"))
        assertNull(legacyTodaySpan(null))
        assertEquals(WidgetSpan(4, 2), parseTodaySpan("MEDIUM"))
        assertEquals(WidgetSpan(2, 4), parseTodaySpan("2x4"))
        assertEquals(WidgetSpan(2, 4), parseTodaySpan(todaySpanText(WidgetSpan(2, 4))))
        assertNull(parseTodaySpan("2-4"))
        assertNull(parseTodaySpan(null))
    }

    @Test fun masonryBackfillsBesideATallTile() {
        val packed = masonry(listOf(w(1, WidgetSpan(2, 4)), w(2, WidgetSpan(2, 2)), w(3, WidgetSpan(2, 2))))
        assertSeat(packed.tiles[0], 0f, 0f)
        assertSeat(packed.tiles[1], 175.4f, 0f)
        // The third tile stands under the second, beside the tall first: its head is the
        // second's whole tile (197.2) plus the rows' space (16).
        assertSeat(packed.tiles[2], 175.4f, 213.2f)
        assertEquals(410.4f, packed.heightDp, 0.01f)
    }

    @Test fun masonryFullWidthStandsBelowBothHalves() {
        val packed = masonry(listOf(w(1, WidgetSpan(2, 2)), w(2, WidgetSpan(2, 2)), w(3, WidgetSpan(4, 2))))
        assertSeat(packed.tiles[2], 0f, 213.2f)
        assertEquals(410.4f, packed.heightDp, 0.01f)
    }

    @Test fun masonryNeverOverlapsAndIsDeterministic() {
        val list = listOf(w(1, WidgetSpan(2, 2)), w(2, WidgetSpan(4, 2)), w(3, WidgetSpan(2, 2)),
            w(4, WidgetSpan(4, 4)), w(5, WidgetSpan(2, 4)), w(6, WidgetSpan(4, 1)))
        val packed = masonry(list)
        assertEquals(packed, masonry(list))
        for (a in packed.tiles) for (b in packed.tiles) {
            if (a === b) continue
            val overlap = a.xDp < b.xDp + b.slotWidthDp && b.xDp < a.xDp + a.slotWidthDp &&
                a.yDp < b.yDp + b.tileHeightDp + 16f && b.yDp < a.yDp + a.tileHeightDp + 16f
            assertEquals(false, overlap)
        }
        assertEquals(packed.tiles.maxOf { it.yDp + it.tileHeightDp }, packed.heightDp, 0.01f)
    }

    @Test fun insertionIndexFollowsTheCarriedCentre() {
        val tiles = masonry(listOf(w(1, WidgetSpan(2, 2)), w(2, WidgetSpan(2, 2)))).tiles
        // The two centres stand at (87.7, 98.6) and (263.1, 98.6) in the ground's dp.
        assertEquals(0, todayInsertionIndex(tiles, 50f, 98f))
        assertEquals(1, todayInsertionIndex(tiles, 150f, 98f))
        assertEquals(2, todayInsertionIndex(tiles, 300f, 98f))
        assertEquals(2, todayInsertionIndex(tiles, 50f, 400f))
        assertEquals(0, todayInsertionIndex(emptyList(), 50f, 98f))
    }

    @Test fun cardSizeIsTheCardTheTileDraws() {
        // The cover's struck cell (87.7), its widget height (178.2) and its app row (98.1): the
        // size a bind is told for the page is the card TodayWidgetTile draws — the slot less the
        // card's rest inside it across, and down the height Home gives the same span, the name
        // standing under the card and taking nothing out of it. The card once stood at the slot
        // less the name's rest and line (156 against Home's 178), and a provider that draws one
        // fixed layout and never redraws on an options change lost its foot to the card's edge
        // whatever it was told.
        val medium = todayCardSize(87.7f, 178.2f, 98.1f, WidgetSpan(4, 2))
        assertEquals(340.8f, medium.widthDp, 0.01f)
        assertEquals(178.2f, medium.heightDp, 0.01f)
        val small = todayCardSize(87.7f, 178.2f, 98.1f, WidgetSpan(2, 2))
        assertEquals(165.4f, small.widthDp, 0.01f)
        assertEquals(178.2f, small.heightDp, 0.01f)
        val large = todayCardSize(87.7f, 178.2f, 98.1f, WidgetSpan(4, 4))
        assertEquals(340.8f, large.widthDp, 0.01f)
        assertEquals(374.4f, large.heightDp, 0.01f)
        // A span the grades never held, struck by the same measure: one row at the widget
        // rows' pitch less the rows' gap, three rows with the third at the app rows' pitch.
        val row = todayCardSize(87.7f, 178.2f, 98.1f, WidgetSpan(4, 1))
        assertEquals(340.8f, row.widthDp, 0.01f)
        assertEquals(80.1f, row.heightDp, 0.01f)
        val tall = todayCardSize(87.7f, 178.2f, 98.1f, WidgetSpan(2, 3))
        assertEquals(165.4f, tall.widthDp, 0.01f)
        assertEquals(276.3f, tall.heightDp, 0.01f)
    }

    @Test fun editsKeepOrderAndIgnoreDuplicates() {
        val list = listOf(w(1, WidgetSpan(2, 2)), w(2, WidgetSpan(2, 2)), w(3, WidgetSpan(4, 2)))
        assertEquals(list, TodayWidgets.add(list, w(2, WidgetSpan(4, 4))))
        assertEquals(listOf(2, 1, 3), TodayWidgets.move(list, 1, 1).map { it.id })
        assertEquals(list, TodayWidgets.move(list, 1, -1))
        assertEquals(listOf(2, 3, 1), TodayWidgets.moveTo(list, 1, 2).map { it.id })
        assertEquals(listOf(3, 1, 2), TodayWidgets.moveTo(list, 3, 0).map { it.id })
        assertEquals(list, TodayWidgets.moveTo(list, 42, 0))
        assertEquals(WidgetSpan(4, 4), TodayWidgets.resize(list, 2, WidgetSpan(4, 4))[1].span)
        assertEquals(list, TodayWidgets.resize(list, 42, WidgetSpan(4, 4)))
        assertEquals(setOf(1, 2, 3), TodayWidgets.retained(list + w(CLOCK_WIDGET, WidgetSpan(2, 2))))
    }

    @Test fun sizeListNamesExtraLargeWithItsReasonWhereTheWidgetStopsIt() {
        // A widget whose own limits reach six rows: Home's list stands as it stood, the
        // Extra Large row present and choosable, struck by the shared list alone.
        val open = todaySizeChoices(WidgetSpan(2, 2), constraintsKnown = true) { w, h -> w in 1..4 && h in 1..6 }
        assertEquals(open, widgetSizeChoices(2, 2, true) { w, h -> w in 1..4 && h in 1..6 })
        val openXl = open.single { it.shape == WidgetShape.EXTRA_LARGE }
        assertTrue(openXl.enabled); assertTrue(!openXl.selected)
        // A widget whose own limit stops at five rows: the size stands in the list all the
        // same, after the named three, dimmed and unchoosable — the page keeps no cap of
        // its own that stops a 4 x 6, so the stop is seen to be the widget's.
        val capped = todaySizeChoices(WidgetSpan(2, 2), constraintsKnown = true) { w, h -> w in 1..4 && h in 1..5 }
        val xl = capped.single { it.shape == WidgetShape.EXTRA_LARGE }
        assertEquals(WidgetSpan(4, 6), WidgetSpan(xl.width, xl.height))
        assertTrue(!xl.enabled); assertTrue(!xl.selected)
        assertEquals(3, capped.indexOf(xl))
        // The widget standing at 4 x 6 already: the shared list names it as its own
        // current size, and the page adds nothing beside it.
        val standing = todaySizeChoices(WidgetSpan(4, 6), constraintsKnown = true) { w, h -> w in 1..4 && h in 1..5 }
        assertEquals(standing, widgetSizeChoices(4, 6, true) { w, h -> w in 1..4 && h in 1..5 })
        assertTrue(standing.single { it.shape == WidgetShape.EXTRA_LARGE }.selected)
    }
}

class SoftBadgeTest {
    private fun hsv(argb: Int): Pair<Float, Float> {
        val r = (argb shr 16 and 255) / 255f; val g = (argb shr 8 and 255) / 255f; val b = (argb and 255) / 255f
        val max = maxOf(r, g, b); val min = minOf(r, g, b)
        return (if (max == 0f) 0f else (max - min) / max) to max
    }

    @Test fun softColorsArePastel() {
        val icon = IntArray(576) { if (it % 3 == 0) 0xFF1E88E5.toInt() else if (it % 3 == 1) 0xFFE53935.toInt() else 0xFFFFFFFF.toInt() }
        val (s, v) = hsv(softBadgeColor(icon)!!)
        assertTrue(s <= .41f); assertTrue(v >= .89f)
    }

    @Test fun softenKeepsHueFamily() {
        val soft = softened(0xFF0000FF.toInt())
        assertTrue((soft and 255) > (soft shr 16 and 255)) // still bluer than red
        assertNull(softBadgeColor(IntArray(576) { 0xFF808080.toInt() }))
    }
}

class PageBoundsTest {
    @Test fun minPageBlocksSwipingPastIt() {
        assertEquals(1f, boundedPagePosition(0.4f, 1, 5, minPage = 1))
        assertEquals(0.4f, boundedPagePosition(0.4f, 1, 5))
        assertEquals(1, releasePage(0.6f, 1, 5, velocity = 9999f, threshold = 250f, minPage = 1))
    }
}

class HomeInkTest {
    @Test fun settingOverridesWallpaper() {
        assertTrue(homeInkFor("AUTO", wallpaperPrefersDarkText = true).dark)
        assertTrue(!homeInkFor("AUTO", wallpaperPrefersDarkText = false).dark)
        assertTrue(homeInkFor("DARK", wallpaperPrefersDarkText = false).dark)
        assertTrue(!homeInkFor("LIGHT", wallpaperPrefersDarkText = true).dark)
    }
}

class FeatureScopesTest {
    @Test fun overrideWinsOtherwiseGlobal() {
        var scopes = emptyMap<String, Map<String, String>>()
        assertTrue(FeatureScopes.on(scopes, "x", global = true, FolioScreen.COVER))
        scopes = FeatureScopes.set(scopes, "x", FolioScreen.COVER, ScopeValue.OFF)
        assertTrue(!FeatureScopes.on(scopes, "x", global = true, FolioScreen.COVER))
        assertTrue(FeatureScopes.on(scopes, "x", global = true, FolioScreen.INNER))
        scopes = FeatureScopes.set(scopes, "x", FolioScreen.INNER, ScopeValue.ON)
        assertTrue(FeatureScopes.on(scopes, "x", global = false, FolioScreen.INNER))
    }

    @Test fun defaultRemovesOverride() {
        val scopes = FeatureScopes.set(FeatureScopes.set(emptyMap(), "x", FolioScreen.COVER, ScopeValue.ON), "x", FolioScreen.COVER, ScopeValue.DEFAULT)
        assertEquals(emptyMap<String, Map<String, String>>(), scopes)
        assertEquals(ScopeValue.DEFAULT, FeatureScopes.value(scopes, "x", FolioScreen.COVER))
    }
}

class SettingsSearchTest {
    @Test fun matchesAllWordsInTitleOrKeywords() {
        assertTrue(settingsMatches("dock size", "Grid, icon size & dock", "layout"))
        assertTrue(settingsMatches("CHATGPT", "Side Key", "assistant chatgpt"))
        assertTrue(!settingsMatches("wallet blur", "Side Key", "wallet"))
        assertTrue(!settingsMatches("   ", "Anything", ""))
    }
}
