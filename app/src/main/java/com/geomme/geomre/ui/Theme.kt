package com.geomme.geomre.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * GeommeRE is deliberately expressive (Material 3 Expressive inspired): bold typography,
 * large rounded shapes and a blue-grey / pink / amber palette derived from the original app.
 * Drawing colours are never themed - drawings always paint their own stored background colour.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF3F6070),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC6E7F8),
    onPrimaryContainer = Color(0xFF0B3345),
    secondary = Color(0xFFB01C4D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF3E001A),
    tertiary = Color(0xFF735C00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE08A),
    onTertiaryContainer = Color(0xFF261A00),
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF171C1F),
    surface = Color(0xFFF5F7FA),
    onSurface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFFDCE4E8),
    onSurfaceVariant = Color(0xFF40484C),
    outline = Color(0xFF70787C),
    outlineVariant = Color(0xFFC0C8CC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF3F6),
    surfaceContainer = Color(0xFFE9EEF1),
    surfaceContainerHigh = Color(0xFFE3EAEE),
    surfaceContainerHighest = Color(0xFFDDE5E9),
    inverseSurface = Color(0xFF2C3134),
    inverseOnSurface = Color(0xFFEDF1F4),
    inversePrimary = Color(0xFFA4CDDD),
    scrim = Color(0xFF000000)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA4CDDD),
    onPrimary = Color(0xFF0B3345),
    primaryContainer = Color(0xFF274C5D),
    onPrimaryContainer = Color(0xFFC6E7F8),
    secondary = Color(0xFFFFB1C5),
    onSecondary = Color(0xFF65002D),
    secondaryContainer = Color(0xFF8F1147),
    onSecondaryContainer = Color(0xFFFFD9E2),
    tertiary = Color(0xFFF5C34D),
    onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5A4500),
    onTertiaryContainer = Color(0xFFFFE08A),
    background = Color(0xFF101416),
    onBackground = Color(0xFFDFE3E6),
    surface = Color(0xFF101416),
    onSurface = Color(0xFFDFE3E6),
    surfaceVariant = Color(0xFF40484C),
    onSurfaceVariant = Color(0xFFC0C8CC),
    outline = Color(0xFF8A9296),
    outlineVariant = Color(0xFF40484C),
    surfaceContainerLowest = Color(0xFF0B0F11),
    surfaceContainerLow = Color(0xFF181D20),
    surfaceContainer = Color(0xFF1C2225),
    surfaceContainerHigh = Color(0xFF262C2F),
    surfaceContainerHighest = Color(0xFF31373A),
    inverseSurface = Color(0xFFDFE3E6),
    inverseOnSurface = Color(0xFF2C3134),
    inversePrimary = Color(0xFF3F6070),
    scrim = Color(0xFF000000)
)

private val GeommeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val BaseTypography = Typography()
private val GeommeTypography = BaseTypography.copy(
    displaySmall = BaseTypography.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
)

@Composable
fun GeommeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = GeommeShapes,
        typography = GeommeTypography,
        content = content
    )
}
