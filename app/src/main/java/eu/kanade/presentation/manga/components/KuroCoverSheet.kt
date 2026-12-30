package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal

@Composable
fun KuroCoverSheet(
    manga: Manga,
    isCustomCover: Boolean,
    onChoosePicture: () -> Unit,
    onRestoreOriginal: () -> Unit,
    onAddToLibrary: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val canChange = manga.favorite || manga.isLocal()
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MangaCover.Book(
                data = manga.asMangaCover(),
                modifier = Modifier.width(112.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(MR.strings.kuro_cover_change),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(
                        if (canChange) MR.strings.kuro_cover_change_hint else MR.strings.kuro_cover_needs_library,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (canChange) {
                    Button(onClick = onChoosePicture, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(MR.strings.kuro_picture_choose))
                    }
                    if (isCustomCover) {
                        OutlinedButton(onClick = onRestoreOriginal, modifier = Modifier.fillMaxWidth()) {
                            Text(text = stringResource(MR.strings.kuro_cover_restore))
                        }
                    }
                } else {
                    Button(onClick = onAddToLibrary, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(MR.strings.add_to_library))
                    }
                }
            }
        }
    }
}
