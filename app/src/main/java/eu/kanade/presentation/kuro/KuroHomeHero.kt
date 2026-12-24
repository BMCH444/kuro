package eu.kanade.presentation.kuro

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.kuro.KuroContinueItem
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.SECONDARY_ALPHA
import tachiyomi.presentation.core.i18n.stringResource

/** What the user is reading now, one full-width cover per page. */
@Composable
fun KuroHomeHero(
    items: List<KuroContinueItem>,
    topPadding: Dp,
    onClickManga: (KuroContinueItem) -> Unit,
    onClickResume: (KuroContinueItem) -> Unit,
    scrollOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState { items.size }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            key = { items[it].history.mangaId },
        ) { page ->
            val item = items[page]
            KuroCoverTheme(cover = item.history.coverData) {
                HeroPage(
                    item = item,
                    topPadding = topPadding,
                    onClickManga = { onClickManga(item) },
                    onClickResume = { onClickResume(item) },
                    scrollOffsetProvider = scrollOffsetProvider,
                )
            }
        }
        if (items.size > 1) {
            PageDots(count = items.size, selected = pagerState.currentPage)
        }
    }
}

@Composable
private fun HeroPage(
    item: KuroContinueItem,
    topPadding: Dp,
    onClickManga: () -> Unit,
    onClickResume: () -> Unit,
    scrollOffsetProvider: () -> Float,
) {
    val background = MaterialTheme.colorScheme.background
    val textColor = MaterialTheme.colorScheme.onBackground
    val secondaryColor = textColor.copy(alpha = SECONDARY_ALPHA)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(kuroHeroHeight())
            .background(background),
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
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val libraryManga = item.libraryManga
            if (libraryManga != null && libraryManga.totalChapters > 0) {
                Text(
                    text = stringResource(
                        MR.strings.kuro_home_hero_progress,
                        libraryManga.readCount,
                        libraryManga.totalChapters,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = item.history.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val genres = libraryManga?.manga?.genre.orEmpty().take(3)
            if (genres.isNotEmpty()) {
                Text(
                    text = genres.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onClickResume,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .padding(top = 10.dp)
                    .heightIn(min = 52.dp),
            ) {
                Icon(imageVector = MaterialSymbols.RoundedFilled.PlayArrow, contentDescription = null)
                Text(
                    text = resumeText(item),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun resumeText(item: KuroContinueItem): String {
    val chapterNumber = item.nextChapterNumber?.takeIf { it >= 0 }
        ?: return stringResource(MR.strings.kuro_home_resume)
    val chapter = stringResource(MR.strings.kuro_home_chapter_fmt, formatChapterNumber(chapterNumber))
    return "${stringResource(MR.strings.action_resume)} • $chapter"
}

@Composable
private fun PageDots(
    count: Int,
    selected: Int,
) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { index ->
            val color = if (index == selected) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
            }
            Box(
                modifier = Modifier
                    .size(width = if (index == selected) 18.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
