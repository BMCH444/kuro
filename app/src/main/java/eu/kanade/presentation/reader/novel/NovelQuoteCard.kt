package eu.kanade.presentation.reader.novel

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.novel.reader.NovelFont
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderViewModel.Quote
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

private enum class QuoteCardColors(
    val titleRes: StringResource,
    val top: Color,
    val bottom: Color,
    val text: Color,
    val accent: Color,
) {
    KURO(MR.strings.kuro_novel_card_kuro, Color(0xFF2A1650), Color(0xFF120B22), Color(0xFFF3EDFF), Color(0xFFB980FF)),
    SAKURA(
        MR.strings.kuro_novel_theme_sakura,
        Color(0xFFFFE3EA),
        Color(0xFFF9C6D5),
        Color(0xFF4A2030),
        Color(0xFFC94F7C),
    ),
    SUMI(MR.strings.kuro_novel_card_sumi, Color(0xFFFFFFFF), Color(0xFFEFEFEF), Color(0xFF17171A), Color(0xFF17171A)),
    CRIMSON(
        MR.strings.kuro_novel_card_crimson,
        Color(0xFF5A1020),
        Color(0xFF21060C),
        Color(0xFFFFEDEE),
        Color(0xFFFF6B7F),
    ),
}

/** Turns the selected sentences into a picture to share. */
@Composable
internal fun NovelQuoteSheet(quote: Quote, manga: Manga, actions: NovelReaderActions, onDismiss: () -> Unit) {
    var colors by remember { mutableStateOf(QuoteCardColors.KURO) }
    val font by actions.preferences.font.collectAsState()
    val cardLayer = rememberGraphicsLayer()
    val coroutineScope = rememberCoroutineScope()

    fun withCard(block: (Bitmap) -> Unit) {
        coroutineScope.launch {
            block(cardLayer.toSoftwareBitmap())
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(16.dp))
                    .verticalScroll(rememberScrollState()),
            ) {
                QuoteCard(
                    quote = quote,
                    manga = manga,
                    colors = colors,
                    font = font,
                    modifier = Modifier.drawWithContent {
                        cardLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(cardLayer)
                    },
                )
            }
            Row(
                modifier = Modifier.padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                QuoteCardColors.entries.forEach { choice ->
                    ColorChoice(choice, isSelected = choice == colors, onClick = { colors = choice })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = { withCard(actions.onShareQuote) }, modifier = Modifier.weight(1f)) {
                    Icon(MaterialSymbols.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(MR.strings.action_share))
                }
                OutlinedButton(
                    onClick = { withCard { actions.onSaveQuoteMoment(it, quote) } },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(MR.strings.kuro_novel_save_to_moments), maxLines = 1)
                }
                IconButton(onClick = { withCard(actions.onSaveQuoteImage) }) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Download,
                        contentDescription = stringResource(MR.strings.kuro_novel_save_image),
                    )
                }
            }
        }
    }
}

private suspend fun GraphicsLayer.toSoftwareBitmap(): Bitmap {
    return toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
}

@Composable
private fun ColorChoice(colors: QuoteCardColors, isSelected: Boolean, onClick: () -> Unit) {
    val title = stringResource(colors.titleRes)
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(colors.top, colors.bottom)))
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) colors.accent else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = title },
    )
}

@Composable
private fun QuoteCard(
    quote: Quote,
    manga: Manga,
    colors: QuoteCardColors,
    font: NovelFont,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(colors.top, colors.bottom)))
            .padding(24.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(manga.asMangaCover())
                    // The card is drawn into a picture, which a hardware bitmap can't be on older phones
                    .allowHardware(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 58.dp, height = 84.dp).clip(RoundedCornerShape(8.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = manga.title,
                    color = colors.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = quote.chapter.name,
                    color = colors.text.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = "”",
            color = colors.accent,
            style = TextStyle(
                fontFamily = NovelFont.AMIRI.toFontFamily(),
                fontSize = 96.sp,
                lineHeight = 96.sp,
                fontWeight = FontWeight.Bold,
            ),
            // The letter box of the font is far taller than the mark, which floats in the middle of it
            modifier = Modifier
                .padding(top = 12.dp)
                .height(52.dp)
                .offset(y = (-24).dp)
                .wrapContentHeight(align = Alignment.Top, unbounded = true),
        )
        Text(
            text = quote.text,
            style = TextStyle(
                color = colors.text,
                fontFamily = font.toFontFamily(),
                fontSize = quoteFontSize(quote.text).sp,
                lineHeight = (quoteFontSize(quote.text) * 1.7f).sp,
                textDirection = TextDirection.Content,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .padding(top = 24.dp, bottom = 16.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.text.copy(alpha = 0.18f)),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_kuro_mark),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = stringResource(MR.strings.app_name),
                color = colors.text.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

private fun quoteFontSize(text: String): Int = when {
    text.length < 90 -> 24
    text.length < 220 -> 20
    else -> 17
}
