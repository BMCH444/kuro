package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException

class KuroSourceFeedTest {

    private val pages = mutableMapOf(
        1L to listOf(listOf("Solo Leveling", "Omniscient Reader"), listOf("Nano Machine")),
        2L to listOf(listOf("Omniscient Reader", "Fast Break")),
    )

    private val failing = mutableSetOf<Long>()

    private val feed = KuroSourceFeed<String>(sourceIds = listOf(1, 2), titleOf = { it }) { sourceId, page ->
        if (sourceId in failing) throw IOException("down")
        val sourcePages = pages.getValue(sourceId)
        KuroSourceFeed.Page(sourcePages[page - 1], hasNext = page < sourcePages.size)
    }

    @Test
    fun `titles of the sources take turns and show once`() = runTest {
        val snapshot = feed.loadMore().last()

        snapshot.items shouldBe listOf("Solo Leveling", "Omniscient Reader", "Fast Break")
        snapshot.hasNext shouldBe true
    }

    @Test
    fun `the next page only asks sources that have more`() = runTest {
        feed.loadMore().last()
        val snapshot = feed.loadMore().last()

        snapshot.items shouldBe listOf("Solo Leveling", "Omniscient Reader", "Fast Break", "Nano Machine")
        snapshot.hasNext shouldBe false
    }

    @Test
    fun `a source that fails leaves the others and is asked again`() = runTest {
        failing += 2L
        val withoutSecond = feed.loadMore().last()

        withoutSecond.items shouldBe listOf("Solo Leveling", "Omniscient Reader")
        withoutSecond.errors[2L].shouldBeInstanceOf<IOException>()
        withoutSecond.errors[1L] shouldBe null

        failing.clear()
        val snapshot = feed.loadMore().last()
        ("Fast Break" in snapshot.items) shouldBe true
        snapshot.errors[2L] shouldBe null
    }
}
