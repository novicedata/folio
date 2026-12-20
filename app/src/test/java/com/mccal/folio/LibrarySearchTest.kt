package com.mccal.folio

import android.graphics.Bitmap
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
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
}
