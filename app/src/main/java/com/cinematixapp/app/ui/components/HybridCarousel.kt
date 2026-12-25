package com.cinematixapp.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.utils.ImageUtils

/**
 * مكون الكاروسيل المطور - تم زيادة الارتفاع بشكل كبير وتقليل العرض
 * ليطابق ستايل بوسترات شاهد الطولية، مع إظهار 10% من الكارت الثالث.
 */
@Composable
fun HybridSection(
    title: String,
    items: List<Content>,
    isNew: Boolean = false,
    onItemClick: (String, String) -> Unit,
    onViewAllClick: (List<Content>) -> Unit
) {
    if (items.isEmpty()) return

    // التعديل الوقائي: إضافة rememberLazyListState لضمان ثبات موضع التمرير تماماً
    val listState = rememberLazyListState()

    // التمرير التلقائي البسيط إلى البداية عند إضافة عمل جديد في بداية القائمة (Index 0)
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
            .padding(vertical = 12.dp)
    ) {
        SectionHeader(
            title = title,
            isNew = isNew,
            onViewAllClick = { onViewAllClick(items) }
        )

        // حساب الأبعاد ديناميكياً لضمان النحافة والطول الفائق على أي شاشة
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val screenWidth = maxWidth

            // Optimize calculations to avoid recalculating on every recomposition
            val dimensions = remember(screenWidth) {
                val horizontalPadding = 16.dp
                val itemSpacing = 8.dp
                // 1. تقليل العرض: بنقسم على 2.12 عشان يعرض كارتين + 10% بالظبط من الكارت الثالث
                val cardWidth = (screenWidth - (horizontalPadding * 2) - (itemSpacing * 2)) / 2.12f
                // 2. زيادة الارتفاع (الطول): ضربنا في 1.85 بدل 1.6 عشان الكارت يطول جداً ويقل في العرض نسبياً
                val cardHeight = cardWidth * 1.85f
                cardWidth to cardHeight
            }

            LazyRow(
                state = listState, // التعديل: ربط حالة التمرير بالذاكرة هنا
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(items, key = { it.safeId }) { content ->
                    PremiumHybridMovieCard(
                        content = content,
                        cardWidth = dimensions.first,
                        cardHeight = dimensions.second,
                        onClick = onItemClick
                    )
                }
            }
        }
    }
}

@Composable
fun PremiumHybridMovieCard(
    content: Content,
    cardWidth: androidx.compose.ui.unit.Dp,
    cardHeight: androidx.compose.ui.unit.Dp,
    onClick: (String, String) -> Unit
) {
    Card(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clickable { onClick(content.safeId, content.type) },
        shape = RoundedCornerShape(14.dp), // زوايا ناعمة ومطابقة
        colors = CardDefaults.cardColors(containerColor = CinematixBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        // تحديد بيانات العرض: أولوية لآخر موسم لو العمل مسلسل
        val latestSeason = if (content.isEpisodic && content.seasons.isNotEmpty()) {
            content.seasons
                .filter { it.isUpcoming != true && it.status != "قريباً" && it.status != "soon" }
                .maxByOrNull { it.safeSeasonNumber }
        } else null

        val displayLogo = latestSeason?.logoUrl?.takeIf { it.isNotBlank() } ?: content.logoUrl
        val displayBackdrop = latestSeason?.backdrop?.takeIf { it.isNotBlank() } ?: content.backdrop
        val displayPoster = latestSeason?.poster?.takeIf { it.isNotBlank() } ?: content.poster

        Box(modifier = Modifier.fillMaxSize()) {
            val shimmer = shimmerBrush()
            
            // 1. ترتيب أولوية الصور بدقة فائقة: توب 10 (لو موجود) ثم خلفية الموسم ثم البوستر
            val imageModel = when {
                !content.top10Poster.isNullOrBlank() -> ImageUtils.optimizePosterUrl(content.top10Poster)
                !displayBackdrop.isNullOrBlank() -> ImageUtils.optimizeBackdropUrl(displayBackdrop)
                else -> ImageUtils.optimizePosterUrl(displayPoster)
            }

            SubcomposeAsyncImage(
                model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                    .data(imageModel)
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

            // تدريج لوني سفلي سينمائي عميق
            val gradientBottomColor = CinematixBackground
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.30f to Color.Transparent,
                            0.60f to gradientBottomColor.copy(alpha = 0.75f),
                            0.80f to gradientBottomColor.copy(alpha = 0.95f),
                            1.0f to gradientBottomColor
                        )
                    )
            )

            // المحتوى السفلي: شارة الأعمال الأصلية + الشعار
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 16.dp, start = 8.dp, end = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                val isOriginal = content.bannerNote.contains("أصلية") ||
                        content.bannerNote.contains("Original") ||
                        content.categories.contains("أصلية")

                if (isOriginal) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(3.5.dp).clip(CircleShape).background(Color(0xFF00FFC2)))
                            Box(modifier = Modifier.size(3.5.dp).clip(CircleShape).background(Color(0xFF00B8FF)))
                            Box(modifier = Modifier.size(3.5.dp).clip(CircleShape).background(Color(0xFFD400FF)))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "أعمال أصلية",
                            color = Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.1.sp
                        )
                    }
                }

                // استخدام شعار الموسم الأخير لو متوفر
                if (!displayLogo.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                            .data(ImageUtils.optimizeLogoUrl(displayLogo))
                            .crossfade(true)
                            .build(),
                        contentDescription = content.title,
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .height(60.dp),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center
                    )
                } else {
                    Text(
                        text = content.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        lineHeight = 18.sp,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}