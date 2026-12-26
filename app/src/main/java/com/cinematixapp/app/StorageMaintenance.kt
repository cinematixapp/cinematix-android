package com.cinematixapp.app

import android.content.Context
import android.os.Environment
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File

/**
 * صيانة التخزين: تُمسك ما ينمو بلا حد.
 *
 * قسمان: [begin] قبل أي لمسة لـFirestore (تنظيف لمرة واحدة عند تغيّر رقم
 * النسخة)، و[wipeCaches] على خيط منفصل لأنه يحذف مجلد الكاش كله.
 *
 * لا يمسّ شيئاً كتبه المستخدم: التنزيلات في `getExternalFilesDir/downloads`
 * ونسخها في المعرض خارج ما يُحذف هنا.
 */
internal object StorageMaintenance {

    private const val TAG = "CinematixStorage"
    private const val PREFS = "storage_maintenance"
    private const val KEY_VERSION = "last_version_code"
    private const val UPDATE_APK_NAME = "Cinematix_Update.apk"
    private const val UPDATE_APK_MAX_AGE_MS = 24L * 60 * 60 * 1000
    private const val CATALOG_FILE = "home_catalog_v1.json.gz"
    private const val CATALOG_TMP = "home_catalog_v1.json.gz.tmp"
    private const val CATALOG_MAX_BYTES = 12L * 1024 * 1024

    /**
     * @return true إن تغيّر رقم النسخة، أي أن [wipeCaches] مطلوب هذه المرة
     */
    fun begin(context: Context): Boolean {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getInt(KEY_VERSION, 0)
        val changed = last != BuildConfig.VERSION_CODE

        // في كل إقلاع: بقايا كتابة الكتالوج وملف تحديث قديم لا يُثبَّت
        runCatching { File(app.filesDir, CATALOG_TMP).delete() }
        runCatching { staleUpdateApk(app)?.delete() }
        // نسخة الكتالوج الاحتياطية **لا تُحذف** عند التحديث: هي ما يُعرض إن
        // فشل الطلب بعد مسح كاش Firestore. تُحذف فقط إن تجاوزت حجماً معقولاً
        runCatching {
            val catalog = File(app.filesDir, CATALOG_FILE)
            if (catalog.exists() && catalog.length() > CATALOG_MAX_BYTES) catalog.delete()
        }

        if (!changed) return false
        runCatching {
            prefs.edit().putInt(KEY_VERSION, BuildConfig.VERSION_CODE).commit()
        }

        // كاش Firestore المستمر: يُمسح قبل أن يُفتح، وإلا رفض التنظيف
        runCatching {
            FirebaseFirestore.getInstance().clearPersistence()
                .addOnFailureListener { e -> Log.w(TAG, "clearPersistence failed: ${e.message}") }
        }
        return true
    }

    /** محتوى cacheDir فقط: صور Coil، كاش البث، وقاعدة بياناته */
    fun wipeCaches(context: Context) {
        val app = context.applicationContext
        runCatching {
            app.cacheDir?.listFiles()?.forEach { child ->
                runCatching { child.deleteRecursively() }
            }
        }
    }

    private fun staleUpdateApk(app: Context): File? {
        val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        val file = File(dir, UPDATE_APK_NAME)
        if (!file.exists()) return null
        val age = System.currentTimeMillis() - file.lastModified()
        return if (age > UPDATE_APK_MAX_AGE_MS) file else null
    }
}
