package eu.kanade.presentation.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.library.LibraryItem
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus

/** The titles of a category in one order, with those that have new chapters under a heading of their own. */
@Composable
internal fun LibraryGrid(
    state: LazyGridState,
    items: List<LibraryItem>,
    displayMode: LibraryDisplayMode,
    columns: Int,
    contentPadding: PaddingValues,
    selection: Set<Long>,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
    onClickNewChapters: () -> Unit,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
) {
    val isList = displayMode == LibraryDisplayMode.List
    val (newItems, otherItems) = items.partition { it.hasNewChapters }
    FastScrollLazyVerticalGrid(
        state = state,
        columns = when {
            isList -> GridCells.Fixed(1)
            columns == 0 -> GridCells.Adaptive(104.dp)
            else -> GridCells.Fixed(columns)
        },
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding + PaddingValues(horizontal = if (isList) 0.dp else 11.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(CommonMangaItemDefaults.GridVerticalSpacer),
        horizontalArrangement = Arrangement.spacedBy(CommonMangaItemDefaults.GridHorizontalSpacer),
    ) {
        if (!searchQuery.isNullOrEmpty()) {
            fullWidthItem(key = "global_search") {
                GlobalSearchItem(searchQuery = searchQuery, onClick = onGlobalSearchClicked)
            }
        }

        val titles: LazyGridScope.(List<LibraryItem>) -> Unit = { shownItems ->
            items(items = shownItems, key = { it.id }, contentType = { "library_item" }) { item ->
                LibraryGridItem(
                    item = item,
                    displayMode = displayMode,
                    selection = selection,
                    onClick = { onClick(item.libraryManga) },
                    onLongClick = { onLongClick(item.libraryManga) },
                    onClickContinueReading = onClickContinueReading
                        ?.takeIf { item.unreadCount > 0 }
                        ?.let { { it(item.libraryManga) } },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        if (newItems.isNotEmpty()) {
            fullWidthItem(key = "new_chapters") {
                SectionTitle(
                    titleRes = MR.strings.kuro_library_new_chapters,
                    isList = isList,
                    onClick = onClickNewChapters,
                )
            }
            titles(newItems)
            if (otherItems.isNotEmpty()) {
                fullWidthItem(key = "others") {
                    SectionTitle(titleRes = MR.strings.kuro_library_others, isList = isList)
                }
            }
        }
        titles(otherItems)
    }
}

private fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }
}

@Composable
private fun SectionTitle(
    titleRes: StringResource,
    isList: Boolean,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = if (isList) 16.dp else 5.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Icon(
                imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LibraryGridItem(
    item: LibraryItem,
    displayMode: LibraryDisplayMode,
    selection: Set<Long>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickContinueReading: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val manga = item.libraryManga.manga
    val isSelected = if (selection.isEmpty()) null else manga.id in selection
    when (displayMode) {
        LibraryDisplayMode.List -> MangaListItem(
            modifier = modifier,
            isSelected = isSelected == true,
            title = manga.title,
            readingState = readingStateOf(item),
            coverData = manga.asMangaCover(),
            badge = {
                DownloadsBadge(count = item.badges.downloadCount)
                StatusBadge(status = item.badges.status)
                LanguageBadge(sourceLanguage = item.badges.sourceLanguage)
            },
            onLongClick = onLongClick,
            onClick = onClick,
            onClickContinueReading = onClickContinueReading,
        )
        LibraryDisplayMode.ComfortableGrid -> MangaComfortableGridItem(
            modifier = modifier,
            isSelected = isSelected,
            title = manga.title,
            titleMaxLines = 1,
            readingState = readingStateOf(item),
            coverData = manga.asMangaCover(),
            coverBadgeStart = { DownloadsBadge(count = item.badges.downloadCount) },
            coverBadgeEnd = {
                StatusBadge(status = item.badges.status)
                LanguageBadge(sourceLanguage = item.badges.sourceLanguage)
            },
            onLongClick = onLongClick,
            onClick = onClick,
            onClickContinueReading = onClickContinueReading,
        )
        LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> MangaCompactGridItem(
            modifier = modifier,
            isSelected = isSelected,
            title = manga.title.takeIf { displayMode is LibraryDisplayMode.CompactGrid },
            coverData = manga.asMangaCover(),
            coverBadgeStart = {
                DownloadsBadge(count = item.badges.downloadCount)
                UnreadBadge(count = item.badges.unreadCount)
            },
            coverBadgeEnd = {
                StatusBadge(status = item.badges.status)
                LanguageBadge(sourceLanguage = item.badges.sourceLanguage)
            },
            onLongClick = onLongClick,
            onClick = onClick,
            onClickContinueReading = onClickContinueReading,
        )
    }
}

@Composable
private fun readingStateOf(item: LibraryItem): ReadingState {
    val libraryManga = item.libraryManga
    return ReadingState(
        readShare = if (libraryManga.totalChapters > 0) {
            libraryManga.readCount / libraryManga.totalChapters.toFloat()
        } else {
            0f
        },
        text = when {
            libraryManga.totalChapters == 0L -> stringResource(MR.strings.kuro_library_no_chapters)
            item.unreadCount == 0L -> stringResource(MR.strings.kuro_library_read_all)
            !libraryManga.hasStarted -> stringResource(MR.strings.kuro_library_not_started)
            else -> stringResource(MR.strings.kuro_library_chapters_left, item.unreadCount.toInt())
        },
        isEmphasized = item.hasNewChapters,
    )
}
