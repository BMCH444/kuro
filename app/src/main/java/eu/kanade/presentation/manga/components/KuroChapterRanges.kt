package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.manga.ChapterList

/** @param index position in the chapter list of the first chapter of the range. */
data class KuroChapterRange(val label: String, val index: Int)

fun kuroChapterRanges(chapters: List<ChapterList>): List<KuroChapterRange> {
    val ranges = chapters.withIndex()
        .filter { it.value is ChapterList.Item }
        .chunked(RANGE_SIZE)
    if (ranges.size < 2) return emptyList()
    return ranges.map { range ->
        val numbers = listOf(range.first(), range.last())
            .map { (it.value as ChapterList.Item).chapter.chapterNumber }
        // Isolated left to right, or an Arabic layout shows the range backwards
        val label = numbers.joinToString(separator = "–", prefix = "\u2066", postfix = "\u2069") {
            formatChapterNumber(it)
        }
        KuroChapterRange(label = label, index = range.first().index)
    }
}

@Composable
fun KuroChapterRangeRow(
    ranges: List<KuroChapterRange>,
    onClick: (KuroChapterRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = ranges, key = { it.index }) { range ->
            SuggestionChip(
                onClick = { onClick(range) },
                label = { Text(text = range.label) },
            )
        }
    }
}

private const val RANGE_SIZE = 50
