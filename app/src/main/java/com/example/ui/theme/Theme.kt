package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val OurMemoriesColorScheme = lightColorScheme(
    primary = RoseBrand,
    onPrimary = Color.White,
    primaryContainer = RoseSoft,
    onPrimaryContainer = RoseDeep,
    secondary = RoseDeep,
    onSecondary = Color.White,
    secondaryContainer = CreamSoft,
    onSecondaryContainer = Ink,
    tertiary = SageAccent,
    onTertiary = Color.White,
    tertiaryContainer = SageSoft,
    onTertiaryContainer = Ink,
    background = Cream,
    onBackground = Ink,
    surface = Ivory,
    onSurface = Ink,
    surfaceVariant = CreamSoft,
    onSurfaceVariant = InkMuted,
    outline = PaperLine,
    outlineVariant = RoseBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerSoft,
    onErrorContainer = DangerRed,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OurMemoriesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OurMemoriesColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
