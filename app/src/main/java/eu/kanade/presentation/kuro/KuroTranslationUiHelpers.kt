package eu.kanade.presentation.kuro

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.kuro.KuroSourceLanguage
import eu.kanade.domain.kuro.KuroTargetLanguage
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
    KuroSourceLanguage.ENGLISH -> MR.strings.kuro_ai_lang_en
    KuroSourceLanguage.JAPANESE -> MR.strings.kuro_ai_lang_ja
    KuroSourceLanguage.KOREAN -> MR.strings.kuro_ai_lang_ko
    KuroSourceLanguage.CHINESE -> MR.strings.kuro_ai_lang_zh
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
