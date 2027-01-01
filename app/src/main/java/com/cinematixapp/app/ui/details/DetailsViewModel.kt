package com.cinematixapp.app.ui.details

import android.os.Build
import android.util.Log
import android.content.Context
import androidx.palette.graphics.Palette
import androidx.compose.ui.graphics.Color
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.request.Disposable
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.cinematixapp.app.utils.GlobalPriorityManager
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import com.cinematixapp.app.data.WatchlistSync
import com.cinematixapp.app.R

sealed class ReportSubmissionState {
    object Idle : ReportSubmissionState()
    object Loading : ReportSubmissionState()
    object Success : ReportSubmissionState()
    data class Error(val message: String) : ReportSubmissionState()
}

class DetailsViewModel(
    private val context: Context,
    private val savedStateHandle: SavedStateHandle,
    contentIdFromFactory: String? = null,
    private val preferencesManager: PreferencesManager? = null
) : ViewModel() {

    companion object {
        private val sessionEpisodesCache = mutableMapOf<String, List<Episode>>()
    }

    private val repository: ContentDataSource = DataSource.get()

    private val contentId: String? = contentIdFromFactory ?: savedStateHandle["contentId"]

    /** حسم صفّ الإجراءات لهذه الصفحة: مرة واحدة، لا يتغيّر بعد الرسم */
    private val actionSettle = com.cinematixapp.app.data.ActionSettle()

    private val _uiState = MutableStateFlow<DetailsUiState>(DetailsUiState.Loading)
    val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

    private val _selectedSeason = MutableStateFlow<Season?>(null)
    val selectedSeason: StateFlow<Season?> = _selectedSeason.asStateFlow()

    private val _selectedTab = MutableStateFlow("")
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    private val _isAddedToMyList = MutableStateFlow(false)
    val isAddedToMyList: StateFlow<Boolean> = _isAddedToMyList.asStateFlow()

    private val _hasProgress = MutableStateFlow(false)
    val hasProgress: StateFlow<Boolean> = _hasProgress.asStateFlow()

    private val _latestProgress = MutableStateFlow<PlaybackProgress?>(null)
    val latestProgress: StateFlow<PlaybackProgress?> = _latestProgress.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _episodeSortOrder = MutableStateFlow(savedStateHandle.get<String>("episodeSort") ?: "ASC")
    val episodeSortOrder: StateFlow<String> = _episodeSortOrder.asStateFlow()

    private val _watchedEpisodeIds = MutableStateFlow<Set<String>>(emptySet())
    val watchedEpisodeIds: StateFlow<Set<String>> = _watchedEpisodeIds.asStateFlow()

    private val _isGridView = MutableStateFlow(savedStateHandle.get<Boolean>("isGridView") ?: false)
    val isGridView: StateFlow<Boolean> = _isGridView.asStateFlow()

    private val _reportState = MutableStateFlow<ReportSubmissionState>(ReportSubmissionState.Idle)
    val reportState: StateFlow<ReportSubmissionState> = _reportState.asStateFlow()

    private val _userAvatar = MutableStateFlow<String?>(null)
    val userAvatar: StateFlow<String?> = _userAvatar.asStateFlow()

    private val _currentUserId = MutableStateFlow("")
    val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    private val _currentUserName = MutableStateFlow("")
    @Suppress("unused")
    // لا وصول عام: القيمة تُقرأ داخلياً عند كتابة تعليق، ولا شاشة تقرؤها

    private val _comments = MutableStateFlow<List<Comment>>(emptyList())
    val comments: StateFlow<List<Comment>> = _comments.asStateFlow()

    private val _isSubmittingComment = MutableStateFlow(false)
    val isSubmittingComment: StateFlow<Boolean> = _isSubmittingComment.asStateFlow()

    private val _isLoadingComments = MutableStateFlow(true)
    val isLoadingComments: StateFlow<Boolean> = _isLoadingComments.asStateFlow()

    // مفتاح اللوحة «إظهار التعليقات في صفحة التفاصيل»: كان يُقرأ ويُهمَل،
    // فالمفتاح لا يفعل شيئاً. الآن يصل إلى الشاشة ويُخفى مدخل التعليقات
    private val _commentsAllowed = MutableStateFlow(true)
    val commentsAllowed: StateFlow<Boolean> = _commentsAllowed.asStateFlow()

    // هل قُرئ المفتاح من الإعدادات بعد؟ الشاشة تحجز خانته حتى يُقرأ، فلا
    // يظهر الزر ثم يختفي حين تكون التعليقات مغلقة من اللوحة
    private val _commentsSettingLoaded = MutableStateFlow(false)
    val commentsSettingLoaded: StateFlow<Boolean> = _commentsSettingLoaded.asStateFlow()

    private val _commentError = MutableStateFlow<String?>(null)
    val commentError: StateFlow<String?> = _commentError.asStateFlow()

    // خطأ التحميل منفصل عن خطأ النشر: الأول يُعرض في الورقة ومعه زر إعادة محاولة،
    // والثاني يُنبَّه به ثم يُمحى. جمعهما في حالة واحدة كان يجعل التنبيه يمحو
    // رسالة الخطأ قبل أن تُرى.
    // معرّف نص: الشاشة تحلّه عند الرسم
    private val _commentsLoadError = MutableStateFlow<Int?>(null)
    val commentsLoadError: StateFlow<Int?> = _commentsLoadError.asStateFlow()

    private val _showProfilePrompt = MutableStateFlow(false)
    val showProfilePrompt: StateFlow<Boolean> = _showProfilePrompt.asStateFlow()

    private val _autoOpenComments = MutableStateFlow(false)
    val autoOpenComments: StateFlow<Boolean> = _autoOpenComments.asStateFlow()

    private val _isDynamicColorsEnabled = MutableStateFlow(true)
    val isDynamicColorsEnabled: StateFlow<Boolean> = _isDynamicColorsEnabled.asStateFlow()

    private val _initialParentCommentId = MutableStateFlow<String?>(null)
    val initialParentCommentId: StateFlow<String?> = _initialParentCommentId.asStateFlow()

    private val userProfileCache = mutableMapOf<String, Pair<String, String>>()
    private val profileMutex = Mutex()

    private val initialSimilarSize = 12
    private var lastFetchedEpisodes: List<Episode> = emptyList()
    private var cachedPalette: PaletteColors? = null
    private val activeImageRequests = mutableListOf<Disposable>()

    private val cinematixBackground = Color(0xFF141B29)
    private val cinematixCyan = Color(0xFF00A7F8)

    data class PaletteColors(
        val primary: Color,
        val secondary: Color,
        val dark: Color,
        val accent: Color
    )

    private var lastBackdropForPalette: String? = null

    private suspend fun extractPaletteColors(backdropUrl: String): PaletteColors {
        val fallback = PaletteColors(cinematixBackground, cinematixBackground, cinematixBackground, cinematixCyan)
        if (backdropUrl.isEmpty() || !_isDynamicColorsEnabled.value) {
            return fallback
        }

        val cached = cachedPalette
        if (backdropUrl == lastBackdropForPalette && cached != null) {
            return cached
        }

        return withContext(Dispatchers.IO) {
            try {
                lastBackdropForPalette = backdropUrl
                val request = ImageRequest.Builder(context)
                    .data(backdropUrl)
                    .allowHardware(false)
                    .size(400, 225)
                    .build()

                val disposable = context.imageLoader.enqueue(request)
                activeImageRequests.add(disposable)

                val result = disposable.job.await()
                if (result is SuccessResult) {
                    val bitmap = result.drawable.toBitmap()
                    val palette = Palette.from(bitmap).generate()

                    val vibrant = palette.vibrantSwatch?.rgb?.let { Color(it) }
                    val dominant = palette.dominantSwatch?.rgb?.let { Color(it) }
                    val darkMuted = palette.darkMutedSwatch?.rgb?.let { Color(it) }
                    val darkVibrant = palette.darkVibrantSwatch?.rgb?.let { Color(it) }

                    val lightVibrant = palette.lightVibrantSwatch?.rgb?.let { Color(it) }
                    val accent = lightVibrant ?: vibrant ?: cinematixCyan

                    val primary = vibrant ?: dominant ?: Color(0xFF141A21)
                    val secondary = darkMuted ?: dominant ?: Color(0xFF0D1217)
                    val dark = darkVibrant ?: darkMuted ?: Color(0xFF080C0F)

                    PaletteColors(primary, secondary, dark, accent)
                } else {
                    fallback
                }
            } catch (e: Exception) {
                Log.e("DetailsViewModel", "Error extracting palette: ${e.message}")
                fallback
            }
        }
    }

    init {
        Log.d("DetailsViewModel", "Initializing with contentId: $contentId")

        val isLocalEnabled = preferencesManager?.isDynamicColorsEnabled() ?: true
        _isDynamicColorsEnabled.value = isLocalEnabled && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)

        savedStateHandle.get<Boolean>("openComments")?.let {
            _autoOpenComments.value = it
        }
        savedStateHandle.get<String>("parentCommentId")?.let {
            _initialParentCommentId.value = it
        }

        contentId?.let { id ->
            _episodeSortOrder.value = preferencesManager?.getSeriesSortOrder(id) ?: savedStateHandle.get<String>("episodeSort") ?: "ASC"
            lastFetchedEpisodes = sessionEpisodesCache[id] ?: emptyList()

            viewModelScope.launch {
                preferencesManager?.let { prefs ->
                    combine(
                        prefs.isAdminFlow,
                        prefs.userAvatarFlow,
                        prefs.userIdFlow,
                        prefs.userNameFlow,
                        prefs.userLastNameFlow
                    ) { admin, avatar, userId, firstName, lastName ->
                        val fullName = if (!firstName.isNullOrEmpty() || !lastName.isNullOrEmpty()) {
                            listOfNotNull(firstName, lastName).joinToString(" ")
                        } else {
                            // اسم معروض فقط، بلغة التطبيق
                            com.cinematixapp.app.util.AppLanguage.wrap(context)
                                .getString(R.string.user_default_cinematix)
                        }

                        _isAdmin.value = admin
                        _userAvatar.value = avatar
                        _currentUserId.value = userId ?: ""
                        _currentUserName.value = fullName
                    }.collect()
                }
            }

            viewModelScope.launch(Dispatchers.IO) {
                val directProgress = preferencesManager?.getProgressForContent(id)
                    ?: preferencesManager?.getLatestProgressForSeriesById(id)

                if (directProgress != null) {
                    _hasProgress.value = true
                    _latestProgress.value = directProgress
                }

                withContext(Dispatchers.Main) {
                    loadDetails(id)
                }
            }

            // تم التعديل: مراقبة الـ Flow الحقيقي لقائمتي بدلاً من القراءة لمرة واحدة
            viewModelScope.launch {
                preferencesManager?.myListFlow?.collect { list ->
                    _isAddedToMyList.value = list.any { it.safeId == id }
                }
            }

            viewModelScope.launch {
                preferencesManager?.let { prefs ->
                    combine(
                        prefs.watchHistoryFlow,
                        prefs.externalWatchedIdsFlow
                    ) { history, externalIds ->
                        val watchedFromHistory = history
                            .filter { it.seriesId == id && it.type == "episode" }
                            .map { it.contentId }
                            .toSet()

                        // دمج سجل المشاهدة التقليدي مع سجل المشاهدة الخارجي الصامت
                        _watchedEpisodeIds.value = watchedFromHistory + externalIds

                        val progress = history.find { it.contentId == id } ?: history.find { it.seriesId == id }

                        if (progress != null) {
                            _hasProgress.value = true
                            _latestProgress.value = progress
                        } else {
                            val content = (_uiState.value as? DetailsUiState.Success)?.content
                            if (content?.isEpisodic == true) {
                                val seriesProgress = history.find { it.seriesId == content.safeId }
                                    ?: history.find { it.type == "episode" && it.title.contains(content.title, ignoreCase = true) }

                                if (seriesProgress != null) {
                                    _hasProgress.value = true
                                    _latestProgress.value = seriesProgress
                                } else {
                                    _hasProgress.value = false
                                    _latestProgress.value = null
                                }
                            } else if (_uiState.value !is DetailsUiState.Loading) {
                                _hasProgress.value = false
                                _latestProgress.value = null
                            }
                        }
                    }.collect()
                }
            }

            viewModelScope.launch {
                repository.getSiteSettingsFlow()
                    .catch { e ->
                        // قراءة إعدادات فاشلة تُحلّ الخانة أيضاً: لا تُترك
                        // التعليقات باهتة ومعطّلة طول الزيارة لأن القراءة رمت
                        Log.w("DetailsViewModel", "site settings read failed: ${e.message}")
                        _commentsAllowed.value = true
                        _commentsSettingLoaded.value = true
                    }
                    .collect { settings ->
                    _commentsAllowed.value = settings?.appConfig?.showDetailPageComments ?: true
                    _commentsSettingLoaded.value = true
                    val remoteEnabled = settings?.appConfig?.enableDynamicColors ?: settings?.enableDynamicColors ?: true
                    val userOverride = preferencesManager?.isDynamicColorsUserOverride() ?: false
                    val localEnabled = preferencesManager?.isDynamicColorsEnabled() ?: true

                    val resolvedEnabled = if (userOverride) localEnabled else remoteEnabled
                    val systemSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    val isEnabled = resolvedEnabled && systemSupported

                    if (_isDynamicColorsEnabled.value != isEnabled) {
                        _isDynamicColorsEnabled.value = isEnabled

                        val currentState = _uiState.value
                        if (currentState is DetailsUiState.Success) {
                            val backdrop = if (isEnabled) {
                                _selectedSeason.value?.backdrop?.ifEmpty { currentState.content.backdrop }
                                    ?: currentState.content.backdrop
                            } else ""

                            val palette = extractPaletteColors(backdrop)
                            cachedPalette = palette
                            _uiState.value = currentState.copy(
                                primaryColor = if (isEnabled) palette.primary else null,
                                secondaryColor = if (isEnabled) palette.secondary else null,
                                darkColor = if (isEnabled) palette.dark else null,
                                accentColor = if (isEnabled) palette.accent else null
                            )
                        }
                    }
                }
            }
        } ?: run {
            Log.e("DetailsViewModel", "Content ID missing")
            _uiState.value = DetailsUiState.Error("", messageRes = R.string.details_err_missing_id)
        }
    }

    // تم التعديل: جعل الإضافة والحذف في الخلفية لمنع تجميد الواجهة (UI Freeze)
    fun toggleMyList(content: Content) {
        // محلي فوراً، وإلى الحساب في الخلفية إن كان هناك حساب مسجَّل
        WatchlistSync.toggle(viewModelScope, repository, preferencesManager, content)
    }

    private var detailsJob: kotlinx.coroutines.Job? = null

    fun loadDetails(id: String) {
        GlobalPriorityManager.setActiveScreen("details_$id")
        if (id.isEmpty() || id == "{contentId}") {
            _uiState.value = DetailsUiState.Error("", messageRes = R.string.details_err_invalid_id)
            return
        }

        detailsJob?.cancel()
        // صفحة جديدة: حسم جديد لصفّ الإجراءات
        actionSettle.reset()
        detailsJob = viewModelScope.launch {
            val adminStatus = _isAdmin.value
            val cachedContent = repository.getContentByIdFromCache(id)
            // لا سقوط إلى حلقات عمل آخر. كان `?: lastFetchedEpisodes` يعرض
            // حلقات المسلسل الذي فُتح قبله حين يخطئ الكاش معرّف هذا المسلسل،
            // فيصير الصفّ الذي يضغطه المستخدم حلقةً من عمل آخر. الكاش الفارغ
            // يعني «لم تُقرأ بعد»، والتدفّق يجلبها؛ ولا يعني أبداً «اعرض غيرها».
            val cachedEpisodes = repository.getEpisodesFromCache(id) ?: emptyList()

            if (cachedContent != null && cachedContent.shouldDisplay(adminStatus)) {
                val watchedIds = _watchedEpisodeIds.value

                val finalCachedContent = withContext(Dispatchers.Default) {
                    if (cachedEpisodes.isNotEmpty()) {
                        val enrichedSeasons = cachedContent.seasons.map { season ->
                            val filteredSeasonEpisodes = cachedEpisodes.filter { ep ->
                                (ep.safeSeasonNumber == season.safeSeasonNumber || ep.safeSeasonNumber == 0) &&
                                        ep.shouldDisplay(adminStatus)
                            }.map { ep ->
                                val baseEp = if (ep.safeSeasonNumber == 0) ep.copy(seasonNumber = season.seasonNumber) else ep
                                baseEp.copy(isWatched = watchedIds.contains(baseEp.safeId))
                            }
                            season.copy(episodes = filteredSeasonEpisodes)
                        }
                        cachedContent.copy(seasons = enrichedSeasons)
                    } else {
                        cachedContent.filterEmbeddedEpisodes(adminStatus)
                    }
                }

                initializeScreenState(finalCachedContent)
                val currentSelected = _selectedSeason.value
                val initialBackdrop = currentSelected?.backdrop?.ifEmpty { finalCachedContent.backdrop } ?: finalCachedContent.backdrop

                val palette = extractPaletteColors(initialBackdrop)
                cachedPalette = palette

                withContext(Dispatchers.Main) {
                    _uiState.value = DetailsUiState.Success(
                        content = finalCachedContent,
                        actions = actionSettle.once(finalCachedContent),
                        episodes = cachedEpisodes.filter { it.shouldDisplay(adminStatus) },
                        similarContent = emptyList(),
                        isSimilarLoading = true,
                        isEpisodesLoading = cachedEpisodes.isEmpty(),
                        primaryColor = palette.primary,
                        secondaryColor = palette.secondary,
                        darkColor = palette.dark,
                        accentColor = palette.accent,
                        isPaletteReady = true
                    )
                }

                enrichDetails(finalCachedContent)
                startCommentsEnrichment(finalCachedContent)
            } else {
                _uiState.value = DetailsUiState.Loading
            }

            try {
                val timeoutJob = launch {
                    delay(15.seconds)
                    when (val st = _uiState.value) {
                        is DetailsUiState.Loading ->
                            _uiState.value = DetailsUiState.Error("", messageRes = R.string.details_err_timeout)
                        // نسخة على الشاشة ولم يصل المستند: تُحسم الحالة بدل أن
                        // يبقى زر التريلر باهتاً بلا نهاية (بلا شبكة مثلاً)
                        is DetailsUiState.Success -> if (!st.documentLoaded) {
                            _uiState.value = st.copy(documentLoaded = true)
                        }
                        else -> Unit
                    }
                }

                repository.getContentByIdFlow(id, _isAdmin.value).collect { content ->
                    timeoutJob.cancel()

                    if (content != null) {
                        content.id = id
                        val currentAdmin = _isAdmin.value

                        var finalContent = withContext(Dispatchers.Default) {
                            val currentEpisodes = repository.getEpisodesFromCache(id) ?: lastFetchedEpisodes
                            val watchedIds = _watchedEpisodeIds.value

                            if (currentEpisodes.isNotEmpty()) {
                                val enrichedSeasons = content.seasons.map { season ->
                                    val filteredSeasonEpisodes = currentEpisodes.filter { ep ->
                                        (ep.safeSeasonNumber == season.safeSeasonNumber || ep.safeSeasonNumber == 0) &&
                                                ep.shouldDisplay(currentAdmin)
                                    }.map { ep ->
                                        val baseEp = if (ep.safeSeasonNumber == 0) ep.copy(seasonNumber = season.seasonNumber) else ep
                                        baseEp.copy(isWatched = watchedIds.contains(baseEp.safeId))
                                    }
                                    season.copy(episodes = filteredSeasonEpisodes)
                                }
                                content.copy(seasons = enrichedSeasons)
                            } else {
                                content.filterEmbeddedEpisodes(currentAdmin)
                            }
                        }

                        initializeScreenState(finalContent)

                        val currentSelected = _selectedSeason.value
                        val initialBackdrop = currentSelected?.backdrop?.ifEmpty { finalContent.backdrop } ?: finalContent.backdrop

                        val palette = extractPaletteColors(initialBackdrop)
                        cachedPalette = palette

                        cachedContent?.let { card ->
                            if (card.safeId == finalContent.safeId) {
                                if ((card.hasTrailerKnown && card.hasTrailer != finalContent.hasTrailer) ||
                                    (card.hasDownloadKnown && card.hasDownload != finalContent.hasDownload)
                                ) {
                                    com.cinematixapp.app.data.Diagnostics.error(
                                        "cards",
                                        "flags disagree ${finalContent.safeId}: " +
                                            "card(trailer=${card.hasTrailer},download=${card.hasDownload}) " +
                                            "doc(trailer=${finalContent.hasTrailer},download=${finalContent.hasDownload})"
                                    )
                                }
                                // الكارت صاحب القرار حين يعرف الجواب. مفتاح
                                // غائب = لا رأي، فيحسم المستند مرة واحدة بدل
                                // أن يُرسم زر غائب ثم يظهر
                                finalContent = finalContent.copy(
                                    hasTrailer = if (card.hasTrailerKnown) card.hasTrailer
                                        else finalContent.hasTrailer,
                                    hasDownload = if (card.hasDownloadKnown) card.hasDownload
                                        else finalContent.hasDownload
                                )
                                // الصفّ محسوم من أول نسخة: أي اختلاف بعدها يُسجّل
                                // ولا يُطبَّق، فما رُسم مرة لا يتغيّر
                                actionSettle.current()?.let { settled ->
                                    if (settled.hasTrailer != finalContent.hasTrailer ||
                                        settled.hasDownload != finalContent.hasDownload
                                    ) {
                                        com.cinematixapp.app.data.Diagnostics.error(
                                            "actions",
                                            "doc disagrees with the settled row ${finalContent.safeId}: " +
                                                "settled(trailer=${settled.hasTrailer},download=${settled.hasDownload}) " +
                                                "doc(trailer=${finalContent.hasTrailer},download=${finalContent.hasDownload})"
                                        )
                                    }
                                }
                            }
                        }

                        withContext(Dispatchers.Main) {
                            val currentState = _uiState.value
                            if (currentState is DetailsUiState.Success) {
                                _uiState.value = currentState.copy(
                                    content = finalContent,
                                    primaryColor = palette.primary,
                                    secondaryColor = palette.secondary,
                                    darkColor = palette.dark,
                                    accentColor = palette.accent,
                                    isPaletteReady = true,
                                    documentLoaded = true
                                )
                            } else {
                                _uiState.value = DetailsUiState.Success(
                                    content = finalContent,
                                    actions = actionSettle.once(finalContent),
                                    episodes = lastFetchedEpisodes.filter { it.shouldDisplay(currentAdmin) },
                                    similarContent = emptyList(),
                                    isSimilarLoading = true,
                                    isEpisodesLoading = lastFetchedEpisodes.isEmpty(),
                                    primaryColor = palette.primary,
                                    secondaryColor = palette.secondary,
                                    darkColor = palette.dark,
                                    accentColor = palette.accent,
                                    isPaletteReady = true,
                                    // المستند الكامل وصل: الفتح من إشعار لا يمرّ
                                    // بكارت أولاً، فلا يجوز أن يبقى الزر باهتاً
                                    documentLoaded = true
                                )
                            }
                        }

                        // زرّا الإعلان والتنزيل يقرّرهما الكارت وحده. المستند
                        // يُثري الباقي ولا يضيف زراً ولا يشيله، فما رُسم أول
                        // مرة لا يتغيّر بعده - وهذا هو الزر الذي كان يختفي
                        enrichDetails(finalContent)
                        startCommentsEnrichment(finalContent)
                    } else if (_uiState.value !is DetailsUiState.Success) {
                        _uiState.value = DetailsUiState.Error("", messageRes = R.string.details_err_no_content)
                    } else {
                        // لا مستند: لا شيء سيُحلّ الزر بعد الآن، فلا يبقى باهتاً أبداً
                        (_uiState.value as? DetailsUiState.Success)?.let {
                            _uiState.value = it.copy(documentLoaded = true)
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val st = _uiState.value
                if (st is DetailsUiState.Success) {
                    if (!st.documentLoaded) _uiState.value = st.copy(documentLoaded = true)
                } else {
                    // السبب في السجل، والشاشة تقول جملة مكتوبة
                    _uiState.value = DetailsUiState.Error("", messageRes = R.string.details_err_connection)
                }
            }
        }
    }

    /**
     * فتح الصفحة على موسم بعينه — لإشعار يشير إلى حلقة.
     *
     * تُنادى بعد وصول المحتوى؛ إن لم يوجد الموسم (حُذف أو رُقّم غير ذلك) تبقى
     * الصفحة على موسمها الافتراضي بدل أن تفرغ.
     */
    fun selectSeasonByNumber(number: Int) {
        val content = (uiState.value as? DetailsUiState.Success)?.content ?: return
        val season = content.seasons.firstOrNull { it.safeSeasonNumber == number } ?: return
        _selectedSeason.value = season
    }

    @Suppress("SpellCheckingInspection")
    private fun initializeScreenState(content: Content) {
        if (content.isEpisodic && content.seasons.isNotEmpty() && _selectedSeason.value == null) {
            val sortedSeasons = content.seasons.sortedByDescending { it.safeSeasonNumber }
            val defaultSeason = sortedSeasons.find { season ->
                val isSoon = season.isUpcoming == true ||
                        season.status == "coming_soon" ||
                        season.status == "soon" ||
                        season.status == "qareeban" ||
                        season.status == "قريباً"
                !isSoon
            } ?: sortedSeasons.firstOrNull()
            _selectedSeason.value = defaultSeason
        } else if (_selectedSeason.value != null && content.isEpisodic) {
            val currentSelected = _selectedSeason.value
            val updatedSeason = content.seasons.find { it.safeSeasonNumber == currentSelected?.safeSeasonNumber }
            if (updatedSeason != null) {
                val episodesToKeep = if (updatedSeason.episodes.isNotEmpty()) updatedSeason.episodes else currentSelected?.episodes ?: emptyList()
                val mergedSeason = updatedSeason.copy(episodes = episodesToKeep)
                if (currentSelected != mergedSeason) {
                    _selectedSeason.value = mergedSeason
                }
            }
        }

        if (_selectedTab.value.isEmpty()) {
            @Suppress("SpellCheckingInspection")
            val isSoon = content.isUpcoming ||
                    content.categories.contains("قريباً") ||
                    _selectedSeason.value?.isUpcoming == true ||
                    _selectedSeason.value?.status == "coming_soon" ||
                    _selectedSeason.value?.status == "soon" ||
                    _selectedSeason.value?.status == "qareeban" ||
                    _selectedSeason.value?.status == "قريباً"

            _selectedTab.value = when {
                content.isEpisodic && !isSoon -> "الحلقات"
                content.isEpisodic -> {
                    // للأعمال القريبة، نفتح التبويب الأول المتاح (إعلانات أو تفاصيل)
                    if (content.trailers.isNotEmpty()) "إعلانات ترويجية" else "التفاصيل"
                }
                else -> "ذات صلة"
            }
        }
    }

    private var enrichmentJob: kotlinx.coroutines.Job? = null
    private var episodesJob: kotlinx.coroutines.Job? = null
    private var commentsJob: kotlinx.coroutines.Job? = null
    // مؤقّت المهلة يُحفظ فيُلغى: كان يُطلق ولا يُمسك به أحد، فكل إعادة محاولة
    // تضيف مؤقتاً جديداً، ومؤقت قديم كان يستطيع رفع خطأ فوق جامع يعمل.
    private var commentsWatchdogJob: kotlinx.coroutines.Job? = null
    // أي عنوان يخصّ الجامع الحيّ. بدونه كان الحارس «لا تفعل شيئاً» لأي متصل
    // آخر، أي أن تعليقات عنوان قد تُعرض تحت عنوان آخر.
    private var commentsJobContentId: String? = null
    private var hasFetchedSimilar = false

    /**
     * «ذات صلة» تُقرأ دائماً، بلا شرط توقيت.
     *
     * كان هنا `withTimeoutOrNull(10s)` ينتظر إشارة «الشاشة نشطة» ويرمي
     * CancellationException ليكمل. إن لم تصل الإشارة في عشر ثوانٍ انتهى
     * الانتظار بلا استثناء، فلم تُقرأ القائمة ولم تتغيّر الحالة: التبويب
     * يبقى فارغاً إلى الأبد. لذلك كان الفراغ يعتمد على التوقيت — دائماً في
     * الأفلام، وأحياناً في المسلسلات.
     *
     * الآن: قراءة واحدة مباشرة. النجاح يملأ القائمة، والفشل يُقال ويُعاد.
     */
    private suspend fun fetchSimilarNow(content: Content) {
        val searchCategories = content.categories.toMutableList()
        if (content.type.isNotEmpty() && !searchCategories.contains(content.type)) {
            searchCategories.add(content.type)
        }
        val result = try {
            repository.fetchSimilarContent(
                categories = searchCategories,
                currentId = content.safeId,
                limit = initialSimilarSize,
                isAdmin = _isAdmin.value
            )
        } catch (e: Exception) {
            com.cinematixapp.app.data.Diagnostics.error(
                "details",
                "similar content read failed: ${e.javaClass.simpleName}: ${e.message}"
            )
            null
        }
        val currentState = _uiState.value
        if (currentState is DetailsUiState.Success) {
            _uiState.value = if (result == null) {
                // لا يُعلن فراغاً على قراءة فشلت، ولا يمحو ما هو معروض
                currentState.copy(isSimilarLoading = false, similarFailed = true)
            } else {
                currentState.copy(
                    similarContent = result.take(initialSimilarSize),
                    isSimilarLoading = false,
                    similarFailed = false
                )
            }
        }
        if (result != null) hasFetchedSimilar = true
    }

    /** إعادة المحاولة من الشاشة: الفشل ليس نهائياً */
    fun retrySimilar() {
        if (enrichmentJob?.isActive == true) return
        val current = _uiState.value
        if (current is DetailsUiState.Success) {
            hasFetchedSimilar = false
            _uiState.value = current.copy(isSimilarLoading = true, similarFailed = false)
            enrichDetails(current.content)
        }
    }

    private fun enrichDetails(content: Content) {
        if (!hasFetchedSimilar && (enrichmentJob == null || enrichmentJob?.isActive == false)) {
            hasFetchedSimilar = true
            enrichmentJob = viewModelScope.launch(Dispatchers.IO) { fetchSimilarNow(content) }
        }

        if (episodesJob == null || episodesJob?.isActive == false) {
            episodesJob = viewModelScope.launch(Dispatchers.IO) {
                combine(
                    repository.getEpisodesFlow(content.safeId, isAdmin = _isAdmin.value),
                    _watchedEpisodeIds,
                    _isAdmin,
                    GlobalPriorityManager.isPlayerActive,
                    GlobalPriorityManager.activeScreen
                ) { rawEpisodes, watchedIds, adminStatus, isPlayerActive, activeScreen ->
                    // عند الدخول من إشعار، activeScreen قد لا يكون قد صار details_$contentId
                    // بعد، فكان أول انبعاث (حلقات موجودة) يُسقط، ثم يُعتمد الفراغ التالي
                    // كجواب نهائي. قائمة غير فارغة تُقبل دائماً.
                    if (isPlayerActive || (activeScreen != "details_$contentId" && rawEpisodes.isEmpty())) {
                        null
                    } else {
                        rawEpisodes.filter { it.shouldDisplay(adminStatus) }.map { ep ->
                            ep.copy(isWatched = watchedIds.contains(ep.safeId))
                        }
                    }
                }
                    .catch { e ->
                        Log.e("DetailsViewModel", "Error in episodes stream: ${e.message}", e)
                    }
                    .collect { processedEpisodes ->
                        if (processedEpisodes == null) return@collect

                        if (processedEpisodes.isEmpty() && lastFetchedEpisodes.isNotEmpty()) {
                            Log.w("DetailsViewModel", "Ignored empty episodes list to prevent UI wipe.")
                            return@collect
                        }

                        lastFetchedEpisodes = processedEpisodes
                        contentId?.let { id ->
                            sessionEpisodesCache[id] = processedEpisodes
                        }

                        val currentState = _uiState.value
                        if (currentState is DetailsUiState.Success) {
                            val adminStatus = _isAdmin.value

                            val (updatedContent, mergedSeason) = withContext(Dispatchers.Default) {
                                val currentContent = currentState.content
                                val updatedSeasons = currentContent.seasons.map { season ->
                                    val filteredSeasonEpisodes = processedEpisodes.filter { ep ->
                                        (ep.safeSeasonNumber == season.safeSeasonNumber || ep.safeSeasonNumber == 0) &&
                                                ep.shouldDisplay(adminStatus)
                                    }.map { ep ->
                                        if (ep.safeSeasonNumber == 0) ep.copy(seasonNumber = season.seasonNumber) else ep
                                    }
                                    season.copy(episodes = filteredSeasonEpisodes)
                                }

                                val finalContent = currentContent.copy(seasons = updatedSeasons)

                                var finalSelectedSeason: Season? = null
                                val currentSelected = _selectedSeason.value
                                if (currentSelected != null) {
                                    val updatedSeason = updatedSeasons.find { it.safeSeasonNumber == currentSelected.safeSeasonNumber }
                                    if (updatedSeason != null) {
                                        val episodesToKeep = if (processedEpisodes.isNotEmpty()) updatedSeason.episodes else currentSelected.episodes
                                        finalSelectedSeason = updatedSeason.copy(episodes = episodesToKeep)
                                    }
                                }
                                finalContent to finalSelectedSeason
                            }

                            if (mergedSeason != null && _selectedSeason.value != mergedSeason) {
                                _selectedSeason.value = mergedSeason
                            }

                            _uiState.value = currentState.copy(
                                content = updatedContent,
                                episodes = processedEpisodes,
                                // لقطة مستمع فارغة ليست جواباً: كانت تُسقط
                                // راية التحميل فتظهر «الحلقات (0)» و«لا توجد
                                // حلقات» قبل أن تصل القراءة الحقيقية
                                isEpisodesLoading = currentState.isEpisodesLoading &&
                                    processedEpisodes.isEmpty()
                            )
                            Log.d("DetailsViewModel", "Real-time episodes updated and filtered for ${content.safeId}")
                        }
                    }
            }
        }
    }

    @OptIn(io.github.jan.supabase.annotations.SupabaseExperimental::class)
    private fun startCommentsEnrichment(content: Content) {
        // If the collector is already running, this call has nothing to do. It is called twice
        // on the same load - once when the cached content is shown and once when the network
        // copy arrives - and it used to empty the list and raise the skeleton before that
        // check, while the job was alive and would not emit again until the table changed or
        // the screen changed. That is the bug he reported as "the title has no comments": the
        // eight-second watchdog then turned the skeleton into the empty state.
        if (commentsJob?.isActive == true && commentsJobContentId == content.safeId) return
        // جامع حيّ لعنوان آخر: يُلغى قبل البدء، وإلا بقي يعمل بلا مرجع يوقفه.
        if (commentsJob?.isActive == true) {
            commentsJob?.cancel()
            commentsJob = null
            commentsWatchdogJob?.cancel()
            commentsWatchdogJob = null
        }

        _comments.value = emptyList()
        _isLoadingComments.value = true

        if (commentsJob == null || commentsJob?.isActive == false) {
            commentsWatchdogJob?.cancel()
            commentsWatchdogJob = viewModelScope.launch {
                delay(8.seconds)
                if (_isLoadingComments.value) {
                    // لا شيء وصل في ثماني ثوانٍ. إطفاء الهيكل وحده كان يعرض «لا توجد
                    // تعليقات» — وهي كذبة: الاتصال انقطع ولم يقل أحد ذلك. الشاشة
                    // تعرض خطأً بزر إعادة محاولة بدلاً من ذلك.
                    Log.w("DetailsViewModel", "Comments loading timed out")
                    _isLoadingComments.value = false
                    _commentsLoadError.value = R.string.comments_load_failed
                }
            }

            commentsJobContentId = content.safeId
            commentsJob = viewModelScope.launch(Dispatchers.IO) {
                combine(
                    repository.getCommentsFlow(content.safeId),
                    GlobalPriorityManager.isPlayerActive,
                    GlobalPriorityManager.activeScreen
                ) { rawComments, isPlayerActive, activeScreen ->
                    if (isPlayerActive || activeScreen != "details_$contentId") null else rawComments
                }
                    .catch { e ->
                        Log.e("DetailsViewModel", "Error in comments stream: ${e.message}")
                        _isLoadingComments.value = false
                        _commentsLoadError.value = R.string.comments_load_failed
                    }
                    .collect { fetchedComments ->
                        if (fetchedComments == null) return@collect
                        _commentsLoadError.value = null

                        if (fetchedComments.isEmpty()) {
                            val currentOptimistic = _comments.value.filter { it.id.startsWith("temp_") }
                            _comments.value = currentOptimistic
                            _isLoadingComments.value = false
                            return@collect
                        }

                        val uniqueUserIds = fetchedComments.map { it.userId }.distinct()

                        uniqueUserIds.map { userId ->
                            async {
                                val exists = profileMutex.withLock { userProfileCache.containsKey(userId) }
                                if (!exists) {
                                    try {
                                        val profile = repository.fetchUserProfile(userId)
                                        val avatar = profile?.avatarUrl ?: ""
                                        val fullName = profile?.displayName ?: "مستخدم"

                                        if (fullName.isNotEmpty()) {
                                            profileMutex.withLock {
                                                userProfileCache[userId] = fullName to avatar
                                            }
                                        }
                                    } catch (e: Exception) {
                                        Log.e("DetailsViewModel", "Error fetching profile for $userId: ${e.message}")
                                    }
                                }
                            }
                        }.awaitAll()

                        val enrichedComments = fetchedComments.map { comment ->
                            val profile = profileMutex.withLock { userProfileCache[comment.userId] }
                            if (profile != null) {
                                val finalName = if (profile.first.isNotBlank() && (comment.userName == "مستخدم" || comment.userName.isEmpty())) {
                                    profile.first
                                } else {
                                    comment.userName
                                }

                                val finalImage = if (profile.second.isNotBlank() && comment.userImage.isEmpty()) {
                                    profile.second
                                } else {
                                    comment.userImage
                                }

                                comment.copy(userName = finalName, userImage = finalImage)
                            } else {
                                comment
                            }
                        }

                        val currentOptimistic = _comments.value.filter { it.id.startsWith("temp_") }
                        val uniqueOptimistic = currentOptimistic.filter { opt ->
                            enrichedComments.none { it.text == opt.text && it.userId == opt.userId && it.parentId == opt.parentId }
                        }

                        _comments.value = (uniqueOptimistic + enrichedComments).sortedByDescending { it.safeTimestamp }
                        _isLoadingComments.value = false
                        _commentsLoadError.value = null
                    }
            }
        }
    }

    /**
     * إعادة المحاولة من الشاشة: يُلغى الجامع القديم ويُبنى من جديد، فيمرّ الطلب من
     * أوله بدل انتظار تحديث جدول لا يأتي. تُستدعى من زرّ في حالة الخطأ فقط.
     */
    fun retryComments() {
        val content = (uiState.value as? DetailsUiState.Success)?.content ?: return
        commentsJob?.cancel()
        commentsJob = null
        commentsWatchdogJob?.cancel()
        commentsWatchdogJob = null
        _commentsLoadError.value = null
        _comments.value = emptyList()
        startCommentsEnrichment(content)
    }

    fun selectSeason(season: Season) {
        _selectedSeason.value = season
        viewModelScope.launch(Dispatchers.IO) {
            val currentState = _uiState.value
            if (currentState is DetailsUiState.Success) {
                val backdrop = season.backdrop.ifEmpty { currentState.content.backdrop }
                val palette = extractPaletteColors(backdrop)
                cachedPalette = palette
                _uiState.value = currentState.copy(
                    primaryColor = palette.primary,
                    secondaryColor = palette.secondary,
                    darkColor = palette.dark,
                    accentColor = palette.accent
                )
            }
        }
    }

    fun selectTab(tab: String) {
        _selectedTab.value = tab
    }

    /**
     * يدوي (Manual View Increment)
     * يتم استدعاؤه عند الضغط على أزرار المشاهدة أو الحلقات حصرياً لضمان الأداء.
     */
    fun onActionViewIncrement(id: String) {
        if (id.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Log.d("DetailsViewModel", "Manual view increment for: $id")
                repository.incrementViews(id)
            } catch (e: Exception) {
                Log.e("DetailsViewModel", "Failed manual view increment: ${e.message}")
            }
        }
    }

    /**
     * تسجيل المشاهدة خارجياً (External Watched Registry)
     * يتم استدعاؤه فوراً عند التحويل لمشغل TDM لضمان ظهور علامة الصح دون ظهور العمل في "متابعة المشاهدة".
     */
    fun markAsExternallyWatched(id: String) {
        if (id.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            Log.d("DetailsViewModel", "Marking $id as externally watched (Silent)")
            preferencesManager?.addExternalWatchedId(id)
        }
    }

    fun toggleEpisodeSort() {
        val newOrder = if (_episodeSortOrder.value == "ASC") "DESC" else "ASC"
        _episodeSortOrder.value = newOrder
        savedStateHandle["episodeSort"] = newOrder

        contentId?.let { id ->
            preferencesManager?.saveSeriesSortOrder(id, newOrder)
        }
    }

    fun toggleLayout(isGrid: Boolean) {
        _isGridView.value = isGrid
        savedStateHandle["isGridView"] = isGrid
    }

    fun submitReport(
        content: Content,
        reportType: String,
        description: String,
        episode: Episode? = null
    ) {
        _reportState.value = ReportSubmissionState.Loading

        val report = com.cinematixapp.app.data.ContentReport(
            contentId = content.safeId,
            contentTitle = content.title,
            contentType = if (content.isEpisodic) "series" else "movie",
            reportType = reportType,
            description = description,
            // الهوية من الرمز على الخادم: التطبيق لا يرسل uid ولا بريداً
            userId = null,
            userEmail = null,
            seasonNumber = episode?.safeSeasonNumber,
            episodeNumber = episode?.safeEpisodeNumber,
            episodeTitle = episode?.title
        )

        viewModelScope.launch {
            val result = repository.submitContentReport(report)
            if (result.isSuccess) {
                Log.d("DetailsViewModel", "Report submitted successfully")
                _reportState.value = ReportSubmissionState.Success
            } else {
                val error = result.exceptionOrNull()
                Log.e("DetailsViewModel", "Error submitting report: ${error?.message}")
                _reportState.value = ReportSubmissionState.Error(
                    com.cinematixapp.app.util.AppLanguage.wrap(context).getString(R.string.report_send_failed)
                )
            }
        }
    }

    /**
     * بلاغ عن تعليق شخص آخر. تعود true فقط إذا قبلت البوابة البلاغ بـ200؛
     * الورقة تعرض شاشة الشكر على true ورسالة خطأ على false، فلا تشكر أحداً
     * على بلاغ لم يُكتب - وهو العيب الذي وُجد في الشاشة قبل اليوم.
     */
    suspend fun reportComment(commentId: String, reason: String): Boolean {
        if (commentId.isBlank() || reason.isBlank()) return false
        val result = repository.reportComment(commentId, reason)
        return result.isSuccess
    }

    fun resetReportState() {
        _reportState.value = ReportSubmissionState.Idle
    }

    fun postComment(text: String, parentId: String? = null) {
        // تعليقٌ كل ما فيه إشارة لا يقول شيئاً، ومع parentId يُرسل إشعاراً لصاحبه.
        // من ضغط «ردّ» ثم أرسل بلا كتابة كان يرسل ذلك؛ يُرفض هنا لا في الزر.
        val mentionOnly = text.trim().matches(Regex("^(\\s*@\\S+:\\s*)+$"))
        if (text.isBlank() || mentionOnly || contentId == null) {
            Log.w("DetailsViewModel", "Cannot post comment: text is blank or contentId is null")
            return
        }

        viewModelScope.launch {
            val userId = _currentUserId.value

            if (userId.isEmpty()) {
                Log.e("DetailsViewModel", "Cannot post comment: User ID is empty.")
                _showProfilePrompt.value = true
                return@launch
            }

            // الاسم الافتراضي يُخزَّن مع التعليق، فيبقى عربياً كقيمة بيانات
            val userName = _currentUserName.value.ifEmpty { "مستخدم سينماتيكس" }
            val userImage = _userAvatar.value ?: ""

            val optimisticId = "temp_" + java.util.UUID.randomUUID().toString()
            val optimisticComment = Comment(
                id = optimisticId,
                contentId = contentId,
                userId = userId,
                userName = userName,
                userImage = userImage,
                text = text,
                safeTimestamp = System.currentTimeMillis(),
                parentId = parentId
            )

            _comments.value = if (parentId == null) {
                listOf(optimisticComment) + _comments.value
            } else {
                _comments.value + optimisticComment
            }

            _isSubmittingComment.value = true
            _commentError.value = null

            val newComment = NewComment(
                id = optimisticId,
                contentId = contentId,
                userId = userId,
                userName = userName,
                userImage = userImage,
                text = text,
                safeTimestamp = optimisticComment.safeTimestamp,
                parentId = parentId
            )

            try {
                @Suppress("SpellCheckingInspection")
                Log.d("DetailsViewModel", "Syncing comment to Supabase: $newComment")
                val result = repository.addComment(
                    newComment,
                    contentTitle = (uiState.value as? DetailsUiState.Success)?.content?.title.orEmpty()
                )
                if (result.isFailure) {
                    val errorMsg = result.exceptionOrNull()?.message
                        ?: com.cinematixapp.app.util.AppLanguage.wrap(context).getString(R.string.comments_send_failed)
                    @Suppress("SpellCheckingInspection")
                    Log.e("DetailsViewModel", "Supabase sync error: $errorMsg")
                    _commentError.value = errorMsg
                    _comments.value = _comments.value.filter { it.id != optimisticId }
                } else {
                    @Suppress("SpellCheckingInspection")
                    Log.d("DetailsViewModel", "Supabase sync successful for ID: $optimisticId")

                    if (parentId != null) {
                        val parentComment = _comments.value.find { it.id == parentId }
                        if (parentComment != null && parentComment.userId != userId) {
                            val contentTitle = (uiState.value as? DetailsUiState.Success)?.content?.title ?: ""
                            // الإشعار يُبنى بلغة التطبيق المختارة: نفس قاعدة الشاشات
                            val notifContext = com.cinematixapp.app.util.AppLanguage.wrap(context)
                            val notification = NewNotification(
                                userId = parentComment.userId,
                                title = notifContext.getString(R.string.notif_reply_title),
                                message = notifContext.getString(
                                    R.string.notif_reply_body, userName, contentTitle
                                ),
                                contentId = contentId,
                                parentCommentId = parentId
                            )
                            viewModelScope.launch {
                                repository.sendNotification(notification)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                val errorMsg = com.cinematixapp.app.util.AppLanguage.wrap(context).getString(R.string.err_unexpected)
                @Suppress("SpellCheckingInspection")
                Log.e("DetailsViewModel", "Supabase exception", e)
                _commentError.value = errorMsg
                _comments.value = _comments.value.filter { it.id != optimisticId }
            } finally {
                _isSubmittingComment.value = false
            }
        }
    }

    fun clearCommentError() {
        _commentError.value = null
    }

    fun onCommentsOpened() {
        _autoOpenComments.value = false
    }

    fun clearInitialParentCommentId() {
        _initialParentCommentId.value = null
    }

    fun dismissProfilePrompt() {
        _showProfilePrompt.value = false
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            val originalList = _comments.value
            _comments.value = originalList.filter { it.id != commentId }

            val result = repository.deleteComment(commentId)
            if (result.isFailure) {
                _comments.value = originalList
            }
        }
    }

    fun onBackNavigation() {
        cancelActiveJobs()
        GlobalPriorityManager.setActiveScreen("home")
    }

    private fun cancelActiveJobs() {
        detailsJob?.cancel()
        enrichmentJob?.cancel()
        episodesJob?.cancel()
        commentsJob?.cancel()
        commentsWatchdogJob?.cancel()
        commentsJobContentId = null
        activeImageRequests.forEach { it.dispose() }
        activeImageRequests.clear()
    }

    override fun onCleared() {
        super.onCleared()
        cancelActiveJobs()
        GlobalPriorityManager.setActiveScreen("")
    }
}

class DetailsViewModelFactory(
    private val context: Context,
    private val contentId: String? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DetailsViewModel::class.java)) {
            val prefs = PreferencesManager.getInstance(context)
            return DetailsViewModel(context, SavedStateHandle(), contentId, prefs) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}