package tachiyomi.presentation.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.updates.interactor.GetUpdates

@Inject
class WidgetManager(
    private val getUpdates: GetUpdates,
    private val getHistory: GetHistory,
    private val securityPreferences: SecurityPreferences,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    context(context: Context)
    fun init(scope: CoroutineScope) {
        scope.launch(Dispatchers.Default) {
            val manager = GlanceAppWidgetManager(context)
            val placed = widgets.filter { manager.getGlanceIds(it.javaClass).isNotEmpty() }
            placedWidgets.update { it + placed.map { widget -> widget.javaClass } }
        }

        // Only watch updates while a widget is on the home screen
        placedWidgets
            .map { it.isNotEmpty() }
            .distinctUntilChanged()
            .flatMapLatest { hasWidgets ->
                if (hasWidgets) {
                    val stealthFlow = combine(
                        securityPreferences.kuroStealthShelfEnabled.changes(),
                        securityPreferences.kuroSecretMangaIds.changes(),
                        securityPreferences.kuroSecretCategoryIds.changes(),
                    ) { enabled, mangaIds, catIds ->
                        Triple(enabled, mangaIds, catIds)
                    }
                    combine(
                        getUpdates.subscribe(
                            read = false,
                            after = BaseUpdatesGridGlanceWidget.DateLimit,
                        ),
                        getHistory.subscribe(""),
                        securityPreferences.useAuthenticator.changes(),
                        stealthFlow,
                    ) { updates, history, useAuth, stealth ->
                        WidgetSignature(
                            useAuth = useAuth,
                            stealth = stealth,
                            updateChapterIds = updates.map { it.chapterId }.toSet(),
                            historyKeys = history.take(5).map { it.mangaId to it.chapterId },
                        )
                    }
                } else {
                    emptyFlow()
                }
            }
            .distinctUntilChanged()
            .onEach {
                try {
                    widgets.forEach { it.updateAll(context) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    this.logcat(LogPriority.ERROR, e) { "Failed to update widget" }
                }
            }
            .flowOn(Dispatchers.Default)
            .launchIn(scope)
    }

    private data class WidgetSignature(
        val useAuth: Boolean,
        val stealth: Triple<Boolean, Set<String>, Set<String>>,
        val updateChapterIds: Set<Long>,
        val historyKeys: List<Pair<Long, Long>>,
    )

    companion object {
        private val widgets: List<GlanceAppWidget>
            get() = listOf(
                UpdatesGridGlanceWidget(),
                UpdatesGridCoverScreenGlanceWidget(),
                KuroContinueGlanceWidget(),
            )

        private val placedWidgets = MutableStateFlow(emptySet<Class<out GlanceAppWidget>>())

        internal fun onWidgetEnabled(widget: GlanceAppWidget) {
            placedWidgets.update { it + widget.javaClass }
        }

        internal fun onWidgetDisabled(widget: GlanceAppWidget) {
            placedWidgets.update { it - widget.javaClass }
        }
    }
}
