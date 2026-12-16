package eu.kanade.presentation.kuro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.LocalKuroCinematicUi
import eu.kanade.tachiyomi.R
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

enum class KuroGestureHudType {
    BRIGHTNESS,
    VOLUME,
}

@Immutable
data class KuroGestureHudState(
    val type: KuroGestureHudType,
    val percent: Int,
)

@Composable
fun KuroReaderGestureHud(
    state: KuroGestureHudState?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state != null,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 20.dp),
    ) {
        if (state == null) return@AnimatedVisibility
        val iconRes = when (state.type) {
            KuroGestureHudType.BRIGHTNESS -> R.drawable.ic_kuro_brightness
            KuroGestureHudType.VOLUME -> R.drawable.ic_kuro_volume
        }
        val labelRes = when (state.type) {
            KuroGestureHudType.BRIGHTNESS -> MR.strings.kuro_reader_gesture_brightness
            KuroGestureHudType.VOLUME -> MR.strings.kuro_reader_gesture_volume
        }
        val clamped = state.percent.coerceIn(0, 100)
        val cinematic = LocalKuroCinematicUi.current

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(if (cinematic) 22.dp else 20.dp),
            tonalElevation = 6.dp,
            shadowElevation = if (cinematic) 10.dp else 6.dp,
            border = if (cinematic) BorderStroke(1.dp, rememberKuroGlassBorderBrush(highlighted = true)) else null,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.width(148.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "$clamped%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { clamped / 100f },
                        modifier = Modifier
                            .width(148.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}
