package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.novel.reader.NovelFont
import eu.kanade.tachiyomi.novel.reader.NovelLook
import eu.kanade.tachiyomi.novel.reader.NovelReaderPreferences
import eu.kanade.tachiyomi.novel.reader.NovelReplacement
import eu.kanade.tachiyomi.novel.reader.NovelTheme
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.Remove
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.SwitchItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** The look of the text in the novel's language. Every change shows right away on the page above it. */
@Composable
internal fun NovelLookPanel(preferences: NovelReaderPreferences, isNovelRtl: Boolean) {
    var isArabic by remember { mutableStateOf(isNovelRtl) }
    var showsMore by remember { mutableStateOf(false) }
    val look = preferences.lookOf(isArabic)
    NovelPanel {
        Column(modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
            key(look) {
                ThemeRow(look.theme)
                FontSizeRow(look.fontSize)
            }
            BrightnessRow(preferences.brightness)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(MR.strings.kuro_novel_look_for),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = isArabic,
                    onClick = { isArabic = true },
                    label = { Text(stringResource(MR.strings.kuro_novel_look_arabic)) },
                )
                FilterChip(
                    selected = !isArabic,
                    onClick = { isArabic = false },
                    label = { Text(stringResource(MR.strings.kuro_novel_look_other)) },
                )
            }
            FilledTonalButton(
                onClick = { showsMore = !showsMore },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Text(stringResource(MR.strings.kuro_novel_look_more))
                Icon(
                    imageVector = if (showsMore) {
                        MaterialSymbols.Rounded.KeyboardArrowUp
                    } else {
                        MaterialSymbols.Rounded.KeyboardArrowDown
                    },
                    contentDescription = null,
                )
            }
            if (showsMore) key(look) { LookDetails(look) }
        }
    }
}

@Composable
private fun LookDetails(look: NovelLook) {
    FontRow(look.font)
    PreferenceSlider(look.lineHeight, 120..260 step 10, MR.strings.kuro_novel_line_height, PERCENT)
    PreferenceSlider(look.paragraphSpacing, 0..200 step 20, MR.strings.kuro_novel_paragraph_spacing, PERCENT)
    PreferenceSlider(look.margin, 8..48 step 4, MR.strings.kuro_novel_margin)
    SwitchItem(stringResource(MR.strings.kuro_novel_justify), look.justify)
    SwitchItem(stringResource(MR.strings.kuro_novel_indent), look.indent)
}

@Composable
private fun BrightnessRow(preference: Preference<Int>) {
    val brightness by preference.collectAsState()
    SliderItem(
        value = brightness,
        valueRange = 0..100,
        label = stringResource(MR.strings.kuro_novel_brightness),
        onChange = preference::set,
        steps = 0,
        valueString = if (brightness == 0) {
            stringResource(MR.strings.kuro_novel_brightness_auto)
        } else {
            stringResource(MR.strings.kuro_novel_percent, brightness)
        },
    )
}

@Composable
internal fun NovelReadingPanel(preferences: NovelReaderPreferences) {
    val paged by preferences.paged.collectAsState()
    NovelPanel {
        Column(modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !paged,
                    onClick = { preferences.paged.set(false) },
                    label = { Text(stringResource(MR.strings.kuro_novel_mode_scroll)) },
                )
                FilterChip(
                    selected = paged,
                    onClick = { preferences.paged.set(true) },
                    label = { Text(stringResource(MR.strings.kuro_novel_mode_paged)) },
                )
            }
            PreferenceSlider(preferences.autoScrollSpeed, 1..12, MR.strings.kuro_novel_auto_scroll_speed)
            if (!paged) SwitchItem(stringResource(MR.strings.kuro_novel_tap_edges), preferences.tapEdges)
            SwitchItem(stringResource(MR.strings.kuro_novel_volume_keys), preferences.volumeKeys)
            SwitchItem(stringResource(MR.strings.kuro_novel_keep_screen_on), preferences.keepScreenOn)
            SwitchItem(stringResource(MR.strings.kuro_novel_show_status), preferences.showStatus)
        }
    }
}

@Composable
internal fun NovelWordsPanel(
    preferences: NovelReaderPreferences,
    onAdd: () -> Unit,
    onRemove: (NovelReplacement) -> Unit,
) {
    NovelPanel {
        Column(modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
            WordSettings(preferences, onAdd, onRemove)
        }
    }
}

@Composable
internal fun WordSettings(
    preferences: NovelReaderPreferences,
    onAdd: () -> Unit,
    onRemove: (NovelReplacement) -> Unit,
) {
    val replacements by preferences.replacements.collectAsState()
    Text(
        text = stringResource(MR.strings.kuro_novel_words_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
    replacements.forEach { rule ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = rule.original, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = if (rule.replacement.isEmpty()) {
                        stringResource(MR.strings.kuro_novel_word_removed)
                    } else {
                        stringResource(MR.strings.kuro_novel_word_becomes, rule.replacement)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onRemove(rule) }) {
                Icon(MaterialSymbols.Rounded.Delete, contentDescription = stringResource(MR.strings.action_delete))
            }
        }
    }
    TextButton(onClick = onAdd, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(stringResource(MR.strings.kuro_novel_word_add))
    }
}

@Composable
internal fun ThemeRow(preference: Preference<NovelTheme>) {
    val selected by preference.collectAsState()
    LazyRow(
        state = rememberLazyListState(initialFirstVisibleItemIndex = selected.ordinal),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(NovelTheme.entries) { theme ->
            val isSelected = theme == selected
            Column(
                modifier = Modifier.selectable(
                    selected = isSelected,
                    role = Role.RadioButton,
                    onClick = { preference.set(theme) },
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(theme.background)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) theme.accent else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_novel_letter_sample),
                        color = theme.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = stringResource(theme.titleRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun FontRow(preference: Preference<NovelFont>) {
    val selected by preference.collectAsState()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(NovelFont.entries) { font ->
            FilterChip(
                selected = font == selected,
                onClick = { preference.set(font) },
                label = {
                    Text(text = stringResource(font.titleRes), fontFamily = font.toFontFamily(), fontSize = 16.sp)
                },
            )
        }
    }
}

@Composable
internal fun FontSizeRow(preference: Preference<Int>) {
    val size by preference.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(MR.strings.kuro_novel_font_size),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton(onClick = { preference.set(size - 1) }, enabled = size > FontSizes.first) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Remove,
                contentDescription = stringResource(MR.strings.kuro_novel_font_smaller),
            )
        }
        Text(
            text = size.toString(),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.size(width = 48.dp, height = 24.dp),
        )
        FilledTonalIconButton(onClick = { preference.set(size + 1) }, enabled = size < FontSizes.last) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Add,
                contentDescription = stringResource(MR.strings.kuro_novel_font_larger),
            )
        }
    }
}

@Composable
private fun PreferenceSlider(
    preference: Preference<Int>,
    range: IntProgression,
    label: StringResource,
    unit: String = "",
) {
    val value by preference.collectAsState()
    SliderItem(
        value = value,
        valueRange = range,
        label = stringResource(label),
        onChange = preference::set,
        steps = stepsOf(range),
        valueString = "$value$unit",
    )
}

/** The stops between the two ends. */
private fun stepsOf(range: IntProgression): Int = (range.last - range.first) / range.step - 1

private const val PERCENT = "%"
private val FontSizes = 12..40
