package eu.kanade.domain.kuro

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class KuroVaultHomeLayout(
    val sectionOrder: List<String> = emptyList(),
    val hiddenSections: List<String> = emptyList(),
    val displayMode: String = KuroHomeDisplayMode.GRID.name,
    val coverSize: String = KuroCoverSize.MEDIUM.name,
)

@Serializable
data class KuroVaultReadingGoals(
    val dailyChapters: Int = 5,
    val weeklyChapters: Int = 25,
    val dailyMinutes: Int = 30,
)

@Serializable
data class KuroVaultFeatureFlags(
    val releaseRadarEnabled: Boolean = true,
    val momentsEnabled: Boolean = true,
    val moodShelvesEnabled: Boolean = true,
    val rouletteEnabled: Boolean = true,
)

@Serializable
data class KuroVaultPayload(
    val schemaVersion: Int = KuroVaultManager.CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = 0L,
    val appVersion: String = "",
    val homeLayout: KuroVaultHomeLayout? = null,
    val customReaderPresets: List<KuroReaderPreset> = emptyList(),
    val savedGenreSearches: List<KuroSavedGenreSearch> = emptyList(),
    val upNextQueueIds: List<Long> = emptyList(),
    val pageBookmarks: List<KuroPageBookmark> = emptyList(),
    val readingSessions: List<KuroReadingSession> = emptyList(),
    val readingGoals: KuroVaultReadingGoals? = null,
    val recommendationFeedback: KuroRecommendationUserData? = null,
    val moments: List<KuroMoment> = emptyList(),
    val featureFlags: KuroVaultFeatureFlags? = null,
    val includeSecretShelf: Boolean = false,
    val secretMangaIds: List<Long> = emptyList(),
    val secretCategoryIds: List<Long> = emptyList(),
)

@Immutable
data class KuroVaultRestoreSummary(
    val presetsCount: Int,
    val savedSearchesCount: Int,
    val upNextCount: Int,
    val momentsCount: Int,
    val sessionsCount: Int,
    val bookmarksCount: Int,
    val restoredSecretShelf: Boolean,
)

@Inject
@SingleIn(AppScope::class)
class KuroVaultManager(
    private val kuroHomePreferences: KuroHomePreferences,
    private val kuroReaderPresetStore: KuroReaderPresetStore,
    private val kuroSavedGenreSearchStore: KuroSavedGenreSearchStore,
    private val kuroUpNextQueueStore: KuroUpNextQueueStore,
    private val kuroPageBookmarkStore: KuroPageBookmarkStore,
    private val kuroReadingSessionStore: KuroReadingSessionStore,
    private val kuroStatsPreferences: KuroStatsPreferences,
    private val kuroRecommendationFeedbackStore: KuroRecommendationFeedbackStore,
    private val kuroMomentsStore: KuroMomentsStore,
    private val kuroFeaturePreferences: KuroFeaturePreferences,
    private val kuroSecretShelfManager: KuroSecretShelfManager,
    json: Json,
) {
    private val vaultJson = Json(json) {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    suspend fun buildPayload(
        includeSecretShelf: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
        appVersion: String = BuildConfig.VERSION_NAME,
    ): KuroVaultPayload {
        val homeLayout = KuroVaultHomeLayout(
            sectionOrder = kuroHomePreferences.sectionOrder.get().map { it.name },
            hiddenSections = kuroHomePreferences.hiddenSections.get().map { it.name },
            displayMode = kuroHomePreferences.displayMode.get().name,
            coverSize = kuroHomePreferences.coverSize.get().name,
        )
        val goals = KuroVaultReadingGoals(
            dailyChapters = kuroStatsPreferences.dailyChapterGoal.get(),
            weeklyChapters = kuroStatsPreferences.weeklyChapterGoal.get(),
            dailyMinutes = kuroStatsPreferences.dailyMinutesGoal.get(),
        )
        val featureFlags = KuroVaultFeatureFlags(
            releaseRadarEnabled = kuroFeaturePreferences.releaseRadarEnabled.get(),
            momentsEnabled = kuroFeaturePreferences.momentsEnabled.get(),
            moodShelvesEnabled = kuroFeaturePreferences.moodShelvesEnabled.get(),
            rouletteEnabled = kuroFeaturePreferences.rouletteEnabled.get(),
        )
        val sessions = kuroReadingSessionStore.getAllSnapshot()
        return KuroVaultPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAt = nowMillis,
            appVersion = appVersion,
            homeLayout = homeLayout,
            customReaderPresets = kuroReaderPresetStore.getAllSnapshot(),
            savedGenreSearches = kuroSavedGenreSearchStore.getAllSnapshot(),
            upNextQueueIds = kuroUpNextQueueStore.getAllSnapshot(),
            pageBookmarks = kuroPageBookmarkStore.getAllSnapshot(),
            readingSessions = sessions,
            readingGoals = goals,
            recommendationFeedback = kuroRecommendationFeedbackStore.getSnapshot(),
            moments = kuroMomentsStore.getAllSnapshot(),
            featureFlags = featureFlags,
            includeSecretShelf = includeSecretShelf,
            secretMangaIds = if (includeSecretShelf) {
                kuroSecretShelfManager.getSecretMangaIdsSnapshot().toList()
            } else {
                emptyList()
            },
            secretCategoryIds = if (includeSecretShelf) {
                kuroSecretShelfManager.getSecretCategoryIdsSnapshot().toList()
            } else {
                emptyList()
            },
        )
    }

    suspend fun applyPayload(payload: KuroVaultPayload): KuroVaultRestoreSummary {
        payload.homeLayout?.let { layout ->
            if (layout.sectionOrder.isNotEmpty()) {
                kuroHomePreferences.sectionOrder.set(
                    KuroHomePreferences.deserializeSectionOrder(layout.sectionOrder.joinToString(",")),
                )
            }
            kuroHomePreferences.hiddenSections.set(
                KuroHomePreferences.deserializeHiddenSections(layout.hiddenSections.joinToString(",")),
            )
            KuroHomeDisplayMode.entries.firstOrNull { it.name == layout.displayMode }?.let {
                kuroHomePreferences.displayMode.set(it)
            }
            KuroCoverSize.entries.firstOrNull { it.name == layout.coverSize }?.let {
                kuroHomePreferences.coverSize.set(it)
            }
        }

        val presets = payload.customReaderPresets.filterNot { it.isBuiltIn }
        kuroReaderPresetStore.replaceAll(presets)

        kuroSavedGenreSearchStore.replaceAll(payload.savedGenreSearches)
        kuroUpNextQueueStore.replaceAll(payload.upNextQueueIds)
        kuroPageBookmarkStore.replaceAll(payload.pageBookmarks)
        kuroReadingSessionStore.replaceAll(payload.readingSessions)

        payload.readingGoals?.let { goals ->
            kuroStatsPreferences.dailyChapterGoal.set(goals.dailyChapters.coerceAtLeast(1))
            kuroStatsPreferences.weeklyChapterGoal.set(goals.weeklyChapters.coerceAtLeast(1))
            kuroStatsPreferences.dailyMinutesGoal.set(goals.dailyMinutes.coerceAtLeast(5))
        }

        payload.recommendationFeedback?.let { feedback ->
            kuroRecommendationFeedbackStore.replaceAll(feedback)
        }

        kuroMomentsStore.replaceAll(payload.moments)

        payload.featureFlags?.let { flags ->
            kuroFeaturePreferences.releaseRadarEnabled.set(flags.releaseRadarEnabled)
            kuroFeaturePreferences.momentsEnabled.set(flags.momentsEnabled)
            kuroFeaturePreferences.moodShelvesEnabled.set(flags.moodShelvesEnabled)
            kuroFeaturePreferences.rouletteEnabled.set(flags.rouletteEnabled)
        }

        if (payload.includeSecretShelf) {
            kuroSecretShelfManager.setSecretMangaIds(payload.secretMangaIds.toSet())
            kuroSecretShelfManager.setSecretCategoryIds(payload.secretCategoryIds.toSet())
        }

        return KuroVaultRestoreSummary(
            presetsCount = presets.size,
            savedSearchesCount = payload.savedGenreSearches.size,
            upNextCount = payload.upNextQueueIds.distinct().size,
            momentsCount = payload.moments.size,
            sessionsCount = payload.readingSessions.size,
            bookmarksCount = payload.pageBookmarks.size,
            restoredSecretShelf = payload.includeSecretShelf,
        )
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        includeSecretShelf: Boolean,
    ): Result<KuroVaultPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildPayload(includeSecretShelf = includeSecretShelf)
            val encoded = encode(vaultJson, payload)
            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Cannot open output stream")
            out.use { stream ->
                stream.write(encoded.encodeToByteArray())
            }
            payload
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
    ): Result<KuroVaultRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().decodeToString()
            } ?: error("Cannot open input stream")
            val payload = decode(vaultJson, raw) ?: error("Invalid Kuro Vault JSON")
            applyPayload(payload)
        }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1

        fun encode(json: Json, payload: KuroVaultPayload): String {
            return json.encodeToString(payload)
        }

        fun decode(json: Json, raw: String): KuroVaultPayload? {
            if (raw.isBlank()) return null
            return runCatching {
                json.decodeFromString<KuroVaultPayload>(raw)
            }.getOrNull()?.takeIf { it.schemaVersion >= 1 }
        }
    }
}
