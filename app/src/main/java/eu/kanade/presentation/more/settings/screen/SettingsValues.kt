package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.kuro.titleRes
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

// What is chosen in each page of settings, in a few words

@Composable
internal fun comicReaderValue(): String {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.readerPreferences }
    val mode by preferences.defaultReadingMode.collectAsState()
    val background by preferences.readerTheme.collectAsState()
    return twoValues(
        when (ReadingMode.fromPreference(mode).type) {
            null -> stringResource(MR.strings.kuro_mode_automatic)
            ReadingMode.ViewerType.Webtoon -> stringResource(MR.strings.webtoon_viewer)
            ReadingMode.ViewerType.Pager -> stringResource(MR.strings.kuro_mode_pages)
        },
        readerBackgrounds().getValue(background),
    )
}

@Composable
internal fun novelReaderValue(): String {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.novelReaderPreferences }
    val look = preferences.lookOf(isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl)
    val font by look.font.collectAsState()
    val size by look.fontSize.collectAsState()
    val theme by look.theme.collectAsState()
    return twoValues("${stringResource(font.titleRes)} $size", stringResource(theme.titleRes))
}

@Composable
internal fun translationValue(): String {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.kuroTranslationPreferences }
    val isEnabled by preferences.translationEnabled.collectAsState()
    val target by preferences.targetLanguage.collectAsState()
    return if (isEnabled) {
        stringResource(MR.strings.kuro_settings_translation_to, stringResource(target.titleRes()))
    } else {
        stringResource(MR.strings.off)
    }
}

@Composable
internal fun appearanceValue(): String {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.uiPreferences }
    val theme by preferences.appTheme.collectAsState()
    val mode by preferences.themeMode.collectAsState()
    val modeName = stringResource(
        when (mode) {
            ThemeMode.LIGHT -> MR.strings.theme_light
            ThemeMode.DARK -> MR.strings.theme_dark
            ThemeMode.SYSTEM -> MR.strings.kuro_settings_theme_like_phone
        },
    )
    val themeName = theme.titleRes?.let { stringResource(it) } ?: return modeName
    return twoValues(themeName, modeName)
}

@Composable
internal fun libraryValue(): String {
    val context = LocalContext.current
    val statsPreferences = remember { context.appGraph.kuroStatsPreferences }
    val libraryPreferences = remember { context.appGraph.libraryPreferences }
    val goal by statsPreferences.dailyChapterGoal.collectAsState()
    val interval by libraryPreferences.autoUpdateInterval.collectAsState()
    val goalText = pluralStringResource(MR.plurals.kuro_settings_goal, count = goal, goal)
    if (interval == 0) return goalText
    return twoValues(
        goalText,
        stringResource(MR.strings.kuro_settings_updates, libraryUpdateIntervals().getValue(interval)),
    )
}

@Composable
internal fun downloadsValue(): String {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.downloadPreferences }
    val onlyOverWifi by preferences.downloadOnlyOverWifi.collectAsState()
    return stringResource(if (onlyOverWifi) MR.strings.connected_to_wifi else MR.strings.kuro_settings_any_network)
}

@Composable
internal fun sourcesValue(): String {
    val context = LocalContext.current
    val extensions by remember { context.appGraph.extensionManager.loadedExtensionsFlow }.collectAsState(emptyList())
    val plugins by remember { context.appGraph.novelPluginManager.sources }.collectAsState(emptyList())
    val count = extensions.size + plugins.size
    return pluralStringResource(MR.plurals.kuro_settings_sources_installed, count = count, count)
}

@Composable
internal fun backupValue(): String {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.backupPreferences }
    val interval by preferences.backupInterval.collectAsState()
    return stringResource(MR.strings.kuro_settings_backup, backupIntervals().getValue(interval))
}

@Composable
internal fun trackingValue(): String {
    val context = LocalContext.current
    val trackers by remember { context.appGraph.trackerManager.loggedInTrackersFlow() }.collectAsState(emptyList())
    return if (trackers.isEmpty()) {
        stringResource(MR.strings.kuro_settings_no_account)
    } else {
        trackers.joinToString { it.name }
    }
}

@Composable
internal fun securityValue(): String {
    val context = LocalContext.current
    val preferences = remember { context.appGraph.securityPreferences }
    val isLocked by preferences.useAuthenticator.collectAsState()
    return stringResource(if (isLocked) MR.strings.kuro_settings_lock_on else MR.strings.kuro_settings_lock_off)
}

@Composable
private fun twoValues(first: String, second: String): String =
    stringResource(MR.strings.kuro_settings_two_values, first, second)

@Composable
internal fun readerBackgrounds(): Map<Int, String> = mapOf(
    1 to stringResource(MR.strings.black_background),
    2 to stringResource(MR.strings.gray_background),
    0 to stringResource(MR.strings.white_background),
    3 to stringResource(MR.strings.automatic_background),
)

@Composable
internal fun libraryUpdateIntervals(): Map<Int, String> = mapOf(
    0 to stringResource(MR.strings.update_never),
    12 to stringResource(MR.strings.update_12hour),
    24 to stringResource(MR.strings.update_24hour),
    48 to stringResource(MR.strings.update_48hour),
    72 to stringResource(MR.strings.update_72hour),
    168 to stringResource(MR.strings.update_weekly),
)

@Composable
internal fun backupIntervals(): Map<Int, String> = mapOf(
    0 to stringResource(MR.strings.off),
    6 to stringResource(MR.strings.update_6hour),
    12 to stringResource(MR.strings.update_12hour),
    24 to stringResource(MR.strings.update_24hour),
    48 to stringResource(MR.strings.update_48hour),
    168 to stringResource(MR.strings.update_weekly),
)
