package com.chahsamosa.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = KulhadTerracotta,
    onPrimary = Color.White,
    primaryContainer = KulhadContainerLight,
    onPrimaryContainer = MasalaEspresso,
    secondary = CuttingChaiAmber,
    onSecondary = Color.White,
    secondaryContainer = ChaiAmberContainerLight,
    onSecondaryContainer = MasalaEspresso,
    tertiary = MintChutneyGreen,
    onTertiary = Color.White,
    tertiaryContainer = MintContainerLight,
    onTertiaryContainer = Color(0xFF0A361C),
    background = MalaiCream,
    onBackground = MasalaEspresso,
    surface = WarmParchment,
    onSurface = MasalaEspresso,
    surfaceVariant = SoftClaySurface,
    onSurfaceVariant = RoastedCinnamon,
    outline = WarmOutline,
    outlineVariant = Color(0xFFEBDCD0),
    error = ErrorCrimsonLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410002),
)

private val DarkColorScheme = darkColorScheme(
    primary = KulhadTerracottaDark,
    onPrimary = Color(0xFF440F04),
    primaryContainer = KulhadContainerDark,
    onPrimaryContainer = KulhadContainerLight,
    secondary = CuttingChaiAmberDark,
    onSecondary = Color(0xFF3E2400),
    secondaryContainer = ChaiAmberContainerDark,
    onSecondaryContainer = ChaiAmberContainerLight,
    tertiary = MintChutneyGreenDark,
    onTertiary = Color(0xFF00391A),
    tertiaryContainer = MintContainerDark,
    onTertiaryContainer = MintContainerLight,
    background = RoastedCharcoal,
    onBackground = CreamInkDark,
    surface = ElevatedEspresso,
    onSurface = CreamInkDark,
    surfaceVariant = DarkClaySurface,
    onSurfaceVariant = MutedCreamDark,
    outline = DarkWarmOutline,
    outlineVariant = Color(0xFF3F2E26),
    error = ErrorCrimsonDark,
    onError = Color(0xFF690005),
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorContainerLight,
)

val ChahSamosaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ChahSamosaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ChahSamosaTypography,
        shapes = ChahSamosaShapes,
        content = content,
    )
}
