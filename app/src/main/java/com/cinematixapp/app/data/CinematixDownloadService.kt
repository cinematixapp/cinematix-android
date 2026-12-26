package com.cinematixapp.app.data

import android.app.Notification
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Scheduler
import com.cinematixapp.app.R

/**
 * خدمة أمامية تحمل التنزيلات، فتكمل بعد إغلاق التطبيق وتُظهر تقدّمها في شريط الإشعارات.
 */
@OptIn(UnstableApi::class)
class CinematixDownloadService : DownloadService(
    FOREGROUND_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    CHANNEL_ID,
    R.string.downloads_channel_name,
    R.string.downloads_channel_description
) {

    // التوقيع في Media3 غير قابل للعدم: نرمي خطأ واضحاً بدل إرجاع null
    override fun getDownloadManager(): DownloadManager =
        DownloadsRepository.manager(this)
            ?: throw IllegalStateException("DownloadManager is not available")

    override fun getScheduler(): Scheduler? = null

    /**
     * أندرويد 15 وما بعده: سقف ست ساعات لخدمة dataSync. بدل أن يقتل النظام
     * العملية بـ RemoteServiceException، نوقف التنزيلات بحالة ظاهرة ثم نغلق
     * الخدمة، وتُستأنف عند فتح التطبيق.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        // super في finally: لو رمى تسجيلنا استثناءً ولم تُغلق الخدمة، عاد
        // الـ RemoteServiceException الذي نمنعه أصلاً
        try {
            DownloadsRepository.onSystemTimeout()
        } finally {
            // super وحدها لا تغلق الخدمة في كل إصدارات Media3: الإغلاق صريح
            // وإلا بقي إشعار الخدمة معلّقاً بعد انتهاء السقف
            try {
                stopSelf(startId)
            } catch (e: Exception) {
                android.util.Log.w("CinematixDownloadService", "stopSelf failed: ${e.message}")
            }
            super.onTimeout(startId, fgsType)
        }
    }

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        return DownloadNotificationHelper(this, CHANNEL_ID)
            .buildProgressNotification(
                this,
                R.drawable.ic_notification,
                null,
                null,
                downloads,
                notMetRequirements
            )
    }

    companion object {
        const val CHANNEL_ID = "cinematix_downloads"
        private const val FOREGROUND_NOTIFICATION_ID = 4001
    }
}
