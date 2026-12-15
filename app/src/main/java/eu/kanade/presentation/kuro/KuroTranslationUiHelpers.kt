package eu.kanade.presentation.kuro

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.kuro.KuroBubbleBgColor
import eu.kanade.domain.kuro.KuroBubbleFont
import eu.kanade.domain.kuro.KuroBubbleTextColor
import eu.kanade.domain.kuro.KuroSourceLanguage
import eu.kanade.domain.kuro.KuroTargetLanguage
import eu.kanade.domain.kuro.KuroTranslationDisplayMode
import eu.kanade.domain.kuro.KuroTranslationProvider
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale

fun KuroTranslationProvider.titleRes(): StringResource = when (this) {
    KuroTranslationProvider.GEMINI -> MR.strings.kuro_ai_provider_gemini
    KuroTranslationProvider.OPENAI -> MR.strings.kuro_ai_provider_openai
    KuroTranslationProvider.OPENROUTER -> MR.strings.kuro_ai_provider_openrouter
    KuroTranslationProvider.CLAUDE -> MR.strings.kuro_ai_provider_claude
    KuroTranslationProvider.CUSTOM_OPENAI -> MR.strings.kuro_ai_provider_custom
    KuroTranslationProvider.OCR_SPACE -> MR.strings.kuro_ai_provider_ocr_space
}

fun KuroSourceLanguage.titleRes(): StringResource = when (this) {
    KuroSourceLanguage.AUTO -> MR.strings.kuro_ai_lang_auto
    KuroSourceLanguage.JAPANESE -> MR.strings.kuro_ai_lang_ja
    KuroSourceLanguage.KOREAN -> MR.strings.kuro_ai_lang_ko
    KuroSourceLanguage.CHINESE -> MR.strings.kuro_ai_lang_zh
    KuroSourceLanguage.ENGLISH -> MR.strings.kuro_ai_lang_en
}

fun KuroTargetLanguage.titleRes(): StringResource = when (this) {
    KuroTargetLanguage.ARABIC -> MR.strings.kuro_ai_lang_ar
    KuroTargetLanguage.ENGLISH -> MR.strings.kuro_ai_lang_en
    KuroTargetLanguage.FRENCH -> MR.strings.kuro_ai_lang_fr
    KuroTargetLanguage.SPANISH -> MR.strings.kuro_ai_lang_es
    KuroTargetLanguage.GERMAN -> MR.strings.kuro_ai_lang_de
    KuroTargetLanguage.TURKISH -> MR.strings.kuro_ai_lang_tr
    KuroTargetLanguage.INDONESIAN -> MR.strings.kuro_ai_lang_id
    KuroTargetLanguage.RUSSIAN -> MR.strings.kuro_ai_lang_ru
    KuroTargetLanguage.JAPANESE -> MR.strings.kuro_ai_lang_ja
}

fun KuroTranslationDisplayMode.titleRes(): StringResource = when (this) {
    KuroTranslationDisplayMode.OVERLAY -> MR.strings.kuro_ai_mode_overlay
    KuroTranslationDisplayMode.TRANSLATION_ONLY -> MR.strings.kuro_ai_mode_translation_only
    KuroTranslationDisplayMode.ORIGINAL -> MR.strings.kuro_ai_mode_original
}

fun KuroBubbleFont.titleRes(): StringResource = when (this) {
    KuroBubbleFont.AUTO -> MR.strings.kuro_ai_font_auto
    KuroBubbleFont.TAJAWAL -> MR.strings.kuro_ai_font_tajawal
    KuroBubbleFont.IBM_PLEX_ARABIC -> MR.strings.kuro_ai_font_ibm_plex
    KuroBubbleFont.SYSTEM -> MR.strings.kuro_ai_font_system
}

fun KuroBubbleTextColor.titleRes(): StringResource = when (this) {
    KuroBubbleTextColor.BLACK -> MR.strings.kuro_ai_color_black
    KuroBubbleTextColor.WHITE -> MR.strings.kuro_ai_color_white
    KuroBubbleTextColor.DARK_PURPLE -> MR.strings.kuro_ai_color_dark_purple
    KuroBubbleTextColor.CREAM -> MR.strings.kuro_ai_color_cream
    KuroBubbleTextColor.YELLOW -> MR.strings.kuro_ai_color_yellow
}

fun KuroBubbleBgColor.titleRes(): StringResource = when (this) {
    KuroBubbleBgColor.AUTO_MATCH -> MR.strings.kuro_ai_bg_auto
    KuroBubbleBgColor.WHITE -> MR.strings.kuro_ai_bg_white
    KuroBubbleBgColor.DARK -> MR.strings.kuro_ai_bg_dark
    KuroBubbleBgColor.KURO_PURPLE -> MR.strings.kuro_ai_bg_purple
    KuroBubbleBgColor.CREAM -> MR.strings.kuro_ai_bg_cream
}

@Composable
fun providerEntriesMap(): Map<KuroTranslationProvider, String> {
    return KuroTranslationProvider.entries.associateWith { stringResource(it.titleRes()) }
}

@Composable
fun sourceLangEntriesMap(): Map<KuroSourceLanguage, String> {
    return KuroSourceLanguage.entries.associateWith { stringResource(it.titleRes()) }
}

@Composable
fun targetLangEntriesMap(): Map<KuroTargetLanguage, String> {
    return KuroTargetLanguage.entries.associateWith { stringResource(it.titleRes()) }
}

object KuroTranslationFormatters {

    fun formatUsd(amount: Double): String {
        return when {
            amount <= 0.0 -> "\$0.000"
            amount < 0.01 -> String.format(Locale.US, "\$%.4f", amount)
            else -> String.format(Locale.US, "\$%.3f", amount)
        }
    }

    fun formatTokens(tokens: Long): String {
        return when {
            tokens >= 1_000_000L -> String.format(Locale.US, "%.2fM", tokens / 1_000_000.0)
            tokens >= 1_000L -> String.format(Locale.US, "%.1fK", tokens / 1_000.0)
            else -> tokens.toString()
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1_024L -> String.format(Locale.US, "%.0f KB", bytes / 1_024.0)
            else -> "$bytes B"
        }
    }
}
