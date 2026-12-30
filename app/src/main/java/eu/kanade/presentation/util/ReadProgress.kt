package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import eu.kanade.tachiyomi.novel.NovelPosition
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** How far a chapter that was started is read: the page of a comic, or the percentage of a novel. */
@Composable
fun readProgressText(sourceId: Long, read: Boolean, lastPageRead: Int): String? = when {
    read || lastPageRead <= 0 -> null
    isNovelSource(sourceId) -> {
        stringResource(MR.strings.kuro_novel_percent, NovelPosition.percentOf(lastPageRead).coerceAtLeast(1))
    }
    else -> stringResource(MR.strings.chapter_progress, lastPageRead + 1)
}
