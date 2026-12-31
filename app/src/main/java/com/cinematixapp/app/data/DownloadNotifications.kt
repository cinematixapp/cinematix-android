package com.cinematixapp.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.cinematixapp.app.MainActivity
import com.cinematixapp.app.R

/**
 * إشعارات التنزيل: واحدة تتحدّث مع التقدّم، وواحدة عند الوصول، وواحدة عند التعثّر.
 *
 * كانت الشاشة وحدها تعرف الحالة، فمن أغلق التطبيق لم يعرف أن التنزيل انتهى أو
 * تعطّل. النصوص هنا بصيغة المنصّات لا بصيغة سجل: اسم العمل، ونسبة، وسطر واحد.
 */
object DownloadNotifications {

    private const val CHANNEL_ID = "cinematix_downloads_done"
    private const val DONE_ID = 4002
    private const val FAILED_ID = 4003

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.downloads_done_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.downloads_done_channel_description)
            }
        )
    }

    /** الضغط يفتح التنزيلات نفسها، لا الرئيسية: الإشعار يخصّ عملاً على الجهاز. */
    fun openDownloads(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("open_downloads", true)
        }
        return PendingIntent.getActivity(
            context,
            4002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun completed(context: Context, title: String) {
        ensureChannel(context)
        val name = title.ifBlank { context.getString(R.string.downloads_title) }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(name)
            .setContentText(context.getString(R.string.downloads_notif_done))
            .setContentIntent(openDownloads(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(DONE_ID, notification)
        }
    }

    fun failed(context: Context, title: String) {
        ensureChannel(context)
        val name = title.ifBlank { context.getString(R.string.downloads_title) }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(name)
            .setContentText(context.getString(R.string.downloads_notif_failed))
            .setContentIntent(openDownloads(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(FAILED_ID, notification)
        }
    }

    /** انتهى كل شيء: لا تُترك إشعارات قديمة تقول «جارٍ» بعد أن توقّف. */
    fun clear(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(DONE_ID)
            NotificationManagerCompat.from(context).cancel(FAILED_ID)
        }
    }
}
