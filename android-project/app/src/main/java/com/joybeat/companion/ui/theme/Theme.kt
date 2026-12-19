package com.joybeat.companion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class JoybeatPalette(
    val isNight: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val teal: Color,
    val onTeal: Color,
    val green: Color,
    val cyan: Color,
    val amber: Color,
    val coral: Color,
    val scrim: Color
)

val NightPalette = JoybeatPalette(
    isNight = true,
    bg = Color(0xFF0A0E15),
    surface = Color(0xCC141B25),          // Dark glassmorphism card
    surfaceElevated = Color(0xE01C2533),  // Elevated frosted surface
    glassBorder = Color(0xFF2C3A4F),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    teal = Color(0xFF2EC4B6),
    onTeal = Color(0xFF05201E),
    green = Color(0xFF22C55E),
    cyan = Color(0xFF38BDF8),
    amber = Color(0xFFF59E0B),
    coral = Color(0xFFF87171),
    scrim = Color(0xA6000000)
)

val DayPalette = JoybeatPalette(
    isNight = false,
    bg = Color(0xFFF2F5F9),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF8FAFC),
    glassBorder = Color(0xFFD5DCE6),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    teal = Color(0xFF0D9488),
    onTeal = Color(0xFFFFFFFF),
    green = Color(0xFF16A34A),
    cyan = Color(0xFF0284C7),
    amber = Color(0xFFD97706),
    coral = Color(0xFFDC2626),
    scrim = Color(0x800F172A)
)

val LocalJoybeatPalette = staticCompositionLocalOf { NightPalette }

val JoybeatColors: JoybeatPalette
    @Composable
    get() = LocalJoybeatPalette.current

private val JoybeatDarkColorScheme = darkColorScheme(
    primary = NightPalette.teal,
    onPrimary = NightPalette.onTeal,
    secondary = NightPalette.cyan,
    onSecondary = Color(0xFF06202F),
    tertiary = NightPalette.amber,
    background = NightPalette.bg,
    onBackground = NightPalette.textPrimary,
    surface = NightPalette.surface,
    onSurface = NightPalette.textPrimary,
    surfaceVariant = NightPalette.surfaceElevated,
    onSurfaceVariant = NightPalette.textSecondary,
    outline = NightPalette.glassBorder
)

private val JoybeatLightColorScheme = lightColorScheme(
    primary = DayPalette.teal,
    onPrimary = DayPalette.onTeal,
    secondary = DayPalette.cyan,
    onSecondary = Color.White,
    tertiary = DayPalette.amber,
    background = DayPalette.bg,
    onBackground = DayPalette.textPrimary,
    surface = DayPalette.surface,
    onSurface = DayPalette.textPrimary,
    surfaceVariant = DayPalette.surfaceElevated,
    onSurfaceVariant = DayPalette.textSecondary,
    outline = DayPalette.glassBorder
)

private val JoybeatTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun JoybeatTheme(
    isNightMode: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (isNightMode) NightPalette else DayPalette
    val colorScheme = if (isNightMode) JoybeatDarkColorScheme else JoybeatLightColorScheme
    CompositionLocalProvider(LocalJoybeatPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JoybeatTypography,
            content = content
        )
    }
}
