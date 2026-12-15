package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

enum class AppFont(val titleRes: StringResource) {
    DEFAULT(MR.strings.kuro_font_default),
    IBM_PLEX_ARABIC(MR.strings.kuro_font_ibm_plex),
    TAJAWAL(MR.strings.kuro_font_tajawal),
    SERIF(MR.strings.kuro_font_serif),
}
