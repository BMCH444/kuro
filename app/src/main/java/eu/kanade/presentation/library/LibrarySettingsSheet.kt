package eu.kanade.presentation.library

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.tachiyomi.ui.library.LibrarySettingsViewModel
import eu.kanade.tachiyomi.util.system.isReleaseBuildType
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.ArrowDownward
import mihon.icons.materialsymbols.rounded.ArrowUpward
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.Refresh
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Everything that decides what the library shows and how, with the less used part folded away. */
@Composable
fun LibrarySettingsSheet(
    onDismissRequest: () -> Unit,
    viewModel: LibrarySettingsViewModel,
    category: Category?,
    shownCount: Int,
    onClickRandom: () -> Unit,
    onClickUpdateAll: () -> Unit,
) {
    var showsMore by remember { mutableStateOf(false) }
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp),
            ) {
                SortChips(category, viewModel, showsMore)
                FilterChips(viewModel, showsMore)
                DisplayChips(viewModel)
                CoverSizeSlider(viewModel.libraryPreferences)
                TextButton(
                    onClick = { showsMore = !showsMore },
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Text(stringResource(MR.strings.kuro_advanced_options))
                    Icon(
                        imageVector = if (showsMore) {
                            MaterialSymbols.Rounded.KeyboardArrowUp
                        } else {
                            MaterialSymbols.Rounded.KeyboardArrowDown
                        },
                        contentDescription = null,
                    )
                }
                AnimatedVisibility(visible = showsMore) {
                    MoreOptions(
                        preferences = viewModel.libraryPreferences,
                        onClickRandom = onClickRandom,
                        onClickUpdateAll = onClickUpdateAll,
                    )
                }
            }
            Button(
                onClick = onDismissRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(pluralStringResource(MR.plurals.kuro_library_show_titles, shownCount, shownCount))
            }
        }
    }
}

@Composable
private fun SortChips(category: Category?, viewModel: LibrarySettingsViewModel, showsAll: Boolean) {
    val trackers by viewModel.trackersFlow.collectAsStateWithLifecycle()
    val sort = category.sort
    val shownSorts = buildList {
        addAll(MAIN_SORTS)
        val others = OTHER_SORTS.filter { (type) -> type != LibrarySort.Type.TrackerMean || trackers.isNotEmpty() }
        addAll(others.filter { (type) -> showsAll || type == sort.type })
    }
    SettingsChipRow(MR.strings.kuro_library_sort_by) {
        shownSorts.forEach { (type, labelRes) ->
            val isSelected = sort.type == type
            FilterChip(
                selected = isSelected,
                onClick = {
                    val isAscending = when {
                        type == LibrarySort.Type.Random -> true
                        isSelected -> !sort.isAscending
                        // Names read from the first letter, everything else from the most recent or the most
                        else -> type == LibrarySort.Type.Alphabetical
                    }
                    val direction = if (isAscending) {
                        LibrarySort.Direction.Ascending
                    } else {
                        LibrarySort.Direction.Descending
                    }
                    viewModel.setSort(category, type, direction)
                },
                label = { Text(stringResource(labelRes)) },
                leadingIcon = if (isSelected) {
                    {
                        ChipIcon(
                            when {
                                type == LibrarySort.Type.Random -> MaterialSymbols.Rounded.Refresh
                                sort.isAscending -> MaterialSymbols.Rounded.ArrowUpward
                                else -> MaterialSymbols.Rounded.ArrowDownward
                            },
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun FilterChips(viewModel: LibrarySettingsViewModel, showsAll: Boolean) {
    val preferences = viewModel.libraryPreferences
    val downloadedOnly by viewModel.preferences.downloadedOnly.collectAsState()
    val updateRestrictions by preferences.autoUpdateMangaRestrictions.collectAsState()
    val trackers by viewModel.trackersFlow.collectAsStateWithLifecycle()
    SettingsChipRow(MR.strings.kuro_library_show_only) {
        TriStateChip(MR.strings.action_filter_unread, preferences.filterUnread, viewModel)
        TriStateChip(
            labelRes = MR.strings.label_downloaded,
            preference = preferences.filterDownloaded,
            viewModel = viewModel,
            isForced = downloadedOnly,
        )
        TriStateChip(MR.strings.label_started, preferences.filterStarted, viewModel)
        TriStateChip(MR.strings.completed, preferences.filterCompleted, viewModel)
        TriStateChip(MR.strings.action_filter_bookmarked, preferences.filterBookmarked, viewModel, isShown = showsAll)
        // TODO: re-enable when custom intervals are ready for stable
        if (!isReleaseBuildType && LibraryPreferences.MANGA_OUTSIDE_RELEASE_PERIOD in updateRestrictions) {
            TriStateChip(
                labelRes = MR.strings.action_filter_interval_custom,
                preference = preferences.filterIntervalCustom,
                viewModel = viewModel,
                isShown = showsAll,
            )
        }
    }
    if (showsAll && trackers.isNotEmpty()) {
        SettingsChipRow(MR.strings.action_filter_tracked) {
            trackers.forEach { tracker ->
                val filter by preferences.filterTracking(tracker.id.toInt()).collectAsState()
                TriStateChip(
                    label = tracker.name,
                    filter = filter,
                    onClick = { viewModel.toggleTracker(tracker.id.toInt()) },
                )
            }
        }
    }
}

/** A filter in use stays in view even when the group it belongs to is folded away. */
@Composable
private fun TriStateChip(
    labelRes: StringResource,
    preference: Preference<TriState>,
    viewModel: LibrarySettingsViewModel,
    isShown: Boolean = true,
    isForced: Boolean = false,
) {
    val filter by preference.collectAsState()
    if (!isShown && filter == TriState.DISABLED) return
    TriStateChip(
        label = stringResource(labelRes),
        filter = if (isForced) TriState.ENABLED_IS else filter,
        enabled = !isForced,
        onClick = { viewModel.toggleFilter { preference } },
    )
}

@Composable
private fun TriStateChip(label: String, filter: TriState, onClick: () -> Unit, enabled: Boolean = true) {
    FilterChip(
        selected = filter != TriState.DISABLED,
        enabled = enabled,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = when (filter) {
            TriState.DISABLED -> null
            TriState.ENABLED_IS -> {
                { ChipIcon(MaterialSymbols.Rounded.Check) }
            }
            TriState.ENABLED_NOT -> {
                { ChipIcon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.kuro_library_excluded)) }
            }
        },
    )
}

@Composable
private fun ChipIcon(icon: ImageVector, description: String? = null) {
    Icon(imageVector = icon, contentDescription = description, modifier = Modifier.size(18.dp))
}

@Composable
private fun DisplayChips(viewModel: LibrarySettingsViewModel) {
    val displayMode by viewModel.libraryPreferences.displayMode.collectAsState()
    SettingsChipRow(MR.strings.action_display) {
        DISPLAY_MODES.forEach { (mode, labelRes) ->
            FilterChip(
                selected = displayMode == mode,
                onClick = { viewModel.setDisplayMode(mode) },
                label = { Text(stringResource(labelRes)) },
            )
        }
    }
}

@Composable
private fun CoverSizeSlider(preferences: LibraryPreferences) {
    val displayMode by preferences.displayMode.collectAsState()
    if (displayMode == LibraryDisplayMode.List) return
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columnPreference = if (isLandscape) preferences.landscapeColumns else preferences.portraitColumns
    val columns by columnPreference.collectAsState()
    SliderItem(
        value = columns,
        valueRange = 0..10,
        label = stringResource(MR.strings.pref_library_columns),
        valueString = if (columns > 0) columns.toString() else stringResource(MR.strings.label_auto),
        onChange = columnPreference::set,
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

@Composable
private fun MoreOptions(
    preferences: LibraryPreferences,
    onClickRandom: () -> Unit,
    onClickUpdateAll: () -> Unit,
) {
    Column {
        HeadingItem(MR.strings.overlay_header)
        CheckboxItem(stringResource(MR.strings.action_display_download_badge), preferences.downloadBadge)
        CheckboxItem(stringResource(MR.strings.action_display_unread_badge), preferences.unreadBadge)
        CheckboxItem(stringResource(MR.strings.action_display_language_badge), preferences.languageBadge)
        CheckboxItem(stringResource(MR.strings.kuro_library_status_badge), preferences.statusBadge)
        CheckboxItem(
            label = stringResource(MR.strings.action_display_show_continue_reading_button),
            pref = preferences.showContinueReadingButton,
        )
        HeadingItem(MR.strings.tabs_header)
        CheckboxItem(stringResource(MR.strings.action_display_show_tabs), preferences.categoryTabs)
        CheckboxItem(
            label = stringResource(MR.strings.action_display_show_number_of_items),
            pref = preferences.categoryNumberOfItems,
        )
        Column(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = onClickRandom) { Text(stringResource(MR.strings.action_open_random_manga)) }
            TextButton(onClick = onClickUpdateAll) { Text(stringResource(MR.strings.action_update_library)) }
        }
    }
}

private val MAIN_SORTS = listOf(
    LibrarySort.Type.LastRead to MR.strings.action_sort_last_read,
    LibrarySort.Type.LatestChapter to MR.strings.action_sort_latest_chapter,
    LibrarySort.Type.Alphabetical to MR.strings.action_sort_alpha,
    LibrarySort.Type.DateAdded to MR.strings.action_sort_date_added,
    LibrarySort.Type.UnreadCount to MR.strings.action_sort_unread_count,
)

private val OTHER_SORTS = listOf(
    LibrarySort.Type.TotalChapters to MR.strings.action_sort_total,
    LibrarySort.Type.LastUpdate to MR.strings.action_sort_last_manga_update,
    LibrarySort.Type.ChapterFetchDate to MR.strings.action_sort_chapter_fetch_date,
    LibrarySort.Type.TrackerMean to MR.strings.action_sort_tracker_score,
    LibrarySort.Type.Random to MR.strings.action_sort_random,
)

private val DISPLAY_MODES = listOf(
    LibraryDisplayMode.ComfortableGrid to MR.strings.action_display_comfortable_grid,
    LibraryDisplayMode.CompactGrid to MR.strings.action_display_grid,
    LibraryDisplayMode.CoverOnlyGrid to MR.strings.action_display_cover_only_grid,
    LibraryDisplayMode.List to MR.strings.action_display_list,
)
