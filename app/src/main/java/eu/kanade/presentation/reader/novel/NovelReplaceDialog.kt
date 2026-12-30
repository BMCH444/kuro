package eu.kanade.presentation.reader.novel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Changes a word, such as a badly translated name, in every novel. Offers the words of [selectedText]. */
@Composable
internal fun NovelReplaceDialog(
    selectedText: String,
    onConfirm: (original: String, replacement: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var original by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    val words = remember(selectedText) {
        selectedText.split(Regex("\\s+"))
            .map { word -> word.trim { !it.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(MR.strings.kuro_novel_replace_word)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (words.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        words.forEach { word ->
                            // A name can be more than one word, so they add up
                            SuggestionChip(
                                onClick = { original = "$original $word".trim() },
                                label = { Text(word) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = original,
                    onValueChange = { original = it },
                    label = { Text(stringResource(MR.strings.kuro_novel_word_original)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it },
                    label = { Text(stringResource(MR.strings.kuro_novel_word_replacement)) },
                    supportingText = { Text(stringResource(MR.strings.kuro_novel_word_replacement_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(original, replacement) }, enabled = original.isNotBlank()) {
                Text(stringResource(MR.strings.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}
