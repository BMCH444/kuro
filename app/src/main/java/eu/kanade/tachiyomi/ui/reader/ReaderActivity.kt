package eu.kanade.tachiyomi.ui.reader

import android.app.assist.AssistContent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.zacsweers.metro.Inject
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.kuro.KuroChapterEtaTracker
import eu.kanade.domain.kuro.KuroFeaturePreferences
import eu.kanade.domain.kuro.KuroMoment
import eu.kanade.domain.kuro.KuroMomentTag
import eu.kanade.domain.kuro.KuroMomentsStore
import eu.kanade.domain.kuro.KuroPageBookmark
import eu.kanade.domain.kuro.KuroPageBookmarkStore
import eu.kanade.domain.kuro.KuroReaderPreset
import eu.kanade.domain.kuro.KuroReaderPresetStore
import eu.kanade.domain.kuro.KuroTranslationCache
import eu.kanade.domain.kuro.KuroTranslationPreferences
import eu.kanade.domain.kuro.KuroTranslationUsageStore
import eu.kanade.domain.kuro.KuroUpNextQueueStore
import eu.kanade.presentation.kuro.KuroFloatingTranslateFab
import eu.kanade.presentation.kuro.KuroGestureHudState
import eu.kanade.presentation.kuro.KuroGestureHudType
import eu.kanade.presentation.kuro.KuroMomentEditDialog
import eu.kanade.presentation.kuro.KuroPageBookmarksSheet
import eu.kanade.presentation.kuro.KuroReaderGestureHud
import eu.kanade.presentation.kuro.KuroReaderPresetsSheet
import eu.kanade.presentation.kuro.KuroReaderProgressHairline
import eu.kanade.presentation.kuro.KuroReaderUpNextBanner
import eu.kanade.presentation.kuro.KuroRegionSelectionOverlay
import eu.kanade.presentation.kuro.KuroTranslationConfigSheet
import eu.kanade.presentation.kuro.KuroTranslationQuickSheet
import eu.kanade.presentation.kuro.KuroTranslationResultPopup
import eu.kanade.presentation.reader.DisplayRefreshHost
import eu.kanade.presentation.reader.OrientationSelectDialog
import eu.kanade.presentation.reader.ReaderContentOverlay
import eu.kanade.presentation.reader.ReaderNavigationOverlay
import eu.kanade.presentation.reader.ReaderNavigationOverlayState
import eu.kanade.presentation.reader.ReaderPageActionsDialog
import eu.kanade.presentation.reader.ReaderPageIndicator
import eu.kanade.presentation.reader.ReadingModeSelectDialog
import eu.kanade.presentation.reader.appbars.ReaderAppBars
import eu.kanade.presentation.reader.components.ChapterNavigatorType
import eu.kanade.presentation.reader.settings.READER_COLOR_FILTER_PAGE
import eu.kanade.presentation.reader.settings.ReaderSettingsDialog
import eu.kanade.presentation.util.LEGACY_STORAGE_PERMISSION
import eu.kanade.presentation.util.hasLegacyStoragePermission
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.security.KuroSecretShelfManager
import eu.kanade.tachiyomi.data.kuro.KuroMomentImageSaver
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.translation.KuroMangaTranslator
import eu.kanade.tachiyomi.data.translation.KuroScreenRegionCapturer
import eu.kanade.tachiyomi.data.translation.KuroTranslationManager
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel.SetAsCoverResult.AddToLibraryFirst
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel.SetAsCoverResult.Error
import eu.kanade.tachiyomi.ui.reader.ReaderViewModel.SetAsCoverResult.Success
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.LocalPageColorFilter
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerEasing
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation.Action
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation.NavigationRegion
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.readerBackgroundColor
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.view.setComposeContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetNextChapters
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

class ReaderActivity : BaseActivity() {

    private val graph: AppGraph by lazy { metroGraph() }

    companion object {
        fun newIntent(
            context: Context,
            mangaId: Long?,
            chapterId: Long?,
            pageIndex: Int? = null,
        ): Intent {
            return Intent(context, ReaderActivity::class.java).apply {
                putExtra("manga", mangaId)
                putExtra("chapter", chapterId)
                if (pageIndex != null && pageIndex >= 0) {
                    putExtra("page_index", pageIndex)
                }
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }

    @Inject private lateinit var readerPreferences: ReaderPreferences

    @Inject private lateinit var preferences: BasePreferences

    @Inject private lateinit var kuroPageBookmarkStore: KuroPageBookmarkStore

    @Inject private lateinit var kuroTranslationPreferences: KuroTranslationPreferences

    @Inject private lateinit var kuroTranslationUsageStore: KuroTranslationUsageStore

    @Inject private lateinit var kuroTranslationCache: KuroTranslationCache

    @Inject private lateinit var kuroMangaTranslator: KuroMangaTranslator

    @Inject private lateinit var kuroTranslationManager: KuroTranslationManager

    @Inject private lateinit var kuroReaderPresetStore: KuroReaderPresetStore

    @Inject private lateinit var kuroUpNextQueueStore: KuroUpNextQueueStore

    @Inject private lateinit var kuroFeaturePreferences: KuroFeaturePreferences

    @Inject private lateinit var kuroMomentsStore: KuroMomentsStore

    @Inject private lateinit var getManga: GetManga

    @Inject private lateinit var getLibraryManga: GetLibraryManga

    @Inject private lateinit var getNextChapters: GetNextChapters

    @Inject private lateinit var kuroSecretShelfManager: KuroSecretShelfManager

    val viewModel by viewModels<ReaderViewModel> { graph.viewModelFactory }
    val settingsViewModel by viewModels<ReaderSettingsViewModel> {
        viewModelFactory { initializer { ReaderSettingsViewModel(viewModel, readerPreferences, preferences) } }
    }
    private var assistUrl: String? = null

    private var menuToggleToast: Toast? = null
    private var readingModeToast: Toast? = null
    private var blankSkipToast: Toast? = null
    private var bookmarkToast: Toast? = null
    private var lastSelectedChapterId: Long? = null
    private var lastSelectedPageIndex: Int = -1
    private var blankPageCheckJob: Job? = null
    private val displayRefreshHost by lazy { DisplayRefreshHost(readerPreferences) }
    private val navigationOverlayState = ReaderNavigationOverlayState()

    private val windowInsetsController by lazy { WindowInsetsControllerCompat(window, window.decorView) }

    private var isLoadingViewer by mutableStateOf(false)

    /**
     * Viewer used to display the pages (pager, webtoon, ...).
     */
    private val viewerFlow = MutableStateFlow<Viewer?>(null)
    private val viewer: Viewer? inline get() = viewerFlow.value

    var isScrollingThroughPages = false
        private set

    /** Whether the reader is scrolling or turning pages on its own, until a touch, a key or the menu stops it. */
    private var isAutoScrolling by mutableStateOf(false)

    /** Whether the key being released was held, and so has scrolled already. */
    private var isKeyHeld = false

    /**
     * Called when the activity is created. Initializes the presenter and configuration.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        graph.inject(this)
        registerSecureActivity(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                R.anim.shared_axis_x_push_enter,
                R.anim.shared_axis_x_push_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_push_enter, R.anim.shared_axis_x_push_exit)
        }

        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        super.onCreate(savedInstanceState)

        setComposeContent {
            val state by viewModel.state.collectAsState()
            val general by settingsViewModel.general.collectAsState()
            val showPageNumber by readerPreferences.showPageNumber.collectAsState()
            val flashOnPageChange by readerPreferences.flashOnPageChange.collectAsState()
            val colorOverlayEnabled by readerPreferences.colorFilter.collectAsState()
            val colorOverlay by readerPreferences.colorFilterValue.collectAsState()
            val colorOverlayMode by readerPreferences.colorFilterMode.collectAsState()
            val brightness by settingsViewModel.brightness.collectAsState()
            val kuroScreenWarmth by readerPreferences.kuroScreenWarmth.collectAsState()
            val kuroScreenWarmthLevel by readerPreferences.kuroScreenWarmthLevel.collectAsState()
            val kuroEdgeSwipeGestures by readerPreferences.kuroEdgeSwipeGestures.collectAsState()
            val kuroPageBookmarks by readerPreferences.kuroPageBookmarks.collectAsState()
            val allPageBookmarks by kuroPageBookmarkStore.bookmarks.collectAsState()
            var showPageBookmarksSheet by remember { mutableStateOf(false) }

            val kuroScanEnhance by readerPreferences.kuroScanEnhance.collectAsState()
            val kuroAmoledInkInvert by readerPreferences.kuroAmoledInkInvert.collectAsState()
            val kuroChapterEta by readerPreferences.kuroChapterEta.collectAsState()
            val kuroNeonProgressBar by readerPreferences.kuroNeonProgressBar.collectAsState()
            val customPresets by kuroReaderPresetStore.customPresets.collectAsState()
            val upNextIds by kuroUpNextQueueStore.queueIds.collectAsState()
            val kuroMomentsEnabled by kuroFeaturePreferences.momentsEnabled.collectAsState()
            var showPresetsSheet by remember { mutableStateOf(false) }
            var pendingMomentPage by remember { mutableStateOf<ReaderPage?>(null) }

            val kuroTranslationEnabled by kuroTranslationPreferences.translationEnabled.collectAsState()
            val kuroShowFloatingBtn by kuroTranslationPreferences.showFloatingButton.collectAsState()
            val kuroShowVocab by kuroTranslationPreferences.showVocabBreakdown.collectAsState()
            val kuroProvider by kuroTranslationPreferences.provider.collectAsState()
            val kuroApiKey by kuroTranslationPreferences.apiKey.collectAsState()
            val kuroBaseUrl by kuroTranslationPreferences.customBaseUrl.collectAsState()
            val kuroCustomModel by kuroTranslationPreferences.customModel.collectAsState()
            val kuroSourceLang by kuroTranslationPreferences.sourceLanguage.collectAsState()
            val kuroTargetLang by kuroTranslationPreferences.targetLanguage.collectAsState()
            val kuroCostSaving by kuroTranslationPreferences.costSavingMode.collectAsState()
            val kuroUsage by kuroTranslationUsageStore.usage.collectAsState()
            val isTranslatingSnippet by kuroTranslationManager.isTranslating.collectAsState()
            val activeTranslationResult by kuroTranslationManager.activeResult.collectAsState()
            val translationError by kuroTranslationManager.lastError.collectAsState()
            val translationHistory by kuroTranslationManager.history.collectAsState()

            var isSelectingTranslationRegion by remember { mutableStateOf(false) }
            var showTranslationQuickSheet by remember { mutableStateOf(false) }
            var showTranslationConfigSheet by remember { mutableStateOf(false) }

            val startSnipSelection = {
                if (kuroProvider.requiresApiKey && kuroApiKey.isBlank()) {
                    showTranslationConfigSheet = true
                } else {
                    kuroTranslationManager.dismissResult()
                    hideMenu()
                    isSelectingTranslationRegion = true
                }
            }
            var gestureHudState by remember { mutableStateOf<KuroGestureHudState?>(null) }
            val gestureScope = rememberCoroutineScope()
            var hudHideJob by remember { mutableStateOf<Job?>(null) }
            val currentMangaId = state.manga?.id
            val currentChapterId = state.currentChapter?.chapter?.id
            val currentChapterName = state.currentChapter?.chapter?.name.orEmpty()
            val currentPageIndex = (state.currentPage - 1).coerceAtLeast(0)

            val etaTracker = remember { KuroChapterEtaTracker() }
            var remainingEtaSec by remember { mutableStateOf<Int?>(null) }
            LaunchedEffect(currentChapterId, state.currentPage, state.totalPages, kuroChapterEta) {
                if (currentChapterId != null && kuroChapterEta && state.currentPage > 0) {
                    etaTracker.onPageChanged(
                        chapterId = currentChapterId,
                        currentPage = state.currentPage,
                        nowMillis = System.currentTimeMillis(),
                    )
                    remainingEtaSec = etaTracker.estimateRemainingSeconds(
                        currentPage = state.currentPage,
                        totalPages = state.totalPages,
                    )
                } else {
                    remainingEtaSec = null
                }
            }
            val etaText = remainingEtaSec?.let { secs ->
                if (secs < 60) {
                    stringResource(MR.strings.kuro_reader_eta_less_than_min)
                } else {
                    val mins = ((secs + 30) / 60).coerceAtLeast(1)
                    stringResource(MR.strings.kuro_reader_eta_minutes, mins)
                }
            }

            val stealthState by kuroSecretShelfManager.filterState.collectAsState(
                initial = kuroSecretShelfManager.currentFilterState(),
            )
            var nextQueuedManga by remember { mutableStateOf<Manga?>(null) }
            LaunchedEffect(currentMangaId, upNextIds, stealthState) {
                nextQueuedManga = withContext(Dispatchers.IO) {
                    val hiddenIds = if (!stealthState.isActive) {
                        emptySet()
                    } else {
                        val fromCats = runCatching { getLibraryManga.await() }
                            .getOrDefault(emptyList())
                            .filter { item -> item.categories.any { it in stealthState.secretCategoryIds } }
                            .mapTo(HashSet()) { it.id }
                        stealthState.secretMangaIds + fromCats
                    }
                    val nextId = upNextIds.firstOrNull { it != currentMangaId && it !in hiddenIds }
                    if (nextId != null) {
                        runCatching { getManga.await(nextId) }.getOrNull()
                    } else {
                        null
                    }
                }
            }
            var dismissedUpNextBanner by remember(currentChapterId) { mutableStateOf(false) }
            val translationHistoryStats = remember(translationHistory) {
                kuroTranslationCache.stats()
            }
            val mangaBookmarks = remember(allPageBookmarks, currentMangaId) {
                if (currentMangaId == null) {
                    emptyList()
                } else {
                    allPageBookmarks
                        .filter { it.mangaId == currentMangaId }
                        .sortedWith(
                            compareByDescending<KuroPageBookmark> { it.createdAt }
                                .thenBy { it.pageIndex },
                        )
                }
            }
            val currentPageBookmarked = remember(
                mangaBookmarks,
                currentChapterId,
                currentPageIndex,
                state.currentPage,
            ) {
                currentChapterId != null &&
                    state.currentPage > 0 &&
                    mangaBookmarks.any { it.chapterId == currentChapterId && it.pageIndex == currentPageIndex }
            }
            var pageToSave by remember { mutableStateOf<ReaderPage?>(null) }
            val requestStoragePermission =
                rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    val page = pageToSave ?: return@rememberLauncherForActivityResult
                    pageToSave = null
                    if (granted) {
                        viewModel.saveImage(page)
                    } else {
                        toast(MR.strings.missing_storage_permission)
                    }
                }
            val navigation = settingsViewModel.navigation.collectAsState().value

            val backgroundColor = remember(general.theme) { Color(baseContext.readerBackgroundColor(general.theme)) }
            val colorOverlayBlendMode = remember(colorOverlayMode) {
                ReaderPreferences.ColorFilterMode.getOrNull(colorOverlayMode)?.second
            }

            LaunchedEffect(brightness) { setWindowBrightness(brightness) }

            val forceNavigationOverlay = remember { settingsViewModel.takeNavigationOverlayForNewUser() }
            LaunchedEffect(navigation) {
                if (navigation == null) return@LaunchedEffect
                val showOnStart = forceNavigationOverlay || settingsViewModel.general.value.navigationOverlayOnStart
                navigationOverlayState.setNavigation(navigation, showOnStart)
            }

            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }

            val keyViewer by viewerFlow.collectAsState()
            // Ends an ease in progress with its viewer, which is gone once replaced
            val keyScope = key(keyViewer) { rememberCoroutineScope() }
            val keyEasing = remember(keyViewer) { keyViewer?.let(::ViewerEasing) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundColor)
                    .onPreviewKeyEvent { onKeyEvent(it, keyEasing, keyScope) }
                    .focusRequester(focusRequester)
                    .focusable()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            navigationOverlayState.hide()
                            if (!isAutoScrolling) return@awaitEachGesture
                            isAutoScrolling = false
                            // A touch that stops auto scrolling does only that, not also turn a page or open the menu
                            down.consume()
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(kuroEdgeSwipeGestures, state.menuVisible, isAutoScrolling) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val widthPx = size.width.toFloat()
                            val heightPx = size.height.toFloat().coerceAtLeast(1f)
                            if (!kuroEdgeSwipeGestures || state.menuVisible || isAutoScrolling || widthPx <= 0f) {
                                return@awaitEachGesture
                            }
                            val isLeftEdge = down.position.x <= widthPx * 0.12f
                            val isRightEdge = down.position.x >= widthPx * 0.88f
                            if (!isLeftEdge && !isRightEdge) return@awaitEachGesture

                            val touchSlop = viewConfiguration.touchSlop
                            var isDraggingEdge = false
                            var dragAnchorY = down.position.y
                            var startBrightnessFrac = (readerPreferences.customBrightnessValue.get() + 75) / 175f
                            val audioManager = getSystemService<AudioManager>()
                            val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                ?.coerceAtLeast(1) ?: 15
                            val startVolFloat = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0)
                                .toFloat()
                            var lastAppliedVol = startVolFloat.roundToInt()

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed || change.changedToUpIgnoreConsumed()) break

                                if (!isDraggingEdge) {
                                    val dx = change.position.x - down.position.x
                                    val dy = change.position.y - down.position.y
                                    if (abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                                        break
                                    }
                                    if (abs(dy) > touchSlop && abs(dy) > abs(dx) * 1.5f) {
                                        isDraggingEdge = true
                                        dragAnchorY = change.position.y
                                        startBrightnessFrac =
                                            (readerPreferences.customBrightnessValue.get() + 75) / 175f
                                        if (isLeftEdge && !readerPreferences.customBrightness.get()) {
                                            readerPreferences.customBrightness.set(true)
                                        }
                                        hudHideJob?.cancel()
                                    }
                                }

                                if (isDraggingEdge) {
                                    change.consume()
                                    val dragFraction = (dragAnchorY - change.position.y) / (heightPx * 0.65f)
                                    if (isLeftEdge) {
                                        val nextFrac = (startBrightnessFrac + dragFraction).coerceIn(0f, 1f)
                                        val nextVal = (-75 + (nextFrac * 175f).roundToInt()).coerceIn(-75, 100)
                                        readerPreferences.customBrightnessValue.set(nextVal)
                                        gestureHudState = KuroGestureHudState(
                                            type = KuroGestureHudType.BRIGHTNESS,
                                            percent = (nextFrac * 100f).roundToInt(),
                                        )
                                    } else {
                                        val nextVolFloat = (startVolFloat + dragFraction * maxVol)
                                            .coerceIn(0f, maxVol.toFloat())
                                        val targetVol = nextVolFloat.roundToInt().coerceIn(0, maxVol)
                                        if (audioManager != null && targetVol != lastAppliedVol) {
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                            lastAppliedVol = targetVol
                                        }
                                        val pct = ((nextVolFloat / maxVol.toFloat()) * 100f)
                                            .roundToInt()
                                            .coerceIn(0, 100)
                                        gestureHudState = KuroGestureHudState(
                                            type = KuroGestureHudType.VOLUME,
                                            percent = pct,
                                        )
                                    }
                                }
                            }

                            if (isDraggingEdge) {
                                hudHideJob?.cancel()
                                hudHideJob = gestureScope.launch {
                                    delay(700)
                                    gestureHudState = null
                                }
                            }
                        }
                    }
                    .then(if (general.keepScreenOn || isAutoScrolling) Modifier.keepScreenOn() else Modifier),
            ) {
                ReaderViewer()

                if (isAutoScrolling) {
                    AutoScroll()
                }

                if (isLoadingViewer) {
                    LoadingScreen()
                    return@Box
                }

                ReaderContentOverlay(
                    brightness = brightness,
                    color = colorOverlay.takeIf { colorOverlayEnabled },
                    colorBlendMode = colorOverlayBlendMode,
                    warmthLevel = if (kuroScreenWarmth) kuroScreenWarmthLevel else 0,
                )

                KuroReaderGestureHud(
                    state = gestureHudState,
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                if (!state.menuVisible && showPageNumber) {
                    ReaderPageIndicator(
                        currentPage = state.currentPage,
                        totalPages = state.totalPages,
                        etaText = etaText,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding(),
                    )
                }

                val targetNextManga = nextQueuedManga
                val showUpNextJumpBanner = !state.menuVisible &&
                    !dismissedUpNextBanner &&
                    state.viewerChapters?.nextChapter == null &&
                    state.totalPages > 0 &&
                    state.currentPage == state.totalPages &&
                    targetNextManga != null
                if (showUpNextJumpBanner) {
                    val target = checkNotNull(targetNextManga)
                    KuroReaderUpNextBanner(
                        mangaTitle = target.title,
                        onJump = {
                            gestureScope.launch {
                                val chapter = withContext(Dispatchers.IO) {
                                    runCatching {
                                        getNextChapters.await(target.id, onlyUnread = true)
                                            .ifEmpty {
                                                getNextChapters.await(target.id, onlyUnread = false)
                                            }
                                            .firstOrNull()
                                    }.getOrNull()
                                }
                                if (chapter != null) {
                                    currentMangaId?.let { kuroUpNextQueueStore.remove(it) }
                                    startActivity(newIntent(this@ReaderActivity, target.id, chapter.id))
                                    finish()
                                } else {
                                    toast(MR.strings.no_next_chapter)
                                }
                            }
                        },
                        onDismiss = { dismissedUpNextBanner = true },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 48.dp),
                    )
                }

                if (kuroNeonProgressBar && !state.menuVisible && state.totalPages > 1) {
                    KuroReaderProgressHairline(
                        progress = KuroChapterEtaTracker.progressFraction(
                            currentPage = state.currentPage,
                            totalPages = state.totalPages,
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    )
                }

                if (flashOnPageChange) {
                    DisplayRefreshHost(hostState = displayRefreshHost)
                }

                ReaderNavigationOverlay(state = navigationOverlayState)

                AppBars(
                    state = state,
                    showPageBookmarks = kuroPageBookmarks,
                    currentPageBookmarked = currentPageBookmarked,
                    pageBookmarksCount = mangaBookmarks.size,
                    onClickPageBookmarks = { showPageBookmarksSheet = true },
                    showTranslation = kuroTranslationEnabled,
                    isTranslationActive = isSelectingTranslationRegion || activeTranslationResult != null,
                    isTranslating = isTranslatingSnippet,
                    onClickTranslation = startSnipSelection,
                    showPresets = true,
                    hasActiveVisualPreset = kuroScanEnhance || kuroAmoledInkInvert || kuroScreenWarmth,
                    onClickPresets = { showPresetsSheet = true },
                )

                val showFab = kuroTranslationEnabled &&
                    kuroShowFloatingBtn &&
                    !state.menuVisible &&
                    !showUpNextJumpBanner &&
                    !isSelectingTranslationRegion &&
                    !isTranslatingSnippet &&
                    activeTranslationResult == null &&
                    translationError == null &&
                    !showTranslationQuickSheet
                if (showFab) {
                    KuroFloatingTranslateFab(
                        onClickSnip = startSnipSelection,
                        onLongClickSettings = { showTranslationQuickSheet = true },
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }

                if (kuroTranslationEnabled && isSelectingTranslationRegion) {
                    KuroRegionSelectionOverlay(
                        onRegionCaptured = { rect ->
                            isSelectingTranslationRegion = false
                            gestureScope.launch {
                                val bytes = KuroScreenRegionCapturer.captureRegion(
                                    window = window,
                                    rectInWindow = rect,
                                    maxDim = if (kuroCostSaving) 512 else 768,
                                    jpegQuality = if (kuroCostSaving) 78 else 85,
                                )
                                if (bytes != null) {
                                    kuroTranslationManager.translateRegion(bytes)
                                } else {
                                    toast(MR.strings.kuro_ai_capture_failed)
                                }
                            }
                        },
                        onOpenSettings = {
                            isSelectingTranslationRegion = false
                            showTranslationQuickSheet = true
                        },
                        onCancel = { isSelectingTranslationRegion = false },
                    )
                }

                if (kuroTranslationEnabled && !isSelectingTranslationRegion) {
                    KuroTranslationResultPopup(
                        isTranslating = isTranslatingSnippet,
                        result = activeTranslationResult,
                        error = translationError,
                        canRetranslate = kuroTranslationManager.canRetranslateLast(),
                        onCopyText = { text ->
                            getSystemService<ClipboardManager>()?.setPrimaryClip(
                                ClipData.newPlainText("translation", text),
                            )
                            toast(MR.strings.kuro_ai_copied_text)
                        },
                        onSnipAgain = startSnipSelection,
                        onRetranslate = kuroTranslationManager::retranslateLast,
                        onOpenConfig = {
                            kuroTranslationManager.dismissResult()
                            showTranslationConfigSheet = true
                        },
                        onDismiss = kuroTranslationManager::dismissResult,
                    )
                }
            }

            if (showPageBookmarksSheet && currentMangaId != null) {
                KuroPageBookmarksSheet(
                    currentChapterId = currentChapterId,
                    currentPageNumber = state.currentPage,
                    currentPageBookmarked = currentPageBookmarked,
                    bookmarks = mangaBookmarks,
                    onToggleCurrentPage = {
                        if (currentChapterId != null && state.currentPage > 0) {
                            togglePageBookmark(
                                mangaId = currentMangaId,
                                chapterId = currentChapterId,
                                chapterName = currentChapterName,
                                pageIndex = currentPageIndex,
                            )
                        }
                    },
                    onJumpToBookmark = { bookmark ->
                        showPageBookmarksSheet = false
                        if (bookmark.chapterId == currentChapterId) {
                            moveToPageIndex(bookmark.pageIndex)
                        } else {
                            startActivity(
                                newIntent(
                                    context = this@ReaderActivity,
                                    mangaId = bookmark.mangaId,
                                    chapterId = bookmark.chapterId,
                                    pageIndex = bookmark.pageIndex,
                                ),
                            )
                            finish()
                        }
                    },
                    onRemoveBookmark = { bookmark ->
                        kuroPageBookmarkStore.removeBookmark(
                            mangaId = bookmark.mangaId,
                            chapterId = bookmark.chapterId,
                            pageIndex = bookmark.pageIndex,
                        )
                    },
                    onDismissRequest = { showPageBookmarksSheet = false },
                )
            }

            if (showPresetsSheet) {
                KuroReaderPresetsSheet(
                    builtInPresets = kuroReaderPresetStore.builtInPresets,
                    customPresets = customPresets,
                    scanEnhance = kuroScanEnhance,
                    amoledInkInvert = kuroAmoledInkInvert,
                    onToggleScanEnhance = { readerPreferences.kuroScanEnhance.set(it) },
                    onToggleAmoledInk = {
                        readerPreferences.kuroAmoledInkInvert.set(it)
                        if (it && readerPreferences.invertedColors.get()) {
                            readerPreferences.invertedColors.set(false)
                        }
                    },
                    onResetVisualFilters = {
                        readerPreferences.kuroScanEnhance.set(false)
                        readerPreferences.kuroAmoledInkInvert.set(false)
                        readerPreferences.kuroScreenWarmth.set(false)
                        readerPreferences.grayscale.set(false)
                        readerPreferences.invertedColors.set(false)
                    },
                    onApplyPreset = { preset, displayTitle ->
                        preset.readingModeValue?.let { modeVal ->
                            settingsViewModel.setReadingMode(ReadingMode.fromPreference(modeVal))
                        }
                        readerPreferences.cropBorders.set(preset.cropBorders)
                        readerPreferences.cropBordersWebtoon.set(preset.cropBorders)
                        readerPreferences.kuroScanEnhance.set(preset.scanEnhance)
                        readerPreferences.kuroAmoledInkInvert.set(preset.amoledInkInvert)
                        if (preset.amoledInkInvert && readerPreferences.invertedColors.get()) {
                            readerPreferences.invertedColors.set(false)
                        }
                        readerPreferences.kuroScreenWarmth.set(preset.screenWarmth)
                        readerPreferences.kuroScreenWarmthLevel.set(preset.screenWarmthLevel)
                        readerPreferences.grayscale.set(preset.grayscale)
                        showPresetsSheet = false
                        menuToggleToast?.cancel()
                        menuToggleToast = toast(stringResource(MR.strings.kuro_reader_preset_applied, displayTitle))
                    },
                    onSaveCustomPreset = { presetName ->
                        val saved = kuroReaderPresetStore.saveCustomPreset(
                            name = presetName,
                            readingModeValue = viewModel.getMangaReadingMode(resolveDefault = false),
                            cropBorders = readerPreferences.cropBorders.get(),
                            scanEnhance = kuroScanEnhance,
                            amoledInkInvert = kuroAmoledInkInvert,
                            screenWarmth = kuroScreenWarmth,
                            screenWarmthLevel = kuroScreenWarmthLevel,
                            grayscale = general.grayscale,
                        )
                        if (saved != null) {
                            toast(stringResource(MR.strings.kuro_reader_preset_saved, saved.name))
                        }
                    },
                    onDeleteCustomPreset = kuroReaderPresetStore::deleteCustomPreset,
                    onDismissRequest = { showPresetsSheet = false },
                )
            }

            if (showTranslationQuickSheet) {
                KuroTranslationQuickSheet(
                    provider = kuroProvider,
                    apiKey = kuroApiKey,
                    sourceLanguage = kuroSourceLang,
                    targetLanguage = kuroTargetLang,
                    showFloatingButton = kuroShowFloatingBtn,
                    showVocabBreakdown = kuroShowVocab,
                    costSavingMode = kuroCostSaving,
                    usage = kuroUsage,
                    history = translationHistory,
                    historyStats = translationHistoryStats,
                    onStartSnip = startSnipSelection,
                    onChangeSourceLanguage = { kuroTranslationPreferences.sourceLanguage.set(it) },
                    onChangeTargetLanguage = { kuroTranslationPreferences.targetLanguage.set(it) },
                    onToggleFloatingButton = { kuroTranslationPreferences.showFloatingButton.set(it) },
                    onToggleVocabBreakdown = { kuroTranslationPreferences.showVocabBreakdown.set(it) },
                    onToggleCostSaving = { kuroTranslationPreferences.costSavingMode.set(it) },
                    onCopyText = { text ->
                        getSystemService<ClipboardManager>()?.setPrimaryClip(
                            ClipData.newPlainText("translation", text),
                        )
                        toast(MR.strings.kuro_ai_copied_text)
                    },
                    onOpenConfig = { showTranslationConfigSheet = true },
                    onClearHistory = {
                        kuroTranslationManager.clearHistory()
                        toast(MR.strings.kuro_ai_cache_cleared)
                    },
                    onDismissRequest = { showTranslationQuickSheet = false },
                )
            }

            if (showTranslationConfigSheet) {
                KuroTranslationConfigSheet(
                    initialProvider = kuroProvider,
                    initialApiKey = kuroApiKey,
                    initialBaseUrl = kuroBaseUrl,
                    initialModel = kuroCustomModel,
                    costSavingMode = kuroCostSaving,
                    onTestConnection = { prov, key, base ->
                        kuroMangaTranslator.testConnection(prov, key, base)
                    },
                    onSave = { prov, key, base, model ->
                        kuroTranslationPreferences.provider.set(prov)
                        kuroTranslationPreferences.apiKey.set(key)
                        kuroTranslationPreferences.customBaseUrl.set(base)
                        kuroTranslationPreferences.customModel.set(model)
                    },
                    onDismissRequest = { showTranslationConfigSheet = false },
                )
            }

            if (state.isLoadingAdjacentChapter) {
                AlertDialog(
                    onDismissRequest = {},
                    confirmButton = {},
                    text = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator()
                            Text(stringResource(MR.strings.loading))
                        }
                    },
                )
            }

            val onDismissRequest = viewModel::closeDialog
            when (val dialog = state.dialog) {
                is ReaderViewModel.Dialog.Settings -> {
                    ReaderSettingsDialog(
                        initialPage = dialog.initialPage,
                        onDismissRequest = onDismissRequest,
                        onShowMenus = { setMenuVisibility(true) },
                        onHideMenus = { setMenuVisibility(false) },
                        viewModel = settingsViewModel,
                    )
                }
                is ReaderViewModel.Dialog.ReadingModeSelect -> {
                    ReadingModeSelectDialog(
                        onDismissRequest = onDismissRequest,
                        viewModel = settingsViewModel,
                        onChange = { stringRes ->
                            menuToggleToast?.cancel()
                            if (!readerPreferences.showReadingMode.get()) {
                                menuToggleToast = toast(stringRes)
                            }
                        },
                    )
                }
                is ReaderViewModel.Dialog.OrientationModeSelect -> {
                    OrientationSelectDialog(
                        onDismissRequest = onDismissRequest,
                        viewModel = settingsViewModel,
                        onChange = { stringRes ->
                            menuToggleToast?.cancel()
                            menuToggleToast = toast(stringRes)
                        },
                    )
                }
                is ReaderViewModel.Dialog.PageActions -> {
                    val dialogChapterId = dialog.page.chapter.chapter.id
                    val dialogChapterName = dialog.page.chapter.chapter.name
                    val dialogPageBookmarked = currentMangaId != null &&
                        mangaBookmarks.any {
                            it.chapterId == dialogChapterId && it.pageIndex == dialog.page.index
                        }
                    ReaderPageActionsDialog(
                        onDismissRequest = onDismissRequest,
                        onSetAsCover = viewModel::setAsCover,
                        onShare = viewModel::shareImage,
                        onSave = {
                            if (hasLegacyStoragePermission()) {
                                viewModel.saveImage(dialog.page)
                            } else {
                                pageToSave = dialog.page
                                requestStoragePermission.launch(LEGACY_STORAGE_PERMISSION)
                            }
                        },
                        pageNumber = dialog.page.number,
                        isPageBookmarked = dialogPageBookmarked,
                        onTogglePageBookmark = if (kuroPageBookmarks && currentMangaId != null) {
                            {
                                togglePageBookmark(
                                    mangaId = currentMangaId,
                                    chapterId = dialogChapterId,
                                    chapterName = dialogChapterName,
                                    pageIndex = dialog.page.index,
                                )
                            }
                        } else {
                            null
                        },
                        onSaveMoment = if (kuroMomentsEnabled && dialog.page.stream != null) {
                            { pendingMomentPage = dialog.page }
                        } else {
                            null
                        },
                        onTranslateSelection = if (kuroTranslationEnabled) startSnipSelection else null,
                    )
                }
                null -> {}
            }

            pendingMomentPage?.let { momentPage ->
                KuroMomentEditDialog(
                    title = stringResource(MR.strings.kuro_moments_dialog_title),
                    initialNote = "",
                    initialTag = KuroMomentTag.EPIC,
                    onConfirm = { note, tag ->
                        pendingMomentPage = null
                        val snapManga = state.manga
                        val streamProvider = momentPage.stream
                        if (snapManga != null && streamProvider != null) {
                            val now = System.currentTimeMillis()
                            val momentId = "m_${snapManga.id}_${momentPage.chapter.chapter.id}_${momentPage.index}_$now"
                            lifecycleScope.launch {
                                val fileName = KuroMomentImageSaver.savePageStream(
                                    context = this@ReaderActivity,
                                    momentId = momentId,
                                    streamProvider = streamProvider,
                                )
                                if (fileName != null) {
                                    kuroMomentsStore.add(
                                        KuroMoment(
                                            id = momentId,
                                            mangaId = snapManga.id,
                                            mangaTitle = snapManga.title,
                                            chapterId = momentPage.chapter.chapter.id,
                                            chapterName = momentPage.chapter.chapter.name,
                                            pageIndex = momentPage.index,
                                            pageNumber = momentPage.number,
                                            imageFileName = fileName,
                                            note = note.trim(),
                                            tag = tag.trim(),
                                            createdAt = now,
                                        ),
                                    )
                                    toast(MR.strings.kuro_moments_saved_toast)
                                } else {
                                    toast(MR.strings.kuro_moments_save_error)
                                }
                            }
                        }
                    },
                    onDismiss = { pendingMomentPage = null },
                )
            }
        }

        if (!viewModel.hasValidArgs) {
            finish()
            return
        }

        NotificationReceiver.dismissNotification(
            this,
            viewModel.mangaId.hashCode(),
            Notifications.ID_NEW_CHAPTERS,
        )

        setMenuVisibility(viewModel.state.value.menuVisible)

        // Finish when incognito mode is disabled
        preferences.incognitoMode.changes()
            .drop(1)
            .onEach { if (!it) finish() }
            .launchIn(lifecycleScope)

        viewModel.state
            .map { it.initError }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach(::setInitialChapterError)
            .launchIn(lifecycleScope)

        viewModel.state
            .map { it.manga }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach { updateViewer() }
            .launchIn(lifecycleScope)

        viewModel.state
            .map { it.viewerChapters }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach(::setChapters)
            .launchIn(lifecycleScope)

        viewModel.eventFlow
            .onEach { event ->
                when (event) {
                    ReaderViewModel.Event.ReloadViewerChapters -> {
                        viewModel.state.value.viewerChapters?.let(::setChapters)
                    }
                    ReaderViewModel.Event.PageChanged -> {
                        displayRefreshHost.flash()
                    }
                    is ReaderViewModel.Event.SetOrientation -> {
                        setOrientation(event.orientation)
                    }
                    is ReaderViewModel.Event.SavedImage -> {
                        onSaveImageResult(event.result)
                    }
                    is ReaderViewModel.Event.ShareImage -> {
                        onShareImageResult(event.uri, event.page)
                    }
                    is ReaderViewModel.Event.CopyImage -> {
                        onCopyImageResult(event.uri)
                    }
                    is ReaderViewModel.Event.SetCoverResult -> {
                        onSetAsCoverResult(event.result)
                    }
                }
            }
            .launchIn(lifecycleScope)
    }

    /**
     * Called when the activity is destroyed. Cleans up the viewer and any view.
     */
    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            kuroTranslationManager.clearSession()
        }
        viewer?.destroy()
        menuToggleToast?.cancel()
        readingModeToast?.cancel()
    }

    override fun onPause() {
        viewModel.saveHistory()
        isAutoScrolling = false
        super.onPause()
    }

    /**
     * Set menu visibility again on activity resume to apply immersive mode again if needed.
     * Helps with rotations.
     */
    override fun onResume() {
        super.onResume()
        viewModel.restartReadTimer()
        setMenuVisibility(viewModel.state.value.menuVisible)
    }

    /**
     * Called when the window focus changes. It sets the menu visibility to the last known state
     * to apply immersive mode again if needed.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            setMenuVisibility(viewModel.state.value.menuVisible)
        }
    }

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        assistUrl?.let { outContent.webUri = it.toUri() }
    }

    /**
     * Called when the user clicks the back key or the button on the toolbar. The call is
     * delegated to the presenter.
     */
    override fun finish() {
        viewModel.onActivityFinish()
        super.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                R.anim.shared_axis_x_pop_enter,
                R.anim.shared_axis_x_pop_exit,
            )
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.shared_axis_x_pop_enter, R.anim.shared_axis_x_pop_exit)
        }
    }

    @Composable
    private fun ReaderViewer() {
        val viewer by viewerFlow.collectAsState()
        val general by settingsViewModel.general.collectAsState()
        val kuroScanEnhance by readerPreferences.kuroScanEnhance.collectAsState()
        val kuroAmoledInkInvert by readerPreferences.kuroAmoledInkInvert.collectAsState()
        val insets = when {
            !general.fullscreen -> WindowInsets.systemBars
            !general.drawUnderCutout -> WindowInsets.displayCutout
            else -> WindowInsets(0)
        }
        val colorFilter = remember(
            general.grayscale,
            general.invertedColors,
            kuroScanEnhance,
            kuroAmoledInkInvert,
        ) {
            KuroReaderPreset.buildViewerColorMatrixArray(
                grayscale = general.grayscale,
                invertedColors = general.invertedColors,
                scanEnhance = kuroScanEnhance,
                amoledInkInvert = kuroAmoledInkInvert,
            )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
        }

        // Each viewer filters its page images alone: transition, loading and error pages keep their colours.
        CompositionLocalProvider(LocalPageColorFilter provides colorFilter) {
            key(viewer) {
                viewer?.Content(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(insets),
                )
            }
        }
    }

    /**
     * Scrolls a screen's height, or turns a page, every [ReaderPreferences.autoScrollInterval] seconds.
     */
    @Composable
    private fun AutoScroll() {
        val viewer by viewerFlow.collectAsState()
        val interval by readerPreferences.autoScrollInterval.collectAsState()
        val screenHeight = LocalWindowInfo.current.containerSize.height
        LaunchedEffect(viewer, interval, screenHeight) {
            val current = viewer ?: return@LaunchedEffect
            if (!current.isScrollable) {
                while (true) {
                    delay(interval.seconds)
                    current.moveForward()
                }
            }
            // Each frame scrolls by how long it took, so the speed holds at any refresh rate
            var lastFrame = withFrameNanos { it }
            while (true) {
                withFrameNanos { frame ->
                    val seconds = (frame - lastFrame) / NANOS_PER_SECOND
                    current.scrollBy(screenHeight * seconds / interval)
                    lastFrame = frame
                }
            }
        }
    }

    private fun startAutoScroll() {
        isAutoScrolling = true
        hideMenu()
    }

    private fun changeAutoScrollInterval(by: Int) {
        val interval = (readerPreferences.autoScrollInterval.get() + by)
            .coerceIn(ReaderPreferences.AUTO_SCROLL_INTERVALS)
        readerPreferences.autoScrollInterval.set(interval)
        val text = if (viewer?.isScrollable == true) {
            MR.plurals.auto_scroll_interval
        } else {
            MR.plurals.auto_flip_interval
        }
        menuToggleToast?.cancel()
        menuToggleToast = toast(pluralStringResource(text, interval, interval))
    }

    /**
     * Handles a key [event] before anything else in the reader. Movement happens on key up, eased in by [easing] on
     * [scope]'s frames in a long strip.
     */
    private fun onKeyEvent(event: KeyEvent, easing: ViewerEasing?, scope: CoroutineScope): Boolean {
        val viewer = viewer ?: return false
        val navigation = settingsViewModel.navigation.value ?: return false
        val isUp = event.type == KeyEventType.KeyUp
        val action = when (event.key) {
            Key.VolumeDown, Key.VolumeUp -> {
                val general = settingsViewModel.general.value
                if (!general.volumeKeysEnabled || viewModel.state.value.menuVisible) return false
                if ((event.key == Key.VolumeDown) != general.volumeKeysInverted) Action.FORWARD else Action.BACKWARD
            }
            Key.DirectionRight -> if (event.isCtrlPressed) {
                Action.FORWARD
            } else {
                navigation.actionOf(
                    NavigationRegion.RIGHT,
                )
            }
            Key.DirectionLeft -> if (event.isCtrlPressed) {
                Action.BACKWARD
            } else {
                navigation.actionOf(
                    NavigationRegion.LEFT,
                )
            }
            Key.DirectionDown, Key.PageDown -> Action.FORWARD
            Key.DirectionUp, Key.PageUp -> Action.BACKWARD
            Key.Menu -> Action.MENU
            Key.N -> {
                if (isUp) {
                    isAutoScrolling = false
                    loadNextChapter()
                }
                return true
            }
            Key.P -> {
                if (isUp) {
                    isAutoScrolling = false
                    loadPreviousChapter()
                }
                return true
            }
            else -> return false
        }
        val scrolls = easing != null && viewer.isScrollable
        val scrollsSmoothly = scrolls && settingsViewModel.general.value.usePageTransitions
        val direction = if (action == Action.FORWARD) 1 else -1
        val screenHeight = resources.displayMetrics.heightPixels.toFloat()
        if (!isUp) {
            // A key released while the reader lost focus never came up, so a press starts afresh
            if (event.nativeKeyEvent.repeatCount == 0) isKeyHeld = false
            // A held key repeats, which scrolls a long strip on steadily, a screen every 5 seconds, rather than in steps.
            // Even without page transitions, as holding asks for scrolling rather than an animated step.
            if (event.nativeKeyEvent.repeatCount > 0 && action != Action.MENU && scrolls) {
                isAutoScrolling = false
                isKeyHeld = true
                val step = screenHeight * ViewConfiguration.getKeyRepeatDelay() / 5000f
                easing.scrollBy(direction * step, scope)
            }
            return true
        }
        isAutoScrolling = false
        if (isKeyHeld) {
            isKeyHeld = false
            return true
        }
        when {
            action == Action.MENU -> toggleMenu()
            scrollsSmoothly -> {
                // As far as a tap scrolls the classic long strip, eased in like the mouse wheel does
                val step = screenHeight * 3 / 4
                easing.scrollBy(direction * step, scope)
            }
            action == Action.FORWARD -> viewer.moveForward()
            else -> viewer.moveBackward()
        }
        return true
    }

    /**
     * Called from the viewer when it's tapped at [pos], given as a fraction of its size.
     */
    fun onViewerTap(pos: Offset) {
        val action = settingsViewModel.navigation.value?.getAction(pos) ?: Action.MENU
        when (action) {
            Action.MENU -> toggleMenu()
            Action.FORWARD -> viewer?.moveForward()
            Action.BACKWARD -> viewer?.moveBackward()
        }
    }

    @Composable
    fun AppBars(
        state: ReaderViewModel.State,
        showPageBookmarks: Boolean = false,
        currentPageBookmarked: Boolean = false,
        pageBookmarksCount: Int = 0,
        onClickPageBookmarks: () -> Unit = {},
        showTranslation: Boolean = false,
        isTranslationActive: Boolean = false,
        isTranslating: Boolean = false,
        onClickTranslation: () -> Unit = {},
        showPresets: Boolean = false,
        hasActiveVisualPreset: Boolean = false,
        onClickPresets: () -> Unit = {},
    ) {
        val isHttpSource = state.source is HttpSource
        val readingMode = ReadingMode.fromPreference(viewModel.getMangaReadingMode())

        val cropBorderPaged by readerPreferences.cropBorders.collectAsState()
        val cropBorderWebtoon by readerPreferences.cropBordersWebtoon.collectAsState()
        val isPagerType = ReadingMode.isPagerType(viewModel.getMangaReadingMode())
        val cropEnabled = if (isPagerType) cropBorderPaged else cropBorderWebtoon

        val verticalNavigatorModes by readerPreferences.verticalNavigator.collectAsState()
        val verticalNavigator = verticalNavigatorModes.contains(readingMode)
        val verticalNavigatorOnLeft by readerPreferences.verticalNavigatorOnLeft.collectAsState()
        val verticalNavigatorHeight by readerPreferences.verticalNavigatorHeight.collectAsState()
        val autoScroll by readerPreferences.autoScroll.collectAsState()

        ReaderAppBars(
            visible = state.menuVisible,

            mangaTitle = state.manga?.title,
            chapterTitle = state.currentChapter?.chapter?.name,
            navigateUp = ::navigateUp,
            onClickTopAppBar = ::openMangaScreen,
            bookmarked = state.bookmarked,
            onToggleBookmarked = viewModel::toggleChapterBookmark,
            onOpenInWebView = ::openChapterInWebView.takeIf { isHttpSource },
            onOpenInBrowser = ::openChapterInBrowser.takeIf { isHttpSource },
            onShare = ::shareChapter.takeIf { isHttpSource },

            chapterNavigatorType = if (!verticalNavigator) {
                if (readingMode == ReadingMode.RIGHT_TO_LEFT) {
                    ChapterNavigatorType.HORIZONTAL_RTL
                } else {
                    ChapterNavigatorType.HORIZONTAL_LTR
                }
            } else {
                if (verticalNavigatorOnLeft) {
                    ChapterNavigatorType.VERTICAL_LEFT
                } else {
                    ChapterNavigatorType.VERTICAL_RIGHT
                }
            },
            verticalNavigatorHeight = verticalNavigatorHeight / 100f,
            onNextChapter = ::loadNextChapter,
            enabledNext = state.viewerChapters?.nextChapter != null,
            nextChapterNumber = state.viewerChapters?.nextChapter?.chapter?.chapterNumber,
            onPreviousChapter = ::loadPreviousChapter,
            enabledPrevious = state.viewerChapters?.prevChapter != null,
            currentPage = state.currentPage,
            totalPages = state.totalPages,
            onPageIndexChange = {
                isScrollingThroughPages = true
                moveToPageIndex(it)
            },
            onPageIndexChangeFinished = {
                isScrollingThroughPages = false
            },

            showAutoScrollControls = autoScroll,
            onAutoScrollFaster = { changeAutoScrollInterval(-1) },
            onStartAutoScroll = ::startAutoScroll,
            onAutoScrollSlower = { changeAutoScrollInterval(1) },

            readingMode = ReadingMode.fromPreference(
                viewModel.getMangaReadingMode(resolveDefault = false),
            ),
            onClickReadingMode = viewModel::openReadingModeSelectDialog,
            orientation = ReaderOrientation.fromPreference(
                viewModel.getMangaOrientation(resolveDefault = false),
            ),
            onClickOrientation = viewModel::openOrientationModeSelectDialog,
            cropEnabled = cropEnabled,
            onClickCropBorder = {
                val enabled = viewModel.toggleCropBorders()
                menuToggleToast?.cancel()
                menuToggleToast = toast(if (enabled) MR.strings.on else MR.strings.off)
            },
            onClickSettings = { viewModel.openSettingsDialog() },
            onClickBrightness = { viewModel.openSettingsDialog(READER_COLOR_FILTER_PAGE) },
            showPageBookmarks = showPageBookmarks,
            currentPageBookmarked = currentPageBookmarked,
            pageBookmarksCount = pageBookmarksCount,
            onClickPageBookmarks = onClickPageBookmarks,
            showTranslation = showTranslation,
            isTranslationActive = isTranslationActive,
            isTranslating = isTranslating,
            onClickTranslation = onClickTranslation,
            showPresets = showPresets,
            hasActiveVisualPreset = hasActiveVisualPreset,
            onClickPresets = onClickPresets,
        )
    }

    /**
     * Sets the visibility of the menu according to [visible].
     */
    private fun setMenuVisibility(visible: Boolean) {
        viewModel.showMenus(visible)
        if (visible) {
            // The end of the last chapter shows it too
            isAutoScrolling = false
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        } else if (readerPreferences.fullscreen.get()) {
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /**
     * Called from the presenter when a manga is ready. Used to instantiate the appropriate viewer.
     */
    private fun updateViewer() {
        val prevViewer = viewer
        val readingMode = viewModel.getMangaReadingMode()
        settingsViewModel.setViewerReadingMode(ReadingMode.fromPreference(readingMode))
        val newViewer = ReadingMode.toViewer(readingMode, this)

        setOrientation(viewModel.getMangaOrientation())

        // Destroy previous viewer if there was one
        prevViewer?.destroy()
        viewerFlow.value = newViewer

        if (readerPreferences.showReadingMode.get()) {
            showReadingModeToast(viewModel.getMangaReadingMode())
        }

        isLoadingViewer = true
    }

    private fun navigateUp() {
        if (isTaskRoot) {
            openMangaScreen()
            finish()
        } else {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun openMangaScreen() {
        viewModel.manga?.id?.let { id ->
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    action = Constants.SHORTCUT_MANGA
                    putExtra(Constants.MANGA_EXTRA, id)
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
            )
        }
    }

    private fun openChapterInWebView() {
        val manga = viewModel.manga ?: return
        val source = viewModel.getSource() ?: return
        assistUrl?.let {
            val intent = WebViewActivity.newIntent(this@ReaderActivity, it, source.id, manga.title)
            startActivity(intent)
        }
    }

    private fun openChapterInBrowser() {
        assistUrl?.let {
            openInBrowser(it.toUri(), forceDefaultBrowser = false)
        }
    }

    private fun shareChapter() {
        assistUrl?.let {
            startActivityOrToast(it.toUri().toShareIntent(this, type = "text/plain"))
        }
    }

    private fun showReadingModeToast(mode: Int) {
        try {
            readingModeToast?.cancel()
            readingModeToast = toast(ReadingMode.fromPreference(mode).stringRes)
        } catch (_: ArrayIndexOutOfBoundsException) {
            logcat(LogPriority.ERROR) { "Unknown reading mode: $mode" }
        }
    }

    /**
     * Called from the presenter whenever a new [viewerChapters] have been set. It delegates the
     * method to the current viewer, but also set the subtitle on the toolbar, and
     * hides or disables the reader prev/next buttons if there's a prev or next chapter
     */
    private fun setChapters(viewerChapters: ViewerChapters) {
        isLoadingViewer = false
        viewer?.setChapters(viewerChapters)

        lifecycleScope.launch(Dispatchers.IO) {
            viewModel.getChapterUrl()?.let { url ->
                assistUrl = url
            }
        }
    }

    /**
     * Called from the presenter if the initial load couldn't load the pages of the chapter. In
     * this case the activity is closed and a toast is shown to the user.
     */
    private fun setInitialChapterError(error: Throwable) {
        logcat(LogPriority.ERROR, error)
        finish()
        toast(error.message)
    }

    /**
     * Moves the viewer to the given page [index]. It does nothing if the viewer is null or the
     * page is not found.
     */
    private fun moveToPageIndex(index: Int) {
        val viewer = this.viewer ?: return
        val currentChapter = viewModel.state.value.currentChapter ?: return
        val page = currentChapter.pages?.getOrNull(index) ?: return
        viewer.moveToPage(page)
    }

    /**
     * Tells the presenter to load the next chapter and mark it as active. The progress dialog
     * should be automatically shown.
     */
    private fun loadNextChapter() {
        lifecycleScope.launch {
            viewModel.loadNextChapter()
            moveToPageIndex(0)
        }
    }

    /**
     * Tells the presenter to load the previous chapter and mark it as active. The progress dialog
     * should be automatically shown.
     */
    private fun loadPreviousChapter() {
        lifecycleScope.launch {
            viewModel.loadPreviousChapter()
            moveToPageIndex(0)
        }
    }

    /**
     * Called from the viewer whenever a [page] is marked as active. It updates the values of the
     * bottom menu and delegates the change to the presenter.
     */
    fun onPageSelected(page: ReaderPage) {
        val prevChapterId = lastSelectedChapterId
        val prevPageIndex = lastSelectedPageIndex
        val pageChapterId = page.chapter.chapter.id
        lastSelectedChapterId = pageChapterId
        lastSelectedPageIndex = page.index
        blankPageCheckJob?.cancel()

        viewModel.onPageSelected(page)

        val totalPages = page.chapter.pages?.size ?: 0
        if (readerPreferences.kuroSkipBlankPages.get() &&
            prevChapterId == pageChapterId &&
            page.index > prevPageIndex &&
            page.index < totalPages - 1 &&
            !isScrollingThroughPages &&
            !viewModel.state.value.menuVisible
        ) {
            blankPageCheckJob = lifecycleScope.launch(Dispatchers.Default) {
                val readyState = withTimeoutOrNull(1_500L) {
                    page.statusFlow.first { it is Page.State.Ready || it is Page.State.Error }
                }
                if (readyState !is Page.State.Ready) return@launch
                val isBlank = runCatching {
                    page.stream?.invoke()?.use { KuroBlankPageDetector.isBlankImage(it) } ?: false
                }.getOrDefault(false)
                if (!isBlank) return@launch
                withContext(Dispatchers.Main) {
                    val stillOnPage = viewModel.state.value.currentChapter?.chapter?.id == pageChapterId &&
                        viewModel.state.value.currentPage == page.number &&
                        !viewModel.state.value.menuVisible &&
                        !isScrollingThroughPages
                    if (stillOnPage) {
                        viewer?.moveForward()
                        blankSkipToast?.cancel()
                        blankSkipToast = toast(MR.strings.kuro_reader_skipped_blank_page)
                    }
                }
            }
        }
    }

    private fun togglePageBookmark(
        mangaId: Long,
        chapterId: Long,
        chapterName: String,
        pageIndex: Int,
    ) {
        val added = kuroPageBookmarkStore.toggleBookmark(
            mangaId = mangaId,
            chapterId = chapterId,
            chapterName = chapterName,
            pageIndex = pageIndex,
        )
        bookmarkToast?.cancel()
        bookmarkToast = toast(
            if (added) {
                stringResource(MR.strings.kuro_reader_page_bookmarked_toast, pageIndex + 1)
            } else {
                stringResource(MR.strings.kuro_reader_page_bookmark_removed_toast)
            },
        )
    }

    /**
     * Called from the viewer whenever a [page] is long clicked. A bottom sheet with a list of
     * actions to perform is shown.
     */
    fun onPageLongTap(page: ReaderPage) {
        viewModel.openPageDialog(page)
    }

    /**
     * Called from the viewer when the given [chapter] should be preloaded. It should be called when
     * the viewer is reaching the beginning or end of a chapter or the transition page is active.
     */
    fun requestPreloadChapter(chapter: ReaderChapter) {
        lifecycleScope.launch(Dispatchers.IO) { viewModel.preload(chapter) }
    }

    /**
     * Called from the viewer to toggle the visibility of the menu. It's implemented on the
     * viewer because each one implements its own touch and key events.
     */
    fun toggleMenu() {
        setMenuVisibility(!viewModel.state.value.menuVisible)
    }

    /**
     * Called from the viewer to show the menu.
     */
    fun showMenu() {
        if (!viewModel.state.value.menuVisible) {
            setMenuVisibility(true)
        }
    }

    /**
     * Called from the viewer to hide the menu.
     */
    fun hideMenu() {
        if (viewModel.state.value.menuVisible) {
            setMenuVisibility(false)
        }
    }

    /**
     * Called from the presenter when a page is ready to be shared. It shows Android's default
     * sharing tool.
     */
    private fun onShareImageResult(uri: Uri, page: ReaderPage) {
        val manga = viewModel.manga ?: return
        val chapter = page.chapter.chapter

        val intent = uri.toShareIntent(
            context = applicationContext,
            message = stringResource(MR.strings.share_page_info, manga.title, chapter.name, page.number),
        )
        startActivityOrToast(intent)
    }

    private fun onCopyImageResult(uri: Uri) {
        val clipboardManager = applicationContext.getSystemService<ClipboardManager>() ?: return
        val clipData = ClipData.newUri(applicationContext.contentResolver, "", uri)
        clipboardManager.setPrimaryClip(clipData)
    }

    /**
     * Called from the presenter when a page is saved or fails. It shows a message or logs the
     * event depending on the [result].
     */
    private fun onSaveImageResult(result: ReaderViewModel.SaveImageResult) {
        when (result) {
            is ReaderViewModel.SaveImageResult.Success -> {
                toast(MR.strings.picture_saved)
            }
            is ReaderViewModel.SaveImageResult.Error -> {
                logcat(LogPriority.ERROR, result.error)
            }
        }
    }

    /**
     * Called from the presenter when a page is set as cover or fails. It shows a different message
     * depending on the [result].
     */
    private fun onSetAsCoverResult(result: ReaderViewModel.SetAsCoverResult) {
        toast(
            when (result) {
                Success -> MR.strings.cover_updated
                AddToLibraryFirst -> MR.strings.notification_first_add_to_library
                Error -> MR.strings.notification_cover_update_failed
            },
        )
    }

    /**
     * Forces the user preferred [orientation] on the activity.
     */
    private fun setOrientation(orientation: Int) {
        val newOrientation = ReaderOrientation.fromPreference(orientation)
        if (newOrientation.flag != requestedOrientation) {
            requestedOrientation = newOrientation.flag
        }
    }

    /**
     * Sets the brightness of the screen. Range is [-75, 100].
     * From -75 to -1 the minimum brightness is used, and the overlay darkens further.
     * From 1 to 100 it sets that value as brightness.
     * 0 sets system brightness.
     */
    private fun setWindowBrightness(value: Int) {
        // Calculate and set reader brightness.
        val readerBrightness = when {
            value > 0 -> {
                value / 100f
            }
            value < 0 -> {
                0.01f
            }
            else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = window.attributes.apply { screenBrightness = readerBrightness }
    }
}

private const val NANOS_PER_SECOND = 1_000_000_000f
