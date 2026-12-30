package eu.kanade.presentation.reader.novel

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SoftBlurTest {
    private fun gray(level: Int) = (0xFF shl 24) or (level shl 16) or (level shl 8) or level

    @Test
    fun `a pixel is averaged with its neighbours and the edges repeat`() {
        val row = intArrayOf(gray(0), gray(90), gray(0), gray(0))

        averageRows(row, width = 4, height = 1, radius = 1) shouldBe
            intArrayOf(gray(30), gray(30), gray(30), gray(0))
    }

    @Test
    fun `rows become columns`() {
        val pixels = intArrayOf(gray(1), gray(2), gray(3), gray(4), gray(5), gray(6))

        averageRows(pixels, width = 3, height = 2, radius = 0) shouldBe
            intArrayOf(gray(1), gray(4), gray(2), gray(5), gray(3), gray(6))
    }
}
