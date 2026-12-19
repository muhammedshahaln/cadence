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
    primary = ObsidianInk,
    onPrimary = Alabaster,
    primaryContainer = WarmStone,
    onPrimaryContainer = ObsidianInk,
    secondary = BrushedBronze,
    onSecondary = PureIvory,
    secondaryContainer = ChampagneMist,
    onSecondaryContainer = DeepBronze,
    tertiary = MutedSage,
    onTertiary = PureIvory,
    tertiaryContainer = SageMist,
    onTertiaryContainer = DeepSage,
    background = Alabaster,
    onBackground = ObsidianInk,
    surface = Alabaster,
    onSurface = ObsidianInk,
    surfaceVariant = Travertine,
    onSurfaceVariant = WarmTaupe,
    surfaceContainerLowest = PureIvory,
    surfaceContainerLow = Travertine,
    surfaceContainer = WarmStone,
    surfaceContainerHigh = ChampagneMist,
    surfaceContainerHighest = HairlineSand,
    outline = SubtleAsh,
    outlineVariant = HairlineSand,
    error = DeepTerracotta,
    onError = PureIvory,
    errorContainer = TerracottaMist,
    onErrorContainer = DeepTerracotta
)

private val DarkColors = darkColorScheme(
    primary = ChampagneIvory,
    onPrimary = ObsidianBg,
    primaryContainer = WarmGraphite,
    onPrimaryContainer = ChampagneIvory,
    secondary = DarkGold,
    onSecondary = ObsidianBg,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = ChampagneIvory,
    tertiary = DarkSage,
    onTertiary = ObsidianBg,
    tertiaryContainer = DarkSageContainer,
    onTertiaryContainer = ChampagneIvory,
    background = ObsidianBg,
    onBackground = ChampagneIvory,
    surface = ObsidianBg,
    onSurface = ChampagneIvory,
    surfaceVariant = SmokedUmber,
    onSurfaceVariant = WarmSandText,
    surfaceContainerLowest = DeepCharcoal,
    surfaceContainerLow = SmokedUmber,
    surfaceContainer = WarmGraphite,
    surfaceContainerHigh = HairlineBronze,
    surfaceContainerHighest = HairlineBronze,
    outline = WarmSandText,
    outlineVariant = HairlineBronze,
    error = DarkTerracotta,
    onError = ObsidianBg,
    errorContainer = DarkTerracottaContainer,
    onErrorContainer = ChampagneIvory
)

val CadenceShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CadenceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = CadenceTypography,
        shapes = CadenceShapes,
        content = content
    )
}
