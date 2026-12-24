package eu.kanade.presentation.kuro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.domain.kuro.KuroAchievement
import eu.kanade.domain.kuro.KuroMoment
import eu.kanade.tachiyomi.data.kuro.KuroMomentImageSaver
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalKuroMotionEnabled

@Composable
fun KuroMeStatsRow(
    libraryCount: Int,
    streakDays: Int,
    readTime: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
    ) {
        val figures = listOf(
            readTime to MR.strings.kuro_me_read_time,
            streakDays.toString() to MR.strings.kuro_me_streak,
            libraryCount.toString() to MR.strings.kuro_me_in_library,
        )
        figures.forEach { (figure, label) ->
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = figure,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun KuroMeBadges(
    achievements: List<KuroAchievement>,
    onClick: () -> Unit,
) {
    val unlockedCount = achievements.count { it.unlocked }
    val closestFirst = remember(achievements) {
        achievements.sortedWith(
            compareByDescending<KuroAchievement> { it.unlocked }.thenByDescending { it.fraction },
        )
    }
    MeSection(
        title = stringResource(MR.strings.kuro_me_badges),
        detail = stringResource(MR.strings.kuro_stats_achievements_count, unlockedCount, achievements.size),
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(closestFirst, key = { it.id }) { achievement ->
                Badge(achievement = achievement, onClick = onClick)
            }
        }
    }
}

@Composable
private fun Badge(
    achievement: KuroAchievement,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val (title, description) = kuroAchievementText(achievement.id)
    val hasMotion = LocalKuroMotionEnabled.current
    var hasSpun by rememberSaveable(achievement.unlocked) { mutableStateOf(!achievement.unlocked) }
    val spin = remember { Animatable(0f) }
    LaunchedEffect(achievement.unlocked) {
        if (hasSpun) return@LaunchedEffect
        hasSpun = true
        if (hasMotion) spin.animateTo(360f, tween(SPIN_MILLIS, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .graphicsLayer {
                    rotationY = spin.value
                    cameraDistance = 12f * density
                },
        ) {
            CircularProgressIndicator(
                progress = { achievement.fraction },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 3.dp,
                trackColor = colors.surfaceContainerHighest,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (achievement.unlocked) colors.primaryContainer else colors.surfaceContainer),
            ) {
                Text(
                    text = achievement.target.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (achievement.unlocked) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val SPIN_MILLIS = 900

private val KuroAchievement.fraction: Float
    get() = if (target > 0) (current.toFloat() / target).coerceIn(0f, 1f) else 0f

@Composable
fun KuroMeMoments(
    moments: List<KuroMoment>,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    MeSection(title = stringResource(MR.strings.kuro_moments_title)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(moments, key = { it.id }) { moment ->
                val imageFile = remember(moment.imageFileName) {
                    KuroMomentImageSaver.resolveImageFile(context, moment.imageFileName)
                }
                AsyncImage(
                    model = imageFile,
                    contentDescription = moment.mangaTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(96.dp)
                        .height(132.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(role = Role.Button, onClick = onClick),
                )
            }
        }
    }
}

@Composable
private fun MeSection(
    title: String,
    detail: String? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        content()
    }
}
