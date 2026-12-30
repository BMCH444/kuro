package eu.kanade.domain.kuro

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * The popular, latest or filtered titles of one source, or of several mixed into one list where the same title shows
 * once. A source that fails is asked again on the next page while the others go on.
 */
class KuroSourceFeed<T>(
    private val sourceIds: List<Long>,
    private val titleOf: (T) -> String,
    private val loadPage: suspend (sourceId: Long, page: Int) -> Page<T>,
) {
    data class Page<T>(val items: List<T>, val hasNext: Boolean)

    data class Snapshot<T>(
        val items: List<T>,
        val hasNext: Boolean,
        /** What became of each source that was asked, null for one that answered. */
        val errors: Map<Long, Exception?>,
    )

    private val rounds = mutableListOf<LinkedHashMap<Long, List<T>>>()
    private val nextPages = sourceIds.associateWithTo(mutableMapOf()) { 1 }
    private val errors = mutableMapOf<Long, Exception?>()
    private val mutex = Mutex()

    /** Asks every source that has more for its next page, giving the list as it grows. */
    fun loadMore(): Flow<Snapshot<T>> = channelFlow {
        val askedPages = nextPages.toMap()
        val round = LinkedHashMap<Long, List<T>>()
        // Keeps the order of the sources whichever answers first
        askedPages.keys.forEach { round[it] = emptyList() }
        rounds += round
        val requests = Semaphore(PARALLEL_SOURCES)
        askedPages.forEach { (sourceId, page) ->
            launch { requests.withPermit { loadSource(sourceId, page, round) } }
        }
    }

    private suspend fun ProducerScope<Snapshot<T>>.loadSource(
        sourceId: Long,
        pageNumber: Int,
        round: LinkedHashMap<Long, List<T>>,
    ) {
        val result = try {
            Result.success(loadPage(sourceId, pageNumber))
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            Result.failure(e)
        }
        val snapshot = mutex.withLock {
            errors[sourceId] = result.exceptionOrNull() as Exception?
            result.onSuccess { page ->
                round[sourceId] = page.items
                if (page.hasNext) nextPages[sourceId] = pageNumber + 1 else nextPages -= sourceId
            }
            Snapshot(items = mix(), hasNext = nextPages.isNotEmpty(), errors = errors.toMap())
        }
        send(snapshot)
    }

    private fun mix(): List<T> {
        return KuroGenreResults.merge(rounds.map { it.values.toList() }, titleOf).map { it.first() }
    }
}

private const val PARALLEL_SOURCES = 5
