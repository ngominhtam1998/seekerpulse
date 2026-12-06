package com.seekerpulse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SeekerObsidianScheme = darkColorScheme(
    primary = SolanaEmerald,
    onPrimary = Color(0xFF04130D),
    primaryContainer = SolanaEmeraldDim,
    onPrimaryContainer = SolanaEmerald,
    secondary = SolanaViolet,
    onSecondary = Color.White,
    secondaryContainer = SolanaVioletDim,
    onSecondaryContainer = Color(0xFFD8B4FE),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianBorder,
    error = RiskHigh,
    onError = Color.White,
)

@Composable
fun SeekerpulseTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SeekerObsidianScheme,
        typography = Typography,
        content = content,
    )
}
