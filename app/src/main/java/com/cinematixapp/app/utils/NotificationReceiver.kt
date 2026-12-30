package com.cinematixapp.app.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cinematixapp.app.MainActivity
import com.cinematixapp.app.R

/**
 * يستقبل منبه التذكير ويعرض الإشعار، ويفتح صفحة العمل عند الضغط عليه.
 */
class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // نصوص الإشعار بلغة التطبيق المختارة، لا بلغة الجهاز
        val contentId = intent.getStringExtra(EXTRA_CONTENT_ID).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val contentType = intent.getStringExtra(EXTRA_TYPE).orEmpty()

        if (contentId.isEmpty()) return

        // الإشعار لا يظهر بلا إذن على أندرويد 13+، ولا معنى لمحاولة إظهاره
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "Notification permission missing, reminder not shown")
            return
        }

        showNotification(context, contentId, title, contentType)
    }

    private fun showNotification(
        context: Context,
        contentId: String,
        title: String,
        contentType: String
    ) {
        val localized = com.cinematixapp.app.util.AppLanguage.wrap(context)
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = CHANNEL_ID

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                localized.getString(R.string.notif_channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = localized.getString(R.string.notif_channel_reminders_desc)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("CONTENT_ID", contentId)
            putExtra("CONTENT_TYPE", contentType)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            contentId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(localized.getString(R.string.notif_reminder_title))
            .setContentText(localized.getString(R.string.notif_reminder_body, title))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(contentId.hashCode(), notification)
    }

    companion object {
        private const val TAG = "NotificationReceiver"
        private const val CHANNEL_ID = "scheduled_content_channel"
        const val EXTRA_CONTENT_ID = "extra_content_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TYPE = "extra_type"
    }
}
