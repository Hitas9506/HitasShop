package com.example.hitasshop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val HitasLightColors = lightColorScheme(
    primary = HitasColors.Accent,
    onPrimary = Color.White,
    secondary = HitasColors.Ink,
    onSecondary = Color.White,
    background = HitasColors.Background,
    onBackground = HitasColors.Ink,
    surface = HitasColors.Background,
    onSurface = HitasColors.Ink,
    surfaceVariant = HitasColors.SurfaceMuted,
    onSurfaceVariant = HitasColors.InkMuted,
    outline = HitasColors.Border,
    error = HitasColors.Accent,
    onError = Color.White,
    errorContainer = HitasColors.AccentTint,
    onErrorContainer = HitasColors.Accent,
)

@Composable
fun HitasShopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HitasLightColors,
        typography = HitasTypography,
        shapes = HitasShapes,
        content = content,
    )
}
