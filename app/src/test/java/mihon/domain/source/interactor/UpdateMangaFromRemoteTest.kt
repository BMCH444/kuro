package mihon.domain.source.interactor

import eu.kanade.domain.chapter.interactor.SyncChaptersWithSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mihon.domain.source.models.RemoteMangaUpdate
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaRemoteUpdate
import tachiyomi.domain.manga.model.MangaUpdate
import tachiyomi.domain.manga.repository.MangaRepository
import java.io.IOException
import kotlin.time.Instant

class UpdateMangaFromRemoteTest {

    private val chapterRepository = mockk<ChapterRepository>()
    private val mangaRepository = mockk<MangaRepository>()
    private val syncChaptersWithSource = mockk<SyncChaptersWithSource>()
    private val source = mockk<Source> { every { language } returns "en" }

    private val updateMangaFromRemote = UpdateMangaFromRemote(
        sourceManager = mockk(),
        chapterRepository = chapterRepository,
        mangaRepository = mangaRepository,
        syncChaptersWithSource = syncChaptersWithSource,
        coverCache = mockk(relaxed = true),
        libraryPreferences = mockk(relaxed = true),
        downloadManager = mockk(relaxed = true),
    )

    private val saved = mutableListOf<List<String>>()
    private val firstFetchDates = mutableListOf<Instant?>()
    private val initialized = mutableListOf<Boolean?>()

    @BeforeEach
    fun setUp() {
        val detailsUpdate = mutableListOf<MangaRemoteUpdate>()
        coEvery { mangaRepository.updateRemote(capture(detailsUpdate)) } answers {
            initialized += detailsUpdate.last().initialized
            true
        }
        val stateUpdate = mutableListOf<MangaUpdate>()
        coEvery { mangaRepository.update(capture(stateUpdate)) } answers {
            initialized += stateUpdate.last().initialized
            true
        }
        coEvery { mangaRepository.getMangaById(any()) } returns novel
        coEvery {
            syncChaptersWithSource.await(any(), any(), any(), any(), any(), any())
        } answers {
            val chapters = firstArg<List<SChapter>>()
            saved += chapters.map { it.url }
            firstFetchDates += arg<Instant?>(5)
            chapters.map { Chapter.create().copy(url = it.url) }
        }
    }

    @Test
    fun `a list that grows is saved as it does, and none of it is news`() = runTest {
        val update = update(novel, known = emptyList(), flowOf(chapters(2), chapters(4)))

        saved shouldBe listOf(listOf("2", "1"), listOf("4", "3", "2", "1"))
        firstFetchDates.distinct().size shouldBe 1
        (firstFetchDates.first() == null) shouldBe false
        initialized shouldBe listOf(false, true)
        update.getOrThrow().newChapters shouldBe emptyList()
    }

    @Test
    fun `a list cut short keeps what was read and is read again later`() = runTest {
        val growing = flow {
            emit(chapters(2))
            throw IOException("Too many requests")
        }
        val update = update(novel, known = emptyList(), growing)

        update.isFailure shouldBe true
        saved shouldBe listOf(listOf("2", "1"))
        initialized shouldBe listOf(false)
    }

    @Test
    fun `chapters read before are not lost while the list grows back to them`() = runTest {
        val known = listOf("1", "2", "3").map { Chapter.create().copy(url = it) }
        val update = update(novel.copy(initialized = true), known, flowOf(chapters(2), chapters(4)))

        saved shouldBe listOf(listOf("4", "3", "2", "1"))
        firstFetchDates shouldBe listOf(null)
        initialized shouldBe listOf(true)
        update.getOrThrow().newChapters.size shouldBe 4
    }

    private suspend fun update(
        manga: Manga,
        known: List<Chapter>,
        growing: Flow<List<SChapter>>,
    ): Result<RemoteMangaUpdate> {
        coEvery { chapterRepository.getChapterByMangaId(any(), any()) } returns known
        coEvery { source.getMangaUpdate(any(), any(), any(), any()) } returns SMangaUpdate(
            SManga.create().apply {
                url = manga.url
                title = manga.title
            },
            growing,
        )
        return updateMangaFromRemote(source, manga, updateDetails = true, updateChapters = true)
    }

    private fun chapters(count: Int): List<SChapter> = (count downTo 1).map { number ->
        SChapter.create().apply {
            url = "$number"
            name = "Chapter $number"
        }
    }

    private companion object {
        val novel = Manga.create().copy(id = 1L, url = "/novel", title = "Novel")
    }
}
