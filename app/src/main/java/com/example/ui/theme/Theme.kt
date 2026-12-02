package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StudioDarkColorScheme = darkColorScheme(
    primary = LedBlue,
    onPrimary = Color.Black,
    secondary = LedGreen,
    onSecondary = Color.Black,
    tertiary = LedAmber,
    background = ChassisDark,
    onBackground = SilkScreenWhite,
    surface = ChassisMid,
    onSurface = SilkScreenWhite,
    surfaceVariant = ChassisLight,
    onSurfaceVariant = SilkScreenMuted,
    error = LedRed
)

@Composable
fun MixLiveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography,
        content = content
    )
}
