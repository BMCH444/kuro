package eu.kanade.presentation.reader.appbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import mihon.icons.custommaterialsymbols.CustomMaterialSymbols
import mihon.icons.custommaterialsymbols.rounded.CropOff
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.Brightness6
import mihon.icons.materialsymbols.rounded.Crop
import mihon.icons.materialsymbols.rounded.MoreHoriz
import mihon.icons.materialsymbols.rounded.Remove
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The reader menu: page slider, the actions used most, and the chapters on either side. */
@Composable
fun KuroReaderSheet(
    pageSlider: (@Composable () -> Unit)?,
    onNextChapter: () -> Unit,
    enabledNext: Boolean,
    nextChapterNumber: Double?,
    onPreviousChapter: () -> Unit,
    enabledPrevious: Boolean,
    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    onClickBrightness: () -> Unit,
    onClickSettings: () -> Unit,
    showPageBookmarks: Boolean,
    currentPageBookmarked: Boolean,
    pageBookmarksCount: Int,
    onClickPageBookmarks: () -> Unit,
    showTranslation: Boolean,
    isTranslationBubbleShown: Boolean,
    onToggleTranslationBubble: () -> Unit,
    autoScrollInterval: Int,
    onAutoScrollIntervalChange: (Int) -> Unit,
    onStartAutoScroll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMore by rememberSaveable { mutableStateOf(false) }
    var showAutoScroll by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {},
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            pageSlider?.invoke()
            Row {
                SheetAction(
                    label = stringResource(MR.strings.viewer),
                    icon = rememberVectorPainter(readingMode.icon),
                    onClick = onClickReadingMode,
                )
                SheetAction(
                    label = stringResource(MR.strings.kuro_reader_brightness),
                    icon = rememberVectorPainter(MaterialSymbols.Rounded.Brightness6),
                    onClick = onClickBrightness,
                )
                if (showTranslation) {
                    SheetAction(
                        label = stringResource(MR.strings.kuro_reader_translate),
                        icon = painterResource(R.drawable.ic_kuro_translate),
                        active = isTranslationBubbleShown,
                        onClick = onToggleTranslationBubble,
                    )
                }
                SheetAction(
                    label = stringResource(MR.strings.label_more),
                    icon = rememberVectorPainter(MaterialSymbols.Rounded.MoreHoriz),
                    active = showMore,
                    onClick = { showMore = !showMore },
                )
            }
            AnimatedVisibility(visible = showMore) {
                Row {
                    SheetAction(
                        label = stringResource(MR.strings.rotation_type),
                        icon = rememberVectorPainter(orientation.icon),
                        onClick = onClickOrientation,
                    )
                    SheetAction(
                        label = stringResource(MR.strings.kuro_reader_crop),
                        icon = rememberVectorPainter(
                            if (cropEnabled) MaterialSymbols.Rounded.Crop else CustomMaterialSymbols.Rounded.CropOff,
                        ),
                        active = cropEnabled,
                        onClick = onClickCropBorder,
                    )
                    if (showPageBookmarks) {
                        SheetAction(
                            label = stringResource(MR.strings.kuro_reader_marks),
                            icon = rememberVectorPainter(
                                if (currentPageBookmarked) {
                                    MaterialSymbols.RoundedFilled.Bookmark
                                } else {
                                    MaterialSymbols.Rounded.BookmarkAdd
                                },
                            ),
                            active = currentPageBookmarked,
                            count = pageBookmarksCount,
                            onClick = onClickPageBookmarks,
                        )
                    }
                    SheetAction(
                        label = stringResource(MR.strings.kuro_reader_auto),
                        icon = rememberVectorPainter(MaterialSymbols.RoundedFilled.PlayArrow),
                        active = showAutoScroll,
                        onClick = { showAutoScroll = !showAutoScroll },
                    )
                    SheetAction(
                        label = stringResource(MR.strings.action_settings),
                        icon = rememberVectorPainter(MaterialSymbols.Rounded.Settings),
                        onClick = onClickSettings,
                    )
                }
            }
            AnimatedVisibility(visible = showMore && showAutoScroll) {
                AutoScrollRow(
                    interval = autoScrollInterval,
                    onIntervalChange = onAutoScrollIntervalChange,
                    onStart = onStartAutoScroll,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onPreviousChapter,
                    enabled = enabledPrevious,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(text = stringResource(MR.strings.kuro_reader_previous), maxLines = 1)
                }
                Button(
                    onClick = onNextChapter,
                    enabled = enabledNext,
                    modifier = Modifier
                        .weight(1.6f)
                        .heightIn(min = 48.dp),
                ) {
                    val number = nextChapterNumber?.takeIf { it >= 0 }
                    Text(
                        text = if (number != null) {
                            stringResource(MR.strings.kuro_reader_next_fmt, formatChapterNumber(number))
                        } else {
                            stringResource(MR.strings.action_next_chapter)
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoScrollRow(
    interval: Int,
    onIntervalChange: (Int) -> Unit,
    onStart: () -> Unit,
) {
    val intervals = ReaderPreferences.AUTO_SCROLL_INTERVALS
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

@Composable
private fun RowScope.SheetAction(
    label: String,
    icon: Painter,
    onClick: () -> Unit,
    active: Boolean = false,
    count: Int = 0,
) {
    val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BadgedBox(
            badge = {
                if (count > 0) {
                    Badge { Text(text = count.toString()) }
                }
            },
        ) {
            Icon(painter = icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
