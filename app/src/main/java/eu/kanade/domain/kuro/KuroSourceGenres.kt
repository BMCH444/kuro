package eu.kanade.domain.kuro

import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** A genre that is not among [KURO_GENRES] but that sources offer. */
data class KuroSourceGenre(val label: String, val siteCount: Int)

/** Gathers the genres that the sources themselves offer, so the choice grows with every source added. */
@Inject
class KuroSourceGenres(
    private val searchableSources: KuroSearchableSources,
) {
    suspend fun await(): List<KuroSourceGenre> = coroutineScope {
        val dispatcher = Dispatchers.IO.limitedParallelism(PARALLEL_SOURCES)
        // One site can be there several times, once for each of its languages
        val labelsBySite = searchableSources.get()
            .groupBy { it.name }
            .values
            .map { sources -> async(dispatcher) { sources.flatMap(::labelsOf) } }
            .awaitAll()
        merge(labelsBySite)
    }

    private fun labelsOf(source: Source): List<String> {
        return try {
            KuroCrossSourceGenreMatcher.genreLabels(source.getFilterList())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.WARN, e) { "Failed to read the genres of ${source.name}" }
            emptyList()
        }
    }

    companion object {
        private const val PARALLEL_SOURCES = 4
        private const val MIN_SITES = 2
        private val NAME_LENGTH = 3..30

        // Not genres, or not for everyone to come across
        private val LEFT_OUT = listOf(
            "all", "any", "none", "other", "others", "unknown", "manga", "manhwa manga", "الكل", "اخرى", "غير معروف",
            "مانجا", "todos", "tous", "adult", "adults only", "mature", "hentai", "ecchi", "smut", "erotica", "nsfw",
            "pornographic", "sexual violence", "gore", "incest", "loli", "lolicon", "shota", "shotacon", "18",
            "للكبار", "للبالغين", "بالغين", "ناضج", "ايتشي", "اتشي", "هنتاي", "سمات", "جنسي", "دموي",
        ).mapTo(HashSet(), String::genreKey)

        /** Keeps what at least two sites agree on, so that one site's odd label doesn't count as a genre. */
        fun merge(labelsBySite: List<List<String>>): List<KuroSourceGenre> {
            val sitesNeeded = minOf(MIN_SITES, labelsBySite.size)
            return labelsBySite
                .flatMap { labels -> labels.map(String::trim).distinctBy(String::genreKey) }
                .filter { it.length in NAME_LENGTH && it.any(Char::isLetter) }
                .filter { it.genreKey() !in LEFT_OUT && KuroCrossSourceGenreMatcher.resolveCanonicalId(it) == null }
                .groupBy(String::genreKey)
                .values
                .filter { it.size >= sitesNeeded }
                .map { spellings ->
                    val usualSpelling = spellings.groupingBy { it }.eachCount().maxBy { it.value }.key
                    KuroSourceGenre(label = usualSpelling, siteCount = spellings.size)
                }
                .sortedWith(compareByDescending(KuroSourceGenre::siteCount).thenBy(KuroSourceGenre::label))
        }
    }
}
