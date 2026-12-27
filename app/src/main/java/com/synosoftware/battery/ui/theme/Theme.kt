package com.synosoftware.battery.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val LightColors = lightColorScheme(
    primary = Teal600,
    onPrimary = Color.White,
    primaryContainer = Teal300,
    onPrimaryContainer = Teal600,
    secondary = Amber600,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = Green300,
    onTertiary = Color.Black,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = Slate500,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    errorContainer = LightErrorContainer,
    onError = Color.White,
    onErrorContainer = LightOnErrorContainer,
    surfaceTint = Teal600,
)

private val DarkColors = darkColorScheme(
    primary = Teal300,
    onPrimary = Slate950,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = Slate300,
    onSecondary = Slate950,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = Green300,
    onTertiary = Slate950,
    tertiaryContainer = Amber300,
    onTertiaryContainer = Slate950,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkBackground,
    onSurface = DarkOnSurface,
    surfaceVariant = Slate600,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = Slate500,
    outlineVariant = DarkOutlineVariant,
    error = Red300,
    errorContainer = DarkErrorContainer,
    onError = Color.White,
    onErrorContainer = DarkOnErrorContainer,
    surfaceTint = Teal300,
)

internal val ColorScheme.isDark: Boolean
    get() = surface.luminance() < 0.5f

/** The outline of a drawn battery. */
val ColorScheme.rim: Color
    get() = if (isDark) DarkRim else LightRim

/** The empty part of a drawn battery. */
val ColorScheme.glass: Color
    get() = if (isDark) DarkGlass else LightGlass

/** Marks a state the person may want to act on. Material's scheme has no role for it. */
val ColorScheme.caution: Color
    get() = if (isDark) Amber300 else Amber600

@Composable
fun BatteryTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = AppShapes,
        typography = AppTypography,
    ) {
        // Text on the backdrop stands on no Surface that sets its colour.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content = content)
    }
}
