package eu.kanade.presentation.reader

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroReleaseBucket
import eu.kanade.domain.kuro.KuroReleaseRadarEngine
import eu.kanade.presentation.util.expectedDayText
import eu.kanade.tachiyomi.data.library.LibraryUpdateWorker
import eu.kanade.tachiyomi.ui.main.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.app.di.AppGraph
import mihon.app.di.appGraph
import tachiyomi.core.common.Constants
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.MangaStatus
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.i18n.stringResource

/** The end of the last chapter there is, in both readers: when the next is likely, and a way to be told of it. */
@Composable
fun LastChapterPage(chapter: Chapter, modifier: Modifier = Modifier, buttonModifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val whatsNext by produceState<WhatsNext?>(null, chapter.id) {
        value = withContext(Dispatchers.IO) { context.appGraph.findWhatsNext(chapter.mangaId) }
    }
    var isNotified by remember(whatsNext) { mutableStateOf(whatsNext?.isNotified == true) }

    Column(
        modifier = modifier.widthIn(max = 460.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Moon(phase = { 1f }, modifier = Modifier.padding(bottom = 12.dp).size(112.dp))
        val next = whatsNext ?: return@Column
        Text(
            text = stringResource(
                if (next.isFinished) MR.strings.kuro_last_chapter_of_finished else MR.strings.kuro_last_chapter,
            ),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        val expectedAt = next.expectedAt
        Text(
            text = if (expectedAt != null) {
                stringResource(
                    MR.strings.kuro_last_chapter_expected,
                    chapterLabel(chapter),
                    expectedDayText(expectedAt),
                )
            } else {
                chapterLabel(chapter)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!next.isFinished) {
            if (isNotified) {
                Text(
                    text = stringResource(MR.strings.kuro_last_chapter_will_notify),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            context.notifyOfNewChapters(chapter.mangaId)
                            isNotified = true
                        }
                    },
                    modifier = buttonModifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(text = stringResource(MR.strings.kuro_last_chapter_notify))
                }
            }
        }
        TextButton(onClick = { context.openLibrary() }, modifier = buttonModifier) {
            Text(text = stringResource(MR.strings.kuro_last_chapter_library))
        }
    }
}

private class WhatsNext(val isFinished: Boolean, val expectedAt: Long?, val isNotified: Boolean)

private suspend fun AppGraph.findWhatsNext(mangaId: Long): WhatsNext {
    val libraryManga = getLibraryManga.await().find { it.id == mangaId }
    val status = (libraryManga?.manga ?: getManga.await(mangaId))?.status
    val expected = libraryManga
        ?.let { KuroReleaseRadarEngine.predictForManga(it, getChaptersByMangaId.await(mangaId)) }
        ?.takeIf { it.daysUntilNext >= 0 && it.bucket != KuroReleaseBucket.IRREGULAR }
    return WhatsNext(
        isFinished = status == MangaStatus.Completed || status == MangaStatus.Cancelled,
        expectedAt = expected?.predictedNextEpochMillis,
        isNotified = libraryManga != null && libraryPreferences.autoUpdateInterval.get() > 0,
    )
}

/** New chapters are looked for in the library only, and only when it updates itself. */
private suspend fun Context.notifyOfNewChapters(mangaId: Long) {
    withContext(Dispatchers.IO) {
        val manga = appGraph.getManga.await(mangaId)
        if (manga?.favorite == false) appGraph.updateManga.awaitUpdateFavorite(mangaId, favorite = true)
        val updateInterval = appGraph.libraryPreferences.autoUpdateInterval
        if (updateInterval.get() == 0) {
            updateInterval.set(HOURS_IN_DAY)
            LibraryUpdateWorker.setupTask(applicationContext, HOURS_IN_DAY)
        }
    }
}

private fun Context.openLibrary() {
    val intent = Intent(this, MainActivity::class.java).apply {
        action = Constants.SHORTCUT_LIBRARY
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    startActivity(intent)
}

private const val HOURS_IN_DAY = 24
