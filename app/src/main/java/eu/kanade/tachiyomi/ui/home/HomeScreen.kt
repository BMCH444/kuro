package eu.kanade.tachiyomi.ui.home

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEffect
import eu.kanade.presentation.kuro.glassSource
import eu.kanade.presentation.kuro.rememberGlassBackdrop
import eu.kanade.tachiyomi.ui.browse.BrowseShowExtensionsEvent
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.kuro.KuroHomeTab
import eu.kanade.tachiyomi.ui.library.LibrarySearchEvent
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.DownloadQueueRoute
import mihon.core.navigation.HistoryRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.Navigator
import mihon.core.navigation.NavigatorDisplay
import mihon.core.navigation.UpdatesRoute
import mihon.core.navigation.predictiveBackPop
import mihon.core.navigation.rememberNavigator
import mihon.core.navigation.rememberPredictiveBackNavEntryDecorator
import mihon.presentation.core.util.isTabletUi
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.LocalFloatingBarHeight
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Serializable
sealed interface TopLevelRoute : NavKey {

    val reselectEventKey: String
        get() = "TabReselectEvent:$this"

    @Composable
    fun options(): TabOptions

    @Serializable
    data object Home : TopLevelRoute {
        @Composable
        override fun options() = TabOptions(
            title = stringResource(MR.strings.kuro_tab_home),
            icon = KuroNavigationIcon.HOME,
        )
    }

    @Serializable
    data object Library : TopLevelRoute {
        @Composable
        override fun options() = TabOptions(
            title = stringResource(MR.strings.label_library),
            icon = KuroNavigationIcon.LIBRARY,
        )
    }

    @Serializable
    data object Browse : TopLevelRoute {
        @Composable
        override fun options() = TabOptions(
            title = stringResource(MR.strings.kuro_tab_discover),
            icon = KuroNavigationIcon.DISCOVER,
        )
    }

    @Serializable
    data object More : TopLevelRoute {
        @Composable
        override fun options() = TabOptions(
            title = stringResource(MR.strings.kuro_tab_me),
            icon = KuroNavigationIcon.ME,
        )
    }
}

@Composable
fun HomeScreen() {
    val tabNavigator = rememberNavigator(TopLevelRoute.Home)
    val navigator = LocalNavigator.current
    val resultEventBus = LocalResultEventBus.current
    var isBarVisible by remember { mutableStateOf(true) }
    val selectedTab = TABS.find { it == tabNavigator.current } ?: TopLevelRoute.Home
    val onClickTab: (TopLevelRoute) -> Unit = { tab ->
        if (tab == selectedTab) {
            resultEventBus.sendResult(resultKey = tab.reselectEventKey, result = Unit)
        } else {
            tabNavigator.replaceAll(tab)
        }
    }

    ResultEffect<ShowBottomNavEvent> { isBarVisible = it.visible }

    if (isTabletUi()) {
        Row {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    TABS.fastForEach { tab ->
                        RailItem(tab = tab, isSelected = tab == selectedTab, onClick = { onClickTab(tab) })
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .consumeWindowInsets(NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Start)),
            ) {
                HomeTabNavigatorDisplay(tabNavigator = tabNavigator)
            }
        }
    } else {
        val backdrop = rememberGlassBackdrop()
        Box {
            Box(modifier = Modifier.glassSource(backdrop)) {
                CompositionLocalProvider(
                    LocalFloatingBarHeight provides if (isBarVisible) KuroNavigationBarHeight else 0.dp,
                ) {
                    HomeTabNavigatorDisplay(tabNavigator = tabNavigator)
                }
            }
            KuroNavigationBar(
                tabs = TABS,
                selectedTab = selectedTab,
                isVisible = isBarVisible,
                backdrop = backdrop,
                badge = { tabBadge(it) },
                onClickTab = onClickTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    ResultEffect<TabEvent> {
        val route = when (it) {
            TabEvent.Home -> TopLevelRoute.Home
            is TabEvent.Library -> {
                if (it.query != null) resultEventBus.sendResult(LibrarySearchEvent(it.query))
                TopLevelRoute.Library
            }
            TabEvent.Updates -> {
                navigator.push(UpdatesRoute)
                return@ResultEffect
            }
            TabEvent.History -> {
                navigator.push(HistoryRoute)
                return@ResultEffect
            }
            is TabEvent.Browse -> {
                if (it.toExtensions) resultEventBus.sendResult(BrowseShowExtensionsEvent)
                TopLevelRoute.Browse
            }
            is TabEvent.More -> TopLevelRoute.More
        }
        tabNavigator.replaceAll(route)

        if (it is TabEvent.Library && it.mangaIdToOpen != null) {
            navigator.push(MangaRoute(it.mangaIdToOpen))
        }
        if (it is TabEvent.More && it.toDownloads) {
            navigator.push(DownloadQueueRoute)
        }
    }
}

@Composable
private fun HomeTabNavigatorDisplay(tabNavigator: Navigator) {
    val tabStateHolder = rememberSaveableStateHolder()
    NavigatorDisplay(
        navigator = tabNavigator,
        entryDecorators = listOf(
            remember(tabStateHolder) {
                NavEntryDecorator { entry ->
                    tabStateHolder.SaveableStateProvider(entry.contentKey) { entry.Content() }
                }
            },
            rememberPredictiveBackNavEntryDecorator(tabNavigator),
        ),
        transitionSpec = { spec },
        popTransitionSpec = { spec },
        predictivePopTransitionSpec = { predictiveBackPop() },
        entryProvider = entryProvider {
            entry<TopLevelRoute.Home> {
                KuroHomeTab()
            }

            entry<TopLevelRoute.Library> {
                LibraryTab()
            }

            entry<TopLevelRoute.Browse> {
                BrowseTab()
            }

            entry<TopLevelRoute.More> {
                MoreTab()
            }
        },
    )
}

@Composable
private fun RailItem(
    tab: TopLevelRoute,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val options = tab.options()
    NavigationRailItem(
        selected = isSelected,
        onClick = onClick,
        icon = { TabIcon(options = options, isSelected = isSelected, badge = tabBadge(tab)) },
        label = { Text(text = options.title, maxLines = 1) },
    )
}

@Composable
private fun tabBadge(tab: TopLevelRoute): TabBadge? {
    if (tab != TopLevelRoute.Library) return null
    val libraryPreferences = LocalContext.current.appGraph.libraryPreferences
    val showsCount by remember { libraryPreferences.newShowUpdatesCount }.collectAsState()
    val count by remember { libraryPreferences.newUpdatesCount }.collectAsState()
    if (!showsCount || count <= 0) return null
    return TabBadge(
        text = if (count > 99) "99+" else count.toString(),
        description = pluralStringResource(MR.plurals.notification_chapters_generic, count = count, count),
    )
}

sealed interface TabEvent {
    data object Home : TabEvent
    data class Library(val mangaIdToOpen: Long? = null, val query: String? = null) : TabEvent
    data object Updates : TabEvent
    data object History : TabEvent
    data class Browse(val toExtensions: Boolean = false) : TabEvent
    data class More(val toDownloads: Boolean) : TabEvent
}

@Suppress("ConstPropertyName")
private const val TabFadeDuration = 240

data class ShowBottomNavEvent(val visible: Boolean)

data class TabOptions(
    val title: String,
    val icon: KuroNavigationIcon,
)

private val spec = materialFadeThroughIn(
    initialScale = 0.96f,
    durationMillis = TabFadeDuration,
) togetherWith materialFadeThroughOut(durationMillis = TabFadeDuration)

private val TABS: List<TopLevelRoute> = listOf(
    TopLevelRoute.Home,
    TopLevelRoute.Library,
    TopLevelRoute.Browse,
    TopLevelRoute.More,
)
