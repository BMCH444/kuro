package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.kuro.GlassBackdrop
import eu.kanade.presentation.kuro.glass
import eu.kanade.presentation.reader.appbars.DockAction
import eu.kanade.presentation.reader.appbars.KuroChapterSlider
import eu.kanade.presentation.reader.appbars.KuroReaderDock
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.State
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.FormatListBulleted
import mihon.icons.materialsymbols.automirroredrounded.Undo
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.ContentCopy
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.FormatSize
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.MoreHoriz
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.roundedfilled.FormatQuote
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** What is most used while reading, with the way through the chapter and, once jumped, the way back. */
@Composable
internal fun NovelBottomBar(
    state: State,
    isRtl: Boolean,
    minutesLeftAt: (percent: Int) -> Int?,
    backdrop: GlassBackdrop,
    actions: NovelReaderActions,
    onShowChapters: () -> Unit,
    onShowLook: () -> Unit,
    onSearch: () -> Unit,
    onShowMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var draggedTo by remember { mutableStateOf<Int?>(null) }
    var cameFrom by remember(state.currentChapterId) { mutableStateOf<NovelPosition?>(null) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cameFrom?.takeIf { draggedTo == null }?.let { place ->
                GlassPill(
                    text = stringResource(MR.strings.kuro_novel_back_to, place.percent),
                    icon = MaterialSymbols.AutoMirroredRounded.Undo,
                    backdrop = backdrop,
                    onClick = {
                        actions.onJump(place)
                        cameFrom = null
                    },
                )
            }
            draggedTo?.let { percent ->
                val minutesLeft = minutesLeftAt(percent)
                GlassPill(
                    text = if (minutesLeft == null) {
                        stringResource(MR.strings.kuro_novel_percent, percent)
                    } else {
                        stringResource(MR.strings.kuro_novel_percent_and_time, percent, minutesText(minutesLeft))
                    },
                    backdrop = backdrop,
                )
            }
        }
        KuroReaderDock(
            backdrop = backdrop,
            actions = listOf(
                DockAction(
                    label = MR.strings.chapters,
                    icon = MaterialSymbols.AutoMirroredRounded.FormatListBulleted,
                    onClick = onShowChapters,
                ),
                DockAction(MR.strings.kuro_novel_look, MaterialSymbols.Rounded.FormatSize, onShowLook),
                DockAction(MR.strings.kuro_novel_find, MaterialSymbols.Rounded.Search, onSearch),
                DockAction(MR.strings.label_more, MaterialSymbols.Rounded.MoreHoriz, onShowMore),
            ),
            slider = {
                KuroChapterSlider(
                    value = state.position.percent,
                    valueRange = 0..100,
                    isRtl = isRtl,
                    onDrag = { draggedTo = it },
                    onSeek = {
                        cameFrom = state.position
                        actions.onSeek(it)
                    },
                    onPreviousChapter = { actions.onOpenAdjacentChapter(-1) }
                        .takeIf { state.adjacentChapter(-1) != null },
                    onNextChapter = { actions.onOpenAdjacentChapter(1) }.takeIf { state.adjacentChapter(1) != null },
                )
            },
        )
    }
}

@Composable
internal fun minutesText(minutes: Int): String =
    pluralStringResource(MR.plurals.kuro_novel_minutes_left, minutes, minutes)

@Composable
private fun GlassPill(
    text: String,
    backdrop: GlassBackdrop,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .glass(backdrop, CircleShape)
            .then(if (onClick == null) Modifier else Modifier.clip(CircleShape).clickable(onClick = onClick))
            .heightIn(min = 44.dp)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Finds [query] in the chapter. [search] is null until something is typed. */
@Composable
internal fun NovelSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    search: NovelSearch?,
    onMove: (offset: Int) -> Unit,
    onClose: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    val count = search?.places?.size ?: 0
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glass(backdrop, RoundedCornerShape(26.dp))
            .pointerInput(Unit) {}
            .heightIn(min = 56.dp)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(MR.strings.kuro_novel_find_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    field()
                }
            },
        )
        if (search != null) {
            Text(
                text = if (count == 0) {
                    stringResource(MR.strings.kuro_novel_find_none)
                } else {
                    stringResource(MR.strings.kuro_novel_find_count, search.index + 1, count)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        IconButton(onClick = { onMove(-1) }, enabled = count > 0) {
            Icon(MaterialSymbols.Rounded.KeyboardArrowUp, stringResource(MR.strings.kuro_novel_find_previous))
        }
        IconButton(onClick = { onMove(1) }, enabled = count > 0) {
            Icon(MaterialSymbols.Rounded.KeyboardArrowDown, stringResource(MR.strings.kuro_novel_find_next))
        }
        IconButton(onClick = onClose) {
            Icon(MaterialSymbols.Rounded.Close, stringResource(MR.strings.action_close))
        }
    }
}

/** What can be done with the text selected. */
@Composable
internal fun NovelSelectionBar(
    onQuote: () -> Unit,
    onCopy: () -> Unit,
    onSearch: () -> Unit,
    onReplace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(modifier = Modifier.padding(6.dp)) {
            SelectionAction(
                icon = MaterialSymbols.RoundedFilled.FormatQuote,
                label = MR.strings.kuro_novel_card_short,
                onClick = onQuote,
                isMain = true,
            )
            SelectionAction(MaterialSymbols.Rounded.ContentCopy, MR.strings.copy, onCopy)
            SelectionAction(MaterialSymbols.Rounded.Edit, MR.strings.kuro_novel_replace_short, onReplace)
            SelectionAction(MaterialSymbols.Rounded.Search, MR.strings.kuro_novel_search_web, onSearch)
        }
    }
}

@Composable
private fun SelectionAction(icon: ImageVector, label: StringResource, onClick: () -> Unit, isMain: Boolean = false) {
    Surface(
        onClick = onClick,
        color = if (isMain) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = if (isMain) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.widthIn(min = 68.dp).padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = stringResource(label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
internal fun NovelPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 12.dp,
        modifier = modifier.widthIn(max = 640.dp).fillMaxWidth(),
    ) {
        Box(modifier = Modifier.navigationBarsPadding().padding(top = 12.dp)) { content() }
    }
}
