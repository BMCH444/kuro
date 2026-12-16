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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.fastMap
import androidx.core.content.ContextCompat
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.CategoryRoute
import mihon.core.navigation.LocalNavigator
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_CHARGING
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_NETWORK_NOT_METERED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_ONLY_ON_WIFI
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_HAS_UNREAD
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_COMPLETED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_NON_READ
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MANGA_OUTSIDE_RELEASE_PERIOD
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MARK_DUPLICATE_CHAPTER_READ_EXISTING
import tachiyomi.domain.library.service.LibraryPreferences.Companion.MARK_DUPLICATE_CHAPTER_READ_NEW
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Serializable
data object SettingsLibraryScreen : SearchableSettings {

    @Composable
    @ReadOnlyComposable
    override fun getTitleRes() = MR.strings.pref_category_library

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val getCategories = remember { context.appGraph.getCategories }
        val libraryPreferences = remember { context.appGraph.libraryPreferences }
        val secretShelfManager = remember { context.appGraph.kuroSecretShelfManager }
        val rawCategories by getCategories.subscribe().collectAsState(initial = emptyList())
        val stealth by secretShelfManager.filterState.collectAsState(initial = secretShelfManager.currentFilterState())
        val allCategories = remember(rawCategories, stealth) {
            rawCategories.filterNot { stealth.isCategoryHidden(it.id) }
        }

        return listOf(
            getCategoriesGroup(allCategories, libraryPreferences),
            getGlobalUpdateGroup(allCategories, libraryPreferences),
            getBehaviorGroup(libraryPreferences),
            getKuroCreativeToolsGroup(),
            getKuroStatsGroup(),
            getKuroRecommendationsGroup(),
        )
    }

    @Composable
    private fun getCategoriesGroup(
        allCategories: List<Category>,
        libraryPreferences: LibraryPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.current
        val scope = rememberCoroutineScope()
        val userCategoriesCount = allCategories.filterNot(Category::isSystemCategory).size

        // For default category
        val ids = listOf(libraryPreferences.defaultCategory.defaultValue()) +
            allCategories.fastMap { it.id.toInt() }
        val labels = listOf(stringResource(MR.strings.default_category_summary)) +
            allCategories.fastMap { it.visualName }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.categories),
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.action_edit_categories),
                    subtitle = pluralStringResource(
                        MR.plurals.num_categories,
                        count = userCategoriesCount,
                        userCategoriesCount,
                    ),
                    onClick = { navigator.push(CategoryRoute) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = libraryPreferences.defaultCategory,
                    entries = ids.zip(labels).toMap(),
                    title = stringResource(MR.strings.default_category),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.categorizedDisplaySettings,
                    title = stringResource(MR.strings.categorized_display_settings),
                    onValueChanged = {
                        if (!it) {
                            scope.launch {
                                context.appGraph.resetCategoryFlags.await()
                            }
                        }
                        true
                    },
                ),
            ),
        )
    }

    @Composable
    private fun getGlobalUpdateGroup(
        allCategories: List<Category>,
        libraryPreferences: LibraryPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current

        val autoUpdateIntervalPref = libraryPreferences.autoUpdateInterval
        val autoUpdateCategoriesPref = libraryPreferences.updateCategories
        val autoUpdateCategoriesExcludePref = libraryPreferences.updateCategoriesExclude

        val autoUpdateInterval by autoUpdateIntervalPref.collectAsState()

        val included by autoUpdateCategoriesPref.collectAsState()
        val excluded by autoUpdateCategoriesExcludePref.collectAsState()
        var showCategoriesDialog by rememberSaveable { mutableStateOf(false) }
        if (showCategoriesDialog) {
            TriStateListDialog(
                title = stringResource(MR.strings.categories),
                message = stringResource(MR.strings.pref_library_update_categories_details),
                items = allCategories,
                initialChecked = included.mapNotNull { id -> allCategories.find { it.id.toString() == id } },
                initialInversed = excluded.mapNotNull { id -> allCategories.find { it.id.toString() == id } },
                itemLabel = { it.visualName },
                onDismissRequest = { showCategoriesDialog = false },
                onValueChanged = { newIncluded, newExcluded ->
                    autoUpdateCategoriesPref.set(newIncluded.map { it.id.toString() }.toSet())
                    autoUpdateCategoriesExcludePref.set(newExcluded.map { it.id.toString() }.toSet())
                    showCategoriesDialog = false
                },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_library_update),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = autoUpdateIntervalPref,
                    entries = mapOf(
                        0 to stringResource(MR.strings.update_never),
                        12 to stringResource(MR.strings.update_12hour),
                        24 to stringResource(MR.strings.update_24hour),
                        48 to stringResource(MR.strings.update_48hour),
                        72 to stringResource(MR.strings.update_72hour),
                        168 to stringResource(MR.strings.update_weekly),
                    ),
                    title = stringResource(MR.strings.pref_library_update_interval),
                    onValueChanged = {
                        LibraryUpdateWorker.setupTask(context, it)
                        true
                    },
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = libraryPreferences.autoUpdateDeviceRestrictions,
                    entries = mapOf(
                        DEVICE_ONLY_ON_WIFI to stringResource(MR.strings.connected_to_wifi),
                        DEVICE_NETWORK_NOT_METERED to stringResource(MR.strings.network_not_metered),
                        DEVICE_CHARGING to stringResource(MR.strings.charging),
                    ),
                    title = stringResource(MR.strings.pref_library_update_restriction),
                    subtitle = stringResource(MR.strings.restrictions),
                    visible = autoUpdateInterval > 0,
                    onValueChanged = {
                        // Post to event looper to allow the preference to be updated.
                        ContextCompat.getMainExecutor(context).execute {
                            LibraryUpdateWorker.setupTask(context)
                        }
                        true
                    },
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.categories),
                    subtitle = getCategoriesLabel(
                        allCategories = allCategories,
                        included = included,
                        excluded = excluded,
                    ),
                    onClick = { showCategoriesDialog = true },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.autoUpdateMetadata,
                    title = stringResource(MR.strings.pref_library_update_refresh_metadata),
                    subtitle = stringResource(MR.strings.pref_library_update_refresh_metadata_summary),
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = libraryPreferences.autoUpdateMangaRestrictions,
                    entries = mapOf(
                        MANGA_HAS_UNREAD to stringResource(MR.strings.pref_update_only_completely_read),
                        MANGA_NON_READ to stringResource(MR.strings.pref_update_only_started),
                        MANGA_NON_COMPLETED to stringResource(MR.strings.pref_update_only_non_completed),
                        MANGA_OUTSIDE_RELEASE_PERIOD to stringResource(MR.strings.pref_update_only_in_release_period),
                    ),
                    title = stringResource(MR.strings.pref_library_update_smart_update),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.newShowUpdatesCount,
                    title = stringResource(MR.strings.pref_library_update_show_tab_badge),
                ),
            ),
        )
    }

    @Composable
    private fun getBehaviorGroup(
        libraryPreferences: LibraryPreferences,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_behavior),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = libraryPreferences.swipeToStartAction,
                    entries = mapOf(
                        LibraryPreferences.ChapterSwipeAction.Disabled to
                            stringResource(MR.strings.disabled),
                        LibraryPreferences.ChapterSwipeAction.ToggleBookmark to
                            stringResource(MR.strings.action_bookmark),
                        LibraryPreferences.ChapterSwipeAction.ToggleRead to
                            stringResource(MR.strings.action_mark_as_read),
                        LibraryPreferences.ChapterSwipeAction.Download to
                            stringResource(MR.strings.action_download),
                    ),
                    title = stringResource(MR.strings.pref_chapter_swipe_start),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = libraryPreferences.swipeToEndAction,
                    entries = mapOf(
                        LibraryPreferences.ChapterSwipeAction.Disabled to
                            stringResource(MR.strings.disabled),
                        LibraryPreferences.ChapterSwipeAction.ToggleBookmark to
                            stringResource(MR.strings.action_bookmark),
                        LibraryPreferences.ChapterSwipeAction.ToggleRead to
                            stringResource(MR.strings.action_mark_as_read),
                        LibraryPreferences.ChapterSwipeAction.Download to
                            stringResource(MR.strings.action_download),
                    ),
                    title = stringResource(MR.strings.pref_chapter_swipe_end),
                ),
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = libraryPreferences.markDuplicateReadChapterAsRead,
                    entries = mapOf(
                        MARK_DUPLICATE_CHAPTER_READ_EXISTING to
                            stringResource(MR.strings.pref_mark_duplicate_read_chapter_read_existing),
                        MARK_DUPLICATE_CHAPTER_READ_NEW to
                            stringResource(MR.strings.pref_mark_duplicate_read_chapter_read_new),
                    ),
                    title = stringResource(MR.strings.pref_mark_duplicate_read_chapter_read),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.hideMissingChapters,
                    title = stringResource(MR.strings.pref_hide_missing_chapter_indicators),
                ),
            ),
        )
    }

    @Composable
    private fun getKuroStatsGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val kuroStatsPreferences = remember { context.appGraph.kuroStatsPreferences }
        val kuroReadingSessionStore = remember { context.appGraph.kuroReadingSessionStore }
        val statsEnabled by kuroStatsPreferences.statsEnabled.collectAsState()
        var showResetDialog by rememberSaveable { mutableStateOf(false) }

        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text(stringResource(MR.strings.kuro_stats_reset_sessions)) },
                text = { Text(stringResource(MR.strings.kuro_stats_reset_sessions_confirm)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetDialog = false
                            scope.launch {
                                kuroReadingSessionStore.clearSessions()
                                context.toast(context.stringResource(MR.strings.kuro_stats_reset_sessions_done))
                            }
                        },
                    ) {
                        Text(stringResource(MR.strings.action_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        val dailyGoalEntries = listOf(1, 3, 5, 10, 15, 20, 30).associateWith {
            stringResource(MR.strings.kuro_stats_chapters_value, it)
        }
        val weeklyGoalEntries = listOf(10, 25, 50, 75, 100, 150, 200).associateWith {
            stringResource(MR.strings.kuro_stats_chapters_value, it)
        }
        val dailyMinutesEntries = listOf(15, 30, 45, 60, 90, 120).associateWith {
            stringResource(MR.strings.kuro_stats_minutes_value, it)
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.kuro_pref_category_stats),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroStatsPreferences.statsEnabled,
                    title = stringResource(MR.strings.kuro_stats_enabled),
                    subtitle = stringResource(MR.strings.kuro_stats_enabled_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroStatsPreferences.mangaStatsCardEnabled,
                    title = stringResource(MR.strings.kuro_stats_manga_card),
                    subtitle = stringResource(MR.strings.kuro_stats_manga_card_summary),
                    visible = statsEnabled,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = kuroStatsPreferences.dailyChapterGoal,
                    entries = dailyGoalEntries,
                    title = stringResource(MR.strings.kuro_stats_daily_goal),
                    visible = statsEnabled,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = kuroStatsPreferences.weeklyChapterGoal,
                    entries = weeklyGoalEntries,
                    title = stringResource(MR.strings.kuro_stats_weekly_goal),
                    visible = statsEnabled,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = kuroStatsPreferences.dailyMinutesGoal,
                    entries = dailyMinutesEntries,
                    title = stringResource(MR.strings.kuro_stats_daily_minutes_goal),
                    visible = statsEnabled,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.kuro_stats_reset_sessions),
                    subtitle = stringResource(MR.strings.kuro_stats_reset_sessions_summary),
                    visible = statsEnabled,
                    onClick = { showResetDialog = true },
                ),
            ),
        )
    }

    @Composable
    private fun getKuroRecommendationsGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val recPrefs = remember { context.appGraph.kuroRecommendationPreferences }
        val feedbackStore = remember { context.appGraph.kuroRecommendationFeedbackStore }
        val recEnabled by recPrefs.recommendationsEnabled.collectAsState()
        var showResetRecDialog by rememberSaveable { mutableStateOf(false) }

        if (showResetRecDialog) {
            AlertDialog(
                onDismissRequest = { showResetRecDialog = false },
                title = { Text(stringResource(MR.strings.kuro_rec_pref_reset)) },
                text = { Text(stringResource(MR.strings.kuro_rec_pref_reset_confirm)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetRecDialog = false
                            feedbackStore.resetAll()
                            context.toast(context.stringResource(MR.strings.kuro_rec_pref_reset_done))
                        },
                    ) {
                        Text(stringResource(MR.strings.action_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetRecDialog = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.kuro_rec_pref_group),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = recPrefs.recommendationsEnabled,
                    title = stringResource(MR.strings.kuro_rec_pref_enable),
                    subtitle = stringResource(MR.strings.kuro_rec_pref_enable_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = recPrefs.showOnHome,
                    title = stringResource(MR.strings.kuro_rec_pref_home),
                    subtitle = stringResource(MR.strings.kuro_rec_pref_home_summary),
                    visible = recEnabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = recPrefs.showSimilarOnDetails,
                    title = stringResource(MR.strings.kuro_rec_pref_similar),
                    subtitle = stringResource(MR.strings.kuro_rec_pref_similar_summary),
                    visible = recEnabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = recPrefs.excludeAlreadyRead,
                    title = stringResource(MR.strings.kuro_rec_pref_exclude_read),
                    subtitle = stringResource(MR.strings.kuro_rec_pref_exclude_read_summary),
                    visible = recEnabled,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.kuro_rec_pref_reset),
                    subtitle = stringResource(MR.strings.kuro_rec_pref_reset_summary),
                    visible = recEnabled,
                    onClick = { showResetRecDialog = true },
                ),
                Preference.PreferenceItem.InfoPreference(
                    stringResource(MR.strings.kuro_rec_privacy_badge),
                ),
            ),
        )
    }

    @Composable
    private fun getKuroCreativeToolsGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val featurePrefs = remember { context.appGraph.kuroFeaturePreferences }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.kuro_pref_category_creative_tools),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = featurePrefs.releaseRadarEnabled,
                    title = stringResource(MR.strings.kuro_radar_pref_enable),
                    subtitle = stringResource(MR.strings.kuro_radar_pref_enable_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = featurePrefs.momentsEnabled,
                    title = stringResource(MR.strings.kuro_moments_pref_enable),
                    subtitle = stringResource(MR.strings.kuro_moments_pref_enable_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = featurePrefs.moodShelvesEnabled,
                    title = stringResource(MR.strings.kuro_mood_pref_enable),
                    subtitle = stringResource(MR.strings.kuro_mood_pref_enable_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = featurePrefs.rouletteEnabled,
                    title = stringResource(MR.strings.kuro_roulette_pref_enable),
                    subtitle = stringResource(MR.strings.kuro_roulette_pref_enable_summary),
                ),
            ),
        )
    }
}
