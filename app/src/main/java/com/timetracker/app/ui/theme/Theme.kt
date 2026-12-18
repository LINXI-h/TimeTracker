package com.timetracker.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class AppColors(
    val dark: Boolean,
    val bg: Color,
    val bgGradient: List<Color>,
    val surface: Color,
    val card: Color,
    val cardBorder: Color,
    val text: Color,
    val textSecondary: Color,
    val accent: Color,
    val accent2: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val danger: Color,
    val warning: Color,
    val success: Color,
    val track: Color,
    // ---- 玻璃态令牌 ----
    val glassTop: Color,
    val glassBottom: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassStrongTop: Color,
    val glassStrongBottom: Color,
    val ringFillTop: Color,
    val ringFillBottom: Color,
    val scrim: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color,
    val shadow: Color,
    val bannerBg: Color,
    val menuBg: Color
)

val DarkAppColors = AppColors(
    dark = true,
    bg = Color(0xFF070B18),
    bgGradient = listOf(
        Color(0xFF070B18), Color(0xFF0A1021), Color(0xFF0D152B),
        Color(0xFF10152F), Color(0xFF170F2E)
    ),
    surface = Color(0xFF141C31),
    card = Color(0x26FFFFFF),
    cardBorder = Color(0x33FFFFFF),
    text = Color(0xFFF3F6FF),
    textSecondary = Color(0xFF9AA7C2),
    accent = Color(0xFF6EA8FF),
    accent2 = Color(0xFF8B7BFF),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x336EA8FF),
    danger = Color(0xFFFF6B7A),
    warning = Color(0xFFFFC857),
    success = Color(0xFF4DE3A8),
    track = Color(0x2EFFFFFF),
    glassTop = Color(0x29FFFFFF),
    glassBottom = Color(0x0FFFFFFF),
    glassBorderTop = Color(0x66FFFFFF),
    glassBorderBottom = Color(0x14FFFFFF),
    glassStrongTop = Color(0xE61C2644),
    glassStrongBottom = Color(0xE6121930),
    ringFillTop = Color(0x24FFFFFF),
    ringFillBottom = Color(0x0AFFFFFF),
    scrim = Color(0xA6030812),
    orb1 = Color(0xFF4F7CFF),
    orb2 = Color(0xFF9B5CFF),
    orb3 = Color(0xFF22D3EE),
    shadow = Color(0x99000000),
    bannerBg = Color(0xF2263352),
    menuBg = Color(0xF2182139)
)

val LightAppColors = AppColors(
    dark = false,
    bg = Color(0xFFEEF3FF),
    bgGradient = listOf(
        Color(0xFFE7EEFF), Color(0xFFEBF0FF), Color(0xFFEFF1FF),
        Color(0xFFF3F1FF), Color(0xFFEEF4FF), Color(0xFFE6F7FF)
    ),
    surface = Color(0xFFF7FAFF),
    card = Color(0xBFFFFFFF),
    cardBorder = Color(0x33122044),
    text = Color(0xFF101827),
    textSecondary = Color(0xFF56637E),
    accent = Color(0xFF3B6FE8),
    accent2 = Color(0xFF7C5CE6),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x263B6FE8),
    danger = Color(0xFFE5484D),
    warning = Color(0xFFD97706),
    success = Color(0xFF0E9F6E),
    track = Color(0x1F14213D),
    glassTop = Color(0xC7FFFFFF),
    glassBottom = Color(0xB3FFFFFF),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0x59FFFFFF),
    glassStrongTop = Color(0xF5FFFFFF),
    glassStrongBottom = Color(0xE6F4F8FF),
    ringFillTop = Color(0xB8FFFFFF),
    ringFillBottom = Color(0x8CFFFFFF),
    scrim = Color(0x66101828),
    orb1 = Color(0xFF7C9BFF),
    orb2 = Color(0xFFC4A5FF),
    orb3 = Color(0xFF6EE7F9),
    shadow = Color(0x4D3B5BA8),
    bannerBg = Color(0xE61B2440),
    menuBg = Color(0xF7FFFFFF)
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }