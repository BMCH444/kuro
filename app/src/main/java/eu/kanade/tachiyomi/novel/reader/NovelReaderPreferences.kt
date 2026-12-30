package eu.kanade.tachiyomi.novel.reader

import androidx.compose.ui.graphics.Color
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.i18n.MR

@Inject
@SingleIn(AppScope::class)
class NovelReaderPreferences(
    preferenceStore: PreferenceStore,
    json: Json,
) {
    private val arabicLook = NovelLook(preferenceStore, keySuffix = "", defaultFont = NovelFont.NASKH)
    private val otherLook = NovelLook(preferenceStore, keySuffix = "_ltr", defaultFont = NovelFont.LORA)

    /** Arabic wants another font and size than what is written from left to right. */
    fun lookOf(isRtl: Boolean): NovelLook = if (isRtl) arabicLook else otherLook

    val paged: Preference<Boolean> = preferenceStore.getBoolean("novel_reader_paged", false)
    val volumeKeys: Preference<Boolean> = preferenceStore.getBoolean("novel_reader_volume_keys", true)
    val tapEdges: Preference<Boolean> = preferenceStore.getBoolean("novel_reader_tap_edges", false)
    val keepScreenOn: Preference<Boolean> = preferenceStore.getBoolean("novel_reader_keep_screen_on", true)
    val showStatus: Preference<Boolean> = preferenceStore.getBoolean("novel_reader_show_status", true)
    val autoScrollSpeed: Preference<Int> = preferenceStore.getInt("novel_reader_auto_scroll_speed", 4)

    /** In percent. 0 leaves it to the phone. */
    val brightness: Preference<Int> = preferenceStore.getInt("novel_reader_brightness", 0)

    /** Letters a minute, learned while reading. */
    val pace: Preference<Int> = preferenceStore.getInt("novel_reader_pace", 1000)

    val replacements: Preference<List<NovelReplacement>> = preferenceStore.getObjectFromString(
        key = "novel_reader_replacements",
        defaultValue = emptyList(),
        serializer = { json.encodeToString(it) },
        deserializer = {
            try {
                json.decodeFromString(it)
            } catch (_: SerializationException) {
                emptyList()
            }
        },
    )

    fun addReplacement(original: String, replacement: String) {
        val rule = NovelReplacement(original.trim(), replacement.trim())
        if (rule.original.isEmpty()) return
        val others = replacements.get().filterNot { it.original.equals(rule.original, ignoreCase = true) }
        replacements.set(others + rule)
    }

    fun removeReplacement(rule: NovelReplacement) {
        replacements.set(replacements.get() - rule)
    }
}

/** How the text of a novel looks. */
class NovelLook(preferenceStore: PreferenceStore, keySuffix: String, defaultFont: NovelFont) {
    val theme: Preference<NovelTheme> = preferenceStore.getEnum("novel_reader_theme$keySuffix", NovelTheme.APP)
    val font: Preference<NovelFont> = preferenceStore.getEnum("novel_reader_font$keySuffix", defaultFont)
    val fontSize: Preference<Int> = preferenceStore.getInt("novel_reader_font_size$keySuffix", 19)

    /** In percent of the font size, as is the paragraph spacing. */
    val lineHeight: Preference<Int> = preferenceStore.getInt("novel_reader_line_height$keySuffix", 180)
    val paragraphSpacing: Preference<Int> = preferenceStore.getInt("novel_reader_paragraph_spacing$keySuffix", 80)
    val margin: Preference<Int> = preferenceStore.getInt("novel_reader_margin$keySuffix", 22)
    val justify: Preference<Boolean> = preferenceStore.getBoolean("novel_reader_justify$keySuffix", false)
    val indent: Preference<Boolean> = preferenceStore.getBoolean("novel_reader_indent$keySuffix", false)
}

/** Text the user wants changed wherever a novel says it. An empty [replacement] takes it out. */
@Serializable
data class NovelReplacement(val original: String, val replacement: String)

/** The colours of the page. [accent] marks headings, progress and selected text. */
enum class NovelTheme(
    val titleRes: StringResource,
    val background: Color,
    val text: Color,
    val accent: Color,
) {
    /** Those of the app's own theme. These stand in for it in samples. */
    APP(MR.strings.kuro_novel_theme_app, Color(0xFF0E0A18), Color(0xFFD9D2E9), Color(0xFFB980FF)),
    NIGHT(MR.strings.kuro_novel_theme_night, Color(0xFF0E0A18), Color(0xFFD9D2E9), Color(0xFFB980FF)),
    BLACK(MR.strings.kuro_novel_theme_black, Color(0xFF000000), Color(0xFFBDBDBD), Color(0xFFA9A3B8)),
    DUSK(MR.strings.kuro_novel_theme_dusk, Color(0xFF23252B), Color(0xFFD3D4D9), Color(0xFF8FB4E8)),
    FOREST(MR.strings.kuro_novel_theme_forest, Color(0xFF14201B), Color(0xFFCBD9CF), Color(0xFF7FC8A0)),
    PAPER(MR.strings.kuro_novel_theme_paper, Color(0xFFFBFAF7), Color(0xFF24222A), Color(0xFF6D3FC0)),
    SEPIA(MR.strings.kuro_novel_theme_sepia, Color(0xFFF3E7D0), Color(0xFF4B3A2A), Color(0xFFA5602A)),
    SAKURA(MR.strings.kuro_novel_theme_sakura, Color(0xFFFCEEF1), Color(0xFF4A2C38), Color(0xFFC94F7C)),

    /** Tinted by the novel's cover. These colours stand in until it is known. */
    COVER(MR.strings.kuro_novel_theme_cover, Color(0xFF15121C), Color(0xFFD9D5E0), Color(0xFFB980FF)),
}

enum class NovelFont(val titleRes: StringResource) {
    SYSTEM(MR.strings.kuro_novel_font_system),
    NASKH(MR.strings.kuro_novel_font_naskh),
    AMIRI(MR.strings.kuro_novel_font_amiri),
    VAZIRMATN(MR.strings.kuro_novel_font_vazirmatn),
    TAJAWAL(MR.strings.kuro_font_tajawal),
    PLEX(MR.strings.kuro_font_ibm_plex),
    LORA(MR.strings.kuro_novel_font_lora),
}
