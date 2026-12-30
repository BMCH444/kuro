package eu.kanade.tachiyomi.novel.plugin

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** A filter that knows its key in the plugin, and the value the plugin expects for its state. */
private interface NovelFilter {
    val key: String
    val type: String
    fun pluginValue(): JsonElement
}

private data class FilterOption(val label: String, val value: String)

private class PickerFilter(
    override val key: String,
    override val type: String,
    label: String,
    private val options: List<FilterOption>,
    selected: String,
) : Filter.Select<String>(
    label,
    options.map { it.label }.toTypedArray(),
    options.indexOfFirst { it.value == selected }.coerceAtLeast(0),
),
    NovelFilter {
    override fun pluginValue() = JsonPrimitive(options.getOrNull(state)?.value.orEmpty())
}

private class TextFilter(
    override val key: String,
    override val type: String,
    label: String,
    text: String,
    private val isList: Boolean,
) : Filter.Text(label, text), NovelFilter {
    override fun pluginValue(): JsonElement {
        if (!isList) return JsonPrimitive(state)
        val entries = state.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return JsonArray(entries.map(::JsonPrimitive))
    }
}

private class SwitchFilter(
    override val key: String,
    override val type: String,
    label: String,
    checked: Boolean,
) : Filter.CheckBox(label, checked), NovelFilter {
    override fun pluginValue() = JsonPrimitive(state)
}

private class CheckBoxOption(val option: FilterOption, checked: Boolean) : Filter.CheckBox(option.label, checked)

private class CheckBoxGroupFilter(
    override val key: String,
    override val type: String,
    label: String,
    options: List<CheckBoxOption>,
) : Filter.Group<CheckBoxOption>(label, options), NovelFilter {
    override fun pluginValue() = JsonArray(state.filter { it.state }.map { JsonPrimitive(it.option.value) })
}

private class TriStateOption(val option: FilterOption, state: Int) : Filter.TriState(option.label, state)

private class TriStateGroupFilter(
    override val key: String,
    override val type: String,
    label: String,
    options: List<TriStateOption>,
) : Filter.Group<TriStateOption>(label, options), NovelFilter {
    override fun pluginValue() = buildJsonObject {
        put("include", JsonArray(state.filter { it.isIncluded() }.map { JsonPrimitive(it.option.value) }))
        put("exclude", JsonArray(state.filter { it.isExcluded() }.map { JsonPrimitive(it.option.value) }))
    }
}

internal fun List<JsonObject>.toFilterList(): FilterList = FilterList(mapNotNull { it.toFilter() })

private fun JsonObject.toFilter(): Filter<*>? {
    val key = text("key") ?: return null
    val type = text("type") ?: return null
    val label = text("label") ?: key
    val value = get("value")
    return when (type) {
        "Picker" -> PickerFilter(key, type, label, options(), (value as? JsonPrimitive)?.contentOrNull.orEmpty())
        "Text" -> TextFilter(key, type, label, (value as? JsonPrimitive)?.contentOrNull.orEmpty(), isList = false)
        "MultiText" -> TextFilter(key, type, label, value.texts().joinToString(), isList = true)
        "Switch" -> SwitchFilter(key, type, label, (value as? JsonPrimitive)?.booleanOrNull == true)
        "Checkbox" -> {
            val checked = value.texts()
            CheckBoxGroupFilter(key, type, label, options().map { CheckBoxOption(it, it.value in checked) })
        }
        "XCheckbox" -> {
            val included = (value as? JsonObject)?.get("include").texts()
            val excluded = (value as? JsonObject)?.get("exclude").texts()
            val options = options().map {
                val state = when (it.value) {
                    in included -> Filter.TriState.STATE_INCLUDE
                    in excluded -> Filter.TriState.STATE_EXCLUDE
                    else -> Filter.TriState.STATE_IGNORE
                }
                TriStateOption(it, state)
            }
            TriStateGroupFilter(key, type, label, options)
        }
        else -> null
    }
}

/** The filters as a plugin takes them: `{ genre: { type: "Picker", value: "action" } }`. */
internal fun FilterList.toPluginValues(): JsonObject = buildJsonObject {
    filterIsInstance<NovelFilter>().forEach { filter ->
        put(
            filter.key,
            buildJsonObject {
                put("type", filter.type)
                put("value", filter.pluginValue())
            },
        )
    }
}

private fun JsonObject.text(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull

private fun JsonObject.options(): List<FilterOption> = (get("options") as? JsonArray).orEmpty().map { option ->
    val value = option.jsonObject.text("value").orEmpty()
    FilterOption(label = option.jsonObject.text("label") ?: value, value = value)
}

private fun JsonElement?.texts(): List<String> = (this as? JsonArray).orEmpty().map { it.jsonPrimitive.content }
