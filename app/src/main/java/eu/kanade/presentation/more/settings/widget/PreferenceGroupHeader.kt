package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.KuroSectionDividerHeader

@Composable
fun PreferenceGroupHeader(title: String, highlighted: Boolean = false) {
    KuroSectionDividerHeader(
        text = title,
        modifier = Modifier
            .highlightBackground(highlighted)
            .padding(top = 6.dp),
    )
}
