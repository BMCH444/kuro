package eu.kanade.presentation.kuro

import android.os.SystemClock
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mihon.core.navigation.MangaRoute
import mihon.core.navigation.Navigator
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled
import kotlin.math.max
import kotlin.time.Duration.Companion.seconds

val LocalKuroCoverTransition = staticCompositionLocalOf<KuroCoverTransition?> { null }

/**
 * Grows the tapped cover into the cover at the top of the manga page, and shrinks it back when the page closes.
 *
 * Draws a copy above both pages instead of sharing the element between them, as that would add a second layout pass
 * to every page of the app.
 */
@Stable
class KuroCoverTransition(private val navigator: Navigator) {

    private var lastTouched: TouchedCover? = null

    /** The covers that manga pages grew out of, by the depth of the page. */
    private val openedFrom = mutableMapOf<Int, TouchedCover>()

    /** How far the cover of the current manga page is scrolled. Null when there is no such cover on screen. */
    internal var heroScroll: (() -> Float)? = null

    /** The manga whose page has its own cover on screen, ready to take over from the moving one. */
    private var shownHeroMangaId by mutableStateOf<Long?>(null)

    internal var isEnabled = false
    internal var heroHeight = 0f

    /** A back gesture moves the pages with the finger, so the cover stays out of it. */
    internal var lastGestureMillis = 0L

    internal fun onTouch(cover: TouchedCover) {
        lastTouched = cover
    }

    /** The manga whose page a cover is growing into. */
    private var openingMangaId: Long? = null

    /** Whether a moving cover hides the page's own one, which then has nothing to fade in from. */
    fun coversHeroOf(mangaId: Long): Boolean = openingMangaId == mangaId || opening()?.mangaId == mangaId

    internal fun onArrived() {
        openingMangaId = null
    }

    fun onHeroShown(mangaId: Long) {
        shownHeroMangaId = mangaId
    }

    internal suspend fun awaitHero(mangaId: Long) {
        withTimeoutOrNull(HERO_WAIT) { snapshotFlow { shownHeroMangaId }.first { it == mangaId } }
    }

    private fun opening(): TouchedCover? {
        val mangaId = (navigator.current as? MangaRoute)?.mangaId
        return lastTouched?.takeIf { isEnabled && it.mangaId == mangaId }
    }

    private fun closing(): TouchedCover? {
        val scroll = heroScroll?.invoke() ?: return null
        if (SystemClock.uptimeMillis() - lastGestureMillis < GESTURE_SETTLE_MILLIS) return null
        return openedFrom[navigator.routes.size + 1]
            ?.takeIf { isEnabled && scroll < heroHeight * MAX_SCROLLED_FRACTION }
    }

    fun openingTransform(): ContentTransform? {
        if (opening() == null) return null
        return fadeIn(tween(PAGE_FADE_MILLIS)) togetherWith fadeOut(tween(PAGE_FADE_MILLIS), targetAlpha = 1f)
    }

    fun closingTransform(): ContentTransform? {
        if (closing() == null) return null
        return fadeIn(tween(PAGE_FADE_MILLIS), initialAlpha = 1f) togetherWith fadeOut(tween(PAGE_FADE_MILLIS))
    }

    internal fun startOpening(): Flight? {
        val cover = opening() ?: return null
        openedFrom[navigator.routes.size] = cover
        lastTouched = null
        openingMangaId = cover.mangaId
        shownHeroMangaId = null
        return Flight(cover, isOpening = true, heroScroll = 0f)
    }

    internal fun startClosing(): Flight? {
        val cover = closing()
        val scroll = heroScroll?.invoke()
        openedFrom.keys.removeAll { it > navigator.routes.size }
        if (cover == null || scroll == null) return null
        return Flight(cover, isOpening = false, heroScroll = scroll)
    }
}

internal class TouchedCover(
    val mangaId: Long,
    val painter: Painter,
    val bounds: Rect,
)

internal class Flight(
    val cover: TouchedCover,
    val isOpening: Boolean,
    val heroScroll: Float,
) {
    val movement = Animatable(0f)
    val visibility = Animatable(if (isOpening) 1f else 0f)
}

/** Remembers a touched cover, for the manga page that the touch may open to grow out of it. */
fun Modifier.kuroCoverTransitionSource(
    mangaId: Long,
    painter: () -> Painter?,
): Modifier = composed {
    val transition = LocalKuroCoverTransition.current ?: return@composed Modifier
    val placed = remember {
        object {
            var coordinates: LayoutCoordinates? = null
        }
    }
    Modifier
        .onGloballyPositioned { placed.coordinates = it }
        .pointerInput(transition, mangaId) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val coordinates = placed.coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                val shown = painter()?.takeIf { it.intrinsicSize.isSpecified } ?: return@awaitEachGesture
                val bounds = Rect(coordinates.positionInWindow(), coordinates.size.toSize())
                transition.onTouch(TouchedCover(mangaId, shown, bounds))
            }
        }
}

/** The layer that [transition] draws the moving cover on. Goes above the pages, with the same bounds. */
@Composable
fun KuroCoverTransitionLayer(
    transition: KuroCoverTransition,
    navigator: Navigator,
    isAllowed: Boolean,
    modifier: Modifier = Modifier,
) {
    var flight by remember { mutableStateOf<Flight?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val hasMotion = LocalKuroMotionEnabled.current
    val background = MaterialTheme.colorScheme.background
    val heroHeight = with(LocalDensity.current) { kuroHeroHeight().toPx() }
    transition.isEnabled = hasMotion && isAllowed
    transition.heroHeight = heroHeight

    val gestures = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher.transitionState
    LaunchedEffect(transition, gestures) {
        // The state it starts with says nothing of a gesture
        gestures.drop(1).collect { transition.lastGestureMillis = SystemClock.uptimeMillis() }
    }
    LaunchedEffect(transition, navigator) {
        var previousDepth = navigator.routes.size
        snapshotFlow { navigator.routes.toList() }.collect { routes ->
            val started = when (routes.size) {
                previousDepth + 1 -> transition.startOpening()
                previousDepth - 1 -> transition.startClosing()
                else -> null
            }
            previousDepth = routes.size
            if (started != null) flight = started
        }
    }
    LaunchedEffect(flight) {
        val current = flight ?: return@LaunchedEffect
        if (!current.isOpening) launch { current.visibility.animateTo(1f, tween(APPEAR_MILLIS)) }
        current.movement.animateTo(1f, tween(MOVE_MILLIS, easing = FastOutSlowInEasing))
        if (current.isOpening) {
            transition.awaitHero(current.cover.mangaId)
            current.visibility.animateTo(0f, tween(HANDOVER_MILLIS))
        }
        transition.onArrived()
        flight = null
    }

    val outline = remember { Path() }
    Canvas(
        modifier = modifier.onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        val current = flight ?: return@Canvas
        val hero = Rect(Offset(0f, -current.heroScroll), Size(size.width, heroHeight))
        val source = current.cover.bounds.translate(-origin)
        val heroShare = if (current.isOpening) current.movement.value else 1f - current.movement.value
        drawFlight(
            painter = current.cover.painter,
            bounds = lerp(source, hero, heroShare),
            heroShare = heroShare,
            alpha = current.visibility.value,
            background = background,
            outline = outline,
        )
    }
}

private fun DrawScope.drawFlight(
    painter: Painter,
    bounds: Rect,
    heroShare: Float,
    alpha: Float,
    background: Color,
    outline: Path,
) {
    val corner = CornerRadius(lerp(SourceCorner.toPx(), 0f, heroShare))
    outline.reset()
    outline.addRoundRect(RoundRect(bounds, corner))
    clipPath(outline) {
        drawCover(painter, bounds, lerp(0f, HERO_COVER_VERTICAL_BIAS, heroShare), alpha)
        drawRect(
            brush = heroScrim(background, startY = bounds.top, endY = bounds.bottom),
            topLeft = bounds.topLeft,
            size = bounds.size,
            alpha = alpha * heroShare,
        )
    }
}

private fun DrawScope.drawCover(painter: Painter, bounds: Rect, verticalBias: Float, alpha: Float) {
    val image = painter.intrinsicSize
    val scale = max(bounds.width / image.width, bounds.height / image.height)
    val drawn = image * scale
    val left = bounds.left + (bounds.width - drawn.width) / 2
    val top = bounds.top + (bounds.height - drawn.height) / 2 * (1f + verticalBias)
    translate(left, top) {
        with(painter) { draw(drawn, alpha) }
    }
}

private const val MOVE_MILLIS = 380
private const val APPEAR_MILLIS = 70
private const val HANDOVER_MILLIS = 180
private val HERO_WAIT = 1.5.seconds
private const val GESTURE_SETTLE_MILLIS = 100L
private const val PAGE_FADE_MILLIS = 260

private const val MAX_SCROLLED_FRACTION = 0.6f
private val SourceCorner = 14.dp
