package com.kova.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.kova.app.domain.model.AccentPalette

data class KovaColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceTonal: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderSubtle: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val accentText: Color,
    val success: Color,
    val successSoft: Color,
    val successBorder: Color,
    val danger: Color,
    val dangerSoft: Color,
    val dangerBorder: Color,
    val warning: Color,
    val warningSoft: Color,
    val warningBorder: Color,
    val islandBg: Color,
    val islandSurface: Color,
    val islandInk: Color,
    val islandInkMuted: Color
)

private data class AccentTokens(
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val accentText: Color
)

private fun resolveAccentTokens(palette: AccentPalette, isDark: Boolean): AccentTokens {
    return if (isDark) {
        when (palette) {
            AccentPalette.VOLT -> AccentTokens(
                accent = Color(0xFF70F2CA),
                onAccent = Color(0xFF04271F),
                accentSoft = Color(0xFF123C35),
                accentText = Color(0xFF70F2CA)
            )
            AccentPalette.CORAL -> AccentTokens(
                accent = Color(0xFFFF6B4A),
                onAccent = Color(0xFF1C0803),
                accentSoft = Color(0xFF2D1611),
                accentText = Color(0xFFFF866B)
            )
            AccentPalette.COBALT -> AccentTokens(
                accent = Color(0xFF5C9DFF),
                onAccent = Color(0xFF04142E),
                accentSoft = Color(0xFF12213B),
                accentText = Color(0xFF7CB2FF)
            )
            AccentPalette.EMERALD -> AccentTokens(
                accent = Color(0xFF34D399),
                onAccent = Color(0xFF042217),
                accentSoft = Color(0xFF0F2920),
                accentText = Color(0xFF4ADEA8)
            )
            AccentPalette.AMBER -> AccentTokens(
                accent = Color(0xFFFFC269),
                onAccent = Color(0xFF231602),
                accentSoft = Color(0xFF2C210B),
                accentText = Color(0xFFFCD34D)
            )
            AccentPalette.ROSE -> AccentTokens(
                accent = Color(0xFFF7A8C4),
                onAccent = Color(0xFF240914),
                accentSoft = Color(0xFF2D1922),
                accentText = Color(0xFFF9B8CF)
            )
        }
    } else {
        when (palette) {
            AccentPalette.VOLT -> AccentTokens(
                accent = Color(0xFF006958),
                onAccent = Color(0xFFFFFFFF),
                accentSoft = Color(0xFFD7F7EB),
                accentText = Color(0xFF006452)
            )
            AccentPalette.CORAL -> AccentTokens(
                accent = Color(0xFFD94426),
                onAccent = Color(0xFFFFFFFF),
                accentSoft = Color(0xFFFCE9E4),
                accentText = Color(0xFFC43A1E)
            )
            AccentPalette.COBALT -> AccentTokens(
                accent = Color(0xFF0A66FF),
                onAccent = Color(0xFFFFFFFF),
                accentSoft = Color(0xFFE6F0FF),
                accentText = Color(0xFF0854D6)
            )
            AccentPalette.EMERALD -> AccentTokens(
                accent = Color(0xFF0E8A5F),
                onAccent = Color(0xFFFFFFFF),
                accentSoft = Color(0xFFE3F7EE),
                accentText = Color(0xFF0A734F)
            )
            AccentPalette.AMBER -> AccentTokens(
                accent = Color(0xFFC26D00),
                onAccent = Color(0xFFFFFFFF),
                accentSoft = Color(0xFFFEF2DE),
                accentText = Color(0xFFA65B00)
            )
            AccentPalette.ROSE -> AccentTokens(
                accent = Color(0xFFF6A6C1),
                onAccent = Color(0xFF2B0D18),
                accentSoft = Color(0xFFFDEBF1),
                accentText = Color(0xFFB84572)
            )
        }
    }
}

fun buildKovaColors(isDark: Boolean, palette: AccentPalette): KovaColors {
    val accent = resolveAccentTokens(palette, isDark)
    val isRoseLight = !isDark && palette == AccentPalette.ROSE
    return if (isDark) {
        KovaColors(
            isDark = true,
            canvas = Color(0xFF081315),
            surface = Color(0xFF112023),
            surfaceTonal = Color(0xFF192C30),
            surfaceElevated = Color(0xFF20363A),
            border = Color(0xFF2A4044),
            borderSubtle = Color(0xFF1F3236),
            inkPrimary = Color(0xFFF3FAF9),
            inkSecondary = Color(0xFFB0C5C6),
            inkTertiary = Color(0xFF8BA4A7),
            accent = accent.accent,
            onAccent = accent.onAccent,
            accentSoft = accent.accentSoft,
            accentText = accent.accentText,
            success = Color(0xFF34D399),
            successSoft = Color(0xFF0F2B21),
            successBorder = Color(0xFF1A4A38),
            danger = Color(0xFFF87171),
            dangerSoft = Color(0xFF31161A),
            dangerBorder = Color(0xFF5A252C),
            warning = Color(0xFFFFC269),
            warningSoft = Color(0xFF382B19),
            warningBorder = Color(0xFF634725),
            islandBg = Color(0xFF071112),
            islandSurface = Color(0xFF193034),
            islandInk = Color(0xFFF5F6F8),
            islandInkMuted = Color(0xFFB0C5C6)
        )
    } else {
        KovaColors(
            isDark = false,
            canvas = if (isRoseLight) Color(0xFFFCF6F8) else Color(0xFFF2F7F6),
            surface = Color(0xFFFFFFFF),
            surfaceTonal = if (isRoseLight) Color(0xFFF7ECF0) else Color(0xFFE6EFED),
            surfaceElevated = Color(0xFFFFFFFF),
            border = if (isRoseLight) Color(0xFFEEDCE3) else Color(0xFFD4E2DF),
            borderSubtle = if (isRoseLight) Color(0xFFF5E7EC) else Color(0xFFE1ECEA),
            inkPrimary = Color(0xFF0C2023),
            inkSecondary = Color(0xFF40595B),
            inkTertiary = Color(0xFF556D70),
            accent = accent.accent,
            onAccent = accent.onAccent,
            accentSoft = accent.accentSoft,
            accentText = accent.accentText,
            success = Color(0xFF107544),
            successSoft = Color(0xFFE4F6EC),
            successBorder = Color(0xFFB8E6CE),
            danger = Color(0xFFD63B48),
            dangerSoft = Color(0xFFFDEBED),
            dangerBorder = Color(0xFFF5C1C7),
            warning = Color(0xFF925200),
            warningSoft = Color(0xFFFEF3DF),
            warningBorder = Color(0xFFF3D5A0),
            islandBg = Color(0xFF081315),
            islandSurface = Color(0xFF192C30),
            islandInk = Color(0xFFF5F6F8),
            islandInkMuted = Color(0xFFA0A6B1)
        )
    }
}
