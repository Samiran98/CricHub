package com.crichub.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PitchEmerald,
    onPrimary = Color.White,
    primaryContainer = MintTint,
    onPrimaryContainer = PitchEmerald,
    secondary = OutfieldGreen,
    onSecondary = Color.White,
    secondaryContainer = TurfSurfaceAlt,
    onSecondaryContainer = ForestHero,
    tertiary = ChampionshipAmber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = TurfCream,
    onBackground = InkCharcoal,
    surface = TurfSurface,
    onSurface = InkCharcoal,
    surfaceVariant = TurfSurfaceAlt,
    onSurfaceVariant = InkMuted,
    outline = BorderLight,
    outlineVariant = BorderLight,
    error = LeatherCrimson,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = FloodlightEmerald,
    onPrimary = Color(0xFF052E1E),
    primaryContainer = Color(0xFF12382A),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF6EE7B7),
    onSecondary = Color(0xFF052E1E),
    secondaryContainer = Color(0xFF1F2937),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = ChampionshipGold,
    onTertiary = Color(0xFF2B1700),
    tertiaryContainer = Color(0xFF3B280D),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = NightPitchBg,
    onBackground = InkLight,
    surface = NightPitchSurface,
    onSurface = InkLight,
    surfaceVariant = NightPitchSurfaceAlt,
    onSurfaceVariant = InkLightMuted,
    outline = BorderDark,
    outlineVariant = BorderDark,
    error = LeatherCrimsonDark,
    onError = Color(0xFF3A0808),
    errorContainer = Color(0xFF3B1619),
    onErrorContainer = Color(0xFFFECACA),
)

val CricHubShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

object CricHubThemeTokens {
    val colors: CricHubSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCricHubColors.current
}

@Composable
fun CricHubTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalCricHubColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CricHubTypography,
            shapes = CricHubShapes,
            content = content,
        )
    }
}

