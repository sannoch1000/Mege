package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val VideoMergerColorScheme = darkColorScheme(
    primary = PrimaryViolet,
    onPrimary = MainText,
    primaryContainer = PrimaryVioletContainer,
    onPrimaryContainer = PrimaryVioletSoft,
    secondary = SecondaryCyan,
    onSecondary = MainBackground,
    secondaryContainer = SecondaryCyanContainer,
    onSecondaryContainer = SecondaryCyan,
    tertiary = SuccessGreen,
    onTertiary = MainBackground,
    tertiaryContainer = SuccessGreenContainer,
    onTertiaryContainer = SuccessGreen,
    background = MainBackground,
    onBackground = MainText,
    surface = CardBackground,
    onSurface = MainText,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = SecondaryText,
    outline = SubtleBorder,
    error = ErrorRed,
    onError = MainText
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VideoMergerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VideoMergerColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}

@Composable
fun EasyVideoMergerTheme(
    content: @Composable () -> Unit
) = VideoMergerTheme(content = content)
