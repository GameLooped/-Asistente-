package com.accesibilidad.asistente.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AsistenteDarkColorScheme = darkColorScheme(
    primary          = AccentCyan,
    secondary        = AccentOrange,
    tertiary         = AccentGreen,
    background       = PrimaryDark,
    surface          = SecondaryDark,
    surfaceVariant   = TertiaryDark,
    onPrimary        = PrimaryDark,
    onSecondary      = TextPrimary,
    onTertiary       = PrimaryDark,
    onBackground     = TextPrimary,
    onSurface        = TextPrimary,
    onSurfaceVariant = TextSecondary,
)

@Composable
fun AsistenteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AsistenteDarkColorScheme,
        content     = content
    )
}
