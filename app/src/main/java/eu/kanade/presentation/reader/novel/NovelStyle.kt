package eu.kanade.presentation.reader.novel

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.kuro.KuroCoverColorExtractor
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.novel.reader.NovelBlock
import eu.kanade.tachiyomi.novel.reader.NovelChapterTitle
import eu.kanade.tachiyomi.novel.reader.NovelFont
import eu.kanade.tachiyomi.novel.reader.NovelLook
import eu.kanade.tachiyomi.novel.reader.NovelReaderPreferences
import eu.kanade.tachiyomi.novel.reader.NovelTheme
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.presentation.core.util.collectAsState

@Immutable
data class NovelColors(val background: Color, val text: Color, val accent: Color) {
    val isDark: Boolean = background.luminance() < 0.4f

    /** A shade between the page and its text, for what sits on the page. */
    fun surface(level: Float): Color = lerp(background, text, level)

    /** The app's controls in the colours of the page, so that menus don't look like another app's. */
    fun toColorScheme(): ColorScheme {
        val base = if (isDark) darkColorScheme() else lightColorScheme()
        val container = lerp(background, accent, 0.3f)
        return base.copy(
            primary = accent,
            onPrimary = background,
            primaryContainer = container,
            onPrimaryContainer = text,
            secondary = accent,
            onSecondary = background,
            secondaryContainer = container,
            onSecondaryContainer = text,
            tertiary = accent,
            background = background,
            onBackground = text,
            surface = background,
            onSurface = text,
            surfaceVariant = surface(0.12f),
            onSurfaceVariant = surface(0.72f),
            surfaceContainerLowest = background,
            surfaceContainerLow = surface(0.05f),
            surfaceContainer = surface(0.07f),
            surfaceContainerHigh = surface(0.1f),
            surfaceContainerHighest = surface(0.15f),
            outline = surface(0.45f),
            outlineVariant = surface(0.22f),
        )
    }
}

/** How a chapter's text looks. */
@Immutable
data class NovelStyle(
    val colors: NovelColors,
    val body: TextStyle,
    val heading: TextStyle,
    val quote: TextStyle,
    val chapterTitle: TextStyle,
    val paragraphSpacing: Dp,
    val margin: Dp,
) {
    /** Its number in small above its name, when it has both. */
    fun titleOf(chapter: Chapter): AnnotatedString {
        val title = NovelChapterTitle.of(chapter.name)
        return buildAnnotatedString {
            title.number?.let { number ->
                withStyle(ParagraphStyle(lineHeight = body.fontSize * HEADING_LINE_HEIGHT)) {
                    withStyle(SpanStyle(color = colors.accent, fontSize = body.fontSize * 0.8f)) { append(number) }
                }
            }
            append(title.name)
        }
    }

    fun of(style: NovelBlock.TextStyle): TextStyle = when (style) {
        NovelBlock.TextStyle.PARAGRAPH -> body
        NovelBlock.TextStyle.HEADING -> heading
        NovelBlock.TextStyle.QUOTE -> quote
    }
}

@Composable
fun rememberNovelColors(look: NovelLook, cover: MangaCover?): NovelColors {
    val theme by look.theme.collectAsState()
    if (theme == NovelTheme.APP) {
        val app = MaterialTheme.colorScheme
        return remember(app) { NovelColors(app.background, app.onBackground, app.primary) }
    }
    if (theme != NovelTheme.COVER || cover == null) {
        return remember(theme) { NovelColors(theme.background, theme.text, theme.accent) }
    }

    val context = LocalContext.current
    var coverColor by remember(cover) { mutableStateOf(KuroCoverColorExtractor.getCachedAccentColor(cover)) }
    LaunchedEffect(cover) {
        coverColor = KuroCoverColorExtractor.extractCoverAccentColor(context, cover)
    }
    return remember(coverColor) {
        val accent = coverColor?.let(::Color) ?: theme.accent
        NovelColors(
            background = lerp(Color.Black, accent, 0.11f),
            text = lerp(Color(0xFFDEDEDE), accent, 0.12f),
            accent = lerp(accent, Color.White, 0.25f),
        )
    }
}

@Composable
fun rememberNovelStyle(preferences: NovelReaderPreferences, colors: NovelColors, isRtl: Boolean): NovelStyle {
    val look = preferences.lookOf(isRtl)
    val font by look.font.collectAsState()
    val fontSize by look.fontSize.collectAsState()
    val lineHeight by look.lineHeight.collectAsState()
    val paragraphSpacing by look.paragraphSpacing.collectAsState()
    val margin by look.margin.collectAsState()
    val justify by look.justify.collectAsState()
    val indent by look.indent.collectAsState()

    return remember(colors, isRtl, font, fontSize, lineHeight, paragraphSpacing, margin, justify, indent) {
        val base = TextStyle(
            color = colors.text,
            fontFamily = font.toFontFamily(),
            lineBreak = LineBreak.Paragraph,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            // Otherwise a paragraph that starts with a foreign name would run the wrong way
            textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr,
        )
        val body = base.copy(
            fontSize = fontSize.sp,
            lineHeight = (fontSize * lineHeight / 100f).sp,
            textAlign = if (justify) TextAlign.Justify else TextAlign.Start,
            textIndent = if (indent) TextIndent(firstLine = (fontSize * FIRST_LINE_INDENT).sp) else null,
        )
        NovelStyle(
            colors = colors,
            body = body,
            heading = base.copy(
                color = colors.accent,
                fontSize = (fontSize * 1.2f).sp,
                lineHeight = (fontSize * 1.2f * HEADING_LINE_HEIGHT).sp,
                fontWeight = FontWeight.Bold,
            ),
            quote = body.copy(
                color = colors.surface(0.8f),
                fontStyle = if (isRtl) FontStyle.Normal else FontStyle.Italic,
            ),
            chapterTitle = base.copy(
                fontSize = (fontSize * 1.45f).sp,
                lineHeight = (fontSize * 1.45f * HEADING_LINE_HEIGHT).sp,
                fontWeight = FontWeight.Bold,
            ),
            paragraphSpacing = (fontSize * paragraphSpacing / 100f).dp,
            margin = margin.dp,
        )
    }
}

@OptIn(ExperimentalTextApi::class)
private fun variableFont(resource: Int, weight: FontWeight, style: FontStyle = FontStyle.Normal) = Font(
    resId = resource,
    weight = weight,
    style = style,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

fun NovelFont.toFontFamily(): FontFamily = when (this) {
    NovelFont.SYSTEM -> FontFamily.Default
    NovelFont.NASKH -> FontFamily(
        variableFont(R.font.noto_naskh_arabic, FontWeight.Normal),
        variableFont(R.font.noto_naskh_arabic, FontWeight.Bold),
    )
    NovelFont.AMIRI -> FontFamily(
        Font(R.font.amiri_regular, FontWeight.Normal),
        Font(R.font.amiri_bold, FontWeight.Bold),
    )
    NovelFont.VAZIRMATN -> FontFamily(
        variableFont(R.font.vazirmatn, FontWeight.Normal),
        variableFont(R.font.vazirmatn, FontWeight.Bold),
    )
    NovelFont.TAJAWAL -> FontFamily(
        Font(R.font.tajawal_regular, FontWeight.Normal),
        Font(R.font.tajawal_bold, FontWeight.Bold),
    )
    NovelFont.PLEX -> FontFamily(
        Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
        Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
    )
    NovelFont.LORA -> FontFamily(
        variableFont(R.font.lora, FontWeight.Normal),
        variableFont(R.font.lora, FontWeight.Bold),
        variableFont(R.font.lora_italic, FontWeight.Normal, FontStyle.Italic),
        variableFont(R.font.lora_italic, FontWeight.Bold, FontStyle.Italic),
    )
}

private const val FIRST_LINE_INDENT = 1.6f
private const val HEADING_LINE_HEIGHT = 1.5f
