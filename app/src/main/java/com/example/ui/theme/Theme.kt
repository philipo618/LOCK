package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemePalette
import com.example.data.model.AppearanceMode

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun PDDepthTheme(
    palette: AppThemePalette = AppThemePalette.DARK_BLUE,
    appearanceMode: AppearanceMode = AppearanceMode.DARK,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when {
        palette == AppThemePalette.LIGHT -> false
        appearanceMode == AppearanceMode.LIGHT -> false
        appearanceMode == AppearanceMode.DARK -> true
        else -> systemDark
    }

    val accent = Color(palette.accentHex)
    val colorScheme = if (!useDark) {
        val lightPrimary = if (palette == AppThemePalette.PURE_BLACK) Color(0xFF0F172A) else accent
        lightColorScheme(
            primary = lightPrimary,
            onPrimary = PureWhite,
            primaryContainer = Color(0xFFE3ECFF),
            onPrimaryContainer = Color(0xFF0B2559),
            secondary = Color(0xFF0284C7),
            onSecondary = PureWhite,
            secondaryContainer = LightSurfaceAlt,
            onSecondaryContainer = LightTextPrimary,
            tertiary = PdCrimson,
            onTertiary = PureWhite,
            background = LightCanvas,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurfaceAlt,
            onSurfaceVariant = LightTextMuted,
            outline = LightOutline,
            outlineVariant = Color(0xFFE4ECF7),
            error = PdCrimson,
            onError = PureWhite,
        )
    } else {
        val (bg, surface, card, elevated, outline) = when (palette) {
            AppThemePalette.PURE_BLACK -> ThemeNeutrals(
                Color(0xFF000000), Color(0xFF070709), Color(0xFF111216), Color(0xFF1B1D24), Color(0xFF2C2F3A)
            )
            AppThemePalette.BLACK -> ThemeNeutrals(
                Color(0xFF090A0D), Color(0xFF101217), Color(0xFF171A21), Color(0xFF20242E), Color(0xFF323846)
            )
            AppThemePalette.PURPLE -> ThemeNeutrals(
                Color(0xFF0A0714), Color(0xFF110C22), Color(0xFF191233), Color(0xFF231A45), Color(0xFF3A2C6B)
            )
            AppThemePalette.TEAL -> ThemeNeutrals(
                Color(0xFF040E10), Color(0xFF07161A), Color(0xFF0C2228), Color(0xFF123038), Color(0xFF1F4B57)
            )
            AppThemePalette.BLUE -> ThemeNeutrals(
                Color(0xFF040914), Color(0xFF081226), Color(0xFF0F1F3D), Color(0xFF162C54), Color(0xFF24437A)
            )
            else -> ThemeNeutrals(
                NavyVoid, NavyDeep, NavySurface, NavySurfaceElevated, NavyOutline
            )
        }
        val onAccent = if (palette == AppThemePalette.PURE_BLACK) Color.Black else PureWhite
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = elevated,
            onPrimaryContainer = SoftWhite,
            secondary = SkyCyan,
            onSecondary = bg,
            secondaryContainer = card,
            onSecondaryContainer = SoftWhite,
            tertiary = PdCrimson,
            onTertiary = PureWhite,
            background = bg,
            onBackground = SoftWhite,
            surface = surface,
            onSurface = SoftWhite,
            surfaceVariant = card,
            onSurfaceVariant = SlateTextMuted,
            outline = outline,
            outlineVariant = outline.copy(alpha = 0.5f),
            error = PdCrimson,
            onError = PureWhite,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

private data class ThemeNeutrals(
    val bg: Color,
    val surface: Color,
    val card: Color,
    val elevated: Color,
    val outline: Color,
)
