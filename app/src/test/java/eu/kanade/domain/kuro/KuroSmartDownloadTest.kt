package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.data.download.KuroDownloadMetrics
import eu.kanade.tachiyomi.data.download.KuroSmartDownloadManager
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import mihon.domain.chapter.interactor.FilterChaptersForDownload
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.download.service.KuroDownloadSchedule
import tachiyomi.domain.download.service.KuroMangaAutoDownloadPolicy
import tachiyomi.domain.download.service.KuroSmartDownloadPreferences
import tachiyomi.domain.manga.model.Manga
import kotlin.time.Instant

class KuroSmartDownloadTest {

    @Test
    fun `smart download policy and priority serialization handles valid and corrupt values`() {
        val policies = mapOf(
            1L to KuroMangaAutoDownloadPolicy.ALWAYS,
            2L to KuroMangaAutoDownloadPolicy.NEVER,
        )
        val raw = KuroSmartDownloadPreferences.serializePolicies(policies)
        KuroSmartDownloadPreferences.deserializePolicies(raw) shouldBe policies
        KuroSmartDownloadPreferences.deserializePolicies("bad:entry,1:ALWAYS,9:UNKNOWN") shouldBe mapOf(
            1L to KuroMangaAutoDownloadPolicy.ALWAYS,
        )
        KuroSmartDownloadPreferences.deserializePolicies("") shouldBe emptyMap()

        val priorities = setOf(10L, 20L, 30L)
        val rawIds = KuroSmartDownloadPreferences.serializeIdSet(priorities)
        KuroSmartDownloadPreferences.deserializeIdSet(rawIds) shouldBe priorities
        KuroSmartDownloadPreferences.deserializeIdSet("10,invalid,20") shouldBe setOf(10L, 20L)
    }

    @Test
    fun `preferences manage per manga policy and priority toggles`() {
        val prefs = KuroSmartDownloadPreferences(InMemoryPreferenceStore())
        prefs.getMangaPolicy(42L) shouldBe KuroMangaAutoDownloadPolicy.DEFAULT

        prefs.setMangaPolicy(42L, KuroMangaAutoDownloadPolicy.ALWAYS)
        prefs.getMangaPolicy(42L) shouldBe KuroMangaAutoDownloadPolicy.ALWAYS

        prefs.setMangaPolicy(42L, KuroMangaAutoDownloadPolicy.DEFAULT)
        prefs.getMangaPolicy(42L) shouldBe KuroMangaAutoDownloadPolicy.DEFAULT
        prefs.mangaAutoDownloadPolicies.get() shouldBe emptyMap()

        prefs.isPriorityManga(42L) shouldBe false
        prefs.setPriorityManga(42L, true)
        prefs.isPriorityManga(42L) shouldBe true
        prefs.setPriorityManga(42L, false)
        prefs.isPriorityManga(42L) shouldBe false
    }

    @Test
    fun `download schedule handles overnight daytime and equal hour windows`() {
        KuroDownloadSchedule.isWithinWindow(23, 23, 7) shouldBe true
        KuroDownloadSchedule.isWithinWindow(3, 23, 7) shouldBe true
        KuroDownloadSchedule.isWithinWindow(7, 23, 7) shouldBe false
        KuroDownloadSchedule.isWithinWindow(15, 23, 7) shouldBe false

        KuroDownloadSchedule.isWithinWindow(10, 9, 17) shouldBe true
        KuroDownloadSchedule.isWithinWindow(17, 9, 17) shouldBe false
        KuroDownloadSchedule.isWithinWindow(8, 9, 17) shouldBe false

        KuroDownloadSchedule.isWithinWindow(12, 7, 7) shouldBe true

        KuroDownloadSchedule.delayMillisUntilWindowStart(22, 30, 0, 23, 7) shouldBe 1_800_000L
        KuroDownloadSchedule.delayMillisUntilWindowStart(2, 0, 0, 23, 7) shouldBe 0L
        KuroDownloadSchedule.formatWindow(23, 7) shouldBe "23:00 – 07:00"
    }

    @Test
    fun `keep last chapter pruning protects newest count unread and protected chapter`() {
        val newest = Chapter.create().copy(id = 5, sourceOrder = 0, read = true)
        val ch4 = Chapter.create().copy(id = 4, sourceOrder = 1, read = true)
        val ch3Unread = Chapter.create().copy(id = 3, sourceOrder = 2, read = false)
        val ch2Bookmarked = Chapter.create().copy(id = 2, sourceOrder = 3, read = true, bookmark = true)
        val ch1OldRead = Chapter.create().copy(id = 1, sourceOrder = 4, read = true)
        val ch0Protected = Chapter.create().copy(id = 0, sourceOrder = 5, read = true)
        val ordered = listOf(newest, ch4, ch3Unread, ch2Bookmarked, ch1OldRead, ch0Protected)

        val prunedKeepUnread = KuroSmartDownloadManager.selectChaptersToPruneForKeepLast(
            sortedNewestFirst = ordered,
            keepCount = 2,
            keepUnread = true,
            removeBookmarked = false,
            protectChapterId = 0L,
        )
        prunedKeepUnread.map { it.id } shouldBe listOf(1L)

        val prunedAllowUnread = KuroSmartDownloadManager.selectChaptersToPruneForKeepLast(
            sortedNewestFirst = ordered,
            keepCount = 2,
            keepUnread = false,
            removeBookmarked = false,
            protectChapterId = null,
        )
        prunedAllowUnread.map { it.id } shouldBe listOf(3L, 1L, 0L)
    }

    @Test
    fun `filter chapters for download obeys per manga override policies`() = runTest {
        val prefStore = InMemoryPreferenceStore()
        val downloadPrefs = DownloadPreferences(prefStore)
        downloadPrefs.downloadNewChapters.set(false)
        val smartPrefs = KuroSmartDownloadPreferences(prefStore)
        val getChaptersByMangaId = mockk<GetChaptersByMangaId>()
        val getCategories = mockk<GetCategories>()
        coEvery { getChaptersByMangaId.await(any()) } returns emptyList()
        coEvery { getCategories.await(any()) } returns emptyList()

        val filter = FilterChaptersForDownload(getChaptersByMangaId, downloadPrefs, smartPrefs, getCategories)
        val manga = Manga.create().copy(id = 7L, favoriteAt = Instant.fromEpochMilliseconds(1_000L))
        val ch = Chapter.create().copy(id = 100L, mangaId = 7L, number = "1")

        filter.await(manga, listOf(ch)) shouldBe emptyList()

        smartPrefs.setMangaPolicy(7L, KuroMangaAutoDownloadPolicy.ALWAYS)
        filter.await(manga, listOf(ch)) shouldBe listOf(ch)

        downloadPrefs.downloadNewChapters.set(true)
        smartPrefs.setMangaPolicy(7L, KuroMangaAutoDownloadPolicy.NEVER)
        filter.await(manga, listOf(ch)) shouldBe emptyList()
    }

    @Test
    fun `download metrics formatting produces readable speed eta and storage labels`() {
        KuroDownloadMetrics.formatSpeed(512L) shouldBe "512 B/s"
        KuroDownloadMetrics.formatSpeed(153_600L) shouldBe "150 KB/s"
        KuroDownloadMetrics.formatSpeed(2L * 1024L * 1024L) shouldBe "2.0 MB/s"
        KuroDownloadMetrics.formatEta(45L) shouldBe "45s"
        KuroDownloadMetrics.formatEta(125L) shouldBe "2m 5s"
        KuroDownloadMetrics.formatEta(3665L) shouldBe "1h 1m"
        KuroDownloadMetrics.formatStorageSize(512L * 1024L * 1024L) shouldBe "512.0 MB"
        KuroDownloadMetrics.formatStorageSize(2L * 1024L * 1024L * 1024L) shouldBe "2.00 GB"
    }
}
