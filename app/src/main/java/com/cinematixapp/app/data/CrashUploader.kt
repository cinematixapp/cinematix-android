package com.cinematixapp.app.data

import android.content.Context
import android.os.Build
import android.util.Log
import com.cinematixapp.app.BuildConfig
import com.cinematixapp.app.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * انهيارات التطبيق إلى سجل الأخطاء في لوحة التحكم.
 *
 * لماذا ملف طابور وليس إرسالاً فورياً: المعالج الذي ينادي هذه الدالة يعمل بينما
 * العملية تموت. طلب شبكة من هناك يصل أو لا يصل، والانهيار الذي أُرسل نصفه
 * يضيع. فيُكتب الانهيار في ملف، ويُرسل في الإقلاع التالي، ويُمسح منه ما أُرسل.
 *
 * ولماذا ملف خاص به: ErrorReporter يقرأ last_error.txt ويمحوه عند الإقلاع،
 * فلو كتبنا فيه لسبقنا الحذفُ أو سبقناه. هذا الملف لا يقرأه غيره.
 *
 * ولا يُرسل ما يُرسله سطح الخطأ: السطح يحمل سجل التنقّل وسجل البيانات ونصوصاً
 * حرّة. هنا نوع الاستثناء ورسالته وأول إطارات التتبّع والإصدار ونوع الجهاز
 * ونوع الملف. لا بريد ولا رمز ولا معرّف حساب.
 */
object CrashUploader {

    private const val TAG = "CinematixCrash"
    private const val QUEUE = "crash_queue.jsonl"
    private const val MAX_QUEUE_LINES = 20
    private const val MAX_QUEUE_BYTES = 256 * 1024
    private const val MAX_STACK_CHARS = 8_000
    private const val MAX_MESSAGE_CHARS = 800

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private fun queueFile(context: Context) = File(context.applicationContext.filesDir, QUEUE)

    /**
     * يُنادى من معالج الانهيار وحده. لا يرمي أبداً، ولا ينادي ErrorReporter:
     * تقرير عن خطأ من داخل مسار الإبلاغ هو الخطأ الذي يُفقد الانهيار الأصلي.
     */
    fun enqueue(context: Context, error: Throwable, route: String, backStack: String) {
        try {
            val record = record(context, error, route, backStack)
            val file = queueFile(context)
            val existing = runCatching {
                if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()
            }.getOrDefault(emptyList())
            val kept = (existing + record).takeLast(MAX_QUEUE_LINES)
            var text = kept.joinToString("\n")
            // بالبايت لا بالحرف: الطابور العربي يبلغ 256KB حرفاً وهو أكبر
            // من ذلك بكثير بايتاً
            if (text.toByteArray(Charsets.UTF_8).size > MAX_QUEUE_BYTES) {
                text = takeLastUtf8(kept.takeLast(5).joinToString("\n"), MAX_QUEUE_BYTES)
            }
            file.writeText(text)
        } catch (t: Throwable) {
            Log.e(TAG, "enqueue failed: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun record(context: Context, error: Throwable, route: String, backStack: String): String {
        val prefs = runCatching { PreferencesManager.getInstance(context) }.getOrNull()
        val profileType = runCatching {
            when {
                prefs?.isKidsModeActive() == true -> "kids_pin"
                ProfileRepository.getInstance().activeProfile(prefs!!)?.isKids == true -> "kids_profile"
                else -> "adult"
            }
        }.getOrDefault("none")
        val signedIn = runCatching { AccountSession.isBlocked().not() }.getOrDefault(false)

        val json = JSONObject()
        json.put("exceptionType", error.javaClass.name.take(200))
        json.put("message", (error.message ?: "").take(MAX_MESSAGE_CHARS))
        json.put("stack", error.stackTraceToString().take(MAX_STACK_CHARS))
        json.put("appVersion", BuildConfig.VERSION_NAME)
        json.put("versionCode", BuildConfig.VERSION_CODE)
        json.put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(120))
        json.put("androidVersion", Build.VERSION.RELEASE ?: "")
        json.put("signedIn", signedIn)
        json.put("profileType", profileType)
        json.put("route", route.take(200))
        json.put("backStack", backStack.take(400))
        return json.toString()
    }

    /**
     * إرسال ما في الطابور. يُنادى مرة عند الإقلاع. يمسح ما قُبل فقط: ما لم
     * يُقبل يبقى حتى الإقلاع التالي بدل أن يضيع.
     */
    suspend fun flush(context: Context) = withContext(Dispatchers.IO) {
        val file = queueFile(context)
        if (!file.exists()) return@withContext
        val lines = runCatching { file.readLines().filter { it.isNotBlank() } }.getOrDefault(emptyList())
        if (lines.isEmpty()) {
            runCatching { file.delete() }
            return@withContext
        }
        val url = crashUrl()
        val key = BuildConfig.ANALYTICS_KEY
        if (url.isBlank() || key.isBlank()) return@withContext

        // أول فشل يوقف المحاولة: العنوان واحد لكل سجل، فالشبكة الميتة أو
        // الخادم الغائب يعطيان الفشل نفسه عشرين مرة بلا فائدة
        var failedAt = -1
        for ((index, line) in lines.withIndex()) {
            val ok = runCatching {
                val request = Request.Builder()
                    .url(url)
                    .addHeader("X-App-Key", key)
                    .post(line.toRequestBody(mediaType))
                    .build()
                http.newCall(request).execute().use { response -> response.isSuccessful }
            }.getOrDefault(false)
            if (!ok) { failedAt = index; break }
        }
        val remaining = if (failedAt >= 0) lines.subList(failedAt, lines.size) else emptyList<String>()
        runCatching {
            if (remaining.isEmpty()) file.delete() else file.writeText(remaining.joinToString("\n"))
        }
        if (remaining.isNotEmpty()) Log.w(TAG, "${remaining.size} crash record(s) not sent yet")
    }

    /** آخر ما يدخل في الحد بالبايت، ولا يقطع حرفاً عربياً في نصفه. */
    private fun takeLastUtf8(text: String, maxBytes: Int): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxBytes) return text
        var start = bytes.size - maxBytes
        while (start < bytes.size && (bytes[start].toInt() and 0xC0) == 0x80) start++
        return String(bytes, start, bytes.size - start, Charsets.UTF_8)
    }

    /** عنوان سجل الأخطاء: ثابت من إعداد البناء، لا مشتقاً من مضيف آخر. */
    private fun crashUrl(): String = BuildConfig.CRASH_URL.trim()
}
