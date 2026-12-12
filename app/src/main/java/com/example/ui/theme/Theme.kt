package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.preferences.UiScaleMode

data class TvLayoutMetrics(
    val cardWidth: Dp = 256.dp,
    val horizontalPadding: Dp = 28.dp,
    val gridColumns: Int = 3,
    val isLowRam: Boolean = false
)

val LocalTvMetrics = staticCompositionLocalOf { TvLayoutMetrics() }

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
    availableWidthDp: Int = 960,
    uiScaleMode: UiScaleMode = UiScaleMode.AUTO,
    isLowRam: Boolean = false,
    content: @Composable () -> Unit
) {
    val effectiveCompact = when (uiScaleMode) {
        UiScaleMode.HD_720 -> true
        UiScaleMode.FHD_1080 -> false
        UiScaleMode.UHD_4K -> false
        UiScaleMode.AUTO -> availableWidthDp < 840
    }

    val metrics = when {
        uiScaleMode == UiScaleMode.UHD_4K || (!effectiveCompact && availableWidthDp >= 1200) -> TvLayoutMetrics(
            cardWidth = 280.dp,
            horizontalPadding = 36.dp,
            gridColumns = 4,
            isLowRam = isLowRam
        )
        effectiveCompact -> TvLayoutMetrics(
            cardWidth = 216.dp,
            horizontalPadding = 20.dp,
            gridColumns = 3,
            isLowRam = isLowRam
        )
        else -> TvLayoutMetrics(
            cardWidth = 248.dp,
            horizontalPadding = 28.dp,
            gridColumns = 3,
            isLowRam = isLowRam
        )
    }

    CompositionLocalProvider(LocalTvMetrics provides metrics) {
        MaterialTheme(
            colorScheme = YourTubeTvDarkScheme,
            typography = YourTubeTypography,
            shapes = YourTubeShapes,
            content = content
        )
    }
}
