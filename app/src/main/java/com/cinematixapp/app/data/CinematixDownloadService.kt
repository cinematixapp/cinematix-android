package com.cinematixapp.app.data

import android.app.Notification
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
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

    /**
     * إشعار التقدّم بصيغة المنصّة: اسم العمل، ونسبة، وشريط. كان الإشعار يأتي
     * من مساعد media3 بنصّه الإنجليزي وبمعرّف العمل بدل اسمه، وبلا فتحٍ على
     * التنزيلات. الحالة تُحسب من البايتات الفعلية لا من تقدير.
     */
    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        val list = downloads.ifEmpty { emptyList() }
        val primary = list.firstOrNull()
        // نفس اسم البطاقة بالحرف: المسلسل - الموسم - الحلقة، أو اسم الفيلم
        val title = primary?.let { DownloadsRepository.displayNameFor(this, it.request.id) }
            .orEmpty()
            .ifBlank { getString(R.string.downloads_title) }

        val totalBytes = list.sumOf { maxOf(0L, it.contentLength) }
        val doneBytes = list.sumOf { maxOf(0L, it.bytesDownloaded) }
        val percent = when {
            list.size > 1 && totalBytes > 0 -> ((doneBytes * 100) / totalBytes).toInt()
            primary != null -> primary.percentDownloaded.toInt()
            else -> 0
        }.coerceIn(0, 100)

        val hasLength = totalBytes > 0
        val text = when {
            !hasLength -> getString(R.string.downloads_percent_unknown)
            list.size > 1 -> getString(R.string.downloads_notif_many, com.cinematixapp.app.util.num(percent))
            else -> getString(R.string.downloads_notif_one, com.cinematixapp.app.util.num(percent))
        }

        return androidx.core.app.NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            // بلا طول معروف: شريط بلا نسبة بدل صفر ثابت
            .setProgress(100, percent, !hasLength)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
            .setContentIntent(DownloadNotifications.openDownloads(this))
            .build()
    }

    companion object {
        const val CHANNEL_ID = "cinematix_downloads"
        private const val FOREGROUND_NOTIFICATION_ID = 4001
    }
}
