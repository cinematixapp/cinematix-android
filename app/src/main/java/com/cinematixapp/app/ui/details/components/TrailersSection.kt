package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.data.Trailer
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CupIcons
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R

/**
 * دالة مساعدة لتحويل الرقم إلى ترتيب باللغة العربية.
 */
fun ordinalLabel(context: android.content.Context, index: Int): String {
    val res = com.cinematixapp.app.util.AppLanguage.wrap(context).resources
    val id = when (index) {
        0 -> R.string.ordinal_1
        1 -> R.string.ordinal_2
        2 -> R.string.ordinal_3
        3 -> R.string.ordinal_4
        4 -> R.string.ordinal_5
        5 -> R.string.ordinal_6
        6 -> R.string.ordinal_7
        7 -> R.string.ordinal_8
        8 -> R.string.ordinal_9
        9 -> R.string.ordinal_10
        else -> null
    }
    return id?.let { res.getString(it) } ?: "${index + 1}"
}

/**
 * مكون عرض كارت الإعلان الترويجي.
 */
@Composable
fun TrailerCard(
    trailer: Trailer,
    contentTitle: String,
    index: Int,
    fallbackImage: String,
    onPlay: (String) -> Unit,
    accentColor: Color = CinematixCyan
) {
    val context = LocalContext.current
    
    // Logic for Fallback Title: [اسم العمل] - الإعلان [الرقم]
    val displayTitle = trailer.title?.ifBlank { null }
        ?: stringResource(R.string.trailer_fallback_title, contentTitle, ordinalLabel(context, index))
    
    // Logic for Fallback Thumbnail: Backdrop of season/content
    val thumbnail = trailer.thumbnail?.ifBlank { null } ?: fallbackImage

    val glassBackground = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.08f),
            Color.White.copy(alpha = 0.02f),
            Color.White.copy(alpha = 0.05f)
        )
    )

    val glassBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.25f),
            Color.White.copy(alpha = 0.05f),
            Color.White.copy(alpha = 0.15f)
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glassBackground)
            .border(width = 0.7.dp, brush = glassBorder, shape = RoundedCornerShape(16.dp))
            .clickable { onPlay(trailer.url) }
            .padding(10.dp)
    ) {
        // Thumbnail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.3f))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(thumbnail)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                        )
                    )
            )

            // Play Button Overlay
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f))
                    .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    CupIcons.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Duration Badge
            if (!trailer.duration.isNullOrEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = trailer.duration.orEmpty(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Title
        Text(
            text = displayTitle,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
            lineHeight = 18.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        )
    }
}

/**
 * دالة مساعدة لإضافة محتوى تبويب الإعلانات إلى LazyVerticalGrid.
 */
fun LazyGridScope.trailersTabContent(
    trailers: List<Trailer>,
    contentTitle: String,
    fallbackImage: String,
    accentColor: Color,
    onTrailerClick: (String) -> Unit
) {
    if (trailers.isEmpty()) {
        item(span = { GridItemSpan(3) }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 60.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.trailers_empty),
                    color = Color.Gray,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    } else {
        itemsIndexed(
            items = trailers,
            key = { index, trailer -> "${trailer.id}_$index" },
            span = { _, _ -> GridItemSpan(3) }
        ) { index, trailer ->
            Box(modifier = Modifier.padding(vertical = 8.dp)) {
                TrailerCard(
                    trailer = trailer,
                    contentTitle = contentTitle,
                    index = index,
                    fallbackImage = fallbackImage,
                    onPlay = onTrailerClick,
                    accentColor = accentColor
                )
            }
        }
    }
}
