package eu.kanade.domain.kuro

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.MR

enum class KuroMoodShelfType(
    val titleRes: StringResource,
    val subtitleRes: StringResource,
) {
    ADRENALINE(MR.strings.kuro_mood_adrenaline, MR.strings.kuro_mood_adrenaline_sub),
    CHILL(MR.strings.kuro_mood_chill, MR.strings.kuro_mood_chill_sub),
    DARK_MYSTERY(MR.strings.kuro_mood_dark, MR.strings.kuro_mood_dark_sub),
    ROMANCE(MR.strings.kuro_mood_romance, MR.strings.kuro_mood_romance_sub),
    EPIC_WORLDS(MR.strings.kuro_mood_epic, MR.strings.kuro_mood_epic_sub),
    QUICK_READS(MR.strings.kuro_mood_quick, MR.strings.kuro_mood_quick_sub),
}

@Immutable
data class KuroMoodShelf(
    val type: KuroMoodShelfType,
    val items: List<LibraryManga>,
    val unreadTotal: Long,
)

object KuroMoodShelfEngine {

    private val moodKeywords: Map<KuroMoodShelfType, Set<String>> by lazy {
        fun keywords(csv: String): Set<String> {
            return csv.split(",").map(KuroCrossSourceGenreMatcher::normalizeToken).toSet()
        }
        mapOf(
            KuroMoodShelfType.ADRENALINE to keywords(
                "action,martial arts,shounen,shonen,fighting,sports,mecha," +
                    "اكشن,فنون قتاليه,شونين,قتال,رياضه,ميكا",
            ),
            KuroMoodShelfType.CHILL to keywords(
                "slice of life,comedy,iyashikei,cooking,music,gag," +
                    "شريحه من الحياه,كوميديا,يوميات,طبخ,موسيقى",
            ),
            KuroMoodShelfType.DARK_MYSTERY to keywords(
                "psychological,horror,mystery,thriller,tragedy,gore,seinen," +
                    "نفسي,رعب,غموض,اثاره,تراجيدي,سينين,تشويق",
            ),
            KuroMoodShelfType.ROMANCE to keywords(
                "romance,drama,shoujo,shojo,school life,josei," +
                    "رومانسي,رومانسيه,دراما,شوجو,حياه مدرسيه,مدرسي",
            ),
            KuroMoodShelfType.EPIC_WORLDS to keywords(
                "fantasy,isekai,magic,adventure,supernatural,sci fi,scifi,manhwa," +
                    "فانتازيا,ايسيكاي,سحر,مغامره,مغامرات,خارق للطبيعه,خيال علمي",
            ),
        )
    }

    fun matchesMood(item: LibraryManga, mood: KuroMoodShelfType): Boolean {
        if (mood == KuroMoodShelfType.QUICK_READS) {
            return item.unreadCount in 1L..15L
        }
        val targets = moodKeywords[mood].orEmpty()
        if (targets.isEmpty()) return false
        val mangaTokens = item.manga.genre.orEmpty()
            .asSequence()
            .map(KuroCrossSourceGenreMatcher::normalizeToken)
            .filter { it.isNotEmpty() }
            .toList()
        return mangaTokens.any { token ->
            token in targets || targets.any { key -> token.contains(key) || key.contains(token) }
        }
    }

    fun buildShelves(library: List<LibraryManga>): List<KuroMoodShelf> {
        return KuroMoodShelfType.entries.mapNotNull { mood ->
            val matched = library
                .filter { matchesMood(it, mood) }
                .sortedWith(
                    compareByDescending<LibraryManga> { it.unreadCount > 0L }
                        .thenByDescending { it.lastRead }
                        .thenBy { it.manga.title.lowercase() },
                )
            if (matched.isEmpty()) {
                null
            } else {
                KuroMoodShelf(
                    type = mood,
                    items = matched,
                    unreadTotal = matched.sumOf { it.unreadCount.coerceAtLeast(0L) },
                )
            }
        }
    }
}
