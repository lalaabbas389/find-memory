package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VeriLensEditorialScheme = lightColorScheme(
    primary = EmeraldInk,
    onPrimary = PureSurface,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldInk,
    secondary = SlateGray,
    onSecondary = PureSurface,
    secondaryContainer = SubtleSurface,
    onSecondaryContainer = InkPrimary,
    tertiary = AmberInk,
    onTertiary = PureSurface,
    background = EditorialCanvas,
    onBackground = InkPrimary,
    surface = PureSurface,
    onSurface = InkPrimary,
    surfaceVariant = SubtleSurface,
    onSurfaceVariant = SlateGray,
    outline = HairlineDivider,
    outlineVariant = HairlineDivider,
    error = CrimsonInk,
    onError = PureSurface,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = CrimsonInk
)

private val VeriLensShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VeriLensTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VeriLensEditorialScheme,
        typography = VeriLensTypography,
        shapes = VeriLensShapes,
        content = content
    )
}
