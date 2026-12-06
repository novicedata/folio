package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What sits behind an open folder: a light veil over the blurred field, and a glass card the field shows through. */
class FolderBackdropTest {
    @Test fun dimIsALightVeilOverTheBlurredField() {
        // Struck by hand against the Duo (27.b.8.7.74): a tenth over the blur, where a .55 dim
        // used to stand — lighter now than the generic overlay scrim it once out-dimmed.
        assertEquals(.10f, FolderBackdrop.scrimAlpha(solid = false), 0f)
        assertTrue(FolderBackdrop.scrimAlpha(solid = false) < FolioGlass.scrim.alpha)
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
        // The card is a glass over the blurred field now (27.b.8.7.74), not a near-opaque
        // plate: the scene's tones come through it, so it stands well under the generic
        // card's fill.
        val a = FolderBackdrop.cardAlpha(solid = false)
        assertTrue(a >= .4f && a <= .7f)
        assertTrue(a < FolioGlass.card.alpha)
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
