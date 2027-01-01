package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorShiftHighest = androidx.compose.ui.graphics.Color(0xFF212D45)

private val NovaraColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = IonIndigo,
    onSecondary = OnIonIndigo,
    secondaryContainer = IonIndigoContainer,
    onSecondaryContainer = IonIndigo,
    tertiary = EmeraldSignal,
    onTertiary = ObsidianBase,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldSignal,
    error = CrimsonAlert,
    onError = ObsidianBase,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert,
    background = ObsidianBase,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBase,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = ColorShiftHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle
)

val NovaraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NovaraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NovaraColorScheme,
        typography = NovaraTypography,
        shapes = NovaraShapes,
        content = content
    )
}
