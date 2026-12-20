package com.mccal.folio

import android.graphics.Bitmap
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
    private fun entries() = listOf("Zoo", "건강", "Apple", "계산기", "1Password").map {
        AppEntry(it, it, Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888))
    }

    @Test fun sectionsPointAtFirstAppAndSymbolsComeLast() {
        val index = libraryIndex(entries(), Locale.KOREAN)
        assertEquals("건강", index.apps[index.sections.getValue("ㄱ")].label)
        assertEquals("Apple", index.apps[index.sections.getValue("A")].label)
        assertEquals("#", index.sections.keys.last())
        assertEquals(5, index.apps.size)
    }

    @Test fun filterClearSelectAndCancel() {
        val launches = mutableListOf<String>()
        compose.setContent {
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

    @Test fun coverScrollKeepsPillPinned() = checkScroll(LayoutScreen.COVER, 240f, 420f, 345f, -43f, -276.5f)

    @Test
    @Config(qualifiers = "ko-rKR-w656dp-h932dp")
    fun portraitScrollKeepsPillPinned() = checkScroll(LayoutScreen.INNER_UPRIGHT, 328f, 466f, 392f, .6f, -354.8f)

    @Test
    @Config(qualifiers = "ko-rKR-w932dp-h656dp-land")
    fun landscapeScrollKeepsPillPinned() = checkScroll(LayoutScreen.INNER, 466f, 328f, 329f, 201.9f, -259.1f)

    private fun checkScroll(screen: LayoutScreen, cx: Float, cy: Float, width: Float, dx: Float, dy: Float) {
        compose.setContent {
            LibraryPage(screen, (cx + libraryGridDx(screen)).dp, cy.dp, 5.dp, null, emptyList(), {}, true)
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
        compose.onNodeWithTag("library-close").performClick()
        compose.waitForIdle()
        assertEquals(initial, first.getUnclippedBoundsInRoot().top)
    }
}
