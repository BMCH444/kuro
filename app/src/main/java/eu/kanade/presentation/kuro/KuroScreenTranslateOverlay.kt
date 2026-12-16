package eu.kanade.presentation.kuro

import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroSnippetTranslation
import eu.kanade.tachiyomi.R
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.ContentCopy
import mihon.icons.materialsymbols.rounded.Error
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Settings
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun KuroFloatingTranslateFab(
    onClickSnip: () -> Unit,
    onLongClickSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 78.dp)
            .size(46.dp)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClickSnip,
                onLongClick = onLongClickSettings,
            ),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_kuro_translate),
                contentDescription = stringResource(MR.strings.kuro_ai_snip_action),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun KuroRegionSelectionOverlay(
    onRegionCaptured: (Rect) -> Unit,
    onOpenSettings: () -> Unit,
    onCancel: () -> Unit,
) {
    val density = LocalDensity.current
    val minDragPx = with(density) { 12.dp.toPx() }
    val snapMinBoxPx = with(density) { 48.dp.toPx() }
    val primaryColor = MaterialTheme.colorScheme.primary

    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(Size.Zero) }
    var isCapturing by remember { mutableStateOf(false) }
    var pendingCaptureRect by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(pendingCaptureRect) {
        val rect = pendingCaptureRect ?: return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        pendingCaptureRect = null
        onRegionCaptured(rect)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                windowOrigin = coords.positionInWindow()
                boxSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            }
            .pointerInput(isCapturing) {
                if (isCapturing) return@pointerInput
                detectDragGestures(
                    onDragStart = { start ->
                        dragStart = start
                        dragCurrent = start
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragCurrent = change.position
                    },
                    onDragCancel = {
                        dragStart = null
                        dragCurrent = null
                    },
                    onDragEnd = {
                        val s = dragStart
                        val e = dragCurrent
                        dragStart = null
                        dragCurrent = null
                        if (s == null || e == null) return@detectDragGestures
                        val rawW = abs(e.x - s.x)
                        val rawH = abs(e.y - s.y)
                        if (rawW < minDragPx && rawH < minDragPx) {
                            return@detectDragGestures
                        }

                        var left = min(s.x, e.x)
                        var top = min(s.y, e.y)
                        var right = max(s.x, e.x)
                        var bottom = max(s.y, e.y)

                        if (right - left < snapMinBoxPx) {
                            val pad = (snapMinBoxPx - (right - left)) / 2f
                            left = (left - pad).coerceAtLeast(0f)
                            right = (right + pad).coerceAtMost(boxSize.width)
                        }
                        if (bottom - top < snapMinBoxPx) {
                            val pad = (snapMinBoxPx - (bottom - top)) / 2f
                            top = (top - pad).coerceAtLeast(0f)
                            bottom = (bottom + pad).coerceAtMost(boxSize.height)
                        }

                        val winRect = Rect(
                            (windowOrigin.x + left).roundToInt(),
                            (windowOrigin.y + top).roundToInt(),
                            (windowOrigin.x + right).roundToInt(),
                            (windowOrigin.y + bottom).roundToInt(),
                        )
                        isCapturing = true
                        pendingCaptureRect = winRect
                    },
                )
            },
    ) {
        if (!isCapturing) {
            BackHandler(onBack = onCancel)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            ) {
                drawRect(color = Color.Black.copy(alpha = 0.42f))
                val s = dragStart
                val e = dragCurrent
                if (s != null && e != null) {
                    val left = min(s.x, e.x)
                    val top = min(s.y, e.y)
                    val w = abs(e.x - s.x).coerceAtLeast(2f)
                    val h = abs(e.y - s.y).coerceAtLeast(2f)
                    drawRect(
                        color = Color.Transparent,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        blendMode = BlendMode.Clear,
                    )
                    drawRect(
                        color = primaryColor,
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp, start = 16.dp, end = 16.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_kuro_translate),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(MR.strings.kuro_ai_drag_to_select),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Settings,
                            contentDescription = stringResource(MR.strings.action_settings),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Close,
                            contentDescription = stringResource(MR.strings.action_close),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KuroTranslationResultPopup(
    isTranslating: Boolean,
    result: KuroSnippetTranslation?,
    error: String?,
    canRetranslate: Boolean,
    onCopyText: (String) -> Unit,
    onSnipAgain: () -> Unit,
    onRetranslate: () -> Unit,
    onOpenConfig: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!isTranslating && result == null && error == null) return

    BackHandler(onBack = onDismiss)

    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_kuro_translate),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(MR.strings.kuro_ai_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Close,
                            contentDescription = stringResource(MR.strings.action_close),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                when {
                    isTranslating -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(MR.strings.kuro_ai_translating_snippet),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    error != null -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Error,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenConfig,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(MR.strings.kuro_ai_configure_key_action))
                            }
                            if (canRetranslate) {
                                Button(
                                    onClick = onRetranslate,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(MR.strings.action_retry))
                                }
                            }
                        }
                    }

                    result != null -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val dir = if (result.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                                    Text(
                                        text = result.translatedText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                IconButton(
                                    onClick = { onCopyText(result.translatedText) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.ContentCopy,
                                        contentDescription = stringResource(MR.strings.action_copy_to_clipboard),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        if (result.originalText.isNotBlank()) {
                            Text(
                                text = result.originalText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onCopyText(result.originalText) }
                                    .padding(horizontal = 4.dp),
                            )
                        }

                        if (result.vocabulary.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                text = stringResource(MR.strings.kuro_ai_vocab_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                result.vocabulary.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = item.word,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(0.42f, fill = false),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = item.meaning,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onSnipAgain,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(MR.strings.kuro_ai_snip_again))
                            }
                            if (canRetranslate) {
                                OutlinedButton(onClick = onRetranslate) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Refresh,
                                        contentDescription = stringResource(MR.strings.kuro_ai_retranslate_snippet),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(MR.strings.action_close))
                            }
                        }
                    }
                }
            }
        }
    }
}
