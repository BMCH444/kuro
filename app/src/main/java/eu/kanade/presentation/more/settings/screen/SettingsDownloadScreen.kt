package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.kuro.KuroSmartDownloadMangaPickerSheet
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.tachiyomi.data.download.KuroDownloadMetrics
import eu.kanade.tachiyomi.data.download.KuroDownloadTriggerWorker
import eu.kanade.tachiyomi.data.download.KuroSmartDownloadManager
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.download.service.KuroDownloadSchedule
import tachiyomi.domain.download.service.KuroSmartDownloadPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Clock

@Serializable
data object SettingsDownloadScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_downloads

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val getCategories = remember { context.appGraph.getCategories }
        val secretShelfManager = remember { context.appGraph.kuroSecretShelfManager }
        val allCategoriesRaw by getCategories.subscribe().collectAsState(initial = emptyList())
        val stealthState by secretShelfManager.filterState.collectAsState(
            initial = secretShelfManager.currentFilterState(),
        )
        val allCategories = remember(allCategoriesRaw, stealthState) {
            allCategoriesRaw.filterNot { stealthState.isCategoryHidden(it.id) }
        }

        val downloadPreferences = remember { context.appGraph.downloadPreferences }
        val kuroSmartDownloadPreferences = remember { context.appGraph.kuroSmartDownloadPreferences }
        val smartDownloadManager = remember { context.appGraph.kuroSmartDownloadManager }
        return listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = downloadPreferences.downloadOnlyOverWifi,
                title = stringResource(MR.strings.connected_to_wifi),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = downloadPreferences.saveChaptersAsCBZ,
                title = stringResource(MR.strings.save_chapter_as_cbz),
            ),
            getDeleteChaptersGroup(
                downloadPreferences = downloadPreferences,
                categories = allCategories,
            ),
            getAutoDownloadGroup(
                downloadPreferences = downloadPreferences,
                allCategories = allCategories,
            ),
            getDownloadAheadGroup(downloadPreferences = downloadPreferences),
            getKuroSmartDownloadsGroup(
                downloadPreferences = downloadPreferences,
                kuroSmartDownloadPreferences = kuroSmartDownloadPreferences,
                smartDownloadManager = smartDownloadManager,
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.kuro_settings_download_speed),
                isAdvanced = true,
                preferenceItems = listOf(
                    Preference.PreferenceItem.SliderPreference(
                        preference = downloadPreferences.parallelSourceLimit,
                        valueRange = 1..10,
                        title = stringResource(MR.strings.pref_download_concurrent_sources),
                    ),
                    Preference.PreferenceItem.SliderPreference(
                        preference = downloadPreferences.parallelPageLimit,
                        valueRange = 1..15,
                        title = stringResource(MR.strings.pref_download_concurrent_pages),
                        subtitle = stringResource(MR.strings.pref_download_concurrent_pages_summary),
                    ),
                ),
            ),
        )
    }

    @Composable
    private fun getDeleteChaptersGroup(
        downloadPreferences: DownloadPreferences,
        categories: List<Category>,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_delete_chapters),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadPreferences.removeAfterMarkedAsRead,
                    title = stringResource(MR.strings.pref_remove_after_marked_as_read),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = downloadPreferences.removeAfterReadSlots,
                    entries = mapOf(
                        -1 to stringResource(MR.strings.disabled),
                        0 to stringResource(MR.strings.last_read_chapter),
                        1 to stringResource(MR.strings.second_to_last),
                        2 to stringResource(MR.strings.third_to_last),
                        3 to stringResource(MR.strings.fourth_to_last),
                        4 to stringResource(MR.strings.fifth_to_last),
                    ),
                    title = stringResource(MR.strings.pref_remove_after_read),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadPreferences.removeBookmarkedChapters,
                    title = stringResource(MR.strings.pref_remove_bookmarked_chapters),
                ),
                getExcludedCategoriesPreference(
                    downloadPreferences = downloadPreferences,
                    categories = { categories },
                ),
            ),
        )
    }

    @Composable
    private fun getExcludedCategoriesPreference(
        downloadPreferences: DownloadPreferences,
        categories: () -> List<Category>,
    ): Preference.PreferenceItem.MultiSelectListPreference<String> {
        return Preference.PreferenceItem.MultiSelectListPreference(
            preference = downloadPreferences.removeExcludeCategories,
            entries = categories()
                .associate { it.id.toString() to it.visualName },
            title = stringResource(MR.strings.pref_remove_exclude_categories),
        )
    }

    @Composable
    private fun getAutoDownloadGroup(
        downloadPreferences: DownloadPreferences,
        allCategories: List<Category>,
    ): Preference.PreferenceGroup {
        val downloadNewChaptersPref = downloadPreferences.downloadNewChapters
        val downloadNewUnreadChaptersOnlyPref = downloadPreferences.downloadNewUnreadChaptersOnly
        val downloadNewChapterCategoriesPref = downloadPreferences.downloadNewChapterCategories
        val downloadNewChapterCategoriesExcludePref = downloadPreferences.downloadNewChapterCategoriesExclude

        val downloadNewChapters by downloadNewChaptersPref.collectAsState()

        val included by downloadNewChapterCategoriesPref.collectAsState()
        val excluded by downloadNewChapterCategoriesExcludePref.collectAsState()
        var showDialog by rememberSaveable { mutableStateOf(false) }
        if (showDialog) {
            TriStateListDialog(
                title = stringResource(MR.strings.categories),
                message = stringResource(MR.strings.pref_download_new_categories_details),
                items = allCategories,
                initialChecked = included.mapNotNull { id -> allCategories.find { it.id.toString() == id } },
                initialInversed = excluded.mapNotNull { id -> allCategories.find { it.id.toString() == id } },
                itemLabel = { it.visualName },
                onDismissRequest = { showDialog = false },
                onValueChanged = { newIncluded, newExcluded ->
                    downloadNewChapterCategoriesPref.set(newIncluded.fastMap { it.id.toString() }.toSet())
                    downloadNewChapterCategoriesExcludePref.set(newExcluded.fastMap { it.id.toString() }.toSet())
                    showDialog = false
                },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_auto_download),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewChaptersPref,
                    title = stringResource(MR.strings.pref_download_new),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewUnreadChaptersOnlyPref,
                    title = stringResource(MR.strings.pref_download_new_unread_chapters_only),
                    visible = downloadNewChapters,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.categories),
                    subtitle = getCategoriesLabel(
                        allCategories = allCategories,
                        included = included,
                        excluded = excluded,
                    ),
                    visible = downloadNewChapters,
                    onClick = { showDialog = true },
                ),
            ),
        )
    }

    @Composable
    private fun getDownloadAheadGroup(
        downloadPreferences: DownloadPreferences,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.download_ahead),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = downloadPreferences.autoDownloadWhileReading,
                    entries = listOf(0, 1, 2, 3, 5, 10, 15, 20)
                        .associateWith {
                            if (it == 0) {
                                stringResource(MR.strings.disabled)
                            } else {
                                pluralStringResource(MR.plurals.next_unread_chapters, count = it, it)
                            }
                        },
                    title = stringResource(MR.strings.auto_download_while_reading),
                ),
                Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.download_ahead_info)),
            ),
        )
    }

    @Composable
    private fun getKuroSmartDownloadsGroup(
        downloadPreferences: DownloadPreferences,
        kuroSmartDownloadPreferences: KuroSmartDownloadPreferences,
        smartDownloadManager: KuroSmartDownloadManager,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val getFavorites = remember { context.appGraph.getFavorites }
        val getLibraryManga = remember { context.appGraph.getLibraryManga }
        val secretShelfManager = remember { context.appGraph.kuroSecretShelfManager }
        val downloadManager = remember { context.appGraph.downloadManager }

        val smartEnabled by kuroSmartDownloadPreferences.smartDownloadsEnabled.collectAsState()
        val storageCapMb by kuroSmartDownloadPreferences.storageCapMb.collectAsState()
        val keepLastChapters by kuroSmartDownloadPreferences.keepLastChapters.collectAsState()
        val scheduleEnabled by kuroSmartDownloadPreferences.scheduleEnabled.collectAsState()
        val scheduleStart by kuroSmartDownloadPreferences.scheduleStartHour.collectAsState()
        val scheduleEnd by kuroSmartDownloadPreferences.scheduleEndHour.collectAsState()
        val usedStorageBytes by smartDownloadManager.usedStorageBytes.collectAsState()
        val policies by kuroSmartDownloadPreferences.mangaAutoDownloadPolicies.collectAsState()
        val priorityIds by kuroSmartDownloadPreferences.priorityMangaIds.collectAsState()

        var showMangaPicker by rememberSaveable { mutableStateOf(false) }
        var favoriteManga by remember { mutableStateOf<List<Manga>>(emptyList()) }
        var localPolicies by remember(policies) { mutableStateOf(policies) }
        var localPriorities by remember(priorityIds) { mutableStateOf(priorityIds) }

        LaunchedEffect(smartEnabled) {
            if (smartEnabled) {
                smartDownloadManager.refreshUsedStorageBytes(force = false)
            }
        }

        LaunchedEffect(showMangaPicker) {
            if (showMangaPicker) {
                favoriteManga = withContext(Dispatchers.IO) {
                    val stealth = secretShelfManager.currentFilterState()
                    val allFavs = getFavorites.await()
                    if (!stealth.isActive) {
                        allFavs
                    } else {
                        val catsByMangaId = getLibraryManga.await().associate { it.id to it.categories }
                        allFavs.filterNot { manga ->
                            stealth.isHidden(manga.id, catsByMangaId[manga.id].orEmpty())
                        }
                    }
                }
            }
        }

        if (showMangaPicker) {
            KuroSmartDownloadMangaPickerSheet(
                mangaList = favoriteManga,
                policies = localPolicies,
                priorityIds = localPriorities,
                onSelectPolicy = { mangaId, policy ->
                    kuroSmartDownloadPreferences.setMangaPolicy(mangaId, policy)
                    localPolicies = kuroSmartDownloadPreferences.mangaAutoDownloadPolicies.get()
                },
                onTogglePriority = { mangaId, isPriority ->
                    kuroSmartDownloadPreferences.setPriorityManga(mangaId, isPriority)
                    localPriorities = kuroSmartDownloadPreferences.priorityMangaIds.get()
                },
                onDismissRequest = { showMangaPicker = false },
            )
        }

        val usedText = usedStorageBytes?.let(KuroDownloadMetrics::formatStorageSize)
            ?: stringResource(MR.strings.kuro_dl_storage_calculating)
        val hoursEntries = remember {
            (0..23).associateWith { KuroDownloadSchedule.formatHour(it) }
        }
        val capEntries = mapOf(
            0 to stringResource(MR.strings.kuro_dl_storage_cap_unlimited),
            512 to "512 MB",
            1024 to "1 GB",
            2048 to "2 GB",
            5120 to "5 GB",
            10240 to "10 GB",
            20480 to "20 GB",
        )
        val keepLastEntries = listOf(0, 3, 5, 10, 15, 20, 30).associateWith { count ->
            if (count == 0) {
                stringResource(MR.strings.disabled)
            } else {
                stringResource(MR.strings.kuro_dl_keep_last_value, count)
            }
        }

        val syncScheduleTrigger: (Boolean, Int, Int) -> Unit = { enabled, start, end ->
            if (!smartEnabled || !enabled) {
                KuroDownloadTriggerWorker.cancelAll(context)
            } else {
                val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
                if (KuroDownloadSchedule.isWithinWindow(now.hour, start, end)) {
                    KuroDownloadTriggerWorker.cancelSchedule(context)
                    if (downloadManager.queueState.value.isNotEmpty()) {
                        downloadManager.startDownloads(respectSchedule = true)
                    }
                } else if (downloadManager.queueState.value.isNotEmpty()) {
                    val delayMs = KuroDownloadSchedule.delayMillisUntilWindowStart(
                        nowHour = now.hour,
                        nowMinute = now.minute,
                        nowSecond = now.second,
                        startHour = start,
                        endHour = end,
                    )
                    KuroDownloadTriggerWorker.scheduleAtNextWindow(
                        context = context,
                        delayMillis = delayMs,
                        wifiOnly = downloadPreferences.downloadOnlyOverWifi.get(),
                    )
                }
            }
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.kuro_pref_category_smart_downloads),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroSmartDownloadPreferences.smartDownloadsEnabled,
                    title = stringResource(MR.strings.kuro_dl_smart_enabled),
                    subtitle = stringResource(MR.strings.kuro_dl_smart_enabled_summary),
                    onValueChanged = { enabled ->
                        if (!enabled) {
                            KuroDownloadTriggerWorker.cancelAll(context)
                        }
                        true
                    },
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.kuro_dl_storage_used),
                    subtitle = stringResource(MR.strings.kuro_dl_storage_used_summary, usedText),
                    visible = smartEnabled,
                    onClick = {
                        scope.launch {
                            val deleted = smartDownloadManager.runManualCleanup()
                            val msg = if (deleted > 0) {
                                context.stringResource(MR.strings.kuro_dl_cleanup_done, deleted)
                            } else {
                                context.stringResource(MR.strings.kuro_dl_cleanup_none)
                            }
                            context.toast(msg)
                        }
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = kuroSmartDownloadPreferences.storageCapMb,
                    entries = capEntries,
                    title = stringResource(MR.strings.kuro_dl_storage_cap),
                    visible = smartEnabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroSmartDownloadPreferences.autoPruneOnStorageCap,
                    title = stringResource(MR.strings.kuro_dl_auto_prune_cap),
                    subtitle = stringResource(MR.strings.kuro_dl_auto_prune_cap_summary),
                    visible = smartEnabled && storageCapMb > 0,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = kuroSmartDownloadPreferences.keepLastChapters,
                    entries = keepLastEntries,
                    title = stringResource(MR.strings.kuro_dl_keep_last),
                    visible = smartEnabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroSmartDownloadPreferences.keepUnreadChapters,
                    title = stringResource(MR.strings.kuro_dl_keep_unread),
                    subtitle = stringResource(MR.strings.kuro_dl_keep_unread_summary),
                    visible = smartEnabled && keepLastChapters > 0,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroSmartDownloadPreferences.autoResumeOnReconnect,
                    title = stringResource(MR.strings.kuro_dl_auto_resume),
                    subtitle = stringResource(MR.strings.kuro_dl_auto_resume_summary),
                    visible = smartEnabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroSmartDownloadPreferences.notifyOnComplete,
                    title = stringResource(MR.strings.kuro_dl_notify_complete),
                    subtitle = stringResource(MR.strings.kuro_dl_notify_complete_summary),
                    visible = smartEnabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroSmartDownloadPreferences.downloadAheadOnline,
                    title = stringResource(MR.strings.kuro_dl_ahead_online),
                    subtitle = stringResource(MR.strings.kuro_dl_ahead_online_summary),
                    visible = smartEnabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = kuroSmartDownloadPreferences.scheduleEnabled,
                    title = stringResource(MR.strings.kuro_dl_schedule_enabled),
                    subtitle = stringResource(MR.strings.kuro_dl_schedule_enabled_summary),
                    visible = smartEnabled,
                    onValueChanged = { enabled ->
                        syncScheduleTrigger(enabled, scheduleStart, scheduleEnd)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = kuroSmartDownloadPreferences.scheduleStartHour,
                    entries = hoursEntries,
                    title = stringResource(MR.strings.kuro_dl_schedule_start),
                    visible = smartEnabled && scheduleEnabled,
                    onValueChanged = { start ->
                        syncScheduleTrigger(scheduleEnabled, start, scheduleEnd)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = kuroSmartDownloadPreferences.scheduleEndHour,
                    entries = hoursEntries,
                    title = stringResource(MR.strings.kuro_dl_schedule_end),
                    visible = smartEnabled && scheduleEnabled,
                    onValueChanged = { end ->
                        syncScheduleTrigger(scheduleEnabled, scheduleStart, end)
                        true
                    },
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.kuro_dl_manage_manga),
                    subtitle = stringResource(
                        MR.strings.kuro_dl_manage_manga_summary,
                        policies.size,
                        priorityIds.size,
                    ),
                    visible = smartEnabled,
                    onClick = { showMangaPicker = true },
                ),
            ),
        )
    }
}
