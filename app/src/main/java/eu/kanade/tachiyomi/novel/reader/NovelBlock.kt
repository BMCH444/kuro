package eu.kanade.tachiyomi.novel.reader

import androidx.compose.ui.text.AnnotatedString

/** One piece of a chapter, from top to bottom. */
sealed interface NovelBlock {
    data class Text(val text: AnnotatedString, val style: TextStyle = TextStyle.PARAGRAPH) : NovelBlock

    /** [number] counts the images of the chapter from 1, which is how a downloaded one is found. */
    data class Image(val url: String, val number: Int) : NovelBlock

    data object SceneBreak : NovelBlock

    enum class TextStyle { PARAGRAPH, HEADING, QUOTE }
}
