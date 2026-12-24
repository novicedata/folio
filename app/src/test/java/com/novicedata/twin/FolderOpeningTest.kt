package com.novicedata.twin

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.mutableFloatStateOf
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderOpeningTest {
    @Test fun `last 120Hz opening frame travels less than one pixel even from the bottom row`() {
        val zero = AnimationVector1D(0f)
        val one = AnimationVector1D(1f)
        for (speed in listOf(.5f, 1f, 2f)) {
            val spring = FolderOpenSpec(speed).vectorize(Float.VectorConverter)
            val original = TwinMotion.spring<Float>(1f to 400f * speed).vectorize(Float.VectorConverter)
            val end = spring.getDurationNanos(zero, one, zero)
            assertEquals(original.getDurationNanos(zero, one, zero), end)
            var previous = 0f
            for (time in 0L until end step 1_000_000L) {
                val p = spring.getValueFromNanos(time, zero, one, zero).value
                assertTrue(p in previous..1f)
                if (p <= .50f) assertEquals(original.getValueFromNanos(time, zero, one, zero).value, p, .00001f)
                previous = p
            }
            val last = spring.getValueFromNanos(end - 8_333_333L, zero, one, zero).value
            val jump = (1f - last) * 1500f
            assertTrue("speed=$speed jump=$jump", jump in 0f..1f)
        }
    }

    @Test fun `default opening reaches ninety percent earlier without a second speed peak`() {
        val opening = FolderOpenSpec(GlassLab.BAKED_FOLDER_SPEED)
        val original = TwinMotion.spring<Float>(1f to 400f * GlassLab.BAKED_FOLDER_SPEED).vectorize(Float.VectorConverter)
        val zero = AnimationVector1D(0f)
        val one = AnimationVector1D(1f)
        val end = opening.getDurationNanos(0f, 1f, 0f)
        var leadMs = 0
        var lastSpeed = Float.MAX_VALUE
        for (time in 0L..end step 1_000_000L) {
            val p = opening.getValueFromNanos(time, 0f, 1f, 0f)
            val v = opening.getVelocityFromNanos(time, 0f, 1f, 0f)
            if (p >= .9f && original.getValueFromNanos(time, zero, one, zero).value < .9f) leadMs++
            if (p > .5f) {
                assertTrue("speed at $time: $v after $lastSpeed", v >= 0f && v <= lastSpeed + .0001f)
                lastSpeed = v
            }
        }
        assertTrue("lead=$leadMs ms", leadMs in 30..40)
        assertEquals(0f, lastSpeed, .001f)
    }

    @Test fun `close has one speed peak and no long tail during handoff`() {
        val zero = AnimationVector1D(0f)
        for (start in listOf(1f, .65f, .15f)) {
            val from = AnimationVector1D(start)
            var previousDuration = Long.MAX_VALUE
            for (speed in listOf(.5f, 1f, 2f)) {
                val close = folderCloseSpec(speed, start).vectorize(Float.VectorConverter)
                val end = close.getDurationNanos(from, zero, zero)
                assertTrue(end in 1 until previousDuration)
                previousDuration = end
                fun at(time: Long) = close.getValueFromNanos(time, from, zero, zero).value
                assertEquals(start, at(0), 0f)
                assertEquals(0f, at(end), 0f)
                if (start == 1f) {
                    assertTrue(at(end * 2 / 3) > FolderOpening.HANDOVER)
                    assertTrue(at(end * 3 / 4) < FolderOpening.HANDOVER)
                }
                assertEquals(start * .9f, at(end * 15 / 100), .02f)
                assertEquals(start * .5f, at(end * 45 / 100), .02f)
                assertEquals(start * .1f, at(end * 80 / 100), .02f)
                val peak = end * 45 / 100
                var previous = start
                var lastStep = 0f
                for (time in 1_000_000L..end step 1_000_000L) {
                    val p = at(time)
                    val step = previous - p
                    assertTrue(step > 0f)
                    if (time <= peak) assertTrue(step >= lastStep - .000001f)
                    if (time > peak + 2_000_000L) assertTrue(step <= lastStep + .000001f)
                    previous = p
                    lastStep = step
                }
            }
        }
    }

    @Test fun `Home reads the active handoff immediately and stops at the hidden tile`() {
        val appear = mutableFloatStateOf(0f)
        val release = FolderOpening.register("f1", appear)
        try {
            for (p in listOf(0f, .05f, .2f, .7f, 1f, .4f, .2f, .08f, 0f)) {
                appear.floatValue = p
                assertEquals(p.coerceAtMost(FolderOpening.HANDOVER), FolderOpening.progress, 0f)
                val tile = FolderOpening.tileAlpha("f1", FolderOpening.id, FolderOpening.progress)
                assertEquals(1f, tile + FolderOpening.panelAlpha(p), .00001f)
            }
        } finally {
            release()
        }
        assertEquals(null, FolderOpening.id)
        assertEquals(0f, FolderOpening.progress, 0f)
    }

    @Test fun `the folder's tile hands over to the panel in the first fifth of the growth`() {
        assertEquals(1f, FolderOpening.tileAlpha("f1", openId = "f1", progress = 0f), 0f)
        assertTrue(FolderOpening.panelAlpha(.001f) > 0f)
        assertTrue(FolderOpening.panelAlpha(.05f) < .25f)
        assertTrue(FolderOpening.panelAlpha(.15f) > .75f)
        assertEquals(.5f, FolderOpening.tileAlpha("f1", openId = "f1", progress = .1f), .001f)
        assertEquals(0f, FolderOpening.tileAlpha("f1", openId = "f1", progress = .2f), 0f)
        assertEquals(0f, FolderOpening.tileAlpha("f1", openId = "f1", progress = 1.04f), 0f)
    }

    @Test fun `the default panel grows visibly from the tile throughout handover`() {
        val start = GlassLab.BAKED_FOLDER_GROW_PATH_START
        for (p in listOf(0f, .05f, .1f, .2f, .5f)) {
            val grow = folderGrowInverse(p, start, false, tile, panel, card)!!
            assertEquals(.2f + .8f * p, grow.scale, .001f)
            assertEquals(-200f * (1f - p), grow.translationX, .001f)
            assertEquals(-360f * (1f - p), grow.translationY, .001f)
            assertEquals(1f, FolderOpening.tileAlpha("f1", "f1", p) + FolderOpening.panelAlpha(p), .001f)
        }
    }

    @Test fun `other folders' tiles stay as they are`() {
        assertEquals(1f, FolderOpening.tileAlpha("f2", openId = "f1", progress = .8f), 0f)
        assertEquals(1f, FolderOpening.tileAlpha("f2", openId = null, progress = 0f), 0f)
    }

    @Test fun `only the moving title fades later and returns along the same curve`() {
        assertEquals(0f, FolderOpening.contentAlpha(.6f), 0f)
        assertEquals(.5f, FolderOpening.contentAlpha(.775f), .001f)
        assertEquals(1f, FolderOpening.contentAlpha(1f), 0f)
        assertEquals(.5f, FolderOpening.contentAlpha(.6f, still = true), .001f)
        assertEquals(1f, FolderOpening.panelAlpha(.6f), 0f)
    }

    @Test fun `title compensation leaves a little motion and ends at the original editing position`() {
        for (start in listOf(0f, .5f, 1f)) {
            for (p in listOf(.65f, .8f, .95f)) {
                val grow = folderGrowInverse(p, start, false, tile, panel, card)
                val correction = FolderOpening.titleCorrection(p, start, tile.width / panel.width)
                if (grow == null) {
                    assertEquals(0f, correction, 0f)
                    continue
                }
                val netScale = grow.scale * (1f + .8f * correction)
                assertEquals(1f - .15f * (1f - grow.scale), netScale, .0001f)
                val shift = (panel.center - tile.center) * (grow.scale * correction)
                assertEquals(.15f * grow.translationX, grow.translationX + shift.x, .001f)
                assertEquals(.15f * grow.translationY, grow.translationY + shift.y, .001f)
            }
            assertEquals(0f, FolderOpening.titleCorrection(1f, start, .2f), 0f)
        }
        assertTrue(FolderOpening.titleCorrection(0f, 0f, 0f) < 1.5f)
    }

    @Test fun `Home stands still behind an open folder, however far the spring runs`() {
        assertEquals(1f, FolderOpening.homeScale(0f), 0f)
        assertEquals(1f, FolderOpening.homeScale(1f), 0f)
        assertEquals(1f, FolderOpening.homeScale(1.05f), 0f)
    }

    // The glass sample's inverse seat (27.b.8.10.18): the column stands at (100, 200) at
    // 400 × 600, its centre (300, 500); the card at (150, 300) at 300 × 350; the tile at
    // (60, 100) at 80 × 80, its centre (100, 140) — a fifth of the panel's width.
    private val panel = androidx.compose.ui.geometry.Rect(100f, 200f, 500f, 800f)
    private val card = androidx.compose.ui.geometry.Rect(150f, 300f, 450f, 650f)
    private val tile = androidx.compose.ui.geometry.Rect(60f, 100f, 140f, 180f)

    @Test fun `the glass inverse is the identity at the seat and wherever it cannot be struck`() {
        // The whole progress: the scale is whole and there is no translation to return.
        assertEquals(null, folderGrowInverse(1f, 0f, false, tile, panel, card))
        // Reduce Motion's still stand wears no grow to undo.
        assertEquals(null, folderGrowInverse(.5f, 0f, true, tile, panel, card))
        // The bounds not yet measured.
        assertEquals(null, folderGrowInverse(.5f, 0f, false, tile,
            androidx.compose.ui.geometry.Rect.Zero, card))
        assertEquals(null, folderGrowInverse(.5f, 0f, false, tile, panel,
            androidx.compose.ui.geometry.Rect.Zero))
    }

    @Test fun `the glass inverse seats the sample on the card's standing place at the road's head`() {
        val inverse = folderGrowInverse(0f, 0f, false, tile, panel, card)!!
        // The grow at the road's head: the tile's share of the panel, a fifth, and the
        // centre's whole ride to the tile's centre.
        assertEquals(.2f, inverse.scale, .001f)
        assertEquals(-200f, inverse.translationX, .001f)
        assertEquals(-360f, inverse.translationY, .001f)
        // The card's standing place: its head carried by the grow — its centre lands on
        // the tile's centre's own road point, (100, 135) for a centre at (300, 475).
        assertEquals(60f, inverse.visualWidth, .001f)
        assertEquals(70f, inverse.visualHeight, .001f)
        // The sample is measured at the card's own size, not the visual measure
        // (27.b.8.10.20): the lens as drawn wears the grow's scale a second time, so
        // at the visual measure it would cover only the scale's share of the
        // standing place.
        assertEquals(300f, inverse.sampleWidth, .001f)
        assertEquals(350f, inverse.sampleHeight, .001f)
        assertEquals(-80f, inverse.offsetX, .001f)
        assertEquals(-200f, inverse.offsetY, .001f)
        // The column's centre in the card's own frame: the inverse layer's pivot.
        assertEquals(150f, inverse.pivotX, .001f)
        assertEquals(200f, inverse.pivotY, .001f)
        // The two transforms cancel: the visual head, run through the inverse and then
        // the grow, stands where it stands — and the inverse alone sets it back on the
        // card's own head, (150, 300).
        val headX = 150f + inverse.offsetX; val headY = 300f + inverse.offsetY
        val invX = 300f + (headX - inverse.translationX - 300f) / inverse.scale
        val invY = 500f + (headY - inverse.translationY - 500f) / inverse.scale
        assertEquals(150f, invX, .001f)
        assertEquals(300f, invY, .001f)
        val backX = 300f + inverse.scale * (invX - 300f) + inverse.translationX
        val backY = 500f + inverse.scale * (invY - 500f) + inverse.translationY
        assertEquals(headX, backX, .001f)
        assertEquals(headY, backY, .001f)
    }

    @Test fun `the glass inverse follows the road in and the step-in word`() {
        // Halfway along the whole road with no tile: the nominal share, no ride.
        val halfway = folderGrowInverse(.5f, 0f, false, null, panel, card)!!
        assertEquals(.6f, halfway.scale, .001f)
        assertEquals(0f, halfway.translationX, 0f)
        assertEquals(60f, halfway.offsetX, .001f)
        assertEquals(80f, halfway.offsetY, .001f)
        // The lab's step-in at .97: the grow barely begun, its inverse barely struck.
        val stepped = folderGrowInverse(0f, .97f, false, tile, panel, card)!!
        assertEquals(.976f, stepped.scale, .001f)
        assertEquals(-6f, stepped.translationX, .001f)
        assertEquals(-10.8f, stepped.translationY, .001f)
    }

    @Test fun `the glass sample is measured at the card's own size at every stand of the road`() {
        // At every stand the drawn lens takes the grow's scale once more, so the
        // sample's measure is the card's own — the visual measure with the scale
        // divided back out — and the drawn lens covers the standing place whole.
        for (progress in listOf(0f, .25f, .5f, .75f)) {
            val inverse = folderGrowInverse(progress, 0f, false, tile, panel, card)!!
            assertEquals(300f, inverse.sampleWidth, .001f)
            assertEquals(350f, inverse.sampleHeight, .001f)
            assertEquals(inverse.scale * 300f, inverse.visualWidth, .001f)
            assertEquals(inverse.scale * 350f, inverse.visualHeight, .001f)
        }
        // And with no tile, on the nominal share's road, the same measure stands.
        val halfway = folderGrowInverse(.5f, 0f, false, null, panel, card)!!
        assertEquals(300f, halfway.sampleWidth, .001f)
        assertEquals(350f, halfway.sampleHeight, .001f)
    }
}
