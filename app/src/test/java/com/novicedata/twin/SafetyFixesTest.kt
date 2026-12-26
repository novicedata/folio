package com.novicedata.twin

import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyFixesTest {
    private val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, "CHANGELOG.md").exists() }
    private fun source(path: String) = java.io.File(root, "app/src/main/java/com/novicedata/twin/$path").readText()

    @Test fun `actions that need the accessibility service or Do Not Disturb access say so`() {
        // The refusals are said by the action runner, which every action goes through.
        val actions = source("ActionRegistry.kt")
        assertTrue(actions.contains("needs_accessibility_service"))
        assertTrue(actions.contains("needs_dnd_access"))
        assertTrue(source("TopPanels.kt").contains("needs_accessibility_service"))
    }
}
