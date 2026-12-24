package eu.kanade.presentation.kuro

import eu.kanade.domain.kuro.KURO_GENRES
import io.kotest.matchers.collections.shouldBeUnique
import org.junit.jupiter.api.Test

class KuroGenreLookTest {

    @Test
    fun `every genre has a look of its own`() {
        KURO_GENRES.map { kuroGenreLook(it.id).icon.name }.shouldBeUnique()
    }
}
