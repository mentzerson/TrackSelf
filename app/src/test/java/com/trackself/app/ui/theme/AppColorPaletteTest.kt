package com.trackself.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.trackself.app.data.prefs.UserPrefsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppColorPaletteTest {

    @Test
    fun defaultPaletteFeedsPreferencesAndThemeTokens() {
        assertEquals(AppColorPalette.AMETHYST_PULSE, AppColorPalette.DEFAULT)
        assertEquals(AppColorPalette.DEFAULT, UserPrefsState().colorPalette)

        val dark = AppColorPalette.DEFAULT.dark
        assertEquals(dark.accent, DarkExtendedColors.accent)
        assertEquals(dark.accentSoft, DarkExtendedColors.accentSoft)
        assertEquals(dark.onAccent, DarkExtendedColors.onAccent)
        assertEquals(dark.chartSeries, DarkExtendedColors.chartPalette)

        val light = AppColorPalette.DEFAULT.light
        assertEquals(light.accent, LightExtendedColors.accent)
        assertEquals(light.accentSoft, LightExtendedColors.accentSoft)
        assertEquals(light.onAccent, LightExtendedColors.onAccent)
        assertEquals(light.chartSeries, LightExtendedColors.chartPalette)
    }

    @Test
    fun legacyIdsFromPreviousVersionsMapToSignaturePalettes() {
        val expected = mapOf(
            "violet" to AppColorPalette.AMETHYST_PULSE,
            "blue" to AppColorPalette.MIDNIGHT_COBALT,
            "emerald" to AppColorPalette.EMERALD_CARBON,
            "amber" to AppColorPalette.OBSIDIAN_GOLD,
            "coral" to AppColorPalette.CRIMSON_FORGE
        )
        expected.forEach { (legacyId, palette) ->
            assertEquals("ancien id $legacyId", palette, AppColorPalette.fromId(legacyId))
        }
    }

    @Test
    fun unknownBlankOrMalformedIdsFallBackToDefault() {
        listOf(null, "", "   ", "unknown", "VIOLET", "Blue", " amber", "violet ", "OBSIDIAN_GOLD").forEach { id ->
            assertEquals("id <$id>", AppColorPalette.DEFAULT, AppColorPalette.fromId(id))
        }
    }

    @Test
    fun signatureIdsRoundTripAndNeverCollideWithLegacyIds() {
        val expectedIds = listOf(
            "obsidian_gold", "midnight_cobalt", "emerald_carbon",
            "crimson_forge", "titanium_mono", "amethyst_pulse"
        )
        assertEquals(expectedIds, AppColorPalette.entries.map { it.id })
        AppColorPalette.entries.forEach { assertEquals(it, AppColorPalette.fromId(it.id)) }
        assertTrue(expectedIds.none { it in setOf("violet", "blue", "emerald", "amber", "coral") })
    }

    @Test
    fun palettesHaveDistinctPrimariesAndFrenchDisplayNames() {
        assertEquals(
            listOf("Or Obsidienne", "Cobalt Minuit", "Carbone Émeraude", "Forge Carmin", "Titane Mono", "Améthyste"),
            AppColorPalette.entries.map { it.displayName }
        )
        assertEquals(6, AppColorPalette.entries.map { it.dark.accent }.distinct().size)
        assertEquals(6, AppColorPalette.entries.map { it.light.accent }.distinct().size)
    }

    @Test
    fun eachPaletteOwnsItsSurfaceHierarchy() {
        listOf(true, false).forEach { dark ->
            val schemes = AppColorPalette.entries.map { it.scheme(dark) }
            assertEquals("fonds distincts (dark=$dark)", 6, schemes.map { it.background }.distinct().size)
            schemes.forEach { s ->
                val surfaces = listOf(s.background, s.card, s.cardElevated, s.surfaceHighlight)
                assertEquals("surfaces étagées (dark=$dark)", 4, surfaces.distinct().size)
            }
        }
    }

    @Test
    fun chartSeriesHaveEightDistinctColorsAnchoredAtAccent() {
        AppColorPalette.entries.forEach { palette ->
            listOf(palette.dark, palette.light).forEach { scheme ->
                assertEquals("${palette.name} : 8 couleurs", 8, scheme.chartSeries.distinct().size)
                assertEquals("${palette.name} : ancrage", scheme.accent, scheme.chartSeries.first())
            }
        }
    }

    @Test
    fun darkAndLightSchemesDifferForEveryPalette() {
        assertTrue(DarkExtendedColors.isDark)
        assertFalse(LightExtendedColors.isDark)
        AppColorPalette.entries.forEach { palette ->
            val dark = palette.dark
            val light = palette.light
            assertNotEquals(palette.name, dark.background, light.background)
            assertNotEquals(palette.name, dark.card, light.card)
            assertNotEquals(palette.name, dark.textPrimary, light.textPrimary)
            assertNotEquals(palette.name, dark.accentSoft, light.accentSoft)
            assertNotEquals(palette.name, dark.onAccentSoft, light.onAccentSoft)
        }
    }

    @Test
    fun materialSchemeUsesPaletteSurfacesInsteadOfBaselineColors() {
        AppColorPalette.entries.forEach { palette ->
            listOf(true, false).forEach { dark ->
                val s = palette.scheme(dark)
                val m3 = buildMaterialColorScheme(buildExtendedColors(dark, palette))
                assertEquals(s.accent, m3.primary)
                assertEquals(s.background, m3.background)
                assertEquals(s.card, m3.surface)
                assertEquals(s.card, m3.surfaceContainer)
                assertEquals(s.cardElevated, m3.surfaceContainerHigh)
                assertEquals(s.tertiary, m3.tertiary)
                assertEquals(s.border, m3.outlineVariant)
                assertEquals(s.danger, m3.error)
            }
        }
    }

    @Test
    fun crimsonDangerStaysDistinctFromItsPrimary() {
        val crimson = AppColorPalette.CRIMSON_FORGE
        assertEquals(Color(0xFFF43F5E), crimson.dark.accent)
        assertEquals(Color(0xFFFF7A1A), crimson.dark.danger)
        assertEquals(Color(0xFFBE123C), crimson.light.accent)
        assertEquals(Color(0xFFC2410C), crimson.light.danger)
    }
}
