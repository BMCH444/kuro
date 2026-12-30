package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.navigation3.runtime.NavKey
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.kuro.KuroGlassCard
import eu.kanade.presentation.more.settings.screen.about.getVersionName
import kotlinx.serialization.Serializable
import mihon.core.navigation.AboutRoute
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.Navigator
import mihon.core.navigation.SettingsSearchRoute
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ChromeReaderMode
import mihon.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import mihon.icons.materialsymbols.rounded.Code
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.FormatSize
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Security
import mihon.icons.materialsymbols.rounded.Storage
import mihon.icons.materialsymbols.rounded.Sync
import mihon.icons.materialsymbols.rounded.Translate
import mihon.presentation.core.util.isTabletUi
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Serializable
data object SettingsMainScreen : NavKey {

    @Composable
    private fun getPalerSurface(): Color {
        val surface = MaterialTheme.colorScheme.surface
        val dark = isSystemInDarkTheme()
        return remember(surface, dark) {
            val arr = FloatArray(3)
            ColorUtils.colorToHSL(surface.toArgb(), arr)
            arr[2] = if (dark) {
                arr[2] - 0.05f
            } else {
                arr[2] + 0.02f
            }.coerceIn(0f, 1f)
            Color.hsl(arr[0], arr[1], arr[2])
        }
    }

    @Composable
    fun Content() {
        val navigator = LocalNavigator.current
        val twoPane = isTabletUi()
        val containerColor = if (twoPane) getPalerSurface() else MaterialTheme.colorScheme.surface
        val topBarState = rememberTopAppBarState()

        Scaffold(
            topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(topBarState),
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.label_settings),
                    navigateUp = {
                        navigator.popTo { it == SettingsMainScreen }
                        navigator.pop()
                    },
                    actions = {
                        if (twoPane) {
                            AppBarActions(
                                listOf(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_search),
                                        icon = MaterialSymbols.Rounded.Search,
                                        onClick = { navigator.navigate(SettingsSearchRoute, twoPane = true) },
                                    ),
                                ),
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            containerColor = containerColor,
            content = { contentPadding ->
                val openScreen = if (twoPane) {
                    navigator.routes.takeLastWhile { it != SettingsMainScreen }.firstOrNull()
                } else {
                    null
                }

                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!twoPane) {
                        item(key = "kuro_settings_search_bar") {
                            SearchBar(onClick = { navigator.push(SettingsSearchRoute) })
                        }
                    }
                    items(items = SettingsGroup.entries, key = { it }) { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(group.titleRes),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp).semantics { heading() },
                            )
                            KuroGlassCard(shape = RoundedCornerShape(22.dp)) {
                                group.items.forEach { item ->
                                    ItemRow(
                                        item = item,
                                        isOpen = item.screen == openScreen,
                                        onClick = { navigator.navigate(item.screen, twoPane) },
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
    }

    private fun Navigator.navigate(screen: NavKey, twoPane: Boolean) {
        if (twoPane) popTo { it == SettingsMainScreen }
        push(screen)
    }
}

@Composable
private fun SearchBar(onClick: () -> Unit) {
    KuroGlassCard(onClick = onClick, shape = RoundedCornerShape(22.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(MR.strings.action_search_settings),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ItemRow(item: SettingsItem, isOpen: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isOpen) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(imageVector = item.icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(item.titleRes), style = MaterialTheme.typography.titleMedium)
            Text(
                text = item.value(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** A page of settings. [value] tells what is chosen there now. */
private class SettingsItem(
    val titleRes: StringResource,
    val icon: ImageVector,
    val screen: NavKey,
    val value: @Composable () -> String,
)

private enum class SettingsGroup(val titleRes: StringResource, val items: List<SettingsItem>) {
    READING(
        MR.strings.kuro_settings_group_reading,
        listOf(
            SettingsItem(
                titleRes = MR.strings.kuro_settings_comic_reader,
                icon = MaterialSymbols.AutoMirroredRounded.ChromeReaderMode,
                screen = SettingsReaderScreen,
                value = { comicReaderValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.kuro_settings_novel_reader,
                icon = MaterialSymbols.Rounded.FormatSize,
                screen = SettingsNovelReaderScreen,
                value = { novelReaderValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.kuro_settings_translation,
                icon = MaterialSymbols.Rounded.Translate,
                screen = SettingsTranslationScreen,
                value = { translationValue() },
            ),
        ),
    ),
    APP(
        MR.strings.kuro_settings_group_app,
        listOf(
            SettingsItem(
                titleRes = MR.strings.pref_category_appearance,
                icon = MaterialSymbols.Rounded.Palette,
                screen = SettingsAppearanceScreen,
                value = { appearanceValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.kuro_settings_library_and_goal,
                icon = MaterialSymbols.Rounded.CollectionsBookmark,
                screen = SettingsLibraryScreen,
                value = { libraryValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.pref_category_downloads,
                icon = MaterialSymbols.Rounded.Download,
                screen = SettingsDownloadScreen,
                value = { downloadsValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.label_sources,
                icon = MaterialSymbols.Rounded.Explore,
                screen = SettingsBrowseScreen,
                value = { sourcesValue() },
            ),
        ),
    ),
    DATA(
        MR.strings.kuro_settings_group_data,
        listOf(
            SettingsItem(
                titleRes = MR.strings.label_data_storage,
                icon = MaterialSymbols.Rounded.Storage,
                screen = SettingsDataScreen,
                value = { backupValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.pref_category_tracking,
                icon = MaterialSymbols.Rounded.Sync,
                screen = SettingsTrackingScreen,
                value = { trackingValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.pref_category_security,
                icon = MaterialSymbols.Rounded.Security,
                screen = SettingsSecurityScreen,
                value = { securityValue() },
            ),
            SettingsItem(
                titleRes = MR.strings.pref_category_advanced,
                icon = MaterialSymbols.Rounded.Code,
                screen = SettingsAdvancedScreen,
                value = { stringResource(MR.strings.pref_advanced_summary) },
            ),
            SettingsItem(
                titleRes = MR.strings.pref_category_about,
                icon = MaterialSymbols.Rounded.Info,
                screen = AboutRoute,
                value = { "${stringResource(MR.strings.app_name)} ${getVersionName(buildTime = null)}" },
            ),
        ),
    ),
}

/**
 * Opens settings at [screen], or at the main screen if null. In two panes, reuses open settings as the list pane and
 * shows Appearance when no [screen] is given.
 */
fun Navigator.openSettings(screen: NavKey? = null, twoPane: Boolean) {
    if (!twoPane) {
        push(screen ?: SettingsMainScreen)
        return
    }
    if (!popTo { it == SettingsMainScreen }) push(SettingsMainScreen)
    push(screen ?: SettingsAppearanceScreen)
}
