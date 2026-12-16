package eu.kanade.presentation.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.kuro.KuroGlassCard
import eu.kanade.presentation.kuro.KuroGradientPillButton
import eu.kanade.presentation.kuro.KuroSheetDragHandle
import eu.kanade.presentation.kuro.kuroSpringPress
import eu.kanade.presentation.theme.LocalKuroCinematicUi
import eu.kanade.tachiyomi.R
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.BookmarkAdd
import mihon.icons.materialsymbols.rounded.BookmarkRemove
import mihon.icons.materialsymbols.rounded.ContentCopy
import mihon.icons.materialsymbols.rounded.Photo
import mihon.icons.materialsymbols.rounded.Save
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ActionButton
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ReaderPageActionsDialog(
    onDismissRequest: () -> Unit,
    onSetAsCover: () -> Unit,
    onShare: (Boolean) -> Unit,
    onSave: () -> Unit,
    pageNumber: Int = 0,
    isPageBookmarked: Boolean = false,
    onTogglePageBookmark: (() -> Unit)? = null,
    onSaveMoment: (() -> Unit)? = null,
    onTranslateSelection: (() -> Unit)? = null,
) {
    var showSetCoverDialog by remember { mutableStateOf(false) }
    val cinematic = LocalKuroCinematicUi.current

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = 16.dp, top = if (cinematic) 0.dp else 16.dp),
        ) {
            if (cinematic) {
                KuroSheetDragHandle()
                KuroGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    ) {
                        ActionButton(
                            modifier = Modifier.weight(1f),
                            title = stringResource(MR.strings.set_as_cover),
                            icon = MaterialSymbols.Rounded.Photo,
                            onClick = { showSetCoverDialog = true },
                        )
                        ActionButton(
                            modifier = Modifier.weight(1f),
                            title = stringResource(MR.strings.action_copy_to_clipboard),
                            icon = MaterialSymbols.Rounded.ContentCopy,
                            onClick = {
                                onShare(true)
                                onDismissRequest()
                            },
                        )
                        ActionButton(
                            modifier = Modifier.weight(1f),
                            title = stringResource(MR.strings.action_share),
                            icon = MaterialSymbols.Rounded.Share,
                            onClick = {
                                onShare(false)
                                onDismissRequest()
                            },
                        )
                        ActionButton(
                            modifier = Modifier.weight(1f),
                            title = stringResource(MR.strings.action_save),
                            icon = MaterialSymbols.Rounded.Save,
                            onClick = {
                                onSave()
                                onDismissRequest()
                            },
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                ) {
                    ActionButton(
                        modifier = Modifier.weight(1f),
                        title = stringResource(MR.strings.set_as_cover),
                        icon = MaterialSymbols.Rounded.Photo,
                        onClick = { showSetCoverDialog = true },
                    )
                    ActionButton(
                        modifier = Modifier.weight(1f),
                        title = stringResource(MR.strings.action_copy_to_clipboard),
                        icon = MaterialSymbols.Rounded.ContentCopy,
                        onClick = {
                            onShare(true)
                            onDismissRequest()
                        },
                    )
                    ActionButton(
                        modifier = Modifier.weight(1f),
                        title = stringResource(MR.strings.action_share),
                        icon = MaterialSymbols.Rounded.Share,
                        onClick = {
                            onShare(false)
                            onDismissRequest()
                        },
                    )
                    ActionButton(
                        modifier = Modifier.weight(1f),
                        title = stringResource(MR.strings.action_save),
                        icon = MaterialSymbols.Rounded.Save,
                        onClick = {
                            onSave()
                            onDismissRequest()
                        },
                    )
                }
            }

            if (onTogglePageBookmark != null && pageNumber > 0) {
                val bookmarkInteraction = remember { MutableInteractionSource() }
                FilledTonalButton(
                    onClick = {
                        onTogglePageBookmark()
                        onDismissRequest()
                    },
                    shape = if (cinematic) CircleShape else MaterialTheme.shapes.small,
                    border = if (cinematic) {
                        BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(
                                alpha = if (isPageBookmarked) 0.5f else 0.25f,
                            ),
                        )
                    } else {
                        null
                    },
                    interactionSource = bookmarkInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp)
                        .then(
                            if (cinematic) {
                                Modifier.kuroSpringPress(bookmarkInteraction, pressedScale = 0.96f)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Icon(
                        imageVector = if (isPageBookmarked) {
                            MaterialSymbols.Rounded.BookmarkRemove
                        } else {
                            MaterialSymbols.Rounded.BookmarkAdd
                        },
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isPageBookmarked) {
                                MR.strings.kuro_reader_remove_page_bookmark
                            } else {
                                MR.strings.kuro_reader_bookmark_page
                            },
                            pageNumber,
                        ),
                    )
                }
            }

            if (onSaveMoment != null && pageNumber > 0) {
                val momentInteraction = remember { MutableInteractionSource() }
                FilledTonalButton(
                    onClick = {
                        onSaveMoment()
                        onDismissRequest()
                    },
                    shape = if (cinematic) CircleShape else MaterialTheme.shapes.small,
                    border = if (cinematic) {
                        BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        )
                    } else {
                        null
                    },
                    interactionSource = momentInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp)
                        .then(
                            if (cinematic) {
                                Modifier.kuroSpringPress(momentInteraction, pressedScale = 0.96f)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Photo,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(MR.strings.kuro_moments_save_action, pageNumber))
                }
            }

            if (onTranslateSelection != null && pageNumber > 0) {
                if (cinematic) {
                    KuroGradientPillButton(
                        text = stringResource(MR.strings.kuro_ai_snip_action),
                        iconRes = R.drawable.ic_kuro_translate,
                        onClick = {
                            onTranslateSelection()
                            onDismissRequest()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 10.dp),
                    )
                } else {
                    FilledTonalButton(
                        onClick = {
                            onTranslateSelection()
                            onDismissRequest()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_kuro_translate),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(MR.strings.kuro_ai_snip_action))
                    }
                }
            }
        }
    }

    if (showSetCoverDialog) {
        SetCoverDialog(
            onConfirm = {
                onSetAsCover()
                showSetCoverDialog = false
            },
            onDismiss = { showSetCoverDialog = false },
        )
    }
}

@Composable
private fun SetCoverDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        text = {
            Text(stringResource(MR.strings.confirm_set_image_as_cover))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
        onDismissRequest = onDismiss,
    )
}
