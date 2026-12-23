package com.trackself.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/** Durée du fondu entre deux palettes ou entre les modes clair et sombre. */
internal const val THEME_MORPH_MILLIS = 420

private val InkForeground = Color(0xFF141418)

private fun Color.contrastForeground(): Color =
    if (contrastRatio(InkForeground, this) >= contrastRatio(Color.White, this)) InkForeground else Color.White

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
    val onAccentSoft: Color,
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
        PaletteTone.TERTIARY -> PaletteToneColors(tertiary, tertiarySoft, tertiary.contrastForeground())
        PaletteTone.HIGHLIGHT -> PaletteToneColors(highlight, highlightSoft, onHighlight)
        PaletteTone.DANGER -> PaletteToneColors(danger, dangerSoft, danger.contrastForeground())
    }
}

internal fun buildExtendedColors(
    darkTheme: Boolean,
    colorPalette: AppColorPalette
): TrackSelfColors {
    val scheme = colorPalette.scheme(darkTheme)
    return TrackSelfColors(
        isDark = darkTheme,
        background = scheme.background,
        card = scheme.card,
        cardElevated = scheme.cardElevated,
        surfaceHighlight = scheme.surfaceHighlight,
        border = scheme.border,
        textPrimary = scheme.textPrimary,
        textSecondary = scheme.textSecondary,
        textMuted = scheme.textMuted,
        accent = scheme.accent,
        accentSoft = scheme.accentSoft,
        onAccent = scheme.onAccent,
        onAccentSoft = scheme.onAccentSoft,
        chartPalette = scheme.chartSeries,
        emerald = scheme.secondary,
        emeraldSoft = scheme.secondarySoft,
        onSecondary = scheme.onSecondary,
        sky = scheme.tertiary,
        skySoft = scheme.tertiarySoft,
        sleep = scheme.tertiary,
        sleepSoft = scheme.tertiarySoft,
        coral = scheme.danger,
        coralSoft = scheme.dangerSoft,
        amber = scheme.highlight,
        amberSoft = scheme.highlightSoft,
        onHighlight = scheme.onHighlight,
        trendGain = scheme.trendGain,
        trendLoss = scheme.trendLoss,
        onTrendGain = scheme.trendGain.contrastForeground(),
        onTrendLoss = scheme.trendLoss.contrastForeground()
    )
}

val DarkExtendedColors = buildExtendedColors(darkTheme = true, colorPalette = AppColorPalette.DEFAULT)

val LightExtendedColors = buildExtendedColors(darkTheme = false, colorPalette = AppColorPalette.DEFAULT)

val LocalTrackSelfColors = compositionLocalOf { DarkExtendedColors }

/** Le ColorScheme Material découle entièrement des tokens TrackSelf : il suit donc leur fondu sans animation propre. */
internal fun buildMaterialColorScheme(colors: TrackSelfColors): ColorScheme {
    val base = if (colors.isDark) darkColorScheme() else lightColorScheme()
    val tertiaryTone = colors.tone(PaletteTone.TERTIARY)
    val dangerTone = colors.tone(PaletteTone.DANGER)
    return base.copy(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentSoft,
        onPrimaryContainer = colors.onAccentSoft,
        inversePrimary = colors.accentSoft,
        secondary = colors.secondary,
        onSecondary = colors.onSecondary,
        secondaryContainer = colors.secondarySoft,
        onSecondaryContainer = colors.textPrimary,
        tertiary = tertiaryTone.foreground,
        onTertiary = tertiaryTone.onForeground,
        tertiaryContainer = tertiaryTone.container,
        onTertiaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.card,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.cardElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = colors.textPrimary,
        inverseOnSurface = colors.background,
        error = dangerTone.foreground,
        onError = dangerTone.onForeground,
        errorContainer = dangerTone.container,
        onErrorContainer = colors.textPrimary,
        outline = colors.border,
        outlineVariant = colors.border,
        surfaceBright = colors.surfaceHighlight,
        surfaceDim = colors.background,
        surfaceContainerLowest = colors.background,
        surfaceContainerLow = colors.card,
        surfaceContainer = colors.card,
        surfaceContainerHigh = colors.cardElevated,
        surfaceContainerHighest = colors.surfaceHighlight
    )
}

@Composable
private fun morphColor(target: Color, label: String): Color =
    animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = THEME_MORPH_MILLIS, easing = FastOutSlowInEasing),
        label = label
    ).value

/**
 * Fondu de tous les tokens vers [target]. Les animations sont finies : aucun travail une fois la cible atteinte.
 * `chartPalette` change d'un coup, car des calculs d'analyse complets sont mémorisés sur cette liste.
 */
@Composable
private fun morphThemeColors(target: TrackSelfColors): TrackSelfColors {
    val tertiary = morphColor(target.tertiary, "themeTertiary")
    val tertiarySoft = morphColor(target.tertiarySoft, "themeTertiarySoft")
    return target.copy(
        background = morphColor(target.background, "themeBackground"),
        card = morphColor(target.card, "themeCard"),
        cardElevated = morphColor(target.cardElevated, "themeCardElevated"),
        surfaceHighlight = morphColor(target.surfaceHighlight, "themeSurfaceHighlight"),
        border = morphColor(target.border, "themeBorder"),
        textPrimary = morphColor(target.textPrimary, "themeTextPrimary"),
        textSecondary = morphColor(target.textSecondary, "themeTextSecondary"),
        textMuted = morphColor(target.textMuted, "themeTextMuted"),
        accent = morphColor(target.accent, "themeAccent"),
        accentSoft = morphColor(target.accentSoft, "themeAccentSoft"),
        onAccent = morphColor(target.onAccent, "themeOnAccent"),
        onAccentSoft = morphColor(target.onAccentSoft, "themeOnAccentSoft"),
        emerald = morphColor(target.secondary, "themeSecondary"),
        emeraldSoft = morphColor(target.secondarySoft, "themeSecondarySoft"),
        onSecondary = morphColor(target.onSecondary, "themeOnSecondary"),
        sky = tertiary,
        skySoft = tertiarySoft,
        sleep = tertiary,
        sleepSoft = tertiarySoft,
        coral = morphColor(target.danger, "themeDanger"),
        coralSoft = morphColor(target.dangerSoft, "themeDangerSoft"),
        amber = morphColor(target.highlight, "themeHighlight"),
        amberSoft = morphColor(target.highlightSoft, "themeHighlightSoft"),
        onHighlight = morphColor(target.onHighlight, "themeOnHighlight"),
        trendGain = morphColor(target.trendGain, "themeTrendGain"),
        trendLoss = morphColor(target.trendLoss, "themeTrendLoss"),
        onTrendGain = morphColor(target.onTrendGain, "themeOnTrendGain"),
        onTrendLoss = morphColor(target.onTrendLoss, "themeOnTrendLoss")
    )
}

/**
 * @param animateChanges à laisser à `false` tant que les préférences ne sont pas chargées : la palette
 * enregistrée s'applique alors directement, sans fondu depuis la palette par défaut.
 */
@Composable
fun TrackSelfTheme(
    darkTheme: Boolean = true,
    colorPalette: AppColorPalette = AppColorPalette.DEFAULT,
    animateChanges: Boolean = true,
    content: @Composable () -> Unit
) {
    val target = remember(darkTheme, colorPalette) { buildExtendedColors(darkTheme, colorPalette) }
    val extendedColors = if (animateChanges) morphThemeColors(target) else target
    val colorScheme = remember(extendedColors) { buildMaterialColorScheme(extendedColors) }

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
