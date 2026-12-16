package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Keep
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.roundedfilled.Keep
import tachiyomi.domain.download.service.KuroMangaAutoDownloadPolicy
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroMangaSmartDownloadSheet(
    mangaTitle: String,
    policy: KuroMangaAutoDownloadPolicy,
    isPriority: Boolean,
    onSelectPolicy: (KuroMangaAutoDownloadPolicy) -> Unit,
    onTogglePriority: (Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_dl_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = mangaTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_dl_policy_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KuroMangaAutoDownloadPolicy.entries.forEach { option ->
                        FilterChip(
                            selected = policy == option,
                            onClick = { onSelectPolicy(option) },
                            label = { Text(policyLabel(option)) },
                        )
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(MR.strings.kuro_dl_priority),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(MR.strings.kuro_dl_priority_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isPriority,
                    onCheckedChange = onTogglePriority,
                )
            }
        }
    }
}

@Composable
fun KuroSmartDownloadMangaPickerSheet(
    mangaList: List<Manga>,
    policies: Map<Long, KuroMangaAutoDownloadPolicy>,
    priorityIds: Set<Long>,
    onSelectPolicy: (Long, KuroMangaAutoDownloadPolicy) -> Unit,
    onTogglePriority: (Long, Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(mangaList, searchQuery, policies, priorityIds) {
        val trimmed = searchQuery.trim()
        mangaList
            .distinctBy { it.id }
            .filter { trimmed.isEmpty() || it.title.contains(trimmed, ignoreCase = true) }
            .sortedWith(
                compareByDescending<Manga> { it.id in priorityIds }
                    .thenByDescending {
                        (policies[it.id] ?: KuroMangaAutoDownloadPolicy.DEFAULT) !=
                            KuroMangaAutoDownloadPolicy.DEFAULT
                    }
                    .thenBy { it.title.lowercase() },
            )
    }

    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
            )

            Text(
                text = stringResource(MR.strings.kuro_dl_manage_manga),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(MR.strings.kuro_dl_search_manga_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Close,
                                contentDescription = null,
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
            )

            if (filtered.isEmpty()) {
                Text(
                    text = stringResource(MR.strings.kuro_dl_no_library_manga),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { manga ->
                        val mangaId = manga.id
                        val currentPolicy = policies[mangaId] ?: KuroMangaAutoDownloadPolicy.DEFAULT
                        val isPriority = mangaId in priorityIds
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = manga.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { onTogglePriority(mangaId, !isPriority) }) {
                                        Icon(
                                            imageVector = if (isPriority) {
                                                MaterialSymbols.RoundedFilled.Keep
                                            } else {
                                                MaterialSymbols.Rounded.Keep
                                            },
                                            contentDescription = stringResource(MR.strings.kuro_dl_priority),
                                            tint = if (isPriority) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    KuroMangaAutoDownloadPolicy.entries.forEach { option ->
                                        FilterChip(
                                            selected = currentPolicy == option,
                                            onClick = { onSelectPolicy(mangaId, option) },
                                            label = {
                                                Text(
                                                    text = policyLabel(option),
                                                    style = MaterialTheme.typography.labelMedium,
                                                )
                                            },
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

@Composable
private fun policyLabel(policy: KuroMangaAutoDownloadPolicy): String {
    return when (policy) {
        KuroMangaAutoDownloadPolicy.DEFAULT -> stringResource(MR.strings.kuro_dl_policy_default)
        KuroMangaAutoDownloadPolicy.ALWAYS -> stringResource(MR.strings.kuro_dl_policy_always)
        KuroMangaAutoDownloadPolicy.NEVER -> stringResource(MR.strings.kuro_dl_policy_never)
    }
}
