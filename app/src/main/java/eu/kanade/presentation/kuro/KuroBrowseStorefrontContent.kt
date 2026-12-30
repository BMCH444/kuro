package eu.kanade.presentation.kuro

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.presentation.browse.components.InLibraryBadge
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.library.components.MangaComfortableGridItem
import eu.kanade.presentation.library.components.MangaListItem
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.coil.InstalledSourceIcon
import eu.kanade.tachiyomi.data.coil.TrimTransparentEdgesTransformation
import eu.kanade.tachiyomi.ui.kuro.KuroBrowseStorefrontState
import eu.kanade.tachiyomi.ui.kuro.KuroFeedError
import eu.kanade.tachiyomi.ui.kuro.KuroStorefrontFeedMode
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal

@Composable
fun KuroBrowseStorefrontContent(
    state: KuroBrowseStorefrontState,
    columns: GridCells,
    skeletonColumnCount: Int,
    observeManga: @Composable (Manga) -> State<Manga>,
    onSelectContentType: (KuroContentType) -> Unit,
    onOpenSwitcher: () -> Unit,
    onCloseSwitcher: () -> Unit,
    onSelectAllSources: () -> Unit,
    onSelectPrimarySource: (Long) -> Unit,
    onMovePriority: (Long, Int) -> Unit,
    onResetPriority: () -> Unit,
    onTogglePin: (Source) -> Unit,
    onSelectFeedMode: (KuroStorefrontFeedMode) -> Unit,
    onRetryFeed: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleDisplayMode: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenGenres: (String?) -> Unit,
    onOpenExtensions: () -> Unit,
    onUpdateExtensions: () -> Unit,
    onOpenMigrate: () -> Unit,
    onOpenAllSources: () -> Unit,
    onOpenWebView: () -> Unit,
    onOpenSourceSettings: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickManga: (Manga) -> Unit,
) {
    val backdrop = rememberGlassBackdrop()
    val gridState = rememberLazyGridState()
    val isScrolled by remember { derivedStateOf { gridState.canScrollBackward } }

    Scaffold(
        topBar = {
            Column(modifier = if (isScrolled) Modifier.glass(backdrop, KuroGlassHeaderShape) else Modifier) {
                Row(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(start = 16.dp, top = 8.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KuroContentTypeSwitch(selected = state.contentType, onSelect = onSelectContentType)
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Search,
                            contentDescription = stringResource(MR.strings.action_search),
                        )
                    }
                }
                if (state.availableSources.isNotEmpty()) {
                    DiscoverControls(
                        state = state,
                        onOpenSources = onOpenSwitcher,
                        onSelectFeedMode = onSelectFeedMode,
                        onOpenFilters = onOpenFilterSheet,
                        onToggleDisplayMode = onToggleDisplayMode,
                    )
                }
            }
        },
    ) { contentPadding ->
        KuroStorefrontFeedView(
            gridState = gridState,
            state = state,
            columns = columns,
            skeletonColumnCount = skeletonColumnCount,
            contentPadding = contentPadding,
            observeManga = observeManga,
            onOpenExtensions = onOpenExtensions,
            onUpdateExtensions = onUpdateExtensions,
            onOpenGenres = onOpenGenres,
            onOpenWebView = onOpenWebView,
            onRetryFeed = onRetryFeed,
            onLoadMore = onLoadMore,
            onClickManga = onClickManga,
            onLongClickManga = onLongClickManga,
            modifier = Modifier.glassSource(backdrop),
        )
    }

    if (state.switcherOpen) {
        KuroSourceSheet(
            state = state,
            onDismissRequest = onCloseSwitcher,
            onSelectAllSources = onSelectAllSources,
            onSelectSource = onSelectPrimarySource,
            onMovePriority = onMovePriority,
            onResetPriority = onResetPriority,
            onTogglePin = onTogglePin,
            onOpenWebView = onOpenWebView,
            onOpenSourceSettings = onOpenSourceSettings,
            onOpenAllSources = onOpenAllSources,
            onOpenMigrate = onOpenMigrate,
        )
    }
}

/** What is shown, in which order and narrowed down to what. */
@Composable
private fun DiscoverControls(
    state: KuroBrowseStorefrontState,
    onOpenSources: () -> Unit,
    onSelectFeedMode: (KuroStorefrontFeedMode) -> Unit,
    onOpenFilters: () -> Unit,
    onToggleDisplayMode: () -> Unit,
) {
    var showsOrders by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ControlPill(
            label = if (state.browsesAll) {
                stringResource(MR.strings.kuro_discover_all_sources)
            } else {
                state.primarySource?.name ?: stringResource(MR.strings.label_sources)
            },
            onClick = onOpenSources,
            modifier = Modifier.weight(1f, fill = false),
        )
        Box(modifier = Modifier.weight(1f, fill = false)) {
            ControlPill(
                label = stringResource(
                    when (state.feedMode) {
                        KuroStorefrontFeedMode.POPULAR -> MR.strings.kuro_discover_most_popular
                        KuroStorefrontFeedMode.LATEST -> MR.strings.latest
                        KuroStorefrontFeedMode.FILTERED -> MR.strings.kuro_discover_filtered
                    },
                ),
                onClick = { showsOrders = true },
            )
            DropdownMenu(expanded = showsOrders, onDismissRequest = { showsOrders = false }) {
                val modes = listOfNotNull(
                    KuroStorefrontFeedMode.POPULAR to MR.strings.kuro_discover_most_popular,
                    (KuroStorefrontFeedMode.LATEST to MR.strings.latest).takeIf { state.supportsLatest },
                )
                modes.forEach { (mode, labelRes) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(labelRes)) },
                        trailingIcon = if (state.feedMode == mode) {
                            { Icon(imageVector = MaterialSymbols.Rounded.Check, contentDescription = null) }
                        } else {
                            null
                        },
                        onClick = {
                            showsOrders = false
                            onSelectFeedMode(mode)
                        },
                    )
                }
                HorizontalDivider()
                val isList = state.displayMode == LibraryDisplayMode.List
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (isList) MR.strings.kuro_browse_view_grid else MR.strings.kuro_browse_view_list,
                            ),
                        )
                    },
                    onClick = {
                        showsOrders = false
                        onToggleDisplayMode()
                    },
                )
            }
        }
        if (state.browsesAll || state.filters.isNotEmpty()) {
            ControlPill(
                label = stringResource(MR.strings.action_filter),
                isActive = state.feedMode == KuroStorefrontFeedMode.FILTERED,
                onClick = onOpenFilters,
            )
        }
    }
}

@Composable
private fun ControlPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = if (isActive) colors.primaryContainer else colors.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 9.dp, end = 10.dp, bottom = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun KuroStorefrontFeedView(
    gridState: LazyGridState,
    state: KuroBrowseStorefrontState,
    columns: GridCells,
    skeletonColumnCount: Int,
    contentPadding: PaddingValues,
    observeManga: @Composable (Manga) -> State<Manga>,
    onOpenExtensions: () -> Unit,
    onUpdateExtensions: () -> Unit,
    onOpenGenres: (String?) -> Unit,
    onOpenWebView: () -> Unit,
    onRetryFeed: () -> Unit,
    onLoadMore: () -> Unit,
    onClickManga: (Manga) -> Unit,
    onLongClickManga: (Manga) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.isInitializing && state.availableSources.isEmpty()) {
        val isNovels = state.contentType == KuroContentType.NOVELS
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            KuroGlassCard(highlightBorder = true) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isNovels) {
                                MR.strings.kuro_novel_no_sources_title
                            } else {
                                MR.strings.kuro_browse_no_sources_title
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(
                            if (isNovels) {
                                MR.strings.kuro_novel_no_sources_sub
                            } else {
                                MR.strings.kuro_browse_no_sources_sub
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    KuroGradientPillButton(
                        text = stringResource(
                            if (isNovels) {
                                MR.strings.kuro_novel_add_sources
                            } else {
                                MR.strings.kuro_browse_install_extensions
                            },
                        ),
                        onClick = onOpenExtensions,
                    )
                }
            }
        }
        return
    }

    val activeItems = state.feed.items
    val isLoading = state.isInitializing || (state.feed.isLoading && activeItems.isEmpty())
    val isListMode = state.displayMode == LibraryDisplayMode.List
    val effectiveColumns = if (isListMode && !isLoading) GridCells.Fixed(1) else columns

    val skeletonBrush = rememberKuroShimmerBrush()

    LazyVerticalGrid(
        state = gridState,
        columns = effectiveColumns,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 11.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            end = 11.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (state.extensionUpdatesCount > 0 && state.contentType == KuroContentType.COMICS) {
            item(key = "discover_updates", span = { GridItemSpan(maxLineSpan) }) {
                KuroSourceUpdatesCard(
                    count = state.extensionUpdatesCount,
                    isUpdating = state.isUpdatingExtensions,
                    onUpdateAll = onUpdateExtensions,
                )
            }
        }

        if (state.genres.isNotEmpty()) {
            item(key = "discover_genres", span = { GridItemSpan(maxLineSpan) }) {
                KuroDiscoverGenres(
                    genres = state.genres,
                    onOpenGenre = onOpenGenres,
                    onOpenAll = { onOpenGenres(null) },
                )
            }
        }

        if (isLoading) {
            items(skeletonColumnCount * 3) {
                KuroSkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(MangaCover.Book.ratio),
                    shape = RoundedCornerShape(14.dp),
                    brush = skeletonBrush,
                )
            }
            return@LazyVerticalGrid
        }

        if (activeItems.isEmpty()) {
            item(key = "discover_message", span = { GridItemSpan(maxLineSpan) }) {
                KuroDiscoverMessage(
                    text = state.feed.error?.asText() ?: stringResource(MR.strings.no_results_found),
                    onRetry = onRetryFeed,
                    onOpenWebView = onOpenWebView.takeIf { state.primaryHomeUrl != null },
                )
            }
            return@LazyVerticalGrid
        }

        itemsIndexed(
            items = activeItems,
            key = { _, item -> "${state.feedMode}_${item.id}" },
        ) { index, rawManga ->
            if (index >= activeItems.size - 4 && state.feed.hasNext && !state.feed.isLoading) {
                LaunchedEffect(index, activeItems.size, state.feedMode) {
                    onLoadMore()
                }
            }
            val liveManga by observeManga(rawManga)
            if (isListMode) {
                MangaListItem(
                    title = liveManga.title,
                    coverData = liveManga.asMangaCover(),
                    badge = { InLibraryBadge(enabled = liveManga.favorite) },
                    onClick = { onClickManga(liveManga) },
                    onLongClick = { onLongClickManga(liveManga) },
                )
            } else {
                MangaComfortableGridItem(
                    title = liveManga.title,
                    coverData = liveManga.asMangaCover(),
                    coverBadgeEnd = { InLibraryBadge(enabled = liveManga.favorite) },
                    onClick = { onClickManga(liveManga) },
                    onLongClick = { onLongClickManga(liveManga) },
                )
            }
        }

        if (state.feed.isLoading || state.feed.hasNext) {
            item(key = "storefront_footer_loader", span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.feed.isLoading) {
                        val brush = rememberKuroShimmerBrush()
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(36.dp),
                            shape = CircleShape,
                            brush = brush,
                        )
                    } else {
                        OutlinedButton(onClick = onLoadMore) {
                            Text(stringResource(MR.strings.kuro_browse_load_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun KuroCompactSourceIcon(
    sourceId: Long,
    isLocal: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val iconShape = RoundedCornerShape(percent = 30)
    if (isLocal) {
        Image(
            painter = painterResource(R.mipmap.ic_local_source),
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(iconShape),
        )
    } else {
        val defaultIcon = painterResource(R.mipmap.ic_default_source)
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(InstalledSourceIcon(sourceId))
                .transformations(TrimTransparentEdgesTransformation)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = defaultIcon,
            error = defaultIcon,
            modifier = modifier
                .size(size)
                .clip(iconShape)
                // Sites draw their icons for a white page, and many are black and see-through
                .then(if (isNovelSource(sourceId)) Modifier.background(Color.White) else Modifier),
        )
    }
}

@Composable
internal fun KuroFeedError.asText(): String = when (this) {
    KuroFeedError.SourceNotInstalled -> stringResource(MR.strings.kuro_browse_source_not_installed)
    KuroFeedError.TimedOut -> stringResource(MR.strings.kuro_browse_request_timed_out)
    KuroFeedError.FailedToLoad -> stringResource(MR.strings.kuro_browse_failed_to_load)
    is KuroFeedError.Custom -> message
}
