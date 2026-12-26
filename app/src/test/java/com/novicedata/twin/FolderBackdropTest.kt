package com.novicedata.twin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What sits behind an open folder: a light veil over the blurred field, and a glass card the field shows through. */
class FolderBackdropTest {
    @Test fun homeFieldTracksThePanelThroughReversalsAndCarry() {
        val owner = Any()
        var progress = 0f
        var carry = 1f
        val release = FolderBlur.register(owner, homeFolder = true, carryFade = { carry }) { progress }
        try {
            assertTrue(FolderBlur.isHome(owner))
            for (level in listOf(0f, .1f, .2f, .5f, 1f, .65f, 1f, .5f, .3f, .2f, .1f, 0f)) {
                progress = level
                assertEquals(level, FolderBlur.level(owner), 0f)
                if (level > 0f && level < 1f) assertTrue(FolderBlur.homeAlpha(owner, false) > level)
                assertEquals(FolderBackdrop.blurLevel(level, false), FolderBlur.homeAlpha(owner, false), 0f)
                assertEquals(0f, FolderBlur.homeAlpha(owner, true), 0f)
            }
            progress = .5f
            val halfway = FolderBlur.homeAlpha(owner, false)
            assertTrue(halfway > .9f && halfway < 1f)
            carry = .25f
            assertEquals(halfway * carry, FolderBlur.homeAlpha(owner, false), 0f)
            assertEquals(.125f, FolderBlur.level(owner), 0f)
            progress = 1f
            carry = .25f
            assertEquals(.25f, FolderBlur.level(owner), 0f)
        } finally {
            release()
        }
        assertEquals(0f, FolderBlur.level(owner), 0f)
        assertEquals(0f, FolderBlur.homeAlpha(owner, false), 0f)
    }

    @Test fun dimIsALightVeilOverTheBlurredField() {
        // Struck by hand against the Duo (27.b.8.7.74): a tenth over the blur, where a .55 dim
        // used to stand — lighter now than the generic overlay scrim it once out-dimmed.
        assertEquals(.10f, FolderBackdrop.scrimAlpha(solid = false), 0f)
        assertTrue(FolderBackdrop.scrimAlpha(solid = false) < TwinGlass.scrim.alpha)
    }

    @Test fun homeFolderLetsMoreContrastThroughThePanelAndDimsOnlyItsOwnBackground() {
        val recipe = GlassRecipe(GlassLab.BAKED_BLUR_DP, GlassLab.BAKED_BAND_DP, GlassLab.BAKED_STRENGTH_DP, null)
        assertEquals(.40f, recipe.folderPanelTintAlpha, 0f)
        assertEquals(.16f, FolderBackdrop.scrim(solid = false, homeFolder = true).alpha, 1f / 255f)
        assertEquals(.10f, FolderBackdrop.scrimAlpha(solid = false, homeFolder = false), 0f)
        assertEquals(FolderBackdrop.scrim(solid = true), FolderBackdrop.scrim(solid = true, homeFolder = true))
        assertEquals(17f, FOLDER_PANEL_BLUR_DP, 0f)
        assertEquals(17f, FolderBackdrop.homeFieldBlurPx(32f), .001f)
    }

    @Test fun withoutBlurTheDimIsStronger() {
        assertTrue(FolderBackdrop.scrimAlpha(solid = true) > FolderBackdrop.scrimAlpha(solid = false))
    }

    @Test fun dimNeverFullyHidesHome() {
        assertTrue(FolderBackdrop.scrimAlpha(solid = true) < 1f)
    }

    @Test fun cardIsSolidUnderReduceTransparency() {
        assertEquals(1f, FolderBackdrop.cardAlpha(solid = true), 0f)
        assertEquals(1f, FolderBackdrop.card(solid = true).alpha, 0f)
    }

    @Test fun glassCardIsTranslucentOverTheField() {
        // The card is a white frost over the blurred field (27.b.8.7.76), struck off the Duo's
        // own folder: its panel stands brighter than the field behind it, where Twin's dark
        // tint at .55 (27.b.8.7.74) read inverted against it. The one measure is .27 of white
        // (27.b.8.7.79), struck evenly off the panel's own readings — .25 at its foot, .29 at
        // its head: the scene's tones come through it, so it stands well under the generic
        // card's fill.
        val a = FolderBackdrop.cardAlpha(solid = false)
        assertEquals(.27f, a, 0f)
        assertTrue(a < TwinGlass.card.alpha)
        val c = FolderBackdrop.card(solid = false)
        assertEquals(1f, c.red, 0f); assertEquals(1f, c.green, 0f); assertEquals(1f, c.blue, 0f)
        assertEquals(FolderBackdrop.CARD, c.alpha, 1f / 255f)
        // The category folder's card is the same frost, on its own surface when solid.
        val s = FolderBackdrop.sheetCard(solid = false)
        assertEquals(1f, s.red, 0f); assertEquals(1f, s.green, 0f); assertEquals(1f, s.blue, 0f)
        assertEquals(1f, FolderBackdrop.sheetCard(solid = true).alpha, 0f)
    }

    @Test fun plainCardFrostStandsFlatAtTheHeadsShare() {
        // 27.b.8.7.83, the owner's word against the Duo: a flat .27 read duller than the Duo's
        // panel, whose head stands brighter than its foot, so the plain fill fell as a gradient,
        // brighter at its head. The whole fall stood lower since 27.b.8.7.84, at the owner's
        // word that the Duo's panel stands more transparent: .22 at the head to .12 at the foot.
        // The picture path the .83 build laid beside the gradient — a lighter veil over the
        // panel's own picture — is gone with the picture in 27.b.8.7.86, and the gradient is
        // the only glass fill again. The fall itself goes in 27.b.8.7.92, at the word that took
        // the foot's light in 27.b.8.7.89 — the head's every value at the foot whole — so the
        // foot's stop reads the head's .22 and the frost stands flat end to end.
        assertEquals(.22f, FolderBackdrop.CARD_TOP, 0f)
        assertEquals(.22f, FolderBackdrop.CARD_BOTTOM, 0f)
        assertTrue(FolderBackdrop.CARD > FolderBackdrop.CARD_TOP)
        assertEquals(FolderBackdrop.CARD_TOP, FolderBackdrop.CARD_BOTTOM, 0f)
        assertEquals(.22f, (FolderBackdrop.CARD_TOP + FolderBackdrop.CARD_BOTTOM) / 2f, 1f / 255f)
    }

    @Test fun panelTrimAndSheenStandAtTheirStruckMeasures() {
        // The folder panels' own edge (27.b.8.7.79, restruck 27.b.8.7.81): the soft bands stand
        // shrunk under the line structure — the head's at .15 over 6 dp, past the shared .14 over
        // 7 dp in strength and short of it in reach — and the boundary line is half a point
        // wide where the shared one stands at 1.25 (a point until 27.b.8.10.11, halved at
        // the owner's word: its rendered core read two pixels against the Duo's one). The
        // foot's band has no measure of its own since
        // 27.b.8.7.89: it stands at the head's, so there is no foot band constant to pin here.
        assertEquals(.15f, FolderBackdrop.PANEL_TRIM_TOP_ALPHA, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_TOP_ALPHA > .14f)
        assertEquals(6f, FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP < 7f)
        assertEquals(.5f, FolderBackdrop.PANEL_TRIM_LINE_WIDTH_DP, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_LINE_WIDTH_DP < 1.25f)
        // The line structure (27.b.8.7.81, restruck 27.b.8.7.83), struck off the Duo's edge profile
        // direction by direction: the dark line just inside the boundary is strong down the sides
        // (a valley at 29 against a ground of 82) and middling at the foot (101 against 102).
        // The width was a difference after all, read on the owner's 27.b.8.10.11 captures:
        // Twin's core at two pixels, the Duo's at one. The bright light
        // inside it keeps only its reach here — its strengths are the lab's panel knobs since
        // 27.b.8.7.86, pinned in panelLightStandsAtTheOwnersStruckRecipe below.
        assertEquals(.85f, FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA, 0f)
        assertEquals(.3f, FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA > FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA)
        assertTrue(FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA > 0f)
        assertEquals(2f, FolderBackdrop.PANEL_TRIM_CORE_LENGTH_DP, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_CORE_LENGTH_DP < FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP)
        assertEquals(.07f, FolderBackdrop.SHEEN_TOP, 0f)
        assertEquals(.55f, FolderBackdrop.SHEEN_END, 0f)
        assertTrue(FolderBackdrop.SHEEN_TOP < FolderBackdrop.CARD)
    }

    @Test fun panelLightStandsAtTheOwnersStruckRecipe() {
        // The panels' light and fill are the Glass Lab's panel knobs (27.b.8.7.86), and their
        // baked stand is the recipe the owner settled on the device in 27.b.8.7.87 and had
        // struck in 27.b.8.7.88 — the values the sliders read as they stood: the glow
        // strength at its full 150, the corner fans at 38, the head's peak at 21 and the
        // foot's at 54, the veil's tint at 90, the fill's transparency at 49 and its
        // brightness at 133. They are the panels' own values now, not the library group's:
        // the fan and the glow strength no longer stand at the boxes' shares. The foot's
        // peak is gone since 27.b.8.7.89 — the foot reads the head's one peak, so there is
        // no foot value to pin: the recipe carries the head's alone. Two of the values are
        // restruck in 27.b.8.10.11 at the owner's device read — the panel's light standing
        // near absent beside the Duo's, whose ridge the captures read at an effective
        // .39–.70 of white over its inside: the head's peak stands at 35 now and the
        // corner fans at 55, for a peak product of .525 through the strength's 150.
        assertEquals(.35f, GlassLab.BAKED_PANEL_TOP_LIGHT, 0f)
        assertEquals(.55f, GlassLab.BAKED_PANEL_FAN_STRENGTH, 0f)
        assertEquals(1.5f, GlassLab.BAKED_PANEL_GLOW_STRENGTH, 0f)
        assertEquals(.9f, GlassLab.BAKED_PANEL_TINT, 0f)
        assertEquals(.49f, GlassLab.BAKED_PANEL_OPACITY, 0f)
        assertEquals(1.33f, GlassLab.BAKED_PANEL_BRIGHTNESS, 0f)
        // A recipe struck with the lab off — the state every surface stands in — carries the
        // baked panel values whole.
        val recipe = GlassRecipe(GlassLab.BAKED_BLUR_DP, GlassLab.BAKED_BAND_DP, GlassLab.BAKED_STRENGTH_DP, null)
        assertEquals(GlassLab.BAKED_PANEL_TOP_LIGHT, recipe.panelTopLight, 0f)
        assertEquals(GlassLab.BAKED_PANEL_FAN_STRENGTH, recipe.panelFanStrength, 0f)
        assertEquals(GlassLab.BAKED_PANEL_GLOW_STRENGTH, recipe.panelGlowStrength, 0f)
        assertEquals(GlassLab.BAKED_PANEL_TINT, recipe.panelTint, 0f)
        assertEquals(GlassLab.BAKED_PANEL_OPACITY, recipe.panelOpacity, 0f)
        assertEquals(GlassLab.BAKED_PANEL_BRIGHTNESS, recipe.panelBrightness, 0f)
    }

    @Test fun folderFieldBlurIsASofterShareOfTheSharedRadius() {
        // A folder standing alone takes five eighths of the shared overlay radius for its field
        // (27.b.8.7.76, the share restruck in 27.b.8.10.3 so the field's whole radius stands at
        // the search panel's own depth when the shared radius stands whole); Spotlight and the
        // panels keep the whole of it where they read it.
        assertEquals(.625f, FolderBackdrop.FIELD_BLUR_FRACTION, 0f)
        // The product is read back through the same float step the packed-colour alpha allows
        // above (1f / 255f).
        assertEquals(62.5f, FolderBackdrop.fieldBlurPx(100f), 1f / 255f)
        assertTrue(FolderBackdrop.fieldBlurPx(100f) < 100f)
    }

    @Test fun folderFieldBlurFallsWithTheFolderLevel() {
        // As a folder leaves, its field's radius is its struck field radius thinned by its own
        // level (27.b.8.7.96): whole at the whole level, nothing at none, and only growing between.
        assertEquals(FolderBackdrop.fieldBlurPx(100f), FolderBackdrop.fieldBlurPxAt(1f, 100f), 0f)
        assertEquals(0f, FolderBackdrop.fieldBlurPxAt(0f, 100f), 0f)
        assertEquals(FolderBackdrop.fieldBlurPx(100f) * .5f, FolderBackdrop.fieldBlurPxAt(.5f, 100f), 0f)
        var last = -1f
        for (i in 0..20) {
            val radius = FolderBackdrop.fieldBlurPxAt(i / 20f, 100f)
            assertTrue(radius in 0f..FolderBackdrop.fieldBlurPx(100f))
            assertTrue(radius >= last)
            last = radius
        }
        // Out-of-range levels clamp, as the registry's level itself clamps.
        assertEquals(0f, FolderBackdrop.fieldBlurPxAt(-.2f, 100f), 0f)
        assertEquals(FolderBackdrop.fieldBlurPx(100f), FolderBackdrop.fieldBlurPxAt(1.2f, 100f), 0f)
    }

    @Test fun scrimIsBlack() {
        val c = FolderBackdrop.scrim(solid = false)
        assertEquals(0f, c.red, 0f); assertEquals(0f, c.green, 0f); assertEquals(0f, c.blue, 0f)
        // A packed colour reads its alpha back in whole 255ths, so the struck tenth stands a
        // half-step off on read-back (26/255, some .002 out) — the old .55 fell inside 1e-3 by
        // luck (140/255), the tenth does not, so the read-back is allowed its one step.
        assertEquals(FolderBackdrop.SCRIM, c.alpha, 1f / 255f)
    }

    @Test fun blurIsOutBeforeTheCardIsFullyOpen() {
        assertEquals(0f, FolderBackdrop.blurLevel(0f, solid = false), 0f)
        assertEquals(1f, FolderBackdrop.blurLevel(FolderBackdrop.BLUR_FULL_AT, solid = false), 0f)
        assertTrue(FolderBackdrop.BLUR_FULL_AT < 1f)
    }

    @Test fun blurLeadsTheCardAndOnlyGrows() {
        // The blur is ahead of the card (more than half in when the card is half open), never past full, and only grows with the opening.
        var last = -1f
        for (i in 0..20) {
            val level = FolderBackdrop.blurLevel(i / 20f, solid = false)
            assertTrue(level in 0f..1f)
            assertTrue(level >= last)
            last = level
        }
        assertTrue(FolderBackdrop.blurLevel(.5f, solid = false) > .5f)
    }

    @Test fun blurClampsOutOfRangeProgress() {
        assertEquals(0f, FolderBackdrop.blurLevel(-.2f, solid = false), 0f)
        assertEquals(1f, FolderBackdrop.blurLevel(1.2f, solid = false), 0f)
    }

    @Test fun reduceTransparencyHasNoBlur() {
        assertEquals(0f, FolderBackdrop.blurLevel(1f, solid = true), 0f)
    }

    @Test fun folderBlurIsPerActivityAndLetsGo() {
        val a = Any(); val b = Any()
        assertEquals(0f, FolderBlur.level(a), 0f)
        var progress = .3f
        val release = FolderBlur.register(a) { progress }
        assertEquals(.3f, FolderBlur.level(a), 0f)
        assertEquals(0f, FolderBlur.level(b), 0f)
        progress = 2f
        assertEquals(1f, FolderBlur.level(a), 0f)
        release()
        assertEquals(0f, FolderBlur.level(a), 0f)
        assertEquals(0f, FolderBlur.level(null), 0f)
    }

    @Test fun anOldFolderCannotReleaseTheNewOnesBlur() {
        val owner = Any()
        val releaseOld = FolderBlur.register(owner) { .4f }
        val releaseNew = FolderBlur.register(owner) { .9f }
        releaseOld()
        assertEquals(.9f, FolderBlur.level(owner), 0f)
        releaseNew()
        assertEquals(0f, FolderBlur.level(owner), 0f)
    }
}
