package eu.kanade.tachiyomi.ui.reader.novel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.domain.chapter.model.toSChapter
import eu.kanade.domain.kuro.KuroMoment
import eu.kanade.domain.kuro.KuroMomentTag
import eu.kanade.domain.kuro.KuroMomentsStore
import eu.kanade.domain.kuro.KuroReadingSessionStore
import eu.kanade.domain.source.interactor.GetIncognitoState
import eu.kanade.domain.track.interactor.TrackChapter
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.coil.ChapterThumbnailImage
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.kuro.KuroMomentImageSaver
import eu.kanade.tachiyomi.data.saver.Image
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.saver.Location
import eu.kanade.tachiyomi.novel.NovelChapterLoader
import eu.kanade.tachiyomi.novel.NovelChapterText
import eu.kanade.tachiyomi.novel.NovelPosition
import eu.kanade.tachiyomi.novel.reader.NovelBlock
import eu.kanade.tachiyomi.novel.reader.NovelPaceMeter
import eu.kanade.tachiyomi.novel.reader.NovelReaderPreferences
import eu.kanade.tachiyomi.novel.reader.NovelTextParser
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.chapter.removeDuplicates
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.chapter.service.getChapterSort
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.history.interactor.UpsertHistory
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@AssistedInject
class NovelReaderViewModel(
    @Assisted private val savedState: SavedStateHandle,
    @AppCoroutineScope private val appScope: CoroutineScope,
    private val context: Context,
    private val sourceManager: SourceManager,
    private val downloadManager: DownloadManager,
    private val chapterLoader: NovelChapterLoader,
    private val imageSaver: ImageSaver,
    val preferences: NovelReaderPreferences,
    private val readerPreferences: ReaderPreferences,
    private val downloadPreferences: DownloadPreferences,
    private val libraryPreferences: LibraryPreferences,
    private val trackPreferences: TrackPreferences,
    private val trackChapter: TrackChapter,
    private val getManga: GetManga,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getMangaWithChapters: GetMangaWithChapters,
    private val getIncognitoState: GetIncognitoState,
    private val upsertHistory: UpsertHistory,
    private val updateChapter: UpdateChapter,
    private val readingSessionStore: KuroReadingSessionStore,
    private val momentsStore: KuroMomentsStore,
) : ViewModel() {

    @AssistedFactory
    @ViewModelAssistedFactoryKey(NovelReaderViewModel::class)
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): NovelReaderViewModel = create(extras.createSavedStateHandle())

        fun create(@Assisted savedState: SavedStateHandle): NovelReaderViewModel
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var source: Source? = null
    private var isIncognito = false

    /** The text as it came, to lay it out again when the user's replacements change. */
    private val rawTexts = mutableMapOf<Long, NovelChapterText>()
    private val loadJobs = mutableMapOf<Long, Job>()

    private var readStart: Instant? = null
    private val paceMeter = NovelPaceMeter()

    // Serializes the progress writes, which outlive the reader, so they are applied in order
    private val progressWrites = Mutex()
    private var pendingProgress: Pair<Long, Int>? = null
    private var pendingProgressSave: Job? = null

    init {
        viewModelScope.launch { load() }
        preferences.replacements.changes()
            .drop(1)
            .onEach { layOutAgain() }
            .launchIn(viewModelScope)
    }

    private suspend fun load() {
        val manga = getManga.await(savedState.get<Long>(MANGA_KEY) ?: -1L)
        val chapterId = savedState.get<Long>(CHAPTER_KEY) ?: -1L
        if (manga == null) {
            _state.update { it.copy(isMissing = true) }
            return
        }
        isIncognito = getIncognitoState.await(manga.source)
        source = sourceManager.getOrStub(manga.source)
        val chapters = readableChapters(manga, chapterId)
        val chapter = chapters.find { it.id == chapterId }
        if (chapter == null) {
            _state.update { it.copy(isMissing = true) }
            return
        }
        _state.update { it.copy(manga = manga, chapters = chapters) }

        // Taken once: a chapter opened later starts where it was left
        val requestedPosition = savedState.remove<Int>(POSITION_KEY)
        open(chapter, requestedPosition?.let(NovelPosition::unpack) ?: chapter.savedPosition())

        if (!manga.initialized) followGrowingList(manga, chapterId)
    }

    /** A long novel can be opened while the rest of its chapters are still being listed. */
    private suspend fun followGrowingList(manga: Manga, openedId: Long) {
        getMangaWithChapters.subscribe(manga.id)
            .transformWhile { (current, chapters) ->
                emit(chapters.size)
                !current.initialized
            }
            .distinctUntilChanged()
            .collect {
                val keptIds = _state.value.chapters.mapTo(HashSet()) { it.id }
                val listed = readableChapters(manga, openedId, keptIds)
                _state.update { state ->
                    val known = state.chapters.associateBy { it.id }
                    // The state is ahead of the database, where progress is saved a little later
                    val chapters = listed.map { chapter ->
                        val current = known[chapter.id] ?: return@map chapter
                        chapter.copy(
                            read = current.read,
                            bookmark = current.bookmark,
                            lastPageRead = current.lastPageRead,
                        )
                    }
                    state.copy(chapters = chapters)
                }
            }
    }

    private suspend fun readableChapters(
        manga: Manga,
        openedId: Long,
        keptIds: Set<Long> = setOf(openedId),
    ): List<Chapter> {
        val chapters = getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true).let { filtered ->
            if (filtered.any { it.id == openedId }) {
                filtered
            } else {
                getChaptersByMangaId.await(manga.id, applyScanlatorFilter = false)
            }
        }
        val opened = chapters.find { it.id == openedId } ?: return chapters
        val sorted = chapters
            .filter { it.id in keptIds || !(readerPreferences.skipRead.get() && it.read) }
            .sortedWith(getChapterSort(manga, sortDescending = false))
        return if (readerPreferences.skipDupe.get()) sorted.removeDuplicates(opened) else sorted
    }

    private fun Chapter.savedPosition(): NovelPosition = NovelPosition.unpack(if (read) 0 else lastPageRead)

    fun openChapter(chapterId: Long) {
        val chapter = _state.value.chapters.find { it.id == chapterId } ?: return
        viewModelScope.launch { open(chapter, chapter.savedPosition()) }
    }

    fun openAdjacentChapter(offset: Int) {
        val chapter = _state.value.adjacentChapter(offset) ?: return
        viewModelScope.launch { open(chapter, chapter.savedPosition()) }
    }

    private fun open(chapter: Chapter, position: NovelPosition) {
        loadJobs.values.forEach(Job::cancel)
        loadJobs.clear()
        rawTexts.clear()
        setCurrentChapter(chapter.id, position)
        _state.update {
            it.copy(
                session = it.session + 1,
                loaded = listOf(LoadedChapter(chapter)),
            )
        }
        loadText(chapter)
    }

    private fun loadText(chapter: Chapter, forceRefresh: Boolean = false) {
        val manga = _state.value.manga ?: return
        val chapterSource = source ?: return
        loadJobs[chapter.id] = viewModelScope.launch {
            val content = try {
                val text = chapterLoader.load(manga, chapter, chapterSource, forceRefresh)
                rawTexts[chapter.id] = text
                layOut(chapter, text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                ChapterContent.Failed(e)
            }
            setContent(chapter.id, content)
        }
    }

    private fun setContent(chapterId: Long, content: ChapterContent) = _state.update { state ->
        state.copy(loaded = state.loaded.map { if (it.chapter.id == chapterId) it.copy(content = content) else it })
    }

    private suspend fun layOut(chapter: Chapter, text: NovelChapterText): ChapterContent {
        val sourceId = _state.value.manga!!.source
        val replacements = preferences.replacements.get()
        return withContext(Dispatchers.Default) {
            val blocks = NovelTextParser.parse(text.html, chapterUrl(chapter).orEmpty(), chapter.name, replacements)
            if (blocks.isEmpty()) return@withContext ChapterContent.Failed(null)
            ChapterContent.Loaded(
                blocks = blocks,
                images = blocks.filterIsInstance<NovelBlock.Image>().associate { image ->
                    image.number to (
                        text.downloadedImages[image.number] ?: ChapterThumbnailImage(sourceId, image.url)
                        )
                },
            )
        }
    }

    private suspend fun layOutAgain() {
        _state.value.loaded.forEach { loaded ->
            val text = rawTexts[loaded.chapter.id] ?: return@forEach
            setContent(loaded.chapter.id, layOut(loaded.chapter, text))
        }
    }

    fun loadNext() {
        val state = _state.value
        val last = state.loaded.lastOrNull() ?: return
        if (last.content !is ChapterContent.Loaded) return
        val next = state.chapters.getOrNull(state.indexOf(last.chapter.id) + 1) ?: return
        _state.update { it.copy(loaded = (it.loaded + LoadedChapter(next)).takeLast(MAX_LOADED_CHAPTERS)) }
        loadText(next)
    }

    fun retry(chapterId: Long) {
        val chapter = _state.value.chapters.find { it.id == chapterId } ?: return
        setContent(chapterId, ChapterContent.Loading)
        loadText(chapter, forceRefresh = true)
    }

    fun seekTo(percent: Int) {
        val chapterId = _state.value.currentChapterId
        val content = _state.value.loaded.find { it.chapter.id == chapterId }?.content as? ChapterContent.Loaded
            ?: return
        jumpTo(content.positionAt(content.blockAtPercent(percent), fraction = 0f))
    }

    /** Goes to [position] in the current chapter. */
    fun jumpTo(position: NovelPosition) {
        _state.update { it.copy(session = it.session + 1) }
        paceMeter.reset()
        onPositionChanged(_state.value.currentChapterId, position)
    }

    private fun learnPace(chapterId: Long, position: NovelPosition) {
        val content = _state.value.loaded.find { it.chapter.id == chapterId }?.content as? ChapterContent.Loaded
        val letters = (content ?: return).length * position.percent / 100
        paceMeter.onRead(chapterId, letters, Clock.System.now(), preferences.pace.get())?.let(preferences.pace::set)
    }

    fun onPositionChanged(chapterId: Long, position: NovelPosition) {
        if (chapterId != _state.value.currentChapterId) {
            saveHistory()
            restartReadTimer()
        }
        learnPace(chapterId, position)
        setCurrentChapter(chapterId, position)
        val chapter = _state.value.currentChapter ?: return
        if (position.percent >= DOWNLOAD_AHEAD_PERCENT) downloadNextChapters(chapter)
        if (isIncognito) return

        if (pendingProgress?.first != chapterId) flushProgress()
        pendingProgress = chapterId to position.pack()
        pendingProgressSave?.cancel()
        pendingProgressSave = viewModelScope.launch {
            delay(PROGRESS_SAVE_DELAY)
            flushProgress()
        }
    }

    private fun setCurrentChapter(chapterId: Long, position: NovelPosition) {
        savedState[CHAPTER_KEY] = chapterId
        savedState[POSITION_KEY] = position.pack()
        _state.update { it.copy(currentChapterId = chapterId, position = position) }
    }

    /** The end of a chapter has been on screen. */
    fun onChapterFinished(chapterId: Long) {
        val chapter = _state.value.chapters.find { it.id == chapterId } ?: return
        if (isIncognito || chapter.read) return

        if (pendingProgress?.first == chapterId) pendingProgress = null
        val endPosition = NovelPosition(percent = 100, blockIndex = 0, fraction = 0f).pack()
        val finished = chapter.copy(read = true, lastPageRead = endPosition)
        replaceChapters(listOf(finished))
        readingSessionStore.recordSession(
            mangaId = chapter.mangaId,
            chapterId = chapterId,
            durationMillis = 0L,
            chapterCompleted = true,
        )
        appScope.launch(Dispatchers.Main.immediate) {
            progressWrites.withLock {
                updateChapter.await(
                    ChapterUpdate(chapterId) {
                        read = true
                        lastPageRead = finished.lastPageRead
                    },
                )
                markDuplicatesRead(finished)
                deleteReadChapter(finished)
            }
            if (trackPreferences.autoUpdateTrack.get()) {
                trackChapter.await(context, chapter.mangaId, chapter.chapterNumber)
            }
        }
    }

    private suspend fun markDuplicatesRead(chapter: Chapter) {
        val isEnabled = LibraryPreferences.MARK_DUPLICATE_CHAPTER_READ_EXISTING in
            libraryPreferences.markDuplicateReadChapterAsRead.get()
        if (!isEnabled || !chapter.isRecognizedNumber) return

        val duplicates = getChaptersByMangaId.await(chapter.mangaId, applyScanlatorFilter = false)
            .filter { !it.read && it.chapterNumber == chapter.chapterNumber }
        updateChapter.awaitAll(duplicates.map { ChapterUpdate(it.id) { read = true } })
    }

    private suspend fun deleteReadChapter(finished: Chapter) {
        val slots = downloadPreferences.removeAfterReadSlots.get()
        val state = _state.value
        val manga = state.manga ?: return
        if (slots == -1) return
        val toDelete = state.chapters.getOrNull(state.indexOf(finished.id) - slots) ?: return
        if (toDelete.read) downloadManager.enqueueChaptersToDelete(listOf(toDelete), manga)
    }

    private var lastDownloadedAhead = -1L

    private fun downloadNextChapters(current: Chapter) {
        val amount = downloadPreferences.autoDownloadWhileReading.get()
        if (amount == 0 || lastDownloadedAhead == current.id) return
        lastDownloadedAhead = current.id
        val state = _state.value
        val manga = state.manga ?: return
        val next = state.chapters.drop(state.indexOf(current.id) + 1).filterNot { it.read }.take(amount)
        // As with comics, only someone who reads downloaded chapters wants more of them
        if (current.id !in downloadManager.getDownloadedChapterIds(listOf(current), manga)) return
        viewModelScope.launch { downloadManager.downloadChapters(manga, next) }
    }

    private fun flushProgress() {
        val (chapterId, position) = pendingProgress ?: return
        pendingProgress = null
        val chapter = _state.value.chapters.find { it.id == chapterId } ?: return
        replaceChapters(listOf(chapter.copy(lastPageRead = position)))
        appScope.launch(Dispatchers.Main.immediate) {
            progressWrites.withLock {
                updateChapter.await(ChapterUpdate(chapterId) { lastPageRead = position })
            }
        }
    }

    private fun replaceChapters(updated: List<Chapter>) {
        val byId = updated.associateBy { it.id }
        _state.update { state -> state.copy(chapters = state.chapters.map { byId[it.id] ?: it }) }
    }

    fun restartReadTimer() {
        paceMeter.reset()
        readStart = Clock.System.now()
    }

    /** Saves the place and the time read, on the app scope since the reader may be closing. */
    fun saveHistory() {
        flushProgress()
        val chapter = _state.value.currentChapter ?: return
        val end = Clock.System.now()
        val duration = readStart?.let { (end - it).inWholeMilliseconds } ?: 0L
        readStart = null
        if (isIncognito) return

        if (duration >= 1.seconds.inWholeMilliseconds) {
            readingSessionStore.recordSession(
                mangaId = chapter.mangaId,
                chapterId = chapter.id,
                durationMillis = duration,
                chapterCompleted = false,
                timestampMillis = end.toEpochMilliseconds(),
            )
        }
        appScope.launch { upsertHistory.await(HistoryUpdate(chapter.id, end, duration)) }
    }

    fun onReaderClosed() {
        appScope.launch {
            // Progress writes started before leaving may still enqueue the chapter just finished
            progressWrites.withLock {}
            downloadManager.deletePendingChapters()
        }
    }

    fun isDownloaded(chapter: Chapter): Boolean {
        val manga = _state.value.manga ?: return false
        return downloadManager.isChapterDownloaded(
            chapter.name,
            chapter.scanlator,
            chapter.url,
            manga.title,
            manga.source,
        )
    }

    fun toggleBookmark() {
        val chapter = _state.value.currentChapter ?: return
        val isBookmarked = !chapter.bookmark
        replaceChapters(listOf(chapter.copy(bookmark = isBookmarked)))
        viewModelScope.launch {
            updateChapter.await(ChapterUpdate(chapter.id) { bookmark = isBookmarked })
        }
    }

    fun chapterUrl(chapter: Chapter? = _state.value.currentChapter): String? {
        val httpSource = source as? HttpSource ?: return null
        return chapter?.let { httpSource.getChapterUrl(it.toSChapter()) }
    }

    /** Writes the card where other apps can open it, or among the phone's pictures. */
    suspend fun saveQuoteImage(card: Bitmap, isShared: Boolean): Uri? = withContext(Dispatchers.IO) {
        val title = _state.value.manga?.title ?: return@withContext null
        try {
            imageSaver.save(
                Image.Cover(
                    bitmap = card,
                    name = DiskUtil.buildValidFilename("$title - ${Clock.System.now().toEpochMilliseconds()}"),
                    location = if (isShared) Location.Cache else Location.Pictures.create(),
                ),
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e)
            null
        }
    }

    suspend fun saveQuoteMoment(card: Bitmap, quote: Quote): Boolean {
        val manga = _state.value.manga ?: return false
        val now = Clock.System.now().toEpochMilliseconds()
        val momentId = "q_${manga.id}_${quote.chapter.id}_$now"
        val png = withContext(Dispatchers.Default) {
            ByteArrayOutputStream().also { card.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        }
        val fileName = KuroMomentImageSaver.savePageStream(context, momentId) { ByteArrayInputStream(png) }
            ?: return false
        val _ = momentsStore.add(
            KuroMoment(
                id = momentId,
                mangaId = manga.id,
                mangaTitle = manga.title,
                chapterId = quote.chapter.id,
                chapterName = quote.chapter.name,
                pageIndex = quote.position.pack(),
                pageNumber = 0,
                imageFileName = fileName,
                note = quote.text,
                tag = KuroMomentTag.QUOTE,
                createdAt = now,
            ),
        )
        return true
    }

    /** [content] stays [ChapterContent.Loading] until the text is there. */
    @Immutable
    data class LoadedChapter(val chapter: Chapter, val content: ChapterContent = ChapterContent.Loading)

    @Immutable
    sealed interface ChapterContent {
        data object Loading : ChapterContent

        /** [error] is null when the source sent an empty chapter. */
        data class Failed(val error: Throwable?) : ChapterContent

        /** [images] holds what Coil loads for each image number. */
        data class Loaded(val blocks: List<NovelBlock>, val images: Map<Int, Any>) : ChapterContent {
            private val lengths = blocks.map { if (it is NovelBlock.Text) it.text.length else NON_TEXT_LENGTH }
            private val lengthsBefore = lengths.runningFold(0, Int::plus)

            val length: Int = lengthsBefore.last()

            val isRtl: Boolean = blocks.asSequence()
                .filterIsInstance<NovelBlock.Text>()
                .take(DIRECTION_SAMPLE)
                .sumOf { it.text.text.rightToLeftBalance() } > 0

            fun positionAt(blockIndex: Int, fraction: Float): NovelPosition {
                return NovelPosition(percentAt(blockIndex, fraction), blockIndex, fraction)
            }

            fun percentAt(blockIndex: Int, fraction: Float): Int {
                val index = blockIndex.coerceIn(blocks.indices)
                val lengthBefore = lengthsBefore[index] + lengths[index] * fraction.coerceIn(0f, 1f)
                return (lengthBefore * 100 / length).toInt().coerceIn(0, 100)
            }

            fun blockAtPercent(percent: Int): Int {
                val target = length * percent / 100
                return lengthsBefore.indexOfLast { it <= target }.coerceIn(blocks.indices)
            }
        }
    }

    /** [before] and [after] are what the page says around [text]. */
    data class Quote(
        val text: String,
        val before: String,
        val after: String,
        val chapter: Chapter,
        val position: NovelPosition,
    )

    @Immutable
    data class State(
        val manga: Manga? = null,
        val chapters: List<Chapter> = emptyList(),
        /** The chapters on the page, one after the other. */
        val loaded: List<LoadedChapter> = emptyList(),
        /** Changes when the reader jumps to [position], instead of moving there by reading. */
        val session: Int = 0,
        val currentChapterId: Long = -1L,
        val position: NovelPosition = NovelPosition.unpack(0),
        val isMissing: Boolean = false,
    ) {
        val currentChapter: Chapter? = chapters.find { it.id == currentChapterId }

        fun indexOf(chapterId: Long): Int = chapters.indexOfFirst { it.id == chapterId }

        fun adjacentChapter(offset: Int): Chapter? {
            val index = indexOf(currentChapterId)
            return if (index < 0) null else chapters.getOrNull(index + offset)
        }

        fun nextOf(chapterId: Long): Chapter? = chapters.getOrNull(indexOf(chapterId) + 1)
    }

    companion object {
        const val MANGA_KEY = "manga"
        const val CHAPTER_KEY = "chapter"
        const val POSITION_KEY = "page_index"

        private const val MAX_LOADED_CHAPTERS = 5
        private const val DOWNLOAD_AHEAD_PERCENT = 25
        private const val NON_TEXT_LENGTH = 100
        private const val DIRECTION_SAMPLE = 20
        private val PROGRESS_SAVE_DELAY = 2.seconds
    }
}

/** Above 0 when a text has more right to left letters than others. */
internal fun String.rightToLeftBalance(): Int = sumOf { char ->
    when (Character.getDirectionality(char)) {
        Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> 1
        Character.DIRECTIONALITY_LEFT_TO_RIGHT -> -1
        else -> 0
    }
}
