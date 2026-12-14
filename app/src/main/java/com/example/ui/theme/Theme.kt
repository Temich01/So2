package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = TacticalGold,
    onPrimary = ObsidianBg,
    primaryContainer = TacticalSurfaceVariant,
    onPrimaryContainer = TacticalGoldLight,
    secondary = CtCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = CtDark,
    onSecondaryContainer = CtCyan,
    tertiary = TerroristCrimson,
    onTertiary = TextPrimary,
    tertiaryContainer = TerroristDark,
    onTertiaryContainer = TerroristAmber,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = TacticalSurface,
    onSurface = TextPrimary,
    surfaceVariant = TacticalSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = TacticalBorder,
    error = DangerRed,
    onError = TextPrimary
)

private val TacticalShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun StrikeOpsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content
    )
}
