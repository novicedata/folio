package com.novicedata.twin

import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

class TwinVersionTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "CHANGELOG.md").exists() }

    private val version = Regex("""^val twinVersion = "([^"]+)"""", RegexOption.MULTILINE)
        .find(File(root, "app/build.gradle.kts").readText())?.groupValues?.get(1)

    @Test fun `the build declares a version`() {
        assertNotNull("app/build.gradle.kts should set twinVersion", version)
    }
}
