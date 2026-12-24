package com.novicedata.twin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrackgateReduceMotionTest {
    @Test fun `either Twin's switch or Android's Remove animations turns Reduce Motion on`() {
        assertFalse(crackgateReduceMotion(twinSwitch = false, androidRemovesAnimations = false))
        assertTrue(crackgateReduceMotion(twinSwitch = true, androidRemovesAnimations = false))
        assertTrue(crackgateReduceMotion(twinSwitch = false, androidRemovesAnimations = true))
        assertTrue(crackgateReduceMotion(twinSwitch = true, androidRemovesAnimations = true))
    }
}