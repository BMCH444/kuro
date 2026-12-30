package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** The few colours a theme is made of. */
internal class Palette(
    val background: Color,
    val chip: Color,
    val sheet: Color,
    val text: Color,
    val mutedText: Color,
    val accent: Color,
    val onAccent: Color,
)

/** Fills in the roles of Material from two palettes. */
internal class PaletteColorScheme(dark: Palette, light: Palette) : BaseColorScheme() {

    override val darkScheme: ColorScheme = darkColorScheme().withPalette(dark, inverse = light)

    override val lightScheme: ColorScheme = lightColorScheme().withPalette(light, inverse = dark)

    private fun ColorScheme.withPalette(palette: Palette, inverse: Palette): ColorScheme {
        val accentContainer = lerp(palette.chip, palette.accent, 0.3f)
        return copy(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = palette.text,
            secondary = palette.accent,
            onSecondary = palette.onAccent,
            secondaryContainer = lerp(palette.chip, palette.accent, 0.16f),
            onSecondaryContainer = palette.text,
            tertiary = lerp(palette.accent, palette.text, 0.35f),
            onTertiary = palette.onAccent,
            tertiaryContainer = accentContainer,
            onTertiaryContainer = palette.text,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.background,
            onSurface = palette.text,
            surfaceVariant = palette.chip,
            onSurfaceVariant = palette.mutedText,
            surfaceTint = palette.accent,
            inverseSurface = palette.text,
            inverseOnSurface = palette.background,
            inversePrimary = inverse.accent,
            outline = lerp(palette.mutedText, palette.background, 0.25f),
            outlineVariant = lerp(palette.mutedText, palette.background, 0.72f),
            surfaceDim = palette.background,
            surfaceBright = palette.chip,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = lerp(palette.background, palette.sheet, 0.6f),
            surfaceContainer = palette.sheet,
            surfaceContainerHigh = lerp(palette.sheet, palette.chip, 0.55f),
            surfaceContainerHighest = palette.chip,
        )
    }
}
