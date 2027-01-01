package com.cinematixapp.app.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.R
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.DownloadsRepository
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.data.EpisodePlaybackGate
import com.cinematixapp.app.data.PlaybackProgress
import com.cinematixapp.app.data.Server
import com.cinematixapp.app.data.remote.PlayEndpoint
import com.cinematixapp.app.ui.home.HomeViewModel
import com.cinematixapp.app.ui.home.PlaybackSessionData
import com.cinematixapp.app.utils.GlobalPriorityManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.cinematixapp.app.util.num

sealed class PlayerUiState {
    object Idle : PlayerUiState()
    object Loading : PlayerUiState()

    /**
     * سُلِّم العمل إلى مشغّل آخر (تريلر يوتيوب في TrailerPlayerActivity).
     * ليست حالة انتظار: لا دوّار ولا ملصق، والشاشة تُغلق بمجرّد أن يفتح المشغّل
     * الآخر. بقاء «قيد التحضير» هنا هو ما جعل الرجوع من الفيديو يعطي ملصقاً
     * ودوّاراً بلا نهاية — الحالة كانت تُدخل عند الفتح وتُرى عند الخروج.
     */
    object External : PlayerUiState()
    data class Success(
        val contentId: String,
        val videoUrl: String,
        val title: String,
        val subtitle: String,
        val poster: String = "",
        val backdrop: String = "",
        val logoUrl: String = "",
        val type: String = "movie",
        val isExternal: Boolean = false,
        val badgeText: String = "",
        val isLastEpisode: Boolean = false,
        val initialPosition: Long = 0L,
        val initialDuration: Long = 0L,
        val initialQuality: Int? = null,
        val episodeInfo: String? = null,
        val seasonNumber: Int = 0,
        val episodeNumber: Int = 0,
        val categories: List<String> = emptyList(),
        val note: String = "",
        val allCategories: List<String> = emptyList(),
        val episodes: List<Episode> = emptyList(),
        val currentEpisode: Episode? = null,
        val servers: List<Server> = emptyList(),
        val headers: Map<String, String> = emptyMap(),
        // معرّفات النصوص: الطبقة لا تعرف لغة التطبيق، فالشاشة هي التي تُحلّها
        val titleRes: Int? = null,
        val subtitleRes: Int? = null,
        val subtitleArgs: List<Any> = emptyList()
    ) : PlayerUiState()
    data class Error(
        val message: String,
        val cause: String? = null,
        val messageRes: Int? = null
    ) : PlayerUiState()
}

@SuppressLint("StaticFieldLeak") // تم السماح بها لأننا نستخدم Application Context فقط
/**
 * حدّ إنتاج الحلقة: محاولتان بفاصل قصير. الحدّ موجود لأن إعادة المحاولة كانت
 * مفتوحة المدى: كل فشل يجرّ محاولة أخرى، وكل محاولة فرصة لحلقة أخرى تُشغَّل.
 */
private const val EPISODE_RESOLVE_ATTEMPTS = 2
private const val EPISODE_RESOLVE_RETRY_MS = 400L

class PlayerViewModel : ViewModel() {

    private companion object {
        const val PREP_SECONDS = 15
    }
    private val repository: ContentDataSource = DataSource.get()
    private var prefs: PreferencesManager? = null
    private var appContext: Context? = null

    private val _uiState = MutableStateFlow<PlayerUiState>(PlayerUiState.Idle)

    /**
     * عدّاد التحضير، مملوكاً للجلسة لا للتكوين.
     *
     * كان العدّاد `remember` داخل الشاشة ومفتاحه راية «الفيديو جاهز»، فأي
     * تغيّر فيها — أو إعادة تكوين للشاشة — يعيده إلى 15 من منتصف الطريق:
     * يُرى 8 ثم يقفز إلى 15. الجلسة هي ما يجب أن يملك العدّاد: يُصفَّر عند
     * تغيّر العمل أو الرابط أو إعادة محاولة، ولا يُصفَّر لغيرهما.
     */
    private val _prepSeconds = MutableStateFlow(PREP_SECONDS)
    val prepSeconds: StateFlow<Int> = _prepSeconds.asStateFlow()
    private val _prepProgress = MutableStateFlow(1f)
    val prepProgress: StateFlow<Float> = _prepProgress.asStateFlow()
    private var prepSession: String? = null
    private var prepJob: Job? = null

    /** يبدأ العدّاد لجلسة جديدة فقط. نفس الجلسة لا تعيده إلى البداية. */
    fun startPrepCountdown(session: String) {
        if (prepSession == session && prepJob?.isActive == true) return
        prepSession = session
        prepJob?.cancel()
        _prepSeconds.value = PREP_SECONDS
        _prepProgress.value = 1f
        // العدّاد كان ينبض كل ١٠٠ مللي على الخيط الرئيسي: ١٥٠ إعادة رسم
        // لشجرة المشغّل كاملة في نافذة التحضير، تتقاطع مع تركيب المشغّل وربط
        // المصدر فتتجمد الشاشة لحظة عند الثانية ١٣-١٤. الآن ينبض على خيط
        // خلفي، وينشر عند تغيّر الثانية وحدها، فتصير ١٥ نشرة بدل ١٥٠
        prepJob = viewModelScope.launch(Dispatchers.Default) {
            // الوقت من الساعة لا من عدّ النبضات: نبضة متأخرة كانت تُطيل العدّ
            // على جهاز مشغول فيبقى المستخدم ينتظر ثوانيَ لا وجود لها
            val started = android.os.SystemClock.elapsedRealtime()
            var lastShown = -1
            while (true) {
                delay(200)
                val elapsed = (android.os.SystemClock.elapsedRealtime() - started).toInt()
                val left = (PREP_SECONDS * 1000 - elapsed).coerceAtLeast(0)
                val shown = (left / 1000).coerceAtLeast(0)
                if (shown != lastShown) {
                    lastShown = shown
                    _prepSeconds.value = shown
                    _prepProgress.value = (left / (PREP_SECONDS * 1000f)).coerceIn(0f, 1f)
                }
                if (left == 0) break
            }
            // الصفر يُنشر دائماً: الشاشة تقرأ bufferingTimeLeft > 0، وبلا هذه
            // النشرة كان آخر رقم ١ فيبقى «جاري تجهيز المشغل» بدل سطر التحميل
            _prepSeconds.value = 0
            _prepProgress.value = 0f
        }
    }

    fun stopPrepCountdown() {
        prepJob?.cancel()
        prepJob = null
        prepSession = null
        // الصفر عند الإيقاف: بلا هذا يبقى آخر رقم في الحالة بعد أن يصبح
        // المشغّل جاهزاً، فتظهر لثانية عند التشغيل التالي. الطبقة مخفيّة
        // حين يكون جاهزاً، فالنشرة لا تُرى ولا تومض
        _prepSeconds.value = 0
        _prepProgress.value = 0f
    }
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private fun getString(resId: Int, vararg formatArgs: Any): String {
        // سياق بلغة التطبيق: سياق التطبيق وحده يبقى بلغة الجهاز تحت أندرويد 13
        val context = appContext ?: return ""
        return com.cinematixapp.app.util.AppLanguage.wrap(context).getString(resId, *formatArgs)
    }

    private fun getSavedQuality(contentId: String, seriesId: String? = null): Int? {
        val context = appContext ?: return null
        val sharedPrefs = context.getSharedPreferences("cinematix_player_prefs", Context.MODE_PRIVATE)
        if (!seriesId.isNullOrEmpty()) {
            val seriesQuality = sharedPrefs.getInt("quality_$seriesId", -1)
            if (seriesQuality > 0) return seriesQuality
        }
        val contentQuality = sharedPrefs.getInt("quality_$contentId", -1)
        return if (contentQuality > 0) contentQuality else null
    }

    private fun saveQualityToPrefs(contentId: String, quality: Int, seriesId: String? = null) {
        val context = appContext ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val sharedPrefs = context.getSharedPreferences("cinematix_player_prefs", Context.MODE_PRIVATE)
            val editor = sharedPrefs.edit()
            editor.putInt("quality_$contentId", quality)
            if (!seriesId.isNullOrEmpty()) {
                editor.putInt("quality_$seriesId", quality)
            }
            editor.apply()
            Log.d("PlayerViewModel", "Quality saved to prefs: ${quality}p (ID: $contentId, Series: $seriesId)")
        }
    }

    fun saveManualQuality(quality: Int) {
        val state = _uiState.value
        if (state is PlayerUiState.Success) {
            val seriesId = state.currentEpisode?.safeSeriesId
            saveQualityToPrefs(state.contentId, quality, seriesId)
            Log.d("PlayerViewModel", "Manual quality saved: ${quality}p for ${state.contentId} (Series: $seriesId)")
        }
    }


    // التعريف الوحيد لرؤوس التشغيل موجود في PlaybackHeaders.kt ويستخدمه التحميل أيضاً
    private fun getBypassHeaders(url: String, existingHeaders: Map<String, String>? = null): Map<String, String> =
        playbackHeaders(existingHeaders)

    private fun findBestServer(servers: List<Server>, savedQuality: Int?, isResume: Boolean): Server? {
        if (servers.isEmpty()) return null

        if (savedQuality != null && savedQuality > 0) {
            val targetStr = "${savedQuality}p"
            val matched = servers.find { it.name.contains(targetStr, ignoreCase = true) }
            if (matched != null) return matched
        }

        if (isResume || savedQuality != null) {
            val fallbacks = listOf("480p", "480", "360p", "360", "720p", "720")
            for (f in fallbacks) {
                val found = servers.find { it.name.contains(f, ignoreCase = true) }
                if (found != null) return found
            }

            val sortedByQuality = servers.filter { it.name.contains("p", true) }
                .mapNotNull { server ->
                    val h = server.name.filter { it.isDigit() }.toIntOrNull()
                    if (h != null) server to h else null
                }.sortedBy { it.second }

            if (sortedByQuality.isNotEmpty()) return sortedByQuality.first().first
        }

        return servers.firstOrNull()
    }

    /** هوية الحلقة: نصّان متساويان بعد التطبيع، لا أكثر */
    private fun sameEpisodeId(a: String, b: String): Boolean =
        a.isNotBlank() && a.trim() == b.trim()

    private fun isExternalUrl(url: String): Boolean {
        val lowerUrl = url.lowercase()
        return !lowerUrl.contains(".mp4") &&
                !lowerUrl.contains(".m3u8") &&
                !lowerUrl.contains(".mpd") &&
                !lowerUrl.contains(".m4v")
    }

    fun loadVideo(context: Context, id: String, type: String, videoUrl: String? = null, isResume: Boolean = false) {
        GlobalPriorityManager.setPlayerActive(true)
        appContext = context.applicationContext
        val prefsManager = PreferencesManager.getInstance(context)
        this.prefs = prefsManager
        val savedProgress = prefsManager.getProgressForContent(id)

        viewModelScope.launch {
            val isAdmin = PreferencesManager.getInstance(context).isAdminFlow.first()
            _uiState.value = PlayerUiState.Loading

            // ما طُلب تشغيله يُسجَّل كما وصل، ليُقارَن بما شُغّل فعلاً عند أي شكوى
            com.cinematixapp.app.data.Diagnostics.note(
                "play",
                "tapped id=$id type=$type url=${videoUrl != null}"
            )
            val sharedData = HomeViewModel.currentPlaybackData.value
            // الحلقة: هويتها من الـintent وحده. الكائن المشترك يقرّر التريلر
            // والفيلم، ولا يُسأل عن الحلقة أبداً - هو ما كان يُشغّل حلقة غير
            // التي ضغط عليها المستخدم
            if (type != "episode" && sharedData != null &&
                handleSharedDataPlayback(id, type, videoUrl, isResume, sharedData, savedProgress)
            ) {
                return@launch
            }

            try {
                // سقف زمني للتحميل: كان طلب لا ينتهي يترك اللودر إلى الأبد
                // بلا خطأ ولا زر، والمخرج الوحيد زر الرجوع
                // المهلة الطويلة للبناء الجاري وحده. فهرس فشل (بلا شبكة عند
                // الإقلاع) لا يشتري دقيقة دوّار: يسقط في العشرين كالسابق
                val indexRow = com.cinematixapp.app.data.remote.SupabaseContentRow
                val budget = if (type == "episode" && indexRow.isEpisodeIndexBuilding()) {
                    60_000L
                } else 20_000L
                val handled = kotlinx.coroutines.withTimeoutOrNull(budget) {
                    // تنزيل مكتمل يُشغَّل من سجله المحلي وحده: لا كتالوج ولا
                    // Firestore. هذا هو المسار الذي كان يرمي PERMISSION_DENIED
                    if (handleDownloadedPlayback(id, type, savedProgress)) {
                        return@withTimeoutOrNull true
                    }

                    if (handleLocalFilePlayback(id, savedProgress)) {
                        return@withTimeoutOrNull true
                    }

                    if (handleRepositoryPlayback(id, type, videoUrl, isResume, isAdmin, savedProgress)) {
                        return@withTimeoutOrNull true
                    }
                    false
                }

                if (handled == null) {
                    Log.w("PlayerViewModel", "Load timed out after 20s")
                    _uiState.value = PlayerUiState.Error("", messageRes = R.string.player_error_loading)
                } else if (!handled) {
                    _uiState.value = PlayerUiState.Error("", messageRes = R.string.player_error_content_not_found)
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PlayerViewModel", "Error loading video: ${e.message}")
                // نص الاستثناء لا يُعرض: الشاشة تقول جملة مكتوبة، والسبب في السجل
                _uiState.value = PlayerUiState.Error("", messageRes = R.string.player_error_loading)
            }
        }
    }

    /**
     * الرابط الذي يُسلَّم للمشغل: مسار الموقع أولاً، والرابط المخزَّن بديلاً.
     * القرار هنا مرة واحدة، قبل أن يُبنى المشغل، ولا يُعاد بعده. وللمسلسل لا
     * يُستعمل المسار إلا ومعه موسم ورقم حلقة معروفان: مسار بلا رقم يعطي رابطاً
     * خاطئاً لا بديل بعده.
     */
    private suspend fun playUrlFor(
        contentId: String,
        server: Server?,
        fallback: String?,
        season: Int?,
        episode: Int?
    ): String? {
        val url = fallback?.takeIf { it.isNotBlank() } ?: return null
        if (contentId.isBlank()) return url
        if (season == null || episode == null || season <= 0 || episode <= 0) return url
        return PlayEndpoint.resolve(contentId, server?.name, url, season, episode)
    }

    /**
     * عدّاد تسليم التريلر إلى مشغّل يوتيوب المستقل. الشاشة تراقبه: كل زيادة
     * تعني «فُتح المشغّل الآخر الآن» فتُغلق نفسها. أوّل قراءة عند الدخول ليست
     * حدثاً، فما بقي من تسليم سابق لا يُغلق شاشة جديدة.
     */
    private val _externalHandoffSeq = MutableStateFlow(0L)
    val externalHandoffSeq: StateFlow<Long> = _externalHandoffSeq.asStateFlow()

    /**
     * يفتح التريلر في TrailerPlayerActivity ويعيد true إن فُتح فعلاً. ولو تعذّر
     * الفتح نكمل في مشغّل التطبيق نفسه (يستخرج رابط يوتيوب ويشغّله، وبطاقة
     * الفشل وإعادة المحاولة جاهزتان) بدل أن نترك الشاشة في تحضير أبدي.
     */
    private fun handOffToTrailerPlayer(url: String, title: String, poster: String): Boolean {
        val context = appContext ?: return false
        return try {
            TrailerPlayerActivity.startFrom(context, url, title, poster)
            _uiState.value = PlayerUiState.External
            _externalHandoffSeq.value = _externalHandoffSeq.value + 1
            true
        } catch (e: Exception) {
            Log.w("PlayerViewModel", "trailer player unavailable, playing in-app: ${e.message}")
            false
        }
    }

    private suspend fun handleSharedDataPlayback(
        id: String,
        type: String,
        videoUrl: String?,
        isResume: Boolean,
        sharedData: PlaybackSessionData,
        savedProgress: PlaybackProgress?
    ): Boolean {
        val content = sharedData.content

        // الرابط الذي ضغطه المستخدم هو ما يجب أن يُشغَّل. كان الشرط يقبل
        // ‎null == null فيمرّ طلب الشيت (بلا رابط ممرَّر) إلى جلسة قديمة من شاشة
        // تفاصيل أخرى، فيُشغّل تريلر محتوى سابق بدل الرابط المطلوب
        if (type == "trailer" && (content.safeId == id || (videoUrl != null && sharedData.trailerUrl == videoUrl))) {
            val finalUrl = videoUrl ?: sharedData.trailerUrl ?: content.trailerUrl
            // يوتيوب وحده يذهب إلى مشغّل التريلر المستقل؛ وإن تعذّر فتحه يكمل
            // المسار إلى النجاح أدناه فيشغّله مشغّل التطبيق نفسه
            if (!finalUrl.isNullOrEmpty() && isYouTubeTrailer(finalUrl) &&
                handOffToTrailerPlayer(finalUrl, content.title, content.poster)
            ) {
                return true
            }
            if (!finalUrl.isNullOrEmpty()) {
                _uiState.value = PlayerUiState.Success(
                    contentId = id,
                    videoUrl = finalUrl,
                    title = content.title,
                    subtitle = "",
                    subtitleRes = R.string.player_trailer_subtitle,
                    poster = content.poster,
                    backdrop = content.backdrop,
                    logoUrl = content.logoUrl,
                    type = "trailer",
                    categories = content.displayCategories + content.displayGenres,
                    note = content.bannerNote,
                    allCategories = content.categories + content.genres,
                    initialPosition = 0L,
                    initialQuality = getSavedQuality(id),
                    headers = getBypassHeaders(finalUrl)
                )
                return true
            }
        }

        if (type == "episode") {
            var currentEp = sharedData.episodes.find { it.safeId == id }

            if (currentEp == null) {
                val seriesId = sharedData.content.safeId
                currentEp = repository.getEpisodesFromCache(seriesId)?.find { it.safeId == id }
            }

            if (currentEp != null) {
                val savedQuality = getSavedQuality(id, currentEp.safeSeriesId)
                val server = if (videoUrl != null) {
                    currentEp.servers.find { it.url == videoUrl } ?: currentEp.servers.firstOrNull()
                } else {
                    findBestServer(currentEp.servers, savedQuality, isResume) ?: currentEp.servers.firstOrNull()
                }

                val playSeason = if (currentEp.safeSeasonNumber > 0) {
                    currentEp.safeSeasonNumber
                } else {
                    content.seasons.find { s -> s.episodes.any { it.safeId == id } }?.safeSeasonNumber?.takeIf { it > 0 } ?: 1
                }
                val finalUrl = playUrlFor(
                    contentId = content.safeId,
                    server = server,
                    fallback = videoUrl ?: server?.url,
                    season = playSeason,
                    episode = currentEp.safeEpisodeNumber
                )
                if (!finalUrl.isNullOrEmpty()) {
                    val displaySeason = if (currentEp.safeSeasonNumber > 0) {
                        currentEp.safeSeasonNumber
                    } else {
                        content.seasons.find { s -> s.episodes.any { it.safeId == id } }?.safeSeasonNumber?.takeIf { it > 0 } ?: 1
                    }
                    val correctedEp = currentEp.copy(
                        seasonNumber = displaySeason,
                        seriesId = currentEp.seriesId ?: content.id
                    )

                    val seasonEpisodes = sharedData.episodes.filter { epItem ->
                        val sNum = if (epItem.safeSeasonNumber > 0) epItem.safeSeasonNumber else content.seasons.find { s -> s.episodes.any { it.safeId == epItem.safeId } }?.safeSeasonNumber ?: 1
                        sNum == displaySeason
                    }.sortedBy { it.safeEpisodeNumber }
                    val epIndex = seasonEpisodes.indexOfFirst { it.safeId == id }
                    val calculatedNum = if (epIndex != -1) epIndex + 1 else correctedEp.safeEpisodeNumber

                    val episodeLabel = correctedEp.title.ifEmpty { getString(R.string.player_episode_default_title, num(calculatedNum)) }
                    val subtitleText = getString(R.string.player_episode_subtitle, num(displaySeason), episodeLabel)

                    _uiState.value = PlayerUiState.Success(
                        contentId = id,
                        videoUrl = finalUrl,
                        title = content.title,
                        poster = correctedEp.thumbnail.ifEmpty { content.poster },
                        backdrop = content.backdrop,
                        logoUrl = content.logoUrl,
                        type = "episode",
                        categories = content.displayCategories + content.displayGenres,
                        note = content.bannerNote,
                        allCategories = content.categories + content.genres,
                        isExternal = isExternalUrl(finalUrl),
                        badgeText = correctedEp.badgeText,
                        isLastEpisode = correctedEp.isLastEpisode,
                        initialPosition = savedProgress?.position ?: 0L,
                        initialDuration = savedProgress?.duration ?: 0L,
                        initialQuality = savedQuality,
                        episodeInfo = subtitleText,
                        seasonNumber = displaySeason,
                        episodeNumber = calculatedNum,
                        subtitle = "",
                        subtitleRes = R.string.player_episode_subtitle,
                        subtitleArgs = listOf(num(displaySeason), episodeLabel),
                        episodes = sharedData.episodes,
                        currentEpisode = correctedEp,
                        servers = if (correctedEp.servers.isNotEmpty()) correctedEp.servers else sharedData.selectedServers,
                        headers = getBypassHeaders(finalUrl, server?.headers)
                    )
                    return true
                }
            }
        }

        if (type == "movie" && content.safeId == id) {
            val savedQuality = getSavedQuality(id)
            val server = if (videoUrl != null) {
                sharedData.selectedServers.find { it.url == videoUrl }
                    ?: sharedData.selectedServers.firstOrNull()
                    ?: content.servers.find { it.url == videoUrl }
                    ?: content.servers.firstOrNull()
            } else {
                val combinedServers = sharedData.selectedServers.ifEmpty { content.servers }
                findBestServer(combinedServers, savedQuality, isResume)
            }

            val finalUrl = playUrlFor(
                contentId = content.safeId,
                server = server,
                fallback = videoUrl ?: server?.url,
                season = null,
                episode = null
            )
            if (!finalUrl.isNullOrEmpty()) {
                _uiState.value = PlayerUiState.Success(
                    contentId = id,
                    videoUrl = finalUrl,
                    title = content.title,
                    subtitle = content.displayCategories.firstOrNull() ?: "",
                    poster = content.poster,
                    backdrop = content.backdrop,
                    logoUrl = content.logoUrl,
                    type = "movie",
                    categories = content.displayCategories + content.displayGenres,
                    note = content.bannerNote,
                    allCategories = content.categories + content.genres,
                    isExternal = isExternalUrl(finalUrl),
                    initialPosition = savedProgress?.position ?: 0L,
                    initialDuration = savedProgress?.duration ?: 0L,
                    initialQuality = savedQuality,
                    servers = sharedData.selectedServers.ifEmpty { content.servers },
                    headers = getBypassHeaders(finalUrl, server?.headers)
                )
                return true
            }
        }
        return false
    }

    /**
     * تشغيل تنزيل مكتمل من الجهاز.
     *
     * مصدره سجل التنزيلات المحلي: العنوان والملصق والرابط الذي نُزّل منه.
     * ومشغّل الوسائط في هذا التطبيق يقرأ من كاش التنزيلات أولاً
     * (CinematixCacheManager يبني مصدره فوق DownloadsRepository.getCache)،
     * فالبايتات تُقرأ من القرص بلا شبكة. لا قراءة كتالوج هنا إطلاقاً
     */
    private fun handleDownloadedPlayback(
        id: String,
        type: String,
        savedProgress: PlaybackProgress?
    ): Boolean {
        val local = DownloadsRepository.completedPlaybackFor(id, type) ?: return false
        if (local.url.isBlank()) return false
        // العنوان كما في مسار الكتالوج بالحرف: اسم المسلسل عنواناً، وسطر
        // «الموسم - الحلقة» تحته. كان السجل يحمل الاسمين ولا يُقرأ منهما
        // إلا واحد، فتُفتح الحلقة بعنوانها وبسطر فارغ
        val seriesTitle = local.seriesTitle?.trim().orEmpty()
        val isEpisode = seriesTitle.isNotEmpty() && local.episodeNumber > 0
        val episodeLabel = local.title.ifBlank {
            getString(R.string.player_episode_default_title, num(local.episodeNumber))
        }
        _uiState.value = PlayerUiState.Success(
            contentId = id,
            videoUrl = local.url,
            title = if (isEpisode) seriesTitle else local.title,
            subtitle = "",
            episodeInfo = if (isEpisode) {
                getString(R.string.player_episode_subtitle, num(local.seasonNumber), episodeLabel)
            } else null,
            poster = local.poster,
            type = type,
            seasonNumber = local.seasonNumber,
            episodeNumber = local.episodeNumber,
            initialPosition = savedProgress?.position ?: 0L,
            initialDuration = savedProgress?.duration ?: 0L,
            initialQuality = getSavedQuality(id),
            headers = local.headers,
            // هوية الحلقة من سجل التنزيل: بلاها كان التقدّم يُحفظ بلا معرّف
            // عمل، فلا تظهر الحلقة في «متابعة المشاهدة» ولا تُستأنف من صفحتها
            currentEpisode = if (isEpisode) com.cinematixapp.app.data.Episode(
                id = id,
                seriesId = local.seriesId,
                title = local.title,
                seasonNumber = local.seasonNumber,
                episodeNumber = local.episodeNumber
            ) else null
        )
        return true
    }

    private fun handleLocalFilePlayback(id: String, savedProgress: PlaybackProgress?): Boolean {
        val context = appContext ?: return false
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
        val videoFile = File(dir, "$id.mp4")
        if (videoFile.exists() && videoFile.length() > 0) {
            val exactLocalUri = Uri.fromFile(videoFile).toString()
            _uiState.value = PlayerUiState.Success(
                contentId = id,
                videoUrl = exactLocalUri,
                // العنوان المحفوظ يُبقى: الحفظ يكتب العنوان من الحالة، وفراغه يمحو السجل
                title = savedProgress?.title.orEmpty(),
                titleRes = R.string.player_offline_title,
                subtitle = "",
                subtitleRes = R.string.player_offline_subtitle,
                episodeInfo = savedProgress?.episodeInfo,
                seasonNumber = savedProgress?.seasonNumber ?: 0,
                episodeNumber = savedProgress?.episodeNumber ?: 0,
                logoUrl = savedProgress?.logoUrl ?: "",
                isExternal = false,
                initialPosition = savedProgress?.position ?: 0L,
                initialDuration = savedProgress?.duration ?: 0L,
                initialQuality = getSavedQuality(id)
            )
            return true
        }
        return false
    }

    private suspend fun handleRepositoryPlayback(
        id: String,
        type: String,
        videoUrl: String?,
        isResume: Boolean,
        isAdmin: Boolean,
        savedProgress: PlaybackProgress?
    ): Boolean {
        if (type == "trailer") {
            val content = withContext(Dispatchers.IO) { repository.fetchContentById(id, isAdmin) }
            val finalUrl = if (!videoUrl.isNullOrEmpty()) videoUrl else if (id.startsWith("http")) id else content?.trailerUrl
            // يوتيوب وحده يذهب إلى مشغّل التريلر المستقل، وإن تعذّر فتحه يكمل
            // المسار إلى النجاح أدناه
            if (!finalUrl.isNullOrEmpty() && isYouTubeTrailer(finalUrl) &&
                handOffToTrailerPlayer(finalUrl, content?.title.orEmpty(), content?.poster.orEmpty())
            ) {
                return true
            }
            if (!finalUrl.isNullOrEmpty()) {
                _uiState.value = PlayerUiState.Success(
                    contentId = id,
                    videoUrl = finalUrl,
                    title = content?.title ?: savedProgress?.title.orEmpty(),
                    titleRes = if (content?.title == null) R.string.player_trailer_subtitle else null,
                    episodeInfo = savedProgress?.episodeInfo,
                    seasonNumber = savedProgress?.seasonNumber ?: 0,
                    episodeNumber = savedProgress?.episodeNumber ?: 0,
                    subtitle = "",
                    poster = content?.poster ?: "",
                    backdrop = content?.backdrop ?: "",
                    logoUrl = content?.logoUrl ?: "",
                    type = "trailer",
                    categories = (content?.displayCategories ?: emptyList()) + (content?.displayGenres ?: emptyList()),
                    note = content?.bannerNote ?: "",
                    allCategories = (content?.categories ?: emptyList()) + (content?.genres ?: emptyList()),
                    isExternal = false,
                    initialPosition = 0L,
                    initialQuality = getSavedQuality(id),
                    headers = getBypassHeaders(finalUrl)
                )
                return true
            } else {
                _uiState.value = PlayerUiState.Error("", messageRes = R.string.player_error_trailer_unavailable)
                return true
            }
        }

        if (type == "episode") {
            // نقطة إنتاج واحدة: كل مسار يمكن أن يُخرج حلقة (أول محاولة،
            // إعادة محاولة، كاش، أي شيء) يمرّ من EpisodePlaybackGate.
            // الثابت كان على فرع المحاولة الأولى وحدها، فمرّت حلقة خاطئة من
            // إعادة المحاولة بلا فحص. الآن لا حلقة تُشغَّل قبل أن تُقبل هنا.
            var parentContent: Content? = null
            var currentEp: Episode? = null
            var attempt = 0
            while (attempt < EPISODE_RESOLVE_ATTEMPTS && currentEp == null) {
                if (attempt > 0) kotlinx.coroutines.delay(EPISODE_RESOLVE_RETRY_MS)
                val candidate = withContext(Dispatchers.IO) { repository.fetchEpisodeById(id, isAdmin) }
                attempt++
                when (val gate = EpisodePlaybackGate.accept(id, candidate)) {
                    is EpisodePlaybackGate.Resolution.Accepted -> currentEp = gate.episode
                    is EpisodePlaybackGate.Resolution.Missing -> {
                        // لا جواب: تُعاد المحاولة داخل الحدّ، ولا يُستبدل بغيره
                    }
                    is EpisodePlaybackGate.Resolution.Mismatch -> {
                        com.cinematixapp.app.data.Diagnostics.error(
                            "play",
                            "invariant broken: tapped=${gate.tappedId} resolved=${gate.resolvedId} attempt=$attempt"
                        )
                        _uiState.value = PlayerUiState.Error("", messageRes = R.string.player_error_episode_not_found)
                        return true
                    }
                }
            }

            currentEp?.let { resolved ->
                parentContent = repository.getContentFromCache(resolved.safeSeriesId)
                    ?: withContext(Dispatchers.IO) { repository.fetchContentById(resolved.safeSeriesId, isAdmin) }
            }

            // الكتالوج قد يكون كروتاً بلا مواسم: نطلب المستند الكامل للسلسلة
            // حتى تُبنى قائمة الحلقات داخل المشغل كما هي اليوم
            // علامة الشكل الكارتي: cardEpisodic لا تكون true إلا لما جاء من
            // الكارت، والمستند الكامل يحملها false دائماً
            val partialParent = parentContent
            if (partialParent != null && partialParent.cardEpisodic) {
                val seriesId = partialParent.safeId
                parentContent = withContext(Dispatchers.IO) {
                    repository.fetchContentById(seriesId, isAdmin)
                } ?: partialParent
            }

            val ep = currentEp
            // حزام ثانٍ: البوابة أعلاه هي الفحص، وهذا يبقى ليؤكد أن ما وصل
            // إلى هنا هو المطلوب. لا يمكن أن يقع، ولو وقع يُسجَّل ويُرفض
            if (ep != null && !EpisodePlaybackGate.sameId(id, ep.safeId)) {
                com.cinematixapp.app.data.Diagnostics.error(
                    "play",
                    "invariant broken: tapped=$id resolved=${ep.safeId}"
                )
                _uiState.value = PlayerUiState.Error("", messageRes = R.string.player_error_episode_not_found)
                return true
            }
            if (ep != null && parentContent != null) {
                val savedQuality = getSavedQuality(id, ep.safeSeriesId)
                val cachedEpisodes = repository.getEpisodesFromCache(parentContent.safeId) ?: emptyList()

                val embeddedEpisodes = parentContent.seasons.flatMap { season ->
                    season.episodes.map { episodeItem ->
                        if (episodeItem.seasonNumber == null || episodeItem.safeSeasonNumber == 0) {
                            episodeItem.copy(seasonNumber = season.seasonNumber)
                        } else episodeItem
                    }
                }.filter { it.shouldDisplay(isAdmin) }

                // الصفّ الحيّ يتقدّم على الكاش: العكس كان يجعل نسخة قديمة بلا
                // سيرفرات تطغى على الحلقة الحقيقية. والمفتاح المكرّر يُسجَّل
                // ولا يُكتب فوقه بصمت
                val merged = LinkedHashMap<String, Episode>()
                for (item in cachedEpisodes + embeddedEpisodes) {
                    if (merged.containsKey(item.safeId)) {
                        com.cinematixapp.app.data.Diagnostics.error(
                            "play", "duplicate episode id in list: ${item.safeId}"
                        )
                    }
                    merged[item.safeId] = item
                }
                val allEpisodesMap = merged
                val allEpisodes = allEpisodesMap.values.toList().sortedWith(
                    compareBy<Episode> { it.safeSeasonNumber }.thenBy { it.safeEpisodeNumber }
                )

                val accurateEp = allEpisodesMap[ep.safeId] ?: ep
                val displaySeason = if (accurateEp.safeSeasonNumber > 0) {
                    accurateEp.safeSeasonNumber
                } else {
                    allEpisodesMap[accurateEp.safeId]?.safeSeasonNumber?.takeIf { it > 0 } ?: 1
                }

                val correctedEp = accurateEp.copy(
                    seasonNumber = displaySeason,
                    seriesId = accurateEp.seriesId ?: parentContent.id
                )

                val seasonEpisodes = allEpisodes.filter { it.safeSeasonNumber == displaySeason }
                val epIndex = seasonEpisodes.indexOfFirst { it.safeId == id }
                val calculatedNum = if (epIndex != -1) epIndex + 1 else correctedEp.safeEpisodeNumber

                val server = if (videoUrl != null) {
                    correctedEp.servers.find { it.url == videoUrl } ?: correctedEp.servers.firstOrNull()
                } else {
                    findBestServer(correctedEp.servers, savedQuality, isResume)
                }

                // سطر واحد يُجيب من الجهاز: ما طُلب، وما وُجد، وما سيُرسل
                // إلى /api/play. الرقم المرسَل يأتي من الحلقة نفسها، والرقم
                // المعروض يأتي من موضعها في القائمة — وهما تعبيران مختلفان،
                // فأي اختلاف بينهما يظهر هنا صريحاً بدل أن يُخمَّن
                com.cinematixapp.app.data.Diagnostics.error(
                    "play",
                    "episode request: tapped=$id resolved=${ep.safeId} played=${correctedEp.safeId} " +
                        "playedTitle=${correctedEp.title} playedNumber=${correctedEp.safeEpisodeNumber} " +
                        "shownNumber=$calculatedNum season=$displaySeason list=${allEpisodes.size}"
                )
                val finalUrl = playUrlFor(
                    contentId = parentContent.safeId,
                    server = server,
                    fallback = if (!videoUrl.isNullOrEmpty()) videoUrl else server?.url,
                    season = displaySeason,
                    episode = correctedEp.safeEpisodeNumber
                )
                val episodeLabel = correctedEp.title.ifEmpty { getString(R.string.player_episode_default_title, num(calculatedNum)) }
                val subtitleText = getString(R.string.player_episode_subtitle, num(displaySeason), episodeLabel)

                if (!finalUrl.isNullOrEmpty()) {
                    _uiState.value = PlayerUiState.Success(
                        contentId = id,
                        videoUrl = finalUrl,
                        title = parentContent.title,
                        poster = correctedEp.thumbnail.ifEmpty { parentContent.poster },
                        backdrop = parentContent.backdrop,
                        logoUrl = parentContent.logoUrl,
                        type = "episode",
                        categories = parentContent.displayCategories + parentContent.displayGenres,
                        note = parentContent.bannerNote,
                        allCategories = parentContent.categories + parentContent.genres,
                        isExternal = isExternalUrl(finalUrl),
                        badgeText = correctedEp.badgeText,
                        isLastEpisode = correctedEp.isLastEpisode,
                        initialPosition = savedProgress?.position ?: 0L,
                        initialDuration = savedProgress?.duration ?: 0L,
                        initialQuality = savedQuality,
                        episodeInfo = subtitleText,
                        seasonNumber = displaySeason,
                        episodeNumber = calculatedNum,
                        subtitle = "",
                        subtitleRes = R.string.player_episode_subtitle,
                        subtitleArgs = listOf(num(displaySeason), episodeLabel),
                        episodes = allEpisodes,
                        currentEpisode = correctedEp,
                        servers = correctedEp.servers,
                        headers = getBypassHeaders(finalUrl, server?.headers)
                    )
                    return true
                }
            }

            if (!videoUrl.isNullOrEmpty()) {
                val savedQuality = getSavedQuality(id, ep?.safeSeriesId)
                _uiState.value = PlayerUiState.Success(
                    contentId = id,
                    videoUrl = videoUrl,
                    title = savedProgress?.title.orEmpty(),
                    titleRes = R.string.player_episode_generic_title,
                    subtitle = "",
                    type = "episode",
                    logoUrl = ep?.let { it.poster } ?: parentContent?.logoUrl ?: savedProgress?.logoUrl ?: "",
                    isExternal = isExternalUrl(videoUrl),
                    initialPosition = savedProgress?.position ?: 0L,
                    initialDuration = savedProgress?.duration ?: 0L,
                    initialQuality = savedQuality,
                    currentEpisode = ep,
                    headers = getBypassHeaders(videoUrl)
                )
                return true
            } else {
                // الحلقة وُجدت لكن لا مصدر يُشغَّل: الرسالة تقول ذلك بدل ادّعاء
                // أن الحلقة غير موجودة، والتشخيص يسجّل الحالة ومن أين جاءت
                val indexLabel = com.cinematixapp.app.data.remote.SupabaseContentRow.episodeIndexStateLabel()
                com.cinematixapp.app.data.Diagnostics.error(
                    "play",
                    "episode $id: resolved, servers=${ep?.servers?.size ?: 0}, " +
                        "videoUrl=${videoUrl != null}, index=$indexLabel"
                )
                val ambiguous = runCatching {
                    com.cinematixapp.app.data.remote.SupabaseContentRow.isEpisodeIdAmbiguous(id)
                }.getOrDefault(false)
                _uiState.value = PlayerUiState.Error(
                    "",
                    messageRes = if (ambiguous) R.string.player_error_progress_unresumable
                    else R.string.details_source_not_ready
                )
                return true
            }
        }

        val content = withContext(Dispatchers.IO) { repository.fetchContentById(id, isAdmin) }
        val savedQuality = getSavedQuality(id)
        val server = if (videoUrl != null) {
            content?.servers?.find { it.url == videoUrl } ?: content?.servers?.firstOrNull()
        } else {
            findBestServer(content?.servers ?: emptyList(), savedQuality, isResume)
        }

        val finalUrl = playUrlFor(
            contentId = content?.safeId ?: id,
            server = server,
            fallback = if (!videoUrl.isNullOrEmpty()) videoUrl else server?.url,
            season = null,
            episode = null
        )

        if (content != null && !finalUrl.isNullOrEmpty()) {
            _uiState.value = PlayerUiState.Success(
                contentId = id,
                videoUrl = finalUrl,
                title = content.title,
                subtitle = content.displayCategories.firstOrNull() ?: "",
                poster = content.poster,
                backdrop = content.backdrop,
                logoUrl = content.logoUrl,
                type = "movie",
                categories = content.displayCategories + content.displayGenres,
                note = content.bannerNote,
                allCategories = content.categories + content.genres,
                isExternal = isExternalUrl(finalUrl),
                initialPosition = savedProgress?.position ?: 0L,
                initialDuration = savedProgress?.duration ?: 0L,
                initialQuality = savedQuality,
                servers = content.servers,
                headers = getBypassHeaders(finalUrl, server?.headers)
            )
            return true
        } else if (!videoUrl.isNullOrEmpty()) {
            _uiState.value = PlayerUiState.Success(
                contentId = id,
                videoUrl = videoUrl,
                title = savedProgress?.title.orEmpty(),
                titleRes = R.string.player_movie_default_title,
                episodeInfo = savedProgress?.episodeInfo,
                seasonNumber = savedProgress?.seasonNumber ?: 0,
                episodeNumber = savedProgress?.episodeNumber ?: 0,
                subtitle = "",
                type = "movie",
                logoUrl = savedProgress?.logoUrl ?: "",
                isExternal = isExternalUrl(videoUrl),
                initialPosition = savedProgress?.position ?: 0L,
                initialDuration = savedProgress?.duration ?: 0L,
                initialQuality = savedQuality,
                headers = getBypassHeaders(videoUrl)
            )
            return true
        }

        return false
    }

    fun markAsWatched(id: String) {
        if (id.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            // repository.incrementViews(id) // تم الإلغاء: يتم التسجيل الآن حصرياً عند الضغط في صفحة التفاصيل
            Log.d("PlayerViewModel", "Content $id marked as watched after threshold (View increment skipped as per new logic).")
        }
    }

    fun savePlaybackProgress(position: Long, duration: Long, quality: Int? = null) {
        val state = _uiState.value
        if (state is PlayerUiState.Success) {
            // صفر لا يُكتب أبداً: سجلّ بموضع صفر يظهر في «متابعة المشاهدة»
            // كأنه آخر ما شوهد، ويحلّ محلّ موضع حقيقي محفوظ
            if (position <= 0L) return
            if (position < 10000L && state.initialPosition == 0L) {
                Log.d("PlayerViewModel", "Skipping save: position $position is below 10s threshold for new session.")
                return
            }

            val safeDuration = if (duration <= position || duration < 1000L) {
                if (state.initialDuration > position) state.initialDuration else (position + 2000L)
            } else {
                duration
            }

            if (safeDuration <= 0L) return

            val seriesId = state.currentEpisode?.safeSeriesId
                ?: prefs?.getProgressForContent(state.contentId)?.seriesId

            if (quality != null && quality > 0) {
                saveQualityToPrefs(state.contentId, quality, seriesId)
            }

            viewModelScope.launch(Dispatchers.IO) {
                val progress = PlaybackProgress(
                    contentId = state.contentId,
                    title = state.title,
                    poster = state.poster,
                    type = state.type,
                    position = position,
                    duration = safeDuration,
                    episodeInfo = state.episodeInfo,
                    seasonNumber = state.seasonNumber,
                    episodeNumber = state.episodeNumber,
                    logoUrl = state.logoUrl,
                    seriesId = seriesId,
                    backdrop = state.backdrop
                )
                withContext(kotlinx.coroutines.NonCancellable) {
                    prefs?.savePlaybackProgress(progress)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        GlobalPriorityManager.setPlayerActive(false)
    }

    fun switchServer(newUrl: String) {
        val currentState = _uiState.value
        if (currentState is PlayerUiState.Success) {
            val server = currentState.servers.find { it.url == newUrl }
            _uiState.value = currentState.copy(
                videoUrl = newUrl,
                isExternal = isExternalUrl(newUrl),
                headers = getBypassHeaders(newUrl, server?.headers)
            )
        }
    }

    fun setPlaybackError(message: String, cause: String? = null) {
        _uiState.value = PlayerUiState.Error(message, cause)
    }
}