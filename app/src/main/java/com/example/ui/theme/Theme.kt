package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CircleHubLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = EmeraldSecondary,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = OnEmeraldContainer,
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = SocialCanvas,
    onBackground = SocialInk,
    surface = SocialSurface,
    onSurface = SocialInk,
    surfaceVariant = SocialSurfaceVariant,
    onSurfaceVariant = SocialMutedInk,
    outline = SocialOutline,
    error = LoveCrimson,
    onError = Color.White,
    errorContainer = LoveCrimsonContainer,
    onErrorContainer = OnLoveCrimsonContainer
)

private val CircleHubDarkColorScheme = darkColorScheme(
    primary = CobaltDarkPrimary,
    onPrimary = Color(0xFF061E42),
    primaryContainer = CobaltDarkContainer,
    onPrimaryContainer = OnCobaltDarkContainer,
    secondary = EmeraldDarkSecondary,
    onSecondary = Color(0xFF052914),
    secondaryContainer = EmeraldDarkContainer,
    onSecondaryContainer = OnEmeraldDarkContainer,
    tertiary = AmberDarkTertiary,
    onTertiary = Color(0xFF332000),
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = OnAmberDarkContainer,
    background = NightSocialBg,
    onBackground = NightSocialInk,
    surface = NightSocialSurface,
    onSurface = NightSocialInk,
    surfaceVariant = NightSocialSurfaceVariant,
    onSurfaceVariant = NightSocialMuted,
    outline = NightSocialOutline,
    error = Color(0xFFFF8DA1),
    onError = Color(0xFF5F0A1D),
    errorContainer = Color(0xFF7D1128),
    onErrorContainer = Color(0xFFFFD9DF)
)

val CircleHubShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CircleHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CircleHubDarkColorScheme else CircleHubLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CircleHubTypography,
        shapes = CircleHubShapes,
        content = content
    )
}
