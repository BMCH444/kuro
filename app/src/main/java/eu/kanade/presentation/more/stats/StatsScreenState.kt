package eu.kanade.presentation.more.stats

import androidx.compose.runtime.Immutable
import eu.kanade.domain.kuro.KuroReadingStats
import eu.kanade.presentation.more.stats.data.StatsData
import tachiyomi.domain.manga.model.Manga

sealed interface StatsScreenState {
    @Immutable
    data object Loading : StatsScreenState

    @Immutable
    data class Success(
        val overview: StatsData.Overview,
        val titles: StatsData.Titles,
        val chapters: StatsData.Chapters,
        val trackers: StatsData.Trackers,
        val kuroStats: KuroReadingStats? = null,
        /** The mangas that were read, by their ids. */
        val mangas: Map<Long, Manga> = emptyMap(),
    ) : StatsScreenState
}
