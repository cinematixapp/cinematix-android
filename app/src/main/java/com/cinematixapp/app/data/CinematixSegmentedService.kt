package com.cinematixapp.app.data

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cinematixapp.app.R

/**
 * خدمة أمامية للتنزيل المجزَّأ.
 *
 * سببها واحد: بلا خدمة أمامية يقتل النظام العملية حين يخرج من التطبيق،
 * فيتوقف التنزيل بلا سبب ظاهر — وهو نصف شكواه عن التوقف عند ٢٢٪. الخدمة
 * تُبقي العملية حيّة، وتُمسك قفلاً جزئياً ما دام نقل بايتات جارياً، وتُطلق
 * كلاهما حين تفرغ القائمة.
 *
 * لا تُنزّل هذه الخدمة بنفسها: المحرّك في [DownloadsRepository] هو الذي
 * ينزّل، والخدمة تُبقي العملية وقفل الشاشة فقط. نسخة واحدة لا تتكرر.
 */
class CinematixSegmentedService : Service() {

    companion object {
        private const val TAG = "SegmentedService"
        const val ACTION_START = "com.cinematixapp.app.SEGMENTED_START"
        const val ACTION_STOP = "com.cinematixapp.app.SEGMENTED_STOP"
        private const val NOTIFICATION_ID = 4001
        private const val CHANNEL_ID = "cinematix_downloads_progress"

        /** هل الخدمة تعمل الآن؟ يمنع بدء نسخة ثانية للطابور نفسه */
        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, CinematixSegmentedService::class.java)
                .setAction(ACTION_START)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService refused: ${e.message}")
            }
        }

        /** النسخة الحيّة الوحيدة: تُبلَّغ بالتقدّم من المستودع */
        @Volatile
        private var instance: CinematixSegmentedService? = null

        /**
         * [id] فارغ يعني أكثر من تنزيل واحد: العنوان العام، والنسبة للمجموع،
         * والعدد في النص. إشعار واحد مشترك لا يحمل اسم ملف واحد كذباً
         */
        fun publish(context: Context, id: String?, percent: Int, indeterminate: Boolean, running: Int) {
            val svc = instance ?: return
            runCatching {
                svc.publishProgress(
                    id?.let { DownloadsRepository.displayNameFor(context, it) },
                    percent,
                    indeterminate,
                    running
                )
            }
        }

        fun stop(context: Context) {
            try {
                context.startService(
                    Intent(context, CinematixSegmentedService::class.java).setAction(ACTION_STOP)
                )
            } catch (e: Exception) {
                Log.w(TAG, "stop refused: ${e.message}")
            }
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        instance = this
        createChannel()
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForeground(NOTIFICATION_ID, buildNotification(0, true))
                // ما توقف قبل إغلاق التطبيق يُكمَل من مواضعه لا من الصفر
                DownloadsRepository.resumeSegmentedPending(this)
                // لا تُغلق قبل أن يُسجَّل العمل القادم من الاستئناف
                if (!DownloadsRepository.hasActiveSegmented() &&
                    !DownloadsRepository.hasPendingSegmentedState(this)
                ) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    /** تُنادى من المستودع مع كل تقدّم: نفس الإشعار، لا إشعار ثانٍ */
    fun publishProgress(title: String?, percent: Int, indeterminate: Boolean, running: Int) {
        val manager = getSystemService(android.app.NotificationManager::class.java) ?: return
        runCatching {
            manager.notify(NOTIFICATION_ID, buildNotification(percent, indeterminate, title, running))
        }
    }

    override fun onDestroy() {
        isRunning = false
        instance = null
        releaseWakeLock()
        super.onDestroy()
    }

    private fun createChannel() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
        val manager = getSystemService(android.app.NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            android.app.NotificationChannel(
                CHANNEL_ID,
                getString(R.string.downloads_channel_name),
                android.app.NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.downloads_channel_description)
                setShowBadge(false)
            }
        )
    }

    private fun buildNotification(
        percent: Int,
        indeterminate: Boolean,
        title: String? = null,
        running: Int = 1
    ): Notification {
        val name = title?.takeIf { it.isNotBlank() } ?: getString(R.string.downloads_title)
        val num = com.cinematixapp.app.util.num(percent)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(name)
            .setContentText(
                when {
                    indeterminate -> getString(R.string.downloads_percent_unknown)
                    // العربية تفرّق بين المثنى والجمع: «ملفين» لا «٢ ملفات»
                    running == 2 -> getString(R.string.downloads_notif_two, num)
                    running > 2 -> getString(
                        R.string.downloads_notif_count,
                        com.cinematixapp.app.util.num(running),
                        num
                    )
                    else -> getString(R.string.downloads_notif_one, num)
                }
            )
            .setProgress(100, percent, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(DownloadNotifications.openDownloads(this))
            .build()
    }

    private fun acquireWakeLock() {
        if (wakeLock != null) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cinematix:segmented-download").apply {
            setReferenceCounted(false)
            // بلا مهلة: المهلة كانت تُطفئ القفل بعد ساعة فيتوقف تنزيل طويل.
            // يُطلق صراحةً عند الفراغ أو التوقف
            runCatching { acquire() }
        }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
    }

    private fun stopForegroundCompat() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }
}
