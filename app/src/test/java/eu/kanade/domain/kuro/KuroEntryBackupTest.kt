package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.manga.interactor.GetLibraryManga

class KuroEntryBackupTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val refResolver = mockk<KuroEntryRefResolver>()

    @Test
    fun `restores onto the ids of the new install`() = runTest {
        val oldInstall = Install()
        oldInstall.queue.replaceAll(listOf(1L, 2L))
        oldInstall.bookmarks.replaceAll(listOf(KuroPageBookmark(1L, 10L, "Ch 1", 3, 5L)))
        oldInstall.moments.replaceAll(listOf(moment("m1", mangaId = 2L, chapterId = 20L)))
        coEvery { refResolver.describe(setOf(1L, 2L), setOf(10L, 20L), any()) } returns KuroEntryRefs()
        coEvery { refResolver.resolve(any()) } returns KuroIdMapping(
            mangas = mapOf(1L to 7L, 2L to 1L),
            chapters = mapOf(10L to 70L, 20L to 10L),
            categories = emptyMap(),
        )

        val newInstall = Install()
        newInstall.backup.restore(oldInstall.backup.create(includeSecretManga = true))

        newInstall.queue.getAllSnapshot() shouldBe listOf(7L, 1L)
        newInstall.bookmarks.getAllSnapshot() shouldBe listOf(KuroPageBookmark(7L, 70L, "Ch 1", 3, 5L))
        newInstall.moments.getAllSnapshot() shouldBe listOf(moment("m1", mangaId = 1L, chapterId = 10L))
    }

    @Test
    fun `leaves secret manga out unless asked for`() = runTest {
        val install = Install(secretIds = setOf(2L))
        install.queue.replaceAll(listOf(1L, 2L))
        install.moments.replaceAll(listOf(moment("m1", mangaId = 2L, chapterId = 20L)))
        coEvery { refResolver.describe(any(), any(), any()) } returns KuroEntryRefs()

        val values = install.backup.create(includeSecretManga = false)
            .associate { it.key to (it.value as StringPreferenceValue).value }

        values[KuroUpNextQueueStore.PREFERENCE_KEY] shouldBe "[1]"
        values[KuroMomentsStore.PREFERENCE_KEY] shouldBe "[]"
    }

    @Test
    fun `restores backups that only have ids as they are`() = runTest {
        val install = Install()

        install.backup.restore(
            listOf(BackupPreference(KuroUpNextQueueStore.PREFERENCE_KEY, StringPreferenceValue("[3,4]"))),
        )

        install.queue.getAllSnapshot() shouldBe listOf(3L, 4L)
    }

    private inner class Install(secretIds: Set<Long> = emptySet()) {
        private val preferences = InMemoryPreferenceStore()
        private val secretShelfManager = mockk<KuroSecretShelfManager> {
            every { getSecretMangaIdsSnapshot() } returns secretIds
            every { getSecretCategoryIdsSnapshot() } returns emptySet()
        }
        private val getLibraryManga = mockk<GetLibraryManga> {
            coEvery { await() } returns emptyList()
        }
        val queue = KuroUpNextQueueStore(preferences, json)
        val bookmarks = KuroPageBookmarkStore(preferences, json)
        val moments = KuroMomentsStore(preferences, json)
        val backup = KuroEntryBackup(
            upNextQueueStore = queue,
            pageBookmarkStore = bookmarks,
            momentsStore = moments,
            secretShelfManager = secretShelfManager,
            getLibraryManga = getLibraryManga,
            refResolver = refResolver,
            json = json,
        )
    }

    private fun moment(id: String, mangaId: Long, chapterId: Long) = KuroMoment(
        id = id,
        mangaId = mangaId,
        mangaTitle = "Title",
        chapterId = chapterId,
        chapterName = "Chapter",
        pageIndex = 0,
        pageNumber = 1,
        imageFileName = "$id.jpg",
    )
}
