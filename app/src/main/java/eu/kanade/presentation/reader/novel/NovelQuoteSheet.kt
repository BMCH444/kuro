package eu.kanade.presentation.reader.novel

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import eu.kanade.domain.kuro.KuroCoverColorExtractor
import eu.kanade.presentation.kuro.KuroPictureCropDialog
import eu.kanade.presentation.kuro.LocalKuroLogo
import eu.kanade.tachiyomi.novel.reader.NovelTheme
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.Quote
import eu.kanade.tachiyomi.util.system.getBitmapOrNull
import eu.kanade.tachiyomi.util.system.launchOrToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Bookmark
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Image
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.Moon
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/** Turns the selected text into a picture to share. */
@Composable
internal fun NovelQuoteSheet(quote: Quote, manga: Manga, actions: NovelReaderActions, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as DialogWindowProvider).window
        val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
        SideEffect {
            WindowCompat.getInsetsController(window, window.decorView).run {
                isAppearanceLightStatusBars = isLight
                isAppearanceLightNavigationBars = isLight
            }
        }
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            QuoteCardMaker(quote, manga, actions, onDismiss)
        }
    }
}

@Composable
private fun QuoteCardMaker(quote: Quote, manga: Manga, actions: NovelReaderActions, onDismiss: () -> Unit) {
    var style by remember { mutableStateOf(QuoteCardStyle.MOON) }
    var size by remember { mutableStateOf(QuoteCardSize.STORY) }
    var coloredWords by remember { mutableStateOf(emptySet<IntRange>()) }
    var fits by remember { mutableStateOf(true) }
    var ownPicture by remember { mutableStateOf<Bitmap?>(null) }
    var pictureToCrop by remember { mutableStateOf<Uri?>(null) }
    var blur by remember { mutableFloatStateOf(0.35f) }
    var dim by remember { mutableFloatStateOf(0.4f) }

    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { pictureToCrop = it }
    val coverImage = rememberCoverImage(manga)
    val background by produceState<Bitmap?>(null, style, coverImage?.first, ownPicture, blur) {
        value = withContext(Dispatchers.Default) {
            when (style) {
                QuoteCardStyle.COVER -> coverImage?.first?.let { softBlur(it, COVER_BLUR) }
                QuoteCardStyle.PICTURE -> ownPicture?.let { softBlur(it, blur) }
                else -> null
            }
        }
    }

    val cardLayer = rememberGraphicsLayer()
    val coroutineScope = rememberCoroutineScope()
    fun withCard(block: (Bitmap) -> Unit) {
        coroutineScope.launch {
            block(cardLayer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false))
            onDismiss()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(MR.strings.kuro_novel_quote_card),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            IconButton(onClick = onDismiss) {
                Icon(MaterialSymbols.Rounded.Close, contentDescription = stringResource(MR.strings.action_close))
            }
        }
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val cardWidth = minOf(maxWidth, maxHeight * size.aspectRatio)
            val density = LocalDensity.current
            val cardDensity = Density(density.density * cardWidth.value / CARD_WIDTH, fontScale = 1f)
            Box(modifier = Modifier.width(cardWidth).aspectRatio(size.aspectRatio).clip(RoundedCornerShape(18.dp))) {
                CompositionLocalProvider(LocalDensity provides cardDensity) {
                    QuoteCard(
                        quote = quote,
                        look = QuoteCardLook(
                            style = style,
                            size = size,
                            mangaTitle = manga.title,
                            cover = coverImage?.first,
                            background = background,
                            coverColor = coverImage?.second,
                            dim = if (style == QuoteCardStyle.COVER) COVER_DIM else dim,
                        ),
                        coloredWords = coloredWords,
                        onToggleWord = {
                            coloredWords =
                                if (it in coloredWords) coloredWords - setOf(it) else coloredWords + setOf(it)
                        },
                        onFits = { fits = it },
                        modifier = Modifier.drawWithContent {
                            val picture = this@drawWithContent.size
                            val enlargement = PICTURE_WIDTH / picture.width
                            val pictureSize = IntSize(PICTURE_WIDTH, (picture.height * enlargement).roundToInt())
                            cardLayer.record(size = pictureSize) {
                                scale(enlargement, pivot = Offset.Zero) { this@drawWithContent.drawContent() }
                            }
                            drawContent()
                        },
                    )
                }
            }
        }
        Text(
            text = stringResource(
                if (fits) MR.strings.kuro_quote_color_hint else MR.strings.kuro_quote_too_long,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (fits) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
        if (style == QuoteCardStyle.PICTURE) {
            LabeledSlider(stringResource(MR.strings.kuro_quote_blur), blur, onValueChange = { blur = it })
            LabeledSlider(stringResource(MR.strings.kuro_quote_dim), dim, onValueChange = { dim = it }, max = 0.85f)
        }
        Row(
            modifier = Modifier.padding(vertical = 12.dp).widthIn(max = 480.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuoteCardStyle.entries.forEach { choice ->
                StyleChoice(
                    style = choice,
                    picture = if (choice == QuoteCardStyle.PICTURE) ownPicture else coverImage?.first,
                    isSelected = choice == style,
                    onClick = {
                        // A second tap changes the picture
                        if (choice == QuoteCardStyle.PICTURE && (ownPicture == null || style == choice)) {
                            picker.launchOrToast(
                                context,
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        } else {
                            style = choice
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuoteCardSize.entries.forEach { choice ->
                FilterChip(
                    selected = choice == size,
                    onClick = { size = choice },
                    label = { Text(stringResource(choice.titleRes)) },
                )
            }
        }
        Row(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = { withCard(actions.onShareQuote) }, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(MaterialSymbols.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(MR.strings.action_share))
            }
            FilledTonalIconButton(
                onClick = { withCard(actions.onSaveQuoteImage) },
                modifier = Modifier.size(52.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Download,
                    contentDescription = stringResource(MR.strings.kuro_novel_save_image),
                )
            }
            FilledTonalIconButton(
                onClick = { withCard { actions.onSaveQuoteMoment(it, quote) } },
                modifier = Modifier.size(52.dp),
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Bookmark,
                    contentDescription = stringResource(MR.strings.kuro_novel_save_to_moments),
                )
            }
        }
    }

    pictureToCrop?.let { picture ->
        KuroPictureCropDialog(
            picture = picture,
            aspectRatio = size.aspectRatio,
            onCropped = {
                ownPicture = it
                style = QuoteCardStyle.PICTURE
                pictureToCrop = null
            },
            onDismissRequest = { pictureToCrop = null },
        )
    }
}

/** The novel's cover and its colour, once they are loaded. */
@Composable
private fun rememberCoverImage(manga: Manga): Pair<Bitmap, Color?>? {
    val context = LocalContext.current
    val cover = manga.asMangaCover()
    val image by produceState<Pair<Bitmap, Color?>?>(null, cover) {
        val request = ImageRequest.Builder(context)
            .data(cover)
            // The card is drawn into a picture, which a hardware bitmap can't be on older phones
            .allowHardware(false)
            .build()
        val bitmap = context.imageLoader.execute(request).image?.asDrawable(context.resources)?.getBitmapOrNull()
        value = bitmap?.let { it to KuroCoverColorExtractor.extractCoverAccentColor(context, cover)?.let(::Color) }
    }
    return image
}

@Composable
private fun LabeledSlider(label: String, value: Float, onValueChange: (Float) -> Unit, max: Float = 1f) {
    Row(
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(72.dp))
        Slider(value = value, onValueChange = onValueChange, valueRange = 0f..max, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StyleChoice(
    style: QuoteCardStyle,
    picture: Bitmap?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(shape)
                .background(sampleOf(style))
                .border(
                    width = if (isSelected) 3.dp else 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            when (style) {
                QuoteCardStyle.MOON -> Moon(
                    phase = { 0.7f },
                    lit = LocalKuroLogo.current.moon,
                    modifier = Modifier.size(28.dp),
                )
                QuoteCardStyle.COVER, QuoteCardStyle.PICTURE -> if (picture != null) {
                    Image(
                        bitmap = picture.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().padding(3.dp).clip(RoundedCornerShape(13.dp)),
                    )
                } else {
                    Icon(MaterialSymbols.Rounded.Image, contentDescription = null, tint = Color.White)
                }
                QuoteCardStyle.PAGE -> Box(
                    Modifier.fillMaxWidth().height(14.dp).background(Color(0xFFFFD98A)),
                )
                QuoteCardStyle.BIG -> Text(
                    text = stringResource(MR.strings.kuro_novel_letter_sample),
                    color = Color(0xFF241A0C),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Text(
            text = stringResource(style.titleRes),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
private fun sampleOf(style: QuoteCardStyle): Color = when (style) {
    QuoteCardStyle.MOON -> lerp(Color.Black, LocalKuroLogo.current.moon, 0.2f)
    QuoteCardStyle.COVER, QuoteCardStyle.PICTURE -> Color(0xFF2A2730)
    QuoteCardStyle.PAGE -> NovelTheme.SEPIA.background
    QuoteCardStyle.BIG -> Color(0xFFEBC27A)
}

/** Sharp enough for a story on any phone. */
private const val PICTURE_WIDTH = 1080
private const val COVER_BLUR = 0.6f
private const val COVER_DIM = 0.55f
