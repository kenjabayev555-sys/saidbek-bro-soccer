package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SaidbekSoccerColorScheme = darkColorScheme(
    primary = ElectricPurple,
    onPrimary = CrispWhite,
    primaryContainer = ElectricPurpleContainer,
    onPrimaryContainer = ElectricPurpleBright,
    secondary = PitchTurfBright,
    onSecondary = PitchBlack,
    secondaryContainer = PitchEmeraldCard,
    onSecondaryContainer = PitchTurfGlow,
    tertiary = StadiumGold,
    onTertiary = PitchBlack,
    background = PitchBlack,
    onBackground = CrispWhite,
    surface = PitchObsidian,
    onSurface = CrispWhite,
    surfaceVariant = PitchEmeraldDeep,
    onSurfaceVariant = MutedSlate,
    outline = SubtleBorder,
    error = MatchCoralRed,
    onError = CrispWhite,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun SaidbekSoccerTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SaidbekSoccerColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
