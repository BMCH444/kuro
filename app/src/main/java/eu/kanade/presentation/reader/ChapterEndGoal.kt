package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.presentation.kuro.KuroGoalLine
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun ChapterEndGoal(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val target by remember { context.appGraph.kuroStatsPreferences.dailyChapterGoal }.collectAsState()
    val chaptersRead by remember { context.appGraph.kuroReadingSessionStore.chaptersFinishedToday() }
        .collectAsStateWithLifecycle(0)
    // The viewers prepare this page before it scrolls into view
    var wasSeen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.onGloballyPositioned { wasSeen = wasSeen || !it.boundsInWindow().isEmpty },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val goal = target.coerceAtLeast(1)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(MR.strings.kuro_home_section_goal),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (chaptersRead >= goal) {
                    stringResource(MR.strings.kuro_home_goal_done)
                } else {
                    stringResource(MR.strings.kuro_manga_read_of_total, chaptersRead, goal)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        KuroGoalLine(
            chaptersRead = chaptersRead,
            target = goal,
            started = wasSeen,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
