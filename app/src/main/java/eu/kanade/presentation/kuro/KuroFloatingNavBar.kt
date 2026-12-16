package eu.kanade.presentation.kuro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.LocalKuroMotionEnabled
import eu.kanade.tachiyomi.ui.home.TopLevelRoute

@Composable
fun KuroFloatingNavBar(
    tabs: List<TopLevelRoute>,
    selectedTab: TopLevelRoute,
    onSelectTab: (TopLevelRoute) -> Unit,
    badgeProvider: @Composable (TopLevelRoute) -> (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    badgeCountProvider: @Composable (TopLevelRoute) -> Int = { 0 },
) {
    val motion = LocalKuroMotionEnabled.current
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val barBorder = remember(primary, tertiary, outlineVariant) {
        Brush.linearGradient(
            listOf(
                primary.copy(alpha = 0.42f),
                tertiary.copy(alpha = 0.22f),
                outlineVariant.copy(alpha = 0.28f),
            ),
        )
    }
    val activePillBrush = remember(primaryContainer, secondaryContainer) {
        Brush.horizontalGradient(listOf(primaryContainer, secondaryContainer))
    }
    val transparentBrush = remember { Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, barBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tabs.forEach { tab ->
                    val selected = selectedTab == tab
                    val options = tab.options(selected)
                    val badgeCount = badgeCountProvider(tab)
                    val badge = if (badgeCount == 0) badgeProvider(tab) else null
                    val interactionSource = remember(tab) { MutableInteractionSource() }

                    val weight by animateFloatAsState(
                        targetValue = if (selected) 2.15f else 1f,
                        animationSpec = if (motion) {
                            spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            )
                        } else {
                            snap()
                        },
                        label = "nav_pill_weight",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 0.96f,
                        animationSpec = if (motion) spring(Spring.DampingRatioMediumBouncy) else snap(),
                        label = "nav_icon_scale",
                    )

                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .clip(RoundedCornerShape(24.dp))
                            .kuroSpringPress(interactionSource = interactionSource, pressedScale = 0.92f)
                            .background(brush = if (selected) activePillBrush else transparentBrush)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tab)
                                },
                            )
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            val iconComposable: @Composable () -> Unit = {
                                Icon(
                                    painter = options.icon,
                                    contentDescription = options.title,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                )
                            }
                            if (!selected && badgeCount > 0) {
                                val badgeText = if (badgeCount > 99) "99+" else badgeCount.toString()
                                BadgedBox(
                                    badge = {
                                        Badge {
                                            Text(
                                                text = badgeText,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Clip,
                                            )
                                        }
                                    },
                                ) {
                                    iconComposable()
                                }
                            } else if (!selected && badge != null) {
                                BadgedBox(badge = { badge() }) { iconComposable() }
                            } else {
                                iconComposable()
                            }

                            AnimatedVisibility(
                                visible = selected,
                                enter = if (motion) fadeIn() + expandHorizontally() else fadeIn(),
                                exit = if (motion) fadeOut() + shrinkHorizontally() else fadeOut(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = options.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (badgeCount > 0) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        val badgeText = if (badgeCount > 99) "99+" else badgeCount.toString()
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.error,
                                        ) {
                                            Text(
                                                text = badgeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onError,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Clip,
                                                modifier = Modifier.padding(
                                                    horizontal = 4.dp,
                                                    vertical = 1.dp,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
