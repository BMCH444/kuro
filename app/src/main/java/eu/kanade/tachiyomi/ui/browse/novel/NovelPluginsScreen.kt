package eu.kanade.tachiyomi.ui.browse.novel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.kuro.KuroGlassCard
import eu.kanade.presentation.kuro.KuroGradientPillButton
import eu.kanade.presentation.kuro.KuroSheetDragHandle
import eu.kanade.tachiyomi.novel.plugin.NovelPlugin
import eu.kanade.tachiyomi.novel.plugin.NovelPluginManager
import mihon.core.navigation.BrowseSourceRoute
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Storage
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun NovelPluginsScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = metroViewModel<NovelPluginsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRepositories by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is NovelPluginsViewModel.Event.InstallFailed -> snackbarHostState.showSnackbar(
                    context.stringResource(MR.strings.kuro_novel_install_failed, event.name),
                )
            }
        }
    }

    BackHandler(enabled = state.query != null) { viewModel.search(null) }

    Scaffold(
        topBar = { scrollBehavior ->
            SearchToolbar(
                titleContent = { AppBarTitle(stringResource(MR.strings.kuro_novel_sources)) },
                placeholderText = stringResource(MR.strings.kuro_novel_search_sources),
                navigateUp = navigator::pop,
                searchQuery = state.query,
                onChangeSearchQuery = viewModel::search,
                actions = {
                    AppBarActions(
                        listOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.kuro_novel_lists),
                                icon = MaterialSymbols.Rounded.Storage,
                                onClick = { showRepositories = true },
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            state.repositories.isEmpty() && state.installed.isEmpty() && state.query == null -> {
                NoRepositories(
                    isAdding = state.isAddingRepository,
                    hasFailed = state.repositoryError,
                    onAdd = viewModel::addRepository,
                    modifier = Modifier.padding(contentPadding),
                )
            }
            else -> PluginList(
                state = state,
                contentPadding = contentPadding,
                onSelectLanguage = viewModel::selectLanguage,
                onOpen = { navigator.push(BrowseSourceRoute(it.sourceId, null)) },
                onInstall = viewModel::install,
                onUninstall = viewModel::uninstall,
            )
        }
    }

    if (showRepositories) {
        RepositoriesSheet(
            state = state,
            onAdd = viewModel::addRepository,
            onRemove = viewModel::removeRepository,
            onDismissRequest = { showRepositories = false },
        )
    }
}

@Composable
private fun PluginList(
    state: NovelPluginsViewModel.State,
    contentPadding: PaddingValues,
    onSelectLanguage: (String?) -> Unit,
    onOpen: (NovelPlugin) -> Unit,
    onInstall: (NovelPlugin) -> Unit,
    onUninstall: (NovelPlugin) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(LocalLayoutDirection.current) + 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.isRefreshing) {
            item(key = "refreshing") { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        if (state.installed.isNotEmpty()) {
            item(key = "installed_title") { SectionTitle(stringResource(MR.strings.kuro_novel_installed)) }
            items(state.installed, key = { it.id }) { plugin ->
                PluginRow(
                    plugin = plugin,
                    onClick = { onOpen(plugin) },
                    modifier = Modifier.animateItem(),
                ) {
                    IconButton(onClick = { onUninstall(plugin) }) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Delete,
                            contentDescription = stringResource(MR.strings.action_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (state.languages.isNotEmpty()) {
            item(key = "available_title") { SectionTitle(stringResource(MR.strings.kuro_novel_available)) }
            item(key = "languages") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "all") {
                        FilterChip(
                            selected = state.language == null,
                            onClick = { onSelectLanguage(null) },
                            label = { Text(stringResource(MR.strings.all)) },
                        )
                    }
                    items(state.languages, key = { "language_$it" }) { language ->
                        FilterChip(
                            selected = state.language == language,
                            onClick = { onSelectLanguage(language) },
                            label = { Text(language) },
                        )
                    }
                }
            }
            items(state.available, key = { it.id }) { plugin ->
                PluginRow(
                    plugin = plugin,
                    onClick = { onInstall(plugin) },
                    modifier = Modifier.animateItem(),
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        if (plugin.id in state.installingIds) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Add,
                                contentDescription = stringResource(MR.strings.action_add),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        if (!state.isRefreshing && state.available.isEmpty() && state.installed.isEmpty()) {
            item(key = "no_match") {
                Text(
                    text = stringResource(
                        if (state.unreadableRepositories.isEmpty()) {
                            MR.strings.kuro_novel_no_match
                        } else {
                            MR.strings.kuro_novel_list_failed
                        },
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

@Composable
private fun PluginRow(
    plugin: NovelPlugin,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceContainerHighest)
            AsyncImage(
                model = plugin.iconUrl,
                contentDescription = null,
                placeholder = placeholder,
                error = placeholder,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    // Sites draw their icons for a white page, and many are black and see-through
                    .background(Color.White),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plugin.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${plugin.language} · ${plugin.site.removePrefix("https://").trimEnd('/')}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            action()
        }
    }
}

@Composable
private fun NoRepositories(
    isAdding: Boolean,
    hasFailed: Boolean,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "intro") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 24.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Book,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = stringResource(MR.strings.kuro_novel_no_sources_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(MR.strings.kuro_novel_lists_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item(key = "community") { CommunityListCard(isAdding = isAdding, onAdd = onAdd) }
        item(key = "link") { RepositoryLinkField(isAdding = isAdding, hasFailed = hasFailed, onAdd = onAdd) }
    }
}

@Composable
private fun CommunityListCard(isAdding: Boolean, onAdd: (String) -> Unit) {
    KuroGlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(MR.strings.kuro_novel_community_list),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(MR.strings.kuro_novel_community_list_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            KuroGradientPillButton(
                text = stringResource(
                    if (isAdding) MR.strings.extensionStoresScreen_addStore_processing else MR.strings.action_add,
                ),
                onClick = { onAdd(NovelPluginManager.LNREADER_REPOSITORY) },
                enabled = !isAdding,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun RepositoryLinkField(isAdding: Boolean, hasFailed: Boolean, onAdd: (String) -> Unit) {
    val link = rememberTextFieldState()
    OutlinedTextField(
        state = link,
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = RoundedCornerShape(18.dp),
        label = { Text(stringResource(MR.strings.kuro_novel_list_link)) },
        isError = hasFailed,
        supportingText = if (hasFailed) {
            { Text(stringResource(MR.strings.kuro_novel_list_failed)) }
        } else {
            null
        },
        trailingIcon = {
            TextButton(
                onClick = { onAdd(link.text.toString()) },
                enabled = !isAdding && link.text.startsWith("https://"),
            ) {
                Text(stringResource(MR.strings.action_add))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RepositoriesSheet(
    state: NovelPluginsViewModel.State,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KuroSheetDragHandle()
            Text(
                text = stringResource(MR.strings.kuro_novel_lists),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            state.repositories.forEach { url ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (url == NovelPluginManager.LNREADER_REPOSITORY) {
                            Text(
                                text = stringResource(MR.strings.kuro_novel_community_list),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (url in state.unreadableRepositories) {
                            Text(
                                text = stringResource(MR.strings.kuro_novel_list_failed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    IconButton(onClick = { onRemove(url) }) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Delete,
                            contentDescription = stringResource(MR.strings.action_delete),
                        )
                    }
                }
            }
            if (NovelPluginManager.LNREADER_REPOSITORY !in state.repositories) {
                CommunityListCard(isAdding = state.isAddingRepository, onAdd = onAdd)
            }
            RepositoryLinkField(
                isAdding = state.isAddingRepository,
                hasFailed = state.repositoryError,
                onAdd = onAdd,
            )
        }
    }
}
