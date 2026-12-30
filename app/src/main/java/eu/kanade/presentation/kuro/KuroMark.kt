package eu.kanade.presentation.kuro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.Dp
import eu.kanade.domain.ui.model.KuroLogo

/** The logo in the colours of the current theme. */
val LocalKuroLogo = staticCompositionLocalOf { KuroLogo.KURO }

@Composable
fun KuroMark(size: Dp, modifier: Modifier = Modifier) {
    val logo = LocalKuroLogo.current
    val background = colorResource(logo.background)
    val letter = remember { PathParser().parsePathString(LETTER_PATH).toPath() }
    Canvas(modifier = modifier.size(size)) {
        drawRoundRect(background, cornerRadius = CornerRadius(this.size.width * 0.26f))
        scale(this.size.width / VIEWPORT, pivot = Offset.Zero) {
            drawCircle(logo.moon, radius = 29f, center = Offset(58f, 42f))
            drawPath(letter, Color.White)
        }
    }
}

private const val VIEWPORT = 100f
private const val LETTER_PATH = "M25,22h13v56h-13zM38,49L63,22h17L52,52zM45,45l11,-6l27,39h-16z"
