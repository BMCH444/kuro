package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroCoverSize
import eu.kanade.domain.kuro.KuroHomeDisplayMode
import eu.kanade.domain.kuro.KuroHomeSection
import eu.kanade.presentation.components.AdaptiveSheet
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredroundedfilled.ViewList
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.roundedfilled.ViewModule
import mihon.icons.materialsymbols.roundedfilled.Visibility
import mihon.icons.materialsymbols.roundedfilled.VisibilityOff
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroHomeCustomizeSheet(
    sectionOrder: List<KuroHomeSection>,
    hiddenSections: Set<KuroHomeSection>,
    displayMode: KuroHomeDisplayMode,
    coverSize: KuroCoverSize,
    onSelectDisplayMode: (KuroHomeDisplayMode) -> Unit,
    onSelectCoverSize: (KuroCoverSize) -> Unit,
    onToggleSection: (KuroHomeSection) -> Unit,
    onMoveSectionUp: (KuroHomeSection) -> Unit,
    onMoveSectionDown: (KuroHomeSection) -> Unit,
    onResetLayout: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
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
                text = stringResource(MR.strings.kuro_home_customize),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_home_display_mode),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KuroHomeDisplayMode.entries.forEach { mode ->
                        val icon = when (mode) {
                            KuroHomeDisplayMode.GRID -> MaterialSymbols.RoundedFilled.ViewModule
                            KuroHomeDisplayMode.LIST -> MaterialSymbols.AutoMirroredRoundedFilled.ViewList
                        }
                        FilterChip(
                            selected = displayMode == mode,
                            onClick = { onSelectDisplayMode(mode) },
                            label = { Text(stringResource(mode.titleRes)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                )
                            },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_home_cover_size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KuroCoverSize.entries.forEach { size ->
                        FilterChip(
                            selected = coverSize == size,
                            onClick = { onSelectCoverSize(size) },
                            label = { Text(stringResource(size.titleRes)) },
                        )
                    }
                }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_home_sections_order),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )

                sectionOrder.forEachIndexed { index, section ->
                    val isVisible = section !in hiddenSections
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { onToggleSection(section) }) {
                                Icon(
                                    imageVector = if (isVisible) {
                                        MaterialSymbols.RoundedFilled.Visibility
                                    } else {
                                        MaterialSymbols.RoundedFilled.VisibilityOff
                                    },
                                    contentDescription = null,
                                    tint = if (isVisible) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            Text(
                                text = stringResource(section.titleRes),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onMoveSectionUp(section) },
                                enabled = index > 0,
                            ) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.KeyboardArrowUp,
                                    contentDescription = null,
                                )
                            }
                            IconButton(
                                onClick = { onMoveSectionDown(section) },
                                enabled = index < sectionOrder.lastIndex,
                            ) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onResetLayout,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Refresh,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(MR.strings.kuro_home_reset_layout))
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
