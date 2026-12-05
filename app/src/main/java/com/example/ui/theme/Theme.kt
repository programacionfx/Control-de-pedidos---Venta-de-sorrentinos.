package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StockolmoLightColorScheme = lightColorScheme(
    primary = Blue900,
    onPrimary = CardWhite,
    primaryContainer = BlueSoftBg,
    onPrimaryContainer = Blue950,
    secondary = Yellow400,
    onSecondary = Blue950,
    secondaryContainer = YellowSoftBg,
    onSecondaryContainer = PendingText,
    tertiary = Blue600,
    onTertiary = CardWhite,
    tertiaryContainer = BlueSoftBg,
    onTertiaryContainer = Blue900,
    background = ScreenBackground,
    onBackground = NavyBrand,
    surface = CardWhite,
    onSurface = NavyBrand,
    surfaceVariant = InputBackground,
    onSurfaceVariant = TextSecondary,
    outline = BorderSlate,
    outlineVariant = BlueBorder,
    error = DangerButton,
    onError = CardWhite,
    errorContainer = DangerBg,
    onErrorContainer = DangerText
)

val StockolmoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun StockolmoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StockolmoLightColorScheme,
        typography = StockolmoTypography,
        shapes = StockolmoShapes,
        content = content
    )
}
