package com.cinematixapp.app.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.util.num

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    onPlay: (String, String) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        DownloadsRepository.init(context)
        DownloadsRepository.refreshNow()
    }
    val downloads by DownloadsRepository.downloads.collectAsState()

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(R.string.downloads_title), color = Color.White, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.1f))
                        ) {
                            Icon(CupIcons.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = CinematixBackground)
                )
            },
            containerColor = CinematixBackground
        ) { innerPadding ->
            if (downloads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            CupIcons.Download,
                            contentDescription = null,
                            modifier = Modifier.size(80.dp),
                            tint = Color.Gray.copy(0.3f)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            stringResource(R.string.downloads_empty_title),
                            color = Color.White.copy(0.7f),
                            fontSize = 16.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.downloads_empty_body),
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(downloads, key = { it.id }) { item ->
                        // النص يُحسب هنا: onPlay لامبدا وليست @Composable
                        val copyingMsg = stringResource(R.string.downloads_copying)
                        DownloadRow(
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

@Composable
private fun DownloadRow(
    item: DownloadItemUi,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    onPlay: () -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(0.05f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(item.poster).crossfade(true).build(),
            contentDescription = item.title,
            modifier = Modifier
                .width(72.dp)
                .height(104.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(Modifier.width(12.dp))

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
            Text(
                stateLabel(context, item),
                color = if (item.state == Download.STATE_FAILED) Color(0xFFFF6B6B) else Color.White.copy(0.7f),
                fontSize = 12.sp
            )
            if (item.isActive) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = CinematixCyan,
                    trackColor = Color.White.copy(0.15f)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (item.isComplete) {
                IconButton(onClick = onPlay) {
                    Icon(CupIcons.PlayArrow, contentDescription = stringResource(R.string.downloads_play), tint = CinematixCyan)
                }
            } else if (item.state == Download.STATE_DOWNLOADING || item.state == Download.STATE_QUEUED) {
                IconButton(onClick = onPause) {
                    Icon(CupIcons.Pause, contentDescription = stringResource(R.string.downloads_pause), tint = Color.White)
                }
            } else {
                IconButton(onClick = onResume) {
                    Icon(CupIcons.PlayArrow, contentDescription = stringResource(R.string.downloads_resume), tint = Color.White)
                }
            }
            IconButton(onClick = onRemove) {
                Icon(CupIcons.Delete, contentDescription = stringResource(R.string.downloads_cancel), tint = Color.White.copy(0.7f))
            }
        }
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
