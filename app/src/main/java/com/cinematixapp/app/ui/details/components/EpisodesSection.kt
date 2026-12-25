package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.cinematixapp.app.ui.components.CinematixBadge
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.data.parseDate
import com.cinematixapp.app.data.safeBoolean
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CinematixPrimaryButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * مكون عرض بطاقة الحلقة بشكل عصري (Modern Episode Card)
 * يستخدم في قائمة الحلقات داخل تفاصيل المسلسل.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModernEpisodeCard(
    episode: Episode,
    fallbackImage: String,
    onPlay: (Episode) -> Unit,
    onReport: () -> Unit = {},
    seasonNumber: Int = 0,
    currentSeasonNumber: Int = 0,
    isWatched: Boolean = false,
    accentColor: Color = CinematixCyan
) {
    // Data Protection & Safe Parsing
    val safeEpisodeNumber = try { episode.safeEpisodeNumber } catch (_: Exception) { 1 }
    val displayNum = if (safeEpisodeNumber <= 0) 1 else safeEpisodeNumber

    val safeTitle = episode.title.ifEmpty { "الحلقة $displayNum" }
    val safeBadgeText = episode.badgeText
    val safeThumb = episode.thumbnail
    val safePoster = episode.poster
    val safeDesc = episode.description.ifEmpty { "شاهد أحداث الحلقة $displayNum" }

    val isLastEp = try { episode.isLastEpisode } catch (_: Exception) { false }
    val isComingSoon = try { safeBadgeText.split(",").map { it.trim() }.contains("قريباً") } catch (_: Exception) { false }

    val fallbackFinalImage = safeThumb.ifEmpty { safePoster.ifEmpty { fallbackImage } }
    val durationText = try { episode.displayDuration } catch (_: Exception) { "" }

    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val badges = mutableListOf<String>()
    try {
        if (safeBadgeText.isNotEmpty()) {
            badges.addAll(
                safeBadgeText.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it != "قريباً" && it != "الأخيرة" }
            )
        }
    } catch (_: Exception) {
        // Fallback silently if parsing fails
    }

    // --- Glassmorphism Brushes (تأثير الزجاج) ---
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(glassBackground)
            .border(width = 0.7.dp, brush = glassBorder, shape = RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (isComingSoon) null else ripple()
            ) { if (!isComingSoon) onPlay(episode) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Thumbnail
        Box(
            modifier = Modifier
                .size(width = 135.dp, height = 76.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.3f))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(fallbackFinalImage)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isComingSoon) Modifier.alpha(0.3f) else Modifier),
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

            if (isComingSoon) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(22.dp)
                )
            } else {
                // أيقونة التشغيل دائماً في المنتصف
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // علامة الصح في أقصى اليمين العلوي (دائرة زرقاء مع صح بيضاء)
                if (isWatched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(18.dp)
                            .background(Color(0xFF2196F3), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "تمت المشاهدة",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            if (!isComingSoon) {
                if (durationText.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = durationText,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // 2. Texts & Metadata
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = safeTitle,
                    color = if (isComingSoon) Color.White.copy(alpha = 0.5f) else Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                val safeSeasonNumberData = try { episode.safeSeasonNumber } catch (_: Exception) { 0 }
                val sNum = if (currentSeasonNumber > 0) currentSeasonNumber else if (seasonNumber > 0) seasonNumber else safeSeasonNumberData
                val formattedSeason = if (sNum < 10) "0$sNum" else sNum.toString()
                val formattedEpisode = if (safeEpisodeNumber < 10) "0$safeEpisodeNumber" else safeEpisodeNumber.toString()

                Text(
                    text = "S$formattedSeason E$formattedEpisode",
                    color = accentColor.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = safeDesc,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )

            if (badges.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    badges.forEach { badge ->
                        CinematixBadge(
                            text = badge,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // 3. More Options & Last Episode Badge
        Column(
            modifier = Modifier.height(76.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isLastEp) Arrangement.SpaceBetween else Arrangement.Center
        ) {
            if (isLastEp) {
                CinematixBadge(
                    text = "الأخيرة",
                    fontSize = 9.sp
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "خيارات",
                        tint = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(Color(0xFF1F2937))
                ) {
                    DropdownMenuItem(
                        text = { Text("إبلاغ عن الحلقة", color = Color.White) },
                        onClick = {
                            showMenu = false
                            onReport()
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Default.PriorityHigh,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * بطاقة حلقة مصغرة (Compact Episode Card)
 * تستخدم في العرض الشبكي (3 أعمدة).
 */
@Composable
fun CompactEpisodeCard(
    episode: Episode,
    fallbackImage: String,
    isWatched: Boolean = false,
    onPlay: (Episode) -> Unit
) {
    val context = LocalContext.current

    // Data Protection & Safe Parsing
    val safeEpisodeNumber = try { episode.safeEpisodeNumber } catch (_: Exception) { 1 }
    val displayNum = if (safeEpisodeNumber <= 0) 1 else safeEpisodeNumber

    val safeBadgeText = episode.badgeText
    val safeThumb = episode.thumbnail
    val safePoster = episode.poster

    val isComingSoon = try { safeBadgeText.split(",").map { it.trim() }.contains("قريباً") } catch (_: Exception) { false }
    val isLastEp = try { episode.isLastEpisode } catch (_: Exception) { false }
    val fallbackFinalImage = safeThumb.ifEmpty { safePoster.ifEmpty { fallbackImage } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (isComingSoon) null else ripple()
            ) { if (!isComingSoon) onPlay(episode) }
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.3f))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(fallbackFinalImage)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isComingSoon) Modifier.alpha(0.3f) else Modifier),
                contentScale = ContentScale.Crop
            )

            if (!isComingSoon) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    // أيقونة التشغيل دائماً في المنتصف
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // علامة الصح في أقصى اليمين العلوي (دائرة زرقاء مع صح بيضاء)
                if (isWatched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(16.dp)
                            .background(Color(0xFF2196F3), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            } else {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(20.dp)
                )
            }

            if (isLastEp) {
                CinematixBadge(
                    text = "الأخيرة",
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp),
                    fontSize = 8.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "الحلقة $displayNum",
            color = if (isComingSoon) Color.White.copy(alpha = 0.5f) else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

/**
 * نافذة سفلية (Bottom Sheet) تعرض تفاصيل الحلقة وخيارات المشاهدة والتحميل.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeBottomSheet(
    episode: Episode,
    seriesBackdrop: String,
    hasDownloadServers: Boolean = true,
    dynamicColorsEnabled: Boolean = true,
    currentSeasonNumber: Int = 0,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onReport: () -> Unit
) {
    val context = LocalContext.current

    // Data Protection & Safe Parsing
    val safeEpisodeNumber = try { episode.safeEpisodeNumber } catch (_: Exception) { 1 }
    val displayNum = if (safeEpisodeNumber <= 0) 1 else safeEpisodeNumber

    val safeTitle = episode.title
    val safeThumb = episode.thumbnail
    val safePoster = episode.poster
    val safeDesc = episode.description

    val isLastEp = try { episode.isLastEpisode } catch (_: Exception) { false }
    val durationText = try { episode.displayDuration } catch (_: Exception) { "" }
    val thumbnailUrl = safeThumb.ifEmpty { safePoster.ifEmpty { seriesBackdrop } }

    val sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showMenu by remember { mutableStateOf(false) }

    val cinematixBackground = Color(0xFF141B29)
    var primaryColor by remember { mutableStateOf(cinematixBackground) }
    var secondaryColor by remember { mutableStateOf(cinematixBackground) }
    var darkColor by remember { mutableStateOf(cinematixBackground) }
    var accentColor by remember { mutableStateOf(CinematixCyan) }

    LaunchedEffect(thumbnailUrl, dynamicColorsEnabled) {
        if (dynamicColorsEnabled && thumbnailUrl.isNotEmpty()) {
            val request = ImageRequest.Builder(context)
                .data(thumbnailUrl)
                .allowHardware(false)
                .size(400, 225)
                .build()

            val result = context.imageLoader.execute(request)
            if (result is SuccessResult) {
                val bitmap = result.drawable.toBitmap()
                Palette.from(bitmap).generate { palette ->
                    val vibrant = palette?.vibrantSwatch?.rgb?.let { Color(it) }
                    val dominant = palette?.dominantSwatch?.rgb?.let { Color(it) }
                    val darkMuted = palette?.darkMutedSwatch?.rgb?.let { Color(it) }
                    val darkVibrant = palette?.darkVibrantSwatch?.rgb?.let { Color(it) }

                    val lightVibrant = palette?.lightVibrantSwatch?.rgb?.let { Color(it) }
                    accentColor = lightVibrant ?: vibrant ?: CinematixCyan

                    primaryColor = vibrant ?: dominant ?: Color(0xFF141A21)
                    secondaryColor = darkMuted ?: dominant ?: Color(0xFF0D1217)
                    darkColor = darkVibrant ?: darkMuted ?: Color(0xFF080C0F)
                }
            }
        } else {
            primaryColor = cinematixBackground
            secondaryColor = cinematixBackground
            darkColor = cinematixBackground
            accentColor = CinematixCyan
        }
    }

    val formattedDate = remember(episode.createdAt, episode.scheduledAt, episode.publishDate, episode.isScheduled) {
        try {
            val isSch = try { safeBoolean(episode.isScheduled) } catch (_: Exception) { false }
            val dateObj = when {
                episode.publishDate != null -> episode.publishDate
                isSch -> episode.scheduledAt
                else -> episode.createdAt
            }
            val millis = parseDate(dateObj)
            if (millis > 0) {
                SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("ar")).format(Date(millis))
            } else ""
        } catch (_: Exception) { "" }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = darkColor,
        scrimColor = Color.Black.copy(alpha = 0.75f),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            primaryColor,
                            secondaryColor,
                            darkColor
                        )
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier.padding(0.dp),
                    color = Color.White.copy(alpha = 0.3f)
                )

                Box(
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "خيارات",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(Color(0xFF1F2937))
                    ) {
                        DropdownMenuItem(
                            text = { Text("إبلاغ عن الحلقة", color = Color.White) },
                            onClick = {
                                showMenu = false
                                onReport()
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.PriorityHigh,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp, top = 0.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumbnailUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f))
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }

                    if (isLastEp) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFFFC107))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "الأخيرة",
                                color = Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (durationText.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.75f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = durationText,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val displayTitle = safeTitle.ifEmpty {
                        if (currentSeasonNumber > 0) "الموسم $currentSeasonNumber - الحلقة $displayNum"
                        else "الحلقة $displayNum"
                    }

                    Text(
                        text = displayTitle,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    if (formattedDate.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "تم النشر في $formattedDate",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = safeDesc.ifEmpty { "شاهد أحداث الحلقة $displayNum بجودة عالية وحصرية على سينماتيك." },
                        color = Color.White.copy(0.6f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CinematixPrimaryButton(
                        text = "مشاهدة",
                        icon = Icons.Default.PlayArrow,
                        onClick = onPlay,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    )

                    if (hasDownloadServers) {
                        Button(
                            onClick = onDownload,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.1f)),
                            shape = RoundedCornerShape(25.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "تحميل",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    Icons.Default.FileDownload,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun EpisodeBottomSheetPreview() {
    val dummyEpisode = Episode(
        id = "1",
        title = "الحلقة الأولى",
        episodeNumber = "1",
        description = "هذه هي الحلقة الأولى من المسلسل، شاهد الآن.",
        servers = emptyList()
    )
    EpisodeBottomSheet(
        episode = dummyEpisode,
        seriesBackdrop = "",
        currentSeasonNumber = 1,
        onDismiss = {},
        onPlay = {},
        onDownload = {},
        onReport = {}
    )
}