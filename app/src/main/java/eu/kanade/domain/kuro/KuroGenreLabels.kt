package eu.kanade.domain.kuro

import java.text.Normalizer

/** Lowercase words with the accents, Arabic diacritics and punctuation taken out. */
internal fun normalizeGenreLabel(raw: String): String {
    val text = StringBuilder(raw.length)
    for (char in Normalizer.normalize(raw, Normalizer.Form.NFD)) {
        when {
            char in LATIN_ACCENTS || char in ARABIC_DIACRITICS || char in OTHER_ARABIC_MARKS -> Unit
            char == 'ة' -> text.append('ه')
            char == 'ى' -> text.append('ي')
            char.isLetterOrDigit() || char.isCombiningMark() -> text.append(char.lowercaseChar())
            text.isNotEmpty() && text.last() != ' ' -> text.append(' ')
        }
    }
    return text.trimEnd().toString()
}

/** The same for every spelling of a genre: "Martial-Arts", "martialart" and "Martial Arts (120)". */
internal fun String.genreKey(): String {
    val words = normalizeGenreLabel(this).split(' ')
    val name = words.dropLastWhile { word -> word.all(Char::isDigit) }.ifEmpty { words }
    val key = name.joinToString("") { if (it.length > SHORT_WORD) it.removePrefix(ARABIC_ARTICLE) else it }
    return if (key.length > SHORT_WORD) key.removeSuffix("s") else key
}

/** What a label like "Action & Adventure" is made of. */
internal fun String.genreParts(): List<String> = split(LABEL_SEPARATORS).filter { it.isNotBlank() }

private fun Char.isCombiningMark() =
    category == CharCategory.NON_SPACING_MARK || category == CharCategory.COMBINING_SPACING_MARK

private val LATIN_ACCENTS = '\u0300'..'\u036F'
private val ARABIC_DIACRITICS = '\u064B'..'\u065F'
private const val OTHER_ARABIC_MARKS = "\u0670\u0640"
private const val ARABIC_ARTICLE = "ال"
private const val SHORT_WORD = 4

// The Arabic "and" is written joined to the word after it
private val LABEL_SEPARATORS =
    Regex("""[/&,|+;•·()\[\]]|\s(?:and|et|und|y|e)\s|\sو(?=\p{L})""", RegexOption.IGNORE_CASE)
