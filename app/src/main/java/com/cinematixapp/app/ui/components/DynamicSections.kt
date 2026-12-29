package com.cinematixapp.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ResolvedCarousel
import com.cinematixapp.app.ui.theme.CinematixCyan

@Composable
fun DynamicSection(
    section: ResolvedCarousel,
    onItemClick: (String, String) -> Unit,
    onViewAllClick: (List<Content>) -> Unit
) {
    when (section.displayType) {
        "top10_ranking" -> {
            Top10CarouselSection(
                items = section.items,
                onItemClick = onItemClick,
                pageKey = section.id
            )
        }
        "horizontal_card" -> {
            HorizontalCardsSection(
                title = section.title,
                items = section.items,
                isNew = section.isNew,
                onItemClick = onItemClick,
                onViewAllClick = { onViewAllClick(section.items) }
            )
        }
        "hero_showcase" -> {
            HeroShowcaseSection(
                items = section.items,
                onItemClick = onItemClick
            )
        }
        "hybrid" -> {
            HybridSection(
                title = section.title,
                items = section.items,
                isNew = section.isNew,
                onItemClick = onItemClick,
                onViewAllClick = onViewAllClick
            )
        }
        else -> { // Default to vertical_poster
            StandardVerticalCarousel(
                title = section.title,
                items = section.items,
                showEpisodeBadge = section.isLatest,
                isNew = section.isNew,
                showRanking = section.showRanking,
                onItemClick = onItemClick,
                onViewAllClick = onViewAllClick
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    isNew: Boolean = false,
    onViewAllClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .background(CinematixCyan)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            if (isNew) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Red)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(stringResource(R.string.badge_new), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        TextButton(onClick = onViewAllClick) {
            Text(stringResource(R.string.action_see_all), color = CinematixCyan)
        }
    }
}

@Composable
fun HorizontalCardsSection(
    title: String,
    items: List<Content>,
    isNew: Boolean = false,
    onItemClick: (String, String) -> Unit,
    onViewAllClick: () -> Unit
) {
    // التعديل: إضافة rememberLazyListState لضمان استرجاع المكان الدقيق عند الرجوع
    val listState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        SectionHeader(title = title, isNew = isNew, onViewAllClick = onViewAllClick)
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.safeId }) { content ->
                BackdropCarouselCard(
                    content = content,
                    onClick = onItemClick
                )
            }
        }
    }
}

@Composable
fun HorizontalMovieCard(
    content: Content,
    ranking: Int? = null,
    onClick: (String, String) -> Unit
) {
    val cardWidth = 240.dp
    val cardHeight = 135.dp // 16:9

    Card(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clickable { onClick(content.safeId, content.type) },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D24))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val shimmer = shimmerBrush()
            
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(content.horizontalPoster ?: content.backdrop.ifEmpty { content.poster })
                    .crossfade(true)
                    .build(),
                loading = {
                    Box(modifier = Modifier.fillMaxSize().background(shimmer))
                },
                error = {
                    Box(modifier = Modifier.fillMaxSize().background(shimmer))
                },
                contentDescription = content.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                        )
                    )
            )
            Text(
                text = content.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (ranking != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(24.dp)
                        .background(Color.Black.copy(alpha = 0.8f), androidx.compose.foundation.shape.CircleShape)
                        .border(1.dp, CinematixCyan, androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$ranking",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@Composable
fun HeroShowcaseSection(
    items: List<Content>,
    onItemClick: (String, String) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            contentPadding = PaddingValues(horizontal = 32.dp),
            pageSpacing = 16.dp,
            // التعديل: إضافة key ضروري جداً لكي لا يفقد الـ Pager الصفحة الحالية عند الرجوع
            key = { page -> items.getOrNull(page)?.safeId ?: page }
        ) { page ->
            val content = items[page]
            Card(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onItemClick(content.safeId, content.type) },
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val shimmer = shimmerBrush()
                    
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                            .data(content.backdrop.ifEmpty { content.poster })
                            .crossfade(true)
                            .build(),
                        loading = {
                            Box(modifier = Modifier.fillMaxSize().background(shimmer))
                        },
                        error = {
                            Box(modifier = Modifier.fillMaxSize().background(shimmer))
                        },
                        contentDescription = content.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = content.title,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}