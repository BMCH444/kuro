package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.kuro.KuroSheetDragHandle
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences.Companion.ColorFilterMode
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsViewModel
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.SwitchItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

private val pageColours: List<Pair<StringResource, (ReaderPreferences) -> Preference<Boolean>>> = listOf(
    MR.strings.kuro_reader_amoled_ink to ReaderPreferences::kuroAmoledInkInvert,
    MR.strings.kuro_reader_scan_enhance to ReaderPreferences::kuroScanEnhance,
    MR.strings.pref_grayscale to ReaderPreferences::grayscale,
    MR.strings.pref_inverted_colors to ReaderPreferences::invertedColors,
)

/** Everything that changes how the page is lit and coloured, over an undimmed page to see it change. */
@Composable
fun ReaderLightSheet(
    onDismissRequest: () -> Unit,
    onHideMenus: () -> Unit,
    viewModel: ReaderSettingsViewModel,
) {
    BoxWithConstraints {
        AdaptiveSheet(
            onDismissRequest = onDismissRequest,
            modifier = Modifier.heightIn(max = maxHeight * 0.55f),
        ) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            LaunchedEffect(window) {
                window?.setDimAmount(0f)
                onHideMenus()
            }
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
            ) {
                KuroSheetDragHandle()
                LightSettings(viewModel)
            }
        }
    }
}

@Composable
private fun LightSettings(viewModel: ReaderSettingsViewModel) {
    val customBrightness by viewModel.preferences.customBrightness.collectAsState()
    val customBrightnessValue by viewModel.preferences.customBrightnessValue.collectAsState()
    val brightness = if (customBrightness) customBrightnessValue else 0
    // Above 0 it is the screen's own brightness, and below it the page is darkened under the lowest the screen has
    SliderItem(
        value = brightness,
        valueRange = -75..100,
        steps = 0,
        label = stringResource(MR.strings.kuro_light_brightness),
        valueString = if (brightness == 0) stringResource(MR.strings.kuro_light_system) else brightness.toString(),
        onChange = {
            viewModel.preferences.customBrightnessValue.set(it)
            viewModel.preferences.customBrightness.set(it != 0)
        },
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    val screenWarmth by viewModel.preferences.kuroScreenWarmth.collectAsState()
    val warmthLevel by viewModel.preferences.kuroScreenWarmthLevel.collectAsState()
    val warmth = if (screenWarmth) warmthLevel else 0
    SliderItem(
        value = warmth,
        valueRange = 0..100,
        steps = 0,
        label = stringResource(MR.strings.kuro_light_warmth),
        valueString = if (warmth == 0) stringResource(MR.strings.off) else "$warmth%",
        onChange = {
            viewModel.preferences.kuroScreenWarmthLevel.set(it)
            viewModel.preferences.kuroScreenWarmth.set(it != 0)
        },
        pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
    if (warmth > 0) {
        SwitchItem(
            label = stringResource(MR.strings.kuro_light_only_at_night),
            pref = viewModel.preferences.kuroWarmthOnlyAtNight,
        )
    }

    SettingsChipRow(MR.strings.kuro_reader_page_colours) {
        pageColours.forEach { (labelRes, preference) ->
            val pref = preference(viewModel.preferences)
            val isSelected by pref.collectAsState()
            FilterChip(
                selected = isSelected,
                onClick = {
                    pref.set(!isSelected)
                    // Both turn the page dark, so together they would undo each other
                    if (!isSelected && pref == viewModel.preferences.kuroAmoledInkInvert) {
                        viewModel.preferences.invertedColors.set(false)
                    } else if (!isSelected && pref == viewModel.preferences.invertedColors) {
                        viewModel.preferences.kuroAmoledInkInvert.set(false)
                    }
                },
                label = { Text(stringResource(labelRes)) },
            )
        }
    }

    val colorFilter by viewModel.preferences.colorFilter.collectAsState()
    SwitchItem(
        label = stringResource(MR.strings.pref_custom_color_filter),
        pref = viewModel.preferences.colorFilter,
    )
    if (colorFilter) {
        val colorFilterValue by viewModel.preferences.colorFilterValue.collectAsState()
        SliderItem(
            value = colorFilterValue.red,
            valueRange = 0..255,
            steps = 0,
            label = stringResource(MR.strings.color_filter_r_value),
            onChange = { newRValue ->
                viewModel.preferences.colorFilterValue.getAndSet {
                    getColorValue(it, newRValue, RED_MASK, 16)
                }
            },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        SliderItem(
            value = colorFilterValue.green,
            valueRange = 0..255,
            steps = 0,
            label = stringResource(MR.strings.color_filter_g_value),
            onChange = { newGValue ->
                viewModel.preferences.colorFilterValue.getAndSet {
                    getColorValue(it, newGValue, GREEN_MASK, 8)
                }
            },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        SliderItem(
            value = colorFilterValue.blue,
            valueRange = 0..255,
            steps = 0,
            label = stringResource(MR.strings.color_filter_b_value),
            onChange = { newBValue ->
                viewModel.preferences.colorFilterValue.getAndSet {
                    getColorValue(it, newBValue, BLUE_MASK, 0)
                }
            },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        SliderItem(
            value = colorFilterValue.alpha,
            valueRange = 0..255,
            steps = 0,
            label = stringResource(MR.strings.color_filter_a_value),
            onChange = { newAValue ->
                viewModel.preferences.colorFilterValue.getAndSet {
                    getColorValue(it, newAValue, ALPHA_MASK, 24)
                }
            },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )

        val colorFilterMode by viewModel.preferences.colorFilterMode.collectAsState()
        SettingsChipRow(MR.strings.pref_color_filter_mode) {
            ColorFilterMode.forEachIndexed { index, it ->
                FilterChip(
                    selected = colorFilterMode == index,
                    onClick = { viewModel.preferences.colorFilterMode.set(index) },
                    label = { Text(stringResource(it.first)) },
                )
            }
        }
    }
}

private fun getColorValue(currentColor: Int, color: Int, mask: Long, bitShift: Int): Int {
    return (color shl bitShift) or (currentColor and mask.inv().toInt())
}
private const val ALPHA_MASK: Long = 0xFF000000
private const val RED_MASK: Long = 0x00FF0000
private const val GREEN_MASK: Long = 0x0000FF00
private const val BLUE_MASK: Long = 0x000000FF
