package com.novicedata.twin

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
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

    @Test fun topRowTitleStaysAboveTheGrowingCardAndSettlesAtTheEditInset() {
        val folder = FolderEntry(newFolderId(), "Daily", listOf("a"))
        val apps = mapOf("a" to AppEntry("a", "A", Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)))
        val drag = HomeDragState()
        val tile = with(compose.density) { Rect(16.dp.roundToPx(), 32.dp.roundToPx(), 76.dp.roundToPx(), 92.dp.roundToPx()) }
        IconBounds.update(folder.id, tile)
        val previous = TwinMotion.v2
        TwinMotion.use(true)
        compose.mainClock.autoAdvance = false
        try {
            compose.setContent {
                CompositionLocalProvider(LocalSolidGlass provides true, LocalFolderLook provides FolderLook(columns = 0)) {
                    FolderPanel(folder, apps, drag, 0, emptyList(), emptyList(), {},
                        onRename = {}, onLaunch = { _, _ -> }, onMoveOut = { _, _ -> })
                }
            }
            val title = compose.onNodeWithTag("folder-name")
            val card = compose.onNodeWithTag("folder-panel-content")
            compose.mainClock.advanceTimeBy(208)
            compose.waitForIdle()
            val movingTitle = title.fetchSemanticsNode().boundsInRoot
            val movingCard = card.fetchSemanticsNode().boundsInRoot
            assertTrue("title=$movingTitle card=$movingCard", movingTitle.bottom < movingCard.top)
            compose.mainClock.advanceTimeBy(600)
            compose.waitForIdle()
            val openTitle = title.fetchSemanticsNode().boundsInRoot
            val openCard = card.fetchSemanticsNode().boundsInRoot
            assertTrue(movingCard.width < openCard.width)
            assertTrue(movingTitle.height / openTitle.height > movingCard.width / openCard.width)
            assertEquals(with(compose.density) { 26.dp.toPx() }, openTitle.left - openCard.left, 1f)
        } finally {
            compose.mainClock.autoAdvance = true
            TwinMotion.use(previous)
        }
    }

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
        // Edit mode carries no Done button any more (27.b.8.12.47): closing the folder leaves it.
        compose.onNodeWithTag("folder-edit-done").assertDoesNotExist()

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

        compose.runOnIdle {
            assertEquals(listOf("b", "c", "a"), layout.value.folders.single().appIds)
        }
    }
}
