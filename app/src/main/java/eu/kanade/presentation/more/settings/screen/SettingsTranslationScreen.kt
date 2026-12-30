package eu.kanade.presentation.more.settings.screen

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.kuro.KuroTranslationCostEstimator
import eu.kanade.presentation.kuro.KuroTranslationConfigSheet
import eu.kanade.presentation.kuro.KuroTranslationFormatters
import eu.kanade.presentation.kuro.providerEntriesMap
import eu.kanade.presentation.kuro.sourceLangEntriesMap
import eu.kanade.presentation.kuro.targetLangEntriesMap
import eu.kanade.presentation.kuro.titleRes
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Everything about the translation bubble of the comic reader. */
@Serializable
data object SettingsTranslationScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.kuro_settings_translation

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val translationPreferences = remember { context.appGraph.kuroTranslationPreferences }
        val translationManager = remember { context.appGraph.kuroTranslationManager }
        val translationCache = remember { context.appGraph.kuroTranslationCache }
        val usageStore = remember { context.appGraph.kuroTranslationUsageStore }
        val translator = remember { context.appGraph.kuroMangaTranslator }

        val enabled by translationPreferences.translationEnabled.collectAsState()
        val provider by translationPreferences.provider.collectAsState()
        val apiKey by translationPreferences.apiKey.collectAsState()
        val baseUrl by translationPreferences.customBaseUrl.collectAsState()
        val customModel by translationPreferences.customModel.collectAsState()
        val costSaving by translationPreferences.costSavingMode.collectAsState()
        val usage by usageStore.usage.collectAsState()
        val history by translationManager.history.collectAsState()

        val cacheStats = remember(history) { translationCache.stats() }
        var showConfigSheet by rememberSaveable { mutableStateOf(false) }
        var showResetUsageDialog by remember { mutableStateOf(false) }

        if (showResetUsageDialog) {
            AlertDialog(
                onDismissRequest = { showResetUsageDialog = false },
                title = { Text(stringResource(MR.strings.kuro_ai_usage_reset)) },
                text = {
                    Text(
                        stringResource(
                            MR.strings.kuro_ai_usage_tokens,
                            KuroTranslationFormatters.formatTokens(usage.totalInputTokens),
                            KuroTranslationFormatters.formatTokens(usage.totalOutputTokens),
                            usage.skippedBlankPages,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            usageStore.reset()
                            showResetUsageDialog = false
                            context.toast(MR.strings.kuro_ai_usage_reset_done)
                        },
                    ) {
                        Text(stringResource(MR.strings.action_reset))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetUsageDialog = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        if (showConfigSheet) {
            KuroTranslationConfigSheet(
                initialProvider = provider,
                initialApiKey = apiKey,
                initialBaseUrl = baseUrl,
                initialModel = customModel,
                costSavingMode = costSaving,
                onTestConnection = { prov, key, base ->
                    translator.testConnection(prov, key, base)
                },
                onSave = { prov, key, base, model ->
                    translationPreferences.provider.set(prov)
                    translationPreferences.apiKey.set(key)
                    translationPreferences.customBaseUrl.set(base.trim())
                    translationPreferences.customModel.set(model)
                },
                onDismissRequest = { showConfigSheet = false },
            )
        }

        val maskedKey = KuroTranslationCostEstimator.maskApiKey(apiKey)
        val keyStatusText = when {
            maskedKey.isNotEmpty() -> "${stringResource(provider.titleRes())} • $maskedKey"
            !provider.requiresApiKey -> stringResource(MR.strings.kuro_ai_api_key_optional_set)
            else -> stringResource(MR.strings.kuro_ai_api_key_not_set)
        }

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.kuro_settings_translation_bubble),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = translationPreferences.translationEnabled,
                        title = stringResource(MR.strings.kuro_ai_enable),
                        subtitle = stringResource(MR.strings.kuro_ai_enable_summary),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = translationPreferences.sourceLanguage,
                        entries = sourceLangEntriesMap(),
                        title = stringResource(MR.strings.kuro_ai_source_lang),
                        visible = enabled,
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = translationPreferences.targetLanguage,
                        entries = targetLangEntriesMap(),
                        title = stringResource(MR.strings.kuro_ai_target_lang),
                        visible = enabled,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = translationPreferences.showVocabBreakdown,
                        title = stringResource(MR.strings.kuro_ai_show_vocab),
                        subtitle = stringResource(MR.strings.kuro_ai_show_vocab_summary),
                        visible = enabled,
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.kuro_settings_translation_service),
                visible = enabled,
                preferenceItems = listOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = translationPreferences.provider,
                        entries = providerEntriesMap(),
                        title = stringResource(MR.strings.kuro_ai_provider),
                        visible = enabled,
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.kuro_ai_api_key_config),
                        subtitle = keyStatusText,
                        visible = enabled,
                        onClick = { showConfigSheet = true },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = translationPreferences.costSavingMode,
                        title = stringResource(MR.strings.kuro_ai_cost_saving),
                        subtitle = stringResource(MR.strings.kuro_ai_cost_saving_summary),
                        visible = enabled,
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.kuro_settings_translation_usage),
                visible = enabled,
                preferenceItems = listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.kuro_ai_usage_title),
                        subtitle = stringResource(
                            MR.strings.kuro_ai_usage_summary,
                            usage.totalRequests,
                            usage.cacheHits,
                            KuroTranslationFormatters.formatUsd(usage.estimatedCostUsd),
                        ),
                        visible = enabled,
                        onClick = { showResetUsageDialog = true },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.kuro_ai_clear_cache),
                        subtitle = stringResource(
                            MR.strings.kuro_ai_cache_summary,
                            cacheStats.first,
                            KuroTranslationFormatters.formatBytes(cacheStats.second),
                        ),
                        visible = enabled,
                        onClick = {
                            translationManager.clearHistory()
                            context.toast(MR.strings.kuro_ai_cache_cleared)
                        },
                    ),
                ),
            ),
        )
    }
}
