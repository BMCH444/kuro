package eu.kanade.presentation.kuro

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.Bolt
import mihon.icons.materialsymbols.roundedfilled.Castle
import mihon.icons.materialsymbols.roundedfilled.Cyclone
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.icons.materialsymbols.roundedfilled.Flare
import mihon.icons.materialsymbols.roundedfilled.HeartBroken
import mihon.icons.materialsymbols.roundedfilled.Hiking
import mihon.icons.materialsymbols.roundedfilled.HistoryEdu
import mihon.icons.materialsymbols.roundedfilled.LocalCafe
import mihon.icons.materialsymbols.roundedfilled.LocalFlorist
import mihon.icons.materialsymbols.roundedfilled.Mystery
import mihon.icons.materialsymbols.roundedfilled.Person4
import mihon.icons.materialsymbols.roundedfilled.Psychology
import mihon.icons.materialsymbols.roundedfilled.Robot2
import mihon.icons.materialsymbols.roundedfilled.RocketLaunch
import mihon.icons.materialsymbols.roundedfilled.School
import mihon.icons.materialsymbols.roundedfilled.SentimentVerySatisfied
import mihon.icons.materialsymbols.roundedfilled.Skull
import mihon.icons.materialsymbols.roundedfilled.SportsMartialArts
import mihon.icons.materialsymbols.roundedfilled.SportsSoccer
import mihon.icons.materialsymbols.roundedfilled.Swords
import mihon.icons.materialsymbols.roundedfilled.TheaterComedy
import mihon.icons.materialsymbols.roundedfilled.ViewDay
import mihon.icons.materialsymbols.roundedfilled.WandStars

/** The picture and colour that stand for a genre wherever it is offered. */
internal data class KuroGenreLook(
    val icon: ImageVector,
    private val hue: Float,
    private val saturation: Float,
    private val brightness: Float,
) {
    val brush = Brush.linearGradient(
        listOf(
            Color.hsv(hue, saturation, brightness),
            Color.hsv((hue + END_HUE_SHIFT) % 360f, saturation, brightness * END_BRIGHTNESS),
        ),
    )
}

internal fun kuroGenreLook(genreId: String): KuroGenreLook = GENRE_LOOKS.getValue(genreId)

private val GENRE_LOOKS = mapOf(
    "action" to KuroGenreLook(MaterialSymbols.RoundedFilled.Swords, 18f, 0.8f, 0.78f),
    "fantasy" to KuroGenreLook(MaterialSymbols.RoundedFilled.Castle, 268f, 0.55f, 0.72f),
    "adventure" to KuroGenreLook(MaterialSymbols.RoundedFilled.Hiking, 145f, 0.62f, 0.58f),
    "romance" to KuroGenreLook(MaterialSymbols.RoundedFilled.Favorite, 338f, 0.62f, 0.86f),
    "comedy" to KuroGenreLook(MaterialSymbols.RoundedFilled.SentimentVerySatisfied, 42f, 0.8f, 0.8f),
    "drama" to KuroGenreLook(MaterialSymbols.RoundedFilled.TheaterComedy, 300f, 0.42f, 0.62f),
    "isekai" to KuroGenreLook(MaterialSymbols.RoundedFilled.Cyclone, 250f, 0.62f, 0.8f),
    "martial_arts" to KuroGenreLook(MaterialSymbols.RoundedFilled.SportsMartialArts, 8f, 0.66f, 0.66f),
    "sci_fi" to KuroGenreLook(MaterialSymbols.RoundedFilled.RocketLaunch, 200f, 0.72f, 0.72f),
    "mystery" to KuroGenreLook(MaterialSymbols.RoundedFilled.Mystery, 228f, 0.55f, 0.56f),
    "horror" to KuroGenreLook(MaterialSymbols.RoundedFilled.Skull, 356f, 0.85f, 0.5f),
    "supernatural" to KuroGenreLook(MaterialSymbols.RoundedFilled.Flare, 178f, 0.6f, 0.58f),
    "psychological" to KuroGenreLook(MaterialSymbols.RoundedFilled.Psychology, 282f, 0.52f, 0.56f),
    "slice_of_life" to KuroGenreLook(MaterialSymbols.RoundedFilled.LocalCafe, 28f, 0.52f, 0.62f),
    "school_life" to KuroGenreLook(MaterialSymbols.RoundedFilled.School, 212f, 0.58f, 0.72f),
    "historical" to KuroGenreLook(MaterialSymbols.RoundedFilled.HistoryEdu, 34f, 0.62f, 0.5f),
    "sports" to KuroGenreLook(MaterialSymbols.RoundedFilled.SportsSoccer, 122f, 0.58f, 0.6f),
    "seinen" to KuroGenreLook(MaterialSymbols.RoundedFilled.Person4, 215f, 0.32f, 0.46f),
    "shounen" to KuroGenreLook(MaterialSymbols.RoundedFilled.Bolt, 26f, 0.86f, 0.84f),
    "shoujo" to KuroGenreLook(MaterialSymbols.RoundedFilled.LocalFlorist, 325f, 0.48f, 0.84f),
    "mecha" to KuroGenreLook(MaterialSymbols.RoundedFilled.Robot2, 205f, 0.36f, 0.54f),
    "tragedy" to KuroGenreLook(MaterialSymbols.RoundedFilled.HeartBroken, 345f, 0.52f, 0.46f),
    "magic" to KuroGenreLook(MaterialSymbols.RoundedFilled.WandStars, 262f, 0.68f, 0.84f),
    "manhwa" to KuroGenreLook(MaterialSymbols.RoundedFilled.ViewDay, 188f, 0.68f, 0.62f),
)

private const val END_HUE_SHIFT = 16f
private const val END_BRIGHTNESS = 0.6f
