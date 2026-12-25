package com.cinematixapp.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.ui.theme.CinematixTheme

/**
 * مكون "أفضل 10 أعمال اليوم" بتصميم (Shahid Pro Max - Ultra Premium).
 * تم تطبيق معادلة الربط العكسي لضمان تداخل 15% من طرف أي رقم تحت البوستر بدون فراغات.
 */
@Composable
fun Top10CarouselSection(
    items: List<Content>,
    onItemClick: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    pageKey: String = "home"
) {
    if (items.isEmpty()) return

    val itemWidth = calculateTop10CardWidth()
    val top10Items = items.take(10) // ضمان عرض 10 أعمال فقط

    val title = when (pageKey) {
        "series" -> "أفضل 10 مسلسلات اليوم"
        "movies" -> "أفضل 10 أفلام اليوم"
        else -> "أفضل 10 أعمال اليوم"
    }

    // إجبار الاتجاه RTL (من اليمين لليسار) للقسم بالكامل
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            // هيدر القسم: مؤشر إضاءة متدرج مع خط سينمائي فخم
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFFFD700), Color(0xFFFF8C00))
                            )
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "الأعمال الأكثر مشاهدة والأعلى تقييماً الآن",
                        color = Color(0xFF8C959F),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Carousel using Row + horizontalScroll to ensure all 10 items load as a single block
            // per user request (instead of incremental LazyRow loading).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                top10Items.forEachIndexed { index, content ->
                    ShahidProMaxMovieCard(
                        content = content,
                        rank = index + 1,
                        itemWidth = itemWidth,
                        onClick = onItemClick
                    )
                }
            }
        }
    }
}

@Composable
fun ShahidProMaxMovieCard(
    content: Content,
    rank: Int,
    itemWidth: Dp,
    onClick: (String, String) -> Unit
) {
    val itemHeight = itemWidth * 1.48f
    val rankGradient = getRankGradient(rank)
    val isTop3 = rank <= 3

    // ضبط المساحة الأفقية المتروكة على يسار الكارت لاستيعاب الرقم البارز
    val numberWidthOffset = if (rank >= 10) 68.dp else 46.dp
    val totalCardWidth = itemWidth + numberWidthOffset

    Box(
        modifier = Modifier
            .width(totalCardWidth)
            .height(itemHeight + 14.dp) // مساحة إضافية لبروز الرقم من الأسفل
            .clickable { onClick(content.safeId, content.type) },
        contentAlignment = Alignment.BottomStart
    ) {

        // 1. الرقم العملاق (مرسوم بتدرج معدني وخلف البوستر)
        MetallicRankNumberView(
            rank = rank,
            rankGradient = rankGradient,
            modifier = Modifier
                // التعديل الهندسي الجذري: محاذاة اليمين مع اليمين (BottomStart في RTL)
                .align(Alignment.BottomStart)
                // تحريك الرقم لليسار بمقدار (عرض الكارت ناقص 26.dp)
                // هذا يضمن أن بالضبط 26.dp (حوالي 16% من عرض البوستر) من طرف أي رقم ستدخل تحت الكارت!
                .offset(x = itemWidth - 26.dp, y = 8.dp)
                .zIndex(1f)
        )

        // 2. بوستر الفيلم (أمام الرقم ناحية اليمين)
        Card(
            modifier = Modifier
                .width(itemWidth)
                .height(itemHeight)
                .align(Alignment.TopStart) // أول الكارت يميناً في RTL
                .clip(RoundedCornerShape(16.dp))
                .zIndex(2f),
            shape = RoundedCornerShape(16.dp),
            // إطار متدرج يلمع للمراكز الأولى
            border = if (isTop3) BorderStroke(1.5.dp, rankGradient)
            else BorderStroke(1.dp, Color(0xFF21262D)),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isTop3) 14.dp else 6.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF10141B))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val shimmer = shimmerBrush()
                
                // تحديد أولوية الصورة: Top10 Poster > Backdrop (Hero) > Poster
                val imageModel = when {
                    !content.top10Poster.isNullOrBlank() -> content.top10Poster
                    !content.backdrop.isNullOrBlank() -> content.backdrop
                    else -> content.poster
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

                // تدرج ظل أسود عميق لحماية وضوح العنوان/الشعار
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.2f),
                                    Color(0xFF0D1117).copy(alpha = 0.98f)
                                ),
                                startY = 160f
                            )
                        )
                )

                // شريط البانر (جديد / حصرية) مدمج انسيابياً مع زاوية الكارت
                if (content.bannerNote.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart) // أعلى اليمين في RTL
                            .background(
                                brush = if (isTop3) rankGradient else Brush.horizontalGradient(listOf(Color(0xFFFFD700), Color(0xFFFFA500))),
                                shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = content.bannerNote,
                            color = Color(0xFF0D1117), // كتابة داكنة لتباين حاد جداً
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                // منطقة العنوان: شعار العمل (Logo) أو العنوان النصي كبديل
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (!content.logoUrl.isNullOrBlank()) {
                        // عرض شعار العمل إذا توفر (توسيط كامل)
                        AsyncImage(
                            model = content.logoUrl,
                            contentDescription = content.title,
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(42.dp),
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center
                        )
                    } else {
                        // عنوان العمل يدعم سطرين بوضوح تام في حال عدم وجود شعار
                        Text(
                            text = content.title.ifBlank { "عنوان العمل" },
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/**
 * مكون الرقم المطور بتدرج لوني (Metallic Gradient Stroke) وزوايا حادة
 */
@Composable
private fun MetallicRankNumberView(
    rank: Int,
    rankGradient: Brush,
    modifier: Modifier = Modifier
) {
    val rankString = rank.toString()

    val textStyle = TextStyle(
        fontSize = 115.sp,
        fontWeight = FontWeight.Black,
        fontFamily = FontFamily.Serif, // Serif يمنح الزوايا الحادة والمميزة
        letterSpacing = (-7).sp
    )

    Box(
        modifier = modifier
            // ضغط أفقي انسيابي لمنع تشوه الأرقام الدائرية وإعطاء طابع سينمائي فخم
            .scale(scaleX = 0.78f, scaleY = 1.02f)
    ) {
        // طبقة التعبئة (لون خلفية التطبيق لكي لا يشف ما خلفه)
        Text(
            text = rankString,
            style = textStyle.copy(
                color = Color(0xFF0D1117)
            )
        )

        // طبقة الإطار المعدني الخارجي مرسومة بالـ Gradient مع زوايا حادة
        Text(
            text = rankString,
            style = textStyle.copy(
                brush = rankGradient, // استخدام التدرج بدلاً من اللون السادة
                drawStyle = Stroke(
                    width = 4.8f, // سمك إطار غني وواضح
                    join = StrokeJoin.Miter // زوايا حادة سينمائية بدلاً من الدائرية
                )
            )
        )
    }
}

/**
 * تدرجات معدنية خاصة بالمراكز الثلاثة الأولى (Gold, Silver, Bronze Gradients)
 */
private fun getRankGradient(rank: Int): Brush {
    return when (rank) {
        1 -> Brush.linearGradient(
            colors = listOf(Color(0xFFFFD700), Color(0xFFFFA500), Color(0xFFFFD700))
        ) // تدرج ذهبي ملكي
        2 -> Brush.linearGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFB0B0B0), Color(0xFFE0E0E0))
        ) // تدرج فضي مصقول
        3 -> Brush.linearGradient(
            colors = listOf(Color(0xFFE5AA70), Color(0xFF8B5A2B), Color(0xFFCD7F32))
        ) // تدرج برونزي دافئ
        else -> Brush.linearGradient(
            colors = listOf(Color(0xFF8C959F), Color(0xFF484F58))
        ) // تدرج بلاتيني سينمائي لباقي المراكز
    }
}

@Suppress("ConfigurationCompat")
@Composable
private fun calculateTop10CardWidth(): Dp {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    // نسبة العرض المثالية لعرض كارتين وجزء مغرٍ من الثالث
    return (screenWidth - 44.dp) / 2.38f
}

@Preview(showBackground = true, backgroundColor = 0xFF0D1117)
@Composable
fun ShahidProMaxTop10Preview() {
    val sampleItems = listOf(
        Content(id = "1", title = "الحشاشين: رحلة الرعب والقلعة", poster = "", bannerNote = "حلقة حصرية"),
        Content(id = "2", title = "ولاد رزق 3: القاضية", poster = "", bannerNote = "جديد"),
        Content(id = "3", title = "الغرفة 207", poster = ""),
        Content(id = "4", title = "موضوع عائلي", poster = ""),
        Content(id = "10", title = "ما وراء الطبيعة", poster = "")
    )
    CinematixTheme(darkTheme = true) {
        Top10CarouselSection(items = sampleItems, onItemClick = { _, _ -> })
    }
}