package eu.kanade.domain.kuro

import android.content.Context
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.backup.models.BackupMomentImage
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.kuro.KuroMomentImageSaver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import tachiyomi.domain.manga.interactor.GetLibraryManga

/** Backs up the preferences that hold manga and chapter ids, together with what those ids stand for. */
@Inject
class KuroEntryBackup(
    private val context: Context,
    private val upNextQueueStore: KuroUpNextQueueStore,
    private val pageBookmarkStore: KuroPageBookmarkStore,
    private val momentsStore: KuroMomentsStore,
    private val secretShelfManager: KuroSecretShelfManager,
    private val getLibraryManga: GetLibraryManga,
    private val refResolver: KuroEntryRefResolver,
    private val json: Json,
) {

    suspend fun create(includeSecretManga: Boolean): List<BackupPreference> {
        val secretIds = if (includeSecretManga) {
            emptySet()
        } else {
            secretShelfManager.secretMangaIds(getLibraryManga)
        }
        val queue = upNextQueueStore.getAllSnapshot().filterNot { it in secretIds }
        val bookmarks = pageBookmarkStore.getAllSnapshot().filterNot { it.mangaId in secretIds }
        val moments = momentsStore.getAllSnapshot().filterNot { it.mangaId in secretIds }
        if (queue.isEmpty() && bookmarks.isEmpty() && moments.isEmpty()) return emptyList()

        val refs = refResolver.describe(
            mangaIds = (queue + bookmarks.map { it.mangaId } + moments.map { it.mangaId }).toSet(),
            chapterIds = (bookmarks.map { it.chapterId } + moments.map { it.chapterId }).toSet(),
        )
        return mapOf(
            KuroUpNextQueueStore.PREFERENCE_KEY to KuroUpNextQueueStore.encode(json, queue),
            KuroPageBookmarkStore.PREFERENCE_KEY to KuroPageBookmarkStore.encode(json, bookmarks),
            KuroMomentsStore.PREFERENCE_KEY to KuroMomentsStore.encode(json, moments),
            REFS_KEY to json.encodeToString(refs),
        )
            .map { (key, value) -> BackupPreference(key, StringPreferenceValue(value)) }
    }

    fun momentImages(includeSecretManga: Boolean): Flow<BackupMomentImage> = flow {
        val secretIds = if (includeSecretManga) {
            emptySet()
        } else {
            secretShelfManager.secretMangaIds(getLibraryManga)
        }
        momentsStore.getAllSnapshot()
            .filterNot { it.mangaId in secretIds }
            .map { KuroMomentImageSaver.resolveImageFile(context, it.imageFileName) }
            .filter { it.isFile }
            .forEach { emit(BackupMomentImage(it.name, it.readBytes())) }
    }

    fun restoreMomentImage(image: BackupMomentImage) {
        val isWanted = momentsStore.getAllSnapshot().any { it.imageFileName == image.fileName }
        if (isWanted) KuroMomentImageSaver.resolveImageFile(context, image.fileName).writeBytes(image.bytes)
    }

    /** Has to run after the library is restored, as it looks the entries up there. */
    suspend fun restore(preferences: List<BackupPreference>) {
        val values = preferences
            .filter { it.key in KEYS }
            .associate { it.key to (it.value as? StringPreferenceValue)?.value.orEmpty() }
        // Backups made before the refs were added only have the ids
        val mapping = values[REFS_KEY]?.let { refResolver.resolve(json.decodeFromString<KuroEntryRefs>(it)) }

        values[KuroUpNextQueueStore.PREFERENCE_KEY]?.let { value ->
            val queue = KuroUpNextQueueStore.decode(json, value)
            upNextQueueStore.replaceAll(mapping?.mapMangaIds(queue) ?: queue)
        }
        values[KuroPageBookmarkStore.PREFERENCE_KEY]?.let { value ->
            val bookmarks = KuroPageBookmarkStore.decode(json, value)
            pageBookmarkStore.replaceAll(mapping?.mapBookmarks(bookmarks) ?: bookmarks)
        }
        values[KuroMomentsStore.PREFERENCE_KEY]?.let { value ->
            val moments = KuroMomentsStore.decode(json, value)
            momentsStore.replaceAll(mapping?.mapMoments(moments) ?: moments)
        }
    }

    companion object {
        private const val REFS_KEY = "kuro_entry_refs_v1"

        val KEYS = setOf(
            KuroUpNextQueueStore.PREFERENCE_KEY,
            KuroPageBookmarkStore.PREFERENCE_KEY,
            KuroMomentsStore.PREFERENCE_KEY,
            REFS_KEY,
        )
    }
}
