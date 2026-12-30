package eu.kanade.presentation.kuro

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import eu.kanade.domain.kuro.KuroSky
import eu.kanade.domain.kuro.firstOfMonth
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.manga.components.rememberTitleCover
import eu.kanade.presentation.util.formatChapterNumber
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.Share
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.moonShade
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.random.Random
import kotlin.time.Clock

/** A month of reading as a night sky: every title is a moon that fills up as it is read. */
@Composable
internal fun KuroSkySection(
    sky: KuroSky,
    onSelectMonth: (LocalDate) -> Unit,
    onClickMoon: (KuroSky.Moon) -> Unit,
    onShare: (Bitmap) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val picture = rememberGraphicsLayer()
    val colors = MaterialTheme.colorScheme
    val skyBrush = Brush.verticalGradient(listOf(lerp(colors.background, colors.primary, 0.24f), colors.background))
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    picture.record { this@drawWithContent.drawContent() }
                    drawLayer(picture)
                }
                .background(colors.background)
                .background(skyBrush)
                .statusBarsPadding()
                .padding(top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MoonField(sky = sky, onClickMoon = onClickMoon)
            Text(
                text = headline(sky),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .semantics { heading() },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonthPicker(sky = sky, onSelectMonth = onSelectMonth)
            if (sky.moons.isNotEmpty()) {
                IconButton(
                    onClick = { coroutineScope.launch { onShare(picture.toImageBitmap().asAndroidBitmap()) } },
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Share,
                        contentDescription = stringResource(MR.strings.kuro_sky_share),
                    )
                }
            }
        }
    }
}

@Composable
private fun headline(sky: KuroSky): String {
    val isCurrent = remember(sky.month) { sky.month == today().firstOfMonth() }
    if (sky.moons.isEmpty()) return stringResource(MR.strings.kuro_sky_empty)
    val read = if (isCurrent) {
        pluralStringResource(MR.plurals.kuro_sky_read_this_month, count = sky.chapterCount, sky.chapterCount)
    } else {
        pluralStringResource(
            MR.plurals.kuro_sky_read_in_month,
            count = sky.chapterCount,
            sky.chapterCount,
            sky.month.monthName(),
        )
    }
    val topGenre = sky.topGenre ?: return read
    return stringResource(MR.strings.kuro_sky_mostly, read, kuroGenreName(topGenre))
}

@Composable
private fun MonthPicker(sky: KuroSky, onSelectMonth: (LocalDate) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val thisYear = remember { today().year }
    fun name(month: LocalDate) = if (month.year == thisYear) month.monthName() else "${month.monthName()} ${month.year}"
    Box {
        Surface(
            onClick = { isOpen = true },
            enabled = sky.months.size > 1,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Row(
                modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = name(sky.month), style = MaterialTheme.typography.labelLarge)
                if (sky.months.size > 1) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            sky.months.forEach { month ->
                DropdownMenuItem(
                    text = { Text(name(month)) },
                    onClick = {
                        isOpen = false
                        onSelectMonth(month)
                    },
                )
            }
        }
    }
}

@Composable
private fun MoonField(sky: KuroSky, onClickMoon: (KuroSky.Moon) -> Unit) {
    val starColor = MaterialTheme.colorScheme.onBackground
    val stars = remember(sky.month, sky.otherTitleCount) {
        val random = Random(sky.month.year * 12 + sky.month.month.number)
        List(FAINT_STARS + sky.otherTitleCount.coerceAtMost(MOST_BRIGHT_STARS)) { index ->
            val isTitle = index >= FAINT_STARS
            Star(
                position = Offset(random.nextFloat(), random.nextFloat()),
                radius = if (isTitle) 2.2.dp else 0.8.dp,
                alpha = if (isTitle) 0.9f else 0.2f + random.nextFloat() * 0.4f,
            )
        }
    }
    BoxWithConstraints(
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(1f),
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val width = maxWidth
        Canvas(modifier = Modifier.matchParentSize()) {
            stars.forEach { star ->
                drawCircle(
                    color = starColor,
                    radius = star.radius.toPx(),
                    center = Offset(star.position.x * size.width, star.position.y * size.height),
                    alpha = star.alpha,
                )
            }
        }
        sky.moons.zip(MOON_PLACES).forEachIndexed { index, (moon, place) ->
            val diameter = width * place.size
            val hasLabel = index < LABELED_MOONS
            val labelWidth = if (hasLabel) maxOf(diameter, width * LABEL_WIDTH) else diameter
            val description = "${moon.title.manga.title}, ${chapterCountText(moon.title.chapterCount)}"
            Column(
                modifier = Modifier
                    .absoluteOffset(
                        x = width * place.x - labelWidth / 2,
                        y = width * place.y - diameter / 2,
                    )
                    .width(labelWidth)
                    .clearAndSetSemantics {
                        contentDescription = description
                        onClick {
                            onClickMoon(moon)
                            true
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CoverMoon(
                    manga = moon.title.manga,
                    phase = moon.phase,
                    diameter = diameter,
                    onClick = { onClickMoon(moon) },
                )
                if (hasLabel) {
                    Text(
                        text = moon.title.manga.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Text(
                        text = chapterCountText(moon.title.chapterCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverMoon(manga: Manga, phase: Float, diameter: Dp, onClick: (() -> Unit)? = null) {
    val context = LocalContext.current
    val glow = MaterialTheme.colorScheme.primary
    val request = remember(manga) {
        ImageRequest.Builder(context)
            .data(manga.asMangaCover())
            // The sky is drawn into a picture, which a hardware bitmap can't be on older phones
            .allowHardware(false)
            .build()
    }
    val titleCover = rememberTitleCover(manga.title)
    AsyncImage(
        model = request,
        contentDescription = null,
        error = titleCover,
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter,
        modifier = Modifier
            .size(diameter)
            .drawBehind {
                val radius = size.minDimension * 0.75f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.6f to glow.copy(alpha = 0.35f),
                        1f to glow.copy(alpha = 0f),
                        radius = radius,
                    ),
                    radius = radius,
                )
            }
            .clip(CircleShape)
            .moonShade(phase)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
    )
}

/** One title of the sky up close. */
@Composable
internal fun KuroSkyMoonSheet(
    moon: KuroSky.Moon,
    onReadChapter: (Chapter) -> Unit,
    onClickManga: (Long) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val title = moon.title
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CoverMoon(manga = title.manga, phase = moon.phase, diameter = 220.dp)
            Text(
                text = title.manga.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 32.dp).semantics { heading() },
            )
            val leftCount = moon.totalCount - moon.readCount
            Text(
                text = if (leftCount > 0) {
                    pluralStringResource(
                        MR.plurals.kuro_sky_progress,
                        count = leftCount,
                        moon.readCount,
                        moon.totalCount,
                        leftCount,
                    )
                } else {
                    stringResource(MR.strings.kuro_sky_full)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                Figure(title.chapterCount.toString(), stringResource(MR.strings.kuro_sky_chapters))
                Figure(title.dayCount.toString(), stringResource(MR.strings.kuro_sky_days))
                Figure(title.firstRead.dayAndMonth(), stringResource(MR.strings.kuro_sky_first_read))
            }
            Button(
                onClick = {
                    onDismissRequest()
                    moon.nextChapter?.let(onReadChapter) ?: onClickManga(title.manga.id)
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text(
                    text = moon.nextChapter?.let {
                        if (it.isRecognizedNumber) {
                            stringResource(MR.strings.kuro_home_continue_chapter, formatChapterNumber(it.chapterNumber))
                        } else {
                            stringResource(MR.strings.kuro_home_continue_reading)
                        }
                    } ?: stringResource(MR.strings.kuro_sky_open_title),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RowScope.Figure(value: String, label: String) {
    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun chapterCountText(count: Int): String =
    pluralStringResource(MR.plurals.manga_num_chapters, count = count, count)

private fun today(): LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

private class Star(val position: Offset, val radius: Dp, val alpha: Float)

/** Where a moon is and how big, as shares of the width of the sky. */
private class MoonPlace(val x: Float, val y: Float, val size: Float)

/** From the most read title to the least, with room for the names of the first ones. */
private val MOON_PLACES = listOf(
    MoonPlace(x = 0.67f, y = 0.22f, size = 0.34f),
    MoonPlace(x = 0.26f, y = 0.54f, size = 0.27f),
    MoonPlace(x = 0.27f, y = 0.13f, size = 0.24f),
    MoonPlace(x = 0.71f, y = 0.68f, size = 0.22f),
    MoonPlace(x = 0.45f, y = 0.88f, size = 0.14f),
    MoonPlace(x = 0.14f, y = 0.91f, size = 0.12f),
    MoonPlace(x = 0.92f, y = 0.50f, size = 0.1f),
)
private const val LABELED_MOONS = 4
private const val LABEL_WIDTH = 0.36f
private const val FAINT_STARS = 45
private const val MOST_BRIGHT_STARS = 40
