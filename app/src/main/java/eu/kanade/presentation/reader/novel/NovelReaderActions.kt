package eu.kanade.presentation.reader.novel

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.novel.reader.NovelReaderPreferences
import eu.kanade.tachiyomi.novel.reader.NovelReplacement
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.Quote
import tachiyomi.domain.chapter.model.Chapter

@Immutable
class NovelReaderActions(
    val preferences: NovelReaderPreferences,
    val onClose: () -> Unit,
    val onOpenEntry: () -> Unit,
    val onPositionChanged: (chapterId: Long, position: NovelPosition) -> Unit,
    val onChapterFinished: (chapterId: Long) -> Unit,
    val onNeedNext: () -> Unit,
    val onSeek: (percent: Int) -> Unit,
    val onJump: (NovelPosition) -> Unit,
    val onOpenChapter: (chapterId: Long) -> Unit,
    val onOpenAdjacentChapter: (offset: Int) -> Unit,
    val isDownloaded: (Chapter) -> Boolean,
    val onRetry: (chapterId: Long) -> Unit,
    val onToggleBookmark: () -> Unit,
    val onOpenWeb: (chapterId: Long) -> Unit,
    val onCopy: (String) -> Unit,
    val onSearchWeb: (String) -> Unit,
    val onAddReplacement: (original: String, replacement: String) -> Unit,
    val onRemoveReplacement: (NovelReplacement) -> Unit,
    val onShareQuote: (Bitmap) -> Unit,
    val onSaveQuoteImage: (Bitmap) -> Unit,
    val onSaveQuoteMoment: (Bitmap, Quote) -> Unit,
)
