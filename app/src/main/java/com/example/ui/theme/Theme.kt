package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BiueDarkColorScheme = darkColorScheme(
    primary = BiueCobalt,
    onPrimary = Color.White,
    primaryContainer = BiueSurfaceBright,
    onPrimaryContainer = BiueIce,
    secondary = BiueCyan,
    onSecondary = BiueObsidian,
    secondaryContainer = BiueSurfaceElevated,
    onSecondaryContainer = BiueSky,
    tertiary = BiueSky,
    onTertiary = BiueObsidian,
    background = BiueObsidian,
    onBackground = BiueTextPrimary,
    surface = BiueMidnight,
    onSurface = BiueTextPrimary,
    surfaceVariant = BiueSurface,
    onSurfaceVariant = BiueTextSecondary,
    surfaceContainerLow = BiueMidnight,
    surfaceContainer = BiueSurface,
    surfaceContainerHigh = BiueSurfaceElevated,
    surfaceContainerHighest = BiueSurfaceBright,
    outline = BiueOutline,
    outlineVariant = BiueSurfaceElevated,
    error = BiueError,
    onError = Color.White
)

private val BiueLightColorScheme = lightColorScheme(
    primary = BiueLightPrimary,
    onPrimary = Color.White,
    primaryContainer = BiueIce,
    onPrimaryContainer = BiueMidnight,
    secondary = BiueLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = BiueLightSurfaceVariant,
    onSecondaryContainer = BiueLightText,
    background = BiueLightBackground,
    onBackground = BiueLightText,
    surface = BiueLightSurface,
    onSurface = BiueLightText,
    surfaceVariant = BiueLightSurfaceVariant,
    onSurfaceVariant = BiueLightMuted,
    outline = Color(0xFFBFDBFE),
    error = BiueError,
    onError = Color.White
)

val BiueShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BiueChatTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BiueDarkColorScheme else BiueLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BiueTypography,
        shapes = BiueShapes,
        content = content
    )
}
