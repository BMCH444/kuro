package eu.kanade.presentation.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.library.LibraryItem
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Newspaper
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.secondaryItemAlpha

/** Folds the shelves into slim tabs while the manga below scroll, and opens them again at the top. */
@Stable
internal class LibraryShelvesState(private val foldDistance: Float) {

    /** 0 when open, 1 when folded. */
    var foldedFraction by mutableFloatStateOf(0f)
        private set

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            return if (available.y < 0f) foldBy(available.y) else Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            return if (available.y > 0f) foldBy(available.y) else Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (foldedFraction > 0f && foldedFraction < 1f) animateTo(if (foldedFraction > 0.5f) 1f else 0f)
            return Velocity.Zero
        }
    }

    suspend fun open() {
        animateTo(0f)
    }

    private suspend fun animateTo(target: Float) {
        animate(initialValue = foldedFraction, targetValue = target) { value, _ -> foldedFraction = value }
    }

    private fun foldBy(scrolled: Float): Offset {
        val previous = foldedFraction
        foldedFraction = (previous - scrolled / foldDistance).coerceIn(0f, 1f)
        return Offset(0f, (previous - foldedFraction) * foldDistance)
    }
}

@Composable
internal fun rememberLibraryShelvesState(): LibraryShelvesState {
    val foldDistance = with(LocalDensity.current) { (OpenHeight - FoldedHeight).toPx() }
    return remember(foldDistance) { LibraryShelvesState(foldDistance) }
}

/** The categories as shelves, each showing a fan of its first covers. */
@Composable
internal fun LibraryShelves(
    state: LibraryShelvesState,
    categories: List<Category>,
    currentPage: Int,
    getItemCountForCategory: (Category) -> Int?,
    getItemsForCategory: (Category) -> List<LibraryItem>,
    onClickCategory: (Int) -> Unit,
    newChaptersCount: Int,
    onClickNewChapters: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentPage) {
        listState.animateScrollToItem(currentPage)
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "new_chapters") {
            Shelf(
                foldedFraction = { state.foldedFraction },
                label = stringResource(MR.strings.kuro_library_new),
                count = newChaptersCount.takeIf { it > 0 },
                isSelected = false,
                onClick = onClickNewChapters,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Newspaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        itemsIndexed(categories, key = { _, category -> category.id }) { index, category ->
            Shelf(
                foldedFraction = { state.foldedFraction },
                label = category.visualName,
                count = getItemCountForCategory(category),
                isSelected = index == currentPage,
                onClick = { onClickCategory(index) },
            ) {
                CoverFan(items = getItemsForCategory(category).take(FAN_SIZE))
            }
        }
    }
}

@Composable
private fun Shelf(
    foldedFraction: () -> Float,
    label: String,
    count: Int?,
    isSelected: Boolean,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) colors.primary else colors.surfaceContainerHigh,
        label = "shelf_container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) colors.onPrimary else colors.onSurface,
        label = "shelf_content",
    )
    Surface(
        selected = isSelected,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.layout { measurable, constraints ->
            val height = lerp(OpenHeight, FoldedHeight, foldedFraction()).roundToPx()
            val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
            layout(placeable.width, height) { placeable.place(0, 0) }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(min = 104.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .size(width = 104.dp, height = 60.dp)
                    .graphicsLayer {
                        val openFraction = 1f - foldedFraction()
                        alpha = (openFraction * 2f - 1f).coerceAtLeast(0f)
                        scaleX = 0.7f + 0.3f * openFraction
                        scaleY = scaleX
                    },
            ) {
                picture()
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
                if (count != null) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = LocalContentColor.current,
                        modifier = Modifier.secondaryItemAlpha(),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverFan(items: List<LibraryItem>) {
    // The first cover sits in front, the others lean out from behind it
    items.forEachIndexed { index, item ->
        val side = when (index) {
            0 -> 0
            1 -> 1
            else -> -1
        }
        MangaCover.Book(
            data = item.libraryManga.manga.asMangaCover(),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .zIndex(if (index == 0) 1f else 0f)
                .offset(x = 22.dp * side)
                .graphicsLayer {
                    rotationZ = 10f * side
                    scaleX = if (side == 0) 1f else 0.86f
                    scaleY = scaleX
                }
                .width(40.dp),
        )
    }
}

private val OpenHeight = 108.dp
private val FoldedHeight = 40.dp
private const val FAN_SIZE = 3
