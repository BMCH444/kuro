package eu.kanade.tachiyomi.novel.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.text.BreakIterator

/** Turns the HTML of a chapter into blocks the reader can lay out. */
object NovelTextParser {

    fun parse(
        html: String,
        baseUrl: String,
        chapterName: String = "",
        replacements: List<NovelReplacement> = emptyList(),
    ): List<NovelBlock> {
        val body = Jsoup.parseBodyFragment(html, baseUrl).body()
        val hasBlocks = body.select(BLOCK_QUERY).isNotEmpty()
        val collector = Collector(keepsLineBreaks = !hasBlocks, replacements)
        collector.visitChildren(body)
        collector.endBlock()

        val blocks = collector.blocks.flatMap(::splitWallOfText)
        val title = NovelChapterTitle.of(chapterName)
        val titles = listOfNotNull(chapterName, title.number, title.name)
            .mapNotNullTo(HashSet()) { name -> name.simplified().takeIf { it.isNotEmpty() } }
        val titleLines = blocks.take(MAX_TITLE_LINES).takeWhile { block ->
            block is NovelBlock.Text && block.text.text.simplified() in titles
        }
        return blocks.drop(titleLines.size)
    }

    /** The images of a chapter, numbered as [NovelBlock.Image] numbers them. */
    fun imageUrls(html: String, baseUrl: String): List<String> {
        return parse(html, baseUrl).filterIsInstance<NovelBlock.Image>().map { it.url }
    }

    /** Where the sentences of [text] start and end, without the space after them. */
    fun sentences(text: String): List<IntRange> {
        val iterator = BreakIterator.getSentenceInstance()
        iterator.setText(text)
        val ends = generateSequence { iterator.next().takeIf { it != BreakIterator.DONE } }.toSet() +
            arabicQuestionEnd.findAll(text).map { it.range.last + 1 }
        val ranges = mutableListOf<IntRange>()
        var start = 0
        ends.sorted().forEach { end ->
            val length = text.substring(start, end).trimEnd().length
            if (length > 0) ranges += start until start + length
            start = end
        }
        return ranges
    }

    /** Some sites send a whole chapter as one paragraph, which nobody can read or keep their place in. */
    private fun splitWallOfText(block: NovelBlock): List<NovelBlock> {
        if (block !is NovelBlock.Text || block.text.length < WALL_OF_TEXT) return listOf(block)

        val parts = mutableListOf<NovelBlock>()
        var partStart = 0
        sentences(block.text.text).forEach { sentence ->
            val partEnd = sentence.last + 1
            if (partEnd - partStart >= SPLIT_LENGTH) {
                parts += block.copy(text = block.text.subSequence(partStart, partEnd).trimmed())
                partStart = partEnd
            }
        }
        val rest = block.text.subSequence(partStart, block.text.length).trimmed()
        return if (rest.isEmpty()) parts else parts + block.copy(text = rest)
    }

    private fun AnnotatedString.trimmed(): AnnotatedString {
        val start = text.indexOfFirst { !it.isWhitespace() }
        return if (start < 0) AnnotatedString("") else subSequence(start, text.trimEnd().length)
    }

    private fun String.simplified(): String = filter { it.isLetterOrDigit() }.lowercase()

    private class Collector(
        private val keepsLineBreaks: Boolean,
        private val replacements: List<NovelReplacement>,
    ) {
        val blocks = mutableListOf<NovelBlock>()

        private var builder = AnnotatedString.Builder()
        private var isAtWordStart = true
        private var style = NovelBlock.TextStyle.PARAGRAPH
        private var imageCount = 0

        fun visitChildren(parent: Element) = parent.childNodes().forEach(::visit)

        private fun visit(node: Node) {
            when (node) {
                is TextNode -> addText(node.wholeText.withReplacements())
                is Element -> visitElement(node)
            }
        }

        private fun String.withReplacements(): String = replacements.fold(this) { text, (original, replacement) ->
            if (original.isEmpty()) text else text.replace(original, replacement, ignoreCase = true)
        }

        private fun visitElement(element: Element) {
            val tag = element.normalName()
            when {
                tag in SKIPPED_TAGS || element.isHidden() -> Unit
                tag == "br" -> endBlock()
                tag == "hr" -> addSceneBreak()
                tag == "img" -> addImage(element)
                // Some sites wrap a whole chapter in a heading to make its text bigger
                tag in HEADING_TAGS && element.text().length <= MAX_HEADING_LENGTH ->
                    visitBlock(element, NovelBlock.TextStyle.HEADING)
                tag == "blockquote" -> visitBlock(element, NovelBlock.TextStyle.QUOTE)
                element.isBlock -> visitBlock(element, style)
                else -> visitInline(element, SPAN_STYLES[tag])
            }
        }

        private fun visitBlock(element: Element, blockStyle: NovelBlock.TextStyle) {
            endBlock()
            val outerStyle = style
            style = blockStyle
            visitChildren(element)
            endBlock()
            style = outerStyle
        }

        private fun visitInline(element: Element, spanStyle: SpanStyle?) {
            if (spanStyle == null) return visitChildren(element)

            builder.pushStyle(spanStyle)
            // A line break inside ends the block and with it the style, which then has to start again after it
            openStyles += spanStyle
            visitChildren(element)
            openStyles.removeAt(openStyles.lastIndex)
            builder.pop()
        }

        private val openStyles = mutableListOf<SpanStyle>()

        private fun addText(text: String) {
            text.forEach { char ->
                when {
                    char == '\n' && keepsLineBreaks -> endBlock()
                    char.isWhitespace() || char == NO_BREAK_SPACE -> {
                        if (!isAtWordStart) builder.append(' ')
                        isAtWordStart = true
                    }
                    char !in INVISIBLE_CHARS -> {
                        builder.append(char)
                        isAtWordStart = false
                    }
                }
            }
        }

        fun endBlock() {
            repeat(openStyles.size) { builder.pop() }
            val text = builder.toAnnotatedString().trimmed()
            builder = AnnotatedString.Builder()
            openStyles.forEach(builder::pushStyle)
            isAtWordStart = true
            when {
                text.isEmpty() -> Unit
                text.text.isSceneBreak() -> addSceneBreak()
                else -> blocks += NovelBlock.Text(text, style)
            }
        }

        private fun addSceneBreak() {
            endBlock()
            if (blocks.isNotEmpty() && blocks.last() != NovelBlock.SceneBreak) blocks += NovelBlock.SceneBreak
        }

        private fun addImage(element: Element) {
            val url = LAZY_SOURCES.firstNotNullOfOrNull { name -> element.absUrl(name).takeIf { it.isNotEmpty() } }
                ?: element.attr("src").takeIf { it.startsWith("data:image") }
                ?: return
            endBlock()
            imageCount++
            blocks += NovelBlock.Image(url, imageCount)
        }

        private fun Element.isHidden(): Boolean {
            return hasAttr("hidden") || attr("style").replace(" ", "").contains("display:none", ignoreCase = true)
        }

        /** Lines such as `* * *` or `———`. */
        private fun String.isSceneBreak(): Boolean {
            val symbols = filterNot { it.isWhitespace() }
            return symbols.length in 3..MAX_SCENE_BREAK_LENGTH &&
                symbols.none { it.isLetterOrDigit() || it in SPOKEN_SYMBOLS }
        }
    }

    private const val WALL_OF_TEXT = 1500
    private const val SPLIT_LENGTH = 350
    private const val MAX_TITLE_LINES = 3
    private const val MAX_HEADING_LENGTH = 150
    private const val MAX_SCENE_BREAK_LENGTH = 40
    private const val NO_BREAK_SPACE = '\u00A0'

    /** Characters a silent or shocked line is made of, such as "..." or "?!!". */
    private const val SPOKEN_SYMBOLS = ".…?!؟\"“”«»'،,"
    private const val INVISIBLE_CHARS = "\u200B\u2060\uFEFF\u00AD"

    // Not every version of the break iterator knows that this mark ends a sentence
    private val arabicQuestionEnd = Regex("""؟[؟!.»”")]*\s+""")

    private const val BLOCK_QUERY = "p, br, div, h1, h2, h3, h4, h5, h6, li, blockquote, table"

    // The image's own address is often a placeholder until the page's script replaces it
    private val LAZY_SOURCES = listOf("data-src", "data-lazy-src", "data-original", "src")
    private val SKIPPED_TAGS = setOf("script", "style", "noscript", "template", "iframe", "svg", "button", "rt", "rp")
    private val HEADING_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val SPAN_STYLES = mapOf(
        "b" to SpanStyle(fontWeight = FontWeight.Bold),
        "strong" to SpanStyle(fontWeight = FontWeight.Bold),
        "i" to SpanStyle(fontStyle = FontStyle.Italic),
        "em" to SpanStyle(fontStyle = FontStyle.Italic),
        "u" to SpanStyle(textDecoration = TextDecoration.Underline),
        "s" to SpanStyle(textDecoration = TextDecoration.LineThrough),
        "del" to SpanStyle(textDecoration = TextDecoration.LineThrough),
    )
}
