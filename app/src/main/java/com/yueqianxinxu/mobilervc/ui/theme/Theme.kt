package com.yueqianxinxu.mobilervc.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MobileRvcColorScheme = darkColorScheme(
    primary = Mint,
    onPrimary = StudioBlack,
    primaryContainer = Color(0xFF123A32),
    onPrimaryContainer = MintBright,
    secondary = Aqua,
    onSecondary = StudioBlack,
    secondaryContainer = Color(0xFF0E2D3A),
    onSecondaryContainer = Aqua,
    tertiary = VioletGlow,
    onTertiary = StudioBlack,
    background = StudioBlack,
    onBackground = TextPrimary,
    surface = StudioPanel,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF151C26),
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = Color(0x26FFFFFF),
    error = Danger,
    onError = StudioBlack,
)

private val MobileRvcShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun MobileRvcTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MobileRvcColorScheme,
        typography = MobileRvcTypography,
        shapes = MobileRvcShapes,
        content = content,
    )
}