package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Sort
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

private val quickFilters: List<Pair<StringResource, (LibraryPreferences) -> Preference<TriState>>> = listOf(
    MR.strings.action_filter_unread to LibraryPreferences::filterUnread,
    MR.strings.label_started to LibraryPreferences::filterStarted,
    MR.strings.completed to LibraryPreferences::filterCompleted,
    MR.strings.label_downloaded to LibraryPreferences::filterDownloaded,
)

/** The filters used most, one tap away. The full set stays in the library settings sheet. */
@Composable
internal fun LibraryQuickFilters(
    preferences: LibraryPreferences,
    sort: LibrarySort,
    onClickSort: () -> Unit,
    onToggleFilter: ((LibraryPreferences) -> Preference<TriState>) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "sort") {
            AssistChip(
                onClick = onClickSort,
                shape = CircleShape,
                label = { Text(text = stringResource(sort.type.labelRes)) },
                leadingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.AutoMirroredRounded.Sort,
                        contentDescription = stringResource(MR.strings.action_sort),
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
        items(quickFilters) { (labelRes, preference) ->
            val filterState by preference(preferences).collectAsState()
            FilterChip(
                selected = filterState != TriState.DISABLED,
                onClick = { onToggleFilter(preference) },
                shape = CircleShape,
                label = { Text(text = stringResource(labelRes)) },
                leadingIcon = when (filterState) {
                    TriState.DISABLED -> null
                    TriState.ENABLED_IS -> {
                        { FilterIcon(isExcluded = false) }
                    }
                    TriState.ENABLED_NOT -> {
                        { FilterIcon(isExcluded = true) }
                    }
                },
            )
        }
    }
}

@Composable
private fun FilterIcon(isExcluded: Boolean) {
    Icon(
        imageVector = if (isExcluded) MaterialSymbols.Rounded.Close else MaterialSymbols.Rounded.Check,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
    )
}

private val LibrarySort.Type.labelRes: StringResource
    get() = when (this) {
        LibrarySort.Type.Alphabetical -> MR.strings.action_sort_alpha
        LibrarySort.Type.TotalChapters -> MR.strings.action_sort_total
        LibrarySort.Type.LastRead -> MR.strings.action_sort_last_read
        LibrarySort.Type.LastUpdate -> MR.strings.action_sort_last_manga_update
        LibrarySort.Type.UnreadCount -> MR.strings.action_sort_unread_count
        LibrarySort.Type.LatestChapter -> MR.strings.action_sort_latest_chapter
        LibrarySort.Type.ChapterFetchDate -> MR.strings.action_sort_chapter_fetch_date
        LibrarySort.Type.DateAdded -> MR.strings.action_sort_date_added
        LibrarySort.Type.TrackerMean -> MR.strings.action_sort_tracker_score
        LibrarySort.Type.Random -> MR.strings.action_sort_random
    }
