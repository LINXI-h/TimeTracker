package com.timetracker.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class AppColors(
    val dark: Boolean,
    val bg: Color,
    val bgGradient: List<Color>,   // 背景照片之上的压暗/柔化遮罩渐变色标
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

/**
 * 深色「夜空磨砂」玻璃：深海军蓝半透明面板 + 天空青蓝高光。
 * 配色取自背景照片（蓝花楹天空、深色屋檐、青绿叶片）。
 */
val DarkAppColors = AppColors(
    dark = true,
    bg = Color(0xFF071324),
    // 照片顶部/底部略压暗，中间保留通透感
    bgGradient = listOf(
        Color(0x99061122),
        Color(0x4D07152A),
        Color(0x99061122)
    ),
    surface = Color(0xFF13243D),
    card = Color(0x26FFFFFF),
    cardBorder = Color(0x40FFFFFF),
    text = Color(0xFFF6FAFF),
    textSecondary = Color(0xFFC3D5EA),
    accent = Color(0xFF8AD8FF),
    accent2 = Color(0xFF5E9BFF),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x338AD8FF),
    danger = Color(0xFFFF7088),
    warning = Color(0xFFFFD479),
    success = Color(0xFF54E6B0),
    track = Color(0x3DFFFFFF),
    glassTop = Color(0xA6142742),
    glassBottom = Color(0x80101F36),
    glassBorderTop = Color(0x99FFFFFF),
    glassBorderBottom = Color(0x26FFFFFF),
    glassStrongTop = Color(0xE0142742),
    glassStrongBottom = Color(0xD10E1E35),
    ringFillTop = Color(0x8C162A46),
    ringFillBottom = Color(0x660F2038),
    scrim = Color(0xB3050B16),
    orb1 = Color(0xFF4F7CFF),
    orb2 = Color(0xFF9B5CFF),
    orb3 = Color(0xFF22D3EE),
    shadow = Color(0xA6000000),
    bannerBg = Color(0xE61A3050),
    menuBg = Color(0xF2162A45)
)

/**
 * 浅色「清晨磨砂」玻璃：乳白半透明面板 + 深海军蓝文字 + 晴空蓝强调色。
 */
val LightAppColors = AppColors(
    dark = false,
    bg = Color(0xFFF2F6FC),
    // 照片上方叠一层很淡的冷白纱，保留照片色彩同时托住白色玻璃
    bgGradient = listOf(
        Color(0x66EAF4FF),
        Color(0x33F4F8FF),
        Color(0x66EAF4FF)
    ),
    surface = Color(0xFFF4F8FF),
    card = Color(0x80FFFFFF),
    cardBorder = Color(0x241B3A5C),
    text = Color(0xFF0B1D35),
    textSecondary = Color(0xFF36516F),
    accent = Color(0xFF1565D8),
    accent2 = Color(0xFF2B8FE8),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0x331565D8),
    danger = Color(0xFFD92D4B),
    warning = Color(0xFFC77700),
    success = Color(0xFF0A9B73),
    track = Color(0x261B3A5C),
    glassTop = Color(0xCCFFFFFF),
    glassBottom = Color(0xA6F1F7FF),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0x66FFFFFF),
    glassStrongTop = Color(0xF2FFFFFF),
    glassStrongBottom = Color(0xE6EEF5FF),
    ringFillTop = Color(0xDBFFFFFF),
    ringFillBottom = Color(0xB8EEF5FF),
    scrim = Color(0x73102036),
    orb1 = Color(0xFF7C9BFF),
    orb2 = Color(0xFFC4A5FF),
    orb3 = Color(0xFF6EE7F9),
    shadow = Color(0x4D0A2140),
    bannerBg = Color(0xF2FFFFFF),
    menuBg = Color(0xF7FFFFFF)
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }