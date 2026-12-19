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
    background = LightBackgroundFixed,
    onBackground = InkFixed,
    surface = LightCardFixed,
    onSurface = InkFixed,
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = LightBorderFixed,
    surfaceContainer = WalleyDarkNavy
)

private val DarkColorScheme = darkColorScheme(
    primary = WalleyCyan,
    onPrimary = WalleyDarkNavy,
    secondary = WalleyLimeYellow,
    onSecondary = InkFixed,
    background = DarkBackgroundFixed,
    onBackground = Color(0xFFFFFFFF),
    surface = DarkCardFixed,
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = DarkTextSecondaryFixed,
    outlineVariant = DarkBorderFixed,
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
