package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ClinicTealPrimary,
    onPrimary = ClinicTealOnPrimary,
    primaryContainer = ClinicTealContainer,
    onPrimaryContainer = ClinicTealOnContainer,
    secondary = ClinicSlateSecondary,
    onSecondary = ClinicSlateOnSecondary,
    secondaryContainer = ClinicSlateContainer,
    onSecondaryContainer = ClinicSlateOnContainer,
    tertiary = ClinicAmberTertiary,
    onTertiary = ClinicAmberOnTertiary,
    tertiaryContainer = ClinicAmberContainer,
    onTertiaryContainer = ClinicAmberOnContainer,
    background = ClinicBackgroundLight,
    onBackground = ClinicOnSurfaceLight,
    surface = ClinicSurfaceLight,
    onSurface = ClinicOnSurfaceLight,
    surfaceVariant = ClinicSurfaceVariantLight,
    onSurfaceVariant = ClinicOnSurfaceVariantLight,
    outline = ClinicOutlineLight,
    error = StatusUnavailableRed,
    errorContainer = StatusUnavailableContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = ClinicTealPrimaryDark,
    onPrimary = ClinicTealOnPrimaryDark,
    primaryContainer = ClinicTealContainerDark,
    onPrimaryContainer = ClinicTealOnContainerDark,
    secondary = ClinicSlateContainer,
    onSecondary = ClinicSlateOnContainer,
    secondaryContainer = ClinicSurfaceVariantDark,
    onSecondaryContainer = ClinicOnSurfaceDark,
    tertiary = ClinicAmberContainer,
    onTertiary = ClinicAmberOnContainer,
    tertiaryContainer = ClinicAmberTertiary,
    onTertiaryContainer = ClinicAmberContainer,
    background = ClinicBackgroundDark,
    onBackground = ClinicOnSurfaceDark,
    surface = ClinicSurfaceDark,
    onSurface = ClinicOnSurfaceDark,
    surfaceVariant = ClinicSurfaceVariantDark,
    onSurfaceVariant = ClinicOnSurfaceVariantDark,
    outline = ClinicOutlineDark,
    error = StatusUnavailableRed,
    errorContainer = StatusUnavailableContainer,
)

private val ClinicShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ClinicQueueTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClinicTypography,
        shapes = ClinicShapes,
        content = content,
    )
}
