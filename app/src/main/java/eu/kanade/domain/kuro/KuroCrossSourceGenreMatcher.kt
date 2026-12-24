package eu.kanade.domain.kuro

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

enum class KuroGenreStatusFilter {
    ANY,
    ONGOING,
    COMPLETED,
}

enum class KuroGenreOrder {
    SOURCE_DEFAULT,
    POPULAR,
    LATEST,
    TOP_RATED,
}

enum class KuroGenreChipState {
    OFF,
    INCLUDE,
    EXCLUDE,
}

data class KuroFilterMatchResult(
    val matchedIncluded: Set<String>,
    val matchedExcluded: Set<String>,
    val matchedStatus: Boolean,
) {
    val hasNativeMatch: Boolean
        get() = matchedIncluded.isNotEmpty() || matchedExcluded.isNotEmpty() || matchedStatus
}

/** Finds the genres asked for among the filters of any source, whatever its language and spelling. */
object KuroCrossSourceGenreMatcher {

    private val genresById = KURO_GENRES.associateBy { it.id }
    private val genreIdsByKey = KURO_GENRES
        .flatMap { genre -> genre.aliasKeys.map { it to genre.id } }
        .toMap()

    fun resolveCanonicalId(rawTag: String): String? = genreIdsByKey[rawTag.genreKey()]

    /** The genres that a title's own [labels] stand for. */
    fun resolveCanonicalIds(labels: List<String>): Set<String> {
        return labels.flatMapTo(LinkedHashSet()) { label ->
            resolveCanonicalId(label)?.let(::listOf) ?: label.genreParts().mapNotNull(::resolveCanonicalId)
        }
    }

    fun normalizeToken(raw: String): String = normalizeGenreLabel(raw)

    /** Whether any of [labels], as a source names them, is one of [genres]. */
    fun containsAny(labels: List<String>, genres: Set<String>): Boolean = genres.any { labels.hasGenre(it) }

    /** Whether every one of [genres] is among [labels], as a source names them. */
    fun containsAll(labels: List<String>, genres: Set<String>): Boolean = genres.all { labels.hasGenre(it) }

    private fun List<String>.hasGenre(genre: String): Boolean {
        val keys = keysOf(genre)
        return any { label -> rankOf(label, keys) != null }
    }

    /**
     * Sets [filters] to look for the genres. Each genre picks the one option that names it best, as picking every
     * option close to it would leave sources that want all of them at once with nothing to show.
     */
    fun applyGenresToFilterList(
        filters: FilterList,
        includedGenres: Set<String>,
        excludedGenres: Set<String>,
        statusFilter: KuroGenreStatusFilter = KuroGenreStatusFilter.ANY,
    ): KuroFilterMatchResult {
        val options = filters.flatMap { it.options() }
        val (statusOptions, genreOptions) = options.partition { it.isStatus }

        fun choose(genre: String, choice: Choice): Boolean {
            val keys = keysOf(genre)
            return genreOptions
                .mapNotNull { option -> rankOf(option.label, keys)?.let { rank -> rank to option } }
                .sortedBy { (rank, _) -> rank }
                .any { (_, option) -> option.choose(choice) }
        }

        val matchedIncluded = includedGenres.filterTo(LinkedHashSet()) { choose(it, Choice.Include) }
        val matchedExcluded = excludedGenres.filterTo(LinkedHashSet()) { choose(it, Choice.Exclude) }
        val statusWords = when (statusFilter) {
            KuroGenreStatusFilter.ANY -> emptySet()
            KuroGenreStatusFilter.ONGOING -> ONGOING_WORDS
            KuroGenreStatusFilter.COMPLETED -> COMPLETED_WORDS
        }
        val matchedStatus =
            statusOptions.any { it.label.hasWord(statusWords) && it.choose(Choice.Include) } ||
                genreOptions.any { normalizeToken(it.label) in statusWords && it.choose(Choice.Include) }

        if (matchedIncluded.size > 1) filters.forEach { it.requireEveryGenre() }
        return KuroFilterMatchResult(matchedIncluded, matchedExcluded, matchedStatus)
    }

    /** Sorts by [order] where the source allows it. */
    fun applyOrder(filters: List<Filter<*>>, order: KuroGenreOrder) {
        val words = when (order) {
            KuroGenreOrder.SOURCE_DEFAULT -> return
            KuroGenreOrder.POPULAR -> POPULAR_WORDS
            KuroGenreOrder.LATEST -> LATEST_WORDS
            KuroGenreOrder.TOP_RATED -> RATING_WORDS
        }
        filters.forEach { filter ->
            when (filter) {
                is Filter.Group<*> -> applyOrder(filter.state.filterIsInstance<Filter<*>>(), order)
                is Filter.Sort -> {
                    val index = filter.values.indexOfFirst { it.hasWord(words) }
                    if (index >= 0) filter.state = Filter.Sort.Selection(index, ascending = false)
                }
                is Filter.Select<*> -> if (filter.name.hasWord(ORDER_WORDS)) {
                    val index = filter.values.indexOfFirst { it.toString().hasWord(words) }
                    if (index >= 0) filter.state = index
                }
                else -> Unit
            }
        }
    }

    /** What the source calls its genres, leaving out the lists that hold something else, like years or languages. */
    fun genreLabels(filters: FilterList): List<String> {
        val (groups, ungrouped) = filters.partition { it is Filter.Group<*> }
        val lists = groups.filterIsInstance<Filter.Group<*>>().flatMap { group ->
            val (nested, plain) = group.state.filterIsInstance<Filter<*>>().partition { it is Filter.Select<*> }
            nested.map { OptionList(it.name, it.options()) } +
                OptionList(group.name, plain.flatMap { it.options(isStatus = group.name.hasWord(STATUS_WORDS)) })
        } + ungrouped.map { OptionList(it.name, it.options()) }

        return lists
            .filter { list -> list.options.none { it.isStatus } && list.isAboutGenres() }
            .flatMap { list -> list.options.map { it.label } }
            .distinct()
    }

    private class OptionList(val name: String, val options: List<FilterOption>)

    private fun OptionList.isAboutGenres(): Boolean {
        return name.hasWord(GENRE_WORDS) ||
            options.count { resolveCanonicalId(it.label) != null } >= KNOWN_GENRES_IN_A_GENRE_LIST
    }

    private fun keysOf(genre: String): List<String> {
        val known = genresById[genre] ?: genresById[resolveCanonicalId(genre)]
        return known?.aliasKeys?.toList() ?: listOf(genre.genreKey()).filter { it.isNotEmpty() }
    }

    /** How well [label] names the genre spelled as [keys], the lower the better, or null when it is another genre. */
    private fun rankOf(label: String, keys: List<String>): Int? {
        val wholeRank = keys.indexOf(label.genreKey())
        if (wholeRank >= 0) return wholeRank
        val partRank = label.genreParts().map { keys.indexOf(it.genreKey()) }.filter { it >= 0 }.minOrNull()
        return partRank?.let { it + keys.size }
    }

    private enum class Choice { Include, Exclude }

    /** One thing a source lets its catalogue be narrowed down to. [choose] tells whether the filter allowed it. */
    private class FilterOption(
        val label: String,
        val isStatus: Boolean,
        val choose: (Choice) -> Boolean,
    )

    private fun Filter<*>.options(isStatus: Boolean = false, isExclusion: Boolean = false): List<FilterOption> {
        val isStatusFilter = isStatus || name.hasWord(STATUS_WORDS)
        val isExclusionFilter = isExclusion || name.hasWord(EXCLUSION_WORDS)
        val onlyChoice = if (isExclusionFilter) Choice.Exclude else Choice.Include
        return when (this) {
            is Filter.Group<*> ->
                state
                    .filterIsInstance<Filter<*>>()
                    .flatMap { it.options(isStatusFilter, isExclusionFilter) }
            is Filter.CheckBox -> listOf(
                FilterOption(name, isStatus) { choice ->
                    (choice == onlyChoice).also { isAllowed -> if (isAllowed) state = true }
                },
            )
            is Filter.TriState -> listOf(
                FilterOption(name, isStatus) { choice ->
                    val wanted = when (choice) {
                        Choice.Include -> Filter.TriState.STATE_INCLUDE
                        Choice.Exclude -> Filter.TriState.STATE_EXCLUDE
                    }
                    if (isIgnored()) state = wanted
                    state == wanted
                },
            )
            is Filter.Select<*> -> {
                var chosenIndex: Int? = null
                values.mapIndexed { index, value ->
                    FilterOption(value.toString(), isStatusFilter) { choice ->
                        val isAllowed = choice == onlyChoice && (chosenIndex == null || chosenIndex == index)
                        if (isAllowed) {
                            chosenIndex = index
                            state = index
                        }
                        isAllowed
                    }
                }
            }
            else -> emptyList()
        }
    }

    /** Some sources ask whether a title needs all the genres or any of them. */
    private fun Filter<*>.requireEveryGenre() {
        when (this) {
            is Filter.Group<*> -> state.filterIsInstance<Filter<*>>().forEach { it.requireEveryGenre() }
            is Filter.Select<*> -> {
                val choices = values.map { normalizeToken(it.toString()) }
                val everyIndex = choices.indexOf("and")
                if (everyIndex >= 0 && "or" in choices && !name.hasWord(EXCLUSION_WORDS)) state = everyIndex
            }
            else -> Unit
        }
    }

    private fun String.hasWord(words: Set<String>): Boolean = normalizeToken(this).split(' ').any { it in words }

    private val ONGOING_WORDS =
        setOf("ongoing", "publishing", "releasing", "مستمر", "مستمره", "cours", "emision", "andamento", "berjalan")
    private val COMPLETED_WORDS =
        setOf("completed", "complete", "finished", "مكتمل", "مكتمله", "منتهي", "منتهيه", "termine", "completo", "tamat")
    private val STATUS_WORDS = setOf("status", "state", "حاله", "الحاله", "statut", "estado", "durum", "статус")
    private val ORDER_WORDS =
        setOf("sort", "order", "orden", "ordenar", "ordem", "tri", "trier", "ترتيب", "الترتيب", "رتب", "urutkan")
    private val POPULAR_WORDS = setOf(
        "popular", "popularity", "views", "viewed", "view", "hot", "trending", "followed", "follows",
        "شعبيه", "الشعبيه", "شهره", "مشاهده", "المشاهدات", "مشاهدات", "الشائع", "popularite", "popularidad",
        "popularidade", "vues", "vistas", "populer", "terpopuler", "популярности",
    )
    private val LATEST_WORDS = setOf(
        "latest", "update", "updated", "updates", "recent", "recently", "newest",
        "احدث", "الاحدث", "اخر", "التحديث", "تحديث", "recents", "recientes", "recentes", "ultimas", "terbaru",
        "обновления",
    )
    private val RATING_WORDS = setOf(
        "rating", "rated", "score", "تقييم", "التقييم", "تقييما", "الاعلي", "note", "calificacion", "avaliacao",
        "puntuacion", "puan", "рейтингу",
    )
    private val GENRE_WORDS = setOf(
        "genre", "genres", "tag", "tags", "theme", "themes", "genero", "generos",
        "نوع", "انواع", "الانواع", "تصنيف", "التصنيف", "تصنيفات", "التصنيفات",
    )
    private val EXCLUSION_WORDS =
        setOf("exclude", "excluded", "exclusion", "without", "استبعاد", "بدون", "excluir", "exclure", "sans", "sem")

    private const val KNOWN_GENRES_IN_A_GENRE_LIST = 3
}
