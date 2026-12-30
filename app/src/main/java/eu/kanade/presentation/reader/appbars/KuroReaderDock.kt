package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.kuro.GlassBackdrop
import eu.kanade.presentation.kuro.glass
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.SkipNext
import mihon.icons.materialsymbols.rounded.SkipPrevious
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.components.material.Slider
import tachiyomi.presentation.core.i18n.stringResource

class DockAction(val label: StringResource, val icon: ImageVector, val onClick: () -> Unit)

/** The bar at the bottom of both readers: the way through the chapter in [slider], over what is used most. */
@Composable
fun KuroReaderDock(
    actions: List<DockAction>,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    slider: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .glass(backdrop, RoundedCornerShape(30.dp))
            // Or a tap between the buttons would reach the page
            .pointerInput(Unit) {}
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        slider?.invoke()
        Row {
            actions.forEach { DockButton(it) }
        }
    }
}

@Composable
private fun RowScope.DockButton(action: DockAction) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = action.onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(imageVector = action.icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Text(
            text = stringResource(action.label),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The way through a chapter, from [valueRange]'s start to its end in the direction it is read, between the buttons
 * for the chapters on either side. Its moon waxes with what is read. [onDrag] tells where the finger is, null once
 * it is lifted, and [onSeek] where it was lifted.
 */
@Composable
fun KuroChapterSlider(
    value: Int,
    valueRange: IntRange,
    isRtl: Boolean,
    onDrag: (Int?) -> Unit,
    onSeek: (Int) -> Unit,
    onPreviousChapter: (() -> Unit)?,
    onNextChapter: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()
    var target by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(target) {
        onDrag(target)
        if (isDragged) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val shown = (target ?: value).coerceIn(valueRange)

    val direction = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            SkipButton(MaterialSymbols.Rounded.SkipPrevious, MR.strings.action_previous_chapter, onPreviousChapter)
            Slider(
                value = shown,
                onValueChange = { target = it },
                modifier = Modifier.weight(1f),
                enabled = !valueRange.isEmpty() && valueRange.first != valueRange.last,
                valueRange = valueRange,
                steps = 0,
                onValueChangeFinished = {
                    target?.let(onSeek)
                    target = null
                },
                interactionSource = interactionSource,
                thumb = {
                    val length = (valueRange.last - valueRange.first).coerceAtLeast(1)
                    Moon(
                        phase = { (shown - valueRange.first) / length.toFloat() },
                        modifier = Modifier.size(26.dp),
                    )
                },
            )
            SkipButton(MaterialSymbols.Rounded.SkipNext, MR.strings.action_next_chapter, onNextChapter)
        }
    }
}

@Composable
private fun SkipButton(icon: ImageVector, label: StringResource, onClick: (() -> Unit)?) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    IconButton(onClick = { onClick?.invoke() }, enabled = onClick != null) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(label),
            modifier = Modifier.scale(scaleX = if (isRtl) -1f else 1f, scaleY = 1f),
        )
    }
}
