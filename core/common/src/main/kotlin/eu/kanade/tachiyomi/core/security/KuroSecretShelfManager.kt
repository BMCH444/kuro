package eu.kanade.tachiyomi.core.security

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class StealthFilterState(
    val enabled: Boolean = false,
    val unlocked: Boolean = false,
    val secretMangaIds: Set<Long> = emptySet(),
    val secretCategoryIds: Set<Long> = emptySet(),
) {
    val isActive: Boolean
        get() = enabled && !unlocked

    fun isHidden(
        mangaId: Long,
        categoryIds: Collection<Long> = emptyList(),
    ): Boolean {
        return KuroSecretShelfManager.isMangaHidden(
            mangaId = mangaId,
            categoryIds = categoryIds,
            enabled = enabled,
            unlocked = unlocked,
            secretMangaIds = secretMangaIds,
            secretCategoryIds = secretCategoryIds,
        )
    }

    fun isCategoryHidden(categoryId: Long): Boolean {
        return isActive && categoryId in secretCategoryIds
    }
}

@Inject
@SingleIn(AppScope::class)
class KuroSecretShelfManager(
    private val securityPreferences: SecurityPreferences,
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    val secretMangaIdsFlow: Flow<Set<Long>> = securityPreferences.kuroSecretMangaIds.changes()
        .map(::parseIdSet)

    val secretCategoryIdsFlow: Flow<Set<Long>> = securityPreferences.kuroSecretCategoryIds.changes()
        .map(::parseIdSet)

    val filterState: Flow<StealthFilterState> = combine(
        securityPreferences.kuroStealthShelfEnabled.changes(),
        _isUnlocked,
        secretMangaIdsFlow,
        secretCategoryIdsFlow,
    ) { enabled, unlocked, mangaIds, categoryIds ->
        StealthFilterState(
            enabled = enabled,
            unlocked = unlocked,
            secretMangaIds = mangaIds,
            secretCategoryIds = categoryIds,
        )
    }

    fun currentFilterState(): StealthFilterState {
        return StealthFilterState(
            enabled = securityPreferences.kuroStealthShelfEnabled.get(),
            unlocked = _isUnlocked.value,
            secretMangaIds = getSecretMangaIdsSnapshot(),
            secretCategoryIds = getSecretCategoryIdsSnapshot(),
        )
    }

    fun unlock() {
        _isUnlocked.value = true
    }

    fun lock() {
        _isUnlocked.value = false
    }

    fun isSecretManga(mangaId: Long): Boolean {
        return mangaId in getSecretMangaIdsSnapshot()
    }

    fun getSecretMangaIdsSnapshot(): Set<Long> {
        return parseIdSet(securityPreferences.kuroSecretMangaIds.get())
    }

    fun getSecretCategoryIdsSnapshot(): Set<Long> {
        return parseIdSet(securityPreferences.kuroSecretCategoryIds.get())
    }

    fun toggleSecretManga(mangaId: Long): Boolean {
        val current = getSecretMangaIdsSnapshot()
        return if (mangaId in current) {
            setSecretMangaIds(current - mangaId)
            false
        } else {
            setSecretMangaIds(current + mangaId)
            true
        }
    }

    fun addSecretMangaIds(ids: Collection<Long>): Int {
        if (ids.isEmpty()) return 0
        val current = getSecretMangaIdsSnapshot()
        val addedCount = ids.count { it !in current }
        if (addedCount > 0) {
            setSecretMangaIds(current + ids)
        }
        return addedCount
    }

    fun removeSecretMangaIds(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val current = getSecretMangaIdsSnapshot()
        setSecretMangaIds(current - ids.toSet())
    }

    fun setSecretMangaIds(ids: Set<Long>) {
        securityPreferences.kuroSecretMangaIds.set(ids.mapTo(LinkedHashSet()) { it.toString() })
    }

    fun toggleSecretCategory(categoryId: Long): Boolean {
        val current = getSecretCategoryIdsSnapshot()
        return if (categoryId in current) {
            setSecretCategoryIds(current - categoryId)
            false
        } else {
            setSecretCategoryIds(current + categoryId)
            true
        }
    }

    fun setSecretCategoryIds(ids: Set<Long>) {
        securityPreferences.kuroSecretCategoryIds.set(ids.mapTo(LinkedHashSet()) { it.toString() })
    }

    companion object {
        fun parseIdSet(raw: Set<String>): Set<Long> {
            return raw.mapNotNullTo(LinkedHashSet()) { it.toLongOrNull() }
        }

        fun isMangaHidden(
            mangaId: Long,
            categoryIds: Collection<Long>,
            enabled: Boolean,
            unlocked: Boolean,
            secretMangaIds: Set<Long>,
            secretCategoryIds: Set<Long>,
        ): Boolean {
            if (!enabled || unlocked) return false
            if (mangaId in secretMangaIds) return true
            return categoryIds.any { it in secretCategoryIds }
        }
    }
}
