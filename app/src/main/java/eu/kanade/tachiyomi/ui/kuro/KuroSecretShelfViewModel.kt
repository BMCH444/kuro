package eu.kanade.tachiyomi.ui.kuro

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga

@Immutable
data class KuroSecretShelfState(
    val isLoading: Boolean = true,
    val isEnabled: Boolean = false,
    val isUnlocked: Boolean = false,
    val secretManga: List<LibraryManga> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val secretCategoryIds: Set<Long> = emptySet(),
    val directlyHiddenMangaIds: Set<Long> = emptySet(),
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class KuroSecretShelfViewModel(
    getLibraryManga: GetLibraryManga,
    getCategories: GetCategories,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
) : ViewModel() {

    val state: StateFlow<KuroSecretShelfState> = combine(
        getLibraryManga.subscribe().catch { emit(emptyList()) },
        getCategories.subscribe().catch { emit(emptyList()) },
        kuroSecretShelfManager.filterState,
    ) { library, categories, stealth ->
        val userCategories = categories.filterNot { it.isSystemCategory }.sortedBy { it.order }
        val secretItems = if (stealth.unlocked) {
            library
                .filter { item ->
                    item.id in stealth.secretMangaIds ||
                        item.categories.any { it in stealth.secretCategoryIds }
                }
                .distinctBy { it.id }
                .sortedBy { it.manga.title.lowercase() }
        } else {
            emptyList()
        }
        KuroSecretShelfState(
            isLoading = false,
            isEnabled = stealth.enabled,
            isUnlocked = stealth.unlocked,
            secretManga = secretItems,
            allCategories = if (stealth.unlocked) userCategories else emptyList(),
            secretCategoryIds = if (stealth.unlocked) stealth.secretCategoryIds else emptySet(),
            directlyHiddenMangaIds = if (stealth.unlocked) stealth.secretMangaIds else emptySet(),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KuroSecretShelfState())

    fun unlock() = kuroSecretShelfManager.unlock()

    fun lock() = kuroSecretShelfManager.lock()

    fun removeMangaFromSecret(mangaId: Long) {
        kuroSecretShelfManager.removeSecretMangaIds(listOf(mangaId))
    }

    fun toggleSecretCategory(categoryId: Long) {
        kuroSecretShelfManager.toggleSecretCategory(categoryId)
    }
}
