package com.cinematixapp.app.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * المنبهات لا تبقى بعد إعادة تشغيل الجهاز، فنعيد جدولة التذكيرات المحفوظة.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NotificationHelper.rescheduleAll(context)
        }
    }
}
