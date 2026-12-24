package eu.kanade.presentation.manga.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.util.formatChapterNumber
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.stringResource

/** The chapters whose number starts with [typed], the one with exactly that number first. */
fun findKuroChapters(chapters: List<Chapter>, typed: String): List<Chapter> {
    val number = typed.mapNotNull { char -> char.digitToIntOrNull()?.digitToChar() ?: '.'.takeIf { char in ".,٫" } }
        .joinToString("")
    if (number.isEmpty()) return emptyList()
    return chapters
        .filter { it.isRecognizedNumber && formatChapterNumber(it.chapterNumber).startsWith(number) }
        .sortedBy { it.chapterNumber }
}

/** Finds a chapter by its number and opens it. */
@Composable
fun KuroChapterFinder(
    chapters: List<Chapter>,
    onClickChapter: (Chapter) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val matches = remember(chapters, typed) { findKuroChapters(chapters, typed) }
    val focusRequester = remember { FocusRequester() }

    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        Column(modifier = Modifier.padding(vertical = 20.dp)) {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                singleLine = true,
                shape = CircleShape,
                placeholder = { Text(text = stringResource(MR.strings.kuro_chapter_find_hint)) },
                leadingIcon = { Icon(imageVector = MaterialSymbols.Rounded.Search, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { matches.firstOrNull()?.let(onClickChapter) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .focusRequester(focusRequester),
            )
            if (typed.isNotBlank() && matches.isEmpty()) {
                Text(
                    text = stringResource(MR.strings.kuro_chapter_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                items(matches, key = { it.id }) { chapter ->
                    FoundChapter(chapter = chapter, onClick = { onClickChapter(chapter) })
                }
            }
        }
    }
}

@Composable
private fun FoundChapter(chapter: Chapter, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .alpha(if (chapter.read) DISABLED_ALPHA else 1f),
    ) {
        Column {
            Text(
                text = stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapter.chapterNumber)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = listOf(chapter.name, chapter.scanlators.joinToString())
                    .filter { it.isNotBlank() }
                    .joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
