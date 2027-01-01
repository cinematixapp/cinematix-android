package com.cinematixapp.app.data

import android.content.Context
import android.util.Log
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.remote.SupabaseAuth

/**
 * تصفية جلسة خروج لم تكتمل على الخادم.
 *
 * الخروج يعمل محلياً دائماً، وقد يفشل إغلاق الجلسة على الخادم حين لا اتصال.
 * العلامة تُحفظ، وهذا الكائن يعيد المحاولة: عند الإقلاع (من التطبيق نفسه، لا
 * من شاشة الحساب وحدها) وبعد الخروج المحلي. بدونه، من يخرج بلا اتصال ولا
 * يفتح صفحة حسابه يترك جلسته حيّة على الخادم إلى الأبد، ظاهرةً في الأجهزة.
 */
object SignOutCleanup {

    private const val TAG = "SignOutCleanup"

    suspend fun resumeIfPending(context: Context) {
        val pending = runCatching {
            PreferencesManager.getInstance(context).signOutCleanupPending()
        }.getOrDefault(false)
        if (pending) run(context)
    }

    suspend fun run(context: Context) {
        repeat(6) { attempt ->
            try {
                SupabaseAuth.signOut()
                // علامات الانتقال تخص حساباً بعينه: لا تُترك لحساب يأتي بعده
                runCatching { ContentRepository.getInstance().clearMigrationMarkers() }
                runCatching { PreferencesManager.getInstance(context).setSignOutCleanupPending(false) }
                return
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "attempt ${attempt + 1} failed: ${e.message}")
                kotlinx.coroutines.delay(30_000L * (attempt + 1))
            }
        }
    }
}
