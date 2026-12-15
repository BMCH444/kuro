package eu.kanade.tachiyomi.ui.reader

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class KuroBlankPageDetectorTest {

    @Test
    fun `pure white black and near uniform gray return true`() {
        KuroBlankPageDetector.isUniformPixels(IntArray(100) { 255 }) shouldBe true
        KuroBlankPageDetector.isUniformPixels(IntArray(100) { 0 }) shouldBe true
        val nearGray = IntArray(100) { idx -> 240 + (idx % 4) }
        KuroBlankPageDetector.isUniformPixels(nearGray) shouldBe true
    }

    @Test
    fun `comic panel contrast and empty input return false`() {
        KuroBlankPageDetector.isUniformPixels(IntArray(0)) shouldBe false
        val comicPixels = IntArray(100) { idx -> if (idx % 5 == 0) 20 else 250 }
        KuroBlankPageDetector.isUniformPixels(comicPixels) shouldBe false
    }
}
