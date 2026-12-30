package com.cinematixapp.app.ui.components

import com.cinematixapp.app.util.categoryLabels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.utils.ImageUtils
import com.cinematixapp.app.util.appLayoutDirection
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import com.cinematixapp.app.util.num

@Composable
fun BackdropCarouselCard(
    content: Content,
    onClick: (String, String) -> Unit
) {
    // تم تصغير الأبعاد لتكون ملمومة وأنسب لشاشات الموبايل بدون فراغات رأسية ضخمة
    val cardWidth = 290.dp
    val cardHeight = 162.dp // نسبة 16:9 مدمجة وممتازة

    // جلب أحدث موسم في حال كان العمل مسلسلاً
    val latestSeason = if (content.type != "movie") {
        content.seasons.maxByOrNull { it.safeSeasonNumber }
    } else null

    // أولوية جلب الصورة الأفقية
    val displayBackdrop = when {
        latestSeason != null && latestSeason.displayBackdrop.isNotEmpty() -> latestSeason.displayBackdrop
        latestSeason != null && latestSeason.horizontalPoster?.isNotEmpty() == true -> latestSeason.horizontalPoster
        content.horizontalPoster?.isNotEmpty() == true -> content.horizontalPoster
        content.backdrop.isNotEmpty() -> content.backdrop
        else -> content.poster
    }

    // إجبار اتجاه الواجهة ليكون RTL (عربي من اليمين لليسار) لضمان تطابق الأماكن مع الصورة
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Card(
            modifier = Modifier
                .width(cardWidth)
                .height(cardHeight)
                .clickable { onClick(content.safeId, content.type) },
            shape = RoundedCornerShape(10.dp), // تنعيم أطراف أنسب للحجم الجديد
            colors = CardDefaults.cardColors(containerColor = Color(0xFF14161C)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val shimmer = shimmerBrush()
                
                // 1. صورة الخلفية (Backdrop Image)
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                        .data(ImageUtils.optimizeBackdropUrl(displayBackdrop))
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

                // 2. التدرج الأسود (Dark Gradient) من الأسفل للأعلى لوضوح اللوجو والنصوص
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Black.copy(alpha = 0.95f)
                                ),
                                startY = 40f
                            )
                        )
                )

                // 3. الوسام العلوي الديناميكي
                if (content.bannerNote.isNotEmpty()) {
                    CinematixBadge(
                        text = content.bannerNote,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }

                // 4. الحاوية السفلية (اللوجو + شريط البيانات)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(10.dp), // هوامش مدمجة
                    horizontalAlignment = Alignment.Start
                ) {
                    // اللوجو الشفاف أو النص البديل
                    if (content.logoUrl.isNotEmpty() && content.isLogoEnabled) {
                        AsyncImage(
                            model = ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                                .data(ImageUtils.optimizeLogoUrl(content.logoUrl))
                                .crossfade(true)
                                .build(),
                            contentDescription = "logo",
                            modifier = Modifier
                                .height(38.dp)
                                .widthIn(max = 160.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text(
                            text = content.title,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // 5. شريط البيانات السفلي داخل الكارت
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // بادج نوع العمل
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF2B2F38))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(if (content.type == "movie") R.string.content_type_movie else R.string.content_type_series),
                                color = Color(0xFFE0E0E0),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // رقم الموسم
                        if (latestSeason != null) {
                            Text(
                                text = stringResource(R.string.details_season, num(latestSeason.safeSeasonNumber)),
                                color = Color(0xFFFFC107),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "•", color = Color.Gray, fontSize = 10.sp)
                        }

                        // سنة العرض
                        Text(
                            text = "${content.safeReleaseYear}",
                            color = Color(0xFFE0E0E0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Text(text = "•", color = Color.Gray, fontSize = 10.sp)

                        // التصنيفات
                        val genres = (content.genres.takeIf { it.isNotEmpty() } ?: content.categories).take(2)
                        val genreLabels = categoryLabels(genres)
                        Text(
                            text = genreLabels.joinToString(" • "),
                            color = Color(0xFFE0E0E0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
fun BackdropCarouselCardPreview() {
    MaterialTheme(colorScheme = darkColorScheme(background = Color(0xFF0F1115))) {
        Box(modifier = Modifier.padding(16.dp)) {
            BackdropCarouselCard(
                content = Content(
                    title = "الحفرة 4",
                    type = "series",
                    bannerNote = "مدبلج",
                    releaseYear = 2020,
                    genres = listOf("جريمة", "حركة ومغامرة"),
                    seasons = listOf(com.cinematixapp.app.data.Season(seasonNumber = 4))
                ),
                onClick = { _, _ -> }
            )
        }
    }
}