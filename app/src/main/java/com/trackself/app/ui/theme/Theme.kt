package com.trackself.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private fun Color.contrastForeground(): Color =
    if (luminance() > 0.45f) Color(0xFF141418) else Color.White

enum class PaletteTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
    HIGHLIGHT,
    DANGER
}

@Immutable
data class PaletteToneColors(
    val foreground: Color,
    val container: Color,
    val onForeground: Color
)

@Immutable
data class TrackSelfColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val cardElevated: Color,
    val surfaceHighlight: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val chartPalette: List<Color>,
    val emerald: Color,
    val emeraldSoft: Color,
    val onSecondary: Color,
    val sky: Color,
    val skySoft: Color,
    val sleep: Color,
    val sleepSoft: Color,
    val coral: Color,
    val coralSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val onHighlight: Color,
    val trendGain: Color,
    val trendLoss: Color,
    val onTrendGain: Color,
    val onTrendLoss: Color
) {
    val secondary: Color get() = emerald
    val secondarySoft: Color get() = emeraldSoft
    val tertiary: Color get() = sky
    val tertiarySoft: Color get() = skySoft
    val highlight: Color get() = amber
    val highlightSoft: Color get() = amberSoft
    val danger: Color get() = coral
    val dangerSoft: Color get() = coralSoft

    fun tone(role: PaletteTone): PaletteToneColors = when (role) {
        PaletteTone.PRIMARY -> PaletteToneColors(accent, accentSoft, onAccent)
        PaletteTone.SECONDARY -> PaletteToneColors(secondary, secondarySoft, onSecondary)
        PaletteTone.TERTIARY -> PaletteToneColors(tertiary, tertiarySoft, Color.White)
        PaletteTone.HIGHLIGHT -> PaletteToneColors(highlight, highlightSoft, onHighlight)
        PaletteTone.DANGER -> PaletteToneColors(danger, dangerSoft, Color.White)
    }
}

internal fun buildExtendedColors(
    darkTheme: Boolean,
    colorPalette: AppColorPalette
): TrackSelfColors = if (darkTheme) {
    TrackSelfColors(
        isDark = true,
        background = DarkBackground,
        card = DarkSurface,
        cardElevated = DarkSurfaceElevated,
        surfaceHighlight = DarkSurfaceHighlight,
        border = DarkBorder,
        textPrimary = DarkTextPrimary,
        textSecondary = DarkTextSecondary,
        textMuted = DarkTextMuted,
        accent = colorPalette.accentDark,
        accentSoft = colorPalette.accentSoftDark,
        onAccent = colorPalette.onAccent,
        chartPalette = colorPalette.chartSeries,
        emerald = colorPalette.secondaryDark,
        emeraldSoft = colorPalette.secondarySoftDark,
        onSecondary = colorPalette.onSecondary,
        sky = colorPalette.tertiaryDark,
        skySoft = colorPalette.tertiarySoftDark,
        sleep = colorPalette.tertiaryDark,
        sleepSoft = colorPalette.tertiarySoftDark,
        coral = CoralRed,
        coralSoft = CoralSoftDark,
        amber = colorPalette.highlightDark,
        amberSoft = colorPalette.highlightSoftDark,
        onHighlight = colorPalette.onHighlight,
        trendGain = colorPalette.trendGainDark,
        trendLoss = colorPalette.trendLossDark,
        onTrendGain = colorPalette.trendGainDark.contrastForeground(),
        onTrendLoss = colorPalette.trendLossDark.contrastForeground()
    )
} else {
    TrackSelfColors(
        isDark = false,
        background = LightBackground,
        card = LightSurface,
        cardElevated = LightSurfaceElevated,
        surfaceHighlight = LightSurfaceHighlight,
        border = LightBorder,
        textPrimary = LightTextPrimary,
        textSecondary = LightTextSecondary,
        textMuted = LightTextMuted,
        accent = colorPalette.accentLight,
        accentSoft = colorPalette.accentSoftLight,
        onAccent = colorPalette.onAccent,
        chartPalette = colorPalette.chartSeries,
        emerald = colorPalette.secondaryLight,
        emeraldSoft = colorPalette.secondarySoftLight,
        onSecondary = colorPalette.onSecondary,
        sky = colorPalette.tertiaryLight,
        skySoft = colorPalette.tertiarySoftLight,
        sleep = colorPalette.tertiaryLight,
        sleepSoft = colorPalette.tertiarySoftLight,
        coral = CoralRed,
        coralSoft = CoralSoftLight,
        amber = colorPalette.highlightLight,
        amberSoft = colorPalette.highlightSoftLight,
        onHighlight = colorPalette.onHighlight,
        trendGain = colorPalette.trendGainLight,
        trendLoss = colorPalette.trendLossLight,
        onTrendGain = colorPalette.trendGainLight.contrastForeground(),
        onTrendLoss = colorPalette.trendLossLight.contrastForeground()
    )
}

val DarkExtendedColors = buildExtendedColors(darkTheme = true, colorPalette = AppColorPalette.VIOLET)

val LightExtendedColors = buildExtendedColors(darkTheme = false, colorPalette = AppColorPalette.VIOLET)

val LocalTrackSelfColors = compositionLocalOf { DarkExtendedColors }

private fun buildMaterialColorScheme(
    darkTheme: Boolean,
    colorPalette: AppColorPalette
) = if (darkTheme) {
    darkColorScheme(
        primary = colorPalette.accentDark,
        onPrimary = colorPalette.onAccent,
        primaryContainer = colorPalette.accentSoftDark,
        onPrimaryContainer = colorPalette.onPrimaryContainerDark,
        secondary = colorPalette.secondaryDark,
        onSecondary = colorPalette.onSecondary,
        background = DarkBackground,
        onBackground = DarkTextPrimary,
        surface = DarkSurface,
        onSurface = DarkTextPrimary,
        surfaceVariant = DarkSurfaceElevated,
        onSurfaceVariant = DarkTextSecondary,
        outline = DarkBorder,
        error = CoralRed,
        onError = Color.White
    )
} else {
    lightColorScheme(
        primary = colorPalette.accentLight,
        onPrimary = colorPalette.onAccent,
        primaryContainer = colorPalette.accentSoftLight,
        onPrimaryContainer = colorPalette.onPrimaryContainerLight,
        secondary = colorPalette.secondaryLight,
        onSecondary = colorPalette.onSecondary,
        background = LightBackground,
        onBackground = LightTextPrimary,
        surface = LightSurface,
        onSurface = LightTextPrimary,
        surfaceVariant = LightSurfaceElevated,
        onSurfaceVariant = LightTextSecondary,
        outline = LightBorder,
        error = CoralRed,
        onError = Color.White
    )
}

@Composable
private fun animatePaletteColor(target: Color, label: String): Color =
    animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = label
    ).value

@Composable
fun TrackSelfTheme(
    darkTheme: Boolean = true,
    colorPalette: AppColorPalette = AppColorPalette.VIOLET,
    content: @Composable () -> Unit
) {
    val targetExtended = buildExtendedColors(darkTheme = darkTheme, colorPalette = colorPalette)
    val targetScheme = buildMaterialColorScheme(darkTheme = darkTheme, colorPalette = colorPalette)

    val extendedColors = targetExtended.copy(
        accent = animatePaletteColor(targetExtended.accent, "paletteAccent"),
        accentSoft = animatePaletteColor(targetExtended.accentSoft, "paletteAccentSoft"),
        onAccent = animatePaletteColor(targetExtended.onAccent, "paletteOnAccent"),
        emerald = animatePaletteColor(targetExtended.emerald, "paletteEmerald"),
        emeraldSoft = animatePaletteColor(targetExtended.emeraldSoft, "paletteEmeraldSoft"),
        onSecondary = animatePaletteColor(targetExtended.onSecondary, "paletteOnSecondary"),
        sky = animatePaletteColor(targetExtended.sky, "paletteSky"),
        skySoft = animatePaletteColor(targetExtended.skySoft, "paletteSkySoft"),
        sleep = animatePaletteColor(targetExtended.sleep, "paletteSleep"),
        sleepSoft = animatePaletteColor(targetExtended.sleepSoft, "paletteSleepSoft"),
        amber = animatePaletteColor(targetExtended.amber, "paletteAmber"),
        amberSoft = animatePaletteColor(targetExtended.amberSoft, "paletteAmberSoft"),
        onHighlight = animatePaletteColor(targetExtended.onHighlight, "paletteOnHighlight"),
        trendGain = animatePaletteColor(targetExtended.trendGain, "paletteTrendGain"),
        trendLoss = animatePaletteColor(targetExtended.trendLoss, "paletteTrendLoss")
    )

    val colorScheme = targetScheme.copy(
        primary = extendedColors.accent,
        onPrimary = extendedColors.onAccent,
        primaryContainer = extendedColors.accentSoft,
        secondary = extendedColors.secondary,
        onSecondary = extendedColors.onSecondary
    )

    CompositionLocalProvider(LocalTrackSelfColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TrackSelfTypography,
            content = content
        )
    }
}

object TrackSelfThemeTokens {
    val colors: TrackSelfColors
        @Composable get() = LocalTrackSelfColors.current
}
