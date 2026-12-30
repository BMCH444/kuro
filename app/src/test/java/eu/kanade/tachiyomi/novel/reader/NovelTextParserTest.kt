package eu.kanade.tachiyomi.novel.reader

import androidx.compose.ui.text.AnnotatedString
import eu.kanade.tachiyomi.novel.NovelPosition
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelTextParserTest {

    private fun parse(html: String, chapterName: String = "") =
        NovelTextParser.parse(html, "https://example.org/novel/", chapterName)

    private fun texts(html: String, chapterName: String = "") =
        parse(html, chapterName).filterIsInstance<NovelBlock.Text>().map { it.text.text }

    @Test
    fun `paragraphs, line breaks and nested blocks each start a block`() {
        texts("<div><p>One\n two</p><p>&nbsp;</p>Three<br><br>Four<div>Five</div>Six</div>") shouldBe
            listOf("One two", "Three", "Four", "Five", "Six")
    }

    @Test
    fun `plain text keeps its lines`() {
        texts("First line\nSecond line\n\nThird") shouldBe listOf("First line", "Second line", "Third")
    }

    @Test
    fun `styles last across a line break inside them`() {
        val blocks = parse("<p>a <b>bold<br>still</b> plain</p>").filterIsInstance<NovelBlock.Text>()

        blocks.map { it.text.text } shouldBe listOf("a bold", "still plain")
        blocks[0].text.spanStyles.single().let { it.start to it.end } shouldBe (2 to 6)
        blocks[1].text.spanStyles.single().let { it.start to it.end } shouldBe (0 to 5)
    }

    @Test
    fun `hidden text and scripts are left out`() {
        texts("<p>Seen</p><p style='display: none'>stolen from</p><script>x()</script>") shouldBe listOf("Seen")
    }

    @Test
    fun `a line of symbols is a scene break but silence is not`() {
        parse("<p>a</p><p>* * *</p><hr><p>...</p><p>؟!!</p>") shouldBe listOf(
            NovelBlock.Text(AnnotatedString("a")),
            NovelBlock.SceneBreak,
            NovelBlock.Text(AnnotatedString("...")),
            NovelBlock.Text(AnnotatedString("؟!!")),
        )
    }

    @Test
    fun `images are numbered and use their real address`() {
        parse("<img src='a.png'><p>x</p><img src='blank.gif' data-src='/b.png'>")
            .filterIsInstance<NovelBlock.Image>() shouldBe listOf(
            NovelBlock.Image("https://example.org/novel/a.png", 1),
            NovelBlock.Image("https://example.org/b.png", 2),
        )
    }

    @Test
    fun `a first line that repeats the chapter's name is dropped`() {
        texts("<h3>الفصل 12: البداية</h3><p>نص</p>", chapterName = "الفصل 12 - البداية") shouldBe listOf("نص")
        texts("<p>نص</p>", chapterName = "") shouldBe listOf("نص")
    }

    @Test
    fun `a wall of text is split between sentences without losing any`() {
        val sentence = "كان الليل طويلا جدا في تلك المدينة البعيدة. "
        val parts = texts("<p>${sentence.repeat(60)}</p>")

        (parts.size > 3) shouldBe true
        parts.all { it.endsWith(".") } shouldBe true
        parts.joinToString(" ") shouldBe sentence.repeat(60).trim()
    }

    @Test
    fun `only a short heading is a heading`() {
        val sentence = "كان الليل طويلا جدا في تلك المدينة البعيدة. "
        val html = "<h3>الفصل الأول</h3><h3><p>${sentence.repeat(4)}</p><p>نعم.</p></h3>"

        NovelTextParser.parse(html, "").map { (it as NovelBlock.Text).style } shouldBe listOf(
            NovelBlock.TextStyle.HEADING,
            NovelBlock.TextStyle.PARAGRAPH,
            NovelBlock.TextStyle.PARAGRAPH,
        )
    }

    @Test
    fun `sentences don't include the space between them`() {
        val text = "هل تسمعني؟ نعم. تعال!"
        NovelTextParser.sentences(text).map { text.substring(it) } shouldBe listOf("هل تسمعني؟", "نعم.", "تعال!")
        NovelTextParser.sentences("") shouldHaveSize 0
    }

    @Test
    fun `a position survives being stored`() {
        val position = NovelPosition.unpack(NovelPosition(percent = 100, blockIndex = 5000, fraction = 0.5f).pack())

        position.percent shouldBe 100
        position.blockIndex shouldBe 5000
        (position.fraction in 0.49f..0.51f) shouldBe true
        NovelPosition.unpack(0) shouldBe NovelPosition(0, 0, 0f)
        (NovelPosition(100, 1 shl 20, 1f).pack() > 0) shouldBe true
    }

    @Test
    fun `the chapter's name is not repeated, whole or in lines`() {
        texts("<p>الفصل 7: ليلة</p><p>نص</p>", "الفصل 7: ليلة") shouldBe listOf("نص")
        texts("<h2>الفصل 7</h2><p>ليلة</p><p>نص</p>", "الفصل 7: ليلة") shouldBe listOf("نص")
        texts("<p>ليلة طويلة</p>", "الفصل 7: ليلة") shouldBe listOf("ليلة طويلة")
    }
}
