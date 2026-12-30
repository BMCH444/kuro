package eu.kanade.tachiyomi.novel.reader

/** A chapter's name in the two parts most sites write it in: "Chapter 7" and "A night without a moon". */
data class NovelChapterTitle(val number: String?, val name: String) {

    companion object {
        private val numberFirst = Regex("""^(\D{0,16}\d+(?:[.,]\d+)?)\s*[:：\-–—|]\s*(\S.*)$""")

        fun of(chapterName: String): NovelChapterTitle {
            val (number, name) = numberFirst.find(chapterName.trim())?.destructured
                ?: return NovelChapterTitle(number = null, name = chapterName.trim())
            return NovelChapterTitle(number, name)
        }
    }
}
