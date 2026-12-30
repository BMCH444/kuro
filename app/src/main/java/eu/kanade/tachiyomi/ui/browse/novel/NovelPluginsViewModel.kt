package eu.kanade.tachiyomi.ui.browse.novel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.novel.plugin.NovelPlugin
import eu.kanade.tachiyomi.novel.plugin.NovelPluginManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class NovelPluginsViewModel(
    private val pluginManager: NovelPluginManager,
    private val sourcePreferences: SourcePreferences,
) : ViewModel() {

    private val controls = MutableStateFlow(Controls())

    private val _events = Channel<Event>(Channel.UNLIMITED)
    val events = _events.receiveAsFlow()

    val state: StateFlow<State> = combine(
        pluginManager.sources,
        pluginManager.available,
        sourcePreferences.novelRepositories.changes(),
        controls,
    ) { sources, available, repositories, controls ->
        val installed = sources.map { it.plugin }.sortedBy { it.name.lowercase() }
        val installedIds = installed.mapTo(HashSet()) { it.id }
        val languages = available.groupingBy { it.language }.eachCount().toList()
            .sortedByDescending { (_, count) -> count }
            .map { (language, _) -> language }
        val phoneLanguage = available.find { it.languageCode == Locale.getDefault().language }?.language
        val language = if (controls.hasChosenLanguage) controls.language else phoneLanguage
        State(
            isLoading = false,
            isRefreshing = controls.isRefreshing,
            query = controls.query,
            repositories = repositories.sorted(),
            unreadableRepositories = controls.unreadableRepositories,
            isAddingRepository = controls.isAddingRepository,
            repositoryError = controls.repositoryError,
            installed = installed.filter { it.matches(controls.query) },
            available = available
                .filter { it.id !in installedIds && it.matches(controls.query) }
                .filter { language == null || it.language == language }
                .sortedBy { it.name.lowercase() },
            // The phone's language is what most people look for, so it comes right after "all"
            languages = listOfNotNull(phoneLanguage) + (languages - phoneLanguage).filterNotNull(),
            language = language,
            installingIds = controls.installingIds,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), State())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            controls.update { it.copy(isRefreshing = true) }
            val unreadable = pluginManager.refresh()
            controls.update { it.copy(isRefreshing = false, unreadableRepositories = unreadable.toSet()) }
        }
    }

    fun search(query: String?) = controls.update { it.copy(query = query) }

    fun selectLanguage(language: String?) = controls.update {
        it.copy(hasChosenLanguage = true, language = language)
    }

    fun addRepository(url: String) {
        viewModelScope.launch {
            controls.update { it.copy(isAddingRepository = true, repositoryError = false) }
            val isAdded = attempt { pluginManager.addRepository(url.trim()) }
            controls.update { it.copy(isAddingRepository = false, repositoryError = !isAdded) }
            if (isAdded) refresh()
        }
    }

    fun removeRepository(url: String) {
        pluginManager.removeRepository(url)
        refresh()
    }

    fun install(plugin: NovelPlugin) {
        if (plugin.id in controls.value.installingIds) return
        viewModelScope.launch {
            controls.update { it.copy(installingIds = it.installingIds + plugin.id) }
            val isInstalled = attempt { pluginManager.install(plugin) }
            controls.update { it.copy(installingIds = it.installingIds - plugin.id) }
            if (!isInstalled) _events.send(Event.InstallFailed(plugin.name))
        }
    }

    fun uninstall(plugin: NovelPlugin) {
        viewModelScope.launch { pluginManager.uninstall(plugin.sourceId) }
    }

    private suspend fun attempt(action: suspend () -> Unit): Boolean {
        return try {
            action()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            false
        }
    }

    private fun NovelPlugin.matches(query: String?): Boolean {
        return query.isNullOrBlank() ||
            name.contains(query.trim(), ignoreCase = true) ||
            site.contains(query.trim(), ignoreCase = true)
    }

    private data class Controls(
        val isRefreshing: Boolean = false,
        val query: String? = null,
        val hasChosenLanguage: Boolean = false,
        val language: String? = null,
        val installingIds: Set<String> = emptySet(),
        val unreadableRepositories: Set<String> = emptySet(),
        val isAddingRepository: Boolean = false,
        val repositoryError: Boolean = false,
    )

    data class State(
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val query: String? = null,
        val repositories: List<String> = emptyList(),
        val unreadableRepositories: Set<String> = emptySet(),
        val isAddingRepository: Boolean = false,
        val repositoryError: Boolean = false,
        val installed: List<NovelPlugin> = emptyList(),
        val available: List<NovelPlugin> = emptyList(),
        val languages: List<String> = emptyList(),
        /** The language being listed. Null for all of them. */
        val language: String? = null,
        val installingIds: Set<String> = emptySet(),
    )

    sealed interface Event {
        data class InstallFailed(val name: String) : Event
    }
}
