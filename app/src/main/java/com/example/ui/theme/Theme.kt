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
    primary = ClinicBluePrimary,
    onPrimary = ClinicBlueOnPrimary,
    primaryContainer = ClinicBlueContainer,
    onPrimaryContainer = ClinicBlueOnContainer,
    secondary = ClinicRoyalSecondary,
    onSecondary = ClinicRoyalOnSecondary,
    secondaryContainer = ClinicRoyalContainer,
    onSecondaryContainer = ClinicRoyalOnContainer,
    tertiary = ClinicCyanTertiary,
    onTertiary = ClinicCyanOnTertiary,
    tertiaryContainer = ClinicCyanContainer,
    onTertiaryContainer = ClinicCyanOnContainer,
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
    primary = ClinicBluePrimaryDark,
    onPrimary = ClinicBlueOnPrimaryDark,
    primaryContainer = ClinicBlueContainerDark,
    onPrimaryContainer = ClinicBlueOnContainerDark,
    secondary = ClinicRoyalSecondary,
    onSecondary = ClinicRoyalOnSecondary,
    secondaryContainer = ClinicSurfaceVariantDark,
    onSecondaryContainer = ClinicOnSurfaceDark,
    tertiary = ClinicCyanTertiary,
    onTertiary = ClinicCyanOnTertiary,
    tertiaryContainer = ClinicCyanContainer,
    onTertiaryContainer = ClinicCyanOnContainer,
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
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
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
