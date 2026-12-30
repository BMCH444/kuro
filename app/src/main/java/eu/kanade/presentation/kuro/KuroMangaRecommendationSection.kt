package eu.kanade.presentation.kuro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.domain.kuro.KuroRecommendationReason
import eu.kanade.domain.kuro.KuroRecommendationReasonType
import eu.kanade.domain.kuro.KuroRecommendedManga
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun recommendationReasonText(reason: KuroRecommendationReason): String {
    return when (reason.type) {
        KuroRecommendationReasonType.AUTHOR_MATCH ->
            stringResource(MR.strings.kuro_rec_reason_author, reason.detail)
        KuroRecommendationReasonType.ARTIST_MATCH ->
            stringResource(MR.strings.kuro_rec_reason_artist, reason.detail)
        KuroRecommendationReasonType.GENRE_MATCH ->
            stringResource(MR.strings.kuro_rec_reason_genres, reason.detail)
        KuroRecommendationReasonType.SIMILAR_TO_FAVORITE ->
            stringResource(MR.strings.kuro_rec_reason_similar, reason.detail)
        KuroRecommendationReasonType.DISCOVERY ->
            stringResource(MR.strings.kuro_rec_reason_discovery)
    }
}

@Composable
fun KuroStarRatingBar(
    rating: Int,
    onSelectRating: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        (1..5).forEach { star ->
            val filled = star <= rating
            val interactionSource = remember { MutableInteractionSource() }
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectRating(star)
                },
                interactionSource = interactionSource,
                modifier = Modifier
                    .size(32.dp)
                    .kuroSpringPress(interactionSource, pressedScale = 0.86f),
            ) {
                Icon(
                    painter = painterResource(
                        if (filled) R.drawable.ic_kuro_star_filled else R.drawable.ic_kuro_star_outline,
                    ),
                    contentDescription = "$star",
                    tint = if (filled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    },
                    modifier = Modifier
                        .size(20.dp)
                        .kuroBounceOnTrigger(filled),
                )
            }
        }
    }
}

@Composable
fun KuroLikeDislikeRow(
    isLiked: Boolean,
    isDisliked: Boolean,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val likeInteraction = remember { MutableInteractionSource() }
    val dislikeInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleLike()
            },
            interactionSource = likeInteraction,
            modifier = Modifier
                .size(34.dp)
                .kuroSpringPress(likeInteraction, pressedScale = 0.88f),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (isLiked) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (isLiked) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_kuro_thumb_up),
                contentDescription = stringResource(MR.strings.kuro_rec_like),
                modifier = Modifier
                    .size(16.dp)
                    .kuroBounceOnTrigger(isLiked),
            )
        }

        FilledTonalIconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleDislike()
            },
            interactionSource = dislikeInteraction,
            modifier = Modifier
                .size(34.dp)
                .kuroSpringPress(dislikeInteraction, pressedScale = 0.88f),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (isDisliked) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (isDisliked) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_kuro_thumb_down),
                contentDescription = stringResource(MR.strings.kuro_rec_dislike),
                modifier = Modifier
                    .size(16.dp)
                    .kuroBounceOnTrigger(isDisliked),
            )
        }
    }
}

@Composable
fun KuroRatingCard(
    userRating: Int,
    isLiked: Boolean,
    isDisliked: Boolean,
    onSelectRating: (Int) -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(MR.strings.kuro_rec_your_rating),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                KuroStarRatingBar(
                    rating = userRating,
                    onSelectRating = onSelectRating,
                )
                KuroLikeDislikeRow(
                    isLiked = isLiked,
                    isDisliked = isDisliked,
                    onToggleLike = onToggleLike,
                    onToggleDislike = onToggleDislike,
                )
            }
        }
    }
}

@Composable
fun KuroMangaRecommendationSection(
    userRating: Int,
    isLiked: Boolean,
    isDisliked: Boolean,
    similarManga: List<KuroRecommendedManga>,
    onSelectRating: (Int) -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onClickSimilarManga: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KuroRatingCard(
            userRating = userRating,
            isLiked = isLiked,
            isDisliked = isDisliked,
            onSelectRating = onSelectRating,
            onToggleLike = onToggleLike,
            onToggleDislike = onToggleDislike,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (similarManga.isNotEmpty()) {
            Text(
                text = stringResource(MR.strings.kuro_rec_similar_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = similarManga,
                    key = { "sim_${it.manga.id}" },
                ) { item ->
                    Column(
                        modifier = Modifier
                            .width(114.dp)
                            .clickable { onClickSimilarManga(item.manga.id) },
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MangaCover.Book(
                            data = item.manga.asMangaCover(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            onClick = { onClickSimilarManga(item.manga.id) },
                        )
                        Text(
                            text = item.manga.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = recommendationReasonText(item.reason),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
