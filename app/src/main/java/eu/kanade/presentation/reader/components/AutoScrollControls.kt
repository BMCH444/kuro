package eu.kanade.presentation.reader.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.kuroSpringPress
import eu.kanade.presentation.kuro.rememberKuroGlassBorderBrush
import eu.kanade.presentation.theme.LocalKuroCinematicUi
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Remove
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import mihon.presentation.core.util.isTabletUi
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Buttons to speed up, start and slow down scrolling or turning pages on their own, above the chapter navigator.
 */
@Composable
fun AutoScrollControls(
    onFaster: () -> Unit,
    onStart: () -> Unit,
    onSlower: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Match with the chapter navigator
    val horizontalPadding = if (isTabletUi()) 24.dp else 8.dp
    if (!LocalKuroCinematicUi.current) {
        val backgroundColor = MaterialTheme.colorScheme
            .surfaceColorAtElevation(3.dp)
            .copy(alpha = if (isSystemInDarkTheme()) 0.9f else 0.95f)
        val buttonColor = IconButtonDefaults.filledIconButtonColors(containerColor = backgroundColor)

        Column(modifier = modifier.padding(horizontal = horizontalPadding)) {
            FilledIconButton(onClick = onFaster, colors = buttonColor) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Add,
                    contentDescription = stringResource(MR.strings.action_auto_scroll_faster),
                )
            }
            FilledIconButton(onClick = onStart, colors = buttonColor) {
                Icon(
                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                    contentDescription = stringResource(MR.strings.action_start_auto_scroll),
                )
            }
            FilledIconButton(onClick = onSlower, colors = buttonColor) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Remove,
                    contentDescription = stringResource(MR.strings.action_auto_scroll_slower),
                )
            }
        }
        return
    }

    val glassColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (isSystemInDarkTheme()) 0.90f else 0.95f,
    )
    Surface(
        modifier = modifier.padding(horizontal = horizontalPadding),
        shape = RoundedCornerShape(24.dp),
        color = glassColor,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, rememberKuroGlassBorderBrush()),
    ) {
        Column(
            modifier = Modifier.padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KuroAutoScrollCapsuleButton(
                onClick = onFaster,
                icon = MaterialSymbols.Rounded.Add,
                contentDescription = stringResource(MR.strings.action_auto_scroll_faster),
                highlighted = false,
            )
            KuroAutoScrollCapsuleButton(
                onClick = onStart,
                icon = MaterialSymbols.RoundedFilled.PlayArrow,
                contentDescription = stringResource(MR.strings.action_start_auto_scroll),
                highlighted = true,
            )
            KuroAutoScrollCapsuleButton(
                onClick = onSlower,
                icon = MaterialSymbols.Rounded.Remove,
                contentDescription = stringResource(MR.strings.action_auto_scroll_slower),
                highlighted = false,
            )
        }
    }
}

@Composable
private fun KuroAutoScrollCapsuleButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val iconTint = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier
            .size(40.dp)
            .kuroSpringPress(interactionSource = interactionSource, pressedScale = 0.88f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClickLabel = contentDescription,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        shape = CircleShape,
        color = containerColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
            )
        }
    }
}

@Preview
@Composable
private fun AutoScrollControlsPreview() {
    TachiyomiPreviewTheme {
        AutoScrollControls(onFaster = {}, onStart = {}, onSlower = {})
    }
}
