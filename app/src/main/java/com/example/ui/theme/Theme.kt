package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val YourTubeTvDarkScheme = darkColorScheme(
    primary = YtTvRed,
    onPrimary = Color.White,
    primaryContainer = YtTvRedContainer,
    onPrimaryContainer = Color.White,
    secondary = YtTvInfoBlue,
    onSecondary = Color.Black,
    secondaryContainer = YtTvChipSurface,
    onSecondaryContainer = YtTvTextPrimary,
    tertiary = YtTvSponsorGreen,
    onTertiary = Color.Black,
    background = YtTvBackground,
    onBackground = YtTvTextPrimary,
    surface = YtTvRailSurface,
    onSurface = YtTvTextPrimary,
    surfaceVariant = YtTvCardSurface,
    onSurfaceVariant = YtTvTextSecondary,
    outline = YtTvDivider,
    outlineVariant = YtTvTextMuted
)

val YourTubeShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun YourTubeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = YourTubeTvDarkScheme,
        typography = YourTubeTypography,
        shapes = YourTubeShapes,
        content = content
    )
}
