package com.novicedata.twin

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-rKR-w480dp-h840dp")
class LibrarySearchTest {
    @get:Rule val compose = createComposeRule()
    private fun setLibraryContent(keyboardDp: Int = 0, page: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            val layer = remember { LibrarySearchLayer() }
            androidx.compose.runtime.CompositionLocalProvider(LocalLibrarySearch provides layer) {
                androidx.compose.foundation.layout.Box {
                    page()
                    androidx.compose.foundation.layout.Box(Modifier.padding(bottom = keyboardDp.dp)) {
                        layer.Render()
                    }
                }
            }
        }
    }

    private fun entries() = listOf("Zoo", "건강", "Apple", "계산기", "1Password").map {
        AppEntry(it, it, Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888))
    }

    private fun gridApps(): List<AppEntry> {
        val icon = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        return listOf("com.android.settings", "com.google.android.dialer", "com.sec.android.app.music",
            "com.sec.android.app.camera", "com.google.android.gm", "com.google.android.apps.books",
            "unknown").map { AppEntry("$it/.Main", it, icon) }
    }

    @Test fun hideOnlyLoadedEmptyCategoriesAndCountEntriesOncePerPackage() {
        val apps = gridApps()
        val unknown = apps.last()
        val subset = listOf(apps[1], unknown, unknown.copy(id = "profile2"), apps[3])
        var reads = 0
        val data = loadLibraryAppData(subset, { reads++; null }, { 0L })
        fun order(snapshot: LibraryAppData?) = buildLibraryBoxes(subset, snapshot,
            java.text.Collator.getInstance(), emptyMap()).map { it.category }
        assertEquals(LibraryCategory.entries, order(null))
        assertEquals(listOf(LibraryCategory.SUGGESTIONS, LibraryCategory.RECENT,
            LibraryCategory.SOCIAL, LibraryCategory.CREATIVITY, LibraryCategory.OTHER), order(data))
        assertEquals(2, data.distribution.failedOther)
        assertEquals(3, reads)
        assertEquals(listOf(LibraryCategory.SUGGESTIONS, LibraryCategory.RECENT),
            loadLibraryAppData(emptyList(), { null }, { 0L }).visibleCategories)
    }

    @Test fun fallbackReducesOtherAndPreservesEarlierDecisions() {
        val icon = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val packages = (1..20).map { "unknown$it" } + (1..3).map { "map$it" } +
            listOf("com.kakao.talk", "com.kakao.story", "com.nhn.android.band", "com.instagram.android",
                "viva.republica.toss", "com.kakaobank.channel", "com.kakaopay.app", "com.kbstar.kbbank",
                "com.shinhan.sbanking", "com.google.android.youtube", "com.android.settings")
        val apps = packages.map { AppEntry("$it/.Main", it, icon) }
        val data = loadLibraryAppData(apps, { pkg ->
            when {
                pkg.startsWith("map") -> ApplicationInfo.CATEGORY_MAPS
                pkg == "com.google.android.youtube" -> ApplicationInfo.CATEGORY_VIDEO
                pkg == "com.android.settings" -> ApplicationInfo.CATEGORY_SOCIAL
                else -> ApplicationInfo.CATEGORY_UNDEFINED
            }
        }, { 0L })
        val distribution = data.distribution
        assertEquals(29, distribution.undefinedOther)
        assertEquals(3, distribution.unsupportedOther)
        assertEquals(32, distribution.beforeFallback.values.maxOrNull())
        assertEquals(20, distribution.counts.values.maxOrNull())
        assertEquals(20, distribution.counts[LibraryCategory.OTHER])
        assertEquals(4, distribution.counts[LibraryCategory.UTILITIES])
        assertEquals(4, distribution.counts[LibraryCategory.SOCIAL])
        assertEquals(5, distribution.counts[LibraryCategory.PRODUCTIVITY_FINANCE])
        assertEquals(LibraryCategory.CREATIVITY, data.categories["com.google.android.youtube"])
        assertEquals(apps.size, distribution.counts.values.sum())
    }

    @Test fun duoCategoryOrderAndLastRow() {
        setLibraryContent {
            LibraryPage(LayoutScreen.COVER, 195.dp, 420.dp, 5.dp, null, remember { gridApps() }, {}, true)
        }
        val titles = listOf("제안", "최근 추가된 항목", "유틸리티", "소셜 미디어",
            "엔터테인먼트", "창의력", "생산성 및 금융", "정보 및 도서", "기타")
        val bounds = titles.map { compose.onNodeWithText(it).getUnclippedBoundsInRoot() }
        bounds.chunked(2).forEach { row ->
            assertEquals(bounds.first().left, row.first().left)
            if (row.size == 2) {
                assertEquals(row.first().top, row.last().top)
                assertTrue(row.first().left < row.last().left)
            }
        }
        assertTrue(bounds.chunked(2).zipWithNext().all { (a, b) -> a.first().top < b.first().top })
        compose.onNodeWithText("기타").performScrollTo().assertIsDisplayed()
    }

    @Test fun suggestionsRecentAndFourFullSizeIcons() {
        val icon = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val apps = (1..9).map { AppEntry("photo$it/.Main", "Photo $it", icon) }
        val calc = AppEntry("com.sec.android.app.popupcalculator/.Main", "Calculator", icon)
        fun boxes(count: Int): Map<LibraryCategory, LibraryBoxData> {
            val subset = apps.take(count) + calc
            val data = loadLibraryAppData(subset, { ApplicationInfo.CATEGORY_IMAGE },
                { if (it == calc.packageName) 42L else 0L })
            return buildLibraryBoxes(subset, data, java.text.Collator.getInstance(),
                mapOf(apps[2].id to 2.0)).associateBy { it.category }
        }
        val four = boxes(4)
        assertEquals(apps[2], four.getValue(LibraryCategory.SUGGESTIONS).singles.first())
        assertEquals(calc, four.getValue(LibraryCategory.RECENT).singles.first())
        assertEquals(listOf(calc), four.getValue(LibraryCategory.UTILITIES).singles)
        assertEquals(apps.take(4), four.getValue(LibraryCategory.CREATIVITY).singles)
        val five = boxes(5).getValue(LibraryCategory.CREATIVITY)
        assertEquals(apps.take(3), five.singles)
        assertEquals(apps.slice(3..4), five.cluster)
        val nine = boxes(9).getValue(LibraryCategory.CREATIVITY)
        assertEquals(apps.slice(3..6), nine.cluster)
        assertEquals(apps, nine.apps)
    }

    @Test fun openScrolledCategoryLaunchBeyondPreviewAndRestorePosition() {
        val icon = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val apps = (1..9).map { AppEntry("other$it/.Main", "Other $it", icon) }
        var launched: AppEntry? = null
        setLibraryContent {
            LibraryPage(LayoutScreen.COVER, 195.dp, 420.dp, 5.dp, null, remember { gridApps().dropLast(1) + apps }, { launched = it }, true)
        }
        compose.waitUntil(10000) {
            compose.onAllNodes(hasText("기타") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        val tile = compose.onNodeWithText("기타").performScrollTo()
        val top = tile.getUnclippedBoundsInRoot().top
        tile.performClick()
        compose.onNodeWithContentDescription("Other 9").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(apps.last(), launched) }
        compose.onNodeWithTag("library-category").performClick()
        compose.onNodeWithTag("library-category").assertDoesNotExist()
        assertEquals(top, tile.getUnclippedBoundsInRoot().top)
    }

    @Test fun sectionsPointAtFirstAppAndSymbolsComeLast() {
        val index = libraryIndex(entries(), Locale.KOREAN)
        assertEquals("건강", index.apps[index.sections.getValue("ㄱ")].label)
        assertEquals("Apple", index.apps[index.sections.getValue("A")].label)
        assertEquals("#", index.sections.keys.last())
        assertEquals(5, index.apps.size)
    }

    @Test fun searchExposesWallpaperAndRestoresPageOnClose() {
        setLibraryContent {
            Box(Modifier.fillMaxSize().testTag("ground").background(Color.Red)
                .hideDuringLibrarySearch().background(Color.Blue)) {
                LibraryPage(LayoutScreen.COVER, 195.dp, 420.dp, 5.dp, null, emptyList(), {}, true)
            }
        }
        fun corner() = compose.onNodeWithTag("ground").captureToImage().toPixelMap()[3, 3]
        assertEquals(Color.Blue, corner())
        compose.onNodeWithTag("library-search-pill").performClick()
        compose.onNodeWithTag("library-query").assertIsDisplayed()
        assertEquals(Color.Red, corner())
        compose.onNodeWithTag("library-close").performClick()
        assertEquals(Color.Blue, corner())
    }

    @Test fun glassBandsHaveFixedReachAndIndependentEdgeLight() {
        compose.setContent {
            Column(Modifier.background(Color.Black)) {
                val light = LibraryLight(.85f, .1f)
                Box(Modifier.size(180.dp, 50.dp).testTag("pill").libraryGlass(CircleShape, light))
                Box(Modifier.size(164.dp).testTag("box")
                    .libraryGlass(SuperellipseBoxShape(2.5f, .22f), light))
            }
        }
        for (tag in listOf("box", "pill")) {
            val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            val x = pixels.width / 2
            val px = with(compose.density) { 2.dp.roundToPx() }
            val middle = pixels[x, pixels.height / 2].red
            assertTrue(pixels[x, px].red > pixels[x, pixels.height - 1 - px].red)
            assertTrue(pixels[x, px].red > middle + .04f)
            assertEquals(middle, pixels[x, px * 4].red, .01f)
            assertEquals(middle, pixels[x, pixels.height - 1 - px * 4].red, .01f)
        }
    }

    @Test fun searchKeepsPillGlassWhenCloseSplitsOff() {
        setLibraryContent {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                LibraryPage(LayoutScreen.COVER, 195.dp, 420.dp, 5.dp, null, emptyList(), {}, true)
            }
        }
        fun sample(tag: String): Float {
            val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            return pixels[pixels.width - pixels.height / 5, pixels.height / 2].red
        }
        val idle = sample("library-search-pill")
        assertTrue(idle in 0.1f..0.25f)
        compose.onNodeWithTag("library-search-pill").performClick()
        compose.onNodeWithTag("library-close").assertIsDisplayed()
        assertEquals(idle, sample("library-field"), .01f)
        assertEquals(idle, sample("library-close"), .01f)
    }

    @Test fun filterClearSelectAndCancel() {
        val launches = mutableListOf<String>()
        setLibraryContent {
            val apps = remember { entries() }
            LibraryPage(LayoutScreen.COVER, 195.dp, 420.dp, 5.dp, null, apps, { launches.add(it.id) }, true)
        }
        compose.onNodeWithTag("library-search-pill").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("library-index").fetchSemanticsNodes().isNotEmpty() }
        val query = compose.onNodeWithTag("library-query")
        query.performTextInput("안녕")
        compose.onNodeWithTag("library-empty").assertIsDisplayed()
        compose.onNodeWithTag("library-index").assertDoesNotExist()
        compose.onNodeWithTag("library-clear").performClick()
        compose.onNodeWithTag("library-index").assertIsDisplayed()
        query.performTextInput("건")
        compose.onNodeWithTag("library-result-계산기").assertDoesNotExist()
        compose.onNodeWithTag("library-result-건강").performClick()
        compose.onNodeWithTag("library-search").assertDoesNotExist()
        compose.onNodeWithTag("library-search-pill").performClick()
        compose.onNodeWithTag("library-close").performClick()
        compose.onNodeWithTag("library-search-pill").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf("건강"), launches) }
    }

    @Test fun searchSplitsAndRejoinsAtTheSameAnchor() {
        setLibraryContent {
            LibraryPage(LayoutScreen.COVER, 195.dp, 420.dp, 5.dp, null, emptyList(), {}, true)
        }
        val pill = compose.onNodeWithTag("library-search-pill")
        val start = pill.getUnclippedBoundsInRoot()
        val field = compose.onNodeWithTag("library-field")
        compose.mainClock.autoAdvance = false
        pill.performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(112)
        compose.waitForIdle()
        val opening = field.getUnclippedBoundsInRoot()
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        val open = field.getUnclippedBoundsInRoot()
        compose.onNodeWithTag("library-close").performSemanticsAction(SemanticsActions.OnClick)
        repeat(7) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        compose.waitForIdle()
        val closing = field.getUnclippedBoundsInRoot()
        for (bounds in listOf(opening, closing)) {
            assertEquals(start.left.value, bounds.left.value, 1f)
            assertEquals(start.top.value, bounds.top.value, 1f)
            assertEquals(start.bottom.value, bounds.bottom.value, 1f)
            assertTrue("opening=$opening closing=$closing open=$open start=$start", bounds.right > open.right && bounds.right < start.right)
        }
        compose.mainClock.advanceTimeBy(250)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = true
        field.assertDoesNotExist()
        assertEquals(start, pill.getUnclippedBoundsInRoot())
    }

    @Test
    @Config(sdk = [34], qualifiers = "ko-rKR-w480dp-h520dp")
    fun coverSearchLiftsTheLiveRailAndLeavesRoomForIndex() {
        setLibraryContent {
            val apps = remember {
                ('A'..'Z').map { AppEntry("$it", "$it", Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)) }
            }
            LibraryPage(LayoutScreen.COVER, 195.dp, 420.dp, 5.dp, null, apps, {}, true)
            StatusRail(LocalDeviceStatus.current, Modifier.offset(397.dp, 124.dp).width(70.dp), island = {})
        }
        val original = compose.onNodeWithTag("status-rail").getUnclippedBoundsInRoot()
        compose.onNodeWithTag("library-search-pill").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("library-index").fetchSemanticsNodes().isNotEmpty() }
        val raised = compose.onNodeWithTag("library-status").getUnclippedBoundsInRoot()
        val pixels = compose.onNodeWithTag("library-status").captureToImage().toPixelMap()
        assertTrue("Clock and ring should be drawn above the search dim",
            (0 until pixels.height).any { y -> (0 until pixels.width).any { x -> pixels[x, y].red > .85f } })
        assertEquals(original.left.value, raised.left.value, 1f)
        assertEquals(original.top.value - 41f, raised.top.value, 1f)
        assertTrue(compose.onNodeWithTag("library-index").getUnclippedBoundsInRoot().top >= raised.bottom)
        val dot = compose.onAllNodesWithTag("library-index-dot").onFirst()
        dot.assertWidthIsEqualTo(5.dp).assertHeightIsEqualTo(5.dp)
        compose.onNodeWithTag("library-query").performTextInput("A")
        compose.onNodeWithTag("library-status").assertIsDisplayed()
        compose.onNodeWithTag("library-close").performClick()
        compose.onNodeWithTag("library-status").assertDoesNotExist()
        assertEquals(original, compose.onNodeWithTag("status-rail").getUnclippedBoundsInRoot())
    }

    @Test
    @Config(qualifiers = "ko-rKR-w475dp-h751dp")
    fun coverIndexUnderRing() = checkIndex(LayoutScreen.COVER, 237.5f, 375.5f, 185f, 40.8f, 185f, 238, 7)

    @Test
    @Config(qualifiers = "ko-rKR-w704dp-h932dp")
    fun uprightIndexBesideResults() = checkIndex(LayoutScreen.INNER_UPRIGHT, 352f, 466f, 286.5f, 0f, 221.1f, 247, 15)

    @Test
    @Config(qualifiers = "ko-rKR-w932dp-h704dp-land")
    fun landscapeIndexUnderRing() = checkIndex(LayoutScreen.INNER, 466f, 352f, 428f, 0f, 428f, 211, 9)

    private fun checkIndex(screen: LayoutScreen, cx: Float, cy: Float, railDx: Float, rise: Float,
        dx: Float, keyboardDp: Int, dots: Int) {
        setLibraryContent(keyboardDp) {
            val apps = remember {
                ("가나다" + ('A'..'Z').joinToString("")).map {
                    AppEntry("$it", "$it", Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888))
                }
            }
            LibraryPage(screen, (cx + libraryGridDx(screen)).dp, cy.dp, 5.dp, null, apps, {}, true)
            StatusRail(LocalDeviceStatus.current, Modifier.offset((cx + railDx - 35).dp, 70.dp).width(70.dp), island = {})
        }
        compose.onNodeWithTag("library-search-pill").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("library-index").fetchSemanticsNodes().isNotEmpty() }
        val status = compose.onNodeWithTag("library-status").getUnclippedBoundsInRoot()
        val index = compose.onNodeWithTag("library-index").getUnclippedBoundsInRoot()
        assertEquals(70f - rise, status.top.value, 1f)
        assertEquals(cx + dx, (index.left.value + index.right.value) / 2, 1f)
        val first = compose.onNodeWithTag("library-results").getUnclippedBoundsInRoot()
        val iconTop = first.top.value + if (screen == LayoutScreen.COVER) 13f else 11f
        assertEquals(maxOf(iconTop, status.bottom.value + 8f), index.top.value, 1f)
        assertTrue(index.top >= status.bottom)
        assertEquals(cy * 2 - keyboardDp, index.bottom.value, 1f)
        compose.onAllNodesWithTag("library-index-dot").assertCountEquals(dots)
    }

    @Test fun coverScrollKeepsPillPinned() = checkScroll(LayoutScreen.COVER, 240f, 420f, 345f, -43f, -276.5f)

    @Test
    @Config(qualifiers = "ko-rKR-w656dp-h932dp")
    fun portraitScrollKeepsPillPinned() = checkScroll(LayoutScreen.INNER_UPRIGHT, 328f, 466f, 392f, .6f, -354.8f)

    @Test
    @Config(qualifiers = "ko-rKR-w932dp-h656dp-land")
    fun landscapeScrollKeepsPillPinned() = checkScroll(LayoutScreen.INNER, 466f, 328f, 329f, 201.9f, -259.1f)

    private fun checkScroll(screen: LayoutScreen, cx: Float, cy: Float, width: Float, dx: Float, dy: Float) {
        setLibraryContent {
            LibraryPage(screen, (cx + libraryGridDx(screen)).dp, cy.dp, 5.dp, null, remember { gridApps() }, {}, true)
        }
        val pill = compose.onNodeWithTag("library-search-pill")
        val start = pill.getUnclippedBoundsInRoot()
        assertEquals(width, (start.right - start.left).value, 1f)
        assertEquals(cx + dx, (start.left.value + start.right.value) / 2, 1f)
        assertEquals(cy + dy, (start.top.value + start.bottom.value) / 2, 1f)
        val first = compose.onNodeWithText("최근 추가된 항목")
        val initial = first.getUnclippedBoundsInRoot().top
        compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 80f) }
        compose.waitForIdle()
        assertTrue(first.getUnclippedBoundsInRoot().top < initial)
        assertEquals(start, pill.getUnclippedBoundsInRoot())
        pill.performClick()
        val field = compose.onNodeWithTag("library-field").getUnclippedBoundsInRoot()
        val close = compose.onNodeWithTag("library-close").getUnclippedBoundsInRoot()
        assertEquals(start.left.value, field.left.value, 1f)
        assertEquals(start.top.value, field.top.value, 1f)
        assertEquals(start.bottom.value, field.bottom.value, 1f)
        assertEquals(start.right.value, close.right.value, 1f)
        assertTrue(field.right < close.left)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.onNodeWithTag("library-close").performClick()
        compose.waitForIdle()
        assertEquals(initial, first.getUnclippedBoundsInRoot().top)
    }
}
