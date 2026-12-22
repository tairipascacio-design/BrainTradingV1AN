package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FoundryDarkScheme = darkColorScheme(
    primary = NeuralCyan,
    onPrimary = VoidBlack,
    primaryContainer = NeuralCyanDim,
    onPrimaryContainer = NeuralCyan,
    secondary = FoundryAmber,
    onSecondary = VoidBlack,
    secondaryContainer = FoundryAmberDim,
    onSecondaryContainer = FoundryAmber,
    tertiary = VectorBlue,
    onTertiary = VoidBlack,
    tertiaryContainer = VectorBlueDim,
    onTertiaryContainer = VectorBlue,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = SurfaceDeck,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = SurfaceDeck,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceHigh,
    outline = BorderHairline,
    outlineVariant = BorderHairline,
    error = SignalShort,
    onError = VoidBlack,
    errorContainer = SignalShortDim,
    onErrorContainer = SignalShort
)

private val FoundryShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun FoundryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FoundryDarkScheme,
        typography = Typography,
        shapes = FoundryShapes,
        content = content
    )
}
