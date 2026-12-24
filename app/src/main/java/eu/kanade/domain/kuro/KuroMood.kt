package eu.kanade.domain.kuro

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.i18n.MR
import kotlin.random.Random

enum class KuroMood(val titleRes: StringResource) {
    ADRENALINE(MR.strings.kuro_mood_adrenaline),
    CHILL(MR.strings.kuro_mood_chill),
    DARK_MYSTERY(MR.strings.kuro_mood_dark),
    ROMANCE(MR.strings.kuro_mood_romance),
    EPIC_WORLDS(MR.strings.kuro_mood_epic),
}

object KuroMoodMatcher {

    private val moodKeywords: Map<KuroMood, Set<String>> by lazy {
        fun keywords(csv: String): Set<String> {
            return csv.split(",").map(KuroCrossSourceGenreMatcher::normalizeToken).toSet()
        }
        mapOf(
            KuroMood.ADRENALINE to keywords(
                "action,martial arts,shounen,shonen,fighting,sports,mecha," +
                    "اكشن,فنون قتاليه,شونين,قتال,رياضه,ميكا",
            ),
            KuroMood.CHILL to keywords(
                "slice of life,comedy,iyashikei,cooking,music,gag," +
                    "شريحه من الحياه,كوميديا,يوميات,طبخ,موسيقى",
            ),
            KuroMood.DARK_MYSTERY to keywords(
                "psychological,horror,mystery,thriller,tragedy,gore,seinen," +
                    "نفسي,رعب,غموض,اثاره,تراجيدي,سينين,تشويق",
            ),
            KuroMood.ROMANCE to keywords(
                "romance,drama,shoujo,shojo,school life,josei," +
                    "رومانسي,رومانسيه,دراما,شوجو,حياه مدرسيه,مدرسي",
            ),
            KuroMood.EPIC_WORLDS to keywords(
                "fantasy,isekai,magic,adventure,supernatural,sci fi,scifi,manhwa," +
                    "فانتازيا,ايسيكاي,سحر,مغامره,مغامرات,خارق للطبيعه,خيال علمي",
            ),
        )
    }

    fun matches(genres: List<String>?, mood: KuroMood): Boolean {
        val targets = moodKeywords.getValue(mood)
        return genres.orEmpty()
            .map(KuroCrossSourceGenreMatcher::normalizeToken)
            .filter { it.isNotEmpty() }
            .any { token -> targets.any { key -> token.contains(key) || key.contains(token) } }
    }

    fun unreadIn(library: List<LibraryManga>, mood: KuroMood?): List<LibraryManga> {
        return library
            .filter { it.unreadCount > 0 && (mood == null || matches(it.manga.genre, mood)) }
            .sortedByDescending { it.lastRead }
    }

    /** Draws at random without giving the same one twice in a row, unless it is the only one. */
    fun pick(
        candidates: List<LibraryManga>,
        lastPickedId: Long?,
        random: Random = Random.Default,
    ): LibraryManga? {
        return candidates.filterNot { it.id == lastPickedId }.randomOrNull(random)
            ?: candidates.randomOrNull(random)
    }
}
