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
    // لكل تنزيل إشعاره: ثابت واحد لكل المنتهية كان يجعل اثنين ينتهيان معاً
    // فيرى المستخدم الأخير وحده، ويظن أن الأول لم يكتمل
    // نطاقان متباعدان، كل واحد بعرض ٢^٢٤: مع ١٠٠٠ خانة فقط كان تنزيلان
    // يتقاسمان الخانة باحتمال يقارب النصف عند أربعين تنزيلاً، وبصمت
    private const val DONE_BASE = 0x01000000
    private const val FAILED_BASE = 0x02000000
    private const val ID_SPAN = 0x01000000

    /** معرّف إشعار ثابت لكل تنزيل، من بصمة SHA-256 لا من hashCode */
    private fun notificationId(key: String, base: Int): Int {
        val digest = try {
            java.security.MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        } catch (_: Exception) {
            return base + (key.length and (ID_SPAN - 1))
        }
        // ٢٤ بت كاملة: ١٦ مليون خانة لكل نطاق، لا ألف
        var value = 0
        for (i in 0 until 3) value = (value shl 8) or (digest[i].toInt() and 0xFF)
        return base + (value and (ID_SPAN - 1))
    }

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

    fun completed(context: Context, title: String, key: String = title) {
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
            NotificationManagerCompat.from(context).notify(notificationId(key, DONE_BASE), notification)
        }
    }

    fun failed(context: Context, title: String, key: String = title) {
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
            NotificationManagerCompat.from(context).notify(notificationId(key, FAILED_BASE), notification)
        }
    }

    /** انتهى كل شيء: لا تُترك إشعارات قديمة تقول «جارٍ» بعد أن توقّف. */
    fun clear(context: Context) {
        runCatching {
            // الإشعارات صارت لكل تنزيل، فتُلغى كلها لا اثنان بالاسم
            runCatching {
                val manager = android.app.NotificationManager::class.java
                    .let { context.getSystemService(it) as? android.app.NotificationManager }
                manager?.activeNotifications?.forEach { status ->
                    val id = status.id
                    val mine = (id >= DONE_BASE && id < DONE_BASE + ID_SPAN) ||
                        (id >= FAILED_BASE && id < FAILED_BASE + ID_SPAN)
                    if (mine) NotificationManagerCompat.from(context).cancel(id)
                }
            }
        }
    }
}
