package com.mccal.folio

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FolderIconEditWindowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pagedFolderPreviewsAndCommitsAnInsertion() = checkReorder(columns = 0)

    @Test fun scrollingFolderPreviewsAndCommitsAnInsertion() = checkReorder(columns = 3)

    private fun checkReorder(columns: Int) {
        val folder = FolderEntry(newFolderId(), "Daily", listOf("a", "b", "c"))
        val layout = mutableStateOf(HomeLayout(listOf(folder.id), emptyList(), folders = listOf(folder)))
        val apps = folder.appIds.associateWith { id ->
            AppEntry(id, id.uppercase(), Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888))
        }
        val drag = HomeDragState()
        compose.setContent {
            CompositionLocalProvider(LocalSolidGlass provides true, LocalFolderLook provides FolderLook(columns = columns)) {
                FolderPanel(layout.value.folders.single(), apps, drag, 0, emptyList(), emptyList(), {},
                    onRename = {}, onLaunch = { _, _ -> }, onMoveOut = { _, _ -> },
                    onReorder = { id, target -> layout.value = moveFolderApp(layout.value, folder.id, id, target) })
            }
        }
        compose.onNodeWithTag("folder-child-a").performSemanticsAction(SemanticsActions.OnLongClick) { it() }
        compose.onNodeWithText("Edit Home Screen").performClick()
        compose.onNodeWithTag("folder-edit-done").assertIsDisplayed()

        val panel = compose.onNodeWithTag("folder-panel")
        val origin = panel.fetchSemanticsNode().boundsInRoot.topLeft
        val from = compose.onNodeWithTag("folder-child-a").fetchSemanticsNode().boundsInRoot.center - origin - Offset(8f, 8f)
        val to = compose.onNodeWithTag("folder-child-c").fetchSemanticsNode().boundsInRoot.center - origin
        val b = compose.onNodeWithTag("folder-child-b")
        val bBefore = b.fetchSemanticsNode().boundsInRoot.center.x
        panel.performTouchInput { down(from); moveTo(to, 250) }
        compose.waitForIdle()
        val bPreview = b.fetchSemanticsNode().boundsInRoot.center.x
        assertTrue("The intervening icon should shift while the finger remains down", bPreview < bBefore)
        compose.runOnIdle { assertEquals(listOf("a", "b", "c"), layout.value.folders.single().appIds) }
        panel.performTouchInput { up() }
        compose.runOnIdle { assertEquals(listOf("b", "c", "a"), layout.value.folders.single().appIds) }
        assertEquals(bPreview, b.fetchSemanticsNode().boundsInRoot.center.x, 2f)

        compose.onNodeWithTag("folder-edit-done").performClick()
        compose.onNodeWithTag("folder-edit-done").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf("b", "c", "a"), layout.value.folders.single().appIds)
        }
    }
}
