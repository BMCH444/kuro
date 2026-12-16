package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.components.UpIcon
import eu.kanade.presentation.kuro.kuroBounceOnTrigger
import eu.kanade.presentation.kuro.kuroSpringPress
import eu.kanade.presentation.kuro.rememberKuroGlassBorderBrush
import eu.kanade.presentation.theme.LocalKuroCinematicUi
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Bookmark
import mihon.icons.materialsymbols.rounded.MoreVert
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ReaderTopBar(
    mangaTitle: String?,
    chapterTitle: String?,
    navigateUp: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmarked: () -> Unit,
    onOpenInWebView: (() -> Unit)?,
    onOpenInBrowser: (() -> Unit)?,
    onShare: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onClickTitle: (() -> Unit)? = null,
) {
    if (!LocalKuroCinematicUi.current) {
        AppBar(
            modifier = modifier,
            backgroundColor = Color.Transparent,
            title = mangaTitle,
            subtitle = chapterTitle,
            navigateUp = navigateUp,
            actions = {
                AppBarActions(
                    actions = buildList {
                        add(
                            AppBar.Action(
                                title = stringResource(
                                    if (bookmarked) {
                                        MR.strings.action_remove_bookmark
                                    } else {
                                        MR.strings.action_bookmark
                                    },
                                ),
                                icon = if (bookmarked) {
                                    MaterialSymbols.RoundedFilled.Bookmark
                                } else {
                                    MaterialSymbols.Rounded.Bookmark
                                },
                                onClick = onToggleBookmarked,
                            ),
                        )
                        onOpenInWebView?.let {
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_open_in_web_view),
                                    onClick = it,
                                ),
                            )
                        }
                        onOpenInBrowser?.let {
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_open_in_browser),
                                    onClick = it,
                                ),
                            )
                        }
                        onShare?.let {
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_share),
                                    onClick = it,
                                ),
                            )
                        }
                    },
                )
            },
        )
        return
    }

    val haptic = LocalHapticFeedback.current
    val backInteraction = remember { MutableInteractionSource() }
    val bookmarkInteraction = remember { MutableInteractionSource() }
    val overflowInteraction = remember { MutableInteractionSource() }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val glassColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (isSystemInDarkTheme()) 0.90f else 0.95f,
    )
    val glassBorder = rememberKuroGlassBorderBrush()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = glassColor,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, glassBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .kuroSpringPress(interactionSource = backInteraction, pressedScale = 0.88f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = backInteraction,
                        indication = LocalIndication.current,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            navigateUp()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                UpIcon()
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (onClickTitle != null) {
                            Modifier.clickable(onClick = onClickTitle)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                mangaTitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                chapterTitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(repeatDelayMillis = 2_000),
                    )
                }
            }

            val bookmarkDescription = stringResource(
                if (bookmarked) {
                    MR.strings.action_remove_bookmark
                } else {
                    MR.strings.action_bookmark
                },
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .kuroSpringPress(interactionSource = bookmarkInteraction, pressedScale = 0.88f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = bookmarkInteraction,
                        indication = LocalIndication.current,
                        onClickLabel = bookmarkDescription,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleBookmarked()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (bookmarked) {
                        MaterialSymbols.RoundedFilled.Bookmark
                    } else {
                        MaterialSymbols.Rounded.Bookmark
                    },
                    contentDescription = bookmarkDescription,
                    tint = if (bookmarked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.kuroBounceOnTrigger(bookmarked),
                )
            }

            val hasOverflow = onOpenInWebView != null || onOpenInBrowser != null || onShare != null
            if (hasOverflow) {
                Box {
                    val overflowDescription = stringResource(MR.strings.action_menu_overflow_description)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .kuroSpringPress(interactionSource = overflowInteraction, pressedScale = 0.88f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = overflowInteraction,
                                indication = LocalIndication.current,
                                onClickLabel = overflowDescription,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showOverflowMenu = true
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.MoreVert,
                            contentDescription = overflowDescription,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        onOpenInWebView?.let { openInWebView ->
                            DropdownMenuItem(
                                text = { Text(stringResource(MR.strings.action_open_in_web_view)) },
                                onClick = {
                                    showOverflowMenu = false
                                    openInWebView()
                                },
                            )
                        }
                        onOpenInBrowser?.let { openInBrowser ->
                            DropdownMenuItem(
                                text = { Text(stringResource(MR.strings.action_open_in_browser)) },
                                onClick = {
                                    showOverflowMenu = false
                                    openInBrowser()
                                },
                            )
                        }
                        onShare?.let { share ->
                            DropdownMenuItem(
                                text = { Text(stringResource(MR.strings.action_share)) },
                                onClick = {
                                    showOverflowMenu = false
                                    share()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
