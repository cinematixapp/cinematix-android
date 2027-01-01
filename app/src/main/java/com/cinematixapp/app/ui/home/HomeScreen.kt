package com.cinematixapp.app.ui.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.lazy.items
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cinematixapp.app.data.Diagnostics
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.data.YouTubeStreams
import com.cinematixapp.app.ui.theme.*
import androidx.compose.ui.tooling.preview.Preview
import com.cinematixapp.app.ui.components.*
import com.cinematixapp.app.ui.components.SharedHeroCarousel
import com.cinematixapp.app.ui.details.components.MoreInfoBottomSheet
import com.cinematixapp.app.*
import com.cinematixapp.app.ui.home.components.ContinueWatchingCarousel
import com.cinematixapp.app.utils.FormatUtils
import com.cinematixapp.app.R

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(),
    onPlayClick: (String, String) -> Unit = { _, _ -> },
    onDetailsClick: (String, String) -> Unit = { _, _ -> },
    onItemClick: (String, String) -> Unit = { _, _ -> },
    onViewAllClick: (String, String?, String?, Boolean, Boolean, Boolean, List<com.cinematixapp.app.data.Content>, String?, String?, List<String>) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onNavigate: (String) -> Unit,
    onMenuClick: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // داخل لامبدات: النصوص تُقرأ هنا
    val exitHint = stringResource(R.string.home_exit_hint)
    val cannotOpenLink = stringResource(R.string.account_cannot_open_link)

    var backPressedTime by remember { mutableLongStateOf(0L) }

    BackHandler(enabled = true) {
        val currentTime = SystemClock.elapsedRealtime()
        if (currentTime - backPressedTime < 2000L) {
            (context as? Activity)?.finish()
        } else {
            backPressedTime = currentTime
            Toast.makeText(context, exitHint, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.setPreferencesManager(com.cinematixapp.app.PreferencesManager.getInstance(context))
    }

    // Page prioritization should be tied to the screen being visible
    DisposableEffect(Unit) {
        viewModel.prioritizePage("home")
        // مغادرة التاب تُوقف مهامها: الـViewModel مربوط بالنشاط، فبلا هذا
        // تبقى مستمعاتها تعمل وتستهلك قراءات من أجل لا أحد
        onDispose { viewModel.stopPage() }
    }

    val heroState by viewModel.heroState.collectAsStateWithLifecycle()
    val isReady by viewModel.isReady.collectAsStateWithLifecycle()
    val top10Items by viewModel.top10State.collectAsStateWithLifecycle()
    val dynamicSections by viewModel.dynamicSections.collectAsStateWithLifecycle()
    val isDynamicLoading by viewModel.isDynamicLoading.collectAsStateWithLifecycle()
    val isPageRefreshing by viewModel.isPageRefreshing.collectAsStateWithLifecycle()
    val catalogFailed by viewModel.catalogFailed.collectAsStateWithLifecycle()
    val catalogEmpty by viewModel.catalogEmpty.collectAsStateWithLifecycle()
    val pageKey by viewModel.pageKey.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()

    // فشلٌ نهائي بلا شيء يُعرض: تفتح اللوحة نفسها مع بطاقة الفشل، مرة واحدة
    // لكل انتقال. الكتالوج الفارغ ليس فشلاً، فلا يفتحها.
    val failedWithNothingToShow = catalogFailed && dynamicSections.isEmpty()
    LaunchedEffect(failedWithNothingToShow) {
        if (failedWithNothingToShow) Diagnostics.requestOpen()
    }

    // Refresh watch history when screen is resumed
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            // العودة من الخلفية تعيد تشغيل المستمعين إن كانوا قد أُوقفوا،
            // وإلا بقيت الشاشة على آخر حالة بلا طلب جديد. prioritizePage
            // محروسة: لا تفعل شيئاً إن كانت المستمعات تعمل
            viewModel.prioritizePage("home")
            viewModel.loadWatchHistory()
        }
    }

    var showMoreInfoSheet by remember { mutableStateOf(false) }
    var selectedContentForSheet by remember { mutableStateOf<com.cinematixapp.app.data.Content?>(null) }
    var selectedSeasonForSheet by remember { mutableStateOf<com.cinematixapp.app.data.Season?>(null) }

    // Stable callbacks to prevent unnecessary recompositions
    val onMoreInfoClick: (com.cinematixapp.app.data.Content) -> Unit = remember {
        { content ->
            selectedContentForSheet = content
            selectedSeasonForSheet = null
            showMoreInfoSheet = true
        }
    }

    val onToggleMyList: (com.cinematixapp.app.data.Content) -> Unit = remember(viewModel) {
        { viewModel.toggleMyList(it) }
    }

    val isInMyList: (String) -> Boolean = remember(viewModel) {
        { viewModel.isInMyList(it) }
    }

    val hasProgress: (com.cinematixapp.app.data.Content) -> Boolean = remember(viewModel) {
        { viewModel.hasProgress(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(CinematixBackground)
    ) {
        // الموضع محفوظ في الـViewModel المشترك: entry الرئيسية جديد في كل
        // ضغطة، فـrememberSaveable وحده يرجّع القائمة إلى أولها
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = viewModel.homeScrollIndex,
            initialFirstVisibleItemScrollOffset = viewModel.homeScrollOffset
        )
        // مؤشر التنزيل مربوط بانتهاء العمل نفسه: يُطفأ حين يعود الطلب، نجح أو
        // فشل، مع أرضية قصيرة (٤٠٠ms) كي لا يُومض تنزيل سريع
        var isRefreshing by remember { mutableStateOf(false) }
        val refreshScope = rememberCoroutineScope()

        LaunchedEffect(listState) {
            snapshotFlow {
                listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            }.collect { (index, offset) ->
                viewModel.rememberHomeScroll(index, offset)
            }
        }

        // فشل بلا نسخة على الجهاز: لا شيء يُنتظر، فلا هيكل عظمي بلا نهاية
        val nothingToShow = (catalogFailed || catalogEmpty) && dynamicSections.isEmpty()

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            CinematixPullToRefresh(
                isRefreshing = isRefreshing,
                onRefresh = {
                    if (!isRefreshing) {
                        isRefreshing = true
                        refreshScope.launch {
                            val startedAt = System.currentTimeMillis()
                            // سقف: مؤشر لا ينطفئ أسوأ من تحديث لم يبدأ. الطلب
                            // يُترك يعمل، والمؤشر يُطفأ بعد ثماني ثوانٍ حتماً
                            // العمل نفسه على IO: على الخيط الرئيسي كان تحليل
                            // الكتالوج يقطع الإطارات، فيبدو المؤشر واقفاً
                            val finished = runCatching {
                                kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        viewModel.refreshContentAndWait()
                                    }
                                    true
                                }
                            }.getOrNull() == true
                            val elapsed = System.currentTimeMillis() - startedAt
                            if (elapsed < 400L) delay(400L - elapsed)
                            isRefreshing = false
                            // نتيجة مرئية: سحب بلا جواب يبدو عطلاً، وهو ما رآه
                            Toast.makeText(
                                context,
                                context.getString(
                                    if (finished) R.string.home_refresh_done else R.string.home_refresh_failed
                                ),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                atTop = {
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                },
                modifier = Modifier.fillMaxSize()
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 140.dp)
            ) {
                // 1. Hero Section
                item(key = "hero_section") {
                    if (nothingToShow) {
                        // الهيكل العظمي حالةُ طلبٍ جارٍ فقط: فشلٌ بلا نسخة، أو
                        // كتالوج وصل فارغاً، كلاهما يقول ذلك ويعطي مخرجاً
                        CatalogLoadFailedState(
                            onRetry = { viewModel.retryCatalog() },
                            title = if (catalogEmpty) stringResource(R.string.home_empty_title)
                            else stringResource(R.string.home_load_failed_title),
                            subtitle = if (catalogEmpty) {
                                stringResource(R.string.home_empty_body)
                            } else {
                                stringResource(R.string.home_load_failed_body)
                            }
                        )
                    } else {
                        SharedHeroCarousel(
                            // السحب يعيد الصفحة إلى شكل بدايتها الباردة: هيكل
                            // عظمي كامل بدل الصفحة القديمة، ثم تُرسم الجديدة مرة
                            heroState = if (isPageRefreshing) UiState.Loading else heroState,
                            onDetailsClick = onDetailsClick,
                            onMoreInfoClick = onMoreInfoClick,
                            onToggleMyList = onToggleMyList,
                            isInMyList = isInMyList,
                            hasProgress = hasProgress,
                            onPlayTrailer = { url -> onPlayClick(url, "trailer") }
                        )
                    }
                }

                // 2. Dynamic Sections (Includes merged original sections)
                standardDynamicSections(
                    // أثناء السحب لا صفوف قديمة تحت الهيكل: الصفحة كلها هيكل
                    dynamicSections = if (isPageRefreshing) emptyList() else dynamicSections,
                    // ولا مع مؤشر السحب: الترتيب مؤشر يدور، ثم يختفي، ثم
                    // هيكل، ثم محتوى. اجتماعهما كان يقرأ مؤشرين
                    isDynamicLoading = (isPageRefreshing && !nothingToShow) ||
                        (isDynamicLoading && !nothingToShow && !isRefreshing),
                    onItemClick = onItemClick,
                    onViewAllClick = onViewAllClick,
                    onSectionInjected = { section, _ ->
                        // Special Injections for Home
                        if (pageKey == "home") {
                            // After "Latest Additions" (or first section)
                            if (section.id == "latest_additions" || (dynamicSections.indexOf(section) == 0 && !dynamicSections.any { it.id == "latest_additions" })) {
                                if (top10Items.isNotEmpty()) {
                                    Top10CarouselSection(items = top10Items, onItemClick = onItemClick, pageKey = "home")
                                }
                                if (watchHistory.isNotEmpty()) {
                                    ContinueWatchingCarousel(
                                        items = watchHistory,
                                        onItemClick = onPlayClick,
                                        onMoreInfoClick = { progress ->
                                            // تحسين: اختيار المعرف الأكثر دقة (المسلسل أولاً ثم المحتوى)
                                            val targetId = progress.seriesId ?: progress.contentId
                                            
                                            viewModel.fetchContentById(targetId) { content ->
                                                if (content != null) {
                                                    selectedContentForSheet = content
                                                    
                                                    // محاولة مطابقة الموسم الحالي لتسهيل تجربة المستخدم داخل النافذة
                                                    val seasonNumber = if (progress.seasonNumber > 0) progress.seasonNumber else FormatUtils.extractSeasonNumber(progress.episodeInfo)
                                                    selectedSeasonForSheet = content.seasons.find { 
                                                        it.safeSeasonNumber == seasonNumber || it.seasonNumber == seasonNumber 
                                                    } ?: content.seasons.firstOrNull()
                                                    
                                                    showMoreInfoSheet = true
                                                } else {
                                                    android.util.Log.e("HomeScreen", "Unable to load content details for ID: $targetId")
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                )

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
            }

            // Floating Header - يتم عرضه دائماً للوصول للبحث والقائمة
            CinematixHeader(
                onMenuClick = onMenuClick,
                onSearchClick = { onNavigate("search") },
                scrollState = listState,
                onTitleLongPress = { Diagnostics.requestOpen() }
            )

            // إعلانات الانطلاق (تم نقل المنطق لملف مستقل لسهولة التعديل)
            StartupAdsManager(
                viewModel = viewModel,
                onDetailsClick = onDetailsClick
            )
        }
    }

    val sheetContent = selectedContentForSheet
    if (showMoreInfoSheet && sheetContent != null) {
        MoreInfoBottomSheet(
            content = sheetContent,
            selectedSeason = selectedSeasonForSheet,
            isInMyList = viewModel.isInMyList(sheetContent.safeId),
            onDismiss = { showMoreInfoSheet = false },
            onDetailsClick = {
                showMoreInfoSheet = false
                onDetailsClick(sheetContent.safeId, sheetContent.type)
            },
            onTrailerClick = { trailerUrl ->
                showMoreInfoSheet = false
                val directVideoExtensions = listOf(".mp4", ".m3u8", ".mkv")
                val isDirectVideo = directVideoExtensions.any { trailerUrl.lowercase().contains(it) }
                // يوتيوب أيضاً يُشغَّل داخلياً: الاستخراج يجري في شاشة المشغل
                val playsInternally = isDirectVideo || YouTubeStreams.isYouTube(trailerUrl)

                if (playsInternally) {
                    onPlayClick(trailerUrl, "trailer")
                } else {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl))
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // Fallback if no browser or youtube app
                        android.widget.Toast.makeText(context, cannotOpenLink, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onMyListClick = {
                viewModel.toggleMyList(sheetContent)
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    CinematixTheme(darkTheme = true) {
        HomeScreen(
            onNavigate = {}
        )
    }
}