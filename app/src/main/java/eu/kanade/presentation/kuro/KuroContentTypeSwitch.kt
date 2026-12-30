package eu.kanade.presentation.kuro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroContentType
import tachiyomi.presentation.core.i18n.stringResource

/** Moves between the comics and the novels of the app. Stands where the title of the page would. */
@Composable
fun KuroContentTypeSwitch(
    selected: KuroContentType,
    onSelect: (KuroContentType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KuroContentType.entries.forEach { type ->
            val isSelected = type == selected
            val alpha by animateFloatAsState(if (isSelected) 1f else UNSELECTED_ALPHA, label = "content_type")
            Text(
                text = stringResource(type.titleRes),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier
                    .graphicsLayer { this.alpha = alpha }
                    .selectable(
                        selected = isSelected,
                        interactionSource = null,
                        indication = null,
                        role = Role.Tab,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(type)
                        },
                    )
                    .padding(vertical = 8.dp),
            )
        }
    }
}

private const val UNSELECTED_ALPHA = 0.38f
