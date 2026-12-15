package tachiyomi.domain.download.service

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import kotlin.time.Clock

enum class KuroMangaAutoDownloadPolicy {
    DEFAULT,
    ALWAYS,
    NEVER,
}

@Inject
@SingleIn(AppScope::class)
class KuroSmartDownloadPreferences(
    preferenceStore: PreferenceStore,
) {

    private val policyLock = Any()

    val smartDownloadsEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_smart_dl_enabled",
        true,
    )

    /** Maximum downloads storage cap in MB; 0 means unlimited. */
    val storageCapMb: Preference<Int> = preferenceStore.getInt(
        "kuro_smart_dl_storage_cap_mb",
        0,
    )

    val autoPruneOnStorageCap: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_smart_dl_auto_prune_cap",
        true,
    )

    /** Keep last N downloaded chapters per manga; 0 means disabled. */
    val keepLastChapters: Preference<Int> = preferenceStore.getInt(
        "kuro_smart_dl_keep_last_chapters",
        0,
    )

    val keepUnreadChapters: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_smart_dl_keep_unread",
        true,
    )

    val autoResumeOnReconnect: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_smart_dl_auto_resume",
        true,
    )

    val notifyOnComplete: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_smart_dl_notify_complete",
        true,
    )

    val downloadAheadOnline: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_smart_dl_ahead_online",
        false,
    )

    val scheduleEnabled: Preference<Boolean> = preferenceStore.getBoolean(
        "kuro_smart_dl_schedule_enabled",
        false,
    )

    val scheduleStartHour: Preference<Int> = preferenceStore.getInt(
        "kuro_smart_dl_schedule_start_hour",
        23,
    )

    val scheduleEndHour: Preference<Int> = preferenceStore.getInt(
        "kuro_smart_dl_schedule_end_hour",
        7,
    )

    val mangaAutoDownloadPolicies: Preference<Map<Long, KuroMangaAutoDownloadPolicy>> =
        preferenceStore.getObjectFromString(
            key = "kuro_smart_dl_manga_policies_v1",
            defaultValue = emptyMap(),
            serializer = ::serializePolicies,
            deserializer = ::deserializePolicies,
        )

    val priorityMangaIds: Preference<Set<Long>> = preferenceStore.getObjectFromString(
        key = "kuro_smart_dl_priority_manga_v1",
        defaultValue = emptySet(),
        serializer = ::serializeIdSet,
        deserializer = ::deserializeIdSet,
    )

    fun getMangaPolicy(mangaId: Long): KuroMangaAutoDownloadPolicy {
        return mangaAutoDownloadPolicies.get()[mangaId] ?: KuroMangaAutoDownloadPolicy.DEFAULT
    }

    fun setMangaPolicy(mangaId: Long, policy: KuroMangaAutoDownloadPolicy) {
        synchronized(policyLock) {
            val updated = mangaAutoDownloadPolicies.get().toMutableMap()
            if (policy == KuroMangaAutoDownloadPolicy.DEFAULT) {
                updated.remove(mangaId)
            } else {
                updated[mangaId] = policy
            }
            mangaAutoDownloadPolicies.set(updated)
        }
    }

    fun isPriorityManga(mangaId: Long): Boolean {
        return mangaId in priorityMangaIds.get()
    }

    fun setPriorityManga(mangaId: Long, priority: Boolean) {
        synchronized(policyLock) {
            val current = priorityMangaIds.get()
            val updated = if (priority) current + mangaId else current - mangaId
            priorityMangaIds.set(updated)
        }
    }

    fun isScheduleActive(): Boolean {
        return smartDownloadsEnabled.get() && scheduleEnabled.get()
    }

    fun isNowWithinSchedule(
        nowHour: Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour,
    ): Boolean {
        if (!isScheduleActive()) return true
        return KuroDownloadSchedule.isWithinWindow(
            currentHour = nowHour,
            startHour = scheduleStartHour.get(),
            endHour = scheduleEndHour.get(),
        )
    }

    fun delayUntilNextWindowMillis(): Long {
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        return KuroDownloadSchedule.delayMillisUntilWindowStart(
            nowHour = now.hour,
            nowMinute = now.minute,
            nowSecond = now.second,
            startHour = scheduleStartHour.get(),
            endHour = scheduleEndHour.get(),
        )
    }

    companion object {
        fun serializePolicies(map: Map<Long, KuroMangaAutoDownloadPolicy>): String {
            return map.entries
                .filter { it.value != KuroMangaAutoDownloadPolicy.DEFAULT }
                .joinToString(",") { (id, policy) -> "$id:${policy.name}" }
        }

        fun deserializePolicies(raw: String): Map<Long, KuroMangaAutoDownloadPolicy> {
            if (raw.isBlank()) return emptyMap()
            return raw.split(",")
                .mapNotNull { entry ->
                    val parts = entry.trim().split(":")
                    if (parts.size != 2) return@mapNotNull null
                    val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                    val policy = KuroMangaAutoDownloadPolicy.entries.firstOrNull { it.name == parts[1] }
                        ?: return@mapNotNull null
                    if (policy == KuroMangaAutoDownloadPolicy.DEFAULT) return@mapNotNull null
                    id to policy
                }
                .toMap()
        }

        fun serializeIdSet(ids: Set<Long>): String {
            return ids.joinToString(",")
        }

        fun deserializeIdSet(raw: String): Set<Long> {
            if (raw.isBlank()) return emptySet()
            return raw.split(",")
                .mapNotNull { it.trim().toLongOrNull() }
                .toSet()
        }
    }
}
