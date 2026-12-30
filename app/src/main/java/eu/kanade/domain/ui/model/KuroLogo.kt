package eu.kanade.domain.ui.model

import androidx.annotation.ColorRes
import androidx.annotation.StyleRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import eu.kanade.tachiyomi.R
import kotlin.math.hypot

/** The colours the logo comes in. [launcherAlias] is the activity alias in the manifest with the same icon. */
enum class KuroLogo(
    val theme: AppTheme,
    val moon: Color,
    @param:ColorRes val background: Int,
    val launcherAlias: String,
    @param:StyleRes val splashTheme: Int,
) {
    KURO(AppTheme.KURO, Color(0xFF8B45F0), R.color.logo_kuro, "Kuro", R.style.Theme_Tachiyomi_SplashScreen),
    CATPPUCCIN(
        AppTheme.CATPPUCCIN,
        Color(0xFFD0559F),
        R.color.logo_catppuccin,
        "Catppuccin",
        R.style.Theme_Tachiyomi_SplashScreen_Catppuccin,
    ),
    TOKYONIGHT(
        AppTheme.TOKYONIGHT,
        Color(0xFF3D6BE0),
        R.color.logo_tokyonight,
        "TokyoNight",
        R.style.Theme_Tachiyomi_SplashScreen_TokyoNight,
    ),
    KANAGAWA(
        AppTheme.KANAGAWA,
        Color(0xFFB27A12),
        R.color.logo_kanagawa,
        "Kanagawa",
        R.style.Theme_Tachiyomi_SplashScreen_Kanagawa,
    ),
    ROSE_PINE(
        AppTheme.ROSE_PINE,
        Color(0xFFCF4569),
        R.color.logo_rosepine,
        "RosePine",
        R.style.Theme_Tachiyomi_SplashScreen_RosePine,
    ),
    GRUVBOX(
        AppTheme.GRUVBOX,
        Color(0xFFD65D0E),
        R.color.logo_gruvbox,
        "Gruvbox",
        R.style.Theme_Tachiyomi_SplashScreen_Gruvbox,
    ),
    EVERFOREST(
        AppTheme.EVERFOREST,
        Color(0xFF4F8A3C),
        R.color.logo_everforest,
        "Everforest",
        R.style.Theme_Tachiyomi_SplashScreen_Everforest,
    ),
    NORD(
        AppTheme.NORD,
        Color(0xFF2B86AB),
        R.color.logo_nord,
        "Nord",
        R.style.Theme_Tachiyomi_SplashScreen_Nord,
    ),
    ;

    companion object {
        /** The logo of [theme], or the one closest to [accent] when the theme has none of its own. */
        fun of(theme: AppTheme, accent: Color): KuroLogo {
            return entries.find { it.theme == theme } ?: entries.minBy { it.moon.distanceTo(accent) }
        }

        // Lightness is left out: a pale and a deep green are both closest to the green logo
        private fun Color.distanceTo(other: Color): Float {
            val lab = convert(ColorSpaces.Oklab)
            val otherLab = other.convert(ColorSpaces.Oklab)
            return hypot(lab.green - otherLab.green, lab.blue - otherLab.blue)
        }
    }
}
