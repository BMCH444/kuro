package eu.kanade.domain.kuro

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.preference.PreferenceStore

@Serializable
data class KuroReaderPreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val readingModeValue: Int? = null,
    val cropBorders: Boolean = false,
    val scanEnhance: Boolean = false,
    val amoledInkInvert: Boolean = false,
    val screenWarmth: Boolean = false,
    val screenWarmthLevel: Int = 35,
    val grayscale: Boolean = false,
) {
    companion object {
        const val ID_MANGA_JP = "builtin_manga_jp"
        const val ID_MANHWA = "builtin_manhwa"
        const val ID_AMOLED_INK = "builtin_amoled_ink"
        const val ID_SCAN_CLEANUP = "builtin_scan_cleanup"
        const val ID_EYE_CARE = "builtin_eye_care"

        /**
         * Composes a 4x5 row-major ColorMatrix array without Android dependencies for JVM testing.
         */
        fun buildViewerColorMatrixArray(
            grayscale: Boolean,
            invertedColors: Boolean,
            scanEnhance: Boolean,
            amoledInkInvert: Boolean,
        ): FloatArray? {
            if (!grayscale && !invertedColors && !scanEnhance && !amoledInkInvert) return null

            var matrix = identityMatrix()
            if (amoledInkInvert) {
                matrix = multiplyMatrices(
                    post = scaleOffsetMatrix(scale = -1.08f, offset = 248f),
                    pre = matrix,
                )
            } else if (invertedColors) {
                matrix = multiplyMatrices(
                    post = scaleOffsetMatrix(scale = -1f, offset = 255f),
                    pre = matrix,
                )
            }

            if (scanEnhance) {
                matrix = multiplyMatrices(
                    post = scaleOffsetMatrix(scale = 1.24f, offset = -28f),
                    pre = matrix,
                )
            }

            if (grayscale) {
                matrix = multiplyMatrices(
                    post = floatArrayOf(
                        0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                        0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                        0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                    pre = matrix,
                )
            }
            return matrix
        }

        private fun identityMatrix(): FloatArray = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )

        private fun scaleOffsetMatrix(scale: Float, offset: Float): FloatArray = floatArrayOf(
            scale, 0f, 0f, 0f, offset,
            0f, scale, 0f, 0f, offset,
            0f, 0f, scale, 0f, offset,
            0f, 0f, 0f, 1f, 0f,
        )

        private fun multiplyMatrices(post: FloatArray, pre: FloatArray): FloatArray {
            val out = FloatArray(20)
            for (r in 0..3) {
                val rowOff = r * 5
                for (c in 0..3) {
                    var sum = 0f
                    for (k in 0..3) {
                        sum += post[rowOff + k] * pre[k * 5 + c]
                    }
                    out[rowOff + c] = sum
                }
                var offsetSum = post[rowOff + 4]
                for (k in 0..3) {
                    offsetSum += post[rowOff + k] * pre[k * 5 + 4]
                }
                out[rowOff + 4] = offsetSum
            }
            return out
        }
    }
}

@SingleIn(AppScope::class)
class KuroReaderPresetStore private constructor(
    preferenceStore: PreferenceStore,
    private val json: Json,
    scope: CoroutineScope?,
) {
    @Inject
    constructor(
        preferenceStore: PreferenceStore,
        json: Json,
        @AppCoroutineScope scope: CoroutineScope,
    ) : this(preferenceStore, json, scope as CoroutineScope?)

    constructor(
        preferenceStore: PreferenceStore,
        json: Json,
    ) : this(preferenceStore, json, null)

    private val preference = preferenceStore.getString(
        key = "kuro_reader_custom_presets_v1",
        defaultValue = "[]",
    )

    val builtInPresets: List<KuroReaderPreset> = listOf(
        KuroReaderPreset(
            id = KuroReaderPreset.ID_MANGA_JP,
            name = "Japanese Manga",
            isBuiltIn = true,
            readingModeValue = ReadingMode.RIGHT_TO_LEFT.flagValue,
            cropBorders = true,
        ),
        KuroReaderPreset(
            id = KuroReaderPreset.ID_MANHWA,
            name = "Manhwa / Webtoon",
            isBuiltIn = true,
            readingModeValue = ReadingMode.WEBTOON.flagValue,
            cropBorders = false,
        ),
        KuroReaderPreset(
            id = KuroReaderPreset.ID_AMOLED_INK,
            name = "AMOLED Night Ink",
            isBuiltIn = true,
            amoledInkInvert = true,
            grayscale = true,
            screenWarmth = false,
        ),
        KuroReaderPreset(
            id = KuroReaderPreset.ID_SCAN_CLEANUP,
            name = "Old Scan Cleanup",
            isBuiltIn = true,
            cropBorders = true,
            scanEnhance = true,
            grayscale = true,
        ),
        KuroReaderPreset(
            id = KuroReaderPreset.ID_EYE_CARE,
            name = "Warm Eye-Care",
            isBuiltIn = true,
            screenWarmth = true,
            screenWarmthLevel = 42,
        ),
    )

    private val _customPresets = MutableStateFlow(decode(json, preference.get()))
    val customPresets: StateFlow<List<KuroReaderPreset>> = _customPresets.asStateFlow()

    init {
        scope?.launch {
            preference.changes()
                .drop(1)
                .collect { raw -> _customPresets.value = decode(json, raw) }
        }
    }

    fun saveCustomPreset(
        name: String,
        readingModeValue: Int?,
        cropBorders: Boolean,
        scanEnhance: Boolean,
        amoledInkInvert: Boolean,
        screenWarmth: Boolean,
        screenWarmthLevel: Int,
        grayscale: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): KuroReaderPreset? {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return null
        val preset = KuroReaderPreset(
            id = "custom_${nowMillis}_${cleanName.hashCode()}",
            name = cleanName,
            isBuiltIn = false,
            readingModeValue = readingModeValue,
            cropBorders = cropBorders,
            scanEnhance = scanEnhance,
            amoledInkInvert = amoledInkInvert,
            screenWarmth = screenWarmth,
            screenWarmthLevel = screenWarmthLevel,
            grayscale = grayscale,
        )
        val updated = (listOf(preset) + _customPresets.value.filterNot { it.name.equals(cleanName, ignoreCase = true) })
            .take(MAX_CUSTOM_PRESETS)
        save(updated)
        return preset
    }

    fun deleteCustomPreset(id: String) {
        save(_customPresets.value.filterNot { it.id == id })
    }

    fun getAllSnapshot(): List<KuroReaderPreset> = _customPresets.value

    fun replaceAll(list: List<KuroReaderPreset>) {
        val cleaned = list
            .filter { !it.isBuiltIn }
            .distinctBy { it.id }
            .take(MAX_CUSTOM_PRESETS)
        save(cleaned)
    }

    private fun save(list: List<KuroReaderPreset>) {
        preference.set(encode(json, list))
        _customPresets.value = list
    }

    companion object {
        private const val MAX_CUSTOM_PRESETS = 12

        fun encode(json: Json, list: List<KuroReaderPreset>): String = json.encodeToString(list)

        fun decode(json: Json, raw: String): List<KuroReaderPreset> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                json.decodeFromString<List<KuroReaderPreset>>(raw)
            }.getOrElse { emptyList() }
        }
    }
}
