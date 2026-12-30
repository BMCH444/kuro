package eu.kanade.presentation.kuro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroHomeSection
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.kuro.KuroContinueItem
import eu.kanade.tachiyomi.ui.kuro.KuroDailyGoal
import eu.kanade.tachiyomi.ui.kuro.KuroHomeState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Tune
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction

@Composable
fun KuroHomeScreen(
    state: KuroHomeState,
    listState: LazyListState,
    onClickSearch: () -> Unit,
    onClickGoal: () -> Unit,
    onClickManga: (Long) -> Unit,
    onClickRead: (KuroContinueItem) -> Unit,
    onClickViewHistory: () -> Unit,
    onClickViewLibrary: () -> Unit,
    onClickViewRecommendations: () -> Unit,
    onClickBrowse: () -> Unit,
    onClickCustomize: () -> Unit,
) {
    val isHeroAtTop = !state.isLoading &&
        state.sections.firstOrNull { it != KuroHomeSection.DAILY_GOAL } == KuroHomeSection.HERO_WIDGET &&
        (state.heroItem != null || state.isAllRead)
    val isScrolled by remember(isHeroAtTop) {
        derivedStateOf {
            if (isHeroAtTop) listState.firstVisibleItemIndex > 0 else listState.canScrollBackward
        }
    }
    val backdrop = rememberGlassBackdrop()

    Scaffold(
        topBar = {
            KuroGlassHeader(backdrop = backdrop, isOverContent = isScrolled) {
                KuroMark(size = 38.dp)
                Spacer(modifier = Modifier.weight(1f))
                val controlModifier = if (isHeroAtTop && !isScrolled) {
                    Modifier.glass(backdrop, CircleShape)
                } else {
                    Modifier.clip(CircleShape)
                }
                state.dailyGoal?.let { goal ->
                    GoalPill(goal = goal, onClick = onClickGoal, modifier = controlModifier)
                }
                IconButton(onClick = onClickSearch, modifier = controlModifier.size(42.dp)) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Search,
                        contentDescription = stringResource(MR.strings.action_search),
                    )
                }
            }
        },
    ) { contentPadding ->
        if (state.isLoading) {
            KuroHomeSkeleton(contentPadding = contentPadding)
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = if (isHeroAtTop) 0.dp else contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .glassSource(backdrop),
        ) {
            if (state.isLibraryEmpty && state.heroItem == null && !state.isAllRead) {
                item(key = "empty_home") {
                    EmptyScreen(
                        message = stringResource(MR.strings.kuro_home_empty_title) +
                            "\n\n" +
                            stringResource(MR.strings.kuro_home_empty_subtitle),
                        modifier = Modifier.fillParentMaxHeight(0.75f),
                        actions = listOf(
                            EmptyScreenAction(
                                stringRes = MR.strings.kuro_home_empty_browse,
                                icon = MaterialSymbols.Rounded.Explore,
                                onClick = onClickBrowse,
                            ),
                        ),
                    )
                }
                return@LazyColumn
            }

            state.sections.forEach { section ->
                when (section) {
                    // Has its place in the header
                    KuroHomeSection.DAILY_GOAL -> Unit
                    KuroHomeSection.HERO_WIDGET -> hero(
                        state = state,
                        topPadding = contentPadding.calculateTopPadding(),
                        scrollOffsetProvider = {
                            if (isHeroAtTop && listState.firstVisibleItemIndex == 0) {
                                listState.firstVisibleItemScrollOffset.toFloat()
                            } else {
                                0f
                            }
                        },
                        onClickManga = onClickManga,
                        onClickRead = onClickRead,
                    )
                    KuroHomeSection.CONTINUE_READING -> continueReading(
                        items = state.continueReading,
                        onClickManga = onClickManga,
                        onClickRead = onClickRead,
                        onClickViewHistory = onClickViewHistory,
                    )
                    KuroHomeSection.RECOMMENDED -> recommended(
                        items = state.recommended,
                        isAllRead = state.isAllRead,
                        onClickManga = onClickManga,
                        onClickViewRecommendations = onClickViewRecommendations,
                    )
                    KuroHomeSection.RECENTLY_ADDED -> recentlyAdded(
                        items = state.recentlyAdded.map { it.manga },
                        onClickManga = onClickManga,
                        onClickViewLibrary = onClickViewLibrary,
                    )
                }
            }
            item(key = "customize") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onClickCustomize) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(MR.strings.kuro_home_customize),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.hero(
    state: KuroHomeState,
    topPadding: Dp,
    scrollOffsetProvider: () -> Float,
    onClickManga: (Long) -> Unit,
    onClickRead: (KuroContinueItem) -> Unit,
) {
    val heroItem = state.heroItem
    if (heroItem != null) {
        item(key = "section_hero") {
            KuroHomeHero(
                item = heroItem,
                topPadding = topPadding,
                onClickManga = { onClickManga(heroItem.history.mangaId) },
                onClickRead = { onClickRead(heroItem) },
                scrollOffsetProvider = scrollOffsetProvider,
            )
        }
    } else if (state.isAllRead) {
        item(key = "section_all_read") {
            KuroAllReadHero(expectedChapter = state.expectedChapter, topPadding = topPadding)
        }
    }
}

private fun LazyListScope.continueReading(
    items: List<KuroContinueItem>,
    onClickManga: (Long) -> Unit,
    onClickRead: (KuroContinueItem) -> Unit,
    onClickViewHistory: () -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "section_continue_header") {
        SectionHeader(
            title = stringResource(MR.strings.kuro_home_section_continue),
            onClick = onClickViewHistory,
        )
    }
    items(items = items, key = { "continue_${it.history.mangaId}" }) { item ->
        ContinueRow(
            item = item,
            onClick = { onClickManga(item.history.mangaId) },
            onClickRead = { onClickRead(item) },
            modifier = Modifier.animateItem(),
        )
    }
}

private fun LazyListScope.recommended(
    items: List<KuroRecommendedManga>,
    isAllRead: Boolean,
    onClickManga: (Long) -> Unit,
    onClickViewRecommendations: () -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "section_recommended") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = stringResource(
                    if (isAllRead) MR.strings.kuro_home_start_new else MR.strings.kuro_rec_section_home,
                ),
                subtitle = recommendationReasonText(items.first().reason),
                onClick = onClickViewRecommendations,
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { item ->
                    CoverCard(
                        manga = item.manga,
                        onClick = { onClickManga(item.manga.id) },
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = 150.dp),
                    )
                }
            }
        }
    }
}

private fun LazyListScope.recentlyAdded(
    items: List<Manga>,
    onClickManga: (Long) -> Unit,
    onClickViewLibrary: () -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "section_recent") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = stringResource(MR.strings.kuro_home_section_recent),
                onClick = onClickViewLibrary,
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = items, key = { it.id }) { manga ->
                    CoverCard(
                        manga = manga,
                        onClick = { onClickManga(manga.id) },
                        modifier = Modifier.width(112.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalPill(
    goal: KuroDailyGoal,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(MR.strings.kuro_home_section_goal)
    Row(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .height(42.dp)
            .padding(start = 9.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val share = (goal.chaptersRead.toFloat() / goal.target).coerceAtMost(1f)
        Moon(phase = { share }, modifier = Modifier.size(24.dp))
        Text(
            text = stringResource(MR.strings.kuro_manga_read_of_total, goal.chaptersRead, goal.target),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
            contentDescription = stringResource(MR.strings.kuro_home_view_all),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ContinueRow(
    item: KuroContinueItem,
    onClick: () -> Unit,
    onClickRead: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Book(
            data = item.history.coverData,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.width(50.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = item.history.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item.readShare?.let { share ->
                    Moon(
                        phase = { share },
                        lit = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = positionText(item),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isNewChapter) NewChapterBadge()
            }
        }
        FilledTonalIconButton(
            onClick = onClickRead,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.size(42.dp),
        ) {
            Icon(
                imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                contentDescription = stringResource(MR.strings.kuro_home_continue_reading),
            )
        }
    }
}

@Composable
private fun positionText(item: KuroContinueItem): String {
    val chapterNumber = item.nextChapter.chapterNumber
    val chapter = when {
        chapterNumber < 0 -> item.nextChapter.name
        item.unreadCount > 0 && !item.isNewChapter -> stringResource(
            MR.strings.kuro_home_chapter_left,
            formatChapterNumber(chapterNumber),
            item.unreadCount,
        )
        else -> stringResource(MR.strings.kuro_home_chapter_fmt, formatChapterNumber(chapterNumber))
    }
    if (!isNovelSource(item.history.coverData.sourceId)) return chapter
    return stringResource(MR.strings.kuro_home_novel_position, chapter)
}

@Composable
private fun NewChapterBadge() {
    Surface(
        color = MaterialTheme.colorScheme.onSurface,
        contentColor = MaterialTheme.colorScheme.surface,
        shape = CircleShape,
    ) {
        Text(
            text = stringResource(MR.strings.kuro_home_new_chapter),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CoverCard(
    manga: Manga,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MangaCover.Book(
            data = manga.asMangaCover(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = manga.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (isNovelSource(manga.source)) {
            Text(
                text = stringResource(MR.strings.kuro_novel_badge),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
