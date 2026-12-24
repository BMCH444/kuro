package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import mihon.icons.custommaterialsymbols.CustomMaterialSymbols
import mihon.icons.custommaterialsymbols.rounded.CropOff
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.Crop
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ReaderBottomBar(
    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    onClickSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showPageBookmarks: Boolean = false,
    currentPageBookmarked: Boolean = false,
    pageBookmarksCount: Int = 0,
    onClickPageBookmarks: () -> Unit = {},
    showTranslation: Boolean = false,
    isTranslationActive: Boolean = false,
    isTranslating: Boolean = false,
    onClickTranslation: () -> Unit = {},
    showPresets: Boolean = false,
    hasActiveVisualPreset: Boolean = false,
    onClickPresets: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .pointerInput(Unit) {},
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClickReadingMode) {
            Icon(
                imageVector = readingMode.icon,
                contentDescription = stringResource(MR.strings.viewer),
            )
        }

        IconButton(onClick = onClickOrientation) {
            Icon(
                imageVector = orientation.icon,
                contentDescription = stringResource(MR.strings.rotation_type),
            )
        }

        IconButton(onClick = onClickCropBorder) {
            Icon(
                imageVector = if (cropEnabled) {
                    MaterialSymbols.Rounded.Crop
                } else {
                    CustomMaterialSymbols.Rounded.CropOff
                },
                contentDescription = stringResource(MR.strings.pref_crop_borders),
            )
        }

        if (showPageBookmarks) {
            IconButton(onClick = onClickPageBookmarks) {
                BadgedBox(
                    badge = {
                        if (pageBookmarksCount > 0) {
                            Badge { Text(pageBookmarksCount.toString()) }
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (currentPageBookmarked) {
                            MaterialSymbols.RoundedFilled.Bookmark
                        } else {
                            MaterialSymbols.Rounded.BookmarkAdd
                        },
                        contentDescription = stringResource(MR.strings.kuro_reader_page_bookmarks),
                        tint = if (currentPageBookmarked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            LocalContentColor.current
                        },
                    )
                }
            }
        }

        if (showTranslation) {
            IconButton(onClick = onClickTranslation) {
                Box(contentAlignment = Alignment.Center) {
                    if (isTranslating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_kuro_translate),
                        contentDescription = stringResource(MR.strings.kuro_ai_title),
                        tint = if (isTranslationActive || isTranslating) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            LocalContentColor.current
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        if (showPresets) {
            IconButton(onClick = onClickPresets) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Palette,
                    contentDescription = stringResource(MR.strings.kuro_reader_presets_title),
                    tint = if (hasActiveVisualPreset) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        LocalContentColor.current
                    },
                )
            }
        }

        IconButton(onClick = onClickSettings) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Settings,
                contentDescription = stringResource(MR.strings.action_settings),
            )
        }
    }
}
