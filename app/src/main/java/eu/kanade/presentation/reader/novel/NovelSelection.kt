package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.novel.reader.NovelBlock
import eu.kanade.tachiyomi.novel.reader.NovelTextParser

/** A run of whole sentences, which can cross paragraphs. [end] is exclusive. */
@Immutable
data class NovelSelection(val chapterId: Long, val start: TextPoint, val end: TextPoint) {

    fun rangeIn(blockChapterId: Long, blockIndex: Int, length: Int): IntRange? {
        if (blockChapterId != chapterId || blockIndex !in start.blockIndex..end.blockIndex) return null
        val from = if (blockIndex == start.blockIndex) start.offset else 0
        val to = if (blockIndex == end.blockIndex) end.offset else length
        return from until to
    }

    fun textFrom(blocks: List<NovelBlock>): String {
        return (start.blockIndex..end.blockIndex)
            .mapNotNull { index ->
                val text = (blocks.getOrNull(index) as? NovelBlock.Text)?.text?.text ?: return@mapNotNull null
                val range = rangeIn(chapterId, index, text.length) ?: return@mapNotNull null
                text.substring(range.first, range.last + 1)
            }
            .joinToString("\n")
    }

    fun including(other: NovelSelection): NovelSelection = copy(
        start = minOf(start, other.start),
        end = maxOf(end, other.end),
    )
}

@Immutable
data class TextPoint(val blockIndex: Int, val offset: Int) : Comparable<TextPoint> {
    override fun compareTo(other: TextPoint): Int = compareValuesBy(this, other, { it.blockIndex }, { it.offset })
}

/** Knows where the texts on screen are, to find the sentence under a finger. */
@Stable
class NovelSelectionState {
    var selection by mutableStateOf<NovelSelection?>(null)
        private set

    /** Whether the finger that made the selection is still down. */
    var isDragging by mutableStateOf(false)
        private set

    var container: LayoutCoordinates? = null

    private val texts = mutableMapOf<Any, PlacedText>()
    private var anchor: NovelSelection? = null

    fun place(key: Any, text: PlacedText) {
        texts[key] = text
    }

    fun remove(key: Any) {
        texts.remove(key)
    }

    fun clear() {
        selection = null
        anchor = null
    }

    fun startAt(position: Offset): Boolean {
        val sentence = sentenceAt(position) ?: return false
        anchor = sentence
        selection = sentence
        isDragging = true
        return true
    }

    fun extendTo(position: Offset) {
        val from = anchor ?: return
        val sentence = sentenceAt(position)?.takeIf { it.chapterId == from.chapterId } ?: return
        selection = from.including(sentence)
    }

    fun stopDragging() {
        isDragging = false
    }

    private fun sentenceAt(position: Offset): NovelSelection? {
        val root = container?.takeIf { it.isAttached } ?: return null
        for (text in texts.values) {
            if (!text.coordinates.isAttached) continue
            val local = text.coordinates.localPositionOf(root, position)
            if (local.y < 0f || local.y > text.coordinates.size.height) continue
            // Another page of the pager can be laid out beside this one
            if (local.x < -EDGE_TOLERANCE || local.x > text.coordinates.size.width + EDGE_TOLERANCE) continue
            val layout = text.layout() ?: continue
            val offset = layout.getOffsetForPosition(local + Offset(0f, text.hiddenAbove))
            val sentence = NovelTextParser.sentences(layout.layoutInput.text.text)
                .let { sentences -> sentences.find { offset <= it.last + 1 } ?: sentences.lastOrNull() }
                ?: continue
            return NovelSelection(
                chapterId = text.chapterId,
                start = TextPoint(text.blockIndex, sentence.first),
                end = TextPoint(text.blockIndex, sentence.last + 1),
            )
        }
        return null
    }

    private companion object {
        /** The margins of the page belong to the line beside them. */
        const val EDGE_TOLERANCE = 150f
    }
}

/** A text on screen. [hiddenAbove] is how much of its layout an earlier page holds. */
class PlacedText(
    val chapterId: Long,
    val blockIndex: Int,
    val hiddenAbove: Float,
    val coordinates: LayoutCoordinates,
    val layout: () -> TextLayoutResult?,
)

@Composable
fun Modifier.selectableText(
    state: NovelSelectionState,
    key: Any,
    chapterId: Long,
    blockIndex: Int,
    hiddenAbove: Float = 0f,
    layout: () -> TextLayoutResult?,
): Modifier {
    DisposableEffect(state, key) {
        onDispose { state.remove(key) }
    }
    return onGloballyPositioned { state.place(key, PlacedText(chapterId, blockIndex, hiddenAbove, it, layout)) }
}

/** Selects the sentence under a long press, and more as the finger moves on. */
@Composable
fun Modifier.selectsSentences(state: NovelSelectionState, onSelected: () -> Unit): Modifier {
    val currentOnSelected = remember(onSelected) { onSelected }
    return onGloballyPositioned { state.container = it }
        .pointerInput(state) {
            detectDragGesturesAfterLongPress(
                onDragStart = { if (state.startAt(it)) currentOnSelected() },
                onDrag = { change, _ ->
                    change.consume()
                    state.extendTo(change.position)
                },
                onDragEnd = state::stopDragging,
                onDragCancel = state::stopDragging,
            )
        }
}

fun Modifier.highlight(range: IntRange?, color: Color, layout: () -> TextLayoutResult?): Modifier {
    return if (range == null) this else drawBehind { drawHighlight(range, color, layout()) }
}

fun DrawScope.drawHighlight(range: IntRange?, color: Color, layout: TextLayoutResult?) {
    if (range == null || layout == null) return
    val length = layout.layoutInput.text.length
    val end = (range.last + 1).coerceAtMost(length)
    if (range.first >= end) return
    // The path of the layout itself stretches to the edge of the page and leaves a hole after the last word
    for (line in layout.getLineForOffset(range.first)..layout.getLineForOffset(end - 1)) {
        val lineStart = maxOf(range.first, layout.getLineStart(line))
        val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
        val letters = (lineStart until lineEnd).map(layout::getBoundingBox)
        if (letters.isEmpty()) continue

        val left = letters.minOf { it.left } - HighlightPadding.toPx()
        val right = letters.maxOf { it.right } + HighlightPadding.toPx()
        val top = layout.getLineTop(line) + HighlightPadding.toPx()
        val bottom = layout.getLineBottom(line) - HighlightPadding.toPx()
        drawRoundRect(
            color = color.copy(alpha = HIGHLIGHT_ALPHA),
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = CornerRadius(HighlightCorner.toPx()),
        )
    }
}

private val HighlightPadding = 3.dp
private val HighlightCorner = 6.dp

private const val HIGHLIGHT_ALPHA = 0.32f
