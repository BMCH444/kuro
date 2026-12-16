package eu.kanade.presentation.kuro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import eu.kanade.domain.kuro.KuroMoment
import eu.kanade.domain.kuro.KuroMomentTag
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.data.kuro.KuroMomentImageSaver
import eu.kanade.tachiyomi.ui.kuro.KuroMomentsState
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Book
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.Photo
import mihon.icons.materialsymbols.rounded.Share
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun KuroMomentsContent(
    state: KuroMomentsState,
    snackbarHostState: SnackbarHostState,
    onNavigateUp: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onClickMoment: (KuroMoment) -> Unit,
    onDismissViewer: () -> Unit,
    onEditMoment: (KuroMoment) -> Unit,
    onDismissEditor: () -> Unit,
    onSaveEdit: (id: String, note: String, tag: String) -> Unit,
    onDeleteMoment: (KuroMoment) -> Unit,
    onShareMoment: (KuroMoment) -> Unit,
    onOpenManga: (Long) -> Unit,
    onJumpToReader: (KuroMoment) -> Unit,
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<KuroMoment?>(null) }

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(MR.strings.kuro_moments_title),
                subtitle = if (state.totalCount > 0) {
                    stringResource(MR.strings.kuro_moments_count, state.totalCount)
                } else {
                    stringResource(MR.strings.kuro_moments_subtitle)
                },
                navigateUp = onNavigateUp,
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = contentPadding.calculateTopPadding()),
        ) {
            if (state.totalCount > 0) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "tag_all") {
                        FilterChip(
                            selected = state.selectedTag == null,
                            onClick = { onSelectTag(null) },
                            label = { Text(stringResource(MR.strings.kuro_moments_tag_all)) },
                        )
                    }
                    items(KuroMomentTag.all, key = { it }) { tag ->
                        FilterChip(
                            selected = state.selectedTag == tag,
                            onClick = { onSelectTag(tag) },
                            label = { Text(kuroMomentTagLabel(tag)) },
                        )
                    }
                }
            }

            when {
                state.isLoading -> {
                    LoadingScreen(Modifier.fillMaxSize())
                }
                state.items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        KuroGlassCard(
                            highlightBorder = true,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(52.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = MaterialSymbols.Rounded.Photo,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(MR.strings.kuro_moments_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(MR.strings.kuro_moments_empty_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 4.dp,
                            end = 16.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = state.items,
                            key = { it.id },
                        ) { moment ->
                            val imageFile = remember(moment.imageFileName) {
                                KuroMomentImageSaver.resolveImageFile(context, moment.imageFileName)
                            }
                            KuroGlassCard(
                                onClick = { onClickMoment(moment) },
                                onLongClick = { onEditMoment(moment) },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.76f)
                                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                                ) {
                                    AsyncImage(
                                        model = imageFile,
                                        contentDescription = moment.mangaTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (moment.tag.isNotBlank()) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp),
                                        ) {
                                            Text(
                                                text = kuroMomentTagLabel(moment.tag),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = moment.mangaTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(
                                            MR.strings.kuro_moments_chapter_page,
                                            moment.chapterName,
                                            moment.pageNumber,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (moment.note.isNotBlank()) {
                                        Text(
                                            text = moment.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.viewingMoment?.let { viewing ->
        KuroMomentViewerDialog(
            moment = viewing,
            onDismiss = onDismissViewer,
            onJumpToReader = { onJumpToReader(viewing) },
            onOpenManga = { onOpenManga(viewing.mangaId) },
            onShare = { onShareMoment(viewing) },
            onEdit = {
                onDismissViewer()
                onEditMoment(viewing)
            },
            onDelete = { pendingDelete = viewing },
        )
    }

    state.editingMoment?.let { editing ->
        KuroMomentEditDialog(
            title = stringResource(MR.strings.kuro_moments_edit_title),
            initialNote = editing.note,
            initialTag = editing.tag,
            onConfirm = { note, tag -> onSaveEdit(editing.id, note, tag) },
            onDismiss = onDismissEditor,
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(MR.strings.kuro_moments_delete)) },
            text = { Text(stringResource(MR.strings.kuro_moments_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteMoment(target)
                    },
                ) {
                    Text(
                        text = stringResource(MR.strings.kuro_moments_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun KuroMomentViewerDialog(
    moment: KuroMoment,
    onDismiss: () -> Unit,
    onJumpToReader: () -> Unit,
    onOpenManga: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val imageFile = remember(moment.imageFileName) {
        KuroMomentImageSaver.resolveImageFile(context, moment.imageFileName)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        KuroGlassCard(
            highlightBorder = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = moment.mangaTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                MR.strings.kuro_moments_chapter_page,
                                moment.chapterName,
                                moment.pageNumber,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row {
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Share,
                                contentDescription = stringResource(MR.strings.kuro_moments_share),
                            )
                        }
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Edit,
                                contentDescription = stringResource(MR.strings.kuro_moments_edit),
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Delete,
                                contentDescription = stringResource(MR.strings.kuro_moments_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = MaterialSymbols.Rounded.Close,
                                contentDescription = stringResource(MR.strings.action_cancel),
                            )
                        }
                    }
                }

                AsyncImage(
                    model = imageFile,
                    contentDescription = moment.mangaTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 420.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )

                if (moment.note.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = moment.note,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenManga,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Book,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(MR.strings.kuro_moments_open_manga),
                            modifier = Modifier.padding(start = 6.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onJumpToReader,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(MR.strings.kuro_moments_jump_page, moment.pageNumber),
                            modifier = Modifier.padding(start = 6.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KuroMomentEditDialog(
    title: String,
    initialNote: String,
    initialTag: String,
    onConfirm: (note: String, tag: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by remember(initialNote) { mutableStateOf(initialNote) }
    var selectedTag by remember(initialTag) { mutableStateOf(initialTag.ifBlank { KuroMomentTag.EPIC }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(MR.strings.kuro_moments_tag_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(KuroMomentTag.all, key = { it }) { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { selectedTag = tag },
                            label = { Text(kuroMomentTagLabel(tag)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(MR.strings.kuro_moments_note_hint)) },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(note, selectedTag) }) {
                Text(stringResource(MR.strings.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
fun kuroMomentTagLabel(tag: String): String {
    return when (tag) {
        KuroMomentTag.EPIC -> stringResource(MR.strings.kuro_moments_tag_epic)
        KuroMomentTag.FUNNY -> stringResource(MR.strings.kuro_moments_tag_funny)
        KuroMomentTag.ART -> stringResource(MR.strings.kuro_moments_tag_art)
        KuroMomentTag.EMOTIONAL -> stringResource(MR.strings.kuro_moments_tag_emotional)
        KuroMomentTag.QUOTE -> stringResource(MR.strings.kuro_moments_tag_quote)
        else -> tag
    }
}
