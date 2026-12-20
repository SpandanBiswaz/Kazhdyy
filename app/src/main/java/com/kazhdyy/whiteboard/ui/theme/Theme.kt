package com.kazhdyy.whiteboard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object KazhdyyTokens {
    val BgCanvas = Color(0xFF07080B)
    val BgSurface = Color(0xFF0D0F14)
    val BgElevated = Color(0xFF13161D)
    val BgSubtle = Color(0xFF1A1E27)
    val BorderHairline = Color.White.copy(alpha = 0.14f)
    val BorderStrong = Color.White.copy(alpha = 0.24f)
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFF949BA8)
    val TextMuted = Color(0xFF636B7A)
    val AccentCobalt = Color(0xFF3B82F6)
    val AccentCobaltSoft = Color(0xFF60A5FA)
    val ActionLightBg = Color(0xFFF4F4F5)
    val ActionLightFg = Color(0xFF07080B)
    val StatusSaved = Color(0xFF34D399)
    val StatusPending = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
}

private val KazhdyyDarkColorScheme = darkColorScheme(
    primary = KazhdyyTokens.ActionLightBg,
    onPrimary = KazhdyyTokens.ActionLightFg,
    primaryContainer = KazhdyyTokens.BgSubtle,
    onPrimaryContainer = KazhdyyTokens.TextPrimary,
    secondary = KazhdyyTokens.AccentCobalt,
    onSecondary = Color.White,
    background = KazhdyyTokens.BgCanvas,
    onBackground = KazhdyyTokens.TextPrimary,
    surface = KazhdyyTokens.BgSurface,
    onSurface = KazhdyyTokens.TextPrimary,
    surfaceVariant = KazhdyyTokens.BgElevated,
    onSurfaceVariant = KazhdyyTokens.TextSecondary,
    outline = KazhdyyTokens.BorderStrong,
    error = KazhdyyTokens.Danger,
    onError = Color(0xFF450A0A),
)

private val KazhdyyTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.1).sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun KazhdyyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KazhdyyDarkColorScheme,
        typography = KazhdyyTypography,
        content = content,
    )
}
