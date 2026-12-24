package com.novicedata.twin

import org.junit.Assert.assertTrue
import org.junit.Test

/** A review finding on the Focus fix: the no-Home path records a dismissal. */
class FocusReviewFixesTest {
    private val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, "CHANGELOG.md").exists() }
    private fun source(path: String) = java.io.File(root, "app/src/main/java/com/novicedata/twin/$path").readText()

    @Test fun `turning a scheduled Focus off by hand with Home not running is still a dismissal`() {
        val noHome = source("Focus.kt").substringAfter("fun setActive(").substringBefore("fun toggle(")
        assertTrue(noHome.indexOf("FocusDismissals.record(") in 0 until noHome.indexOf("apply()"))
        assertTrue(noHome.contains("if (byHand)"))
    }
}
