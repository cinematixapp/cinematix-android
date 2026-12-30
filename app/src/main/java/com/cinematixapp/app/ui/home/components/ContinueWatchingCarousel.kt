package com.cinematixapp.app.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
// تم التعديل هنا إلى MoreVert بدلاً من MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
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
import com.cinematixapp.app.data.PlaybackProgress
import com.cinematixapp.app.ui.theme.CinematixCyan
import java.util.Locale
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.R
import com.cinematixapp.app.util.num

@Composable
fun ContinueWatchingCarousel(
    items: List<PlaybackProgress>,
    isProfileMode: Boolean = false,
    onItemClick: (String, String) -> Unit,
    onMoreInfoClick: (PlaybackProgress) -> Unit
) {
    // Filter out trailers and keep only movies/series
    val filteredItems = items.filter { it.type != "trailer" }

    if (filteredItems.isEmpty()) return

    val listState = rememberLazyListState()

    // التمرير تلقائياً لأول الكاروسيل عند ظهور عنصر جديد في المقدمة
    val firstItemId = remember(filteredItems) { filteredItems.firstOrNull()?.contentId }
    LaunchedEffect(firstItemId) {
        if (filteredItems.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (isProfileMode) 0.dp else 4.dp)
    ) {
        // هيدر القسم
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (isProfileMode) 8.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isProfileMode) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(CinematixCyan)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            Text(
                text = stringResource(R.string.continue_watching),
                color = Color.White,
                fontSize = if (isProfileMode) 17.sp else 18.sp,
                fontWeight = FontWeight.Bold
            )

            if (isProfileMode) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = CupIcons.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(if (isProfileMode) 0.dp else 4.dp))

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(filteredItems, key = { it.contentId }) { progress ->
                ContinueWatchingCard(
                    progress = progress,
                    onClick = { onItemClick(progress.contentId, progress.type) },
                    onMoreInfoClick = { onMoreInfoClick(progress) }
                )
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    progress: PlaybackProgress,
    onClick: () -> Unit,
    onMoreInfoClick: () -> Unit
) {
    Column(
        modifier = Modifier.width(260.dp)
    ) {
        // 1. حاوية الصورة
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .clickable { onClick() }
        ) {
            val shimmer = com.cinematixapp.app.ui.components.shimmerBrush()

            // نستخدم صورة الخلفية (backdrop) للأفلام لأنها تتناسب مع أبعاد 16:9
            // بينما نستخدم البوستر (الذي يكون غالباً thumbnail الحلقة) للمسلسلات
            val imageModel = remember(progress.type, progress.backdrop, progress.poster) {
                if (progress.type == "movie" && !progress.backdrop.isNullOrEmpty()) {
                    progress.backdrop
                } else {
                    progress.poster
                }
            }

            SubcomposeAsyncImage(
                model = imageModel,
                loading = {
                    Box(modifier = Modifier.fillMaxSize().background(shimmer))
                },
                error = {
                    Box(modifier = Modifier.fillMaxSize().background(shimmer))
                },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // تدرج أسود في الأسفل (بارتفاع 78.dp ليغطي خلفية اللوجو الأكبر بوضوح)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
            )

            // الشعار والوقت (مرفوعين بـ 20.dp لترك مساحة مريحة ونظيفة فوق شريط التقدم)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // اليمين في الواجهة العربية RTL: الشعار (بالأبعاد الكبيرة الواضحة 10%+)
                if (!progress.logoUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = progress.logoUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .heightIn(max = 44.dp)
                            .widthIn(max = 160.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                // اليسار في الواجهة العربية RTL: وقت الفيديو (يعرض المدة الإجمالية duration)
                Text(
                    text = formatProgressDuration(progress.duration),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // شريط التقدم العائم (Floating Progress Bar) يجلس في الأسفل عند 8.dp
            val progressFraction = remember(progress.progressAsFloat) {
                progress.progressAsFloat.coerceIn(0f, 1f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .height(3.5.dp)
                    .align(Alignment.BottomCenter)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.3f)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(CinematixCyan)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 2. الصف السفلي (العنوان وأيقونة الخيارات)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // العنصر الأول في RTL يأتي يميناً: نص الحلقة أو عنوان الفيلم
            val seasonSeparator = stringResource(R.string.player_list_separator)
            // الأرقام أولاً: النص المحفوظ من نسخة قديمة يبقى صالحاً كاحتياط
            val episodeText = if (progress.episodeNumber > 0) {
                stringResource(R.string.player_episode_number, num(progress.episodeNumber))
            } else ""
            val seasonText = if (progress.seasonNumber > 0) {
                stringResource(R.string.player_season_number, num(progress.seasonNumber))
            } else ""
            val displayText = remember(progress.episodeInfo, progress.title, episodeText, seasonText) {
                if (episodeText.isNotEmpty() && seasonText.isNotEmpty()) {
                    "$episodeText$seasonSeparator$seasonText"
                } else if (!progress.episodeInfo.isNullOrEmpty()) {
                    val info = progress.episodeInfo ?: ""
                    if (info.contains(":") && info.contains("الحلقة") && info.contains("الموسم")) {
                        val parts = info.split(":")
                        val season = parts.getOrNull(0)?.trim() ?: ""
                        val episode = parts.getOrNull(1)?.trim() ?: ""
                        "$episode$seasonSeparator$season"
                    } else {
                        info
                    }
                } else {
                    progress.title
                }
            }

            Text(
                text = displayText,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start
            )

            Spacer(modifier = Modifier.width(8.dp))

            // العنصر الثاني في RTL يأتي يساراً: أيقونة الثلاث نقاط الرأسية (MoreVert)
            // تم إزالة IconButton واستخدام Box بـ clickable لإزالة المساحات الافتراضية العلوية والسفلية
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onMoreInfoClick() }
                    .padding(4.dp), // مساحة صغيرة جداً حول الأيقونة
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CupIcons.MoreVert,
                    contentDescription = "Options",
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun formatProgressDuration(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}