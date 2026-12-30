package tachiyomi.presentation.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled
import kotlin.math.abs

/**
 * A moon that waxes from its right side as [phase] goes from 0 to 1 and wanes back to dark as it goes on to 2.
 */
@Composable
fun Moon(
    phase: () -> Float,
    modifier: Modifier = Modifier,
    lit: Color = MaterialTheme.colorScheme.primary,
    dark: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        drawCircle(dark)
        val waning = phase() > 1f
        val lightShare = if (waning) 2f - phase() else phase()
        path.lightUp(size, lightShare.coerceIn(0f, 1f))
        scale(scaleX = if (waning) -1f else 1f, scaleY = 1f) { drawPath(path, lit) }
    }
}

/** Shades a round picture so that only the part a [Moon] in this [phase] would light up stays bright. */
fun Modifier.moonShade(phase: Float): Modifier = drawWithCache {
    val litPart = Path().apply { lightUp(size, phase.coerceIn(0f, 1f)) }
    val disc = Path().apply { addOval(Rect(center = size.center, radius = size.minDimension / 2)) }
    val shadedPart = Path.combine(PathOperation.Difference, disc, litPart)
    onDrawWithContent {
        drawContent()
        drawPath(shadedPart, Color.Black.copy(alpha = 0.72f))
    }
}

private fun Path.lightUp(size: Size, lightShare: Float) {
    reset()
    if (lightShare == 0f) return
    val disc = Rect(center = size.center, radius = size.minDimension / 2)
    val shadowEdgeRadius = disc.width / 2 * abs(1f - 2f * lightShare)
    val shadowEdge = Rect(
        left = disc.center.x - shadowEdgeRadius,
        top = disc.top,
        right = disc.center.x + shadowEdgeRadius,
        bottom = disc.bottom,
    )
    arcTo(disc, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = true)
    val edgeSweep = if (lightShare < 0.5f) -180f else 180f
    arcTo(shadowEdge, startAngleDegrees = 90f, sweepAngleDegrees = edgeSweep, forceMoveTo = false)
    close()
}

/** Shows that something loads with a moon going through its phases. */
@Composable
fun MoonLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    if (!LocalKuroMotionEnabled.current) {
        CircularProgressIndicator(modifier = modifier.size(size))
        return
    }
    val transition = rememberInfiniteTransition(label = "moon_loading")
    val phase by transition.animateFloat(
        initialValue = FIRST_PHASE,
        targetValue = FIRST_PHASE + 2f,
        animationSpec = infiniteRepeatable(tween(PHASES_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "moon_phase",
    )
    Moon(phase = { phase % 2f }, modifier = modifier.size(size).progressSemantics())
}

/** A crescent for pages with nothing to show, which waxes when it appears. */
@Composable
internal fun CrescentMoon(modifier: Modifier = Modifier) {
    val hasMotion = LocalKuroMotionEnabled.current
    val phase = remember { Animatable(if (hasMotion) 0f else CRESCENT_PHASE) }
    LaunchedEffect(phase) {
        phase.animateTo(CRESCENT_PHASE, tween(CRESCENT_MILLIS, easing = FastOutSlowInEasing))
    }
    Moon(phase = { phase.value }, modifier = modifier)
}

private const val PHASES_MILLIS = 1800

// A dark disc alone would look like nothing happens on a short wait
private const val FIRST_PHASE = 0.3f
private const val CRESCENT_PHASE = 0.28f
private const val CRESCENT_MILLIS = 700

@PreviewLightDark
@Composable
private fun MoonPreview() {
    Row {
        listOf(0f, 0.28f, 0.5f, 0.75f, 1f, 1.5f).forEach { phase ->
            Moon(phase = { phase }, modifier = Modifier.size(48.dp))
        }
    }
}
