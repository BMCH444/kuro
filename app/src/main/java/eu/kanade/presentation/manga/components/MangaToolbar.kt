package eu.kanade.presentation.manga.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.DownloadDropdownMenu
import eu.kanade.presentation.manga.DownloadAction
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.FlipToBack
import mihon.icons.materialsymbols.rounded.Image
import mihon.icons.materialsymbols.rounded.SelectAll
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active

@Composable
fun MangaToolbar(
    title: String,
    hasFilters: Boolean,
    navigateUp: () -> Unit,
    onClickChangeCover: () -> Unit,
    onClickFilter: (() -> Unit)? = null,
    onClickShare: (() -> Unit)?,
    onClickDownload: ((DownloadAction) -> Unit)? = null,
    onClickEditCategory: (() -> Unit)?,
    onClickRefresh: () -> Unit,
    onClickMigrate: (() -> Unit)?,
    isNovel: Boolean,
    onClickFindOtherVersion: () -> Unit,
    onClickEditNotes: () -> Unit,
    onClickSmartDownload: (() -> Unit)? = null,
    isInUpNext: Boolean = false,
    onToggleUpNext: (() -> Unit)? = null,
    isInSecretShelf: Boolean = false,
    onToggleSecretShelf: (() -> Unit)? = null,
    onClickTracking: (() -> Unit)? = null,
    onClickWebView: (() -> Unit)? = null,
    onClickInterval: (() -> Unit)? = null,

    // For action mode
    actionModeCounter: Int,
    onCancelActionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,

    titleAlphaProvider: () -> Float,
    backgroundAlphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val isActionMode = actionModeCounter > 0
    AppBar(
        titleContent = {
            if (isActionMode) {
                AppBarTitle(actionModeCounter.toString())
            } else {
                AppBarTitle(title, modifier = Modifier.alpha(titleAlphaProvider()))
            }
        },
        modifier = modifier,
        backgroundColor = MaterialTheme.colorScheme
            .surfaceColorAtElevation(3.dp)
            .copy(alpha = if (isActionMode) 1f else backgroundAlphaProvider()),
        navigateUp = navigateUp,
        actions = {
            var downloadExpanded by remember { mutableStateOf(false) }
            if (onClickDownload != null) {
                val onDismissRequest = { downloadExpanded = false }
                DownloadDropdownMenu(
                    expanded = downloadExpanded,
                    onDismissRequest = onDismissRequest,
                    onDownloadClicked = onClickDownload,
                )
            }

            val filterTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current
            AppBarActions(
                actions = buildList {
                    if (isActionMode) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_all),
                                icon = MaterialSymbols.Rounded.SelectAll,
                                onClick = onSelectAll,
                            ),
                        )
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_inverse),
                                icon = MaterialSymbols.Rounded.FlipToBack,
                                onClick = onInvertSelection,
                            ),
                        )
                        return@buildList
                    }
                    add(
                        AppBar.Action(
                            title = stringResource(MR.strings.kuro_cover_change),
                            icon = MaterialSymbols.Rounded.Image,
                            onClick = onClickChangeCover,
                        ),
                    )
                    if (onClickDownload != null) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.manga_download),
                                icon = MaterialSymbols.Rounded.Download,
                                onClick = { downloadExpanded = !downloadExpanded },
                            ),
                        )
                    }
                    if (onClickFilter != null) {
                        add(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_filter),
                                icon = MaterialSymbols.Rounded.FilterList,
                                iconTint = filterTint,
                                onClick = onClickFilter,
                            ),
                        )
                    }
                    if (onClickTracking != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.manga_tracking_tab),
                                onClick = onClickTracking,
                            ),
                        )
                    }
                    if (onClickWebView != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_open_in_web_view),
                                onClick = onClickWebView,
                            ),
                        )
                    }
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_webview_refresh),
                            onClick = onClickRefresh,
                        ),
                    )
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(
                                if (isNovel) MR.strings.kuro_novel_find_comic else MR.strings.kuro_novel_find_novel,
                            ),
                            onClick = onClickFindOtherVersion,
                        ),
                    )
                    if (onClickInterval != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.kuro_manga_update_frequency),
                                onClick = onClickInterval,
                            ),
                        )
                    }
                    if (onClickEditCategory != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_edit_categories),
                                onClick = onClickEditCategory,
                            ),
                        )
                    }
                    if (onClickSmartDownload != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.kuro_dl_sheet_title),
                                onClick = onClickSmartDownload,
                            ),
                        )
                    }
                    if (onToggleUpNext != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(
                                    if (isInUpNext) MR.strings.kuro_up_next_remove else MR.strings.kuro_up_next_add,
                                ),
                                onClick = onToggleUpNext,
                            ),
                        )
                    }
                    if (onToggleSecretShelf != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(
                                    if (isInSecretShelf) {
                                        MR.strings.kuro_stealth_remove_action
                                    } else {
                                        MR.strings.kuro_stealth_add_action
                                    },
                                ),
                                onClick = onToggleSecretShelf,
                            ),
                        )
                    }
                    if (onClickMigrate != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_migrate),
                                onClick = onClickMigrate,
                            ),
                        )
                    }
                    if (onClickShare != null) {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_share),
                                onClick = onClickShare,
                            ),
                        )
                    }
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_notes),
                            onClick = onClickEditNotes,
                        ),
                    )
                },
            )
        },
        isActionMode = isActionMode,
        onCancelActionMode = onCancelActionMode,
    )
}
