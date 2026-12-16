package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.KuroSectionDividerHeader
import eu.kanade.presentation.theme.LocalKuroCinematicUi

@Composable
fun PreferenceGroupHeader(title: String, highlighted: Boolean = false) {
    if (LocalKuroCinematicUi.current) {
        KuroSectionDividerHeader(
            text = title,
            modifier = Modifier
                .highlightBackground(highlighted)
                .padding(top = 6.dp),
        )
        return
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .highlightBackground(highlighted)
            .padding(bottom = 8.dp, top = 14.dp),
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(horizontal = PrefsHorizontalPadding),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
