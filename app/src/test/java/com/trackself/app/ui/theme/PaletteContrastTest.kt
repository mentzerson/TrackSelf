package com.trackself.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Seuils WCAG 2.1 vérifiés sur les 6 palettes, en sombre et en clair (12 schémas). */
class PaletteContrastTest {

    private data class Case(val name: String, val scheme: PaletteScheme, val tokens: TrackSelfColors)

    private val cases = AppColorPalette.entries.flatMap { palette ->
        listOf(true, false).map { dark ->
            Case("${palette.name} ${if (dark) "dark" else "light"}", palette.scheme(dark), buildExtendedColors(dark, palette))
        }
    }

    private fun assertContrast(case: Case, label: String, first: Color, second: Color, minimum: Float) {
        val ratio = contrastRatio(first, second)
        assertTrue("${case.name} $label = $ratio, attendu >= $minimum", ratio >= minimum)
    }

    @Test
    fun contrastRatioMatchesWcagReferenceValues() {
        assertEquals(21f, contrastRatio(Color.Black, Color.White), 0.01f)
        assertEquals(1f, contrastRatio(Color.Red, Color.Red), 0.001f)
        // #767676 sur blanc : valeur de référence WCAG, 4.54.
        assertEquals(4.54f, contrastRatio(Color(0xFF767676), Color.White), 0.01f)
    }

    @Test
    fun twelveSchemesAreCovered() {
        assertEquals(12, cases.size)
    }

    @Test
    fun materialSchemeMeetsTextAndPrimaryThresholds() = cases.forEach { case ->
        val m3 = buildMaterialColorScheme(case.tokens)
        assertContrast(case, "onPrimary/primary", m3.onPrimary, m3.primary, 4.5f)
        assertContrast(case, "onBackground/background", m3.onBackground, m3.background, 4.5f)
        assertContrast(case, "onSurface/surface", m3.onSurface, m3.surface, 4.5f)
        assertContrast(case, "onSurfaceVariant/surfaceVariant", m3.onSurfaceVariant, m3.surfaceVariant, 4.5f)
        assertContrast(case, "onPrimaryContainer/primaryContainer", m3.onPrimaryContainer, m3.primaryContainer, 4.5f)
        assertContrast(case, "onTertiary/tertiary", m3.onTertiary, m3.tertiary, 4.5f)
        assertContrast(case, "onError/error", m3.onError, m3.error, 4.5f)
        assertContrast(case, "primary/surface", m3.primary, m3.surface, 3f)
        assertContrast(case, "primary/background", m3.primary, m3.background, 3f)
        assertContrast(case, "primary/surfaceVariant", m3.primary, m3.surfaceVariant, 3f)
    }

    @Test
    fun textLevelsStayReadableOnEverySurface() = cases.forEach { case ->
        val s = case.scheme
        listOf("background" to s.background, "card" to s.card, "cardElevated" to s.cardElevated).forEach { (name, surface) ->
            assertContrast(case, "textPrimary/$name", s.textPrimary, surface, 4.5f)
            assertContrast(case, "textSecondary/$name", s.textSecondary, surface, 4.5f)
            assertContrast(case, "textMuted/$name", s.textMuted, surface, 3f)
        }
    }

    @Test
    fun semanticTonesStayVisibleOnSurfacesAndContainers() = cases.forEach { case ->
        PaletteTone.entries.forEach { role ->
            val tone = case.tokens.tone(role)
            assertContrast(case, "$role/background", tone.foreground, case.scheme.background, 3f)
            assertContrast(case, "$role/card", tone.foreground, case.scheme.card, 3f)
            assertContrast(case, "$role/cardElevated", tone.foreground, case.scheme.cardElevated, 3f)
            assertContrast(case, "$role/container", tone.foreground, tone.container, 3f)
            assertContrast(case, "$role onForeground", tone.onForeground, tone.foreground, 4.5f)
        }
        assertContrast(case, "onTrendGain", case.tokens.onTrendGain, case.tokens.trendGain, 4.5f)
        assertContrast(case, "onTrendLoss", case.tokens.onTrendLoss, case.tokens.trendLoss, 4.5f)
    }

    /** Le bandeau du récap de séance pose du texte `onAccent` sur un dégradé accent vers secondary. */
    @Test
    fun onAccentIsReadableAcrossSummaryGradient() = cases.forEach { case ->
        assertContrast(case, "onAccent/secondary", case.scheme.onAccent, case.scheme.secondary, 4.5f)
    }

    @Test
    fun semanticRolesAreDistinctWithinEachScheme() = cases.forEach { case ->
        val roles = PaletteTone.entries.map { case.tokens.tone(it).foreground }
        assertEquals("${case.name} : rôles en double", roles.size, roles.distinct().size)
    }

    @Test
    fun chartSeriesAreVisibleOnCards() = cases.forEach { case ->
        case.scheme.chartSeries.forEachIndexed { index, color ->
            assertContrast(case, "chartSeries[$index]/card", color, case.scheme.card, 3f)
        }
    }
}
