package com.cinematixapp.app.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.cinematixapp.app.Movie

object NotificationHelper {

    fun scheduleReminder(context: Context, movie: Movie) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        // التحقق من صلاحيات المنبه الدقيق في أندرويد 12+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                context.startActivity(intent)
                return
            }
        }

        val targetInstant = TimeUtils.parseIsoToInstant(movie.scheduledAt) ?: return
        val triggerAtMillis = targetInstant.toEpochMilli()

        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("title", "حان الوقت!")
            putExtra("message", "بدأ الآن عرض: ${movie.title}")
            putExtra("itemId", movie.id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            movie.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
            Toast.makeText(context, "تم ضبط التذكير بنجاح!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "فشل في ضبط التذكير: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
