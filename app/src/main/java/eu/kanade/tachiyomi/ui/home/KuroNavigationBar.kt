package eu.kanade.tachiyomi.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled
import kotlin.math.abs
import kotlin.math.roundToInt

/** Height of [KuroNavigationBar] without the system navigation bar below it. */
val KuroNavigationBarHeight = 92.dp

/** A floating bar where a moon glides to the selected tab, taking a bite out of the bar as it passes. */
@Composable
fun KuroNavigationBar(
    tabs: List<TopLevelRoute>,
    selectedTab: TopLevelRoute,
    isVisible: Boolean,
    badge: @Composable (TopLevelRoute) -> TabBadge?,
    onClickTab: (TopLevelRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasMotion = LocalKuroMotionEnabled.current
    val hiddenFraction by animateFloatAsState(
        targetValue = if (isVisible) 0f else 1f,
        animationSpec = if (hasMotion) spring(stiffness = 500f) else snap(),
        label = "bar_hidden",
    )
    // Counted in tabs, so 1.5 is halfway between the second and the third
    val moonPosition by animateFloatAsState(
        targetValue = tabs.indexOf(selectedTab).coerceAtLeast(0).toFloat(),
        animationSpec = if (hasMotion) spring(dampingRatio = 0.68f, stiffness = 260f) else snap(),
        label = "moon_position",
    )
    val background = MaterialTheme.colorScheme.background

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = size.height * hiddenFraction }
            .background(Brush.verticalGradient(listOf(Color.Transparent, background.copy(alpha = 0.92f))))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .height(KuroNavigationBarHeight)
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            .widthIn(max = 460.dp),
    ) {
        BarWithMoon(tabCount = tabs.size, moonPosition = { moonPosition })
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = SidePadding)
                .selectableGroup(),
        ) {
            tabs.forEachIndexed { index, tab ->
                BarItem(
                    options = tab.options(isSelected = tab == selectedTab),
                    isSelected = tab == selectedTab,
                    badge = badge(tab),
                    moonNearness = { (1f - abs(moonPosition - index)).coerceIn(0f, 1f) },
                    onClick = { onClickTab(tab) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun BarWithMoon(
    tabCount: Int,
    moonPosition: () -> Float,
) {
    val colors = MaterialTheme.colorScheme
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val tabWidth = (size.width - SidePadding.toPx() * 2) / tabCount
        val fromStart = SidePadding.toPx() + tabWidth * (moonPosition() + 0.5f)
        val travelled = abs(moonPosition() - moonPosition().roundToInt())
        val moonRadius = MoonRadius.toPx() * (1f - travelled * 0.45f)
        val moonCenter = Offset(
            x = if (isRtl) size.width - fromStart else fromStart,
            y = MoonRadius.toPx() + travelled * 14.dp.toPx(),
        )
        val barTop = BarTop.toPx()

        drawRoundRect(
            color = colors.surfaceContainerHigh,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, size.height - barTop),
            cornerRadius = CornerRadius(26.dp.toPx()),
        )
        drawCircle(
            color = Color.Black,
            radius = moonRadius + 5.dp.toPx(),
            center = moonCenter,
            blendMode = BlendMode.Clear,
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(lerp(colors.primary, Color.White, 0.25f), colors.primary),
                start = moonCenter - Offset(moonRadius, moonRadius),
                end = moonCenter + Offset(moonRadius, moonRadius),
            ),
            radius = moonRadius,
            center = moonCenter,
        )
        val craterColor = colors.onPrimary.copy(alpha = 0.1f)
        drawCircle(craterColor, moonRadius * 0.22f, moonCenter + Offset(moonRadius * 0.52f, -moonRadius * 0.46f))
        drawCircle(craterColor, moonRadius * 0.14f, moonCenter + Offset(-moonRadius * 0.62f, moonRadius * 0.3f))
        drawCircle(craterColor, moonRadius * 0.1f, moonCenter + Offset(moonRadius * 0.3f, moonRadius * 0.72f))
    }
}

@Composable
private fun BarItem(
    options: TabOptions,
    isSelected: Boolean,
    badge: TabBadge?,
    moonNearness: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = modifier
            .selectable(
                selected = isSelected,
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(bottom = 9.dp),
    ) {
        BadgedBox(
            badge = {
                if (badge != null) {
                    Badge {
                        Text(
                            text = badge.text,
                            modifier = Modifier.semantics { contentDescription = badge.description },
                        )
                    }
                }
            },
            modifier = Modifier.offset { IntOffset(0, -(IconRise.toPx() * moonNearness()).roundToInt()) },
        ) {
            Icon(
                painter = options.icon,
                contentDescription = null,
                tint = lerp(colors.onSurfaceVariant, colors.onPrimary, moonNearness()),
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = options.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = lerp(colors.onSurfaceVariant, colors.primary, moonNearness()),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

data class TabBadge(
    val text: String,
    val description: String,
)

private val SidePadding = 14.dp
private val MoonRadius = 24.dp
private val BarTop = 18.dp
private val IconRise = 21.dp
