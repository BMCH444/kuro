package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

enum class AppTheme(val titleRes: StringResource?) {
    KURO(MR.strings.theme_kuro),
    CATPPUCCIN(MR.strings.theme_catppuccin),
    TOKYONIGHT(MR.strings.theme_tokyonight),
    KANAGAWA(MR.strings.theme_kanagawa),
    ROSE_PINE(MR.strings.theme_rosepine),
    GRUVBOX(MR.strings.theme_gruvbox),
    EVERFOREST(MR.strings.theme_everforest),
    NORD(MR.strings.theme_nord),
    SAKURA(MR.strings.theme_sakura),
    CRIMSON(MR.strings.theme_crimson),
    SUMI(MR.strings.theme_sumi),
    CUSTOM(MR.strings.theme_custom),
    DEFAULT(MR.strings.label_default),
    MONET(MR.strings.theme_monet),
    GREEN_APPLE(MR.strings.theme_greenapple),
    LAVENDER(MR.strings.theme_lavender),
    MIDNIGHT_DUSK(MR.strings.theme_midnightdusk),
    STRAWBERRY_DAIQUIRI(MR.strings.theme_strawberrydaiquiri),
    TAKO(MR.strings.theme_tako),
    TEALTURQUOISE(MR.strings.theme_tealturquoise),
    TIDAL_WAVE(MR.strings.theme_tidalwave),
    YINYANG(MR.strings.theme_yinyang),
    YOTSUBA(MR.strings.theme_yotsuba),
    MONOCHROME(MR.strings.theme_monochrome),

    // Deprecated
    DARK_BLUE(null),
    HOT_PINK(null),
    BLUE(null),
    ;

    companion object {
        /** The themes offered first, whose colours the logo and the launcher icon come in. */
        val main = listOf(KURO, CATPPUCCIN, TOKYONIGHT, KANAGAWA, ROSE_PINE, GRUVBOX, EVERFOREST, NORD)
    }
}
