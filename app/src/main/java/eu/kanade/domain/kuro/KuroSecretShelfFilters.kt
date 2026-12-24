package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.core.security.StealthFilterState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga

/**
 * Shared helpers that resolve which library manga must stay invisible while the Secret Shelf is locked.
 * A manga is hidden when it is marked secret directly or belongs to a secret category.
 */
fun StealthFilterState.hiddenMangaIds(library: List<LibraryManga>): Set<Long> {
    if (!isActive) return emptySet()
    val fromCategories = library
        .filter { item -> item.categories.any { it in secretCategoryIds } }
        .mapTo(HashSet()) { it.id }
    return secretMangaIds + fromCategories
}

fun KuroSecretShelfManager.hiddenMangaIdsFlow(getLibraryManga: GetLibraryManga): Flow<Set<Long>> {
    return combine(getLibraryManga.subscribe(), filterState) { library, stealth ->
        stealth.hiddenMangaIds(library)
    }
        .distinctUntilChanged()
}

suspend fun KuroSecretShelfManager.currentHiddenMangaIds(getLibraryManga: GetLibraryManga): Set<Long> {
    val stealth = currentFilterState()
    if (!stealth.isActive) return emptySet()
    return stealth.hiddenMangaIds(getLibraryManga.await())
}

/** Every manga on the Secret Shelf, whether it is locked or not. */
suspend fun KuroSecretShelfManager.secretMangaIds(getLibraryManga: GetLibraryManga): Set<Long> {
    val secretCategories = getSecretCategoryIdsSnapshot()
    val fromCategories = getLibraryManga.await()
        .filter { manga -> manga.categories.any { it in secretCategories } }
        .map { it.id }
    return getSecretMangaIdsSnapshot() + fromCategories
}
