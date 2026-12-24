package eu.kanade.presentation.kuro

import eu.kanade.domain.kuro.KuroCrossSourceGenreMatcher
import io.kotest.matchers.collections.shouldBeUnique
import org.junit.jupiter.api.Test

class KuroGenreLookTest {

    @Test
    fun `every genre has a look of its own`() {
        KuroCrossSourceGenreMatcher.CANONICAL_GENRES.map { kuroGenreLook(it.id).icon.name }.shouldBeUnique()
    }
}
