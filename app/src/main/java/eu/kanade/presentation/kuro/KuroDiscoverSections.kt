package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroShelfGenre
import eu.kanade.tachiyomi.ui.kuro.KuroStorefrontFeedMode
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredroundedfilled.ViewList
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Tune
import mihon.icons.materialsymbols.roundedfilled.ViewModule
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal

@Composable
fun KuroDiscoverSources(
    sources: List<Source>,
    selectedSourceId: Long?,
    onSelectSource: (Long) -> Unit,
    onAddSource: () -> Unit,
    onManageSources: () -> Unit,
) {
    val pinnedFirst = remember(sources) {
        sources.distinctBy { it.id }.sortedByDescending { Pin.Actual in it.pin }
    }
    Column {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MR.strings.kuro_discover_your_sources),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onManageSources) {
                Text(text = stringResource(MR.strings.kuro_discover_manage))
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(pinnedFirst, key = { it.id }) { source ->
                val isSelected = source.id == selectedSourceId
                SourceTile(
                    label = source.name,
                    isSelected = isSelected,
                    modifier = Modifier.selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onSelectSource(source.id) },
                    ),
                ) {
                    KuroCompactSourceIcon(sourceId = source.id, isLocal = source.isLocal(), size = 52.dp)
                }
            }
            item(key = "add") {
                SourceTile(
                    label = stringResource(MR.strings.action_add),
                    isSelected = false,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onAddSource),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, SourceIconShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(imageVector = MaterialSymbols.Rounded.Add, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
fun KuroDiscoverGenres(
    genres: List<KuroShelfGenre>,
    onOpenGenre: (String) -> Unit,
    onOpenAll: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MR.strings.kuro_genre_everywhere),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenAll) {
                Text(text = stringResource(MR.strings.all))
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(genres.take(DISCOVER_GENRES), key = { it.genre.id }) { item ->
                KuroGenreTile(
                    item = item,
                    onClick = { onOpenGenre(item.genre.id) },
                    coverWidth = 40.dp,
                    modifier = Modifier.size(width = 136.dp, height = 64.dp),
                )
            }
        }
    }
}

private const val DISCOVER_GENRES = 8

@Composable
fun KuroSourceUpdatesCard(
    count: Int,
    isUpdating: Boolean,
    onUpdateAll: () -> Unit,
) {
    KuroGlassCard(highlightBorder = true) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = pluralStringResource(MR.plurals.update_check_notification_ext_updates, count, count),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(12.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                TextButton(onClick = onUpdateAll) {
                    Text(text = stringResource(MR.strings.ext_update_all))
                }
            }
        }
    }
}

@Composable
private fun SourceTile(
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(SourceIconShape)
            .then(modifier)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .then(if (isSelected) Modifier.border(2.dp, accent, SelectionRingShape) else Modifier)
                .padding(4.dp),
        ) {
            icon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val SourceIconShape = RoundedCornerShape(16.dp)
private val SelectionRingShape = RoundedCornerShape(20.dp)

@Composable
fun KuroDiscoverFeedChips(
    feedMode: KuroStorefrontFeedMode,
    supportsLatest: Boolean,
    hasFilters: Boolean,
    isListMode: Boolean,
    onSelectFeedMode: (KuroStorefrontFeedMode) -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleDisplayMode: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FeedChip(
                label = stringResource(MR.strings.popular),
                selected = feedMode == KuroStorefrontFeedMode.POPULAR,
                onClick = { onSelectFeedMode(KuroStorefrontFeedMode.POPULAR) },
            )
            if (supportsLatest) {
                FeedChip(
                    label = stringResource(MR.strings.latest),
                    selected = feedMode == KuroStorefrontFeedMode.LATEST,
                    onClick = { onSelectFeedMode(KuroStorefrontFeedMode.LATEST) },
                )
            }
        }
        if (hasFilters) {
            val isFiltered = feedMode == KuroStorefrontFeedMode.FILTERED
            IconButton(onClick = onOpenFilterSheet) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Tune,
                    contentDescription = stringResource(MR.strings.action_filter),
                    tint = if (isFiltered) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
        }
        IconButton(onClick = onToggleDisplayMode) {
            Icon(
                imageVector = if (isListMode) {
                    MaterialSymbols.RoundedFilled.ViewModule
                } else {
                    MaterialSymbols.AutoMirroredRoundedFilled.ViewList
                },
                contentDescription = stringResource(
                    if (isListMode) MR.strings.kuro_browse_view_grid else MR.strings.kuro_browse_view_list,
                ),
            )
        }
    }
}

@Composable
private fun FeedChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
fun KuroDiscoverMessage(
    text: String,
    onRetry: () -> Unit,
    onOpenWebView: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry) {
                Text(text = stringResource(MR.strings.action_retry))
            }
            if (onOpenWebView != null) {
                OutlinedButton(onClick = onOpenWebView) {
                    Text(text = stringResource(MR.strings.action_open_in_web_view))
                }
            }
        }
    }
}
