package eu.kanade.presentation.manga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import eu.kanade.presentation.components.DownloadDropdownMenu
import eu.kanade.presentation.kuro.KuroHeroCover
import eu.kanade.presentation.kuro.LocalKuroCoverTransition
import eu.kanade.presentation.kuro.kuroBounceOnTrigger
import eu.kanade.presentation.kuro.kuroHeroHeight
import eu.kanade.presentation.kuro.kuroPulseWhenEnabled
import eu.kanade.presentation.manga.DownloadAction
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.util.system.copyToClipboard
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.roundedfilled.Favorite
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import mihon.icons.materialsymbols.roundedfilled.Warning
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.SECONDARY_ALPHA
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clickableNoIndication

/** The top of the manga page on phones: the cover fading into the page, with the main actions over it. */
@Composable
fun KuroMangaHero(
    appBarPadding: Dp,
    manga: Manga,
    sourceName: String,
    sourceQuery: String,
    isStubSource: Boolean,
    readCount: Int,
    totalCount: Int,
    hasUnreadChapters: Boolean,
    nextChapterNumber: Double?,
    onContinueReading: () -> Unit,
    onAddToLibraryClicked: () -> Unit,
    onEditCategory: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onCoverClick: () -> Unit,
    doSearch: (query: String, global: Boolean) -> Unit,
    scrollOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val heroHeight = kuroHeroHeight()
    val coverTransition = LocalKuroCoverTransition.current
    val currentScroll by rememberUpdatedState(scrollOffsetProvider)
    DisposableEffect(coverTransition) {
        val heroScroll = { currentScroll() }
        coverTransition?.heroScroll = heroScroll
        onDispose {
            if (coverTransition?.heroScroll === heroScroll) coverTransition.heroScroll = null
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = heroHeight),
        contentAlignment = Alignment.BottomStart,
    ) {
        KuroHeroCover(
            cover = manga.asMangaCover(),
            topPadding = appBarPadding,
            onClick = onCoverClick,
            scrollOffsetProvider = scrollOffsetProvider,
            fadesIn = remember { coverTransition?.coversHeroOf(manga.id) != true },
            onCoverShown = { coverTransition?.onHeroShown(manga.id) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(heroHeight),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = appBarPadding, end = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HeroTitle(
                title = manga.title,
                onSearch = { doSearch(manga.title, true) },
            )
            HeroDetails(
                manga = manga,
                sourceName = sourceName,
                isStubSource = isStubSource,
                onSourceClick = { doSearch(sourceQuery, false) },
                onSearch = { doSearch(it, true) },
            )
            if (readCount > 0 && totalCount > 0) {
                HeroProgress(readCount = readCount, totalCount = totalCount)
            }
            HeroActions(
                favorite = manga.favorite,
                hasUnreadChapters = hasUnreadChapters,
                hasReadChapters = readCount > 0,
                nextChapterNumber = nextChapterNumber,
                onContinueReading = onContinueReading,
                onAddToLibraryClicked = onAddToLibraryClicked,
                onEditCategory = onEditCategory,
                onDownloadActionClicked = onDownloadActionClicked,
            )
        }
    }
}

@Composable
private fun HeroTitle(
    title: String,
    onSearch: () -> Unit,
) {
    val context = LocalContext.current
    Text(
        text = title.ifBlank { stringResource(MR.strings.unknown_title) },
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickableNoIndication(
            onLongClick = { if (title.isNotBlank()) context.copyToClipboard(title, title) },
            onClick = { if (title.isNotBlank()) onSearch() },
        ),
    )
}

@Composable
private fun HeroDetails(
    manga: Manga,
    sourceName: String,
    isStubSource: Boolean,
    onSourceClick: () -> Unit,
    onSearch: (String) -> Unit,
) {
    val context = LocalContext.current
    val creators = listOfNotNull(manga.author, manga.artist)
        .filter { it.isNotBlank() }
        .distinct()
    val textStyle = MaterialTheme.typography.bodyMedium
    val textColor = MaterialTheme.colorScheme.onBackground.copy(alpha = SECONDARY_ALPHA)

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = mangaStatusText(manga.status), style = textStyle, color = textColor)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickableNoIndication(onClick = onSourceClick),
        ) {
            if (isStubSource) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(text = sourceName, style = textStyle, color = MaterialTheme.colorScheme.primary)
        }
        creators.forEach { creator ->
            Text(
                text = creator,
                style = textStyle,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickableNoIndication(
                    onLongClick = { context.copyToClipboard(creator, creator) },
                    onClick = { onSearch(creator) },
                ),
            )
        }
    }
}

@Composable
private fun HeroProgress(
    readCount: Int,
    totalCount: Int,
) {
    Row(
        modifier = Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinearProgressIndicator(
            progress = { readCount.toFloat() / totalCount },
            drawStopIndicator = {},
            modifier = Modifier
                .weight(1f)
                .height(5.dp),
        )
        Text(
            text = stringResource(MR.strings.kuro_manga_read_of_total, readCount, totalCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = SECONDARY_ALPHA),
        )
    }
}

@Composable
private fun HeroActions(
    favorite: Boolean,
    hasUnreadChapters: Boolean,
    hasReadChapters: Boolean,
    nextChapterNumber: Double?,
    onContinueReading: () -> Unit,
    onAddToLibraryClicked: () -> Unit,
    onEditCategory: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
) {
    Row(
        modifier = Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (hasUnreadChapters) {
            Button(
                onClick = onContinueReading,
                shape = ActionShape,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = ActionSize),
            ) {
                MangaReadLabel(hasReadChapters = hasReadChapters, nextChapterNumber = nextChapterNumber)
            }
        }
        LibraryAction(
            favorite = favorite,
            showLabel = !hasUnreadChapters,
            onClick = onAddToLibraryClicked,
            onLongClick = onEditCategory,
        )
        if (onDownloadActionClicked != null) {
            Box {
                var expanded by remember { mutableStateOf(false) }
                HeroIconAction(
                    icon = MaterialSymbols.Rounded.Download,
                    contentDescription = stringResource(MR.strings.manga_download),
                    onClick = { expanded = true },
                )
                DownloadDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    onDownloadClicked = onDownloadActionClicked,
                )
            }
        }
    }
}

@Composable
private fun RowScope.LibraryAction(
    favorite: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val label = stringResource(if (favorite) MR.strings.in_library else MR.strings.add_to_library)
    HeroIconAction(
        icon = if (favorite) MaterialSymbols.RoundedFilled.Favorite else MaterialSymbols.Rounded.Favorite,
        contentDescription = label,
        label = label.takeIf { showLabel },
        tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        onClick = onClick,
        onLongClick = onLongClick,
        iconModifier = Modifier
            .kuroPulseWhenEnabled(enabled = favorite, color = MaterialTheme.colorScheme.primary)
            .kuroBounceOnTrigger(favorite),
        modifier = if (showLabel) Modifier.weight(1f) else Modifier,
    )
}

@Composable
private fun HeroIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    label: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .height(ActionSize)
            .then(if (label == null) Modifier.width(ActionSize) else Modifier)
            .clip(ActionShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f))
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription.takeIf { label == null },
            tint = tint,
            modifier = iconModifier,
        )
        if (label != null) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun MangaReadLabel(
    hasReadChapters: Boolean,
    nextChapterNumber: Double?,
) {
    val action = stringResource(if (hasReadChapters) MR.strings.action_resume else MR.strings.action_start)
    val chapter = nextChapterNumber
        ?.takeIf { it >= 0 }
        ?.let { stringResource(MR.strings.kuro_home_chapter_fmt, formatChapterNumber(it)) }
    Icon(imageVector = MaterialSymbols.RoundedFilled.PlayArrow, contentDescription = null)
    Text(
        text = listOfNotNull(action, chapter).joinToString(" • "),
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 8.dp),
    )
}

private val ActionSize = 52.dp
private val ActionShape = RoundedCornerShape(16.dp)
