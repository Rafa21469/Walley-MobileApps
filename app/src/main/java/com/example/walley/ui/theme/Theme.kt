package com.example.walley.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = WalleyDarkNavy,
    onPrimary = TextLightPrimary,
    secondary = WalleyCyan,
    onSecondary = TextLightPrimary,
    background = WalleyLightBackground,
    onBackground = TextDarkPrimary,
    surface = WalleyCardWhite,
    onSurface = TextDarkPrimary,
    onSurfaceVariant = TextDarkSecondary,
    outlineVariant = WalleyCardBorder,
    surfaceContainer = WalleyDarkNavy
)

private val DarkColorScheme = darkColorScheme(
    primary = WalleyCyan,
    onPrimary = WalleyDarkNavy,
    secondary = WalleyLimeYellow,
    onSecondary = TextDarkPrimary,
    background = Color(0xFF070E17),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF162A45),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF2B476E),
    surfaceContainer = Color(0xFF0F233D)
)

@Composable
fun WalleyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
