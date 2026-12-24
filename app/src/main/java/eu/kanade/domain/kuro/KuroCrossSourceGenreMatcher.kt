package eu.kanade.domain.kuro

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import tachiyomi.i18n.MR

enum class KuroGenreStatusFilter {
    ANY,
    ONGOING,
    COMPLETED,
}

enum class KuroGenreChipState {
    OFF,
    INCLUDE,
    EXCLUDE,
}

data class KuroCanonicalGenre(
    val id: String,
    val labelRes: StringResource,
    val aliases: Set<String>,
) {
    val normalizedAliases: Set<String> by lazy {
        (aliases + id).mapNotNullTo(HashSet()) { raw ->
            KuroCrossSourceGenreMatcher.normalizeToken(raw).takeIf { it.isNotEmpty() }
        }
    }
}

data class KuroFilterMatchResult(
    val matchedIncluded: Set<String>,
    val matchedExcluded: Set<String>,
    val matchedStatus: Boolean,
    val displayMatchedLabels: List<String>,
) {
    val hasNativeMatch: Boolean
        get() = matchedIncluded.isNotEmpty() || matchedExcluded.isNotEmpty() || matchedStatus
}

object KuroCrossSourceGenreMatcher {

    val CANONICAL_GENRES: List<KuroCanonicalGenre> = listOf(
        genre("action", MR.strings.kuro_genre_tag_action, "action", "اكشن", "قوة", "قتال", "baston"),
        genre("fantasy", MR.strings.kuro_genre_tag_fantasy, "fantasy", "فانتازيا", "فنتازيا", "خيال", "fantaisie"),
        genre("adventure", MR.strings.kuro_genre_tag_adventure, "adventure", "مغامرة", "مغامرات", "aventure"),
        genre(
            "romance",
            MR.strings.kuro_genre_tag_romance,
            "romance",
            "رومانسي",
            "رومانسية",
            "رومنسي",
            "رومانس",
            "حب",
            "romantic",
        ),
        genre("comedy", MR.strings.kuro_genre_tag_comedy, "comedy", "كوميديا", "كوميدي", "comedie", "humour"),
        genre("drama", MR.strings.kuro_genre_tag_drama, "drama", "دراما", "درامي", "drame"),
        genre(
            "isekai",
            MR.strings.kuro_genre_tag_isekai,
            "isekai",
            "إيسيكاي",
            "ايسيكاي",
            "عالم اخر",
            "reincarnation",
        ),
        genre(
            "martial_arts",
            MR.strings.kuro_genre_tag_martial_arts,
            "martial arts",
            "martialart",
            "فنون قتالية",
            "قتالية",
            "موريم",
            "murim",
        ),
        genre(
            "sci_fi",
            MR.strings.kuro_genre_tag_sci_fi,
            "sci fi",
            "scifi",
            "science fiction",
            "خيال علمي",
        ),
        genre("mystery", MR.strings.kuro_genre_tag_mystery, "mystery", "غموض", "غامض", "الغاز", "mystere"),
        genre("horror", MR.strings.kuro_genre_tag_horror, "horror", "رعب", "horreur"),
        genre(
            "supernatural",
            MR.strings.kuro_genre_tag_supernatural,
            "supernatural",
            "خارق للطبيعة",
            "خارق",
            "surnaturel",
        ),
        genre(
            "psychological",
            MR.strings.kuro_genre_tag_psychological,
            "psychological",
            "نفسي",
            "نفسية",
            "psychologique",
        ),
        genre(
            "slice_of_life",
            MR.strings.kuro_genre_tag_slice_of_life,
            "slice of life",
            "sliceoflife",
            "شريحة من الحياة",
            "حياة يومية",
            "tranche de vie",
        ),
        genre(
            "school_life",
            MR.strings.kuro_genre_tag_school_life,
            "school life",
            "school",
            "حياة مدرسية",
            "مدرسي",
            "مدرسة",
            "ecole",
        ),
        genre("historical", MR.strings.kuro_genre_tag_historical, "historical", "history", "تاريخي", "تاريخ"),
        genre("sports", MR.strings.kuro_genre_tag_sports, "sports", "sport", "رياضة", "رياضي"),
        genre("seinen", MR.strings.kuro_genre_tag_seinen, "seinen", "سينين", "سينن"),
        genre("shounen", MR.strings.kuro_genre_tag_shounen, "shounen", "shonen", "شونين", "شونن"),
        genre("shoujo", MR.strings.kuro_genre_tag_shoujo, "shoujo", "shojo", "شوجو"),
        genre("mecha", MR.strings.kuro_genre_tag_mecha, "mecha", "ميكا", "الات"),
        genre("tragedy", MR.strings.kuro_genre_tag_tragedy, "tragedy", "تراجيدي", "تراجيديا", "ماساة", "tragedie"),
        genre("magic", MR.strings.kuro_genre_tag_magic, "magic", "سحر", "سحري", "magie"),
        genre("manhwa", MR.strings.kuro_genre_tag_manhwa, "manhwa", "مانهوا", "مانوا"),
    )

    private val canonicalById = CANONICAL_GENRES.associateBy { it.id }

    private val ongoingTokens = setOf(
        "ongoing",
        "publishing",
        "releasing",
        "مستمر",
        "مستمرة",
        "en cours",
    ).map { normalizeToken(it) }.toSet()

    private val completedTokens = setOf(
        "completed",
        "complete",
        "finished",
        "مكتمل",
        "مكتملة",
        "منتهي",
        "منتهية",
        "termine",
    ).map { normalizeToken(it) }.toSet()

    private val statusGroupTokens = setOf(
        "status",
        "حالة",
        "الحالة",
        "الحاله",
        "publication status",
        "statut",
        "estado",
    ).map { normalizeToken(it) }.toSet()

    fun resolveCanonicalId(rawTag: String): String? {
        val norm = normalizeToken(rawTag)
        if (norm.isEmpty()) return null
        return CANONICAL_GENRES.firstOrNull { matchesAlias(norm, it.normalizedAliases) }?.id
    }

    fun resolveAliasSet(genreKeyOrLabel: String): Set<String> {
        canonicalById[genreKeyOrLabel]?.let { return it.normalizedAliases }
        resolveCanonicalId(genreKeyOrLabel)?.let { id ->
            canonicalById[id]?.let { return it.normalizedAliases }
        }
        val norm = normalizeToken(genreKeyOrLabel)
        return if (norm.isEmpty()) emptySet() else setOf(norm)
    }

    fun normalizeToken(raw: String): String {
        val sb = StringBuilder(raw.length)
        var lastWasSpace = true
        for (ch in raw) {
            if (ch in '\u064B'..'\u065F' || ch == '\u0670' || ch == '\u0640') {
                continue
            }
            val mapped = when (ch) {
                'أ', 'إ', 'آ' -> 'ا'
                'ة' -> 'ه'
                'ى', 'ئ' -> 'ي'
                'ؤ' -> 'و'
                '-', '_', '/', '.', '\'', '’', '(', ')', ',', ':' -> ' '
                else -> ch.lowercaseChar()
            }
            if (mapped.isWhitespace()) {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(mapped)
                lastWasSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun applyGenresToFilterList(
        filters: FilterList,
        includedGenres: Set<String>,
        excludedGenres: Set<String>,
        statusFilter: KuroGenreStatusFilter = KuroGenreStatusFilter.ANY,
    ): KuroFilterMatchResult {
        val includeMap = includedGenres.associateWith { resolveAliasSet(it) }
            .filterValues { it.isNotEmpty() }
        val excludeMap = excludedGenres.associateWith { resolveAliasSet(it) }
            .filterValues { it.isNotEmpty() }

        val matchedInclude = LinkedHashSet<String>()
        val matchedExclude = LinkedHashSet<String>()
        val matchedLabels = LinkedHashSet<String>()
        var matchedStatus = false

        fun visit(item: Filter<*>, inStatusContainer: Boolean) {
            when (item) {
                is Filter.Sort, is Filter.Header, is Filter.Separator, is Filter.Text -> Unit
                is Filter.Group<*> -> {
                    val isStatusGroup = inStatusContainer || isStatusLabel(item.name)
                    item.state.forEach { child ->
                        if (child is Filter<*>) {
                            visit(child, isStatusGroup)
                        }
                    }
                }
                is Filter.CheckBox -> {
                    val labelNorm = normalizeToken(item.name)
                    if (labelNorm.isEmpty()) return
                    val incHit = findMatchingKey(labelNorm, includeMap)
                    if (incHit != null) {
                        item.state = true
                        matchedInclude += incHit
                        matchedLabels += item.name
                        return
                    }
                    if (statusFilter != KuroGenreStatusFilter.ANY &&
                        matchesStatusToken(labelNorm, statusFilter, inStatusContainer)
                    ) {
                        item.state = true
                        matchedStatus = true
                    }
                }
                is Filter.TriState -> {
                    val labelNorm = normalizeToken(item.name)
                    if (labelNorm.isEmpty()) return
                    val incHit = findMatchingKey(labelNorm, includeMap)
                    if (incHit != null) {
                        item.state = Filter.TriState.STATE_INCLUDE
                        matchedInclude += incHit
                        matchedLabels += item.name
                        return
                    }
                    val excHit = findMatchingKey(labelNorm, excludeMap)
                    if (excHit != null) {
                        item.state = Filter.TriState.STATE_EXCLUDE
                        matchedExclude += excHit
                        matchedLabels += "-${item.name}"
                        return
                    }
                    if (statusFilter != KuroGenreStatusFilter.ANY &&
                        matchesStatusToken(labelNorm, statusFilter, inStatusContainer)
                    ) {
                        item.state = Filter.TriState.STATE_INCLUDE
                        matchedStatus = true
                    }
                }
                is Filter.Select<*> -> {
                    val values = item.values
                    if (isStatusLabel(item.name) && statusFilter != KuroGenreStatusFilter.ANY) {
                        val idx = values.indexOfFirst { v ->
                            val norm = normalizeToken(v?.toString().orEmpty())
                            matchesStatusToken(norm, statusFilter, explicitStatusGroup = true)
                        }
                        if (idx >= 0) {
                            item.state = idx
                            matchedStatus = true
                        }
                        return
                    }
                    for ((key, aliases) in includeMap) {
                        if (key in matchedInclude) continue
                        val keyNorm = normalizeToken(key)
                        val exactIdx = values.indexOfFirst { v ->
                            val norm = normalizeToken(v?.toString().orEmpty())
                            norm.isNotEmpty() && norm == keyNorm
                        }
                        val idx = if (exactIdx >= 0) {
                            exactIdx
                        } else {
                            values.indexOfFirst { v ->
                                val norm = normalizeToken(v?.toString().orEmpty())
                                norm.isNotEmpty() && matchesAlias(norm, aliases)
                            }
                        }
                        if (idx >= 0) {
                            item.state = idx
                            matchedInclude += key
                            matchedLabels += values[idx]?.toString().orEmpty()
                            break
                        }
                    }
                }
            }
        }

        filters.forEach { visit(it, inStatusContainer = false) }
        return KuroFilterMatchResult(
            matchedIncluded = matchedInclude,
            matchedExcluded = matchedExclude,
            matchedStatus = matchedStatus,
            displayMatchedLabels = matchedLabels.filter { it.isNotBlank() },
        )
    }

    fun extractGenreLabels(filters: FilterList): List<String> {
        val labels = LinkedHashSet<String>()
        fun collect(item: Filter<*>, inStatus: Boolean) {
            when (item) {
                is Filter.Group<*> -> {
                    val statusGrp = inStatus || isStatusLabel(item.name)
                    item.state.forEach { child ->
                        if (child is Filter<*>) collect(child, statusGrp)
                    }
                }
                is Filter.CheckBox -> if (!inStatus && item.name.isNotBlank()) labels += item.name
                is Filter.TriState -> if (!inStatus && item.name.isNotBlank()) labels += item.name
                else -> Unit
            }
        }
        filters.forEach { collect(it, inStatus = false) }
        return labels.toList()
    }

    private fun findMatchingKey(
        normalizedLabel: String,
        candidates: Map<String, Set<String>>,
    ): String? {
        for ((key, aliases) in candidates) {
            if (matchesAlias(normalizedLabel, aliases)) return key
        }
        return null
    }

    private fun matchesAlias(normalizedLabel: String, aliases: Set<String>): Boolean {
        return normalizedLabel in aliases || normalizedLabel.removePrefix(ARABIC_ARTICLE) in aliases
    }

    /** Whether any of [labels], as a source names them, is one of [genres]. */
    fun containsAny(labels: List<String>, genres: Set<String>): Boolean {
        val aliasSets = genres.map(::resolveAliasSet)
        return labels.any { label ->
            val normalizedLabel = normalizeToken(label)
            aliasSets.any { matchesAlias(normalizedLabel, it) }
        }
    }

    private fun isStatusLabel(name: String): Boolean {
        val norm = normalizeToken(name)
        return norm in statusGroupTokens || statusGroupTokens.any { token -> norm.contains(token) }
    }

    private fun matchesStatusToken(
        normalizedLabel: String,
        statusFilter: KuroGenreStatusFilter,
        explicitStatusGroup: Boolean,
    ): Boolean {
        val targetSet = when (statusFilter) {
            KuroGenreStatusFilter.ANY -> return false
            KuroGenreStatusFilter.ONGOING -> ongoingTokens
            KuroGenreStatusFilter.COMPLETED -> completedTokens
        }
        if (normalizedLabel in targetSet) return true
        return explicitStatusGroup && targetSet.any { token -> normalizedLabel.contains(token) }
    }

    private fun genre(
        id: String,
        labelRes: StringResource,
        vararg aliases: String,
    ): KuroCanonicalGenre = KuroCanonicalGenre(
        id = id,
        labelRes = labelRes,
        aliases = aliases.toSet(),
    )
}

private const val ARABIC_ARTICLE = "ال"
