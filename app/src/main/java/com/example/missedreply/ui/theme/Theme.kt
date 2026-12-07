package com.example.missedreply.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F5BEA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE4FF),
    onPrimaryContainer = Color(0xFF0B1F66),
    secondary = Color(0xFF5B6478),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E4F0),
    onSecondaryContainer = Color(0xFF181D2B),
    tertiary = Color(0xFF00897B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD0F2EC),
    onTertiaryContainer = Color(0xFF00201C),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF1A1C22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C22),
    surfaceVariant = Color(0xFFE8EBF4),
    onSurfaceVariant = Color(0xFF454A5A),
    error = Color(0xFFD93025),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE6E3),
    onErrorContainer = Color(0xFF5C0B05),
    outline = Color(0xFF7A8094)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB4C5FF),
    onPrimary = Color(0xFF002A78),
    primaryContainer = Color(0xFF1B3FA8),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFFC3C8DC),
    onSecondary = Color(0xFF2C3142),
    secondaryContainer = Color(0xFF424859),
    onSecondaryContainer = Color(0xFFE0E4F0),
    tertiary = Color(0xFF6DD5C6),
    onTertiary = Color(0xFF00382F),
    tertiaryContainer = Color(0xFF005046),
    onTertiaryContainer = Color(0xFFD0F2EC),
    background = Color(0xFF101218),
    onBackground = Color(0xFFE3E5EC),
    surface = Color(0xFF181B23),
    onSurface = Color(0xFFE3E5EC),
    surfaceVariant = Color(0xFF2A2E3A),
    onSurfaceVariant = Color(0xFFC3C7D4),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1A15),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8E93A6)
)

@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content
    )
}
