package eu.kanade.presentation.kuro

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.AccountBalance
import mihon.icons.materialsymbols.roundedfilled.Bloodtype
import mihon.icons.materialsymbols.roundedfilled.Bolt
import mihon.icons.materialsymbols.roundedfilled.Bomb
import mihon.icons.materialsymbols.roundedfilled.BusinessCenter
import mihon.icons.materialsymbols.roundedfilled.Camping
import mihon.icons.materialsymbols.roundedfilled.Castle
import mihon.icons.materialsymbols.roundedfilled.ChessQueen
import mihon.icons.materialsymbols.roundedfilled.Coronavirus
import mihon.icons.materialsymbols.roundedfilled.Crown
import mihon.icons.materialsymbols.roundedfilled.Cycle
import mihon.icons.materialsymbols.roundedfilled.Cyclone
import mihon.icons.materialsymbols.roundedfilled.Diamond
import mihon.icons.materialsymbols.roundedfilled.FamilyRestroom
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.icons.materialsymbols.roundedfilled.Fingerprint
import mihon.icons.materialsymbols.roundedfilled.Flare
import mihon.icons.materialsymbols.roundedfilled.Groups
import mihon.icons.materialsymbols.roundedfilled.HeartBroken
import mihon.icons.materialsymbols.roundedfilled.Hiking
import mihon.icons.materialsymbols.roundedfilled.HistoryEdu
import mihon.icons.materialsymbols.roundedfilled.HourglassTop
import mihon.icons.materialsymbols.roundedfilled.LocalCafe
import mihon.icons.materialsymbols.roundedfilled.LocalFireDepartment
import mihon.icons.materialsymbols.roundedfilled.LocalFlorist
import mihon.icons.materialsymbols.roundedfilled.MilitaryTech
import mihon.icons.materialsymbols.roundedfilled.MusicNote
import mihon.icons.materialsymbols.roundedfilled.Mystery
import mihon.icons.materialsymbols.roundedfilled.Person4
import mihon.icons.materialsymbols.roundedfilled.PestControl
import mihon.icons.materialsymbols.roundedfilled.Psychology
import mihon.icons.materialsymbols.roundedfilled.Raven
import mihon.icons.materialsymbols.roundedfilled.Robot2
import mihon.icons.materialsymbols.roundedfilled.RocketLaunch
import mihon.icons.materialsymbols.roundedfilled.School
import mihon.icons.materialsymbols.roundedfilled.SentimentVerySatisfied
import mihon.icons.materialsymbols.roundedfilled.Shield
import mihon.icons.materialsymbols.roundedfilled.Skillet
import mihon.icons.materialsymbols.roundedfilled.Skull
import mihon.icons.materialsymbols.roundedfilled.Spa
import mihon.icons.materialsymbols.roundedfilled.SportsEsports
import mihon.icons.materialsymbols.roundedfilled.SportsMartialArts
import mihon.icons.materialsymbols.roundedfilled.SportsMma
import mihon.icons.materialsymbols.roundedfilled.SportsSoccer
import mihon.icons.materialsymbols.roundedfilled.Stethoscope
import mihon.icons.materialsymbols.roundedfilled.SwordRose
import mihon.icons.materialsymbols.roundedfilled.Swords
import mihon.icons.materialsymbols.roundedfilled.Target
import mihon.icons.materialsymbols.roundedfilled.TempleBuddhist
import mihon.icons.materialsymbols.roundedfilled.TheaterComedy
import mihon.icons.materialsymbols.roundedfilled.ViewDay
import mihon.icons.materialsymbols.roundedfilled.Visibility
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
    "josei" to KuroGenreLook(MaterialSymbols.RoundedFilled.Diamond, 318f, 0.38f, 0.62f),
    "magic" to KuroGenreLook(MaterialSymbols.RoundedFilled.WandStars, 262f, 0.68f, 0.84f),
    "mecha" to KuroGenreLook(MaterialSymbols.RoundedFilled.Robot2, 205f, 0.36f, 0.54f),
    "tragedy" to KuroGenreLook(MaterialSymbols.RoundedFilled.HeartBroken, 345f, 0.52f, 0.46f),
    "manhwa" to KuroGenreLook(MaterialSymbols.RoundedFilled.ViewDay, 188f, 0.68f, 0.62f),
    "manhua" to KuroGenreLook(MaterialSymbols.RoundedFilled.TempleBuddhist, 4f, 0.62f, 0.62f),
    "reincarnation" to KuroGenreLook(MaterialSymbols.RoundedFilled.Cycle, 158f, 0.55f, 0.6f),
    "time_travel" to KuroGenreLook(MaterialSymbols.RoundedFilled.HourglassTop, 45f, 0.55f, 0.52f),
    "system" to KuroGenreLook(MaterialSymbols.RoundedFilled.SportsEsports, 222f, 0.68f, 0.8f),
    "survival" to KuroGenreLook(MaterialSymbols.RoundedFilled.Camping, 95f, 0.52f, 0.5f),
    "monsters" to KuroGenreLook(MaterialSymbols.RoundedFilled.PestControl, 85f, 0.62f, 0.56f),
    "demons" to KuroGenreLook(MaterialSymbols.RoundedFilled.LocalFireDepartment, 12f, 0.88f, 0.62f),
    "vampires" to KuroGenreLook(MaterialSymbols.RoundedFilled.Bloodtype, 350f, 0.8f, 0.6f),
    "zombies" to KuroGenreLook(MaterialSymbols.RoundedFilled.Coronavirus, 105f, 0.48f, 0.44f),
    "post_apocalyptic" to KuroGenreLook(MaterialSymbols.RoundedFilled.Bomb, 20f, 0.42f, 0.42f),
    "thriller" to KuroGenreLook(MaterialSymbols.RoundedFilled.Visibility, 240f, 0.42f, 0.44f),
    "crime" to KuroGenreLook(MaterialSymbols.RoundedFilled.Fingerprint, 210f, 0.48f, 0.44f),
    "military" to KuroGenreLook(MaterialSymbols.RoundedFilled.MilitaryTech, 75f, 0.42f, 0.44f),
    "cultivation" to KuroGenreLook(MaterialSymbols.RoundedFilled.Spa, 168f, 0.62f, 0.54f),
    "villainess" to KuroGenreLook(MaterialSymbols.RoundedFilled.ChessQueen, 310f, 0.62f, 0.64f),
    "royalty" to KuroGenreLook(MaterialSymbols.RoundedFilled.Crown, 46f, 0.78f, 0.66f),
    "revenge" to KuroGenreLook(MaterialSymbols.RoundedFilled.Target, 358f, 0.72f, 0.66f),
    "superhero" to KuroGenreLook(MaterialSymbols.RoundedFilled.Shield, 216f, 0.76f, 0.8f),
    "delinquents" to KuroGenreLook(MaterialSymbols.RoundedFilled.SportsMma, 352f, 0.42f, 0.5f),
    "samurai" to KuroGenreLook(MaterialSymbols.RoundedFilled.SwordRose, 2f, 0.56f, 0.48f),
    "mythology" to KuroGenreLook(MaterialSymbols.RoundedFilled.AccountBalance, 38f, 0.38f, 0.56f),
    "workplace" to KuroGenreLook(MaterialSymbols.RoundedFilled.BusinessCenter, 206f, 0.3f, 0.5f),
    "cooking" to KuroGenreLook(MaterialSymbols.RoundedFilled.Skillet, 24f, 0.72f, 0.72f),
    "music" to KuroGenreLook(MaterialSymbols.RoundedFilled.MusicNote, 290f, 0.6f, 0.76f),
    "medical" to KuroGenreLook(MaterialSymbols.RoundedFilled.Stethoscope, 174f, 0.62f, 0.62f),
    "animals" to KuroGenreLook(MaterialSymbols.RoundedFilled.Raven, 135f, 0.42f, 0.5f),
    "family" to KuroGenreLook(MaterialSymbols.RoundedFilled.FamilyRestroom, 30f, 0.56f, 0.74f),
    "friendship" to KuroGenreLook(MaterialSymbols.RoundedFilled.Groups, 55f, 0.6f, 0.62f),
)

private const val END_HUE_SHIFT = 16f
private const val END_BRIGHTNESS = 0.6f
