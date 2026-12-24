package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import java.io.File
import java.nio.file.Path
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

        val library = listOf(action, chillQuick, dark)

        KuroMoodMatcher.unreadIn(library, KuroMood.ADRENALINE).map { it.id } shouldBe listOf(1L)
        KuroMoodMatcher.unreadIn(library, KuroMood.CHILL).map { it.id } shouldBe listOf(2L)
        KuroMoodMatcher.unreadIn(library, KuroMood.DARK_MYSTERY) shouldBe emptyList()
        KuroMoodMatcher.matches(dark.manga.genre, KuroMood.DARK_MYSTERY) shouldBe true
        KuroMoodMatcher.unreadIn(library, mood = null).map { it.id }.toSet() shouldBe setOf(1L, 2L)
    }

    @Test
    fun `picking avoids the last pick unless it is the only one`() {
        val first = fakeLibraryManga(id = 1L, title = "A", totalChapters = 10L)
        val second = fakeLibraryManga(id = 2L, title = "B", totalChapters = 10L)

        KuroMoodMatcher.pick(listOf(first, second), lastPickedId = 1L, random = Random(42))?.id shouldBe 2L
        KuroMoodMatcher.pick(listOf(first), lastPickedId = 1L)?.id shouldBe 1L
        KuroMoodMatcher.pick(emptyList(), lastPickedId = null) shouldBe null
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
        KuroVaultManager.decode(json, "{}") shouldBe null
        KuroVaultManager.decode(json, """{"format":"wrong","schemaVersion":1}""") shouldBe null

        val payload = KuroVaultPayload(
            format = KuroVaultManager.FORMAT_MARKER,
            schemaVersion = KuroVaultManager.CURRENT_SCHEMA_VERSION,
            exportedAt = 123456L,
            appVersion = "1.0.0",
            homeLayout = KuroVaultHomeLayout(
                sectionOrder = listOf("HERO_WIDGET", "CONTINUE_READING"),
                hiddenSections = listOf("FAVORITES"),
                displayMode = "LIST",
                coverSize = "LARGE",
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
            includeSecretShelf = true,
            secretMangaIds = listOf(77L),
            secretCategoryIds = listOf(88L),
        )

        val encoded = KuroVaultManager.encode(json, payload)
        val decoded = KuroVaultManager.decode(json, encoded)
        decoded shouldBe payload
    }

    @Test
    fun `kuro vault strips hidden secret shelf data on public export and guards restore`(@TempDir tempDir: Path) =
        runTest {
            val prefs = InMemoryPreferenceStore()
            val securityPrefs = SecurityPreferences(prefs)
            securityPrefs.kuroStealthShelfEnabled.set(false)
            val secretManager = KuroSecretShelfManager(securityPrefs)
            secretManager.setSecretMangaIds(setOf(10L))
            secretManager.setSecretCategoryIds(setOf(99L))

            val upNextStore = KuroUpNextQueueStore(prefs, json).apply {
                replaceAll(listOf(10L, 20L, 30L))
            }
            val bookmarkStore = KuroPageBookmarkStore(prefs, json).apply {
                replaceAll(
                    listOf(
                        KuroPageBookmark(10L, 100L, "Ch 1", 1, 100L),
                        KuroPageBookmark(20L, 200L, "Ch 2", 2, 200L),
                        KuroPageBookmark(30L, 300L, "Ch 3", 3, 300L),
                    ),
                )
            }
            val momentsStore = KuroMomentsStore(prefs, json).apply {
                replaceAll(
                    listOf(
                        KuroMoment("m10", 10L, "S1", 1L, "C1", 1, 2, "a.jpg", "", "", 1L),
                        KuroMoment("m20", 20L, "S2", 2L, "C2", 1, 2, "b.jpg", "", "", 2L),
                        KuroMoment("m30", 30L, "Pub", 3L, "C3", 1, 2, "c.jpg", "", "", 3L),
                    ),
                )
            }
            val feedbackStore = KuroRecommendationFeedbackStore(
                stateFile = File(tempDir.toFile(), "fb.json"),
                scope = backgroundScope,
                json = json,
            ).apply {
                replaceAll(
                    KuroRecommendationUserData(
                        likedMangaIds = setOf(10L, 20L, 30L),
                        userRatings = mapOf(10L to 5, 20L to 4, 30L to 5),
                    ),
                )
            }
            val sessionStore = mockk<KuroReadingSessionStore>()
            coEvery { sessionStore.getAllSnapshot() } returns listOf(
                KuroReadingSession(10L, 1L, 100L, 10_000L, true),
                KuroReadingSession(20L, 2L, 200L, 10_000L, true),
                KuroReadingSession(30L, 3L, 300L, 10_000L, true),
            )
            coEvery { sessionStore.replaceAll(any()) } just runs
            val getLibraryManga = mockk<GetLibraryManga>()
            coEvery { getLibraryManga.await() } returns listOf(
                fakeLibraryManga(id = 10L, title = "Direct Secret", categories = listOf(1L)),
                fakeLibraryManga(id = 20L, title = "Cat Secret", categories = listOf(99L)),
                fakeLibraryManga(id = 30L, title = "Public", categories = listOf(1L)),
            )

            val refResolver = mockk<KuroEntryRefResolver>()
            coEvery { refResolver.describe(any(), any(), any()) } returns KuroEntryRefs()

            val vault = KuroVaultManager(
                kuroHomePreferences = KuroHomePreferences(prefs),
                kuroSavedGenreSearchStore = KuroSavedGenreSearchStore(prefs, json),
                kuroUpNextQueueStore = upNextStore,
                kuroPageBookmarkStore = bookmarkStore,
                kuroReadingSessionStore = sessionStore,
                kuroStatsPreferences = KuroStatsPreferences(prefs),
                kuroRecommendationFeedbackStore = feedbackStore,
                kuroMomentsStore = momentsStore,
                kuroSecretShelfManager = secretManager,
                securityPreferences = securityPrefs,
                getLibraryManga = getLibraryManga,
                entryRefResolver = refResolver,
                json = json,
            )

            val publicPayload = vault.buildPayload(includeSecretShelf = false, appVersion = "1.0.0")
            publicPayload.upNextQueueIds shouldBe listOf(30L)
            publicPayload.pageBookmarks?.map { it.mangaId } shouldBe listOf(30L)
            publicPayload.readingSessions?.map { it.mangaId } shouldBe listOf(30L)
            publicPayload.moments?.map { it.mangaId } shouldBe listOf(30L)
            publicPayload.recommendationFeedback?.likedMangaIds shouldBe setOf(30L)
            publicPayload.secretMangaIds shouldBe emptyList()
            publicPayload.secretCategoryIds shouldBe emptyList()

            val incomingSecretPayload = KuroVaultPayload(
                format = KuroVaultManager.FORMAT_MARKER,
                schemaVersion = KuroVaultManager.CURRENT_SCHEMA_VERSION,
                includeSecretShelf = true,
                secretMangaIds = listOf(777L),
                secretCategoryIds = listOf(888L),
            )

            vault.applyPayload(incomingSecretPayload, allowSecretShelfRestore = false)
            secretManager.getSecretMangaIdsSnapshot() shouldBe setOf(10L)
            secretManager.getSecretCategoryIdsSnapshot() shouldBe setOf(99L)
            securityPrefs.kuroStealthShelfEnabled.get() shouldBe false

            val summary = vault.applyPayload(incomingSecretPayload, allowSecretShelfRestore = true)
            summary.restoredSecretShelf shouldBe true
            secretManager.getSecretMangaIdsSnapshot() shouldBe setOf(777L)
            secretManager.getSecretCategoryIdsSnapshot() shouldBe setOf(888L)
            securityPrefs.kuroStealthShelfEnabled.get() shouldBe true
        }
}
