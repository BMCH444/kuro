package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.reader.novel.NovelReplaceDialog
import eu.kanade.presentation.reader.novel.ThemeRow
import eu.kanade.presentation.reader.novel.WordSettings
import eu.kanade.presentation.reader.novel.rememberNovelColors
import eu.kanade.presentation.reader.novel.rememberNovelStyle
import eu.kanade.tachiyomi.novel.reader.NovelFont
import eu.kanade.tachiyomi.novel.reader.NovelReaderPreferences
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Serializable
data object SettingsNovelReaderScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.kuro_settings_novel_reader

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val preferences = remember { context.appGraph.novelReaderPreferences }
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        // The language of the app comes first, being the likeliest one of the novels
        return listOf(
            getLookGroup(preferences, isArabic = isRtl),
            getReadingGroup(preferences),
            getWordsGroup(preferences),
            getLookGroup(preferences, isArabic = !isRtl),
        )
    }

    @Composable
    private fun getLookGroup(preferences: NovelReaderPreferences, isArabic: Boolean): Preference.PreferenceGroup {
        val look = preferences.lookOf(isArabic)
        val percent = @Composable { value: Int -> stringResource(MR.strings.kuro_novel_percent, value) }
        return Preference.PreferenceGroup(
            title = stringResource(
                if (isArabic) MR.strings.kuro_settings_novel_look_arabic else MR.strings.kuro_settings_novel_look_other,
            ),
            preferenceItems = listOf(
                Preference.PreferenceItem.CustomPreference(title = "") {
                    LookSample(preferences, isArabic)
                },
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.kuro_settings_novel_colour),
                ) {
                    ThemeRow(look.theme)
                },
                Preference.PreferenceItem.ListPreference(
                    preference = look.font,
                    entries = NovelFont.entries.associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.kuro_settings_novel_font),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = look.fontSize,
                    valueRange = 12..36,
                    title = stringResource(MR.strings.kuro_novel_font_size),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = look.lineHeight,
                    valueRange = 120..260 step 10,
                    title = stringResource(MR.strings.kuro_novel_line_height),
                    valueText = percent,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = look.paragraphSpacing,
                    valueRange = 0..200 step 20,
                    title = stringResource(MR.strings.kuro_novel_paragraph_spacing),
                    valueText = percent,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = look.margin,
                    valueRange = 8..48 step 4,
                    title = stringResource(MR.strings.kuro_novel_margin),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = look.justify,
                    title = stringResource(MR.strings.kuro_novel_justify),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = look.indent,
                    title = stringResource(MR.strings.kuro_novel_indent),
                ),
            ),
        )
    }

    /** A few lines as the reader would show them. */
    @Composable
    private fun LookSample(preferences: NovelReaderPreferences, isArabic: Boolean) {
        val colors = rememberNovelColors(preferences.lookOf(isArabic), cover = null)
        val style = rememberNovelStyle(preferences, colors, isRtl = isArabic)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(horizontal = style.margin, vertical = 20.dp),
        ) {
            Text(text = if (isArabic) ARABIC_SAMPLE else ENGLISH_SAMPLE, style = style.body)
        }
    }

    @Composable
    private fun getReadingGroup(preferences: NovelReaderPreferences) = Preference.PreferenceGroup(
        title = stringResource(MR.strings.kuro_settings_group_reading),
        preferenceItems = listOf(
            Preference.PreferenceItem.ListPreference(
                preference = preferences.paged,
                entries = mapOf(
                    false to stringResource(MR.strings.kuro_novel_mode_scroll),
                    true to stringResource(MR.strings.kuro_novel_mode_paged),
                ),
                title = stringResource(MR.strings.viewer),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.volumeKeys,
                title = stringResource(MR.strings.kuro_novel_volume_keys),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.tapEdges,
                title = stringResource(MR.strings.kuro_novel_tap_edges),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.keepScreenOn,
                title = stringResource(MR.strings.kuro_novel_keep_screen_on),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = preferences.showStatus,
                title = stringResource(MR.strings.kuro_novel_show_status),
            ),
            Preference.PreferenceItem.SliderPreference(
                preference = preferences.autoScrollSpeed,
                valueRange = 1..12,
                title = stringResource(MR.strings.kuro_novel_auto_scroll_speed),
            ),
        ),
    )

    @Composable
    private fun getWordsGroup(preferences: NovelReaderPreferences): Preference.PreferenceGroup {
        var isAdding by rememberSaveable { mutableStateOf(false) }
        if (isAdding) {
            NovelReplaceDialog(
                selectedText = "",
                onConfirm = { original, replacement ->
                    preferences.addReplacement(original, replacement)
                    isAdding = false
                },
                onDismiss = { isAdding = false },
            )
        }
        val title = stringResource(MR.strings.kuro_novel_words)
        return Preference.PreferenceGroup(
            title = title,
            preferenceItems = listOf(
                Preference.PreferenceItem.CustomPreference(title = "") {
                    Column(modifier = Modifier.padding(vertical = 12.dp)) {
                        WordSettings(
                            preferences = preferences,
                            onAdd = { isAdding = true },
                            onRemove = preferences::removeReplacement,
                        )
                    }
                },
            ),
        )
    }
}

private const val ARABIC_SAMPLE =
    "وقف سامي أمام الباب طويلًا. كان يعرف أن ما خلفه لن يشبه ما تركه قبل عشر سنوات."
private const val ENGLISH_SAMPLE =
    "Sami stood at the door for a long time. He knew that what lay behind it would not be what he had left ten years ago."
