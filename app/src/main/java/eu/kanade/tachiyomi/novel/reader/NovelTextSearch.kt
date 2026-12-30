package eu.kanade.tachiyomi.novel.reader

/**
 * Where [query] is in [text]. Arabic is matched however it is spelled: with or without vowel marks, and whichever
 * alef, yeh or heh it is written with.
 */
fun findInNovel(text: String, query: String): List<IntRange> {
    val needle = query.trim().mapNotNull(::plainLetter).joinToString("")
    if (needle.isEmpty()) return emptyList()

    val plainText = StringBuilder(text.length)
    val positions = ArrayList<Int>(text.length)
    text.forEachIndexed { index, char ->
        val letter = plainLetter(char) ?: return@forEachIndexed
        plainText.append(letter)
        positions += index
    }
    return generateSequence(plainText.indexOf(needle)) { plainText.indexOf(needle, it + needle.length) }
        .takeWhile { it >= 0 }
        .map { positions[it]..positions[it + needle.length - 1] }
        .toList()
}

private fun plainLetter(char: Char): Char? = when (char) {
    in '\u064B'..'\u0652', '\u0670', '\u0640' -> null
    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
    'ى' -> 'ي'
    'ة' -> 'ه'
    else -> char.lowercaseChar()
}
