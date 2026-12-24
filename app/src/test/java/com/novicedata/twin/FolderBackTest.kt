package com.novicedata.twin

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The folder panel's place and its Back (27.b.8.10.0): the panel stands in the activity's own
 * stack, over the folder's dim — no Dialog window of its own any more — so its predictive back
 * rides the activity's dispatcher, the split glass layer it replaced is gone from both its old
 * home and its call site, and the Home screen's root Back handler stands down while a folder is
 * open. Until this build the panel was its own Dialog window, and Android sent Back to that
 * window: a back handler composed outside it registered on the activity and never heard it
 * (Back did nothing on an open folder in beta 1), so the handler lived inside the Dialog, on
 * the dialog's dispatcher. The pins below are struck for the structure that stands now.
 */
class FolderBackTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CHANGELOG.md").exists() }
    private fun source(name: String) = File(root, "app/src/main/java/com/novicedata/twin/$name").readText()

    @Test fun `the folder panel stands in the activity stack, its back on the activity dispatcher`() {
        val panel = source("FolderPanel.kt")
        assertFalse("the folder panel keeps no Dialog window of its own", "Dialog(" in panel)
        assertFalse("the folder's back no longer rides a Dialog window's dispatcher", "DialogPredictiveBack" in panel)
        assertTrue("the folder's predictive back rides the activity's dispatcher", "PredictiveBack(enabled = !closing" in panel)

        val glass = source("TwinGlass.kt")
        assertFalse("the split glass layer is gone from the glass registry's home", "PanelGlassLayer" in glass)
        val activity = source("MainActivity.kt")
        assertFalse("the split glass layer is gone from its call site", "PanelGlassLayer" in activity)
        assertTrue("the folder panel's host stands in the activity's stack", "HomeFolderOverlay(" in activity)

        val screen = source("LauncherScreen.kt")
        assertTrue("the root Back handler stands down while a folder is open", "overlays.folder == null" in screen)
    }

    @Test fun `the dialog handler registers on the dialog window's own dispatcher`() {
        val back = source("PredictiveBack.kt")
        assertTrue("DialogWindowProvider" in back)
        assertTrue("findViewTreeOnBackPressedDispatcherOwner()" in back)
    }
}
