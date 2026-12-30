package eu.kanade.presentation.kuro

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroSky
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import kotlinx.datetime.LocalDate
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.Bookmark
import mihon.icons.materialsymbols.rounded.CalendarMonth
import mihon.icons.materialsymbols.rounded.CloudOff
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Eyeglasses2
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.Storage
import mihon.icons.materialsymbols.rounded.VerifiedUser
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Immutable
data class KuroHubStats(
    val sky: KuroSky? = null,
    val todayChapters: Int = 0,
    val dailyGoal: Int = 0,
    val upNextCount: Int = 0,
    val stealthEnabled: Boolean = false,
)

@Composable
fun KuroMoreHubScreen(
    hubStats: KuroHubStats,
    onSelectMonth: (LocalDate) -> Unit,
    onReadChapter: (Chapter) -> Unit,
    onClickManga: (Long) -> Unit,
    onShareSky: (Bitmap) -> Unit,
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onClickRecommendations: () -> Unit,
    onClickUpNext: () -> Unit,
    onClickReleaseRadar: () -> Unit,
    onClickMoments: () -> Unit,
    onClickSecretShelf: () -> Unit,
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickSettings: () -> Unit,
    onClickAbout: () -> Unit,
) {
    val pendingDownloads = when (val state = downloadQueueStateProvider()) {
        DownloadQueueState.Stopped -> 0
        is DownloadQueueState.Paused -> state.pending
        is DownloadQueueState.Downloading -> state.pending
    }
    var openMoon by remember { mutableStateOf<KuroSky.Moon?>(null) }

    val libraryRows = listOfNotNull(
        HubRow(
            title = stringResource(MR.strings.kuro_home_shortcut_for_you),
            icon = painterResource(R.drawable.ic_kuro_sparkles),
            onClick = onClickRecommendations,
        ),
        HubRow(
            title = stringResource(MR.strings.kuro_up_next_title),
            icon = rememberVectorPainter(MaterialSymbols.RoundedFilled.PlayArrow),
            badge = hubStats.upNextCount,
            onClick = onClickUpNext,
        ),
        HubRow(
            title = stringResource(MR.strings.kuro_radar_title),
            icon = rememberVectorPainter(MaterialSymbols.Rounded.CalendarMonth),
            onClick = onClickReleaseRadar,
        ),
        HubRow(
            title = stringResource(MR.strings.categories),
            icon = rememberVectorPainter(MaterialSymbols.AutoMirroredRounded.Label),
            onClick = onClickCategories,
        ),
        HubRow(
            title = stringResource(MR.strings.kuro_stealth_title),
            icon = rememberVectorPainter(MaterialSymbols.Rounded.VerifiedUser),
            onClick = onClickSecretShelf,
        ).takeIf { hubStats.stealthEnabled },
    )
    val appRows = listOf(
        HubRow(
            title = stringResource(MR.strings.label_data_storage),
            icon = rememberVectorPainter(MaterialSymbols.Rounded.Storage),
            onClick = onClickDataAndStorage,
        ),
        HubRow(
            title = stringResource(MR.strings.pref_category_about),
            icon = rememberVectorPainter(MaterialSymbols.Rounded.Info),
            onClick = onClickAbout,
        ),
    )

    Scaffold { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "kuro_me_sky") {
                if (hubStats.sky != null) {
                    KuroSkySection(
                        sky = hubStats.sky,
                        onSelectMonth = onSelectMonth,
                        onClickMoon = { openMoon = it },
                        onShare = onShareSky,
                    )
                } else {
                    Spacer(modifier = Modifier.fillMaxWidth().height(SKY_HEIGHT))
                }
            }

            item(key = "kuro_me_goal") {
                GoalRow(chapterCount = hubStats.todayChapters, goal = hubStats.dailyGoal, onClick = onClickStats)
            }

            item(key = "kuro_me_shortcuts") {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    Shortcut(
                        title = stringResource(MR.strings.pref_category_downloads),
                        icon = MaterialSymbols.Rounded.Download,
                        badge = pendingDownloads,
                        onClick = onClickDownloadQueue,
                    )
                    Shortcut(
                        title = stringResource(MR.strings.kuro_moments_title),
                        icon = MaterialSymbols.Rounded.Bookmark,
                        onClick = onClickMoments,
                    )
                    Shortcut(
                        title = stringResource(MR.strings.kuro_numbers_shortcut),
                        icon = MaterialSymbols.Rounded.QueryStats,
                        onClick = onClickStats,
                    )
                    Shortcut(
                        title = stringResource(MR.strings.label_settings),
                        icon = MaterialSymbols.Rounded.Settings,
                        onClick = onClickSettings,
                    )
                }
            }

            item(key = "kuro_hub_modes") {
                KuroGlassCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                    HubSwitchRow(
                        title = stringResource(MR.strings.label_downloaded_only),
                        icon = MaterialSymbols.Rounded.CloudOff,
                        checked = downloadedOnly,
                        onCheckedChange = onDownloadedOnlyChange,
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    HubSwitchRow(
                        title = stringResource(MR.strings.pref_incognito_mode),
                        icon = MaterialSymbols.Rounded.Eyeglasses2,
                        checked = incognitoMode,
                        onCheckedChange = onIncognitoModeChange,
                    )
                }
            }

            item(key = "kuro_hub_library") {
                HubGroup(title = stringResource(MR.strings.kuro_hub_section_library), rows = libraryRows)
            }

            item(key = "kuro_hub_app") {
                HubGroup(title = stringResource(MR.strings.kuro_hub_section_app), rows = appRows)
            }
        }
    }

    openMoon?.let { moon ->
        KuroSkyMoonSheet(
            moon = moon,
            onReadChapter = onReadChapter,
            onClickManga = onClickManga,
            onDismissRequest = { openMoon = null },
        )
    }
}

@Composable
private fun GoalRow(chapterCount: Int, goal: Int, onClick: () -> Unit) {
    val share = chapterCount / goal.coerceAtLeast(1).toFloat()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Moon(phase = { share.coerceAtMost(1f) }, modifier = Modifier.size(26.dp))
        Text(
            text = stringResource(MR.strings.kuro_me_today_goal),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = pluralStringResource(MR.plurals.kuro_me_goal_chapters, count = goal, chapterCount, goal),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RowScope.Shortcut(title: String, icon: ImageVector, onClick: () -> Unit, badge: Int = 0) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BadgedBox(badge = { if (badge > 0) Badge { Text(badge.toString()) } }) {
            Icon(imageVector = icon, contentDescription = null)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** What the sky takes up, so the page doesn't jump when it loads. */
private val SKY_HEIGHT = 520.dp

@Composable
private fun HubSwitchRow(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

private class HubRow(
    val title: String,
    val icon: Painter,
    val onClick: () -> Unit,
    val subtitle: String? = null,
    val badge: Int = 0,
)

@Composable
private fun HubGroup(
    title: String,
    rows: List<HubRow>,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .semantics { heading() }
                .padding(horizontal = 4.dp),
        )
        KuroGlassCard {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                HubActionRow(row)
            }
        }
    }
}

@Composable
private fun HubActionRow(row: HubRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = row.onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            painter = row.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (row.subtitle != null) {
                Text(
                    text = row.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (row.badge > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = row.badge.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Icon(
            imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
    }
}
