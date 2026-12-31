package com.cinematixapp.app.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.media3.exoplayer.offline.Download
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.data.DownloadsRepository
import com.cinematixapp.app.data.DownloadsRepository.DownloadItemUi
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.ui.components.CinematixPrimaryButton
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.util.num

/**
 * التنزيلات — بنفس لغة «عن التطبيق»: خلفية واحدة، هالة سماوية، وبطاقات
 * زجاجية بدل صفوف رمادية مسطّحة. السلوك كما هو: التشغيل، الإيقاف، الاستئناف،
 * الحذف، وإعادة النسخ إلى مجلد الأفلام.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    onPlay: (String, String) -> Unit,
    onBrowse: () -> Unit = {}
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        DownloadsRepository.init(context)
        DownloadsRepository.refreshNow()
    }
    val allDownloads by DownloadsRepository.downloads.collectAsState()
    // في ملف الطفل: تنزيل سابق لعمل لا يُفتح له لا يظهر في قائمته، فلا يضغطه
    // ثم يصطدم بـ«لا يوجد محتوى». الراية والترشيح من نفس مصدر الشبكة
    val kidsOnly by com.cinematixapp.app.data.ContentRepository.getInstance()
        .kidsOnlyFlow.collectAsStateWithLifecycle()
    val kidsSafeIds by com.cinematixapp.app.data.ContentRepository.getInstance()
        .kidsSafeContentIdsFlow().collectAsStateWithLifecycle(initialValue = emptySet())
    val downloads = if (!kidsOnly) allDownloads
        else allDownloads.filter { it.contentId in kidsSafeIds }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
        ) {
            // هالة خلفية كالتي في «عن التطبيق»، فلا تبدو الشاشة صفحة أخرى
            // تدرّج شعاعي بدل blur: الـblur يُقصّ عند حدود الطبقة فيترك حدّاً
            Box(
                modifier = Modifier
                    .size(520.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = (-240).dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                CinematixCyan.copy(alpha = 0.14f),
                                CinematixCyan.copy(alpha = 0.04f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.downloads_title),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(0.1f))
                            ) {
                                Icon(
                                    CupIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.common_back),
                                    tint = Color.White
                                )
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                },
                containerColor = Color.Transparent
            ) { innerPadding ->
                if (downloads.isEmpty()) {
                    DownloadsEmptyState(
                        onBrowse = onBrowse,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "downloads_summary") {
                            DownloadsSummary(downloads)
                        }
                        items(downloads, key = { it.id }) { item ->
                            // النص يُحسب هنا: onPlay لامبدا وليست @Composable
                            val copyingMsg = stringResource(R.string.downloads_copying)
                            DownloadCard(
                                item = item,
                                onPause = { DownloadsRepository.pause(item.id) },
                                onResume = { DownloadsRepository.resume(item.id) },
                                onRemove = { DownloadsRepository.remove(item.id) },
                                onPlay = {
                                    val exportable = !item.url.contains(".m3u8", ignoreCase = true) &&
                                        !item.url.contains(".mpd", ignoreCase = true)
                                    if (item.isComplete && item.exportedUri == null &&
                                        item.failureNoteRes != null && exportable
                                    ) {
                                        // مساحة تحررت؟ نعيد النسخ فوراً بدل انتظار إقلاع جديد
                                        DownloadsRepository.retryExport(item.id)
                                        Toast.makeText(
                                            context,
                                            copyingMsg,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        onPlay(item.contentId, item.contentType)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** رأس واحد يقول كم ملفاً على الجهاز وكم تشغل، بدل قائمة بلا سياق */
@Composable
private fun DownloadsSummary(downloads: List<DownloadItemUi>) {
    val totalBytes = downloads.sumOf { it.bytesDownloaded.coerceAtLeast(0L) }
    val activeCount = downloads.count { it.isActive }

    GlassSurface(corner = 24.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinematixCyan.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    CupIcons.Download,
                    contentDescription = null,
                    tint = CinematixCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.downloads_summary_count, num(downloads.size)),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (activeCount > 0) {
                        stringResource(R.string.downloads_summary_active, num(activeCount), formatSize(totalBytes))
                    } else {
                        stringResource(R.string.downloads_summary_size, formatSize(totalBytes))
                    },
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun DownloadsEmptyState(onBrowse: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(corner = 28.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(CinematixCyan.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        CupIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = CinematixCyan
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    stringResource(R.string.downloads_empty_title),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.downloads_empty_body),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    lineHeight = 21.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                // حالة فارغة بلا مخرج تُقرأ كعطل: زر واحد يفتح المحتوى
                CinematixPrimaryButton(
                    text = stringResource(R.string.downloads_empty_cta),
                    onClick = onBrowse,
                    modifier = Modifier.fillMaxWidth(),
                    icon = CupIcons.Search,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@Composable
private fun DownloadCard(
    item: DownloadItemUi,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    onPlay: () -> Unit
) {
    val context = LocalContext.current
    val failed = item.state == Download.STATE_FAILED

    GlassSurface(corner = 22.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(item.poster).crossfade(true).build(),
                contentDescription = item.title,
                modifier = Modifier
                    .width(74.dp)
                    .height(108.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    failed -> Color(0xFFFF6B6B)
                                    item.isComplete -> CinematixCyan
                                    item.isActive -> CinematixCyan.copy(alpha = 0.6f)
                                    else -> Color.White.copy(alpha = 0.3f)
                                }
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stateLabel(context, item),
                        color = if (failed) Color(0xFFFF6B6B) else Color.White.copy(0.65f),
                        fontSize = 12.sp
                    )
                }
                if (item.isActive) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = CinematixCyan,
                        trackColor = Color.White.copy(0.12f)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundAction(
                    icon = when {
                        item.isComplete -> CupIcons.PlayArrow
                        item.state == Download.STATE_DOWNLOADING || item.state == Download.STATE_QUEUED -> CupIcons.Pause
                        else -> CupIcons.PlayArrow
                    },
                    description = when {
                        item.isComplete -> stringResource(R.string.downloads_play)
                        item.state == Download.STATE_DOWNLOADING || item.state == Download.STATE_QUEUED ->
                            stringResource(R.string.downloads_pause)
                        else -> stringResource(R.string.downloads_resume)
                    },
                    tint = if (item.isComplete) CinematixCyan else Color.White,
                    onClick = when {
                        item.isComplete -> onPlay
                        item.state == Download.STATE_DOWNLOADING || item.state == Download.STATE_QUEUED -> onPause
                        else -> onResume
                    }
                )
                Spacer(Modifier.height(8.dp))
                RoundAction(
                    icon = CupIcons.Delete,
                    description = stringResource(R.string.downloads_cancel),
                    tint = Color.White.copy(0.6f),
                    onClick = onRemove
                )
            }
        }
    }
}

/** زر دائري زجاجي: نفس وزن الأزرار في بقية الشاشات، بلا صناديق رمادية */
@Composable
private fun RoundAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.07f),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

/** البطاقة الزجاجية الواحدة: نصف قطر، تعبئة 4%، وحدّ متدرّج من أعلى */
@Composable
private fun GlassSurface(
    corner: androidx.compose.ui.unit.Dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(corner))
            .background(Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                ),
                RoundedCornerShape(corner)
            ),
        content = content
    )
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(java.util.Locale.US, "%.1f GB", mb / 1024.0)
    } else {
        String.format(java.util.Locale.US, "%.0f MB", mb)
    }
}

private fun stateLabel(context: android.content.Context, item: DownloadItemUi): String {
    item.failureNoteRes?.let { return context.getString(it) }
    val res = context.resources
    return when (item.state) {
        Download.STATE_COMPLETED -> if (item.exportedUri != null) {
            res.getString(R.string.downloads_saved_to_movies)
        } else {
            res.getString(R.string.downloads_completed)
        }
        Download.STATE_DOWNLOADING ->
            res.getString(R.string.downloads_downloading, num(item.progress.toInt()))
        Download.STATE_QUEUED -> res.getString(R.string.downloads_queued)
        Download.STATE_STOPPED -> res.getString(R.string.downloads_stopped)
        Download.STATE_RESTARTING -> res.getString(R.string.downloads_restarting)
        Download.STATE_REMOVING -> res.getString(R.string.downloads_removing)
        // media3 1.10.1 فيه سببان فقط: NONE و UNKNOWN. التفصيل يأتي من
        // failureNote الذي يكتبه حارس التوقف، لا من ثوابت غير موجودة
        Download.STATE_FAILED -> when (item.failureReason) {
            Download.FAILURE_REASON_NONE -> res.getString(R.string.downloads_failed)
            else -> res.getString(R.string.downloads_failed_retry)
        }
        else -> res.getString(R.string.downloads_stopped_short)
    }
}
