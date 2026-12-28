package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CyberLottoColorScheme = darkColorScheme(
    primary = EuroBlue,
    onPrimary = TextPrimary,
    primaryContainer = EuroBlueContainer,
    onPrimaryContainer = EuroBlueBright,
    secondary = StarGold,
    onSecondary = TextOnAccent,
    secondaryContainer = StarGoldContainer,
    onSecondaryContainer = StarGoldBright,
    tertiary = AlpineMint,
    onTertiary = TextOnAccent,
    tertiaryContainer = AlpineMintContainer,
    onTertiaryContainer = AlpineMint,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = ElevatedCard,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = BorderSlate,
    outline = BorderSlate,
    outlineVariant = BorderSubtle,
    error = ErrorCoral,
    onError = TextPrimary,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = ErrorCoral,
)

private val CyberLottoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun CyberLottoTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CyberLottoColorScheme,
        typography = Typography,
        shapes = CyberLottoShapes,
        content = content,
    )
}
