package eu.kanade.presentation.manga.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.presentation.kuro.recommendationReasonText
import eu.kanade.presentation.manga.MangaScreenItem
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.SwapCalls
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

enum class KuroWorkTab(val title: StringResource) {
    CHAPTERS(MR.strings.chapters),
    SIMILAR(MR.strings.kuro_work_tab_similar),
    READING(MR.strings.kuro_work_tab_reading),
}

@Composable
fun KuroWorkTabRow(
    selected: KuroWorkTab,
    onSelect: (KuroWorkTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KuroWorkTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val color by animateColorAsState(
                targetValue = MaterialTheme.colorScheme.run { if (isSelected) onBackground else onSurfaceVariant },
                label = "work_tab",
            )
            Text(
                text = stringResource(tab.title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = color,
                modifier = Modifier
                    .selectable(
                        selected = isSelected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(tab) },
                    )
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 10.dp, vertical = 12.dp),
            )
        }
    }
}

fun LazyListScope.kuroSimilarWorks(
    works: List<KuroRecommendedManga>,
    isNovel: Boolean,
    onClickWork: (Long) -> Unit,
    onFindOtherVersion: () -> Unit,
) {
    item(key = MangaScreenItem.KURO_SIMILAR) {
        TextButton(
            onClick = onFindOtherVersion,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(imageVector = MaterialSymbols.Rounded.SwapCalls, contentDescription = null)
            Text(
                text = stringResource(
                    if (isNovel) MR.strings.kuro_novel_find_comic else MR.strings.kuro_novel_find_novel,
                ),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
    items(
        items = works.chunked(WORKS_PER_ROW),
        key = { row -> "similar-${row.first().manga.id}" },
        contentType = { MangaScreenItem.KURO_SIMILAR },
    ) { row ->
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            row.forEach { work ->
                SimilarWork(work, onClick = { onClickWork(work.manga.id) }, modifier = Modifier.weight(1f))
            }
            repeat(WORKS_PER_ROW - row.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SimilarWork(
    work: KuroRecommendedManga,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MangaCover.Book(
            data = work.manga.asMangaCover(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        )
        Text(
            text = work.manga.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = recommendationReasonText(work.reason),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val WORKS_PER_ROW = 3
