package com.mccal.folio

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
        // The card is a white frost over the blurred field (27.b.8.7.76), struck off the Duo's
        // own folder: its panel stands brighter than the field behind it, where Folio's dark
        // tint at .55 (27.b.8.7.74) read inverted against it. The one measure is .27 of white
        // (27.b.8.7.79), struck evenly off the panel's own readings — .25 at its foot, .29 at
        // its head: the scene's tones come through it, so it stands well under the generic
        // card's fill.
        val a = FolderBackdrop.cardAlpha(solid = false)
        assertEquals(.27f, a, 0f)
        assertTrue(a < FolioGlass.card.alpha)
        val c = FolderBackdrop.card(solid = false)
        assertEquals(1f, c.red, 0f); assertEquals(1f, c.green, 0f); assertEquals(1f, c.blue, 0f)
        assertEquals(FolderBackdrop.CARD, c.alpha, 1f / 255f)
        // The category folder's card is the same frost, on its own surface when solid.
        val s = FolderBackdrop.sheetCard(solid = false)
        assertEquals(1f, s.red, 0f); assertEquals(1f, s.green, 0f); assertEquals(1f, s.blue, 0f)
        assertEquals(1f, FolderBackdrop.sheetCard(solid = true).alpha, 0f)
    }

    @Test fun plainCardFrostFallsAsAGradientAndThePictureTakesALighterVeil() {
        // 27.b.8.7.83, the owner's word against the Duo: a flat .27 read duller than the Duo's
        // panel, whose head stands brighter than its foot, so the plain fill falls as a gradient,
        // brighter at its head; over a picture the frost drops to a light veil alone, where the
        // card's whole measure killed the picture's colours. The whole fall stands lower since
        // 27.b.8.7.84, at the owner's word that the Duo's panel stands more transparent: .22 at
        // the head to .12 at the foot (some .17 between them, under the flat .27 now), and .06
        // over a picture.
        assertEquals(.22f, FolderBackdrop.CARD_TOP, 0f)
        assertEquals(.12f, FolderBackdrop.CARD_BOTTOM, 0f)
        assertEquals(.06f, FolderBackdrop.CARD_OVER_SNAPSHOT, 0f)
        assertTrue(FolderBackdrop.CARD > FolderBackdrop.CARD_TOP)
        assertTrue(FolderBackdrop.CARD_TOP > FolderBackdrop.CARD_BOTTOM)
        assertTrue(FolderBackdrop.CARD_OVER_SNAPSHOT < FolderBackdrop.CARD_BOTTOM)
        assertEquals(.17f, (FolderBackdrop.CARD_TOP + FolderBackdrop.CARD_BOTTOM) / 2f, 1f / 255f)
    }

    @Test fun panelTrimAndSheenStandAtTheirStruckMeasures() {
        // The folder panels' own edge (27.b.8.7.79, restruck 27.b.8.7.81): the soft bands stand
        // shrunk under the line structure — the head's at .15 over 6 dp, past the shared .14 over
        // 7 dp in strength and short of it in reach, the foot's at .10 past the shared .09 — and
        // the boundary line is a point wide where the shared one stands at 1.25.
        assertEquals(.15f, FolderBackdrop.PANEL_TRIM_TOP_ALPHA, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_TOP_ALPHA > .14f)
        assertEquals(6f, FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP < 7f)
        assertEquals(1f, FolderBackdrop.PANEL_TRIM_LINE_WIDTH_DP, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_LINE_WIDTH_DP < 1.25f)
        // The line structure (27.b.8.7.81, restruck 27.b.8.7.83), struck off the Duo's edge profile
        // direction by direction: the dark line just inside the boundary is strong down the sides
        // (a valley at 29 against a ground of 82, its width the Duo's own ~1 px on both — the
        // depth is the difference) and middling at the foot (101 against 102), and the bright
        // light inside it is strong at the head (.55) and middling at the foot (.35), its smear
        // a fraction of the soft band's reach, riding the corners to their end.
        assertEquals(.85f, FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA, 0f)
        assertEquals(.3f, FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_LINE_SIDE_ALPHA > FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA)
        assertTrue(FolderBackdrop.PANEL_TRIM_LINE_BOTTOM_ALPHA > 0f)
        assertEquals(.55f, FolderBackdrop.PANEL_TRIM_CORE_ALPHA, 0f)
        assertEquals(.35f, FolderBackdrop.PANEL_TRIM_CORE_BOTTOM_ALPHA, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_CORE_ALPHA > FolderBackdrop.PANEL_TRIM_CORE_BOTTOM_ALPHA)
        assertTrue(FolderBackdrop.PANEL_TRIM_CORE_ALPHA > FolderBackdrop.PANEL_TRIM_TOP_ALPHA)
        assertEquals(2f, FolderBackdrop.PANEL_TRIM_CORE_LENGTH_DP, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_CORE_LENGTH_DP < FolderBackdrop.PANEL_TRIM_TOP_LENGTH_DP)
        // The corners take their own radial fans since 27.b.8.7.85, at the share the straight
        // run fades to at its ends, so the two meet at the tangent with no step: the lab's
        // shared fan knob (baked at .09) throttled them to a few hundredths in 27.b.8.7.83,
        // and the whole strength in 27.b.8.7.84 stood them as a bright cap of their own.
        assertEquals(.35f, FolderBackdrop.PANEL_TRIM_CORE_FAN_STRENGTH, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_CORE_FAN_STRENGTH < FolderBackdrop.PANEL_TRIM_CORE_ALPHA)
        assertEquals(.10f, FolderBackdrop.PANEL_TRIM_BOTTOM_ALPHA, 0f)
        assertTrue(FolderBackdrop.PANEL_TRIM_BOTTOM_ALPHA > .09f)
        assertTrue(FolderBackdrop.PANEL_TRIM_BOTTOM_ALPHA < FolderBackdrop.PANEL_TRIM_TOP_ALPHA)
        assertEquals(.07f, FolderBackdrop.SHEEN_TOP, 0f)
        assertEquals(.55f, FolderBackdrop.SHEEN_END, 0f)
        assertTrue(FolderBackdrop.SHEEN_TOP < FolderBackdrop.CARD)
    }

    @Test fun folderSnapshotSideIsAShareOfTheQuarterCapture() {
        // The folder's picture is struck at a share of the quarter-scale capture's own long
        // side, and in FrostBlur's making the side is the blur: a smaller side is a softer
        // picture. The share is .90 since 27.b.8.7.83 — at .55 the picture came out flat, its
        // inside a standard deviation of 0.9 against the Duo's 23.8 — and the base is the
        // capture itself since 27.b.8.7.84: the shade panels' formula it borrowed before
        // (360 − 240 at the struck blur) capped the side at 108, a picture stretched some
        // ninefold to the panel. Off the cover capture's long side (1933 / 4 = 483) the share
        // makes 434.
        assertEquals(.90f, FolderBackdrop.SNAPSHOT_SIDE_FRACTION, 0f)
        assertEquals(434, FolderBackdrop.snapshotSide(483))
        assertTrue(FolderBackdrop.snapshotSide(483) < 483)
        assertEquals(1, FolderBackdrop.snapshotSide(1))
    }

    @Test fun folderSnapshotSliceReadsThePictureAgainstItsCapture() {
        // The slice a panel draws is read off the picture's own size against the size of the
        // layer it was taken from (27.b.8.7.85): struck at .90 of the cover capture's long side
        // the picture stands at 280 by 434 off a capture of 1248 by 1933, and a panel seated at
        // (300, 600) standing 780 by 920 in the window takes the slice at that scale — where
        // the struck quarter it replaced read the seat divided by four, too far out and too
        // large, and the scene inside stood shifted and stretched.
        val (off, size) = folderSnapshotSlice(280, 434, 1248, 1933, 300f, 600f, 780f, 920f)
        assertEquals(IntOffset(67, 135), off)
        assertEquals(IntSize(175, 207), size)
        // A picture standing at the capture's own quarter takes the quarter's slice, as it did.
        val (off2, size2) = folderSnapshotSlice(312, 483, 1248, 1933, 400f, 800f, 800f, 900f)
        assertEquals(IntOffset(100, 200), off2)
        assertEquals(IntSize(200, 225), size2)
        // A seat past the picture's far edge clamps inside it, and the slice keeps a pixel.
        val (off3, size3) = folderSnapshotSlice(280, 434, 1248, 1933, 2000f, 3000f, 780f, 920f)
        assertTrue(off3.x in 0 until 280)
        assertTrue(off3.y in 0 until 434)
        assertTrue(size3.width >= 1 && off3.x + size3.width <= 280)
        assertTrue(size3.height >= 1 && off3.y + size3.height <= 434)
    }

    @Test fun folderFieldBlurIsASofterShareOfTheSharedRadius() {
        // A folder standing alone takes six tenths of the shared overlay radius for its field
        // (27.b.8.7.76); Spotlight and the panels keep the whole of it where they read it.
        assertEquals(.6f, FolderBackdrop.FIELD_BLUR_FRACTION, 0f)
        // .6f is not exact in binary, so the product lands a hair off 60f on read-back — the
        // same float read-back step the packed-colour alpha allows above (1f / 255f).
        assertEquals(60f, FolderBackdrop.fieldBlurPx(100f), 1f / 255f)
        assertTrue(FolderBackdrop.fieldBlurPx(100f) < 100f)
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
