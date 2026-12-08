package com.jijascuas.cryptop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// CoinGlass & institutional trading palette
val BullGreen = Color(0xFF16C784)
val BullGreenSoft = Color(0xFF2DC08C)
val BearRed = Color(0xFFEA3943)
val BearRedSoft = Color(0xFFE55365)
val GoldAccent = Color(0xFFF3BA2F)
val TealWhale = Color(0xFF1E8E9E)
val IndigoAccent = Color(0xFF6366F1)

data class CrypTopExtendedColors(
    val bull: Color,
    val bullBg: Color,
    val bear: Color,
    val bearBg: Color,
    val gold: Color,
    val whaleTeal: Color,
    val cardElevated: Color,
    val subtleBorder: Color,
    val mutedText: Color,
    val chartGrid: Color,
    val chipBg: Color,
)

private val DarkExtended = CrypTopExtendedColors(
    bull = BullGreen,
    bullBg = Color(0x2616C784),
    bear = BearRed,
    bearBg = Color(0x26EA3943),
    gold = GoldAccent,
    whaleTeal = Color(0xFF28B4C8),
    cardElevated = Color(0xFF141923),
    subtleBorder = Color(0xFF222A38),
    mutedText = Color(0xFF8B95A7),
    chartGrid = Color(0xFF1F2735),
    chipBg = Color(0xFF1B2230),
)

private val LightExtended = CrypTopExtendedColors(
    bull = Color(0xFF10A86F),
    bullBg = Color(0x1A10A86F),
    bear = Color(0xFFDC3545),
    bearBg = Color(0x1ADC3545),
    gold = Color(0xFFD99B00),
    whaleTeal = Color(0xFF187C8B),
    cardElevated = Color(0xFFF4F6FA),
    subtleBorder = Color(0xFFE4E8F0),
    mutedText = Color(0xFF647082),
    chartGrid = Color(0xFFEAEFF5),
    chipBg = Color(0xFFEEF1F6),
)

val LocalCrypTopColors = staticCompositionLocalOf { DarkExtended }

private val DarkColorScheme = darkColorScheme(
    primary = BullGreen,
    onPrimary = Color(0xFF06130E),
    secondary = GoldAccent,
    onSecondary = Color(0xFF1A1300),
    tertiary = IndigoAccent,
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFF3F6FA),
    surface = Color(0xFF11161F),
    onSurface = Color(0xFFF3F6FA),
    surfaceVariant = Color(0xFF19202D),
    onSurfaceVariant = Color(0xFF9AA5B8),
    outline = Color(0xFF283142),
    error = BearRed,
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF111827),
    onPrimary = Color.White,
    secondary = Color(0xFFD99B00),
    onSecondary = Color.White,
    tertiary = IndigoAccent,
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F4F9),
    onSurfaceVariant = Color(0xFF5B667A),
    outline = Color(0xFFDDE3EC),
    error = BearRed,
)

private val CrypTopTypography = Typography(
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

@Composable
fun CrypTopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtended else LightExtended

    CompositionLocalProvider(LocalCrypTopColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = CrypTopTypography,
            content = content
        )
    }
}
