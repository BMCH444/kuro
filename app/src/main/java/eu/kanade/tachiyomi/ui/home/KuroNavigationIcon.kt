package eu.kanade.tachiyomi.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.LocalKuroLogo
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled

/**
 * The icons of the tabs, drawn on a 24 by 24 grid. When selected, [body] is filled, [hole] is cut out of it and the
 * moon of the logo rises behind it.
 */
enum class KuroNavigationIcon(
    private val outline: String,
    private val body: String,
    private val hole: String?,
    private val isHoleFilled: Boolean,
) {
    HOME(
        outline = "M4,11.1c0,-0.7 0.3,-1.3 0.8,-1.7l5.7,-4.7c0.9,-0.7 2.1,-0.7 3,0l5.7,4.7c0.5,0.4 0.8,1 0.8,1.7V18" +
            "a2.5,2.5 0,0 1,-2.5 2.5h-11A2.5,2.5 0,0 1,4 18z" +
            "M9.4,20.3v-4.3c0,-0.8 0.7,-1.5 1.5,-1.5h2.2c0.8,0 1.5,0.7 1.5,1.5v4.3",
        body = "M4,11.1c0,-0.7 0.3,-1.3 0.8,-1.7l5.7,-4.7c0.9,-0.7 2.1,-0.7 3,0l5.7,4.7c0.5,0.4 0.8,1 0.8,1.7V18" +
            "a2.5,2.5 0,0 1,-2.5 2.5h-11A2.5,2.5 0,0 1,4 18z",
        hole = "M12,21v-5",
        isHoleFilled = false,
    ),
    LIBRARY(
        outline = "M4.3,4.5h3.2a0.8,0.8 0,0 1,0.8 0.8v13.9a0.8,0.8 0,0 1,-0.8 0.8H4.3a0.8,0.8 0,0 1,-0.8 -0.8V5.3" +
            "a0.8,0.8 0,0 1,0.8 -0.8z" +
            "M9.1,4.5h3.2a0.8,0.8 0,0 1,0.8 0.8v13.9a0.8,0.8 0,0 1,-0.8 0.8H9.1a0.8,0.8 0,0 1,-0.8 -0.8V5.3" +
            "M15.2,6.3l2.9,-0.7a0.8,0.8 0,0 1,1 0.6l2.5,11.9a0.8,0.8 0,0 1,-0.6 1l-2.9,0.7a0.8,0.8 0,0 1,-1 -0.6" +
            "L14.6,7.3a0.8,0.8 0,0 1,0.6 -1z",
        body = "M4.2,5h2.3v14.5H4.2zM9.9,5h2.3v14.5H9.9zM15.5,6.8l2.4,-0.5l2.7,12.4l-2.4,0.5z",
        hole = null,
        isHoleFilled = false,
    ),
    DISCOVER(
        outline = "M12,3.5a8.5,8.5 0,1 0,0 17a8.5,8.5 0,0 0,0 -17z",
        body = "M12,3.5a8.5,8.5 0,1 0,0 17a8.5,8.5 0,0 0,0 -17z",
        hole = "M15.7,8.3l-2.1,5.3l-5.3,2.1l2.1,-5.3z",
        isHoleFilled = true,
    ),
    ME(
        outline = "M12,4a3.9,3.9 0,1 0,0 7.8A3.9,3.9 0,0 0,12 4z" +
            "M4.5,19.3c0.4,-3.4 3.4,-5.2 7.5,-5.2s7.1,1.8 7.5,5.2c0.1,0.7 -0.5,1.2 -1.2,1.2H5.7c-0.7,0 -1.3,-0.5 -1.2,-1.2z",
        body = "M12,4a3.9,3.9 0,1 0,0 7.8A3.9,3.9 0,0 0,12 4z" +
            "M4.5,19.3c0.4,-3.4 3.4,-5.2 7.5,-5.2s7.1,1.8 7.5,5.2c0.1,0.7 -0.5,1.2 -1.2,1.2H5.7c-0.7,0 -1.3,-0.5 -1.2,-1.2z",
        hole = null,
        isHoleFilled = false,
    ),
    ;

    private val outlinePath by lazy { outline.toPath() }
    private val bodyPath by lazy { body.toPath() }
    private val holePath by lazy { hole?.toPath() }

    internal fun DrawScope.drawOutline(color: Color) {
        drawPath(outlinePath, color, style = roundStroke(2f))
        val path = holePath
        if (isHoleFilled && path != null) drawPath(path, color)
    }

    internal fun DrawScope.drawFilled(color: Color) {
        drawPath(bodyPath, Color.Black, style = roundStroke(GAP_WIDTH), blendMode = BlendMode.Clear)
        drawPath(bodyPath, Color.Black, blendMode = BlendMode.Clear)
        drawPath(bodyPath, color)
        drawPath(bodyPath, color, style = roundStroke(2f))
        holePath?.let { path ->
            if (isHoleFilled) {
                drawPath(path, Color.Black, blendMode = BlendMode.Clear)
            } else {
                drawPath(path, Color.Black, style = roundStroke(3.4f), blendMode = BlendMode.Clear)
            }
        }
    }

    private fun String.toPath(): Path = PathParser().parsePathString(this).toPath()

    private fun roundStroke(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
}

@Composable
fun KuroNavigationIcon(
    icon: KuroNavigationIcon,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val moonColor = LocalKuroLogo.current.moon
    val hasMotion = LocalKuroMotionEnabled.current
    val rise by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = if (hasMotion) spring(dampingRatio = 0.62f, stiffness = 320f) else snap(),
        label = "moon_rise",
    )
    Canvas(
        modifier = modifier
            .size(width = GridUnit * GRID_WIDTH, height = GridUnit * GRID_HEIGHT)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        scale(GridUnit.toPx(), pivot = Offset.Zero) {
            translate(left = GRID_MARGIN, top = GRID_MARGIN) {
                if (rise > 0f) {
                    drawCircle(
                        color = moonColor,
                        radius = MOON_RADIUS * rise,
                        center = MoonCenter + Offset(0f, (1f - rise) * MOON_RADIUS),
                    )
                }
                val color = lerp(colors.onSurfaceVariant, colors.onSurface, rise.coerceIn(0f, 1f))
                with(icon) {
                    if (isSelected) drawFilled(color) else drawOutline(color)
                }
            }
        }
    }
}

private val GridUnit = 1.08.dp

// Room for the moon, which reaches past the icon
private const val GRID_MARGIN = 3f
private const val GRID_WIDTH = 24f + GRID_MARGIN * 2
private const val GRID_HEIGHT = 24f + GRID_MARGIN
private const val GAP_WIDTH = 5f
private const val MOON_RADIUS = 9.5f
private val MoonCenter = Offset(17.5f, 7f)
