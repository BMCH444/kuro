package eu.kanade.domain.kuro

import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.domain.manga.model.MangaStatus
import java.io.File
import java.nio.file.Path
import kotlin.time.Instant

class KuroRecommendationEngineTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun testManga(
        id: Long,
        title: String,
        genres: List<String>,
        author: String? = null,
        artist: String? = null,
        status: MangaStatus = MangaStatus.Ongoing,
        favorite: Boolean = false,
    ): Manga {
        return Manga.create().copy(
            id = id,
            source = 10L,
            title = title,
            genre = genres,
            author = author,
            artist = artist,
            status = status,
            favoriteAt = if (favorite) Instant.fromEpochMilliseconds(1_000L) else null,
        )
    }

    @Test
    fun `taste profile reflects read engagement and excludes disliked manga`() {
        val actionLib = testManga(
            id = 1L,
            title = "Blade Zero",
            genres = listOf("Action", "Fantasy"),
            author = "Kento",
            artist = "Ren",
            favorite = true,
        )
        val romanceDisliked = testManga(
            id = 2L,
            title = "Boring Romance",
            genres = listOf("Romance"),
            author = "Skipped Author",
            favorite = true,
        )

        val library = listOf(
            LibraryManga(actionLib, listOf(1L), 20L, 12L, 0L, null, null, null),
            LibraryManga(romanceDisliked, listOf(1L), 10L, 1L, 0L, null, null, null),
        )
        val history = listOf(
            HistoryWithRelations(
                id = 1L,
                chapterId = 100L,
                mangaId = 1L,
                title = "Blade Zero",
                chapterNumber = 12.0,
                readAt = Instant.fromEpochMilliseconds(1_700_000_000_000L),
                readDuration = 300_000L,
                coverData = MangaCover(1L, 10L, true, null, null),
            ),
        )
        val sessions = listOf(
            KuroReadingSession(
                mangaId = 1L,
                chapterId = 100L,
                timestampMillis = 1_700_000_000_000L,
                durationMillis = 1_200_000L,
                chapterCompleted = true,
            ),
        )
        val feedback = KuroRecommendationUserData(
            likedMangaIds = setOf(1L),
            dislikedMangaIds = setOf(2L),
            userRatings = mapOf(1L to 5),
        )

        val profile = KuroRecommendationEngine.buildTasteProfile(
            library = library,
            history = history,
            sessions = sessions,
            feedback = feedback,
        )

        profile.genreWeights["action"] shouldBe 1.0
        profile.genreWeights.containsKey("romance") shouldBe false
        profile.authorWeights["kento"] shouldBe 1.0
        profile.artistWeights["ren"] shouldBe 1.0
    }

    @Test
    fun `recommendForUser ranks matches explains reasons filters and avoids repetition`() {
        val anchor = testManga(
            id = 1L,
            title = "Shadow Blade",
            genres = listOf("Action", "Dark Fantasy"),
            author = "Kento",
            artist = "Ren",
            favorite = true,
        )
        val sameAuthorPick = testManga(
            id = 10L,
            title = "Kento New Work",
            genres = listOf("Action", "Dark Fantasy"),
            author = "Kento",
            status = MangaStatus.Ongoing,
        )
        val artistPick = testManga(
            id = 11L,
            title = "Ren Illustrated",
            genres = listOf("Adventure"),
            artist = "Ren",
            status = MangaStatus.Completed,
        )
        val dislikedPick = testManga(
            id = 12L,
            title = "Disliked Action",
            genres = listOf("Action", "Dark Fantasy"),
            author = "Kento",
        )
        val unrelatedPick = testManga(
            id = 13L,
            title = "Cooking Diary",
            genres = listOf("Cooking", "Slice of Life"),
            status = MangaStatus.Completed,
        )

        val library = listOf(
            LibraryManga(anchor, listOf(1L), 15L, 5L, 0L, null, null, null),
        )
        val feedback = KuroRecommendationUserData(
            likedMangaIds = setOf(1L),
            dislikedMangaIds = setOf(12L),
            userRatings = mapOf(10L to 5),
        )
        val profile = KuroRecommendationEngine.buildTasteProfile(
            library = library,
            history = emptyList(),
            sessions = emptyList(),
            feedback = feedback,
        )
        val allPool = listOf(anchor, sameAuthorPick, artistPick, dislikedPick, unrelatedPick)

        val excludedRead = KuroRecommendationEngine.recommendForUser(
            profile = profile,
            allLocalManga = allPool,
            library = library,
            history = emptyList(),
            feedback = feedback,
            excludeAlreadyRead = true,
        )
        val resultIds = excludedRead.map { it.manga.id }
        resultIds shouldNotContain 1L
        resultIds shouldNotContain 12L
        resultIds.first() shouldBe 10L
        excludedRead.first().reason.type shouldBe KuroRecommendationReasonType.AUTHOR_MATCH

        val artistEntry = excludedRead.first { it.manga.id == 11L }
        artistEntry.reason.type shouldBe KuroRecommendationReasonType.ARTIST_MATCH
        artistEntry.score shouldBeGreaterThan excludedRead.first { it.manga.id == 13L }.score

        val includedRead = KuroRecommendationEngine.recommendForUser(
            profile = profile,
            allLocalManga = allPool,
            library = library,
            history = emptyList(),
            feedback = feedback,
            excludeAlreadyRead = false,
        )
        includedRead.map { it.manga.id } shouldContain 1L

        val filtered = KuroRecommendationEngine.recommendForUser(
            profile = profile,
            allLocalManga = allPool,
            library = library,
            history = emptyList(),
            feedback = feedback,
            excludeAlreadyRead = true,
            filters = KuroRecommendationFilters(
                status = MangaStatus.Ongoing,
                minRatingStars = 4,
            ),
        )
        filtered shouldHaveSize 1
        filtered.first().manga.id shouldBe 10L

        val shownFeedback = feedback.copy(shownCounts = mapOf(10L to 10))
        val unshown = KuroRecommendationEngine.recommendForUser(
            profile = profile,
            allLocalManga = listOf(sameAuthorPick),
            library = library,
            history = emptyList(),
            feedback = feedback,
            excludeAlreadyRead = true,
        ).first()
        val heavilyShown = KuroRecommendationEngine.recommendForUser(
            profile = profile,
            allLocalManga = listOf(sameAuthorPick),
            library = library,
            history = emptyList(),
            feedback = shownFeedback,
            excludeAlreadyRead = true,
        ).first()
        unshown.score shouldBeGreaterThan heavilyShown.score
    }

    @Test
    fun `findSimilarManga matches creator or genres and excludes target and disliked`() {
        val target = testManga(
            id = 1L,
            title = "Moonlit Knight",
            genres = listOf("Action", "Fantasy"),
            author = "Hana",
        )
        val sibling = testManga(
            id = 2L,
            title = "Sunlit Knight",
            genres = listOf("Action", "Fantasy"),
            author = "Hana",
        )
        val genreOnly = testManga(
            id = 3L,
            title = "Mage Quest",
            genres = listOf("Fantasy", "Comedy"),
        )
        val disliked = testManga(
            id = 4L,
            title = "Disliked Sibling",
            genres = listOf("Action", "Fantasy"),
            author = "Hana",
        )
        val unrelated = testManga(
            id = 5L,
            title = "Golf Club",
            genres = listOf("Sports"),
        )

        val similar = KuroRecommendationEngine.findSimilarManga(
            targetManga = target,
            allLocalManga = listOf(target, sibling, genreOnly, disliked, unrelated),
            feedback = KuroRecommendationUserData(dislikedMangaIds = setOf(4L)),
        )

        similar shouldHaveSize 2
        similar[0].manga.id shouldBe 2L
        similar[0].reason.type shouldBe KuroRecommendationReasonType.AUTHOR_MATCH
        similar[1].manga.id shouldBe 3L
        similar[1].reason.type shouldBe KuroRecommendationReasonType.SIMILAR_TO_FAVORITE
    }

    @Test
    fun `feedback store manages likes dislikes ratings impressions and persistence`(@TempDir tempDir: Path) {
        val data = KuroRecommendationUserData(
            likedMangaIds = setOf(1L, 2L),
            dislikedMangaIds = setOf(3L),
            userRatings = mapOf(1L to 5),
            shownCounts = mapOf(2L to 3),
            lastShownMillis = mapOf(2L to 9_999L),
        )
        val encoded = KuroRecommendationFeedbackStore.encode(json, data)
        KuroRecommendationFeedbackStore.decode(json, encoded) shouldBe data
        KuroRecommendationFeedbackStore.decode(json, "{invalid") shouldBe KuroRecommendationUserData()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val file = File(tempDir.toFile(), "rec_feedback.json")
            val store = KuroRecommendationFeedbackStore(stateFile = file, scope = scope, json = json)

            store.toggleLike(10L)
            store.state.value.likedMangaIds shouldContain 10L

            store.toggleDislike(10L)
            store.state.value.likedMangaIds shouldNotContain 10L
            store.state.value.dislikedMangaIds shouldContain 10L

            store.setRating(10L, 4)
            store.state.value.userRatings[10L] shouldBe 4
            store.setRating(10L, 4)
            store.state.value.userRatings.containsKey(10L) shouldBe false

            store.recordImpressions(listOf(20L, 20L), nowMillis = 5_000L)
            store.state.value.shownCounts[20L] shouldBe 2
            store.state.value.lastShownMillis[20L] shouldBe 5_000L

            val deadline = System.currentTimeMillis() + 2_000L
            while (!file.exists() && System.currentTimeMillis() < deadline) {
                Thread.sleep(10)
            }
            file.exists() shouldBe true

            store.resetAll()
            store.state.value shouldBe KuroRecommendationUserData()
            file.exists() shouldBe false
            Thread.sleep(50)
            file.exists() shouldBe false
        } finally {
            scope.cancel()
        }
    }
}
