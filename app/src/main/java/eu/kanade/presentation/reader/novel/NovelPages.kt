package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.novel.reader.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.ChapterContent
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.State
import eu.kanade.tachiyomi.ui.reader.novel.rightToLeftBalance
import kotlinx.coroutines.flow.Flow

/** The direction the novel is read in, or that of its title while no chapter has loaded yet. */
internal fun State.isRtl(): Boolean {
    return loaded.firstNotNullOfOrNull { (it.content as? ChapterContent.Loaded)?.isRtl }
        ?: ((manga?.title?.rightToLeftBalance() ?: 0) > 0)
}

/** The [places] in a chapter that say what is searched for, one of which is shown. */
@Immutable
class NovelSearch(val places: List<NovelSelection>, val index: Int)

/** What the scrolling and the paged reader need, and what they tell. */
@Immutable
class NovelPagesScope(
    val state: State,
    val preferences: NovelReaderPreferences,
    val colors: NovelColors,
    val selection: NovelSelectionState,
    val search: NovelSearch?,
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

    fun marksOf(chapterId: Long, blockIndex: Int, length: Int): NovelMarks {
        val selected = selection.selection
        if (selected == null && search == null) return NovelMarks.None
        val selectedRange = selected?.rangeIn(chapterId, blockIndex, length)
        val found = search?.places.orEmpty().mapIndexedNotNull { index, place ->
            val color = if (index == search?.index) FoundColor else colors.accent.copy(alpha = MARK_ALPHA)
            place.rangeIn(chapterId, blockIndex, length)?.let { NovelMark(it, color) }
        }
        return NovelMarks(
            marks = found + listOfNotNull(selectedRange?.let { NovelMark(it, colors.accent.copy(alpha = MARK_ALPHA)) }),
            selected = selectedRange,
            others = colors.background.copy(alpha = OTHERS_ALPHA).takeIf { selected != null },
        )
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
        const val MARK_ALPHA = 0.32f
        const val OTHERS_ALPHA = 0.62f

        /** Reads on dark and light pages alike, unlike most accents. */
        val FoundColor = Color(0xB3E8A33D)
    }
}
