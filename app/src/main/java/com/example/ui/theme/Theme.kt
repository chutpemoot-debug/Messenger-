package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val MessengerLightColorScheme = lightColorScheme(
    primary = MessengerBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F3FF),
    onPrimaryContainer = MessengerRoyalBlue,
    secondary = MessengerPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8FF),
    onSecondaryContainer = Color(0xFF4A0080),
    tertiary = MessengerPink,
    onTertiary = Color.White,
    background = MessengerLightBackground,
    onBackground = MessengerLightOnSurface,
    surface = MessengerLightSurface,
    onSurface = MessengerLightOnSurface,
    surfaceVariant = MessengerLightSurfaceVariant,
    onSurfaceVariant = MessengerLightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = MessengerLightSurfaceVariant,
    surfaceContainerHigh = MessengerLightBubbleReceived,
    outline = MessengerLightOutline,
    outlineVariant = Color(0xFFE4E6EB)
)

private val MessengerDarkColorScheme = darkColorScheme(
    primary = MessengerBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2E5C),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = MessengerPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF321452),
    onSecondaryContainer = Color(0xFFEAD6FF),
    tertiary = MessengerPink,
    onTertiary = Color.White,
    background = MessengerDarkBackground,
    onBackground = MessengerDarkOnSurface,
    surface = MessengerDarkSurface,
    onSurface = MessengerDarkOnSurface,
    surfaceVariant = MessengerDarkSurfaceVariant,
    onSurfaceVariant = MessengerDarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF141516),
    surfaceContainer = MessengerDarkSurfaceVariant,
    surfaceContainerHigh = MessengerDarkBubbleReceived,
    outline = MessengerDarkOutline,
    outlineVariant = Color(0xFF2D2E30)
)

val MessengerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MessengerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) MessengerDarkColorScheme else MessengerLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MessengerTypography,
        shapes = MessengerShapes,
        content = content
    )
}
