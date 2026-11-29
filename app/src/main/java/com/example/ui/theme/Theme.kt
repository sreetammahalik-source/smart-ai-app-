package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SmartAiExtendedColors(
    val canvas: Color,
    val sidebarSurface: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val border: Color,
    val borderSubtle: Color,
    val textMuted: Color,
    val indigoAccent: Color,
    val blueAccent: Color,
    val amethystAccent: Color,
    val success: Color,
    val successContainer: Color,
    val codeBlockSurface: Color,
    val userBubbleSurface: Color
)

val LocalSmartAiColors = staticCompositionLocalOf {
    SmartAiExtendedColors(
        canvas = ObsidianBlack,
        sidebarSurface = CharcoalBase,
        cardSurface = CharcoalElevated,
        cardElevated = CharcoalCard,
        border = HairlineBorder,
        borderSubtle = HairlineBorderSubtle,
        textMuted = TextMuted,
        indigoAccent = ElectricIndigo,
        blueAccent = LuminousBlue,
        amethystAccent = SoftAmethyst,
        success = SuccessEmerald,
        successContainer = SuccessContainer,
        codeBlockSurface = Color(0xFF0A0C12),
        userBubbleSurface = CharcoalHigh
    )
}

private val SmartAiDarkColorScheme = darkColorScheme(
    primary = ElectricIndigo,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = IndigoContainer,
    onPrimaryContainer = ElectricIndigoSoft,
    secondary = LuminousBlue,
    onSecondary = Color(0xFF04131E),
    secondaryContainer = BlueContainer,
    onSecondaryContainer = LuminousBlueSoft,
    tertiary = SoftAmethyst,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = AmethystContainer,
    onTertiaryContainer = Color(0xFFE9D5FF),
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = CharcoalBase,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = CharcoalBase,
    surfaceContainer = CharcoalElevated,
    surfaceContainerHigh = CharcoalCard,
    surfaceContainerHighest = CharcoalHigh,
    outline = HairlineBorder,
    outlineVariant = HairlineBorderSubtle,
    error = ErrorRose,
    onError = Color(0xFF2B0811),
    errorContainer = ErrorContainer,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val SmartAiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SmartAiTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = SmartAiExtendedColors(
        canvas = ObsidianBlack,
        sidebarSurface = CharcoalBase,
        cardSurface = CharcoalElevated,
        cardElevated = CharcoalCard,
        border = HairlineBorder,
        borderSubtle = HairlineBorderSubtle,
        textMuted = TextMuted,
        indigoAccent = ElectricIndigo,
        blueAccent = LuminousBlue,
        amethystAccent = SoftAmethyst,
        success = SuccessEmerald,
        successContainer = SuccessContainer,
        codeBlockSurface = Color(0xFF0A0C12),
        userBubbleSurface = CharcoalHigh
    )

    CompositionLocalProvider(LocalSmartAiColors provides extendedColors) {
        MaterialTheme(
            colorScheme = SmartAiDarkColorScheme,
            typography = SmartAiTypography,
            shapes = SmartAiShapes,
            content = content
        )
    }
}

object SmartAiThemeTokens {
    val colors: SmartAiExtendedColors
        @Composable
        get() = LocalSmartAiColors.current
}
