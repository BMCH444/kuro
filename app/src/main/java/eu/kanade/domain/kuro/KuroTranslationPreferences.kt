package eu.kanade.domain.kuro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

@Inject
@SingleIn(AppScope::class)
class KuroTranslationPreferences(
    preferenceStore: PreferenceStore,
) {

    val translationEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_ai_translation_enabled",
        true,
    )

    val showFloatingButton: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_ai_show_floating_button",
        false,
    )

    val showVocabBreakdown: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_ai_show_vocab_breakdown",
        true,
    )

    val provider: Preference<KuroTranslationProvider> = preferenceStore.getEnum(
        "kuro_ai_translation_provider",
        KuroTranslationProvider.GEMINI,
    )

    val apiKey: Preference<String> = preferenceStore.getString(
        "kuro_ai_translation_api_key",
        "",
    )

    val customBaseUrl: Preference<String> = preferenceStore.getString(
        "kuro_ai_translation_custom_base_url",
        KuroTranslationProvider.CUSTOM_OPENAI.defaultBaseUrl,
    )

    val customModel: Preference<String> = preferenceStore.getString(
        "kuro_ai_translation_custom_model",
        "",
    )

    val sourceLanguage: Preference<KuroSourceLanguage> = preferenceStore.getEnum(
        "kuro_ai_translation_source_lang",
        KuroSourceLanguage.AUTO,
    )

    val targetLanguage: Preference<KuroTargetLanguage> = preferenceStore.getEnum(
        "kuro_ai_translation_target_lang",
        KuroTargetLanguage.ARABIC,
    )

    val costSavingMode: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_ai_translation_cost_saving_mode",
        true,
    )
}
