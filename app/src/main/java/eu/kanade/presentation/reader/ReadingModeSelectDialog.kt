package eu.kanade.presentation.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.manga.model.readingMode
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Chooses between the mode Kuro finds best, a long strip and pages, for one title or for all of them. */
@Composable
fun ReadingModeSelectDialog(
    onDismissRequest: () -> Unit,
    viewModel: ReaderSettingsViewModel,
) {
    val manga by viewModel.mangaFlow.collectAsState()
    val defaultFlag by viewModel.preferences.defaultReadingMode.collectAsState()
    val resolvedMode by viewModel.readingMode.collectAsState()
    val mangaMode = ReadingMode.fromPreference(manga?.readingMode?.toInt())
    val isOnlyForTitle = mangaMode != ReadingMode.DEFAULT
    var savesForTitle by rememberSaveable { mutableStateOf(true) }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        ReadingModeContent(
            chosenMode = if (isOnlyForTitle) mangaMode else ReadingMode.fromPreference(defaultFlag),
            resolvedMode = resolvedMode,
            savesForTitle = savesForTitle,
            onChangeSavesForTitle = { onlyTitle ->
                savesForTitle = onlyTitle
                if (!onlyTitle && isOnlyForTitle) viewModel.setReadingMode(mangaMode, onlyForTitle = false)
            },
            onChooseMode = { viewModel.setReadingMode(it, onlyForTitle = savesForTitle) },
        )
    }
}

@Composable
private fun ReadingModeContent(
    chosenMode: ReadingMode,
    resolvedMode: ReadingMode,
    savesForTitle: Boolean,
    onChangeSavesForTitle: (Boolean) -> Unit,
    onChooseMode: (ReadingMode) -> Unit,
) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(text = stringResource(MR.strings.viewer), style = MaterialTheme.typography.titleLarge)
        ReadingModeChooser(
            chosenMode = chosenMode,
            automaticNote = if (resolvedMode.type == ReadingMode.ViewerType.Webtoon) {
                MR.strings.kuro_mode_automatic_strip
            } else {
                MR.strings.kuro_mode_automatic_pages
            },
            onChooseMode = onChooseMode,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .toggleable(value = savesForTitle, role = Role.Switch, onValueChange = onChangeSavesForTitle)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MR.strings.kuro_mode_only_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = savesForTitle, onCheckedChange = null)
        }
    }
}

/** The three ways to read as pictures, then the variants of the chosen one. */
@Composable
internal fun ReadingModeChooser(
    chosenMode: ReadingMode,
    automaticNote: StringResource,
    onChooseMode: (ReadingMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeCard(
                label = MR.strings.kuro_mode_automatic,
                isChosen = chosenMode == ReadingMode.DEFAULT,
                onClick = { onChooseMode(ReadingMode.DEFAULT) },
            ) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StripPicture(Modifier.weight(1f))
                    PagesPicture(Modifier.weight(1f), count = 1)
                }
            }
            ModeCard(
                label = MR.strings.webtoon_viewer,
                isChosen = chosenMode.type == ReadingMode.ViewerType.Webtoon,
                onClick = { onChooseMode(ReadingMode.WEBTOON) },
            ) {
                StripPicture(Modifier.width(34.dp))
            }
            ModeCard(
                label = MR.strings.kuro_mode_pages,
                isChosen = chosenMode.type == ReadingMode.ViewerType.Pager,
                onClick = { onChooseMode(ReadingMode.RIGHT_TO_LEFT) },
            ) {
                PagesPicture(Modifier.fillMaxWidth(), count = 2)
            }
        }
        when (chosenMode.type) {
            null -> Text(
                text = stringResource(automaticNote),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReadingMode.ViewerType.Webtoon -> ModeVariants(StripVariants, chosenMode, onChooseMode)
            ReadingMode.ViewerType.Pager -> ModeVariants(PageVariants, chosenMode, onChooseMode)
        }
    }
}

@Composable
private fun RowScope.ModeCard(
    label: StringResource,
    isChosen: Boolean,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(if (isChosen) colors.secondaryContainer else colors.surfaceContainerHighest)
            .then(if (isChosen) Modifier.border(2.dp, colors.primary, shape) else Modifier)
            .selectable(selected = isChosen, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.height(84.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { picture() }
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun StripPicture(modifier: Modifier) {
    Column(modifier = modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf(1f, 1.6f, 0.8f).forEach { share -> PicturePanel(Modifier.weight(share).fillMaxWidth()) }
    }
}

@Composable
private fun PagesPicture(modifier: Modifier, count: Int) {
    Row(modifier = modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(count) { PicturePanel(Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp)) }
    }
}

@Composable
private fun PicturePanel(modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
    )
}

@Composable
private fun ModeVariants(modes: List<ReadingMode>, chosenMode: ReadingMode, onChooseMode: (ReadingMode) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEach { mode ->
            FilterChip(
                selected = mode == chosenMode,
                onClick = { onChooseMode(mode) },
                label = { Text(text = stringResource(variantLabel(mode))) },
            )
        }
    }
}

private fun variantLabel(mode: ReadingMode): StringResource = when (mode) {
    ReadingMode.RIGHT_TO_LEFT -> MR.strings.kuro_mode_right_to_left
    ReadingMode.LEFT_TO_RIGHT -> MR.strings.kuro_mode_left_to_right
    ReadingMode.VERTICAL -> MR.strings.kuro_mode_vertical
    ReadingMode.CONTINUOUS_VERTICAL -> MR.strings.kuro_mode_gaps
    else -> MR.strings.kuro_mode_no_gaps
}

private val StripVariants = listOf(ReadingMode.WEBTOON, ReadingMode.CONTINUOUS_VERTICAL)
private val PageVariants = listOf(ReadingMode.RIGHT_TO_LEFT, ReadingMode.LEFT_TO_RIGHT, ReadingMode.VERTICAL)

@PreviewLightDark
@Composable
private fun ReadingModeContentPreview() {
    TachiyomiPreviewTheme {
        Surface {
            ReadingModeContent(
                chosenMode = ReadingMode.DEFAULT,
                resolvedMode = ReadingMode.WEBTOON,
                savesForTitle = true,
                onChangeSavesForTitle = {},
                onChooseMode = {},
            )
        }
    }
}
