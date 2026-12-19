package com.trackself.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PaletteThemeGuardTest {

    private val rawColorImports = listOf(
        "EmeraldGreen",
        "EmeraldGreenDarkCard",
        "EmeraldGreenDeep",
        "SkyBlue",
        "SleepIndigo",
        "WarmAmber",
        "ElectricViolet",
        "CoralRed"
    )

    @Test
    fun allPalettes_produceDistinctThematicTokensInDarkAndLight() {
        val count = AppColorPalette.entries.size
        listOf(true, false).forEach { isDark ->
            val extended = AppColorPalette.entries.map { buildExtendedColors(isDark, it) }
            val mode = if (isDark) "dark" else "light"

            assertEquals("accent must differ per palette ($mode)", count, extended.map { it.accent }.distinct().size)
            assertEquals("secondary/emerald must differ per palette ($mode)", count, extended.map { it.secondary }.distinct().size)
            assertEquals("tertiary/sky must differ per palette ($mode)", count, extended.map { it.tertiary }.distinct().size)
            assertEquals("highlight/amber must differ per palette ($mode)", count, extended.map { it.highlight }.distinct().size)
            assertEquals("trendGain must differ per palette ($mode)", count, extended.map { it.trendGain }.distinct().size)
            assertEquals("trendLoss must differ per palette ($mode)", count, extended.map { it.trendLoss }.distinct().size)

            extended.forEachIndexed { idx, colors ->
                val palette = AppColorPalette.entries[idx]
                assertNotEquals(
                    "trendGain and trendLoss must differ for $palette ($mode)",
                    colors.trendGain,
                    colors.trendLoss
                )
                assertEquals(colors.accent, colors.tone(PaletteTone.PRIMARY).foreground)
                assertEquals(colors.secondary, colors.tone(PaletteTone.SECONDARY).foreground)
                assertEquals(colors.tertiary, colors.tone(PaletteTone.TERTIARY).foreground)
                assertEquals(colors.highlight, colors.tone(PaletteTone.HIGHLIGHT).foreground)
                assertEquals(colors.danger, colors.tone(PaletteTone.DANGER).foreground)
            }
        }
    }

    @Test
    fun uiFiles_doNotContainHardcodedColorsOrRawThemeColorImports() {
        val uiDir = listOf(
            File("src/main/java/com/trackself/app/ui"),
            File("app/src/main/java/com/trackself/app/ui")
        ).firstOrNull { it.isDirectory }
        assertTrue("Could not locate ui source directory", uiDir != null && uiDir.isDirectory)

        val excluded = setOf("Color.kt", "Theme.kt")
        val hexColorRegex = Regex("""Color\s*\(\s*0x""")
        val rawImportRegex = Regex("""import\s+com\.trackself\.app\.ui\.theme\.(${rawColorImports.joinToString("|")})\b""")

        val violations = mutableListOf<String>()

        uiDir!!.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name !in excluded }
            .forEach { file ->
                file.readLines().forEachIndexed { index, line ->
                    val lineNumber = index + 1
                    if (hexColorRegex.containsMatchIn(line)) {
                        violations += "${file.path}:$lineNumber hardcoded color literal -> ${line.trim()}"
                    }
                    if (rawImportRegex.containsMatchIn(line)) {
                        violations += "${file.path}:$lineNumber raw color import -> ${line.trim()}"
                    }
                }
            }

        assertTrue(
            "Found hardcoded colors outside ui/theme/ (use TrackSelfThemeTokens.colors / PaletteTone instead):\n" +
                violations.joinToString("\n"),
            violations.isEmpty()
        )
    }
}
