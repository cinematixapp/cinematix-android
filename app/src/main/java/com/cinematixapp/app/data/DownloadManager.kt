package com.cinematixapp.app.data

import android.app.DownloadManager
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class DownloadStatus {
    Waiting,
    Downloading,
    Paused,
    Completed,
    Failed
}

data class DownloadItem(
    val contentId: String,
    val title: String,
    val subtitle: String = "",
    val poster: String,
    val type: String, // "movie" or "episode"
    val downloadUrl: String,
    var status: DownloadStatus = DownloadStatus.Waiting,
    var progress: Float = 0f,
    var systemId: Long = -1L,
    var localUri: String? = null,
    var downloadedBytes: Long = 0,
    var totalBytes: Long = 0,
    var speed: String = "0 KB/s",
    val duration: String = "00:00",
    val timestamp: Long = System.currentTimeMillis()
)

object DownloadManagerWrapper {
    private const val PREFS_NAME = "cinematix_downloads"
    private const val KEY_DOWNLOADS = "downloads_list"
    private val gson = Gson()

    private val _downloads = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    private var progressJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_DOWNLOADS, null)
        if (json != null) {
            val type = object : TypeToken<List<DownloadItem>>() {}.type
            val savedList: List<DownloadItem> = gson.fromJson(json, type)
            _downloads.value = savedList
            syncWithSystem(context)
        }
    }

    private fun saveDownloads(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = gson.toJson(_downloads.value)
        prefs.edit().putString(KEY_DOWNLOADS, json).apply()
    }

    fun syncWithSystem(context: Context) {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val currentList = _downloads.value.toMutableList()
        var needsUpdate = false

        currentList.forEachIndexed { index, item ->
            if (item.status == DownloadStatus.Downloading || item.status == DownloadStatus.Waiting || item.status == DownloadStatus.Paused) {
                val query = DownloadManager.Query().setFilterById(item.systemId)
                val cursor = downloadManager.query(query)
                if (cursor != null && cursor.moveToFirst()) {
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val bytesDownloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val bytesTotal = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))

                    val progress = if (bytesTotal > 0) bytesDownloaded.toFloat() / bytesTotal else 0f

                    val newStatus = when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            if (item.status != DownloadStatus.Completed) {
                                scanFileForGallery(context, item.systemId)
                            }
                            DownloadStatus.Completed
                        }
                        DownloadManager.STATUS_FAILED -> DownloadStatus.Failed
                        DownloadManager.STATUS_PAUSED -> DownloadStatus.Paused
                        else -> {
                            if (item.status == DownloadStatus.Paused) DownloadStatus.Paused else DownloadStatus.Downloading
                        }
                    }

                    // التقاط سبب التوقف لتوضيحه للمستخدم
                    val speedText = if (status == DownloadManager.STATUS_PAUSED) {
                        when (reason) {
                            DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "بانتظار الشبكة..."
                            DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "بانتظار WiFi..."
                            DownloadManager.PAUSED_WAITING_TO_RETRY -> "إعادة محاولة..."
                            else -> "مؤقت"
                        }
                    } else item.speed

                    val localUri = if (newStatus == DownloadStatus.Completed) {
                        val dmUri = downloadManager.getUriForDownloadedFile(item.systemId)
                        dmUri?.toString() ?: cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                    } else item.localUri

                    currentList[index] = item.copy(
                        progress = progress,
                        status = newStatus,
                        localUri = localUri,
                        downloadedBytes = bytesDownloaded,
                        totalBytes = bytesTotal,
                        speed = speedText
                    )
                    needsUpdate = true
                }
                cursor?.close()
            }
        }

        if (needsUpdate) {
            _downloads.value = currentList
            saveDownloads(context)
        }

        if (_downloads.value.any { it.status == DownloadStatus.Downloading }) {
            startProgressTracking(context)
        }
    }

    private fun scanFileForGallery(context: Context, systemId: Long) {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterById(systemId)
        val cursor = downloadManager.query(query)
        if (cursor != null && cursor.moveToFirst()) {
            val localPath = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
            cursor.close()
            if (localPath != null) {
                val file = File(Uri.parse(localPath).path ?: "")
                if (file.exists()) {
                    MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
                }
            }
        }
    }

    fun startDownload(context: Context, item: DownloadItem) {
        if (_downloads.value.any { it.contentId == item.contentId }) return

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(item.downloadUrl))
            .setTitle(item.title)
            .setDescription("جاري تحميل ${item.title}")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            // السماح بالتحميل عبر الواي فاي والبيانات
            .setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI or DownloadManager.Request.NETWORK_MOBILE)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
            // التعديل: نقل التحميل للمسار العام لتجنب احتسابه من مساحة التطبيق
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "Cinematix/${item.contentId}.mp4")

        val id = downloadManager.enqueue(request)

        // التعديل: تحديث مسار الملف ليتطابق مع المسار العام الجديد
        val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val file = File(publicDir, "Cinematix/${item.contentId}.mp4")

        val newItem = item.copy(
            systemId = id,
            status = DownloadStatus.Downloading,
            localUri = file.absolutePath
        )

        _downloads.value = _downloads.value + newItem
        saveDownloads(context)
        startProgressTracking(context)
    }

    fun pauseDownload(context: Context, contentId: String) {
        val currentList = _downloads.value.toMutableList()
        val index = currentList.indexOfFirst { it.contentId == contentId }
        if (index != -1) {
            currentList[index] = currentList[index].copy(status = DownloadStatus.Paused, speed = "موقف")
            _downloads.value = currentList
            saveDownloads(context)
        }
    }

    fun resumeDownload(context: Context, contentId: String) {
        val currentList = _downloads.value.toMutableList()
        val index = currentList.indexOfFirst { it.contentId == contentId }
        if (index != -1) {
            currentList[index] = currentList[index].copy(status = DownloadStatus.Downloading)
            _downloads.value = currentList
            saveDownloads(context)
            startProgressTracking(context)
        }
    }

    private fun startProgressTracking(context: Context) {
        if (progressJob != null && progressJob?.isActive == true) return

        progressJob = scope.launch {
            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            while (_downloads.value.any { it.status == DownloadStatus.Downloading }) {
                val updatedList = _downloads.value.map { item ->
                    if (item.status == DownloadStatus.Downloading) {
                        val query = DownloadManager.Query().setFilterById(item.systemId)
                        val cursor = downloadManager.query(query)
                        if (cursor != null && cursor.moveToFirst()) {
                            val bytesDownloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                            val bytesTotal = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))

                            val progress = if (bytesTotal > 0) bytesDownloaded.toFloat() / bytesTotal else 0f
                            val diff = bytesDownloaded - item.downloadedBytes
                            val speedStr = if (diff > 0) formatSpeed(diff) else item.speed

                            val newStatus = when (status) {
                                DownloadManager.STATUS_SUCCESSFUL -> {
                                    scanFileForGallery(context, item.systemId)
                                    DownloadStatus.Completed
                                }
                                DownloadManager.STATUS_FAILED -> DownloadStatus.Failed
                                DownloadManager.STATUS_PAUSED -> DownloadStatus.Paused
                                else -> DownloadStatus.Downloading
                            }

                            val localUri = if (newStatus == DownloadStatus.Completed) {
                                downloadManager.getUriForDownloadedFile(item.systemId)?.toString()
                                    ?: cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                            } else item.localUri

                            cursor.close()
                            item.copy(
                                progress = progress,
                                status = newStatus,
                                localUri = localUri,
                                downloadedBytes = bytesDownloaded,
                                totalBytes = bytesTotal,
                                speed = speedStr
                            )
                        } else {
                            cursor?.close()
                            item
                        }
                    } else item
                }
                _downloads.value = updatedList
                saveDownloads(context)
                delay(1000)
            }
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        return when {
            bytesPerSec >= 1024 * 1024 -> "%.1f MB/s".format(java.util.Locale.US, bytesPerSec / (1024.0 * 1024.0))
            bytesPerSec >= 1024 -> "%.1f KB/s".format(java.util.Locale.US, bytesPerSec / 1024.0)
            else -> "$bytesPerSec B/s"
        }
    }

    fun removeDownload(context: Context, contentId: String) {
        val item = _downloads.value.find { it.contentId == contentId }
        if (item != null) {
            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            downloadManager.remove(item.systemId)
            _downloads.value = _downloads.value.filter { it.contentId != contentId }
            saveDownloads(context)
        }
    }

    fun getLocalUri(context: Context, contentId: String): String? {
        val item = _downloads.value.find { it.contentId == contentId && it.status == DownloadStatus.Completed }
        if (item != null) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            return dm.getUriForDownloadedFile(item.systemId)?.toString() ?: item.localUri
        }
        return null
    }

    fun getTotalUsedStorage(context: Context): Long {
        val privateFolder = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val privateSize = privateFolder?.listFiles()?.sumOf { it.length() } ?: 0L

        val publicFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES + "/Cinematix")
        val publicSize = if (publicFolder.exists()) publicFolder.listFiles()?.sumOf { it.length() } ?: 0L else 0L

        return privateSize + publicSize
    }
}