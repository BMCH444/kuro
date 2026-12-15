package eu.kanade.presentation.kuro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroPageBookmark
import eu.kanade.presentation.components.AdaptiveSheet
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.BookmarkRemove
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroPageBookmarksSheet(
    currentChapterId: Long?,
    currentPageNumber: Int,
    currentPageBookmarked: Boolean,
    bookmarks: List<KuroPageBookmark>,
    onToggleCurrentPage: () -> Unit,
    onJumpToBookmark: (KuroPageBookmark) -> Unit,
    onRemoveBookmark: (KuroPageBookmark) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val currentChapterBookmarks = bookmarks
        .filter { it.chapterId == currentChapterId }
        .sortedBy { it.pageIndex }
    val otherChapterBookmarks = bookmarks.filter { it.chapterId != currentChapterId }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_reader_page_bookmarks),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            if (currentPageNumber > 0) {
                if (currentPageBookmarked) {
                    FilledTonalButton(
                        onClick = onToggleCurrentPage,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.BookmarkRemove,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(MR.strings.kuro_reader_remove_page_bookmark, currentPageNumber))
                    }
                } else {
                    Button(
                        onClick = onToggleCurrentPage,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.BookmarkAdd,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(MR.strings.kuro_reader_bookmark_page, currentPageNumber))
                    }
                }
            }

            HorizontalDivider()

            if (bookmarks.isEmpty()) {
                Text(
                    text = stringResource(MR.strings.kuro_reader_bookmarks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                if (currentChapterBookmarks.isNotEmpty()) {
                    Text(
                        text = stringResource(MR.strings.kuro_reader_bookmarks_current_chapter),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    currentChapterBookmarks.forEach { bookmark ->
                        KuroBookmarkRow(
                            title = stringResource(MR.strings.kuro_reader_page_label, bookmark.pageIndex + 1),
                            subtitle = null,
                            onClick = { onJumpToBookmark(bookmark) },
                            onDelete = { onRemoveBookmark(bookmark) },
                        )
                    }
                }

                if (otherChapterBookmarks.isNotEmpty()) {
                    Text(
                        text = stringResource(MR.strings.kuro_reader_bookmarks_other_chapters),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    otherChapterBookmarks.forEach { bookmark ->
                        KuroBookmarkRow(
                            title = bookmark.chapterName,
                            subtitle = stringResource(MR.strings.kuro_reader_page_label, bookmark.pageIndex + 1),
                            onClick = { onJumpToBookmark(bookmark) },
                            onDelete = { onRemoveBookmark(bookmark) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun KuroBookmarkRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = MaterialSymbols.RoundedFilled.Bookmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Delete,
                    contentDescription = stringResource(MR.strings.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
