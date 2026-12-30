package eu.kanade.presentation.reader

import androidx.annotation.ColorInt
import androidx.annotation.IntRange
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.abs
import kotlin.time.Duration.Companion.minutes

/** Whether it is between 21:00 and 7:00, looked at again each minute. */
@Composable
fun isNightNow(): Boolean {
    val isNight by produceState(isNight(LocalTime.now())) {
        while (true) {
            delay(1.minutes)
            value = isNight(LocalTime.now())
        }
    }
    return isNight
}

private fun isNight(time: LocalTime): Boolean = time.hour >= 21 || time.hour < 7

@Composable
fun ReaderContentOverlay(
    @IntRange(from = -100, to = 100) brightness: Int,
    @ColorInt color: Int?,
    colorBlendMode: BlendMode?,
    modifier: Modifier = Modifier,
    @IntRange(from = 0, to = 100) warmthLevel: Int = 0,
) {
    if (brightness < 0) {
        val brightnessAlpha = remember(brightness) {
            abs(brightness) / 100f
        }

        Canvas(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = brightnessAlpha
                },
        ) {
            drawRect(Color.Black)
        }
    }

    if (color != null) {
        Canvas(
            modifier = modifier
                .fillMaxSize(),
        ) {
            drawRect(
                color = Color(color),
                blendMode = colorBlendMode ?: BlendMode.SrcOver,
            )
        }
    }

    if (warmthLevel > 0) {
        val warmthAlpha = remember(warmthLevel) {
            (warmthLevel.coerceIn(0, 100) / 100f) * 0.35f
        }
        Canvas(
            modifier = modifier
                .fillMaxSize(),
        ) {
            drawRect(
                color = Color(0xFFFFB74D).copy(alpha = warmthAlpha),
                blendMode = BlendMode.SrcOver,
            )
        }
    }
}
