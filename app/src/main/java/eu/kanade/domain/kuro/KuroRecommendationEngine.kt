package eu.kanade.domain.kuro

import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.MangaStatus
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class KuroRecommendationReasonType {
    AUTHOR_MATCH,
    ARTIST_MATCH,
    GENRE_MATCH,
    SIMILAR_TO_FAVORITE,
    DISCOVERY,
}

data class KuroRecommendationReason(
    val type: KuroRecommendationReasonType,
    val detail: String,
    val matchedGenres: List<String> = emptyList(),
)

data class KuroRecommendedManga(
    val manga: Manga,
    val score: Double,
    val matchPercent: Int,
    val reason: KuroRecommendationReason,
    val isLiked: Boolean,
    val isDisliked: Boolean,
    val userRating: Int,
    val isInLibrary: Boolean,
)

data class KuroRecommendationFilters(
    val genre: String? = null,
    val status: MangaStatus? = null,
    val minMatchPercent: Int = 0,
    val minRatingStars: Int = 0,
) {
    val hasActive: Boolean
        get() = genre != null || status != null || minMatchPercent > 0 || minRatingStars > 0
}

data class KuroTasteProfile(
    val genreWeights: Map<String, Double>,
    val authorWeights: Map<String, Double>,
    val artistWeights: Map<String, Double>,
    val anchorMangaTitles: Map<String, String>,
    val totalReadSignals: Int,
)

object KuroRecommendationEngine {

    fun buildTasteProfile(
        library: List<LibraryManga>,
        history: List<HistoryWithRelations>,
        sessions: List<KuroReadingSession>,
        feedback: KuroRecommendationUserData,
    ): KuroTasteProfile {
        val genreScores = HashMap<String, Double>()
        val authorScores = HashMap<String, Double>()
        val artistScores = HashMap<String, Double>()
        val anchorTitles = HashMap<String, String>()

        val historyByManga = history.groupBy { it.mangaId }
        val sessionsByManga = sessions.groupBy { it.mangaId }

        for (item in library) {
            val manga = item.manga
            if (manga.id in feedback.dislikedMangaIds) continue

            val readChapters = item.readCount.coerceAtLeast(0L).toDouble()
            val historyEntries = historyByManga[manga.id]?.size ?: 0
            val sessionMinutes = sessionsByManga[manga.id]?.sumOf { it.durationMillis }?.div(60_000.0) ?: 0.0
            val likeBoost = if (manga.id in feedback.likedMangaIds) 2.5 else 0.0
            val ratingBoost = feedback.userRatings[manga.id]?.let { stars ->
                when (stars) {
                    5 -> 3.0
                    4 -> 2.0
                    3 -> 0.5
                    2 -> -1.0
                    1 -> -2.0
                    else -> 0.0
                }
            } ?: 0.0

            val engagement = 1.0 +
                min(4.0, readChapters * 0.15) +
                min(2.0, historyEntries * 0.4) +
                min(2.5, sessionMinutes * 0.05) +
                likeBoost +
                ratingBoost

            if (engagement <= 0.1) continue

            manga.genre.orEmpty().forEach { rawGenre ->
                val norm = rawGenre.trim().lowercase()
                if (norm.isNotEmpty()) {
                    genreScores[norm] = (genreScores[norm] ?: 0.0) + engagement
                    if (!anchorTitles.containsKey(norm)) {
                        anchorTitles[norm] = manga.title
                    }
                }
            }

            normalizeCreator(manga.author)?.let { author ->
                authorScores[author] = (authorScores[author] ?: 0.0) + engagement * 1.4
            }
            normalizeCreator(manga.artist)?.let { artist ->
                artistScores[artist] = (artistScores[artist] ?: 0.0) + engagement * 1.2
            }
        }

        val maxGenre = genreScores.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val normalizedGenres = genreScores.mapValues { (_, v) -> (v / maxGenre).coerceIn(0.0, 1.0) }
        val maxAuthor = authorScores.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val normalizedAuthors = authorScores.mapValues { (_, v) -> (v / maxAuthor).coerceIn(0.0, 1.0) }
        val maxArtist = artistScores.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val normalizedArtists = artistScores.mapValues { (_, v) -> (v / maxArtist).coerceIn(0.0, 1.0) }

        return KuroTasteProfile(
            genreWeights = normalizedGenres,
            authorWeights = normalizedAuthors,
            artistWeights = normalizedArtists,
            anchorMangaTitles = anchorTitles,
            totalReadSignals = library.size + history.size + sessions.size,
        )
    }

    fun recommendForUser(
        profile: KuroTasteProfile,
        allLocalManga: List<Manga>,
        library: List<LibraryManga>,
        history: List<HistoryWithRelations>,
        feedback: KuroRecommendationUserData,
        excludeAlreadyRead: Boolean,
        filters: KuroRecommendationFilters = KuroRecommendationFilters(),
        refreshSeed: Int = 0,
        limit: Int = 30,
    ): List<KuroRecommendedManga> {
        if (allLocalManga.isEmpty()) return emptyList()

        val libraryMap = library.associateBy { it.id }
        val readIds = HashSet<Long>().apply {
            history.forEach { add(it.mangaId) }
            library.forEach { lib ->
                if (lib.readCount > 0 || lib.hasStarted) {
                    add(lib.id)
                }
            }
        }

        val scored = ArrayList<KuroRecommendedManga>()
        for (manga in allLocalManga) {
            if (manga.id in feedback.dislikedMangaIds) continue
            if (excludeAlreadyRead && manga.id in readIds) continue

            if (!matchesFilters(manga, filters, feedback)) continue

            val candidate = scoreCandidate(
                manga = manga,
                profile = profile,
                isInLibrary = libraryMap.containsKey(manga.id),
                feedback = feedback,
                refreshSeed = refreshSeed,
            )
            if (candidate.matchPercent < filters.minMatchPercent) continue
            scored += candidate
        }

        return scored
            .sortedWith(
                compareByDescending<KuroRecommendedManga> { it.score }
                    .thenBy { it.manga.title.lowercase() },
            )
            .take(limit)
    }

    fun findSimilarManga(
        targetManga: Manga,
        allLocalManga: List<Manga>,
        feedback: KuroRecommendationUserData,
        limit: Int = 12,
    ): List<KuroRecommendedManga> {
        val targetGenres = targetManga.genre.orEmpty()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        val targetAuthor = normalizeCreator(targetManga.author)
        val targetArtist = normalizeCreator(targetManga.artist)

        if (targetGenres.isEmpty() && targetAuthor == null && targetArtist == null) {
            return emptyList()
        }

        val results = ArrayList<KuroRecommendedManga>()
        for (candidate in allLocalManga) {
            if (candidate.id == targetManga.id) continue
            if (candidate.id in feedback.dislikedMangaIds) continue

            val candGenres = candidate.genre.orEmpty()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
            val matchedDisplayGenres = candidate.genre.orEmpty()
                .filter { g -> g.trim().lowercase() in targetGenres }

            val overlap = matchedDisplayGenres.size
            val union = max(1, (targetGenres + candGenres.toSet()).size)
            val genreSim = if (targetGenres.isNotEmpty()) overlap.toDouble() / union.toDouble() else 0.0

            val candAuthor = normalizeCreator(candidate.author)
            val candArtist = normalizeCreator(candidate.artist)
            val sameAuthor = targetAuthor != null && candAuthor == targetAuthor
            val sameArtist = targetArtist != null && candArtist == targetArtist

            if (!sameAuthor && !sameArtist && overlap == 0) continue

            var totalScore = genreSim * 70.0 + min(20.0, overlap * 6.0)
            if (sameAuthor) totalScore += 32.0
            if (sameArtist) totalScore += 22.0
            if (candidate.id in feedback.likedMangaIds) totalScore += 8.0

            val reason = when {
                sameAuthor -> KuroRecommendationReason(
                    type = KuroRecommendationReasonType.AUTHOR_MATCH,
                    detail = candidate.author.orEmpty(),
                    matchedGenres = matchedDisplayGenres.take(3),
                )
                sameArtist -> KuroRecommendationReason(
                    type = KuroRecommendationReasonType.ARTIST_MATCH,
                    detail = candidate.artist.orEmpty(),
                    matchedGenres = matchedDisplayGenres.take(3),
                )
                else -> KuroRecommendationReason(
                    type = KuroRecommendationReasonType.SIMILAR_TO_FAVORITE,
                    detail = targetManga.title,
                    matchedGenres = matchedDisplayGenres.take(3),
                )
            }

            val pct = totalScore.roundToInt().coerceIn(25, 99)
            results += KuroRecommendedManga(
                manga = candidate,
                score = totalScore,
                matchPercent = pct,
                reason = reason,
                isLiked = candidate.id in feedback.likedMangaIds,
                isDisliked = false,
                userRating = feedback.userRatings[candidate.id] ?: 0,
                isInLibrary = candidate.favorite,
            )
        }

        return results
            .sortedWith(
                compareByDescending<KuroRecommendedManga> { it.score }
                    .thenBy { it.manga.title.lowercase() },
            )
            .take(limit)
    }

    private fun scoreCandidate(
        manga: Manga,
        profile: KuroTasteProfile,
        isInLibrary: Boolean,
        feedback: KuroRecommendationUserData,
        refreshSeed: Int,
    ): KuroRecommendedManga {
        val rawGenres = manga.genre.orEmpty()
        val matchedGenres = rawGenres
            .mapNotNull { display ->
                val norm = display.trim().lowercase()
                val weight = profile.genreWeights[norm] ?: return@mapNotNull null
                display to weight
            }
            .sortedByDescending { it.second }

        val topGenreWeights = matchedGenres.take(4).sumOf { it.second }
        val genreScore = if (matchedGenres.isEmpty()) 0.0 else (topGenreWeights / 2.2).coerceIn(0.0, 1.0) * 65.0

        val normAuthor = normalizeCreator(manga.author)
        val authorWeight = normAuthor?.let { profile.authorWeights[it] } ?: 0.0
        val authorScore = authorWeight * 25.0

        val normArtist = normalizeCreator(manga.artist)
        val artistWeight = normArtist?.let { profile.artistWeights[it] } ?: 0.0
        val artistScore = artistWeight * 18.0

        val noveltyBonus = if (!isInLibrary) 12.0 else 0.0
        val likeBonus = if (manga.id in feedback.likedMangaIds) 10.0 else 0.0
        val ratingBonus = (feedback.userRatings[manga.id] ?: 0) * 2.5

        val shownCount = feedback.shownCounts[manga.id] ?: 0
        val repetitionPenalty = min(22.0, shownCount * 5.5)

        val jitterBucket = abs((manga.id * 31L + refreshSeed * 97L).toInt() % 11)
        val rotationJitter = jitterBucket * 0.6

        val baseConfidence = genreScore + authorScore + artistScore + likeBonus
        val combinedScore = genreScore + authorScore + artistScore +
            noveltyBonus + likeBonus + ratingBonus -
            repetitionPenalty + rotationJitter
        val rawTotal = max(1.0, combinedScore)

        val matchPercent = when {
            baseConfidence <= 0.1 && profile.genreWeights.isEmpty() -> 55
            else -> baseConfidence.roundToInt().coerceIn(18, 99)
        }

        val topMatchedGenreNames = matchedGenres.take(2).map { it.first }
        val reason = when {
            authorWeight >= 0.35 && !manga.author.isNullOrBlank() -> KuroRecommendationReason(
                type = KuroRecommendationReasonType.AUTHOR_MATCH,
                detail = manga.author.orEmpty(),
                matchedGenres = topMatchedGenreNames,
            )
            artistWeight >= 0.35 && !manga.artist.isNullOrBlank() -> KuroRecommendationReason(
                type = KuroRecommendationReasonType.ARTIST_MATCH,
                detail = manga.artist.orEmpty(),
                matchedGenres = topMatchedGenreNames,
            )
            topMatchedGenreNames.isNotEmpty() -> {
                val anchor = matchedGenres.firstOrNull()?.first?.trim()?.lowercase()
                    ?.let { profile.anchorMangaTitles[it] }
                if (anchor != null && topMatchedGenreNames.size == 1 && authorWeight == 0.0) {
                    KuroRecommendationReason(
                        type = KuroRecommendationReasonType.SIMILAR_TO_FAVORITE,
                        detail = anchor,
                        matchedGenres = topMatchedGenreNames,
                    )
                } else {
                    KuroRecommendationReason(
                        type = KuroRecommendationReasonType.GENRE_MATCH,
                        detail = topMatchedGenreNames.joinToString(" • "),
                        matchedGenres = topMatchedGenreNames,
                    )
                }
            }
            else -> KuroRecommendationReason(
                type = KuroRecommendationReasonType.DISCOVERY,
                detail = manga.title,
            )
        }

        return KuroRecommendedManga(
            manga = manga,
            score = rawTotal,
            matchPercent = matchPercent,
            reason = reason,
            isLiked = manga.id in feedback.likedMangaIds,
            isDisliked = manga.id in feedback.dislikedMangaIds,
            userRating = feedback.userRatings[manga.id] ?: 0,
            isInLibrary = isInLibrary,
        )
    }

    private fun matchesFilters(
        manga: Manga,
        filters: KuroRecommendationFilters,
        feedback: KuroRecommendationUserData,
    ): Boolean {
        val genreFilter = filters.genre
        if (genreFilter != null) {
            val hasGenre = manga.genre.orEmpty().any { it.equals(genreFilter, ignoreCase = true) }
            if (!hasGenre) return false
        }
        if (filters.status != null && manga.status != filters.status) {
            return false
        }
        if (filters.minRatingStars > 0) {
            val rating = feedback.userRatings[manga.id] ?: 0
            if (rating < filters.minRatingStars) return false
        }
        return true
    }

    private fun normalizeCreator(raw: String?): String? {
        val clean = raw?.trim()?.lowercase()?.replace(WHITESPACE_REGEX, " ")
        return clean?.takeIf { it.isNotEmpty() }
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
}
