package eu.kanade.presentation.kuro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroSnippetTranslation
import eu.kanade.domain.kuro.KuroSourceLanguage
import eu.kanade.domain.kuro.KuroTargetLanguage
import eu.kanade.domain.kuro.KuroTranslationCostEstimator
import eu.kanade.domain.kuro.KuroTranslationProvider
import eu.kanade.domain.kuro.KuroTranslationUsage
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.tachiyomi.R
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.ContentCopy
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Error
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.roundedfilled.Visibility
import mihon.icons.materialsymbols.roundedfilled.VisibilityOff
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroTranslationQuickSheet(
    provider: KuroTranslationProvider,
    apiKey: String,
    sourceLanguage: KuroSourceLanguage,
    targetLanguage: KuroTargetLanguage,
    showFloatingButton: Boolean,
    showVocabBreakdown: Boolean,
    costSavingMode: Boolean,
    usage: KuroTranslationUsage,
    history: List<KuroSnippetTranslation>,
    historyStats: Pair<Int, Long>,
    onStartSnip: () -> Unit,
    onChangeSourceLanguage: (KuroSourceLanguage) -> Unit,
    onChangeTargetLanguage: (KuroTargetLanguage) -> Unit,
    onToggleFloatingButton: (Boolean) -> Unit,
    onToggleVocabBreakdown: (Boolean) -> Unit,
    onToggleCostSaving: (Boolean) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenConfig: () -> Unit,
    onClearHistory: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val isMissingKey = provider.requiresApiKey && apiKey.isBlank()

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_kuro_translate),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(MR.strings.kuro_ai_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(provider.titleRes()),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(onClick = onOpenConfig) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Settings,
                        contentDescription = stringResource(MR.strings.kuro_ai_api_key_config),
                    )
                }
            }

            if (isMissingKey) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                MR.strings.kuro_ai_api_key_missing_banner,
                                stringResource(provider.titleRes()),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Button(
                            onClick = onOpenConfig,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(MR.strings.kuro_ai_configure_key_action))
                        }
                    }
                }
            } else {
                Button(
                    onClick = {
                        onDismissRequest()
                        onStartSnip()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_kuro_translate),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(MR.strings.kuro_ai_snip_action))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_ai_source_lang),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KuroSourceLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = sourceLanguage == lang,
                            onClick = { onChangeSourceLanguage(lang) },
                            label = { Text(stringResource(lang.titleRes())) },
                        )
                    }
                }

                Text(
                    text = stringResource(MR.strings.kuro_ai_target_lang),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KuroTargetLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = targetLanguage == lang,
                            onClick = { onChangeTargetLanguage(lang) },
                            label = { Text(stringResource(lang.titleRes())) },
                        )
                    }
                }
            }

            HorizontalDivider()

            SheetSwitchRow(
                title = stringResource(MR.strings.kuro_ai_show_floating_button),
                subtitle = stringResource(MR.strings.kuro_ai_show_floating_button_summary),
                checked = showFloatingButton,
                onCheckedChange = onToggleFloatingButton,
            )

            SheetSwitchRow(
                title = stringResource(MR.strings.kuro_ai_show_vocab),
                subtitle = stringResource(MR.strings.kuro_ai_show_vocab_summary),
                checked = showVocabBreakdown,
                onCheckedChange = onToggleVocabBreakdown,
            )

            SheetSwitchRow(
                title = stringResource(MR.strings.kuro_ai_cost_saving),
                subtitle = stringResource(MR.strings.kuro_ai_cost_saving_summary),
                checked = costSavingMode,
                onCheckedChange = onToggleCostSaving,
            )

            if (history.isNotEmpty()) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_ai_history_title, history.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(MR.strings.kuro_ai_clear_cache))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    history.take(8).forEach { entry ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    if (entry.originalText.isNotBlank()) {
                                        Text(
                                            text = entry.originalText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    val dir = if (entry.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                    CompositionLocalProvider(LocalLayoutDirection provides dir) {
                                        Text(
                                            text = entry.translatedText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onCopyText(entry.translatedText) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.ContentCopy,
                                        contentDescription = stringResource(MR.strings.action_copy_to_clipboard),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_ai_usage_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(
                            MR.strings.kuro_ai_usage_summary,
                            usage.totalRequests,
                            usage.cacheHits,
                            KuroTranslationFormatters.formatUsd(usage.estimatedCostUsd),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(
                            MR.strings.kuro_ai_cache_summary,
                            historyStats.first,
                            KuroTranslationFormatters.formatBytes(historyStats.second),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

@Composable
fun KuroTranslationConfigSheet(
    initialProvider: KuroTranslationProvider,
    initialApiKey: String,
    initialBaseUrl: String,
    initialModel: String,
    costSavingMode: Boolean,
    onTestConnection: suspend (
        provider: KuroTranslationProvider,
        apiKey: String,
        baseUrl: String,
    ) -> Result<String>,
    onSave: (
        provider: KuroTranslationProvider,
        apiKey: String,
        baseUrl: String,
        model: String,
    ) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var provider by remember(initialProvider) { mutableStateOf(initialProvider) }
    var apiKey by remember(initialApiKey) { mutableStateOf(initialApiKey) }
    var baseUrl by remember(initialBaseUrl) { mutableStateOf(initialBaseUrl) }
    var model by remember(initialModel) { mutableStateOf(initialModel) }
    var showKey by remember { mutableStateOf(false) }

    var isTesting by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var testSuccess by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val effectiveDefault = KuroTranslationCostEstimator.resolveEffectiveModel(
        provider = provider,
        customModel = "",
        costSavingMode = costSavingMode,
    )

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_ai_api_key_config),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            Text(
                text = stringResource(MR.strings.kuro_ai_provider),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KuroTranslationProvider.entries.forEach { item ->
                    FilterChip(
                        selected = provider == item,
                        onClick = {
                            provider = item
                            testMessage = null
                        },
                        label = { Text(stringResource(item.titleRes())) },
                    )
                }
            }

            OutlinedTextField(
                value = apiKey,
                onValueChange = {
                    apiKey = it
                    testMessage = null
                },
                label = { Text(stringResource(MR.strings.kuro_ai_api_key_label)) },
                supportingText = { Text(stringResource(MR.strings.kuro_ai_api_key_hint)) },
                singleLine = true,
                visualTransformation = if (showKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) {
                                MaterialSymbols.RoundedFilled.VisibilityOff
                            } else {
                                MaterialSymbols.RoundedFilled.Visibility
                            },
                            contentDescription = null,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (provider.supportsCustomBaseUrl) {
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = {
                        baseUrl = it
                        testMessage = null
                    },
                    label = { Text(stringResource(MR.strings.kuro_ai_custom_base_url)) },
                    placeholder = { Text(provider.defaultBaseUrl) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (provider.supportsCustomModel) {
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text(stringResource(MR.strings.kuro_ai_custom_model)) },
                    placeholder = {
                        Text(stringResource(MR.strings.kuro_ai_model_default_hint, effectiveDefault))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (testMessage != null) {
                val bannerColor = if (testSuccess) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                }
                val bannerContentColor = if (testSuccess) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                }
                Surface(
                    color = bannerColor,
                    contentColor = bannerContentColor,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (testSuccess) {
                                MaterialSymbols.Rounded.Check
                            } else {
                                MaterialSymbols.Rounded.Error
                            },
                            contentDescription = null,
                            tint = bannerContentColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = testMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val fallbackError = stringResource(MR.strings.unknown_error)
                OutlinedButton(
                    onClick = {
                        if (isTesting) return@OutlinedButton
                        isTesting = true
                        testMessage = null
                        scope.launch {
                            val res = onTestConnection(provider, apiKey, baseUrl)
                            isTesting = false
                            testSuccess = res.isSuccess
                            testMessage = res.getOrElse { it.message ?: fallbackError }
                        }
                    },
                    enabled = !isTesting,
                    modifier = Modifier.weight(1f),
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(stringResource(MR.strings.kuro_ai_test_connection))
                }

                Button(
                    onClick = {
                        onSave(provider, apiKey.trim(), baseUrl.trim(), model.trim())
                        onDismissRequest()
                    },
                    colors = ButtonDefaults.buttonColors(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(MR.strings.action_save))
                }
            }
        }
    }
}
