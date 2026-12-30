package eu.kanade.presentation.kuro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroRadarPrediction
import eu.kanade.presentation.util.expectedDayText
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.ui.kuro.KuroContinueItem
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.random.Random

/** The work to read next, its cover filling the top of the page. */
@Composable
fun KuroHomeHero(
    item: KuroContinueItem,
    topPadding: Dp,
    onClickManga: () -> Unit,
    onClickRead: () -> Unit,
    scrollOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(kuroHeroHeight())
            .background(colors.background),
        contentAlignment = Alignment.BottomStart,
    ) {
        KuroHeroCover(
            cover = item.history.coverData,
            topPadding = topPadding,
            onClick = onClickManga,
            scrollOffsetProvider = scrollOffsetProvider,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = item.history.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val status = statusText(item)
            if (status != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item.readShare?.let { share ->
                        Moon(phase = { share }, lit = colors.onBackground, modifier = Modifier.size(28.dp))
                    }
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onBackground.copy(alpha = 0.9f),
                    )
                }
            }
            Button(
                onClick = onClickRead,
                shape = CircleShape,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
            ) {
                Text(
                    text = readText(item),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun statusText(item: KuroContinueItem): String? {
    val chapterNumber = item.nextChapter.chapterNumber
    if (item.isNewChapter && chapterNumber >= 0) {
        return stringResource(
            MR.strings.kuro_home_chapter_released,
            formatChapterNumber(chapterNumber),
            relativeTimeSpanString(item.nextChapter.dateFetch.toEpochMilliseconds()),
        )
    }
    if (item.unreadCount == 0) return null
    return pluralStringResource(MR.plurals.kuro_home_goal_remaining, count = item.unreadCount, item.unreadCount)
}

@Composable
private fun readText(item: KuroContinueItem): String {
    val chapterNumber = item.nextChapter.chapterNumber
    if (chapterNumber < 0) return stringResource(MR.strings.kuro_home_continue_reading)
    val text = if (item.isNewChapter) MR.strings.kuro_home_read_chapter else MR.strings.kuro_home_continue_chapter
    return stringResource(text, formatChapterNumber(chapterNumber))
}

/** A full moon in place of the hero when there is nothing left to read. */
@Composable
fun KuroAllReadHero(
    expectedChapter: KuroRadarPrediction?,
    topPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val glow = LocalKuroLogo.current.moon
    val moonColor = lerp(colors.onBackground, colors.primary, 0.12f)
    val stars = remember {
        val random = Random(STAR_SEED)
        List(STAR_COUNT) { Offset(random.nextFloat(), random.nextFloat()) }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(kuroHeroHeight()),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    0f to glow.copy(alpha = 0.34f),
                    1f to Color.Transparent,
                    center = center,
                    radius = size.minDimension * 0.62f,
                ),
            )
            stars.forEachIndexed { index, star ->
                drawCircle(
                    color = moonColor.copy(alpha = if (index % 3 == 0) 0.8f else 0.4f),
                    radius = (if (index % 4 == 0) 1.6f else 1f).dp.toPx(),
                    center = Offset(star.x * size.width, star.y * size.height),
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = topPadding, start = 24.dp, end = 24.dp),
        ) {
            CrateredMoon(color = moonColor, modifier = Modifier.size(124.dp))
            Text(
                text = stringResource(MR.strings.kuro_home_all_read),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp),
            )
            if (expectedChapter != null) {
                Text(
                    text = stringResource(
                        MR.strings.kuro_home_expected,
                        expectedDayText(expectedChapter.predictedNextEpochMillis),
                        expectedChapter.manga.title,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CrateredMoon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2
        drawCircle(color)
        Craters.forEach { (x, y, share) ->
            drawCircle(
                color = Color.Black.copy(alpha = 0.1f),
                radius = radius * share,
                center = center + Offset(radius * x, radius * y),
            )
        }
    }
}

private val Craters = listOf(
    Triple(0.44f, -0.4f, 0.26f),
    Triple(-0.36f, -0.16f, 0.18f),
    Triple(-0.12f, -0.72f, 0.1f),
    Triple(0.68f, 0.28f, 0.14f),
    Triple(0.16f, 0.52f, 0.2f),
    Triple(-0.52f, 0.44f, 0.12f),
)
private const val STAR_COUNT = 34
private const val STAR_SEED = 7
