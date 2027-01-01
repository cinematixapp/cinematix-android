package com.cinematixapp.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.singleClickable
import com.cinematixapp.app.utils.ultraGlassMorphism

/**
 * المكون الموحد للبوستر العمودي (Vertical Poster) المستخدم في جميع الكاروسيلات التقليدية والشبكات.
 */
@Composable
fun StandardMediaCard(
    content: Content,
    itemWidth: Dp? = null,
    showEpisodeBadge: Boolean = true,
    ranking: Int? = null,
    contentScale: ContentScale = ContentScale.Crop,
    onClick: (String, String) -> Unit
) {
    val context = LocalContext.current

    val cardModifier = if (itemWidth != null) {
        Modifier.width(itemWidth).height(itemWidth * 1.5f)
    } else {
        Modifier.fillMaxWidth().aspectRatio(1f / 1.45f)
    }

    Box(
        modifier = cardModifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .singleClickable(
                onClick = {
                    onClick(content.safeId, content.type)
                }
            )
    ) {
        // الوميض كان يُنشأ لكل كارت حتى بعد وصول صورته، فيُعاد تركيب كل كارت
        // ظاهر في كل إطار أثناء التمرير. الآن يُنشأ داخل خانتي التحميل والخطأ
        // فقط ويُرسم في طور الرسم، والطلب نفسه يُحفظ بمعرّف الصورة
        val request = remember(content.poster) {
            ImageRequest.Builder(context)
                .data(com.cinematixapp.app.utils.ImageUtils.optimizePosterUrl(content.poster))
                .crossfade(true)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            loading = {
                Box(modifier = Modifier.fillMaxSize().shimmerBackground())
            },
            error = {
                Box(modifier = Modifier.fillMaxSize().shimmerBackground())
            },
            contentDescription = content.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale
        )

        val lang = content.languageBadge
        if (lang != null) {
            CinematixBadge(
                text = lang,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            )
        }

        val isSoon = content.isUpcoming || content.categories.contains("قريباً")
        if (showEpisodeBadge && content.isEpisodic && !isSoon) {
            val maxEp = content.safeMaxEpisodeNumber
            if (maxEp > 0) {
                CinematixBadge(
                    text = "$maxEp",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    icon = CupIcons.PlayArrow
                )
            }
        }

        if (ranking != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .size(28.dp)
                    .background(Color.Black.copy(alpha = 0.8f), androidx.compose.foundation.shape.CircleShape)
                    .border(1.dp, CinematixCyan, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$ranking",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

/**
 * الكاروسيل العمودي التقليدي (Traditional Vertical Carousel).
 */
@Composable
fun StandardVerticalCarousel(
    title: String,
    items: List<Content>,
    showEpisodeBadge: Boolean = false,
    isNew: Boolean = false,
    showRanking: Boolean = false,
    onViewAllClick: (List<Content>) -> Unit = {},
    onItemClick: (String, String) -> Unit
) {
    if (items.isEmpty()) return

    val itemWidth = calculateMediaCardWidth()
    val totalHeight = calculateCarouselHeight(itemWidth)

    // Horizontal Pagination: Load first 5 items, then more on scroll
    // تم التعديل هنا: استخدام rememberSaveable للحفاظ على موضع وعدد العناصر المحملة عند العودة
    var visibleItemCount by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(5) }

    val displayItems = remember(items, visibleItemCount) {
        items.take(visibleItemCount.coerceAtMost(items.size))
    }

    val listState = rememberLazyListState()

    // Detect if we need to load more items horizontally
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= displayItems.size - 1 && displayItems.size < items.size
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            visibleItemCount += 5
        }
    }

    // التمرير التلقائي البسيط والنظيف إلى العنصر الأول عند إضافة عمل جديد في بداية القائمة (Index 0)
    val currentTopItemId = items.firstOrNull()?.safeId
    val previousTopItemId = remember { mutableStateOf(currentTopItemId) }

    LaunchedEffect(currentTopItemId) {
        if (currentTopItemId != null && previousTopItemId.value != null && currentTopItemId != previousTopItemId.value) {
            try {
                listState.animateScrollToItem(0)
            } catch (_: Exception) {}
        }
        previousTopItemId.value = currentTopItemId
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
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

            Text(
                text = stringResource(R.string.action_see_all),
                color = CinematixCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onViewAllClick(items) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = displayItems,
                key = { _, item: Content -> item.safeId }
            ) { index, content: Content ->
                StandardMediaCard(
                    content = content,
                    itemWidth = itemWidth,
                    showEpisodeBadge = showEpisodeBadge,
                    ranking = if (showRanking) index + 1 else null,
                    onClick = onItemClick
                )
            }
        }
    }
}

/**
 * هيكل التحميل (Shimmer) للكاروسيل التقليدي.
 */
@Composable
fun StandardShimmerCarousel(title: String? = null) {
    val itemWidth = calculateMediaCardWidth()
    val totalHeight = calculateCarouselHeight(itemWidth)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (title != null) {
                Text(
                    text = title,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(130.dp)
                        .height(20.dp)
                        .ultraGlassMorphism(RoundedCornerShape(4.dp), baseAlpha = 0.1f)
                        .background(shimmerBrush())
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            userScrollEnabled = false
        ) {
            items(5) {
                ShimmerMovieCard(itemWidth = itemWidth)
            }
        }
    }
}