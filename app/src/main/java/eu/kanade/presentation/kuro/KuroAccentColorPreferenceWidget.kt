package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.widget.PrefsHorizontalPadding
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

private val KuroAccentPresets = listOf(
    0xFFA855F7.toInt(),
    0xFF7C3AED.toInt(),
    0xFFEC4899.toInt(),
    0xFFEF4444.toInt(),
    0xFFF59E0B.toInt(),
    0xFF10B981.toInt(),
    0xFF06B6D4.toInt(),
    0xFF3B82F6.toInt(),
    0xFF6366F1.toInt(),
    0xFFF43F5E.toInt(),
    0xFF14B8A6.toInt(),
    0xFF64748B.toInt(),
)

@Composable
internal fun KuroAccentColorPreferenceWidget(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hexInput by remember(selectedColor) {
        mutableStateOf(formatHexColor(selectedColor))
    }

    LaunchedEffect(selectedColor) {
        hexInput = formatHexColor(selectedColor)
    }

    val parsedColor = remember(hexInput) { parseHexColor(hexInput) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = PrefsHorizontalPadding)) {
            Text(
                text = stringResource(MR.strings.kuro_custom_accent_color),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(MR.strings.kuro_custom_accent_color_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = PrefsHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(KuroAccentPresets, key = { it }) { preset ->
                val isSelected = preset == selectedColor
                val swatchColor = Color(preset)
                val checkTint = if (swatchColor.luminance() > 0.5f) Color.Black else Color.White

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        )
                        .clickable { onColorSelected(preset) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Check,
                            contentDescription = stringResource(MR.strings.selected),
                            tint = checkTint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PrefsHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { value ->
                    if (value.length <= 9) {
                        hexInput = value.uppercase()
                    }
                },
                label = { Text(stringResource(MR.strings.kuro_custom_hex_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { parsedColor?.let(onColorSelected) },
                enabled = parsedColor != null && parsedColor != selectedColor,
            ) {
                Text(stringResource(MR.strings.kuro_apply))
            }
        }
    }
}

private fun formatHexColor(argb: Int): String {
    return "#%06X".format(argb and 0xFFFFFF)
}

private fun parseHexColor(input: String): Int? {
    val clean = input.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toIntOrNull(16) ?: return null
    return (0xFF shl 24) or rgb
}
