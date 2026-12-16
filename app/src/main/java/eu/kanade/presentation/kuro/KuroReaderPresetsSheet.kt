package eu.kanade.presentation.kuro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroReaderPreset
import eu.kanade.presentation.components.AdaptiveSheet
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Palette
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroReaderPresetsSheet(
    builtInPresets: List<KuroReaderPreset>,
    customPresets: List<KuroReaderPreset>,
    scanEnhance: Boolean,
    amoledInkInvert: Boolean,
    onToggleScanEnhance: (Boolean) -> Unit,
    onToggleAmoledInk: (Boolean) -> Unit,
    onResetVisualFilters: () -> Unit,
    onApplyPreset: (KuroReaderPreset, String) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var presetNameInput by remember { mutableStateOf("") }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KuroSheetDragHandle()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(MR.strings.kuro_reader_presets_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = scanEnhance,
                    onClick = { onToggleScanEnhance(!scanEnhance) },
                    label = {
                        Text(
                            text = stringResource(MR.strings.kuro_reader_scan_enhance),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = amoledInkInvert,
                    onClick = { onToggleAmoledInk(!amoledInkInvert) },
                    label = {
                        Text(
                            text = stringResource(MR.strings.kuro_reader_amoled_ink),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedButton(
                onClick = onResetVisualFilters,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Text(text = stringResource(MR.strings.kuro_reader_presets_reset_filters))
            }

            Text(
                text = stringResource(MR.strings.kuro_reader_presets_builtin),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 18.dp),
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                builtInPresets.forEach { preset ->
                    val label = localizedPresetTitle(preset)
                    KuroGlassCard(
                        onClick = { onApplyPreset(preset, label) },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            if (customPresets.isNotEmpty()) {
                Text(
                    text = stringResource(MR.strings.kuro_reader_presets_custom),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    customPresets.forEach { preset ->
                        KuroGlassCard(
                            onClick = { onApplyPreset(preset, preset.name) },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onDeleteCustomPreset(preset.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Delete,
                                        contentDescription = stringResource(MR.strings.action_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = stringResource(MR.strings.kuro_reader_preset_save_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 18.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text(stringResource(MR.strings.kuro_reader_preset_save_hint)) },
                    modifier = Modifier.weight(1f),
                )
                KuroGradientPillButton(
                    text = stringResource(MR.strings.kuro_reader_preset_save_action),
                    enabled = presetNameInput.isNotBlank(),
                    shimmer = false,
                    onClick = {
                        val trimmed = presetNameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onSaveCustomPreset(trimmed)
                            presetNameInput = ""
                        }
                    },
                    modifier = Modifier.width(124.dp),
                )
            }
        }
    }
}

@Composable
private fun localizedPresetTitle(preset: KuroReaderPreset): String = when (preset.id) {
    KuroReaderPreset.ID_MANGA_JP -> stringResource(MR.strings.kuro_reader_preset_manga_jp)
    KuroReaderPreset.ID_MANHWA -> stringResource(MR.strings.kuro_reader_preset_manhwa)
    KuroReaderPreset.ID_AMOLED_INK -> stringResource(MR.strings.kuro_reader_preset_amoled_ink)
    KuroReaderPreset.ID_SCAN_CLEANUP -> stringResource(MR.strings.kuro_reader_preset_scan_cleanup)
    KuroReaderPreset.ID_EYE_CARE -> stringResource(MR.strings.kuro_reader_preset_eye_care)
    else -> preset.name
}
