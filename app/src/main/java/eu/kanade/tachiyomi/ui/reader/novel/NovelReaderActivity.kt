package eu.kanade.tachiyomi.ui.reader.novel

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import eu.kanade.presentation.reader.novel.NovelReaderActions
import eu.kanade.presentation.reader.novel.NovelReaderScreen
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.Quote
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.view.setComposeContent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import tachiyomi.core.common.Constants
import tachiyomi.i18n.MR

class NovelReaderActivity : BaseActivity() {

    private val viewModel by viewModels<NovelReaderViewModel> { appGraph.viewModelFactory }

    private val insetsController by lazy { WindowInsetsControllerCompat(window, window.decorView) }

    private val turns = MutableSharedFlow<Int>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_LATEST)

    override fun onCreate(savedInstanceState: Bundle?) {
        registerSecureActivity(this)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        super.onCreate(savedInstanceState)
        dismissNewChapterNotification(intent)

        val actions = createActions()
        setComposeContent {
            val state by viewModel.state.collectAsState()
            LaunchedEffect(state.isMissing) {
                if (state.isMissing) {
                    toast(MR.strings.kuro_novel_chapter_missing)
                    finish()
                }
            }
            NovelReaderScreen(
                state = state,
                actions = remember { actions },
                turns = turns,
                onMenuVisibilityChanged = ::showSystemBars,
                onBackgroundChanged = ::matchSystemBars,
            )
        }

        val preferences = viewModel.preferences
        preferences.keepScreenOn.changes()
            .onEach { isOn ->
                val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                if (isOn) window.addFlags(flag) else window.clearFlags(flag)
            }
            .launchIn(lifecycleScope)
        preferences.brightness.changes()
            .onEach { percent ->
                window.attributes = window.attributes.apply {
                    screenBrightness = if (percent == 0) {
                        WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    } else {
                        percent / 100f
                    }
                }
            }
            .launchIn(lifecycleScope)
    }

    override fun onResume() {
        super.onResume()
        viewModel.restartReadTimer()
    }

    override fun onPause() {
        viewModel.saveHistory()
        super.onPause()
    }

    override fun onDestroy() {
        if (isFinishing) viewModel.onReaderClosed()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val direction = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> 1.takeIf { viewModel.preferences.volumeKeys.get() }
            KeyEvent.KEYCODE_VOLUME_UP -> (-1).takeIf { viewModel.preferences.volumeKeys.get() }
            KeyEvent.KEYCODE_PAGE_DOWN -> 1
            KeyEvent.KEYCODE_PAGE_UP -> -1
            else -> null
        } ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) {
            val _ = turns.tryEmit(direction)
        }
        return true
    }

    private fun showSystemBars(isVisible: Boolean) {
        val bars = WindowInsetsCompat.Type.systemBars()
        if (isVisible) insetsController.show(bars) else insetsController.hide(bars)
    }

    private fun matchSystemBars(background: Color) {
        val isLight = background.luminance() > 0.5f
        insetsController.isAppearanceLightStatusBars = isLight
        insetsController.isAppearanceLightNavigationBars = isLight
    }

    private fun dismissNewChapterNotification(intent: Intent) {
        val mangaId = intent.getLongExtra(NovelReaderViewModel.MANGA_KEY, -1L)
        NotificationReceiver.dismissNotification(this, mangaId.hashCode(), Notifications.ID_NEW_CHAPTERS)
    }

    private fun createActions() = NovelReaderActions(
        preferences = viewModel.preferences,
        onClose = ::finish,
        onOpenEntry = ::openEntry,
        onPositionChanged = viewModel::onPositionChanged,
        onChapterFinished = viewModel::onChapterFinished,
        onNeedNext = viewModel::loadNext,
        onSeek = viewModel::seekTo,
        onJump = viewModel::jumpTo,
        onOpenChapter = viewModel::openChapter,
        onOpenAdjacentChapter = viewModel::openAdjacentChapter,
        isDownloaded = viewModel::isDownloaded,
        onRetry = viewModel::retry,
        onToggleBookmark = viewModel::toggleBookmark,
        onOpenWeb = ::openWeb,
        onCopy = { copyToClipboard(it, it) },
        onSearchWeb = ::searchWeb,
        onAddReplacement = viewModel.preferences::addReplacement,
        onRemoveReplacement = viewModel.preferences::removeReplacement,
        onShareQuote = ::shareQuote,
        onSaveQuoteImage = ::saveQuoteImage,
        onSaveQuoteMoment = ::saveQuoteMoment,
    )

    private fun openEntry() {
        val mangaId = viewModel.state.value.manga?.id ?: return
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                action = Constants.SHORTCUT_MANGA
                putExtra(Constants.MANGA_EXTRA, mangaId)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
        )
    }

    private fun openWeb(chapterId: Long) {
        val state = viewModel.state.value
        val url = viewModel.chapterUrl(state.chapters.find { it.id == chapterId }) ?: return
        startActivity(WebViewActivity.newIntent(this, url, state.manga?.source, state.manga?.title))
    }

    private fun searchWeb(text: String) {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SEARCH_URL + Uri.encode(text))))
        }
    }

    private fun shareQuote(card: Bitmap) {
        lifecycleScope.launch {
            val uri = viewModel.saveQuoteImage(card, isShared = true)
            if (uri == null) {
                toast(MR.strings.kuro_novel_card_failed)
            } else {
                startActivity(uri.toShareIntent(this@NovelReaderActivity))
            }
        }
    }

    private fun saveQuoteImage(card: Bitmap) {
        lifecycleScope.launch {
            val uri = viewModel.saveQuoteImage(card, isShared = false)
            toast(if (uri == null) MR.strings.kuro_novel_card_failed else MR.strings.picture_saved)
        }
    }

    private fun saveQuoteMoment(card: Bitmap, quote: Quote) {
        lifecycleScope.launch {
            val isSaved = viewModel.saveQuoteMoment(card, quote)
            toast(if (isSaved) MR.strings.kuro_moments_saved_toast else MR.strings.kuro_novel_card_failed)
        }
    }

    companion object {
        private const val SEARCH_URL = "https://www.google.com/search?q="

        fun newIntent(context: Context, mangaId: Long?, chapterId: Long?, position: Int? = null): Intent {
            return Intent(context, NovelReaderActivity::class.java).apply {
                putExtra(NovelReaderViewModel.MANGA_KEY, mangaId)
                putExtra(NovelReaderViewModel.CHAPTER_KEY, chapterId)
                if (position != null) putExtra(NovelReaderViewModel.POSITION_KEY, position)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}
