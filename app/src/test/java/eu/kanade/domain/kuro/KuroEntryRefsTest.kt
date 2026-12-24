package eu.kanade.domain.kuro

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.manga.model.Manga

class KuroEntryRefsTest {

    private val getManga = mockk<GetManga>()
    private val getMangaByUrlAndSourceId = mockk<GetMangaByUrlAndSourceId>()
    private val getCategories = mockk<GetCategories>()
    private val chapterRepository = mockk<ChapterRepository>()
    private val resolver = KuroEntryRefResolver(
        getManga = getManga,
        getMangaByUrlAndSourceId = getMangaByUrlAndSourceId,
        getCategories = getCategories,
        chapterRepository = chapterRepository,
    )

    @Test
    fun `refs lead to the same entries when their ids differ`() = runTest {
        coEvery { getManga.await(1L) } returns manga(id = 1L)
        coEvery { chapterRepository.getChaptersByMangaIds(listOf(1L)) } returns
            mapOf(1L to listOf(chapter(id = 10L, mangaId = 1L), chapter(id = 11L, mangaId = 1L)))
        coEvery { getCategories.await() } returns listOf(category(id = 3L))
        val refs = resolver.describe(mangaIds = setOf(1L), chapterIds = setOf(10L), categoryIds = setOf(3L))

        coEvery { getMangaByUrlAndSourceId.await("/manga", 7L) } returns manga(id = 5L)
        coEvery { chapterRepository.getChaptersByMangaIds(listOf(5L)) } returns
            mapOf(5L to listOf(chapter(id = 50L, mangaId = 5L).copy(url = "/chapter/10")))
        coEvery { getCategories.await() } returns listOf(category(id = 9L))

        resolver.resolve(refs) shouldBe KuroIdMapping(
            mangas = mapOf(1L to 5L),
            chapters = mapOf(10L to 50L),
            categories = mapOf(3L to 9L),
        )
    }

    @Test
    fun `entries missing from the library are dropped but their sessions still count`() {
        val mapping = KuroIdMapping(mangas = mapOf(1L to 5L), chapters = mapOf(10L to 50L), categories = emptyMap())

        mapping.mapMangaIds(listOf(2L, 1L)) shouldBe listOf(5L)
        mapping.mapBookmarks(
            listOf(
                KuroPageBookmark(1L, 10L, "Known", 0, 0L),
                KuroPageBookmark(2L, 20L, "Unknown", 0, 0L),
            ),
        ) shouldBe listOf(KuroPageBookmark(5L, 50L, "Known", 0, 0L))
        mapping.mapSessions(listOf(KuroReadingSession(2L, 20L, 100L, 1_000L, true))) shouldBe
            listOf(KuroReadingSession(-2L, -20L, 100L, 1_000L, true))
    }

    private fun manga(id: Long) = Manga.create().copy(id = id, source = 7L, url = "/manga")

    private fun chapter(id: Long, mangaId: Long) =
        Chapter.create().copy(id = id, mangaId = mangaId, url = "/chapter/$id")

    private fun category(id: Long) = Category(id = id, name = "Secret", order = 0L, flags = 0L)
}
