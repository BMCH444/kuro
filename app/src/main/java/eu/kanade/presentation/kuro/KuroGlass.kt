package eu.kanade.presentation.kuro

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

val LocalGlassEnabled = staticCompositionLocalOf { true }

/** What the glass lets through: [glassSource] fills it and [glass] shows it. */
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var position by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.position = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/**
 * A see-through surface for what floats over covers. It blurs [backdrop], which must not contain it, from Android 12
 * on and is only tinted before that.
 */
@Composable
fun Modifier.glass(
    backdrop: GlassBackdrop,
    shape: Shape,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier {
    if (!LocalGlassEnabled.current) {
        return clip(shape).background(color)
    }
    val isDark = color.luminance() < 0.5f
    val rim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.24f else 0.9f),
            Color.White.copy(alpha = if (isDark) 0.1f else 0.5f),
        ),
    )
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return clip(shape)
            .background(color.copy(alpha = UNBLURRED_TINT))
            .border(1.dp, rim, shape)
    }
    val blurredLayer = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { position = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            blurredLayer.renderEffect = frostedEffect(BlurRadius.toPx()).asComposeRenderEffect()
            blurredLayer.record {
                val offset = backdrop.position - position
                translate(offset.x, offset.y) { drawLayer(backdrop.layer) }
            }
            drawLayer(blurredLayer)
        }
        .background(color.copy(alpha = if (isDark) DARK_TINT else LIGHT_TINT))
        .border(1.dp, rim, shape)
}

@RequiresApi(Build.VERSION_CODES.S)
private fun frostedEffect(radius: Float): RenderEffect {
    val saturation = ColorMatrix().apply { setSaturation(1.8f) }
    return RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(saturation),
        RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
    )
}

private val BlurRadius = 22.dp
private const val DARK_TINT = 0.72f
private const val LIGHT_TINT = 0.74f
private const val UNBLURRED_TINT = 0.94f
