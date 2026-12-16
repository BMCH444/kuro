package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.kuroBounceOnTrigger
import eu.kanade.presentation.kuro.kuroSpringPress
import eu.kanade.presentation.theme.LocalKuroCinematicUi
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
    if (!LocalKuroCinematicUi.current) {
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
        return
    }

    Row(
        modifier = modifier
            .pointerInput(Unit) {}
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val viewerLabel = stringResource(MR.strings.viewer)
        KuroReaderDockButton(
            onClick = onClickReadingMode,
            active = false,
            contentDescription = viewerLabel,
        ) {
            Icon(
                imageVector = readingMode.icon,
                contentDescription = viewerLabel,
            )
        }

        val orientationLabel = stringResource(MR.strings.rotation_type)
        KuroReaderDockButton(
            onClick = onClickOrientation,
            active = false,
            contentDescription = orientationLabel,
        ) {
            Icon(
                imageVector = orientation.icon,
                contentDescription = orientationLabel,
            )
        }

        val cropLabel = stringResource(MR.strings.pref_crop_borders)
        KuroReaderDockButton(
            onClick = onClickCropBorder,
            active = cropEnabled,
            contentDescription = cropLabel,
        ) {
            Icon(
                imageVector = if (cropEnabled) {
                    MaterialSymbols.Rounded.Crop
                } else {
                    CustomMaterialSymbols.Rounded.CropOff
                },
                contentDescription = cropLabel,
                modifier = Modifier.kuroBounceOnTrigger(cropEnabled),
            )
        }

        if (showPageBookmarks) {
            val bookmarksLabel = stringResource(MR.strings.kuro_reader_page_bookmarks)
            KuroReaderDockButton(
                onClick = onClickPageBookmarks,
                active = currentPageBookmarked,
                contentDescription = bookmarksLabel,
            ) {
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
                        contentDescription = bookmarksLabel,
                        modifier = Modifier.kuroBounceOnTrigger(currentPageBookmarked),
                    )
                }
            }
        }

        if (showTranslation) {
            val translateLabel = stringResource(MR.strings.kuro_ai_title)
            KuroReaderDockButton(
                onClick = onClickTranslation,
                active = isTranslationActive || isTranslating,
                contentDescription = translateLabel,
            ) {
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
                        contentDescription = translateLabel,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        if (showPresets) {
            val presetsLabel = stringResource(MR.strings.kuro_reader_presets_title)
            KuroReaderDockButton(
                onClick = onClickPresets,
                active = hasActiveVisualPreset,
                contentDescription = presetsLabel,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Palette,
                    contentDescription = presetsLabel,
                )
            }
        }

        val settingsLabel = stringResource(MR.strings.action_settings)
        KuroReaderDockButton(
            onClick = onClickSettings,
            active = false,
            contentDescription = settingsLabel,
        ) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Settings,
                contentDescription = settingsLabel,
            )
        }
    }
}

@Composable
private fun KuroReaderDockButton(
    onClick: () -> Unit,
    active: Boolean,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val border = if (active) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    } else {
        null
    }

    Surface(
        modifier = Modifier
            .size(44.dp)
            .kuroSpringPress(interactionSource = interactionSource, pressedScale = 0.88f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClickLabel = contentDescription,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}
