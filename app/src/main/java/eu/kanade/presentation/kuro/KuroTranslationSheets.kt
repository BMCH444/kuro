package eu.kanade.presentation.kuro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroBubbleBgColor
import eu.kanade.domain.kuro.KuroBubbleFont
import eu.kanade.domain.kuro.KuroBubbleTextColor
import eu.kanade.domain.kuro.KuroChapterTranslationProgress
import eu.kanade.domain.kuro.KuroPageTranslation
import eu.kanade.domain.kuro.KuroSourceLanguage
import eu.kanade.domain.kuro.KuroTargetLanguage
import eu.kanade.domain.kuro.KuroTranslationCostEstimator
import eu.kanade.domain.kuro.KuroTranslationDisplayMode
import eu.kanade.domain.kuro.KuroTranslationProvider
import eu.kanade.domain.kuro.KuroTranslationUsage
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.tachiyomi.R
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.ContentCopy
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Error
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.roundedfilled.Visibility
import mihon.icons.materialsymbols.roundedfilled.VisibilityOff
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

@Composable
fun KuroTranslationProgressPill(
    progress: KuroChapterTranslationProgress?,
    isCurrentPageTranslating: Boolean,
    currentPageNumber: Int,
    onClick: () -> Unit,
    onCancelChapter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = (progress?.isRunning == true) || isCurrentPageTranslating
    if (!active) return

    Surface(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 12.dp, start = 16.dp, end = 16.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            val label = if (progress != null && progress.isRunning) {
                stringResource(
                    MR.strings.kuro_ai_chapter_progress_short,
                    progress.completed,
                    progress.total,
                )
            } else {
                stringResource(MR.strings.kuro_ai_translating_page, currentPageNumber.coerceAtLeast(1))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (progress != null && progress.isRunning) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Close,
                    contentDescription = stringResource(MR.strings.kuro_ai_cancel_translation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCancelChapter),
                )
            }
        }
    }
}

@Composable
fun KuroTranslationSheet(
    currentPageNumber: Int,
    totalPages: Int,
    provider: KuroTranslationProvider,
    apiKey: String,
    sourceLanguage: KuroSourceLanguage,
    targetLanguage: KuroTargetLanguage,
    displayMode: KuroTranslationDisplayMode,
    bubbleFont: KuroBubbleFont,
    fontScalePercent: Int,
    textColor: KuroBubbleTextColor,
    bubbleBgColor: KuroBubbleBgColor,
    bubbleOpacityPercent: Int,
    costSavingMode: Boolean,
    usage: KuroTranslationUsage,
    cacheStats: Pair<Int, Long>,
    currentTranslation: KuroPageTranslation?,
    isCurrentPageTranslating: Boolean,
    chapterProgress: KuroChapterTranslationProgress?,
    lastError: String?,
    onTranslatePage: (forceRetranslate: Boolean) -> Unit,
    onTranslateChapter: () -> Unit,
    onCancelChapter: () -> Unit,
    onChangeDisplayMode: (KuroTranslationDisplayMode) -> Unit,
    onChangeSourceLanguage: (KuroSourceLanguage) -> Unit,
    onChangeTargetLanguage: (KuroTargetLanguage) -> Unit,
    onChangeFont: (KuroBubbleFont) -> Unit,
    onChangeFontScale: (Int) -> Unit,
    onChangeTextColor: (KuroBubbleTextColor) -> Unit,
    onChangeBubbleBgColor: (KuroBubbleBgColor) -> Unit,
    onChangeBubbleOpacity: (Int) -> Unit,
    onToggleCostSaving: (Boolean) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenConfig: () -> Unit,
    onClearCache: () -> Unit,
    onDismissError: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val isMissingKey = provider.requiresApiKey && apiKey.isBlank()
    val hasPageTranslation = currentTranslation != null
    var showBubbles by remember { mutableStateOf(false) }
    var showStyleControls by remember { mutableStateOf(false) }

    var localFontScale by remember(fontScalePercent) { mutableIntStateOf(fontScalePercent) }
    var localOpacity by remember(bubbleOpacityPercent) { mutableIntStateOf(bubbleOpacityPercent) }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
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
            }

            if (!lastError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Close,
                                contentDescription = stringResource(MR.strings.action_close),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onTranslatePage(false) },
                    enabled = !isCurrentPageTranslating && currentPageNumber > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    if (isCurrentPageTranslating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isCurrentPageTranslating) {
                            stringResource(MR.strings.kuro_ai_translating_page, currentPageNumber)
                        } else {
                            stringResource(MR.strings.kuro_ai_translate_page, currentPageNumber.coerceAtLeast(1))
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (hasPageTranslation) {
                    OutlinedButton(
                        onClick = { onTranslatePage(true) },
                        enabled = !isCurrentPageTranslating,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Refresh,
                            contentDescription = stringResource(
                                MR.strings.kuro_ai_retranslate_page,
                                currentPageNumber.coerceAtLeast(1),
                            ),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (chapterProgress != null && chapterProgress.isRunning) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(
                                    MR.strings.kuro_ai_chapter_progress,
                                    chapterProgress.completed,
                                    chapterProgress.total,
                                    chapterProgress.currentPageNumber,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onCancelChapter) {
                                Text(stringResource(MR.strings.kuro_ai_cancel_translation))
                            }
                        }
                        val fraction = if (chapterProgress.total > 0) {
                            chapterProgress.completed.toFloat() / chapterProgress.total.toFloat()
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { fraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else if (totalPages > 0) {
                OutlinedButton(
                    onClick = onTranslateChapter,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(MR.strings.kuro_ai_translate_chapter, totalPages))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_ai_display_mode),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KuroTranslationDisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = displayMode == mode,
                            onClick = { onChangeDisplayMode(mode) },
                            label = { Text(stringResource(mode.titleRes())) },
                        )
                    }
                }
            }

            HorizontalDivider()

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

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleCostSaving(!costSavingMode) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(MR.strings.kuro_ai_cost_saving),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(MR.strings.kuro_ai_cost_saving_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = costSavingMode,
                        onCheckedChange = onToggleCostSaving,
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showStyleControls = !showStyleControls }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${stringResource(MR.strings.kuro_ai_bubble_font)} • ${localFontScale}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(
                            imageVector = if (showStyleControls) {
                                MaterialSymbols.Rounded.KeyboardArrowUp
                            } else {
                                MaterialSymbols.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                        )
                    }

                    AnimatedVisibility(visible = showStyleControls) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "${stringResource(MR.strings.kuro_ai_font_size)}: $localFontScale%",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Slider(
                                value = localFontScale.toFloat(),
                                onValueChange = { localFontScale = it.roundToInt() },
                                onValueChangeFinished = { onChangeFontScale(localFontScale) },
                                valueRange = 70f..150f,
                            )

                            Text(
                                text = "${stringResource(MR.strings.kuro_ai_bubble_opacity)}: $localOpacity%",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Slider(
                                value = localOpacity.toFloat(),
                                onValueChange = { localOpacity = it.roundToInt() },
                                onValueChangeFinished = { onChangeBubbleOpacity(localOpacity) },
                                valueRange = 50f..100f,
                            )

                            Text(
                                text = stringResource(MR.strings.kuro_ai_bubble_font),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                KuroBubbleFont.entries.forEach { font ->
                                    FilterChip(
                                        selected = bubbleFont == font,
                                        onClick = { onChangeFont(font) },
                                        label = { Text(stringResource(font.titleRes())) },
                                    )
                                }
                            }

                            Text(
                                text = stringResource(MR.strings.kuro_ai_text_color),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                KuroBubbleTextColor.entries.forEach { colorOption ->
                                    ColorSwatchDot(
                                        color = Color(colorOption.argb),
                                        selected = textColor == colorOption,
                                        isAuto = false,
                                        onClick = { onChangeTextColor(colorOption) },
                                    )
                                }
                            }

                            Text(
                                text = stringResource(MR.strings.kuro_ai_bubble_bg),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                KuroBubbleBgColor.entries.forEach { bgOption ->
                                    val swatchColor = if (bgOption == KuroBubbleBgColor.AUTO_MATCH) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color(bgOption.argb)
                                    }
                                    ColorSwatchDot(
                                        color = swatchColor,
                                        selected = bubbleBgColor == bgOption,
                                        isAuto = bgOption == KuroBubbleBgColor.AUTO_MATCH,
                                        onClick = { onChangeBubbleBgColor(bgOption) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val bubbleCount = currentTranslation?.bubbles?.size ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBubbles = !showBubbles }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(MR.strings.kuro_ai_bubbles_preview, bubbleCount),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(
                            imageVector = if (showBubbles) {
                                MaterialSymbols.Rounded.KeyboardArrowUp
                            } else {
                                MaterialSymbols.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                        )
                    }

                    AnimatedVisibility(visible = showBubbles) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (currentTranslation == null) {
                                Text(
                                    text = stringResource(MR.strings.kuro_ai_no_bubbles_yet),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (currentTranslation.bubbles.isEmpty()) {
                                Text(
                                    text = stringResource(MR.strings.kuro_ai_no_text_detected),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                currentTranslation.bubbles.forEach { bubble ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (bubble.originalText.isNotBlank()) {
                                                    Text(
                                                        text = bubble.originalText,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                val dir = if (bubble.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                                                    Text(
                                                        text = bubble.translatedText,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onCopyText(bubble.translatedText) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    imageVector = MaterialSymbols.Rounded.ContentCopy,
                                                    contentDescription = stringResource(
                                                        MR.strings.action_copy_to_clipboard,
                                                    ),
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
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
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                            MR.strings.kuro_ai_usage_tokens,
                            KuroTranslationFormatters.formatTokens(usage.totalInputTokens),
                            KuroTranslationFormatters.formatTokens(usage.totalOutputTokens),
                            usage.skippedBlankPages,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(MR.strings.kuro_ai_inpainting_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                MR.strings.kuro_ai_cache_summary,
                                cacheStats.first,
                                KuroTranslationFormatters.formatBytes(cacheStats.second),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (cacheStats.first > 0) {
                            TextButton(onClick = onClearCache) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(MR.strings.kuro_ai_clear_cache))
                            }
                        }
                    }
                }
            }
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
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
            )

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
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                }
                val iconTint = if (testSuccess) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
                Surface(
                    color = bannerColor,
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
                            tint = iconTint,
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
                OutlinedButton(
                    onClick = {
                        if (isTesting) return@OutlinedButton
                        isTesting = true
                        testMessage = null
                        scope.launch {
                            val res = onTestConnection(provider, apiKey, baseUrl)
                            isTesting = false
                            testSuccess = res.isSuccess
                            testMessage = res.getOrElse { it.message ?: "Error" }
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

@Composable
private fun ColorSwatchDot(
    color: Color,
    selected: Boolean,
    isAuto: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
            .border(width = if (selected) 2.5.dp else 1.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isAuto) {
            Text(
                text = "A",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else if (selected) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Check,
                contentDescription = null,
                tint = if (color == Color.White || (color.red > 0.75f && color.green > 0.75f)) {
                    Color.Black
                } else {
                    Color.White
                },
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
