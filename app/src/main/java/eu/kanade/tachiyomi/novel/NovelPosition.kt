package eu.kanade.tachiyomi.novel

/**
 * A place in a chapter's text: the [fraction] of the block at [blockIndex] that is above it, and how far into the
 * chapter that is. It is stored in the chapter's last read page, an int, so that history, backups and sync carry it
 * without knowing about novels.
 */
data class NovelPosition(val percent: Int, val blockIndex: Int, val fraction: Float) {

    fun pack(): Int {
        val packedFraction = (fraction.coerceIn(0f, 1f) * MAX_FRACTION).toInt()
        return (percent.coerceIn(0, 100) shl PERCENT_SHIFT) or
            (blockIndex.coerceIn(0, MAX_BLOCK) shl BLOCK_SHIFT) or
            packedFraction
    }

    companion object {
        private const val PERCENT_SHIFT = 24
        private const val BLOCK_SHIFT = 10
        private const val MAX_BLOCK = (1 shl (PERCENT_SHIFT - BLOCK_SHIFT)) - 1
        private const val MAX_FRACTION = (1 shl BLOCK_SHIFT) - 1

        fun unpack(packed: Int) = NovelPosition(
            percent = percentOf(packed),
            blockIndex = (packed shr BLOCK_SHIFT) and MAX_BLOCK,
            fraction = (packed and MAX_FRACTION).toFloat() / MAX_FRACTION,
        )

        fun percentOf(packed: Int): Int = packed shr PERCENT_SHIFT
    }
}
