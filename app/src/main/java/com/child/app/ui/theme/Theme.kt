package com.child.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = PrimaryPurple,
    onPrimary = White,
    primaryContainer = Color(0xFFE0E0FF),
    onPrimaryContainer = Color(0xFF00006E),
    surface = White,
    onSurface = TextPrimary,
    background = GhostGray,
    onBackground = TextPrimary,
    outlineVariant = DividerColor,
    error = Color(0xFFB00020),
    onError = Color.White,
    errorContainer = Color(0xFFFFEBEE),
    onErrorContainer = Color(0xFFC62828),
    surfaceVariant = Color(0xFFF1F0F7),
    onSurfaceVariant = TextSecondary
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryPurpleDark,
    onPrimary = BackgroundDark,
    primaryContainer = Color(0xFF3F3F90),
    onPrimaryContainer = Color(0xFFE0E0FF),
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    outlineVariant = DividerColor,
    error = Color(0xFFCF6679),
    onError = Color.Black,
    errorContainer = Color(0xFFB00020),
    onErrorContainer = Color(0xFFFFB4AB),
    surfaceVariant = Color(0xFF44474E),
    onSurfaceVariant = TextSecondaryDark
)

@Composable
fun ChildControlTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
