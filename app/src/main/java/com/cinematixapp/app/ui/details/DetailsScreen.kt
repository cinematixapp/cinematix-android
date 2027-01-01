package com.cinematixapp.app.ui.details

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*

// rememberSaveable lives in runtime.saveable, not in runtime.*: the wildcard above

// does not cover it, and the sheet survived only because it imports it explicitly.

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cinematixapp.app.ads.AdController
import com.cinematixapp.app.data.*
import com.cinematixapp.app.ui.details.components.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import com.cinematixapp.app.ui.player.*
import com.cinematixapp.app.ui.home.HomeViewModel
import com.cinematixapp.app.ui.home.PlaybackSessionData
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixBackground
import kotlinx.coroutines.launch
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    contentId: String,
    viewModel: DetailsViewModel,
    contentType: String? = null,
    onBackClick: () -> Unit,
    onContentClick: (String, String) -> Unit,
    onPlayClick: (String, String, String?, Boolean, Episode?) -> Unit,
    onContinueWatchingClick: (String, String, String?) -> Unit,
    onNavigateToAccount: () -> Unit,
    /**
     * تفاصيل مفتوحة من الوضع الآمن للأطفال: تبقى داخل الوضع الآمن. لا حساب
     * ولا تعليقات ولا دعوة لتسجيل الدخول، فباب الخروج من الحماية لا يُفتح من هنا.
     */
    kidsMode: Boolean = false,
    /** راية الجلسة: طفل يفتح عملاً بالمعرّف لا يمرّ من مسار يحمل kidsMode */
    sessionKids: Boolean = false,
    /**
     * إشعار يشير إلى حلقة: تفتح الصفحة على موسمها. الرقم لا يوجد أو حُذف
     * الموسم؟ تبقى الصفحة على موسمها الافتراضي، فلا صفحة فارغة.
     */
    initialSeasonNumber: Int? = null,
    /** رقم الحلقة من الإشعار: تُبرز وتُمرَّر إليها الصفحة داخل موسمها */
    initialEpisodeNumber: Int? = null
) {
    val context = LocalContext.current

    // داخل لامبدات: النصوص تُقرأ هنا
    val cannotOpenLink = stringResource(R.string.account_cannot_open_link)
    val commentFailedFmt = stringResource(R.string.details_comment_failed)
    val reportSentMsg = stringResource(R.string.details_report_sent)
    val reportFailedFmt = stringResource(R.string.details_report_failed)
    val trailerSuffix = stringResource(R.string.details_trailer_suffix)
    val noStorageMsg = stringResource(R.string.details_no_storage)
    val downloadStartedMsg = stringResource(R.string.details_download_started)
    val downloadFailedMsg = stringResource(R.string.details_download_start_failed)
    val serverUnavailableMsg = stringResource(R.string.details_server_unavailable)
    val homeViewModel: HomeViewModel = viewModel(
        viewModelStoreOwner = context as ComponentActivity
    )

    val isAddedToMyList by viewModel.isAddedToMyList.collectAsStateWithLifecycle()
    val hasProgress by viewModel.hasProgress.collectAsStateWithLifecycle()
    val latestProgress by viewModel.latestProgress.collectAsStateWithLifecycle()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // مرة واحدة لكل عمل، لا مع كل إرسال من الـuiState: كان مربوطاً به فيُعاد
    // الاختيار بعد أن يختار المستخدم موسماً آخر، فيُردّ إلى موسم الإشعار
    var seasonRevealApplied by remember(contentId) { mutableStateOf(false) }
    LaunchedEffect(initialSeasonNumber, contentId, uiState) {
        val number = initialSeasonNumber
        if (!seasonRevealApplied && number != null && uiState is DetailsUiState.Success) {
            viewModel.selectSeasonByNumber(number)
            seasonRevealApplied = true
        }
    }
    val selectedSeason by viewModel.selectedSeason.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val episodeSortOrder by viewModel.episodeSortOrder.collectAsStateWithLifecycle()
    val isGridView by viewModel.isGridView.collectAsStateWithLifecycle()

    // --- NEW: استقبال قائمة الحلقات المشاهدة ---
    val watchedEpisodeIds by viewModel.watchedEpisodeIds.collectAsStateWithLifecycle()

    val isDynamicColorsEnabled by viewModel.isDynamicColorsEnabled.collectAsStateWithLifecycle()
    val comments by viewModel.comments.collectAsStateWithLifecycle()
    val isSubmittingComment by viewModel.isSubmittingComment.collectAsStateWithLifecycle()
    val autoOpenComments by viewModel.autoOpenComments.collectAsStateWithLifecycle()
    val kidsModeActive = kidsMode || sessionKids
    val commentsAllowed by viewModel.commentsAllowed.collectAsStateWithLifecycle()
    val commentsSettingLoaded by viewModel.commentsSettingLoaded.collectAsStateWithLifecycle()
    val initialParentCommentId by viewModel.initialParentCommentId.collectAsStateWithLifecycle()

    var showEpisodeSheet by remember { mutableStateOf(false) }
    var selectedEpisodeForSheet by remember { mutableStateOf<Episode?>(null) }
    var showServerSheet by remember { mutableStateOf(false) }
    // معرّف ما طُلب تشغيله، يُلتقط عند الضغط لا عند اختيار الجودة.
    // كان الاختيار يقرأ selectedEpisodeForSheet الحيّ، فأي تغيّر بين
    // الفتح والاختيار يبدّل الحلقة التي تُشغَّل - أو يمرّر معرّف العمل
    var pendingPlayId by remember { mutableStateOf<String?>(null) }
    var serversToDisplay by remember { mutableStateOf<List<Server>>(emptyList()) }
    var contentTitleForSheet by remember { mutableStateOf("") }
    var tdmActionForSheet by remember { mutableStateOf(TdmAction.WATCH) }

    var showMoreInfoSheet by remember { mutableStateOf(false) }
    var showSeasonSelection by remember { mutableStateOf(false) }
    var showTdmDialog by remember { mutableStateOf(false) }

    // الورقة تعود بعد دوران الشاشة: كانت remember فتختفي الورقة والمسودة معاً
    var showCommentsSheet by rememberSaveable { mutableStateOf(false) }

    var showReportDialog by remember { mutableStateOf(false) }
    var reportType by remember { mutableStateOf(ReportType.MOVIE) }

    val dynamicPrimary = if (isDynamicColorsEnabled) (uiState as? DetailsUiState.Success)?.primaryColor ?: CinematixBackground else CinematixBackground
    val dynamicSecondary = if (isDynamicColorsEnabled) (uiState as? DetailsUiState.Success)?.secondaryColor ?: CinematixBackground else CinematixBackground
    val dynamicDark = if (isDynamicColorsEnabled) (uiState as? DetailsUiState.Success)?.darkColor ?: CinematixBackground else CinematixBackground

    // Flicker/Dimming Fix: Skip the first animation to ensure colors appear instantly with the content
    var hasAppliedInitialPalette by remember(contentId) { mutableStateOf(false) }
    val isPaletteReady = (uiState as? DetailsUiState.Success)?.isPaletteReady ?: false
    val animationDuration = if (hasAppliedInitialPalette) 400 else 0

    LaunchedEffect(isPaletteReady, contentId) {
        if (isPaletteReady) {
            hasAppliedInitialPalette = true
        }
    }

    val animatedPrimary by animateColorAsState(
        targetValue = dynamicPrimary,
        animationSpec = tween(durationMillis = animationDuration),
        label = "PrimaryTransition"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = dynamicSecondary,
        animationSpec = tween(durationMillis = animationDuration),
        label = "SecondaryTransition"
    )
    val animatedDark by animateColorAsState(
        targetValue = dynamicDark,
        animationSpec = tween(durationMillis = animationDuration),
        label = "DarkTransition"
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // على أندرويد 7-9 يحتاج نسخ الملف إلى مجلد الأفلام العام صلاحية التخزين.
    var pendingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }
    val storagePermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                noStorageMsg,
                Toast.LENGTH_LONG
            ).show()
        }
        pendingDownload?.invoke()
        pendingDownload = null
    }

    // الملصق يُحمَّل بمجرد أن تعرف الشاشة الرابط، لا عند لمس الزر: التحميل
    // عند اللمس كان يصل بعد فتح المشغّل، فيظهر إطار بلا صورة
    (uiState as? DetailsUiState.Success)?.content?.let { c ->
        val link = c.trailerUrl?.takeIf { it.isNotEmpty() } ?: c.adLink?.takeIf { it.isNotEmpty() }
        if (!link.isNullOrEmpty()) {
            LaunchedEffect(link, c.poster) {
                com.cinematixapp.app.ui.player.TrailerPlayerActivity.prefetch(context, link, c.poster)
            }
        }
    }

    val startDownload: (String, String, String, String, String, Map<String, String>?, String?, Int, Int) -> Unit =
        { downloadContentId, downloadTitle, downloadPoster, downloadType, downloadUrl, downloadHeaders,
          downloadSeriesTitle, downloadSeason, downloadEpisode ->
            val run = {
                val ok = DownloadsRepository.enqueue(
                    contentId = downloadContentId,
                    title = downloadTitle,
                    poster = downloadPoster,
                    contentType = downloadType,
                    url = downloadUrl,
                    headers = downloadHeaders,
                    seriesTitle = downloadSeriesTitle,
                    seasonNumber = downloadSeason,
                    episodeNumber = downloadEpisode,
                    // معرّف العمل مع الحلقة: بلا هذا لا تظهر في «متابعة المشاهدة»
                    seriesId = (uiState as? DetailsUiState.Success)?.content?.safeId
                )
                Toast.makeText(
                    context,
                    if (ok) {
                        downloadStartedMsg
                    } else {
                        DownloadsRepository.lastEnqueueErrorRes?.let { context.getString(it) } ?: downloadFailedMsg
                    },
                    Toast.LENGTH_SHORT
                ).show()
            }
            val needsPermission = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q &&
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            if (needsPermission) {
                pendingDownload = run
                storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            } else {
                run()
            }
        }

    val handlePlaybackAction = { url: String, title: String, action: TdmAction, isTrailer: Boolean, idOverride: String? ->
        if (url.isNotEmpty()) {
            val directVideoExtensions = listOf(".mp4", ".m3u8", ".mkv")
            val isDirectVideo = directVideoExtensions.any { url.lowercase().contains(it) }
            // رابط يوتيوب يُشغَّل في مشغل التطبيق نفسه (يُستخرج إلى بث مباشر)،
            // ولا يُسلَّم لتطبيق يوتيوب ولا للمتصفح
            val playsInternally = isDirectVideo || YouTubeStreams.isYouTube(url)

            val contentTypeFromState = if (isTrailer) "trailer" else if (idOverride != null) "episode" else {
                val currentContent = (uiState as? DetailsUiState.Success)?.content
                if (currentContent?.isEpisodic == true) "episode" else "movie"
            }

            AdController.executeWithInterstitial(
                activity = context as android.app.Activity,
                onAction = {
                    if (isTrailer) {
                        if (playsInternally) {
                            (uiState as? DetailsUiState.Success)?.content?.let { content ->
                                homeViewModel.setPlaybackData(
                                    PlaybackSessionData(
                                        content = content,
                                        trailerUrl = url
                                    )
                                )
                            }
                            onPlayClick(idOverride ?: contentId, "trailer", url, false, null)
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, url.toUri())
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, cannotOpenLink, Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        if (action == TdmAction.WATCH) {
                            if (shouldLaunchExternally(url)) {
                                // تسجيل المشاهدة فوراً في السجل الخارجي الصامت لضمان ظهور علامة الصح
                                viewModel.markAsExternallyWatched(idOverride ?: contentId)

                                if (isAppInstalled(context, "com.tdm.manager")) {
                                    launchTdm(context, url, title, action)
                                } else {
                                    contentTitleForSheet = title
                                    tdmActionForSheet = action
                                    showTdmDialog = true
                                }
                            } else {
                                val successState = uiState as? DetailsUiState.Success
                                successState?.let { state ->
                                    scope.launch(Dispatchers.IO) {
                                        homeViewModel.setPlaybackData(
                                            PlaybackSessionData(
                                                content = state.content,
                                                episodes = state.episodes,
                                                selectedServers = serversToDisplay.ifEmpty {
                                                    if (idOverride != null) {
                                                        state.episodes.find { it.safeId == idOverride }?.servers
                                                            ?: emptyList()
                                                    } else {
                                                        state.content.servers
                                                    }
                                                }
                                            )
                                        )
                                    }
                                }
                                onPlayClick(idOverride ?: contentId, contentTypeFromState, url, false, selectedEpisodeForSheet)
                            }
                        } else {
                            // التحميل أصبح داخل التطبيق عبر Media3
                            // صورة البطاقة تحكي ما يُنزَّل: الحلقة بصورتها المصغّرة،
                            // والفيلم بخلفيته. البوستر كان يُستخدم للجميع، فظهر
                            // بوستر المسلسل على حلقة، وبوستر الفيلم بدل خلفيته
                            val shownContent = (uiState as? DetailsUiState.Success)?.content
                            val shownEpisode = selectedEpisodeForSheet
                            val poster = when {
                                shownEpisode != null && shownEpisode.thumbnail.isNotBlank() ->
                                    shownEpisode.thumbnail
                                shownEpisode == null && shownContent != null &&
                                    shownContent.mobileBackdropUrl.isNotBlank() ->
                                    shownContent.mobileBackdropUrl
                                shownEpisode == null && shownContent != null &&
                                    shownContent.backdrop.isNotBlank() ->
                                    shownContent.backdrop
                                else -> shownContent?.poster ?: ""
                            }
                            val headers = serversToDisplay
                                .firstOrNull { it.downloadUrl == url || it.url == url }
                                ?.headers
                            // هوية الحلقة من العمل المعروض: اسم المسلسل ورقم
                            // الموسم ورقم الحلقة، فلا تبقى البطاقة «الحلقة 1» وحدها
                            // safeInt يقرأ الرقم نصاً كان أو عدداً: `as? Number`
                            // كان يعطي 0 لحلقة رقمها مخزّن كنص، فتُسقط البطاقة الاسم
                            val episodeNumber = shownEpisode?.safeEpisodeNumber ?: 0
                            val seasonNumber = shownEpisode?.safeSeasonNumber
                                ?: shownContent?.seasons
                                    ?.firstOrNull { season ->
                                        season.episodes.any { it.id == shownEpisode?.id }
                                    }
                                    ?.safeSeasonNumber
                                ?: 0
                            startDownload(
                                idOverride ?: contentId,
                                title,
                                poster,
                                contentTypeFromState,
                                url,
                                headers,
                                if (shownEpisode != null) shownContent?.title?.takeIf { it.isNotBlank() } else null,
                                seasonNumber,
                                episodeNumber
                            )
                        }
                    }
                }
            )
        }
    }

    val onServersReady: (List<Server>, String, TdmAction, Boolean, String?) -> Unit = { servers, title, action, isTrailer, idOverride ->
        val currentContent = (uiState as? DetailsUiState.Success)?.content
        val isConcert = currentContent?.isConcert ?: false

        val filteredServers = if (action == TdmAction.DOWNLOAD) {
            servers.filter { (it.isActive || isConcert) && it.downloadUrl.isNotEmpty() }
        } else {
            servers.filter { it.isActive || isConcert }
        }

        val orderedServers = if (action == TdmAction.DOWNLOAD) serversByQualityDesc(filteredServers) else filteredServers

        if (orderedServers.size == 1) {
            val url = if (action == TdmAction.DOWNLOAD) orderedServers[0].downloadUrl.ifEmpty { orderedServers[0].url } else orderedServers[0].url
            handlePlaybackAction(url, title, action, isTrailer, idOverride)
        } else if (orderedServers.size > 1) {
            serversToDisplay = orderedServers
            contentTitleForSheet = title
            tdmActionForSheet = action
            pendingPlayId = idOverride
            showServerSheet = true
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = serverUnavailableMsg,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    LaunchedEffect(autoOpenComments) {
        if (autoOpenComments && commentsAllowed) {
            showCommentsSheet = true
            viewModel.onCommentsOpened()
        }
    }


    // الاتجاه يتبع اللغة: عربي من اليمين وإنجليزي من اليسار. فرض اليمين كان
    // يجعل الإنجليزية تُرسم من اليمين، وهو ما لا يُقرأ
    CompositionLocalProvider(LocalLayoutDirection provides LocalLayoutDirection.current) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(animatedDark)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.35f to Color.Transparent,
                            0.50f to animatedPrimary.copy(alpha = 0.45f),
                            0.80f to animatedSecondary.copy(alpha = 0.3f),
                            1.0f to Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
        ) {
            AnimatedContent(
                targetState = uiState,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = animationDuration))
                        .togetherWith(fadeOut(animationSpec = tween(durationMillis = animationDuration)))
                },
                contentKey = { it::class.simpleName },
                label = "DetailsStateTransition"
            ) { state ->
                when {
                    state is DetailsUiState.Loading || (state is DetailsUiState.Success && !state.isPaletteReady && isDynamicColorsEnabled) -> {
                        DetailsScreenShimmerSkeleton(contentType = contentType)
                    }
                    state is DetailsUiState.Success -> {
                        val isSoon = state.content.categories.contains("قريباً")
                        val isSeasonUpcoming = selectedSeason?.isUpcoming == true || selectedSeason?.status == "coming_soon"
                        val effectiveIsSoon = isSoon || isSeasonUpcoming

                        if (!state.content.isEpisodic) {
                            MovieDetailsContent(
                                content = state.content,
                                selectedTab = selectedTab,
                                similarContent = state.similarContent,
                                uiState = state,
                                isSimilarFailed = state.similarFailed,
                                onRetrySimilar = { viewModel.retrySimilar() },
                                effectiveIsSoon = effectiveIsSoon,
                                onTabSelect = { viewModel.selectTab(it) },
                                onBackClick = {
                                    viewModel.onBackNavigation()
                                    onBackClick()
                                },
                                onContentClick = onContentClick,
                                onPlayClick = { urlOrId, type, _ ->
                                    if (type == "trailer") {
                                        handlePlaybackAction(urlOrId, trailerSuffix.format(state.content.title), TdmAction.WATCH, true, null)
                                    } else {
                                        // تسجيل المشاهدة يدوياً عند الضغط (في الخلفية)
                                        viewModel.onActionViewIncrement(state.content.safeId)
                                        onServersReady(state.content.servers, state.content.title, TdmAction.WATCH, false, null)
                                    }
                                },
                                onContinueWatchingClick = {
                                    // تسجيل المشاهدة يدوياً عند الضغط على متابعة (في الخلفية)
                                    viewModel.onActionViewIncrement(state.content.safeId)
                                    onServersReady(state.content.servers, state.content.title, TdmAction.WATCH, false, null)
                                },
                                onMoreInfoClick = { showMoreInfoSheet = true },
                                onMyListClick = { viewModel.toggleMyList(state.content) },
                                onCommentsClick = if (kidsModeActive || !commentsAllowed) null else { { showCommentsSheet = true } },
                                commentsResolved = commentsSettingLoaded || kidsModeActive,
                                isAddedToMyList = isAddedToMyList,
                                hasProgress = hasProgress,
                                onDownloadClick = { _ ->
                                    // تسجيل المشاهدة يدوياً عند الضغط على تحميل (في الخلفية)
                                    viewModel.onActionViewIncrement(state.content.safeId)
                                    onServersReady(state.content.servers, state.content.title, TdmAction.DOWNLOAD, false, null)
                                },
                                onReportClick = {
                                    reportType = ReportType.MOVIE
                                    showReportDialog = true
                                },
                                isDynamicColorsEnabled = isDynamicColorsEnabled
                            )
                        } else {
                            SeriesDetailsContent(
                                content = state.content,
                                selectedSeason = selectedSeason,
                                selectedTab = selectedTab,
                                similarContent = state.similarContent,
                                backgroundColor = Color.Transparent,
                                uiState = state,
                                isSimilarFailed = state.similarFailed,
                                onRetrySimilar = { viewModel.retrySimilar() },
                                effectiveIsSoon = effectiveIsSoon,
                                episodeSortOrder = episodeSortOrder,
                                isGridView = isGridView,
                                watchedEpisodeIds = watchedEpisodeIds, // --- NEW: تمرير قائمة الحلقات المشاهدة ---
                                onToggleSort = { viewModel.toggleEpisodeSort() },
                                onLayoutToggle = { viewModel.toggleLayout(it) },
                                onSeasonSelect = { viewModel.selectSeason(it) },
                                onTabSelect = { viewModel.selectTab(it) },
                                onBackClick = {
                                    viewModel.onBackNavigation()
                                    onBackClick()
                                },
                                onContentClick = onContentClick,
                                onPlayClick = { urlOrId, type, episode ->
                                    when (type) {
                                        "trailer" -> {
                                            handlePlaybackAction(urlOrId, trailerSuffix.format(state.content.title), TdmAction.WATCH, true, null)
                                        }
                                        "episode" -> {
                                            // تسجيل المشاهدة يدوياً عند الضغط على كارت الحلقة (في الخلفية)
                                            episode?.let { viewModel.onActionViewIncrement(it.safeId) }
                                            selectedEpisodeForSheet = episode
                                            showEpisodeSheet = true
                                        }
                                        else -> {
                                            onPlayClick(urlOrId, type, null, false, null)
                                        }
                                    }
                                },
                                onContinueWatchingClick = {
                                    latestProgress?.let { progress ->
                                        homeViewModel.setPlaybackData(
                                            PlaybackSessionData(
                                                content = state.content,
                                                episodes = state.episodes,
                                                selectedServers = emptyList()
                                            )
                                        )
                                        // تسجيل المشاهدة يدوياً عند متابعة المسلسل (في الخلفية)
                                        viewModel.onActionViewIncrement(progress.contentId)
                                        onContinueWatchingClick(progress.contentId, progress.type, progress.seriesId)
                                    }
                                },
                                onDownloadClick = { _ -> },
                                onSeasonClick = { showSeasonSelection = true },
                                onServersReady = { servers, title, action, episode ->
                                    onServersReady(servers, title, action, false, episode?.safeId)
                                },
                                onMoreInfoClick = { showMoreInfoSheet = true },
                                onMyListClick = { viewModel.toggleMyList(state.content) },
                                onCommentsClick = if (kidsModeActive || !commentsAllowed) null else { { showCommentsSheet = true } },
                                commentsResolved = commentsSettingLoaded || kidsModeActive,
                                onReportClick = { episode ->
                                    if (episode != null) {
                                        selectedEpisodeForSheet = episode
                                        reportType = ReportType.EPISODE
                                    } else {
                                        reportType = ReportType.MOVIE
                                    }
                                    showReportDialog = true
                                },
                                isAddedToMyList = isAddedToMyList,
                                latestProgress = latestProgress,
                                revealEpisodeNumber = initialEpisodeNumber,
                                revealSeasonNumber = initialSeasonNumber,
                                isDynamicColorsEnabled = isDynamicColorsEnabled
                            )
                        }
                    }
                    state is DetailsUiState.Error -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = state.message.ifBlank {
                                        state.messageRes?.let { res ->
                                            if (state.messageArg != null) stringResource(res, state.messageArg)
                                            else stringResource(res)
                                        } ?: ""
                                    },
                                    color = Color.White
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = { viewModel.loadDetails(contentId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CinematixCyan)
                                ) {
                                    Text(stringResource(R.string.common_retry), color = Color.White)
                                }
                            }
                        }
                    }
                    else -> {}
                }
            }

            // Shared Overlays (Dialogs & Sheets)
            (uiState as? DetailsUiState.Success)?.let { state ->
                val seasonForOverlay = selectedSeason
                if (showSeasonSelection && seasonForOverlay != null) {
                    FullSeasonSelectionOverlay(
                        seasons = state.content.seasons,
                        selectedSeason = seasonForOverlay,
                        onSeasonSelect = {
                            viewModel.selectSeason(it)
                            showSeasonSelection = false
                        },
                        onDismiss = { showSeasonSelection = false },
                        primaryColor = dynamicPrimary,
                        secondaryColor = dynamicSecondary,
                        darkColor = dynamicDark
                    )
                }

                val episodeForSheet = selectedEpisodeForSheet
                if (showEpisodeSheet && episodeForSheet != null) {
                    val hasDownloadServers = episodeForSheet.servers.any { it.isActive && it.downloadUrl.isNotEmpty() }
                    EpisodeBottomSheet(
                        episode = episodeForSheet,
                        seriesBackdrop = state.content.backdrop,
                        hasDownloadServers = hasDownloadServers,
                        // حلقة بلا سيرفر فعّال: الزر يقول ذلك بدل أن يفتح
                        // مشغّلاً لا يجد شيئاً فيقول «الحلقة غير موجودة»
                        hasPlayableSource = episodeForSheet.servers.any {
                            it.isActive && (it.url.isNotBlank() || it.downloadUrl.isNotBlank())
                        },
                        dynamicColorsEnabled = isDynamicColorsEnabled,
                        currentSeasonNumber = selectedSeason?.safeSeasonNumber ?: 0,
                        onDismiss = { showEpisodeSheet = false },
                        onPlay = {
                            showEpisodeSheet = false
                            onServersReady(
                                episodeForSheet.servers,
                                episodeForSheet.title,
                                TdmAction.WATCH,
                                false,
                                episodeForSheet.safeId
                            )
                        },
                        onDownload = {
                            showEpisodeSheet = false
                            onServersReady(
                                episodeForSheet.servers,
                                episodeForSheet.title,
                                TdmAction.DOWNLOAD,
                                false,
                                episodeForSheet.safeId
                            )
                        },
                        onReport = {
                            showEpisodeSheet = false
                            reportType = ReportType.EPISODE
                            showReportDialog = true
                        }
                    )
                }

                if (showServerSheet) {
                    QualitySelectionBottomSheet(
                        servers = serversToDisplay,
                        onDismiss = { showServerSheet = false },
                        onServerSelect = { server ->
                            showServerSheet = false
                            val url = if (tdmActionForSheet == TdmAction.DOWNLOAD) server.downloadUrl.ifEmpty { server.url } else server.url
                            // المعرّف الملتقط عند الضغط، لا الاختيار الحيّ:
                            // هو المصدر الوحيد لحقيقة «أي حلقة طُلبت»
                            handlePlaybackAction(
                                url,
                                contentTitleForSheet,
                                tdmActionForSheet,
                                false,
                                pendingPlayId
                            )
                        },
                        primaryColor = dynamicPrimary,
                        secondaryColor = dynamicSecondary,
                        darkColor = dynamicDark
                    )
                }

                if (showMoreInfoSheet) {
                    MoreInfoBottomSheet(
                        content = state.content,
                        selectedSeason = selectedSeason,
                        onDismiss = { showMoreInfoSheet = false },
                        onDetailsClick = { showMoreInfoSheet = false },
                        onTrailerClick = { trailerUrl ->
                            showMoreInfoSheet = false
                            handlePlaybackAction(trailerUrl, trailerSuffix.format(state.content.title), TdmAction.WATCH, true, null)
                        },
                        onMyListClick = { viewModel.toggleMyList(state.content) },
                        primaryColor = dynamicPrimary,
                        secondaryColor = dynamicSecondary,
                        darkColor = dynamicDark
                    )
                }

                if (showCommentsSheet) {
                    val userAvatar by viewModel.userAvatar.collectAsStateWithLifecycle()
                    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
                    val isLoadingComments by viewModel.isLoadingComments.collectAsStateWithLifecycle()
                    val commentError by viewModel.commentError.collectAsStateWithLifecycle()
                    val commentsLoadError by viewModel.commentsLoadError.collectAsStateWithLifecycle()
                    val showProfilePrompt by viewModel.showProfilePrompt.collectAsStateWithLifecycle()

                    LaunchedEffect(commentError) {
                        commentError?.let {
                            Toast.makeText(context, commentFailedFmt.format(it), Toast.LENGTH_LONG).show()
                            viewModel.clearCommentError()
                        }
                    }

                    if (showProfilePrompt && !kidsModeActive) {
                        ProfilePromptBottomSheet(
                            onDismiss = { viewModel.dismissProfilePrompt() },
                            onCreateProfile = {
                                viewModel.dismissProfilePrompt()
                                showCommentsSheet = false
                                onNavigateToAccount()
                            }
                        )
                    }

                    CommentsBottomSheet(
                        comments = comments,
                        userAvatar = userAvatar ?: "",
                        currentUserId = currentUserId,
                        isLoading = isLoadingComments,
                        isSubmitting = isSubmittingComment,
                        initialParentCommentId = initialParentCommentId,
                        error = commentsLoadError?.let { stringResource(it) },
                        onRetry = { viewModel.retryComments() },
                        onReportComment = { commentId, reason -> viewModel.reportComment(commentId, reason) },
                        onDismiss = {
                            showCommentsSheet = false
                            viewModel.clearInitialParentCommentId()
                        },
                        onPostComment = { text, parentId -> viewModel.postComment(text, parentId) },
                        onDeleteComment = { viewModel.deleteComment(it) }
                    )
                }

                if (showReportDialog) {
                    ReportDialog(
                        type = reportType,
                        onDismiss = { showReportDialog = false },
                        onSend = { selectedReason, details ->
                            showReportDialog = false
                            viewModel.submitReport(
                                content = state.content,
                                reportType = selectedReason,
                                description = details,
                                episode = if (reportType == ReportType.EPISODE) selectedEpisodeForSheet else null
                            )
                        }
                    )
                }
            }

            if (showTdmDialog) {
                TdmInstallationDialog(
                    action = tdmActionForSheet,
                    onDismiss = { showTdmDialog = false },
                    onInstall = {
                        showTdmDialog = false
                        val intent = Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=com.tdm.manager".toUri())
                        context.startActivity(intent)
                    }
                )
            }

            val reportState by viewModel.reportState.collectAsStateWithLifecycle()
            LaunchedEffect(reportState) {
                when (reportState) {
                    is ReportSubmissionState.Success -> {
                        Toast.makeText(context, reportSentMsg, Toast.LENGTH_SHORT).show()
                        viewModel.resetReportState()
                    }
                    is ReportSubmissionState.Error -> {
                        Toast.makeText(context, reportFailedFmt.format((reportState as ReportSubmissionState.Error).message), Toast.LENGTH_SHORT).show()
                        viewModel.resetReportState()
                    }
                    else -> {}
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp, start = 16.dp, end = 16.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = Color.White,
                    contentColor = Color.Black,
                    shape = RoundedCornerShape(8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilePromptBottomSheet(
    onDismiss: () -> Unit,
    onCreateProfile: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 28.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1A222C)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp, top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.2f), CircleShape)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Icon(
                    imageVector = CupIcons.AccountCircle,
                    contentDescription = null,
                    tint = CinematixCyan,
                    modifier = Modifier.size(64.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.details_need_profile_title),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.details_need_profile_body),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(32.dp))

                Button(
                    onClick = onCreateProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.details_need_profile_cta),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.details_not_now),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}