package com.trackself.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.trackself.app.data.prefs.UserPrefsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppColorPaletteTest {

    @Test
    fun defaultPaletteIsVioletWithElectricVioletAccent() {
        assertEquals(Color(0xFF7B5CFF), ElectricViolet)
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.entries.first())
        assertEquals(ElectricViolet, AppColorPalette.VIOLET.accentDark)
        assertEquals(ElectricViolet, AppColorPalette.VIOLET.accentLight)

        assertEquals(AppColorPalette.VIOLET.accentDark, DarkExtendedColors.accent)
        assertEquals(AppColorPalette.VIOLET.accentSoftDark, DarkExtendedColors.accentSoft)
        assertEquals(AppColorPalette.VIOLET.onAccent, DarkExtendedColors.onAccent)
        assertEquals(AppColorPalette.VIOLET.chartSeries, DarkExtendedColors.chartPalette)

        assertEquals(AppColorPalette.VIOLET.accentLight, LightExtendedColors.accent)
        assertEquals(AppColorPalette.VIOLET.accentSoftLight, LightExtendedColors.accentSoft)
        assertEquals(AppColorPalette.VIOLET.onAccent, LightExtendedColors.onAccent)
        assertEquals(AppColorPalette.VIOLET.chartSeries, LightExtendedColors.chartPalette)
    }

    @Test
    fun fromIdFallsBackToVioletOnNullEmptyOrUnknown() {
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.fromId(null))
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.fromId(""))
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.fromId("unknown"))
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.fromId("VIOLET"))
    }

    @Test
    fun allPresetIdsRoundTripUniquelyAndHaveNonBlankDisplayName() {
        val expectedIds = listOf("violet", "blue", "emerald", "amber", "coral")
        assertEquals(expectedIds, AppColorPalette.entries.map { it.id })
        assertEquals(expectedIds.size, AppColorPalette.entries.map { it.id }.distinct().size)

        AppColorPalette.entries.forEach { palette ->
            assertEquals(palette, AppColorPalette.fromId(palette.id))
            assertTrue("displayName for ${palette.name} must not be blank", palette.displayName.isNotBlank())
        }
    }

    @Test
    fun chartSeriesHaveEightColorsAnchoredAtAccentAndVioletExcludesWarmGoldAndBlue() {
        val warmGold = Color(0xFFF5A623)
        val bodyHighlightBlue = Color(0xFF2F80ED)

        AppColorPalette.entries.forEach { palette ->
            assertEquals(
                "${palette.name}.chartSeries must contain 8 colors",
                8,
                palette.chartSeries.size
            )
            assertEquals(
                "${palette.name}.chartSeries[0] must be anchored at accentDark",
                palette.accentDark,
                palette.chartSeries.first()
            )
        }

        assertFalse(AppColorPalette.VIOLET.chartSeries.contains(warmGold))
        assertFalse(AppColorPalette.VIOLET.chartSeries.contains(bodyHighlightBlue))
    }

    @Test
    fun onAccentUsesDarkForegroundForAmberAndWhiteForOthers() {
        assertEquals(Color(0xFF141418), AppColorPalette.AMBER.onAccent)

        listOf(
            AppColorPalette.VIOLET,
            AppColorPalette.BLUE,
            AppColorPalette.EMERALD,
            AppColorPalette.CORAL
        ).forEach { palette ->
            assertEquals(Color.White, palette.onAccent)
        }
    }

    @Test
    fun userPrefsStateDefaultsToVioletPalette() {
        val defaultState = UserPrefsState()
        assertEquals(AppColorPalette.VIOLET, defaultState.colorPalette)
    }

    @Test
    fun fromIdHandlesWhitespaceAndMixedCaseViaVioletFallback() {
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.fromId(" amber"))
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.fromId("violet "))
        assertEquals(AppColorPalette.VIOLET, AppColorPalette.fromId("Blue"))
    }

    @Test
    fun darkAndLightThemeTokensPreserveDistinctSurfacesAndPaletteParity() {
        assertTrue(DarkExtendedColors.isDark)
        assertFalse(LightExtendedColors.isDark)
        assertFalse(DarkExtendedColors.background == LightExtendedColors.background)
        assertFalse(DarkExtendedColors.card == LightExtendedColors.card)
        assertFalse(DarkExtendedColors.textPrimary == LightExtendedColors.textPrimary)
        assertFalse(DarkExtendedColors.accentSoft == LightExtendedColors.accentSoft)

        AppColorPalette.entries.forEach { palette ->
            assertFalse(
                "${palette.name} soft containers must differ between dark and light",
                palette.accentSoftDark == palette.accentSoftLight
            )
            assertFalse(
                "${palette.name} onPrimaryContainer must differ between dark and light",
                palette.onPrimaryContainerDark == palette.onPrimaryContainerLight
            )
        }
    }
}
