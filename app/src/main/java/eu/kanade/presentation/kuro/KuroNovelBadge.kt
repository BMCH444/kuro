package eu.kanade.presentation.kuro

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tachiyomi.domain.source.model.isNovelSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Tells a novel from a comic where both are shown together. */
@Composable
fun KuroNovelBadge(sourceId: Long, modifier: Modifier = Modifier) {
    if (!isNovelSource(sourceId)) return
    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(MR.strings.kuro_novel_badge),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
