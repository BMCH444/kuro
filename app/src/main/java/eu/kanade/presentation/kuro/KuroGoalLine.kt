package eu.kanade.presentation.kuro

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled

/**
 * The day's reading as a line that ends at a moon, which lights up once the goal is met. It fills when [started]
 * turns true.
 */
@Composable
fun KuroGoalLine(
    chaptersRead: Int,
    target: Int,
    modifier: Modifier = Modifier,
    started: Boolean = true,
) {
    val hasMotion = LocalKuroMotionEnabled.current
    val goalShare = (chaptersRead.toFloat() / target).coerceIn(0f, 1f)
    val shownShare by animateFloatAsState(
        targetValue = if (started) goalShare else 0f,
        animationSpec = if (hasMotion) tween(FILL_MILLIS, easing = FastOutSlowInEasing) else snap(),
        label = "goal_fill",
    )
    val moonLight by animateFloatAsState(
        targetValue = if (shownShare >= 1f) 1f else 0f,
        animationSpec = if (hasMotion) spring(dampingRatio = 0.45f, stiffness = 220f) else snap(),
        label = "goal_moon",
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinearProgressIndicator(
            progress = { shownShare },
            drawStopIndicator = {},
            modifier = Modifier
                .weight(1f)
                .height(5.dp),
        )
        Moon(
            phase = { moonLight.coerceIn(0f, 1f) },
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    val scale = (0.75f + 0.25f * moonLight).coerceAtMost(1f)
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

private const val FILL_MILLIS = 800
