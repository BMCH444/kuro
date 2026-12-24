package eu.kanade.domain.kuro

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import tachiyomi.domain.manga.interactor.GetLibraryManga
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream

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
    val format: String = "",
    val schemaVersion: Int = 0,
    val exportedAt: Long = 0L,
    val appVersion: String = "",
    val homeLayout: KuroVaultHomeLayout? = null,
    val customReaderPresets: List<KuroReaderPreset>? = null,
    val savedGenreSearches: List<KuroSavedGenreSearch>? = null,
    val upNextQueueIds: List<Long>? = null,
    val pageBookmarks: List<KuroPageBookmark>? = null,
    val readingSessions: List<KuroReadingSession>? = null,
    val readingGoals: KuroVaultReadingGoals? = null,
    val recommendationFeedback: KuroRecommendationUserData? = null,
    val moments: List<KuroMoment>? = null,
    val featureFlags: KuroVaultFeatureFlags? = null,
    val includeSecretShelf: Boolean = false,
    val secretMangaIds: List<Long> = emptyList(),
    val secretCategoryIds: List<Long> = emptyList(),
    val entryRefs: KuroEntryRefs? = null,
)

private fun KuroVaultPayload.mapIds(mapping: KuroIdMapping): KuroVaultPayload = copy(
    upNextQueueIds = upNextQueueIds?.let(mapping::mapMangaIds),
    pageBookmarks = pageBookmarks?.let(mapping::mapBookmarks),
    readingSessions = readingSessions?.let(mapping::mapSessions),
    recommendationFeedback = recommendationFeedback?.let(mapping::mapFeedback),
    moments = moments?.let(mapping::mapMoments),
    secretMangaIds = mapping.mapMangaIds(secretMangaIds),
    secretCategoryIds = secretCategoryIds.mapNotNull(mapping.categories::get),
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
    private val securityPreferences: SecurityPreferences,
    private val getLibraryManga: GetLibraryManga,
    private val entryRefResolver: KuroEntryRefResolver,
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

        val hiddenIds = if (includeSecretShelf) {
            emptySet()
        } else {
            kuroSecretShelfManager.secretMangaIds(getLibraryManga)
        }
        val rawUpNext = kuroUpNextQueueStore.getAllSnapshot()
        val rawBookmarks = kuroPageBookmarkStore.getAllSnapshot()
        val rawSessions = kuroReadingSessionStore.getAllSnapshot()
        val rawMoments = kuroMomentsStore.getAllSnapshot()
        val rawFeedback = kuroRecommendationFeedbackStore.getSnapshot()

        val upNext = if (hiddenIds.isEmpty()) rawUpNext else rawUpNext.filterNot { it in hiddenIds }
        val bookmarks = if (hiddenIds.isEmpty()) rawBookmarks else rawBookmarks.filterNot { it.mangaId in hiddenIds }
        val sessions = if (hiddenIds.isEmpty()) rawSessions else rawSessions.filterNot { it.mangaId in hiddenIds }
        val moments = if (hiddenIds.isEmpty()) rawMoments else rawMoments.filterNot { it.mangaId in hiddenIds }
        val feedback = if (hiddenIds.isEmpty()) {
            rawFeedback
        } else {
            rawFeedback.copy(
                likedMangaIds = rawFeedback.likedMangaIds - hiddenIds,
                dislikedMangaIds = rawFeedback.dislikedMangaIds - hiddenIds,
                userRatings = rawFeedback.userRatings.filterKeys { it !in hiddenIds },
                shownCounts = rawFeedback.shownCounts.filterKeys { it !in hiddenIds },
                lastShownMillis = rawFeedback.lastShownMillis.filterKeys { it !in hiddenIds },
            )
        }

        val secretMangaIds = if (includeSecretShelf) {
            kuroSecretShelfManager.getSecretMangaIdsSnapshot()
        } else {
            emptySet()
        }
        val secretCategoryIds = if (includeSecretShelf) {
            kuroSecretShelfManager.getSecretCategoryIdsSnapshot()
        } else {
            emptySet()
        }

        return KuroVaultPayload(
            format = FORMAT_MARKER,
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAt = nowMillis,
            appVersion = appVersion,
            homeLayout = homeLayout,
            customReaderPresets = kuroReaderPresetStore.getAllSnapshot(),
            savedGenreSearches = kuroSavedGenreSearchStore.getAllSnapshot(),
            upNextQueueIds = upNext,
            pageBookmarks = bookmarks,
            readingSessions = sessions,
            readingGoals = goals,
            recommendationFeedback = feedback,
            moments = moments,
            featureFlags = featureFlags,
            includeSecretShelf = includeSecretShelf,
            secretMangaIds = secretMangaIds.toList(),
            secretCategoryIds = secretCategoryIds.toList(),
            entryRefs = entryRefResolver.describe(
                mangaIds = buildSet {
                    addAll(upNext)
                    bookmarks.mapTo(this) { it.mangaId }
                    sessions.mapTo(this) { it.mangaId }
                    moments.mapTo(this) { it.mangaId }
                    addAll(feedback.likedMangaIds)
                    addAll(feedback.dislikedMangaIds)
                    addAll(feedback.userRatings.keys)
                    addAll(feedback.shownCounts.keys)
                    addAll(secretMangaIds)
                },
                chapterIds = buildSet {
                    bookmarks.mapTo(this) { it.chapterId }
                    sessions.mapTo(this) { it.chapterId }
                    moments.mapTo(this) { it.chapterId }
                },
                categoryIds = secretCategoryIds,
            ),
        )
    }

    suspend fun applyPayload(
        exportedPayload: KuroVaultPayload,
        allowSecretShelfRestore: Boolean = false,
    ): KuroVaultRestoreSummary {
        // Payloads made before the refs were added only have the ids
        val payload = exportedPayload.entryRefs
            ?.let { exportedPayload.mapIds(entryRefResolver.resolve(it)) }
            ?: exportedPayload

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

        val presets = payload.customReaderPresets?.filterNot { it.isBuiltIn }
        presets?.let { kuroReaderPresetStore.replaceAll(it) }
        payload.savedGenreSearches?.let { kuroSavedGenreSearchStore.replaceAll(it) }
        payload.upNextQueueIds?.let { kuroUpNextQueueStore.replaceAll(it) }
        payload.pageBookmarks?.let { kuroPageBookmarkStore.replaceAll(it) }
        payload.readingSessions?.let { kuroReadingSessionStore.replaceAll(it) }

        payload.readingGoals?.let { goals ->
            kuroStatsPreferences.dailyChapterGoal.set(goals.dailyChapters.coerceAtLeast(1))
            kuroStatsPreferences.weeklyChapterGoal.set(goals.weeklyChapters.coerceAtLeast(1))
            kuroStatsPreferences.dailyMinutesGoal.set(goals.dailyMinutes.coerceAtLeast(5))
        }

        payload.recommendationFeedback?.let { feedback ->
            kuroRecommendationFeedbackStore.replaceAll(feedback)
        }

        payload.moments?.let { kuroMomentsStore.replaceAll(it) }

        payload.featureFlags?.let { flags ->
            kuroFeaturePreferences.releaseRadarEnabled.set(flags.releaseRadarEnabled)
            kuroFeaturePreferences.momentsEnabled.set(flags.momentsEnabled)
            kuroFeaturePreferences.moodShelvesEnabled.set(flags.moodShelvesEnabled)
            kuroFeaturePreferences.rouletteEnabled.set(flags.rouletteEnabled)
        }

        val restoreSecret = payload.includeSecretShelf && allowSecretShelfRestore
        if (restoreSecret) {
            kuroSecretShelfManager.setSecretMangaIds(payload.secretMangaIds.toSet())
            kuroSecretShelfManager.setSecretCategoryIds(payload.secretCategoryIds.toSet())
            if (payload.secretMangaIds.isNotEmpty() || payload.secretCategoryIds.isNotEmpty()) {
                securityPreferences.kuroStealthShelfEnabled.set(true)
            }
        }

        return KuroVaultRestoreSummary(
            presetsCount = presets?.size ?: 0,
            savedSearchesCount = payload.savedGenreSearches?.size ?: 0,
            upNextCount = payload.upNextQueueIds?.distinct()?.size ?: 0,
            momentsCount = payload.moments?.size ?: 0,
            sessionsCount = payload.readingSessions?.size ?: 0,
            bookmarksCount = payload.pageBookmarks?.size ?: 0,
            restoredSecretShelf = restoreSecret,
        )
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        includeSecretShelf: Boolean,
    ): Result<KuroVaultPayload> = withContext(Dispatchers.IO) {
        try {
            val payload = buildPayload(includeSecretShelf = includeSecretShelf)
            val encoded = encode(vaultJson, payload)
            val out = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri, "w")
                ?: error("Cannot open output stream")
            out.use { stream ->
                if (stream is FileOutputStream) {
                    runCatching { stream.channel.truncate(0L) }
                }
                stream.write(encoded.encodeToByteArray())
                stream.flush()
            }
            Result.success(payload)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun inspectUriForSecretShelf(
        context: Context,
        uri: Uri,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val raw = readBoundedText(context, uri)
            val payload = decode(vaultJson, raw) ?: error("Invalid Kuro Vault JSON")
            Result.success(payload.includeSecretShelf)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        allowSecretShelfRestore: Boolean = false,
    ): Result<KuroVaultRestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val raw = readBoundedText(context, uri)
            val payload = decode(vaultJson, raw) ?: error("Invalid Kuro Vault JSON")
            val summary = applyPayload(
                exportedPayload = payload,
                allowSecretShelfRestore = allowSecretShelfRestore,
            )
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun readBoundedText(context: Context, uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: error("Cannot open input stream")
        return stream.use { input ->
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > MAX_IMPORT_BYTES) {
                    error("Backup file exceeds maximum size")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray().decodeToString()
        }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val FORMAT_MARKER = "kuro_vault"
        private const val MAX_IMPORT_BYTES = 16 * 1024 * 1024

        private val LEGACY_VAULT_KEYS = setOf(
            "homeLayout",
            "customReaderPresets",
            "savedGenreSearches",
            "upNextQueueIds",
            "pageBookmarks",
            "readingSessions",
            "readingGoals",
            "recommendationFeedback",
            "moments",
            "featureFlags",
            "includeSecretShelf",
        )

        fun encode(json: Json, payload: KuroVaultPayload): String {
            return json.encodeToString(payload)
        }

        fun decode(json: Json, raw: String): KuroVaultPayload? {
            if (raw.isBlank()) return null
            return runCatching {
                val element = json.parseToJsonElement(raw) as? JsonObject ?: return@runCatching null
                val format = element["format"]?.jsonPrimitive?.contentOrNull
                val hasMarker = format == FORMAT_MARKER
                val hasLegacySignature = "schemaVersion" in element &&
                    LEGACY_VAULT_KEYS.any { it in element }
                if (!hasMarker && !hasLegacySignature) return@runCatching null

                val payload = json.decodeFromString<KuroVaultPayload>(raw)
                payload.takeIf { it.schemaVersion in 1..CURRENT_SCHEMA_VERSION }
            }.getOrNull()
        }
    }
}
