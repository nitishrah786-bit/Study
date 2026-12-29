package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = RosePrimaryLight,
    onPrimary = OnRosePrimaryLight,
    primaryContainer = RosePrimaryContainerLight,
    onPrimaryContainer = OnRosePrimaryContainerLight,
    secondary = PlumSecondaryLight,
    onSecondary = OnPlumSecondaryLight,
    secondaryContainer = PlumSecondaryContainerLight,
    onSecondaryContainer = OnPlumSecondaryContainerLight,
    tertiary = HoneyTertiaryLight,
    onTertiary = OnHoneyTertiaryLight,
    tertiaryContainer = HoneyTertiaryContainerLight,
    onTertiaryContainer = OnHoneyTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColors = darkColorScheme(
    primary = RosePrimaryDark,
    onPrimary = OnRosePrimaryDark,
    primaryContainer = RosePrimaryContainerDark,
    onPrimaryContainer = OnRosePrimaryContainerDark,
    secondary = PlumSecondaryDark,
    onSecondary = OnPlumSecondaryDark,
    secondaryContainer = PlumSecondaryContainerDark,
    onSecondaryContainer = OnPlumSecondaryContainerDark,
    tertiary = HoneyTertiaryDark,
    onTertiary = OnHoneyTertiaryDark,
    tertiaryContainer = HoneyTertiaryContainerDark,
    onTertiaryContainer = OnHoneyTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val MyLoveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MyLoveAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MyLoveTypography,
        shapes = MyLoveShapes,
        content = content
    )
}
