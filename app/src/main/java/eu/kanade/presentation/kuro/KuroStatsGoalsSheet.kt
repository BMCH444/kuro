package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroReadingGoals
import eu.kanade.presentation.components.AdaptiveSheet
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Remove
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroStatsGoalsSheet(
    goals: KuroReadingGoals,
    onSave: (KuroReadingGoals) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var dailyChapters by remember(goals.dailyChapters) { mutableIntStateOf(goals.dailyChapters) }
    var weeklyChapters by remember(goals.weeklyChapters) { mutableIntStateOf(goals.weeklyChapters) }
    var dailyMinutes by remember(goals.dailyMinutes) { mutableIntStateOf(goals.dailyMinutes) }

    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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

            Text(
                text = stringResource(MR.strings.kuro_stats_edit_goals),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            GoalStepperSection(
                title = stringResource(MR.strings.kuro_stats_daily_goal),
                valueText = stringResource(MR.strings.kuro_stats_chapters_value, dailyChapters),
                presets = listOf(1, 3, 5, 10, 20),
                current = dailyChapters,
                onDecrease = { dailyChapters = (dailyChapters - 1).coerceAtLeast(1) },
                onIncrease = { dailyChapters = (dailyChapters + 1).coerceAtMost(50) },
                onSelectPreset = { dailyChapters = it },
                presetLabel = { it.toString() },
            )

            GoalStepperSection(
                title = stringResource(MR.strings.kuro_stats_weekly_goal),
                valueText = stringResource(MR.strings.kuro_stats_chapters_value, weeklyChapters),
                presets = listOf(10, 25, 50, 100),
                current = weeklyChapters,
                onDecrease = { weeklyChapters = (weeklyChapters - 5).coerceAtLeast(5) },
                onIncrease = { weeklyChapters = (weeklyChapters + 5).coerceAtMost(300) },
                onSelectPreset = { weeklyChapters = it },
                presetLabel = { it.toString() },
            )

            GoalStepperSection(
                title = stringResource(MR.strings.kuro_stats_daily_minutes_goal),
                valueText = stringResource(MR.strings.kuro_stats_minutes_value, dailyMinutes),
                presets = listOf(15, 30, 45, 60, 120),
                current = dailyMinutes,
                onDecrease = { dailyMinutes = (dailyMinutes - 5).coerceAtLeast(5) },
                onIncrease = { dailyMinutes = (dailyMinutes + 5).coerceAtMost(240) },
                onSelectPreset = { dailyMinutes = it },
                presetLabel = { "${it}m" },
            )

            Button(
                onClick = {
                    onSave(
                        KuroReadingGoals(
                            dailyChapters = dailyChapters,
                            weeklyChapters = weeklyChapters,
                            dailyMinutes = dailyMinutes,
                        ),
                    )
                    onDismissRequest()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(MR.strings.kuro_apply))
            }
        }
    }
}

@Composable
private fun GoalStepperSection(
    title: String,
    valueText: String,
    presets: List<Int>,
    current: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    presetLabel: (Int) -> String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = onDecrease) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Remove,
                        contentDescription = null,
                    )
                }
                FilledTonalIconButton(onClick = onIncrease) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Add,
                        contentDescription = null,
                    )
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { value ->
                FilterChip(
                    selected = current == value,
                    onClick = { onSelectPreset(value) },
                    label = { Text(presetLabel(value)) },
                )
            }
        }
    }
}
