package eu.kanade.presentation.manga.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue

/**
 * Stands in for a cover that is missing: the title on a colour that is always the same for it. A page that already
 * shows the title next to the cover turns [showsTitle] off.
 */
@Composable
fun rememberTitleCover(title: String, showsTitle: Boolean = true): Painter {
    val textMeasurer = rememberTextMeasurer()
    return remember(title, showsTitle, textMeasurer) { TitleCover(title, showsTitle, textMeasurer) }
}

private class TitleCover(
    private val title: String,
    private val showsTitle: Boolean,
    private val textMeasurer: TextMeasurer,
) : Painter() {

    private val hue = title.hashCode().absoluteValue % FULL_CIRCLE

    override val intrinsicSize = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawRect(
            Brush.linearGradient(
                0f to Color.hsl(hue.toFloat(), saturation = 0.42f, lightness = 0.38f),
                1f to Color.hsl((hue + 40f) % FULL_CIRCLE, saturation = 0.5f, lightness = 0.16f),
            ),
        )
        if (!showsTitle) return
        val textWidth = (size.width * TEXT_WIDTH).toInt()
        // Too narrow for a readable word, as in a small list row
        if (textWidth < MIN_TEXT_WIDTH.toPx()) return
        val text = textMeasurer.measure(
            text = title,
            style = TextStyle(
                color = Color.White,
                fontSize = (size.width / LETTERS_PER_LINE).toSp(),
                lineHeight = (size.width / LETTERS_PER_LINE * LINE_HEIGHT).toSp(),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
            overflow = TextOverflow.Ellipsis,
            maxLines = 5,
            constraints = Constraints.fixedWidth(textWidth),
        )
        drawText(
            textLayoutResult = text,
            topLeft = Offset((size.width - text.size.width) / 2, (size.height - text.size.height) / 2),
        )
    }
}

private const val FULL_CIRCLE = 360
private const val TEXT_WIDTH = 0.84f
private const val LETTERS_PER_LINE = 8f
private const val LINE_HEIGHT = 1.35f
private val MIN_TEXT_WIDTH = 48.dp
