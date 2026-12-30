package com.cinematixapp.app.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.cinematixapp.app.MainActivity
import com.cinematixapp.app.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.cinematixapp.app.data.local.AppDatabase
import com.cinematixapp.app.data.local.NotificationEntity
import com.cinematixapp.app.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

class MyFirebaseMessagingService : FirebaseMessagingService() {
    // نصوص القناة والعلامة بلغة التطبيق المختارة، لا بلغة الجهاز
    private val localizedCtx: Context get() = com.cinematixapp.app.util.AppLanguage.wrap(this)


    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        // Handle FCM messages here.
        Log.d(TAG, "From: ${remoteMessage.from}")

        // Check if message contains a notification payload.
        remoteMessage.notification?.let {
            Log.d(TAG, "Message Notification Title: ${it.title}")
            Log.d(TAG, "Message Notification Body: ${it.body}")
            Log.d(TAG, "Message Notification ImageUrl: ${it.imageUrl}")
            
            val imageUrl = it.imageUrl?.toString()
            val contentId = remoteMessage.data["contentId"]
            val parentCommentId = remoteMessage.data["parentCommentId"]
            val openComments = remoteMessage.data["openComments"] == "true" || !parentCommentId.isNullOrEmpty()
            val seasonNumber = remoteMessage.data["seasonNumber"]?.toIntOrNull()
            val episodeNumber = remoteMessage.data["episodeNumber"]?.toIntOrNull()
            
            // Save notification to database
            saveNotificationToDb(it.title ?: localizedCtx.getString(R.string.support_brand), it.body ?: "", imageUrl, contentId)
            
            // نداء مباشر: onMessageReceived يعمل على خيط خلفي أصلاً، والنظام قد يقتل
            // العملية فور رجوع الدالة، فلا نترك الإشعار لـ coroutine قد لا تُنفَّذ
            sendNotification(
                it.title ?: localizedCtx.getString(R.string.support_brand),
                it.body ?: "",
                imageUrl,
                contentId,
                openComments,
                parentCommentId,
                seasonNumber,
                episodeNumber
            )
        }

        // Check if message contains a data payload (for custom handling).
        if (remoteMessage.data.isNotEmpty()) {
            Log.d(TAG, "Message data payload: ${remoteMessage.data}")
            val title = remoteMessage.data["title"] ?: localizedCtx.getString(R.string.support_brand)
            val message = remoteMessage.data["message"] ?: ""
            // Try different common keys for images in data payload
            val imageUrl = remoteMessage.data["image"] 
                ?: remoteMessage.data["picture"] 
                ?: remoteMessage.data["imageUrl"]
                ?: remoteMessage.data["pic"]
            
            val contentId = remoteMessage.data["contentId"]
            val parentCommentId = remoteMessage.data["parentCommentId"]
            val openComments = remoteMessage.data["openComments"] == "true" || !parentCommentId.isNullOrEmpty()
            val seasonNumber = remoteMessage.data["seasonNumber"]?.toIntOrNull()
            val episodeNumber = remoteMessage.data["episodeNumber"]?.toIntOrNull()
            
            // Show notification if it wasn't already shown by the system.
            if (remoteMessage.notification == null) {
                Log.d(TAG, "Showing notification from data payload")
                saveNotificationToDb(title, message, imageUrl, contentId)
                sendNotification(title, message, imageUrl, contentId, openComments, parentCommentId, seasonNumber, episodeNumber)
            }
        }
    }

    private fun saveNotificationToDb(title: String, message: String, imageUrl: String?, contentId: String?) {
        serviceScope.launch {
            try {
                val db = AppDatabase.getDatabase(applicationContext)
                val notification = NotificationEntity(
                    title = title,
                    message = message,
                    imageUrl = imageUrl,
                    contentId = contentId,
                    timestamp = System.currentTimeMillis(),
                    isRead = false
                )
                db.notificationDao().insertNotification(notification)
                Log.d(TAG, "Notification saved to database")
            } catch (e: Exception) {
                Log.e(TAG, "Error saving notification to database: ${e.message}")
            }
        }
    }

    override fun onNewToken(token: String) {
        Log.d(TAG, "Refreshed token: $token")
        serviceScope.launch {
            try {
                PreferencesManager.getInstance(applicationContext).saveFcmToken(token)
            } catch (e: Exception) {
                Log.e(TAG, "Error saving new token: ${e.message}")
            }
        }
    }

    private fun sendNotification(
        title: String,
        messageBody: String,
        imageUrl: String?,
        contentId: String? = null,
        openComments: Boolean = false,
        parentCommentId: String? = null,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ) {
        Log.d(TAG, "Preparing notification: $title, Image: $imageUrl")
        
        // إضافة علامة RTL لضمان محاذاة النص من اليمين حتى لو كانت لغة الهاتف إنجليزية
        val rtlTitle = "\u200F$title"
        val rtlMessage = "\u200F$messageBody"

        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("CONTENT_ID", contentId)
            if (openComments) {
                putExtra("OPEN_COMMENTS", true)
            }
            if (!parentCommentId.isNullOrEmpty()) {
                putExtra("PARENT_COMMENT_ID", parentCommentId)
            }
            // حلقة بعينها: تُفتح صفحة العمل على موسمها
            seasonNumber?.let { putExtra("SEASON_NUMBER", it) }
            episodeNumber?.let { putExtra("EPISODE_NUMBER", it) }
        }
        
        val pendingIntent = PendingIntent.getActivity(
            this, System.currentTimeMillis().toInt(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val channelId = "general_notifications"
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        
        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(rtlTitle)
            .setContentText(rtlMessage)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setVibrate(longArrayOf(1000, 1000, 1000, 1000, 1000))
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        // If an image URL is provided, download and set BigPictureStyle
        if (!imageUrl.isNullOrEmpty()) {
            // لا نوقف خيط خدمة الرسائل: الطلب يعمل داخل coroutine مع مهلة زمنية
            // القراءة متزامنة على خيط الخدمة الخلفي، والمهلة الفعلية هي مهلة
            // الاتصال والقراءة (٥ ثوانٍ لكل منهما) داخل getBitmapFromUrl
            val bitmap = getBitmapFromUrl(imageUrl)

            if (bitmap != null) {
                Log.d(TAG, "Setting BigPictureStyle with downloaded bitmap")
                notificationBuilder.setLargeIcon(bitmap)
                notificationBuilder.setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(bitmap)
                        .setSummaryText(rtlMessage)
                        .bigLargeIcon(null as Bitmap?)
                )
            } else {
                Log.e(TAG, "Failed to download image within timeout or error occurred, showing text-only notification")
            }
        }

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Notification Channel for Android 8.0+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                localizedCtx.getString(R.string.notif_channel_general),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = localizedCtx.getString(R.string.notif_channel_general_desc)
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        notificationManager.notify(System.currentTimeMillis().toInt(), notificationBuilder.build())
    }

    private fun getBitmapFromUrl(imageUrl: String): Bitmap? {
        var openConnection: HttpURLConnection? = null
        return try {
            Log.d(TAG, "Starting image download from: $imageUrl")
            val url = URL(imageUrl)
            val connection = url.openConnection() as HttpURLConnection
            openConnection = connection
            connection.doInput = true
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.connect()
            
            val inputStream = connection.inputStream
            // حد أقصى 4 ميجابايت للصورة الواحدة حتى لا تستهلك ذاكرة الخدمة
            val byteBuffer = inputStream.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_IMAGE_BYTES) {
                        Log.e(TAG, "Image larger than 4 MB, skipping")
                        return null
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }

            if (byteBuffer.isEmpty()) return null

            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(byteBuffer, 0, byteBuffer.size, options)
            
            options.inSampleSize = calculateInSampleSize(options, 1024, 1024)
            options.inJustDecodeBounds = false
            
            val bitmap = BitmapFactory.decodeByteArray(byteBuffer, 0, byteBuffer.size, options)
            
            if (bitmap != null) {
                Log.d(TAG, "Image downloaded and downsampled. Final size: ${bitmap.width}x${bitmap.height}")
            }
            bitmap
        } catch (e: Exception) {
            Log.e(TAG, "Error or timeout downloading image: ${e.message}")
            null
        } finally {
            // تحرير الاتصال صراحةً، وإلا بقي مفتوحاً حتى تُجمع القمامة
            try {
                openConnection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight: Int = height / 2
            val halfWidth: Int = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    companion object {
        private const val TAG = "MyFirebaseMsgService"
        private const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
    }
}
