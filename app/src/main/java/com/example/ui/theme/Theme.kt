package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class EcoSemanticColors(
    val water: Color,
    val waterContainer: Color,
    val electricity: Color,
    val electricityContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color
)

val LocalEcoColors = staticCompositionLocalOf {
    EcoSemanticColors(
        water = WaterTeal,
        waterContainer = WaterTealContainer,
        electricity = ElectricAmber,
        electricityContainer = ElectricAmberContainer,
        success = EcoEmerald,
        successContainer = EcoMintSoft,
        warning = ElectricAmber,
        warningContainer = ElectricAmberContainer
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EcoEmerald,
    onPrimary = PureWhite,
    primaryContainer = EcoMintSoft,
    onPrimaryContainer = EcoEmeraldDark,
    secondary = WaterTeal,
    onSecondary = PureWhite,
    secondaryContainer = WaterTealContainer,
    onSecondaryContainer = Color(0xFF063B59),
    tertiary = ElectricAmber,
    onTertiary = PureWhite,
    tertiaryContainer = ElectricAmberContainer,
    onTertiaryContainer = Color(0xFF5A3100),
    background = SoftGreyBg,
    onBackground = SlateTextPrimary,
    surface = PureWhite,
    onSurface = SlateTextPrimary,
    surfaceVariant = EcoMintSurface,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Color(0xFFF3F6F4),
    surfaceContainer = Color(0xFFEDF2EF),
    surfaceContainerHigh = Color(0xFFE6ECE9),
    outline = SubtleGreyBorder,
    outlineVariant = Color(0xFFD0DBD5),
    error = AlertCoral,
    onError = PureWhite,
    errorContainer = AlertCoralContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = EcoEmeraldLight,
    onPrimary = EcoEmeraldDark,
    primaryContainer = Color(0xFF0A4D34),
    onPrimaryContainer = EcoMintSoft,
    secondary = WaterTealDark,
    onSecondary = Color(0xFF052E47),
    secondaryContainer = WaterTealContainerDark,
    onSecondaryContainer = WaterTealContainer,
    tertiary = ElectricAmberDark,
    onTertiary = Color(0xFF422006),
    tertiaryContainer = ElectricAmberContainerDark,
    onTertiaryContainer = ElectricAmberContainer,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurfaceCard,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = Color(0xFF21362C),
    outline = DarkOutline,
    outlineVariant = Color(0xFF24372E),
    error = AlertCoralDark,
    onError = Color(0xFF450A0A),
    errorContainer = AlertCoralContainerDark,
    onErrorContainer = AlertCoralContainer
)

private val EcoPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EcoPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val ecoColors = if (darkTheme) {
        EcoSemanticColors(
            water = WaterTealDark,
            waterContainer = WaterTealContainerDark,
            electricity = ElectricAmberDark,
            electricityContainer = ElectricAmberContainerDark,
            success = EcoEmeraldLight,
            successContainer = Color(0xFF0A4D34),
            warning = ElectricAmberDark,
            warningContainer = ElectricAmberContainerDark
        )
    } else {
        EcoSemanticColors(
            water = WaterTeal,
            waterContainer = WaterTealContainer,
            electricity = ElectricAmber,
            electricityContainer = ElectricAmberContainer,
            success = EcoEmerald,
            successContainer = EcoMintSoft,
            warning = ElectricAmber,
            warningContainer = ElectricAmberContainer
        )
    }

    CompositionLocalProvider(LocalEcoColors provides ecoColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EcoPulseTypography,
            shapes = EcoPulseShapes,
            content = content
        )
    }
}
