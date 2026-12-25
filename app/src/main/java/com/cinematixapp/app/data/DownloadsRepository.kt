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
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.cinematixapp.app.ui.player.playbackHeaders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

/**
 * التنزيلات داخل التطبيق عبر Media3.
 *
 * - مدير تنزيل واحد فقط للتطبيق كله (يستخدمه أيضاً CinematixDownloadService).
 * - كاش مستقل عن كاش التشغيل، ومفتاحه هو رابط الفيديو، فيقرأ المشغل النسخة المنزّلة
 *   دون اتصال من نفس الطبقة.
 * - الرؤوس من playbackHeaders() نفسها التي يستخدمها المشغل.
 * - عند اكتمال ملف MP4 يُنسخ إلى مجلد الأفلام العام باسم ظاهر، على MediaStore
 *   لأندرويد 10+ وعلى المسار القديم لأندرويد 7-9 (مع صلاحية التخزين).
 */
@OptIn(UnstableApi::class)
object DownloadsRepository {
    private const val TAG = "DownloadsRepository"
    private const val EXPORT_DIR = "Cinematix"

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
        val failureReason: Int = 0
    ) {
        val isActive: Boolean
            get() = state == Download.STATE_DOWNLOADING || state == Download.STATE_QUEUED
        val isComplete: Boolean get() = state == Download.STATE_COMPLETED
        val isPaused: Boolean
            get() = state == Download.STATE_QUEUED || state == Download.STATE_RESTARTING
    }

    private data class Meta(
        val contentId: String,
        val title: String,
        val poster: String,
        val contentType: String,
        val url: String
    )

    private val executor = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var appContext: Context? = null
    private var manager: DownloadManager? = null
    private var cache: SimpleCache? = null
    private val metadata = mutableMapOf<String, Meta>()
    private val exported = mutableSetOf<String>()
    private val verifyRetried = mutableSetOf<String>()
    private val stallCounts = mutableMapOf<String, Int>()
    private var watchdogStarted = false

    private val _downloads = MutableStateFlow<List<DownloadItemUi>>(emptyList())
    val downloads: StateFlow<List<DownloadItemUi>> = _downloads.asStateFlow()

    // ------------------------------------------------------------------ setup

    fun init(context: Context) {
        manager(context)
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
                    refresh()
                    if (download.state == Download.STATE_COMPLETED) {
                        if (isCompleteAndIntact(download)) {
                            exportIfNeeded(download.request.id)
                        } else {
                            requeueBrokenDownload(download)
                        }
                    }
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

    /** كاش التنزيلات، يستخدمه المشغل ليقرأ النسخة المنزّلة دون اتصال. */
    fun getCache(): Cache? {
        if (cache == null) appContext?.let { manager(it) }
        return cache
    }

    private fun upstreamFactory(): DataSource.Factory =
        DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent(playbackHeaders()["User-Agent"] ?: "Cinematix")

    // ------------------------------------------------------------------ actions

    fun enqueue(
        contentId: String,
        title: String,
        poster: String,
        contentType: String,
        url: String,
        headers: Map<String, String>?
    ): Boolean {
        val ctx = appContext ?: return false
        if (url.isEmpty()) return false
        manager(ctx) ?: return false

        val id = downloadId(contentId, url)
        metadata[id] = Meta(contentId, title, poster, contentType, url)
        persistMeta()

        val mimeType = mimeFor(url)
        return try {
            val request = DownloadRequest.Builder(id, Uri.parse(url))
                .setMimeType(mimeType)
                .setCustomCacheKey(url)
                .setHttpRequestHeaders(playbackHeaders(headers))
                .build()
            DownloadService.sendAddDownload(ctx, CinematixDownloadService::class.java, request, true)
            true
        } catch (e: Exception) {
            Log.e(TAG, "enqueue failed: ${e.message}")
            false
        }
    }

    fun pause(id: String) {
        val ctx = appContext ?: return
        try {
            DownloadService.sendPauseDownload(ctx, CinematixDownloadService::class.java, id, false)
        } catch (e: Exception) {
            Log.e(TAG, "pause failed: ${e.message}")
        }
    }

    fun resume(id: String) {
        val ctx = appContext ?: return
        try {
            DownloadService.sendResumeDownload(ctx, CinematixDownloadService::class.java, id, true)
        } catch (e: Exception) {
            Log.e(TAG, "resume failed: ${e.message}")
        }
    }

    fun remove(id: String) {
        val ctx = appContext ?: return
        try {
            DownloadService.sendRemoveDownload(ctx, CinematixDownloadService::class.java, id, false)
        } catch (e: Exception) {
            Log.e(TAG, "remove failed: ${e.message}")
        }
        metadata.remove(id)
        persistMeta()
        refresh()
    }

    fun itemFor(contentId: String): DownloadItemUi? =
        _downloads.value.firstOrNull { it.contentId == contentId }

    fun refreshNow() = refresh()

    // ------------------------------------------------------------------ index

    private fun resumePending(m: DownloadManager) {
        try {
            if (_downloads.value.any { it.state == Download.STATE_QUEUED || it.state == Download.STATE_DOWNLOADING }) {
                m.resumeDownloads()
            }
        } catch (e: Exception) {
            Log.e(TAG, "resumeDownloads failed: ${e.message}")
        }
    }

    private fun refresh() {
        val m = manager ?: return
        val future = m.downloadIndex.getDownloads()
        future.addListener({
            val list = mutableListOf<Download>()
            try {
                val cursor = future.get()
                try {
                    while (cursor.moveToNext()) {
                        list.add(cursor.download)
                    }
                } finally {
                    cursor.close()
                }
            } catch (e: Exception) {
                Log.e(TAG, "download index read failed: ${e.message}")
            }
            _downloads.value = list.map { download ->
                val meta = metadata[download.request.id]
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
                    failureReason = download.failureReason
                )
            }.sortedWith(compareByDescending<DownloadItemUi> { it.isActive }.thenByDescending { it.contentLength })
        }, executor)
    }

    private fun downloadId(contentId: String, url: String): String = "$contentId::$url"

    private fun mimeFor(url: String): String = when {
        url.contains(".m3u8", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
        url.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
        else -> MimeTypes.VIDEO_MP4
    }

    // ------------------------------------------------------------------ export

    /**
     * نسخ الملف المكتمل من الكاش إلى مجلد الأفلام العام.
     * لا ينطبق على HLS: بث HLS مقسّم إلى مقاطع، وجمعه في ملف واحد يحتاج إعادة ترميز
     * وليست عملية نسخ. لذلك يبقى HLS داخل التطبيق ويُشغَّل من الكاش.
     */
    private fun exportIfNeeded(id: String) {
        if (!exported.add(id)) return
        val meta = metadata[id] ?: return
        if (meta.url.contains(".m3u8", ignoreCase = true) || meta.url.contains(".mpd", ignoreCase = true)) {
            return
        }
        val ctx = appContext ?: return
        val cacheRef = cache ?: return

        scope.launch {
            try {
                val fileName = sanitize(meta.title) + ".mp4"
                val resolver = ctx.contentResolver
                val dataSource = CacheDataSource.Factory()
                    .setCache(cacheRef)
                    .setUpstreamDataSourceFactory(upstreamFactory())
                    .createDataSource()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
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
                    Log.d(TAG, "Exported to MediaStore: $fileName")
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), EXPORT_DIR)
                    if (!dir.exists()) dir.mkdirs()
                    val file = File(dir, fileName)
                    file.outputStream().use { out -> copyFromCache(dataSource, meta.url, out) }
                    MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf("video/mp4"), null)
                    Log.d(TAG, "Exported to ${file.absolutePath}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "export failed for $id: ${e.message}")
                exported.remove(id)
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

    private fun sanitize(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return if (cleaned.isEmpty()) "cinematix_video" else cleaned.take(80)
    }

    // ------------------------------------------------------------------ integrity

    /**
     * التنزيل لا يُعتبر مكتملاً إلا إذا طابق حجم ما نزل الحجم المعلن من السيرفر.
     * الملف المقطوع يُعاد تنزيله بدلاً من أن يبقى في المكتبة كأنه سليم.
     */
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
            Log.e(TAG, "Download still broken after retry, leaving it failed: $id")
            try {
                manager?.removeDownload(id)
            } catch (_: Exception) {
            }
            return
        }
        Log.w(TAG, "Re-queueing truncated download: $id")
        try {
            val request = DownloadRequest.Builder(id, Uri.parse(meta.url))
                .setMimeType(mimeFor(meta.url))
                .setCustomCacheKey(meta.url)
                .setHttpRequestHeaders(playbackHeaders(null))
                .build()
            DownloadService.sendAddDownload(ctx, CinematixDownloadService::class.java, request, true)
        } catch (e: Exception) {
            Log.e(TAG, "re-queue failed: ${e.message}")
        }
    }

    /**
     * حارس التوقف: إن مرّت ٣٠ ثانية بلا بايت جديد نعيد المحاولة مرة، وإن تكرر
     * التوقف نُوقف التنزيل ونتركه بحالة فشل ظاهرة بدلاً من التعليق عند ٩٩٪.
     */
    private fun startWatchdog() {
        if (watchdogStarted) return
        watchdogStarted = true
        scope.launch {
            var lastBytes = mutableMapOf<String, Long>()
            while (true) {
                delay(15_000)
                val m = manager ?: continue
                val active = _downloads.value.filter { it.state == Download.STATE_DOWNLOADING }
                active.forEach { item ->
                    val previous = lastBytes[item.id]
                    lastBytes[item.id] = item.bytesDownloaded
                    if (previous != null && previous == item.bytesDownloaded) {
                        val count = (stallCounts[item.id] ?: 0) + 1
                        stallCounts[item.id] = count
                        try {
                            if (count >= 2) {
                                Log.e(TAG, "Download stalled twice, failing: ${item.id}")
                                m.removeDownload(item.id)
                                stallCounts.remove(item.id)
                            } else {
                                Log.w(TAG, "Download stalled, retrying: ${item.id}")
                                m.pauseDownload(item.id)
                                m.resumeDownload(item.id)
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "watchdog action failed: ${e.message}")
                        }
                    } else {
                        stallCounts.remove(item.id)
                    }
                }
                val ids = active.map { it.id }.toSet()
                lastBytes = lastBytes.filterKeys { it in ids }.toMutableMap()
            }
        }
    }

    // ------------------------------------------------------------------ metadata

    private fun metaFile(context: Context): File = File(context.filesDir, "download_meta.txt")

    private fun loadMeta(context: Context) {
        try {
            val f = metaFile(context)
            if (!f.exists()) return
            f.forEachLine { line ->
                val parts = line.split("\u0001")
                if (parts.size >= 6) {
                    metadata[parts[0]] = Meta(parts[1], parts[2], parts[3], parts[4], parts[5])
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
            metadata.forEach { (id, m) ->
                sb.append(id).append('\u0001')
                    .append(m.contentId).append('\u0001')
                    .append(m.title.replace('\n', ' ')).append('\u0001')
                    .append(m.poster).append('\u0001')
                    .append(m.contentType).append('\u0001')
                    .append(m.url).append('\n')
            }
            metaFile(ctx).writeText(sb.toString())
        } catch (e: Exception) {
            Log.e(TAG, "persistMeta failed: ${e.message}")
        }
    }
}
