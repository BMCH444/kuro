package eu.kanade.presentation.kuro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.tachiyomi.ui.kuro.KuroBrowseStorefrontState
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Keep
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.roundedfilled.Keep
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal

/** Where Discover takes its titles from: every source mixed together or one of them, and how each is doing. */
@Composable
internal fun KuroSourceSheet(
    state: KuroBrowseStorefrontState,
    onDismissRequest: () -> Unit,
    onSelectAllSources: () -> Unit,
    onSelectSource: (Long) -> Unit,
    onMovePriority: (Long, Int) -> Unit,
    onResetPriority: () -> Unit,
    onTogglePin: (Source) -> Unit,
    onOpenWebView: () -> Unit,
    onOpenSourceSettings: () -> Unit,
    onOpenAllSources: () -> Unit,
    onOpenMigrate: () -> Unit,
) {
    var isOrdering by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val shownSources = remember(state.priorityOrderedSources, query) {
        state.priorityOrderedSources.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(modifier = Modifier.navigationBarsPadding().padding(top = 16.dp)) {
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(MR.strings.label_sources),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (isOrdering) {
                    TextButton(onClick = onResetPriority) { Text(stringResource(MR.strings.action_reset)) }
                }
                if (state.availableSources.size > 1) {
                    TextButton(onClick = { isOrdering = !isOrdering }) {
                        Text(
                            stringResource(
                                if (isOrdering) MR.strings.action_ok else MR.strings.kuro_discover_order_sources,
                            ),
                        )
                    }
                }
            }
            if (isOrdering) {
                Text(
                    text = stringResource(MR.strings.kuro_discover_order_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            } else if (state.availableSources.size > MANY_SOURCES) {
                SourceSearchField(query = query, onQueryChange = { query = it })
            }
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                if (!isOrdering && query.isBlank() && state.availableSources.size > 1) {
                    item(key = "all_sources") {
                        AllSourcesRow(isSelected = state.browsesAll, onClick = onSelectAllSources)
                    }
                }
                val rows = if (isOrdering) state.priorityOrderedSources else shownSources
                itemsIndexed(rows, key = { _, source -> source.id }) { index, source ->
                    SourceRow(
                        source = source,
                        status = sourceStatus(state, source.id),
                        isSelected = !isOrdering && !state.browsesAll && source.id == state.primarySource?.id,
                        onClick = { if (!isOrdering) onSelectSource(source.id) },
                        modifier = Modifier.animateItem(),
                    ) {
                        if (isOrdering) {
                            OrderButton(MaterialSymbols.Rounded.KeyboardArrowUp, isEnabled = index > 0) {
                                onMovePriority(source.id, -1)
                            }
                            OrderButton(MaterialSymbols.Rounded.KeyboardArrowDown, isEnabled = index < rows.lastIndex) {
                                onMovePriority(source.id, 1)
                            }
                        } else {
                            PinButton(isPinned = Pin.Pinned in source.pin, onClick = { onTogglePin(source) })
                        }
                    }
                }
            }
            HorizontalDivider()
            SourceSheetActions(
                state = state,
                onOpenWebView = onOpenWebView,
                onOpenSourceSettings = onOpenSourceSettings,
                onOpenAllSources = onOpenAllSources,
                onOpenMigrate = onOpenMigrate,
                onLeave = onDismissRequest,
            )
        }
    }
}

private data class SourceStatus(val text: String, val isFailing: Boolean)

@Composable
private fun sourceStatus(state: KuroBrowseStorefrontState, sourceId: Long): SourceStatus? {
    if (sourceId !in state.sourceErrors) return null
    val error = state.sourceErrors[sourceId]
    return SourceStatus(
        text = if (error == null) {
            stringResource(MR.strings.kuro_discover_source_works)
        } else {
            stringResource(MR.strings.kuro_discover_source_fails)
        },
        isFailing = error != null,
    )
}

@Composable
private fun AllSourcesRow(isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Explore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(MR.strings.kuro_discover_all_sources),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(MR.strings.kuro_discover_all_sources_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isSelected) SelectedMark()
    }
}

@Composable
private fun SourceRow(
    source: Source,
    status: SourceStatus?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 20.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KuroCompactSourceIcon(sourceId = source.id, isLocal = source.isLocal(), size = 36.dp)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                text = source.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = LocaleHelper.getSourceDisplayName(source.lang, LocalContext.current),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (status != null) {
                    Text(
                        text = status.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status.isFailing) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }
        }
        if (isSelected) SelectedMark()
        actions()
    }
}

@Composable
private fun SelectedMark() {
    Icon(
        imageVector = MaterialSymbols.Rounded.Check,
        contentDescription = stringResource(MR.strings.selected),
        tint = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun PinButton(isPinned: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = if (isPinned) MaterialSymbols.RoundedFilled.Keep else MaterialSymbols.Rounded.Keep,
            contentDescription = stringResource(if (isPinned) MR.strings.action_unpin else MR.strings.action_pin),
            tint = if (isPinned) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun OrderButton(icon: ImageVector, isEnabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = isEnabled) {
        Icon(imageVector = icon, contentDescription = null)
    }
}

@Composable
private fun SourceSearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(stringResource(MR.strings.kuro_browse_filter_sites_hint)) },
        leadingIcon = { Icon(imageVector = MaterialSymbols.Rounded.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Close,
                        contentDescription = stringResource(MR.strings.action_reset),
                    )
                }
            }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
    )
}

@Composable
private fun SourceSheetActions(
    state: KuroBrowseStorefrontState,
    onOpenWebView: () -> Unit,
    onOpenSourceSettings: () -> Unit,
    onOpenAllSources: () -> Unit,
    onOpenMigrate: () -> Unit,
    onLeave: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = {
                onLeave()
                onOpenAllSources()
            },
        ) {
            Text(stringResource(MR.strings.kuro_discover_manage))
        }
        TextButton(
            onClick = {
                onLeave()
                onOpenMigrate()
            },
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Text(text = stringResource(MR.strings.label_migration), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (state.browsesAll) return@Row
        if (state.primaryHomeUrl != null) {
            IconButton(
                onClick = {
                    onLeave()
                    onOpenWebView()
                },
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Public,
                    contentDescription = stringResource(MR.strings.action_open_in_web_view),
                )
            }
        }
        if (state.isPrimaryConfigurable) {
            IconButton(
                onClick = {
                    onLeave()
                    onOpenSourceSettings()
                },
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Settings,
                    contentDescription = stringResource(MR.strings.action_settings),
                )
            }
        }
    }
}

private const val MANY_SOURCES = 8
