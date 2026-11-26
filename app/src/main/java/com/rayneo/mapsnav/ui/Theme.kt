package com.rayneo.mapsnav.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF0A0F0C)
val SurfaceDark = Color(0xFF121A15)
val SurfaceElevated = Color(0xFF1A261F)
val WaveguideGreen = Color(0xFF00E676)
val WaveguideBright = Color(0xFF5CFF9D)
val WaveguideDim = Color(0xFF1F4D34)
val TextPrimary = Color(0xFFEAF5EE)
val TextSecondary = Color(0xFF9AB3A4)
val WarningAmber = Color(0xFFFFCA28)
val ErrorCoral = Color(0xFFFF6E6E)

private val RayNeoColorScheme = darkColorScheme(
    primary = WaveguideGreen,
    onPrimary = Color(0xFF042112),
    primaryContainer = WaveguideDim,
    onPrimaryContainer = WaveguideBright,
    secondary = Color(0xFF69F0AE),
    onSecondary = Color(0xFF052414),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = ErrorCoral,
    onError = Color(0xFF2B0000)
)

@Composable
fun RayNeoMapsNavTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RayNeoColorScheme,
        content = content
    )
}
