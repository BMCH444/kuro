package eu.kanade.tachiyomi.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.kuro.GlassBackdrop
import eu.kanade.presentation.kuro.glass
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled

/** Height of [KuroNavigationBar] without the system navigation bar below it. */
val KuroNavigationBarHeight = 84.dp

/** A glass bar floating over the tabs, where the moon of the logo rises behind the icon of the selected one. */
@Composable
fun KuroNavigationBar(
    tabs: List<TopLevelRoute>,
    selectedTab: TopLevelRoute,
    isVisible: Boolean,
    backdrop: GlassBackdrop,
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
    Row(
        modifier = modifier
            .graphicsLayer { translationY = size.height * hiddenFraction }
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 14.dp, end = 14.dp, bottom = BarMargin)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(KuroNavigationBarHeight - BarMargin)
            .glass(backdrop, CircleShape)
            .padding(horizontal = 8.dp)
            .selectableGroup(),
    ) {
        tabs.forEach { tab ->
            BarItem(
                options = tab.options(),
                isSelected = tab == selectedTab,
                badge = badge(tab),
                onClick = { onClickTab(tab) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun BarItem(
    options: TabOptions,
    isSelected: Boolean,
    badge: TabBadge?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        modifier = modifier.selectable(
            selected = isSelected,
            interactionSource = null,
            indication = null,
            role = Role.Tab,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        ),
    ) {
        TabIcon(options = options, isSelected = isSelected, badge = badge)
        Text(
            text = options.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TabIcon(
    options: TabOptions,
    isSelected: Boolean,
    badge: TabBadge?,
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
    ) {
        KuroNavigationIcon(icon = options.icon, isSelected = isSelected)
    }
}

data class TabBadge(
    val text: String,
    val description: String,
)

private val BarMargin = 14.dp
