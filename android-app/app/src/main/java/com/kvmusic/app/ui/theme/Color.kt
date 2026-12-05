package com.kvmusic.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppleColors(
    val isDark: Boolean,
    val bgPrimary: Color,
    val bgSecondary: Color,
    val bgTertiary: Color,
    val bgElevated: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val accent: Color,
    val accentButtonBg: Color,
    val accentButtonText: Color,
    val accentSoft: Color,
    val separator: Color,
    val signalGreen: Color,
    val signalRed: Color,
    val signalBlue: Color,
    val glassRegular: Color,
    val glassClear: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val hoverOverlay: Color
)

val AppleLightColors = AppleColors(
    isDark = false,
    bgPrimary = Color(0xFFF5F5F7),
    bgSecondary = Color(0xFFFFFFFF),
    bgTertiary = Color(0xFFEBEBF0),
    bgElevated = Color(0xFFFFFFFF),
    labelPrimary = Color(0xFF1D1D1F),
    labelSecondary = Color(0xFF515154),
    labelTertiary = Color(0xFF6E6E73),
    accent = Color(0xFFC83800),
    accentButtonBg = Color(0xFFD93E00),
    accentButtonText = Color(0xFFFFFFFF),
    accentSoft = Color(0x1AC83800),
    separator = Color(0x1A1D1D1F),
    signalGreen = Color(0xFF1B7F37),
    signalRed = Color(0xFFD70015),
    signalBlue = Color(0xFF0066CC),
    glassRegular = Color(0xF5FBFBFD),
    glassClear = Color(0x8C141417),
    glassBorderTop = Color(0xB3FFFFFF),
    glassBorderBottom = Color(0x1A1D1D1F),
    hoverOverlay = Color(0x0D1D1D1F)
)

val AppleDarkColors = AppleColors(
    isDark = true,
    bgPrimary = Color(0xFF0A0A0C),
    bgSecondary = Color(0xFF161619),
    bgTertiary = Color(0xFF222226),
    bgElevated = Color(0xFF1C1C1F),
    labelPrimary = Color(0xFFF5F5F7),
    labelSecondary = Color(0xFFA1A1A6),
    labelTertiary = Color(0xFF8E8E93),
    accent = Color(0xFFFF6422),
    accentButtonBg = Color(0xFFD93E00),
    accentButtonText = Color(0xFFFFFFFF),
    accentSoft = Color(0x26FF6422),
    separator = Color(0x1FFFFFFF),
    signalGreen = Color(0xFF30D158),
    signalRed = Color(0xFFFF453A),
    signalBlue = Color(0xFF0A84FF),
    glassRegular = Color(0xF51C1C1F),
    glassClear = Color(0x8C141417),
    glassBorderTop = Color(0x38FFFFFF),
    glassBorderBottom = Color(0x14FFFFFF),
    hoverOverlay = Color(0x14FFFFFF)
)

val LocalAppleColors = staticCompositionLocalOf { AppleDarkColors }

// Semantic shared constants for artwork/chart badges & media surfaces
val ChartGold = Color(0xFFFFD700)
val MediaScrimDark = Color(0xCC0A0A0C)
val MediaControlWhite = Color(0xFFF5F5F7)
val MediaControlSecondary = Color(0xB8F5F5F7)
