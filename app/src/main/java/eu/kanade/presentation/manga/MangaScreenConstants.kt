package eu.kanade.presentation.manga

enum class DownloadAction {
    NEXT_1_CHAPTER,
    NEXT_5_CHAPTERS,
    NEXT_10_CHAPTERS,
    NEXT_25_CHAPTERS,
    UNREAD_CHAPTERS,
    BOOKMARKED_CHAPTERS,
}

enum class MangaScreenItem {
    INFO_BOX,
    DESCRIPTION_WITH_TAG,
    KURO_TABS,
    KURO_SIMILAR,
    KURO_READING,
    KURO_CHAPTER_RANGES,
    KURO_CHAPTERS_FAILED,
    CHAPTER_HEADER,
    CHAPTER,
}
