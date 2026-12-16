package eu.kanade.presentation.kuro

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Composable
fun rememberKuroShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "kuro_skeleton_shimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "kuro_skeleton_translate",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate - 300f, 0f),
        end = Offset(translate, 300f),
    )
}

@Composable
fun KuroSkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    brush: Brush = rememberKuroShimmerBrush(),
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush),
    )
}

@Composable
fun KuroHomeSkeleton(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val brush = rememberKuroShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        KuroSkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            shape = RoundedCornerShape(20.dp),
            brush = brush,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(3) {
                KuroSkeletonBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp),
                    shape = RoundedCornerShape(14.dp),
                    brush = brush,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            KuroSkeletonBox(
                modifier = Modifier
                    .width(150.dp)
                    .height(20.dp),
                shape = RoundedCornerShape(6.dp),
                brush = brush,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(3) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f),
                            shape = RoundedCornerShape(12.dp),
                            brush = brush,
                        )
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(12.dp),
                            shape = RoundedCornerShape(4.dp),
                            brush = brush,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun KuroBrowseGridSkeleton(
    contentPadding: PaddingValues,
    columns: Int = 2,
    modifier: Modifier = Modifier,
) {
    val brush = rememberKuroShimmerBrush()
    val safeColumns = columns.coerceIn(2, 4)
    val rows = 3
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(start = 10.dp, top = 12.dp, end = 10.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(safeColumns) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f),
                            shape = RoundedCornerShape(14.dp),
                            brush = brush,
                        )
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(12.dp),
                            shape = RoundedCornerShape(4.dp),
                            brush = brush,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KuroBrowseStorefrontSkeleton(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val brush = rememberKuroShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KuroSkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            shape = RoundedCornerShape(24.dp),
            brush = brush,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(3) {
                KuroSkeletonBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp),
                    shape = RoundedCornerShape(17.dp),
                    brush = brush,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            KuroSkeletonBox(
                modifier = Modifier
                    .width(136.dp)
                    .height(18.dp),
                shape = RoundedCornerShape(6.dp),
                brush = brush,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(3) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f),
                            shape = RoundedCornerShape(14.dp),
                            brush = brush,
                        )
                        KuroSkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth(0.78f)
                                .height(11.dp),
                            shape = RoundedCornerShape(4.dp),
                            brush = brush,
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            KuroSkeletonBox(
                modifier = Modifier
                    .width(150.dp)
                    .height(18.dp),
                shape = RoundedCornerShape(6.dp),
                brush = brush,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(2) {
                    KuroSkeletonBox(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(2f / 3f),
                        shape = RoundedCornerShape(14.dp),
                        brush = brush,
                    )
                }
            }
        }
    }
}
