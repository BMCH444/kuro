package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroAchievement
import eu.kanade.domain.kuro.KuroMoment
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.CalendarMonth
import mihon.icons.materialsymbols.rounded.CloudOff
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Eyeglasses2
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.Photo
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.Storage
import mihon.icons.materialsymbols.rounded.VerifiedUser
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@Immutable
data class KuroHubStats(
    val libraryCount: Int = 0,
    val streakDays: Int = 0,
    val totalReadingMinutes: Long = 0L,
    val upNextCount: Int = 0,
    val momentsCount: Int = 0,
    val achievements: List<KuroAchievement> = emptyList(),
    val recentMoments: List<KuroMoment> = emptyList(),
    val stealthEnabled: Boolean = false,
)

@Composable
fun KuroMoreHubScreen(
    hubStats: KuroHubStats,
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
    val context = LocalContext.current
    val downloadQueueState = downloadQueueStateProvider()
    val downloadSubtitle = when (downloadQueueState) {
        DownloadQueueState.Stopped -> stringResource(MR.strings.kuro_hub_downloads_idle)
        is DownloadQueueState.Paused -> {
            val pending = downloadQueueState.pending
            if (pending == 0) {
                stringResource(MR.strings.paused)
            } else {
                "${stringResource(MR.strings.paused)} • ${
                    pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
                }"
            }
        }
        is DownloadQueueState.Downloading -> {
            val pending = downloadQueueState.pending
            pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
        }
    }

    val libraryRows = listOfNotNull(
        HubRow(
            title = stringResource(MR.strings.kuro_home_shortcut_for_you),
            subtitle = stringResource(MR.strings.kuro_hub_rec_desc),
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
            title = stringResource(MR.strings.label_download_queue),
            subtitle = downloadSubtitle,
            icon = rememberVectorPainter(MaterialSymbols.Rounded.Download),
            onClick = onClickDownloadQueue,
        ),
        HubRow(
            title = stringResource(MR.strings.kuro_moments_title),
            icon = rememberVectorPainter(MaterialSymbols.Rounded.Photo),
            badge = hubStats.momentsCount,
            onClick = onClickMoments,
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
            contentPadding = PaddingValues(
                start = 16.dp,
                top = contentPadding.calculateTopPadding() + 14.dp,
                end = 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "kuro_me_header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(MR.strings.kuro_tab_me),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = onClickSettings) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Settings,
                            contentDescription = stringResource(MR.strings.label_settings),
                        )
                    }
                }
            }

            item(key = "kuro_me_stats") {
                val readTime = hubStats.totalReadingMinutes.minutes
                val roundedReadTime = if (readTime >= 1.hours) readTime.inWholeHours.hours else readTime
                KuroMeStatsRow(
                    libraryCount = hubStats.libraryCount,
                    streakDays = hubStats.streakDays,
                    readTime = roundedReadTime.toDurationString(context, fallback = "0m"),
                    onClick = onClickStats,
                )
            }

            if (hubStats.achievements.isNotEmpty()) {
                item(key = "kuro_me_badges") {
                    KuroMeBadges(achievements = hubStats.achievements, onClick = onClickStats)
                }
            }

            if (hubStats.recentMoments.isNotEmpty()) {
                item(key = "kuro_me_moments") {
                    KuroMeMoments(moments = hubStats.recentMoments, onClick = onClickMoments)
                }
            }

            item(key = "kuro_hub_modes") {
                KuroGlassCard {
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
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.9f)),
        )
    }
}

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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
