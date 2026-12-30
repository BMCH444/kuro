package eu.kanade.presentation.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Remove
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** A tile of the "More" sheet. It stays open after an [isActive] change, so its new state is seen. */
class ReaderTool(
    val label: String,
    val icon: Painter,
    val isActive: Boolean = false,
    val onClick: () -> Unit,
)

/** What a reader can do beyond its dock, three to a row over [settingsLabel], the way to its settings. */
@Composable
fun KuroReaderMoreSheet(
    tools: List<ReaderTool>,
    settingsLabel: String,
    onClickSettings: () -> Unit,
    onDismissRequest: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            tools.chunked(TOOLS_IN_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { ToolTile(it) }
                    repeat(TOOLS_IN_ROW - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
            AnimatedVisibility(visible = extra != null) { extra?.invoke() }
            FilledTonalButton(onClick = onClickSettings, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(text = settingsLabel)
            }
        }
    }
}

@Composable
private fun RowScope.ToolTile(tool: ReaderTool) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (tool.isActive) colors.primary else colors.surfaceContainerHighest,
        modifier = Modifier.weight(1f),
    ) {
        Column(
            modifier = Modifier
                .clickable(onClick = tool.onClick)
                .semantics {
                    role = Role.Button
                    selected = tool.isActive
                }
                .heightIn(min = 92.dp)
                .padding(horizontal = 6.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Icon(painter = tool.icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Text(
                text = tool.label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Sets how fast the chapter scrolls by itself: [interval], within [intervals], seconds for each screen. */
@Composable
fun AutoScrollSpeed(
    interval: Int,
    intervals: IntRange,
    onIntervalChange: (Int) -> Unit,
    onStart: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(
            onClick = { onIntervalChange(interval - 1) },
            enabled = interval > intervals.first,
        ) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Add,
                contentDescription = stringResource(MR.strings.action_auto_scroll_faster),
            )
        }
        Text(
            text = stringResource(MR.strings.kuro_reader_auto_interval, interval),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton(
            onClick = { onIntervalChange(interval + 1) },
            enabled = interval < intervals.last,
        ) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Remove,
                contentDescription = stringResource(MR.strings.action_auto_scroll_slower),
            )
        }
        Button(onClick = onStart) {
            Text(text = stringResource(MR.strings.kuro_reader_auto_start))
        }
    }
}

private const val TOOLS_IN_ROW = 3
