package com.cinematixapp.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.cinematixapp.app.ui.player.playbackHeaders
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors
import com.cinematixapp.app.R

/**
 * التنزيلات داخل التطبيق عبر Media3.
 *
 * سياسة التخزين: نسخة واحدة فقط.
 * - الملف يُنزَّل في كاش خاص أثناء التنزيل (لازم للاستئناف والتشغيل أثناء التحميل).
 * - عند الاكتمال والتحقق من الحجم يُنسخ إلى مجلد الأفلام العام، ثم تُحذف نسخة الكاش.
 * - التشغيل بعد ذلك من الملف العام مباشرة، فيبقى فيلم 1.5 جيجا 1.5 جيجا لا 3.
 * - HLS يبقى في الكاش لأنه مقاطع ولا يُجمع في ملف إلا بإعادة ترميز؛ نسخة واحدة أيضاً.
 */
@OptIn(UnstableApi::class)
object DownloadsRepository {
    private const val TAG = "DownloadsRepository"
    // Media3 1.10.1 لا يعرف إيقافاً لكل تنزيل: الإيقاف والاستئناف عبر setStopReason.
    // Download يعرّف STOP_REASON_NONE = 0 فقط، وأي قيمة غير صفرية تعني متوقف.
    private const val STOP_REASON_USER = 1
    private const val STOP_REASON_STALL = 2
    private const val EXPORT_DIR = "Cinematix"
    // سقف كاش التنزيلات: الكاش لا يحمل إلا ما لم يُصدَّر بعد، فالنسخة الواحدة
    // تُنقل إلى مجلد الأفلام وتُحرَّر؛ والسقف يمنع تراكم تنزيلات معلّقة
    private const val CACHE_CAP_BYTES = 4L * 1024 * 1024 * 1024
    // حد أدنى مطلق لحالة الحجم المجهول قبل بدء الطلب. أما الحجم الحقيقي
    // فيُفحص أثناء التنزيل من contentLength + هامش، فلا يُرفض عمل صغير
    // لأن الهاتف فيه 1.9 جيجا حرة
    private const val MIN_FREE_BYTES = 300L * 1024 * 1024
    private const val FREE_SPACE_MARGIN_BYTES = 200L * 1024 * 1024
    private const val STOP_REASON_NO_SPACE = 3
    private const val STOP_REASON_SYSTEM_TIMEOUT = 4

    data class DownloadItemUi(
        val id: String,
        val contentId: String,
        val title: String,
        val poster: String,
        val contentType: String,
        val url: String,
        val state: Int,
        val progress: Float,
        val bytesDownloaded: Long,
        val contentLength: Long,
        val stopReason: Int = 0,
        val failureReason: Int = 0,
        val exportedUri: String? = null,
        val failureNoteRes: Int? = null,
        val seriesTitle: String? = null,
        val seasonNumber: Int = 0,
        val episodeNumber: Int = 0
    ) {
        // STATE_STOPPED هو «موقوف مؤقتاً» في Media3 1.10.1؛ وSTATE_QUEUED انتظار لا إيقاف
        val isActive: Boolean
            get() = state == Download.STATE_DOWNLOADING || state == Download.STATE_QUEUED ||
                state == Download.STATE_STOPPED || state == Download.STATE_RESTARTING
        val isQueued: Boolean get() = state == Download.STATE_QUEUED
        val isComplete: Boolean get() = state == Download.STATE_COMPLETED
        val isPaused: Boolean get() = state == Download.STATE_STOPPED
        val isReady: Boolean get() = exportedUri != null || state == Download.STATE_COMPLETED
    }

    private data class Meta(
        val contentId: String,
        val title: String,
        val poster: String,
        val contentType: String,
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val exportedUri: String? = null,
        // هوية الحلقة: بلا هذه لا تعرف البطاقة ولا الإشعار أي مسلسل هذا.
        // تُكتب في آخر السطر، فملف قديم بلا هذه الحقول يُقرأ كما هو
        val seriesTitle: String? = null,
        val seasonNumber: Int = 0,
        val episodeNumber: Int = 0,
        // معرّف العمل: بدونه لا تظهر الحلقة في «متابعة المشاهدة»
        val seriesId: String? = null
)

    // خيطان لا خيط واحد: DownloadManager يستخدم الأول للتنزيل، والثاني
    // لتحديث قائمة الواجهة. بخيط واحد كان تحديث القائمة ينتظر انتهاء
    // التنزيل، فيبدو التقدّم متجمداً وتتعطل بقية التنزيلات
    private val executor = Executors.newSingleThreadExecutor()
    private val refreshExecutor = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(
        Dispatchers.IO + SupervisorJob() +
            kotlinx.coroutines.CoroutineExceptionHandler { _, t ->
                Log.e(TAG, "Uncaught error in download scope: ${t.message}")
            }
    )

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var manager: DownloadManager? = null

    @Volatile
    private var cache: SimpleCache? = null
    // يكتبها الخيط الرئيسي والمنفّذ معاً، ويقرأها المشغل عند كل فتح
    private val metadata = java.util.concurrent.ConcurrentHashMap<String, Meta>()
    private val verifyRetried: MutableSet<String> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()
    private val stallCounts = java.util.concurrent.ConcurrentHashMap<String, Int>()
    // معرّفات نصوص: الطبقة لا تعرف اللغة، والشاشة تحلّها عند الرسم
    private val failureNotes = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private var watchdogStarted = false
    private var pendingExportChecked = false

    /** سبب آخر رفض لبدء تنزيل، تعرضه الشاشة بدل «تعذّر بدء التنزيل» المبهم. */
    @Volatile
    var lastEnqueueErrorRes: Int? = null
        private set

    private val _downloads = MutableStateFlow<List<DownloadItemUi>>(emptyList())
    val downloads: StateFlow<List<DownloadItemUi>> = _downloads.asStateFlow()

    /**
     * هل أجاب فهرس التنزيلات مرة واحدة؟
     *
     * القائمة تبدأ فارغة بالبناء، فالشاشة كانت تقرأ «لا توجد تنزيلات» قبل أن
     * يُقرأ الفهرس، ثم تظهر العناصر — وميض «لا شيء هنا» على شاشة فيها أشياء.
     * الفراغ لا يُعلن قبل أن يجيب الطلب.
     */
    private val _indexRead = MutableStateFlow(false)
    val indexRead: StateFlow<Boolean> = _indexRead.asStateFlow()

    // فهرس التنزيلات فشل: «لم يُقرأ بعد» و«فشل» كانا الصفر نفسه، فشاشة
    // التنزيلات تنتظر إلى الأبد. الفشل حالة ثالثة لها إعادة محاولة
    private val _indexFailed = MutableStateFlow(false)
    val indexFailed: StateFlow<Boolean> = _indexFailed.asStateFlow()

    /** إعادة قراءة الفهرس بعد فشلها. */
    fun retryIndexRead() {
        _indexFailed.value = false
        refresh()
    }

    // ------------------------------------------------------------------ setup

    fun init(context: Context) {
        val ctx = context.applicationContext
        manager(ctx)
        // بداية باردة: ما لم يكتمل يُكمَل من مواضعه. الاستئناف كان يُنادى من
        // الخدمة وحدها، والخدمة لا تُبدأ إلا بتنزيل جديد، فسحب التطبيق ثم
        // فتحه كان يترك الأجزاء على القرص بلا صف وبلا استكمال
        // التنظيف بعد الاستئناف لا بجانبه: كان يعمل معه فيتناول تنزيلاً لم
        // يكتمل بعد (ملفّه المكتمل غير موجود بعد) فيمسح سجلّه، ثم يمسح
        // الاستئناف أجزاءه لأنه صار يتيماً - فيضيع التنزيل بين الاثنين
        scope.launch {
            runCatching { resumeSegmentedPending(ctx) }
            runCatching { purgeStaleRecords() }
        }
    }

    /** مدير التنزيل الوحيد. الخدمة والواجهة يستخدمان نفس النسخة. */
    @Synchronized
    fun manager(context: Context): DownloadManager? {
        manager?.let { return it }
        val ctx = context.applicationContext
        appContext = ctx
        loadMeta(ctx)

        return try {
            val db = StandaloneDatabaseProvider(ctx)
            val cacheDir = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "downloads")
            val simpleCache = SimpleCache(cacheDir, NoOpCacheEvictor(), db)
            cache = simpleCache

            val downloadManager = DownloadManager(ctx, db, simpleCache, upstreamFactory(), executor)
            downloadManager.addListener(object : DownloadManager.Listener {
                override fun onDownloadChanged(
                    downloadManager: DownloadManager,
                    download: Download,
                    finalException: Exception?
                ) {
                    if (finalException != null) {
                        Log.e(TAG, "Download failed: ${download.request.id} ${finalException.message}")
                    }
                    if (download.state == Download.STATE_COMPLETED) {
                        stallCounts.remove(download.request.id)
                        if (isCompleteAndIntact(download)) {
                            exportIfNeeded(download.request.id)
                            DownloadNotifications.completed(
                                ctx,
                                displayNameFor(ctx, download.request.id),
                                download.request.id.toString()
                            )
                        } else {
                            requeueBrokenDownload(download)
                        }
                    }
                    if (download.state == Download.STATE_FAILED) {
                        DownloadNotifications.failed(
                            ctx,
                            displayNameFor(ctx, download.request.id),
                            download.request.id.toString()
                        )
                    }
                    refresh()
                }

                override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                    refresh()
                }
            })
            manager = downloadManager
            refresh()
            resumePending(downloadManager)
            startWatchdog()
            downloadManager
        } catch (e: Exception) {
            Log.e(TAG, "Download manager init failed: ${e.message}")
            null
        }
    }

    /** كاش التنزيلات، يستخدمه المشغل ليقرأ ما لم يُصدَّر بعد. */
    /** عنوان العمل لإشعار التقدّم: الإشعار يحمل اسماً لا معرّفاً. */
    fun titleFor(id: String): String = metadata[id]?.title.orEmpty()

    /**
     * مصدر التنزيل المسجَّل لهذا العمل: الرابط الذي نُزّل منه فعلاً.
     *
     * صفحة العمل تُشغّل برابطها المحلول، وشاشة التنزيلات كانت تفتح المشغّل
     * بلا رابط فيحلّ هو العمل من الكتالوج — وقراءة الكتالوج من هناك هي التي
     * تُرفض PERMISSION_DENIED. الرابط المسجَّل يقطع هذه الحاجة أصلاً
     */
    /** ما يكفي لتشغيل تنزيل مكتمل بلا أي قراءة من الكتالوج */
    data class DownloadedPlayback(
        val title: String,
        val poster: String,
        val url: String,
        val headers: Map<String, String>,
        val seriesTitle: String?,
        val seasonNumber: Int,
        val episodeNumber: Int,
        val seriesId: String? = null
    )

    /**
     * تنزيل مكتمل لهذا العمل، أو null.
     *
     * يُقرأ من سجل التنزيلات المحلي فقط — لا Firestore ولا Supabase — لأن
     * هذا هو الفرق بين التشغيل من صفحة العمل والتشغيل من شاشة التنزيلات:
     * الأخيرة كانت تفتح المشغّل بلا مصدر فيحلّ هو العمل من الكتالوج ويُرفض
     */
    fun completedPlaybackFor(contentId: String, contentType: String): DownloadedPlayback? {
        // النوع يُطابَق بسماحة، والقائمة في الذاكرة ليست شرطاً: كانت تُرجع
        // null في بداية باردة قبل امتلاء _downloads، فيهبط تنزيل مكتمل إلى
        // مسار الكتالوج. البيانات الوصفية المحفوظة هي الحقيقة
        val wanted = normalizeType(contentType)
        val entry = metadata.entries.firstOrNull {
            it.value.contentId == contentId && normalizeType(it.value.contentType) == wanted
        } ?: metadata.entries.firstOrNull {
            it.value.contentId == contentId && normalizeType(it.value.contentType) != "trailer"
        } ?: return null
        val id = entry.key
        val meta = entry.value
        val ctx = appContext
        val complete = meta.exportedUri != null ||
            _downloads.value.firstOrNull { it.id == id }?.isComplete == true ||
            (ctx != null && SegmentedDownloadState.load(ctx, id)?.isComplete == true)
        if (!complete) return null
        // السجلّ ليس دليلاً: ملف حُذف من مدير الملفات كان يبقى «مكتملاً» في
        // السجلّ، فيُشغَّل عنوان لم يبق له ملف. يُتحقق من القرص، وإن غاب
        // الملف يُمسح السجلّ ويُعاد null فيُشغَّل من الشبكة بلا خطأ
        if (!fileExistsFor(id, meta.exportedUri, ctx)) {
            android.util.Log.i(TAG, "download record $id has no file; purging and streaming")
            purgeRecord(id)
            return null
        }
        return DownloadedPlayback(
            title = meta.title,
            poster = meta.poster,
            url = meta.url,
            headers = meta.headers,
            seriesTitle = meta.seriesTitle,
            seasonNumber = meta.seasonNumber,
            episodeNumber = meta.episodeNumber,
            seriesId = meta.seriesId
        )
    }

    /** هل الملف المكتمل موجود فعلاً على الجهاز؟ */
    private fun fileExistsFor(id: String, exportedUri: String?, ctx: android.content.Context?): Boolean {
        exportedUri?.let { path ->
            runCatching { if (File(path).exists() && File(path).length() > 0L) return true }
            runCatching {
                val uri = android.net.Uri.parse(path)
                ctx?.contentResolver?.openInputStream(uri)?.use { return true }
            }
            // مسار مسجَّل ولا يُفتح: لا يُعدّ موجوداً
            return false
        }
        val dir = ctx?.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
        val plain = File(dir, "$id.mp4")
        return plain.exists() && plain.length() > 0L
    }

    /** يمسح سجلّاً ميتاً: البيانات الوصفية وحالة الأجزاء، بلا لمس أي ملف */
    private fun purgeRecord(id: String) {
        runCatching {
            if (metadata.remove(id) != null) persistMeta()
        }
        runCatching { appContext?.let { SegmentedDownloadState.deleteAll(it, id) } }
    }

    /** تنظيف عند الإقلاع: كل سجلّ بلا ملف يُمسح، فلا يبقى «محمّل» بلا ملف */
    fun purgeStaleRecords() {
        val ctx = appContext ?: return
        // أي معرّف له ملف حالة محفوظ هو تنزيل قائم: لا يُمسّ مهما غاب ملفه
        // المكتمل، لأن غيابه هو تعريف «لم يكتمل بعد»
        val dead = metadata.entries.filter { entry ->
            DownloadPurgePolicy.isDead(
                hasSegmentedState = SegmentedDownloadState.load(ctx, entry.key) != null,
                hasFile = fileExistsFor(entry.key, entry.value.exportedUri, ctx)
            )
        }.map { it.key }
        if (dead.isEmpty()) return
        dead.forEach { purgeRecord(it) }
        android.util.Log.i(TAG, "purged ${dead.size} stale download record(s)")
    }

    /** «movie» و«film» و«movies» نوع واحد، و«episode» و«series» كذلك */
    private fun normalizeType(type: String): String {
        val t = type.trim().lowercase()
        return when (t) {
            "film", "movies", "movie" -> "movie"
            "episodes", "episode", "series", "tv" -> "episode"
            else -> t
        }
    }

    fun sourceUrlFor(contentId: String, contentType: String): String? =
        metadata.values.firstOrNull {
            it.contentId == contentId && it.contentType == contentType
        }?.url?.takeIf { it.isNotBlank() }

    /** الاسم كما يُعرض في البطاقة والإشعار: دالة واحدة للمكانين */
    fun displayNameFor(context: Context, id: String): String {
        val meta = metadata[id]
        return DownloadNaming.displayName(
            context = context,
            title = meta?.title.orEmpty(),
            seriesTitle = meta?.seriesTitle,
            seasonNumber = meta?.seasonNumber ?: 0,
            episodeNumber = meta?.episodeNumber ?: 0
        )
    }

    fun getCache(): Cache? {
        if (cache == null) appContext?.let { manager(it) }
        return cache
    }

    /**
     * مسار التشغيل المحلي إن كان العمل منزّلاً ومصدَّراً.
     * يطابق المعرّف والنوع معاً، فإعلان فيلم منزَّل لا يُشغّل الفيلم نفسه.
     * ويضمن أن المدير مهيّأ قبل القراءة، فلا يمر مشغل فُتح مبكراً إلى الشبكة بصمت.
     */
    fun localUriFor(context: Context, contentId: String, contentType: String): String? {
        if (contentType == "trailer") return null
        if (manager == null) manager(context)
        val raw = metadata.values.firstOrNull {
            it.contentId == contentId && it.contentType == contentType
        }?.exportedUri ?: return null
        if (!exportedExists(context, raw)) {
            Log.w(TAG, "Exported file is gone, clearing: $raw")
            metadata.keys.toList().firstOrNull { metadata[it]?.exportedUri == raw }?.let { id ->
                metadata[id]?.let { metadata[id] = it.copy(exportedUri = null) }
            }
            persistMeta()
            return null
        }
        return if (raw.startsWith("/")) "file://$raw" else raw
    }

    private fun exportedExists(context: Context, raw: String): Boolean {
        return try {
            if (raw.startsWith("content://")) {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(raw), "r")?.use { true } ?: false
            } else {
                File(if (raw.startsWith("file://")) Uri.parse(raw).path ?: raw else raw).exists()
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * مصنع المصدر الذي يستخدمه مدير التنزيل.
     *
     * DownloadRequest في media3 لا يحمل رؤوس طلب إطلاقاً، فلا مكان لتطبيقها إلا
     * هنا: نلفّ المصنع بـ ResolvingDataSource فنضيف رؤوس الرابط لحظة فتحه.
     * الرؤوس من نفس دالة المشغل، فما ينجح في التشغيل ينجح في التنزيل.
     */
    private fun upstreamFactory(): DataSource.Factory {
        val base = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent(playbackHeaders()["User-Agent"] ?: "Cinematix")
        return ResolvingDataSource.Factory(
            base,
            object : ResolvingDataSource.Resolver {
                override fun resolveDataSpec(dataSpec: DataSpec): DataSpec =
                    dataSpec.withRequestHeaders(headersFor(dataSpec.uri))

                override fun resolveReportedUri(uri: Uri): Uri = uri
            }
        )
    }

    /** رؤوس الرابط: ما حُفظ مع التنزيل من رؤوس الخادم فوق رؤوس المشغل العامة. */
    private fun headersFor(uri: Uri): Map<String, String> {
        val url = uri.toString()
        // مقاطع HLS روابط أخرى تحت المسار نفسه: المطابقة على الرابط الكامل
        // وحده كانت تُفقدها رؤوسها فتُرفض
        val owner = metadata.values
            .filter { it.url.isNotEmpty() }
            .firstOrNull { it.url == url }
            ?: metadata.values
                .filter { it.url.isNotEmpty() }
                .filter { url.startsWith(it.url.substringBeforeLast('/') + "/") }
                .maxByOrNull { it.url.length }
        return playbackHeaders(owner?.headers)
    }

    // ------------------------------------------------------------------ actions

    fun enqueue(
        contentId: String,
        title: String,
        poster: String,
        contentType: String,
        url: String,
        headers: Map<String, String>?,
        // هوية الحلقة اختيارية: نداء قديم بلاها يبقى كما كان
        seriesTitle: String? = null,
        seasonNumber: Int = 0,
        episodeNumber: Int = 0,
        seriesId: String? = null
    ): Boolean {
        lastEnqueueErrorRes = null
        val ctx = appContext ?: return false
        if (url.isEmpty()) return false
        manager(ctx) ?: return false

        // القيد الحقيقي هو المساحة الحرة على القرص، لا حجم الكاش وحده
        val storageRoot = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        if (storageRoot.usableSpace < MIN_FREE_BYTES) {
            lastEnqueueErrorRes = R.string.dl_note_no_space_start
            Log.e(TAG, "Not enough free space: ${storageRoot.usableSpace} bytes")
            return false
        }
        cache?.let { c ->
            if (c.cacheSpace > CACHE_CAP_BYTES) {
                lastEnqueueErrorRes = R.string.dl_note_cache_full
                Log.e(TAG, "Download cache cap reached: ${c.cacheSpace} bytes")
                return false
            }
        }

        // إعادة تنزيل عمل مُصدَّر: نحرر الملف القديم أولاً حتى لا يبقى يتيماً في مجلد الأفلام
        metadata.keys.toList().firstOrNull { id ->
            val m = metadata[id]
            m != null && m.contentId == contentId && m.contentType == contentType
        }?.let { oldId ->
            val oldMeta = metadata[oldId]
            deleteExportedCopy(ctx, oldMeta?.exportedUri)
            try {
                manager?.removeDownload(oldId)
            } catch (e: Exception) {
                Log.w(TAG, "remove before re-download failed: ${e.message}")
            }
            metadata.remove(oldId)
            failureNotes.remove(oldId)
            verifyRetried.remove(oldId)
            // حالة وأجزاء المعرّف القديم تُحذف معه، وإلا بقيت يتيمة على القرص
            SegmentedDownloadState.deleteAll(ctx, oldId)
        }

        val id = downloadId(contentId, url)
        // اسم المسلسل: من النداء، وإلا من الذاكرة المحمّلة، فلا تبقى البطاقة
        // «الحلقة 7» وحدها لأن نداءً واحداً لم يمرّر الاسم
        val resolvedSeriesTitle = seriesTitle?.takeIf { it.isNotBlank() }
            ?: if (episodeNumber > 0) {
                ContentRepository.getInstance().seriesTitleForEpisode(contentId)
            } else null
        val meta = Meta(
            contentId = contentId,
            title = title,
            poster = poster,
            contentType = contentType,
            url = url,
            headers = headers ?: emptyMap(),
            seriesTitle = resolvedSeriesTitle,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            seriesId = seriesId
        )
        metadata[id] = meta
        persistMeta()
        failureNotes.remove(id)
        return startDownload(ctx, id, meta)
    }

    // ------------------------------------------------ المسار المجزَّأ
    /** ما يديره المحرّك المجزَّأ: لا يمرّ على مدير media3 */
    private val segmentedIds: MutableSet<String> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()
    private val segmentedItems =
        java.util.concurrent.ConcurrentHashMap<String, DownloadItemUi>()
    private val segmentedJobs =
        java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Job>()

    /** سقف الملفات التي تُنزَّل معاً: ثلاثة حلقات لا تتنافس على نفس النطاق */
    // الوسيط الثاني في kotlinx هو «عدد التصاريح المحجوزة سلفاً»، لا الحد
    // الأدنى: كتابته 2 كانت تحجز الاثنين كليهما، فلا يحصل أي تنزيل على تصريح
    // أبداً ويبقى الصف «بانتظار التنزيل» بلا بايت. (java.util.concurrent
    // تقرأ الوسيط الثاني كـ fair، وهذا ما جعل الخطأ يبدو صحيحاً)
    private val fileLimiter = Semaphore(2)

    /** آخر مرة نُشر فيها إشعار التقدّم: سقف مرة في الثانية */
    @Volatile
    private var lastNotifyAt = 0L

    /** ما أوقفه المستخدم: يبقى «متوقف» حتى استئناف صريح */
    private val pausedIds: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /**
     * تنزيل مجزَّأ عبر [SegmentedDownloader]: أسرع، ويكمل من موضعه، ولا يموت
     * بسبب سكون. الملف يُكتب مباشرة في مجلد الأفلام فيجده المشغّل محلياً.
     */
    /** هل هناك تنزيل مجزَّأ يعمل الآن؟ الخدمة تُغلق نفسها حين لا يبقى شيء */
    fun hasActiveSegmented(): Boolean = segmentedJobs.values.any { it.isActive }

    /** هل بقي على القرص ما لم يكتمل؟ الخدمة تسأل قبل أن تُغلق نفسها */
    fun hasPendingSegmentedState(ctx: Context): Boolean =
        SegmentedDownloadState.dir(ctx).walkTopDown().any { f ->
            if (!f.isFile || !f.name.endsWith(".json")) return@any false
            val id = runCatching {
                org.json.JSONObject(f.readText()).optString("id")
            }.getOrNull().orEmpty()
            id.isNotEmpty() && metadata.containsKey(id)
        }

    /** يُكمل ما توقف قبل إغلاق التطبيق: الحالة المحفوظة هي الحقيقة */
    fun resumeSegmentedPending(ctx: Context) {
        val dir = SegmentedDownloadState.dir(ctx)
        val files = dir.walkTopDown().filter { it.isFile && it.name.endsWith(".json") }.toList()
        files.forEach { f ->
            // اسم الملف على القرص بصمة، لا المعرّف: المعرّف الحقيقي داخل
            // الملف، ومنه يُحسب اسم الملف. قراءته من الاسم كانت تعطي بصمة
            // أخرى فلا يوجد ملف حالة أصلاً
            val id = runCatching {
                org.json.JSONObject(f.readText()).optString("id")
            }.getOrNull().orEmpty()
            if (id.isEmpty()) return@forEach
            if (segmentedJobs[id]?.isActive == true) return@forEach
            val state = SegmentedDownloadState.load(ctx, id) ?: return@forEach
            if (state.isComplete) return@forEach
            // لا بيانات وصفية = لا صف الآن. الملفات تبقى على القرص: حذفها
            // كان يُضيع ما نُزّل لو ضاعت البيانات الوصفية يوماً
            val meta = metadata[id] ?: return@forEach
            startSegmented(ctx, id, meta)
        }
    }

    private fun startSegmented(ctx: Context, id: String, meta: Meta): Boolean {
        if (segmentedJobs[id]?.isActive == true) return true
        pausedIds.remove(id)
        segmentedIds.add(id)
        publishSegmented(id, meta, Download.STATE_QUEUED, 0f, 0L, -1L)
        val job = scope.launch {
            try {
                fileLimiter.withPermit {
                    publishSegmented(id, meta, Download.STATE_DOWNLOADING, 0f, 0L, -1L)
                    val moviesDir: File = ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                        ?: ctx.filesDir
                    moviesDir.mkdirs()
                    val target = java.io.File(moviesDir, "$id.mp4")
                    val result = SegmentedDownloader.download(
                        context = ctx,
                        id = id,
                        url = meta.url,
                        target = target,
                        headers = meta.headers
                    ) { done, total ->
                        // الإلغاء تعاوني: القارئ يكمل حتى يعود المقبس، فكانت آخر قطعة
                        // تُرجع الصف إلى «جارٍ التنزيل» بعد الإيقاف
                        if (pausedIds.contains(id)) return@download
                        val pct = if (total > 0) (done * 100f / total).toInt() else 0
                        publishSegmented(id, meta, Download.STATE_DOWNLOADING, pct.toFloat(), done, total)
                        // الإشعار مرة في الثانية، ويحمل المجموع: إشعار واحد مشترك
                        // كان يتبدّل بين الملفين بالاسم والنسبة
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastNotifyAt >= 1_000L) {
                            lastNotifyAt = nowMs
                            val running = segmentedItems.values
                                .filter { it.state == Download.STATE_DOWNLOADING }
                            val sumDone = running.sumOf { it.bytesDownloaded.coerceAtLeast(0L) }
                            val sumTotal = running.sumOf { it.contentLength.coerceAtLeast(0L) }
                            val aggPct = if (sumTotal > 0) {
                                ((sumDone * 100L) / sumTotal).toInt().coerceIn(0, 100)
                            } else 0
                            CinematixSegmentedService.publish(
                                ctx,
                                if (running.size <= 1) id else null,
                                aggPct,
                                sumTotal <= 0L,
                                running.size
                            )
                        }
                    }
                    result.onSuccess { file ->
                        metadata[id] = (metadata[id] ?: meta).copy(exportedUri = file.absolutePath)
                        persistMeta()
                        publishSegmented(id, meta, Download.STATE_COMPLETED, 100f, file.length(), file.length())
                        DownloadNotifications.completed(ctx, displayNameFor(ctx, id), id)
                    }.onFailure { e ->
                        if (e is SegmentedDownloader.NoNetworkException) {
                            // بلا شبكة: الصف يبقى «متوقف» بما نُزّل، بلا ملاحظة فشل وبلا
                            // إشعار. يُستأنف حين تعود الشبكة
                            Log.i(TAG, "segmented download paused offline: ${e.message}")
                            val done = segmentedItems[id]?.bytesDownloaded ?: 0L
                            val total = segmentedItems[id]?.contentLength ?: -1L
                            val pct = if (total > 0) (done * 100f / total).coerceIn(0f, 100f) else 0f
                            publishSegmented(id, meta, Download.STATE_STOPPED, pct, done, total)
                        } else {
                            Log.e(TAG, "segmented download failed: ${e.message}")
                            failureNotes[id] = R.string.dl_note_incomplete
                            publishSegmented(
                                id, meta, Download.STATE_FAILED, 0f,
                                segmentedItems[id]?.bytesDownloaded ?: 0L, -1L
                            )
                            DownloadNotifications.failed(ctx, displayNameFor(ctx, id), id)
                        }
                    }
                }
            } finally {
                // الإلغاء (إيقاف مؤقت) كان يتخطّى إغلاق الخدمة، فتبقى الخدمة
                // وإشعارها وقفلها شغّالة على تنزيل متوقف
                if (segmentedJobs.filterKeys { it != id }.values.none { it.isActive }) {
                    CinematixSegmentedService.stop(ctx)
                }
            }
        }
        segmentedJobs[id] = job
        // الخدمة تُبدأ بعد تسجيل العمل: onStartCommand يسأل هل هناك عمل،
        // وكان يسأل قبل أن يوجد فيوقف نفسه ويترك التنزيل بلا حماية
        CinematixSegmentedService.start(ctx)
        return true
    }

    private fun publishSegmented(id: String, meta: Meta, state: Int, progress: Float, downloaded: Long, total: Long) {
        val item = DownloadItemUi(
            id = id,
            contentId = meta.contentId,
            title = meta.title,
            poster = meta.poster,
            contentType = meta.contentType,
            url = meta.url,
            state = state,
            progress = progress.coerceIn(0f, 100f),
            bytesDownloaded = downloaded.coerceAtLeast(0L),
            contentLength = total,
            exportedUri = metadata[id]?.exportedUri,
            failureNoteRes = failureNotes[id],
            seriesTitle = meta.seriesTitle,
            seasonNumber = meta.seasonNumber,
            episodeNumber = meta.episodeNumber
        )
        segmentedItems[id] = item
        _downloads.value = (_downloads.value.filter { it.id != id } + item).sortedWith(
            compareByDescending<DownloadItemUi> { it.isActive }.thenByDescending { it.contentLength }
        )
    }

    private fun startDownload(ctx: Context, id: String, meta: Meta): Boolean {
        // كل تنزيل جديد يمرّ على المحرّك المجزَّأ. مدير media3 يبقى لتنزيلات
        // سابقة موجودة على الجهاز فقط، فلا مساران لتنزيل واحد
        return startSegmented(ctx, id, meta)
    }

    @Suppress("unused")
    private fun startDownloadMedia3(ctx: Context, id: String, meta: Meta): Boolean {
        val m = manager ?: return false
        val request = DownloadRequest.Builder(id, Uri.parse(meta.url))
            .setMimeType(mimeFor(meta.url))
            .setCustomCacheKey(meta.url)
            .build()
        // الخدمة أولاً (تكمل في الخلفية). على أندرويد 12+ قد يرفض النظام تشغيل خدمة
        // أمامية من الخلفية، فنضيف الطلب إلى المدير مباشرة بدلاً من أن يضيع.
        return try {
            DownloadService.sendAddDownload(ctx, CinematixDownloadService::class.java, request, true)
            true
        } catch (e: Exception) {
            Log.w(TAG, "sendAddDownload refused (${e.message}), adding directly")
            try {
                m.addDownload(request)
                true
            } catch (e2: Exception) {
                Log.e(TAG, "addDownload failed: ${e2.message}")
                false
            }
        }
    }

    fun pause(id: String) {
        val ctx = appContext ?: return
        if (segmentedIds.contains(id)) {
            pausedIds.add(id)
            segmentedJobs[id]?.cancel()
            // الإلغاء غير متزامن: الإيقاف هنا فوري، وإلا بقي إشعار مستمر
            if (segmentedJobs.filterKeys { it != id }.values.none { it.isActive }) {
                CinematixSegmentedService.stop(ctx)
            }
            metadata[id]?.let { m ->
                val done = segmentedItems[id]?.bytesDownloaded ?: 0L
                val total = segmentedItems[id]?.contentLength ?: -1L
                // التوقّف لا يمحو ما نُزّل: النسبة من البايتات الحقيقية
                val pct = if (total > 0) (done * 100f / total).coerceIn(0f, 100f) else 0f
                publishSegmented(id, m, Download.STATE_STOPPED, pct, done, total)
            }
            return
        }
        try {
            DownloadService.sendSetStopReason(
                ctx, CinematixDownloadService::class.java, id, STOP_REASON_USER, false
            )
        } catch (e: Exception) {
            Log.w(TAG, "sendSetStopReason(pause) refused (${e.message}), applying directly")
            try {
                manager?.setStopReason(id, STOP_REASON_USER)
            } catch (e2: Exception) {
                Log.e(TAG, "setStopReason(pause) failed: ${e2.message}")
            }
        }
    }

    fun resume(id: String) {
        val ctx = appContext ?: return
        failureNotes.remove(id)
        if (segmentedIds.contains(id)) {
            metadata[id]?.let { startSegmented(ctx, id, it) }
            return
        }
        try {
            DownloadService.sendSetStopReason(
                ctx, CinematixDownloadService::class.java, id, Download.STOP_REASON_NONE, true
            )
        } catch (e: Exception) {
            Log.w(TAG, "sendSetStopReason(resume) refused (${e.message}), applying directly")
            try {
                manager?.setStopReason(id, Download.STOP_REASON_NONE)
            } catch (e2: Exception) {
                Log.e(TAG, "setStopReason(resume) failed: ${e2.message}")
            }
        }
    }

    fun remove(id: String) {
        val ctx = appContext ?: return
        if (segmentedIds.contains(id)) {
            segmentedJobs[id]?.cancel()
            segmentedJobs.remove(id)
            segmentedIds.remove(id)
            segmentedItems.remove(id)
            SegmentedDownloadState.load(ctx, id)?.deleteFiles(ctx)
            deleteExportedCopy(ctx, metadata[id]?.exportedUri)
            metadata.remove(id)
            failureNotes.remove(id)
            persistMeta()
            _downloads.value = _downloads.value.filter { it.id != id }
            return
        }
        deleteExportedCopy(ctx, metadata[id]?.exportedUri)
        try {
            DownloadService.sendRemoveDownload(ctx, CinematixDownloadService::class.java, id, false)
        } catch (e: Exception) {
            Log.w(TAG, "sendRemoveDownload refused (${e.message}), removing directly")
            try {
                manager?.removeDownload(id)
            } catch (e2: Exception) {
                Log.e(TAG, "removeDownload failed: ${e2.message}")
            }
        }
        metadata.remove(id)
        failureNotes.remove(id)
        persistMeta()
        refresh()
    }

    fun refreshNow() = refresh()

    /**
     * إعادة محاولة التصدير من زر التشغيل: رفض سابق (مساحة) لا ينتظر
     * إعادة تشغيل التطبيق حتى يجرب ثانية.
     */
    fun retryExport(id: String) {
        failureNotes.remove(id)
        refresh()
        exportIfNeeded(id)
    }

    // ------------------------------------------------------------------ index

    /**
     * أندرويد 15 يقتل خدمة dataSync بعد ست ساعات. نوقف نحن التنزيلات بحالة
     * ظاهرة قبل أن يقتل النظام العملية، وتُستأنف عند التشغيل التالي.
     */
    fun onSystemTimeout() {
        val m = manager ?: return
        try {
            // قراءة متزامنة: تُكتب أسباب الإيقاف قبل أن يقتل النظام العملية،
            // وهو الغرض من هذا الخطاف أصلاً
            val cursor = m.downloadIndex.getDownloads()
            try {
                while (cursor.moveToNext()) {
                    val d = cursor.download
                    if (d.state == Download.STATE_DOWNLOADING ||
                        d.state == Download.STATE_QUEUED
                    ) {
                        failureNotes[d.request.id] =
                            R.string.dl_note_system_timeout
                        m.setStopReason(d.request.id, STOP_REASON_SYSTEM_TIMEOUT)
                    }
                }
            } finally {
                cursor.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "onSystemTimeout failed: ${e.message}")
        }
        refresh()
    }

    private fun resumePending(m: DownloadManager) {
        val timedOut = mutableListOf<String>()
        try {
            val cursor = m.downloadIndex.getDownloads()
            try {
                while (cursor.moveToNext()) {
                    val download = cursor.download
                    // ما أوقفه النظام بمهلته يُستأنف تلقائياً، بخلاف ما أوقفه المستخدم.
                    // وعدم استئنافه هنا لا يعني أنه ضاع: syncTasks عند التهيئة
                    // يعيد تشغيل المهام المعلّقة.
                    if (download.state == Download.STATE_STOPPED &&
                        download.stopReason == STOP_REASON_SYSTEM_TIMEOUT
                    ) {
                        timedOut.add(download.request.id)
                    }
                }
            } finally {
                cursor.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "resumePending index read failed: ${e.message}")
            return
        }
        // عبر الخدمة وبواجهة أمامية: استئناف بلا خدمة أمامية يُقتل
        // بمجرد خروج المستخدم من التطبيق، فيصير التعافي شكلياً
        // R1: هذا هو الشيء الوحيد الذي يرفع راية الإيقاف العامة التي
        // يضعها مُنشئ DownloadManager. بدونها لا يبدأ syncTasks شيئاً،
        // فيبقى تنزيل قُتل مع العملية في الطابور إلى الأبد.
        // لا يمسّ أسباب الإيقاف الفردية، فما أوقفه المستخدم يبقى موقوفاً.
        try {
            m.resumeDownloads()
        } catch (e: Exception) {
            Log.e(TAG, "resumeDownloads failed: ${e.message}")
        }

        val ctx = appContext
        if (ctx != null) {
            timedOut.forEach { id ->
                failureNotes.remove(id)
                try {
                    DownloadService.sendSetStopReason(
                        ctx,
                        CinematixDownloadService::class.java,
                        id,
                        Download.STOP_REASON_NONE,
                        true
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "service resume refused (${e.message}), direct")
                    try {
                        m.setStopReason(id, Download.STOP_REASON_NONE)
                    } catch (e2: Exception) {
                        Log.e(TAG, "direct resume failed: ${e2.message}")
                    }
                }
            }
        }
    }

    private fun refresh() {
        val m = manager ?: return
        refreshExecutor.execute {
            val items = mutableListOf<DownloadItemUi>()
            try {
                val cursor = m.downloadIndex.getDownloads()
                try {
                    while (cursor.moveToNext()) {
                        val download = cursor.download
                        val meta = metadata[download.request.id]
                        items.add(
                            DownloadItemUi(
                                id = download.request.id,
                                contentId = meta?.contentId ?: download.request.id,
                                title = meta?.title ?: download.request.uri.lastPathSegment.orEmpty(),
                                poster = meta?.poster.orEmpty(),
                                contentType = meta?.contentType ?: "movie",
                                url = meta?.url ?: download.request.uri.toString(),
                                state = download.state,
                                progress = download.percentDownloaded.coerceIn(0f, 100f),
                                bytesDownloaded = download.bytesDownloaded,
                                contentLength = download.contentLength,
                                stopReason = download.stopReason,
                                failureReason = download.failureReason,
                                exportedUri = meta?.exportedUri,
                                failureNoteRes = failureNotes[download.request.id],
                                seriesTitle = meta?.seriesTitle,
                                seasonNumber = meta?.seasonNumber ?: 0,
                                episodeNumber = meta?.episodeNumber ?: 0
                            )
                        )
                    }
                } finally {
                    cursor.close()
                }
            } catch (e: Exception) {
                Log.e(TAG, "download index read failed: ${e.message}")
                _indexFailed.value = true
            }

            // ما اكتمل وتم تصديره ثم حُذفت نسخة الكاش يبقى ظاهراً من البيانات الوصفية
            metadata.keys.toList().forEach { id ->
                val meta = metadata[id] ?: return@forEach
                if (items.none { it.id == id } && segmentedItems.containsKey(id)) return@forEach
                // صف لم يكتمل بعد إعادة التشغيل يبقى ظاهراً بحالته لا يختفي:
                // غيابه كان يعني تنزيلاً مفقوداً بلا صف وبلا استئناف
                // صف لم يكتمل يكفيه أن حالته على القرص. الاعتماد على مجموعة
                // في الذاكرة كان يُخفي الصف بعد كل إعادة تشغيل
                val uri = meta.exportedUri
                val st = if (uri == null) appContext?.let { SegmentedDownloadState.load(it, id) } else null
                if (uri == null && st == null) return@forEach
                if (items.none { it.id == id }) {
                    // بايتاته من حالته المحفوظة، لا صفر مكانها
                    val done = st?.completedBytes ?: 0L
                    val total = st?.totalBytes ?: -1L
                    items.add(
                        DownloadItemUi(
                            id = id,
                            contentId = meta.contentId,
                            title = meta.title,
                            poster = meta.poster,
                            contentType = meta.contentType,
                            url = meta.url,
                            state = if (uri != null) Download.STATE_COMPLETED else Download.STATE_STOPPED,
                            progress = when {
                                uri != null -> 100f
                                total > 0 -> (done * 100f / total).coerceIn(0f, 100f)
                                else -> 0f
                            },
                            bytesDownloaded = done,
                            contentLength = total,
                            exportedUri = uri,
                            seriesTitle = meta.seriesTitle,
                            seasonNumber = meta.seasonNumber,
                            episodeNumber = meta.episodeNumber
                        )
                    )
                }
            }

            // عناصر المحرّك المجزَّأ تُضاف إلى ما يقرأه مدير media3، فلا تختفي
            // من الشاشة عند كل تحديث
            val merged = items + segmentedItems.values.filter { s -> items.none { it.id == s.id } }
            _downloads.value = merged.sortedWith(
                compareByDescending<DownloadItemUi> { it.isActive }.thenByDescending { it.contentLength }
            )
            // الفهرس أجاب: الفراغ بعد هذا صار خبراً لا انتظاراً
            _indexRead.value = true
            _indexFailed.value = false

            // بعد أول قراءة للفهرس: أكمل أي نسخ إلى مجلد الأفلام لم يتم قبل إغلاق التطبيق
            if (!pendingExportChecked) {
                pendingExportChecked = true
                appContext?.let { verifyExportedCopies(it) }
                retryPendingExports()
            }
        }
    }

    private fun downloadId(contentId: String, url: String): String = "$contentId::$url"

    private fun isProgressive(download: Download): Boolean {
        val url = download.request.uri.toString()
        return !url.contains(".m3u8", ignoreCase = true) && !url.contains(".mpd", ignoreCase = true)
    }

    private fun mimeFor(url: String): String = when {
        url.contains(".m3u8", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
        url.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
        else -> MimeTypes.VIDEO_MP4
    }

    // ------------------------------------------------------------------ integrity

    private fun isCompleteAndIntact(download: Download): Boolean {
        val expected = download.contentLength
        if (expected > 0 && download.bytesDownloaded != expected) {
            Log.e(TAG, "Size mismatch for ${download.request.id}: ${download.bytesDownloaded}/$expected")
            return false
        }
        return true
    }

    private fun requeueBrokenDownload(download: Download) {
        val id = download.request.id
        val ctx = appContext ?: return
        val meta = metadata[id] ?: return
        if (!verifyRetried.add(id)) {
            Log.e(TAG, "Still broken after retry, leaving it failed: $id")
            failureNotes[id] = R.string.dl_note_incomplete
            refresh()
            return
        }
        Log.w(TAG, "Re-queueing truncated download: $id")
        try {
            // نزيل القديم أولاً ثم نضيفه من جديد بنفس الرؤوس المحفوظة
            manager?.removeDownload(id)
        } catch (e: Exception) {
            Log.e(TAG, "remove before requeue failed: ${e.message}")
        }
        startDownload(ctx, id, meta)
    }

    /**
     * حارس التوقف: يقرأ حالة التنزيل الحقيقية من مدير التنزيل لا من واجهة المستخدم.
     * أول توقف: إيقاف مؤقت ثم استئناف. الثاني: إيقاف مع سبب ظاهر، بلا حذف صامت.
     */
    private fun startWatchdog() {
        if (watchdogStarted) return
        watchdogStarted = true
        scope.launch {
            var lastBytes = mutableMapOf<String, Long>()
            while (true) {
                delay(15_000)
                val m = manager ?: continue
                val cursor = try {
                    m.downloadIndex.getDownloads()
                } catch (e: Exception) {
                    Log.e(TAG, "watchdog index read failed: ${e.message}")
                    continue
                }
                try {
                    while (cursor.moveToNext()) {
                        val download = cursor.download
                        if (download.state != Download.STATE_DOWNLOADING) continue
                        val id = download.request.id

                        // المساحة أولاً: تُفحص كل جولة، لا عند التوقف فقط
                        val remaining: Long = download.contentLength - download.bytesDownloaded
                        // MP4 يُنسخ إلى مجلد الأفلام ونسخة الكاش قائمة، فذروة
                        // الاستهلاك ضعف حجم الملف: نطلب الحجم كاملاً لا المتبقي
                        val needed: Long = if (isProgressive(download)) {
                            download.contentLength
                        } else {
                            remaining
                        }
                        val storage: Long = appContext?.let {
                            (it.getExternalFilesDir(null) ?: it.filesDir).usableSpace
                        } ?: Long.MAX_VALUE
                        if (needed > 0 && storage < needed + FREE_SPACE_MARGIN_BYTES) {
                            Log.e(TAG, "Not enough space to finish $id: need $needed")
                            failureNotes[id] = R.string.dl_note_no_space_finish
                            m.setStopReason(id, STOP_REASON_NO_SPACE)
                            stallCounts.remove(id)
                            continue
                        }

                        val previous = lastBytes[id]
                        lastBytes[id] = download.bytesDownloaded
                        if (previous == null || previous != download.bytesDownloaded) {
                            stallCounts.remove(id)
                            continue
                        }

                        // لا يُنهى تنزيل بسبب سكون: كل سكون يُدفَع باستئناف
                        // جديد، والبيانات المحمّلة تبقى. كان السكون الثاني
                        // يُسجَّل STOP_REASON_STALL ويُترك التنزيل ميتاً عند
                        // ٢٢٪ — وهذا بالضبط ما كان يحدث
                        val count = (stallCounts[id] ?: 0) + 1
                        stallCounts[id] = count
                        Log.w(TAG, "Download idle, nudging (attempt $count): $id")
                        m.setStopReason(id, STOP_REASON_STALL)
                        m.setStopReason(id, Download.STOP_REASON_NONE)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "watchdog failed: ${e.message}")
                } finally {
                    cursor.close()
                }
                refresh()
            }
        }
    }

    // ------------------------------------------------------------------ export

    /**
     * صفوف تشير إلى ملفات حُذفت من المعرض: تُنظَّف مرة واحدة عند الإقلاع،
     * فلا يظهر تنزيل «جاهز» لملف لم يبق له وجود.
     */
    private fun verifyExportedCopies(context: Context) {
        val dead = mutableListOf<String>()
        metadata.keys.toList().forEach { id ->
            val exported = metadata[id]?.exportedUri ?: return@forEach
            if (!exportedExists(context, exported)) dead.add(id)
        }
        if (dead.isEmpty()) return
        dead.forEach { metadata.remove(it) }
        persistMeta()
        Log.d(TAG, "Dropped ${dead.size} downloads whose exported file is gone")
    }

    private fun retryPendingExports() {
        val pending = metadata.keys.toList().filter { metadata[it]?.exportedUri == null }
        if (pending.isEmpty()) return
        _downloads.value.filter { it.id in pending && it.state == Download.STATE_COMPLETED }
            .forEach { exportIfNeeded(it.id) }
    }

    private val exportsInFlight = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun exportIfNeeded(id: String) {
        val meta = metadata[id] ?: return
        if (meta.exportedUri != null) return
        if (meta.url.contains(".m3u8", ignoreCase = true) || meta.url.contains(".mpd", ignoreCase = true)) {
            // HLS يبقى في الكاش: جمعه في ملف واحد إعادة ترميز لا نسخ
            return
        }
        val ctx = appContext ?: return
        val cacheRef = cache ?: return

        // فحص المساحة عند لحظة النسخ نفسها: التنزيل اكتمل، والمتبقي صفر،
        // فحص الحارس لا يرى شيئاً هنا. النسخ يحتاج حجماً كاملاً إضافياً
        val declaredLength = try {
            manager?.downloadIndex?.getDownload(id)?.contentLength ?: 0L
        } catch (e: Exception) {
            0L
        }
        if (declaredLength > 0) {
            val storage = (ctx.getExternalFilesDir(null) ?: ctx.filesDir).usableSpace
            if (storage < declaredLength + FREE_SPACE_MARGIN_BYTES) {
                Log.e(TAG, "Not enough space to export $id: need $declaredLength")
                failureNotes[id] = R.string.dl_note_no_space_export
                refresh()
                return
            }
        }

        // نسختان متزامنتان للملف نفسه كانتا تكتبان ملفين وتتركان يتيماً.
        // العلم يُرفع هنا ويُنزل في finally، فلا يبقى محجوزاً بعد فشل
        if (!exportsInFlight.add(id)) return
        scope.launch {
            try {
                val fileName = sanitize(meta.title) + ".mp4"
                val resolver = ctx.contentResolver
                val dataSource = CacheDataSource.Factory()
                    .setCache(cacheRef)
                    .setUpstreamDataSourceFactory(upstreamFactory())
                    .createDataSource()

                val exportedUri: String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    // إن قُتل التطبيق بين الإدراج والحفظ بقي صف قديم؛ نمسحه قبل الإدراج
                    // حتى لا يصبح للملف نسختان في المعرض
                    deleteExistingExport(resolver, fileName)
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/" + EXPORT_DIR)
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                    val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    val uri = resolver.insert(collection, values)
                        ?: throw IllegalStateException("MediaStore insert failed")
                    resolver.openOutputStream(uri)?.use { out -> copyFromCache(dataSource, meta.url, out) }
                        ?: throw IllegalStateException("MediaStore stream failed")
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri.toString()
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        EXPORT_DIR
                    )
                    if (!dir.exists()) dir.mkdirs()
                    val file = File(dir, fileName)
                    file.outputStream().use { out -> copyFromCache(dataSource, meta.url, out) }
                    MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf("video/mp4"), null)
                    file.absolutePath
                }

                // compute ذرّية: containsKey ثم put كانت تسمح لحذف يقع بينهما
                // فيعيد الصف المحذوف نفسه
                val resurrected = java.util.concurrent.atomic.AtomicBoolean(false)
                metadata.compute(id) { _, old ->
                    if (old == null) {
                        resurrected.set(true)
                        null
                    } else {
                        old.copy(exportedUri = exportedUri)
                    }
                }
                if (resurrected.get()) {
                    // الصف حُذف أثناء النسخ: لا نعيده ولا نترك الملف يتيماً في المعرض
                    Log.w(TAG, "Row removed during export, deleting the copy: $exportedUri")
                    deleteExportedCopy(ctx, exportedUri)
                    refresh()
                    return@launch
                }
                persistMeta()
                Log.d(TAG, "Exported: $exportedUri")

                // نسخة واحدة فقط: نحرر نسخة الكاش بعد نجاح النسخ
                try {
                    manager?.removeDownload(id)
                } catch (e: Exception) {
                    Log.w(TAG, "cache release after export failed: ${e.message}")
                }
                refresh()
            } catch (e: Exception) {
                Log.e(TAG, "export failed for $id: ${e.message}")
                failureNotes[id] = R.string.dl_note_export_failed
                refresh()
            } finally {
                exportsInFlight.remove(id)
            }
        }
    }

    private fun copyFromCache(dataSource: DataSource, url: String, out: java.io.OutputStream) {
        dataSource.open(DataSpec(Uri.parse(url)))
        try {
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = dataSource.read(buffer, 0, buffer.size)
                if (read == -1) break
                out.write(buffer, 0, read)
            }
        } finally {
            dataSource.close()
        }
    }

    private fun deleteExistingExport(resolver: android.content.ContentResolver, fileName: String) {
        try {
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val selection = "${MediaStore.Video.Media.DISPLAY_NAME} = ? AND " +
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
            val args = arrayOf(fileName, "%$EXPORT_DIR%")
            resolver.query(collection, arrayOf(MediaStore.Video.Media._ID), selection, args, null)
                ?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    while (cursor.moveToNext()) {
                        val uri = android.content.ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                        resolver.delete(uri, null, null)
                        Log.d(TAG, "Removed stale export row: $uri")
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "deleteExistingExport failed: ${e.message}")
        }
    }

    private fun deleteExportedCopy(context: Context, exportedUri: String?) {
        if (exportedUri.isNullOrEmpty()) return
        try {
            val uri = Uri.parse(exportedUri)
            if (exportedUri.startsWith("content://")) {
                context.contentResolver.delete(uri, null, null)
            } else {
                File(exportedUri).delete()
                MediaScannerConnection.scanFile(context, arrayOf(exportedUri), null, null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteExportedCopy failed: ${e.message}")
        }
    }

    private fun sanitize(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return if (cleaned.isEmpty()) "cinematix_video" else cleaned.take(80)
    }

    // ------------------------------------------------------------------ metadata

    private fun metaFile(context: Context): File = File(context.filesDir, "download_meta.txt")

    private fun encodeHeaders(headers: Map<String, String>): String =
        headers.entries.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
        }

    private fun decodeHeaders(raw: String): Map<String, String> {
        if (raw.isEmpty()) return emptyMap()
        return try {
            raw.split("&").mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else URLDecoder.decode(pair.substring(0, idx), "UTF-8") to
                    URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
            }.toMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun loadMeta(context: Context) {
        try {
            val f = metaFile(context)
            if (!f.exists()) return
            f.forEachLine { line ->
                val parts = line.split("\u0001")
                if (parts.size >= 6) {
                    metadata[parts[0]] = Meta(
                        contentId = parts[1],
                        title = parts[2],
                        poster = parts[3],
                        contentType = parts[4],
                        url = parts[5],
                        headers = if (parts.size >= 7) decodeHeaders(parts[6]) else emptyMap(),
                        exportedUri = if (parts.size >= 8) parts[7].ifEmpty { null } else null,
                        seriesTitle = if (parts.size >= 9) parts[8].ifEmpty { null } else null,
                        seasonNumber = if (parts.size >= 10) parts[9].toIntOrNull() ?: 0 else 0,
                        episodeNumber = if (parts.size >= 11) parts[10].toIntOrNull() ?: 0 else 0,
                        seriesId = if (parts.size >= 12) parts[11].ifEmpty { null } else null
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "loadMeta failed: ${e.message}")
        }
    }

    private fun persistMeta() {
        val ctx = appContext ?: return
        try {
            val sb = StringBuilder()
            metadata.keys.toList().forEach { id ->
                val m = metadata[id] ?: return@forEach
                sb.append(id).append('\u0001')
                    .append(m.contentId).append('\u0001')
                    .append(m.title.replace('\n', ' ')).append('\u0001')
                    .append(m.poster).append('\u0001')
                    .append(m.contentType).append('\u0001')
                    .append(m.url).append('\u0001')
                    .append(encodeHeaders(m.headers)).append('\u0001')
                    .append(m.exportedUri ?: "").append('\u0001')
                    .append(m.seriesTitle.orEmpty().replace('\n', ' ')).append('\u0001')
                    .append(m.seasonNumber.toString()).append('\u0001')
                    .append(m.episodeNumber.toString()).append('\u0001')
                    .append(m.seriesId.orEmpty()).append('\n')
            }
            metaFile(ctx).writeText(sb.toString())
        } catch (e: Exception) {
            Log.e(TAG, "persistMeta failed: ${e.message}")
        }
    }
}
