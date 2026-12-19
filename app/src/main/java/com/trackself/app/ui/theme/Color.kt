package com.trackself.app.ui.theme

import androidx.compose.ui.graphics.Color

// --- Dark Theme Palette (inspired by FitSelf & CoachApp screenshots) ---
val DarkBackground = Color(0xFF0D0C0F)
val DarkSurface = Color(0xFF16151A)
val DarkSurfaceElevated = Color(0xFF201F26)
val DarkSurfaceHighlight = Color(0xFF2B2A32)
val DarkBorder = Color(0xFF26252D)
val DarkTextPrimary = Color(0xFFF6F6F9)
val DarkTextSecondary = Color(0xFF9C9AA4)
val DarkTextMuted = Color(0xFF6B6973)

// --- Light Theme Palette ---
val LightBackground = Color(0xFFF6F6FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFF0EFF5)
val LightSurfaceHighlight = Color(0xFFE5E3EE)
val LightBorder = Color(0xFFE3E1EB)
val LightTextPrimary = Color(0xFF14131A)
val LightTextSecondary = Color(0xFF605E6B)
val LightTextMuted = Color(0xFF8E8C99)

// --- Brand & Semantic Accents ---
val ElectricViolet = Color(0xFF7B5CFF)
val ElectricVioletPressed = Color(0xFF6747F2)
val ElectricVioletSoftDark = Color(0xFF251E42)
val ElectricVioletSoftLight = Color(0xFFEDE8FF)

val EmeraldGreen = Color(0xFF1ED777)
val EmeraldGreenDarkCard = Color(0xFF1E9B4B)
val EmeraldGreenDeep = Color(0xFF157A39)
val EmeraldSoftDark = Color(0xFF142E22)
val EmeraldSoftLight = Color(0xFFE3F9EC)

val SkyBlue = Color(0xFF6CA8FF)
val SkyBlueSoftDark = Color(0xFF1B273B)
val SkyBlueSoftLight = Color(0xFFE6F0FF)

val SleepIndigo = Color(0xFF818CF8)
val SleepIndigoSoftDark = Color(0xFF1F2242)
val SleepIndigoSoftLight = Color(0xFFEAECFF)

val CoralRed = Color(0xFFFF5C5C)
val CoralSoftDark = Color(0xFF331B1E)
val CoralSoftLight = Color(0xFFFFEAEA)

val WarmAmber = Color(0xFFF5A623)
val WarmAmberSoftDark = Color(0xFF332615)
val WarmAmberSoftLight = Color(0xFFFFF4E0)

enum class AppColorPalette(
    val id: String,
    val displayName: String,
    val accentDark: Color,
    val accentLight: Color,
    val accentSoftDark: Color,
    val accentSoftLight: Color,
    val onAccent: Color,
    val onPrimaryContainerDark: Color,
    val onPrimaryContainerLight: Color,
    val secondaryDark: Color,
    val secondaryLight: Color,
    val secondarySoftDark: Color,
    val secondarySoftLight: Color,
    val onSecondary: Color,
    val tertiaryDark: Color,
    val tertiaryLight: Color,
    val tertiarySoftDark: Color,
    val tertiarySoftLight: Color,
    val highlightDark: Color,
    val highlightLight: Color,
    val highlightSoftDark: Color,
    val highlightSoftLight: Color,
    val onHighlight: Color,
    val trendGainDark: Color,
    val trendGainLight: Color,
    val trendLossDark: Color,
    val trendLossLight: Color,
    val chartSeries: List<Color>
) {
    VIOLET(
        id = "violet",
        displayName = "Violet",
        accentDark = ElectricViolet,
        accentLight = ElectricViolet,
        accentSoftDark = ElectricVioletSoftDark,
        accentSoftLight = ElectricVioletSoftLight,
        onAccent = Color.White,
        onPrimaryContainerDark = Color(0xFFD9CFFF),
        onPrimaryContainerLight = Color(0xFF392399),
        secondaryDark = Color(0xFF9F85FF),
        secondaryLight = Color(0xFF6D4AFF),
        secondarySoftDark = Color(0xFF272047),
        secondarySoftLight = Color(0xFFEEE9FF),
        onSecondary = Color.White,
        tertiaryDark = Color(0xFFC084FC),
        tertiaryLight = Color(0xFF9333EA),
        tertiarySoftDark = Color(0xFF2B1D40),
        tertiarySoftLight = Color(0xFFF3E8FF),
        highlightDark = Color(0xFFA78BFA),
        highlightLight = Color(0xFF7C3AED),
        highlightSoftDark = Color(0xFF282045),
        highlightSoftLight = Color(0xFFEDE9FE),
        onHighlight = Color(0xFF141024),
        trendGainDark = Color(0xFF4F38B8),
        trendGainLight = Color(0xFF7B5CFF),
        trendLossDark = Color(0xFF7A2E7A),
        trendLossLight = Color(0xFFB446B4),
        chartSeries = listOf(
            ElectricViolet,
            Color(0xFF9F85FF),
            Color(0xFF5CE1E6),
            Color(0xFF6CA8FF),
            Color(0xFFA78BFA),
            Color(0xFF38BDF8),
            Color(0xFFC084FC),
            Color(0xFF94A3B8)
        )
    ),
    BLUE(
        id = "blue",
        displayName = "Bleu",
        accentDark = Color(0xFF3B82F6),
        accentLight = Color(0xFF2563EB),
        accentSoftDark = Color(0xFF172540),
        accentSoftLight = Color(0xFFE8F1FF),
        onAccent = Color.White,
        onPrimaryContainerDark = Color(0xFFBFDBFE),
        onPrimaryContainerLight = Color(0xFF1E3A8A),
        secondaryDark = Color(0xFF38BDF8),
        secondaryLight = Color(0xFF0284C7),
        secondarySoftDark = Color(0xFF132B3D),
        secondarySoftLight = Color(0xFFE0F2FE),
        onSecondary = Color.White,
        tertiaryDark = Color(0xFF60A5FA),
        tertiaryLight = Color(0xFF1D4ED8),
        tertiarySoftDark = Color(0xFF172642),
        tertiarySoftLight = Color(0xFFDBEAFE),
        highlightDark = Color(0xFF7DD3FC),
        highlightLight = Color(0xFF0369A1),
        highlightSoftDark = Color(0xFF142C3E),
        highlightSoftLight = Color(0xFFE0F2FE),
        onHighlight = Color(0xFF0A1929),
        trendGainDark = Color(0xFF1D4ED8),
        trendGainLight = Color(0xFF2563EB),
        trendLossDark = Color(0xFF0E6B8A),
        trendLossLight = Color(0xFF0284C7),
        chartSeries = listOf(
            Color(0xFF3B82F6),
            Color(0xFF60A5FA),
            Color(0xFF38BDF8),
            Color(0xFF2DD4BF),
            Color(0xFF818CF8),
            Color(0xFF7DD3FC),
            Color(0xFFA78BFA),
            Color(0xFF94A3B8)
        )
    ),
    EMERALD(
        id = "emerald",
        displayName = "Émeraude",
        accentDark = Color(0xFF10B981),
        accentLight = Color(0xFF059669),
        accentSoftDark = Color(0xFF122D24),
        accentSoftLight = Color(0xFFE3F9F0),
        onAccent = Color.White,
        onPrimaryContainerDark = Color(0xFFA7F3D0),
        onPrimaryContainerLight = Color(0xFF064E3B),
        secondaryDark = EmeraldGreen,
        secondaryLight = Color(0xFF059669),
        secondarySoftDark = EmeraldSoftDark,
        secondarySoftLight = EmeraldSoftLight,
        onSecondary = Color.White,
        tertiaryDark = Color(0xFF2DD4BF),
        tertiaryLight = Color(0xFF0D9488),
        tertiarySoftDark = Color(0xFF122F2D),
        tertiarySoftLight = Color(0xFFCCFBF1),
        highlightDark = Color(0xFF6EE7B7),
        highlightLight = Color(0xFF047857),
        highlightSoftDark = Color(0xFF133025),
        highlightSoftLight = Color(0xFFD1FAE5),
        onHighlight = Color(0xFF052317),
        trendGainDark = Color(0xFF0E6F46),
        trendGainLight = Color(0xFF059669),
        trendLossDark = Color(0xFF0F6B66),
        trendLossLight = Color(0xFF0D9488),
        chartSeries = listOf(
            Color(0xFF10B981),
            Color(0xFF34D399),
            Color(0xFF2DD4BF),
            Color(0xFF38BDF8),
            Color(0xFF6EE7B7),
            Color(0xFF84CC16),
            Color(0xFF6CA8FF),
            Color(0xFF94A3B8)
        )
    ),
    AMBER(
        id = "amber",
        displayName = "Ambre",
        accentDark = Color(0xFFF5A623),
        accentLight = Color(0xFFD97706),
        accentSoftDark = Color(0xFF332615),
        accentSoftLight = Color(0xFFFFF4E0),
        onAccent = Color(0xFF141418),
        onPrimaryContainerDark = Color(0xFFFDE68A),
        onPrimaryContainerLight = Color(0xFF78350F),
        secondaryDark = Color(0xFFFBBF24),
        secondaryLight = Color(0xFFB45309),
        secondarySoftDark = Color(0xFF352912),
        secondarySoftLight = Color(0xFFFEF3C7),
        onSecondary = Color(0xFF141418),
        tertiaryDark = Color(0xFFFB923C),
        tertiaryLight = Color(0xFFC2410C),
        tertiarySoftDark = Color(0xFF362114),
        tertiarySoftLight = Color(0xFFFFEDD5),
        highlightDark = Color(0xFFFDE047),
        highlightLight = Color(0xFFCA8A04),
        highlightSoftDark = Color(0xFF362E12),
        highlightSoftLight = Color(0xFFFEF9C3),
        onHighlight = Color(0xFF1E1404),
        trendGainDark = Color(0xFF9A5B0B),
        trendGainLight = Color(0xFFD97706),
        trendLossDark = Color(0xFF9A3B14),
        trendLossLight = Color(0xFFC2410C),
        chartSeries = listOf(
            Color(0xFFF5A623),
            Color(0xFFFBBF24),
            Color(0xFFFB923C),
            Color(0xFF38BDF8),
            Color(0xFFA3E635),
            Color(0xFF60A5FA),
            Color(0xFFF472B6),
            Color(0xFF94A3B8)
        )
    ),
    CORAL(
        id = "coral",
        displayName = "Corail",
        accentDark = Color(0xFFFF5C5C),
        accentLight = Color(0xFFE11D48),
        accentSoftDark = Color(0xFF331B1E),
        accentSoftLight = Color(0xFFFFEAEA),
        onAccent = Color.White,
        onPrimaryContainerDark = Color(0xFFFECDD3),
        onPrimaryContainerLight = Color(0xFF881337),
        secondaryDark = Color(0xFFFB7185),
        secondaryLight = Color(0xFFE11D48),
        secondarySoftDark = Color(0xFF361A22),
        secondarySoftLight = Color(0xFFFFE4E6),
        onSecondary = Color.White,
        tertiaryDark = Color(0xFFF472B6),
        tertiaryLight = Color(0xFFDB2777),
        tertiarySoftDark = Color(0xFF36192A),
        tertiarySoftLight = Color(0xFFFCE7F3),
        highlightDark = Color(0xFFFDA4AF),
        highlightLight = Color(0xFFBE123C),
        highlightSoftDark = Color(0xFF381C22),
        highlightSoftLight = Color(0xFFFFE4E6),
        onHighlight = Color(0xFF240A10),
        trendGainDark = Color(0xFF9F2334),
        trendGainLight = Color(0xFFE11D48),
        trendLossDark = Color(0xFF88245B),
        trendLossLight = Color(0xFFBE185D),
        chartSeries = listOf(
            Color(0xFFFF5C5C),
            Color(0xFFFB7185),
            Color(0xFFF472B6),
            Color(0xFF38BDF8),
            Color(0xFFA78BFA),
            Color(0xFF2DD4BF),
            Color(0xFF6CA8FF),
            Color(0xFF94A3B8)
        )
    );

    companion object {
        fun fromId(id: String?): AppColorPalette =
            entries.firstOrNull { it.id == id } ?: VIOLET
    }
}
