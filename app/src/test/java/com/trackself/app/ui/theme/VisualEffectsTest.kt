package com.trackself.app.ui.theme

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualEffectsTest {

    @Test
    fun glowStaysSubtleInBothModesForEveryPalette() {
        AppColorPalette.entries.forEach { palette ->
            val dark = ambientGlowPeakAlpha(palette.dark.background.luminance())
            val light = ambientGlowPeakAlpha(palette.light.background.luminance())
            assertTrue("${palette.name} sombre : $dark", dark in 0.12f..0.16f)
            assertTrue("${palette.name} clair : $light", light in 0.06f..0.09f)
        }
    }

    @Test
    fun glowBoostIsAddedAndAlphaStaysValid() {
        assertEquals(0.04f, ambientGlowPeakAlpha(0f, boost = 0.04f) - ambientGlowPeakAlpha(0f), 0.0001f)
        assertEquals(1f, ambientGlowPeakAlpha(0f, boost = 5f), 0f)
        assertEquals(0f, ambientGlowPeakAlpha(0f, boost = -5f), 0f)
    }

    @Test
    fun glowFadesFromCenterToEdgeWithoutRebound() {
        assertEquals(1f, glowFalloff(0f), 0f)
        assertEquals(0f, glowFalloff(1f), 0.0001f)
        assertEquals(0f, glowFalloff(3f), 0.0001f)
        val samples = (0..20).map { glowFalloff(it / 20f) }
        assertTrue(samples.zipWithNext().all { (a, b) -> b <= a })
    }

    @Test
    fun shimmerStartsAndEndsOutsideTheBadge() {
        val width = 100f
        val height = 40f
        val band = 50f
        // Abscisse du reflet le long du dégradé : visible seulement entre 0 et 1.
        fun position(x: Float, y: Float, progress: Float): Float {
            val shifted = x - shimmerOffset(progress, width, height, band)
            return (shifted + 0.4f * y) / (band * 1.16f)
        }
        val corners = listOf(0f to 0f, width to 0f, 0f to height, width to height)
        assertTrue(corners.all { (x, y) -> position(x, y, 0f) >= 0.9999f })
        assertTrue(corners.all { (x, y) -> position(x, y, 1f) <= 0.0001f })
        assertTrue(position(width / 2f, height / 2f, 0.5f) in 0f..1f)
    }
}
