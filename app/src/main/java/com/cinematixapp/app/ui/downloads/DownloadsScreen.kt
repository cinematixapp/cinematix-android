package com.cinematixapp.app.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.cinematixapp.app.data.DownloadNaming
import com.cinematixapp.app.data.DownloadsRepository
import com.cinematixapp.app.data.DownloadsRepository.DownloadItemUi
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CinematixProgressLine
import com.cinematixapp.app.ui.components.CatalogLoadFailedState
import com.cinematixapp.app.ui.components.CinematixRefreshable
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
                // الفراغ يُقال بعد أن يجيب الفهرس فقط
                val indexAnswered by DownloadsRepository.indexRead.collectAsState()
                val indexFailed by DownloadsRepository.indexFailed.collectAsState()
                if (downloads.isEmpty() && !indexAnswered && indexFailed) {
                    // الفهرس فشل: يُقال ويُعطى مخرج بدل انتظار لا ينتهي
                    CatalogLoadFailedState(
                        onRetry = { DownloadsRepository.retryIndexRead() },
                        title = stringResource(R.string.catalog_failed_title),
                        subtitle = stringResource(R.string.no_internet_body)
                    )
                } else if (downloads.isEmpty() && !indexAnswered) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CinematixProgressLine(
                            progress = 0f,
                            modifier = Modifier.width(120.dp),
                            height = 4.dp
                        )
                    }
                } else if (downloads.isEmpty()) {
                    DownloadsEmptyState(
                        onBrowse = onBrowse,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                } else {
                    val downloadListState = rememberLazyListState()
                    CinematixRefreshable(
                        atTop = {
                            downloadListState.firstVisibleItemIndex == 0 &&
                                downloadListState.firstVisibleItemScrollOffset == 0
                        },
                        // إعادة قراءة فهرس التنزيلات: القائمة تُحدَّث من نفس المصدر
                        onRefreshWork = { DownloadsRepository.refreshNow() }
                    ) {
                    LazyColumn(
                        state = downloadListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "downloads_summary") {
                            DownloadsSummary(downloads)
                        }
                        // قسمان لا قائمة واحدة: ما يُنزَّل الآن أولاً، وما على
                        // الجهاز بعده. كانت الحالتان مختلطتين بترتيب القاعدة
                        val inFlight = downloads.filter { !it.isComplete }
                        val ready = downloads.filter { it.isComplete }
                        if (inFlight.isNotEmpty()) {
                            item(key = "downloads_section_active") {
                                DownloadsSectionHeader(
                                    title = stringResource(R.string.downloads_section_active),
                                    count = inFlight.size
                                )
                            }
                        }
                        items(inFlight, key = { "active_${it.id}" }) { item ->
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
                        if (ready.isNotEmpty()) {
                            item(key = "downloads_section_ready") {
                                DownloadsSectionHeader(
                                    title = stringResource(R.string.downloads_section_ready),
                                    count = ready.size
                                )
                            }
                        }
                        items(ready, key = { "ready_${it.id}" }) { item ->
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
                                        DownloadsRepository.retryExport(item.id)
                                        Toast.makeText(context, copyingMsg, Toast.LENGTH_SHORT).show()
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
}

/** فاصل قسم: «يُنزَّل الآن» ثم «على جهازك» */
@Composable
private fun DownloadsSectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = num(count),
            color = CinematixCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** رأس الصفحة: رقمك وحجمك في بطاقتين، لا بطاقة واحدة طويلة */
@Composable
private fun DownloadsSummary(downloads: List<DownloadItemUi>) {
    // الرقم هو عدد الملفات المكتملة فعلاً: كان downloads.size فيعدّ ما يُنزَّل
    // الآن ملفاً على الجهاز قبل أن يوجد
    val readyCount = downloads.count { it.isComplete }
    val activeCount = downloads.count { it.isActive }
    val totalBytes = downloads.filter { it.isComplete }.sumOf { it.bytesDownloaded.coerceAtLeast(0L) }

    // شريط التقدّم لا يُرسم إلا وهناك تنزيل فعلي: كان شريطاً ثابتاً بلا شيء
    // خلفه، يُقرأ كتقدّم وهمي على بطاقة لا تنزيل فيها
    val activeProgress = if (activeCount > 0) {
        downloads.filter { it.isActive }
            .map { it.progress.coerceIn(0f, 100f) / 100f }
            .average()
            .toFloat()
    } else null

    // صفر ملف على الجهاز لا يستحق بطاقة كاملة فارغة: سطر واحد رفيع يقولها
    if (readyCount == 0) {
        CompactSummaryRow(
            value = num(0),
            label = stringResource(R.string.downloads_summary_count_label),
            trailing = if (activeCount > 0) {
                stringResource(R.string.downloads_summary_active_label, num(activeCount))
            } else null
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatTile(
            modifier = Modifier.weight(1f),
            value = num(readyCount),
            label = stringResource(R.string.downloads_summary_count_label),
            accent = CinematixCyan
        )
        StatTile(
            modifier = Modifier.weight(1f),
            value = formatSize(totalBytes),
            label = if (activeCount > 0) {
                stringResource(R.string.downloads_summary_active_label, num(activeCount))
            } else {
                stringResource(R.string.downloads_summary_ready_label, num(readyCount))
            },
            accent = CinematixCyan,
            progress = activeProgress
        )
    }
}

/** سطر واحد رفيع للعدد الصفري: «ملف على الجهاز 0» بدل بطاقة كاملة فارغة */
@Composable
private fun CompactSummaryRow(value: String, label: String, trailing: String?) {
    GlassSurface(corner = 16.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (trailing != null) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = trailing,
                    color = CinematixCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    progress: Float? = null
) {
    GlassSurface(corner = 20.dp) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Text(
                text = value,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            if (progress != null) {
                CinematixProgressLine(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth(),
                    height = 3.dp,
                    color = accent
                )
            } else {
                // نفس الارتفاع محفوظ بلا شريط، فلا تقفز البطاقتان
                Spacer(Modifier.height(3.dp))
            }
        }
    }
}

@Composable
private fun DownloadsEmptyState(onBrowse: () -> Unit, modifier: Modifier = Modifier) {
    // بلا حاوية زجاجية: الشاشة الفارغة تُكتب على الصفحة نفسها. الحاوية كانت
    // تجعلها بطاقة داخل شاشة فارغة، وهي أسوأ من الفراغ الذي تشرحه
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // علامة التطبيق بلونه: قرص متدرّج رقيق حول أيقونة التنزيل
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .background(
                    Brush.linearGradient(
                        listOf(CinematixCyan.copy(alpha = 0.22f), Color(0xFF00FFB0).copy(alpha = 0.14f))
                    ),
                    CircleShape
                )
        ) {
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .background(CinematixBackground, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    CupIcons.Download,
                    contentDescription = null,
                    tint = CinematixCyan,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(R.string.downloads_empty_title),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.downloads_empty_body),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 14.sp,
            lineHeight = 23.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Spacer(Modifier.height(30.dp))
        // الزر بعرض المحتوى لا بعرض الشاشة: أقل ثقلاً من بطاقة بيضاء ضخمة
        Surface(
            onClick = onBrowse,
            shape = RoundedCornerShape(50),
            color = CinematixCyan
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    CupIcons.Search,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.downloads_empty_cta),
                    color = Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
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
    val accent = if (failed) Color(0xFFFF6B6B) else CinematixCyan
    val percent = item.progress.coerceIn(0f, 100f)
    // مصدر لا يرسل طولاً لا يعطي نسبة: «0%» كاذبة تُقرأ كتنزيل متوقف
    val percentKnown = item.contentLength > 0L

    // البطاقة صورة أولاً: الملصق هو البطاقة، والعنوان والحالة فوقه بانحدار
    // داكن، والشريط والأزرار تحته. كانت صفاً بملصق صغير وشريط ملتصق به
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                ),
                RoundedCornerShape(24.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(item.poster).crossfade(true).build(),
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            1f to Color(0xFF0B1220)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    DownloadNaming.displayName(
                        context = context,
                        title = item.title,
                        seriesTitle = item.seriesTitle,
                        seasonNumber = item.seasonNumber,
                        episodeNumber = item.episodeNumber
                    ),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stateLabel(context, item),
                        color = if (failed) accent else Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
            // النسبة والحجم في سطر واحد: النسبة أولاً (يمين في العربية) والحجم
            // في الطرف الآخر. الحجم بوحدة واحدة بعد الرقمين، فلا يقرأه الاتجاه
            // العربي مقلوباً
            if (item.isActive || item.contentLength > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.isActive) {
                        Text(
                            text = if (percentKnown) "${percent.toInt()}%" else stringResource(R.string.downloads_percent_unknown),
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(10.dp))
                        CinematixProgressLine(
                            progress = percent / 100f,
                            modifier = Modifier.weight(1f),
                            height = 6.dp,
                            color = accent
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    if (item.contentLength > 0L) {
                        Text(
                            text = sizePair(item.bytesDownloaded.coerceAtLeast(0L), item.contentLength),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // الزر الأساسي: تشغيل لما اكتمل، وإيقاف/استئناف أثناء التنزيل
                val primaryLabel = when {
                    item.isComplete -> stringResource(R.string.downloads_play)
                    item.isActive -> if (item.isPaused) {
                        stringResource(R.string.downloads_resume)
                    } else {
                        stringResource(R.string.downloads_pause)
                    }
                    else -> stringResource(R.string.downloads_resume)
                }
                val primaryIcon = when {
                    item.isComplete -> CupIcons.PlayArrow
                    item.isActive && !item.isPaused -> CupIcons.Pause
                    else -> CupIcons.PlayArrow
                }
                val primaryOnClick = when {
                    item.isComplete -> onPlay
                    item.isActive && !item.isPaused -> onPause
                    else -> onResume
                }
                Surface(
                    onClick = primaryOnClick,
                    shape = RoundedCornerShape(50),
                    color = if (item.isComplete) CinematixCyan else Color.White.copy(alpha = 0.10f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            primaryIcon,
                            contentDescription = null,
                            tint = if (item.isComplete) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            primaryLabel,
                            color = if (item.isComplete) Color.Black else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Surface(
                    onClick = onRemove,
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.06f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            CupIcons.Delete,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.downloads_cancel),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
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

/**
 * «1 / 260 MB» — الرقمان متجاوران والوحدة مرة واحدة في آخرهما.
 * الصيغة القديمة «1 MB من 260 MB» كانت تُقرأ مقلوبة مع الاتجاه العربي
 */
private fun sizePair(downloaded: Long, total: Long): String {
    if (total <= 0L) return formatSize(downloaded)
    val useGb = total >= 1024L * 1024L * 1024L
    val divisor = if (useGb) 1024.0 * 1024.0 * 1024.0 else 1024.0 * 1024.0
    val unit = if (useGb) "GB" else "MB"
    val d = downloaded / divisor
    val t = total / divisor
    val dText = if (useGb) String.format(java.util.Locale.US, "%.1f", d) else String.format(java.util.Locale.US, "%.0f", d)
    val tText = if (useGb) String.format(java.util.Locale.US, "%.1f", t) else String.format(java.util.Locale.US, "%.0f", t)
    return "$dText / $tText $unit"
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
