package com.cinematixapp.app.ui.details.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.utils.NotificationHelper
import com.cinematixapp.app.R

/**
 * زر «قريباً» في صفحة التفاصيل: يضبط تذكيراً حقيقياً بدل رسالة Toast فقط.
 *
 * يطلب إذن الإشعارات على أندرويد 13+ في اللحظة التي يضغط فيها المستخدم،
 * ويُبقي السلوك القديم (رسالة فقط) إن لم يكن للعمل موعد نشر معروف.
 */
@Composable
fun rememberComingSoonReminder(content: Content): () -> Unit {
    val context = LocalContext.current

    fun schedule() {
        val triggerAt = NotificationHelper.reminderTimeFor(content)
        if (triggerAt <= System.currentTimeMillis()) {
            Toast.makeText(context, context.getString(R.string.coming_soon_available_toast), Toast.LENGTH_SHORT).show()
            return
        }
        val ok = NotificationHelper.scheduleReminder(context, content)
        Toast.makeText(
            context,
            if (ok) context.getString(R.string.coming_soon_reminder_set) else context.getString(R.string.coming_soon_reminder_failed),
            Toast.LENGTH_SHORT
        ).show()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            schedule()
        } else {
            Toast.makeText(
                context,
                context.getString(R.string.coming_soon_notifications_off),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    return {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            schedule()
        }
    }
}
