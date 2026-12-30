package eu.kanade.domain.source.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.kuro.KuroContentType
import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.domain.extension.model.ContentWarning
import mihon.domain.migration.models.MigrationFlag
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.preference.getEnumSet
import tachiyomi.core.common.preference.getLongArray
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.manga.model.ContentRating

@Inject
@SingleIn(AppScope::class)
class SourcePreferences(
    private val preferenceStore: PreferenceStore,
) {

    val sourceDisplayMode: Preference<LibraryDisplayMode> = preferenceStore.getObjectFromString(
        "pref_display_mode_catalogue",
        LibraryDisplayMode.default,
        LibraryDisplayMode.Serializer::serialize,
        LibraryDisplayMode.Serializer::deserialize,
    )

    val enabledLanguages: Preference<Set<String>> = preferenceStore.getStringSet(
        "source_languages",
        LocaleHelper.getDefaultEnabledLanguages(),
    )

    val disabledSources: Preference<Set<String>> = preferenceStore.getStringSet("hidden_catalogues", emptySet())

    val incognitoExtensions: Preference<Set<String>> = preferenceStore.getStringSet("incognito_extensions", emptySet())

    val pinnedSources: Preference<Set<String>> = preferenceStore.getStringSet("pinned_catalogues", emptySet())

    val lastUsedSource: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("last_catalogue_source"),
        -1,
    )

    val enabledContentWarnings: Preference<Set<ContentWarning>> = preferenceStore.getEnumSet(
        "enabled_content_warnings",
        setOf(ContentWarning.SAFE, ContentWarning.MIXED, ContentWarning.NSFW),
    )

    val maxContentRating: Preference<ContentRating> = preferenceStore.getEnum(
        "max_content_rating",
        // Mature may contain sexual content, which hiding NSFW extensions asks to keep out
        if (ContentWarning.NSFW in enabledContentWarnings.get()) ContentRating.Adults else ContentRating.Teen,
    )

    val applyContentWarningsToInstalled: Preference<Boolean> = preferenceStore.getBoolean(
        "apply_content_warnings_to_installed",
        true,
    )

    val migrationSortingMode: Preference<SetMigrateSorting.Mode> = preferenceStore.getEnum(
        "pref_migration_sorting",
        SetMigrateSorting.Mode.ALPHABETICAL,
    )

    val migrationSortingDirection: Preference<SetMigrateSorting.Direction> = preferenceStore.getEnum(
        "pref_migration_direction",
        SetMigrateSorting.Direction.ASCENDING,
    )

    val hideInLibraryItems: Preference<Boolean> = preferenceStore.getBoolean("browse_hide_in_library_items", false)

    val extensionRepos: Preference<Set<String>> = preferenceStore.getStringSet("extension_repos", emptySet())

    val extensionUpdatesCount: Preference<Int> = preferenceStore.getInt("ext_updates_count", 0)

    val trustedExtensions: Preference<Set<String>> = preferenceStore.getStringSet(
        Preference.appStateKey("trusted_extensions"),
        emptySet(),
    )

    val globalSearchFilterState: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("has_filters_toggle_state"),
        false,
    )

    private val migrationSources: Preference<List<Long>> = preferenceStore.getLongArray(
        "migration_sources",
        emptyList(),
    )

    val migrationFlags: Preference<Set<MigrationFlag>> = preferenceStore.getObjectFromInt(
        key = "migration_flags",
        defaultValue = MigrationFlag.entries.toSet(),
        serializer = { MigrationFlag.toBit(it) },
        deserializer = { value: Int -> MigrationFlag.fromBit(value) },
    )

    val migrationDeepSearchMode: Preference<Boolean> = preferenceStore.getBoolean("migration_deep_search", false)

    val migrationPrioritizeByChapters: Preference<Boolean> = preferenceStore.getBoolean(
        "migration_prioritize_by_chapters",
        false,
    )

    val migrationHideUnmatched: Preference<Boolean> = preferenceStore.getBoolean("migration_hide_unmatched", false)

    val autoUpdateExtensions: Preference<Boolean> = preferenceStore.getBoolean("auto_update_extensions", true)

    private val kuroPrimaryBrowseSourceId: Preference<Long> = preferenceStore.getLong(
        "pref_kuro_primary_browse_source_id",
        -1L,
    )

    /** What the library and Discover show. */
    val kuroContentType: Preference<KuroContentType> = preferenceStore.getEnum(
        "pref_kuro_content_type",
        KuroContentType.COMICS,
    )

    val novelRepositories: Preference<Set<String>> = preferenceStore.getStringSet("novel_repositories", emptySet())

    /** The ids of the plugins the user installed, so that a restored backup brings them back. */
    val novelPlugins: Preference<Set<String>> = preferenceStore.getStringSet("novel_plugins", emptySet())

    private val kuroSourcePriorityOrder: Preference<List<Long>> = preferenceStore.getLongArray(
        "pref_kuro_source_priority_order",
        emptyList(),
    )

    val migrationHideWithoutUpdates: Preference<Boolean> = preferenceStore.getBoolean(
        "migration_hide_without_updates",
        false,
    )

    /** Whether Discover mixes the sources of this side together rather than showing one. */
    fun browsesAllSources(type: KuroContentType): Preference<Boolean> = when (type) {
        KuroContentType.COMICS -> preferenceStore.getBoolean("pref_kuro_browse_all_comics", true)
        KuroContentType.NOVELS -> preferenceStore.getBoolean("pref_kuro_browse_all_novels", true)
    }

    fun primarySourceId(type: KuroContentType): Preference<Long> = when (type) {
        KuroContentType.COMICS -> kuroPrimaryBrowseSourceId
        KuroContentType.NOVELS -> preferenceStore.getLong("pref_kuro_primary_novel_source_id", -1L)
    }

    fun sourcePriorityOrder(type: KuroContentType): Preference<List<Long>> = when (type) {
        KuroContentType.COMICS -> kuroSourcePriorityOrder
        KuroContentType.NOVELS -> preferenceStore.getLongArray("pref_kuro_novel_source_priority_order", emptyList())
    }

    fun migrationSources(type: KuroContentType): Preference<List<Long>> = when (type) {
        KuroContentType.COMICS -> migrationSources
        KuroContentType.NOVELS -> preferenceStore.getLongArray("migration_novel_sources", emptyList())
    }
}
