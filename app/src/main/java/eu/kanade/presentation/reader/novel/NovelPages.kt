package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.novel.reader.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.ChapterContent
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.LoadedChapter
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.State
import kotlinx.coroutines.flow.Flow

/** The direction the novel is read in, or that of the app while no chapter has loaded yet. */
@Composable
internal fun State.isRtl(): Boolean {
    return loaded.firstNotNullOfOrNull { (it.content as? ChapterContent.Loaded)?.isRtl }
        ?: (LocalLayoutDirection.current == LayoutDirection.Rtl)
}

/** What the scrolling and the paged reader need, and what they tell. */
@Immutable
class NovelPagesScope(
    val state: State,
    val preferences: NovelReaderPreferences,
    val colors: NovelColors,
    val selection: NovelSelectionState,
    val contentPadding: PaddingValues,
    /** 1 turns forward and -1 back, by taps and volume keys. */
    val turns: Flow<Int>,
    val isAutoScrolling: Boolean,
    val autoScrollSpeed: Int,
    val onPositionChanged: (chapterId: Long, position: NovelPosition) -> Unit,
    val onChapterFinished: (chapterId: Long) -> Unit,
    val onNeedNext: () -> Unit,
    val onOpenPrevious: () -> Unit,
    val onRetry: (chapterId: Long) -> Unit,
    val onOpenWeb: (chapterId: Long) -> Unit,
) {
    fun contentOf(chapterId: Long): ChapterContent.Loaded? {
        return state.loaded.find { it.chapter.id == chapterId }?.content as? ChapterContent.Loaded
    }

    fun storyShare(loaded: LoadedChapter): Float {
        return (state.indexOf(loaded.chapter.id) + 1f) / state.chapters.size.coerceAtLeast(1)
    }

    /** The position is that of the first visible line, which never gets to the end when [isEndVisible]. */
    fun reportPosition(chapterId: Long, blockIndex: Int, fraction: Float, isEndVisible: Boolean) {
        val firstVisible = contentOf(chapterId)?.positionAt(blockIndex, fraction) ?: return
        val position = if (isEndVisible) firstVisible.copy(percent = 100) else firstVisible
        onPositionChanged(chapterId, position)
        if (chapterId == state.loaded.last().chapter.id && position.percent >= PRELOAD_PERCENT) onNeedNext()
    }

    private companion object {
        const val PRELOAD_PERCENT = 50
    }
}
