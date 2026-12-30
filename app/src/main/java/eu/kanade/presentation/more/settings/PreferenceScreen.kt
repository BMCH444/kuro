package eu.kanade.presentation.more.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import kotlinx.coroutines.delay
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.seconds

/**
 * Preference Screen composable which contains a list of [Preference] items
 * @param items [Preference] items which should be displayed on the preference screen. An item can be a single [PreferenceItem] or a group ([Preference.PreferenceGroup])
 * @param modifier [Modifier] to be applied to the preferenceScreen layout
 */
@Composable
fun PreferenceScreen(
    items: List<Preference>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val state = rememberLazyListState()
    val highlightKey = SearchableSettings.highlightKey
    val (advancedItems, mainItems) = items
        .filter { it.visible }
        .partition { it is Preference.PreferenceGroup && it.isAdvanced }
    var showsAdvanced by rememberSaveable {
        mutableStateOf(highlightKey != null && advancedItems.findHighlightedIndex(highlightKey) >= 0)
    }
    if (highlightKey != null) {
        LaunchedEffect(Unit) {
            val indexInMain = mainItems.findHighlightedIndex(highlightKey)
            val i = if (indexInMain >= 0) {
                indexInMain
            } else {
                // The button of the advanced options comes first
                mainItems.itemKeys().size + 1 + advancedItems.findHighlightedIndex(highlightKey)
            }
            delay(0.5.seconds)
            state.animateScrollToItem(i)
            SearchableSettings.highlightKey = null
        }
    }

    ScrollbarLazyColumn(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
    ) {
        preferences(mainItems, highlightKey)
        if (advancedItems.isNotEmpty()) {
            item {
                AdvancedOptionsButton(isExpanded = showsAdvanced, onClick = { showsAdvanced = !showsAdvanced })
            }
            if (showsAdvanced) preferences(advancedItems, highlightKey)
        }
    }
}

private fun LazyListScope.preferences(items: List<Preference>, highlightKey: String?) {
    items.fastForEach { preference ->
        when (preference) {
            // Create Preference Group
            is Preference.PreferenceGroup -> {
                item {
                    Column {
                        PreferenceGroupHeader(
                            title = preference.title,
                            highlighted = preference.title == highlightKey,
                        )
                    }
                }
                itemsIndexed(preference.preferenceItems) { index, item ->
                    PreferenceItem(
                        item = item,
                        highlightKey = highlightKey,
                        cardPosition = resolvePreferenceCardPosition(
                            items = preference.preferenceItems,
                            index = index,
                        ),
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Create Preference Item
            is Preference.PreferenceItem<*, *> -> item {
                PreferenceItem(
                    item = preference,
                    highlightKey = highlightKey,
                    cardPosition = PreferenceCardPosition.SINGLE,
                )
            }
        }
    }
}

@Composable
private fun AdvancedOptionsButton(isExpanded: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(stringResource(MR.strings.kuro_advanced_options))
        Icon(
            imageVector = if (isExpanded) {
                MaterialSymbols.Rounded.KeyboardArrowUp
            } else {
                MaterialSymbols.Rounded.KeyboardArrowDown
            },
            contentDescription = null,
        )
    }
}

internal enum class PreferenceCardPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM,
}

private fun isCardGroupedItem(item: Preference.PreferenceItem<*, *>): Boolean =
    item.visible && item !is Preference.PreferenceItem.InfoPreference

private fun resolvePreferenceCardPosition(
    items: List<Preference.PreferenceItem<*, *>>,
    index: Int,
): PreferenceCardPosition {
    var hasPrev = false
    for (j in index - 1 downTo 0) {
        val candidate = items[j]
        if (!candidate.visible) continue
        hasPrev = isCardGroupedItem(candidate)
        break
    }
    var hasNext = false
    for (j in index + 1 until items.size) {
        val candidate = items[j]
        if (!candidate.visible) continue
        hasNext = isCardGroupedItem(candidate)
        break
    }
    return when {
        hasPrev && hasNext -> PreferenceCardPosition.MIDDLE
        !hasPrev && hasNext -> PreferenceCardPosition.TOP
        hasPrev && !hasNext -> PreferenceCardPosition.BOTTOM
        else -> PreferenceCardPosition.SINGLE
    }
}

private fun List<Preference>.findHighlightedIndex(highlightKey: String): Int =
    itemKeys().indexOfFirst { it == highlightKey }

/** The title of every item the list shows for these preferences, in order. */
private fun List<Preference>.itemKeys(): List<String?> {
    return flatMap {
        if (it is Preference.PreferenceGroup) {
            buildList<String?> {
                add(it.title) // Header
                addAll(it.preferenceItems.map { groupItem -> groupItem.title })
                add(null) // Spacer
            }
        } else {
            listOf(it.title)
        }
    }
}
