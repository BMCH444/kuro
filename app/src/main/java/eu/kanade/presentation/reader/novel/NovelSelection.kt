package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.novel.reader.NovelBlock
import eu.kanade.tachiyomi.novel.reader.NovelTextParser
import tachiyomi.presentation.core.components.Moon
import kotlin.math.roundToInt

/** A run of text, which can cross paragraphs. [end] is exclusive. */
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

    /** The end of what comes before the selection, up to a few lines. */
    fun textBefore(blocks: List<NovelBlock>): String {
        val sameParagraph = blocks.textOf(start.blockIndex).take(start.offset)
        val text = blocks.textOf(start.blockIndex - 1) + "\n" + sameParagraph
        return if (text.length <=
            CONTEXT_LENGTH
        ) {
            text.trimStart()
        } else {
            text.takeLast(CONTEXT_LENGTH).substringAfter(' ')
        }
    }

    fun textAfter(blocks: List<NovelBlock>): String {
        val text = blocks.textOf(end.blockIndex).drop(end.offset) + "\n" + blocks.textOf(end.blockIndex + 1)
        return if (text.length <= CONTEXT_LENGTH) text.trimEnd() else text.take(CONTEXT_LENGTH).substringBeforeLast(' ')
    }

    private fun List<NovelBlock>.textOf(blockIndex: Int): String =
        (getOrNull(blockIndex) as? NovelBlock.Text)?.text?.text.orEmpty()

    fun including(other: NovelSelection): NovelSelection = copy(
        start = minOf(start, other.start),
        end = maxOf(end, other.end),
    )

    private companion object {
        const val CONTEXT_LENGTH = 180
    }
}

@Immutable
data class TextPoint(val blockIndex: Int, val offset: Int) : Comparable<TextPoint> {
    override fun compareTo(other: TextPoint): Int = compareValuesBy(this, other, { it.blockIndex }, { it.offset })
}

/** Knows where the texts on screen are, to find the words under a finger and the ends of what is selected. */
@Stable
class NovelSelectionState {
    var selection by mutableStateOf<NovelSelection?>(null)
        private set

    /** Whether the finger that made the selection is still down. */
    var isDragging by mutableStateOf(false)
        private set

    /** Where the finger that changes the selection is, over [container]. */
    var finger by mutableStateOf<Offset?>(null)
        private set

    var container: LayoutCoordinates? = null

    private val texts = mutableMapOf<Any, PlacedText>()

    /** What stays selected wherever the finger goes. */
    private var anchor: NovelSelection? = null

    /** Changes as the texts move, for what stands at the ends of the selection to move with them. */
    private var placements by mutableIntStateOf(0)

    fun place(key: Any, text: PlacedText) {
        texts[key] = text
        if (selection != null) placements++
    }

    fun remove(key: Any) {
        texts.remove(key)
    }

    fun clear() {
        selection = null
        anchor = null
    }

    /** Selects the sentence at [position]. */
    fun startAt(position: Offset): Boolean {
        val sentence = rangeAt(position) { layout, offset ->
            val sentences = NovelTextParser.sentences(layout.layoutInput.text.text)
            sentences.find { offset <= it.last + 1 } ?: sentences.lastOrNull()
        } ?: return false
        anchor = sentence
        selection = sentence
        finger = position
        isDragging = true
        return true
    }

    /** Takes hold of one end of the selection. */
    fun grab(isEnd: Boolean) {
        val current = selection ?: return
        val fixed = if (isEnd) current.start else current.end
        anchor = current.copy(start = fixed, end = fixed)
        isDragging = true
    }

    /** Brings the selection to the word at [position]. */
    fun moveTo(position: Offset) {
        finger = position
        followFinger()
    }

    /** To be called when the page moved under a finger that stays where it is. */
    fun followFinger() {
        val from = anchor ?: return
        val word = rangeAt(finger ?: return) { layout, offset ->
            val word = layout.getWordBoundary(offset)
            if (word.collapsed) null else word.start until word.end
        } ?: return
        if (word.chapterId == from.chapterId) selection = from.including(word)
    }

    fun stopDragging() {
        isDragging = false
        finger = null
    }

    /** From -1 to 1, how strongly a finger within [edge] of the top or the bottom asks for what is beyond. */
    fun pull(edge: Float): Float {
        val y = finger?.y ?: return 0f
        val height = container?.size?.height ?: return 0f
        return when {
            y < edge -> y / edge - 1f
            y > height - edge -> 1f - (height - y) / edge
            else -> 0f
        }.coerceIn(-1f, 1f)
    }

    /** The line beside one end of the selection, as a rectangle without width. Null while it isn't on screen. */
    fun endLine(isEnd: Boolean): Rect? {
        val current = selection ?: return null
        val root = container?.takeIf { placements >= 0 && it.isAttached } ?: return null
        val point = if (isEnd) current.end else current.start
        return texts.values.firstNotNullOfOrNull { text ->
            if (text.chapterId != current.chapterId ||
                text.blockIndex != point.blockIndex
            ) {
                return@firstNotNullOfOrNull null
            }
            val layout = text.layout()?.takeIf { text.coordinates.isAttached } ?: return@firstNotNullOfOrNull null
            val letter = (if (isEnd) point.offset - 1 else point.offset)
                .coerceIn(0, (layout.layoutInput.text.length - 1).coerceAtLeast(0))
            val line = layout.getLineForOffset(letter)
            val top = layout.getLineTop(line) - text.hiddenAbove
            val bottom = layout.getLineBottom(line) - text.hiddenAbove
            if (bottom <= 0f || top >= text.coordinates.size.height) return@firstNotNullOfOrNull null
            val box = layout.getBoundingBox(letter)
            val isRightToLeft = layout.getBidiRunDirection(letter) == ResolvedTextDirection.Rtl
            val x = if (isEnd == isRightToLeft) box.left else box.right
            val corner = root.localPositionOf(text.coordinates, Offset(x, top))
            Rect(corner, Size(width = 0f, height = bottom - top))
        }
    }

    private fun rangeAt(position: Offset, find: (TextLayoutResult, Int) -> IntRange?): NovelSelection? {
        val root = container?.takeIf { it.isAttached } ?: return null
        for (text in texts.values) {
            if (!text.coordinates.isAttached) continue
            val local = text.coordinates.localPositionOf(root, position)
            if (local.y < 0f || local.y > text.coordinates.size.height) continue
            // Another page of the pager can be laid out beside this one
            if (local.x < -EDGE_TOLERANCE || local.x > text.coordinates.size.width + EDGE_TOLERANCE) continue
            val layout = text.layout() ?: continue
            val range = find(layout, layout.getOffsetForPosition(local + Offset(0f, text.hiddenAbove))) ?: continue
            return NovelSelection(
                chapterId = text.chapterId,
                start = TextPoint(text.blockIndex, range.first),
                end = TextPoint(text.blockIndex, range.last + 1),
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

/** Selects the sentence under a long press, and word after word as the finger moves on. */
@Composable
fun Modifier.selectsText(state: NovelSelectionState, onSelected: () -> Unit): Modifier {
    val currentOnSelected = remember(onSelected) { onSelected }
    return onGloballyPositioned { state.container = it }
        .pointerInput(state) {
            detectDragGesturesAfterLongPress(
                onDragStart = { if (state.startAt(it)) currentOnSelected() },
                onDrag = { change, _ ->
                    change.consume()
                    state.moveTo(change.position)
                },
                onDragEnd = state::stopDragging,
                onDragCancel = state::stopDragging,
            )
        }
}

/** A part of a text to stand out in [color]. */
class NovelMark(val range: IntRange, val color: Color)

/** [others] is laid over all but the selected part, when something is selected. */
class NovelMarks(val marks: List<NovelMark>, val selected: IntRange?, val others: Color?) {
    companion object {
        val None = NovelMarks(marks = emptyList(), selected = null, others = null)
    }
}

fun Modifier.marked(marks: NovelMarks, layout: () -> TextLayoutResult?): Modifier {
    if (marks === NovelMarks.None) return this
    return drawWithContent { drawMarked(marks, layout()) { drawContent() } }
}

fun DrawScope.drawMarked(marks: NovelMarks, layout: TextLayoutResult?, drawText: () -> Unit) {
    marks.marks.forEach { mark ->
        linesOf(mark.range, layout).forEach { line ->
            drawRoundRect(mark.color, line.topLeft, line.size, CornerRadius(HighlightCorner.toPx()))
        }
    }
    drawText()
    if (marks.others == null) return
    val selectedLines = Path().apply { linesOf(marks.selected, layout).forEach(::addRect) }
    clipPath(selectedLines, ClipOp.Difference) { drawRect(marks.others) }
}

private fun DrawScope.linesOf(range: IntRange?, layout: TextLayoutResult?): List<Rect> {
    if (range == null || layout == null) return emptyList()
    val end = (range.last + 1).coerceAtMost(layout.layoutInput.text.length)
    if (range.first >= end) return emptyList()
    val padding = HighlightPadding.toPx()
    // The path of the layout itself stretches to the edge of the page and leaves a hole after the last word
    return (layout.getLineForOffset(range.first)..layout.getLineForOffset(end - 1)).mapNotNull { line ->
        val lineStart = maxOf(range.first, layout.getLineStart(line))
        val lineEnd = minOf(end, layout.getLineEnd(line, visibleEnd = true))
        val letters = (lineStart until lineEnd).map(layout::getBoundingBox)
        if (letters.isEmpty()) return@mapNotNull null
        Rect(
            left = letters.minOf { it.left } - padding,
            top = layout.getLineTop(line) + padding,
            right = letters.maxOf { it.right } + padding,
            bottom = layout.getLineBottom(line) - padding,
        )
    }
}

/** The moons at the ends of the selection, to pull them word by word. Lies over the whole of the page. */
@Composable
fun NovelSelectionHandles(state: NovelSelectionState, modifier: Modifier = Modifier) {
    if (state.selection == null) return
    val color = MaterialTheme.colorScheme.primary
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            listOfNotNull(state.endLine(isEnd = false), state.endLine(isEnd = true)).forEach { line ->
                drawLine(color, line.topLeft, line.bottomLeft, strokeWidth = 2.dp.toPx())
            }
        }
        SelectionHandle(state, isEnd = false, Modifier.align(AbsoluteAlignment.TopLeft))
        SelectionHandle(state, isEnd = true, Modifier.align(AbsoluteAlignment.TopLeft))
    }
}

@Composable
private fun SelectionHandle(state: NovelSelectionState, isEnd: Boolean, modifier: Modifier) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .absoluteOffset {
                // Stays composed out of sight, or the page scrolling it away would let go of it
                val line = state.endLine(isEnd) ?: return@absoluteOffset IntOffset(OUT_OF_SIGHT, OUT_OF_SIGHT)
                val y = if (isEnd) line.bottom else line.top - HandleSize.toPx()
                IntOffset((line.left - HandleSize.toPx() / 2).roundToInt(), y.roundToInt())
            }
            .size(HandleSize)
            .pointerInput(state, isEnd) {
                var position = Offset.Zero
                detectDragGestures(
                    onDragStart = {
                        state.endLine(isEnd)?.let {
                            position = it.center
                            state.grab(isEnd)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        position += amount
                        state.moveTo(position)
                    },
                    onDragEnd = state::stopDragging,
                    onDragCancel = state::stopDragging,
                )
            },
        contentAlignment = if (isEnd) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        Moon(phase = { 1f }, modifier = Modifier.size(HandleMoonSize))
    }
}

/** Puts what it is on under the selection, or above it when there is no room, or else where it always is. */
fun Modifier.besideSelection(state: NovelSelectionState, padding: PaddingValues): Modifier {
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val gap = HandleSize.toPx() * 0.75f
            val highest = padding.calculateTopPadding().toPx()
            val lowest = constraints.maxHeight - padding.calculateBottomPadding().toPx() - placeable.height
            val below = state.endLine(isEnd = true)?.let { it.bottom + gap }
            val above = state.endLine(isEnd = false)?.let { it.top - gap - placeable.height }
            val y = below?.takeIf { it <= lowest } ?: above?.takeIf { it >= highest } ?: lowest
            placeable.place((constraints.maxWidth - placeable.width) / 2, y.roundToInt())
        }
    }
}

private val HighlightPadding = 3.dp
private val HighlightCorner = 6.dp
private val HandleSize = 44.dp
private val HandleMoonSize = 20.dp

private const val OUT_OF_SIGHT = -10_000
