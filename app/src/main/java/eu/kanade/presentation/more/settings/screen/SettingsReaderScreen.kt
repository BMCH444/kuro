package eu.kanade.presentation.more.settings.screen

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import eu.kanade.domain.kuro.KuroBubbleBgColor
import eu.kanade.domain.kuro.KuroBubbleFont
import eu.kanade.domain.kuro.KuroBubbleTextColor
import eu.kanade.domain.kuro.KuroTranslationCostEstimator
import eu.kanade.domain.kuro.KuroTranslationDisplayMode
import eu.kanade.domain.kuro.KuroTranslationPreferences
import eu.kanade.presentation.kuro.KuroTranslationConfigSheet
import eu.kanade.presentation.kuro.KuroTranslationFormatters
import eu.kanade.presentation.kuro.providerEntriesMap
import eu.kanade.presentation.kuro.sourceLangEntriesMap
import eu.kanade.presentation.kuro.targetLangEntriesMap
import eu.kanade.presentation.kuro.titleRes
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.util.system.hasDisplayCutout
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import java.text.NumberFormat

@Serializable
data object SettingsReaderScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_reader

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val readerPref = remember { context.appGraph.readerPreferences }
        val kuroTranslationPref = remember { context.appGraph.kuroTranslationPreferences }

        return listOf(
            Preference.PreferenceItem.ListPreference(
                preference = readerPref.defaultReadingMode,
                entries = ReadingMode.entries.drop(1)
                    .associate { it.flagValue to stringResource(it.stringRes) },
                title = stringResource(MR.strings.pref_viewer_type),
            ),
            Preference.PreferenceItem.ListPreference(
                preference = readerPref.doubleTapAnimSpeed,
                entries = mapOf(
                    1 to stringResource(MR.strings.double_tap_anim_speed_0),
                    500 to stringResource(MR.strings.double_tap_anim_speed_normal),
                    250 to stringResource(MR.strings.double_tap_anim_speed_fast),
                ),
                title = stringResource(MR.strings.pref_double_tap_anim_speed),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.showReadingMode,
                title = stringResource(MR.strings.pref_show_reading_mode),
                subtitle = stringResource(MR.strings.pref_show_reading_mode_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.showNavigationOverlayOnStart,
                title = stringResource(MR.strings.pref_show_navigation_mode),
                subtitle = stringResource(MR.strings.pref_show_navigation_mode_summary),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.pageTransitions,
                title = stringResource(MR.strings.pref_page_transitions),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = readerPref.loadAheadOnlyOverWifi,
                title = stringResource(MR.strings.pref_load_ahead_only_over_wifi),
                subtitle = stringResource(MR.strings.pref_load_ahead_only_over_wifi_summary),
            ),
            getDisplayGroup(readerPreferences = readerPref),
            getEInkGroup(readerPreferences = readerPref),
            getReadingGroup(readerPreferences = readerPref),
            getAutoScrollGroup(readerPreferences = readerPref),
            getPagedGroup(readerPreferences = readerPref),
            getWebtoonGroup(readerPreferences = readerPref),
            getNavigationGroup(readerPreferences = readerPref),
            getActionsGroup(readerPreferences = readerPref),
            getKuroReaderGroup(readerPreferences = readerPref),
            getKuroAiTranslationGroup(translationPreferences = kuroTranslationPref),
        )
    }

    @Composable
    private fun getDisplayGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val fullscreen by readerPreferences.fullscreen.collectAsState()
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_display),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.defaultOrientationType,
                    entries = ReaderOrientation.entries.drop(1)
                        .associate { it.flagValue to stringResource(it.stringRes) },
                    title = stringResource(MR.strings.pref_rotation_type),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.readerTheme,
                    entries = mapOf(
                        1 to stringResource(MR.strings.black_background),
                        2 to stringResource(MR.strings.gray_background),
                        0 to stringResource(MR.strings.white_background),
                        3 to stringResource(MR.strings.automatic_background),
                    ),
                    title = stringResource(MR.strings.pref_reader_theme),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.fullscreen,
                    title = stringResource(MR.strings.pref_fullscreen),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.drawUnderCutout,
                    title = stringResource(MR.strings.pref_cutout_short),
                    visible = LocalView.current.hasDisplayCutout() && fullscreen,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.keepScreenOn,
                    title = stringResource(MR.strings.pref_keep_screen_on),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.showPageNumber,
                    title = stringResource(MR.strings.pref_show_page_number),
                ),
            ),
        )
    }

    @Composable
    private fun getEInkGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val flashPageState by readerPreferences.flashOnPageChange.collectAsState()

        val flashColorPref = readerPreferences.flashColor

        return Preference.PreferenceGroup(
            title = "E-Ink",
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.flashOnPageChange,
                    title = stringResource(MR.strings.pref_flash_page),
                    subtitle = stringResource(MR.strings.pref_flash_page_summ),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.flashDurationMillis,
                    valueRange = ReaderPreferences.MILLI_CONVERSION.let { it..it * 15 step it },
                    title = stringResource(MR.strings.pref_flash_duration),
                    valueText = { stringResource(MR.strings.pref_flash_duration_summary, it) },
                    visible = flashPageState,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.flashPageInterval,
                    valueRange = 1..10,
                    title = stringResource(MR.strings.pref_flash_page_interval),
                    valueText = { pluralStringResource(MR.plurals.pref_pages, it, it) },
                    visible = flashPageState,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = flashColorPref,
                    entries = mapOf(
                        ReaderPreferences.FlashColor.BLACK to stringResource(MR.strings.pref_flash_style_black),
                        ReaderPreferences.FlashColor.WHITE to stringResource(MR.strings.pref_flash_style_white),
                        ReaderPreferences.FlashColor.WHITE_BLACK
                            to stringResource(MR.strings.pref_flash_style_white_black),
                    ),
                    title = stringResource(MR.strings.pref_flash_with),
                    visible = flashPageState,
                ),
            ),
        )
    }

    @Composable
    private fun getReadingGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_reading),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.skipRead,
                    title = stringResource(MR.strings.pref_skip_read_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.skipFiltered,
                    title = stringResource(MR.strings.pref_skip_filtered_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.skipDupe,
                    title = stringResource(MR.strings.pref_skip_dupe_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.alwaysShowChapterTransition,
                    title = stringResource(MR.strings.pref_always_show_chapter_transition),
                ),
            ),
        )
    }

    @Composable
    private fun getAutoScrollGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_auto_scroll),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.autoScroll,
                    title = stringResource(MR.strings.pref_auto_scroll_controls),
                    subtitle = stringResource(MR.strings.pref_auto_scroll_controls_summary),
                ),

            ),
        )
    }

    @Composable
    private fun getPagedGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val navModePref = readerPreferences.navigationModePager
        val imageScaleTypePref = readerPreferences.imageScaleType
        val dualPageSplitPref = readerPreferences.dualPageSplitPaged
        val rotateToFitPref = readerPreferences.dualPageRotateToFit

        val navMode by navModePref.collectAsState()
        val imageScaleType by imageScaleTypePref.collectAsState()
        val dualPageSplit by dualPageSplitPref.collectAsState()
        val rotateToFit by rotateToFitPref.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pager_viewer),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = navModePref,
                    entries = ReaderPreferences.TapZones
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_viewer_nav),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.pagerNavInverted,
                    entries = listOf(
                        ReaderPreferences.TappingInvertMode.NONE,
                        ReaderPreferences.TappingInvertMode.HORIZONTAL,
                        ReaderPreferences.TappingInvertMode.VERTICAL,
                        ReaderPreferences.TappingInvertMode.BOTH,
                    )
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_read_with_tapping_inverted),
                    visible = navMode != 5,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = imageScaleTypePref,
                    entries = ReaderPreferences.ImageScaleType
                        .mapIndexed { index, it -> index + 1 to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_image_scale_type),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.zoomStart,
                    entries = ReaderPreferences.ZoomStart
                        .mapIndexed { index, it -> index + 1 to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_zoom_start),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.cropBorders,
                    title = stringResource(MR.strings.pref_crop_borders),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.landscapeZoom,
                    title = stringResource(MR.strings.pref_landscape_zoom),
                    visible = imageScaleType == 1,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.navigateToPan,
                    title = stringResource(MR.strings.pref_navigate_pan),
                    visible = navMode != 5,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = dualPageSplitPref,
                    title = stringResource(MR.strings.pref_dual_page_split),
                    onValueChanged = {
                        rotateToFitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageInvertPaged,
                    title = stringResource(MR.strings.pref_dual_page_invert),
                    subtitle = stringResource(MR.strings.pref_dual_page_invert_summary),
                    visible = dualPageSplit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = rotateToFitPref,
                    title = stringResource(MR.strings.pref_page_rotate),
                    onValueChanged = {
                        dualPageSplitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageRotateToFitInvert,
                    title = stringResource(MR.strings.pref_page_rotate_invert),
                    visible = rotateToFit,
                ),
            ),
        )
    }

    @Composable
    private fun getWebtoonGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val numberFormat = remember { NumberFormat.getPercentInstance() }

        val navModePref = readerPreferences.navigationModeWebtoon
        val dualPageSplitPref = readerPreferences.dualPageSplitWebtoon
        val rotateToFitPref = readerPreferences.dualPageRotateToFitWebtoon

        val navMode by navModePref.collectAsState()
        val dualPageSplit by dualPageSplitPref.collectAsState()
        val rotateToFit by rotateToFitPref.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.webtoon_viewer),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = navModePref,
                    entries = ReaderPreferences.TapZones
                        .mapIndexed { index, it -> index to stringResource(it) }
                        .toMap(),
                    title = stringResource(MR.strings.pref_viewer_nav),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.webtoonNavInverted,
                    entries = listOf(
                        ReaderPreferences.TappingInvertMode.NONE,
                        ReaderPreferences.TappingInvertMode.HORIZONTAL,
                        ReaderPreferences.TappingInvertMode.VERTICAL,
                        ReaderPreferences.TappingInvertMode.BOTH,
                    )
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_read_with_tapping_inverted),
                    visible = navMode != 5,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.webtoonSidePadding,
                    valueRange = ReaderPreferences.let {
                        it.WEBTOON_PADDING_MIN..it.WEBTOON_PADDING_MAX
                    },
                    title = stringResource(MR.strings.pref_webtoon_side_padding),
                    valueText = { numberFormat.format(it / 100f) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = readerPreferences.readerHideThreshold,
                    entries = mapOf(
                        ReaderPreferences.ReaderHideThreshold.HIGHEST to stringResource(MR.strings.pref_highest),
                        ReaderPreferences.ReaderHideThreshold.HIGH to stringResource(MR.strings.pref_high),
                        ReaderPreferences.ReaderHideThreshold.LOW to stringResource(MR.strings.pref_low),
                        ReaderPreferences.ReaderHideThreshold.LOWEST to stringResource(MR.strings.pref_lowest),
                    ),
                    title = stringResource(MR.strings.pref_hide_threshold),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.cropBordersWebtoon,
                    title = stringResource(MR.strings.pref_crop_borders),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = dualPageSplitPref,
                    title = stringResource(MR.strings.pref_dual_page_split),
                    onValueChanged = {
                        rotateToFitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageInvertWebtoon,
                    title = stringResource(MR.strings.pref_dual_page_invert),
                    subtitle = stringResource(MR.strings.pref_dual_page_invert_summary),
                    visible = dualPageSplit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = rotateToFitPref,
                    title = stringResource(MR.strings.pref_page_rotate),
                    onValueChanged = {
                        dualPageSplitPref.set(false)
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.dualPageRotateToFitInvertWebtoon,
                    title = stringResource(MR.strings.pref_page_rotate_invert),
                    visible = rotateToFit,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.webtoonDoubleTapZoomEnabled,
                    title = stringResource(MR.strings.pref_double_tap_zoom),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.webtoonDisableZoomOut,
                    title = stringResource(MR.strings.pref_webtoon_disable_zoom_out),
                ),
            ),
        )
    }

    @Composable
    private fun getNavigationGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val readWithVolumeKeysPref = readerPreferences.readWithVolumeKeys
        val readWithVolumeKeys by readWithVolumeKeysPref.collectAsState()

        val verticalNavigator by readerPreferences.verticalNavigator.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_reader_navigation),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readWithVolumeKeysPref,
                    title = stringResource(MR.strings.pref_read_with_volume_keys),
                    subtitle = stringResource(MR.strings.pref_read_with_volume_keys_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.readWithVolumeKeysInverted,
                    title = stringResource(MR.strings.pref_read_with_volume_keys_inverted),
                    visible = readWithVolumeKeys,
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = readerPreferences.verticalNavigator,
                    entries = ReadingMode.entries.filter { it != ReadingMode.DEFAULT }
                        .associate { it to stringResource(it.stringRes) },
                    title = stringResource(MR.strings.pref_vertical_navigator),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.verticalNavigatorOnLeft,
                    title = stringResource(MR.strings.pref_webtoon_vertical_navigator_on_left),
                    visible = verticalNavigator.isNotEmpty(),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.verticalNavigatorHeight,
                    valueRange = 65..100,
                    steps = 6,
                    title = stringResource(MR.strings.pref_vertical_navigator_height),
                    visible = verticalNavigator.isNotEmpty(),
                ),
            ),
        )
    }

    @Composable
    private fun getActionsGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_reader_actions),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.readWithLongTap,
                    title = stringResource(MR.strings.pref_read_with_long_tap),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.folderPerManga,
                    title = stringResource(MR.strings.pref_create_folder_per_manga),
                    subtitle = stringResource(MR.strings.pref_create_folder_per_manga_summary),
                ),
            ),
        )
    }

    @Composable
    private fun getKuroReaderGroup(readerPreferences: ReaderPreferences): Preference.PreferenceGroup {
        val screenWarmth by readerPreferences.kuroScreenWarmth.collectAsState()
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.kuro_pref_category_reader),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.kuroScreenWarmth,
                    title = stringResource(MR.strings.kuro_reader_screen_warmth),
                    subtitle = stringResource(MR.strings.kuro_reader_screen_warmth_summary),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = readerPreferences.kuroScreenWarmthLevel,
                    valueRange = 0..100,
                    steps = 0,
                    title = stringResource(MR.strings.kuro_reader_warmth_level),
                    valueText = { "$it%" },
                    visible = screenWarmth,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.kuroEdgeSwipeGestures,
                    title = stringResource(MR.strings.kuro_reader_edge_swipe_gestures),
                    subtitle = stringResource(MR.strings.kuro_reader_edge_swipe_gestures_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.kuroPageBookmarks,
                    title = stringResource(MR.strings.kuro_reader_page_bookmarks),
                    subtitle = stringResource(MR.strings.kuro_reader_page_bookmarks_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = readerPreferences.kuroSkipBlankPages,
                    title = stringResource(MR.strings.kuro_reader_skip_blank_pages),
                    subtitle = stringResource(MR.strings.kuro_reader_skip_blank_pages_summary),
                ),
            ),
        )
    }

    @Composable
    private fun getKuroAiTranslationGroup(
        translationPreferences: KuroTranslationPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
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

        var cacheVersion by remember { mutableIntStateOf(0) }
        val cacheStats = remember(cacheVersion) { translationCache.cacheStats() }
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
                    if (base.isNotBlank()) {
                        translationPreferences.customBaseUrl.set(base)
                    }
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

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.kuro_ai_pref_group),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = translationPreferences.translationEnabled,
                    title = stringResource(MR.strings.kuro_ai_enable),
                    subtitle = stringResource(MR.strings.kuro_ai_enable_summary),
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.kuro_ai_api_key_config),
                    subtitle = keyStatusText,
                    visible = enabled,
                    onClick = { showConfigSheet = true },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = translationPreferences.provider,
                    entries = providerEntriesMap(),
                    title = stringResource(MR.strings.kuro_ai_provider),
                    visible = enabled,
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
                Preference.PreferenceItem.ListPreference(
                    preference = translationPreferences.displayMode,
                    entries = KuroTranslationDisplayMode.entries.associateWith { stringResource(it.titleRes()) },
                    title = stringResource(MR.strings.kuro_ai_display_mode),
                    visible = enabled,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = translationPreferences.bubbleFont,
                    entries = KuroBubbleFont.entries.associateWith { stringResource(it.titleRes()) },
                    title = stringResource(MR.strings.kuro_ai_bubble_font),
                    visible = enabled,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = translationPreferences.fontScalePercent,
                    valueRange = 70..150,
                    steps = 7,
                    title = stringResource(MR.strings.kuro_ai_font_size),
                    valueText = { "$it%" },
                    visible = enabled,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = translationPreferences.textColor,
                    entries = KuroBubbleTextColor.entries.associateWith { stringResource(it.titleRes()) },
                    title = stringResource(MR.strings.kuro_ai_text_color),
                    visible = enabled,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = translationPreferences.bubbleBgColor,
                    entries = KuroBubbleBgColor.entries.associateWith { stringResource(it.titleRes()) },
                    title = stringResource(MR.strings.kuro_ai_bubble_bg),
                    visible = enabled,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = translationPreferences.bubbleOpacityPercent,
                    valueRange = 50..100,
                    steps = 9,
                    title = stringResource(MR.strings.kuro_ai_bubble_opacity),
                    valueText = { "$it%" },
                    visible = enabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = translationPreferences.costSavingMode,
                    title = stringResource(MR.strings.kuro_ai_cost_saving),
                    subtitle = stringResource(MR.strings.kuro_ai_cost_saving_summary),
                    visible = enabled,
                ),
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
                        translationManager.clearCache()
                        cacheVersion++
                        context.toast(MR.strings.kuro_ai_cache_cleared)
                    },
                ),
                Preference.PreferenceItem.InfoPreference(
                    title = stringResource(MR.strings.kuro_ai_inpainting_note),
                ),
            ),
        )
    }
}
