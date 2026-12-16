package eu.kanade.domain.kuro

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mihon.core.metro.AppCoroutineScope
import java.io.File

@Serializable
data class KuroRecommendationUserData(
    val likedMangaIds: Set<Long> = emptySet(),
    val dislikedMangaIds: Set<Long> = emptySet(),
    val userRatings: Map<Long, Int> = emptyMap(),
    val shownCounts: Map<Long, Int> = emptyMap(),
    val lastShownMillis: Map<Long, Long> = emptyMap(),
)

@SingleIn(AppScope::class)
class KuroRecommendationFeedbackStore private constructor(
    private val fileProvider: () -> File,
    private val scope: CoroutineScope,
    private val json: Json,
) {

    @Inject
    constructor(
        context: Context,
        @AppCoroutineScope scope: CoroutineScope,
        json: Json,
    ) : this(
        fileProvider = { File(context.filesDir, STATE_FILE_NAME) },
        scope = scope,
        json = json,
    )

    constructor(
        stateFile: File,
        scope: CoroutineScope,
        json: Json = Json { ignoreUnknownKeys = true },
    ) : this(
        fileProvider = { stateFile },
        scope = scope,
        json = json,
    )

    private val lock = Any()
    private var mutationGen = 0L
    private val _state = MutableStateFlow(loadFromDisk())
    val state: StateFlow<KuroRecommendationUserData> = _state.asStateFlow()

    fun toggleLike(mangaId: Long) {
        updateState { current ->
            val wasLiked = mangaId in current.likedMangaIds
            val nextLikes = if (wasLiked) current.likedMangaIds - mangaId else current.likedMangaIds + mangaId
            val nextDislikes = if (wasLiked) current.dislikedMangaIds else current.dislikedMangaIds - mangaId
            current.copy(
                likedMangaIds = nextLikes,
                dislikedMangaIds = nextDislikes,
            )
        }
    }

    fun toggleDislike(mangaId: Long) {
        updateState { current ->
            val wasDisliked = mangaId in current.dislikedMangaIds
            val nextDislikes = if (wasDisliked) {
                current.dislikedMangaIds - mangaId
            } else {
                current.dislikedMangaIds + mangaId
            }
            val nextLikes = if (wasDisliked) current.likedMangaIds else current.likedMangaIds - mangaId
            current.copy(
                likedMangaIds = nextLikes,
                dislikedMangaIds = nextDislikes,
            )
        }
    }

    fun setRating(mangaId: Long, stars: Int) {
        updateState { current ->
            val clean = stars.coerceIn(0, 5)
            val updated = current.userRatings.toMutableMap()
            if (clean == 0 || updated[mangaId] == clean) {
                updated.remove(mangaId)
            } else {
                updated[mangaId] = clean
            }
            current.copy(userRatings = updated)
        }
    }

    fun recordImpressions(
        mangaIds: List<Long>,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (mangaIds.isEmpty()) return
        updateState { current ->
            val counts = current.shownCounts.toMutableMap()
            val times = current.lastShownMillis.toMutableMap()
            mangaIds.forEach { id ->
                counts[id] = (counts[id] ?: 0) + 1
                times[id] = nowMillis
            }
            current.copy(
                shownCounts = counts,
                lastShownMillis = times,
            )
        }
    }

    fun resetAll() {
        synchronized(lock) {
            // Invalidate any queued async persistence coroutines before deleting the file.
            mutationGen++
            _state.value = KuroRecommendationUserData()
            fileProvider().delete()
        }
    }

    fun getSnapshot(): KuroRecommendationUserData = _state.value

    fun replaceAll(data: KuroRecommendationUserData) {
        updateState { data }
    }

    private fun updateState(transform: (KuroRecommendationUserData) -> KuroRecommendationUserData) {
        val targetGen = synchronized(lock) {
            _state.value = transform(_state.value)
            ++mutationGen
        }
        scope.launch(Dispatchers.IO) {
            synchronized(lock) {
                if (mutationGen != targetGen) return@synchronized
                // Persist only if no newer mutation or resetAll() invalidated this snapshot.
                writeToDiskLocked(_state.value)
            }
        }
    }

    private fun loadFromDisk(): KuroRecommendationUserData {
        val file = fileProvider()
        if (!file.exists()) return KuroRecommendationUserData()
        return runCatching {
            decode(json, file.readText(Charsets.UTF_8))
        }.getOrElse { KuroRecommendationUserData() }
    }

    private fun writeToDiskLocked(value: KuroRecommendationUserData) {
        val target = fileProvider()
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.tmp")
        runCatching {
            temp.writeText(encode(json, value), Charsets.UTF_8)
            try {
                java.nio.file.Files.move(
                    temp.toPath(),
                    target.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(
                    temp.toPath(),
                    target.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                )
            }
        }.onFailure {
            temp.delete()
        }
    }

    companion object {
        private const val STATE_FILE_NAME = "kuro_recommendations_state.json"

        fun encode(json: Json, value: KuroRecommendationUserData): String {
            return json.encodeToString(value)
        }

        fun decode(json: Json, raw: String): KuroRecommendationUserData {
            if (raw.isBlank()) return KuroRecommendationUserData()
            return runCatching {
                json.decodeFromString<KuroRecommendationUserData>(raw)
            }.getOrElse { KuroRecommendationUserData() }
        }
    }
}
