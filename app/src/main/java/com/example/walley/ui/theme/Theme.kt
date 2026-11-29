package com.example.walley.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = WalleyDarkNavy,
    onPrimary = TextLightPrimary,
    secondary = WalleyCyan,
    onSecondary = TextLightPrimary,
    background = WalleyLightBackground,
    onBackground = TextDarkPrimary,
    surface = WalleyCardWhite,
    onSurface = TextDarkPrimary
)

@Composable
fun WalleyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        content = content
    )
}
