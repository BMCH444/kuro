package eu.kanade.presentation.reader.novel

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.kuro.KuroMark
import eu.kanade.presentation.kuro.LocalKuroLogo
import eu.kanade.tachiyomi.novel.reader.NovelFont
import eu.kanade.tachiyomi.novel.reader.NovelTheme
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.Quote
import eu.kanade.tachiyomi.ui.reader.novel.rightToLeftBalance
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon

enum class QuoteCardStyle(val titleRes: StringResource) {
    MOON(MR.strings.kuro_quote_moon),
    COVER(MR.strings.kuro_quote_cover),
    PAGE(MR.strings.kuro_quote_page),
    BIG(MR.strings.kuro_quote_big),
    PICTURE(MR.strings.kuro_quote_picture),
}

enum class QuoteCardSize(val titleRes: StringResource, val aspectRatio: Float) {
    STORY(MR.strings.kuro_quote_story, 9f / 16f),
    POST(MR.strings.kuro_quote_post, 4f / 5f),
}

/** What a card is made of besides its words. The pictures are null until they are there. */
@Immutable
class QuoteCardLook(
    val style: QuoteCardStyle,
    val size: QuoteCardSize,
    val mangaTitle: String,
    val cover: Bitmap?,
    val background: Bitmap?,
    /** The colour of the cover. */
    val coverColor: Color?,
    /** From 0 to 1, how much darker the picture behind the words is. */
    val dim: Float,
)

/** The colours of the words, those that stand out, and what is behind them. */
private class CardColors(val top: Color, val bottom: Color, val text: Color, val accent: Color)

@Composable
private fun QuoteCardLook.colors(): CardColors {
    val moon = LocalKuroLogo.current.moon
    return when (style) {
        QuoteCardStyle.MOON -> CardColors(
            top = lerp(Color.Black, moon, 0.3f),
            bottom = lerp(Color.Black, moon, 0.08f),
            text = Color(0xFFF6F2FC),
            accent = lerp(moon, Color.White, 0.45f),
        )
        QuoteCardStyle.COVER, QuoteCardStyle.PICTURE -> CardColors(
            top = Color(0xFF2A2730),
            bottom = Color(0xFF111014),
            text = Color.White,
            accent = lerp(coverColor?.takeIf { style == QuoteCardStyle.COVER } ?: Gold, Color.White, 0.3f),
        )
        QuoteCardStyle.PAGE -> CardColors(
            top = NovelTheme.SEPIA.background,
            bottom = NovelTheme.SEPIA.background,
            text = Color(0xFF33271B),
            accent = Color(0xFFA0421C),
        )
        QuoteCardStyle.BIG -> CardColors(
            top = Gold,
            bottom = Gold,
            text = Color(0xFF241A0C),
            accent = Color(0xFF9A2C1F),
        )
    }
}

/**
 * [quote] as a picture. It is laid out for a width of [CARD_WIDTH], whatever it is shown in, so that it looks the
 * same on every phone. A tap on a word calls [onToggleWord] with its place, for it to be among [coloredWords].
 */
@Composable
internal fun QuoteCard(
    quote: Quote,
    look: QuoteCardLook,
    coloredWords: Set<IntRange>,
    onToggleWord: (IntRange) -> Unit,
    onFits: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRtl = remember(quote.text) { quote.text.rightToLeftBalance() > 0 }
    val colors = look.colors()
    CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .aspectRatio(look.size.aspectRatio)
                .background(Brush.verticalGradient(listOf(colors.top, colors.bottom))),
        ) {
            CardBackground(look, quote.position.percent / 100f)
            Column(modifier = Modifier.fillMaxSize().padding(26.dp)) {
                val words: @Composable (Modifier) -> Unit = { wordsModifier ->
                    CardWords(quote, look.style, colors, isRtl, coloredWords, onToggleWord, onFits, wordsModifier)
                }
                CardMiddle(look, words)
                Spacer(Modifier.height(18.dp))
                CardFooter(quote, look, colors)
            }
        }
    }
}

@Composable
private fun ColumnScope.CardMiddle(look: QuoteCardLook, words: @Composable (Modifier) -> Unit) {
    val isStory = look.size == QuoteCardSize.STORY
    when (look.style) {
        QuoteCardStyle.MOON -> {
            Spacer(Modifier.fillMaxHeight(if (isStory) 0.42f else 0.36f))
            words(Modifier.weight(1f))
        }
        QuoteCardStyle.COVER -> {
            look.cover?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = if (isStory) 36.dp else 0.dp, bottom = 22.dp)
                        .height(if (isStory) 190.dp else 130.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
            words(Modifier.weight(1f))
        }
        QuoteCardStyle.PAGE, QuoteCardStyle.BIG, QuoteCardStyle.PICTURE -> words(Modifier.weight(1f))
    }
}

@Composable
private fun BoxScope.CardBackground(look: QuoteCardLook, readShare: Float) {
    when (look.style) {
        QuoteCardStyle.MOON -> {
            Canvas(Modifier.matchParentSize()) {
                Stars.forEach { (x, y, radius) ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.55f),
                        radius = radius.dp.toPx(),
                        center = Offset(x * size.width, y * size.height),
                    )
                }
            }
            CrateredMoon(
                readShare = readShare,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-26).dp, y = 34.dp)
                    .fillMaxHeight(if (look.size == QuoteCardSize.STORY) 0.32f else 0.3f)
                    .aspectRatio(1f),
            )
        }
        QuoteCardStyle.COVER, QuoteCardStyle.PICTURE -> {
            val picture = look.background ?: return
            Image(
                bitmap = picture.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = look.dim)))
        }
        QuoteCardStyle.PAGE, QuoteCardStyle.BIG -> Unit
    }
}

/** As much of it is lit as was read of the chapter, and at least a crescent. */
@Composable
private fun CrateredMoon(readShare: Float, modifier: Modifier) {
    val color = LocalKuroLogo.current.moon
    Box(modifier = modifier) {
        Moon(
            phase = { readShare.coerceAtLeast(0.12f) },
            lit = lerp(color, Color.White, 0.12f),
            dark = lerp(Color.Black, color, 0.22f),
            modifier = Modifier.matchParentSize(),
        )
        Canvas(Modifier.matchParentSize()) {
            Craters.forEach { (x, y, radius) ->
                drawCircle(
                    color = Color.Black.copy(alpha = 0.13f),
                    radius = radius * size.width,
                    center = Offset(x * size.width, y * size.height),
                )
            }
        }
    }
}

@Composable
private fun CardWords(
    quote: Quote,
    style: QuoteCardStyle,
    colors: CardColors,
    isRtl: Boolean,
    coloredWords: Set<IntRange>,
    onToggleWord: (IntRange) -> Unit,
    onFits: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val showsPage = style == QuoteCardStyle.PAGE
    val quoteStart = if (showsPage) quote.before.length else 0
    val text = remember(quote, style, coloredWords, colors.accent) {
        quoteText(quote, showsPage, colors, coloredWords)
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentOnToggleWord by rememberUpdatedState(onToggleWord)
    val currentQuoteStart by rememberUpdatedState(quoteStart)
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        BasicText(
            text = text,
            style = TextStyle(
                color = colors.text,
                fontFamily = (if (isRtl) NovelFont.AMIRI else NovelFont.LORA).toFontFamily(),
                fontWeight = if (style == QuoteCardStyle.BIG) FontWeight.Bold else FontWeight.Normal,
                lineHeight = if (isRtl) 1.65.em else 1.4.em,
                textAlign = TextAlign.Start,
                textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr,
            ),
            autoSize = TextAutoSize.StepBased(
                minFontSize = SmallestText,
                maxFontSize = if (style == QuoteCardStyle.BIG) 46.sp else 30.sp,
                stepSize = 0.5.sp,
            ),
            onTextLayout = {
                layout = it
                onFits(!it.hasVisualOverflow)
            },
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures { position ->
                        val offset = layout?.getOffsetForPosition(position) ?: return@detectTapGestures
                        val word = layout?.getWordBoundary(offset) ?: return@detectTapGestures
                        val start = word.start - currentQuoteStart
                        if (!word.collapsed && start >= 0) {
                            currentOnToggleWord(start until word.end - currentQuoteStart)
                        }
                    }
                },
        )
    }
}

private fun quoteText(
    quote: Quote,
    showsPage: Boolean,
    colors: CardColors,
    coloredWords: Set<IntRange>,
): AnnotatedString = buildAnnotatedString {
    val faded = SpanStyle(color = colors.text.copy(alpha = 0.38f))
    if (showsPage) withStyle(faded) { append(quote.before) }
    val quoteStart = length
    withStyle(if (showsPage) SpanStyle(background = Color(0xFFFFD98A)) else SpanStyle()) { append(quote.text) }
    coloredWords.forEach { word ->
        val end = (word.last + 1).coerceAtMost(quote.text.length)
        if (word.first < end) addStyle(SpanStyle(color = colors.accent), quoteStart + word.first, quoteStart + end)
    }
    if (showsPage) withStyle(faded) { append(quote.after) }
}

@Composable
private fun CardFooter(quote: Quote, look: QuoteCardLook, colors: CardColors) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (look.style != QuoteCardStyle.COVER && look.cover != null) {
            Image(
                bitmap = look.cover.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 34.dp, height = 50.dp).clip(RoundedCornerShape(6.dp)),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = look.mangaTitle,
                color = colors.text,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = quote.chapter.name,
                color = colors.text.copy(alpha = 0.72f),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        KuroMark(size = 28.dp)
    }
}

/** The width in dp that cards are laid out for. */
internal const val CARD_WIDTH = 360f

private val SmallestText = 13.sp
private val Gold = Color(0xFFEBC27A)

/** Across, down and wide, as shares of the card for the first two. */
private val Stars = listOf(
    Triple(0.08f, 0.07f, 1.2f),
    Triple(0.27f, 0.16f, 0.8f),
    Triple(0.13f, 0.29f, 1f),
    Triple(0.36f, 0.05f, 1f),
    Triple(0.93f, 0.05f, 0.9f),
    Triple(0.95f, 0.36f, 1.2f),
    Triple(0.3f, 0.38f, 0.8f),
    Triple(0.62f, 0.4f, 0.7f),
)

private val Craters = listOf(
    Triple(0.68f, 0.26f, 0.09f),
    Triple(0.8f, 0.48f, 0.06f),
    Triple(0.62f, 0.62f, 0.12f),
    Triple(0.4f, 0.34f, 0.07f),
    Triple(0.44f, 0.8f, 0.06f),
    Triple(0.25f, 0.58f, 0.05f),
)
