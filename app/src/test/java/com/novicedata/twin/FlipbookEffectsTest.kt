package com.novicedata.twin

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The choices on Flipbook's settings page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class FlipbookEffectsTest {
    @get:Rule val compose = createComposeRule()

    private fun show(state: LauncherState, onEffect: (PageEffect) -> Unit = {}) =
        compose.setContent { FlipbookEffects(state, onEffect) }

    @Test fun `only a change of effect is reported`() {
        val picked = mutableListOf<PageEffect>()
        show(LauncherState(pageEffect = PageEffect.CAROUSEL)) { picked += it }
        compose.onNodeWithTag("page-effect-cube").assertIsNotSelected()
        compose.onNodeWithTag("page-effect-carousel").assertIsSelected()
        compose.onNodeWithTag("page-effect-carousel").performClick()
        compose.onNodeWithTag("page-effect-cube").performClick()
        assertEquals(listOf(PageEffect.CUBE), picked)
    }

    // Cube's pair beside it, then Carousel's: Inside Cube is Cube from inside, Stack steps back like Carousel without turning.
    @Test fun `Flipbook offers its four effects in pairs, and choosing Stack reports it`() {
        assertEquals(listOf(PageEffect.CUBE, PageEffect.INSIDE_CUBE, PageEffect.CAROUSEL, PageEffect.STACK), PageEffect.CHOICES)
        val picked = mutableListOf<PageEffect>()
        show(LauncherState(pageEffect = PageEffect.CUBE), { picked += it })
        compose.onNodeWithTag("page-effect-inside_cube").assertIsNotSelected()
        compose.onNodeWithText("Inside Cube").assertExists()
        compose.onNodeWithTag("page-effect-stack").performClick()
        assertEquals(listOf(PageEffect.STACK), picked)
    }

    // Both tweaks it re-creates ideas from are named on its page, and the Tweak Library row names them without authors.
    @Test fun `Flipbook credits Barrel and Cylinder, and its Tweak Library row names both`() {
        val flipbook = TweakFeatures.first { it.id == "pageEffects" }
        assertEquals("Barrel by Aaron Ash, Cylinder by Reed Weichler", flipbook.inspiredBy)
        assertEquals("Barrel, Cylinder", flipbook.inspiredNames)
        assertEquals("one tweak, several authors", "Velvet", TweakFeatures.first { it.inspiredBy.startsWith("Velvet") }.inspiredNames)
    }

    @Test fun `with Flipbook off nothing is selected`() {
        show(LauncherState(pageEffect = PageEffect.NONE))
        compose.onNodeWithTag("page-effect-cube").assertIsNotSelected()
        compose.onNodeWithTag("page-effect-carousel").assertIsNotSelected()
    }
}
