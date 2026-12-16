package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import kotlin.random.Random
import kotlin.time.Instant

class KuroWave2FeaturesTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun fakeLibraryManga(
        id: Long,
        title: String,
        genres: List<String> = emptyList(),
        status: MangaStatus = MangaStatus.Ongoing,
        totalChapters: Long = 20L,
        readCount: Long = 5L,
        categories: List<Long> = listOf(1L),
    ): LibraryManga {
        val manga = Manga.create().copy(
            id = id,
            source = 100L,
            title = title,
            genre = genres,
            status = status,
        )
        return LibraryManga(
            manga = manga,
            categories = categories,
            totalChapters = totalChapters,
            readCount = readCount,
            bookmarkCount = 0L,
            latestUpload = null,
            chapterFetchedAt = null,
            lastRead = null,
        )
    }

    @Test
    fun `release radar collapses batch drops computes weekly cadence and assigns buckets`() {
        val dayMs = 86_400_000L
        val nowMs = 1_700_000_000_000L + (12 * 3_600_000L)
        val ongoing = fakeLibraryManga(id = 1L, title = "Weekly Drop", status = MangaStatus.Ongoing)
        val completed = fakeLibraryManga(id = 2L, title = "Done Series", status = MangaStatus.Completed)

        // Two chapters dropped together 7 days ago + 1 drop today-minus-7 -> next predicted = today
        val ch1 = Chapter.create().copy(
            id = 11L,
            mangaId = 1L,
            dateUpload = Instant.fromEpochMilliseconds(nowMs - 21 * dayMs),
        )
        val ch2 = Chapter.create().copy(
            id = 12L,
            mangaId = 1L,
            dateUpload = Instant.fromEpochMilliseconds(nowMs - 14 * dayMs),
        )
        val ch3 = Chapter.create().copy(
            id = 13L,
            mangaId = 1L,
            // Same day burst within 2 hours -> collapsed into ch2's event
            dateUpload = Instant.fromEpochMilliseconds(nowMs - 14 * dayMs + 2 * 3_600_000L),
        )
        val ch4 = Chapter.create().copy(
            id = 14L,
            mangaId = 1L,
            dateUpload = Instant.fromEpochMilliseconds(nowMs - 7 * dayMs),
        )

        val schedule = KuroReleaseRadarEngine.buildSchedule(
            library = listOf(ongoing, completed),
            chaptersByManga = mapOf(
                1L to listOf(ch1, ch2, ch3, ch4),
                2L to listOf(ch1, ch2),
            ),
            nowMillis = nowMs,
            timeZone = TimeZone.UTC,
            includeAllStatuses = false,
        )

        schedule.size shouldBe 1
        val pred = schedule.first()
        pred.cadenceDays shouldBe 7
        pred.daysUntilNext shouldBe 0
        pred.bucket shouldBe KuroReleaseBucket.TODAY
        (pred.confidence > 0.8f) shouldBe true
    }

    @Test
    fun `mood shelf engine groups bilingual genres and quick reads accurately`() {
        val action = fakeLibraryManga(
            id = 1L,
            title = "Brawler",
            genres = listOf("أكشن", "Martial Arts"),
            totalChapters = 100L,
            readCount = 20L,
        )
        val chillQuick = fakeLibraryManga(
            id = 2L,
            title = "Cafe Days",
            genres = listOf("Slice of Life", "Comedy"),
            totalChapters = 12L,
            readCount = 4L,
        )
        val dark = fakeLibraryManga(
            id = 3L,
            title = "Shadow Clue",
            genres = listOf("غموض", "Psychological"),
            totalChapters = 40L,
            readCount = 40L,
        )

        val shelves = KuroMoodShelfEngine.buildShelves(listOf(action, chillQuick, dark))
        val byMood = shelves.associateBy { it.type }

        byMood[KuroMoodShelfType.ADRENALINE]?.items?.map { it.id } shouldBe listOf(1L)
        byMood[KuroMoodShelfType.CHILL]?.items?.map { it.id } shouldBe listOf(2L)
        byMood[KuroMoodShelfType.DARK_MYSTERY]?.items?.map { it.id } shouldBe listOf(3L)
        // Quick reads: unreadCount in 1..15 -> only manga 2 (unread = 8)
        byMood[KuroMoodShelfType.QUICK_READS]?.items?.map { it.id } shouldBe listOf(2L)
    }

    @Test
    fun `roulette engine filters candidates avoids consecutive repeat and respects exclusions`() {
        val m1 = fakeLibraryManga(id = 1L, title = "A", genres = listOf("Action"), totalChapters = 10L, readCount = 2L)
        val m2 = fakeLibraryManga(
            id = 2L,
            title = "B",
            genres = listOf("Action"),
            status = MangaStatus.Completed,
            totalChapters = 10L,
            readCount = 10L,
        )
        val m3 = fakeLibraryManga(id = 3L, title = "C", genres = listOf("Romance"), totalChapters = 10L, readCount = 1L)

        val filtered = KuroRouletteEngine.filterCandidates(
            library = listOf(m1, m2, m3),
            filter = KuroRouletteFilter(
                onlyUnread = true,
                excludeCompleted = true,
                onlyUpNext = true,
                mood = KuroMoodShelfType.ADRENALINE,
            ),
            upNextIds = setOf(1L, 3L),
        )
        filtered.map { it.id } shouldBe listOf(1L)

        val twoPool = listOf(m1, m3)
        val pick = KuroRouletteEngine.pickCandidate(
            candidates = twoPool,
            lastPickedId = 1L,
            random = Random(42),
        )
        pick?.id shouldBe 3L
    }

    @Test
    fun `moments store adds updates deletes and survives corrupt json`() {
        KuroMomentsStore.decode(json, "{bad") shouldBe emptyList()

        val store = KuroMomentsStore(InMemoryPreferenceStore(), json)
        val moment = KuroMoment(
            id = "m1",
            mangaId = 5L,
            mangaTitle = "Solo",
            chapterId = 55L,
            chapterName = "Ch 12",
            pageIndex = 4,
            pageNumber = 5,
            imageFileName = "moment_m1.jpg",
            note = "Epic panel",
            tag = KuroMomentTag.EPIC,
            createdAt = 1000L,
        )
        store.add(moment)
        store.getAllSnapshot().size shouldBe 1

        store.updateNoteAndTag(id = "m1", note = "Updated quote", tag = KuroMomentTag.QUOTE)
        val updated = store.moments.value.first()
        updated.note shouldBe "Updated quote"
        updated.tag shouldBe KuroMomentTag.QUOTE

        val encoded = KuroMomentsStore.encode(json, store.getAllSnapshot())
        KuroMomentsStore.decode(json, encoded).size shouldBe 1

        store.delete("m1") shouldNotBe null
        store.moments.value shouldBe emptyList()
    }

    @Test
    fun `secret shelf hides direct manga and secret categories until unlocked and relocks cleanly`() {
        val prefs = SecurityPreferences(InMemoryPreferenceStore())
        prefs.kuroStealthShelfEnabled.set(true)
        val manager = KuroSecretShelfManager(prefs)

        manager.toggleSecretManga(10L) shouldBe true
        manager.toggleSecretCategory(99L) shouldBe true

        val locked = manager.currentFilterState()
        locked.isActive shouldBe true
        locked.isHidden(mangaId = 10L, categoryIds = listOf(1L)) shouldBe true
        locked.isHidden(mangaId = 20L, categoryIds = listOf(99L)) shouldBe true
        locked.isHidden(mangaId = 30L, categoryIds = listOf(1L)) shouldBe false

        manager.unlock()
        val unlocked = manager.currentFilterState()
        unlocked.isActive shouldBe false
        unlocked.isHidden(mangaId = 10L, categoryIds = listOf(1L)) shouldBe false
        unlocked.isHidden(mangaId = 20L, categoryIds = listOf(99L)) shouldBe false

        manager.lock()
        manager.currentFilterState().isActive shouldBe true
        manager.currentFilterState().isHidden(mangaId = 10L) shouldBe true
    }

    @Test
    fun `kuro vault encode and decode preserves complete personalization payload`() {
        KuroVaultManager.decode(json, "{invalid") shouldBe null

        val payload = KuroVaultPayload(
            schemaVersion = KuroVaultManager.CURRENT_SCHEMA_VERSION,
            exportedAt = 123456L,
            appVersion = "0.11.0",
            homeLayout = KuroVaultHomeLayout(
                sectionOrder = listOf("HERO_WIDGET", "CONTINUE_READING"),
                hiddenSections = listOf("FAVORITES"),
                displayMode = "LIST",
                coverSize = "LARGE",
            ),
            customReaderPresets = listOf(
                KuroReaderPreset(
                    id = "custom_1",
                    name = "Crisp Ink",
                    scanEnhance = true,
                    amoledInkInvert = true,
                ),
            ),
            savedGenreSearches = listOf(
                KuroSavedGenreSearch(
                    id = "g1",
                    name = "Action",
                    includedGenres = listOf("action"),
                ),
            ),
            upNextQueueIds = listOf(10L, 20L),
            pageBookmarks = listOf(KuroPageBookmark(10L, 100L, "Ch 1", 3, 999L)),
            readingSessions = listOf(KuroReadingSession(10L, 100L, 888L, 45_000L, true)),
            readingGoals = KuroVaultReadingGoals(dailyChapters = 8, weeklyChapters = 40, dailyMinutes = 60),
            recommendationFeedback = KuroRecommendationUserData(
                likedMangaIds = setOf(10L),
                userRatings = mapOf(10L to 5),
            ),
            moments = listOf(
                KuroMoment("m1", 10L, "Manga", 100L, "Ch 1", 2, 3, "m1.jpg", "Great", KuroMomentTag.ART, 500L),
            ),
            featureFlags = KuroVaultFeatureFlags(
                releaseRadarEnabled = true,
                momentsEnabled = false,
                moodShelvesEnabled = true,
                rouletteEnabled = true,
            ),
            includeSecretShelf = true,
            secretMangaIds = listOf(77L),
            secretCategoryIds = listOf(88L),
        )

        val encoded = KuroVaultManager.encode(json, payload)
        val decoded = KuroVaultManager.decode(json, encoded)
        decoded shouldBe payload
    }
}
