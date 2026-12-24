package com.novicedata.twin

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp")
class WidgetGalleryCloseTest {
    @get:Rule val compose = createComposeRule()

    private val personal = AppProfile(0, "Personal", isPersonal = true, isWork = false, quiet = false, unlocked = true, available = true)

    @Test fun `the grabber dismisses the gallery for accessibility`() {
        var dismissed = false
        compose.setContent {
            VisualWidgetPicker(emptyList(), listOf(personal), personal, {}, {}, hiddenForDrag = false,
                footprint = { WidgetSpan(2, 2) }, onBack = { dismissed = true }, onTap = {})
        }
        compose.onNodeWithTag("gallery-dismiss").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(dismissed)
    }
}
