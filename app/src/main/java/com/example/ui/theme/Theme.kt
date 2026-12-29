package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPreset

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun PDLockScreenTheme(
    accentPreset: AccentPreset = AccentPreset.ELECTRIC_BLUE,
    content: @Composable () -> Unit,
) {
    val accent = Color(accentPreset.colorHex)
    val onAccent = if (accentPreset == AccentPreset.PURE_WHITE) NavyVoid else PureWhite

    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = NavySurfaceElevated,
        onPrimaryContainer = SoftWhite,
        secondary = SkyCyan,
        onSecondary = NavyVoid,
        secondaryContainer = NavySurface,
        onSecondaryContainer = SoftWhite,
        tertiary = PdCrimson,
        onTertiary = PureWhite,
        background = NavyVoid,
        onBackground = SoftWhite,
        surface = NavyDeep,
        onSurface = SoftWhite,
        surfaceVariant = NavySurface,
        onSurfaceVariant = SlateTextMuted,
        outline = NavyOutline,
        outlineVariant = NavyOutlineSubtle,
        error = PdCrimson,
        onError = PureWhite,
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
