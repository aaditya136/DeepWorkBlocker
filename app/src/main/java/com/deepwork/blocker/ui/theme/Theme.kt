package com.deepwork.blocker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Slate950 = Color(0xFF0B1120)
val Slate900 = Color(0xFF0F172A)
val Slate800 = Color(0xFF1E293B)
val Slate700 = Color(0xFF334155)
val TextPrimary = Color(0xFFF8FAFC)
val TextMuted = Color(0xFF94A3B8)
val GoldAccent = Color(0xFFF59E0B)
val GoldSoft = Color(0xFFFCD34D)
val GoldContainer = Color(0xFF2D220A)
val DangerRed = Color(0xFFEF4444)
val DangerContainer = Color(0xFF2C1317)
val SuccessEmerald = Color(0xFF10B981)
val SuccessContainer = Color(0xFF0B2920)

private val DeepWorkDarkColorScheme = darkColorScheme(
    primary = GoldAccent,
    onPrimary = Slate950,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldSoft,
    secondary = GoldSoft,
    onSecondary = Slate950,
    background = Slate950,
    onBackground = TextPrimary,
    surface = Slate900,
    onSurface = TextPrimary,
    surfaceVariant = Slate800,
    onSurfaceVariant = TextMuted,
    outline = Slate700,
    error = DangerRed,
    onError = TextPrimary,
    errorContainer = DangerContainer,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val DeepWorkTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        letterSpacing = 1.sp,
        color = TextPrimary
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = TextPrimary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.5.sp,
        color = TextMuted
    )
)

@Composable
fun DeepWorkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DeepWorkDarkColorScheme,
        typography = DeepWorkTypography,
        content = content
    )
}
