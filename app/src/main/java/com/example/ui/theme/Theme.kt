package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AccountingExtendedColors(
    val profit: Color,
    val profitContainer: Color,
    val loss: Color,
    val lossContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val sidebarBg: Color,
    val sidebarSelected: Color,
    val sidebarText: Color,
    val sidebarMuted: Color,
    val goldAccent: Color,
    val sampleTint: Color,
    val sampleContainer: Color,
    val hairline: Color
)

private val LightExtendedColors = AccountingExtendedColors(
    profit = ProfitGreen,
    profitContainer = ProfitGreenBg,
    loss = LossCrimson,
    lossContainer = LossCrimsonBg,
    warning = WarningAmber,
    warningContainer = WarningAmberBg,
    sidebarBg = NavySidebarSurface,
    sidebarSelected = NavySidebarSelected,
    sidebarText = Color(0xFFF1F5F9),
    sidebarMuted = Color(0xFF94A3B8),
    goldAccent = GoldAccent,
    sampleTint = SampleIndigo,
    sampleContainer = SampleIndigoBg,
    hairline = HairlineBorder
)

private val DarkExtendedColors = AccountingExtendedColors(
    profit = ProfitGreenDark,
    profitContainer = ProfitGreenDarkBg,
    loss = LossCrimsonDark,
    lossContainer = LossCrimsonDarkBg,
    warning = WarningAmberDark,
    warningContainer = WarningAmberDarkBg,
    sidebarBg = Color(0xFF071122),
    sidebarSelected = Color(0xFF19355D),
    sidebarText = Color(0xFFF1F5F9),
    sidebarMuted = Color(0xFF8EA1BD),
    goldAccent = Color(0xFFE0B45A),
    sampleTint = Color(0xFFA5B4FC),
    sampleContainer = Color(0xFF1E1B4B),
    hairline = DarkBorder
)

val LocalAccountingColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltSoft,
    onPrimaryContainer = NavyPrimary,
    secondary = CobaltAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8F8),
    onSecondaryContainer = NavyPrimary,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    background = SlateCanvas,
    onBackground = InkPrimary,
    surface = CardWhite,
    onSurface = InkPrimary,
    surfaceVariant = CardSubtle,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = Color(0xFFE7ECF3),
    error = LossCrimson,
    onError = Color.White,
    errorContainer = LossCrimsonBg,
    onErrorContainer = LossCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7CB2F5),
    onPrimary = Color(0xFF071A36),
    primaryContainer = NavyPrimaryContainer,
    onPrimaryContainer = Color(0xFFE2EEFF),
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF0B1F3A),
    secondaryContainer = Color(0xFF1A355C),
    onSecondaryContainer = Color(0xFFDCEBFE),
    tertiary = Color(0xFFE0B45A),
    onTertiary = Color(0xFF2E2004),
    background = DarkCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1E2D47),
    error = LossCrimsonDark,
    onError = Color(0xFF450A0A),
    errorContainer = LossCrimsonDarkBg,
    onErrorContainer = Color(0xFFFECACA)
)

@Composable
fun VyaparKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalAccountingColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
