package eu.kanade.presentation.kuro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroCoverSize
import eu.kanade.domain.kuro.KuroHomeDisplayMode
import eu.kanade.domain.kuro.KuroHomeSection
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.kuro.KuroContinueItem
import eu.kanade.tachiyomi.ui.kuro.KuroDailyGoal
import eu.kanade.tachiyomi.ui.kuro.KuroHomeState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Tune
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction

@Composable
fun KuroHomeScreen(
    state: KuroHomeState,
    listState: LazyListState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String?) -> Unit,
    onGlobalSearch: (String) -> Unit,
    onClickManga: (Long) -> Unit,
    onClickResume: (mangaId: Long, chapterId: Long?) -> Unit,
    onClickViewHistory: () -> Unit,
    onClickViewLibrary: () -> Unit,
    onClickViewStats: () -> Unit = {},
    onClickViewRecommendations: () -> Unit = {},
    onToggleRecLike: (Long) -> Unit = {},
    onToggleRecDislike: (Long) -> Unit = {},
    onClickBrowse: () -> Unit,
    onClickCustomize: () -> Unit,
) {
    val isHeroAtTop = !state.isLoading &&
        !state.isSearchActive &&
        state.heroItems.isNotEmpty() &&
        state.visibleSections.firstOrNull() == KuroHomeSection.HERO_WIDGET
    val isTopBarClear by remember(isHeroAtTop) {
        derivedStateOf { isHeroAtTop && listState.firstVisibleItemIndex == 0 }
    }

    BackHandler(enabled = state.searchQuery != null) {
        onSearchQueryChange(null)
    }

    Scaffold(
        topBar = { scrollBehavior ->
            SearchToolbar(
                titleContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_kuro_mark),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                        AppBarTitle(stringResource(MR.strings.app_name))
                    }
                },
                searchQuery = state.searchQuery,
                onChangeSearchQuery = onSearchQueryChange,
                placeholderText = stringResource(MR.strings.kuro_home_search_hint),
                onSearch = onGlobalSearch,
                actions = {
                    IconButton(onClick = onClickViewHistory) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Schedule,
                            contentDescription = stringResource(MR.strings.history),
                        )
                    }
                    IconButton(onClick = onClickCustomize) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Tune,
                            contentDescription = stringResource(MR.strings.kuro_home_customize),
                        )
                    }
                },
                backgroundColor = Color.Transparent.takeIf { isTopBarClear },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        if (state.isLoading) {
            KuroHomeSkeleton(contentPadding = contentPadding)
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = if (isHeroAtTop) 0.dp else contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.isSearchActive -> {
                        item(key = "search_header") {
                            KuroSearchResultsHeader(
                                count = state.searchResults.size,
                                query = state.searchQuery,
                                onGlobalSearch = onGlobalSearch,
                            )
                        }

                        if (state.searchResults.isEmpty()) {
                            item(key = "search_empty") {
                                EmptyScreen(
                                    stringRes = MR.strings.no_results_found,
                                    modifier = Modifier.fillParentMaxHeight(0.6f),
                                )
                            }
                        } else if (state.displayMode == KuroHomeDisplayMode.GRID) {
                            val columns = state.coverSize.columns
                            val rows = state.searchResults.chunked(columns)
                            items(
                                items = rows,
                                key = { row -> "search_row_${row.first().id}" },
                            ) { rowItems ->
                                KuroGridRow(
                                    items = rowItems,
                                    columns = columns,
                                    onClickManga = onClickManga,
                                )
                            }
                        } else {
                            items(
                                items = state.searchResults,
                                key = { "search_list_${it.id}" },
                            ) { item ->
                                KuroMangaListCard(
                                    item = item,
                                    sourceName = state.sourceNames[item.manga.source].orEmpty(),
                                    onClick = { onClickManga(item.id) },
                                )
                            }
                        }
                    }

                    state.totalInLibrary == 0 && state.heroItems.isEmpty() && state.continueReading.isEmpty() -> {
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
                    }

                    state.visibleSections.isEmpty() -> {
                        item(key = "all_hidden") {
                            EmptyScreen(
                                message = stringResource(MR.strings.kuro_home_all_hidden),
                                modifier = Modifier.fillParentMaxHeight(0.7f),
                                actions = listOf(
                                    EmptyScreenAction(
                                        stringRes = MR.strings.kuro_home_customize,
                                        icon = MaterialSymbols.Rounded.Tune,
                                        onClick = onClickCustomize,
                                    ),
                                ),
                            )
                        }
                    }

                    else -> {
                        state.visibleSections.forEach { section ->
                            when (section) {
                                KuroHomeSection.HERO_WIDGET -> {
                                    if (state.heroItems.isNotEmpty()) {
                                        item(key = "section_hero") {
                                            KuroHomeHero(
                                                items = state.heroItems,
                                                topPadding = contentPadding.calculateTopPadding(),
                                                onClickManga = { onClickManga(it.history.mangaId) },
                                                onClickResume = {
                                                    onClickResume(it.history.mangaId, it.history.chapterId)
                                                },
                                                scrollOffsetProvider = {
                                                    if (isHeroAtTop && listState.firstVisibleItemIndex == 0) {
                                                        listState.firstVisibleItemScrollOffset.toFloat()
                                                    } else {
                                                        0f
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }

                                KuroHomeSection.DAILY_GOAL -> {
                                    val goal = state.dailyGoal
                                    if (goal != null) {
                                        item(key = "section_daily_goal") {
                                            KuroDailyGoalLine(goal = goal, onClick = onClickViewStats)
                                        }
                                    }
                                }

                                KuroHomeSection.CONTINUE_READING -> {
                                    if (state.continueReading.isNotEmpty()) {
                                        item(key = "section_continue_header") {
                                            KuroSectionHeader(
                                                title = stringResource(MR.strings.kuro_home_section_continue),
                                                onClickAction = onClickViewHistory,
                                            )
                                        }
                                        if (state.displayMode == KuroHomeDisplayMode.GRID) {
                                            item(key = "section_continue_row") {
                                                val cardWidth = state.coverSize.horizontalCardWidth()
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    items(
                                                        items = state.continueReading,
                                                        key = { "cont_${it.history.mangaId}" },
                                                    ) { item ->
                                                        KuroContinueGridCard(
                                                            item = item,
                                                            width = cardWidth,
                                                            onClickCover = { onClickManga(item.history.mangaId) },
                                                            onClickResume = {
                                                                onClickResume(
                                                                    item.history.mangaId,
                                                                    item.history.chapterId,
                                                                )
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            items(
                                                items = state.continueReading.take(6),
                                                key = { "cont_list_${it.history.mangaId}" },
                                            ) { item ->
                                                KuroContinueListCard(
                                                    item = item,
                                                    onClickCover = { onClickManga(item.history.mangaId) },
                                                    onClickResume = {
                                                        onClickResume(item.history.mangaId, item.history.chapterId)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                KuroHomeSection.RECOMMENDED -> {
                                    if (state.recommendationsEnabled) {
                                        item(key = "section_recommended_header") {
                                            KuroSectionHeader(
                                                title = stringResource(MR.strings.kuro_rec_section_home),
                                                onClickAction = onClickViewRecommendations,
                                            )
                                        }
                                        if (state.recommended.isNotEmpty()) {
                                            item(key = "section_recommended_row") {
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    items(
                                                        items = state.recommended,
                                                        key = { "rec_${it.manga.id}" },
                                                    ) { item ->
                                                        KuroHomeRecommendedCard(
                                                            item = item,
                                                            onClick = { onClickManga(item.manga.id) },
                                                            onToggleLike = { onToggleRecLike(item.manga.id) },
                                                            onToggleDislike = { onToggleRecDislike(item.manga.id) },
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            item(key = "section_recommended_empty") {
                                                KuroRecommendedEmptyCard(
                                                    onClickDiscover = onClickViewRecommendations,
                                                )
                                            }
                                        }
                                    }
                                }

                                KuroHomeSection.RECENTLY_ADDED -> {
                                    if (state.recentlyAdded.isNotEmpty()) {
                                        item(key = "section_recent_header") {
                                            KuroSectionHeader(
                                                title = stringResource(MR.strings.kuro_home_section_recent),
                                                onClickAction = onClickViewLibrary,
                                            )
                                        }
                                        if (state.displayMode == KuroHomeDisplayMode.GRID) {
                                            item(key = "section_recent_row") {
                                                val cardWidth = state.coverSize.horizontalCardWidth()
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    items(
                                                        items = state.recentlyAdded,
                                                        key = { "recent_${it.id}" },
                                                    ) { item ->
                                                        KuroLibraryCard(
                                                            item = item,
                                                            modifier = Modifier.width(cardWidth),
                                                            onClick = { onClickManga(item.id) },
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            items(
                                                items = state.recentlyAdded.take(6),
                                                key = { "recent_list_${it.id}" },
                                            ) { item ->
                                                KuroMangaListCard(
                                                    item = item,
                                                    sourceName = state.sourceNames[item.manga.source].orEmpty(),
                                                    onClick = { onClickManga(item.id) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KuroSearchResultsHeader(
    count: Int,
    query: String?,
    onGlobalSearch: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(MR.strings.kuro_home_results_count, count),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!query.isNullOrBlank()) {
            TextButton(onClick = { onGlobalSearch(query) }) {
                Text(stringResource(MR.strings.kuro_home_search_global))
            }
        }
    }
}

@Composable
private fun KuroDailyGoalLine(
    goal: KuroDailyGoal,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(MR.strings.kuro_home_section_goal),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (goal.streakDays > 0) {
                Text(
                    text = stringResource(MR.strings.kuro_home_streak) + " " +
                        pluralStringResource(MR.plurals.day, count = goal.streakDays, goal.streakDays),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (goal.chaptersRead >= goal.target) {
                    stringResource(MR.strings.kuro_home_goal_done)
                } else {
                    stringResource(MR.strings.kuro_manga_read_of_total, goal.chaptersRead, goal.target)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (goal.target <= MAX_GOAL_SEGMENTS) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(goal.target) { index ->
                    val color = if (index < goal.chaptersRead) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }
        } else {
            LinearProgressIndicator(
                progress = { (goal.chaptersRead.toFloat() / goal.target).coerceIn(0f, 1f) },
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
            )
        }
    }
}

@Composable
private fun KuroHomeRecommendedCard(
    item: KuroRecommendedManga,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                MangaCover.Book(
                    data = item.manga.asMangaCover(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    onClick = onClick,
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    shape = CircleShape,
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_rec_match_percent, item.matchPercent),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = item.manga.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = recommendationReasonText(item.reason),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            KuroLikeDislikeRow(
                isLiked = item.isLiked,
                isDisliked = item.isDisliked,
                onToggleLike = onToggleLike,
                onToggleDislike = onToggleDislike,
            )
        }
    }
}

@Composable
private fun KuroRecommendedEmptyCard(
    onClickDiscover: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_kuro_sparkles),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(MR.strings.kuro_rec_empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onClickDiscover,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(MR.strings.kuro_rec_discover_more))
            }
        }
    }
}

@Composable
private fun KuroSectionHeader(
    title: String,
    onClickAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = onClickAction) {
            Text(stringResource(MR.strings.kuro_home_view_all))
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun KuroContinueGridCard(
    item: KuroContinueItem,
    width: Dp,
    onClickCover: () -> Unit,
    onClickResume: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClickCover),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MangaCover.Book.ratio),
        ) {
            MangaCover.Book(
                data = item.history.coverData,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                onClick = onClickCover,
            )
            FilledTonalIconButton(
                onClick = onClickResume,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .size(34.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                    contentDescription = stringResource(MR.strings.kuro_home_resume),
                    modifier = Modifier.size(18.dp),
                )
            }
            val libraryManga = item.libraryManga
            if (libraryManga != null && libraryManga.totalChapters > 0) {
                LinearProgressIndicator(
                    progress = { libraryManga.readCount.toFloat() / libraryManga.totalChapters },
                    drawStopIndicator = {},
                    trackColor = Color.Black.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp),
                )
            }
        }
        Text(
            text = item.history.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.history.chapterNumber > -1) {
            Text(
                text = stringResource(
                    MR.strings.kuro_home_chapter_fmt,
                    formatChapterNumber(item.history.chapterNumber),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KuroContinueListCard(
    item: KuroContinueItem,
    onClickCover: () -> Unit,
    onClickResume: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        onClick = onClickCover,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MangaCover.Book(
                data = item.history.coverData,
                modifier = Modifier.width(52.dp),
                shape = RoundedCornerShape(8.dp),
                onClick = onClickCover,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.history.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.history.chapterNumber > -1) {
                    Text(
                        text = stringResource(
                            MR.strings.kuro_home_chapter_fmt,
                            formatChapterNumber(item.history.chapterNumber),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FilledTonalIconButton(onClick = onClickResume) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                    contentDescription = stringResource(MR.strings.kuro_home_resume),
                )
            }
        }
    }
}

@Composable
private fun KuroGridRow(
    items: List<LibraryManga>,
    columns: Int,
    onClickManga: (Long) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { item ->
            KuroLibraryCard(
                item = item,
                modifier = Modifier.weight(1f),
                onClick = { onClickManga(item.id) },
            )
        }
        repeat(columns - items.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun KuroLibraryCard(
    item: LibraryManga,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(MangaCover.Book.ratio),
        ) {
            MangaCover.Book(
                data = item.manga.asMangaCover(),
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                onClick = onClick,
            )
            if (item.unreadCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = item.unreadCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(
            text = item.manga.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun KuroMangaListCard(
    item: LibraryManga,
    sourceName: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MangaCover.Book(
                data = item.manga.asMangaCover(),
                modifier = Modifier.width(54.dp),
                shape = RoundedCornerShape(8.dp),
                onClick = onClick,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.manga.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    sourceName.takeIf { it.isNotBlank() },
                    statusDisplayName(item.manga.status),
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (item.unreadCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape,
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_home_unread_count, item.unreadCount.toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

private fun KuroCoverSize.horizontalCardWidth(): Dp = when (this) {
    KuroCoverSize.SMALL -> 104.dp
    KuroCoverSize.MEDIUM -> 124.dp
    KuroCoverSize.LARGE -> 150.dp
}

@Composable
private fun statusDisplayName(status: MangaStatus): String = when (status) {
    MangaStatus.Ongoing -> stringResource(MR.strings.ongoing)
    MangaStatus.Completed -> stringResource(MR.strings.completed)
    MangaStatus.Licensed -> stringResource(MR.strings.licensed)
    MangaStatus.PublishingFinished -> stringResource(MR.strings.publishing_finished)
    MangaStatus.Cancelled -> stringResource(MR.strings.cancelled)
    MangaStatus.OnHiatus -> stringResource(MR.strings.on_hiatus)
    MangaStatus.Dropped -> stringResource(MR.strings.dropped)
    MangaStatus.Upcoming -> stringResource(MR.strings.upcoming)
    else -> stringResource(MR.strings.unknown)
}

private const val MAX_GOAL_SEGMENTS = 10
