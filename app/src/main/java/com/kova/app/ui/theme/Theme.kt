package com.kova.app.ui.theme

import androidx.compose.runtime.remember
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kova.app.domain.model.AccentPalette
import com.kova.app.domain.model.ThemeMode

val LocalKovaColors = staticCompositionLocalOf {
    buildKovaColors(isDark = false, palette = AccentPalette.VOLT)
}

object KovaTheme {
    val colors: KovaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKovaColors.current
}

private val KovaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KovaTheme(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colors = remember(isDark, accentPalette) { buildKovaColors(isDark, accentPalette) }
    val materialScheme = remember(colors) {
        val base = if (isDark) darkColorScheme() else lightColorScheme()
        base.copy(
            secondaryContainer = colors.accentSoft,
            onSecondaryContainer = colors.accentText,
            tertiary = colors.warning,
            tertiaryContainer = colors.warningSoft,
            onTertiaryContainer = colors.warning,
            surfaceTint = Color.Transparent,
            surfaceContainerLowest = colors.canvas,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surfaceElevated,
            surfaceContainerHighest = colors.surfaceTonal,
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.accentText,
            secondary = colors.accentText,
            onSecondary = if (isDark) colors.canvas else Color.White,
            background = colors.canvas,
            onBackground = colors.inkPrimary,
            surface = colors.surface,
            onSurface = colors.inkPrimary,
            surfaceVariant = colors.surfaceTonal,
            onSurfaceVariant = colors.inkSecondary,
            outline = colors.border,
            outlineVariant = colors.borderSubtle,
            error = colors.danger,
            onError = if (isDark) colors.canvas else Color.White
        )
    }

    CompositionLocalProvider(LocalKovaColors provides colors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = KovaTypography,
            shapes = KovaShapes,
            content = content
        )
    }
}
