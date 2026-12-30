package eu.kanade.presentation.kuro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.manga.components.rememberTitleCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled
import tachiyomi.domain.manga.model.MangaCover as MangaCoverData

/** A cover filling the top of a page and fading into its background. */
@Composable
fun KuroHeroCover(
    cover: MangaCoverData,
    topPadding: Dp,
    onClick: () -> Unit,
    scrollOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
    fadesIn: Boolean = true,
    onCoverShown: () -> Unit = {},
) {
    val context = LocalContext.current
    val motion = LocalKuroMotionEnabled.current
    val background = MaterialTheme.colorScheme.background
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val request = remember(cover) {
        ImageRequest.Builder(context)
            .data(cover)
            .crossfade(fadesIn)
            .build()
    }
    var isLowResolution by remember(cover) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clipToBounds()
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        AsyncImage(
            model = request,
            contentDescription = stringResource(MR.strings.manga_cover),
            error = cover.title?.let { rememberTitleCover(it, showsTitle = false) },
            contentScale = ContentScale.Crop,
            alignment = CoverAlignment,
            onSuccess = {
                isLowResolution = it.result.image.width < windowWidth * MIN_COVER_WIDTH_FRACTION
                onCoverShown()
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (motion) {
                        val scrolled = scrollOffsetProvider()
                        val zoom = 1f + SCROLL_ZOOM * (scrolled / size.height)
                        translationY = scrolled * PARALLAX_FACTOR
                        scaleX = zoom
                        scaleY = zoom
                    }
                }
                .then(if (isLowResolution) Modifier.blur(24.dp).alpha(0.5f) else Modifier),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    heroScrim(background),
                ),
        )
        if (isLowResolution) {
            MangaCover.Book(
                data = request,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding)
                    .fillMaxWidth(0.28f),
            )
        }
    }
}

@Composable
@ReadOnlyComposable
fun kuroHeroHeight(): Dp {
    val windowSize = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        min(windowSize.width.toDp() * HERO_HEIGHT_TO_WIDTH, windowSize.height.toDp() * HERO_MAX_WINDOW_FRACTION)
            .coerceAtLeast(HeroMinHeight)
    }
}

/** Fades a cover into the page below it, darkest behind the page's bar and title. */
internal fun heroScrim(
    background: Color,
    startY: Float = 0f,
    endY: Float = Float.POSITIVE_INFINITY,
): Brush = Brush.verticalGradient(
    0f to background.copy(alpha = 0.75f),
    0.16f to background.copy(alpha = 0.5f),
    0.3f to Color.Transparent,
    0.38f to Color.Transparent,
    0.6f to background.copy(alpha = 0.72f),
    0.75f to background.copy(alpha = 0.86f),
    1f to background,
    startY = startY,
    endY = endY,
)

// Leaves room for the top bar and the title on a phone held sideways
private val HeroMinHeight = 260.dp
private const val HERO_HEIGHT_TO_WIDTH = 1.25f
private const val HERO_MAX_WINDOW_FRACTION = 0.58f
private const val MIN_COVER_WIDTH_FRACTION = 0.4f
private const val PARALLAX_FACTOR = 0.35f
private const val SCROLL_ZOOM = 0.12f

// Faces are usually in the upper half of a cover
internal const val HERO_COVER_VERTICAL_BIAS = -0.6f
private val CoverAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = HERO_COVER_VERTICAL_BIAS)
