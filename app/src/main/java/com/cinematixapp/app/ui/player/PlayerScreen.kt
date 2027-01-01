@file:Suppress("SpellCheckingInspection", "RedundantIf", "CanBeVal")

package com.cinematixapp.app.ui.player

import com.cinematixapp.app.util.categoryLabels
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.util.TypedValue
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import com.cinematixapp.app.data.CinematixCacheManager
import com.cinematixapp.app.data.YouTubeStreams
import com.cinematixapp.app.data.DownloadsRepository
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.cinematixapp.app.R
import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.utils.GlobalPriorityManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.util.num

private val PlayerAccentBlue = Color(0xFF00A7F8)
private val PlayerTrackDark = Color(0xFF2C2C2C)
private val SettingsDialogBg = Color(0xFF2D3035)

private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

@Composable
private fun rememberNetworkConnectivityState(): State<Boolean> {
    val context = LocalContext.current
    val connectivityManager = remember {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    val isConnected = remember { mutableStateOf(checkNetworkConnectivity(connectivityManager)) }

    DisposableEffect(connectivityManager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isConnected.value = true
            }
            override fun onLost(network: Network) {
                isConnected.value = false
            }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val connected = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                isConnected.value = connected
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: Exception) {}
        onDispose {
            try {
                connectivityManager.unregisterNetworkCallback(callback)
            } catch (_: Exception) {}
        }
    }
    return isConnected
}

private fun checkNetworkConnectivity(connectivityManager: ConnectivityManager): Boolean {
    val activeNetwork = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

@SuppressLint("SourceLockedOrientationActivity")
@Composable
fun PlayerScreen(
    id: String,
    type: String,
    videoUrl: String? = null,
    isResume: Boolean = false,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val view = LocalView.current
    val uiState by viewModel.uiState.collectAsState()
    // الحالات التي يجوز أن يُرى فيها دوّار التحضير وحدها: التحضير، والتشغيل
    // قبل أول إطار. الخطأ له بطاقته، والتسليم لمشغّل آخر يُغلق الشاشة — فلا
    // دوّار فوق ملصق لا ينتهي، وهو ما ظهر عند الرجوع من الفيديو
    val isResolving = uiState is PlayerUiState.Loading || uiState is PlayerUiState.Success
    val isNetworkConnected by rememberNetworkConnectivityState()

    var isNetworkEffectivelyLost by remember { mutableStateOf(false) }

    LaunchedEffect(isNetworkConnected) {
        if (isNetworkConnected) {
            isNetworkEffectivelyLost = false
        } else {
            delay(6.seconds)
            isNetworkEffectivelyLost = true
        }
    }

    var isPlayerBuffering by remember { mutableStateOf(true) }
    var isRetryingNetwork by remember { mutableStateOf(false) }
    var retryTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val activity = context.findActivity()
    val mainActivity = activity as? com.cinematixapp.app.MainActivity

    val homeViewModel: com.cinematixapp.app.ui.home.HomeViewModel = viewModel(
        viewModelStoreOwner = (activity as? ComponentActivity) ?: (context as ComponentActivity)
    )

    val handleBack = {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onBack()
    }

    DisposableEffect(Unit) {
        homeViewModel.cancelAllJobs()
        mainActivity?.isPlayerScreenActive = true

        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        onDispose {
            GlobalPriorityManager.setPlayerActive(false)
            mainActivity?.isPlayerScreenActive = false
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    BackHandler { handleBack() }
    // فشل استخراج رابط يوتيوب حالة صريحة، مربوطة بالرابط الذي فشل نفسه: فالبطاقة
    // لا تبقى على فيديو تالٍ ولا على سيرفر آخر، وشاشة التحميل لا تدور بلا سبب.
    var youtubeFailedFor by remember { mutableStateOf<String?>(null) }
    // نص الاستثناء كما هو: نسخة الإصدار مصغّرة، فالسطر الذي يظهر هنا هو الحقيقة
    var youtubeFailureDetail by remember { mutableStateOf<String?>(null) }
    var youtubeRetrying by remember { mutableStateOf(false) }
    var youtubeRetry by remember(videoUrl) { mutableIntStateOf(0) }
    val currentVideoUrl = (uiState as? PlayerUiState.Success)?.videoUrl
    val youtubeFailed = youtubeFailedFor != null && youtubeFailedFor == currentVideoUrl

    LaunchedEffect(isNetworkConnected) {
        if (!isNetworkConnected) return@LaunchedEffect
        // عودة الشبكة بعد فشل الاستخراج تُعيد الاستخراج نفسه، لأن المصدر لم يُبنَ أصلاً
        if (youtubeFailed) youtubeRetry++
        if (uiState is PlayerUiState.Success && isPlayerBuffering) {
            retryTrigger++
        }
    }

    LaunchedEffect(id, type, videoUrl, isNetworkConnected) {
        if (isNetworkConnected && uiState is PlayerUiState.Error) {
            viewModel.loadVideo(context, id, type, videoUrl, isResume)
        } else if (uiState is PlayerUiState.Idle || uiState is PlayerUiState.External) {
            // External: تسليم سابق (فتح التريلر مرّة أخرى) — يُعاد الفتح
            viewModel.loadVideo(context, id, type, videoUrl, isResume)
        }
    }

    // فُتح مشغّل التريلر المستقل: تُغلق هذه الشاشة بدل أن تبقى تحته بحالة
    // تحضير. الرجوع من الفيديو يعود إلى التفاصيل، لا إلى ملصق ودوّار
    val handoffSeq by viewModel.externalHandoffSeq.collectAsState()
    val handoffAtEntry = remember { handoffSeq }
    LaunchedEffect(handoffSeq) {
        if (handoffSeq != handoffAtEntry) onBack()
    }

    var isVideoReady by remember { mutableStateOf(false) }
    // العدّاد في الـViewModel لا هنا: `remember` يُصفَّر مع أي إعادة تكوين أو
    // تغيّر في راية الجاهزية، فرُئي 8 ثم قفز إلى 15. الجلسة تملكه الآن
    val bufferingTimeLeft by viewModel.prepSeconds.collectAsState()
    val bufferingProgress by viewModel.prepProgress.collectAsState()

    // يوتيوب لا يمرّ بعدّاد التحضير: الاستخراج يستغرق ثانية أو ثانيتين، ثم يجب
    // أن يبدأ الفيديو. عدّاد 15 ثانية أمام مقطع قصير كان يبدو كأنه عطل
    val isYouTubeUrl = remember(videoUrl) { YouTubeStreams.isYouTube(videoUrl) }
    // صورة الفيديو أثناء التحميل كما في الكاروان: صورة الردّ إن وصلت، وقبلها
    // صورة يوتيوب المعروفة من المعرّف نفسه، فالشاشة السوداء لا تدوم ثانية كاملة
    var youtubeThumbnail by remember(videoUrl) { mutableStateOf<String?>(null) }
    val youtubeVideoId = remember(videoUrl) { YouTubeStreams.videoId(videoUrl) }
    val youtubeLoadingImage = youtubeThumbnail
        ?: youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    // العدّاد يبدأ لجلسة جديدة فقط: عمل آخر، أو رابط آخر، أو إعادة محاولة.
    // لا يبدأ لأن راية الجاهزية تغيّرت، فذلك كان يُعيده إلى 15 في منتصفه
    LaunchedEffect(id, videoUrl, retryTrigger, isYouTubeUrl) {
        if (!isYouTubeUrl) viewModel.startPrepCountdown("$id|$videoUrl|$retryTrigger")
    }
    // وصل الفيديو: لا عدّاد بعد اليوم، وتوقفه لا يترك رقماً معلقاً
    LaunchedEffect(isVideoReady) {
        if (isVideoReady) viewModel.stopPrepCountdown()
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(modifier = Modifier.fillMaxSize()) {

                when (val state = uiState) {
                    is PlayerUiState.Success -> {
                        ProfessionalPlayer(
                            state = state,
                            isResume = isResume,
                            onBack = handleBack,
                            onProgressUpdate = { pos, dur, quality -> viewModel.savePlaybackProgress(pos, dur, quality) },
                            onBufferingChanged = { isPlayerBuffering = it },
                            onNextEpisode = { nextId ->
                                isVideoReady = false
                                isPlayerBuffering = true
                                val currentServerName = state.servers.find { it.url == state.videoUrl }?.name
                                val nextEp = state.episodes.find { it.safeId == nextId }
                                val nextUrl = nextEp?.servers?.find { it.name == currentServerName }?.url
                                viewModel.loadVideo(context, nextId, "episode", nextUrl, false)
                            },
                            onSwitchServer = { newUrl ->
                                isPlayerBuffering = true
                                viewModel.switchServer(newUrl)
                            },
                            onReady = { isVideoReady = true },
                            contentReadyToShow = true,
                            retryTrigger = retryTrigger,
                            youtubeRetry = youtubeRetry,
                            onYouTubeFailure = { detail ->
                                youtubeRetrying = false
                                youtubeFailedFor = if (detail != null) state.videoUrl else null
                                youtubeFailureDetail = detail
                            },
                            onThumbnail = { youtubeThumbnail = it }
                        )
                    }
                    is PlayerUiState.Error -> {
                        isVideoReady = true
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = handleBack, modifier = Modifier.size(44.dp)) {
                                    Icon(
                                        imageVector = CupIcons.ArrowForward,
                                        contentDescription = "Exit",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = CupIcons.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = state.message.ifBlank {
                                        state.messageRes?.let { stringResource(it) } ?: ""
                                    },
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(32.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(
                                        onClick = {
                                            isVideoReady = false
                                            // إعادة محاولة يدوية = جلسة جديدة: العدّاد يبدأ من 15
                                            retryTrigger++
                                            viewModel.loadVideo(context, id, type, videoUrl)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = PlayerAccentBlue),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(CupIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.player_retry), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    else -> {}
                }

                if (!isVideoReady && !isYouTubeUrl && isResolving && !youtubeFailed) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(120.dp)) {
                                if (bufferingTimeLeft > 0) {
                                    @Suppress("DEPRECATION")
                                    CircularProgressIndicator(
                                        progress = bufferingProgress,
                                        modifier = Modifier.fillMaxSize(),
                                        color = PlayerAccentBlue,
                                        trackColor = Color.White.copy(alpha = 0.05f),
                                        strokeWidth = 6.dp
                                    )
                                    Text(
                                        text = "$bufferingTimeLeft",
                                        color = Color.White,
                                        fontSize = 42.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        modifier = Modifier.fillMaxSize(),
                                        color = PlayerAccentBlue,
                                        trackColor = Color.White.copy(alpha = 0.05f),
                                        strokeWidth = 6.dp
                                    )
                                }
                            }

                            Spacer(Modifier.height(24.dp))

                            Text(
                                text = if (bufferingTimeLeft > 0) stringResource(R.string.player_preparing) else stringResource(R.string.player_buffering),
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = stringResource(R.string.player_wait_quality),
                                color = Color.White.copy(alpha = 0.4f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // يوتيوب: لا عدّاد ولا نسبة، دوّار صغير فقط. كان الشاشة سوداء
                // بلا شيء أثناء الاستخراج، فيبدو كأن الضغطة لم تُسجَّل. يختفي
                // في اللحظة التي يصير فيها الفيديو جاهزاً أو تظهر البطاقة
                if (!isVideoReady && isYouTubeUrl && isResolving && !youtubeFailed) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        val loadingImage = youtubeLoadingImage
                        if (loadingImage != null) {
                            AsyncImage(
                                model = loadingImage,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                // صورة غائبة أو مرفوضة تُبقي الخلفية السوداء والدوّار،
                                // ولا تُظهر خطأً في وجهه أبداً
                                placeholder = ColorPainter(Color.Black),
                                error = ColorPainter(Color.Black)
                            )
                            // تعتيم خفيف كي يُرى الدوّار على أي صورة
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f))
                            )
                        }
                        CircularProgressIndicator(
                            modifier = Modifier.size(44.dp),
                            color = PlayerAccentBlue,
                            trackColor = Color.White.copy(alpha = 0.05f),
                            strokeWidth = 3.dp
                        )
                    }
                }

                if (isNetworkEffectivelyLost && !isRetryingNetwork && isResolving && (uiState !is PlayerUiState.Success || isPlayerBuffering)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.9f))
                            .clickable(enabled = false) {},
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = handleBack, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = CupIcons.ArrowForward,
                                    contentDescription = "Exit",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = CupIcons.WifiOff,
                                contentDescription = "No Internet",
                                tint = Color(0xFFFF5252),
                                modifier = Modifier.size(72.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.player_no_internet),
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.player_no_internet_body),
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(Modifier.height(28.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            isRetryingNetwork = true
                                            delay(2.seconds)
                                            retryTrigger++
                                            if (youtubeFailed) youtubeRetry++
                                            isRetryingNetwork = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                                ) {
                                    Icon(CupIcons.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.player_retry), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }

                                Button(
                                    onClick = handleBack,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.2f)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                                ) {
                                    Icon(CupIcons.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.player_exit), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }

                if (youtubeFailed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.94f))
                            // ‎clickable(enabled = false) لا يستهلك اللمسة فتصل إلى
                            // أزرار المشغل تحته؛ detectTapGestures يستهلكها
                            .pointerInput(Unit) { detectTapGestures { } },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = CupIcons.Warning,
                                contentDescription = null,
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.player_youtube_failed),
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.player_youtube_failed_body),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            // سبب الفشل كما هو، ليُقرأ من الشاشة بلا logcat
                            if (!youtubeFailureDetail.isNullOrBlank()) {
                                Spacer(Modifier.height(12.dp))
                                SelectionContainer {
                                    Text(
                                        text = youtubeFailureDetail.orEmpty(),
                                        color = Color.White.copy(alpha = 0.42f),
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 8,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(24.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = {
                                        if (!youtubeRetrying) {
                                            youtubeRetrying = true
                                            youtubeRetry++
                                        }
                                    },
                                    enabled = !youtubeRetrying,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PlayerAccentBlue,
                                        disabledContainerColor = PlayerAccentBlue.copy(alpha = 0.45f)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                                ) {
                                    if (youtubeRetrying) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.player_retrying), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    } else {
                                        Icon(CupIcons.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.player_retry), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    }
                                }
                                Button(
                                    onClick = handleBack,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.2f)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                                ) {
                                    Icon(CupIcons.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.player_exit), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * وصف عطل التشغيل كما هو: اسم الصنف ورسالته، ثم سلسلة أسبابه، ورمز ردّ الخادم
 * إن كان هو من رفض. رسالة Media3 وحدها تقول «Source error» ولا تسمّي شيئاً،
 * والرمز هو ما يفرّق بين توقيع مرفوض ومدى متعارض ورابط ميت.
 */
private fun describePlaybackError(error: PlaybackException, resolvedWith: String? = null): String {
    val parts = ArrayList<String>(5)
    // أي محاولة أعادت الرابط وبكم مسار مدمج: يُعرف أردء ردّ أم لا مدمج أصلاً
    if (!resolvedWith.isNullOrBlank()) parts.add("resolved: $resolvedWith")
    parts.add("${error.javaClass.name}: ${error.message}")
    var cause: Throwable? = error.cause
    var depth = 0
    while (cause != null && depth < 3) {
        val code = (cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode
        val http = if (code != null) " [HTTP $code]" else ""
        parts.add("← ${cause.javaClass.name}$http: ${cause.message}")
        // الرابط الفاشل نفسه: هو الذي يفرّق بين معامل ناقص ومدى متعارض ورابط ميت
        if (cause is androidx.media3.datasource.HttpDataSource.HttpDataSourceException) {
            val uri = cause.dataSpec.uri
            parts.add("uri: " + shortUri(uri))
            val names = uri.queryParameterNames
            if (names.isNotEmpty()) parts.add("params: " + names.joinToString(","))
        }
        cause = cause.cause
        depth++
    }
    return parts.joinToString("\n")
}

/**
 * الرابط كما هو مع معاملاته. الطول كله لا يهم: المعاملات هي الدليل، فتُقصّ
 * البداية وحدها عند اللزوم ويبقى الاستعلام كاملاً
 */
private fun shortUri(uri: Uri): String {
    val full = uri.toString()
    val query = uri.query
    if (query == null) return if (full.length <= 700) full else full.take(700) + "…"
    val base = (uri.host ?: "") + (uri.path ?: "")
    if (base.length + query.length + 1 <= 700) return "$base?$query"
    val room = (700 - base.length - 2).coerceAtLeast(240)
    return "$base?" + query.take(room) + "…"
}

@SuppressLint("SourceLockedOrientationActivity")
@OptIn(UnstableApi::class)
@Composable
fun ProfessionalPlayer(
    state: PlayerUiState.Success,
    onBack: () -> Unit,
    onProgressUpdate: (Long, Long, Int?) -> Unit,
    onBufferingChanged: (Boolean) -> Unit,
    onNextEpisode: (String) -> Unit,
    onSwitchServer: (String) -> Unit,
    onReady: () -> Unit,
    contentReadyToShow: Boolean,
    retryTrigger: Int = 0,
    youtubeRetry: Int = 0,
    onYouTubeFailure: (String?) -> Unit = {},
    onThumbnail: (String?) -> Unit = {},
    isResume: Boolean = false,
    viewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val activity = context.findActivity()
    val mainActivity = activity as? com.cinematixapp.app.MainActivity

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(state.initialDuration) }
    var playbackState by remember { mutableIntStateOf(Player.STATE_IDLE) }
    // هل بدأ التشغيل فعلاً؟ محاولة فاشلة لا تكتب تقدّماً: كانت تكتب موضعاً
    // صفراً بطابع زمني جديد، فتسرق «متابعة المشاهدة» من حلقة شُغلت حقاً
    var hasStartedPlayback by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var isLocked by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showUnlockButton by remember { mutableStateOf(false) }
    var showBadge by remember { mutableStateOf(true) }

    var autoRetryCount by remember { mutableIntStateOf(0) }

    var isMidBuffering by remember { mutableStateOf(true) }
    LaunchedEffect(isMidBuffering) {
        onBufferingChanged(isMidBuffering)
    }

    var isLongPressing by remember { mutableStateOf(false) }
    var seekIndicator by remember { mutableIntStateOf(0) }
    var seekTrigger by remember { mutableIntStateOf(0) }

    val initialBrightness = remember { 1.0f }
    var brightness by remember { mutableFloatStateOf(initialBrightness) }
    var lastAppliedBrightness by remember { mutableFloatStateOf(-1f) }

    // سطوع الشاشة كان يُرفع إلى 1.0 عند الدخول ولا يُعاد أبداً، فيبقى التطبيق
    // كله ساطعاً بعد الخروج. نلتقط القيمة القادمة قبل تغييرها ونعيدها في onDispose؛
    // ‎-1f تعني «اتبع النظام» وهي القيمة الافتراضية قبل أن نلمس شيئاً
    val brightnessBeforePlayer = remember {
        activity?.window?.attributes?.screenBrightness
            ?: android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    DisposableEffect(Unit) {
        activity?.window?.let { window ->
            val layoutParams = window.attributes
            layoutParams.screenBrightness = 1.0f
            window.attributes = layoutParams
            lastAppliedBrightness = 1.0f
        }
        onDispose {
            activity?.window?.let { window ->
                val layoutParams = window.attributes
                layoutParams.screenBrightness = brightnessBeforePlayer
                window.attributes = layoutParams
            }
        }
    }

    var showQualityDialog by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showEpisodesDialog by remember { mutableStateOf(false) }

    val nextEpisode = remember(state.episodes, state.contentId) {
        val currentIdx = state.episodes.indexOfFirst { it.safeId == state.contentId }
        if (currentIdx != -1 && currentIdx < state.episodes.size - 1) state.episodes[currentIdx + 1] else null
    }
    val hasNextEpisode = nextEpisode != null

    // إن كان العمل منزّلاً ومصدَّراً إلى الجهاز نقرأ الملف المحلي مباشرة،
    // فلا شبكة ولا كاش ولا انتظار
    val localPlaybackUri = remember(state.videoUrl, state.contentId, state.type) {
        DownloadsRepository.localUriFor(context, state.contentId, state.type)
    }
    // رابط يوتيوب ليس ملف فيديو: يُستخرج إلى رابط بث مباشر قبل بناء مصدر
    // الوسائط، ثم يُشغَّل في هذا المشغل نفسه — لا متصفح ولا مشغل يوتيوب.
    // الاستخراج على خيط خلفي، والمشغل لا يُحضَّر قبل وصول الرابط أو فشله.
    val isYouTubeSource = remember(state.videoUrl) { YouTubeStreams.isYouTube(state.videoUrl) }
    var resolvedYouTube by remember(state.videoUrl) { mutableStateOf<YouTubeStreams.Resolved?>(null) }
    // رابط يوتيوب لا يُسلَّم للمشغل أبداً: إما رابط بث مستخرج، أو null مع حالة
    // فشل صريحة. تمرير صفحة المشاهدة إلى ExoPlayer كان يعطي خطأ مضللاً ويجعل
    // كل إعادة محاولة تعيد الرابط نفسه، فلا ينجح شيء.
    LaunchedEffect(state.videoUrl, youtubeRetry, localPlaybackUri) {
        resolvedYouTube = null
        // الملف المنزّل يسبق الشبكة: لا استخراج ولا بطاقة فشل فوق تشغيل سليم
        if (!isYouTubeSource || localPlaybackUri != null) {
            onYouTubeFailure(null)
            return@LaunchedEffect
        }
        var failure: Throwable? = null
        val direct = withContext(Dispatchers.IO) {
            try {
                YouTubeStreams.resolve(state.videoUrl)
            } catch (e: CancellationException) {
                // إلغاء النطاق ليس فشلاً: يُعاد رميه ولا يُسجَّل ولا يُعرض
                throw e
            } catch (e: Throwable) {
                // ‎Throwable لا Exception: عطل protobuf يصل NoClassDefFoundError
                // وهو Error، وكان سيفلت من هنا ويسقط التطبيق قبل بطاقة الفشل
                failure = e
                null
            }
        }
        if (direct != null) {
            resolvedYouTube = direct
            onThumbnail(direct.thumbnailUrl)
            onYouTubeFailure(null)
        } else {
            val error = failure
            // إن كان السبب protobuf نسمّيه: تعارض نسخه يظهر عند التشغيل لا عند البناء
            val protobuf = error?.let { YouTubeStreams.protobufDiagnosis(it) }
            val detail = "${error?.javaClass?.name}: ${error?.message}"
            android.util.Log.w(
                "PlayerScreen",
                "YouTube extraction failed: $detail" +
                    if (protobuf != null) " | PROTOBUF_RUNTIME_MISMATCH: $protobuf" else ""
            )
            try {
                val crashlytics = com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                crashlytics.log(
                    (if (protobuf != null) "PROTOBUF_RUNTIME_MISMATCH " else "") +
                        "youtube extraction failed: ${state.videoUrl.take(120)} :: $detail"
                )
                // ‎log() أثرٌ فقط ولا ينشئ تقريراً؛ recordException هو ما يظهر
                // في لوحة Crashlytics كعطل غير قاتل
                if (error != null) crashlytics.recordException(error)
            } catch (_: Exception) {
                // تسجيل الأعطال لا يُسقط التشغيل
            }
            onYouTubeFailure(describeFailure(error))
        }
    }

    // الجودة والترجمة لمسار يوتيوب وحده، وتُصفَّر مع كل فيديو جديد
    var selectedQuality by remember(state.videoUrl) { mutableIntStateOf(0) }   // 0 = تلقائي
    // بلا مفتاح: المستمع يُنشأ مرة واحدة وقد يُلغي الترجمة بنفسه عند فشلها
    var selectedSubtitleTag by remember { mutableStateOf<String?>(null) }
    // جودة مدمجة فشلت مرة: نرجع للمدمج ولا نعيد المحاولة بها حتى يختار المستخدم غيرها.
    // بلا مفتاح: مستمع المشغل يُنشأ مرة واحدة ويكتب فيه، فلو كان مفتاحاً على الرابط
    // لكتب في نسخة مهجورة من الحالة، فلا يرى الباني الرجوع ولا يصل الخطأ للشاشة
    var forceMuxed by remember { mutableStateOf(false) }
    LaunchedEffect(state.videoUrl) {
        forceMuxed = false
        selectedSubtitleTag = null
    }
    var showYouTubeQualityDialog by remember { mutableStateOf(false) }
    var showYouTubeCaptionDialog by remember { mutableStateOf(false) }

    val youtubeOptions = resolvedYouTube?.options.orEmpty()
    val subtitleTracks = resolvedYouTube?.subtitles.orEmpty()
    // التلقائي هو الرابط المدمج الواحد، كما يفعل الكاروان: رابط واحد فيه الصورة
    // والصوت. الجودات المنفصلة تبقى في القائمة، ولا تُطلب إلا إذا اختارها هو
    val muxedQuality = resolvedYouTube?.muxed
    val autoQuality = muxedQuality ?: youtubeOptions.firstOrNull()
    val chosenQuality = if (selectedQuality == 0) {
        autoQuality
    } else {
        youtubeOptions.firstOrNull { it.height == selectedQuality } ?: autoQuality
    }
    val chosenSubtitle = subtitleTracks.firstOrNull { it.languageTag == selectedSubtitleTag }
    // بعد الرجوع للمدمج: المعروض في القائمة هو المدمج لا الجودة التي فشلت
    val displayedQuality = if (forceMuxed) {
        muxedQuality ?: chosenQuality
    } else {
        chosenQuality
    }

    val effectiveVideoUri: String? = when {
        localPlaybackUri != null -> localPlaybackUri
        isYouTubeSource -> chosenQuality?.let { it.videoUrl }
        else -> state.videoUrl
    }

    // مصدر يوتيوب لا يلبس هوية العميل الذي جلب الرابط: الكاروان يشغّل الرابط
    // نفسه بلا أي رأس ولا وكيل، ويعمل. إرسال الهوية كان تخميناً خاطئاً
    val isYouTubeStream = isYouTubeSource && localPlaybackUri == null
    val sourceHeaders: Map<String, String> = if (isYouTubeStream) emptyMap() else state.headers

    // مصدر يوتيوب يُطلب كما يطلبه الكاروان بالضبط: لا هوية عميل، ولا رؤوس،
    // ولا كاش على القرص، وDefaultHttpDataSource (‏HttpURLConnection، HTTP/1.1)
    // لا OkHttp. الكاروان يثبت أن googlevideo لا يحتاج شيئاً من هذا، والكاش هو
    // الأخطر: CacheDataSource يبني Range من المحفوظ، فيصير الطلب الثاني مختلفاً
    val dataSourceFactory = remember(state.videoUrl, sourceHeaders, localPlaybackUri) {
        if (localPlaybackUri != null) {
            androidx.media3.datasource.DefaultDataSource.Factory(context)
        } else if (isYouTubeStream) {
            androidx.media3.datasource.DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(15_000)
                .setAllowCrossProtocolRedirects(true)
        } else {
            CinematixCacheManager.getCacheDataSourceFactory(context, state.headers)
        }
    }

    // يبني مصدر المشاهدة: رابط واحد، أو صورة بلا صوت مدموجة مع الصوت حين اختار
    // المستخدم جودة أعلى من المدمج. الترجمة تُركَّب على نفس العنصر فتظهر على الفيديو
    val buildPlaybackSource: (String) -> MediaSource = { playableUri ->
        val extractorsFactory = DefaultExtractorsFactory().apply {
            // ليوتيوب: سلوك المستخرج الافتراضي كما عند الكاروان، بلا خياراتنا
            if (!isYouTubeStream) {
                setConstantBitrateSeekingEnabled(true)
                setMp4ExtractorFlags(Mp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS)
            }
        }
        val factory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
        val option = if (isYouTubeStream) chosenQuality else null
        val muxedFallback = muxedQuality?.videoUrl
        val videoUri = when {
            !isYouTubeStream -> playableUri
            forceMuxed -> muxedFallback ?: option?.videoUrl ?: playableUri
            else -> option?.videoUrl ?: playableUri
        }
        val audioUrl = if (isYouTubeStream && !forceMuxed) option?.audioUrl else null
        val subtitle = if (isYouTubeStream) chosenSubtitle else null

        val videoItem = MediaItem.Builder()
            .setUri(videoUri)
            .apply {
                if (subtitle != null) {
                    setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
                                .setMimeType(MimeTypes.APPLICATION_TTML)
                                .setLanguage(subtitle.languageTag)
                                .setLabel(subtitle.label)
                                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                .build()
                        )
                    )
                }
            }
            .build()

        if (audioUrl.isNullOrBlank()) {
            factory.createMediaSource(videoItem)
        } else {
            MergingMediaSource(
                factory.createMediaSource(videoItem),
                factory.createMediaSource(MediaItem.fromUri(audioUrl))
            )
        }
    }

    // النصوص التي تُقرأ داخل مستمع المشغّل: كائن مجهول لا يمكنه نداء stringResource
    val msgSubtitleFailed = stringResource(R.string.player_subtitle_failed)
    val msgQualityFallback = stringResource(R.string.player_quality_fallback)
    val msgServerRefused = stringResource(R.string.player_server_refused)
    val msgServerUnreachable = stringResource(R.string.player_server_unreachable)
    val msgFileNotFound = stringResource(R.string.player_error_file_not_found)
    val msgDecoderFailed = stringResource(R.string.player_error_decoder)
    val msgPlaybackError = stringResource(R.string.player_error_generic)

    val trackSelector = remember {
        androidx.media3.exoplayer.trackselection.DefaultTrackSelector(context)
    }

    // المستمع يُنشأ مرة واحدة، فيقرأ هذه القيم من حالتها الحالية لا من أول تركيب
    val currentIsYouTube = rememberUpdatedState(isYouTubeStream)
    val currentChosenQuality = rememberUpdatedState(chosenQuality)
    val currentChosenSubtitle = rememberUpdatedState(chosenSubtitle)
    val currentMuxedQuality = rememberUpdatedState(muxedQuality)
    val currentResolvedSummary = rememberUpdatedState(resolvedYouTube?.resolvedWith)

    val exoPlayer = remember {
        val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(context).apply {
            setEnableDecoderFallback(true)
        }

        // 🚀 إعدادات السرعة الفائقة لبدء التشغيل الفوري
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,  // الحد الأدنى للاحتفاظ بالبيانات
                50_000,  // الحد الأقصى للاحتفاظ بالبيانات
                100,     // 🔥 السرعة الفائقة: كسر العداد وبدء العرض بعد تحميل 100 جزء من الثانية فقط
                500      // بعد أي تقطيع بسيط يحتاج نصف ثانية فقط للعودة
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                val targetHeight = state.initialQuality ?: if (isResume) 480 else Int.MAX_VALUE
                if (targetHeight != Int.MAX_VALUE) {
                    trackSelector.setParameters(
                        trackSelector.buildUponParameters()
                            .setMaxVideoSize(Int.MAX_VALUE, targetHeight)
                            .setExceedVideoConstraintsIfNecessary(true)
                            .build()
                    )
                }

                // المصدر والتحضير ملك الـLaunchedEffect وحده (أدناه): كانا هنا
                // ثم يُعادان فوراً هناك، فيُحضَّر المصدر مرتين في كل تشغيل
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
                playWhenReady = contentReadyToShow

                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                        mainActivity?.isVideoPlaying = playing
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val currentQuality = getSelectedQualityHeight(this@apply)
                        val exoDur = this@apply.duration
                        val safeDur = if (exoDur == C.TIME_UNSET || exoDur <= 0) duration else exoDur
                        // الحفظ عند العطل فقط إن كان التشغيل قد بدأ: العطل قبل
                        // أول إطار ليس مشاهدة، ولا يجوز أن يُنشئ سجلّ تقدّم
                        if (hasStartedPlayback) {
                            onProgressUpdate(currentPosition, safeDur, currentQuality)
                        }

                        // 4xx ليس عطلاً في الشبكة: خادم ميت أو رابط مرفوض. إعادة
                        // المحاولة عليه ست مرات تعني تسع ثوانٍ ثم تشخيص خاطئ
                        val httpStatus = (error.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)
                            ?.responseCode
                        val isConnectionFailure =
                            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                        val isServerFailure = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                            httpStatus != null && httpStatus in 500..599
                        val isDeadServer = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                            httpStatus != null && httpStatus in 400..499

                        // 1) الشبكة و5xx أولاً: عطل عابر يُعاد عليه كما في كل مصدر
                        // آخر، ولا يكون سبباً لخفض الجودة
                        if ((isConnectionFailure || isServerFailure) && autoRetryCount < 6) {
                            isMidBuffering = true
                            autoRetryCount++
                            scope.launch {
                                delay(1500)
                                this@apply.prepare()
                                this@apply.play()
                            }
                            return
                        }

                        // 2) الترجمة تُحمَّل أثناء تحضير المصدر، ففشلها يصل هنا قبل
                        // أن يبدأ التشغيل. نعرفها من أنفسنا: المصدر الحالي يحمل
                        // ترجمة أم لا. فنزيلها ونكمل بلا ترجمة، والجودة لا تُمس
                        if (currentChosenSubtitle.value != null && selectedSubtitleTag != null) {
                            selectedSubtitleTag = null
                            android.widget.Toast.makeText(
                                context,
                                msgSubtitleFailed,
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                            return
                        }

                        // 3) جودة منفصلة اختارها هو وفشلت فشلاً حقيقياً: نرجع للمدمج
                        // ونقولها، بدل شاشة خطأ. الفشل العابر عولج أعلاه
                        val mergedQuality = currentChosenQuality.value
                        val muxedFallback = currentMuxedQuality.value?.videoUrl
                        if (currentIsYouTube.value && mergedQuality?.audioUrl != null && !forceMuxed &&
                            muxedFallback != null) {
                            forceMuxed = true
                            android.widget.Toast.makeText(
                                context,
                                msgQualityFallback,
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            return
                        }

                        // 4) 4xx: الخادم رفض الرابط نفسه، وإعادة المحاولة عبث
                        if (isDeadServer) {
                            isMidBuffering = false
                            viewModel.setPlaybackError(
                                msgServerRefused,
                                describePlaybackError(error, currentResolvedSummary.value)
                            )
                            return
                        }

                        // 5) محاولات الشبكة استُنفدت
                        if (isConnectionFailure || isServerFailure) {
                            isMidBuffering = false
                            viewModel.setPlaybackError(msgServerUnreachable, describePlaybackError(error, currentResolvedSummary.value))
                            return
                        }

                        val message = when (error.errorCode) {
                            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> msgFileNotFound
                            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> msgDecoderFailed
                            else -> msgPlaybackError
                        }
                        viewModel.setPlaybackError(message, describePlaybackError(error, currentResolvedSummary.value))
                    }

                    override fun onPlaybackStateChanged(exoState: Int) {
                        playbackState = exoState
                        if (exoState == Player.STATE_READY) {
                            autoRetryCount = 0
                            hasStartedPlayback = true
                            val realDuration = this@apply.duration
                            if (realDuration > 0) {
                                duration = realDuration
                            }
                            currentPosition = this@apply.currentPosition
                            isMidBuffering = false
                            onReady()
                        } else if (exoState == Player.STATE_BUFFERING) {
                            isMidBuffering = true
                        } else if (exoState == Player.STATE_ENDED) {
                            isMidBuffering = false
                            if (nextEpisode != null) {
                                onNextEpisode(nextEpisode.safeId)
                            } else {
                                controlsVisible = true
                            }
                        }
                    }
                })
            }
    }

    LaunchedEffect(retryTrigger) {
        val playableUri = effectiveVideoUri
        if (retryTrigger > 0 && !playableUri.isNullOrBlank()) {
            val currentPos = exoPlayer.currentPosition
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.setMediaSource(buildPlaybackSource(playableUri))
            if (currentPos > 0) exoPlayer.seekTo(currentPos)
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    // مشغّل يبقى «يحمّل» بلا نهاية ليس حالة تُترك: سقف زمني يُعلن العطل
    // ويُظهر زر إعادة المحاولة، بدل دوّار لا ينتهي على حلقة سليمة
    LaunchedEffect(playbackState, retryTrigger) {
        if (playbackState == Player.STATE_BUFFERING) {
            val started = android.os.SystemClock.elapsedRealtime()
            while (android.os.SystemClock.elapsedRealtime() - started < 30_000L) {
                kotlinx.coroutines.delay(500)
                if (playbackState != Player.STATE_BUFFERING) return@LaunchedEffect
            }
            if (playbackState == Player.STATE_BUFFERING) {
                viewModel.setPlaybackError(msgPlaybackError, "stuck buffering for 30s")
            }
        }
    }

    LaunchedEffect(contentReadyToShow) {
        if (contentReadyToShow && playbackState != Player.STATE_ENDED) {
            exoPlayer.playWhenReady = true
        }
    }

    // مفتاح الجودة والترجمة هنا: تغييرهما يعيد بناء المصدر ويحفظ الموضع، فلا
    // يعود الفيديو إلى بدايته حين يختار المستخدم جودة أخرى
    LaunchedEffect(effectiveVideoUri, sourceHeaders, selectedQuality, selectedSubtitleTag, forceMuxed) {
        val playableUri = effectiveVideoUri
        if (playableUri.isNullOrBlank()) return@LaunchedEffect
        val currentPos = exoPlayer.currentPosition
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaSource(buildPlaybackSource(playableUri))
        // أول تحضير لا currentPos فيه (صفر)، فنأخذ موضع الاستئناف من الحالة
        val startAt = if (currentPos > 0) currentPos else state.initialPosition
        if (startAt > 0) exoPlayer.seekTo(startAt)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = contentReadyToShow
    }

    LaunchedEffect(showEpisodesDialog) {
        if (showEpisodesDialog) {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(controlsVisible, isLocked) {
        if (controlsVisible && !isLocked && playbackState != Player.STATE_ENDED) {
            delay(5.seconds)
            controlsVisible = false
        }
    }

    LaunchedEffect(Unit) {
        delay(10.seconds)
        showBadge = false
    }

    LaunchedEffect(seekTrigger) {
        if (seekTrigger > 0) {
            delay(600.milliseconds)
            seekIndicator = 0
        }
    }

    var lastSavedPosition by remember { mutableLongStateOf(-1L) }
    var lastSaveTime by remember { mutableLongStateOf(0L) }
    var hasMarkedWatched by remember { mutableStateOf(false) }

    LaunchedEffect(exoPlayer) {
        while (true) {
            if (exoPlayer.isPlaying) {
                currentPosition = exoPlayer.currentPosition
                val now = System.currentTimeMillis()

                // عشر ثوانٍ كانت تُخرج الحلقة من «متابعة المشاهدة» بمجرد فتحها
                // بالخطأ. المشاهدة تُحتسب بنسبة من المدة كما في مسار التصدير
                val knownDuration = if (exoPlayer.duration == C.TIME_UNSET || exoPlayer.duration <= 0) {
                    duration
                } else {
                    exoPlayer.duration
                }
                val watchedEnough = knownDuration > 0 &&
                    currentPosition >= (knownDuration * 0.9).toLong()

                if (watchedEnough && !hasMarkedWatched) {
                    viewModel.markAsWatched(state.contentId)
                    hasMarkedWatched = true

                    val currentQuality = getSelectedQualityHeight(exoPlayer)
                    val exoDur = exoPlayer.duration
                    val safeDur = if (exoDur == C.TIME_UNSET || exoDur <= 0) duration else exoDur
                    onProgressUpdate(currentPosition, safeDur, currentQuality)
                    lastSaveTime = now
                    lastSavedPosition = currentPosition
                }

                if (now - lastSaveTime >= 8000 || abs(currentPosition - lastSavedPosition) > 10000) {
                    val currentQuality = getSelectedQualityHeight(exoPlayer)
                    val exoDur = exoPlayer.duration
                    val safeDur = if (exoDur == C.TIME_UNSET || exoDur <= 0) duration else exoDur

                    onProgressUpdate(currentPosition, safeDur, currentQuality)
                    lastSaveTime = now
                    lastSavedPosition = currentPosition
                }
            }
            delay(500.milliseconds)
        }
    }

    LaunchedEffect(isLongPressing) {
        if (isLongPressing) {
            exoPlayer.playbackParameters = PlaybackParameters(2f)
        } else {
            exoPlayer.playbackParameters = PlaybackParameters(1f)
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            val finalPos = exoPlayer.currentPosition
            val exoDur = exoPlayer.duration
            val safeDur = if (exoDur == C.TIME_UNSET || exoDur <= 0) duration else exoDur

            if (finalPos > 0 && safeDur > 0) {
                onProgressUpdate(finalPos, safeDur, getSelectedQualityHeight(exoPlayer))
            }
            exoPlayer.release()
        }
    }

    // فيلم كان موقوفاً يعود تلقائياً بعد مكالمة أو تبديل تطبيق لأن play()
    // كانت تُنادى دائماً. نستأنف فقط ما كان يعمل فعلاً
    var wasPlayingBeforePause by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    wasPlayingBeforePause = exoPlayer.isPlaying
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!isLocked && !showEpisodesDialog) {
                        if (exoPlayer.playbackState == Player.STATE_IDLE) {
                            exoPlayer.prepare()
                        }
                        if (wasPlayingBeforePause) exoPlayer.play()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val aspectRatioIcon = when (resizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_FIT -> CupIcons.Fullscreen
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> CupIcons.FullscreenExit
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> CupIcons.ZoomIn
        else -> CupIcons.AspectRatio
    }

    val isNearEnd = duration > 0 && (duration - currentPosition) <= 10000 && hasNextEpisode && playbackState != Player.STATE_ENDED
    val secondsLeftToNextEp = if (isNearEnd) ((duration - currentPosition) / 1000).coerceIn(0, 10).toInt() else 0

    val allCats = state.allCategories
    val note = state.note

    val hasTurkish = allCats.any { cat ->
        val c = cat.trim()
        c.contains("تركية") || c.contains("تركي") || c.contains("تركيه") ||
                c.contains("تركى") || c.contains("ترك") || c.contains("ترک") ||
                c.contains("ترڪ") || c.contains("turk", ignoreCase = true)
    }
    val hasTurkishDubbed = allCats.any { it.contains("تركي مدبلج") }

    val hasArabic = allCats.any { it.contains("مسلسلات عربية") || it.contains("افلام عربية") || it.contains("أفلام عربية") || it.contains("عربية") || it.contains("عربي") }

    val hasForeign = allCats.any { cat ->
        val c = cat.trim()
        c.contains("اجنب") || c.contains("أجنب") ||
                c.contains("انجليز") || c.contains("إنجليز") ||
                c.contains("امريك") || c.contains("أمريك") ||
                c.contains("هندي") || c.contains("هندية") ||
                c.contains("english", ignoreCase = true) || c.contains("foreign", ignoreCase = true)
    }

    val hasAnimation = allCats.any { cat ->
        val c = cat.trim()
        c.contains("انيميشن") || c.contains("أنيميشن") ||
                c.contains("انميشن") || c.contains("أنميشن")
    }

    // التسميات من الموارد؛ المطابقة على note تبقى عربية لأنها بيانات
    val arabicLabel = stringResource(R.string.lang_arabic)
    val turkishLabel = stringResource(R.string.lang_turkish)
    val unspecifiedLabel = stringResource(R.string.lang_unspecified)
    val unavailableLabel = stringResource(R.string.lang_unavailable)
    val (currentAudioText, currentSubtitleText) = when {
        hasTurkish -> {
            if (hasTurkishDubbed) arabicLabel to unavailableLabel
            else turkishLabel to arabicLabel
        }
        hasArabic -> {
            arabicLabel to unavailableLabel
        }
        hasAnimation -> {
            when {
                note.contains("مدبلج") -> arabicLabel to unavailableLabel
                note.contains("مترجم") -> unspecifiedLabel to arabicLabel
                else -> unspecifiedLabel to unavailableLabel
            }
        }
        hasForeign -> {
            unspecifiedLabel to arabicLabel
        }
        else -> {
            unspecifiedLabel to unavailableLabel
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (true) {
                            if (isLocked) {
                                showUnlockButton = true
                                scope.launch {
                                    delay(4.seconds)
                                    showUnlockButton = false
                                }
                            } else {
                                controlsVisible = !controlsVisible
                            }
                        }
                    },
                    onDoubleTap = { offset ->
                        if (!isLocked && playbackState != Player.STATE_BUFFERING) {
                            val screenWidth = size.width
                            if (offset.x < screenWidth / 2) {
                                val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0)
                                currentPosition = newPos
                                exoPlayer.seekTo(newPos)
                                seekIndicator = -1
                                seekTrigger++
                            } else {
                                val newPos = (exoPlayer.currentPosition + 10000).coerceAtMost(duration)
                                currentPosition = newPos
                                exoPlayer.seekTo(newPos)
                                seekIndicator = 1
                                seekTrigger++
                            }
                        }
                    },
                    onLongPress = {
                        if (!isLocked && playbackState == Player.STATE_READY) {
                            isLongPressing = true
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    waitForUpOrCancellation()
                    isLongPressing = false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    this.resizeMode = resizeMode
                    setKeepContentOnPlayerReset(true)
                    keepScreenOn = true
                    // الترجمة بخط التطبيق العربي نفسه (Cairo) لا بخط لاتيني يكسر
                    // تشكيل العربي، وبحجم واضح وظل خفيف يقرأ على أي خلفية
                    val captionTypeface = ResourcesCompat.getFont(ctx, R.font.cairo_regular)
                    subtitleView?.setStyle(
                        CaptionStyleCompat(
                            android.graphics.Color.WHITE,
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            android.graphics.Color.BLACK,
                            captionTypeface
                        )
                    )
                    subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                    subtitleView?.setApplyEmbeddedStyles(false)
                    subtitleView?.setApplyEmbeddedFontSizes(false)
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
            },
            update = { playerView ->
                if (playerView.player != exoPlayer) {
                    playerView.player = exoPlayer
                }
                playerView.resizeMode = resizeMode
                playerView.keepScreenOn = true
            },
            modifier = Modifier.fillMaxSize()
        )

        val seekScale by animateFloatAsState(
            targetValue = if (seekIndicator != 0) 1.2f else 0.8f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "SeekScale"
        )

        AnimatedVisibility(
            visible = seekIndicator == 1,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.4f)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.12f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .graphicsLayer(scaleX = seekScale, scaleY = seekScale)
                            .background(Color.White.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = CupIcons.FastForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "10+",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = seekIndicator == -1,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.4f)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .graphicsLayer(scaleX = seekScale, scaleY = seekScale)
                            .background(Color.White.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = CupIcons.FastRewind,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "10-",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        if (isMidBuffering && playbackState != Player.STATE_ENDED && !controlsVisible) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = PlayerAccentBlue,
                strokeWidth = 4.dp
            )
        }

        AnimatedVisibility(
            visible = isLongPressing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 120.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.player_speed_2x),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (playbackState == Player.STATE_ENDED && !hasNextEpisode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .clickable {
                        exoPlayer.seekTo(0)
                        exoPlayer.play()
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = CupIcons.Replay,
                        contentDescription = "Replay",
                        tint = Color.White,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.player_restart),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (isNearEnd && !controlsVisible && nextEpisode != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 36.dp, vertical = 32.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Button(
                        onClick = { onNextEpisode(nextEpisode.safeId) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp)
                    ) {
                        Text(stringResource(R.string.player_next_episode), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.width(8.dp))
                        Icon(CupIcons.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.player_next_episode_in, num(secondsLeftToNextEp)),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        val actualSeason = if (nextEpisode.safeSeasonNumber > 0) nextEpisode.safeSeasonNumber else 1
                        val nextEpLabel = nextEpisode.title.ifEmpty { stringResource(R.string.player_episode_number, num(nextEpisode.safeEpisodeNumber)) }
                        Text(
                            text = stringResource(R.string.player_episode_and_season, nextEpLabel, num(actualSeason)),
                            color = Color.White.copy(0.85f),
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !isLocked && playbackState != Player.STATE_ENDED,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))) {
                PlayerTopBar(
                    title = state.titleRes?.let { stringResource(it) } ?: state.title,
                    subtitle = state.episodeInfo ?: state.subtitleRes?.let { res ->
                        if (state.subtitleArgs.isEmpty()) stringResource(res)
                        else stringResource(res, *state.subtitleArgs.toTypedArray())
                    } ?: state.subtitle,
                    onBack = onBack
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 24.dp, top = 60.dp, bottom = 90.dp)
                ) {
                    BrightnessControl(
                        brightness = brightness,
                        onBrightnessChange = { newVal ->
                            brightness = newVal
                            if (abs(newVal - lastAppliedBrightness) >= 0.03f || newVal <= 0.02f || newVal >= 0.98f) {
                                lastAppliedBrightness = newVal
                                activity?.let { act ->
                                    val layoutParams = act.window.attributes
                                    layoutParams.screenBrightness = newVal
                                    act.window.attributes = layoutParams
                                }
                            }
                        }
                    )
                }

                PlayerCenterControls(
                    isPlaying = isPlaying,
                    isBuffering = isMidBuffering,
                    onTogglePlay = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                    onSeekBack = {
                        val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0)
                        currentPosition = newPos
                        exoPlayer.seekTo(newPos)
                    },
                    onSeekForward = {
                        val newPos = (exoPlayer.currentPosition + 10000).coerceAtMost(duration)
                        currentPosition = newPos
                        exoPlayer.seekTo(newPos)
                    }
                )

                val nextEpisodeName = nextEpisode?.title?.ifEmpty { stringResource(R.string.player_episode_number, num(nextEpisode.safeEpisodeNumber)) } ?: ""

                PlayerBottomBar(
                    currentPosition = currentPosition,
                    duration = duration,
                    onSeek = { newPos ->
                        currentPosition = newPos
                        exoPlayer.seekTo(newPos)
                    },
                    onLock = {
                        isLocked = true
                        controlsVisible = false
                        showUnlockButton = false
                    },
                    onQuality = {
                        if (isYouTubeSource && youtubeOptions.isNotEmpty()) {
                            showYouTubeQualityDialog = true
                        } else if (state.videoUrl.contains(".m3u8", ignoreCase = true)) {
                            showQualityDialog = true
                        } else {
                            showServerDialog = true
                        }
                    },
                    onAudio = { showAudioDialog = true },
                    onSubtitles = {
                        if (isYouTubeSource && subtitleTracks.isNotEmpty()) {
                            showYouTubeCaptionDialog = true
                        } else {
                            showSubtitleDialog = true
                        }
                    },
                    hasCaptions = !isYouTubeSource || subtitleTracks.isNotEmpty(),
                    onEpisodes = { showEpisodesDialog = true },
                    onNextEpisode = {
                        if (nextEpisode != null) {
                            onNextEpisode(nextEpisode.safeId)
                        }
                    },
                    onAspectRatio = {
                        resizeMode = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    hasEpisodes = state.episodes.isNotEmpty() || state.type == "episode",
                    hasNextEpisode = hasNextEpisode,
                    nextEpisodeName = nextEpisodeName,
                    aspectRatioIcon = aspectRatioIcon
                )
            }
        }

        AnimatedVisibility(
            visible = isLocked && showUnlockButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 32.dp, bottom = 24.dp)
                    .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        isLocked = false
                        controlsVisible = true
                        showUnlockButton = false
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = CupIcons.LockOpen,
                        contentDescription = "Unlock",
                        tint = PlayerAccentBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.player_unlock),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showBadge && !isLocked && state.categories.isNotEmpty() && playbackState != Player.STATE_ENDED,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 20.dp, end = 28.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = categoryLabels(state.categories).take(3).joinToString(stringResource(R.string.player_list_separator)),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(20.dp)
                        .background(PlayerAccentBlue, RoundedCornerShape(2.dp))
                )
            }
        }

        if (showQualityDialog) {
            TrackSelectionDialog(
                player = exoPlayer,
                trackType = C.TRACK_TYPE_VIDEO,
                title = stringResource(R.string.player_video_quality),
                onDismiss = { showQualityDialog = false },
                onQualitySelected = { selectedHeight ->
                    onProgressUpdate(currentPosition, duration, selectedHeight)
                }
            )
        }

        if (showServerDialog) {
            ServerSelectionDialog(
                servers = state.servers,
                currentUrl = state.videoUrl,
                onSelect = { url ->
                    onSwitchServer(url)
                    showServerDialog = false
                },
                onDismiss = { showServerDialog = false }
            )
        }

        if (showAudioDialog) {
            StaticTrackSelectionDialog(title = stringResource(R.string.player_audio), selectedOption = currentAudioText) { showAudioDialog = false }
        }

        if (showSubtitleDialog) {
            StaticTrackSelectionDialog(title = stringResource(R.string.player_subtitles), selectedOption = currentSubtitleText) { showSubtitleDialog = false }
        }

        if (showYouTubeQualityDialog) {
            PlayerChoiceDialog(
                title = stringResource(R.string.player_quality),
                options = buildList {
                    // ما يُعرض هو ما يُشغَّل فعلاً: بعد الرجوع للمدمج لا نقول 1080p
                    val autoLabel = buildString {
                        append(stringResource(R.string.player_auto))
                        // الأقواس تُضاف فقط حين يوجد اسم جودة فعلي
                        displayedQuality?.label?.takeIf { it.isNotBlank() }?.let { append(" (").append(it).append(")") }
                    }
                    add(autoLabel to (selectedQuality == 0))
                    youtubeOptions.forEach {
                        val ticked = if (selectedQuality == 0) false else it.height == displayedQuality?.height
                        val qLabel = if (it.label.isBlank()) stringResource(R.string.player_auto) else it.label
                        add(qLabel to ticked)
                    }
                },
                onSelect = { index ->
                    selectedQuality = if (index == 0) 0 else youtubeOptions.getOrNull(index - 1)?.height ?: 0
                    // اختيار جديد يعني محاولة جديدة، ولو كانت السابقة قد رجعت للمدمج
                    forceMuxed = false
                    showYouTubeQualityDialog = false
                },
                onDismiss = { showYouTubeQualityDialog = false }
            )
        }

        if (showYouTubeCaptionDialog) {
            PlayerChoiceDialog(
                title = stringResource(R.string.player_subtitles),
                options = buildList {
                    add(stringResource(R.string.player_no_subtitles) to (selectedSubtitleTag == null))
                    subtitleTracks.forEach {
                        val sLabel = when {
                            it.languageTag == "ar" -> if (it.auto) stringResource(R.string.subtitle_ar_auto) else stringResource(R.string.lang_arabic)
                            else -> if (it.auto) stringResource(R.string.subtitle_en_auto) else stringResource(R.string.subtitle_en)
                        }
                        add(sLabel to (selectedSubtitleTag == it.languageTag))
                    }
                },
                onSelect = { index ->
                    selectedSubtitleTag = if (index == 0) null else subtitleTracks.getOrNull(index - 1)?.languageTag
                    showYouTubeCaptionDialog = false
                },
                onDismiss = { showYouTubeCaptionDialog = false }
            )
        }

        AnimatedVisibility(
            visible = showEpisodesDialog,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (state.episodes.isNotEmpty()) {
                SeasonsAndEpisodesOverlay(
                    episodes = state.episodes,
                    currentId = state.contentId,
                    onSelect = { selectedId ->
                        onNextEpisode(selectedId)
                        showEpisodesDialog = false
                    },
                    onDismiss = { showEpisodesDialog = false }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .clickable { showEpisodesDialog = false },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(shape = RoundedCornerShape(16.dp), color = SettingsDialogBg) {
                        Text(
                            stringResource(R.string.player_episodes_unavailable),
                            color = Color.White,
                            modifier = Modifier.padding(24.dp),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BrightnessControl(brightness: Float, onBrightnessChange: (Float) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = CupIcons.WbSunny,
            contentDescription = "Brightness",
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(130.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val newBrightness = (1f - (change.position.y / 130.dp.toPx())).coerceIn(0.01f, 1f)
                        onBrightnessChange(newBrightness)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newBrightness = (1f - (offset.y / 130.dp.toPx())).coerceIn(0.01f, 1f)
                        onBrightnessChange(newBrightness)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(brightness)
                        .background(Color.White)
                        .align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
fun PlayerTopBar(title: String, subtitle: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 28.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = {}, modifier = Modifier.size(44.dp)) {
            Icon(CupIcons.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(24.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                val cleanSubtitle = subtitle.replace("الموسم 0", "الموسم 1")
                Text(
                    text = cleanSubtitle,
                    color = Color.White.copy(0.75f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
            Icon(CupIcons.ArrowForward, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
fun PlayerCenterControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onTogglePlay: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CenterControlButton(
            icon = CupIcons.Replay10,
            contentDescription = "-10s",
            onClick = onSeekBack,
            iconSize = 42.dp,
            buttonSize = 72.dp
        )
        Spacer(Modifier.width(56.dp))

        if (isBuffering) {
            Box(
                modifier = Modifier.size(80.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = PlayerAccentBlue,
                    strokeWidth = 4.dp
                )
            }
        } else {
            CenterControlButton(
                icon = if (isPlaying) CupIcons.Pause else CupIcons.PlayArrow,
                contentDescription = "Play/Pause",
                onClick = onTogglePlay,
                iconSize = 64.dp,
                buttonSize = 80.dp
            )
        }

        Spacer(Modifier.width(56.dp))
        CenterControlButton(
            icon = CupIcons.Forward10,
            contentDescription = "+10s",
            onClick = onSeekForward,
            iconSize = 42.dp,
            buttonSize = 72.dp
        )
    }
}

@Composable
private fun CenterControlButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    iconSize: Dp,
    buttonSize: Dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val animatedAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.3f else 0f,
        animationSpec = if (isPressed) snap() else tween(durationMillis = 400),
        label = "FlashAlpha"
    )

    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = animatedAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun PlayerBottomBar(
    currentPosition: Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    onLock: () -> Unit,
    onQuality: () -> Unit,
    onAudio: () -> Unit,
    onSubtitles: () -> Unit,
    onEpisodes: () -> Unit,
    onNextEpisode: () -> Unit,
    onAspectRatio: () -> Unit,
    hasEpisodes: Boolean,
    hasNextEpisode: Boolean,
    nextEpisodeName: String,
    aspectRatioIcon: ImageVector,
    hasCaptions: Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatTime(currentPosition),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(16.dp))

            val safeDuration = if (duration > 0) duration.toFloat() else (if (currentPosition > 0) (currentPosition * 2).toFloat() else 1f)

            CustomSeekBar(
                value = currentPosition.toFloat(),
                valueRange = 0f..safeDuration,
                onSeek = onSeek,
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(16.dp))
            Text(
                text = formatTime(duration),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(18.dp))

        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PlayerRowButton(CupIcons.Lock, stringResource(R.string.player_lock), onLock)
                PlayerRowButton(CupIcons.Settings, stringResource(R.string.player_quality), onQuality)
                PlayerRowButton(CupIcons.VolumeUp, stringResource(R.string.player_audio), onAudio)
                if (hasCaptions) {
                    PlayerRowButton(CupIcons.Subtitles, stringResource(R.string.player_subtitles), onSubtitles)
                }
                if (hasEpisodes) {
                    PlayerRowButton(CupIcons.Tv, stringResource(R.string.player_episodes), onEpisodes)
                }
                if (hasNextEpisode) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onNextEpisode() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(CupIcons.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.player_next_up, nextEpisodeName),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            IconButton(
                onClick = onAspectRatio,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(40.dp)
            ) {
                Icon(
                    imageVector = aspectRatioIcon,
                    contentDescription = "View/Fill",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun CustomSeekBar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }

    val progress = if (isDragging) {
        dragProgress
    } else {
        (value / valueRange.endInclusive).coerceIn(0f, 1f)
    }

    BoxWithConstraints(
        modifier = modifier
            .height(32.dp)
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeek((dragProgress * valueRange.endInclusive).toLong())
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val tapProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    onSeek((tapProgress * valueRange.endInclusive).toLong())
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(PlayerTrackDark)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(PlayerAccentBlue)
        )
        Box(
            modifier = Modifier
                .offset(x = ((maxWidth - 16.dp) * progress))
                .size(16.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(PlayerAccentBlue)
        )
    }
}

@Composable
fun PlayerRowButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun DialogHandleBar() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.width(40.dp).height(4.dp).background(Color.Gray.copy(0.5f), CircleShape))
    }
}

@Composable
fun ServerSelectionDialog(
    servers: List<com.cinematixapp.app.data.Server>,
    currentUrl: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = SettingsDialogBg) {
            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                Column(modifier = Modifier.padding(bottom = 20.dp).fillMaxWidth()) {
                    DialogHandleBar()
                    Text(
                        text = stringResource(R.string.player_choose_quality),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(servers) { server ->
                            val isSelected = server.url == currentUrl
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        onSelect(server.url)
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = server.name.ifEmpty { stringResource(R.string.player_auto) },
                                    color = if (isSelected) PlayerAccentBlue else Color.White,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = CupIcons.Check,
                                        contentDescription = null,
                                        tint = PlayerAccentBlue,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * قائمة اختيار داخل المشغل: الجودة أو الترجمة. تعرض ما يوفره الفيديو نفسه فقط،
 * والمختار مُعلَّم، والإغلاق بلا اختيار لا يغيّر شيئاً.
 */
@Composable
fun PlayerChoiceDialog(
    title: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = SettingsDialogBg) {
            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                Column(modifier = Modifier.padding(bottom = 20.dp).fillMaxWidth()) {
                    DialogHandleBar()
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        itemsIndexed(options) { index, option ->
                            val (label, isSelected) = option
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelect(index) }
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) PlayerAccentBlue else Color.White,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = CupIcons.Check,
                                        contentDescription = null,
                                        tint = PlayerAccentBlue,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StaticTrackSelectionDialog(title: String, selectedOption: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = SettingsDialogBg) {
            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                Column(modifier = Modifier.padding(bottom = 20.dp).fillMaxWidth()) {
                    DialogHandleBar()
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(0.05f))
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedOption,
                            color = PlayerAccentBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = CupIcons.Check,
                            contentDescription = null,
                            tint = PlayerAccentBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun TrackSelectionDialog(
    player: ExoPlayer,
    trackType: @C.TrackType Int,
    title: String,
    onDismiss: () -> Unit,
    onQualitySelected: (Int) -> Unit = {}
) {
    val tracks = player.currentTracks
    val groups = tracks.groups.filter { it.type == trackType }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = SettingsDialogBg) {
            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                Column(modifier = Modifier.padding(bottom = 20.dp).fillMaxWidth()) {
                    DialogHandleBar()
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                    LazyColumn {
                        items(groups) { group ->
                            for (i in 0 until group.length) {
                                val trackName = getTrackName(
                                    format = group.getTrackFormat(i),
                                    trackType = trackType,
                                    originalAudio = stringResource(R.string.player_original_audio),
                                    arabicSubtitle = stringResource(R.string.player_arabic_subtitle),
                                    switchTrack = stringResource(R.string.player_switch_track)
                                )
                                val isSelected = group.isTrackSelected(i)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val format = group.getTrackFormat(i)
                                            if (format.height > 0) {
                                                onQualitySelected(format.height)
                                            }
                                            player.trackSelectionParameters = player.trackSelectionParameters
                                                .buildUpon()
                                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                                                .build()
                                            onDismiss()
                                        }
                                        .padding(vertical = 12.dp, horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = trackName,
                                        color = if (isSelected) PlayerAccentBlue else Color.White,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = CupIcons.Check,
                                            contentDescription = null,
                                            tint = PlayerAccentBlue,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (groups.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.player_not_available),
                                    color = Color.White.copy(0.6f),
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeasonsAndEpisodesOverlay(
    episodes: List<Episode>,
    currentId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val seasons = remember(episodes) {
        episodes.map { it.safeSeasonNumber }.distinct().sorted()
    }
    val currentEp = remember(episodes, currentId) {
        episodes.find { it.safeId == currentId }
    }
    var selectedSeason by remember(episodes) {
        mutableIntStateOf(currentEp?.safeSeasonNumber ?: seasons.firstOrNull() ?: 1)
    }

    val seasonEpisodes = remember(episodes, selectedSeason) {
        episodes.filter { it.safeSeasonNumber == selectedSeason }
    }

    val episodesListState = rememberLazyListState()
    val currentEpIndex = remember(seasonEpisodes, currentId) {
        seasonEpisodes.indexOfFirst { it.safeId == currentId }
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val scrollOffsetPx = remember(density) {
        with(density) { ((220.dp * 0.25f) + 16.dp).roundToPx() }
    }

    LaunchedEffect(currentEpIndex, selectedSeason) {
        if (currentEpIndex != -1) {
            val offset = if (currentEpIndex > 0) -scrollOffsetPx else 0
            episodesListState.scrollToItem(currentEpIndex, offset)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp)
                    .padding(top = 24.dp, bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.player_season),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(0.1f))
                    ) {
                        Icon(
                            imageVector = CupIcons.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(seasons) { seasonNum ->
                        val isSelected = seasonNum == selectedSeason
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color.White else Color(0xFF1E1E1E))
                                .clickable { selectedSeason = seasonNum }
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.player_season_number, num(seasonNum)),
                                color = if (isSelected) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.player_episodes),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                LazyRow(
                    state = episodesListState,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(seasonEpisodes) { ep ->
                        val isCurrent = ep.safeId == currentId
                        Column(
                            modifier = Modifier
                                .width(220.dp)
                                .clickable {
                                    if (isCurrent) onDismiss() else onSelect(ep.safeId)
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                AsyncImage(
                                    model = ep.thumbnail,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    placeholder = ColorPainter(Color.White.copy(0.1f)),
                                    error = ColorPainter(Color.White.copy(0.1f))
                                )

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .fillMaxHeight(0.5f)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                            )
                                        )
                                )

                                if (ep.displayDuration.isNotEmpty() && ep.displayDuration != "00:00") {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(CupIcons.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = ep.displayDuration,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(2.dp, PlayerAccentBlue, RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(0.05f))
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            val actualSeason = if (ep.safeSeasonNumber > 0) ep.safeSeasonNumber else 1
                            val epLabel = ep.title.ifEmpty { stringResource(R.string.player_episode_number, num(ep.safeEpisodeNumber)) }
                            Text(
                                text = stringResource(R.string.player_episode_and_season, epLabel, num(actualSeason)),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

// الأسماء الاحتياطية تُمرَّر من الشاشة: الدالة عادية ولا تقرأ الموارد
private fun getTrackName(
    format: Format,
    trackType: Int,
    originalAudio: String,
    arabicSubtitle: String,
    switchTrack: String
): String {
    return when (trackType) {
        C.TRACK_TYPE_VIDEO -> "${format.height}p"
        C.TRACK_TYPE_AUDIO -> format.language ?: originalAudio
        C.TRACK_TYPE_TEXT -> format.label ?: format.language ?: arabicSubtitle
        else -> switchTrack
    }
}

/**
 * نص الفشل كما هو مع سلسلة الأسباب القصيرة، لأن السطر المفيد غالباً هو الداخلي.
 * لا يُترجم ولا يُختصر: نسخة الإصدار مصغّرة، فأسماء الأصناف قد تكون مبهمة
 * والرسالة هي ما يسمّي السبب.
 */
private fun describeFailure(error: Throwable?): String {
    if (error == null) return "unknown error"
    val lines = mutableListOf<String>()
    var current: Throwable? = error
    var depth = 0
    while (current != null && depth < 4) {
        val name = current.javaClass.name
        val message = current.message?.trim().orEmpty()
        lines.add(if (message.isEmpty()) name else "$name: $message")
        current = current.cause
        depth++
    }
    return lines.joinToString("\n")
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = timeMs / 1000
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

@OptIn(UnstableApi::class)
private fun getSelectedQualityHeight(player: Player): Int? {
    val overrides = player.trackSelectionParameters.overrides
    for (override in overrides.values) {
        if (override.type == C.TRACK_TYPE_VIDEO) {
            return try {
                override.mediaTrackGroup.getFormat(override.trackIndices.first()).height
            } catch (_: Exception) {
                null
            }
        }
    }
    return null
}