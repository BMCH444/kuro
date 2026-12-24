package eu.kanade.domain.kuro

import android.content.Context
import android.util.AtomicFile
import androidx.core.util.writeBytes
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Instant

@Serializable
data class KuroReadingSession(
    val mangaId: Long,
    val chapterId: Long,
    val timestampMillis: Long,
    val durationMillis: Long,
    val chapterCompleted: Boolean = false,
)

internal fun List<KuroReadingSession>.countFinishedOnDayOf(
    now: Instant,
    timeZone: TimeZone = TimeZone.currentSystemDefault(),
): Int {
    val startOfDay = now.toLocalDateTime(timeZone).date.atStartOfDayIn(timeZone).toEpochMilliseconds()
    return count { it.chapterCompleted && it.timestampMillis >= startOfDay }
}

@Inject
@SingleIn(AppScope::class)
class KuroReadingSessionStore(
    private val context: Context,
    @AppCoroutineScope private val scope: CoroutineScope,
    private val json: Json,
) {

    private val fileMutex = Mutex()
    private val sessionsFile: File by lazy { File(context.filesDir, SESSIONS_FILE_NAME) }
    private var loaded = false

    private val _sessions = MutableStateFlow<List<KuroReadingSession>>(emptyList())
    val sessions: StateFlow<List<KuroReadingSession>> = _sessions.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            fileMutex.withLock {
                ensureLoadedLocked()
            }
        }
    }

    fun chaptersFinishedToday(): Flow<Int> = sessions.map { it.countFinishedOnDayOf(Clock.System.now()) }

    fun recordSession(
        mangaId: Long,
        chapterId: Long,
        durationMillis: Long,
        chapterCompleted: Boolean,
        timestampMillis: Long = System.currentTimeMillis(),
    ) {
        if (durationMillis <= 0L && !chapterCompleted) return
        val entry = KuroReadingSession(
            mangaId = mangaId,
            chapterId = chapterId,
            timestampMillis = timestampMillis,
            durationMillis = durationMillis.coerceAtLeast(0L),
            chapterCompleted = chapterCompleted,
        )
        scope.launch(Dispatchers.IO) {
            fileMutex.withLock {
                ensureLoadedLocked()
                if (!loaded) return@withLock
                val updated = (_sessions.value + entry).let { list ->
                    if (list.size > MAX_SESSIONS) list.takeLast(MAX_SESSIONS) else list
                }
                writeLocked(updated)
                _sessions.value = updated
            }
        }
    }

    suspend fun clearSessions() {
        fileMutex.withLock {
            loaded = true
            writeLocked(emptyList())
            _sessions.value = emptyList()
        }
    }

    suspend fun getAllSnapshot(): List<KuroReadingSession> {
        return fileMutex.withLock {
            ensureLoadedLocked()
            _sessions.value
        }
    }

    suspend fun replaceAll(list: List<KuroReadingSession>) {
        val trimmed = if (list.size > MAX_SESSIONS) list.takeLast(MAX_SESSIONS) else list
        fileMutex.withLock {
            loaded = true
            writeLocked(trimmed)
            _sessions.value = trimmed
        }
    }

    private fun ensureLoadedLocked() {
        if (loaded) return
        // No exists() pre-check: AtomicFile also recovers from its backup/new files after an interrupted write.
        val raw = try {
            AtomicFile(sessionsFile).openRead().use { it.readBytes().decodeToString() }
        } catch (_: FileNotFoundException) {
            ""
        } catch (e: IOException) {
            // Left unloaded, so the sessions that couldn't be read aren't overwritten
            logcat(LogPriority.ERROR, e) { "Failed to read Kuro reading sessions" }
            return
        }
        val sessions = decodeOrNull(json, raw)
        if (sessions == null) {
            logcat(LogPriority.ERROR) { "Kuro reading sessions are corrupt, keeping a copy" }
            sessionsFile.copyTo(File(sessionsFile.parentFile, "$SESSIONS_FILE_NAME.corrupt"), overwrite = true)
        }
        _sessions.value = sessions.orEmpty()
        loaded = true
    }

    private fun writeLocked(list: List<KuroReadingSession>) {
        runCatching {
            sessionsFile.parentFile?.mkdirs()
            val encoded = encode(json, list).encodeToByteArray()
            AtomicFile(sessionsFile).writeBytes(encoded)
        }.onFailure { e ->
            logcat(LogPriority.ERROR, e) { "Failed to write Kuro reading sessions" }
        }
    }

    companion object {
        private const val SESSIONS_FILE_NAME = "kuro_reading_sessions_v1.json"
        private const val MAX_SESSIONS = 20_000

        fun encode(json: Json, list: List<KuroReadingSession>): String {
            return json.encodeToString(list)
        }

        fun decode(json: Json, raw: String): List<KuroReadingSession> {
            return decodeOrNull(json, raw).orEmpty()
        }

        private fun decodeOrNull(json: Json, raw: String): List<KuroReadingSession>? {
            if (raw.isBlank()) return emptyList()
            return runCatching { json.decodeFromString<List<KuroReadingSession>>(raw) }.getOrNull()
        }
    }
}
