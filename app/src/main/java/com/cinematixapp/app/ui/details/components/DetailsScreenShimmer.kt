package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cinematixapp.app.ui.components.shimmerBrush
import com.cinematixapp.app.ui.theme.DetailsSpacing
import com.cinematixapp.app.ui.details.components.ignoreHorizontalParentPadding

@Composable
fun DetailsScreenShimmerSkeleton(contentType: String? = null) {
    val isSeries = (contentType == "series" || contentType == "tv")
    val shimmer = shimmerBrush()

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false
    ) {
        // 1. Hero Shimmer
        item(span = { GridItemSpan(3) }) {
            Column(modifier = Modifier.ignoreHorizontalParentPadding(20.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clipToBounds()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black,
                                        0.65f to Color.Black,
                                        1.0f to Color.Transparent
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                        .background(shimmer)
                )
                Spacer(modifier = Modifier.height(DetailsSpacing.HeroToButtons))
            }
        }

        // 2. Main Action Buttons Shimmer
        item(span = { GridItemSpan(3) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = DetailsSpacing.ButtonsVerticalPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // My List Button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(shimmer)
                )

                Spacer(modifier = Modifier.width(16.dp))

                // Play Button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(shimmer)
                )

                Spacer(modifier = Modifier.width(16.dp))

                // More Button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(shimmer)
                )
            }
        }

        // 2.1 Season Selector Shimmer (Series Only)
        if (isSeries) {
            item(span = { GridItemSpan(3) }) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .width(140.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shimmer)
                )
            }
        }

        // 3. Metadata Section Shimmer
        item(span = { GridItemSpan(3) }) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                // Language Badge
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Spacer(Modifier.height(DetailsSpacing.BadgeToMetadata))

                // Metadata Line
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )

                Spacer(modifier = Modifier.height(DetailsSpacing.MetadataToDescription))

                // Description Lines
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                
                Spacer(modifier = Modifier.height(DetailsSpacing.DescriptionToCast))
                
                // Cast Line
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
            }
        }

        // 4. Secondary Actions Divider & Row
        item(span = { GridItemSpan(3) }) {
            Column {
                HorizontalDivider(
                    modifier = Modifier.padding(top = DetailsSpacing.DividerTopPadding),
                    color = Color.White.copy(alpha = 0.05f),
                    thickness = 1.dp
                )
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = DetailsSpacing.SecondaryActionsPadding, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    repeat(if (isSeries) 2 else 3) { // Series usually has 2-3 icons
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(shimmer)
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(shimmer)
                            )
                        }
                    }
                }
            }
        }

        // 5. Tabs Shimmer
        item(span = { GridItemSpan(3) }) {
            Column(modifier = Modifier.ignoreHorizontalParentPadding(20.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (isSeries) 100.dp else 70.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmer)
                    )
                    Box(
                        modifier = Modifier
                            .width(if (isSeries) 70.dp else 90.dp)
                            .height(20.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(shimmer)
                    )
                    if (isSeries) {
                        Box(
                            modifier = Modifier
                                .width(90.dp)
                                .height(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(shimmer)
                        )
                    }
                }
                HorizontalDivider(color = Color.White.copy(0.05f), thickness = 0.5.dp)
            }
        }

        // 6. Grid Content Shimmer
        if (isSeries) {
            // Episode Cards Shimmer
            items(4, span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(96.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(0.03f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 135.dp, height = 76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(shimmer)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(shimmer)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(shimmer)
                        )
                    }
                }
            }
        } else {
            // Movie/Similar Content Shimmer
            items(9) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 8.dp)
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(shimmer)
                )
            }
        }
    }
}

@Preview
@Composable
fun MovieDetailsShimmerPreview() {
    DetailsScreenShimmerSkeleton(contentType = "movie")
}

@Preview
@Composable
fun SeriesDetailsShimmerPreview() {
    DetailsScreenShimmerSkeleton(contentType = "series")
}
