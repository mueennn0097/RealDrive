package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.save.AppThemeMode

val LocalRealDrivePalette = staticCompositionLocalOf { PremiumDarkPalette }

val rdColors: RealDrivePalette
    @Composable
    @ReadOnlyComposable
    get() = LocalRealDrivePalette.current

private fun buildDarkColorScheme(p: RealDrivePalette) = darkColorScheme(
    primary = p.cyan,
    onPrimary = p.textOnBrightAccent,
    primaryContainer = p.surfaceElevated,
    onPrimaryContainer = p.textPrimary,
    secondary = p.gold,
    onSecondary = p.textOnBrightAccent,
    secondaryContainer = p.surface,
    onSecondaryContainer = p.textPrimary,
    tertiary = p.emerald,
    onTertiary = p.textOnBrightAccent,
    background = p.background,
    onBackground = p.textPrimary,
    surface = p.surface,
    onSurface = p.textPrimary,
    surfaceVariant = p.surfaceElevated,
    onSurfaceVariant = p.textSecondary,
    outline = p.border,
    error = p.racingRed,
    onError = Color.White
)

private fun buildLightColorScheme(p: RealDrivePalette) = lightColorScheme(
    primary = p.electricBlue,
    onPrimary = Color.White,
    primaryContainer = p.surfaceMuted,
    onPrimaryContainer = p.textPrimary,
    secondary = p.gold,
    onSecondary = Color.White,
    secondaryContainer = p.backgroundSecondary,
    onSecondaryContainer = p.textPrimary,
    tertiary = p.emerald,
    onTertiary = Color.White,
    background = p.background,
    onBackground = p.textPrimary,
    surface = p.surface,
    onSurface = p.textPrimary,
    surfaceVariant = p.backgroundSecondary,
    onSurfaceVariant = p.textSecondary,
    outline = p.border,
    error = p.racingRed,
    onError = Color.White
)

private val RealDriveShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

@Composable
fun RealDriveTheme(
    themeMode: AppThemeMode = AppThemeMode.PREMIUM_DARK,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val basePalette = when (themeMode) {
        AppThemeMode.PREMIUM_DARK -> PremiumDarkPalette
        AppThemeMode.PREMIUM_LIGHT -> PremiumLightPalette
    }
    val palette = if (highContrast) {
        if (basePalette.isDark) {
            basePalette.copy(
                border = Color(0x66FFFFFF),
                panelBorder = Color(0x66FFFFFF),
                textSecondary = Color(0xFFE5E8EC),
                textDim = Color(0xFFE5E8EC)
            )
        } else {
            basePalette.copy(
                border = Color(0x6614161A),
                panelBorder = Color(0x6614161A),
                textSecondary = Color(0xFF14161A),
                textDim = Color(0xFF14161A)
            )
        }
    } else basePalette

    val colorScheme = if (palette.isDark) buildDarkColorScheme(palette) else buildLightColorScheme(palette)

    CompositionLocalProvider(LocalRealDrivePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RealDriveTypography,
            shapes = RealDriveShapes,
            content = content
        )
    }
}
