package tachiyomi.core.common.i18n

import android.content.Context
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.Plural
import dev.icerock.moko.resources.desc.PluralFormatted
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.ResourceFormatted
import dev.icerock.moko.resources.desc.StringDesc

fun Context.stringResource(resource: StringResource): String {
    return StringDesc.Resource(resource).toString(this).fixed()
}

fun Context.stringResource(resource: StringResource, vararg args: Any): String {
    return StringDesc.ResourceFormatted(resource, *args).toString(this).fixed()
}

fun Context.pluralStringResource(resource: PluralsResource, count: Int): String {
    return StringDesc.Plural(resource, count).toString(this).fixed()
}

fun Context.pluralStringResource(resource: PluralsResource, count: Int, vararg args: Any): String {
    return StringDesc.PluralFormatted(resource, count, *args).toString(this).fixed()
}

// TODO: janky workaround for https://github.com/icerockdev/moko-resources/issues/337
private fun String.fixed() =
    this.replace("""\""", """"""").withLatinDigits()

/** Arabic locales format numbers with other digits than the plain ones the rest of the app shows. */
fun String.withLatinDigits(): String {
    if (none { it in ARABIC_INDIC_DIGITS || it in EXTENDED_ARABIC_INDIC_DIGITS }) return this
    return map { char ->
        when (char) {
            in ARABIC_INDIC_DIGITS -> '0' + (char - ARABIC_INDIC_DIGITS.first)
            in EXTENDED_ARABIC_INDIC_DIGITS -> '0' + (char - EXTENDED_ARABIC_INDIC_DIGITS.first)
            else -> char
        }
    }
        .joinToString("")
}

private val ARABIC_INDIC_DIGITS = '\u0660'..'\u0669'
private val EXTENDED_ARABIC_INDIC_DIGITS = '\u06F0'..'\u06F9'
