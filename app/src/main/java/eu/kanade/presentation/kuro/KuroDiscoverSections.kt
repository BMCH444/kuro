package eu.kanade.presentation.kuro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroCanonicalGenre
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun KuroDiscoverGenres(
    genres: List<KuroCanonicalGenre>,
    onOpenGenre: (String) -> Unit,
    onOpenAll: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(MR.strings.kuro_genre_everywhere),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenAll) {
                Text(text = stringResource(MR.strings.all))
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(genres.take(DISCOVER_GENRES), key = { it.id }) { genre ->
                KuroGenreTile(
                    genre = genre,
                    onClick = { onOpenGenre(genre.id) },
                    modifier = Modifier.width(136.dp),
                )
            }
        }
    }
}

private const val DISCOVER_GENRES = 8

@Composable
fun KuroSourceUpdatesCard(
    count: Int,
    isUpdating: Boolean,
    onUpdateAll: () -> Unit,
) {
    KuroGlassCard(highlightBorder = true) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = pluralStringResource(MR.plurals.update_check_notification_ext_updates, count, count),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(12.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                TextButton(onClick = onUpdateAll) {
                    Text(text = stringResource(MR.strings.ext_update_all))
                }
            }
        }
    }
}

@Composable
fun KuroDiscoverMessage(
    text: String,
    onRetry: () -> Unit,
    onOpenWebView: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry) {
                Text(text = stringResource(MR.strings.action_retry))
            }
            if (onOpenWebView != null) {
                OutlinedButton(onClick = onOpenWebView) {
                    Text(text = stringResource(MR.strings.action_open_in_web_view))
                }
            }
        }
    }
}
