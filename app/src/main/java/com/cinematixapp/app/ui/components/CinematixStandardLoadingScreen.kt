package com.cinematixapp.app.ui.components

import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.cinematixapp.app.ui.theme.CinematixBackground

@Composable
fun CinematixStandardLoadingScreen() {
    val transition = rememberInfiniteTransition(label = "standard_loading_shimmer")

    // Rule 2: Use a single LazyColumn as Root
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CinematixBackground)
    ) {
        // 1. Detailed Hero Section Placeholder
        item {
            DetailedShimmerHero(transition = transition)
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }

        // 2. Carousel Sections (Using the shared StandardShimmerCarousel for consistency)
        items(4) {
            StandardShimmerCarousel()
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun DetailedShimmerHero(transition: InfiniteTransition? = null) {
    val configuration = LocalConfiguration.current
    val heroHeight = configuration.screenHeightDp.dp * 0.65f
    val shimmer = shimmerBrush(transition = transition)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
    ) {
        // Background Shimmer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(shimmer)
        )

        // Gradient Overlay (Smooth and simple)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to CinematixBackground,
                        0.4f to CinematixBackground.copy(alpha = 0.6f),
                        1.0f to Color.Transparent,
                        startY = Float.POSITIVE_INFINITY,
                        endY = 0f
                    )
                )
        )

        // 2. Center/Bottom Content Placeholder (Ultra Minimalist - Shahid Style)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 100.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Only the Main Logo/Title Box (No text lines below it)
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(shimmer)
            )
        }

        // 3. Action Buttons & Indicators Placeholder
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                // My List Button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(shimmer)
                )

                Spacer(modifier = Modifier.width(16.dp))

                // Primary Button (Watch Now)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(shimmer)
                )

                Spacer(modifier = Modifier.width(16.dp))

                // More Info Button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(shimmer)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Pager Indicators
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(5) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (it == 0) 24.dp else 8.dp, 6.dp)
                            .clip(CircleShape)
                            .background(shimmer)
                    )
                }
            }
        }
    }
}