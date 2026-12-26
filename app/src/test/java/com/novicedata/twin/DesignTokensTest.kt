package com.novicedata.twin

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Twin's colors, radii and text sizes are named once in `TwinTokens.kt` and `TwinGlass.kt`, so a screen points at
 * the same value as every other screen (docs/standards/design.md, DES-4 to DES-7). A lot of code still writes its own,
 * so this counts what's left and fails if the count goes up. When you move some onto tokens, lower the limit here to
 * the number the failure prints, and it can't creep back.
 *
 * Run with `LIST_TOKENS=1` to print every hit with its file and line.
 *
 * [tokenFiles] are where a raw value belongs: the token files themselves, the theme and appearance models, and the
 * drawings whose colors are the artwork (`DuneWallpaper`, `LiveIcons`, `AppIcons`).
 */
class DesignTokensTest {
    private val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, "CHANGELOG.md").exists() }

    private val tokenFiles = setOf(
        "TwinTokens.kt", "TwinGlass.kt", "Appearance.kt", "Themes.kt", "LiveIcons.kt", "DuneWallpaper.kt", "AppIcons.kt",
    )

    private val patterns = mapOf(
        "hex color" to Regex("""Color\(0x[0-9A-Fa-f]{8}\)"""),
        // A color written as a number rather than a Color: a tweak's tint, a Focus mode, a saved layout. They drift
        // from the palette just as easily, so they are counted too (TwinColors.Value is how they reach the tokens).
        "ARGB number" to Regex("""(?<![\w.(])0x[0-9A-Fa-f]{8}L?\b"""),
        "corner radius" to Regex("""RoundedCornerShape\(\d+\.dp\)"""),
        "text size" to Regex("""fontSize = \d+\.sp"""),
    )

    /** What each kind is allowed to have left. Lower these as code moves onto the tokens; never raise them. */
    private val limits = mapOf("hex color" to 26, "ARGB number" to 11, "corner radius" to 96, "text size" to 35)

    private fun hits(kind: String): List<String> {
        val pattern = patterns.getValue(kind)
        return java.io.File(root, "app/src/main/java").walkTopDown()
            .filter { it.extension == "kt" && it.name !in tokenFiles }
            .flatMap { file ->
                file.readLines().withIndex().mapNotNull { (i, line) ->
                    pattern.find(line)?.let { "${file.name}:${i + 1} ${it.value}" }
                }
            }.toList()
    }

    @Test fun `no new raw colors, radii or text sizes outside the token files`() {
        val counted = patterns.keys.associateWith { hits(it) }
        if (System.getenv("LIST_TOKENS") != null) counted.forEach { (kind, list) -> list.forEach { println("$kind $it") } }
        counted.forEach { (kind, list) ->
            val limit = limits.getValue(kind)
            assertTrue(
                "${list.size} raw ${kind}s outside the token files, was $limit. Use TwinColors, TwinRadius or " +
                    "TwinType, or lower the limit in DesignTokensTest to ${list.size} if you moved some over.",
                list.size <= limit,
            )
        }
    }

    @Test fun `the token values Twin's shared components use are the ones the standard names`() {
        // The scales in docs/standards/design.md. A change here is a change to every screen, so it's deliberate.
        // Every palette number and its Color are the same color: one source of truth for both kinds of call site.
        assertEquals(TwinColors.Blue, Color(TwinColors.Value.Blue))
        assertEquals(TwinColors.Warning, Color(TwinColors.Value.Warning))
        assertEquals(TwinColors.MenuSurface, Color(TwinColors.Value.MenuSurface))
        assertEquals(listOf(10, 14, 16, 20, 24, 28), listOf(TwinRadius.CONTROL, TwinRadius.CARD, TwinRadius.GROUP, TwinRadius.GROUPED_CARD, TwinRadius.PANEL, TwinRadius.SHEET_TOP))
        assertEquals(listOf(28, 17, 15, 13, 12), listOf(TwinType.TITLE, TwinType.BODY, TwinType.SUBHEAD, TwinType.FOOTNOTE, TwinType.GROUP_LABEL))
        // The segmented control's corners are concentric: its thumb is the track's radius minus the 2 dp inset (DES-8).
        assertEquals(TwinRadius.SEGMENT - TwinSpace.HAIR, TwinRadius.SEGMENT_THUMB)
        assertEquals(listOf(14, 16, 20, 11), listOf(TwinType.COMPACT, TwinType.CALLOUT, TwinType.TITLE3, TwinType.CAPTION))
        assertEquals(listOf(12, 18, 22, 30), listOf(TwinRadius.ROW, TwinRadius.FLOATING, TwinRadius.NOTIFICATION, TwinRadius.RAIL))
        // The sheet scheme's colors are named once, and the glass card is the surface card at 82%.
        assertEquals(TwinColors.SurfaceCard.copy(alpha = .82f), TwinGlass.card)
        assertEquals(TwinColors.SurfaceCard, TwinSheetColors.surfaceContainer)
        assertEquals(TwinColors.OutlineVariant, TwinSheetColors.outlineVariant)
        assertEquals(listOf(48, 52), listOf(TwinRow.ACTION, TwinRow.NAV))
        assertEquals(
            listOf(2, 4, 6, 8, 10, 12, 14, 16, 20, 24, 32),
            listOf(TwinSpace.HAIR, TwinSpace.TINY, TwinSpace.SNUG, TwinSpace.SMALL, TwinSpace.COMPACT, TwinSpace.MEDIUM, TwinSpace.COMFY, TwinSpace.LARGE, TwinSpace.XL, TwinSpace.XXL, TwinSpace.HUGE),
        )
        // Every row a finger touches clears Android's 48dp minimum (A11Y-1).
        assertTrue(TwinRow.ACTION >= 48 && TwinRow.NAV >= 48)
    }
}
