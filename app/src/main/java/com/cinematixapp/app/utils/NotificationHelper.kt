package com.cinematixapp.app.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.cinematixapp.app.data.Content
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * تذكيرات الأعمال «قريباً».
 *
 * - المنبه دقيق إن سمح النظام، وإلا يصبح غير دقيق بدلاً من أن يفشل بصمت.
 * - التذكيرات محفوظة محلياً وتُعاد جدولتها بعد إعادة تشغيل الجهاز (BootReceiver).
 * - لا يُستدعى أي startActivity من هنا، فلا انهيار بسبب سياق التطبيق.
 */
object NotificationHelper {

    private const val TAG = "NotificationHelper"
    private const val PREFS = "cinematix_reminders"
    private const val KEY_LIST = "reminders_v1"

    data class Reminder(
        val contentId: String,
        val title: String,
        val contentType: String,
        val triggerAtMillis: Long
    )

    /** وقت التذكير من حقل scheduledAt بأي نوع يرسله لوحة التحكم. */
    fun reminderTimeFor(scheduledAt: Any?): Long = when (scheduledAt) {
        is com.google.firebase.Timestamp -> scheduledAt.toDate().time
        is java.util.Date -> scheduledAt.time
        is Long -> scheduledAt
        is Double -> scheduledAt.toLong()
        is Int -> scheduledAt.toLong()
        is String -> SchedulerHelper.parseScheduledDateToMillis(scheduledAt)
        else -> 0L
    }

    fun reminderTimeFor(content: Content): Long = reminderTimeFor(content.scheduledAt)

    fun scheduleReminder(context: Context, content: Content): Boolean {
        val triggerAt = reminderTimeFor(content)
        if (triggerAt <= System.currentTimeMillis()) return false
        return scheduleReminder(
            context = context,
            contentId = content.safeId,
            title = content.title,
            contentType = content.type,
            triggerAtMillis = triggerAt
        )
    }

    fun scheduleReminder(
        context: Context,
        contentId: String,
        title: String,
        contentType: String,
        triggerAtMillis: Long
    ): Boolean {
        if (contentId.isEmpty() || triggerAtMillis <= System.currentTimeMillis()) return false

        val reminder = Reminder(contentId, title, contentType, triggerAtMillis)
        saveReminder(context, reminder)
        return armAlarm(context, reminder)
    }

    fun cancelReminder(context: Context, contentId: String) {
        val all = loadReminders(context).filterNot { it.contentId == contentId }
        persist(context, all)
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.cancel(pendingIntent(context, contentId))
        } catch (e: Exception) {
            Log.e(TAG, "cancel failed: ${e.message}")
        }
    }

    fun isReminderScheduled(context: Context, contentId: String): Boolean =
        loadReminders(context).any { it.contentId == contentId }

    /** يعيد ضبط كل التذكيرات المستقبلية بعد إعادة تشغيل الجهاز أو تحديث التطبيق. */
    fun rescheduleAll(context: Context) {
        val now = System.currentTimeMillis()
        val all = loadReminders(context)
        val future = all.filter { it.triggerAtMillis > now }
        val stale = all - future.toSet()
        stale.forEach { cancelReminder(context, it.contentId) }
        future.forEach { armAlarm(context, it) }
    }

    // ------------------------------------------------------------------ internals

    private fun armAlarm(context: Context, reminder: Reminder): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, reminder.contentId)
        return try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms() -> {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pi)
                    true
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pi)
                    true
                }
                else -> {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pi)
                    true
                }
            }
        } catch (e: SecurityException) {
            // بلا صلاحية منبه دقيق: نجدول منبهاً عادياً بدلاً من فقد التذكير
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtMillis, pi)
                true
            } catch (e2: Exception) {
                Log.e(TAG, "alarm failed: ${e2.message}")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "alarm failed: ${e.message}")
            false
        }
    }

    private fun pendingIntent(context: Context, reminder: Reminder): PendingIntent {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra(NotificationReceiver.EXTRA_CONTENT_ID, reminder.contentId)
            putExtra(NotificationReceiver.EXTRA_TITLE, reminder.title)
            putExtra(NotificationReceiver.EXTRA_TYPE, reminder.contentType)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.contentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pendingIntent(context: Context, contentId: String): PendingIntent {
        return pendingIntent(context, Reminder(contentId, "", "", 0L))
    }

    private fun saveReminder(context: Context, reminder: Reminder) {
        val all = loadReminders(context).filterNot { it.contentId == reminder.contentId } + reminder
        persist(context, all)
    }

    private fun persist(context: Context, list: List<Reminder>) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LIST, Gson().toJson(list))
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "persist failed: ${e.message}")
        }
    }

    private fun loadReminders(context: Context): List<Reminder> {
        return try {
            val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LIST, null) ?: return emptyList()
            val type = object : TypeToken<List<Reminder>>() {}.type
            Gson().fromJson<List<Reminder>>(json, type) ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "load failed: ${e.message}")
            emptyList()
        }
    }
}
