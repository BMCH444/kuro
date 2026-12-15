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

    val displayMode: Preference<KuroTranslationDisplayMode> = preferenceStore.getEnum(
        "kuro_ai_translation_display_mode",
        KuroTranslationDisplayMode.OVERLAY,
    )

    val bubbleFont: Preference<KuroBubbleFont> = preferenceStore.getEnum(
        "kuro_ai_translation_bubble_font",
        KuroBubbleFont.AUTO,
    )

    val fontScalePercent: Preference<Int> = preferenceStore.getInt(
        "kuro_ai_translation_font_scale_pct",
        100,
    )

    val textColor: Preference<KuroBubbleTextColor> = preferenceStore.getEnum(
        "kuro_ai_translation_text_color",
        KuroBubbleTextColor.BLACK,
    )

    val bubbleBgColor: Preference<KuroBubbleBgColor> = preferenceStore.getEnum(
        "kuro_ai_translation_bg_color",
        KuroBubbleBgColor.AUTO_MATCH,
    )

    val bubbleOpacityPercent: Preference<Int> = preferenceStore.getInt(
        "kuro_ai_translation_bg_opacity_pct",
        95,
    )

    val costSavingMode: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_ai_translation_cost_saving_mode",
        true,
    )

    fun currentRenderStyle(): KuroTranslationRenderStyle {
        return KuroTranslationRenderStyle(
            font = bubbleFont.get(),
            fontScalePercent = fontScalePercent.get().coerceIn(70, 150),
            textColor = textColor.get(),
            bgColor = bubbleBgColor.get(),
            bgOpacityPercent = bubbleOpacityPercent.get().coerceIn(50, 100),
        )
    }
}
