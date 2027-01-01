package com.cinematixapp.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.StartupAd
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.data.Server
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.ImageUrls
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.data.LOAD_COLD_START_TIMEOUT_MS
import com.cinematixapp.app.data.LOAD_FIRST_RESULT_TIMEOUT_MS
import com.cinematixapp.app.data.Load
import com.cinematixapp.app.data.asLoad
import com.cinematixapp.app.data.toUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import com.cinematixapp.app.utils.GlobalPriorityManager
import com.cinematixapp.app.utils.SchedulerHelper
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import com.cinematixapp.app.utils.VersionUtils
import com.cinematixapp.app.utils.ImageUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import java.io.File
import com.cinematixapp.app.data.WatchlistSync
import com.cinematixapp.app.R

data class PlaybackSessionData(
    val content: Content,
    val episodes: List<Episode> = emptyList(),
    val selectedServers: List<Server> = emptyList(),
    val trailerUrl: String? = null
)

class HomeViewModel : ViewModel() {
    // موضع قائمة الرئيسية: يعيش مع الـViewModel لا مع entry التنقّل،
    // فتبقى الشاشة في مكانها بعد إعادة الدفع
    var homeScrollIndex: Int = 0
        private set
    var homeScrollOffset: Int = 0
        private set

    fun rememberHomeScroll(index: Int, offset: Int) {
        homeScrollIndex = index
        homeScrollOffset = offset
    }
    private val repository: ContentDataSource = DataSource.get()
    private var prioritizeJob: Job? = null
    private var heroObserveJob: Job? = null
    private var top10ObserveJob: Job? = null
    private var dynamicSectionsJob: Job? = null
    private var startupAdsJob: Job? = null
    private var lastTop10PageKey: String? = null
    private var prefs: com.cinematixapp.app.PreferencesManager? = null

    private val startupAdsQueue = mutableListOf<com.cinematixapp.app.data.StartupAd>()

    companion object {
        // اسم ملف التحديث في مجلد التطبيق الخاص
        private const val UPDATE_APK_NAME = "Cinematix_Update.apk"

        private val sessionTop10Cache = java.util.concurrent.ConcurrentHashMap<String, List<Content>>()
        private val _currentPlaybackData = MutableStateFlow<PlaybackSessionData?>(null)
        val currentPlaybackData: StateFlow<PlaybackSessionData?> = _currentPlaybackData.asStateFlow()
    }

    fun setPlaybackData(data: PlaybackSessionData) {
        _currentPlaybackData.value = data
    }

    fun clearPlaybackData() {
        _currentPlaybackData.value = null
    }

    private val _selectedSectionItems = MutableStateFlow<List<Content>>(emptyList())
    val selectedSectionItems: StateFlow<List<Content>> = _selectedSectionItems.asStateFlow()

    fun setSelectedSectionItems(items: List<Content>) {
        _selectedSectionItems.value = items
    }

    fun setPreferencesManager(preferencesManager: com.cinematixapp.app.PreferencesManager) {
        if (this.prefs != null) return
        this.prefs = preferencesManager
        viewModelScope.launch {
            // Start immediately
            combine(
                preferencesManager.isAdminFlow,
                preferencesManager.userIdFlow,
                preferencesManager.userNameFlow,
                preferencesManager.fcmTokenFlow
            ) { admin, userId, userName, token ->
                _isAdmin.value = admin
                _userId.value = userId
                _userNameFlow.value = userName
                _fcmToken.value = token
            }.collect()
        }

        viewModelScope.launch {
            delay(1000)
            checkAndQueueStartupAds()
        }

        viewModelScope.launch {
            preferencesManager.watchHistoryFlow.collect { history ->
                _watchHistory.value = history
            }
        }

        viewModelScope.launch {
            repository.getMaintenanceConfigFlow().collect { config ->
                _maintenanceConfig.value = config
            }
        }

        viewModelScope.launch {
            repository.catalogFailedFlow().collect { failed ->
                _catalogFailed.value = failed
            }
        }

        viewModelScope.launch {
            repository.catalogEmptyFlow().collect { empty ->
                _catalogEmpty.value = empty
            }
        }
    }

    private val _heroState = MutableStateFlow<UiState>(UiState.Loading)
    val heroState: StateFlow<UiState> = _heroState.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    /** فشل التحميل بلا نسخة على الجهاز: الواجهة تُبدّل الهيكل برسالة وزر. */
    private val _catalogFailed = MutableStateFlow(false)
    val catalogFailed: StateFlow<Boolean> = _catalogFailed.asStateFlow()

    /**
     * الطلب نجح والكتالوج فارغ: ليست حالة تحميل بل حالة «لا محتوى منشور».
     * بلا هذا يبقى الهيكل العظمي بلا نهاية لأن الفشل لم يقع ولا شيء وصل.
     */
    private val _catalogEmpty = MutableStateFlow(false)
    val catalogEmpty: StateFlow<Boolean> = _catalogEmpty.asStateFlow()

    var showUpdateUI by mutableStateOf(false)
    var isForceUpdate by mutableStateOf(false)
    /** أُغلق شاشة التحديث يدوياً: التحديث الاختياري لا يحبس التطبيق */
    var updateDismissed by mutableStateOf(false)

    // الإصدار الذي أُغلق عرضه. الإغلاق يخصّ نسخةً بعينها: إعادة الفحص عند
    // كل عودة للتطبيق كانت ستُعيد الشاشة التي أغلقها للتو
    private var dismissedVersionCode = -1

    fun dismissUpdate() {
        // الإجباري لا يُغلق. والاختياري يُغلق حتى نهاية الجلسة أو حتى ينزل إصدار
        if (!isForceUpdate) {
            updateDismissed = true
            dismissedVersionCode = updateVersionCodeSeen
        }
    }

    /** رقم الإصدار المنشور كما قرأه آخر فحص، لإغلاق العرض عليه لا على غيره. */
    private var updateVersionCodeSeen = -1
    var updateUrl by mutableStateOf("")
    var isDownloading by mutableStateOf(false)
    var isDownloadComplete by mutableStateOf(false)
    var downloadProgress by mutableStateOf(0f)
    var downloadSizeInfo by mutableStateOf("")
    // معرّف نص لا نص: الطبقة لا تعرف لغة التطبيق
    var updateErrorRes by mutableStateOf<Int?>(null)

    /** اسم الإصدار المنشور، لعرضه في شاشة التحديث */
    var updateVersionName by mutableStateOf("")

    /**
     * فحص التحديث: صفّ `app_release` في Supabase أولاً، والمقارنة برقم البناء.
     * Firebase Remote Config يبقى احتياطاً حين لا صفّ بعد، فلا تتعطّل الميزة
     * بين نشر الكود وملء الصف.
     */
    fun checkForAppUpdate(context: Context, currentAppVersion: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val release = runCatching {
                com.cinematixapp.app.data.AppReleaseRepository.fetch(context)
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (release != null) {
                    val current = com.cinematixapp.app.BuildConfig.VERSION_CODE
                    updateUrl = if (release.apkUrl.startsWith("https://", ignoreCase = true)) {
                        release.apkUrl
                    } else {
                        ""
                    }
                    updateVersionName = release.versionName
                    updateVersionCodeSeen = release.versionCode
                    isForceUpdate = release.isForced(current)
                    showUpdateUI = release.isUpdateAvailable(current)
                    // إغلاق سابق يخصّ إصداراً آخر: الشاشة تعود لأن هناك جديداً.
                    // نفس الإصدار: يبقى مغلقاً، وإلا عاد بعد كل عودة للتطبيق
                    if (release.versionCode != dismissedVersionCode) updateDismissed = false
                    return@withContext
                }
                legacyRemoteConfigUpdate(currentAppVersion)
            }
        }
    }

    private fun legacyRemoteConfigUpdate(currentAppVersion: String) {
        val remoteConfig = Firebase.remoteConfig
        remoteConfig.setConfigSettingsAsync(remoteConfigSettings { minimumFetchIntervalInSeconds = 3600 })
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val latestVer = remoteConfig.getString("latest_app_version")
                isForceUpdate = remoteConfig.getBoolean("is_force_update")
                val rawUrl = remoteConfig.getString("apk_direct_url")
                // التحديث من رابط خارجي: نقبل https فقط، فالتنزيل فوق http
                // قابل للاستبدال في الطريق ولا نثبّت ملفاً جاء من غير قناة مشفّرة
                updateUrl = if (rawUrl.startsWith("https://", ignoreCase = true)) {
                    rawUrl
                } else {
                    if (rawUrl.isNotEmpty()) android.util.Log.e("HomeViewModel", "Refusing non-https update url")
                    ""
                }
                if (VersionUtils.isUpdateAvailable(currentAppVersion, latestVer)) showUpdateUI = true
            }
        }
    }

    fun startApkDownload(context: Context, url: String) {
        updateErrorRes = null
        if (url.isEmpty()) {
            updateErrorRes = R.string.update_invalid_url
            return
        }
        if (!url.startsWith("https://", ignoreCase = true)) {
            updateErrorRes = R.string.update_url_not_https
            return
        }
        if (isDownloadComplete) { installApkManually(context); return }
        isDownloading = true
        try {
            // مجلد التطبيق الخاص لا مجلد التنزيلات العام: على أندرويد 11+
            // لا نستطيع قراءة الملف العام لنفحص توقيعه، وهنا نقرأه دائماً
            val request = DownloadManager.Request(Uri.parse(url))
                .setDestinationInExternalFilesDir(
                    context, Environment.DIRECTORY_DOWNLOADS, UPDATE_APK_NAME
                )
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val id = downloadManager.enqueue(request)
            monitorDownloadProgress(context, id)
        } catch (_: Exception) { isDownloading = false }
    }

    private fun monitorDownloadProgress(context: Context, id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            var downloading = true
            while (downloading) {
                val cursor = dm.query(DownloadManager.Query().setFilterById(id))
                if (cursor.moveToFirst()) {
                    val bytes = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    if (status == DownloadManager.STATUS_SUCCESSFUL) { downloading = false; isDownloadComplete = true; isDownloading = false }
                    else if (status == DownloadManager.STATUS_FAILED) { downloading = false; isDownloading = false }
                    if (total > 0) downloadProgress = bytes.toFloat() / total
                }
                cursor.close()
                delay(500)
            }
        }
    }

    private fun installApkManually(context: Context) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        if (dir == null) {
            isDownloadComplete = false
            return
        }
        val file = File(dir, UPDATE_APK_NAME)
        if (!file.exists()) {
            isDownloadComplete = false
            return
        }
        // لا نعرض مثبّت الحزمة إلا لملف موقّع بنفس مفتاح النسخة المثبتة،
        // وإلا صار أي ملف يُكتب في مجلد التنزيلات باب تثبيت
        if (!hasSameSignatureAsInstalled(context, file)) {
            android.util.Log.e("HomeViewModel", "Update APK signature mismatch, refusing install")
            updateErrorRes = R.string.update_not_signed
            isDownloadComplete = false
            file.delete()
            return
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    /**
     * الملف ليس تحديثاً لمجرد أنه APK: يجب أن يكون حزمتنا، بنفس مفتاح التوقيع،
     * وبرقم إصدار أعلى من المثبَّت. غير ذلك لا يُعرض المثبّت أصلاً.
     */
    @Suppress("DEPRECATION")
    private fun hasSameSignatureAsInstalled(context: Context, apk: File): Boolean {
        return try {
            val pm = context.packageManager
            val installedInfo = pm.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.GET_SIGNATURES
            )
            val archiveInfo = pm.getPackageArchiveInfo(
                apk.absolutePath,
                android.content.pm.PackageManager.GET_SIGNATURES
            )

            if (archiveInfo == null || archiveInfo.packageName != context.packageName) {
                android.util.Log.e("HomeViewModel", "Archive is not this package")
                return false
            }
            val installedCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(installedInfo)
            val archiveCode = androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(archiveInfo)
            if (archiveCode <= installedCode) {
                android.util.Log.e(
                    "HomeViewModel",
                    "Archive version $archiveCode is not newer than installed $installedCode"
                )
                return false
            }

            val installed = installedInfo.signatures?.firstOrNull()?.toCharsString()
            val candidate = archiveInfo.signatures?.firstOrNull()?.toCharsString()
            installed != null && candidate != null && installed == candidate
        } catch (e: Exception) {
            android.util.Log.e("HomeViewModel", "Signature check failed: ${e.message}")
            false
        }
    }

    /** كتالوج من القرص بلا مستمع حي: تعرضه الواجهة كتنبيه */
    val catalogStale: StateFlow<Boolean> = repository.catalogStaleFlow()

    /** إعادة المحاولة من شريط «تعذّر تحديث المحتوى». */
    fun retryCatalog() = repository.retryCatalog()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _maintenanceConfig = MutableStateFlow<com.cinematixapp.app.data.MaintenanceConfig?>(null)
    val maintenanceConfig: StateFlow<com.cinematixapp.app.data.MaintenanceConfig?> = _maintenanceConfig.asStateFlow()

    private val _pageKey = MutableStateFlow("home")
    val pageKey: StateFlow<String> = _pageKey

    /**
     * سحب للتحديث جارٍ. الشاشة تعرض هيكلها العظمي بدل الصفحة القديمة حتى
     * تُركَّب الجديدة، ثم تُرسم مرة واحدة. يُطفأ عند انتهاء العمل نفسه أو
     * إلغائه (سقف الثواني في الشاشة)، لا بعد مؤقّت منفصل.
     */
    private val _isPageRefreshing = MutableStateFlow(false)
    val isPageRefreshing: StateFlow<Boolean> = _isPageRefreshing.asStateFlow()

    private val _top10State = MutableStateFlow<List<Content>>(emptyList())
    val top10State: StateFlow<List<Content>> = _top10State.asStateFlow()

    /** تاب الأفلام أو المسلسلات داخل ملف طفل: يحكم نوع الصفوف، أو null */
    private val _kidsScope = MutableStateFlow<String?>(null)
    private val _dynamicSections = MutableStateFlow<List<com.cinematixapp.app.data.ResolvedCarousel>>(emptyList())
    val dynamicSections: StateFlow<List<com.cinematixapp.app.data.ResolvedCarousel>> = _dynamicSections.asStateFlow()

    private val _isDynamicLoading = MutableStateFlow(true)
    val isDynamicLoading: StateFlow<Boolean> = combine(
        _isDynamicLoading,
        _dynamicSections,
        _heroState
    ) { loading, sections, heroState ->
        val isHeroLoading = heroState is UiState.Loading
        if (sections.isEmpty()) {
            // الأقسام الفارغة ليست تحميلاً دائماً: كانت تُقرأ هكذا، فمن
            // انتهى طلبه بلا أقسام بقي على الهيكل العظمي حتى يعيد تركيب
            // الشاشة. الراية تُقرأ من الطلب نفسه، والفراغ بعده جواب
            loading
        } else {
            // صفوفٌ موجودة لا تصير هيكلاً لأن الهيرو يعيد التحميل: كان
            // `isHeroLoading` يمسح الشاشة كلها، فإذا تعلّق طلب الهيرو بقي
            // الهيكل أبداً حتى تُغادر الشاشة وتعود — وهو ما رآه بعد العودة
            // من الخلفية. الهيرو له مكانه الفارغ، والقائمة تبقى
            loading || (isHeroLoading && sections.isEmpty() && !_isOffline.value)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _currentStartupAd = MutableStateFlow<com.cinematixapp.app.data.StartupAd?>(null)
    val currentStartupAd: StateFlow<com.cinematixapp.app.data.StartupAd?> = _currentStartupAd.asStateFlow()

    private val _watchHistory = MutableStateFlow<List<com.cinematixapp.app.data.PlaybackProgress>>(emptyList())
    val watchHistory: StateFlow<List<com.cinematixapp.app.data.PlaybackProgress>> = _watchHistory.asStateFlow()

    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()

    private val _userNameFlow = MutableStateFlow<String?>(null)
    val userNameFlow: StateFlow<String?> = _userNameFlow.asStateFlow()

    private val _fcmToken = MutableStateFlow<String?>(null)
    val fcmToken: StateFlow<String?> = _fcmToken.asStateFlow()

    fun loadWatchHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val history = prefs?.getWatchHistory() ?: emptyList()
            _watchHistory.value = history
        }
    }

    fun removeFromWatchHistory(contentId: String) {
        prefs?.removeFromWatchHistory(contentId)
        loadWatchHistory()
    }

    fun fetchContentById(id: String, onResult: (Content?) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            // بلا try/catch كان أي فشل قراءة يقتل التطبيق من خيط خلفي
            val content = runCatching {
                var found = repository.fetchContentById(id, isAdmin.value)
                if (found == null) {
                    val ep = repository.fetchEpisodeById(id, isAdmin.value)
                    if (ep != null) found = repository.fetchContentById(ep.safeSeriesId, isAdmin.value)
                }
                found
            }.getOrNull()
            withContext(Dispatchers.Main) { onResult(content) }
        }
    }

    fun prioritizePage(requestedPage: String) {
        // ملف الأطفال: نفس التطبيق ونفس الشاشة، لكن الصفوف هي صفوف صفحة
        // الأطفال لا صفوف البالغين منقّاة. رمضان يبقى صفحته ويُرشَّح محتواه
        // في مكان آخر، فلا يُحوَّل هنا
        val kidsMode = com.cinematixapp.app.data.ContentRepository.getInstance().kidsOnlyFlow.value
        val pageKey = if (requestedPage != "ramadan" && kidsMode) "kids" else requestedPage
        // التاب نفسه يحكم النوع: في الأفلام لا يظهر صف مسلسلات، وفي المسلسلات
        // لا يظهر صف أفلام. كانت التابات الثلاثة تعرض صفوف صفحة الأطفال كلها
        val scope = if (kidsMode && (requestedPage == "movies" || requestedPage == "series")) {
            requestedPage
        } else null
        val isNewPage = _pageKey.value != pageKey || _kidsScope.value != scope

        // Check if observers are already active for THIS page
        val observersAlreadyActive = heroObserveJob?.isActive == true && dynamicSectionsJob?.isActive == true

        if (!isNewPage && _isReady.value && observersAlreadyActive) return

        _pageKey.value = pageKey // Set immediately
        if (_kidsScope.value != scope) {
            // الصفوف المعروضة الآن تُرشَّح فوراً، فلا تبقى صفوف النوع الآخر
            // على الشاشة حتى يصل أول نتيجة من المستمع الجديد
            _kidsScope.value = scope
            _dynamicSections.value = scopeToKidsTab(_dynamicSections.value, scope)
        }
        GlobalPriorityManager.setActiveScreen(pageKey)

        // تحسين: استئناف أحدث حالة سابقة متواجدة في الذاكرة لمنع الشاشة البيضاء أو إعادة جلب البيانات عند العودة
        if (isNewPage && !_isReady.value && _heroState.value !is UiState.Success && _dynamicSections.value.isEmpty()) {
            _heroState.value = UiState.Loading
            _isDynamicLoading.value = true
        }

        prioritizeJob?.cancel()
        prioritizeJob = viewModelScope.launch {
            heroObserveJob?.cancel()
            top10ObserveJob?.cancel()
            dynamicSectionsJob?.cancel()

            if (_pageKey.value != pageKey) return@launch

            observeHero(pageKey)
            observeTop10(pageKey)
            observeDynamicSections(pageKey)
            if (pageKey == "home") loadWatchHistory()
        }
    }

    /**
     * صفوف التاب في ملف طفل: الأفلام تحمل الأفلام وحدها، والمسلسلات المسلسلات
     * وحدها — وكذلك «أحدث الإضافات» في كل تاب، لأن الترشيح على العناصر نفسها.
     * الصف الذي يفرغ بعد ذلك يُسقط عند الاستلام لا يُرسم رفاً فارغاً.
     */
    private fun scopeToKidsTab(
        sections: List<com.cinematixapp.app.data.ResolvedCarousel>,
        scope: String?
    ): List<com.cinematixapp.app.data.ResolvedCarousel> {
        if (scope == null) return sections
        val wantSeries = scope == "series"
        // الصف لا يُحذف حين يفرغ في هذا التاب: مكانه محفوظ، ويرسم فارغاً
        return sections.map { section ->
            val items = section.items.filter { if (wantSeries) it.isEpisodic else !it.isEpisodic }
            section.copy(items = items)
        }
    }

    private fun observeDynamicSections(pageKey: String) {
        dynamicSectionsJob?.cancel()
        if (_dynamicSections.value.isEmpty()) {
            _isDynamicLoading.value = true
        }
        dynamicSectionsJob = viewModelScope.launch(Dispatchers.IO) {
            repository.getHomeSectionsFlow(pageKey, isAdmin.value)
                // الحمّل لا يبقى بعد نهاية الطلب: فراغاً كان أو فشلاً
                .asLoad(timeoutMs = LOAD_FIRST_RESULT_TIMEOUT_MS, firstTimeoutMs = LOAD_COLD_START_TIMEOUT_MS)
                .collect { load ->
                    when (load) {
                        is Load.Content -> {
                            val sections = load.data
                            val lastSavedMax = prefs?.getLastCacheMaxUpdatedAt() ?: 0L
                            val currentMax = sections.flatMap { it.items }
                                .maxOfOrNull { it.maxUpdatedOrCreatedAt } ?: 0L
                            if (currentMax > lastSavedMax) {
                                prefs?.saveLastCacheMaxUpdatedAt(currentMax)
                            }
                            // المجموعة كاملة وبترتيبها من أول انبعاث: الصف
                            // الفارغ يبقى في مكانه ولا يُحذف، فلا يتغيّر
                            // الترتيب حين تصل عناصره
                            _dynamicSections.value =
                                scopeToKidsTab(sections, _kidsScope.value)
                            _isDynamicLoading.value = false
                        }
                        is Load.Empty, is Load.Failed -> _isDynamicLoading.value = false
                        is Load.Loading -> Unit
                    }
                }
        }
    }

    /**
     * الشاشة غادرت: لا مستمعات تعمل من أجل لا أحد. الرئيسية مربوطة بالنشاط،
     * فمهامها كانت تبقى شغالة بعد مغادرة التاب وتستهلك قراءات بلا مستهلك.
     */
    fun stopPage() {
        prioritizeJob?.cancel(); prioritizeJob = null
        heroObserveJob?.cancel(); heroObserveJob = null
        top10ObserveJob?.cancel(); top10ObserveJob = null
        dynamicSectionsJob?.cancel(); dynamicSectionsJob = null
    }

    fun observeHero(pageKey: String = "home") {
        heroObserveJob?.cancel()
        heroObserveJob = viewModelScope.launch(Dispatchers.IO) {
            // لا نطمس Empty ولا Success بحالة تحميل عند العودة للشاشة
            if (_heroState.value !is UiState.Success && _heroState.value !is UiState.Empty) {
                _heroState.value = UiState.Loading
            }

            try {
                // ملف الطفل: هيرو التاب من نوعه. التاب يحكم النوع، فلا يظهر
                // هيرو مسلسل فوق تاب أفلام. البالغون كما كانوا: null
                val scopeEpisodic = when (_kidsScope.value) {
                    "movies" -> false
                    "series" -> true
                    else -> null
                }
                repository.getHeroContentFlow(pageKey, isAdmin.value, scopeEpisodic)
                    // حالة نهائية مضمونة: محتوى أو فراغ أو فشل، ولا هيكل عائم
                    .asLoad(timeoutMs = LOAD_FIRST_RESULT_TIMEOUT_MS, firstTimeoutMs = LOAD_COLD_START_TIMEOUT_MS)
                    .collect { load ->
                        when (load) {
                            is Load.Content -> {
                                val items = load.data
                                val lastSavedMax = prefs?.getLastCacheMaxUpdatedAt() ?: 0L
                                val currentMax = items.maxOfOrNull { it.maxUpdatedOrCreatedAt } ?: 0L
                                if (currentMax > lastSavedMax) {
                                    prefs?.saveLastCacheMaxUpdatedAt(currentMax)
                                }
                                preloadHeroImages(items)
                                _catalogEmpty.value = false
                                _heroState.value = UiState.Success(items)
                                _isReady.value = true
                            }
                            is Load.Empty -> _heroState.value = UiState.Empty
                            is Load.Failed -> _heroState.value = UiState.Error(load.message, load.messageRes)
                            is Load.Loading -> _heroState.value = UiState.Loading
                        }
                    }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                android.util.Log.e("HomeViewModel", "Hero stream error: ${e.message}")
                if (_heroState.value is UiState.Loading) {
                    // جملة مكتوبة دائماً: نص الاستثناء يبقى في السجل
                    _heroState.value = UiState.Error(
                        "",
                        messageRes = R.string.home_load_failed_title
                    )
                }
            }
        }
    }

    /**
     * رابط التسخين المسبق: ملفوف بعرض الشريحة نفسها حتى يصيب الكاش الذي
     * ستقرأه البطاقة. لو لفّ كل طلب بعرضه الخاص لنزّلت البطاقة صورتها مرة ثانية.
     */
    private fun prefetchUrl(url: String, width: Int): String = ImageUrls.resolve(url, width) ?: url

    private fun preloadHeroImages(items: List<Content>) {
        val context = prefs?.getContext() ?: return
        // الهيرو بعرض الشاشة نفسه: الطلب والتسخين يقعان في دلو العرض ذاته على
        // أي جهاز، بدل ثابت قد يخالف ما تحسبه الشريحة
        val dm = context.resources.displayMetrics
        val heroWidth = (context.resources.configuration.screenWidthDp * dm.density).toInt()
        viewModelScope.launch(Dispatchers.IO) {
            items.take(3).forEach { content ->
                val backdropUrl = prefetchUrl(
                    ImageUtils.optimizeHeroUrl(content.displayBackdrop),
                    heroWidth
                )
                if (backdropUrl.isNotEmpty()) {
                    val request = coil.request.ImageRequest.Builder(context)
                        .data(backdropUrl)
                        .precision(coil.size.Precision.INEXACT)
                        .build()
                    coil.Coil.imageLoader(context).enqueue(request)
                }
                if (content.isLogoEnabled && content.logoUrl.isNotEmpty()) {
                    val logoRequest = coil.request.ImageRequest.Builder(context)
                        .data(prefetchUrl(content.logoUrl, ImageUrls.WIDTH_LOGO))
                        .precision(coil.size.Precision.INEXACT)
                        .build()
                    coil.Coil.imageLoader(context).enqueue(logoRequest)
                }
            }
        }
    }

    private fun observeTop10(pageKey: String) {
        sessionTop10Cache[pageKey]?.let { _top10State.value = it }
        if (lastTop10PageKey == pageKey && top10ObserveJob?.isActive == true) return
        lastTop10PageKey = pageKey
        top10ObserveJob?.cancel()
        top10ObserveJob = viewModelScope.launch(Dispatchers.IO) {
            repository.getTop10Flow(pageKey, pageKey == "kids", isAdmin.value).collectLatest { wrapper ->
                val items = wrapper.data

                if (items.isNotEmpty()) {
                    sessionTop10Cache[pageKey] = items
                    _top10State.value = items
                } else {
                    // أُوقف من البانل: تُمسح النسخة المحفوظة أيضاً، وإلا بقي
                    // القسم معروضاً من الكاش بعد إيقافه
                    sessionTop10Cache.remove(pageKey)
                    _top10State.value = emptyList()
                }
            }
        }
    }

    fun checkConnectivity(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(active)
        val offline = caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        _isOffline.value = offline
    }

    fun prefetchAll(context: Context? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            launch { prefs?.performPeriodicCleanup() }

            context?.let { checkConnectivity(it) }

            if (!_isOffline.value) {
                prioritizePage("home")
            }
        }
    }

    fun cancelAllJobs() {
        prioritizeJob?.cancel()
        heroObserveJob?.cancel()
        top10ObserveJob?.cancel()
        dynamicSectionsJob?.cancel()
        startupAdsJob?.cancel()
    }

    fun refreshContent() {
        viewModelScope.launch { refreshContentAndWait() }
    }

    /**
     * النسخة التي تُنتظر: مؤشر السحب يُطفأ عند انتهاء العمل فعلاً، لا بعد مؤقّت.
     * المؤقّت القديم (٢٫٥ ثانية) كان يُبقي المؤشر دائراً بعد أن يصل المحتوى،
     * ويُخفيه قبل أن ينتهي الطلب حين يتأخر.
     */
    suspend fun refreshContentAndWait() {
        _isPageRefreshing.value = true
        try {
            // الأقسام لا تُمسح عند السحب: مسحها كان يجعل أول ما يُنشر بعد
            // الريفريش صفوفاً قياسية بلا صفوف اللوحة، ثم تعود اللوحة بعدها.
            // آخر صفحة مكتملة تبقى في الذاكرة حتى تُستبدل بالجديدة مرة واحدة
            repository.clearCache(keepSections = true)
            lastTop10PageKey = null
            // الريفريش القصد لا يُشبع من النسخة المحفوظة: طلب كتالوج جديد فعلياً.
            // كان الريفريش يعيد قراءة الأقسام والهيرو فقط، فالكتالوج نفسه يبقى
            // كما هو — وهو ما جعل «سحبت ولا تغيّر شيء» يبدو عطلاً
            repository.retryCatalog()
            prioritizePage(_pageKey.value)
            checkAndQueueStartupAds()
            // Force server fetch on manual refresh
            fetchFreshHomeData(force = true)
        } finally {
            // الهيكل العظمي ينطفئ مع نهاية العمل نفسه: وصول الصفحة، أو فشلها،
            // أو إلغاء الطلب بسقف الثواني — ولا يبقى على الشاشة أبداً
            _isPageRefreshing.value = false
        }
    }

    fun checkAndQueueStartupAds() {
        if (startupAdsJob?.isActive == true) return
        startupAdsJob = viewModelScope.launch(Dispatchers.IO) {
            repository.getStartupAdsFlow().collect { ads ->
                val seen = prefs?.getSeenStartupAds() ?: emptySet()
                val active = ads.filter { it.isActive && !seen.contains(it.id) }
                synchronized(startupAdsQueue) {
                    startupAdsQueue.clear()
                    startupAdsQueue.addAll(active)
                    if (_currentStartupAd.value == null && startupAdsQueue.isNotEmpty()) {
                        _currentStartupAd.value = startupAdsQueue.removeAt(0)
                    }
                }
            }
        }
    }

    fun dismissStartupAd(ad: StartupAd) {
        prefs?.markStartupAdAsSeen(ad.id)
        _currentStartupAd.value = null
        synchronized(startupAdsQueue) {
            if (startupAdsQueue.isNotEmpty()) _currentStartupAd.value = startupAdsQueue.removeAt(0)
        }
    }

    // التعديل: نقل عملية الإضافة والحذف إلى الخلفية (Dispatchers.IO)
    fun toggleMyList(content: Content) {
        WatchlistSync.toggle(viewModelScope, repository, prefs, content)
    }

    fun syncFcmToken(userId: String, token: String) {
        viewModelScope.launch(Dispatchers.IO) {
            // النتيجة كانت تُهمل: كتابة مرفوضة تعني جهازاً غير مسجَّل، وكان ذلك
            // يمرّ صامتاً فلا يُعرف أن الإرسال إلى جهاز بعينه لا يمكن أن يصل
            val result = repository.syncFcmToken(userId, token)
            if (result.isSuccess) {
                android.util.Log.d("HomeViewModel", "FCM token registered for this account")
            } else {
                android.util.Log.w(
                    "HomeViewModel",
                    "FCM token registration failed: ${result.exceptionOrNull()?.message}"
                )
            }
        }
    }

    fun retryConnection(context: Context) {
        viewModelScope.launch {
            _isOffline.value = false
            delay(500)
            prefetchAll(context)
        }
    }

    fun isInMyList(contentId: String): Boolean = prefs?.isInMyList(contentId) ?: false
    fun hasProgress(content: Content): Boolean =
        if (content.isEpisodic) prefs?.hasProgressForSeries(content.safeId) == true
        else prefs?.getProgressForContent(content.safeId) != null

    suspend fun fetchFreshHomeData(force: Boolean = false) {
        // الصفحة التي تُعرض الآن، لا «home» حرفياً: الشاشات الأربع تتشارك
        // هذا الـViewModel، وكان الريفريش على الأفلام أو المسلسلات يجلب صفوف
        // الرئيسية ويكتبها في الحالة المشتركة، فتظهر صفوف الرئيسية على شاشة
        // أخرى لثانية ثم تُستبدل بصفوفها. الريفريش يخص صفحته وحدها
        val pageKey = _pageKey.value
        val lastFetch = prefs?.getLastHomeFetchTime() ?: 0L
        val now = System.currentTimeMillis()
        val ttl = 30 * 60 * 1000L // 30 minutes TTL for auto-fetch on startup

        // Skip if recent fetch AND we already have some data in state
        // This prevents double-fetching on every app open
        if (!force && (now - lastFetch < ttl)) {
            // If we have data, we can skip. If we don't have data, it means it's a cold start
            // and the real-time listeners will handle it from cache anyway.
            if (_heroState.value is UiState.Success || _dynamicSections.value.isNotEmpty()) {
                android.util.Log.d("HomeViewModel", "Smart Cache: Skipping server fetch (TTL not expired).")
                return
            }

            // If state is empty but TTL not expired, wait a bit for real-time listeners to emit from cache
            delay(500)
            if (_heroState.value is UiState.Success || _dynamicSections.value.isNotEmpty()) {
                android.util.Log.d("HomeViewModel", "Smart Cache: Real-time listener populated state from cache. Skipping server fetch.")
                return
            }
        }

        android.util.Log.d("HomeViewModel", "Smart Cache: Fetching fresh data from SERVER...")
        try {
            val admin = prefs?.isAdminFlow?.first() ?: false
            _isAdmin.value = admin

            coroutineScope {
                // Fetch all content FIRST as it's the dependency for others
                val allContent = repository.fetchAllContentFromServer()
                
                if (allContent.isEmpty() && !_isOffline.value) {
                    android.util.Log.e("HomeViewModel", "Server fetch returned empty content (Network issue?)")
                    return@coroutineScope
                }

                // Now launch specific fetches concurrently
                val pinnedTask = async { repository.fetchPinnedDocumentFromServer() }
                val siteTask = async { repository.fetchTop10DocumentFromServer() }
                val sectionsTask = async { repository.fetchHomeSectionsFromServer(pageKey) }

                // Process pinned (Hero) as soon as it's ready
                launch {
                    val pinnedDoc = pinnedTask.await()

                    val heroItemsConfig = pinnedDoc?.getItemsForPage(pageKey) ?: emptyList()
                    // طلب الهيرو انتهى بلا شيء: لا شريط يُنتظر، فلا هيكل عظمي
                    if (heroItemsConfig.isEmpty() && _heroState.value !is UiState.Success) {
                        _heroState.value = UiState.Success(emptyList())
                    }
                    if (heroItemsConfig.isNotEmpty() && allContent.isNotEmpty()) {
                        val heroItems = heroItemsConfig.mapNotNull { pinned ->
                            allContent.find { it.safeId == pinned.safeContentId }?.applyLatestSeasonData(pinned.bannerNote)
                        }
                        if (heroItems.isNotEmpty()) {
                            preloadHeroImages(heroItems)
                            _heroState.value = UiState.Success(heroItems)
                            _isReady.value = true
                        } else if (_heroState.value !is UiState.Success) {
                            // معرّفات الهيرو لم تُحلّ في هذه اللحظة: الطلب
                            // انتهى، فلا يجوز أن يبقى البطل «تحميلاً» أبداً —
                            // وهو ما كان يُبقي الشاشة كلها على الهيكل
                            _heroState.value = UiState.Success(emptyList())
                        }
                    } else if (_heroState.value !is UiState.Success) {
                        // لا كتالوج بعد أو لا إعدادات: نهاية معلومة لا انتظار
                        _heroState.value = UiState.Success(emptyList())
                    }
                }

                // Process site (Top 10) as soon as it's ready
                launch {
                    val top10Doc = siteTask.await()
                    // علم «أفضل 10» يُقرأ من إعدادات الموقع قبل بناء القسم. هذا
                    // المسار كان يبني القسم من وثيقة التوب 10 وحدها، فيظهر على
                    // الرئيسية رغم إيقافه من البانل — وهو ما رآه صاحب الحساب.
                    // غياب الإعداد أو تعذّر قراءته يعني الإخفاء، لا الظهور.
                    val top10Enabled = runCatching {
                        com.cinematixapp.app.data.remote.SupabaseSettings.site()
                            ?.isTop10EnabledForPage(pageKey) == true
                    }.getOrDefault(false)
                    if (!top10Enabled) {
                        sessionTop10Cache.remove(pageKey)
                        _top10State.value = emptyList()
                        return@launch
                    }
                    val top10Ids = top10Doc?.getItemsForPage(pageKey)?.map { it.safeContentId } ?: emptyList()
                    
                    if (top10Ids.isNotEmpty() && allContent.isNotEmpty()) {
                        val top10Items = top10Ids.mapNotNull { id ->
                            allContent.find { it.safeId == id }?.applyLatestSeasonData()
                        }
                        _top10State.value = top10Items
                    }
                }

                // Process home sections as soon as they are ready
                launch {
                    val sections = sectionsTask.await()
                    if (sections.isNotEmpty() && allContent.isNotEmpty()) {
                        // تركيب الصفحة كاملة في خطوة واحدة. هذا المسار كان
                        // يستدعي resolveCarouselsLocally بصفوف البانل وحدها،
                        // فينشر بعد السحب مجموعةً ناقصة (بلا «أحدث الإضافات»
                        // ومعها صفوف مخفية) ثم تصحّح نفسها بعد لحظة — وهو ما
                        // رآه. لا يُنشر إلا ما اكتمل بناؤه، مرة واحدة
                        val resolved = repository.assemblePageSections(
                            pageLocation = pageKey,
                            dynamicSections = sections,
                            allContent = allContent,
                            isAdmin = admin
                        )
                        if (resolved.isNotEmpty()) {
                            _dynamicSections.value = scopeToKidsTab(resolved, _kidsScope.value)
                            _isDynamicLoading.value = false
                        }
                    }
                }
            }
            
            prefs?.saveLastHomeFetchTime(System.currentTimeMillis())
            android.util.Log.d("HomeViewModel", "Finished incremental fetchFreshHomeData from SERVER")
            
        } catch (e: Exception) {
            android.util.Log.e("HomeViewModel", "Error in fetchFreshHomeData: ${e.message}")
        }
    }
}